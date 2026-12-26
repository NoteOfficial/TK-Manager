package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.os.StatFs
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Image as ImageIcon
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Memory + disk cached asynchronous icon loader for APKs, split bundles, and image thumbnails,
 * plus MT Manager-exact binary file size (1024-based) and disk usage formatters.
 */
object ApkIconLoader {

    private val iconCache = object : LruCache<String, ImageBitmap>(280) {}
    private val failedKeys = HashSet<String>()
    private val extractGate = Semaphore(4)
    private val dateFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yy-MM-dd HH:mm", Locale.US)
    }
    private val md5ThreadLocal = object : ThreadLocal<MessageDigest>() {
        override fun initialValue(): MessageDigest = MessageDigest.getInstance("MD5")
    }
    private val diskUsageCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()
    private const val DISK_CACHE_TTL_MS = 15_000L

    fun getMemoryCachedApkIcon(filePath: String, fileSize: Long, lastMod: Long, isSplitBundle: Boolean): ImageBitmap? {
        val prefix = if (isSplitBundle) "split" else "apk"
        val key = "$prefix|$filePath|$fileSize|$lastMod"
        return synchronized(iconCache) { iconCache.get(key) }
    }

    fun getMemoryCachedImageThumb(filePath: String, fileSize: Long, lastMod: Long, targetPx: Int = 96): ImageBitmap? {
        val key = "img|$filePath|$fileSize|$lastMod|$targetPx"
        return synchronized(iconCache) { iconCache.get(key) }
    }

    fun getMemoryCachedDiskUsage(path: String): String {
        val cacheKey = if (path.startsWith("/storage/")) "/storage" else "/"
        return diskUsageCache[cacheKey]?.second.orEmpty()
    }

    fun formatMtSize(bytes: Long): String {
        if (bytes < 0L) return "0B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2fG", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.2fM", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.2fK", bytes / kb)
            else -> "${bytes}B"
        }
    }

    fun formatMtDate(timeMillis: Long): String {
        if (timeMillis <= 0L) return ""
        return dateFormatThreadLocal.get()?.format(Date(timeMillis)).orEmpty()
    }

    fun formatDiskUsage(path: String): String {
        val cacheKey = if (path.startsWith("/storage/")) "/storage" else "/"
        val now = System.currentTimeMillis()
        diskUsageCache[cacheKey]?.let { (ts, cached) ->
            if (now - ts < DISK_CACHE_TTL_MS) return cached
        }
        val computed = runCatching {
            val target = File(path).let { if (it.exists()) it else File("/storage/emulated/0") }
            val stat = StatFs(target.absolutePath)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            "${formatMtSize(used)}/${formatMtSize(total)}"
        }.getOrDefault("")
        if (computed.isNotEmpty()) {
            diskUsageCache[cacheKey] = now to computed
        }
        return computed
    }

    private fun thumbCacheFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "apk_thumbs")
        if (!dir.exists()) dir.mkdirs()
        val md = md5ThreadLocal.get() ?: MessageDigest.getInstance("MD5")
        md.reset()
        val digest = md.digest(key.toByteArray())
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append("0123456789abcdef"[v ushr 4])
            hex.append("0123456789abcdef"[v and 0x0F])
        }
        return File(dir, "$hex.png")
    }

    private fun readDiskThumb(context: Context, key: String): Bitmap? {
        return runCatching {
            val f = thumbCacheFile(context, key)
            if (f.exists() && f.length() > 0L) BitmapFactory.decodeFile(f.absolutePath) else null
        }.getOrNull()
    }

    private fun writeDiskThumb(context: Context, key: String, bmp: Bitmap) {
        runCatching {
            val f = thumbCacheFile(context, key)
            FileOutputStream(f).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
        }
    }

    suspend fun loadApkIconCached(context: Context, filePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "apk|$filePath|$fileSize|$lastMod"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val disk = readDiskThumb(context, key)
        if (disk != null) {
            val img = disk.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        val bmp = extractGate.withPermit { extractApkIconBitmap(context, filePath) }
        if (bmp != null) {
            writeDiskThumb(context, key, bmp)
            val img = bmp.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        synchronized(iconCache) { failedKeys.add(key) }
        return null
    }

    suspend fun loadSplitBundleIconCached(context: Context, bundlePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "split|$bundlePath|$fileSize|$lastMod"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val disk = readDiskThumb(context, key)
        if (disk != null) {
            val img = disk.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        val bmp = extractGate.withPermit { extractSplitBundleIconBitmap(context, bundlePath) }
        if (bmp != null) {
            writeDiskThumb(context, key, bmp)
            val img = bmp.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        synchronized(iconCache) { failedKeys.add(key) }
        return null
    }

    suspend fun loadImageThumbnailCached(filePath: String, fileSize: Long, lastMod: Long, targetPx: Int = 96): ImageBitmap? {
        val key = "img|$filePath|$fileSize|$lastMod|$targetPx"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return@runCatching null
            var sample = 1
            while (w / sample > targetPx * 2 || h / sample > targetPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(filePath, opts)
        }.getOrNull()
        if (bmp != null) {
            val img = bmp.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        synchronized(iconCache) { failedKeys.add(key) }
        return null
    }

    fun getMemoryCachedAudioThumb(filePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "aud|$filePath|$fileSize|$lastMod"
        return synchronized(iconCache) { iconCache.get(key) }
    }

    suspend fun loadAudioAlbumArtCached(context: Context, filePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "aud|$filePath|$fileSize|$lastMod"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val disk = readDiskThumb(context, key)
        if (disk != null) {
            val img = disk.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        val bmp = extractGate.withPermit {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(filePath)
                val art = mmr.embeddedPicture ?: return@withPermit null
                val raw = BitmapFactory.decodeByteArray(art, 0, art.size) ?: return@withPermit null
                Bitmap.createScaledBitmap(raw, 96, 96, true)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { mmr.release() }
            }
        }
        if (bmp != null) {
            writeDiskThumb(context, key, bmp)
            val img = bmp.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        synchronized(iconCache) { failedKeys.add(key) }
        return null
    }

    private fun extractApkIconBitmap(context: Context, apkPath: String): Bitmap? {
        return runCatching {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val pkgInfo = pm.getPackageArchiveInfo(apkPath, 0) ?: return null
            val appInfo = pkgInfo.applicationInfo ?: return null
            appInfo.sourceDir = apkPath
            appInfo.publicSourceDir = apkPath
            val drawable = appInfo.loadIcon(pm) ?: return null
            drawableToBitmap(drawable, 96)
        }.getOrNull()
    }

    private fun extractSplitBundleIconBitmap(context: Context, bundlePath: String): Bitmap? {
        var tempBaseApk: File? = null
        return runCatching {
            ZipFile(bundlePath).use { zf ->
                val iconEntry = zf.getEntry("icon.png") ?: zf.getEntry("base/icon.png")
                if (iconEntry != null && !iconEntry.isDirectory && iconEntry.size < 2 * 1024 * 1024) {
                    zf.getInputStream(iconEntry).use { input ->
                        val decoded = BitmapFactory.decodeStream(input)
                        if (decoded != null) return Bitmap.createScaledBitmap(decoded, 96, 96, true)
                    }
                }
                var baseEntry = zf.getEntry("base.apk")
                if (baseEntry == null) {
                    val en = zf.entries()
                    while (en.hasMoreElements()) {
                        val e = en.nextElement()
                        val n = e.name.lowercase(Locale.US)
                        if (!e.isDirectory && n.endsWith(".apk") && !n.contains("config.") && !n.contains("split_")) {
                            baseEntry = e
                            break
                        }
                    }
                }
                if (baseEntry == null) return null
                // Avoid stalling scrolling by extracting huge >150 MB base APKs solely for a list thumbnail
                if (baseEntry.size > 150L * 1024L * 1024L) return null
                val cacheDir = File(context.cacheDir, "apk_icon_tmp").apply { mkdirs() }
                tempBaseApk = File(cacheDir, "tmp_${System.nanoTime()}.apk")
                zf.getInputStream(baseEntry).use { input ->
                    BufferedOutputStream(FileOutputStream(tempBaseApk), 32768).use { output ->
                        val buf = ByteArray(32768)
                        var r: Int
                        while (input.read(buf).also { r = it } != -1) {
                            output.write(buf, 0, r)
                        }
                    }
                }
                extractApkIconBitmap(context, tempBaseApk!!.absolutePath)
            }
        }.getOrNull().also {
            tempBaseApk?.delete()
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return Bitmap.createScaledBitmap(drawable.bitmap, targetSize, targetSize, true)
        }
        val bmp = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, targetSize, targetSize)
        drawable.draw(canvas)
        return bmp
    }
}

@Composable
fun ApkFileBadgeIcon(
    filePath: String,
    fileSize: Long,
    lastModified: Long,
    isSplitBundle: Boolean,
    sizeDp: Dp
) {
    val context = LocalContext.current
    val loadedIcon by produceState<ImageBitmap?>(
        initialValue = ApkIconLoader.getMemoryCachedApkIcon(filePath, fileSize, lastModified, isSplitBundle),
        key1 = "$isSplitBundle|$filePath|$fileSize|$lastModified"
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            if (isSplitBundle) {
                ApkIconLoader.loadSplitBundleIconCached(context, filePath, fileSize, lastModified)
            } else {
                ApkIconLoader.loadApkIconCached(context, filePath, fileSize, lastModified)
            }
        }
    }

    if (!isSplitBundle) {
        if (loadedIcon != null) {
            Image(
                bitmap = loadedIcon!!,
                contentDescription = "APK icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp)
                    .clip(RoundedCornerShape(7.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF4CAF50)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = "APK",
                    tint = Color.White,
                    modifier = Modifier.size(sizeDp * 0.68f)
                )
            }
        }
    } else {
        Box(modifier = Modifier.size(sizeDp)) {
            ZipArchiveBadgeIcon(sizeDp = sizeDp)
            if (loadedIcon != null) {
                Image(
                    bitmap = loadedIcon!!,
                    contentDescription = "App icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(sizeDp * 0.44f)
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF212121))
                        .border(0.75.dp, Color(0x99FFFFFF), RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@Composable
fun ImageThumbnailBadge(
    filePath: String,
    fileSize: Long,
    lastModified: Long,
    sizeDp: Dp
) {
    val thumb by produceState<ImageBitmap?>(
        initialValue = ApkIconLoader.getMemoryCachedImageThumb(filePath, fileSize, lastModified, 96),
        key1 = "thumb|$filePath|$fileSize|$lastModified"
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            ApkIconLoader.loadImageThumbnailCached(filePath, fileSize, lastModified, 96)
        }
    }
    if (thumb != null) {
        Image(
            bitmap = thumb!!,
            contentDescription = "Image preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(7.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF4E9C8E)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ImageIcon,
                contentDescription = "Image",
                tint = Color.White,
                modifier = Modifier.size(sizeDp * 0.60f)
            )
        }
    }
}

@Composable
fun AudioThumbnailBadge(
    filePath: String,
    fileSize: Long,
    lastModified: Long,
    sizeDp: Dp
) {
    val context = LocalContext.current
    val thumb by produceState<ImageBitmap?>(
        initialValue = ApkIconLoader.getMemoryCachedAudioThumb(filePath, fileSize, lastModified),
        key1 = "aud|$filePath|$fileSize|$lastModified"
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            ApkIconLoader.loadAudioAlbumArtCached(context, filePath, fileSize, lastModified)
        }
    }
    if (thumb != null) {
        Image(
            bitmap = thumb!!,
            contentDescription = "Audio album art",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(7.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFFD81B60)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AudioFile,
                contentDescription = "Audio",
                tint = Color.White,
                modifier = Modifier.size(sizeDp * 0.58f)
            )
        }
    }
}

// MT Manager exact icon palette matching Screenshots
private val MtArchiveBrown = Color(0xFF8A6043)
private val MtDexTeal = Color(0xFF4E9C8E)
private val MtCodeBlue = Color(0xFF3A73B8)
private val MtGenericSlate = Color(0xFF5E707D)
private val MtGlyphWhite = Color(0xFFEBEFF2)

@Composable
fun ZipArchiveBadgeIcon(sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(MtArchiveBrown),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Top lid bar
            drawRoundRect(
                color = MtGlyphWhite,
                topLeft = Offset(w * 0.22f, h * 0.24f),
                size = Size(w * 0.56f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Lower box body
            drawRoundRect(
                color = MtGlyphWhite,
                topLeft = Offset(w * 0.25f, h * 0.39f),
                size = Size(w * 0.50f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )
            // Cutout downward arrow inside the box body
            val arrowPath = Path().apply {
                moveTo(w * 0.455f, h * 0.46f)
                lineTo(w * 0.545f, h * 0.46f)
                lineTo(w * 0.545f, h * 0.57f)
                lineTo(w * 0.61f, h * 0.57f)
                lineTo(w * 0.50f, h * 0.70f)
                lineTo(w * 0.39f, h * 0.57f)
                lineTo(w * 0.455f, h * 0.57f)
                close()
            }
            drawPath(arrowPath, color = MtArchiveBrown)
        }
    }
}

@Composable
fun MtFolderIcon(
    color: Color,
    sizeDp: Dp,
    folderName: String = "",
    tileColor: Color = Color.Transparent
) {
    // Keep uniform MT Manager folder glyph; tileColor gives exact dark rounded-square background in dual/single pane
    val corner = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(corner)
            .background(tileColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (tileColor != Color.Transparent) sizeDp * 0.16f else 0.dp)
        ) {
            val w = size.width
            val h = size.height
            val folderPath = Path().apply {
                val topY = h * 0.14f
                val bottomY = h * 0.86f
                val leftX = w * 0.04f
                val rightX = w * 0.96f
                val r = w * 0.10f
                val tabEndX = w * 0.43f
                val tabDropX = w * 0.51f
                val bodyTopY = h * 0.28f

                moveTo(leftX + r, topY)
                lineTo(tabEndX, topY)
                lineTo(tabDropX, bodyTopY)
                lineTo(rightX - r, bodyTopY)
                quadraticTo(rightX, bodyTopY, rightX, bodyTopY + r)
                lineTo(rightX, bottomY - r)
                quadraticTo(rightX, bottomY, rightX - r, bottomY)
                lineTo(leftX + r, bottomY)
                quadraticTo(leftX, bottomY, leftX, bottomY - r)
                lineTo(leftX, topY + r)
                quadraticTo(leftX, topY, leftX + r, topY)
                close()
            }
            drawPath(path = folderPath, color = color)
        }
    }
}

private fun DrawScope.drawFoldedDocument(docColor: Color, foldTint: Color) {
    val w = size.width
    val h = size.height
    val left = w * 0.25f
    val right = w * 0.75f
    val top = h * 0.20f
    val bottom = h * 0.80f
    val fold = w * 0.17f
    val r = w * 0.05f

    val docPath = Path().apply {
        moveTo(left + r, top)
        lineTo(right - fold, top)
        lineTo(right, top + fold)
        lineTo(right, bottom - r)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r)
        lineTo(left, top + r)
        quadraticTo(left, top, left + r, top)
        close()
    }
    drawPath(docPath, color = docColor)

    // Subtle dog-ear fold corner
    val foldPath = Path().apply {
        moveTo(right - fold, top)
        lineTo(right - fold, top + fold - w * 0.01f)
        lineTo(right, top + fold)
        close()
    }
    drawPath(foldPath, color = foldTint)
}

@Composable
fun MtDexIcon(sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(MtDexTeal),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawFoldedDocument(
                docColor = MtGlyphWhite,
                foldTint = MtDexTeal.copy(alpha = 0.42f)
            )
        }
        Text(
            text = "01",
            color = MtDexTeal,
            fontWeight = FontWeight.Black,
            fontSize = TextUnit((sizeDp.value * 0.28f).coerceAtLeast(8f), TextUnitType.Sp),
            fontFamily = JetBrainsMonoFontFamily,
            modifier = Modifier.padding(top = sizeDp * 0.16f)
        )
    }
}

