package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import java.lang.ref.WeakReference

data class ActivityRecordState(
    val currentPackage: String = "com.tkofficialdev.apksplitdev",
    val currentClass: String = "com.example.MainActivity",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val floatingWindowEnabled: Boolean = false,
    val hideNotification: Boolean = false,
    val history: List<String> = emptyList()
)

object ActivityRecordTracker {
    private val _state = MutableStateFlow(ActivityRecordState())
    val state: StateFlow<ActivityRecordState> = _state.asStateFlow()

    private var overlayViewRef: WeakReference<TextView>? = null

    private fun formatOverlayLabel(pkg: String, cls: String): String {
        return "TK Activity:\n$pkg\n$cls"
    }

    fun recordWindowChange(pkg: String, cls: String) {
        if (pkg.isBlank() || cls.isBlank()) return
        val entry = "$pkg / $cls"
        _state.update { st ->
            val updatedHist = (listOf(entry) + st.history.filterNot { it == entry }).take(25)
            st.copy(
                currentPackage = pkg,
                currentClass = cls,
                updatedAtMs = System.currentTimeMillis(),
                history = updatedHist
            )
        }
        val tv = overlayViewRef?.get()
        tv?.post {
            tv.setText(formatOverlayLabel(pkg, cls))
        }
    }

    fun setHideNotification(hide: Boolean) {
        _state.update { it.copy(hideNotification = hide) }
    }

    fun toggleFloatingOverlay(context: Context, enable: Boolean): Boolean {
        if (!enable) {
            removeOverlay(context)
            _state.update { it.copy(floatingWindowEnabled = false) }
            return true
        }
        if (!Settings.canDrawOverlays(context)) {
            return false
        }
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (overlayViewRef?.get() == null) {
                val appCtx = context.applicationContext
                val tv = TextView(appCtx).apply {
                    setText(formatOverlayLabel(_state.value.currentPackage, _state.value.currentClass))
                    textSize = 11f
                    setTextColor(0xFF00E5FF.toInt())
                    setBackgroundColor(0xDD070B14.toInt())
                    setPadding(24, 16, 24, 16)
                }
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = 24
                    y = 140
                }
                wm.addView(tv, params)
                overlayViewRef = WeakReference(tv)
            }
            _state.update { it.copy(floatingWindowEnabled = true) }
            true
        } catch (_: Throwable) {
            _state.update { it.copy(floatingWindowEnabled = false) }
            false
        }
    }

    private fun removeOverlay(context: Context) {
        overlayViewRef?.get()?.let { v ->
            runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.removeView(v)
            }
        }
        overlayViewRef = null
    }
}

class ApkSplitAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString().orEmpty()
            val cls = event.className?.toString().orEmpty()
            if (pkg.isNotBlank() && cls.isNotBlank()) {
                ActivityRecordTracker.recordWindowChange(pkg, cls)
            }
        }
    }

    override fun onInterrupt() {}

    companion object {
        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, ApkSplitAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
