package com.example

import android.app.Application
import com.example.ble.TelemetryRepository
import com.example.data.SettingsRepository

class MiatAAApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var telemetryRepository: TelemetryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        telemetryRepository = TelemetryRepository(this, settingsRepository)
    }
}
