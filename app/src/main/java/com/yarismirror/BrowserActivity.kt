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
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.widget.Toast

class BrowserActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private var externalPresentation: VideoPresentation? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        val warning = TextView(this).apply {
            text = "โหมดวิดีโอ: ใช้เมื่อจอดรถในที่ปลอดภัยเท่านั้น"
            setTextColor(Color.WHITE); setPadding(12, 10, 12, 10); setBackgroundColor(Color.rgb(15, 35, 60))
        }
        root.addView(warning)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        address = EditText(this).apply {
            hint = "https://m.youtube.com"
            setSingleLine(true)
            setText("https://m.youtube.com")
            setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
            setBackgroundColor(Color.rgb(30, 40, 55))
        }
        bar.addView(address, LinearLayout.LayoutParams(0, 52, 1f))
        bar.addView(Button(this).apply { text = "ไป"; setOnClickListener { loadAddress() } })
        bar.addView(Button(this).apply { text = "เล่นบนจอรถ"; setOnClickListener { showOnExternalDisplay() } })
        root.addView(bar)
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    address.setText(url)
                }
            }
            webChromeClient = WebChromeClient()
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        web.loadUrl("https://m.youtube.com")
    }

    private fun showOnExternalDisplay() {
        val current = web.url ?: address.text.toString().trim()
        val uri = Uri.parse(current)
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) {
            Toast.makeText(this, "URL ไม่ถูกต้อง", Toast.LENGTH_SHORT).show()
            return
        }
        val manager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val displays = manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        if (displays.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("ยังไม่พบจอรับภาพ")
                .setMessage("มือถือยังไม่พบจอภายนอกที่รองรับ Presentation\n\nให้เชื่อมต่อจอผ่าน HDMI ที่รองรับ หรือเปิดการส่งภาพไร้สาย/Screen Cast แล้วลองอีกครั้ง\n\nการเสียบ USB ที่ชาร์จได้อย่างเดียวไม่ได้แปลว่ารับภาพได้")
                .setNegativeButton("ปิด", null)
                .setPositiveButton("ตั้งค่า Cast") { _, _ ->
                    try { startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                    catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
                .show()
            return
        }
        val display = displays.first()
        try {
            externalPresentation?.dismiss()
            externalPresentation = VideoPresentation(this, display, current).also { it.show() }
            Toast.makeText(this, "เปิดหน้าเว็บบนจอภายนอกแล้ว • กดเล่นวิดีโอบนจอรถ", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "เปิดจอภายนอกไม่สำเร็จ: ${e.localizedMessage ?: "ไม่รองรับ"}", Toast.LENGTH_LONG).show()
        }
    }

    private class VideoPresentation(private val presentationContext: Context, display: Display, private val initialUrl: String) :
        Presentation(presentationContext, display) {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            window?.setBackgroundDrawableResource(android.R.color.black)
            val root = LinearLayout(presentationContext).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.BLACK)
            }
            val bar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 6, 12, 6)
                setBackgroundColor(Color.rgb(12, 24, 40))
            }
            bar.addView(TextView(presentationContext).apply {
                text = "YARIS MIRROR • VIDEO OUTPUT"
                textSize = 13f
                setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(0, 44, 1f))
            bar.addView(Button(presentationContext).apply {
                text = "ปิด"
                setOnClickListener { dismiss() }
            })
            root.addView(bar)
            val player = WebView(presentationContext).apply {
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                loadUrl(initialUrl)
            }
            root.addView(player, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ))
            setContentView(root)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }

    private fun loadAddress() {
        var url = address.text.toString().trim()
        if (url.isBlank()) return
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            Toast.makeText(this, "URL ไม่ถูกต้อง", Toast.LENGTH_SHORT).show(); return
        }
        web.loadUrl(url)
    }

    override fun onDestroy() {
        externalPresentation?.dismiss()
        externalPresentation = null
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
