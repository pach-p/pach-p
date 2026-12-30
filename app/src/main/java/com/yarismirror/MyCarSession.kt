package com.yarismirror

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/** Creates the browser screen hosted by Android for Cars. */
class MyCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen =
        WebViewCarScreen(carContext)
}
