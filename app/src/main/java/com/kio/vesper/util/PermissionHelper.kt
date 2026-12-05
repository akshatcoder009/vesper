package com.kio.vesper.util

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.kio.vesper.security.LockRepository
import com.kio.vesper.service.AppLockAccessibilityService
import com.kio.vesper.service.AppLockMonitorService

data class ProtectionPermissionsState(
    val hasUsageAccess: Boolean,
    val hasOverlayPermission: Boolean,
    val hasAccessibilityEnabled: Boolean,
    val hasNotificationPermission: Boolean,
    val isBatteryOptimizationIgnored: Boolean
) {
    val isCoreReady: Boolean
        get() = hasUsageAccess && (hasOverlayPermission || hasAccessibilityEnabled)
}

object PermissionHelper {

    fun getPermissionsState(context: Context): ProtectionPermissionsState {
        return ProtectionPermissionsState(
            hasUsageAccess = hasUsageStatsPermission(context),
            hasOverlayPermission = Settings.canDrawOverlays(context),
            hasAccessibilityEnabled = isAccessibilityServiceEnabled(context),
            hasNotificationPermission = hasNotificationPermission(context),
            isBatteryOptimizationIgnored = isIgnoringBatteryOptimizations(context)
        )
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (AppLockAccessibilityService.isConnected.get()) return true
        val expectedComponent = ComponentName(context, AppLockAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { raw ->
            ComponentName.unflattenFromString(raw.trim()) == expectedComponent
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun usageAccessIntent(context: Context): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }.let { intent ->
            if (intent.resolveActivity(context.packageManager) != null) {
                intent
            } else {
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            }
        }
    }

    fun overlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun accessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun batteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun appDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun safeStartActivity(context: Context, intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(appDetailsIntent(context))
                true
            }.getOrDefault(false)
        }
    }

    fun syncMonitorService(context: Context) {
        val appContext = context.applicationContext
        val state = LockRepository.getInstance(appContext).state.value
        val shouldRun = state.setupCompleted &&
            state.lockedPackages.isNotEmpty() &&
            hasUsageStatsPermission(appContext)
        if (shouldRun) {
            AppLockMonitorService.start(appContext)
        } else {
            AppLockMonitorService.stop(appContext)
        }
    }
}
