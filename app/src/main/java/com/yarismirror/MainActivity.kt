package com.yarismirror

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import java.net.NetworkInterface
import android.net.Uri
import org.json.JSONArray

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var address: TextView
    private lateinit var androidAutoStatus: TextView
    private lateinit var playlistStatus: TextView
    private val statusHandler = Handler(Looper.getMainLooper())
    private val statusPoll = object : Runnable {
        override fun run() {
            refreshAndroidAutoStatus()
            statusHandler.postDelayed(this, 1500)
        }
    }
    private val captureRequest = 4102
    private val playlistRequest = 4103

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 10, 20)
        window.navigationBarColor = Color.rgb(7, 10, 20)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        refreshAndroidAutoStatus()
        refreshPlaylistStatus()
        statusHandler.removeCallbacks(statusPoll)
        statusHandler.post(statusPoll)
    }

    override fun onPause() {
        statusHandler.removeCallbacks(statusPoll)
        super.onPause()
    }

    private fun refreshAndroidAutoStatus() {
        if (!::androidAutoStatus.isInitialized) return
        val prefs = getSharedPreferences("yaris_connection", MODE_PRIVATE)
        val connected = prefs.getBoolean("android_auto_connected", false)
        val lastSeen = prefs.getLong("android_auto_last_seen", 0L)
        val client = prefs.getString("android_auto_client", "ไม่พบข้อมูล") ?: "ไม่พบข้อมูล"
        val event = prefs.getString("android_auto_last_event", "ยังไม่มีเหตุการณ์") ?: "ยังไม่มีเหตุการณ์"
        val details = prefs.getString("android_auto_last_details", "") ?: ""
        val eventTime = prefs.getLong("android_auto_last_event_time", 0L)
        val eventClock = if (eventTime > 0L) java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(eventTime)) else "-"
        androidAutoStatus.text = buildString {
            append(if (connected) "● Media Browser เชื่อมต่ออยู่" else "○ Media Browser ไม่ได้เชื่อมต่ออยู่")
            append("\nClient: ").append(client)
            append("\nเหตุการณ์ล่าสุด: ").append(event).append(" @ ").append(eventClock)
            if (details.isNotBlank()) append("\n").append(details)
            if (lastSeen > 0L) append("\nพบการเรียก onGetRoot ล่าสุด: ").append(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(lastSeen)))
        }
        androidAutoStatus.setTextColor(if (connected) Color.rgb(105, 230, 165) else Color.rgb(255, 207, 112))
    }

    private fun refreshPlaylistStatus() {
        if (!::playlistStatus.isInitialized) return
        val raw = getSharedPreferences("yaris_media", MODE_PRIVATE)
            .getString("playlist_json", "[]") ?: "[]"
        val count = try { JSONArray(raw).length() } catch (_: Exception) { 0 }
        playlistStatus.text = if (count > 0) {
            "● พร้อมใช้งานบน Android Auto • มี $count ช่องในเพลย์ลิสต์"
        } else {
            "ยังไม่มีช่อง IPTV • ต้องนำเข้าไฟล์ M3U/M3U8 บนมือถือก่อน แล้วเปิด Android Auto ใหม่"
        }
        playlistStatus.setTextColor(if (count > 0) Color.rgb(105, 230, 165) else Color.rgb(255, 207, 112))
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
        page.addView(label("SMART CONNECT • IPTV MEDIA", 11, Color.rgb(145, 165, 190), true))
        page.addView(space(14))
        androidAutoStatus = label("กำลังตรวจสอบสถานะ Android Auto…", 13, Color.rgb(255, 207, 112), true)
        androidAutoStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        androidAutoStatus.background = rounded(Color.rgb(18, 31, 50), 14, Color.rgb(43, 74, 105))
        page.addView(androidAutoStatus, LinearLayout.LayoutParams(-1, -2))
        page.addView(space(18))

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(24), dp(18), dp(24))
            background = rounded(Color.rgb(17, 34, 57), 22, Color.rgb(40, 115, 160))
        }
        hero.addView(label("CAR MEDIA PLAYER", 13, Color.rgb(145, 220, 255), true).apply { gravity = Gravity.CENTER })
        hero.addView(label("M3U • IPTV • HLS", 25, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        hero.addView(label("จัดกลุ่มช่องและเล่นเสียงผ่าน Android Auto", 12, Color.rgb(180, 196, 215), false).apply { gravity = Gravity.CENTER })
        page.addView(hero, LinearLayout.LayoutParams(-1, dp(145)))
        page.addView(space(12))
        playlistStatus = label("กำลังตรวจสอบเพลย์ลิสต์…", 12, Color.rgb(255, 207, 112), true)
        playlistStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        playlistStatus.background = rounded(Color.rgb(18, 31, 50), 14, Color.rgb(43, 74, 105))
        page.addView(playlistStatus, LinearLayout.LayoutParams(-1, -2))
        page.addView(space(12))
        page.addView(actionButton("เปิด Smart Cockpit Dashboard", "หน้าจอแนว Tesla • Vehicle / Maps / Media / Quick Access") {
            startActivity(Intent(this, DashboardActivity::class.java))
        })
        page.addView(space(22))

        status = label("สถานะ: ยังไม่ได้เริ่มแชร์หน้าจอ", 13, Color.rgb(255, 207, 112), true)
        page.addView(status)
        address = label("ที่อยู่รับภาพจะแสดงตรงนี้หลังเริ่มแชร์", 13, Color.rgb(93, 211, 255), true)
        page.addView(address)
        page.addView(space(12))
        page.addView(actionButton("เริ่มส่งภาพผ่าน Wi-Fi", "ใช้กับจอที่มี Browser หรือตัวรับภาพอยู่แล้ว") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
        })
        page.addView(actionButton("หยุดส่งภาพ", "ปิดการจับภาพและเซิร์ฟเวอร์ในโทรศัพท์") {
            stopService(Intent(this, MirrorService::class.java))
            status.text = "สถานะ: หยุดแชร์หน้าจอแล้ว"
            address.text = ""
        })
        page.addView(actionButton("เปิด YouTube", "เปิดแอปบนโทรศัพท์") { openPackage("com.google.android.youtube") })
        page.addView(actionButton("เปิด Netflix", "เปิดแอปบนโทรศัพท์") { openPackage("com.netflix.mediaclient") })
        page.addView(actionButton("เปิดเบราว์เซอร์ YARIS MIRROR", "เบราว์เซอร์บนมือถือเท่านั้น") {
            startActivity(Intent(this, BrowserActivity::class.java))
        })
        page.addView(actionButton("นำเข้าเพลย์ลิสต์ M3U / M3U8", "Android Auto จะแยกกลุ่มช่องให้อัตโนมัติ") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(pick, playlistRequest)
        })
        page.addView(space(18))
        page.addView(label("วิธีใช้งาน YARIS MIRROR บน Android Auto", 14, Color.WHITE, true))
        page.addView(label("1. นำเข้าไฟล์ M3U/M3U8 บนมือถือ\n2. ตรวจสอบว่าจำนวนช่องมากกว่า 0\n3. เชื่อมต่อ Android Auto แล้วเปิด YARIS MIRROR ในแท็บ Media\n4. เลือก เพลย์ลิสต์ IPTV → ทุกช่อง หรือกลุ่มช่อง\n5. แตะรายการเพื่อเล่นเสียง และใช้ปุ่มควบคุมบนจอรถ", 12, Color.rgb(160, 178, 200), false))
        page.addView(space(12))
        page.addView(label("หมายเหตุ: Android Auto แสดงรายการสื่อและเล่นเสียงตามข้อกำหนดของ Google ไม่ใช่ภาพวิดีโอเต็มจอหรือ Browser", 12, Color.rgb(160, 178, 200), false))
        page.addView(space(12))
        page.addView(label("YARIS MIRROR • VERSION 0.9.8", 10, Color.rgb(100, 125, 155), true))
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

    private fun importM3u(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val items = M3uParser.parse(content)
            getSharedPreferences("yaris_media", MODE_PRIVATE).edit().putString("playlist_json", items.toString()).apply()
            try { startService(Intent(this, YarisMediaBrowserService::class.java).setAction("com.yarismirror.REFRESH")) } catch (_: Exception) {}
            refreshPlaylistStatus()
            Toast.makeText(this, "นำเข้าสำเร็จ ${items.length()} ช่อง • จัดกลุ่มอัตโนมัติ", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "อ่านเพลย์ลิสต์ไม่สำเร็จ: ${e.message ?: ""}", Toast.LENGTH_LONG).show()
        }
    }

    private fun localIpAddresses(): List<String> {
        val found = linkedSetOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val network = interfaces.nextElement()
                if (!network.isUp || network.isLoopback) continue
                val addresses = network.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (address.isLoopbackAddress || address.isLinkLocalAddress || address.hostAddress?.contains(':') != false) continue
                    val ip = address.hostAddress ?: continue
                    if (ip.startsWith("192.168.") || ip.startsWith("10.") ||
                        ip.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*"))) found.add(ip)
                }
            }
        } catch (_: Exception) {}
        return found.toList().ifEmpty { listOf("ตรวจหา IP ไม่พบ — ตรวจสอบ Wi-Fi/Hotspot") }
    }

    @Deprecated("Deprecated API retained for prototype compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == playlistRequest && resultCode == RESULT_OK && data?.data != null) {
            importM3u(data.data!!)
            return
        }
        if (requestCode == captureRequest) {
            if (resultCode == RESULT_OK && data != null) {
                val service = Intent(this, MirrorService::class.java).apply {
                    putExtra(MirrorService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(MirrorService.EXTRA_DATA, data)
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    status.text = "สถานะ: กำลังเริ่มส่งภาพผ่าน Wi-Fi"
                    address.text = "ที่อยู่รับภาพ:\n" + localIpAddresses().joinToString("\n") { "http://$it:8080" }
                    Toast.makeText(this, "เริ่มบริการส่งภาพแล้ว", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    status.text = "สถานะ: เริ่มบริการไม่สำเร็จ"
                    Toast.makeText(this, e.message ?: "เกิดข้อผิดพลาด", Toast.LENGTH_LONG).show()
                }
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