package com.example.core

import io.airlift.compress.zstd.ZstdInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Real Android OTA `payload.bin` header, protobuf DeltaArchiveManifest parser,
 * and full-OTA partition extractor.
 *
 * Official AOSP CrAU binary format:
 * [0..3]   magic = "CrAU"
 * [4..11]  file_format_version (uint64 BE, typically 2)
 * [12..19] manifest_size (uint64 BE)
 * [20..23] metadata_signature_size (uint32 BE, present when version >= 2)
 * [24 .. 24+manifest_size)           DeltaArchiveManifest protobuf
 * [24+manifest_size .. +sig_size)    Signatures protobuf
 * [dataOffset .. EOF)                Concatenated InstallOperation blobs
 *
 * Supported extraction ops: REPLACE (0), REPLACE_BZ (1), ZERO (6), DISCARD (7),
 * REPLACE_XZ (8), ZSTD (14). Incremental delta ops (SOURCE_COPY / BSDIFF / etc.)
 * are reported cleanly without corrupting output.
 */
object PayloadBinInspector {

    data class Extent(val startBlock: Long, val numBlocks: Long)

    data class InstallOp(
        val type: Int,
        val dataOffset: Long,
        val dataLength: Long,
        val dstExtents: List<Extent>
    )

    data class PartitionEntry(
        val name: String,
        val estimatedSizeBytes: Long,
        val opCount: Int,
        val isFullExtractable: Boolean,
        val operations: List<InstallOp>
    )

    data class PayloadSummary(
        val valid: Boolean,
        val fileName: String,
        val fileSizeBytes: Long,
        val formatVersion: Long,
        val manifestSizeBytes: Long,
        val metadataSigSizeBytes: Long,
        val blockSize: Int = 4096,
        val dataOffset: Long = 0L,
        val partitions: List<String> = emptyList(),
        val partitionEntries: List<PartitionEntry> = emptyList(),
        val message: String
    )

    data class ExtractResult(
        val success: Boolean,
        val outputPath: String = "",
        val bytesWritten: Long = 0L,
        val message: String
    )

    private const val OP_REPLACE = 0
    private const val OP_REPLACE_BZ = 1
    private const val OP_ZERO = 6
    private const val OP_DISCARD = 7
    private const val OP_REPLACE_XZ = 8
    private const val OP_ZSTD = 14

