package com.example.ui.components

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

private val RUNTIME_MASK_KEY = byteArrayOf(
    0x5A, 0xA7.toByte(), 0x3C, 0x91.toByte(),
    0xD4.toByte(), 0x6E, 0x1F, 0x82.toByte(),
    0x4B, 0xE3.toByte(), 0x29, 0x77,
    0xC8.toByte(), 0x05, 0xB6.toByte(), 0x3D
)

/**
 * Hardware-accelerated, silent, seamlessly looping background playback component.
 * Reads an obfuscated binary asset into app-private no-backup internal storage (hidden from
 * Gallery, file managers, and casual asset inspection) and renders via TextureView with exact
 * center-crop Matrix scaling and full lifecycle pause/resume.
 */
@Composable
fun LoopingMutedVideoBackground(
    assetPath: String = "cfg/rt_0x7a.bin",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var decodedFilePath by remember(assetPath) { mutableStateOf<String?>(null) }
    var isVideoReady by remember(assetPath) { mutableStateOf(false) }

    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "bg_video_fade_in"
    )

    val playerHolder = remember(assetPath) { LoopingVideoHolder() }

    LaunchedEffect(assetPath) {
        decodedFilePath = withContext(Dispatchers.IO) {
            decodeHiddenAssetToPrivateCache(context.applicationContext, assetPath)
        }
    }

    LaunchedEffect(decodedFilePath) {
        val path = decodedFilePath ?: return@LaunchedEffect
        playerHolder.onSourceReady(path)
    }

    DisposableEffect(lifecycleOwner, playerHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    playerHolder.isResumed = true
                    playerHolder.resumeIfReady()
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    playerHolder.isResumed = false
                    playerHolder.pauseIfPlaying()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerHolder.release()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .alpha(videoAlpha),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            playerHolder.onSurfaceReady(
                                textureView = this@apply,
                                surfaceTexture = surfaceTexture,
                                viewWidth = width,
                                viewHeight = height,
                                onFirstFrame = { isVideoReady = true }
                            )
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            playerHolder.updateViewport(this@apply, width, height)
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            isVideoReady = false
                            playerHolder.release()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            }
        )
    }
}

private fun decodeHiddenAssetToPrivateCache(context: Context, assetPath: String): String? {
    return runCatching {
        val cacheRoot = File(context.noBackupFilesDir, ".sys_cache")
        if (!cacheRoot.exists()) cacheRoot.mkdirs()
        val noMedia = File(cacheRoot, ".nomedia")
        if (!noMedia.exists()) runCatching { noMedia.createNewFile() }

        val target = File(cacheRoot, "rt_v1.dat")
        val stamp = File(cacheRoot, "rt_v1.sz")

        val expectedSize = context.assets.open(assetPath).use { input ->
            // Fast check if already unpacked cleanly
            val avail = input.available().toLong()
            if (target.exists() && stamp.exists() &&
                stamp.readText().trim().toLongOrNull() == target.length() &&
                target.length() > 1024L &&
                (avail <= 0L || target.length() >= avail * 9L / 10L)
            ) {
                return@runCatching target.absolutePath
            }
            val tmp = File(cacheRoot, "rt_v1.tmp")
            var total = 0L
            BufferedOutputStream(FileOutputStream(tmp), 64 * 1024).use { out ->
                val buf = ByteArray(64 * 1024)
                var offset = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    for (i in 0 until read) {
                        buf[i] = (buf[i].toInt() xor RUNTIME_MASK_KEY[(offset + i) and 15].toInt()).toByte()
                    }
                    out.write(buf, 0, read)
                    offset += read
                    total += read
                }
                out.flush()
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            total
        }
        stamp.writeText(expectedSize.toString())
        target.absolutePath
    }.getOrNull()
}

private class LoopingVideoHolder {
    private var mediaPlayer: MediaPlayer? = null
    private var surface: Surface? = null
    private var pendingTextureView: TextureView? = null
    private var pendingSurfaceTexture: SurfaceTexture? = null
    private var pendingWidth: Int = 0
    private var pendingHeight: Int = 0
    private var pendingOnFirstFrame: (() -> Unit)? = null
    private var sourcePath: String? = null

    private var videoWidth: Int = 0
    private var videoHeight: Int = 0
    private var isPrepared: Boolean = false
    private var isReleased: Boolean = false
    var isResumed: Boolean = true

