package com.yarismirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/** User-enabled gesture bridge. Only explicit car-screen gestures are forwarded. */
class YarisAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit().putBoolean("accessibility_ready", true).apply()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit().putBoolean("accessibility_ready", false).apply()
        super.onDestroy()
    }

    private fun tap(nx: Float, ny: Float) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val x = (nx.coerceIn(0f, 1f) * w).coerceIn(1f, w - 1f)
        val y = (ny.coerceIn(0f, 1f) * h).coerceIn(1f, h - 1f)
        val path = Path().apply { moveTo(x, y); lineTo(x + 1f, y + 1f) }
        dispatch(path, 65L)
    }

    private fun swipe(dx: Float, dy: Float, duration: Long) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f
        val startX = (cx + if (dx < 0) w * 0.28f else if (dx > 0) -w * 0.28f else 0f).coerceIn(2f, w - 2f)
        val startY = (cy + if (dy < 0) h * 0.28f else if (dy > 0) -h * 0.28f else 0f).coerceIn(2f, h - 2f)
        val endX = (startX + dx.coerceIn(-1f, 1f) * w * 0.45f).coerceIn(2f, w - 2f)
        val endY = (startY + dy.coerceIn(-1f, 1f) * h * 0.45f).coerceIn(2f, h - 2f)
        dispatch(Path().apply { moveTo(startX, startY); lineTo(endX, endY) }, duration)
    }

    private fun dispatch(path: Path, duration: Long) {
        if (Build.VERSION.SDK_INT >= 24) {
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(50L, 900L)))
                .build()
            dispatchGesture(gesture, null, null)
        }
    }

    companion object {
        @Volatile private var instance: YarisAccessibilityService? = null
        fun performTap(nx: Float, ny: Float) { instance?.tap(nx, ny) }
        fun performScroll(distanceX: Float, distanceY: Float) {
            val service = instance ?: return
            val dx = if (kotlin.math.abs(distanceX) > kotlin.math.abs(distanceY)) -distanceX.signUnit() else 0f
            val dy = if (kotlin.math.abs(distanceY) >= kotlin.math.abs(distanceX)) -distanceY.signUnit() else 0f
            service.swipe(dx, dy, 280L)
        }
        fun performFling(velocityX: Float, velocityY: Float) {
            instance?.swipe(-velocityX.signUnit(), -velocityY.signUnit(), 420L)
        }
        fun performBack() { instance?.performGlobalAction(GLOBAL_ACTION_BACK) }
        fun performHome() { instance?.performGlobalAction(GLOBAL_ACTION_HOME) }
        private fun Float.signUnit(): Float = when { this > 0f -> 1f; this < 0f -> -1f; else -> 0f }
    }
}
