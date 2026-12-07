package com.kio.vesper.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicBoolean

class AppLockAccessibilityService : AccessibilityService() {

    private lateinit var sessionManager: AppLockSessionManager
    private lateinit var repository: LockRepository
    private lateinit var keyguardManager: KeyguardManager

    override fun onServiceConnected() {
        super.onServiceConnected()
        sessionManager = AppLockSessionManager.getInstance(this)
        repository = LockRepository.getInstance(this)
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        isConnected.set(true)
        isConnectedFlow.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!::sessionManager.isInitialized) return
        val repoState = repository.state.value
        val lockedPackages = repoState.lockedPackages
        if (!repoState.setupCompleted || lockedPackages.isEmpty()) return
        if (keyguardManager.isKeyguardLocked) return

        // Ignore transient popups / toasts when isFullScreen is explicitly false and package isn't locked
        val pkg = event.packageName?.toString() ?: return
        val isLockedTarget = lockedPackages.contains(pkg)
        if (!event.isFullScreen && !isLockedTarget) {
            return
        }

        sessionManager.onForegroundPackageObserved(pkg)

        // Only query win.root Binder IPC when >= 2 TYPE_APPLICATION windows are present (split-screen/freeform).
        if (isLockedTarget && !sessionManager.isPackageUnlocked(pkg)) return
        val currentWindows = runCatching { windows }.getOrNull() ?: return
        var appWindowCount = 0
        for (i in 0 until currentWindows.size) {
            if (currentWindows[i].type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                appWindowCount++
                if (appWindowCount > 1) break
            }
        }
        if (appWindowCount > 1) {
            val visibleApps = HashSet<String>(appWindowCount)
            for (i in 0 until currentWindows.size) {
                val win = currentWindows[i]
                if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val winPkg = win.root?.packageName?.toString()
                    if (!winPkg.isNullOrBlank()) {
                        visibleApps.add(winPkg)
                    }
                }
            }
            if (visibleApps.isNotEmpty()) {
                sessionManager.onVisiblePackagesObserved(visibleApps)
            }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected.set(false)
        isConnectedFlow.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isConnected.set(false)
        isConnectedFlow.value = false
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    companion object {
        val isConnected = AtomicBoolean(false)
        val isConnectedFlow = MutableStateFlow(false)
    }
}
