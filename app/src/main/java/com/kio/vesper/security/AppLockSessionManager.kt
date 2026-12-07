package com.kio.vesper.security

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import com.kio.vesper.data.RelockTimeout
import com.kio.vesper.ui.lock.LockActivity
import com.kio.vesper.util.InstalledAppsLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.HashMap

class AppLockSessionManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val repository = LockRepository.getInstance(appContext)
    private val lock = Any()

    // Value is SystemClock.elapsedRealtime() deadline, or Long.MAX_VALUE for IMMEDIATE / AFTER_SCREEN_OFF
    private val unlockedApps = HashMap<String, Long>()

    private var lastForegroundPackage: String? = null
    private var activeLockTarget: String? = null
    private var isLockActivityShowing: Boolean = false
    private var lastLockLaunchElapsed: Long = 0L

    private var selfUnlockedUntil: Long = 0L
    private var selfUnlockedWhileActive: Boolean = false
    private var permissionReturnDeadlineElapsed: Long = 0L

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedImePackages: Set<String> = emptySet()

    @Volatile
    private var cachedDefaultImePackage: String? = null

    init {
        ioScope.launch {
            refreshImeCache()
            repository.state
                .map { it.lockedPackages }
                .distinctUntilChanged()
                .collect { locked ->
                    if (locked.isNotEmpty()) {
                        InstalledAppsLoader.prewarmLockedPackages(appContext, locked)
                    }
                }
        }
        val imeFilter = IntentFilter(Intent.ACTION_INPUT_METHOD_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        ioScope.launch { refreshImeCache() }
                    }
                },
                imeFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun refreshImeCache() {
        val defaultIme = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')
        }.getOrNull()
        cachedDefaultImePackage = defaultIme

        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        cachedImePackages = imm?.enabledInputMethodList?.mapTo(HashSet()) { it.packageName } ?: emptySet()
    }

    fun markLaunchingPermissionSettings() = synchronized(lock) {
        permissionReturnDeadlineElapsed = SystemClock.elapsedRealtime() + PERMISSION_RETURN_WINDOW_MS
    }

    fun clearPermissionSettingsPending() = synchronized(lock) {
        permissionReturnDeadlineElapsed = 0L
    }

    fun onForegroundPackageObserved(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        val pkgToLock: String? = synchronized(lock) {
            val state = repository.state.value
            if (!state.setupCompleted || !repository.hasCredential()) return

            if (isIgnoredTransientPackageLocked(packageName, state.lockedPackages)) {
                return
            }

            if (packageName == appContext.packageName) {
                // If LockActivity isn't showing, MainActivity itself is in foreground:
                // in IMMEDIATE mode, switching into AppLock re-locks previously unlocked external apps.
                if (!isLockActivityShowing && state.relockTimeout == RelockTimeout.IMMEDIATE) {
                    unlockedApps.clear()
                }
                lastForegroundPackage = packageName
                return
            }

            // If user navigated away to an unrelated app while awaiting a permission screen, clear the exemption
            if (permissionReturnDeadlineElapsed > 0L && !SETTINGS_PACKAGES.contains(packageName)) {
                permissionReturnDeadlineElapsed = 0L
            }

            val previous = lastForegroundPackage
            if (previous != packageName) {
                lastForegroundPackage = packageName
                if (state.relockTimeout == RelockTimeout.IMMEDIATE && previous != null) {
                    val iter = unlockedApps.entries.iterator()
                    while (iter.hasNext()) {
                        val entry = iter.next()
                        if (entry.key != packageName) {
                            iter.remove()
                        }
                    }
                }
            }

            if (!state.lockedPackages.contains(packageName)) return
            if (isPackageUnlockedLocked(packageName, state.relockTimeout)) return

            val now = SystemClock.elapsedRealtime()
            if (isLockActivityShowing && activeLockTarget == packageName) return
            if (activeLockTarget == packageName && now - lastLockLaunchElapsed < 300L) return

            activeLockTarget = packageName
            lastLockLaunchElapsed = now
            packageName
        }

        if (pkgToLock != null) {
            startLockActivity(pkgToLock)
        }
    }

    fun onVisiblePackagesObserved(visiblePackages: Set<String>) {
        if (visiblePackages.isEmpty()) return
        val pkgToLock: String? = synchronized(lock) {
            val state = repository.state.value
            if (!state.setupCompleted || !repository.hasCredential()) return
            if (isLockActivityShowing) return

            var target: String? = null
            for (pkg in visiblePackages) {
                if (pkg == appContext.packageName) continue
                if (state.lockedPackages.contains(pkg) && !isPackageUnlockedLocked(pkg, state.relockTimeout)) {
                    val now = SystemClock.elapsedRealtime()
                    if (!(activeLockTarget == pkg && now - lastLockLaunchElapsed < 300L)) {
                        activeLockTarget = pkg
                        lastLockLaunchElapsed = now
                        target = pkg
                    }
                    break
                }
            }
            target
        }

        if (pkgToLock != null) {
            startLockActivity(pkgToLock)
        }
    }

    fun isPackageUnlocked(packageName: String): Boolean = synchronized(lock) {
        isPackageUnlockedLocked(packageName, repository.state.value.relockTimeout)
    }

    private fun isPackageUnlockedLocked(packageName: String, timeout: RelockTimeout): Boolean {
        val deadline = unlockedApps[packageName] ?: return false
        val now = SystemClock.elapsedRealtime()
        return when (timeout) {
            RelockTimeout.IMMEDIATE,
            RelockTimeout.AFTER_SCREEN_OFF -> true
            else -> {
                if (now < deadline) {
                    true
                } else {
                    unlockedApps.remove(packageName)
                    false
                }
            }
        }
    }

    fun markPackageUnlocked(packageName: String) = synchronized(lock) {
        val timeout = repository.state.value.relockTimeout
        val now = SystemClock.elapsedRealtime()
        val deadline = when (timeout) {
            RelockTimeout.IMMEDIATE,
            RelockTimeout.AFTER_SCREEN_OFF -> Long.MAX_VALUE
            else -> now + timeout.durationMs
        }
        unlockedApps[packageName] = deadline
        if (activeLockTarget == packageName) {
            activeLockTarget = null
        }
        isLockActivityShowing = false
    }

    fun onLockActivityStarted(packageName: String) = synchronized(lock) {
        isLockActivityShowing = true
        activeLockTarget = packageName
    }

    fun onLockActivityStopped(packageName: String) = synchronized(lock) {
        isLockActivityShowing = false
        if (activeLockTarget == packageName) {
            activeLockTarget = null
        }
    }

    fun onScreenOff() = synchronized(lock) {
        val timeout = repository.state.value.relockTimeout
        if (timeout == RelockTimeout.IMMEDIATE || timeout == RelockTimeout.AFTER_SCREEN_OFF) {
            unlockedApps.clear()
            selfUnlockedWhileActive = false
            selfUnlockedUntil = 0L
        }
        isLockActivityShowing = false
        activeLockTarget = null
    }

    fun onTimeoutSettingChanged() = synchronized(lock) {
        unlockedApps.clear()
        if (selfUnlockedWhileActive) {
            // Re-anchor self-lock deadline to the newly chosen timeout so Long.MAX_VALUE never leaks
            markSelfUnlockedLocked()
        }
    }

    fun isSelfUnlocked(): Boolean = synchronized(lock) {
        val state = repository.state.value
        if (!state.setupCompleted || !state.lockSelf || !repository.hasCredential()) return true
        val now = SystemClock.elapsedRealtime()
        return when (state.relockTimeout) {
            RelockTimeout.IMMEDIATE,
            RelockTimeout.AFTER_SCREEN_OFF -> selfUnlockedWhileActive
            else -> now < selfUnlockedUntil
        }
    }

    fun markSelfUnlocked() = synchronized(lock) {
        markSelfUnlockedLocked()
    }

    private fun markSelfUnlockedLocked() {
        val timeout = repository.state.value.relockTimeout
        val now = SystemClock.elapsedRealtime()
        selfUnlockedWhileActive = true
        selfUnlockedUntil = when (timeout) {
            RelockTimeout.IMMEDIATE,
            RelockTimeout.AFTER_SCREEN_OFF -> Long.MAX_VALUE
            else -> now + timeout.durationMs
        }
    }

    fun onMainActivityLostFocus(isMultiWindow: Boolean, isChangingConfigurations: Boolean) = synchronized(lock) {
        if (isChangingConfigurations) return
        if (!isMultiWindow) return
        val now = SystemClock.elapsedRealtime()
        if (now < permissionReturnDeadlineElapsed) return
        if (repository.state.value.relockTimeout == RelockTimeout.IMMEDIATE) {
            selfUnlockedWhileActive = false
            selfUnlockedUntil = 0L
        }
    }

    fun onMainActivityStopped(isChangingConfigurations: Boolean) = synchronized(lock) {
        if (isChangingConfigurations) return
        val now = SystemClock.elapsedRealtime()
        if (now < permissionReturnDeadlineElapsed) return
        if (repository.state.value.relockTimeout == RelockTimeout.IMMEDIATE) {
            selfUnlockedWhileActive = false
            selfUnlockedUntil = 0L
        }
    }

    fun onMainActivityResumed() = synchronized(lock) {
        permissionReturnDeadlineElapsed = 0L
    }

    private fun startLockActivity(targetPackage: String) {
        val intent = Intent(appContext, LockActivity::class.java).apply {
            putExtra(LockActivity.EXTRA_TARGET_PACKAGE, targetPackage)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        }
        val noAnimBundle = ActivityOptions.makeCustomAnimation(appContext, 0, 0).toBundle()
        val started = runCatching {
            appContext.startActivity(intent, noAnimBundle)
        }.isSuccess

        if (!started) {
            synchronized(lock) {
                if (activeLockTarget == targetPackage) {
                    activeLockTarget = null
                    lastLockLaunchElapsed = 0L
                }
            }
        }
    }

    private fun isIgnoredTransientPackageLocked(
        packageName: String,
        lockedPackages: Set<String>
    ): Boolean {
        if (IGNORED_SYSTEM_PACKAGES.contains(packageName)) return true
        // Never ignore an app the user explicitly chose to lock (e.g. a keyboard app's settings activity)
        if (lockedPackages.contains(packageName)) return false
        return packageName == cachedDefaultImePackage || cachedImePackages.contains(packageName)
    }

    companion object {
        private const val PERMISSION_RETURN_WINDOW_MS = 120_000L

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "android"
        )

        private val SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller"
        )

        @Volatile
        private var instance: AppLockSessionManager? = null

        fun getInstance(context: Context): AppLockSessionManager {
            return instance ?: synchronized(this) {
                instance ?: AppLockSessionManager(context).also { instance = it }
            }
        }
    }
}