@Composable
private fun MtLinedDocBadge(bgColor: Color, sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawFoldedDocument(
                docColor = MtGlyphWhite,
                foldTint = bgColor.copy(alpha = 0.40f)
            )
            val strokeH = h * 0.055f
            val lineColor = bgColor
            // 3 horizontal lines inside the document
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(w * 0.34f, h * 0.45f),
                size = Size(w * 0.32f, strokeH),
                cornerRadius = CornerRadius(strokeH / 2f, strokeH / 2f)
            )
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(w * 0.34f, h * 0.56f),
                size = Size(w * 0.32f, strokeH),
                cornerRadius = CornerRadius(strokeH / 2f, strokeH / 2f)
            )
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(w * 0.34f, h * 0.67f),
                size = Size(w * 0.21f, strokeH),
                cornerRadius = CornerRadius(strokeH / 2f, strokeH / 2f)
            )
        }
    }
}

@Composable
private fun MtXmlCodeBadge(bgColor: Color = Color(0xFF3A73B8), sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawFoldedDocument(
                docColor = MtGlyphWhite,
                foldTint = bgColor.copy(alpha = 0.42f)
            )
            val stroke = Stroke(width = w * 0.052f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val cy = h * 0.57f
            // Left bracket '<'
            val leftBracket = Path().apply {
                moveTo(w * 0.41f, cy - h * 0.085f)
                lineTo(w * 0.32f, cy)
                lineTo(w * 0.41f, cy + h * 0.085f)
            }
            // Right bracket '>'
            val rightBracket = Path().apply {
                moveTo(w * 0.59f, cy - h * 0.085f)
                lineTo(w * 0.68f, cy)
                lineTo(w * 0.59f, cy + h * 0.085f)
            }
            drawPath(leftBracket, color = bgColor, style = stroke)
            drawPath(rightBracket, color = bgColor, style = stroke)
            // Center slash '/'
            drawLine(
                color = bgColor,
                start = Offset(w * 0.535f, cy - h * 0.11f),
                end = Offset(w * 0.465f, cy + h * 0.11f),
                strokeWidth = w * 0.048f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun MtArscLayersBadge(sizeDp: Dp) {
    val bgColor = Color(0xFFA87B24)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val rx = w * 0.28f
            val ry = h * 0.11f
            // Top diamond
            val topDiamond = Path().apply {
                moveTo(cx, h * 0.25f)
                lineTo(cx + rx, h * 0.25f + ry)
                lineTo(cx, h * 0.25f + ry * 2f)
                lineTo(cx - rx, h * 0.25f + ry)
                close()
            }
            drawPath(topDiamond, color = MtGlyphWhite)

            val layerStroke = Stroke(width = w * 0.062f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            // Middle chevron layer
            val midLayer = Path().apply {
                moveTo(cx - rx, h * 0.50f)
                lineTo(cx, h * 0.50f + ry)
                lineTo(cx + rx, h * 0.50f)
            }
            drawPath(midLayer, color = MtGlyphWhite, style = layerStroke)

            // Bottom chevron layer
            val botLayer = Path().apply {
                moveTo(cx - rx, h * 0.64f)
                lineTo(cx, h * 0.64f + ry)
                lineTo(cx + rx, h * 0.64f)
            }
            drawPath(botLayer, color = MtGlyphWhite, style = layerStroke)
        }
    }
}

@Composable
private fun MtBlankDocBadge(bgColor: Color, sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawFoldedDocument(
                docColor = MtGlyphWhite,
                foldTint = bgColor.copy(alpha = 0.42f)
            )
        }
    }
}

