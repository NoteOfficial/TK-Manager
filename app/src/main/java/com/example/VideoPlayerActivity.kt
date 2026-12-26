package com.example

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.OrientationEventListener
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.DlnaCastEngine
import com.example.data.PreferencesRepository
import com.example.ui.theme.ApkSplitTheme
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Built-in Video Player with Picture-in-Picture (PiP), LAN DLNA Casting,
 * 180° landscape gravity rotation, and orientation lock button.
 */
class VideoPlayerActivity : ComponentActivity() {
    private val dlnaEngine = DlnaCastEngine()
    private var orientationLocked = false
    private var orientationListener: OrientationEventListener? = null
    private var isInPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val videoPath = intent?.getStringExtra(EXTRA_VIDEO_PATH).orEmpty()
        val videoFile = File(videoPath)
        val bootTheme = PreferencesRepository.readBootThemeMode(this)

        // 180° landscape gravity rotation listener
        orientationListener = object : OrientationEventListener(this, SensorManager.SENSOR_DELAY_NORMAL) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientationLocked || orientation == ORIENTATION_UNKNOWN) return
                val cur = requestedOrientation
                if (cur == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    || cur == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                    || cur == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                ) {
                    if (orientation in 60..120) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                    } else if (orientation in 240..300) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                }
            }
        }
        orientationListener?.enable()

        setContent {
            ApkSplitTheme(themeMode = bootTheme) {
                val extras = LocalNeonExtras.current
                val scope = rememberCoroutineScope()
                var locked by remember { mutableStateOf(false) }
                var showCastDialog by remember { mutableStateOf(false) }
                var castDevices by remember { mutableStateOf<List<DlnaCastEngine.CastDevice>>(emptyList()) }
                var scanningCast by remember { mutableStateOf(false) }
                var castStatus by remember { mutableStateOf("") }
                var activeCastDevice by remember { mutableStateOf<DlnaCastEngine.CastDevice?>(null) }

                DisposableEffect(Unit) {
                    onDispose {
                        dlnaEngine.stopLocalMediaServer()
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                if (videoFile.exists()) {
                                    setVideoURI(Uri.fromFile(videoFile))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        start()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize().align(Alignment.Center)
                    )

                    if (!isInPip) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.62f))
                                .statusBarsPadding()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { finish() }, modifier = Modifier.testTag("video_back_btn")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    videoFile.name.ifBlank { "Video" },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (castStatus.isNotBlank()) {
                                    Text(castStatus, color = extras.primaryGlow, fontSize = 10.sp)
                                }
                            }
                            // Orientation lock / landscape 180° toggle
                            IconButton(
                                onClick = {
                                    locked = !locked
                                    orientationLocked = locked
                                    requestedOrientation = if (locked) {
                                        ActivityInfo.SCREEN_ORIENTATION_LOCKED
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                },
                                modifier = Modifier.testTag("video_rotate_lock_btn")
                            ) {
                                Icon(
                                    if (locked) Icons.Filled.ScreenLockRotation else Icons.Filled.ScreenRotation,
                                    contentDescription = if (locked) "Unlock orientation" else "Lock / Landscape 180°",
                                    tint = if (locked) extras.warningGlow else Color.White
                                )
                            }
                            // Picture-in-Picture button
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                IconButton(
                                    onClick = { enterPipSafe() },
                                    modifier = Modifier.testTag("video_pip_btn")
                                ) {
                                    Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                                }
                            }
                            // DLNA LAN Cast button
                            IconButton(
                                onClick = {
                                    showCastDialog = true
                                    scanningCast = true
                                    scope.launch {
                                        val devs = withContext(Dispatchers.IO) { dlnaEngine.discoverDevices(3500) }
                                        castDevices = devs
                                        scanningCast = false
                                    }
                                },
                                modifier = Modifier.testTag("video_dlna_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Cast,
                                    contentDescription = "Cast to LAN DLNA TV",
                                    tint = if (activeCastDevice != null) extras.primaryGlow else Color.White
                                )
                            }
                        }
                    }

                    if (showCastDialog) {
                        AlertDialog(
                            onDismissRequest = { showCastDialog = false },
                            containerColor = extras.surface,
                            shape = RoundedCornerShape(4.dp),
                            title = { Text("LAN DLNA Cast", color = extras.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
                            text = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        when {
                                            scanningCast -> "Scanning LAN for DLNA/UPnP renderers..."
                                            castDevices.isEmpty() -> "No DLNA devices found on this Wi-Fi network."
                                            else -> "Select a device to cast ${videoFile.name}:"
                                        },
                                        color = extras.textMuted,
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    LazyColumn(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                                        items(castDevices) { dev ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(extras.background, RoundedCornerShape(4.dp))
                                                    .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                                    .clickable {
                                                        scope.launch {
                                                            castStatus = "Connecting to ${dev.friendlyName}..."
                                                            val res = withContext(Dispatchers.IO) {
                                                                dlnaEngine.castVideo(dev, videoFile)
                                                            }
                                                            castStatus = res.message
                                                            if (res.success) activeCastDevice = dev
                                                            showCastDialog = false
                                                        }
                                                    }
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Filled.Cast, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Text(dev.friendlyName, color = extras.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    Text("${dev.host}:${dev.port}", color = extras.textMuted, fontSize = 10.sp)
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                        }
                                    }
                                    if (activeCastDevice != null) {
                                        Button(
                                            onClick = {
                                                val dev = activeCastDevice ?: return@Button
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { dlnaEngine.stopCast(dev) }
                                                    activeCastDevice = null
                                                    castStatus = "Cast stopped"
                                                    showCastDialog = false
                                                }
                                            },
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Stop Casting")
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    scanningCast = true
                                    scope.launch {
                                        castDevices = withContext(Dispatchers.IO) { dlnaEngine.discoverDevices(3500) }
                                        scanningCast = false
                                    }
                                }) {
                                    Text("Rescan", color = extras.primaryGlow)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCastDialog = false }) {
                                    Text("Close", color = extras.textMuted)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPipSafe()
        }
    }

    private fun enterPipSafe() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onDestroy() {
        orientationListener?.disable()
        dlnaEngine.stopLocalMediaServer()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_VIDEO_PATH = "extra_video_path"
    }
}
