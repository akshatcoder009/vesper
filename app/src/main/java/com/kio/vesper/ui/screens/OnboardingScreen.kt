package com.kio.vesper.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.LockMethod
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.ErrorBannerPill
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.LiquidGlassBackdrop
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.PatternLockView
import com.kio.vesper.ui.components.PinLockPad
import com.kio.vesper.ui.components.VesperIntroHero
import com.kio.vesper.ui.components.VesperSetupWelcome
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.util.InstalledAppsLoader
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.launch

private val OnboardingEasing = CubicBezierEasing(0.16f, 1f, 0.22f, 1f)
private val OnboardingHandoffEasing = CubicBezierEasing(0.18f, 1f, 0.22f, 1f)

private enum class OnboardingStage {
    INTRO_WELCOME,
    CREATE_CREDENTIAL,
    CONFIRM_CREDENTIAL,
    PERMISSIONS
}

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { LockRepository.getInstance(context) }
    val sessionManager = remember { AppLockSessionManager.getInstance(context) }
    val reducedMotion = LocalReducedMotion.current

    var stage by rememberSaveable { mutableStateOf(OnboardingStage.INTRO_WELCOME) }
    var hasAnimatedCreatePad by rememberSaveable { mutableStateOf(false) }
    var selectedMethod by rememberSaveable { mutableStateOf(LockMethod.PIN) }
    var firstSecret by rememberSaveable { mutableStateOf("") }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorTrigger by remember { mutableIntStateOf(0) }
    var patternResetKey by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val setupPadClock = remember { Animatable(if (reducedMotion || hasAnimatedCreatePad) 1000f else 0f) }
    val shouldAnimateCreatePad = stage == OnboardingStage.CREATE_CREDENTIAL && !hasAnimatedCreatePad && !reducedMotion
    LaunchedEffect(stage, reducedMotion) {
        if (stage == OnboardingStage.CREATE_CREDENTIAL) {
            if (!reducedMotion && !hasAnimatedCreatePad) {
                hasAnimatedCreatePad = true
                setupPadClock.snapTo(0f)
                setupPadClock.animateTo(
                    targetValue = 1000f,
                    animationSpec = tween(durationMillis = 490, easing = LinearEasing)
                )
            } else {
                setupPadClock.snapTo(1000f)
            }
        } else if (stage == OnboardingStage.PERMISSIONS) {
            InstalledAppsLoader.warmLaunchableApps(context, emptySet())
        }
    }

    var permissionsState by remember { mutableStateOf(PermissionHelper.getPermissionsState(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsState = PermissionHelper.getPermissionsState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionsState = PermissionHelper.getPermissionsState(context)
    }

    BackHandler(enabled = stage == OnboardingStage.CONFIRM_CREDENTIAL) {
        firstSecret = ""
        pinInput = ""
        errorMessage = null
        patternResetKey++
        stage = OnboardingStage.CREATE_CREDENTIAL
    }

    fun handleFirstSecretReady(secret: String) {
        firstSecret = secret
        pinInput = ""
        errorMessage = null
        patternResetKey++
        stage = OnboardingStage.CONFIRM_CREDENTIAL
    }

    fun handleConfirmSecret(secret: String) {
        if (isSaving) return
        if (secret == firstSecret) {
            isSaving = true
            scope.launch {
                repository.saveCredentialAsync(selectedMethod, secret)
                sessionManager.markSelfUnlocked()
                pinInput = ""
                errorMessage = null
                isSaving = false
                stage = OnboardingStage.PERMISSIONS
            }
        } else {
            pinInput = ""
            errorTrigger++
            errorMessage = if (selectedMethod == LockMethod.PIN) {
                "PINs didn't match. Try again."
            } else {
                "Patterns didn't match. Try again."
            }
        }
    }

    fun launchPermission(intent: android.content.Intent) {
        sessionManager.markLaunchingPermissionSettings()
        if (!PermissionHelper.safeStartActivity(context, intent)) {
            sessionManager.clearPermissionSettingsPending()
        }
    }

    LiquidGlassBackdrop(animated = stage != OnboardingStage.PERMISSIONS) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                (fadeIn(tween(280, easing = OnboardingEasing)) + scaleIn(
                    initialScale = 0.955f,
                    animationSpec = tween(320, easing = OnboardingEasing)
                )) togetherWith (fadeOut(tween(190, easing = OnboardingEasing)) + scaleOut(
                    targetScale = 1.03f,
                    animationSpec = tween(240, easing = OnboardingEasing)
                ))
            },
            label = "onboardingStage",
            modifier = Modifier.fillMaxSize()
        ) { currentStage ->
            when (currentStage) {
                OnboardingStage.INTRO_WELCOME -> {
                    var handoffStarted by remember { mutableStateOf(reducedMotion) }
                    var introCompleted by remember { mutableStateOf(reducedMotion) }
                    var introSkipSignal by remember { mutableIntStateOf(0) }
                    val handoffProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

                    LaunchedEffect(handoffStarted) {
                        if (handoffStarted && handoffProgress.value < 1f) {
                            handoffProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = if (introSkipSignal > 0) 300 else 500,
                                    easing = OnboardingHandoffEasing
                                )
                            )
                            introCompleted = true
                        }
                    }

                    LaunchedEffect(reducedMotion) {
                        if (reducedMotion) {
                            handoffStarted = true
                            handoffProgress.snapTo(1f)
                            introCompleted = true
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (handoffStarted) {
                            VesperSetupWelcome(
                                onGetStarted = {
                                    stage = OnboardingStage.CREATE_CREDENTIAL
                                }
                            )
                        }

                        if (!introCompleted) {
                            val tapModifier = if (!handoffStarted) {
                                Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        introSkipSignal++
                                    }
                                }
                            } else {
                                Modifier
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(tapModifier),
                                contentAlignment = Alignment.Center
                            ) {
                                VesperIntroHero(
                                    handoffProgressProvider = { handoffProgress.value },
                                    skipSignal = introSkipSignal,
                                    onIntroFinished = {
                                        if (!handoffStarted) {
                                            handoffStarted = true
                                        }
                                    },
                                    modifier = Modifier.padding(bottom = 36.dp)
                                )
                            }
                        }
                    }
                }

                OnboardingStage.CREATE_CREDENTIAL,
                OnboardingStage.CONFIRM_CREDENTIAL -> {
                    val isConfirm = currentStage == OnboardingStage.CONFIRM_CREDENTIAL
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            LiquidGlassSurface(
                                modifier = Modifier.size(60.dp),
                                cornerRadius = 20.dp,
                                tone = GlassTone.PROMINENT
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (isConfirm) {
                                    if (selectedMethod == LockMethod.PIN) "Confirm your PIN" else "Draw pattern again"
                                } else {
                                    "Set up Vesper"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when {
                                    isConfirm && selectedMethod == LockMethod.PIN -> "Re-enter the ${firstSecret.length}-digit PIN to confirm"
                                    isConfirm -> "Draw the same pattern to confirm"
                                    selectedMethod == LockMethod.PIN -> "Choose a 4 to 8 digit PIN to protect your apps"
                                    else -> "Connect at least 4 dots on the grid"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            if (!isConfirm) {
                                Spacer(modifier = Modifier.height(20.dp))
                                LiquidMethodSwitcher(
                                    selectedMethod = selectedMethod,
                                    onSelect = { method ->
                                        selectedMethod = method
                                        pinInput = ""
                                        errorMessage = null
                                        patternResetKey++
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            ErrorBannerPill(message = errorMessage)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                        ) {
                            when (selectedMethod) {
                                LockMethod.PIN -> {
                                    PinLockPad(
                                        pin = pinInput,
                                        dotCount = if (isConfirm) firstSecret.length else pinInput.length.coerceAtLeast(4),
                                        isError = errorMessage != null,
                                        errorTrigger = errorTrigger,
                                        enabled = true,
                                        showSubmitButton = !isConfirm,
                                        submitEnabled = pinInput.length >= 4,
                                        animateEntrance = !isConfirm && !reducedMotion,
                                        entranceClockMsProvider = {
                                            if (!isConfirm) setupPadClock.value else 1000f
                                        },
                                        onDigitClick = { digit ->
                                            if (!isSaving && pinInput.length < 8) {
                                                errorMessage = null
                                                val updated = pinInput + digit
                                                pinInput = updated
                                                if (isConfirm && updated.length == firstSecret.length) {
                                                    handleConfirmSecret(updated)
                                                }
                                            }
                                        },
                                        onBackspace = {
                                            if (!isSaving && pinInput.isNotEmpty()) {
                                                pinInput = pinInput.dropLast(1)
                                            }
                                        },
                                        onSubmit = {
                                            if (!isSaving && pinInput.length >= 4) {
                                                if (isConfirm) {
                                                    handleConfirmSecret(pinInput)
                                                } else {
                                                    handleFirstSecretReady(pinInput)
                                                }
                                            }
                                        }
                                    )
                                }

                                LockMethod.PATTERN -> {
                                    PatternLockView(
                                        enabled = !isSaving,
                                        isError = errorMessage != null,
                                        errorTrigger = errorTrigger,
                                        resetKey = patternResetKey,
                                        animateEntrance = !isConfirm && !reducedMotion,
                                        entranceClockMsProvider = {
                                            if (!isConfirm) setupPadClock.value else 1000f
                                        },
                                        onPatternStart = { errorMessage = null },
                                        onPatternComplete = { pattern ->
                                            val count = pattern.split('-').size
                                            if (count < 4) {
                                                errorTrigger++
                                                errorMessage = "Connect at least 4 dots"
                                            } else if (isConfirm) {
                                                handleConfirmSecret(pattern)
                                            } else {
                                                handleFirstSecretReady(pattern)
                                            }
                                        }
                                    )
                                }
                            }

                            if (isConfirm) {
                                Spacer(modifier = Modifier.height(12.dp))
                                TextButton(
                                    onClick = {
                                        firstSecret = ""
                                        pinInput = ""
                                        errorMessage = null
                                        patternResetKey++
                                        stage = OnboardingStage.CREATE_CREDENTIAL
                                    }
                                ) {
                                    Text("Start over")
                                }
                            }
                        }
                    }
                }

                OnboardingStage.PERMISSIONS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 520.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Enable protection",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Grant the system permissions below so Vesper can detect and lock protected apps reliably.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            LiquidGlassSurface(
                                cornerRadius = 26.dp,
                                tone = GlassTone.STANDARD,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    PermissionChecklistRow(
                                        icon = Icons.Rounded.QueryStats,
                                        title = "Usage access",
                                        subtitle = "Required · Detects when a locked app opens",
                                        granted = permissionsState.hasUsageAccess,
                                        onClick = { launchPermission(PermissionHelper.usageAccessIntent(context)) }
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    PermissionChecklistRow(
                                        icon = Icons.Rounded.Layers,
                                        title = "Display over other apps",
                                        subtitle = "Required · Shows the lock screen immediately",
                                        granted = permissionsState.hasOverlayPermission,
                                        onClick = { launchPermission(PermissionHelper.overlayPermissionIntent(context)) }
                                    )
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                        PermissionChecklistRow(
                                            icon = Icons.Rounded.Notifications,
                                            title = "Notifications",
                                            subtitle = "Recommended · Keeps background guard active",
                                            granted = permissionsState.hasNotificationPermission,
                                            onClick = {
                                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        )
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    PermissionChecklistRow(
                                        icon = Icons.Rounded.AccessibilityNew,
                                        title = "Instant Accessibility guard",
                                        subtitle = "Optional · Faster 0ms app launch detection",
                                        granted = permissionsState.hasAccessibilityEnabled,
                                        onClick = { launchPermission(PermissionHelper.accessibilitySettingsIntent()) }
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    PermissionChecklistRow(
                                        icon = Icons.Rounded.BatteryChargingFull,
                                        title = "Unrestricted battery",
                                        subtitle = "Optional · Prevents OS from stopping guard",
                                        granted = permissionsState.isBatteryOptimizationIgnored,
                                        onClick = { launchPermission(PermissionHelper.batteryOptimizationIntent(context)) }
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LiquidGlassPillButton(
                                onClick = {
                                    PermissionHelper.syncMonitorService(context)
                                    onFinished()
                                },
                                enabled = permissionsState.isCoreReady,
                                cornerRadius = 26.dp,
                                tone = if (permissionsState.isCoreReady) GlassTone.ACCENT else GlassTone.STANDARD,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Text(
                                    text = "Continue to Vesper",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            if (!permissionsState.isCoreReady) {
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = onFinished) {
                                    Text("Set up permissions later")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidMethodSwitcher(
    selectedMethod: LockMethod,
    onSelect: (LockMethod) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val selectedIndex = LockMethod.entries.indexOf(selectedMethod).coerceAtLeast(0)

    LiquidGlassSurface(
        cornerRadius = 26.dp,
        tone = GlassTone.STANDARD,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp)
                .height(44.dp)
        ) {
            val itemWidth = maxWidth / LockMethod.entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = if (reducedMotion) {
                    tween(80)
                } else {
                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                },
                label = "methodSlider"
            )

            LiquidGlassSurface(
                cornerRadius = 22.dp,
                tone = GlassTone.ACCENT,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                LockMethod.entries.forEach { method ->
                    val isSelected = selectedMethod == method
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onSelect(method) }
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (method == LockMethod.PIN) Icons.Rounded.Pin else Icons.Rounded.GridOn,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = method.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !granted, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = if (granted) "$title, granted" else "$title, $subtitle, tap to grant"
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = if (granted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        } else {
            LiquidGlassSurface(
                cornerRadius = 18.dp,
                tone = GlassTone.PROMINENT
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Grant", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