@Composable
private fun MtGlobeBadge(bgColor: Color, sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = w * 0.28f
            val stroke = Stroke(width = w * 0.052f, cap = StrokeCap.Round)
            // Outer sphere
            drawCircle(
                color = MtGlyphWhite,
                radius = r,
                center = Offset(cx, cy),
                style = stroke
            )
            // Vertical meridian ellipse
            drawOval(
                color = MtGlyphWhite,
                topLeft = Offset(cx - r * 0.48f, cy - r),
                size = Size(r * 0.96f, r * 2f),
                style = stroke
            )
            // Equator horizontal line
            drawLine(
                color = MtGlyphWhite,
                start = Offset(cx - r, cy),
                end = Offset(cx + r, cy),
                strokeWidth = w * 0.05f,
                cap = StrokeCap.Round
            )
            // Slight top & bottom latitude lines
            drawLine(
                color = MtGlyphWhite,
                start = Offset(cx - r * 0.80f, cy - r * 0.48f),
                end = Offset(cx + r * 0.80f, cy - r * 0.48f),
                strokeWidth = w * 0.044f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = MtGlyphWhite,
                start = Offset(cx - r * 0.80f, cy + r * 0.48f),
                end = Offset(cx + r * 0.80f, cy + r * 0.48f),
                strokeWidth = w * 0.044f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun MtPythonBadge(bgColor: Color, sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gap = w * 0.025f
            // Upper Python snake half
            val topHead = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(w * 0.34f, h * 0.21f, w * 0.66f, h * 0.48f),
                        topLeft = CornerRadius(w * 0.12f),
                        topRight = CornerRadius(w * 0.12f),
                        bottomRight = CornerRadius(w * 0.07f),
                        bottomLeft = CornerRadius(w * 0.02f)
                    )
                )
            }
            val topArm = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(w * 0.21f, h * 0.35f, w * 0.56f, h * 0.58f),
                        topLeft = CornerRadius(w * 0.11f),
                        topRight = CornerRadius(w * 0.02f),
                        bottomRight = CornerRadius(w * 0.02f),
                        bottomLeft = CornerRadius(w * 0.11f)
                    )
                )
            }
            drawPath(topHead, color = MtGlyphWhite)
            drawPath(topArm, color = MtGlyphWhite)
            // Subtle dividing gap line
            drawLine(
                color = bgColor,
                start = Offset(w * 0.34f, h * 0.335f),
                end = Offset(w * 0.49f, h * 0.335f),
                strokeWidth = gap * 1.4f,
                cap = StrokeCap.Round
            )
            // Bottom Python snake half
            val botTail = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(w * 0.34f, h * 0.52f, w * 0.66f, h * 0.79f),
                        topLeft = CornerRadius(w * 0.07f),
                        topRight = CornerRadius(w * 0.02f),
                        bottomRight = CornerRadius(w * 0.12f),
                        bottomLeft = CornerRadius(w * 0.12f)
                    )
                )
            }
            val botArm = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = Rect(w * 0.44f, h * 0.42f, w * 0.79f, h * 0.65f),
                        topLeft = CornerRadius(w * 0.02f),
                        topRight = CornerRadius(w * 0.11f),
                        bottomRight = CornerRadius(w * 0.11f),
                        bottomLeft = CornerRadius(w * 0.02f)
                    )
                )
            }
            // Separation line between halves
            drawLine(
                color = bgColor,
                start = Offset(w * 0.31f, h * 0.50f),
                end = Offset(w * 0.69f, h * 0.50f),
                strokeWidth = w * 0.042f,
                cap = StrokeCap.Round
            )
            drawPath(botTail, color = MtGlyphWhite)
            drawPath(botArm, color = MtGlyphWhite)
            drawLine(
                color = bgColor,
                start = Offset(w * 0.31f, h * 0.50f),
                end = Offset(w * 0.69f, h * 0.50f),
                strokeWidth = w * 0.036f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = bgColor,
                start = Offset(w * 0.51f, h * 0.665f),
                end = Offset(w * 0.66f, h * 0.665f),
                strokeWidth = gap * 1.4f,
                cap = StrokeCap.Round
            )
            // Snake eyes
            drawCircle(color = bgColor, radius = w * 0.028f, center = Offset(w * 0.425f, h * 0.275f))
            drawCircle(color = bgColor, radius = w * 0.028f, center = Offset(w * 0.575f, h * 0.725f))
        }
    }
}

