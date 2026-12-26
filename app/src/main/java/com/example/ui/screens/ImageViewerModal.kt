package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.ApkIconLoader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale

private data class ImageExifSummary(
    val width: Int,
    val height: Int,
    val fileSize: Long,
    val mimeType: String,
    val entries: List<Pair<String, String>>
)

/**
 * Finds either a paired sidecar Live Photo video (same basename .mp4/.mov)
 * or extracts an embedded Motion Photo MP4 payload (ftyp box after JPEG EOI/XMP).
 */
private fun resolveLivePhotoVideo(imageFile: File, cacheDir: File): Pair<File, Boolean>? {
    val parent = imageFile.parentFile
    if (parent != null) {
        val base = imageFile.nameWithoutExtension
        for (ext in listOf("mp4", "MP4", "mov", "MOV")) {
            val sidecar = File(parent, "$base.$ext")
            if (sidecar.isFile && sidecar.length() > 1024) {
                return sidecar to false
            }
        }
    }
    // Scan tail of JPEG/HEIC for embedded MP4 ftyp atom (Android Motion Photo / Google Camera)
    val ext = imageFile.extension.lowercase(Locale.US)
    if (ext in setOf("jpg", "jpeg") && imageFile.length() in 65_536L..(64L * 1024L * 1024L)) {
        runCatching {
            val len = imageFile.length()
            val scanStart = (len - Math.min(len, 16L * 1024L * 1024L)).coerceAtLeast(1024L)
            RandomAccessFile(imageFile, "r").use { raf ->
                val chunk = ByteArray(64 * 1024)
                val overlap = ByteArray(16)
                var hasOverlap = false
                var pos = scanStart
                var mp4Start = -1L
                while (pos < len && mp4Start < 0) {
                    raf.seek(pos)
                    val read = raf.read(chunk)
                    if (read <= 0) break
                    val searchStart = if (hasOverlap) 0 else 4
                    for (i in searchStart until read - 4) {
                        if (chunk[i] == 'f'.code.toByte() && chunk[i + 1] == 't'.code.toByte()
                            && chunk[i + 2] == 'y'.code.toByte() && chunk[i + 3] == 'p'.code.toByte()
                        ) {
                            val candidate = pos + i - 4
                            if (candidate > 1024L) {
                                mp4Start = candidate
                                break
                            }
                        }
                    }
                    if (mp4Start < 0 && read >= overlap.size) {
                        System.arraycopy(chunk, read - overlap.size, overlap, 0, overlap.size)
                        hasOverlap = true
                    }
                    pos += (read - 16).coerceAtLeast(1)
                }
                if (mp4Start > 0 && len - mp4Start > 4096L) {
                    val tempVideo = File(cacheDir, "live_photo_${imageFile.name.hashCode()}_${imageFile.lastModified()}.mp4")
                    if (!tempVideo.exists()) {
                        raf.seek(mp4Start)
                        FileOutputStream(tempVideo).use { fos ->
                            val buf = ByteArray(64 * 1024)
                            var rem = len - mp4Start
                            while (rem > 0) {
                                val n = raf.read(buf, 0, Math.min(buf.size.toLong(), rem).toInt())
                                if (n <= 0) break
                                fos.write(buf, 0, n)
                                rem -= n
                            }
                        }
                    }
                    if (tempVideo.length() > 4096L) {
                        return tempVideo to true
                    }
                }
            }
        }
    }
    return null
}

private fun decodeSafeBitmap(file: File): Pair<ImageBitmap?, Pair<Int, Int>> {
    var fullW = 0
    var fullH = 0
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
    fullW = bounds.outWidth.coerceAtLeast(0)
    fullH = bounds.outHeight.coerceAtLeast(0)

    // API 28+ ImageDecoder handles HEIC/AVIF/WebP and EXIF orientation cleanly without crashing
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
            val source = ImageDecoder.createSource(file)
            val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                fullW = w
                fullH = h
                val maxDim = maxOf(w, h)
                if (maxDim > 2048) {
                    val ratio = 2048f / maxDim.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
            return bmp.asImageBitmap() to (fullW to fullH)
        } catch (_: Throwable) {
            // Fall through to BitmapFactory safe downsampled decoder
        }
    }

    var sample = 1
    while (fullW / sample > 2048 || fullH / sample > 2048) {
        sample *= 2
    }
    for (attempt in 0 until 4) {
        try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (raw != null) {
                return raw.asImageBitmap() to (fullW.coerceAtLeast(raw.width) to fullH.coerceAtLeast(raw.height))
            }
            break
        } catch (_: OutOfMemoryError) {
            sample *= 2
        } catch (_: Throwable) {
            break
        }
    }
    return null to (fullW to fullH)
}