    fun onSourceReady(path: String) {
        sourcePath = path
        val tv = pendingTextureView
        val st = pendingSurfaceTexture
        val cb = pendingOnFirstFrame
        if (tv != null && st != null && cb != null && mediaPlayer == null) {
            attachAndStart(tv, st, pendingWidth, pendingHeight, path, cb)
        }
    }

    fun onSurfaceReady(
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        viewWidth: Int,
        viewHeight: Int,
        onFirstFrame: () -> Unit
    ) {
        pendingTextureView = textureView
        pendingSurfaceTexture = surfaceTexture
        pendingWidth = viewWidth
        pendingHeight = viewHeight
        pendingOnFirstFrame = onFirstFrame

        val path = sourcePath
        if (path != null) {
            attachAndStart(textureView, surfaceTexture, viewWidth, viewHeight, path, onFirstFrame)
        }
    }

    private fun attachAndStart(
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        viewWidth: Int,
        viewHeight: Int,
        filePath: String,
        onFirstFrame: () -> Unit
    ) {
        releasePlayerOnly()
        isReleased = false
        isPrepared = false

        val newSurface = Surface(surfaceTexture)
        surface = newSurface

        val mp = MediaPlayer()
        mediaPlayer = mp

        try {
            mp.setDataSource(filePath)
            mp.setSurface(newSurface)
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)

            mp.setOnVideoSizeChangedListener { _, w, h ->
                if (!isReleased && w > 0 && h > 0) {
                    videoWidth = w
                    videoHeight = h
                    applyCenterCropTransform(
                        textureView,
                        w,
                        h,
                        textureView.width.coerceAtLeast(viewWidth),
                        textureView.height.coerceAtLeast(viewHeight)
                    )
                }
            }

            mp.setOnInfoListener { _, what, _ ->
                if (!isReleased && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    onFirstFrame()
                    true
                } else {
                    false
                }
            }

            mp.setOnPreparedListener { player ->
                if (isReleased) return@setOnPreparedListener
                isPrepared = true
                player.setVolume(0f, 0f)
                player.isLooping = true
                if (player.videoWidth > 0 && player.videoHeight > 0) {
                    videoWidth = player.videoWidth
                    videoHeight = player.videoHeight
                    applyCenterCropTransform(
                        textureView,
                        videoWidth,
                        videoHeight,
                        textureView.width.coerceAtLeast(viewWidth),
                        textureView.height.coerceAtLeast(viewHeight)
                    )
                }
                if (isResumed) {
                    runCatching { player.start() }
                }
                textureView.post {
                    if (!isReleased) onFirstFrame()
                }
            }

            mp.setOnCompletionListener { player ->
                if (!isReleased && isResumed) {
                    runCatching {
                        player.seekTo(0)
                        player.start()
                    }
                }
            }

            mp.setOnErrorListener { _, _, _ -> true }
            mp.prepareAsync()
        } catch (_: Throwable) {
            releasePlayerOnly()
        }
    }

    fun updateViewport(textureView: TextureView, width: Int, height: Int) {
        pendingWidth = width
        pendingHeight = height
        if (!isReleased && videoWidth > 0 && videoHeight > 0 && width > 0 && height > 0) {
            applyCenterCropTransform(textureView, videoWidth, videoHeight, width, height)
        }
    }

    fun resumeIfReady() {
        val mp = mediaPlayer ?: return
        if (!isReleased && isPrepared) {
            runCatching {
                mp.setVolume(0f, 0f)
                if (!mp.isPlaying) mp.start()
            }
        }
    }

    fun pauseIfPlaying() {
        val mp = mediaPlayer ?: return
        if (!isReleased && isPrepared) {
            runCatching {
                if (mp.isPlaying) mp.pause()
            }
        }
    }

    private fun releasePlayerOnly() {
        isReleased = true
        isPrepared = false
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnInfoListener(null) }
            runCatching { mp.setOnVideoSizeChangedListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        surface?.let { s -> runCatching { s.release() } }
        surface = null
    }

    fun release() {
        releasePlayerOnly()
        pendingTextureView = null
        pendingSurfaceTexture = null
        pendingOnFirstFrame = null
    }

    private fun applyCenterCropTransform(
        textureView: TextureView,
        videoW: Int,
        videoH: Int,
        viewW: Int,
        viewH: Int
    ) {
        if (videoW <= 0 || videoH <= 0 || viewW <= 0 || viewH <= 0) return
        val viewRatio = viewW.toFloat() / viewH.toFloat()
        val videoRatio = videoW.toFloat() / videoH.toFloat()
        val scaleX: Float
        val scaleY: Float
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        textureView.setTransform(matrix)
    }
}
