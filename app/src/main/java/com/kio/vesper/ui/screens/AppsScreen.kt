package com.kio.vesper.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.InstalledAppItem
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.AppIconImage
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.IosSegmentedGlassPill
import com.kio.vesper.ui.components.LiquidGlassBackdrop
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.LiquidGlassSwitch
import com.kio.vesper.ui.components.ProvideVitroBackdrop
import com.kio.vesper.ui.components.rememberVitroBackdrop
import com.kio.vesper.ui.components.vitroBackdropSource
import com.kio.vesper.ui.components.vitroScrollEdgeFade
import com.kio.vesper.ui.theme.ContinuousRoundedShape
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.ui.theme.LocalVesperIosPalette
import com.kio.vesper.util.InstalledAppsLoader
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private val AppleMenuExpoOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val AppleConnectEase = CubicBezierEasing(0.22f, 0.92f, 0.30f, 1f)
private val CardHoverFillColor = Color.White
private val CardHoverRimColor = Color(0xFFD6E2F0)

private enum class AppFilter(val label: String) {
    ALL("All apps"),
    LOCKED("Locked"),
    SYSTEM("System")
}

private enum class ListDisplayState {
    LOADING,
    EMPTY,
    ITEMS
}

@Composable
fun AppsScreen(
    unlockRevealToken: Int = 0,
    returnRevealToken: Int = 0,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { LockRepository.getInstance(context) }
    val sessionManager = remember { AppLockSessionManager.getInstance(context) }
    val settingsState by repository.state.collectAsState()
    val reducedMotion = LocalReducedMotion.current
    val iosPalette = LocalVesperIosPalette.current
    val density = LocalDensity.current

    var lastPlayedRevealToken by rememberSaveable { mutableIntStateOf(0) }
    var lastPlayedReturnToken by rememberSaveable { mutableIntStateOf(0) }
    val shouldAnimateReveal = unlockRevealToken > 0 &&
        unlockRevealToken != lastPlayedRevealToken &&
        !reducedMotion
    val shouldAnimateReturn = !shouldAnimateReveal &&
        returnRevealToken > 0 &&
        returnRevealToken != lastPlayedReturnToken &&
        !reducedMotion
    val shouldAnimateAny = shouldAnimateReveal || shouldAnimateReturn

    val headerProgress = remember { Animatable(if (shouldAnimateAny) 0f else 1f) }
    val statusProgress = remember { Animatable(if (shouldAnimateAny) 0f else 1f) }
    val searchProgress = remember { Animatable(if (shouldAnimateAny) 0f else 1f) }
    val filterProgress = remember { Animatable(if (shouldAnimateAny) 0f else 1f) }
    val listProgress = remember { Animatable(if (shouldAnimateAny) 0f else 1f) }
    val ladderClockMs = remember { Animatable(if (shouldAnimateReveal) 0f else 1000f) }
    val returnClockMs = remember { Animatable(if (shouldAnimateReturn) 0f else 1000f) }
    var isLadderRunning by remember { mutableStateOf(shouldAnimateReveal) }
    var isReturnRunning by remember { mutableStateOf(shouldAnimateReturn) }

    LaunchedEffect(unlockRevealToken, returnRevealToken, reducedMotion) {
        if (reducedMotion) {
            lastPlayedRevealToken = unlockRevealToken
            lastPlayedReturnToken = returnRevealToken
            isLadderRunning = false
            isReturnRunning = false
            headerProgress.snapTo(1f)
            statusProgress.snapTo(1f)
            searchProgress.snapTo(1f)
            filterProgress.snapTo(1f)
            listProgress.snapTo(1f)
            ladderClockMs.snapTo(1000f)
            returnClockMs.snapTo(1000f)
            return@LaunchedEffect
        }
        if (unlockRevealToken > 0 && unlockRevealToken != lastPlayedRevealToken) {
            lastPlayedRevealToken = unlockRevealToken
            lastPlayedReturnToken = returnRevealToken
            isLadderRunning = true
            isReturnRunning = false
            headerProgress.snapTo(0f)
            statusProgress.snapTo(0f)
            searchProgress.snapTo(0f)
            filterProgress.snapTo(0f)
            listProgress.snapTo(0f)
            ladderClockMs.snapTo(0f)
            returnClockMs.snapTo(1000f)
            try {
                coroutineScope {
                    val spec = tween<Float>(durationMillis = 500, easing = AppleMenuExpoOut)
                    launch { delay(210L); headerProgress.animateTo(1f, spec) }
                    launch { delay(255L); statusProgress.animateTo(1f, spec) }
                    launch { delay(300L); searchProgress.animateTo(1f, spec) }
                    launch { delay(340L); filterProgress.animateTo(1f, spec) }
                    launch { delay(365L); listProgress.animateTo(1f, spec) }
                    launch {
                        delay(200L)
                        ladderClockMs.animateTo(
                            targetValue = 1000f,
                            animationSpec = tween(durationMillis = 1120, easing = LinearEasing)
                        )
                    }
                }
            } finally {
                isLadderRunning = false
            }
        } else if (returnRevealToken > 0 && returnRevealToken != lastPlayedReturnToken) {
            lastPlayedReturnToken = returnRevealToken
            isLadderRunning = false
            isReturnRunning = true
            headerProgress.snapTo(0f)
            statusProgress.snapTo(0f)
            searchProgress.snapTo(0f)
            filterProgress.snapTo(0f)
            listProgress.snapTo(0f)
            ladderClockMs.snapTo(1000f)
            returnClockMs.snapTo(0f)
            try {
                coroutineScope {
                    val spec = tween<Float>(durationMillis = 360, easing = AppleMenuExpoOut)
                    launch { headerProgress.animateTo(1f, spec) }
                    launch { delay(38L); statusProgress.animateTo(1f, spec) }
                    launch { delay(72L); searchProgress.animateTo(1f, spec) }
                    launch { delay(104L); filterProgress.animateTo(1f, spec) }
                    launch { delay(120L); listProgress.animateTo(1f, spec) }
                    launch {
                        delay(70L)
                        returnClockMs.animateTo(
                            targetValue = 1000f,
                            animationSpec = tween(durationMillis = 410, easing = LinearEasing)
                        )
                    }
                }
            } finally {
                isReturnRunning = false
            }
        }
    }

    val cachedInitialApps = remember {
        InstalledAppsLoader.getCachedLaunchableApps(settingsState.lockedPackages)
    }
    var allApps by remember { mutableStateOf(cachedInitialApps.orEmpty()) }
    var isLoading by remember { mutableStateOf(cachedInitialApps == null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    var permissionsState by remember { mutableStateOf(PermissionHelper.getPermissionsState(context)) }

    val listState = rememberLazyListState()
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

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

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                focusManager.clearFocus()
                keyboardController?.hide()
                if (isLadderRunning) {
                    ladderClockMs.snapTo(1000f)
                    isLadderRunning = false
                }
                if (isReturnRunning) {
                    returnClockMs.snapTo(1000f)
                    isReturnRunning = false
                }
            }
    }

    LaunchedEffect(Unit) {
        if (allApps.isEmpty()) {
            isLoading = true
        }
        allApps = InstalledAppsLoader.loadLaunchableApps(context, settingsState.lockedPackages)
        isLoading = false
    }

    val filteredApps = remember(allApps, settingsState.lockedPackages, searchQuery, selectedFilter) {
        val query = searchQuery.trim()
        val locked = settingsState.lockedPackages
        allApps.mapNotNull { app ->
            val isLocked = locked.contains(app.packageName)
            val matchesFilter = when (selectedFilter) {
                AppFilter.ALL -> !app.isSystemApp || isLocked
                AppFilter.LOCKED -> isLocked
                AppFilter.SYSTEM -> app.isSystemApp
            }
            if (!matchesFilter) return@mapNotNull null
            val matchesQuery = query.isEmpty() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            if (matchesQuery) {
                if (app.isLocked == isLocked) app else app.copy(isLocked = isLocked)
            } else {
                null
            }
        }
    }

    val onToggleApp = remember(repository, context) {
        { pkg: String, locked: Boolean ->
            repository.setPackageLocked(pkg, locked)
            PermissionHelper.syncMonitorService(context)
        }
    }

    val tierShiftPx = with(density) { 28.dp.toPx() }
    val isLadderActive = isLadderRunning && !isLoading && filteredApps.isNotEmpty()
    val isReturnActive = !isLadderActive && isReturnRunning && !isLoading && filteredApps.isNotEmpty()
    val outerContainerShape = remember { ContinuousRoundedShape(26.dp) }

    val vitroBackdrop = rememberVitroBackdrop()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerReserveDp = with(density) { headerHeightPx.toDp() }.takeIf { it > 0.dp }
        ?: (statusBarTop + 216.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1: Recorded Vitro Backdrop (smoky obsidian shader + scrolling grouped app list)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .vitroBackdropSource(vitroBackdrop)
                .vitroScrollEdgeFade(
                    topHeight = headerReserveDp + 14.dp,
                    bottomHeight = navBarBottom + 24.dp,
                    edgeColor = Color(0xFF06080B)
                )
        ) {
            LiquidGlassBackdrop(animated = false) {
                val displayState = when {
                    isLoading -> ListDisplayState.LOADING
                    filteredApps.isEmpty() -> ListDisplayState.EMPTY
                    else -> ListDisplayState.ITEMS
                }
                AnimatedContent(
                    targetState = displayState,
                    transitionSpec = {
                        (fadeIn(tween(220, easing = AppleMenuExpoOut)) + scaleIn(
                            initialScale = 0.97f,
                            animationSpec = tween(240, easing = AppleMenuExpoOut)
                        )) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.98f))
                    },
                    label = "appsListDisplayState",
                    modifier = Modifier.fillMaxSize()
                ) { currentDisplayState ->
                    when (currentDisplayState) {
                        ListDisplayState.LOADING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = headerReserveDp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        ListDisplayState.EMPTY -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = headerReserveDp, start = 24.dp, end = 24.dp, bottom = navBarBottom + 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (selectedFilter == AppFilter.LOCKED && searchQuery.isBlank()) {
                                            "No locked apps yet"
                                        } else {
                                            "No matching apps found"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (selectedFilter == AppFilter.LOCKED && searchQuery.isBlank()) {
                                            "Toggle any app in All apps to protect it with your ${settingsState.lockMethod.title}."
                                        } else {
                                            "Try a different app name or switch filters."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (searchQuery.isNotEmpty() || selectedFilter != AppFilter.ALL) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        TextButton(
                                            onClick = {
                                                searchQuery = ""
                                                selectedFilter = AppFilter.ALL
                                            }
                                        ) {
                                            Text("Show all apps")
                                        }
                                    }
                                }
                            }
                        }
                        ListDisplayState.ITEMS -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            ) {
                                // Unified grouped card backing behind list
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = headerReserveDp + 8.dp, bottom = navBarBottom + 12.dp)
                                        .then(if (!isLadderActive) Modifier.clip(outerContainerShape) else Modifier)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .graphicsLayer {
                                                alpha = if (isLadderActive) {
                                                    AppleConnectEase.transform(((ladderClockMs.value - 310f) / 480f).coerceIn(0f, 1f))
                                                } else {
                                                    listProgress.value
                                                }
                                            }
                                            .clip(outerContainerShape)
                                            .background(iosPalette.groupedSurface)
                                            .drawBehind {
                                                val stroke = 0.8.dp.toPx()
                                                val r = 26.dp.toPx()
                                                drawRoundRect(
                                                    color = iosPalette.groupedSurfaceBorder,
                                                    topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                                                    size = Size(size.width - stroke, size.height - stroke),
                                                    cornerRadius = CornerRadius(r, r),
                                                    style = Stroke(width = stroke)
                                                )
                                            }
                                    )
                                }

                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(if (!isLadderActive) Modifier.clip(outerContainerShape) else Modifier),
                                    contentPadding = PaddingValues(
                                        top = headerReserveDp + 14.dp,
                                        bottom = navBarBottom + 20.dp
                                    )
                                ) {
                                    itemsIndexed(
                                        items = filteredApps,
                                        key = { _, item -> item.packageName }
                                    ) { idx, app ->
                                        AppLockGlassRow(
                                            app = app,
                                            showDivider = idx < filteredApps.lastIndex,
                                            rowIndex = idx,
                                            clockMsProvider = { ladderClockMs.value },
                                            returnClockMsProvider = { returnClockMs.value },
                                            isLadderActive = isLadderActive,
                                            isReturnActive = isReturnActive,
                                            onToggle = { locked -> onToggleApp(app.packageName, locked) },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Layer 2: Floating Vitro Liquid Glass header chrome (refracts scrolling list underneath)
        ProvideVitroBackdrop(vitroBackdrop) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val h = headerProgress.value
                            if (h < 1f) {
                                alpha = h
                                translationY = tierShiftPx * (1f - h)
                                val s = 0.945f + 0.055f * h
                                scaleX = s
                                scaleY = s
                            } else {
                                alpha = 1f
                                translationY = 0f
                                scaleX = 1f
                                scaleY = 1f
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Vesper",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    LiquidGlassPillButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(44.dp),
                        cornerRadius = 22.dp,
                        tone = GlassTone.STANDARD,
                        accessibilityLabel = "Settings"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = permissionsState.isCoreReady,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "protectionBanner",
                    modifier = Modifier.graphicsLayer {
                        val st = statusProgress.value
                        if (st < 1f) {
                            alpha = st
                            translationY = tierShiftPx * (1f - st)
                            val s = 0.955f + 0.045f * st
                            scaleX = s
                            scaleY = s
                        } else {
                            alpha = 1f
                            translationY = 0f
                            scaleX = 1f
                            scaleY = 1f
                        }
                    }
                ) { ready ->
                    if (!ready) {
                        LiquidGlassSurface(
                            cornerRadius = 24.dp,
                            tone = GlassTone.DANGER,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = iosPalette.iosRed
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Protection paused",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (!permissionsState.hasUsageAccess) {
                                            "Grant Usage access to detect app launches"
                                        } else {
                                            "Allow Display over other apps to show lock"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                LiquidGlassPillButton(
                                    onClick = {
                                        sessionManager.markLaunchingPermissionSettings()
                                        val intent = if (!permissionsState.hasUsageAccess) {
                                            PermissionHelper.usageAccessIntent(context)
                                        } else {
                                            PermissionHelper.overlayPermissionIntent(context)
                                        }
                                        if (!PermissionHelper.safeStartActivity(context, intent)) {
                                            sessionManager.clearPermissionSettingsPending()
                                        }
                                    },
                                    cornerRadius = 20.dp,
                                    tone = GlassTone.PROMINENT,
                                    modifier = Modifier.defaultMinSize(minWidth = 64.dp, minHeight = 40.dp)
                                ) {
                                    Text(
                                        text = "Fix",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        LiquidGlassPillButton(
                            onClick = onOpenSettings,
                            cornerRadius = 22.dp,
                            tone = GlassTone.STANDARD,
                            elasticity = 0.05f,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = iosPalette.iosGreen,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                val lockedCount = settingsState.lockedPackages.size
                                val countLabel = if (lockedCount == 1) "1 app locked" else "$lockedCount apps locked"
                                Text(
                                    text = "$countLabel · Re-lock: ${settingsState.relockTimeout.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Vitro glass capsule search bar
                LiquidGlassSurface(
                    cornerRadius = 25.dp,
                    tone = GlassTone.PROMINENT,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .graphicsLayer {
                            val sp = searchProgress.value
                            if (sp < 1f) {
                                alpha = sp
                                translationY = tierShiftPx * (1f - sp)
                                val s = 0.955f + 0.045f * sp
                                scaleX = s
                                scaleY = s
                            } else {
                                alpha = 1f
                                translationY = 0f
                                scaleX = 1f
                                scaleY = 1f
                            }
                        }
                        .clickable { searchFocusRequester.requestFocus() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search apps",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                            )
                        }
                        AnimatedVisibility(
                            visible = searchQuery.isNotEmpty(),
                            enter = fadeIn(tween(120)),
                            exit = fadeOut(tween(120))
                        ) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Classic iOS Segmented Pill Control (sliding Vitro glass lens across All apps / Locked / System)
                val lockedCount = settingsState.lockedPackages.size
                val filterItems = remember(lockedCount) {
                    listOf(
                        AppFilter.ALL to AppFilter.ALL.label,
                        AppFilter.LOCKED to if (lockedCount > 0) "Locked ($lockedCount)" else AppFilter.LOCKED.label,
                        AppFilter.SYSTEM to AppFilter.SYSTEM.label,
                    )
                }
                IosSegmentedGlassPill(
                    items = filterItems,
                    selected = selectedFilter,
                    onSelected = { selectedFilter = it },
                    height = 42.dp,
                    modifier = Modifier.graphicsLayer {
                        val fp = filterProgress.value
                        if (fp < 1f) {
                            alpha = fp
                            translationY = tierShiftPx * (1f - fp)
                        } else {
                            alpha = 1f
                            translationY = 0f
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppLockGlassRow(
    app: InstalledAppItem,
    showDivider: Boolean,
    rowIndex: Int,
    clockMsProvider: () -> Float,
    returnClockMsProvider: () -> Float,
    isLadderActive: Boolean,
    isReturnActive: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val shouldAnimateRow = isLadderActive && rowIndex < 11
    val shouldAnimateReturnRow = isReturnActive && rowIndex < 11
    val density = LocalDensity.current
    val iosPalette = LocalVesperIosPalette.current

    val rowTransformModifier = if (shouldAnimateRow) {
        val liftPx = remember(density, rowIndex) { with(density) { (46f + rowIndex * 6f).dp.toPx() } }
        val shufflePx = remember(density, rowIndex) {
            with(density) { (if (rowIndex % 2 == 0) -6f else 6f).dp.toPx() }
        }
        val insetXMaxPx = remember(density) { with(density) { 6.dp.toPx() } }
        val insetYMaxPx = remember(density) { with(density) { 3.dp.toPx() } }
        val cornerMaxPx = remember(density) { with(density) { 20.dp.toPx() } }
        val cardStroke = remember(density) { Stroke(width = with(density) { 0.9.dp.toPx() }) }
        val enterStart = 120f + rowIndex * 45f
        val connectStart = enterStart + 190f

        Modifier
            .graphicsLayer {
                val c = clockMsProvider()
                val rawEnter = ((c - enterStart) / 260f).coerceIn(0f, 1f)
                val enterP = AppleMenuExpoOut.transform(rawEnter)
                val rowAlpha = AppleMenuExpoOut.transform((rawEnter / 0.65f).coerceIn(0f, 1f))
                alpha = rowAlpha
                translationY = liftPx * (1f - enterP)
                translationX = shufflePx * (1f - enterP)
                val s = 0.90f + 0.10f * enterP
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val c = clockMsProvider()
                val rawEnter = ((c - enterStart) / 260f).coerceIn(0f, 1f)
                val rowAlpha = AppleMenuExpoOut.transform((rawEnter / 0.65f).coerceIn(0f, 1f))
                val rawConnect = ((c - connectStart) / 240f).coerceIn(0f, 1f)
                val connectP = AppleConnectEase.transform(rawConnect)
                val hoverFactor = (1f - connectP).coerceIn(0f, 1f)

                if (hoverFactor > 0.01f && rowAlpha > 0.01f) {
                    val insetX = insetXMaxPx * hoverFactor
                    val insetY = insetYMaxPx * hoverFactor
                    val radiusPx = cornerMaxPx * hoverFactor
                    val cardW = (size.width - insetX * 2f).coerceAtLeast(1f)
                    val cardH = (size.height - insetY * 2f).coerceAtLeast(1f)
                    val cr = CornerRadius(radiusPx, radiusPx)
                    val cardTopLeft = Offset(insetX, insetY)
                    val cardSize = Size(cardW, cardH)

                    drawRoundRect(
                        color = CardHoverFillColor.copy(alpha = 0.095f * hoverFactor * rowAlpha),
                        topLeft = cardTopLeft,
                        size = cardSize,
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = CardHoverRimColor.copy(alpha = 0.24f * hoverFactor * rowAlpha),
                        topLeft = cardTopLeft,
                        size = cardSize,
                        cornerRadius = cr,
                        style = cardStroke
                    )
                }
            }
    } else if (shouldAnimateReturnRow) {
        val returnRisePx = remember(density) { with(density) { 20.dp.toPx() } }
        val enterStart = rowIndex * 42f
        Modifier.graphicsLayer {
            val rc = returnClockMsProvider()
            val rawEnter = ((rc - enterStart) / 480f).coerceIn(0f, 1f)
            val enterP = AppleMenuExpoOut.transform(rawEnter)
            alpha = AppleMenuExpoOut.transform((rawEnter / 0.65f).coerceIn(0f, 1f))
            translationY = returnRisePx * (1f - enterP)
            val s = 0.965f + 0.035f * enterP
            scaleX = s
            scaleY = s
        }
    } else {
        Modifier
    }

    Column(modifier = modifier.fillMaxWidth().then(rowTransformModifier)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = app.isLocked,
                    role = Role.Switch,
                    onValueChange = onToggle
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = app.packageName,
                contentDescription = null,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (app.isLocked) "Locked" else app.packageName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (app.isLocked) {
                        iosPalette.iosGreen
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            LiquidGlassSwitch(
                checked = app.isLocked,
                onCheckedChange = null,
                showLockIcon = true
            )
        }
        if (showDivider) {
            val connectStart = 310f + rowIndex * 45f
            HorizontalDivider(
                color = iosPalette.separator,
                thickness = 0.75.dp,
                modifier = Modifier
                    .padding(start = 72.dp, end = 16.dp)
                    .graphicsLayer {
                        if (shouldAnimateRow) {
                            val rawConnect = ((clockMsProvider() - connectStart) / 240f).coerceIn(0f, 1f)
                            val cp = AppleConnectEase.transform(rawConnect)
                            alpha = cp
                            scaleX = 0.25f + 0.75f * cp
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        } else {
                            alpha = 1f
                            scaleX = 1f
                        }
                    }
            )
        }
    }
}
