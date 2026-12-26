package com.example.core

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Real-time UI Analysis engine:
 *  - Ring-buffered Activity & UI event logger
 *  - Live Android View hierarchy layout inspector (bounds, class, id, visibility, text)
 */
object UiAnalysisEngine {
    private const val MAX_LOGS = 200
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    data class ActivityLogEntry(
        val timestamp: String,
        val component: String,
        val event: String,
        val detail: String
    )

    data class LayoutNode(
        val depth: Int,
        val className: String,
        val resourceId: String,
        val bounds: String,
        val visibility: String,
        val isClickable: Boolean,
        val textPreview: String
    )

    private val _activityLogs = MutableStateFlow<List<ActivityLogEntry>>(emptyList())
    val activityLogs: StateFlow<List<ActivityLogEntry>> = _activityLogs.asStateFlow()

    private val _layoutSnapshot = MutableStateFlow<List<LayoutNode>>(emptyList())
    val layoutSnapshot: StateFlow<List<LayoutNode>> = _layoutSnapshot.asStateFlow()

    fun record(component: String, event: String, detail: String = "") {
        val entry = ActivityLogEntry(
            timestamp = timeFmt.format(Date()),
            component = component,
            event = event,
            detail = detail
        )
        val current = _activityLogs.value
        _activityLogs.value = (listOf(entry) + current).take(MAX_LOGS)
    }

    fun clearLogs() {
        _activityLogs.value = emptyList()
    }

    fun formatLogsForExport(): String {
        val sb = StringBuilder()
        for (entry in _activityLogs.value) {
            sb.append('[').append(entry.timestamp).append("] ")
                .append(entry.component).append(" • ").append(entry.event)
            if (entry.detail.isNotBlank()) {
                sb.append(" — ").append(entry.detail)
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    fun inspectCurrentLayout(activity: Activity?): List<LayoutNode> {
        val roots = ArrayList<View>()
        activity?.window?.decorView?.let { roots.add(it) }
        // Traverse overlay / dialog / popup windows when available
        try {
            val wmgClass = Class.forName("android.view.WindowManagerGlobal")
            val getInstance = wmgClass.getMethod("getInstance")
            val wmg = getInstance.invoke(null)
            val mViewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
            val views = mViewsField.get(wmg) as? List<*>
            views?.forEach { v ->
                if (v is View && !roots.contains(v)) roots.add(v)
            }
        } catch (_: Throwable) {
            // Silently ignore if restricted by hidden API policy on this OS build
        }
        if (roots.isEmpty()) return emptyList()
        val out = ArrayList<LayoutNode>(96)
        roots.forEachIndexed { idx, root ->
            if (idx > 0 && out.size < 220) {
                out.add(
                    LayoutNode(
                        depth = 0,
                        className = "OverlayWindow#$idx",
                        resourceId = "window_root_$idx",
                        bounds = "[0,0]-[${root.width},${root.height}] (${root.width}×${root.height})",
                        visibility = if (root.visibility == View.VISIBLE) "VISIBLE" else "HIDDEN",
                        isClickable = root.isClickable,
                        textPreview = "Modal / Popup / Floating Surface"
                    )
                )
            }
            traverse(root, if (idx > 0) 1 else 0, out, 220)
        }
        _layoutSnapshot.value = out
        val primary = roots.first()
        record(
            component = activity?.javaClass?.simpleName ?: "Window",
            event = "Layout Inspected",
            detail = "${out.size} node(s) across ${roots.size} window(s) (${primary.width}×${primary.height}px)"
        )
        return out
    }

    private fun traverse(view: View, depth: Int, out: MutableList<LayoutNode>, limit: Int) {
        if (out.size >= limit) return
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val resId = try {
            if (view.id != View.NO_ID) view.resources.getResourceEntryName(view.id) else ""
        } catch (_: Throwable) {
            ""
        }
        val vis = when (view.visibility) {
            View.VISIBLE -> "VISIBLE"
            View.INVISIBLE -> "INVISIBLE"
            else -> "GONE"
        }
        val textPreview = if (view is TextView) {
            view.text?.toString()?.take(48)?.replace('\n', ' ') ?: ""
        } else ""
        out.add(
            LayoutNode(
                depth = depth,
                className = view.javaClass.simpleName,
                resourceId = resId,
                bounds = "[${loc[0]},${loc[1]}]-[${loc[0] + view.width},${loc[1] + view.height}] (${view.width}×${view.height})",
                visibility = vis,
                isClickable = view.isClickable,
                textPreview = textPreview
            )
        )
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                traverse(view.getChildAt(i), depth + 1, out, limit)
                if (out.size >= limit) break
            }
        }
    }
}
