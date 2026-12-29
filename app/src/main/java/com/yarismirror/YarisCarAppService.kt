package com.yarismirror

import android.app.Presentation
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * YARIS MIRROR car-side web surface.
 *
 * Android Auto only provides a raw drawing surface to approved navigation-category
 * car apps. The WebView is rendered into a VirtualDisplay attached to that surface.
 * Video is intended for parked use only; this app does not fake vehicle speed or
 * bypass Android Auto driving restrictions.
 */
class YarisCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator =
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
            .putString("car_app_event", "onCreateSession")
            .putString("car_app_details", "Android Auto เรียก YarisCarAppService แล้ว")
            .putLong("car_app_event_at", System.currentTimeMillis())
            .apply()
        return YarisWebSession()
    }
}

private class YarisWebSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = YarisWebScreen(carContext)
}

private class YarisWebScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var webView: WebView? = null
    private var frame: FrameLayout? = null
    private var surfaceSize: Triple<Int, Int, Int>? = null
    private var lastUrlStamp = 0L
    private var lastSearchStamp = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val urlPoll = object : Runnable {
        override fun run() {
            val prefs = carContext.getSharedPreferences("yaris_car", 0)
            val stamp = prefs.getLong("pending_at", 0L)
            if (stamp > lastUrlStamp) {
                val url = prefs.getString("pending_url", null)
                if (!url.isNullOrBlank() && validWebUrl(url)) {
                    lastUrlStamp = stamp
                    prefs.edit().putString("last_url", url).putLong("last_consumed_at", stamp).apply()
                    webView?.loadUrl(url)
                }
            }

            // Phone-to-car search bridge: the phone owns text entry; the car WebView
            // receives only the query and submits it to YouTube's mobile search form.
            val searchStamp = prefs.getLong("remote_search_at", 0L)
            if (searchStamp > lastSearchStamp) {
                val query = prefs.getString("remote_search_query", "").orEmpty()
                lastSearchStamp = searchStamp
                if (query.isNotBlank()) submitYoutubeSearch(query)
            }
            handler.postDelayed(this, 800L)
        }
    }

    private fun submitYoutubeSearch(query: String) {
        val encoded = org.json.JSONObject.quote(query)
        val script = """
            (function() {
              var q = $encoded;
              var input = document.querySelector('input#search, input[name="search_query"], input[aria-label*="Search"]');
              if (!input) { location.href = 'https://m.youtube.com/results?search_query=' + encodeURIComponent(q); return; }
              input.focus();
              input.value = q;
              input.dispatchEvent(new Event('input', {bubbles:true}));
              input.dispatchEvent(new Event('change', {bubbles:true}));
              var form = input.closest('form');
              if (form) form.submit();
              else location.href = 'https://m.youtube.com/results?search_query=' + encodeURIComponent(q);
            })();
        """.trimIndent()
        webView?.evaluateJavascript(script, null)
    }

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        val prefs = carContext.getSharedPreferences("yaris_car", 0)
        lastUrlStamp = prefs.getLong("last_consumed_at", 0L)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                handler.post(urlPoll)
            }
            override fun onDestroy(owner: LifecycleOwner) {
                handler.removeCallbacks(urlPoll)
                releaseDisplay()
            }
        })
    }

    private fun recordCarEvent(event: String, details: String = "") {
        carContext.getSharedPreferences("yaris_car", 0).edit()
            .putString("car_app_event", event)
            .putString("car_app_details", details)
            .putLong("car_app_event_at", System.currentTimeMillis())
            .apply()
    }

    override fun onGetTemplate(): Template {
        recordCarEvent("onGetTemplate", "Car App screen ถูกเปิดและกำลังส่ง NavigationTemplate")
        val actions = ActionStrip.Builder()
            .addAction(Action.Builder().setTitle("ย้อนกลับ").setOnClickListener {
                if (webView?.canGoBack() == true) webView?.goBack()
            }.build())
            .addAction(Action.Builder().setTitle("หน้าแรก").setOnClickListener {
                webView?.loadUrl("https://m.youtube.com")
            }.build())
            .addAction(Action.Builder().setTitle("รีโหลด").setOnClickListener {
                webView?.reload()
            }.build())
            .build()
        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .build()
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface
        if (surface == null) {
            recordCarEvent("onSurfaceAvailable: no surface", "Android Auto เรียกหน้าจอ แต่ไม่ได้ส่ง Surface มา")
            return
        }
        recordCarEvent(
            "onSurfaceAvailable",
            "ได้รับ Surface ${container.width}×${container.height} @ ${container.dpi} dpi"
        )
        val newSize = Triple(container.width, container.height, container.dpi)
        if (virtualDisplay != null && surfaceSize == newSize) {
            virtualDisplay?.surface = surface
            return
        }

        releaseDisplay()
        val manager = carContext.getSystemService(DisplayManager::class.java)
        val display = manager.createVirtualDisplay(
            "YARIS_MIRROR_WEB",
            container.width,
            container.height,
            container.dpi,
            surface,
            0
        ) ?: return
        virtualDisplay = display
        surfaceSize = newSize

        val page = Presentation(
            carContext,
            display.display,
            android.R.style.Theme_DeviceDefault_NoActionBar
        )
        val root = FrameLayout(page.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        val browser = WebView(page.context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        root.addView(browser, FrameLayout.LayoutParams(-1, -1))
        page.setContentView(root)
        page.setOnDismissListener { if (presentation === page) presentation = null }
        try {
            page.show()
        } catch (_: Exception) {
            display.release()
            virtualDisplay = null
            surfaceSize = null
            return
        }

        presentation = page
        frame = root
        webView = browser
        val prefs = carContext.getSharedPreferences("yaris_car", 0)
        val initial = prefs.getString("last_url", "https://m.youtube.com") ?: "https://m.youtube.com"
        browser.loadUrl(if (validWebUrl(initial)) initial else "https://m.youtube.com")
        val pending = prefs.getString("pending_url", null)
        val stamp = prefs.getLong("pending_at", 0L)
        if (stamp > lastUrlStamp && !pending.isNullOrBlank() && validWebUrl(pending)) {
            lastUrlStamp = stamp
            prefs.edit().putString("last_url", pending).putLong("last_consumed_at", stamp).apply()
            browser.loadUrl(pending)
        }
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        recordCarEvent("onSurfaceDestroyed", "Android Auto ทำลาย Surface ของจอรถ")
        virtualDisplay?.surface = null
    }

    private fun releaseDisplay() {
        try { webView?.stopLoading() } catch (_: Exception) {}
        try { webView?.destroy() } catch (_: Exception) {}
        webView = null
        frame = null
        try { presentation?.dismiss() } catch (_: Exception) {}
        presentation = null
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        surfaceSize = null
    }

    private fun validWebUrl(value: String): Boolean {
        val uri = android.net.Uri.parse(value)
        return (uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()
    }
}
