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
import android.widget.ImageView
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
        val bg = Color.rgb(7, 12, 22)
        val panel = Color.rgb(17, 27, 43)
        val panel2 = Color.rgb(22, 37, 57)
        val accent = Color.rgb(74, 196, 255)
        val muted = Color.rgb(151, 174, 201)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(bg, Color.rgb(10, 25, 43), Color.rgb(7, 13, 25)))
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = true
            setPadding(0, 0, 0, dp(12))
            addView(page)
        }

        // Brand header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("YARIS MIRROR", 23, Color.WHITE, true))
        brand.addView(label("SMART DRIVE  •  PHONE HUB", 10, accent, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val version = TextView(this).apply {
            text = "BETA 1.0"
            textSize = 9f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.rgb(14, 45, 66), 20, Color.rgb(35, 112, 151))
        }
        header.addView(version)
        page.addView(header)
        page.addView(space(18))

        // Connection status panel
        val connectionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = rounded(panel, 18, Color.rgb(43, 74, 105))
        }
        val connectionHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        connectionHead.addView(label("การเชื่อมต่อ Android Auto", 14, Color.WHITE, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        connectionHead.addView(label("LIVE STATUS", 9, accent, true))
        connectionCard.addView(connectionHead)
        androidAutoStatus = label("กำลังตรวจสอบสถานะ…", 11, Color.rgb(255, 207, 112), false)
        androidAutoStatus.setPadding(0, dp(8), 0, 0)
        connectionCard.addView(androidAutoStatus)
        page.addView(connectionCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        // Hero panel
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(15, 67, 101), Color.rgb(18, 43, 76), Color.rgb(22, 35, 60))).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(55, 137, 181))
            }
        }
        hero.addView(label("YOUR CAR • YOUR CONTROL", 10, Color.rgb(137, 222, 255), true))
        hero.addView(label("ทุกฟังก์ชัน\nรวมไว้ในที่เดียว", 25, Color.WHITE, true).apply {
            setPadding(0, dp(7), 0, dp(5))
        })
        hero.addView(label("จัดการแอป สื่อ และเครื่องมือรถจากโทรศัพท์ของคุณ", 11, Color.rgb(197, 218, 237), false))
        page.addView(hero, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(20))
        page.addView(label("QUICK ACCESS", 11, muted, true))
        page.addView(space(9))

        fun tile(symbol: String, title: String, subtitle: String, action: () -> Unit): View {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(13), dp(12), dp(13))
                minimumHeight = dp(108)
                background = rounded(panel2, 17, Color.rgb(46, 73, 101))
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
            card.addView(label(symbol, 25, accent, true))
            card.addView(label(title, 13, Color.WHITE, true).apply { setPadding(0, dp(5), 0, 0) })
            card.addView(label(subtitle, 9, muted, false))
            return card
        }
        fun tileRow(left: View, right: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            row.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
            page.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
        tileRow(
            tile("♫", "IPTV / M3U", "คลังช่องและเพลย์ลิสต์") { pickPlaylist() },
            tile("▣", "Smart Cockpit", "หน้าปัดสไตล์รถยนต์") { startActivity(Intent(this, DashboardActivity::class.java)) }
        )
        tileRow(
            tile("◉", "Browser", "เว็บเบราว์เซอร์บนมือถือ") { startActivity(Intent(this, BrowserActivity::class.java)) },
            tile("▶", "YouTube", "เปิดแอปบนมือถือ") { openPackage("com.google.android.youtube") }
        )
        tileRow(
            tile("⌖", "Google Maps", "นำทางบนมือถือ") { openPackage("com.google.android.apps.maps") },
            tile("◎", "360 Camera", "เครื่องมือกล้อง") { startActivity(Intent(this, Camera360Activity::class.java)) }
        )

        page.addView(space(8))
        page.addView(label("MEDIA LIBRARY", 11, muted, true))
        page.addView(space(8))
        playlistStatus = label("กำลังตรวจสอบเพลย์ลิสต์…", 11, Color.rgb(255, 207, 112), false)
        playlistStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        playlistStatus.background = rounded(panel, 14, Color.rgb(43, 74, 105))
        page.addView(playlistStatus, LinearLayout.LayoutParams(-1, -2))
        page.addView(space(8))
        page.addView(actionButton("＋  นำเข้าเพลย์ลิสต์ M3U / M3U8", "เลือกไฟล์จากโทรศัพท์เพื่อเพิ่มช่องใน YARIS MIRROR") { pickPlaylist() })

        page.addView(space(10))
        page.addView(label("APPS ON THIS PHONE", 11, muted, true))
        page.addView(label("แตะเพื่อเปิดแอปที่ติดตั้งอยู่ในเครื่อง", 10, muted, false))
        page.addView(space(8))
        addInstalledApps(page)

        page.addView(space(12))
        page.addView(label("ANDROID AUTO", 11, muted, true))
        val aaCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(panel, 17, Color.rgb(43, 74, 105))
        }
        aaCard.addView(label("เมนูสื่อสำหรับหน้าจอรถ", 14, Color.WHITE, true))
        aaCard.addView(label("บนจอ Pioneer จะแสดงรายการสื่อและปุ่มควบคุมตามรูปแบบ Android Auto ส่วน Browser และวิดีโอจะเปิดบนโทรศัพท์ ไม่ได้ส่งเป็นภาพเต็มจอไปยังจอรถ", 10, muted, false).apply {
            setPadding(0, dp(6), 0, dp(10))
        })
        aaCard.addView(actionButton("วิธีเปิด YARIS MIRROR บนจอรถ", "Android Auto → Media → YARIS MIRROR") {
            Toast.makeText(this, "เปิดแท็บ Media บนจอรถ แล้วเลือก YARIS MIRROR", Toast.LENGTH_LONG).show()
        })
        page.addView(aaCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        page.addView(label("WI-FI SCREEN TOOLS", 11, muted, true))
        status = label("สถานะ: ยังไม่ได้เริ่มแชร์หน้าจอ", 11, Color.rgb(255, 207, 112), true)
        status.setPadding(0, dp(7), 0, dp(5))
        page.addView(status)
        address = label("ที่อยู่รับภาพจะแสดงหลังเริ่มแชร์", 10, accent, false)
        page.addView(address)
        page.addView(actionButton("เริ่มส่งภาพผ่าน Wi-Fi", "สำหรับอุปกรณ์รับภาพที่รองรับเท่านั้น") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
        })
        page.addView(actionButton("หยุดส่งภาพ", "ปิดการจับภาพและเซิร์ฟเวอร์ในโทรศัพท์") {
            stopService(Intent(this, MirrorService::class.java))
            status.text = "สถานะ: หยุดแชร์หน้าจอแล้ว"
            address.text = ""
        })

        page.addView(space(12))
        page.addView(label("YARIS MIRROR  •  MADE FOR YOUR DRIVE", 9, Color.rgb(104, 132, 160), true).apply {
            gravity = Gravity.CENTER
        })
        setContentView(scroll)
    }

    private fun addInstalledApps(page: LinearLayout) {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = try {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(query, 0)
        } catch (_: Exception) {
            emptyList()
        }.distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(java.util.Locale.getDefault()) }

        if (activities.isEmpty()) {
            page.addView(label("ไม่พบแอปที่เปิดใช้งานได้ในเครื่อง", 12, Color.rgb(255, 207, 112), false))
            return
        }

        activities.forEach { info ->
            val appName = info.loadLabel(packageManager).toString()
            val packageName = info.activityInfo.packageName
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(Color.rgb(18, 31, 50), 13, Color.rgb(43, 74, 105))
                isClickable = true
                isFocusable = true
                minimumHeight = dp(62)
                setOnClickListener {
                    try {
                        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                            .setClassName(packageName, info.activityInfo.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launch)
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, "เปิด $appName ไม่สำเร็จ", Toast.LENGTH_LONG).show()
                    }
                }
            }
            val icon = ImageView(this).apply {
                try { setImageDrawable(info.loadIcon(packageManager)) } catch (_: Exception) {}
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(label(appName, 14, Color.WHITE, true))
            texts.addView(label(packageName, 9, Color.rgb(130, 157, 185), false))
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label("เปิด ›", 11, Color.rgb(93, 211, 255), true))
            page.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
        }
    }
    private fun pickPlaylist() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(pick, playlistRequest)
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