package com.example.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.data.source.AndroidAutoVehicleDataSource

class OctaviaCarSession(
    private val dataSource: AndroidAutoVehicleDataSource,
) : Session(), DefaultLifecycleObserver {

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreateScreen(intent: Intent): Screen {
        return OctaviaCarScreen(carContext, dataSource)
    }

    override fun onCreate(owner: LifecycleOwner) {
        dataSource.attachCarContext(carContext)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        dataSource.detachCarContext()
    }
}