@Composable
private fun MtPhpElephantBadge(bgColor: Color, sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Rounded elephant silhouette matching MT Manager hosting.php
            val body = Path().apply {
                // Start top of back (left)
                moveTo(w * 0.22f, h * 0.44f)
                quadraticTo(w * 0.24f, h * 0.29f, w * 0.44f, h * 0.28f)
                quadraticTo(w * 0.63f, h * 0.28f, w * 0.71f, h * 0.38f)
                // Forehead & curved trunk
                quadraticTo(w * 0.79f, h * 0.46f, w * 0.77f, h * 0.62f)
                quadraticTo(w * 0.77f, h * 0.73f, w * 0.70f, h * 0.75f)
                quadraticTo(w * 0.65f, h * 0.75f, w * 0.66f, h * 0.67f)
                quadraticTo(w * 0.68f, h * 0.57f, w * 0.62f, h * 0.55f)
                // Front leg
                lineTo(w * 0.59f, h * 0.73f)
                lineTo(w * 0.49f, h * 0.73f)
                lineTo(w * 0.49f, h * 0.60f)
                // Belly
                lineTo(w * 0.37f, h * 0.60f)
                // Back leg
                lineTo(w * 0.36f, h * 0.73f)
                lineTo(w * 0.26f, h * 0.73f)
                lineTo(w * 0.25f, h * 0.55f)
                // Small tail on left
                quadraticTo(w * 0.20f, h * 0.56f, w * 0.22f, h * 0.44f)
                close()
            }
            drawPath(body, color = MtGlyphWhite)
            // Ear curved cutout line
            drawArc(
                color = bgColor,
                startAngle = 110f,
                sweepAngle = 170f,
                useCenter = false,
                topLeft = Offset(w * 0.37f, h * 0.34f),
                size = Size(w * 0.16f, h * 0.20f),
                style = Stroke(width = w * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Eye dot
            drawCircle(color = bgColor, radius = w * 0.025f, center = Offset(w * 0.64f, h * 0.42f))
        }
    }
}