@Composable
fun ImageViewerModal(
    filePath: String,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val file = remember(filePath) { File(filePath) }

    var bitmap by remember(filePath) { mutableStateOf<ImageBitmap?>(null) }
    var meta by remember(filePath) { mutableStateOf<ImageExifSummary?>(null) }
    var showExif by remember { mutableStateOf(false) }
    var liveVideoPair by remember(filePath) { mutableStateOf<Pair<File, Boolean>?>(null) }
    var playingLive by remember(filePath) { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(filePath) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                if (!file.isFile || file.length() == 0L) {
                    return@withContext Triple(null, null, null)
                }
                val (bmp, dims) = decodeSafeBitmap(file)
                val mimeBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { BitmapFactory.decodeFile(filePath, mimeBounds) }
                val mime = mimeBounds.outMimeType ?: "image/*"

                val exifRows = mutableListOf<Pair<String, String>>()
                runCatching {
                    val exif = ExifInterface(filePath)
                    fun addIf(tag: String, label: String) {
                        val v = exif.getAttribute(tag)
                        if (!v.isNullOrBlank() && v != "0" && v != "0/1") {
                            exifRows.add(label to v)
                        }
                    }
                    addIf(ExifInterface.TAG_MAKE, "Make")
                    addIf(ExifInterface.TAG_MODEL, "Model")
                    addIf(ExifInterface.TAG_DATETIME, "Date / Time")
                    addIf(ExifInterface.TAG_ORIENTATION, "Orientation")
                    addIf(ExifInterface.TAG_EXPOSURE_TIME, "Exposure")
                    addIf(ExifInterface.TAG_F_NUMBER, "Aperture (f/)")
                    addIf(ExifInterface.TAG_ISO_SPEED_RATINGS, "ISO")
                    addIf(ExifInterface.TAG_FOCAL_LENGTH, "Focal Length")
                    addIf(ExifInterface.TAG_FLASH, "Flash")
                    addIf(ExifInterface.TAG_COLOR_SPACE, "Color Space")
                    addIf(ExifInterface.TAG_SOFTWARE, "Software")
                    val latLong = FloatArray(2)
                    if (exif.getLatLong(latLong)) {
                        exifRows.add("GPS" to String.format(Locale.US, "%.5f, %.5f", latLong[0], latLong[1]))
                    }
                }
                val live = resolveLivePhotoVideo(file, context.cacheDir)
                Triple(
                    bmp,
                    ImageExifSummary(
                        width = dims.first,
                        height = dims.second,
                        fileSize = file.length(),
                        mimeType = mime,
                        entries = exifRows
                    ),
                    live
                )
            } catch (_: Throwable) {
                Triple(null, null, null)
            }
        }
        bitmap = loaded.first
        meta = loaded.second
        liveVideoPair = loaded.third
        errorMsg = if (loaded.first == null) "Unable to safely decode this image on this device." else null
    }

    DisposableEffect(liveVideoPair) {
        val pair = liveVideoPair
        onDispose {
            if (pair != null && pair.second) {
                runCatching { pair.first.delete() }
            }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = {
            if (playingLive) playingLive = false else onClose()
        })
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("image_viewer_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            file.name,
                            color = extras.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val infoText = meta?.let {
                            "${it.width}×${it.height} px • ${ApkIconLoader.formatMtSize(it.fileSize)} • ${(scale * 100).toInt()}%" +
                                (if (liveVideoPair != null) " • LIVE" else "")
                        } ?: "Reading image dimensions..."
                        Text(
                            infoText,
                            color = if (liveVideoPair != null) extras.successGlow else extras.primaryGlow,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                    if (liveVideoPair != null) {
                        IconButton(
                            onClick = { playingLive = !playingLive },
                            modifier = Modifier.testTag("image_live_toggle")
                        ) {
                            Icon(
                                if (playingLive) Icons.Filled.StopCircle else Icons.Filled.MotionPhotosOn,
                                contentDescription = if (playingLive) "Stop Live Photo" else "Play Live Photo",
                                tint = extras.successGlow
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            scale = (scale - 0.5f).coerceAtLeast(1f)
                            if (scale <= 1f) { offsetX = 0f; offsetY = 0f }
                        }
                    ) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = extras.textPrimary)
                    }
                    IconButton(onClick = { scale = (scale + 0.5f).coerceAtMost(5f) }) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = extras.textPrimary)
                    }
                    IconButton(
                        onClick = { showExif = !showExif },
                        modifier = Modifier.testTag("image_exif_toggle")
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = "Image Details & EXIF",
                            tint = if (showExif) extras.primaryGlow else extras.textMuted
                        )
                    }
                }
                HorizontalDivider(color = extras.border)

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(extras.background)
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    val maxW = constraints.maxWidth.toFloat()
                    val maxH = constraints.maxHeight.toFloat()
                    val bmp = bitmap
                    val liveFile = liveVideoPair?.first
                    when {
                        playingLive && liveFile != null -> {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.fromFile(liveFile))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                        setOnErrorListener { _, _, _ ->
                                            playingLive = false
                                            true
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        errorMsg != null -> Text(errorMsg!!, color = extras.warningGlow, fontSize = 13.sp)
                        bmp == null -> Text("Decoding image...", color = extras.textMuted, fontFamily = JetBrainsMonoFontFamily)
                        else -> {
                            Image(
                                bitmap = bmp,
                                contentDescription = file.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(maxW, maxH) {
                                        detectTapGestures(
                                            onDoubleTap = {
                                                if (scale > 1.2f) {
                                                    scale = 1f; offsetX = 0f; offsetY = 0f
                                                } else {
                                                    scale = 2.5f
                                                }
                                            },
                                            onLongPress = {
                                                if (liveVideoPair != null) playingLive = true
                                            }
                                        )
                                    }
                                    .pointerInput(maxW, maxH) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (scale * zoom).coerceIn(1f, 6f)
                                            val maxTx = ((newScale - 1f) * maxW) / 2f
                                            val maxTy = ((newScale - 1f) * maxH) / 2f
                                            scale = newScale
                                            offsetX = (offsetX + pan.x).coerceIn(-maxTx, maxTx)
                                            offsetY = (offsetY + pan.y).coerceIn(-maxTy, maxTy)
                                        }
                                    }
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = offsetX
                                        translationY = offsetY
                                    }
                            )
                        }
                    }

                    if (liveVideoPair != null) {
                        Surface(
                            color = extras.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp),
                            onClick = { playingLive = !playingLive },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .border(0.8.dp, extras.successGlow, RoundedCornerShape(4.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.MotionPhotosOn, contentDescription = null, tint = extras.successGlow, modifier = Modifier.size(16.dp))
                                Text(
                                    if (playingLive) "LIVE PLAYING" else "LIVE PHOTO",
                                    color = extras.successGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showExif) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .background(extras.surface)
                            .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Image Details & EXIF Metadata", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        HorizontalDivider(color = extras.border.copy(alpha = 0.6f))
                        meta?.let { m ->
                            ExifRow("Path", file.absolutePath)
                            ExifRow("Dimensions", "${m.width} × ${m.height} px")
                            ExifRow("Size", "${ApkIconLoader.formatMtSize(m.fileSize)} (${m.fileSize} B)")
                            ExifRow("Format", m.mimeType)
                            if (liveVideoPair != null) {
                                ExifRow("Live Photo", if (liveVideoPair!!.second) "Embedded MP4 Motion Photo" else "Paired sidecar video (${liveVideoPair!!.first.name})")
                            }
                            if (m.entries.isEmpty()) {
                                Text("No embedded EXIF camera tags found.", fontSize = 11.5.sp, color = extras.textMuted)
                            } else {
                                m.entries.forEach { (k, v) -> ExifRow(k, v) }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    val extras = LocalNeonExtras.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = extras.textMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(105.dp))
        Text(
            value,
            color = extras.textPrimary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
