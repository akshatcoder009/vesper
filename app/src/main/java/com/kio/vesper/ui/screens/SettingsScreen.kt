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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessHigh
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.LockMethod
import com.kio.vesper.data.RelockTimeout
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.LiquidGlassBackdrop
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.LiquidGlassSwitch
import com.kio.vesper.ui.theme.LocalReducedMotion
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
                    animationSpec = tween(durationMillis = 440, easing = LinearEasing)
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

    LiquidGlassBackdrop(animated = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .settingsCascade({ entranceClock.value }, 0f, 420f, risePx, isEntranceRunning),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPillButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 24.dp,
                    tone = GlassTone.PROMINENT,
                    accessibilityLabel = "Back"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                SettingsSectionHeader(
                    title = "Security",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 60f, 460f, risePx, isEntranceRunning)
                )
                SettingsGlassPanel(
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 100f, 480f, risePx, isEntranceRunning)
                ) {
                    val oppositeMethod = if (state.lockMethod == LockMethod.PIN) {
                        LockMethod.PATTERN
                    } else {
                        LockMethod.PIN
                    }
                    SettingsActionRow(
                        icon = if (state.lockMethod == LockMethod.PIN) Icons.Rounded.Pin else Icons.Rounded.GridOn,
                        title = "Lock method",
                        subtitle = "${state.lockMethod.title} · Tap to switch to ${oppositeMethod.title}",
                        onClick = { onChangeCredential(oppositeMethod) }
                    )
                    SettingsGlassDivider()
                    SettingsActionRow(
                        icon = Icons.Rounded.Password,
                        title = if (state.lockMethod == LockMethod.PIN) "Change PIN" else "Change pattern",
                        subtitle = "Update your ${state.lockMethod.title.lowercase()}",
                        onClick = { onChangeCredential(state.lockMethod) }
                    )
                    SettingsGlassDivider()
                    SettingsActionRow(
                        icon = Icons.Rounded.Timer,
                        title = "Re-lock timeout",
                        subtitle = "${state.relockTimeout.label} · ${state.relockTimeout.subtitle}",
                        onClick = { showTimeoutSheet = true }
                    )
                    SettingsGlassDivider()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lock,
                        title = "Lock Vesper itself",
                        subtitle = "Require ${state.lockMethod.title.lowercase()} when opening Vesper",
                        checked = state.lockSelf,
                        onCheckedChange = { repository.setLockSelf(it) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                SettingsSectionHeader(
                    title = "Lock screen",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 190f, 480f, risePx, isEntranceRunning)
                )
                SettingsGlassPanel(
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 230f, 500f, risePx, isEntranceRunning)
                ) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.BrightnessHigh,
                        title = "Maximum brightness",
                        subtitle = "Boost brightness on the lock screen for clarity",
                        checked = state.maxBrightness,
                        onCheckedChange = { repository.setMaxBrightness(it) }
                    )
                    SettingsGlassDivider()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Visibility,
                        title = "Show locked app name & icon",
                        subtitle = "Display which app is requesting unlock",
                        checked = state.showAppInfo,
                        onCheckedChange = { repository.setShowAppInfo(it) }
                    )
                    SettingsGlassDivider()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic feedback",
                        subtitle = "Vibrate subtly when entering PIN or pattern",
                        checked = state.hapticFeedback,
                        onCheckedChange = { repository.setHapticFeedback(it) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                SettingsSectionHeader(
                    title = "Protection & permissions",
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 320f, 500f, risePx, isEntranceRunning)
                )
                SettingsGlassPanel(
                    modifier = Modifier.settingsCascade({ entranceClock.value }, 360f, 520f, risePx, isEntranceRunning)
                ) {
                    SettingsPermissionRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage access",
                        subtitle = if (permissionsState.hasUsageAccess) "Granted" else "Required · Tap to grant",
                        granted = permissionsState.hasUsageAccess,
                        onClick = { launchPermissionScreen(PermissionHelper.usageAccessIntent(context)) }
                    )
                    SettingsGlassDivider()
                    SettingsPermissionRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = if (permissionsState.hasOverlayPermission) "Granted" else "Required · Tap to grant",
                        granted = permissionsState.hasOverlayPermission,
                        onClick = { launchPermissionScreen(PermissionHelper.overlayPermissionIntent(context)) }
                    )
                    SettingsGlassDivider()
                    SettingsPermissionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Instant Accessibility guard",
                        subtitle = if (permissionsState.hasAccessibilityEnabled) {
                            "Active · Instant 0ms lock trigger"
                        } else {
                            "Optional · Enables instant lock detection"
                        },
                        granted = permissionsState.hasAccessibilityEnabled,
                        onClick = { launchPermissionScreen(PermissionHelper.accessibilitySettingsIntent()) }
                    )
                    SettingsGlassDivider()
                    SettingsPermissionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Unrestricted battery",
                        subtitle = if (permissionsState.isBatteryOptimizationIgnored) {
                            "Allowed · Guard won't be killed"
                        } else {
                            "Recommended · Prevent system sleep interruption"
                        },
                        granted = permissionsState.isBatteryOptimizationIgnored,
                        onClick = { launchPermissionScreen(PermissionHelper.batteryOptimizationIntent(context)) }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        SettingsGlassDivider()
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
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.90f)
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
    }

    if (showTimeoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTimeoutSheet = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            LiquidGlassSurface(
                cornerRadius = 32.dp,
                tone = GlassTone.SHEET_BACKING,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp)
                ) {
                    Text(
                        text = "Re-lock timeout",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "Choose how long an app stays unlocked before asking for your ${state.lockMethod.title.lowercase()} again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    RelockTimeout.entries.forEach { option ->
                        val selected = state.relockTimeout == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        repository.setRelockTimeout(option)
                                        sessionManager.onTimeoutSettingChanged()
                                        scope.launch {
                                            sheetState.hide()
                                        }.invokeOnCompletion {
                                            showTimeoutSheet = false
                                        }
                                    }
                                )
                                .padding(horizontal = 24.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingsGlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LiquidGlassSurface(
        cornerRadius = 26.dp,
        tone = GlassTone.STANDARD,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsGlassDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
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
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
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
    val iconTint by animateColorAsState(
        targetValue = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "permIconTint"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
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
            Row {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
