package com.robdux.ps4installer.data

import com.robdux.ps4installer.RobduxConstants
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket

data class FtpReply(val code: Int, val message: String)

data class PassiveEndpoint(val host: String, val port: Int)

object FtpResponseParser {
    private val PASV_REGEX = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
    private val EPSV_REGEX = Regex("\\(\\|\\|\\|(\\d+)\\|\\)")

    fun parsePasv(replyMessage: String, controlHost: String): PassiveEndpoint {
        val match = PASV_REGEX.find(replyMessage)
            ?: throw IOException("Could not parse PASV response: $replyMessage")
        val h1 = match.groupValues[1]
        val h2 = match.groupValues[2]
        val h3 = match.groupValues[3]
        val h4 = match.groupValues[4]
        val p1 = match.groupValues[5].toInt()
        val p2 = match.groupValues[6].toInt()
        val port = (p1 shl 8) or p2
        val advertisedHost = "$h1.$h2.$h3.$h4"
        // GoldHEN FTP sometimes reports 0.0.0.0 or a loopback address; always fall back to controlHost
        val safeHost = if (advertisedHost == "0.0.0.0" || advertisedHost == "127.0.0.1") {
            controlHost
        } else {
            advertisedHost
        }
        return PassiveEndpoint(safeHost, port)
    }

    fun parseEpsv(replyMessage: String, controlHost: String): PassiveEndpoint {
        val match = EPSV_REGEX.find(replyMessage)
            ?: throw IOException("Could not parse EPSV response: $replyMessage")
        val port = match.groupValues[1].toInt()
        return PassiveEndpoint(controlHost, port)
    }

    fun parseSize(reply: FtpReply): Long? {
        if (reply.code != 213) return null
        return reply.message.trim().substringBefore(' ').toLongOrNull()
    }
}

/**
 * Pure Kotlin RFC-959 passive-mode FTP client tailored for GoldHEN FTP (port 2121).
 * Zero external dependencies, supports 256 KiB streaming buffers, cancellation checks,
 * directory creation caching, SIZE, STOR, and RETR verification.
 */
