package com.yarismirror

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Custom dashboard running on the Android phone (and potentially a compatible
 * Android AI Box). It does not bypass Android Auto or modify the vehicle head unit.
 */
class DashboardActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var clock: TextView
    private lateinit var date: TextView

    private val ticker = object : Runnable {
        override fun run() {
            if (::clock.isInitialized) {
                val now = Date()
                clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                date.text = SimpleDateFormat("EEEE d MMMM yyyy", Locale("th", "TH")).format(now)
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 10, 20)
        window.navigationBarColor = Color.rgb(5, 10, 20)
        buildDashboard()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun buildDashboard() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(20))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 9, 19), Color.rgb(8, 24, 43), Color.rgb(7, 12, 25))
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("YARIS MIRROR", 13, CYAN, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("DASHBOARD", 11, MUTED, true))
        root.addView(header)

        clock = label("--:--", 68, Color.WHITE, false).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        root.addView(clock, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })
        date = label("", 14, MUTED, false).apply { gravity = Gravity.CENTER }
        root.addView(date, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(22) })

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.rgb(15, 35, 55), 18, Color.rgb(41, 103, 145))
        }
        status.addView(label("สถานะระบบ", 12, CYAN, true))
        status.addView(label("Dashboard ทำงานบนโทรศัพท์", 15, Color.WHITE, true))
        status.addView(label("ยังไม่ได้เชื่อมต่อข้อมูลรถหรือ OBD จึงไม่แสดงค่าความเร็ว/รอบเครื่องยนต์", 11, MUTED, false))
        root.addView(status)

        root.addView(label("ทางลัด", 17, Color.WHITE, true).apply {
            setPadding(0, dp(22), 0, dp(10))
        })
        val shortcuts = listOf(
            "แผนที่" to "com.google.android.apps.maps",
            "YouTube" to "com.google.android.youtube",
            "เพลง" to "com.spotify.music",
            "เบราว์เซอร์" to "browser"
        )
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        shortcuts.forEachIndexed { index, item ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(18), dp(5), dp(18))
                background = rounded(Color.rgb(16, 31, 49), 16, Color.rgb(40, 72, 103))
                isClickable = true
                isFocusable = true
                setOnClickListener { launchShortcut(item.second) }
            }
            tile.addView(label(
                when (index) { 0 -> "⌖"; 1 -> "▶"; 2 -> "♫"; else -> "⌕" },
                27, CYAN, true
            ).apply { gravity = Gravity.CENTER })
            tile.addView(label(item.first, 12, Color.WHITE, true).apply { gravity = Gravity.CENTER })
            row.addView(tile, LinearLayout.LayoutParams(0, dp(100), 1f).apply {
                if (index > 0) leftMargin = dp(8)
            })
        }
        root.addView(row)

        root.addView(label("การแสดงผลบนจอรถ", 17, Color.WHITE, true).apply {
            setPadding(0, dp(22), 0, dp(8))
        })
        root.addView(label(
            "หน้านี้เป็น Dashboard บนมือถือ หากต้องการแสดงบนจอ Pioneer ต้องใช้อุปกรณ์รับภาพที่เข้ากันได้ เช่น Android AI Box ที่รองรับ CarPlay แบบมีสาย การมี Wireless Android Auto อย่างเดียวไม่ได้รับประกันว่าจะใช้ AI Box ได้",
            12, MUTED, false
        ))

        val browser = action("เปิดเบราว์เซอร์") {
            startActivity(Intent(this, BrowserActivity::class.java))
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val back = action("กลับหน้าหลัก YARIS MIRROR") { finish() }
        root.addView(back, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })

        root.addView(label(
            "ใช้ขณะจอดรถเท่านั้น ห้ามดูวิดีโอหรือแตะหน้าจอขณะขับรถ",
            10, MUTED, false
        ).apply { setPadding(0, dp(18), 0, 0) })

        setContentView(root)
    }

    private fun launchShortcut(target: String) {
        if (target == "browser") {
            startActivity(Intent(this, BrowserActivity::class.java))
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(target)
        if (launch != null) startActivity(launch)
        else Toast.makeText(this, "ไม่พบแอปนี้ในโทรศัพท์", Toast.LENGTH_SHORT).show()
    }

    private fun action(title: String, callback: () -> Unit) = TextView(this).apply {
        text = title
        textSize = 14f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(Color.rgb(13, 104, 151), 15, Color.rgb(70, 187, 232))
        isClickable = true
        isFocusable = true
        setOnClickListener { callback() }
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private val CYAN = Color.rgb(91, 211, 255)
        private val MUTED = Color.rgb(159, 187, 214)
    }
}
