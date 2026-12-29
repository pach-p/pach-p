package com.yarismirror

import android.app.Activity
import android.os.Bundle
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity
import android.widget.Toast

class BrowserActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
        val warning = TextView(this).apply {
            text = "โหมดแสดงวิดีโอ: ใช้เมื่อจอดรถในที่ปลอดภัยเท่านั้น"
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
        bar.addView(Button(this).apply { text = "ส่งขึ้นรถ"; setOnClickListener { sendCurrentPageToCar() } })
        root.addView(bar)
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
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

    private fun sendCurrentPageToCar() {
        val current = web.url ?: address.text.toString().trim()
        val uri = Uri.parse(current)
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) {
            Toast.makeText(this, "ไม่พบ URL ที่ส่งได้", Toast.LENGTH_SHORT).show()
            return
        }
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
            .putString("pending_url", current)
            .putLong("pending_at", System.currentTimeMillis())
            .apply()
        Toast.makeText(this, "ส่งหน้าเว็บเข้าคิวแล้ว • เปิด YARIS MIRROR บนจอรถ", Toast.LENGTH_LONG).show()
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

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
