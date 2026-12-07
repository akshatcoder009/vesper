package com.kio.vesper

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kio.vesper.data.LockMethod
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.lock.LockGateContent
import com.kio.vesper.ui.screens.AppsScreen
import com.kio.vesper.ui.screens.ChangeCredentialScreen
import com.kio.vesper.ui.screens.OnboardingScreen
import com.kio.vesper.ui.screens.SettingsScreen
import com.kio.vesper.ui.theme.PixelAppLockTheme
import com.kio.vesper.util.InstalledAppsLoader
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AppleNavEasing = CubicBezierEasing(0.16f, 1f, 0.22f, 1f)

class MainActivity : ComponentActivity() {

    private lateinit var repository: LockRepository
    private lateinit var sessionManager: AppLockSessionManager
    private var showSelfLock by mutableStateOf(false)
    private var isSelfVerifiedTransitioning by mutableStateOf(false)
    private var unlockRevealToken by mutableIntStateOf(0)
    private var selfLockIntroKey by mutableIntStateOf(0)
    private var wasStopped: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = LockRepository.getInstance(this)
        sessionManager = AppLockSessionManager.getInstance(this)
        wasStopped = savedInstanceState == null ||
            savedInstanceState.getInt(KEY_PROCESS_TOKEN, 0) != PROCESS_TOKEN
        refreshSelfLockState()
        updateSecureFlag(repository.state.value.setupCompleted && repository.state.value.lockSelf)

