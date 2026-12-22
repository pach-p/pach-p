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
                    .setTitle("Pioneer")
                    .setText("สถานะการเชื่อมต่อ")
                    .setImage(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_view)
                        ).build(),
                        GridItem.IMAGE_TYPE_ICON
                    )
                    .setOnClickListener {
                        screenManager.push(
                            YarisInfoScreen(carContext, "Pioneer", "เชื่อมต่อจอ Pioneer กับ Wi-Fi Hotspot ของโทรศัพท์ และเปิด YARIS MIRROR บนมือถือเพื่อเริ่มแชร์ภาพ")
                        )
                    }
                    .build()
            )
            .addItem(
                GridItem.Builder()
                    .setTitle("YARIS MIRROR")
                    .setText("เปิดหน้าควบคุมบนมือถือ")
                    .setImage(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_manage)
                        ).build(),
                        GridItem.IMAGE_TYPE_ICON
                    )
                    .setOnClickListener {
                        screenManager.push(
                            YarisInfoScreen(carContext, "ควบคุม YARIS MIRROR", "การอนุญาตจับภาพหน้าจอต้องทำบนโทรศัพท์ก่อน Android Auto ไม่อนุญาตให้เริ่ม MediaProjection จากหน้าจอรถโดยตรง")
                        )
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
}

private class YarisInfoScreen(
    carContext: CarContext,
    private val titleText: String,
    private val message: String
) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        return MessageTemplate.Builder(message)
            .setTitle(titleText)
            .setHeader(
                Header.Builder()
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .addAction(
                androidx.car.app.model.Action.Builder()
                    .setTitle("กลับ")
                    .setOnClickListener { screenManager.pop() }
                    .build()
            )
            .build()
    }
}
