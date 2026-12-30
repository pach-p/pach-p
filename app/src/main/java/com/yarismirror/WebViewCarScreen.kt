package com.yarismirror

import android.content.Intent
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/** Lab projection endpoint. Host controls surface availability and pan gestures. */
class WebViewCarScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
                detachSurface()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val actions = ActionStrip.Builder()
            .addAction(Action.Builder().setTitle("Back").setOnClickListener {
                YarisAccessibilityService.performBack()
            }.build())
            .addAction(Action.Builder().setTitle("Home").setOnClickListener {
                YarisAccessibilityService.performHome()
            }.build())
            .build()
        val pan = ActionStrip.Builder().addAction(Action.Builder(Action.PAN).build()).build()
        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .setMapActionStrip(pan)
            .setPanModeListener { }
            .build()
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface
        if (surface == null || !surface.isValid || container.width <= 0 || container.height <= 0) {
            record("SURFACE_INVALID", "Host supplied no valid surface")
            return
        }
        surfaceWidth = container.width
        surfaceHeight = container.height
        val attach = Intent(carContext, ProjectionService::class.java).apply {
            action = ProjectionService.ACTION_ATTACH_SURFACE
            putExtra(ProjectionService.EXTRA_SURFACE, surface)
            putExtra(ProjectionService.EXTRA_WIDTH, container.width)
            putExtra(ProjectionService.EXTRA_HEIGHT, container.height)
            putExtra(ProjectionService.EXTRA_DPI, container.dpi)
        }
        try {
            carContext.startService(attach)
            record("SURFACE_AVAILABLE", "${container.width}x${container.height} @ ${container.dpi}dpi")
        } catch (error: Exception) {
            record("SURFACE_ATTACH_FAILED", error.message ?: "Unable to attach surface")
        }
    }

    override fun onClick(x: Float, y: Float) {
        if (surfaceWidth > 0 && surfaceHeight > 0) {
            YarisAccessibilityService.performTap(x / surfaceWidth, y / surfaceHeight)
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        YarisAccessibilityService.performScroll(distanceX, distanceY)
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        YarisAccessibilityService.performFling(velocityX, velocityY)
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        detachSurface()
        record("SURFACE_DESTROYED", "Host released navigation surface")
    }

    private fun detachSurface() {
        try {
            carContext.startService(
                Intent(carContext, ProjectionService::class.java)
                    .setAction(ProjectionService.ACTION_DETACH_SURFACE)
            )
        } catch (_: Exception) { }
        surfaceWidth = 0
        surfaceHeight = 0
    }

    private fun record(event: String, details: String) {
        carContext.getSharedPreferences("yaris_car", 0).edit()
            .putString("car_app_event", event)
            .putString("car_app_details", details.take(240))
            .putLong("car_app_event_at", System.currentTimeMillis())
            .apply()
    }
}
