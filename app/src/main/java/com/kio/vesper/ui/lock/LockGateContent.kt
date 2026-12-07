package com.kio.vesper.ui.lock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.LockMethod
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.AppIconImage
import com.kio.vesper.ui.components.ErrorBannerPill
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.LiquidGlassBackdrop
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.PatternLockView
import com.kio.vesper.ui.components.PinLockPad
import com.kio.vesper.ui.components.ProvideVitroBackdrop
import com.kio.vesper.ui.components.VesperIntroHero
import com.kio.vesper.ui.components.VitroGlassSpec
import com.kio.vesper.ui.components.rememberVitroBackdrop
import com.kio.vesper.ui.components.vitroBackdropSource
import com.kio.vesper.ui.theme.LocalPowerSaveMode
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.util.InstalledAppsLoader
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AppleFluidEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private val AppleIntroHandoffEasing = CubicBezierEasing(0.18f, 1f, 0.22f, 1f)
private val AppleLockHeavyOut = CubicBezierEasing(0.18f, 1f, 0.28f, 1f)
private val AppleBadgeSmoothOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val AppleSineInOut = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

@Composable
fun LockGateContent(
    targetPackageName: String?,
    targetAppLabel: String?,
    isSelfLock: Boolean = false,
    playIntroAnimation: Boolean = false,
    onVerified: () -> Unit = {},
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember { LockRepository.getInstance(context) }
    val state by repository.state.collectAsState()
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val shouldPlayIntro = playIntroAnimation && isSelfLock && !reducedMotion
    var handoffStarted by remember { mutableStateOf(!shouldPlayIntro) }
    var introCompleted by remember { mutableStateOf(!shouldPlayIntro) }
    var isInteractiveAfterIntro by remember { mutableStateOf(!shouldPlayIntro) }
    var introSkipSignal by remember { mutableIntStateOf(0) }
    val handoffProgress = remember { Animatable(if (shouldPlayIntro) 0f else 1f) }
    val entranceClockMs = remember { Animatable(if (reducedMotion) 1000f else 0f) }

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorTrigger by remember { mutableIntStateOf(0) }
    var resetPatternKey by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(repository.getRemainingLockoutSeconds()) }

    var appeared by remember { mutableStateOf(!isSelfLock) }
    var isVerifying by remember { mutableStateOf(false) }
    var isUnlocked by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val rem = repository.getRemainingLockoutSeconds()
                lockoutSeconds = rem
                if (rem == 0) {
                    repository.clearExpiredLockoutIfNeeded()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        appeared = true
        if (lockoutSeconds == 0) {
            repository.clearExpiredLockoutIfNeeded()
        }
        if (!shouldPlayIntro && !reducedMotion) {
            if (!isSelfLock && state.showAppInfo && !targetPackageName.isNullOrBlank()) {
                InstalledAppsLoader.loadAppIcon(context, targetPackageName)
            }
            withFrameNanos {}
            delay(130L)
            withFrameNanos {}
            entranceClockMs.snapTo(0f)
            entranceClockMs.animateTo(
                targetValue = 1000f,
                animationSpec = tween(durationMillis = 800, easing = LinearEasing)
            )
        }
    }

    LaunchedEffect(handoffStarted) {
        if (handoffStarted && (!introCompleted || entranceClockMs.value < 1000f)) {
            coroutineScope {
                launch {
                    delay(if (introSkipSignal > 0) 90L else 160L)
                    isInteractiveAfterIntro = true
                }
                if (handoffProgress.value < 1f) {
                    launch {
                        handoffProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (introSkipSignal > 0) 300 else 500,
                                easing = AppleIntroHandoffEasing
                            )
                        )
                        introCompleted = true
                    }
                } else {
                    introCompleted = true
                }
                if (!reducedMotion && entranceClockMs.value < 1000f) {
                    launch {
                        entranceClockMs.animateTo(
                            targetValue = 1000f,
                            animationSpec = tween(
                                durationMillis = if (introSkipSignal > 0) 440 else 680,
                                easing = LinearEasing
                            )
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            handoffStarted = true
            isInteractiveAfterIntro = true
            handoffProgress.snapTo(1f)
            entranceClockMs.snapTo(1000f)
            introCompleted = true
        }
    }

    LaunchedEffect(lockoutSeconds > 0) {
        while (lockoutSeconds > 0) {
            errorMessage = "Too many attempts · Try again in ${lockoutSeconds}s"
            delay(250L)
            val rem = repository.getRemainingLockoutSeconds()
            if (rem != lockoutSeconds) {
                lockoutSeconds = rem
            }
            if (rem == 0) {
                repository.clearExpiredLockoutIfNeeded()
                errorMessage = null
            }
        }
    }

    // Keep as State<Float> (no `by`) so animations stay strictly in graphicsLayer phase
    val containerAlphaState = animateFloatAsState(
        targetValue = when {
            isClosing -> 0f
            appeared -> 1f
            else -> 0f
        },
        animationSpec = tween(
            durationMillis = when {
                reducedMotion -> 60
                isClosing && isSelfLock -> 360
                isClosing -> 175
                else -> 110
            },
            easing = if (isClosing && isSelfLock) AppleSineInOut else AppleFluidEasing
        ),
        label = "lockAlpha"
    )

    val containerScaleState = animateFloatAsState(
        targetValue = when {
            reducedMotion -> 1f
            isClosing && isSelfLock -> 1f
            isClosing -> 1.045f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 190, easing = AppleFluidEasing),
        label = "lockScale"
    )

    val selfKeypadExitState = animateFloatAsState(
        targetValue = if (isUnlocked && isSelfLock && !reducedMotion) 1f else 0f,
        animationSpec = tween(durationMillis = 230, easing = AppleIntroHandoffEasing),
        label = "selfKeypadExit"
    )

    val selfUnlockDissolveState = animateFloatAsState(
        targetValue = if (isClosing && isSelfLock && !reducedMotion) 1f else 0f,
        animationSpec = tween(durationMillis = 310, easing = AppleIntroHandoffEasing),
        label = "selfUnlockDissolve"
    )

    fun handleVerify(secret: String) {
        if (isVerifying || isUnlocked || isClosing || lockoutSeconds > 0) return
        isVerifying = true
        scope.launch {
            val result = repository.verifyCredentialAsync(secret)
            isVerifying = false
            when (result) {
                is LockRepository.VerifyResult.Success -> {
                    errorMessage = null
                    isUnlocked = true
                    onVerified()
                    if (state.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (!reducedMotion) {
                        if (isSelfLock) {
                            delay(130L)
                            isClosing = true
                            delay(370L)
                        } else {
                            delay(80L)
                            isClosing = true
                            delay(175L)
                        }
                    }
                    onUnlocked()
                }
                is LockRepository.VerifyResult.Failed -> {
                    if (state.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    enteredPin = ""
                    errorTrigger++
                    val kind = if (state.lockMethod == LockMethod.PIN) "PIN" else "pattern"
                    errorMessage = "Incorrect $kind · ${result.attemptsRemaining} attempts left"
                }
                is LockRepository.VerifyResult.LockedOut -> {
                    if (state.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    enteredPin = ""
                    errorTrigger++
                    lockoutSeconds = result.secondsRemaining
                }
            }
        }
    }

    val badgeRisePx = with(density) { 18.dp.toPx() }
    val titleRisePx = with(density) { 15.dp.toPx() }
    val subtitleRisePx = with(density) { 12.dp.toPx() }
    val selfExitLiftPx = with(density) { 28.dp.toPx() }
    val selfKeypadDropPx = with(density) { 18.dp.toPx() }

    val showLockUi = !shouldPlayIntro || handoffStarted
    val runEntrance = !reducedMotion && showLockUi
    val lowPowerMode = LocalPowerSaveMode.current
    val needsLiveBackdrop = state.lockMethod == LockMethod.PATTERN && !lowPowerMode
    val vitroBackdrop = if (state.lockMethod == LockMethod.PATTERN) rememberVitroBackdrop() else null
    val neutralBadgeSpec = remember {
        VitroGlassSpec.Clear.copy(
            blurRadius = 1.8.dp,
            refractionHeight = 12.dp,
            refractionAmount = 22.dp,
            dispersion = 0f,
            saturation = 0f,
            brightness = 0.15f,
            darkFraction = 0.78f,
            tint = Color.Unspecified,
            highlightIntensity = 1.18f,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer {
                alpha = containerAlphaState.value
                val cs = containerScaleState.value
                scaleX = cs
                scaleY = cs
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .then(
                    if (vitroBackdrop != null && needsLiveBackdrop) {
                        Modifier.vitroBackdropSource(vitroBackdrop, enabled = true)
                    } else {
                        Modifier
                    }
                )
        ) {
            // Keep Vesper booting intro over the warm Obsidian-Champagne backdrop,
            // dissolving seamlessly to pure black for the Material password screen.
            if (shouldPlayIntro && !introCompleted) {
                LiquidGlassBackdrop(
                    animated = !handoffStarted,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = (1f - handoffProgress.value).coerceIn(0f, 1f)
                        }
                ) {}
            }
        }

        ProvideVitroBackdrop(if (needsLiveBackdrop) vitroBackdrop else null) {
            Box(modifier = Modifier.fillMaxSize()) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .graphicsLayer {
                        val dissolve = selfUnlockDissolveState.value
                        if (isSelfLock && dissolve > 0f) {
                            alpha = (1f - dissolve).coerceIn(0f, 1f)
                            val ds = 1f - 0.10f * dissolve
                            scaleX = ds
                            scaleY = ds
                            translationY = -selfExitLiftPx * dissolve
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val badgeModifier = Modifier.graphicsLayer {
                    if (!showLockUi) {
                        alpha = 0f
                    } else {
                        compositingStrategy = CompositingStrategy.Offscreen
                        val clockMs = entranceClockMs.value
                        val badgeP = if (runEntrance && clockMs < 999f) {
                            AppleBadgeSmoothOut.transform(((clockMs - 30f) / 450f).coerceIn(0f, 1f))
                        } else {
                            1f
                        }
                        // Pre-warm GPU texture/shader at 0.004f (rounds to 0 on black) before motion begins
                        alpha = if (runEntrance && clockMs <= 30f && !shouldPlayIntro) 0.004f else badgeP
                        translationY = badgeRisePx * (1f - badgeP)
                        val bs = 0.88f + 0.12f * badgeP
                        scaleX = bs
                        scaleY = bs
                    }
                }

                val titleModifier = Modifier.graphicsLayer {
                    if (!showLockUi) {
                        alpha = 0f
                    } else {
                        val clockMs = entranceClockMs.value
                        val titleP = if (runEntrance && clockMs < 999f) {
                            AppleLockHeavyOut.transform(((clockMs - 75f) / 370f).coerceIn(0f, 1f))
                        } else {
                            1f
                        }
                        alpha = titleP
                        translationY = titleRisePx * (1f - titleP)
                        val ts = 0.93f + 0.07f * titleP
                        scaleX = ts
                        scaleY = ts
                    }
                }

                val subtitleModifier = Modifier.graphicsLayer {
                    if (!showLockUi) {
                        alpha = 0f
                    } else {
                        val clockMs = entranceClockMs.value
                        val subP = if (runEntrance && clockMs < 999f) {
                            AppleLockHeavyOut.transform(((clockMs - 145f) / 360f).coerceIn(0f, 1f))
                        } else {
                            1f
                        }
                        alpha = subP
                        translationY = subtitleRisePx * (1f - subP)
                    }
                }

                if (!isSelfLock && state.showAppInfo && !targetPackageName.isNullOrBlank()) {
                    if (needsLiveBackdrop) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .size(72.dp)
                                .then(badgeModifier),
                            cornerRadius = 24.dp,
                            tone = GlassTone.PROMINENT,
                            useLiveBackdrop = true,
                            specOverride = neutralBadgeSpec,
                            isPressed = false
                        ) {
                            AppIconImage(
                                packageName = targetPackageName,
                                contentDescription = targetAppLabel,
                                size = 50.dp
                            )
                        }
                    } else {
                        // Hardware-accelerated RoundedCornerShape container avoids Path outline clipping during scale entrance.
                        val badgeShape = remember { RoundedCornerShape(24.dp) }
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .then(badgeModifier)
                                .clip(badgeShape)
                                .drawWithCache {
                                    val r = 24.dp.toPx()
                                    val cr = CornerRadius(r, r)
                                    val strokePx = 0.9.dp.toPx()
                                    val strokeStyle = Stroke(width = strokePx)
                                    val fillBrush = Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = 0.145f),
                                        0.45f to Color.White.copy(alpha = 0.118f),
                                        1f to Color.White.copy(alpha = 0.082f)
                                    )
                                    val rimBrush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.24f),
                                            Color.White.copy(alpha = 0.09f),
                                            Color.White.copy(alpha = 0.04f),
                                            Color.White.copy(alpha = 0.18f)
                                        ),
                                        start = Offset.Zero,
                                        end = Offset(size.width, size.height)
                                    )
                                    val inset = strokePx * 0.5f
                                    val rimSize = Size(
                                        (size.width - strokePx).coerceAtLeast(0f),
                                        (size.height - strokePx).coerceAtLeast(0f)
                                    )
                                    onDrawBehind {
                                        drawRoundRect(brush = fillBrush, cornerRadius = cr)
                                        drawRoundRect(
                                            brush = rimBrush,
                                            topLeft = Offset(inset, inset),
                                            size = rimSize,
                                            cornerRadius = cr,
                                            style = strokeStyle
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AppIconImage(
                                packageName = targetPackageName,
                                contentDescription = targetAppLabel,
                                size = 50.dp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = targetAppLabel ?: "Locked app",
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = (-0.2).sp),
                        color = Color(0xFFF5F6FA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = titleModifier
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                } else {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .size(64.dp)
                            .then(badgeModifier),
                        cornerRadius = 22.dp,
                        tone = GlassTone.PROMINENT,
                        useLiveBackdrop = state.lockMethod == LockMethod.PATTERN,
                        specOverride = neutralBadgeSpec,
                        isPressed = false
                    ) {
                        AnimatedContent(
                            targetState = isUnlocked,
                            transitionSpec = {
                                fadeIn(tween(180, easing = AppleSineInOut)) togetherWith
                                    fadeOut(tween(140, easing = AppleSineInOut))
                            },
                            label = "lockIconAnim"
                        ) { unlockedNow ->
                            Icon(
                                imageVector = if (unlockedNow) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = if (unlockedNow) "Unlocked" else "Locked",
                                tint = Color(0xFFF5F6FA),
                                modifier = Modifier
                                    .size(28.dp)
                                    .graphicsLayer {
                                        val clockMs = entranceClockMs.value
                                        if (runEntrance && clockMs < 999f) {
                                            val iconP = AppleLockHeavyOut.transform(
                                                ((clockMs - 50f) / 380f).coerceIn(0f, 1f)
                                            )
                                            rotationZ = -10f * (1f - iconP)
                                            val isScale = 0.84f + 0.16f * iconP
                                            scaleX = isScale
                                            scaleY = isScale
                                        } else {
                                            rotationZ = 0f
                                            scaleX = 1f
                                            scaleY = 1f
                                        }
                                    }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (isSelfLock) "Vesper" else "App locked",
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = (-0.2).sp),
                        color = Color(0xFFF5F6FA),
                        textAlign = TextAlign.Center,
                        modifier = titleModifier
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val subtitle = when {
                    isUnlocked -> "Unlocked"
                    state.lockMethod == LockMethod.PIN -> "Enter PIN to continue"
                    else -> "Draw pattern to continue"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF8E929B),
                    textAlign = TextAlign.Center,
                    modifier = subtitleModifier
                )

                Spacer(modifier = Modifier.height(14.dp))
                ErrorBannerPill(message = errorMessage)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 14.dp)
                    .graphicsLayer {
                        val exit = selfKeypadExitState.value
                        if (!showLockUi) {
                            alpha = 0f
                        } else if (isSelfLock && exit > 0f) {
                            alpha = (1f - exit).coerceIn(0f, 1f)
                            translationY = selfKeypadDropPx * exit
                            val ks = 1f - 0.04f * exit
                            scaleX = ks
                            scaleY = ks
                        } else {
                            alpha = 1f
                            translationY = 0f
                            scaleX = 1f
                            scaleY = 1f
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val visualEnabled = !isUnlocked && !isClosing && lockoutSeconds == 0 && isInteractiveAfterIntro

                when (state.lockMethod) {
                    LockMethod.PIN -> {
                        PinLockPad(
                            pin = enteredPin,
                            dotCount = state.pinLength,
                            isError = errorMessage != null && !isUnlocked,
                            errorTrigger = errorTrigger,
                            enabled = visualEnabled,
                            hapticEnabled = state.hapticFeedback,
                            showSubmitButton = true,
                            submitEnabled = enteredPin.length >= 4,
                            animateEntrance = runEntrance,
                            entranceClockMsProvider = { if (showLockUi) entranceClockMs.value else 0f },
                            onDigitClick = { digit ->
                                if (!isVerifying && enteredPin.length < state.pinLength) {
                                    errorMessage = null
                                    val updated = enteredPin + digit
                                    enteredPin = updated
                                    if (updated.length == state.pinLength) {
                                        handleVerify(updated)
                                    }
                                }
                            },
                            onBackspace = {
                                if (!isVerifying && enteredPin.isNotEmpty()) {
                                    enteredPin = enteredPin.dropLast(1)
                                }
                            },
                            onSubmit = {
                                if (!isVerifying && enteredPin.length >= 4) {
                                    handleVerify(enteredPin)
                                }
                            }
                        )
                    }

                    LockMethod.PATTERN -> {
                        PatternLockView(
                            enabled = visualEnabled && !isVerifying,
                            isError = errorMessage != null && !isUnlocked,
                            errorTrigger = errorTrigger,
                            resetKey = resetPatternKey,
                            hapticEnabled = state.hapticFeedback,
                            animateEntrance = runEntrance,
                            entranceClockMsProvider = { if (showLockUi) entranceClockMs.value else 0f },
                            onPatternStart = { errorMessage = null },
                            onPatternComplete = { pattern ->
                                val nodeCount = pattern.split('-').size
                                if (nodeCount < 4) {
                                    errorTrigger++
                                    errorMessage = "Connect at least 4 dots"
                                } else {
                                    errorMessage = null
                                    handleVerify(pattern)
                                }
                            }
                        )
                    }
                }
            }
        }

        if (shouldPlayIntro && !introCompleted) {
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
    }
}
