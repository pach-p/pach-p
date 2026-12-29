package com.yarismirror

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tesla-inspired Yaris dashboard. Runs locally on the phone or a compatible Android device.
 * Vehicle telemetry is intentionally not fabricated; live values require a supported data source.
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
                date.text = SimpleDateFormat("EEE d MMM", Locale("th", "TH")).format(now)
            }
            handler.postDelayed(this, 1000)
        }
    }

    private val bg = Color.rgb(10, 12, 16)
    private val panel = Color.rgb(23, 26, 32)
    private val panel2 = Color.rgb(30, 34, 41)
    private val white = Color.rgb(245, 247, 250)
    private val muted = Color.rgb(151, 160, 173)
    private val accent = Color.rgb(80, 164, 255)
    private val green = Color.rgb(91, 207, 151)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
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
        val wide = resources.configuration.screenWidthDp >= 600
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(if (wide) 18 else 12), dp(10), dp(if (wide) 18 else 12), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 7, 13), Color.rgb(20, 8, 17), Color.rgb(5, 12, 20)))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val identity = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        identity.addView(label("YARIS MIRROR", 15, white, true))
        identity.addView(label("DIGITAL COCKPIT  •  YARIS CROSS", 9, Color.rgb(255, 105, 126), true))
        header.addView(identity, LinearLayout.LayoutParams(0, -2, 1f))
        val headerClock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        clock = label("--:--", if (wide) 26 else 22, white, true)
        date = label("", 9, muted, false)
        headerClock.addView(clock)
        headerClock.addView(date)
        header.addView(headerClock)
        root.addView(header, LinearLayout.LayoutParams(-1, dp(48)))

        val stage = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(38, 9, 22), Color.rgb(18, 18, 29), Color.rgb(8, 23, 34))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(92, 42, 61))
            }
        }
        val vehicle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val vehicleTitle = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        vehicleTitle.addView(label("YARIS CROSS", 11, Color.rgb(255, 151, 164), true),
            LinearLayout.LayoutParams(0, -2, 1f))
        vehicleTitle.addView(label("HEV  •  PREMIUM LUXURY", 8, muted, true))
        vehicle.addView(vehicleTitle)
        val illustration = CarIllustration(this)
        vehicle.addView(illustration, LinearLayout.LayoutParams(-1, if (wide) dp(230) else dp(185)))
        vehicle.addView(label("SMART DRIVE SPACE", 9, Color.rgb(255, 137, 153), true))
        vehicle.addView(label("ภาพจำลองกราฟิก • ไม่ใช่ภาพกล้องหรือข้อมูลรถสด", 8, muted, false))
        stage.addView(vehicle, LinearLayout.LayoutParams(0, -1, if (wide) 1.55f else 1f).apply {
            if (wide) rightMargin = dp(12)
        })

        val telemetry = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(Color.argb(115, 8, 10, 18), 16, Color.rgb(73, 49, 65))
        }
        telemetry.addView(label("CURRENT SPEED", 9, muted, true).apply { gravity = Gravity.CENTER })
        telemetry.addView(label("—", if (wide) 76 else 58, Color.rgb(255, 112, 132), true).apply {
            gravity = Gravity.CENTER
        })
        telemetry.addView(label("km/h", 10, muted, false).apply { gravity = Gravity.CENTER })
        telemetry.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(8)) })
        telemetry.addView(label("LIVE VEHICLE DATA", 9, white, true).apply { gravity = Gravity.CENTER })
        telemetry.addView(label("ยังไม่ได้เชื่อมต่อข้อมูลรถ", 8, muted, false).apply { gravity = Gravity.CENTER })
        val statDivider = View(this).apply {
            setBackgroundColor(Color.rgb(72, 48, 62))
            layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
                topMargin = dp(9); bottomMargin = dp(8)
            }
        }
        telemetry.addView(statDivider)
        telemetry.addView(label("DRIVE MODE      —", 9, white, true))
        telemetry.addView(label("BATTERY             —", 9, white, true))
        telemetry.addView(label("RANGE                —", 9, white, true))
        stage.addView(telemetry, LinearLayout.LayoutParams(if (wide) 0 else -1, if (wide) -1 else dp(128), if (wide) 0.8f else 0f).apply {
            if (!wide) topMargin = dp(8)
        })
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))

        val quickHeader = label("QUICK LAUNCH", 9, Color.rgb(255, 132, 151), true).apply {
            setPadding(dp(2), dp(9), 0, dp(5))
        }
        root.addView(quickHeader)
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(5), dp(5), dp(5))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(48, 24, 39), Color.rgb(18, 34, 48))).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(77, 57, 75))
            }
        }
        dock.addView(dockItem("☎", "PHONE") { openDialer() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("G", "GOOGLE") { launchPackage("com.google.android.googlequicksearchbox") }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("▶", "YOUTUBE") { launchPackage("com.google.android.youtube") }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("♫", "MUSIC") { launchPackage("com.spotify.music") }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("⌖", "MAPS") { launchPackage("com.google.android.apps.maps") }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("▦", "APPS") { openBrowser() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        dock.addView(dockItem("⚙", "SETUP") { showSettings() }, LinearLayout.LayoutParams(0, dp(54), 1f))
        root.addView(dock, LinearLayout.LayoutParams(-1, dp(64)))
        setContentView(root)
    }

    private fun vehiclePanel(wide: Boolean): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(panel, 20, Color.rgb(43, 49, 59))
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("VEHICLE", 11, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(label("YARIS CROSS", 10, accent, true))
        card.addView(heading)

        val illustration = CarIllustration(this).apply {
            setBackgroundColor(panel)
        }
        card.addView(illustration, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(8); bottomMargin = dp(8)
        })

        val title = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title.addView(label("Vehicle overview", 15, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        title.addView(label("● READY", 10, green, true))
        card.addView(title)
        card.addView(label("ข้อมูลรถสดยังไม่เชื่อมต่อ • ไม่แสดงค่าจำลอง", 10, muted, false).apply {
            setPadding(0, dp(5), 0, 0)
        })

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, 0)
        }
        info.addView(metric("DRIVE", "—", "ยังไม่เชื่อมต่อ"), LinearLayout.LayoutParams(0, -2, 1f))
        info.addView(metric("RANGE", "—", "ยังไม่เชื่อมต่อ"), LinearLayout.LayoutParams(0, -2, 1f))
        info.addView(metric("BATTERY", "—", "ยังไม่เชื่อมต่อ"), LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(info)
        return card
    }

    private fun rightPanel(wide: Boolean): View {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val upper = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        }

        val nav = featureCard("NAVIGATION", "แผนที่และเส้นทาง", "⌖", "เปิด Google Maps") {
            launchPackage("com.google.android.apps.maps")
        }
        val media = featureCard("MEDIA PLAYER", "เพลงและเสียง", "♫", "เปิด Spotify") {
            launchPackage("com.spotify.music")
        }
        if (wide) {
            upper.addView(nav, LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(10) })
            upper.addView(media, LinearLayout.LayoutParams(-1, 0, 1f))
            wrap.addView(upper, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            upper.addView(nav, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = dp(8) })
            upper.addView(media, LinearLayout.LayoutParams(0, -1, 1f))
            wrap.addView(upper, LinearLayout.LayoutParams(-1, dp(132)))
        }

        val quick = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panel, 18, Color.rgb(43, 49, 59))
        }
        quick.addView(label("QUICK ACCESS", 10, muted, true))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(quickAction("Browser", "⌕") { openBrowser() }, LinearLayout.LayoutParams(0, dp(65), 1f))
        row.addView(quickAction("YouTube", "▶") { launchPackage("com.google.android.youtube") }, LinearLayout.LayoutParams(0, dp(65), 1f))
        row.addView(quickAction("Phone", "☎") { openDialer() }, LinearLayout.LayoutParams(0, dp(65), 1f))
        row.addView(quickAction("Settings", "⚙") { showSettings() }, LinearLayout.LayoutParams(0, dp(65), 1f))
        row.addView(quickAction("360 Cam", "◎") { startActivity(Intent(this, Camera360Activity::class.java)) }, LinearLayout.LayoutParams(0, dp(65), 1f))
        quick.addView(row)
        wrap.addView(quick, LinearLayout.LayoutParams(-1, dp(105)).apply { topMargin = dp(10) })

        val climate = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(panel2, 16, Color.rgb(50, 57, 68))
        }
        climate.addView(label("CLIMATE", 10, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        climate.addView(label("ระบบแอร์รถยังไม่เชื่อมต่อ", 10, white, false))
        wrap.addView(climate, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(10) })
        return wrap
    }

    private fun featureCard(kicker: String, title: String, symbol: String, hint: String, click: () -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(panel2, 18, Color.rgb(50, 57, 68))
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
        }
        card.addView(label(kicker, 10, muted, true))
        card.addView(label(symbol, 34, accent, false).apply { setPadding(0, dp(4), 0, dp(2)) })
        card.addView(label(title, 15, white, true))
        card.addView(label(hint, 10, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        return card
    }

    private fun metric(name: String, value: String, note: String): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(5), dp(8))
            background = rounded(panel2, 12, Color.rgb(48, 55, 66))
        }
        box.addView(label(name, 9, muted, true))
        box.addView(label(value, 21, white, true))
        box.addView(label(note, 8, muted, false))
        return box
    }

    private fun quickAction(name: String, symbol: String, click: () -> Unit): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
        }
        item.addView(label(symbol, 22, accent, true).apply { gravity = Gravity.CENTER })
        item.addView(label(name, 9, white, true).apply { gravity = Gravity.CENTER })
        return item
    }

    private fun dockItem(symbol: String, name: String, click: () -> Unit): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
        }
        item.addView(label(symbol, 20, white, true).apply { gravity = Gravity.CENTER })
        item.addView(label(name, 8, muted, true).apply { gravity = Gravity.CENTER })
        return item
    }

    private fun dot(color: Int): View = View(this).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        layoutParams = LinearLayout.LayoutParams(dp(7), dp(7))
    }

    private fun openBrowser() {
        startActivity(Intent(this, BrowserActivity::class.java))
    }

    private fun launchPackage(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, "ไม่พบแอปนี้ในโทรศัพท์", Toast.LENGTH_SHORT).show()
    }

    private fun openDialer() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL))
        } catch (_: Exception) {
            Toast.makeText(this, "ไม่สามารถเปิดแอปโทรศัพท์ได้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSettings() {
        Toast.makeText(this, "การตั้งค่ารถจะเปิดใช้เมื่อเชื่อมต่อระบบที่รองรับ", Toast.LENGTH_LONG).show()
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.create("sans-serif", Typeface.NORMAL)
        setPadding(0, dp(1), 0, dp(1))
        maxLines = 2
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private inner class CarIllustration(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w * 0.5f
            val base = h * 0.69f

            paint.color = Color.rgb(39, 49, 63)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1).toFloat()
            canvas.drawOval(w * 0.08f, h * 0.12f, w * 0.92f, h * 0.92f, paint)

            paint.color = Color.rgb(39, 54, 73)
            paint.style = Paint.Style.FILL
            canvas.drawOval(w * 0.16f, h * 0.22f, w * 0.84f, h * 0.86f, paint)

            val body = Path().apply {
                moveTo(w * 0.16f, base)
                lineTo(w * 0.22f, h * 0.54f)
                lineTo(w * 0.34f, h * 0.42f)
                quadTo(w * 0.40f, h * 0.37f, w * 0.50f, h * 0.37f)
                lineTo(w * 0.68f, h * 0.40f)
                lineTo(w * 0.80f, h * 0.55f)
                lineTo(w * 0.86f, base)
                quadTo(w * 0.84f, h * 0.76f, w * 0.76f, h * 0.76f)
                lineTo(w * 0.23f, h * 0.76f)
                quadTo(w * 0.15f, h * 0.76f, w * 0.16f, base)
                close()
            }
            paint.color = Color.rgb(197, 207, 220)
            paint.style = Paint.Style.FILL
            canvas.drawPath(body, paint)

            // Keep all illustration coordinates as Float values for Android Canvas APIs.
            val glass = Path().apply {
                moveTo(w * 0.30f, h * 0.53f)
                lineTo(w * 0.38f, h * 0.43f)
                lineTo(w * 0.49f, h * 0.43f)
                lineTo(w * 0.49f, h * 0.54f)
                close()
            }
            paint.color = Color.rgb(35, 48, 65)
            canvas.drawPath(glass, paint)
            val glass2 = Path().apply {
                moveTo(w * 0.52f, h * 0.43f)
                lineTo(w * 0.66f, h * 0.45f)
                lineTo(w * 0.75f, h * 0.55f)
                lineTo(w * 0.52f, h * 0.55f)
                close()
            }
            canvas.drawPath(glass2, paint)

            paint.color = Color.rgb(16, 19, 24)
            canvas.drawRoundRect(w * 0.25f, h * 0.69f, w * 0.39f, h * 0.84f, dp(12).toFloat(), dp(12).toFloat(), paint)
            canvas.drawRoundRect(w * 0.64f, h * 0.69f, w * 0.78f, h * 0.84f, dp(12).toFloat(), dp(12).toFloat(), paint)

            paint.color = accent
            canvas.drawRoundRect(w * 0.18f, h * 0.59f, w * 0.23f, h * 0.64f, dp(3).toFloat(), dp(3).toFloat(), paint)
            paint.color = Color.rgb(255, 86, 86)
            canvas.drawRoundRect(w * 0.78f, h * 0.59f, w * 0.83f, h * 0.64f, dp(3).toFloat(), dp(3).toFloat(), paint)

            paint.color = Color.argb(55, 80, 164, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat()
            canvas.drawRoundRect(w * 0.12f, h * 0.30f, w * 0.88f, h * 0.90f, dp(25).toFloat(), dp(25).toFloat(), paint)
        }
    }
}
