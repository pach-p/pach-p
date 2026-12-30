package com.yarismirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

/**
 * Optional user-enabled accessibility helper.
 * Gestures are only dispatched after the user explicitly enables this service.
 * Android Auto surface input should continue to be handled by the car-app host
 * and the in-app WebView, not bridged to arbitrary phone apps.
 */
class YarisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun tap(x: Float, y: Float): Boolean {
        if (!isEnabledAndValid(x, y)) return false
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun swipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        if (!isEnabledAndValid(startX, startY) ||
            !isEnabledAndValid(endX, endY)
        ) return false
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val duration = durationMs.coerceIn(MIN_SWIPE_DURATION_MS, MAX_SWIPE_DURATION_MS)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun isEnabledAndValid(x: Float, y: Float): Boolean =
        x.isFinite() && y.isFinite() && x >= 0f && y >= 0f

    companion object {
        @Volatile
        var instance: YarisAccessibilityService? = null
            private set

        private const val TAP_DURATION_MS = 80L
        private const val MIN_SWIPE_DURATION_MS = 80L
        private const val MAX_SWIPE_DURATION_MS = 2_000L
    }
}