    private val SUPPORTED_OPS = setOf(OP_REPLACE, OP_REPLACE_BZ, OP_ZERO, OP_DISCARD, OP_REPLACE_XZ, OP_ZSTD)
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9._-]")

    @JvmStatic
    fun isPayloadBin(fileName: String): Boolean =
        fileName.equals("payload.bin", ignoreCase = true)

    @JvmStatic
    fun inspect(filePath: String): PayloadSummary {
        val file = File(filePath)
        if (!file.isFile || file.length() < 24L) {
            return PayloadSummary(false, file.name, file.length(), 0L, 0L, 0L, message = "File missing or smaller than CrAU header (24 bytes).")
        }
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(24)
                raf.readFully(header)
                val magic = String(header, 0, 4, StandardCharsets.US_ASCII)
                if (magic != "CrAU") {
                    return PayloadSummary(false, file.name, file.length(), 0L, 0L, 0L, message = "Not an Android OTA payload.bin (magic='$magic', expected 'CrAU').")
                }
                val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
                val version = bb.getLong(4)
                val manifestSize = bb.getLong(12)
                val sigSize = if (version >= 2L) bb.getInt(20).toLong() and 0xFFFFFFFFL else 0L
                val manifestOffset = if (version >= 2L) 24L else 20L
                val dataOffset = manifestOffset + manifestSize.coerceAtLeast(0L) + sigSize
                val readSize = manifestSize.coerceAtMost(16L * 1024L * 1024L).coerceAtLeast(0L).toInt()

                val parsedManifest = if (readSize > 0 && manifestOffset + readSize <= file.length()) {
                    val mBytes = ByteArray(readSize)
                    raf.seek(manifestOffset)
                    raf.readFully(mBytes)
                    parseManifest(mBytes)
                } else ParsedManifest(4096, emptyList())

                val names = parsedManifest.partitions.map { it.name }
                PayloadSummary(
                    valid = true,
                    fileName = file.name,
                    fileSizeBytes = file.length(),
                    formatVersion = version,
                    manifestSizeBytes = manifestSize,
                    metadataSigSizeBytes = sigSize,
                    blockSize = parsedManifest.blockSize,
                    dataOffset = dataOffset,
                    partitions = names,
                    partitionEntries = parsedManifest.partitions,
                    message = "Valid CrAU v$version OTA payload • Block ${parsedManifest.blockSize} B • ${names.size} partition(s)."
                )
            }
        }.getOrElse { ex ->
            PayloadSummary(false, file.name, file.length(), 0L, 0L, 0L, message = "Payload inspect failed: ${ex.message}")
        }
    }

    @JvmStatic
    fun extractPartition(
        payloadPath: String,
        partitionName: String,
        destDirPath: String
    ): ExtractResult {
        val summary = inspect(payloadPath)
        if (!summary.valid) return ExtractResult(false, message = summary.message)
        val entry = summary.partitionEntries.firstOrNull { it.name == partitionName }
            ?: return ExtractResult(false, message = "Partition '$partitionName' not found in payload manifest.")
        if (!entry.isFullExtractable) {
            return ExtractResult(
                false,
                message = "Partition '${entry.name}' uses incremental delta operations; full-OTA payload required."
            )
        }
        val destDir = File(destDirPath).apply { mkdirs() }
        val safeName = entry.name.replace(SAFE_NAME_REGEX, "_").ifBlank { "partition" }
        val outFile = File(destDir, "$safeName.img")
        val baseCanonical = destDir.canonicalPath + File.separator
        if (!outFile.canonicalPath.startsWith(baseCanonical)) {
            return ExtractResult(false, message = "Blocked unsafe output path.")
        }

        val blockSize = summary.blockSize.toLong().coerceAtLeast(512L)
        return runCatching {
            var writtenTotal = 0L
            RandomAccessFile(payloadPath, "r").use { src ->
                RandomAccessFile(outFile, "rw").use { dst ->
                    dst.setLength(0L)
                    if (entry.estimatedSizeBytes > 0L) {
                        dst.setLength(entry.estimatedSizeBytes)
                    }
                    val zeroChunk = ByteArray(blockSize.coerceAtMost(65536L).toInt())
                    for (op in entry.operations) {
                        val rawData = when (op.type) {
                            OP_ZERO, OP_DISCARD -> null
                            OP_REPLACE -> readBlob(src, summary.dataOffset + op.dataOffset, op.dataLength)
                            OP_REPLACE_BZ -> readBlob(src, summary.dataOffset + op.dataOffset, op.dataLength).let { blob ->
                                BZip2CompressorInputStream(ByteArrayInputStream(blob)).use { readBoundedBytes(it) }
                            }
                            OP_REPLACE_XZ -> readBlob(src, summary.dataOffset + op.dataOffset, op.dataLength).let { blob ->
                                XZCompressorInputStream(ByteArrayInputStream(blob)).use { readBoundedBytes(it) }
                            }
                            OP_ZSTD -> readBlob(src, summary.dataOffset + op.dataOffset, op.dataLength).let { blob ->
                                ZstdInputStream(ByteArrayInputStream(blob)).use { readBoundedBytes(it) }
                            }
                            else -> return ExtractResult(false, message = "Unsupported op type ${op.type} in ${entry.name}.")
                        }

                        var dataPos = 0
                        for (ext in op.dstExtents) {
                            val startByte = ext.startBlock * blockSize
                            var remaining = ext.numBlocks * blockSize
                            dst.seek(startByte)
                            if (rawData == null) {
                                while (remaining > 0L) {
                                    val w = remaining.coerceAtMost(zeroChunk.size.toLong()).toInt()
                                    dst.write(zeroChunk, 0, w)
                                    remaining -= w
                                    writtenTotal += w
                                }
                            } else {
                                while (remaining > 0L && dataPos < rawData.size) {
                                    val w = remaining.coerceAtMost((rawData.size - dataPos).toLong()).toInt()
                                    dst.write(rawData, dataPos, w)
                                    dataPos += w
                                    remaining -= w
                                    writtenTotal += w
                                }
                            }
                        }
                    }
                    if (entry.estimatedSizeBytes > 0L && dst.length() > entry.estimatedSizeBytes) {
                        dst.setLength(entry.estimatedSizeBytes)
                    }
                }
            }
            ExtractResult(
                true,
                outputPath = outFile.absolutePath,
                bytesWritten = outFile.length(),
                message = "Extracted ${outFile.name} (${outFile.length()} B)"
            )
        }.getOrElse { ex ->
            outFile.delete()
            ExtractResult(false, message = "Extract failed for ${entry.name}: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    private fun readBlob(raf: RandomAccessFile, offset: Long, length: Long): ByteArray {
        require(length >= 0L && length <= 256L * 1024L * 1024L) { "Invalid blob length: $length" }
        val buf = ByteArray(length.toInt())
        if (buf.isNotEmpty()) {
            raf.seek(offset)
            raf.readFully(buf)
        }
        return buf
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int = 128 * 1024 * 1024): ByteArray {
        val baos = java.io.ByteArrayOutputStream()
        val buf = ByteArray(65536)
        var total = 0
        while (true) {
            val r = input.read(buf)
            if (r <= 0) break
            total += r
            if (total > maxBytes) {
                throw IllegalStateException("Decompressed OTA operation exceeded ${maxBytes / (1024 * 1024)} MB safety limit.")
            }
            baos.write(buf, 0, r)
        }
        return baos.toByteArray()
    }

    // -------------------------------------------------------------------------
    // Pure-Kotlin Protobuf Wire-Format Decoder for AOSP DeltaArchiveManifest
    // -------------------------------------------------------------------------

    internal data class ParsedManifest(val blockSize: Int, val partitions: List<PartitionEntry>)

    private class ProtoReader(private val data: ByteArray, private val end: Int = data.size) {
        var pos: Int = 0
        fun hasMore(): Boolean = pos < end
        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (pos < end && shift < 64) {
                val b = data[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
            }
            return result
        }
        fun readBytes(len: Int): ByteArray {
            val safe = len.coerceAtLeast(0).coerceAtMost(end - pos)
            val slice = data.copyOfRange(pos, pos + safe)
            pos += safe
            return slice
        }
        fun skip(wireType: Int) {
            when (wireType) {
                0 -> readVarint()
                1 -> pos = (pos + 8).coerceAtMost(end)
                2 -> {
                    val len = readVarint().toInt().coerceAtLeast(0)
                    pos = (pos + len).coerceAtMost(end)
                }
                5 -> pos = (pos + 4).coerceAtMost(end)
                else -> pos = end
            }
        }
    }

    internal fun parseManifest(manifestBytes: ByteArray): ParsedManifest {
        val reader = ProtoReader(manifestBytes)
        var blockSize = 4096
        val partitions = mutableListOf<PartitionEntry>()
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 3 && wire == 0 -> {
                    val bs = reader.readVarint().toInt()
                    if (bs in 512..1048576) blockSize = bs
                }
                field == 13 && wire == 2 -> {
                    val len = reader.readVarint().toInt()
                    val sub = reader.readBytes(len)
                    parsePartitionUpdate(sub, blockSize)?.let { partitions.add(it) }
                }
                else -> reader.skip(wire)
            }
        }
        return ParsedManifest(blockSize, partitions)
    }

    private fun parsePartitionUpdate(bytes: ByteArray, blockSize: Int): PartitionEntry? {
        val r = ProtoReader(bytes)
        var name = ""
        var sizeBytes = 0L
        val ops = mutableListOf<InstallOp>()
        while (r.hasMore()) {
            val tag = r.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == 2 -> {
                    val len = r.readVarint().toInt()
                    name = String(r.readBytes(len), StandardCharsets.UTF_8)
                }
                field == 7 && wire == 2 -> {
                    val len = r.readVarint().toInt()
                    sizeBytes = parsePartitionInfoSize(r.readBytes(len))
                }
                field == 8 && wire == 2 -> {
                    val len = r.readVarint().toInt()
                    ops.add(parseInstallOp(r.readBytes(len)))
                }
                else -> r.skip(wire)
            }
        }
        if (name.isBlank()) return null
        val estimated = if (sizeBytes > 0L) sizeBytes else {
            val maxEndBlock = ops.flatMap { it.dstExtents }.maxOfOrNull { it.startBlock + it.numBlocks } ?: 0L
            maxEndBlock * blockSize.toLong()
        }
        val extractable = ops.isNotEmpty() && ops.all { it.type in SUPPORTED_OPS }
        return PartitionEntry(
            name = name,
            estimatedSizeBytes = estimated,
            opCount = ops.size,
            isFullExtractable = extractable,
            operations = ops
        )
    }

    private fun parsePartitionInfoSize(bytes: ByteArray): Long {
        val r = ProtoReader(bytes)
        var size = 0L
        while (r.hasMore()) {
            val tag = r.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            if (field == 1 && wire == 0) size = r.readVarint() else r.skip(wire)
        }
        return size
    }

    private fun parseInstallOp(bytes: ByteArray): InstallOp {
        val r = ProtoReader(bytes)
        var type = -1
        var dataOffset = 0L
        var dataLength = 0L
        val extents = mutableListOf<Extent>()
        while (r.hasMore()) {
            val tag = r.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == 0 -> type = r.readVarint().toInt()
                field == 2 && wire == 0 -> dataOffset = r.readVarint()
                field == 3 && wire == 0 -> dataLength = r.readVarint()
                field == 6 && wire == 2 -> {
                    val len = r.readVarint().toInt()
                    extents.add(parseExtent(r.readBytes(len)))
                }
                else -> r.skip(wire)
            }
        }
        return InstallOp(type, dataOffset, dataLength, extents)
    }

    private fun parseExtent(bytes: ByteArray): Extent {
        val r = ProtoReader(bytes)
        var startBlock = 0L
        var numBlocks = 0L
        while (r.hasMore()) {
            val tag = r.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            when {
                field == 1 && wire == 0 -> startBlock = r.readVarint()
                field == 2 && wire == 0 -> numBlocks = r.readVarint()
                else -> r.skip(wire)
            }
        }
        return Extent(startBlock, numBlocks)
    }
}
