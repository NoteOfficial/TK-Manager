package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ActivityRecordState(
    val currentPackage: String = "com.tkofficialdev.apksplitdev",
    val currentClass: String = "com.example.MainActivity",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val hideNotification: Boolean = false,
    val history: List<String> = listOf("com.tkofficialdev.apksplitdev / com.example.MainActivity")
)

/**
 * In-app activity history tracker (no AccessibilityService or overlay permission required).
 */
object ActivityRecordTracker {
    private val _state = MutableStateFlow(ActivityRecordState())
    val state: StateFlow<ActivityRecordState> = _state.asStateFlow()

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
    }

    fun setHideNotification(hide: Boolean) {
        _state.update { it.copy(hideNotification = hide) }
    }
}