class FtpClient(
    private val host: String,
    private val port: Int,
    private val timeoutMs: Int = RobduxConstants.FTP_TIMEOUT_MS
) : Closeable {

    private var controlSocket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedOutputStream? = null
    private val createdDirs = mutableSetOf<String>()

    fun connect() {
        val socket = Socket()
        socket.connect(InetSocketAddress(host, port), timeoutMs)
        socket.soTimeout = timeoutMs
        socket.tcpNoDelay = true
        controlSocket = socket
        reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        writer = BufferedOutputStream(socket.getOutputStream())

        val welcome = readReply()
        if (welcome.code !in 200..299) {
            throw IOException("FTP server rejected connection: ${welcome.code} ${welcome.message}")
        }

        // Anonymous login matching Python ftplib.FTP().login()
        val userReply = sendCommand("USER anonymous")
        if (userReply.code == 331) {
            val passReply = sendCommand("PASS anonymous@")
            if (passReply.code !in 200..299) {
                throw IOException("FTP login failed: ${passReply.code} ${passReply.message}")
            }
        } else if (userReply.code !in 200..299) {
            throw IOException("FTP USER failed: ${userReply.code} ${userReply.message}")
        }

        val typeReply = sendCommand("TYPE I")
        if (typeReply.code !in 200..299) {
            throw IOException("FTP TYPE I failed: ${typeReply.code} ${typeReply.message}")
        }
    }

    fun remoteSize(remotePath: String): Long? {
        return try {
            val reply = sendCommand("SIZE $remotePath")
            FtpResponseParser.parseSize(reply)
        } catch (_: Exception) {
            null
        }
    }

    fun mkdirs(remoteDir: String) {
        val normalized = remoteDir.trimEnd('/')
        if (normalized.isEmpty() || normalized == "/") return
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        var cur = ""
        for (part in segments) {
            cur = "$cur/$part"
            if (cur in createdDirs) continue
            val reply = sendCommand("MKD $cur")
            // 257 = created, 550/521 = typically already exists on GoldHEN
            if (reply.code !in setOf(257, 250, 521, 550)) {
                // Ignore permission-like permanent replies matching Python's except ftplib.error_perm
                if (reply.code !in 500..599) {
                    throw IOException("MKD $cur failed: ${reply.code} ${reply.message}")
                }
            }
            createdDirs.add(cur)
        }
    }

    fun uploadBytes(
        remotePath: String,
        data: ByteArray,
        skipIfSameSize: Boolean = false,
        checkCancelled: () -> Unit = {}
    ): Boolean {
        if (skipIfSameSize && remoteSize(remotePath) == data.size.toLong()) {
            return false
        }
        val parent = parentPosixPath(remotePath)
        mkdirs(parent)
        storeStream(remotePath, ByteArrayInputStream(data), checkCancelled = checkCancelled)
        return true
    }

    fun storeStream(
        remotePath: String,
        input: InputStream,
        onBytesSent: (Long) -> Unit = {},
        checkCancelled: () -> Unit = {}
    ): Long {
        val parent = parentPosixPath(remotePath)
        mkdirs(parent)

        val dataSocket = openPassiveDataSocket()
        var totalSent = 0L
        try {
            val initReply = sendCommand("STOR $remotePath")
            if (initReply.code !in setOf(125, 150)) {
                throw IOException("STOR $remotePath rejected: ${initReply.code} ${initReply.message}")
            }
            dataSocket.use { ds ->
                val out = BufferedOutputStream(ds.getOutputStream(), RobduxConstants.TRANSFER_BLOCK_SIZE)
                val buffer = ByteArray(RobduxConstants.TRANSFER_BLOCK_SIZE)
                while (true) {
                    checkCancelled()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    totalSent += read
                    onBytesSent(totalSent)
                }
                out.flush()
            }
        } catch (e: Exception) {
            runCatching { dataSocket.close() }
            throw e
        }

        val doneReply = readReply()
        if (doneReply.code !in setOf(226, 250)) {
            throw IOException("STOR $remotePath did not complete cleanly: ${doneReply.code} ${doneReply.message}")
        }
        return totalSent
    }

    fun retrieveStream(
        remotePath: String,
        onChunk: (buffer: ByteArray, length: Int, totalRead: Long) -> Unit,
        checkCancelled: () -> Unit = {}
    ): Long {
        val dataSocket = openPassiveDataSocket()
        var totalRead = 0L
        try {
            val initReply = sendCommand("RETR $remotePath")
            if (initReply.code !in setOf(125, 150)) {
                throw IOException("RETR $remotePath rejected: ${initReply.code} ${initReply.message}")
            }
            dataSocket.use { ds ->
                val input = BufferedInputStream(ds.getInputStream(), RobduxConstants.TRANSFER_BLOCK_SIZE)
                val buffer = ByteArray(RobduxConstants.TRANSFER_BLOCK_SIZE)
                while (true) {
                    checkCancelled()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    totalRead += read
                    onChunk(buffer, read, totalRead)
                }
            }
        } catch (e: Exception) {
            runCatching { dataSocket.close() }
            throw e
        }

        val doneReply = readReply()
        if (doneReply.code !in setOf(226, 250)) {
            throw IOException("RETR $remotePath did not complete cleanly: ${doneReply.code} ${doneReply.message}")
        }
        return totalRead
    }

    private fun openPassiveDataSocket(): Socket {
        val endpoint = try {
            val pasv = sendCommand("PASV")
            if (pasv.code == 227) {
                FtpResponseParser.parsePasv(pasv.message, host)
            } else {
                val epsv = sendCommand("EPSV")
                if (epsv.code == 229) {
                    FtpResponseParser.parseEpsv(epsv.message, host)
                } else {
                    throw IOException("Neither PASV (${pasv.code}) nor EPSV (${epsv.code}) succeeded")
                }
            }
        } catch (e: IOException) {
            throw e
        }

        return Socket().apply {
            connect(InetSocketAddress(endpoint.host, endpoint.port), timeoutMs)
            soTimeout = timeoutMs
            sendBufferSize = RobduxConstants.TRANSFER_BLOCK_SIZE
            receiveBufferSize = RobduxConstants.TRANSFER_BLOCK_SIZE
        }
    }

    private fun sendCommand(command: String): FtpReply {
        val out = writer ?: throw IOException("FTP control channel is not connected")
        out.write("$command\r\n".toByteArray(Charsets.UTF_8))
        out.flush()
        return readReply()
    }

    private fun readReply(): FtpReply {
        val r = reader ?: throw IOException("FTP control channel is not connected")
        val firstLine = r.readLine() ?: throw IOException("FTP server closed connection unexpectedly")
        if (firstLine.length < 3 || !firstLine.substring(0, 3).all { it.isDigit() }) {
            throw IOException("Malformed FTP reply: $firstLine")
        }
        val code = firstLine.substring(0, 3).toInt()
        val isMultiLine = firstLine.length >= 4 && firstLine[3] == '-'
        if (!isMultiLine) {
            return FtpReply(code, if (firstLine.length > 4) firstLine.substring(4) else "")
        }

        val prefix = "$code "
        val sb = StringBuilder(firstLine.substring(4))
        while (true) {
            val line = r.readLine() ?: throw IOException("FTP connection closed mid-response")
            sb.append('\n').append(line)
            if (line.startsWith(prefix)) {
                return FtpReply(code, sb.toString())
            }
        }
    }

    override fun close() {
        runCatching {
            writer?.let {
                it.write("QUIT\r\n".toByteArray(Charsets.UTF_8))
                it.flush()
            }
        }
        runCatching { reader?.close() }
        runCatching { writer?.close() }
        runCatching { controlSocket?.close() }
        controlSocket = null
        reader = null
        writer = null
    }

    companion object {
        fun parentPosixPath(remotePath: String): String {
            val idx = remotePath.lastIndexOf('/')
            return if (idx <= 0) "/" else remotePath.substring(0, idx)
        }
    }
}
