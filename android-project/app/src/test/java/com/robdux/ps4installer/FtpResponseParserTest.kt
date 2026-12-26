package com.robdux.ps4installer

import com.robdux.ps4installer.data.FtpClient
import com.robdux.ps4installer.data.FtpReply
import com.robdux.ps4installer.data.FtpResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtpResponseParserTest {

    @Test
    fun `parses PASV response and replaces 0_0_0_0 with control host`() {
        val ep = FtpResponseParser.parsePasv(
            "Entering Passive Mode (0,0,0,0,195,80)",
            controlHost = "192.168.1.155"
        )
        assertEquals("192.168.1.155", ep.host)
        assertEquals(195 * 256 + 80, ep.port)
    }

    @Test
    fun `parses PASV response with explicit LAN IP`() {
        val ep = FtpResponseParser.parsePasv(
            "Entering Passive Mode (192,168,1,155,200,10)",
            controlHost = "192.168.1.155"
        )
        assertEquals("192.168.1.155", ep.host)
        assertEquals(200 * 256 + 10, ep.port)
    }

    @Test
    fun `parses EPSV response`() {
        val ep = FtpResponseParser.parseEpsv(
            "Entering Extended Passive Mode (|||54321|)",
            controlHost = "192.168.1.155"
        )
        assertEquals("192.168.1.155", ep.host)
        assertEquals(54321, ep.port)
    }

    @Test
    fun `parses SIZE replies`() {
        assertEquals(123456L, FtpResponseParser.parseSize(FtpReply(213, "123456")))
        assertNull(FtpResponseParser.parseSize(FtpReply(550, "File not found")))
    }

    @Test
    fun `resolves POSIX parent directories`() {
        assertEquals("/data/pkg", FtpClient.parentPosixPath("/data/pkg/000Robdux.pkg"))
        assertEquals("/data", FtpClient.parentPosixPath("/data/robdux-active-client"))
        assertEquals("/", FtpClient.parentPosixPath("/root.txt"))
    }
}
