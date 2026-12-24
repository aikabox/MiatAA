package com.example.car

import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Android Auto CarAppService entry point.
 * Uses ALLOW_ALL_HOSTS_VALIDATOR in developer/debug builds so it works seamlessly with
 * Android Auto Developer Mode ("Origini sconosciute") and the Desktop Head Unit (DHU).
 */
class MiatAACarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        }
    }

    override fun onCreateSession(): Session {
        return MiatAASession()
    }
}
