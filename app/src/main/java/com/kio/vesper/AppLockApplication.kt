package com.kio.vesper

import android.app.Application
import android.content.ComponentCallbacks2
import com.kio.vesper.util.InstalledAppsLoader

class AppLockApplication : Application() {

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            InstalledAppsLoader.clearIconCache()
        }
    }
}
