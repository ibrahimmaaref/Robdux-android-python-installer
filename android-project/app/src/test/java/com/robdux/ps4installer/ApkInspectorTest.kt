package com.robdux.ps4installer

import com.robdux.ps4installer.data.ApkInspector
import com.robdux.ps4installer.data.ClientSettingsFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ApkInspectorTest {

    @Test
    fun `detects most frequent embedded engine version across chunk boundaries`() {
        val baos = ByteArrayOutputStream()
        baos.write(ByteArray(120) { 0x41 })
        // Put minority version once
        baos.write("\u00002.600.0.1000\u0000".toByteArray(Charsets.ISO_8859_1))
        baos.write(ByteArray(10))
        // Put majority version split across small chunkSize=64 boundary
        baos.write("\u00002.749.0.1427\u0000".toByteArray(Charsets.ISO_8859_1))
        baos.write(ByteArray(40))
        baos.write("\u00002.749.0.1427\u0000".toByteArray(Charsets.ISO_8859_1))
        baos.write(ByteArray(30) { 0x42 })

        val result = ApkInspector.scanEngineLibrary(
            input = ByteArrayInputStream(baos.toByteArray()),
            chunkSize = 64
        )
        assertEquals("2.749.0.1427", result.engineVersion)
        assertEquals(baos.size().toLong(), result.byteCount)
        assertEquals(64, result.sha256.length)
    }

    @Test
    fun `generates exact python-compatible client token`() {
        assertEquals("roblox-2_749_0_1427", ApkInspector.makeClientToken("2.749.0.1427"))
    }

    @Test
    fun `rejects unsafe archive paths`() {
        assertTrue(ApkInspector.isSafeArchivePath("assets/content/textures/a.png"))
        assertFalse(ApkInspector.isSafeArchivePath("assets/../evil.so"))
        assertFalse(ApkInspector.isSafeArchivePath("../outside"))
    }

    @Test
    fun `validates full apk structure and detects engine version`() {
        val tempApk = File.createTempFile("robdux-test-", ".apk")
        try {
            ZipOutputStream(tempApk.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("lib/x86_64/libroblox.so"))
                zos.write("junk\u00002.749.0.1427\u0000junk".toByteArray(Charsets.ISO_8859_1))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("assets/ssl/cacert.pem"))
                zos.write("cert".toByteArray())
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("assets/content/fonts/font.ttf"))
                zos.write("font".toByteArray())
                zos.closeEntry()
            }

            val inspected = ApkInspector.inspectApkFile(tempApk)
            assertEquals("2.749.0.1427", inspected.engineVersion)
            assertEquals("roblox-2_749_0_1427", inspected.token)
            assertEquals(2, inspected.assetCount)
            assertEquals("/data/robdux/clients/roblox-2_749_0_1427", inspected.bundleRoot)
            assertEquals("2.749.0.1427 8192 android\n", inspected.identityDiagnostic)
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun `validates client settings json`() {
        assertTrue(ClientSettingsFetcher.validateSettingsJson("""{"applicationSettings":{"FFlagTest":"True"}}""".toByteArray()))
        assertFalse(ClientSettingsFetcher.validateSettingsJson("""{"other":123}""".toByteArray()))
        assertFalse(ClientSettingsFetcher.validateSettingsJson("""{"applicationSettings":"invalid"}""".toByteArray()))
    }
}
