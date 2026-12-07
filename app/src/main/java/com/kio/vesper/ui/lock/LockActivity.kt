package com.kio.vesper.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.theme.PixelAppLockTheme
import com.kio.vesper.util.InstalledAppsLoader
import kotlinx.coroutines.launch

class LockActivity : ComponentActivity() {

    private lateinit var sessionManager: AppLockSessionManager
    private lateinit var repository: LockRepository
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager

    private var targetPackageState by mutableStateOf("")
    private var targetAppLabelState by mutableStateOf("")
    private var launchGeneration by mutableIntStateOf(0)
    private var wasUnlocked: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        sessionManager = AppLockSessionManager.getInstance(this)
        repository = LockRepository.getInstance(this)
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        applyBrightnessSetting()

        val initialPkg = intent.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        if (initialPkg.isBlank()) {
            finishWithoutAnimation()
            return
        }
        targetPackageState = initialPkg
        resolveTargetLabelAsync(initialPkg)
        sessionManager.onLockActivityStarted(initialPkg)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    navigateToHomeScreen()
                }
            }
        )

        setContent {
            PixelAppLockTheme {
                key(targetPackageState, launchGeneration) {
                    val activePkg = targetPackageState
                    LockGateContent(
                        targetPackageName = activePkg,
                        targetAppLabel = targetAppLabelState,
                        isSelfLock = false,
                        onVerified = {
                            wasUnlocked = true
                            sessionManager.markPackageUnlocked(activePkg)
                        },
                        onUnlocked = {
                            finishWithoutAnimation()
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (targetPackageState.isNotBlank() && !wasUnlocked) {
            sessionManager.onLockActivityStarted(targetPackageState)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyBrightnessSetting()
        val newPkg = intent.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        if (newPkg.isNotBlank()) {
            targetPackageState = newPkg
            resolveTargetLabelAsync(newPkg)
            wasUnlocked = false
            launchGeneration++
            sessionManager.onLockActivityStarted(newPkg)
        }
    }

    private fun resolveTargetLabelAsync(pkg: String) {
        val cached = InstalledAppsLoader.getCachedLabel(pkg)
        val iconCached = InstalledAppsLoader.getCachedIcon(pkg) != null
        if (cached != null) {
            targetAppLabelState = cached
        } else {
            targetAppLabelState = " "
        }
        if (cached == null || !iconCached) {
            lifecycleScope.launch {
                if (cached == null) {
                    val loaded = InstalledAppsLoader.loadAppLabel(this@LockActivity, pkg)
                    if (targetPackageState == pkg) {
                        targetAppLabelState = loaded
                    }
                }
                if (!iconCached && repository.state.value.showAppInfo) {
                    InstalledAppsLoader.loadAppIcon(this@LockActivity, pkg)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val isScreenOffOrKeyguard = !powerManager.isInteractive || keyguardManager.isKeyguardLocked
        if (!wasUnlocked && !isFinishing && !isChangingConfigurations && !isScreenOffOrKeyguard) {
            sessionManager.onLockActivityStopped(targetPackageState)
            finishWithoutAnimation()
        }
    }

    override fun onDestroy() {
        if (!wasUnlocked && !isChangingConfigurations && targetPackageState.isNotBlank()) {
            sessionManager.onLockActivityStopped(targetPackageState)
        }
        super.onDestroy()
    }

    private fun applyBrightnessSetting() {
        val brightness = if (repository.state.value.maxBrightness) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = window.attributes.apply {
            screenBrightness = brightness
        }
    }

    private fun navigateToHomeScreen() {
        sessionManager.onLockActivityStopped(targetPackageState)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val launchedHome = runCatching { startActivity(homeIntent) }.isSuccess
        if (!launchedHome) {
            runCatching { moveTaskToBack(true) }
        }
        finishWithoutAnimation()
    }

    private fun finishWithoutAnimation() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
    }
}