/**
 * Pixel-faithful MT Manager-style rounded file badge icon for every file extension.
 */
@Composable
fun MtFileTypeBadge(
    fileName: String,
    sizeDp: Dp
) {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    val hasExtension = fileName.contains('.') && !fileName.startsWith('.') ||
        (fileName.indexOf('.') > 0)

    @Composable
    fun IconBadge(bg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = MtGlyphWhite,
                modifier = Modifier.size(sizeDp * 0.58f)
            )
        }
    }

    if (!hasExtension) {
        MtBlankDocBadge(bgColor = MtGenericSlate, sizeDp = sizeDp)
        return
    }

    when (ext) {
        "dex" -> MtDexIcon(sizeDp)
        "zip", "aab", "jar", "7z", "rar", "tar", "gz", "bz2", "xz", "aar" -> ZipArchiveBadgeIcon(sizeDp)
        "html", "htm", "css", "scss", "svg" -> MtGlobeBadge(bgColor = MtCodeBlue, sizeDp = sizeDp)
        "xml", "axml" -> MtXmlCodeBadge(bgColor = MtCodeBlue, sizeDp = sizeDp)
        "arsc" -> MtArscLayersBadge(sizeDp = sizeDp)
        "py" -> MtPythonBadge(bgColor = MtCodeBlue, sizeDp = sizeDp)
        "php" -> MtPhpElephantBadge(bgColor = MtCodeBlue, sizeDp = sizeDp)
        "json", "txt", "md", "log", "csv",
        "properties", "cfg", "ini", "gradle", "yml", "yaml", "toml",
        "smali", "java", "kt", "kts", "js", "mjs", "ts",
        "c", "cpp", "h", "hpp", "sh", "bash", "sql", "db", "sqlite" ->
            MtLinedDocBadge(bgColor = MtCodeBlue, sizeDp = sizeDp)
        "mp3", "wav", "ogg", "m4a", "flac", "aac" -> IconBadge(Color(0xFFD81B60), Icons.Filled.AudioFile, "Audio")
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> IconBadge(Color(0xFF7E57C2), Icons.Filled.VideoFile, "Video")
        "pdf" -> IconBadge(Color(0xFFC62828), Icons.Filled.PictureAsPdf, "PDF")
        "ttf", "otf", "woff", "woff2" -> IconBadge(Color(0xFF5D4037), Icons.Filled.FontDownload, "Font")
        "jks", "keystore", "p12", "pfx", "bks", "pk8", "der", "pem", "crt", "rsa", "sf" ->
            IconBadge(Color(0xFFAD1457), Icons.Filled.Key, "Keystore")
        "bak", "old", "tmp" -> MtBlankDocBadge(bgColor = MtGenericSlate, sizeDp = sizeDp)
        else -> MtBlankDocBadge(bgColor = MtGenericSlate, sizeDp = sizeDp)
    }
}
