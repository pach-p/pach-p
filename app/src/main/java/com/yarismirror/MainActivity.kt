package com.yarismirror

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.text.InputType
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
    private lateinit var compatibilityStatus: TextView
    private val statusHandler = Handler(Looper.getMainLooper())
    private val statusPoll = object : Runnable {
        override fun run() {
            refreshAndroidAutoStatus()
            refreshCompatibilityStatus()
            statusHandler.postDelayed(this, 1500)
        }
    }
    private val captureRequest = 4102
    private val playlistRequest = 4103

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 10, 20)
        window.navigationBarColor = Color.rgb(7, 10, 20)
        if (intent?.categories?.contains("android.intent.category.CAR_LAUNCHER") == true) {
            val browserIntent = Intent(this, BrowserActivity::class.java)
            intent?.dataString?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let {
                browserIntent.putExtra(BrowserActivity.EXTRA_URL, it)
            }
            startActivity(browserIntent)
            finish()
            return
        }
        buildScreen()
        handleSharedUrl(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedUrl(intent)
    }

    private fun handleSharedUrl(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_SEND) return
        if (incoming.type != "text/plain") return
        val shared = incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val candidate = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(shared)?.value
            ?.trimEnd('.', ',', ')', ']', '}', '!', '?') ?: return
        val host = try { Uri.parse(candidate).host?.lowercase(java.util.Locale.ROOT) } catch (_: Exception) { null }
        val validHost = host == "youtu.be" || host == "youtube.com" || host?.endsWith(".youtube.com") == true
        if (!validHost) {
            Toast.makeText(this, "ลิงก์ที่แชร์ไม่ใช่ YouTube", Toast.LENGTH_LONG).show()
            return
        }
        getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
            .putString("pending_url", candidate)
            .putLong("pending_at", System.currentTimeMillis())
            .apply()
        Toast.makeText(this, "รับลิงก์ YouTube แล้ว • เพิ่มเข้าคิว Auto Link", Toast.LENGTH_LONG).show()
    }

    override fun onResume() {
        super.onResume()
        refreshAndroidAutoStatus()
        refreshCompatibilityStatus()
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
        val carPrefs = getSharedPreferences("yaris_car", MODE_PRIVATE)
        val carEvent = carPrefs.getString("car_app_event", "ยังไม่พบการเรียก Car App Service") ?: "ยังไม่พบการเรียก Car App Service"
        val carDetails = carPrefs.getString("car_app_details", "") ?: ""
        val carEventTime = carPrefs.getLong("car_app_event_at", 0L)
        val carEventClock = if (carEventTime > 0L) java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(carEventTime)) else "-"
        androidAutoStatus.text = buildString {
            append(if (connected) "● Media Browser เชื่อมต่ออยู่" else "○ Media Browser ไม่ได้เชื่อมต่ออยู่")
            append("\nClient: ").append(client)
            append("\nเหตุการณ์ล่าสุด: ").append(event).append(" @ ").append(eventClock)
            if (details.isNotBlank()) append("\n").append(details)
            if (lastSeen > 0L) append("\nพบการเรียก onGetRoot ล่าสุด: ").append(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(lastSeen)))
            append("\nCar App: ").append(carEvent).append(" @ ").append(carEventClock)
            if (carDetails.isNotBlank()) append("\n").append(carDetails)
        }
        androidAutoStatus.setTextColor(if (connected) Color.rgb(105, 230, 165) else Color.rgb(255, 207, 112))
    }

    private fun refreshCompatibilityStatus() {
        if (!::compatibilityStatus.isInitialized) return
        val manufacturer = android.os.Build.MANUFACTURER.orEmpty()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
        val model = android.os.Build.MODEL.orEmpty()
        val androidVersion = android.os.Build.VERSION.RELEASE ?: "ไม่ทราบ"
        val sdk = android.os.Build.VERSION.SDK_INT
        val presentationDisplays = try {
            (getSystemService(DISPLAY_SERVICE) as DisplayManager)
                .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        } catch (_: Exception) { emptyArray() }
        val androidAutoInstalled = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo("com.google.android.projection.gearhead", 0)
            true
        } catch (_: Exception) { false }

        compatibilityStatus.text = buildString {
            append("มือถือ: ").append(manufacturer).append(" ").append(model)
            append("\nAndroid ").append(androidVersion).append(" (API ").append(sdk).append(")")
            append("\nAndroid Auto: ").append(if (androidAutoInstalled) "ติดตั้งแล้ว" else "ยังไม่พบแอป")
            append("\n\nโหมดที่ตรวจสอบได้")
            append("\n• Android Auto: ").append(if (androidAutoInstalled && sdk >= 28) "พร้อมสำหรับการเชื่อมต่อพื้นฐาน" else "ยังไม่พร้อม — ตรวจสอบแอป/เวอร์ชัน Android")
            append("\n• WebLink / HDMI / USB Video: ยังยืนยันไม่ได้จากมือถือ ต้องตรวจรุ่นและช่องรับภาพของจอรถ")
            append("\n• ฉาย YouTube/Browser ผ่าน Android Auto: ไม่รับประกันและไม่เปิดใช้ด้วย Media Browser")
            append("\n\nหมายเหตุ: ผลนี้ตรวจฝั่งมือถือเท่านั้น ไม่ได้ยืนยันว่าจอรถรับภาพหรือเล่นวิดีโอได้")
        }
        compatibilityStatus.setTextColor(
            if (androidAutoInstalled && sdk >= 28) Color.rgb(151, 205, 225)
            else Color.rgb(255, 207, 112)
        )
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
        brand.addView(label("AUTO LINK", 25, Color.WHITE, true))
        brand.addView(label("PREMIUM SMART COCKPIT  /  PHONE HUB", 9, Color.rgb(111, 205, 245), true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val version = TextView(this).apply {
            text = "SMART HUB"
            textSize = 9f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.rgb(14, 45, 66), 20, Color.rgb(35, 112, 151))
        }
        header.addView(version)
        page.addView(header)
        page.addView(space(16))
        val welcome = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        welcome.addView(label("YOUR DRIVE, REIMAGINED", 10, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        welcome.addView(label(java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale("th", "TH")).format(java.util.Date()).uppercase(java.util.Locale.getDefault()), 9, Color.rgb(128, 157, 184), true))
        page.addView(welcome)
        page.addView(space(10))

        // Connection status panel
        val connectionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(18, 34, 52), Color.rgb(14, 25, 40))).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(43, 91, 121))
            }
        }
        val connectionHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        connectionHead.addView(label("CONNECTION CENTER", 11, Color.WHITE, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        connectionHead.addView(label("● LIVE", 9, Color.rgb(93, 220, 170), true))
        connectionCard.addView(connectionHead)
        androidAutoStatus = label("กำลังตรวจสอบสถานะ…", 11, Color.rgb(255, 207, 112), false)
        androidAutoStatus.setPadding(0, dp(8), 0, 0)
        connectionCard.addView(androidAutoStatus)
        page.addView(connectionCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(10))
        val compatibilityCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(Color.rgb(17, 27, 43), 18, Color.rgb(43, 91, 121))
        }
        compatibilityCard.addView(label("DEVICE & DISPLAY COMPATIBILITY", 11, Color.WHITE, true))
        compatibilityStatus = label("กำลังตรวจสอบมือถือ…", 11, Color.rgb(151, 174, 201), false).apply {
            setPadding(0, dp(8), 0, dp(8))
        }
        compatibilityCard.addView(compatibilityStatus)
        compatibilityCard.addView(actionButton("↻  ตรวจสอบความเข้ากันได้อีกครั้ง", "ตรวจข้อมูลมือถือและแอป Android Auto ที่ติดตั้ง") {
            refreshCompatibilityStatus()
        })
        compatibilityCard.addView(actionButton("เปิดการตั้งค่า Android Auto", "ตรวจสอบการเชื่อมต่อกับจอรถในระบบ Android") {
            val settingsIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:com.google.android.projection.gearhead"))
            try { startActivity(settingsIntent) } catch (_: Exception) {
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
            }
        })
        page.addView(compatibilityCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        // Premium cockpit hero panel
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(17))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(34, 28, 68), Color.rgb(16, 43, 68), Color.rgb(10, 24, 42))).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.rgb(63, 112, 157))
            }
        }
        val heroTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heroTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heroTitles.addView(label("UNIVERSAL CAR CONNECT", 10, Color.rgb(147, 220, 255), true))
        heroTitles.addView(label("SMART COCKPIT", 19, Color.WHITE, true))
        heroTop.addView(heroTitles, LinearLayout.LayoutParams(0, -2, 1f))
        val clock = label(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date()), 25, Color.WHITE, true)
        heroTop.addView(clock)
        hero.addView(heroTop)
        hero.addView(space(12))
        val carStage = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(27, 46, 78), Color.rgb(25, 36, 65))).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(65, 93, 139))
            }
        }
        val carIcon = label("🚙", 42, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        carStage.addView(carIcon, LinearLayout.LayoutParams(dp(78), dp(66)))
        val carInfo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        carInfo.addView(label("DIGITAL DRIVE SPACE", 9, Color.rgb(137, 207, 255), true))
        carInfo.addView(label("ทุกการเดินทาง\nเริ่มต้นที่นี่", 16, Color.WHITE, true).apply {
            setPadding(0, dp(3), 0, 0)
        })
        carStage.addView(carInfo, LinearLayout.LayoutParams(0, -2, 1f))
        carStage.addView(label("›", 27, Color.rgb(112, 218, 255), true))
        hero.addView(carStage)
        hero.addView(space(11))
        val heroActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun heroChip(caption: String, icon: String): View {
            return TextView(this).apply {
                text = "$icon  $caption"
                textSize = 9f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(9), dp(9), dp(9), dp(9))
                background = rounded(Color.rgb(20, 65, 91), 12, Color.rgb(54, 125, 158))
            }
        }
        heroActions.addView(heroChip("MEDIA", "♫"), LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        heroActions.addView(heroChip("APPS", "▦"), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5); rightMargin = dp(5) })
        heroActions.addView(heroChip("TOOLS", "⌘"), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        hero.addView(heroActions)
        page.addView(hero, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(20))
        page.addView(label("01  /  QUICK ACCESS", 10, Color.rgb(123, 164, 194), true))
        page.addView(space(9))

        fun tile(symbol: String, title: String, subtitle: String, action: () -> Unit): View {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(13), dp(12), dp(13))
                minimumHeight = dp(116)
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.rgb(27, 47, 68), Color.rgb(17, 31, 49))).apply {
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), Color.rgb(47, 78, 105))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
            val glyph = label(symbol, 23, Color.rgb(117, 220, 255), true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.rgb(16, 65, 88), 13, Color.rgb(38, 112, 143))
                setPadding(dp(8), dp(5), dp(8), dp(5))
            }
            card.addView(glyph, LinearLayout.LayoutParams(dp(42), dp(40)))
            card.addView(label(title, 13, Color.WHITE, true).apply { setPadding(0, dp(9), 0, dp(2)) })
            card.addView(label(subtitle, 9, Color.rgb(155, 180, 204), false))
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
        page.addView(label("02  /  MEDIA LIBRARY", 10, Color.rgb(123, 164, 194), true))
        page.addView(space(8))
        playlistStatus = label("กำลังตรวจสอบเพลย์ลิสต์…", 11, Color.rgb(255, 207, 112), false)
        playlistStatus.setPadding(dp(14), dp(12), dp(14), dp(12))
        playlistStatus.background = rounded(panel, 14, Color.rgb(43, 74, 105))
        page.addView(playlistStatus, LinearLayout.LayoutParams(-1, -2))
        page.addView(space(8))
        page.addView(actionButton("＋  นำเข้าเพลย์ลิสต์ M3U / M3U8", "เลือกไฟล์จากโทรศัพท์เพื่อเพิ่มช่องใน Auto Link") { pickPlaylist() })

        page.addView(space(10))
        page.addView(label("03  /  YOUR APPS", 10, Color.rgb(123, 164, 194), true))
        page.addView(label("แตะเพื่อเปิดแอปที่ติดตั้งอยู่ในเครื่อง", 10, muted, false))
        page.addView(space(8))
        addInstalledApps(page)

        page.addView(space(12))
        page.addView(label("04  /  ANDROID AUTO", 10, Color.rgb(123, 164, 194), true))
        val aaCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(panel, 17, Color.rgb(43, 74, 105))
        }
        aaCard.addView(label("เมนูสื่อสำหรับหน้าจอรถ", 14, Color.WHITE, true))
        aaCard.addView(label("ส่งลิงก์ YouTube ไปยังแอปปลายทางที่ติดตั้งและรองรับการรับลิงก์ได้ แต่การแสดงวิดีโอบนจอ Pioneer ขึ้นอยู่กับแอปปลายทางและความเข้ากันได้ของเครื่องเสียง", 10, muted, false).apply {
            setPadding(0, dp(6), 0, dp(10))
        })
        aaCard.addView(actionButton("🌐  เปิด Browser / ส่งไปจอภายนอก", "เปิด YouTube หรือเว็บไซต์ แล้วกดเล่นบนจอรถเมื่อมีจอรับภาพที่รองรับ") {
            startActivity(Intent(this, BrowserActivity::class.java))
        })
        aaCard.addView(actionButton("▶  SEND YOUTUBE TO CAR", "วางลิงก์ YouTube แล้วส่งเข้าคิวจอรถ") {
            showSendYoutubeDialog()
        })
        aaCard.addView(actionButton("⌨  พิมพ์ค้นหาจากมือถือ", "พิมพ์คำค้นบน Vivo แล้วส่งคำค้นไปยังหน้า YouTube บนจอรถ") {
            showRemoteYoutubeSearchDialog()
        })
        aaCard.addView(actionButton("วิธีเปิด YARIS MIRROR บนจอรถ", "Android Auto → Media → YARIS MIRROR") {
            Toast.makeText(this, "เปิดแท็บ Media บนจอรถ แล้วเลือก YARIS MIRROR", Toast.LENGTH_LONG).show()
        })
        page.addView(aaCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(space(16))
        page.addView(label("05  /  SCREEN TOOLS", 10, Color.rgb(123, 164, 194), true))
        status = label("สถานะ: ยังไม่ได้เริ่มแชร์หน้าจอ", 11, Color.rgb(255, 207, 112), true)
        status.setPadding(0, dp(7), 0, dp(5))
        page.addView(status)
        address = label("ที่อยู่รับภาพจะแสดงหลังเริ่มแชร์", 10, accent, false)
        page.addView(address)
        page.addView(actionButton("เริ่มส่งภาพผ่าน Wi-Fi", "สำหรับอุปกรณ์รับภาพที่รองรับเท่านั้น") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
        })
        page.addView(actionButton("เปิดสิทธิ์ควบคุมการแตะ", "เปิด Accessibility เพื่อส่งคำสั่งแตะ/เลื่อนจากจอรถกลับมายังมือถือ") {
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        page.addView(actionButton("เปิดหน้าทดสอบบนมือถือ", "เปิดหน้าเว็บทดสอบเพื่อดูภาพที่ฉายไปยังจอรถ") {
            startActivity(Intent(this, BrowserActivity::class.java).putExtra(BrowserActivity.EXTRA_URL, "https://example.com"))
        })
        page.addView(actionButton("หยุดส่งภาพ", "ปิดบริการฉายหน้าจอและหยุดการจับภาพ") {
            stopService(Intent(this, ProjectionService::class.java).setAction(ProjectionService.ACTION_STOP))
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
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = rounded(Color.rgb(19, 31, 47), 15, Color.rgb(43, 69, 94))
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
            setPadding(dp(17), dp(15), dp(17), dp(15))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(23, 43, 63), Color.rgb(16, 29, 45))).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(43, 75, 101))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        card.addView(label(title, 16, Color.WHITE, true))
        card.addView(label(subtitle, 11, Color.rgb(153, 177, 203), false))
        card.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        return card
    }

    private fun showSendYoutubeDialog() {
        val field = EditText(this).apply {
            hint = "https://www.youtube.com/watch?v=..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setText(intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty())
            setSelection(text.length)
        }
        val input = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle("ส่ง YouTube ไปยังรถ")
            .setMessage("วางลิงก์ YouTube เพื่อเพิ่มเข้าคิวของ YARIS MIRROR หรือใช้ YouTube → แชร์ → YARIS MIRROR บนโทรศัพท์")
            .setView(input)
            .setNegativeButton("ยกเลิก", null)
            .setPositiveButton("SEND TO CAR") { _, _ ->
                val link = field.text.toString().trim()
                val host = try { Uri.parse(link).host?.lowercase(java.util.Locale.ROOT) } catch (_: Exception) { null }
                val validHost = host == "youtu.be" || host == "youtube.com" || host?.endsWith(".youtube.com") == true
                if (!link.startsWith("https://") && !link.startsWith("http://") || !validHost) {
                    Toast.makeText(this, "กรุณาใส่ลิงก์ YouTube ที่ถูกต้อง", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
                    .putString("pending_url", link)
                    .putLong("pending_at", System.currentTimeMillis())
                    .apply()
                Toast.makeText(
                    this,
                    "เพิ่มลิงก์เข้าคิวแล้ว • ระบบจะส่งต่อเมื่อ Car App Service รองรับการเปิด URL",
                    Toast.LENGTH_LONG
                ).show()
            }
            .show()
    }

    private fun showRemoteYoutubeSearchDialog() {
        val field = EditText(this).apply {
            hint = "พิมพ์คำค้นหา YouTube"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("ค้นหา YouTube บนจอรถ")
            .setMessage("พิมพ์คำค้นบนโทรศัพท์ แล้ว YARIS MIRROR จะส่งคำค้นไปยังหน้า YouTube ที่เปิดอยู่บนจอรถ เมื่อมี WebView ปลายทางที่รองรับ")
            .setView(field)
            .setNegativeButton("ยกเลิก", null)
            .setPositiveButton("ส่งคำค้น") { _, _ ->
                val query = field.text.toString().trim()
                if (query.isNotBlank()) {
                    getSharedPreferences("yaris_car", MODE_PRIVATE).edit()
                        .putString("remote_search_query", query)
                        .putLong("remote_search_at", System.currentTimeMillis())
                        .apply()
                    Toast.makeText(this, "ส่งคำค้นแล้ว • รอหน้าจอรถรับคำสั่ง", Toast.LENGTH_LONG).show()
                }
            }
            .show()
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
                val service = Intent(this, ProjectionService::class.java).apply {
                    putExtra(ProjectionService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ProjectionService.EXTRA_DATA, data)
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    status.text = "สถานะ: กำลังรอ Surface จากจอรถ"
                    address.text = "เชื่อมต่อ Android Auto แล้วเปิด Auto Link บนจอรถ เพื่อแนบ Surface สำหรับฉายภาพ"
                    Toast.makeText(this, "อนุญาตจับภาพแล้ว • รอจอรถเชื่อมต่อ", Toast.LENGTH_LONG).show()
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