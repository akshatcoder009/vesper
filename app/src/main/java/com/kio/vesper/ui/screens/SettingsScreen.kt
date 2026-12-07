package com.kio.vesper.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.GlassStyle
import com.kio.vesper.data.LockMethod
import com.kio.vesper.data.RelockTimeout
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.IosGroupedDivider
import com.kio.vesper.ui.components.IosGroupedGlassCard
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.LiquidGlassSwitch
import com.kio.vesper.ui.components.ProvideVitroBackdrop
import com.kio.vesper.ui.components.VitroGlassSpec
import com.kio.vesper.ui.components.rememberVitroBackdrop
import com.kio.vesper.ui.components.vitroBackdropSource
import com.kio.vesper.ui.components.vitroScrollEdgeFade
import com.kio.vesper.ui.theme.ContinuousRoundedShape
import com.kio.vesper.ui.theme.LocalPowerSaveMode
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.ui.theme.LocalVesperIosPalette
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.launch

private val SettingsAppleExpoOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)

private fun Modifier.settingsCascade(
    clockProvider: () -> Float,
    startMs: Float,
    durMs: Float,
    risePx: Float,
    animate: Boolean
): Modifier {
    if (!animate) return this
    return this.graphicsLayer {
        val c = clockProvider()
        if (c >= 999f) {
            alpha = 1f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        } else {
            val raw = ((c - startMs) / durMs).coerceIn(0f, 1f)
            val eased = SettingsAppleExpoOut.transform(raw)
            alpha = (raw / 0.65f).coerceIn(0f, 1f)
            translationY = risePx * (1f - eased)
            val s = 0.96f + 0.04f * eased
            scaleX = s
            scaleY = s
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    returnRevealToken: Int = 0,
    onBack: () -> Unit,
    onChangeCredential: (LockMethod?) -> Unit
) {
    val context = LocalContext.current
    val repository = remember { LockRepository.getInstance(context) }
    val sessionManager = remember { AppLockSessionManager.getInstance(context) }
    val state by repository.state.collectAsState()
    val reducedMotion = LocalReducedMotion.current
    val iosPalette = LocalVesperIosPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var hasAnimatedEntrance by rememberSaveable { mutableStateOf(false) }
    var lastPlayedReturnToken by rememberSaveable { mutableIntStateOf(0) }
    val shouldAnimateEntrance = (!hasAnimatedEntrance || returnRevealToken != lastPlayedReturnToken) && !reducedMotion
    val entranceClock = remember { Animatable(if (shouldAnimateEntrance) 0f else 1000f) }
    var isEntranceRunning by remember { mutableStateOf(shouldAnimateEntrance) }

    LaunchedEffect(returnRevealToken, reducedMotion) {
        if (reducedMotion) {
            hasAnimatedEntrance = true
            lastPlayedReturnToken = returnRevealToken
            isEntranceRunning = false
            entranceClock.snapTo(1000f)
            return@LaunchedEffect
        }
        if (!hasAnimatedEntrance || returnRevealToken != lastPlayedReturnToken) {
            hasAnimatedEntrance = true
            lastPlayedReturnToken = returnRevealToken
            isEntranceRunning = true
            entranceClock.snapTo(0f)
            try {
                entranceClock.animateTo(
                    targetValue = 1000f,
                    animationSpec = tween(durationMillis = 560, easing = LinearEasing)
                )
            } finally {
                isEntranceRunning = false
            }
        } else {
            isEntranceRunning = false
            entranceClock.snapTo(1000f)
        }
    }

    val risePx = remember(density) { with(density) { 22.dp.toPx() } }

    var showTimeoutSheet by remember { mutableStateOf(false) }
    var showGlassStyleSheet by remember { mutableStateOf(false) }
    var permissionsState by remember { mutableStateOf(PermissionHelper.getPermissionsState(context)) }
    var requestedNotificationOnce by remember { mutableStateOf(false) }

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
    ) { granted ->
        permissionsState = PermissionHelper.getPermissionsState(context)
        if (!granted && requestedNotificationOnce) {
            sessionManager.markLaunchingPermissionSettings()
            if (!PermissionHelper.safeStartActivity(context, PermissionHelper.appDetailsIntent(context))) {
                sessionManager.clearPermissionSettingsPending()
            }
        }
        requestedNotificationOnce = true
    }

    fun launchPermissionScreen(intent: android.content.Intent) {
        sessionManager.markLaunchingPermissionSettings()
        if (!PermissionHelper.safeStartActivity(context, intent)) {
            sessionManager.clearPermissionSettingsPending()
        }
    }

    val scrollState = rememberScrollState()
    val vitroBackdrop = rememberVitroBackdrop {
        scrollState.value
        if (isEntranceRunning) entranceClock.value
    }
    val lowPowerMode = LocalPowerSaveMode.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarHeight = statusBarTop + 62.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(iosPalette.vaultCanvas)
    ) {
        // Layer 1: Recorded Vitro backdrop + full-width settings directly on main background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(iosPalette.vaultCanvas)
                .vitroBackdropSource(vitroBackdrop, enabled = !lowPowerMode)
                .vitroScrollEdgeFade(
                    topHeight = statusBarTop + 24.dp,
                    bottomHeight = navBarBottom + 16.dp,
                    edgeColor = iosPalette.vaultCanvas
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        top = topBarHeight + 8.dp,
                        bottom = navBarBottom + 28.dp
                    )
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = iosPalette.vaultPrimaryText,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        .settingsCascade({ entranceClock.value }, 0f, 420f, risePx, isEntranceRunning)
                )

                SettingsSectionHeader(
                    title = "SECURITY",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 60f, 460f, risePx, isEntranceRunning)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsCascade({ entranceClock.value }, 100f, 480f, risePx, isEntranceRunning)
                ) {
                    val oppositeMethod = if (state.lockMethod == LockMethod.PIN) {
                        LockMethod.PATTERN
                    } else {
                        LockMethod.PIN
                    }
                    SettingsActionRow(
                        icon = if (state.lockMethod == LockMethod.PIN) Icons.Rounded.Pin else Icons.Rounded.GridOn,
                        badgeColor = iosPalette.iosBlue,
                        title = "Lock method",
                        subtitle = "Switch to ${oppositeMethod.title}",
                        detail = state.lockMethod.title,
                        onClick = { onChangeCredential(oppositeMethod) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsActionRow(
                        icon = Icons.Rounded.Password,
                        badgeColor = Color(0xFF6B8196),
                        title = if (state.lockMethod == LockMethod.PIN) "Change PIN" else "Change pattern",
                        subtitle = "Update your ${state.lockMethod.title.lowercase()}",
                        onClick = { onChangeCredential(state.lockMethod) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsActionRow(
                        icon = Icons.Rounded.Timer,
                        badgeColor = Color(0xFFB59669),
                        title = "Re-lock timeout",
                        subtitle = state.relockTimeout.subtitle,
                        detail = state.relockTimeout.label,
                        onClick = { showTimeoutSheet = true }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lock,
                        badgeColor = iosPalette.iosGreen,
                        title = "Lock Vesper itself",
                        subtitle = "Require ${state.lockMethod.title.lowercase()} on open",
                        checked = state.lockSelf,
                        onCheckedChange = { repository.setLockSelf(it) }
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                SettingsSectionHeader(
                    title = "APPEARANCE",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 165f, 480f, risePx, isEntranceRunning)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsCascade({ entranceClock.value }, 190f, 490f, risePx, isEntranceRunning)
                ) {
                    SettingsActionRow(
                        icon = Icons.Rounded.BlurOn,
                        badgeColor = Color(0xFF7B8FA1),
                        title = "Glass style",
                        subtitle = state.glassStyle.subtitle,
                        detail = state.glassStyle.label,
                        onClick = { showGlassStyleSheet = true }
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                SettingsSectionHeader(
                    title = "LOCK SCREEN",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 215f, 490f, risePx, isEntranceRunning)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsCascade({ entranceClock.value }, 230f, 500f, risePx, isEntranceRunning)
                ) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.BrightnessHigh,
                        badgeColor = Color(0xFFA98C62),
                        title = "Maximum brightness",
                        subtitle = "Boost display clarity on unlock",
                        checked = state.maxBrightness,
                        onCheckedChange = { repository.setMaxBrightness(it) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Visibility,
                        badgeColor = iosPalette.iosTeal,
                        title = "Show locked app info",
                        subtitle = "Display app name & icon on lock",
                        checked = state.showAppInfo,
                        onCheckedChange = { repository.setShowAppInfo(it) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        badgeColor = Color(0xFF5C5E66),
                        title = "Haptic feedback",
                        subtitle = "Subtle tactile ticks on entry",
                        checked = state.hapticFeedback,
                        onCheckedChange = { repository.setHapticFeedback(it) }
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                SettingsSectionHeader(
                    title = "PROTECTION & PERMISSIONS",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 320f, 500f, risePx, isEntranceRunning)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsCascade({ entranceClock.value }, 360f, 520f, risePx, isEntranceRunning)
                ) {
                    SettingsPermissionRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage access",
                        subtitle = if (permissionsState.hasUsageAccess) "Granted" else "Required · Tap to grant",
                        granted = permissionsState.hasUsageAccess,
                        onClick = { launchPermissionScreen(PermissionHelper.usageAccessIntent(context)) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsPermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = if (permissionsState.hasOverlayPermission) "Granted" else "Required · Tap to grant",
                        granted = permissionsState.hasOverlayPermission,
                        onClick = { launchPermissionScreen(PermissionHelper.overlayPermissionIntent(context)) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsPermissionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Instant Accessibility guard",
                        subtitle = if (permissionsState.hasAccessibilityEnabled) {
                            "Active · Instant 0ms lock trigger"
                        } else {
                            "Optional · Enables instant detection"
                        },
                        granted = permissionsState.hasAccessibilityEnabled,
                        onClick = { launchPermissionScreen(PermissionHelper.accessibilitySettingsIntent()) }
                    )
                    IosGroupedDivider(startIndent = 60.dp)
                    SettingsPermissionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Unrestricted battery",
                        subtitle = if (permissionsState.isBatteryOptimizationIgnored) {
                            "Allowed · Guard stays active"
                        } else {
                            "Recommended · Prevent sleep kill"
                        },
                        granted = permissionsState.isBatteryOptimizationIgnored,
                        onClick = { launchPermissionScreen(PermissionHelper.batteryOptimizationIntent(context)) }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        IosGroupedDivider(startIndent = 60.dp)
                        SettingsPermissionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            subtitle = if (permissionsState.hasNotificationPermission) {
                                "Allowed"
                            } else {
                                "Recommended · Tap to allow"
                            },
                            granted = permissionsState.hasNotificationPermission,
                            onClick = {
                                if (permissionsState.hasNotificationPermission) {
                                    launchPermissionScreen(PermissionHelper.appDetailsIntent(context))
                                } else {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsCascade({ entranceClock.value }, 430f, 520f, risePx, isEntranceRunning),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                                )
                            ) {
                                append("vesper  ·  by ")
                            }
                            withStyle(
                                SpanStyle(
                                    color = iosPalette.vaultLockAccent.copy(alpha = 0.90f)
                                )
                            ) {
                                append("kio")
                            }
                        },
                        fontSize = 12.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f))
                    )
                }
            }
        }

        // Layer 2: Floating Glass Top Bar (Back circular pill)
        ProvideVitroBackdrop(vitroBackdrop) {
            val backPillSpec = remember(state.glassStyle, iosPalette) {
                if (state.glassStyle == GlassStyle.FULL_GLASSY) {
                    VitroGlassSpec.Clear.copy(
                        blurRadius = 1.8.dp,
                        refractionHeight = 11.dp,
                        refractionAmount = 22.dp,
                        dispersion = 0f,
                        saturation = 0.03f,
                        brightness = 0.14f,
                        darkFraction = 0.82f,
                        tint = Color.Unspecified,
                        highlightIntensity = 1.15f,
                        fallbackScrimColor = iosPalette.vaultDockFallbackScrim,
                    )
                } else {
                    VitroGlassSpec(
                        blurRadius = 24.dp,
                        refractionHeight = 0.dp,
                        refractionAmount = 0.dp,
                        dispersion = 0f,
                        tint = iosPalette.vaultDockTint,
                        fallbackScrimColor = iosPalette.vaultDockFallbackScrim,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .settingsCascade({ entranceClock.value }, 0f, 420f, risePx, isEntranceRunning),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPillButton(
                    onClick = onBack,
                    specOverride = backPillSpec,
                    drawInvalidator = {
                        if (isEntranceRunning) entranceClock.value
                    },
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 22.dp,
                    tone = GlassTone.STANDARD,
                    accessibilityLabel = "Back"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .padding(start = 3.dp)
                    )
                }
            }
        }
    }

    if (showTimeoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var isDismissing by remember { mutableStateOf(false) }
        ModalBottomSheet(
            onDismissRequest = { showTimeoutSheet = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            LiquidGlassSurface(
                cornerRadius = 34.dp,
                tone = GlassTone.SHEET_BACKING,
                useLiveBackdrop = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 18.dp)
                ) {
                    // iOS Sheet grabber pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Re-lock timeout",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose how long an app stays unlocked before asking for your ${state.lockMethod.title.lowercase()} again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    IosGroupedGlassCard(
                        cornerRadius = 22.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        RelockTimeout.entries.forEachIndexed { idx, option ->
                            if (idx > 0) IosGroupedDivider(startIndent = 16.dp)
                            val selected = state.relockTimeout == option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            if (isDismissing) return@selectable
                                            isDismissing = true
                                            repository.setRelockTimeout(option)
                                            sessionManager.onTimeoutSettingChanged()
                                            scope.launch {
                                                sheetState.hide()
                                            }.invokeOnCompletion {
                                                showTimeoutSheet = false
                                            }
                                        }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = iosPalette.vaultLockAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGlassStyleSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var isDismissing by remember { mutableStateOf(false) }
        ModalBottomSheet(
            onDismissRequest = { showGlassStyleSheet = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            LiquidGlassSurface(
                cornerRadius = 34.dp,
                tone = GlassTone.SHEET_BACKING,
                useLiveBackdrop = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Glass style",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose how floating bars and pills render moving content underneath.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    IosGroupedGlassCard(
                        cornerRadius = 22.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        GlassStyle.entries.forEachIndexed { idx, option ->
                            if (idx > 0) IosGroupedDivider(startIndent = 16.dp)
                            val selected = state.glassStyle == option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            if (isDismissing) return@selectable
                                            isDismissing = true
                                            repository.setGlassStyle(option)
                                            scope.launch {
                                                sheetState.hide()
                                            }.invokeOnCompletion {
                                                showGlassStyleSheet = false
                                            }
                                        }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = iosPalette.vaultLockAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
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
private fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = LocalVesperIosPalette.current.vaultSecondaryText,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun IosSettingsIconBadge(
    icon: ImageVector,
    color: Color,
) {
    val shape = remember { ContinuousRoundedShape(8.dp) }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    detail: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosSettingsIconBadge(icon = icon, color = badgeColor)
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (detail != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosSettingsIconBadge(icon = icon, color = badgeColor)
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
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
private fun SettingsPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val iosPalette = LocalVesperIosPalette.current
    val badgeColor by animateColorAsState(
        targetValue = if (granted) iosPalette.iosGreen else Color(0xFF48484A),
        animationSpec = tween(220),
        label = "permBadgeColor"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosSettingsIconBadge(icon = icon, color = badgeColor)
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
        AnimatedVisibility(
            visible = granted,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.8f, animationSpec = tween(150))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = iosPalette.iosGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (!granted) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
