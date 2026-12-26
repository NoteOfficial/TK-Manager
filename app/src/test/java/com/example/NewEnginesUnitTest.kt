package com.example

import com.example.core.ExtraArchiveEngine
import com.example.core.NetworkStorageEngine
import com.example.core.PayloadBinInspector
import com.example.core.SmaliToJavaDecompiler
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.lz4.FramedLZ4CompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPOutputStream

class NewEnginesUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `7z create list and extract round trip works cleanly`() {
        val srcDir = tempFolder.newFolder("sz_src")
        val f1 = File(srcDir, "readme.txt").apply { writeText("Hello 7Z Archive!") }
        val f2 = File(srcDir, "bangla.txt").apply { writeText("বাংলা ফাইল পরীক্ষা", StandardCharsets.UTF_8) }

        val archive = File(tempFolder.root, "bundle.7z")
        val createRes = ExtraArchiveEngine.create7z(listOf(f1.absolutePath, f2.absolutePath), archive.absolutePath)
        assertTrue(createRes.message, createRes.success)
        assertTrue(archive.isFile && archive.length() > 0L)

        val entries = ExtraArchiveEngine.list7z(archive.absolutePath)
        assertEquals(2, entries.size)
        assertTrue(entries.any { it.name == "readme.txt" })
        assertTrue(entries.any { it.name == "bangla.txt" })

