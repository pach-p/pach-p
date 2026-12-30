package com.yarismirror

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Surface

/** User-consented MediaProjection renderer for the active car surface. */
class ProjectionService : Service() {
    companion object {
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_DATA = "projection_result_data"
        const val EXTRA_SURFACE = "projection_surface"
        const val EXTRA_WIDTH = "projection_width"
        const val EXTRA_HEIGHT = "projection_height"
        const val EXTRA_DPI = "projection_dpi"
        const val ACTION_ATTACH_SURFACE = "com.yarismirror.projection.ATTACH"
        const val ACTION_DETACH_SURFACE = "com.yarismirror.projection.DETACH"
        const val ACTION_STOP = "com.yarismirror.projection.STOP"
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var targetSurface: Surface? = null
    private var targetWidth = 0
    private var targetHeight = 0
    private var targetDpi = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_DETACH_SURFACE -> {
                targetSurface = null
                display?.setSurface(null)
                record("SURFACE_DETACHED", "Waiting for the car surface")
                return START_NOT_STICKY
            }
            ACTION_ATTACH_SURFACE -> {
                val incoming = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(EXTRA_SURFACE, Surface::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_SURFACE)
                }
                if (incoming != null && incoming.isValid) {
                    targetSurface = incoming
                    targetWidth = intent.getIntExtra(EXTRA_WIDTH, 0)
                    targetHeight = intent.getIntExtra(EXTRA_HEIGHT, 0)
                    targetDpi = intent.getIntExtra(EXTRA_DPI, resources.displayMetrics.densityDpi)
                    attachOrResize()
                } else record("SURFACE_INVALID", "Invalid surface intent")
                return START_NOT_STICKY
            }
        }

        if (projection != null) return START_NOT_STICKY
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            record("CONSENT_MISSING", "Start screen sharing from the phone first")
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    record("PROJECTION_STOPPED", "System stopped screen capture")
                    stopSelf()
                }
            }, mainHandler)
            record("PROJECTION_READY", "Waiting for Android for Cars surface")
            attachOrResize()
        } catch (error: Exception) {
            record("PROJECTION_FAILED", error.message ?: "Could not start MediaProjection")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun attachOrResize() {
        val surface = targetSurface
        val mediaProjection = projection
        if (surface == null || !surface.isValid || mediaProjection == null ||
            targetWidth <= 0 || targetHeight <= 0) return

        val current = display
        if (current != null) {
            try {
                current.resize(targetWidth, targetHeight, targetDpi)
                current.setSurface(surface)
                record("PROJECTION_ATTACHED", "${targetWidth}x${targetHeight}")
            } catch (error: Exception) {
                record("SURFACE_ATTACH_FAILED", error.message ?: "Unable to update virtual display")
            }
            return
        }

        try {
            display = mediaProjection.createVirtualDisplay(
                "AutoLink-Car-Screen",
                targetWidth,
                targetHeight,
                targetDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                mainHandler
            )
            record(
                if (display != null) "PROJECTION_ATTACHED" else "VIRTUAL_DISPLAY_FAILED",
                "${targetWidth}x${targetHeight}"
            )
        } catch (error: Exception) {
            record("VIRTUAL_DISPLAY_FAILED", error.message ?: "createVirtualDisplay failed")
        }
    }

    private fun startForegroundCompat() {
        val channelId = "autolink_projection"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId, "Auto Link screen projection", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder.setContentTitle("Auto Link กำลังแชร์หน้าจอ")
            .setContentText("กำลังส่งภาพไปยัง Surface ที่จอรถอนุญาต")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(18, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(18, notification)
    }

    private fun record(event: String, details: String) {
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
            .putString("projection_event", event)
            .putString("projection_details", details.take(240))
            .putLong("projection_event_at", System.currentTimeMillis())
            .apply()
    }

    override fun onDestroy() {
        try { display?.setSurface(null) } catch (_: Exception) { }
        try { display?.release() } catch (_: Exception) { }
        display = null
        try { projection?.stop() } catch (_: Exception) { }
        projection = null
        targetSurface = null
        super.onDestroy()
    }
}
