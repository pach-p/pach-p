package com.yarismirror

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val captureRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 10, 20)
        window.navigationBarColor = Color.rgb(7, 10, 20)
        buildScreen()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 10, 20), Color.rgb(13, 22, 42), Color.rgb(5, 12, 24)))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        page.addView(label("YARIS", 14, Color.rgb(93, 211, 255), true))
        page.addView(label("MIRROR", 34, Color.WHITE, true))
        page.addView(label("SMART CONNECT • ANDROID", 11, Color.rgb(145, 165, 190), true))
        page.addView(space(24))

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(24), dp(18), dp(24))
            background = rounded(Color.rgb(17, 34, 57), 22, Color.rgb(40, 115, 160))
        }
        hero.addView(label("TOYOTA YARIS CROSS", 13, Color.rgb(145, 220, 255), true).apply { gravity = Gravity.CENTER })
        hero.addView(label("พร้อมเชื่อมต่อ", 25, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        hero.addView(label("เปิดแอปบนมือถือ แล้วเลือกวิธีเชื่อมต่อ", 12, Color.rgb(180, 196, 215), false).apply { gravity = Gravity.CENTER })
        page.addView(hero, LinearLayout.LayoutParams(-1, dp(145)))
        page.addView(space(22))

        status = label("สถานะ: ยังไม่ได้เริ่มแชร์หน้าจอ", 13, Color.rgb(255, 207, 112), true)
        page.addView(status)
        page.addView(space(12))
        page.addView(actionButton("เริ่มทดสอบจับภาพหน้าจอ", "Android จะแสดงหน้าต่างขออนุญาต") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
        })
        page.addView(actionButton("เปิด YouTube", "เปิดแอปบนโทรศัพท์ หากติดตั้งไว้") { openPackage("com.google.android.youtube") })
        page.addView(actionButton("เปิด Netflix", "เปิดแอปบนโทรศัพท์ หากติดตั้งไว้") { openPackage("com.netflix.mediaclient") })
        page.addView(actionButton("ทดสอบสถานะ Android Auto", "ตรวจสอบข้อมูลเบื้องต้น") {
            Toast.makeText(this, "รุ่นทดลองยังไม่ได้ลงทะเบียนเป็นแอป Android Auto", Toast.LENGTH_LONG).show()
        })
        page.addView(space(18))
        page.addView(label("ข้อจำกัดของรุ่นทดลอง", 14, Color.WHITE, true))
        page.addView(label("รุ่นนี้ทดสอบหน้าจอและการขอสิทธิ์จับภาพเท่านั้น ยังไม่มีระบบส่งภาพไปยังจอ Pioneer และการอนุญาตจับภาพไม่ได้แปลว่าภาพจะถูกส่งออกไป Netflix อาจป้องกันการจับภาพด้วย DRM",
            12, Color.rgb(160, 178, 200), false))
        page.addView(space(12))
        page.addView(label("YARIS MIRROR • VERSION 0.1.0", 10, Color.rgb(100, 125, 155), true))
        setContentView(scroll)
    }

    private fun actionButton(title: String, subtitle: String, action: () -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
            background = rounded(Color.rgb(18, 31, 50), 16, Color.rgb(43, 74, 105))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        card.addView(label(title, 16, Color.WHITE, true))
        card.addView(label(subtitle, 11, Color.rgb(153, 177, 203), false))
        card.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        return card
    }

    private fun openPackage(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch)
        else Toast.makeText(this, "ไม่พบแอปนี้ในโทรศัพท์", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Deprecated API retained for prototype compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest) {
            if (resultCode == RESULT_OK && data != null) {
                status.text = "สถานะ: อนุญาตจับภาพหน้าจอแล้ว (ยังไม่ส่งภาพ)"
                status.setTextColor(Color.rgb(93, 211, 255))
                Toast.makeText(this, "ทดสอบสิทธิ์สำเร็จ แต่ยังไม่มีระบบส่งภาพ", Toast.LENGTH_LONG).show()
            } else status.text = "สถานะ: ไม่ได้รับอนุญาตจับภาพหน้าจอ"
        }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setPadding(0, dp(2), 0, dp(2))
    }
    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
