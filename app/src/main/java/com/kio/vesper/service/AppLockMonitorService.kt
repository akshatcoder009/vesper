package com.kio.vesper.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kio.vesper.MainActivity
import com.kio.vesper.R
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppLockMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var stateObserverJob: Job? = null

    private lateinit var sessionManager: AppLockSessionManager
    private lateinit var repository: LockRepository
    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var notificationManager: NotificationManager

    private val screenInteractiveFlow = MutableStateFlow(true)
    private val keyguardLockedFlow = MutableStateFlow(false)

    private var lastEventTimestamp: Long = 0L
    private var currentForegroundPackage: String? = null
    private val reusableEvent = UsageEvents.Event()
    private var cachedUsagePermission = false
    private var lastPermissionCheckElapsed = 0L
    private var lastNotifiedCount = -1

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractiveFlow.value = false
                    keyguardLockedFlow.value = true
                    sessionManager.onScreenOff()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractiveFlow.value = powerManager.isInteractive
                    keyguardLockedFlow.value = keyguardManager.isKeyguardLocked
                    lastEventTimestamp = System.currentTimeMillis() - 1000L
                    cachedUsagePermission = PermissionHelper.hasUsageStatsPermission(this@AppLockMonitorService)
                    lastPermissionCheckElapsed = SystemClock.elapsedRealtime()
                }
                Intent.ACTION_USER_PRESENT -> {
                    screenInteractiveFlow.value = true
                    keyguardLockedFlow.value = false
                    lastEventTimestamp = System.currentTimeMillis() - 1000L
                    cachedUsagePermission = PermissionHelper.hasUsageStatsPermission(this@AppLockMonitorService)
                    lastPermissionCheckElapsed = SystemClock.elapsedRealtime()
                    // Re-check immediately on unlock if AccessibilityService is active
                    currentForegroundPackage?.let { pkg ->
                        if (AppLockAccessibilityService.isConnected.get()) {
                            sessionManager.onForegroundPackageObserved(pkg)
                        }
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sessionManager = AppLockSessionManager.getInstance(this)
        repository = LockRepository.getInstance(this)
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        notificationManager = getSystemService(NotificationManager::class.java)

        screenInteractiveFlow.value = powerManager.isInteractive
        keyguardLockedFlow.value = keyguardManager.isKeyguardLocked
        lastEventTimestamp = System.currentTimeMillis() - 1500L
        cachedUsagePermission = PermissionHelper.hasUsageStatsPermission(this)
        lastPermissionCheckElapsed = SystemClock.elapsedRealtime()

        createNotificationChannel()
        startAsForeground(repository.state.value.lockedPackages.size)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        observeMonitoringConditions()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = repository.state.value
        if (!state.setupCompleted || state.lockedPackages.isEmpty() || !PermissionHelper.hasUsageStatsPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground(state.lockedPackages.size)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        monitorJob?.cancel()
        stateObserverJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeMonitoringConditions() {
        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            launch {
                repository.state
                    .map { it.lockedPackages.size }
                    .distinctUntilChanged()
                    .collect { count ->
                        if (count == 0) {
                            stopSelf()
                        } else if (count != lastNotifiedCount) {
                            lastNotifiedCount = count
                            notificationManager.notify(NOTIFICATION_ID, buildNotification(count))
                        }
                    }
            }

            // Suspend polling completely whenever screen is off, keyguard is locked,
            // 0 apps are locked, or AccessibilityService is handling 0ms window events.
            combine(
                screenInteractiveFlow,
                keyguardLockedFlow,
                AppLockAccessibilityService.isConnectedFlow,
                repository.state.map { it.lockedPackages.isNotEmpty() && it.setupCompleted }.distinctUntilChanged()
            ) { interactive, keyguardLocked, a11yConnected, hasLockedApps ->
                interactive && !keyguardLocked && !a11yConnected && hasLockedApps
            }.distinctUntilChanged().collect { shouldPoll ->
                monitorJob?.cancel()
                monitorJob = null
                if (shouldPoll) {
                    monitorJob = launch {
                        while (isActive) {
                            val nowElapsed = SystemClock.elapsedRealtime()
                            if (nowElapsed - lastPermissionCheckElapsed >= PERMISSION_RECHECK_MS) {
                                cachedUsagePermission = PermissionHelper.hasUsageStatsPermission(this@AppLockMonitorService)
                                lastPermissionCheckElapsed = nowElapsed
                            }
                            if (cachedUsagePermission) {
                                pollForegroundPackage()
                            } else {
                                stopSelf()
                                break
                            }
                            delay(POLL_INTERVAL_MS)
                        }
                    }
                }
            }
        }
    }

    private fun pollForegroundPackage() {
        val now = System.currentTimeMillis()
        // Guard against backward wall-clock jumps
        if (lastEventTimestamp > now) {
            lastEventTimestamp = now - 1000L
        }
        val queryStart = (lastEventTimestamp - 150L).coerceAtLeast(now - 3000L)
        val events = runCatching { usageStatsManager.queryEvents(queryStart, now) }.getOrNull() ?: return

        var newestPkg: String? = null
        var newestTime = lastEventTimestamp

        while (events.hasNextEvent()) {
            events.getNextEvent(reusableEvent)
            val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                reusableEvent.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                reusableEvent.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isForegroundEvent && reusableEvent.timeStamp in newestTime..now) {
                newestTime = reusableEvent.timeStamp
                newestPkg = reusableEvent.packageName
            }
        }

        val previousPkg = currentForegroundPackage
        if (newestPkg != null) {
            lastEventTimestamp = newestTime
            currentForegroundPackage = newestPkg
        }

        val activePkg = currentForegroundPackage ?: return
        val lockedNeedsAttention = repository.state.value.lockedPackages.contains(activePkg) &&
            !sessionManager.isPackageUnlocked(activePkg)
        if (newestPkg != null && newestPkg != previousPkg || lockedNeedsAttention) {
            sessionManager.onForegroundPackageObserved(activePkg)
        }
    }

    private fun startAsForeground(lockedCount: Int) {
        lastNotifiedCount = lockedCount
        val notification = buildNotification(lockedCount)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(count: Int): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (count == 1) {
            "Protecting 1 locked app"
        } else {
            "Protecting $count locked apps"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lock_notification)
            .setContentTitle("Vesper active")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "vesper_protection_channel"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 280L
        private const val PERMISSION_RECHECK_MS = 8_000L

        fun start(context: Context) {
            val intent = Intent(context.applicationContext, AppLockMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, AppLockMonitorService::class.java)
                )
            }
        }
    }
}
