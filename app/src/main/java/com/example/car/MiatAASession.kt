package com.example.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session

class MiatAASession : Session() {
    private var activeScreen: MiatAACarScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        return MiatAACarScreen(carContext).also { activeScreen = it }
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        activeScreen?.onCarThemeChanged()
    }
}
