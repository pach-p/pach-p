package com.yarismirror

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator

/**
 * Android for Cars entry point. The host must accept this app category and
 * grant the navigation surface before a custom surface can be rendered.
 */
class YarisCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator =
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString("car_app_event", "onCreateSession")
            .putString("car_app_details", "CarAppService session created")
            .putLong("car_app_event_at", System.currentTimeMillis())
            .apply()
        return MyCarSession()
    }

    companion object {
        private const val PREFS = "yaris_car"
    }
}
