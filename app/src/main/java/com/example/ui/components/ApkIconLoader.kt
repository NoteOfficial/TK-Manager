package com.example.ui.components

import android.content.Context
import android.content.pm.PackageManager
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Memory-cached asynchronous icon loader for standalone .apk files and split bundles (.apks, .xapk, .apkm),
 * plus MT Manager-exact binary file size (1024-based) and disk usage formatters.
 */
object ApkIconLoader {

    private val iconCache = object : LruCache<String, ImageBitmap>(180) {}
    private val failedKeys = HashSet<String>()
    private val dateFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yy-MM-dd HH:mm", Locale.US)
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
        return runCatching {
            val target = File(path).let { if (it.exists()) it else File("/storage/emulated/0") }
            val stat = StatFs(target.absolutePath)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            "${formatMtSize(used)}/${formatMtSize(total)}"
        }.getOrDefault("")
    }

    fun loadApkIconCached(context: Context, filePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "apk|$filePath|$fileSize|$lastMod"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val bmp = extractApkIconBitmap(context, filePath)
        if (bmp != null) {
            val img = bmp.asImageBitmap()
            synchronized(iconCache) { iconCache.put(key, img) }
            return img
        }
        synchronized(iconCache) { failedKeys.add(key) }
        return null
    }

    fun loadSplitBundleIconCached(context: Context, bundlePath: String, fileSize: Long, lastMod: Long): ImageBitmap? {
        val key = "split|$bundlePath|$fileSize|$lastMod"
        synchronized(iconCache) {
            iconCache.get(key)?.let { return it }
            if (failedKeys.contains(key)) return null
        }
        val bmp = extractSplitBundleIconBitmap(context, bundlePath)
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
                // 1. Prefer direct icon.png (present in most .xapk / .apkm bundles)
                val iconEntry = zf.getEntry("icon.png") ?: zf.getEntry("base/icon.png")
                if (iconEntry != null && !iconEntry.isDirectory && iconEntry.size < 2 * 1024 * 1024) {
                    zf.getInputStream(iconEntry).use { input ->
                        val decoded = BitmapFactory.decodeStream(input)
                        if (decoded != null) return decoded
                    }
                }
                // 2. Otherwise extract base.apk briefly to read its real launcher icon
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
                // Cap temp extraction safety to 350 MB
                if (baseEntry.size > 350L * 1024L * 1024L) return null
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
        initialValue = null,
        key1 = "$isSplitBundle|$filePath|$fileSize|$lastModified"
    ) {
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
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = "APK",
                    tint = Color.White,
                    modifier = Modifier.size(sizeDp * 0.72f)
                )
            }
        }
    } else {
        // MT Manager style: brown rounded Android archive badge with tiny real app icon overlay bottom-right
        Box(modifier = Modifier.size(sizeDp)) {
            Box(
                modifier = Modifier
                    .size(sizeDp * 0.90f)
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF7D5A4B)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.Android,
                    contentDescription = "Split Bundle",
                    tint = Color(0xFFF3ECE8),
                    modifier = Modifier.size(sizeDp * 0.62f)
                )
            }
            if (loadedIcon != null) {
                Image(
                    bitmap = loadedIcon!!,
                    contentDescription = "App icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(sizeDp * 0.50f)
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1F1F1F))
                        .border(0.75.dp, Color(0x55FFFFFF), RoundedCornerShape(4.dp))
                )
            }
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
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = "Archive",
                tint = Color(0xFF8C5B3C),
                modifier = Modifier.size(sizeDp * 0.40f)
            )
        }
    }
}

@Composable
fun MtFolderIcon(color: Color, sizeDp: Dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val tabW = w * 0.42f
        val tabH = h * 0.20f
        val topY = h * 0.14f
        drawRoundRect(
            color = color.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.06f, topY),
            size = Size(tabW, tabH + h * 0.10f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = color,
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
                .padding(horizontal = 4.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFE9F4F6)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Text(
                text = "01",
                color = Color(0xFF166170),
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                fontSize = androidx.compose.ui.unit.TextUnit(10.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily
            )
        }
    }
}
