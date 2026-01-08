package net.rohitpatil.nowtuned

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class NowTunedApplication: Application() {

    override fun onCreate() {
        super.onCreate()
    }
}