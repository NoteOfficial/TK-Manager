package com.example.core

import com.github.junrar.Archive
import io.airlift.compress.zstd.ZstdInputStream
import org.apache.commons.compress.archivers.cpio.CpioArchiveInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.lz4.FramedLZ4CompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale

/**
 * Real multi-format archive engine supporting:
 * - 7Z (list, extract with optional password, create)
 * - TAR.GZ / TGZ, TAR.BZ2 / TBZ2, TAR.XZ / TXZ (extract)
 * - Single-stream GZ, BZ2, XZ (decompress)
 * - CPIO (list & extract)
 *
 * Enforces strict Zip-Slip canonical path validation on every extracted entry.
 */
object ExtraArchiveEngine {

    data class ExtraEntry(
        val name: String,
        val sizeBytes: Long,
        val isDirectory: Boolean
    )

    data class OpResult(
        val success: Boolean,
        val message: String,
        val outputPath: String = "",
        val count: Int = 0
    )

    private val SUPPORTED_EXTS = listOf(
        ".7z", ".rar", ".tar.gz", ".tgz", ".tar.bz2", ".tbz2", ".tar.xz", ".txz",
        ".tar.zst", ".tzst", ".tar.lz4", ".gz", ".bz2", ".xz", ".zst", ".lz4", ".cpio"
    )

    @JvmStatic
    fun isSupportedArchive(fileName: String): Boolean {
        val lower = fileName.lowercase(Locale.US)
        return SUPPORTED_EXTS.any { lower.endsWith(it) }
    }

    @Throws(IOException::class)
    private fun safeTarget(destDir: File, entryName: String): File {
        val clean = entryName.replace('\\', '/').trimStart('/')
        val out = File(destDir, clean)
        val baseCanonical = destDir.canonicalPath + File.separator
        val outCanonical = out.canonicalPath
        if (outCanonical != destDir.canonicalPath && !outCanonical.startsWith(baseCanonical)) {
            throw IOException("Blocked unsafe archive path (Zip-Slip): $entryName")
        }
        return out
    }

    @JvmStatic
    fun list7z(archivePath: String, password: String? = null): List<ExtraEntry> {
        val file = File(archivePath)
        if (!file.isFile) return emptyList()
        val builder = SevenZFile.builder().setFile(file)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        builder.get().use { sz ->
            val out = mutableListOf<ExtraEntry>()
            var entry: SevenZArchiveEntry? = sz.nextEntry
            while (entry != null) {
                out.add(ExtraEntry(entry.name, entry.size.coerceAtLeast(0L), entry.isDirectory))
                entry = sz.nextEntry
            }
            return out
        }
    }

