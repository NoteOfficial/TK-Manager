package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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

/**
 * Hardware-accelerated, silent, seamlessly looping raw MP4 background video using TextureView.
 * Uses center-crop Matrix scaling so the video fills any container size without distortion or bars.
 * Automatically pauses/resumes with lifecycle and releases resources immediately when unmounted.
 */
@Composable
fun LoopingMutedVideoBackground(
    @RawRes rawResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isVideoReady by remember(rawResId) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "bg_video_fade_in"
    )

    val playerHolder = remember(rawResId) { LoopingVideoHolder() }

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
                            playerHolder.attachAndStart(
                                context = context.applicationContext,
                                rawResId = rawResId,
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

private class LoopingVideoHolder {
    private var mediaPlayer: MediaPlayer? = null
    private var surface: Surface? = null
    private var videoWidth: Int = 0
    private var videoHeight: Int = 0
    private var isPrepared: Boolean = false
    private var isReleased: Boolean = false
    var isResumed: Boolean = true

    fun attachAndStart(
        context: android.content.Context,
        @RawRes rawResId: Int,
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        viewWidth: Int,
        viewHeight: Int,
        onFirstFrame: () -> Unit
    ) {
        release()
        isReleased = false
        isPrepared = false

        val newSurface = Surface(surfaceTexture)
        surface = newSurface

        val mp = MediaPlayer()
        mediaPlayer = mp

        try {
            val afd = context.resources.openRawResourceFd(rawResId)
            afd.use { descriptor ->
                mp.setDataSource(
                    descriptor.fileDescriptor,
                    descriptor.startOffset,
                    descriptor.length
                )
            }
            mp.setSurface(newSurface)
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)

            mp.setOnVideoSizeChangedListener { _, w, h ->
                if (!isReleased && w > 0 && h > 0) {
                    videoWidth = w
                    videoHeight = h
                    applyCenterCropTransform(textureView, w, h, textureView.width.coerceAtLeast(viewWidth), textureView.height.coerceAtLeast(viewHeight))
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
                // Fallback reveal in case OEM codec skips MEDIA_INFO_VIDEO_RENDERING_START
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

            mp.setOnErrorListener { _, _, _ ->
                // Recover gracefully without crashing or disturbing UI
                true
            }

            mp.prepareAsync()
        } catch (_: Throwable) {
            release()
        }
    }

    fun updateViewport(textureView: TextureView, width: Int, height: Int) {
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

    fun release() {
        isReleased = true
        isPrepared = false
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnInfoListener(null) }
            runCatching { mp.setOnVideoSizeChangedListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        surface?.let { s ->
            runCatching { s.release() }
        }
        surface = null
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
