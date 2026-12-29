package com.yarismirror

import android.app.Activity
import android.app.AlertDialog
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.widget.Toast

/**
 * Auto Link's phone-side browser.
 *
 * A real secondary Android display can be used through Presentation. This is
 * independent of Android Auto: a normal Android Auto connection does not expose
 * its car screen as a Presentation display and does not provide arbitrary
 * WebView/video projection or remote touch injection.
 */
class BrowserActivity : Activity(), DisplayManager.DisplayListener {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var displayStatus: TextView
    private lateinit var root: LinearLayout
    private var externalPresentation: VideoPresentation? = null
    private var currentDisplayId: Int? = null
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private lateinit var displayManager: DisplayManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 12, 22)
        window.navigationBarColor = Color.BLACK
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        val warning = TextView(this).apply {
            text = "AUTO LINK BROWSER  •  ใช้วิดีโอเมื่อรถจอดสนิทเท่านั้น"
            setTextColor(Color.WHITE)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(15, 35, 60))
        }
        root.addView(warning)

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(6, 6, 6, 6)
            setBackgroundColor(Color.rgb(12, 20, 32))
        }

        address = EditText(this).apply {
            hint = "https://m.youtube.com"
            setSingleLine(true)
            setText(intent?.getStringExtra(EXTRA_URL) ?: "https://m.youtube.com")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(12, 4, 12, 4)
            setBackgroundColor(Color.rgb(30, 40, 55))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO) {
                    loadAddress()
                    true
                } else false
            }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, 52, 1f))
        bar.addView(Button(this).apply {
            text = "ไป"
            setOnClickListener { loadAddress() }
        })
        bar.addView(Button(this).apply {
            text = "YouTube"
            setOnClickListener {
                address.setText(YOUTUBE_URL)
                loadAddress()
            }
        })
        root.addView(bar)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(6, 0, 6, 4)
            setBackgroundColor(Color.rgb(12, 20, 32))
        }
        actions.addView(Button(this).apply {
            text = "ส่งหน้าเว็บไปจอภายนอก"
            setOnClickListener { showOnExternalDisplay() }
        }, LinearLayout.LayoutParams(0, 48, 1f))
        actions.addView(Button(this).apply {
            text = "ปิดจอภายนอก"
            setOnClickListener { closeExternalDisplay() }
        })
        root.addView(actions)

        displayStatus = TextView(this).apply {
            text = "กำลังตรวจหาจอภายนอก…"
            textSize = 12f
            setTextColor(Color.rgb(155, 190, 215))
            setPadding(12, 7, 12, 7)
            setBackgroundColor(Color.rgb(8, 15, 25))
        }
        root.addView(displayStatus)

        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            configureWebView(this)
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        displayManager.registerDisplayListener(this, null)
        refreshDisplayStatus()
        val startUrl = intent?.getStringExtra(EXTRA_URL) ?: YOUTUBE_URL
        loadUrlIntoPhoneWebView(startUrl)
    }

    private fun configureWebView(view: WebView) {
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                return uri.scheme != "https" && uri.scheme != "http"
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (view === web) {
                    if (address.text.toString() != url) address.setText(url)
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("browser_last_url", url)
                        .apply()
                }
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(
                view: View,
                callback: CustomViewCallback
            ) {
                if (fullscreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreenView = view
                fullscreenCallback = callback
                root.removeView(web)
                root.addView(
                    view,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                )
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) displayStatus.text = "หน้าเว็บ: $title"
            }
        }
    }

    private fun exitFullscreen() {
        val full = fullscreenView ?: return
        root.removeView(full)
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        fullscreenView = null
        val callback = fullscreenCallback
        fullscreenCallback = null
        callback?.onCustomViewHidden()
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
    }

    private fun normalizeUrl(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null
        if (!value.startsWith("https://", true) &&
            !value.startsWith("http://", true)
        ) value = "https://$value"
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return null
        if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) return null
        return uri.toString()
    }

    private fun loadAddress() {
        val url = normalizeUrl(address.text.toString())
        if (url == null) {
            Toast.makeText(this, "กรุณากรอก URL ที่ถูกต้อง", Toast.LENGTH_SHORT).show()
            return
        }
        address.setText(url)
        loadUrlIntoPhoneWebView(url)
    }

    private fun loadUrlIntoPhoneWebView(url: String) {
        val safe = normalizeUrl(url) ?: YOUTUBE_URL
        address.setText(safe)
        web.loadUrl(safe)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString("browser_last_url", safe)
            .apply()
    }

    private fun showOnExternalDisplay() {
        val current = web.url ?: normalizeUrl(address.text.toString())
        if (current.isNullOrBlank()) {
            Toast.makeText(this, "URL ไม่ถูกต้อง", Toast.LENGTH_SHORT).show()
            return
        }

        val displays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        if (displays.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("ยังไม่พบจอรับภาพ")
                .setMessage(
                    "Android ยังไม่พบจอภายนอกที่รองรับ Presentation\n\n" +
                    "Android Auto ที่เชื่อมต่อผ่าน USB/Wi-Fi ไม่ได้แปลว่าจะเป็นจอ Presentation " +
                    "และการเสียบสาย USB ที่ชาร์จได้อย่างเดียวไม่สามารถส่งภาพได้"
                )
                .setNegativeButton("ปิด", null)
                .setPositiveButton("ตั้งค่า Cast") { _, _ ->
                    try {
                        startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                }
                .show()
            return
        }

        val display = displays.first()
        try {
            closeExternalDisplay()
            externalPresentation = VideoPresentation(this, display, current).also {
                it.show()
            }
            currentDisplayId = display.displayId
            displayStatus.text = "พบจอภายนอก: ${display.name} • เปิดหน้าเว็บแยกบนจอแล้ว"
            Toast.makeText(
                this,
                "ส่ง URL ไปยังจอภายนอกแล้ว • หากเว็บต้องการ ให้กดเล่นบนจอนั้น",
                Toast.LENGTH_LONG
            ).show()
        } catch (error: Exception) {
            closeExternalDisplay()
            Toast.makeText(
                this,
                "เปิดจอภายนอกไม่สำเร็จ: ${error.localizedMessage ?: "อุปกรณ์ไม่รองรับ"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun refreshDisplayStatus() {
        val displays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        displayStatus.text = if (displays.isEmpty()) {
            "จอภายนอก: ยังไม่พบจอ Presentation"
        } else {
            "จอภายนอกที่ตรวจพบ: " + displays.joinToString { it.name }
        }
    }

    private fun closeExternalDisplay() {
        externalPresentation?.dismiss()
        externalPresentation = null
        currentDisplayId = null
        refreshDisplayStatus()
    }

    override fun onDisplayAdded(displayId: Int) = refreshDisplayStatus()
    override fun onDisplayChanged(displayId: Int) = refreshDisplayStatus()

    override fun onDisplayRemoved(displayId: Int) {
        if (currentDisplayId == displayId) closeExternalDisplay()
        else refreshDisplayStatus()
    }

    override fun onPause() {
        super.onPause()
        web.onPause()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onBackPressed() {
        if (fullscreenView != null) {
            exitFullscreen()
        } else if (web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(this)
        closeExternalDisplay()
        if (::web.isInitialized) {
            web.stopLoading()
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }

    private class VideoPresentation(
        context: Context,
        display: Display,
        private val initialUrl: String
    ) : Presentation(context, display) {
        private var playerWebView: WebView? = null
        private var fullscreen: View? = null
        private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            window?.setBackgroundDrawableResource(android.R.color.black)
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            val root = FrameLayout(context).apply {
                setBackgroundColor(Color.BLACK)
            }
            val browser = WebView(context).apply {
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.mediaPlaybackRequiresUserGesture = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean = request.url.scheme !in listOf("http", "https")
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(
                        view: View,
                        callback: CustomViewCallback
                    ) {
                        if (fullscreen != null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        fullscreen = view
                        fullscreenCallback = callback
                        root.removeView(this@apply)
                        root.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }

                    override fun onHideCustomView() {
                        val full = fullscreen ?: return
                        root.removeView(full)
                        root.addView(
                            this@apply,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        fullscreen = null
                        fullscreenCallback?.onCustomViewHidden()
                        fullscreenCallback = null
                    }
                }
                loadUrl(initialUrl)
            }
            playerWebView = browser
            root.addView(
                browser,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            setContentView(root)
            setOnDismissListener {
                playerWebView?.stopLoading()
                playerWebView?.destroy()
                playerWebView = null
            }
        }

        override fun onStop() {
            playerWebView?.stopLoading()
            playerWebView?.onPause()
            super.onStop()
        }
    }

    companion object {
        const val EXTRA_URL = "com.yarismirror.extra.BROWSER_URL"
        private const val PREFS = "yaris_car"
        private const val YOUTUBE_URL = "https://m.youtube.com"
    }
}