    @JvmStatic
    fun extract7z(archivePath: String, destDirPath: String, password: String? = null): OpResult {
        val src = File(archivePath)
        val destDir = File(destDirPath)
        if (!src.isFile) return OpResult(false, "7Z archive not found.")
        destDir.mkdirs()
        return runCatching {
            val builder = SevenZFile.builder().setFile(src)
            if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
            var count = 0
            builder.get().use { sz ->
                val buf = ByteArray(65536)
                var entry: SevenZArchiveEntry? = sz.nextEntry
                while (entry != null) {
                    val out = safeTarget(destDir, entry.name)
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            BufferedOutputStream(fos, 65536).use { bos ->
                                while (true) {
                                    val r = sz.read(buf)
                                    if (r <= 0) break
                                    bos.write(buf, 0, r)
                                }
                            }
                        }
                        count++
                    }
                    entry = sz.nextEntry
                }
            }
            OpResult(true, "Extracted $count file(s) from ${src.name}", destDir.absolutePath, count)
        }.getOrElse { ex ->
            OpResult(false, "7Z extract failed: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    @JvmStatic
    fun create7z(sourcePaths: List<String>, outputPath: String): OpResult {
        if (sourcePaths.isEmpty()) return OpResult(false, "No source files selected.")
        val dest = File(outputPath)
        dest.parentFile?.mkdirs()
        return runCatching {
            var count = 0
            SevenZOutputFile(dest).use { szOut ->
                fun addRecursive(file: File, baseName: String) {
                    if (file.isDirectory) {
                        val children = file.listFiles() ?: return
                        for (c in children) {
                            addRecursive(c, "$baseName/${c.name}")
                        }
                    } else if (file.isFile) {
                        val entry = szOut.createArchiveEntry(file, baseName)
                        szOut.putArchiveEntry(entry)
                        FileInputStream(file).use { fis ->
                            val buf = ByteArray(65536)
                            while (true) {
                                val r = fis.read(buf)
                                if (r <= 0) break
                                szOut.write(buf, 0, r)
                            }
                        }
                        szOut.closeArchiveEntry()
                        count++
                    }
                }
                for (p in sourcePaths) {
                    val f = File(p)
                    if (f.exists()) addRecursive(f, f.name)
                }
            }
            OpResult(true, "Created ${dest.name} ($count file(s))", dest.absolutePath, count)
        }.getOrElse { ex ->
            dest.delete()
            OpResult(false, "7Z compress failed: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    @JvmStatic
    fun extractAny(archivePath: String, destDirPath: String, password: String? = null): OpResult {
        val src = File(archivePath)
        val lower = src.name.lowercase(Locale.US)
        val destDir = File(destDirPath)
        if (!src.isFile) return OpResult(false, "Archive not found.")
        destDir.mkdirs()

        return when {
            lower.endsWith(".7z") -> extract7z(archivePath, destDirPath, password)
            lower.endsWith(".rar") -> extractRar(src, destDir, password)
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                extractCompressedTar(src, destDir) { GzipCompressorInputStream(it) }
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ->
                extractCompressedTar(src, destDir) { BZip2CompressorInputStream(it) }
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") ->
                extractCompressedTar(src, destDir) { XZCompressorInputStream(it) }
            lower.endsWith(".tar.zst") || lower.endsWith(".tzst") ->
                extractCompressedTar(src, destDir) { ZstdInputStream(it) }
            lower.endsWith(".tar.lz4") ->
                extractCompressedTar(src, destDir) { FramedLZ4CompressorInputStream(it) }
            lower.endsWith(".cpio") -> extractCpio(src, destDir)
            lower.endsWith(".gz") ->
                extractSingleCompressed(src, destDir, src.name.dropLast(3).ifEmpty { "output" }) { GzipCompressorInputStream(it) }
            lower.endsWith(".bz2") ->
                extractSingleCompressed(src, destDir, src.name.dropLast(4).ifEmpty { "output" }) { BZip2CompressorInputStream(it) }
            lower.endsWith(".xz") ->
                extractSingleCompressed(src, destDir, src.name.dropLast(3).ifEmpty { "output" }) { XZCompressorInputStream(it) }
            lower.endsWith(".zst") ->
                extractSingleCompressed(src, destDir, src.name.dropLast(4).ifEmpty { "output" }) { ZstdInputStream(it) }
            lower.endsWith(".lz4") ->
                extractSingleCompressed(src, destDir, src.name.dropLast(4).ifEmpty { "output" }) { FramedLZ4CompressorInputStream(it) }
            else -> OpResult(false, "Unsupported archive format: ${src.name}")
        }
    }

    @JvmStatic
    internal fun detectRarVersion(file: File): Int {
        if (!file.isFile || file.length() < 8L) return 0
        val head = ByteArray(8)
        FileInputStream(file).use { it.read(head) }
        val isRarSig = head[0] == 0x52.toByte() && head[1] == 0x61.toByte() &&
            head[2] == 0x72.toByte() && head[3] == 0x21.toByte() &&
            head[4] == 0x1A.toByte() && head[5] == 0x07.toByte()
        if (!isRarSig) return 0
        return when {
            head[6] == 0x00.toByte() -> 4
            head[6] == 0x01.toByte() && head[7] == 0x00.toByte() -> 5
            else -> 0
        }
    }

    @JvmStatic
    fun listRar(archivePath: String, password: String? = null): List<ExtraEntry> {
        val src = File(archivePath)
        if (!src.isFile) return emptyList()
        if (detectRarVersion(src) == 5) {
            throw IOException("RAR5 archive detected. Pure-Java reader supports RAR4; RAR5 requires native unrar.")
        }
        val archive = if (password.isNullOrEmpty()) Archive(src) else Archive(src, password)
        archive.use { a ->
            return a.fileHeaders.map { fh ->
                ExtraEntry(fh.fileName.replace('\\', '/'), fh.fullUnpackSize.coerceAtLeast(0L), fh.isDirectory)
            }
        }
    }

    private fun extractRar(src: File, destDir: File, password: String?): OpResult {
        if (detectRarVersion(src) == 5) {
            return OpResult(false, "RAR5 archive detected. Pure-Java reader supports RAR4; RAR5 requires native unrar.")
        }
        return runCatching {
            var count = 0
            val archive = if (password.isNullOrEmpty()) Archive(src) else Archive(src, password)
            archive.use { a ->
                var fh = a.nextFileHeader()
                while (fh != null) {
                    val out = safeTarget(destDir, fh.fileName)
                    if (fh.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            a.extractFile(fh, fos)
                        }
                        count++
                    }
                    fh = a.nextFileHeader()
                }
            }
            OpResult(true, "Extracted $count file(s) from ${src.name}", destDir.absolutePath, count)
        }.getOrElse { ex ->
            val msg = ex.message ?: ex.javaClass.simpleName
            val hint = if (msg.contains("RAR5", ignoreCase = true) || msg.contains("signature", ignoreCase = true)) {
                " (RAR4 supported; RAR5/encrypted archives require native unrar)"
            } else ""
            OpResult(false, "RAR extract failed: $msg$hint")
        }
    }

    private fun extractCompressedTar(
        src: File,
        destDir: File,
        wrapper: (InputStream) -> InputStream
    ): OpResult = runCatching {
        var count = 0
        FileInputStream(src).use { fis ->
            BufferedInputStream(fis, 65536).use { bis ->
                wrapper(bis).use { comp ->
                    TarArchiveInputStream(comp).use { tar ->
                        val buf = ByteArray(65536)
                        while (true) {
                            val entry = tar.nextEntry ?: break
                            val out = safeTarget(destDir, entry.name)
                            if (entry.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { fos ->
                                    while (true) {
                                        val r = tar.read(buf)
                                        if (r <= 0) break
                                        fos.write(buf, 0, r)
                                    }
                                }
                                count++
                            }
                        }
                    }
                }
            }
        }
        OpResult(true, "Extracted $count file(s) from ${src.name}", destDir.absolutePath, count)
    }.getOrElse { ex ->
        OpResult(false, "TAR stream extract failed: ${ex.message ?: ex.javaClass.simpleName}")
    }

    private fun extractSingleCompressed(
        src: File,
        destDir: File,
        outName: String,
        wrapper: (InputStream) -> InputStream
    ): OpResult = runCatching {
        val outFile = safeTarget(destDir, outName)
        outFile.parentFile?.mkdirs()
        FileInputStream(src).use { fis ->
            BufferedInputStream(fis, 65536).use { bis ->
                wrapper(bis).use { comp ->
                    FileOutputStream(outFile).use { fos ->
                        comp.copyTo(fos, 65536)
                    }
                }
            }
        }
        OpResult(true, "Decompressed ${outFile.name}", outFile.absolutePath, 1)
    }.getOrElse { ex ->
        OpResult(false, "Decompress failed: ${ex.message ?: ex.javaClass.simpleName}")
    }

    private fun extractCpio(src: File, destDir: File): OpResult = runCatching {
        var count = 0
        FileInputStream(src).use { fis ->
            CpioArchiveInputStream(BufferedInputStream(fis, 65536)).use { cpio ->
                val buf = ByteArray(65536)
                while (true) {
                    val entry = cpio.nextEntry ?: break
                    val out = safeTarget(destDir, entry.name)
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            while (true) {
                                val r = cpio.read(buf)
                                if (r <= 0) break
                                fos.write(buf, 0, r)
                            }
                        }
                        count++
                    }
                }
            }
        }
        OpResult(true, "Extracted $count file(s) from ${src.name}", destDir.absolutePath, count)
    }.getOrElse { ex ->
        OpResult(false, "CPIO extract failed: ${ex.message ?: ex.javaClass.simpleName}")
    }
}