        setContent {
            PixelAppLockTheme {
                val state by repository.state.collectAsState()
                LaunchedEffect(state.setupCompleted, state.lockSelf) {
                    updateSecureFlag(state.setupCompleted && state.lockSelf)
                }

                // Pre-warm package list & visible icons while user completes intro/PIN so
                // unlock-into-AppsScreen never stalls on PackageManager IPC or bitmap decodes.
                LaunchedEffect(showSelfLock, state.setupCompleted) {
                    if (showSelfLock && state.setupCompleted) {
                        delay(360L)
                        InstalledAppsLoader.warmLaunchableApps(
                            this@MainActivity,
                            repository.state.value.lockedPackages
                        )
                    }
                }

                val navController = rememberNavController()
                var appsReturnToken by rememberSaveable { mutableIntStateOf(0) }
                var settingsReturnToken by rememberSaveable { mutableIntStateOf(0) }
                val startDestination = remember {
                    if (repository.state.value.setupCompleted && repository.hasCredential()) {
                        ROUTE_APPS
                    } else {
                        ROUTE_ONBOARDING
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Only keep protected screens in composition once authenticated
                    if (!showSelfLock || isSelfVerifiedTransitioning) {
                        DisposableEffect(navController) {
                            var lastRoute: String? = navController.currentDestination?.route
                            val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                                val nextRoute = destination.route
                                if (lastRoute == ROUTE_SETTINGS && nextRoute == ROUTE_APPS) {
                                    appsReturnToken++
                                } else if (
                                    lastRoute?.startsWith(ROUTE_CHANGE_CREDENTIAL) == true &&
                                    nextRoute == ROUTE_SETTINGS
                                ) {
                                    settingsReturnToken++
                                }
                                lastRoute = nextRoute
                            }
                            navController.addOnDestinationChangedListener(listener)
                            onDispose {
                                navController.removeOnDestinationChangedListener(listener)
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = startDestination,
                            enterTransition = {
                                fadeIn(tween(340, easing = AppleNavEasing)) +
                                    scaleIn(
                                        initialScale = 0.96f,
                                        animationSpec = tween(390, easing = AppleNavEasing)
                                    ) +
                                    slideInVertically(
                                        animationSpec = tween(360, easing = AppleNavEasing),
                                        initialOffsetY = { it / 32 }
                                    )
                            },
                            exitTransition = {
                                fadeOut(tween(250, easing = AppleNavEasing)) +
                                    scaleOut(
                                        targetScale = 1.028f,
                                        animationSpec = tween(310, easing = AppleNavEasing)
                                    )
                            },
                            popEnterTransition = {
                                fadeIn(tween(340, easing = AppleNavEasing)) +
                                    scaleIn(
                                        initialScale = 1.022f,
                                        animationSpec = tween(380, easing = AppleNavEasing)
                                    )
                            },
                            popExitTransition = {
                                fadeOut(tween(260, easing = AppleNavEasing)) +
                                    scaleOut(
                                        targetScale = 0.96f,
                                        animationSpec = tween(320, easing = AppleNavEasing)
                                    ) +
                                    slideOutVertically(
                                        animationSpec = tween(320, easing = AppleNavEasing),
                                        targetOffsetY = { it / 28 }
                                    )
                            }
                        ) {
                            composable(ROUTE_ONBOARDING) {
                                OnboardingScreen(
                                    onFinished = {
                                        lifecycleScope.launch {
                                            InstalledAppsLoader.warmLaunchableApps(
                                                this@MainActivity,
                                                repository.state.value.lockedPackages
                                            )
                                        }
                                        unlockRevealToken++
                                        navController.navigate(ROUTE_APPS) {
                                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(ROUTE_APPS) {
                                AppsScreen(
                                    unlockRevealToken = unlockRevealToken,
                                    returnRevealToken = appsReturnToken,
                                    onOpenSettings = {
                                        navController.navigate(ROUTE_SETTINGS)
                                    }
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    returnRevealToken = settingsReturnToken,
                                    onBack = { navController.popBackStack() },
                                    onChangeCredential = { targetMethod ->
                                        val arg = targetMethod?.name ?: "CURRENT"
                                        navController.navigate("$ROUTE_CHANGE_CREDENTIAL/$arg")
                                    }
                                )
                            }

                            composable(
                                route = "$ROUTE_CHANGE_CREDENTIAL/{method}",
                                arguments = listOf(
                                    navArgument("method") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val arg = backStackEntry.arguments?.getString("method")
                                val targetMethod = runCatching {
                                    if (arg == null || arg == "CURRENT") null else LockMethod.valueOf(arg)
                                }.getOrNull()

                                ChangeCredentialScreen(
                                    initialTargetMethod = targetMethod,
                                    onBack = { navController.popBackStack() },
                                    onSaved = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSelfLock,
                        enter = fadeIn(tween(140)),
                        exit = ExitTransition.None
                    ) {
                        key(selfLockIntroKey) {
                            LockGateContent(
                                targetPackageName = packageName,
                                targetAppLabel = "Vesper",
                                isSelfLock = true,
                                playIntroAnimation = true,
                                onVerified = {
                                    sessionManager.markSelfUnlocked()
                                    unlockRevealToken++
                                    isSelfVerifiedTransitioning = true
                                    if (InstalledAppsLoader.getCachedLaunchableApps(repository.state.value.lockedPackages) == null) {
                                        lifecycleScope.launch {
                                            InstalledAppsLoader.warmLaunchableApps(
                                                this@MainActivity,
                                                repository.state.value.lockedPackages
                                            )
                                        }
                                    }
                                },
                                onUnlocked = {
                                    if (sessionManager.isSelfUnlocked()) {
                                        isSelfVerifiedTransitioning = false
                                        showSelfLock = false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refreshSelfLockState()
        if (showSelfLock && wasStopped) {
            selfLockIntroKey++
            wasStopped = false
        } else if (!showSelfLock) {
            wasStopped = false
        }
    }

    override fun onResume() {
        super.onResume()
        sessionManager.onMainActivityResumed()
        refreshSelfLockState()
        if (repository.state.value.setupCompleted) {
            PermissionHelper.syncMonitorService(this)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            sessionManager.onMainActivityLostFocus(isInMultiWindowMode, isChangingConfigurations)
            refreshSelfLockState()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wasStopped = true
        }
        sessionManager.onMainActivityStopped(isChangingConfigurations)
        refreshSelfLockState()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PROCESS_TOKEN, PROCESS_TOKEN)
    }

    private fun updateSecureFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun refreshSelfLockState() {
        val locked = repository.state.value.setupCompleted &&
            repository.hasCredential() &&
            !sessionManager.isSelfUnlocked()
        showSelfLock = locked
        if (locked) {
            isSelfVerifiedTransitioning = false
        }
    }

    companion object {
        private const val ROUTE_ONBOARDING = "onboarding"
        private const val ROUTE_APPS = "apps"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_CHANGE_CREDENTIAL = "change_credential"
        private const val KEY_PROCESS_TOKEN = "vesper_process_token"
        private val PROCESS_TOKEN: Int = (System.nanoTime() xor 0x5A5A5A5A).toInt().let {
            if (it == 0) 1 else it
        }
    }
}
