package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Image as ImageIcon
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
                    .clip(RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF2E9C66)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = "APK",
                    tint = Color.White,
                    modifier = Modifier.size(sizeDp * 0.72f)
                )
            }
        }
    } else {
        Box(modifier = Modifier.size(sizeDp)) {
            Box(
                modifier = Modifier
                    .size(sizeDp * 0.88f)
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF7D5A4B)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = "Split Bundle",
                    tint = Color(0xFFF3ECE8),
                    modifier = Modifier.size(sizeDp * 0.58f)
                )
            }
            if (loadedIcon != null) {
                Image(
                    bitmap = loadedIcon!!,
                    contentDescription = "App icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(sizeDp * 0.46f)
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1F1F1F))
                        .border(0.75.dp, Color(0x88FFFFFF), RoundedCornerShape(4.dp))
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
                .clip(RoundedCornerShape(5.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF00897B)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ImageIcon,
                contentDescription = "Image",
                tint = Color.White,
                modifier = Modifier.size(sizeDp * 0.62f)
            )
        }
    }
}

@Composable
fun ZipArchiveBadgeIcon(sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF8C5B3C)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp * 0.56f)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFF5EFEA)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = "Archive",
                tint = Color(0xFF8C5B3C),
                modifier = Modifier.size(sizeDp * 0.40f)
            )
        }
    }
}

@Composable
fun MtFolderIcon(color: Color, sizeDp: Dp, folderName: String = "") {
    val lower = folderName.lowercase(Locale.US)
    val resolvedColor = when {
        lower == "assets" -> Color(0xFF3E8E7E)
        lower == "res" -> Color(0xFF5C7AEA)
        lower == "lib" -> Color(0xFF8E6BB8)
        lower == "meta-inf" -> Color(0xFF8D7B68)
        lower == "kotlin" -> Color(0xFF7F52FF)
        else -> color
    }
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val tabW = w * 0.42f
        val tabH = h * 0.20f
        val topY = h * 0.14f
        drawRoundRect(
            color = resolvedColor.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.06f, topY),
            size = Size(tabW, tabH + h * 0.10f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = resolvedColor,
            topLeft = Offset(w * 0.06f, topY + tabH * 0.65f),
            size = Size(w * 0.88f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
    }
}

@Composable
fun MtDexIcon(sizeDp: Dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF1F7A8C)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFE9F4F6)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "01",
                color = Color(0xFF166170),
                fontWeight = FontWeight.ExtraBold,
                fontSize = TextUnit((sizeDp.value * 0.34f).coerceAtLeast(8f), TextUnitType.Sp),
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}

/**
 * Distinct MT Manager-style rounded file badge icon for every file extension.
 */
@Composable
fun MtFileTypeBadge(
    fileName: String,
    sizeDp: Dp
) {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    val fontSizeSp = (sizeDp.value * 0.32f).coerceIn(7.5f, 12f)

    @Composable
    fun TextBadge(outer: Color, inner: Color, label: String, textColor: Color) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(5.dp))
                .background(outer),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(inner),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = TextUnit(fontSizeSp, TextUnitType.Sp),
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    fun IconBadge(bg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(5.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = Color.White,
                modifier = Modifier.size(sizeDp * 0.62f)
            )
        }
    }

    when (ext) {
        "dex" -> MtDexIcon(sizeDp)
        "xml", "axml" -> TextBadge(Color(0xFFF5B841), Color(0xFFFFF7E0), "M", Color(0xFFC27A00))
        "arsc" -> TextBadge(Color(0xFF2E9C66), Color(0xFFE6F7EE), "R", Color(0xFF1A6E44))
        "smali" -> TextBadge(Color(0xFF3F51B5), Color(0xFFE8EAF6), "S", Color(0xFF283593))
        "java" -> TextBadge(Color(0xFFD84315), Color(0xFFFBE9E7), "J", Color(0xFFBF360C))
        "kt", "kts" -> TextBadge(Color(0xFF7B1FA2), Color(0xFFF3E5F5), "KT", Color(0xFF6A1B9A))
        "js", "mjs", "ts" -> TextBadge(Color(0xFFF9A825), Color(0xFFFFFDE7), "JS", Color(0xFF9C6500))
        "css", "scss" -> TextBadge(Color(0xFF1976D2), Color(0xFFE3F2FD), "CS", Color(0xFF0D47A1))
        "html", "htm" -> TextBadge(Color(0xFF00838F), Color(0xFFE0F7FA), "<>", Color(0xFF006064))
        "json" -> TextBadge(Color(0xFFEF6C00), Color(0xFFFFF3E0), "{}", Color(0xFFBF360C))
        "py" -> TextBadge(Color(0xFF0277BD), Color(0xFFE1F5FE), "PY", Color(0xFF01579B))
        "php" -> TextBadge(Color(0xFF5C6BC0), Color(0xFFE8EAF6), "PH", Color(0xFF303F9F))
        "c", "cpp", "h", "hpp" -> TextBadge(Color(0xFF455A64), Color(0xFFECEFF1), "C+", Color(0xFF263238))
        "so" -> TextBadge(Color(0xFF6A1B9A), Color(0xFFF3E5F5), "SO", Color(0xFF4A148C))
        "sh", "bash" -> TextBadge(Color(0xFF2E7D32), Color(0xFFE8F5E9), "\$_", Color(0xFF1B5E20))
        "bak", "old", "tmp" -> TextBadge(Color(0xFF757575), Color(0xFFEEEEEE), "BK", Color(0xFF424242))
        "sql", "db", "sqlite" -> TextBadge(Color(0xFF00695C), Color(0xFFE0F2F1), "DB", Color(0xFF004D40))
        "txt", "md", "log", "csv" -> IconBadge(Color(0xFF546E7A), Icons.Filled.Description, "Text")
        "properties", "cfg", "ini", "gradle", "yml", "yaml", "toml" -> IconBadge(Color(0xFF607D8B), Icons.Filled.Settings, "Config")
        "mp3", "wav", "ogg", "m4a", "flac", "aac" -> IconBadge(Color(0xFFD81B60), Icons.Filled.AudioFile, "Audio")
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> IconBadge(Color(0xFF8E24AA), Icons.Filled.VideoFile, "Video")
        "pdf" -> IconBadge(Color(0xFFC62828), Icons.Filled.PictureAsPdf, "PDF")
        "ttf", "otf", "woff", "woff2" -> IconBadge(Color(0xFF4E342E), Icons.Filled.FontDownload, "Font")
        "jks", "keystore", "p12", "pfx", "bks", "pk8", "der", "pem", "crt", "rsa", "sf" ->
            IconBadge(Color(0xFFAD1457), Icons.Filled.Key, "Keystore")
        "zip", "jar", "7z", "rar", "tar", "gz", "bz2", "xz", "aar" -> ZipArchiveBadgeIcon(sizeDp)
        else -> TextBadge(Color(0xFFB0BEC5), Color(0xFFF5F7F8), "F", Color(0xFF607D8B))
    }
}
