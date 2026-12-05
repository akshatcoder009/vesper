package com.kio.vesper.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kio.vesper.security.LockRepository
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val state = LockRepository.getInstance(appContext).state.value
                    if (state.setupCompleted &&
                        state.lockedPackages.isNotEmpty() &&
                        PermissionHelper.hasUsageStatsPermission(appContext)
                    ) {
                        AppLockMonitorService.start(appContext)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
