package com.yarismirror

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat

class YarisCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = YarisSession()
}

private class YarisSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = YarisHomeScreen(carContext)
}

private class YarisHomeScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
            .addItem(
                GridItem.Builder()
                    .setTitle("ตั้งค่าการเชื่อมต่อ")
                    .setText("เปิดแอปบนโทรศัพท์")
                    .setImage(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_manage)
                        ).build(),
                        GridItem.IMAGE_TYPE_ICON
                    )
                    .setOnClickListener { openPhoneApp() }
                    .build()
            )
            .addItem(
                GridItem.Builder()
                    .setTitle("สถานะการใช้งาน")
                    .setText("วิธีเชื่อมต่อจอ Pioneer")
                    .setImage(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_info_details)
                        ).build(),
                        GridItem.IMAGE_TYPE_ICON
                    )
                    .setOnClickListener {
                        screenManager.push(YarisInfoScreen(carContext))
                    }
                    .build()
            )
            .build()

        return GridTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle("YARIS MIRROR")
                    .setStartHeaderAction(Action.APP_ICON)
                    .build()
            )
            .setSingleList(list)
            .build()
    }

    private fun openPhoneApp() {
        val intent = Intent(carContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        carContext.startActivity(intent)
    }
}

private class YarisInfoScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        return MessageTemplate.Builder(
            "1. จอดรถในที่ปลอดภัยก่อน\n" +
            "2. เปิด Hotspot บนโทรศัพท์และเชื่อมต่อจอ Pioneer เข้ากับเครือข่ายเดียวกัน\n" +
            "3. เปิด YARIS MIRROR บนโทรศัพท์เพื่ออนุญาตจับภาพและเริ่มส่งภาพ\n" +
            "4. เปิด URL ที่แอปแสดงในเบราว์เซอร์ของจอ Pioneer\n\n" +
            "Android Auto ใช้สำหรับเปิดหน้าควบคุมเท่านั้น ไม่สามารถเริ่มจับภาพหน้าจอหรือแสดงวิดีโอจากโทรศัพท์บนจอรถได้โดยตรง"
        )
            .setTitle("วิธีเชื่อมต่อ Pioneer")
            .setHeader(
                Header.Builder()
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("เปิดแอปบนโทรศัพท์")
                    .setOnClickListener {
                        val intent = Intent(carContext, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        carContext.startActivity(intent)
                    }
                    .build()
            )
            .build()
    }
}
