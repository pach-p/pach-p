package com.yarismirror

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button

/**
 * Camera integration status screen.
 * This screen deliberately does not fabricate a camera feed or claim access to Toyota PVM.
 * A vehicle-specific, isolated video interface must be validated before live preview is enabled.
 */
class Camera360Activity : Activity() {
    private lateinit var usbStatus: TextView
    private val bg = Color.rgb(10, 12, 16)
    private val panel = Color.rgb(23, 26, 32)
    private val panel2 = Color.rgb(30, 34, 41)
    private val white = Color.rgb(245, 247, 250)
    private val muted = Color.rgb(151, 160, 173)
    private val accent = Color.rgb(80, 164, 255)
    private val warning = Color.rgb(255, 190, 90)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(22))
            setBackgroundColor(bg)
        }
        content.addView(text("YARIS MIRROR", 12, accent, true))
        content.addView(text("360° CAMERA", 25, white, true).apply {
            setPadding(0, dp(6), 0, dp(3))
        })
        content.addView(text("Factory PVM integration", 12, muted, false))

        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(24), dp(18), dp(24))
            background = rounded(panel2, 20, Color.rgb(58, 68, 82))
        }
        preview.addView(text("◎", 54, accent, true).apply { gravity = Gravity.CENTER })
        preview.addView(text("LIVE CAMERA FEED NOT CONNECTED", 13, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(5))
        })
        preview.addView(text("แอปยังไม่ได้รับสัญญาณภาพจากกล่อง PVM ของรถ", 11, muted, false).apply {
            gravity = Gravity.CENTER
        })
        content.addView(preview, LinearLayout.LayoutParams(-1, dp(220)).apply {
            topMargin = dp(18)
            bottomMargin = dp(16)
        })

        val status = card()
        status.addView(text("สถานะการเชื่อมต่อ", 15, white, true))
        status.addView(row("ระบบกล้องโรงงาน", "PVM ติดตั้งจากโรงงาน", Color.rgb(91, 207, 151)))
        status.addView(row("สัญญาณภาพเข้าแอป", "ยังไม่พบอุปกรณ์รับภาพ", warning))
        status.addView(row("แสดงบนมือถือ", "รออินเทอร์เฟซรับภาพ", warning))
        status.addView(row("แสดงบนจอ Pioneer", "ใช้ระบบแสดงภาพเดิมของรถ", accent))
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        val usbCard = card()
        usbCard.addView(text("ตรวจหาอุปกรณ์รับภาพ USB", 15, white, true))
        usbStatus = text("ยังไม่ได้ตรวจหาอุปกรณ์", 12, muted, false).apply {
            setPadding(0, dp(8), 0, dp(8))
        }
        usbCard.addView(usbStatus)
        val scan = TextView(this).apply {
            text = "สแกนอุปกรณ์ USB อีกครั้ง"
            textSize = 13f
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(38, 75, 112), 12, accent)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { scanUsbDevices() }
        }
        usbCard.addView(scan)
        content.addView(usbCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        scanUsbDevices()

        val plan = card()
        plan.addView(text("แผนเชื่อมต่อที่ปลอดภัย", 15, white, true))
        plan.addView(text(
            "1. ตรวจสอบรุ่นกล่อง PVM และหัวต่อสายจริง\n" +
            "2. ตรวจสอบรูปแบบสัญญาณภาพและวงจรสลับภาพของจอ Pioneer\n" +
            "3. เลือก video interface ที่รองรับ Toyota รุ่นนี้โดยเฉพาะ\n" +
            "4. ใช้ทางแยกสัญญาณแบบมี buffer/isolated เพื่อคงภาพเดิมบนจอรถ\n" +
            "5. เพิ่ม USB video capture ที่ Android รองรับ เพื่อส่งภาพเข้าแอปมือถือ",
            12, muted, false
        ).apply { setPadding(0, dp(10), 0, 0) })
        plan.addView(text(
            "ยังไม่ควรซื้อกล่องแปลงสัญญาณหรือแตะสายกล้อง จนกว่าจะยืนยัน pinout และชนิดสัญญาณจากรถจริง",
            11, warning, true
        ).apply { setPadding(0, dp(12), 0, 0) })
        content.addView(plan)

        val back = TextView(this).apply {
            text = "กลับ Dashboard"
            textSize = 14f
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(38, 75, 112), 14, accent)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
        }
        content.addView(back, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })

        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
    }

    private fun scanUsbDevices() {
        val manager = getSystemService(USB_SERVICE) as UsbManager
        val devices = manager.deviceList.values.toList()
        if (devices.isEmpty()) {
            usbStatus.text = "ไม่พบอุปกรณ์ USB ที่เชื่อมต่อกับโทรศัพท์\\nหมายเหตุ: การไม่พบอุปกรณ์ไม่ได้แปลว่ากล่อง PVM ไม่มีอยู่ เพราะกล้องโรงงานไม่ได้เชื่อม USB เข้ามือถือโดยตรง"
            usbStatus.setTextColor(muted)
            return
        }
        val videoDevices = devices.filter { device ->
            (0 until device.interfaceCount).any { index ->
                device.getInterface(index).interfaceClass == UsbConstants.USB_CLASS_VIDEO
            }
        }
        val lines = devices.map { device ->
            val isVideo = (0 until device.interfaceCount).any { index ->
                device.getInterface(index).interfaceClass == UsbConstants.USB_CLASS_VIDEO
            }
            "• ${device.deviceName} (VID:${device.vendorId}, PID:${device.productId})" +
                if (isVideo) " — USB Video Class" else " — ไม่ระบุเป็นกล้องวิดีโอ"
        }
        usbStatus.text = lines.joinToString("\\n") +
            if (videoDevices.isEmpty()) "\\n\\nยังไม่พบ USB Video Class Capture Device" else
                "\\n\\nพบอุปกรณ์ USB Video Class ${videoDevices.size} ตัว แต่ยังต้องตรวจสอบการรองรับภาพสดและรูปแบบสัญญาณ"
        usbStatus.setTextColor(if (videoDevices.isEmpty()) warning else accent)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(panel, 17, Color.rgb(43, 49, 59))
    }

    private fun row(name: String, value: String, color: Int): View {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        line.addView(text(name, 11, muted, false), LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(text(value, 11, color, true))
        return line
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
