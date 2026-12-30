package com.yarismirror

import android.app.Presentation
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Surface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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

/**
 * Browser rendered through the Android for Cars navigation surface.
 *
 * Important: SurfaceCallback is a navigation/map surface API. Hosts may reject
 * this app or omit touch callbacks. It is not a general-purpose video projection
 * API and cannot bypass Android Auto host policy.
 */
class WebViewCarScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var webView: WebView? = null
    private var browserRoot: FrameLayout? = null
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var currentSurface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var surfaceDpi = 0
    private var lastUrlStamp = 0L
    private var lastSearchStamp = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val pollBridge = object : Runnable {
        override fun run() {
            val prefs = carContext.getSharedPreferences(PREFS, 0)
            val stamp = prefs.getLong("pending_at", 0L)
            if (stamp > lastUrlStamp) {
                val url = prefs.getString("pending_url", null)
                if (!url.isNullOrBlank() && isHttpUrl(url)) {
                    lastUrlStamp = stamp
                    prefs.edit().putString("last_url", url)
                        .putLong("last_consumed_at", stamp).apply()
                    webView?.loadUrl(url)
                }
            }

            val searchStamp = prefs.getLong("remote_search_at", 0L)
            if (searchStamp > lastSearchStamp) {
                lastSearchStamp = searchStamp
                val query = prefs.getString("remote_search_query", "").orEmpty()
                if (query.isNotBlank()) {
                    val encoded = Uri.encode(query)
                    webView?.loadUrl("https://m.youtube.com/results?search_query=$encoded")
                }
            }
            handler.postDelayed(this, 500L)
        }
    }

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        lastUrlStamp = carContext.getSharedPreferences(PREFS, 0)
            .getLong("last_consumed_at", 0L)

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                handler.post(pollBridge)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                handler.removeCallbacks(pollBridge)
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
                releaseBrowserAndDisplay()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
            .addAction(Action.Builder().setTitle("Back").setOnClickListener {
                if (webView?.canGoBack() == true) webView?.goBack()
            }.build())
            .addAction(Action.Builder().setTitle("YouTube").setOnClickListener {
                loadUrl("https://m.youtube.com")
            }.build())
            .addAction(Action.Builder().setTitle("Reload").setOnClickListener {
                webView?.reload()
            }.build())
            .build()

        val mapControls = ActionStrip.Builder()
            // Android for Cars delivers map-surface scroll/fling callbacks only
            // while the host is in pan mode. This standard action enables that mode.
            .addAction(Action.Builder(Action.PAN).build())
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .setMapActionStrip(mapControls)
            .setPanModeListener { isInPanMode ->
                record("PAN_MODE", if (isInPanMode) "enabled" else "disabled")
            }
            .build()
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface
        if (surface == null || !surface.isValid ||
            container.width <= 0 || container.height <= 0 || container.dpi <= 0
        ) {
            record("SURFACE_INVALID", "Surface or dimensions are invalid")
            return
        }

        record("SURFACE_AVAILABLE", "${container.width}x${container.height} @ ${container.dpi}dpi")
        val sameGeometry = virtualDisplay != null &&
            surfaceWidth == container.width &&
            surfaceHeight == container.height &&
            surfaceDpi == container.dpi

        if (sameGeometry) {
            virtualDisplay?.setSurface(surface)
            currentSurface = surface
            return
        }

        releaseBrowserAndDisplay()
        surfaceWidth = container.width
        surfaceHeight = container.height
        surfaceDpi = container.dpi
        currentSurface = surface

        val manager = carContext.getSystemService(DisplayManager::class.java)
        val display = try {
            manager.createVirtualDisplay(
                "AutoLink-Car-Browser",
                surfaceWidth,
                surfaceHeight,
                surfaceDpi,
                surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
            )
        } catch (error: RuntimeException) {
            record("VIRTUAL_DISPLAY_FAILED", error.message ?: "createVirtualDisplay failed")
            null
        }

        if (display == null) {
            record("VIRTUAL_DISPLAY_FAILED", "DisplayManager.createVirtualDisplay returned null")
            currentSurface = null
            return
        }
        virtualDisplay = display

        val page = Presentation(
            carContext,
            display.display,
            android.R.style.Theme_DeviceDefault_NoActionBar
        )
        val root = FrameLayout(page.context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        browserRoot = root

        val browser = WebView(page.context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            // Keep the platform WebView's current Chromium UA. A hard-coded
            // desktop Chrome UA quickly becomes stale and can break YouTube.
            // Lab prototype: allow HTML5 media elements to start without a second tap.
            // Actual playback still depends on the WebView provider and the loaded site.
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean = request.url.scheme !in listOf("http", "https")
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) record("PAGE_TITLE", title.take(180))
                }

                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    val rootView = browserRoot ?: run {
                        callback.onCustomViewHidden()
                        return
                    }
                    if (fullscreenView != null) {
                        callback.onCustomViewHidden()
                        return
                    }
                    fullscreenView = view
                    fullscreenCallback = callback
                    rootView.removeView(this@apply)
                    rootView.addView(
                        view,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    presentation?.window?.decorView?.systemUiVisibility =
                        (View.SYSTEM_UI_FLAG_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
                }

                override fun onHideCustomView() {
                    val rootView = browserRoot ?: return
                    val full = fullscreenView ?: return
                    rootView.removeView(full)
                    rootView.addView(
                        this@apply,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    fullscreenView = null
                    fullscreenCallback?.onCustomViewHidden()
                    fullscreenCallback = null
                    presentation?.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                }
            }
        }

        root.addView(browser, FrameLayout.LayoutParams(-1, -1))
        page.setContentView(root)
        page.setOnDismissListener {
            if (presentation === page) presentation = null
        }

        try {
            page.show()
        } catch (error: RuntimeException) {
            record("PRESENTATION_FAILED", error.message ?: "Presentation.show failed")
            browser.destroy()
            display.release()
            virtualDisplay = null
            currentSurface = null
            return
        }

        presentation = page
        webView = browser
        val prefs = carContext.getSharedPreferences(PREFS, 0)
        val initial = prefs.getString("last_url", DEFAULT_URL) ?: DEFAULT_URL
        browser.loadUrl(if (isHttpUrl(initial)) initial else DEFAULT_URL)

        val pending = prefs.getString("pending_url", null)
        val pendingStamp = prefs.getLong("pending_at", 0L)
        if (pendingStamp > lastUrlStamp && !pending.isNullOrBlank() && isHttpUrl(pending)) {
            lastUrlStamp = pendingStamp
            prefs.edit().putString("last_url", pending)
                .putLong("last_consumed_at", pendingStamp).apply()
            browser.loadUrl(pending)
        }
    }

    override fun onClick(x: Float, y: Float) {
        val view = webView ?: return
        if (view.width <= 0 || view.height <= 0) return
        val px = x.coerceIn(0f, (view.width - 1).toFloat())
        val py = y.coerceIn(0f, (view.height - 1).toFloat())
        val downTime = android.os.SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(
            downTime, downTime, MotionEvent.ACTION_DOWN, px, py, 0
        )
        view.dispatchTouchEvent(down)
        down.recycle()

        val upTime = android.os.SystemClock.uptimeMillis()
        val up = MotionEvent.obtain(
            downTime, upTime.coerceAtLeast(downTime), MotionEvent.ACTION_UP, px, py, 0
        )
        view.dispatchTouchEvent(up)
        up.recycle()
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        val view = webView ?: return
        // SurfaceCallback reports scroll deltas, not raw finger coordinates.
        // Apply the host-provided delta to the browser's scroll position.
        view.scrollBy(distanceX.toInt(), distanceY.toInt())
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        webView?.flingScroll(velocityX.toInt(), velocityY.toInt())
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        record("SURFACE_DESTROYED", "Host is releasing the car surface")
        virtualDisplay?.setSurface(null)
        // SurfaceContainer.surface is owned by the car host. Detach it from
        // our VirtualDisplay, but never release the host-owned Surface here.
        currentSurface = null
        releaseBrowserAndDisplay()
    }

    private fun loadUrl(url: String) {
        if (!isHttpUrl(url)) return
        carContext.getSharedPreferences(PREFS, 0).edit()
            .putString("last_url", url).apply()
        webView?.loadUrl(url)
    }

    private fun isHttpUrl(value: String): Boolean {
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return false
        return uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank()
    }

    private fun record(event: String, details: String = "") {
        carContext.getSharedPreferences(PREFS, 0).edit()
            .putString("car_app_event", event)
            .putString("car_app_details", details.take(240))
            .putLong("car_app_event_at", System.currentTimeMillis())
            .apply()
    }

    private fun releaseBrowserAndDisplay() {
        try { webView?.stopLoading() } catch (_: RuntimeException) {}
        try { webView?.onPause() } catch (_: RuntimeException) {}
        try { webView?.destroy() } catch (_: RuntimeException) {}
        webView = null
        browserRoot = null
        fullscreenView = null
        fullscreenCallback = null

        try { presentation?.dismiss() } catch (_: RuntimeException) {}
        presentation = null

        try { virtualDisplay?.setSurface(null) } catch (_: RuntimeException) {}
        try { virtualDisplay?.release() } catch (_: RuntimeException) {}
        virtualDisplay = null

        // Do not release SurfaceContainer.surface: its lifetime belongs to the host.
        currentSurface = null
        surfaceWidth = 0
        surfaceHeight = 0
        surfaceDpi = 0
    }

    companion object {
        private const val PREFS = "yaris_car"
        private const val DEFAULT_URL = "https://m.youtube.com"
    }
}
