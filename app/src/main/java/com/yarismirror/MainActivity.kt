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
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 9, 18), Color.rgb(12, 24, 43), Color.rgb(6, 13, 26)))
        }
        val scroll = ScrollView(this).apply { addView(page) }

        page.addView(label("YARIS MIRROR", 25, Color.WHITE, true))
        page.addView(label("ANDROID AUTO COMPANION • PHONE HUB", 10, Color.rgb(93, 211, 255), true))
        page.addView(space(14))

        androidAutoStatus = label("กำลังตรวจสอบสถานะ Android Auto…", 12, Color.rgb(255, 207, 112), true)
        androidAutoStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        androidAutoStatus.background = rounded(Color.rgb(17, 31, 50), 14, Color.rgb(43, 74, 105))
        page.addView(androidAutoStatus, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(14))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(Color.rgb(15, 43, 69), 20, Color.rgb(44, 133, 188))
        }
        hero.addView(label("VIDEO HUB • YOUR DRIVE • YOUR MEDIA", 10, Color.rgb(125, 214, 255), true))
        hero.addView(label("Smart Car Hub", 26, Color.WHITE, true))
        hero.addView(label("จัดการแอปและสื่อจากมือถือ แล้วส่งเฉพาะฟังก์ชันที่ Android Auto รองรับไปยังจอรถ", 12, Color.rgb(190, 210, 230), false))
        page.addView(hero, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        page.addView(label("QUICK LAUNCH", 12, Color.rgb(145, 165, 190), true))
        page.addView(space(8))
        page.addView(actionButton("♫  IPTV / M3U", "นำเข้าและจัดการเพลย์ลิสต์") { pickPlaylist() })
        page.addView(actionButton("▣  Smart Cockpit", "Dashboard บนมือถือ") { startActivity(Intent(this, DashboardActivity::class.java)) })
        page.addView(actionButton("◉  Browser", "เว็บเบราว์เซอร์มือถือ") { startActivity(Intent(this, BrowserActivity::class.java)) })
        page.addView(actionButton("⌖  Maps", "เปิดแผนที่ถ้าติดตั้งไว้") { openPackage("com.google.android.apps.maps") })

        page.addView(space(14))
        page.addView(label("แอปทั้งหมดในเครื่อง", 16, Color.WHITE, true))
        page.addView(label("รายการนี้ดึงจากแอปที่ติดตั้งและเปิดใช้งานได้จริงในโทรศัพท์", 11, Color.rgb(153, 177, 203), false))
        page.addView(space(8))
        addInstalledApps(page)

        page.addView(space(4))
        playlistStatus = label("กำลังตรวจสอบเพลย์ลิสต์…", 12, Color.rgb(255, 207, 112), true)

        fun tile(symbol: String, title: String, subtitle: String, action: () -> Unit): View {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(10), dp(12))
                background = rounded(Color.rgb(18, 31, 50), 16, Color.rgb(43, 74, 105))
                isClickable = true
                isFocusable = true
                minimumHeight = dp(104)
                setOnClickListener { action() }
            }
            card.addView(label(symbol, 24, Color.rgb(93, 211, 255), true))
            card.addView(label(title, 14, Color.WHITE, true))
            card.addView(label(subtitle, 10, Color.rgb(153, 177, 203), false))
            return card
        }
        fun tileRow(left: View, right: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(7) })
            row.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(7) })
            page.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }

        tileRow(
            tile("♫", "IPTV / M3U", "นำเข้าและจัดการเพลย์ลิสต์") { pickPlaylist() },
            tile("⌖", "Maps", "เปิดแผนที่บนมือถือ") { openPackage("com.google.android.apps.maps") }
        )
        tileRow(
            tile("▶", "YouTube", "เปิดบนมือถือ") { openPackage("com.google.android.youtube") },
            tile("N", "Netflix", "เปิดบนมือถือ") { openPackage("com.netflix.mediaclient") }
        )
        tileRow(
            tile("♪", "TikTok", "เปิดบนมือถือ") { openPackage("com.zhiliaoapp.musically") },
            tile("◉", "Browser", "เว็บเบราว์เซอร์มือถือ") { startActivity(Intent(this, BrowserActivity::class.java)) }
        )
        tileRow(
            tile("▣", "Smart Cockpit", "Dashboard บนมือถือ") { startActivity(Intent(this, DashboardActivity::class.java)) },
            tile("♫", "Music", "เปิดแอปเพลง") { openPackage("com.spotify.music") }
        )

        page.addView(space(4))
        playlistStatus = label("กำลังตรวจสอบเพลย์ลิสต์…", 12, Color.rgb(255, 207, 112), true)
        playlistStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        playlistStatus.background = rounded(Color.rgb(17, 31, 50), 14, Color.rgb(43, 74, 105))
        page.addView(playlistStatus, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        page.addView(label("ANDROID AUTO • ON-CAR MEDIA", 12, Color.rgb(145, 165, 190), true))
        page.addView(label("บนจอ Pioneer จะแสดงรายการเพลง/สื่อและปุ่มควบคุมตามรูปแบบ Android Auto ไม่สามารถแสดงหน้า Android Launcher, Browser หรือวิดีโออิสระแบบ Android Box ได้", 11, Color.rgb(160, 178, 200), false))
        page.addView(space(10))
        page.addView(actionButton("วิธีเปิด YARIS MIRROR บนจอรถ", "เชื่อม Android Auto → แท็บ Media → YARIS MIRROR → เพลย์ลิสต์ IPTV") {
            Toast.makeText(this, "เปิดแท็บ Media บนจอรถ แล้วเลือก YARIS MIRROR", Toast.LENGTH_LONG).show()
        })

        page.addView(space(14))
        page.addView(label("PHONE TOOLS", 12, Color.rgb(145, 165, 190), true))
        status = label("สถานะ: ยังไม่ได้เริ่มแชร์หน้าจอ", 12, Color.rgb(255, 207, 112), true)
        page.addView(status)
        address = label("ที่อยู่รับภาพจะแสดงตรงนี้หลังเริ่มแชร์", 11, Color.rgb(93, 211, 255), true)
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
        page.addView(label("YARIS MIRROR • PHONE HUB 1.0", 10, Color.rgb(100, 125, 155), true))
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