        val outDir = tempFolder.newFolder("sz_out")
        val extRes = ExtraArchiveEngine.extractAny(archive.absolutePath, outDir.absolutePath)
        assertTrue(extRes.message, extRes.success)
        assertEquals("Hello 7Z Archive!", File(outDir, "readme.txt").readText())
        assertEquals("বাংলা ফাইল পরীক্ষা", File(outDir, "bangla.txt").readText(StandardCharsets.UTF_8))
    }

    @Test
    fun `gzip bzip2 and xz streams decompress cleanly`() {
        val payload = "ApkSplit multi-format stream test 12345"

        val gz = File(tempFolder.root, "sample.txt.gz")
        GZIPOutputStream(FileOutputStream(gz)).use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
        val gzOut = tempFolder.newFolder("gz_out")
        val gzRes = ExtraArchiveEngine.extractAny(gz.absolutePath, gzOut.absolutePath)
        assertTrue(gzRes.message, gzRes.success)
        assertEquals(payload, File(gzOut, "sample.txt").readText())

        val bz2 = File(tempFolder.root, "sample.txt.bz2")
        BZip2CompressorOutputStream(FileOutputStream(bz2)).use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
        val bzOut = tempFolder.newFolder("bz_out")
        val bzRes = ExtraArchiveEngine.extractAny(bz2.absolutePath, bzOut.absolutePath)
        assertTrue(bzRes.message, bzRes.success)
        assertEquals(payload, File(bzOut, "sample.txt").readText())

        val xz = File(tempFolder.root, "sample.txt.xz")
        XZCompressorOutputStream(FileOutputStream(xz)).use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
        val xzOut = tempFolder.newFolder("xz_out")
        val xzRes = ExtraArchiveEngine.extractAny(xz.absolutePath, xzOut.absolutePath)
        assertTrue(xzRes.message, xzRes.success)
        assertEquals(payload, File(xzOut, "sample.txt").readText())
    }

    @Test
    fun `smali to java decompiler parses class fields methods and opcodes`() {
        val smali = """
            .class public Lcom/demo/Hello;
            .super Ljava/lang/Object;
            .field private static count:I = 0x1
            .method public static greet(Ljava/lang/String;)V
                .locals 1
                const-string v0, "Hi"
                if-eqz p1, :cond_end
                invoke-virtual {p1}, Ljava/lang/String;->length()I
                move-result v0
                :cond_end
                return-void
            .end method
        """.trimIndent()
        val java = SmaliToJavaDecompiler.decompile(smali)
        assertTrue(java.contains("package com.demo;"))
        assertTrue(java.contains("public class Hello"))
        assertTrue(java.contains("private static int count = 0x1;"))
        assertTrue(java.contains("public static void greet(String p1)"))
        assertTrue(java.contains("v0 = \"Hi\";"))
        assertTrue(java.contains("if (p1 == 0) goto :cond_end;"))
        assertTrue("Expected folded invoke+move-result: $java", java.contains("v0 = p1.length();"))
        assertTrue(java.contains("return;"))
    }

    @Test
    fun `smali decompiler handles imports arithmetic arrays and catch directives`() {
        val smali = """
            .class public Lcom/demo/Calc;
            .super Ljava/lang/Object;
            .method public compute(II)[I
                .locals 2
                .catch Ljava/io/IOException; {:try_start_0 .. :try_end_0} :catch_0
                add-int v0, p1, p2
                shl-int/2addr v0, 0x1
                new-array v1, v0, [I
                array-length v0, v1
                aput v0, v1, p1
                return v1
            .end method
        """.trimIndent()
        val java = SmaliToJavaDecompiler.decompile(smali)
        assertTrue(java.contains("import java.io.IOException;"))
        assertTrue(java.contains("// catch (IOException)"))
        assertTrue(java.contains("v0 = p1 + p2;"))
        assertTrue(java.contains("v0 <<= 0x1;"))
        assertTrue(java.contains("v1 = new int[v0];"))
        assertTrue(java.contains("v0 = v1.length;"))
        assertTrue(java.contains("v1[p1] = v0;"))
    }

    @Test
    fun `network storage parsers handle webdav xml ftp pasv and ftp list lines`() {
        val webdavXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/files/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/files/docs/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/files/app.apk</D:href>
                <D:propstat><D:prop><D:resourcetype/><D:getcontentlength>4096</D:getcontentlength></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()
        val davEntries = NetworkStorageEngine.parseWebDavPropfindXml(webdavXml, "/files")
        assertEquals(2, davEntries.size)
        assertTrue(davEntries[0].isDirectory && davEntries[0].name == "docs")
        assertFalse(davEntries[1].isDirectory)
        assertEquals("app.apk", davEntries[1].name)
        assertEquals(4096L, davEntries[1].sizeBytes)

        val (ip, port) = NetworkStorageEngine.parsePasvEndpoint("227 Entering Passive Mode (192,168,1,50,195,149).")
        assertEquals("192.168.1.50", ip)
        assertEquals(195 * 256 + 149, port)

        val dirEntry = NetworkStorageEngine.parseFtpListLine("drwxr-xr-x 2 user group 4096 Dec 25 10:00 Downloads", "/")
        assertNotNull(dirEntry)
        assertTrue(dirEntry!!.isDirectory)
        assertEquals("Downloads", dirEntry.name)

        val fileEntry = NetworkStorageEngine.parseFtpListLine("-rw-r--r-- 1 user group 2048 Dec 25 10:00 notes.txt", "/Downloads")
        assertNotNull(fileEntry)
        assertFalse(fileEntry!!.isDirectory)
        assertEquals("/Downloads/notes.txt", fileEntry.fullPath)
        assertEquals(2048L, fileEntry.sizeBytes)
    }

    @Test
    fun `shizuku protected directory parser sorts directories before files`() {
        val raw = """
            .
            ..
            config.json
            com.example.alpha/
            com.example.beta/
            notes.txt
        """.trimIndent()
        val parsed = com.example.core.ShizukuEngine.parseLsEntries(raw)
        assertEquals(4, parsed.size)
        assertEquals("com.example.alpha" to true, parsed[0])
        assertEquals("com.example.beta" to true, parsed[1])
        assertEquals("config.json" to false, parsed[2])
        assertEquals("notes.txt" to false, parsed[3])
    }

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7FL).toInt())
    }

    private fun writeBytesField(out: ByteArrayOutputStream, fieldNum: Int, payload: ByteArray) {
        writeVarint(out, ((fieldNum shl 3) or 2).toLong())
        writeVarint(out, payload.size.toLong())
        out.write(payload)
    }

    private fun writeVarintField(out: ByteArrayOutputStream, fieldNum: Int, value: Long) {
        writeVarint(out, (fieldNum shl 3).toLong())
        writeVarint(out, value)
    }

    private fun encodeExtent(startBlock: Long, numBlocks: Long): ByteArray = ByteArrayOutputStream().apply {
        writeVarintField(this, 1, startBlock)
        writeVarintField(this, 2, numBlocks)
    }.toByteArray()

    private fun encodeOp(type: Int, dataOffset: Long, dataLength: Long, startBlock: Long, numBlocks: Long): ByteArray =
        ByteArrayOutputStream().apply {
            writeVarintField(this, 1, type.toLong())
            if (dataLength > 0L) {
                writeVarintField(this, 2, dataOffset)
                writeVarintField(this, 3, dataLength)
            }
            writeBytesField(this, 6, encodeExtent(startBlock, numBlocks))
        }.toByteArray()

    @Test
    fun `payload bin inspector parses real AOSP protobuf and extracts REPLACE BZ2 and ZERO partitions`() {
        val blockSize = 512
        val rawBlock = ByteArray(blockSize) { ((it * 7) and 0xFF).toByte() }
        val bzPayloadBytes = "AOSP_BZ2_PAYLOAD_BLOCK".repeat(30).toByteArray(StandardCharsets.UTF_8)
            .copyOf(blockSize)
        val bzCompressed = ByteArrayOutputStream().also { baos ->
            BZip2CompressorOutputStream(baos).use { it.write(bzPayloadBytes) }
        }.toByteArray()

        val dataBlob = ByteArrayOutputStream()
        val bootOffset = dataBlob.size().toLong()
        dataBlob.write(rawBlock)
        val dtboOffset = dataBlob.size().toLong()
        dataBlob.write(bzCompressed)

        val bootUpdate = ByteArrayOutputStream().apply {
            writeBytesField(this, 1, "boot".toByteArray(StandardCharsets.UTF_8))
            val info = ByteArrayOutputStream().apply { writeVarintField(this, 1, (blockSize * 2).toLong()) }.toByteArray()
            writeBytesField(this, 7, info)
            writeBytesField(this, 8, encodeOp(0, bootOffset, rawBlock.size.toLong(), 0L, 1L)) // REPLACE
            writeBytesField(this, 8, encodeOp(6, 0L, 0L, 1L, 1L)) // ZERO
        }.toByteArray()

        val dtboUpdate = ByteArrayOutputStream().apply {
            writeBytesField(this, 1, "dtbo".toByteArray(StandardCharsets.UTF_8))
            val info = ByteArrayOutputStream().apply { writeVarintField(this, 1, blockSize.toLong()) }.toByteArray()
            writeBytesField(this, 7, info)
            writeBytesField(this, 8, encodeOp(1, dtboOffset, bzCompressed.size.toLong(), 0L, 1L)) // REPLACE_BZ
        }.toByteArray()

        val manifestBytes = ByteArrayOutputStream().apply {
            writeVarintField(this, 3, blockSize.toLong()) // block_size
            writeBytesField(this, 13, bootUpdate)
            writeBytesField(this, 13, dtboUpdate)
        }.toByteArray()

        val header = ByteBuffer.allocate(24).order(ByteOrder.BIG_ENDIAN).apply {
            put("CrAU".toByteArray(StandardCharsets.US_ASCII))
            putLong(2L)
            putLong(manifestBytes.size.toLong())
            putInt(0) // metadata sig size = 0
        }.array()

        val payloadFile = File(tempFolder.root, "payload.bin")
        payloadFile.writeBytes(header + manifestBytes + dataBlob.toByteArray())

        assertTrue(PayloadBinInspector.isPayloadBin("payload.bin"))
        val summary = PayloadBinInspector.inspect(payloadFile.absolutePath)
        assertTrue(summary.message, summary.valid)
        assertEquals(2L, summary.formatVersion)
        assertEquals(blockSize, summary.blockSize)
        assertEquals(listOf("boot", "dtbo"), summary.partitions)
        assertTrue(summary.partitionEntries.all { it.isFullExtractable })

        val outDir = tempFolder.newFolder("ota_out")
        val bootRes = PayloadBinInspector.extractPartition(payloadFile.absolutePath, "boot", outDir.absolutePath)
        assertTrue(bootRes.message, bootRes.success)
        val bootBytes = File(outDir, "boot.img").readBytes()
        assertEquals(blockSize * 2, bootBytes.size)
        assertTrue(bootBytes.copyOfRange(0, blockSize).contentEquals(rawBlock))
        assertTrue(bootBytes.copyOfRange(blockSize, blockSize * 2).all { it == 0.toByte() })

        val dtboRes = PayloadBinInspector.extractPartition(payloadFile.absolutePath, "dtbo", outDir.absolutePath)
        assertTrue(dtboRes.message, dtboRes.success)
        assertTrue(File(outDir, "dtbo.img").readBytes().contentEquals(bzPayloadBytes))

        val badFile = File(tempFolder.root, "bad.bin").apply {
            writeBytes("NOPE01234567890123456789".toByteArray(StandardCharsets.US_ASCII))
        }
        assertFalse(PayloadBinInspector.inspect(badFile.absolutePath).valid)
    }

    @Test
    fun `lz4 stream decompresses and rar magic detection distinguishes RAR4 vs RAR5`() {
        assertTrue(ExtraArchiveEngine.isSupportedArchive("dump.rar"))
        assertTrue(ExtraArchiveEngine.isSupportedArchive("backup.zst"))
        assertTrue(ExtraArchiveEngine.isSupportedArchive("rootfs.tar.zst"))
        assertTrue(ExtraArchiveEngine.isSupportedArchive("kernel.lz4"))
        assertTrue(ExtraArchiveEngine.isSupportedArchive("system.tar.lz4"))

        val rar4 = File(tempFolder.root, "a.rar").apply {
            writeBytes(byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00, 0x00))
        }
        val rar5 = File(tempFolder.root, "b.rar").apply {
            writeBytes(byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00))
        }
        assertEquals(4, ExtraArchiveEngine.detectRarVersion(rar4))
        assertEquals(5, ExtraArchiveEngine.detectRarVersion(rar5))
        val rar5Res = ExtraArchiveEngine.extractAny(rar5.absolutePath, tempFolder.newFolder("rar5_out").absolutePath)
        assertFalse(rar5Res.success)
        assertTrue(rar5Res.message.contains("RAR5"))

        val content = "Framed LZ4 round-trip payload for ApkSplit dev!"
        val lz4File = File(tempFolder.root, "note.txt.lz4")
        FramedLZ4CompressorOutputStream(FileOutputStream(lz4File)).use {
            it.write(content.toByteArray(StandardCharsets.UTF_8))
        }
        val outDir = tempFolder.newFolder("lz4_out")
        val res = ExtraArchiveEngine.extractAny(lz4File.absolutePath, outDir.absolutePath)
        assertTrue(res.message, res.success)
        assertEquals(content, File(outDir, "note.txt").readText(StandardCharsets.UTF_8))

        assertEquals(445, NetworkStorageEngine.Protocol.SMB.defaultPort)
    }

    @Test
    fun `security guards enforce PBKDF2 pin verification https webdav and ftp crlf rejection`() {
        val salt = ByteArray(16) { (it + 3).toByte() }
        val hash = com.example.security.AppLockGuard.hashPin("482910", salt)
        assertTrue(com.example.security.AppLockGuard.verifyPinHash("482910", hash))
        assertFalse(com.example.security.AppLockGuard.verifyPinHash("482911", hash))
        assertFalse(com.example.security.AppLockGuard.verifyPinHash("482910", "10:bad:bad"))

        val httpProf = NetworkStorageEngine.ConnectionProfile(
            name = "Insecure",
            protocol = NetworkStorageEngine.Protocol.WEBDAV,
            host = "http://example.com/dav",
            username = "u",
            password = "p"
        )
        val httpBlocked = runCatching { NetworkStorageEngine.buildWebDavUrl(httpProf, "/") }.exceptionOrNull()
        assertTrue(httpBlocked is SecurityException)

        val crlfBlocked = runCatching { NetworkStorageEngine.sanitizeFtpArg("admin\r\nDELE secret") }.exceptionOrNull()
        assertTrue(crlfBlocked is SecurityException)
    }

    @Test
    fun `webdav path encoding and ftp pasv validation catch malformed inputs`() {
        val httpsProf = NetworkStorageEngine.ConnectionProfile(
            name = "Secure DAV",
            protocol = NetworkStorageEngine.Protocol.WEBDAV,
            host = "https://nas.local/dav",
            username = "u",
            password = "p"
        )
        val encoded = NetworkStorageEngine.buildWebDavUrl(httpsProf, "/my folder/test apk.apk").toString()
        assertEquals("https://nas.local/dav/my%20folder/test%20apk.apk", encoded)

        val badOctet = runCatching {
            NetworkStorageEngine.parsePasvEndpoint("227 Entering Passive Mode (999,0,0,1,10,20).")
        }.exceptionOrNull()
        assertNotNull(badOctet)

        val badNumber = runCatching {
            NetworkStorageEngine.parsePasvEndpoint("227 Entering Passive Mode (192,168,1,x,10,20).")
        }.exceptionOrNull()
        assertNotNull(badNumber)

        val allWsFolders = com.example.core.WorkspaceStorageEngine.REQUIRED_SUBFOLDERS.toList()
        assertEquals(11, allWsFolders.size)
        assertTrue(allWsFolders.containsAll(listOf(".recycle", "apks", "Merged", "Compressed", "Signed", "Extracted", "Projects", "keys", "keystore", "injectionSchemes", "Temp")))
    }
}
