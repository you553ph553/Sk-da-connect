package com.example.car

import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.example.OctaviaDataApp

/**
 * Service Android Auto (catégorie IOT, Car App API 3+).
 * Connecte l'écran du véhicule (Skoda Octavia 2020) au singleton AndroidAutoVehicleDataSource.
 */
class OctaviaCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return if (isDebuggable) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session {
        val dataSource = (application as OctaviaDataApp).container.androidAutoDataSource
        return OctaviaCarSession(dataSource)
    }
}
