package com.kio.vesper.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.data.GlassStyle
import com.kio.vesper.data.InstalledAppItem
import com.kio.vesper.security.AppLockSessionManager
import com.kio.vesper.security.LockRepository
import com.kio.vesper.ui.components.AppIconImage
import com.kio.vesper.ui.components.FloatingVaultDock
import com.kio.vesper.ui.components.GlassTone
import com.kio.vesper.ui.components.LiquidGlassPillButton
import com.kio.vesper.ui.components.LiquidGlassSurface
import com.kio.vesper.ui.components.MinimalLockIcon
import com.kio.vesper.ui.components.ProvideVitroBackdrop
import com.kio.vesper.ui.components.VitroGlassSpec
import com.kio.vesper.ui.components.rememberVitroBackdrop
import com.kio.vesper.ui.components.vitroBackdropSource
import com.kio.vesper.ui.components.vitroScrollEdgeFade
import com.kio.vesper.ui.theme.LocalPowerSaveMode
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.ui.theme.LocalVesperIosPalette
import com.kio.vesper.util.InstalledAppsLoader
import com.kio.vesper.util.PermissionHelper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AppleMenuExpoOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val AppleConnectEase = CubicBezierEasing(0.22f, 0.92f, 0.30f, 1f)
private val CardHoverFillColor = Color(0xFFF2F0EC)
private val CardHoverRimColor = Color(0xFFD4B483)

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

private fun filterAppsForTab(
    allApps: List<InstalledAppItem>,
    lockedPackages: Set<String>,
    searchQuery: String,
    filter: AppFilter
): List<InstalledAppItem> {
    val query = searchQuery.trim()
    return allApps.mapNotNull { app ->
        val isLocked = lockedPackages.contains(app.packageName)
        val matchesFilter = when (filter) {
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
                    val spec = tween<Float>(durationMillis = 620, easing = AppleMenuExpoOut)
                    launch { delay(240L); headerProgress.animateTo(1f, spec) }
                    launch { delay(295L); statusProgress.animateTo(1f, spec) }
                    launch { delay(350L); searchProgress.animateTo(1f, spec) }
                    launch { delay(400L); filterProgress.animateTo(1f, spec) }
                    launch { delay(430L); listProgress.animateTo(1f, spec) }
                    launch {
                        delay(230L)
                        ladderClockMs.animateTo(
                            targetValue = 1000f,
                            animationSpec = tween(durationMillis = 1360, easing = LinearEasing)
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
                    val spec = tween<Float>(durationMillis = 450, easing = AppleMenuExpoOut)
                    launch { headerProgress.animateTo(1f, spec) }
                    launch { delay(48L); statusProgress.animateTo(1f, spec) }
                    launch { delay(92L); searchProgress.animateTo(1f, spec) }
                    launch { delay(132L); filterProgress.animateTo(1f, spec) }
                    launch { delay(155L); listProgress.animateTo(1f, spec) }
                    launch {
                        delay(90L)
                        returnClockMs.animateTo(
                            targetValue = 1000f,
                            animationSpec = tween(durationMillis = 510, easing = LinearEasing)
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
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    var permissionsState by remember { mutableStateOf(PermissionHelper.getPermissionsState(context)) }

    val listStates = remember {
        mapOf(
            AppFilter.ALL to LazyListState(),
            AppFilter.LOCKED to LazyListState(),
            AppFilter.SYSTEM to LazyListState(),
        )
    }
    val activeListState = listStates.getValue(selectedFilter)
    val searchFocusRequester = remember { FocusRequester() }
    val searchInteractionSource = remember { MutableInteractionSource() }
    val searchBoxInteractionSource = remember { MutableInteractionSource() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var scrollToTopForSearchToken by remember { mutableIntStateOf(0) }
    val collapseSpanPx = with(density) { 78.dp.toPx() }
    var previousFilter by remember { mutableStateOf(selectedFilter) }
    val filterSwitchCollapse = remember { Animatable(0f) }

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

    LaunchedEffect(selectedFilter) {
        if (previousFilter != selectedFilter) {
            if (isLadderRunning) {
                ladderClockMs.snapTo(1000f)
                isLadderRunning = false
            }
            if (isReturnRunning) {
                returnClockMs.snapTo(1000f)
                isReturnRunning = false
            }
            val prevState = listStates.getValue(previousFilter)
            val prevCollapse = if (prevState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (prevState.firstVisibleItemScrollOffset / collapseSpanPx).coerceIn(0f, 1f)
            }
            previousFilter = selectedFilter
            if (prevCollapse > 0.02f &&
                activeListState.firstVisibleItemIndex == 0 &&
                activeListState.firstVisibleItemScrollOffset == 0
            ) {
                filterSwitchCollapse.snapTo(prevCollapse)
                filterSwitchCollapse.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = AppleMenuExpoOut)
                )
            }
            if (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0) {
                if (activeListState.firstVisibleItemIndex > 6) {
                    activeListState.scrollToItem(6)
                }
                activeListState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(scrollToTopForSearchToken) {
        if (scrollToTopForSearchToken > 0 &&
            (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0)
        ) {
            activeListState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(searchInteractionSource) {
        searchInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                keyboardController?.show()
                if (searchQuery.isEmpty() &&
                    (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0)
                ) {
                    scrollToTopForSearchToken++
                }
            }
        }
    }

    LaunchedEffect(isSearchFocused) {
        if (isSearchFocused && searchQuery.isEmpty() &&
            (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0)
        ) {
            scrollToTopForSearchToken++
        }
    }

    LaunchedEffect(searchQuery.isNotEmpty()) {
        if (searchQuery.isNotEmpty() &&
            (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0)
        ) {
            scrollToTopForSearchToken++
        }
    }

    LaunchedEffect(activeListState) {
        activeListState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                if (searchQuery.isEmpty()) {
                    focusManager.clearFocus()
                }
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
    }

    LaunchedEffect(Unit) {
        if (allApps.isEmpty()) {
            isLoading = true
        }
        allApps = InstalledAppsLoader.loadLaunchableApps(context, settingsState.lockedPackages)
        isLoading = false
    }

    val filteredApps = remember(allApps, settingsState.lockedPackages, searchQuery, selectedFilter) {
        filterAppsForTab(allApps, settingsState.lockedPackages, searchQuery, selectedFilter)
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

    val vitroBackdrop = rememberVitroBackdrop {
        activeListState.firstVisibleItemIndex
        activeListState.firstVisibleItemScrollOffset
        if (isLadderRunning) ladderClockMs.value
        if (isReturnRunning) returnClockMs.value
    }
    val lowPowerMode = LocalPowerSaveMode.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var topRowHeightPx by remember { mutableIntStateOf(0) }
    var statusHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sectionGapPx = with(density) { 10.dp.toPx() }
    val fallbackTopRowPx = with(density) { 44.dp.toPx() }
    val fallbackStatusPx = with(density) { 42.dp.toPx() }
    val topRowTravelPx = (if (topRowHeightPx > 0) topRowHeightPx.toFloat() else fallbackTopRowPx) + sectionGapPx
    val statusTravelPx = (if (statusHeightPx > 0) statusHeightPx.toFloat() else fallbackStatusPx) + sectionGapPx
    val searchTravelPx = topRowTravelPx + statusTravelPx

    val isSearchingQuery = searchQuery.isNotEmpty()
    val searchPinProgress by animateFloatAsState(
        targetValue = if (isSearchingQuery) 1f else 0f,
        animationSpec = if (reducedMotion) tween(60) else spring(dampingRatio = 0.88f, stiffness = 310f),
        label = "searchPinProgress"
    )
    val effectiveCollapseProvider = remember(activeListState, collapseSpanPx) {
        {
            val scrollCollapse = if (activeListState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (activeListState.firstVisibleItemScrollOffset / collapseSpanPx).coerceIn(0f, 1f)
            }
            maxOf(scrollCollapse, searchPinProgress, filterSwitchCollapse.value)
        }
    }
    val isTopChromeCollapsed by remember(effectiveCollapseProvider) {
        derivedStateOf { effectiveCollapseProvider() > 0.45f }
    }

    val headerReserveDp = with(density) { headerHeightPx.toDp() }.takeIf { it > 0.dp }
        ?: (statusBarTop + 166.dp)
    val compactSearchReserveDp = statusBarTop + 8.dp + 48.dp + 8.dp
    val bottomPillReserveDp = navBarBottom + 88.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(iosPalette.vaultCanvas)
    ) {
        // Layer 1: OLED #000000 Canvas + Elevated #121215 Grouped App List Container
        // Recorded into vitroBackdrop ONLY for the floating bottom segmented dock.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(iosPalette.vaultCanvas)
                .vitroBackdropSource(vitroBackdrop, enabled = !lowPowerMode)
                .vitroScrollEdgeFade(
                    topHeight = statusBarTop + 8.dp,
                    bottomHeight = 0.dp,
                    edgeColor = iosPalette.vaultCanvas,
                    bottomVisible = false
                )
        ) {
            val displayState = when {
                isLoading -> ListDisplayState.LOADING
                filteredApps.isEmpty() -> ListDisplayState.EMPTY
                else -> ListDisplayState.ITEMS
            }
            AnimatedContent(
                targetState = displayState to selectedFilter,
                contentKey = { (state, filter) -> "${state.name}_${filter.name}" },
                transitionSpec = {
                    val enterAnim = if (reducedMotion) {
                        fadeIn(tween(120))
                    } else {
                        fadeIn(tween(310, easing = AppleMenuExpoOut)) +
                            slideInVertically(tween(340, easing = AppleMenuExpoOut)) { it / 26 } +
                            scaleIn(initialScale = 0.978f, animationSpec = tween(320, easing = AppleMenuExpoOut))
                    }
                    val exitAnim = if (reducedMotion) {
                        fadeOut(tween(80))
                    } else {
                        fadeOut(tween(185)) + scaleOut(targetScale = 0.985f, animationSpec = tween(185))
                    }
                    enterAnim togetherWith exitAnim
                },
                label = "appsListDisplayState",
                modifier = Modifier.fillMaxSize()
            ) { (currentDisplayState, currentFilter) ->
                val tabApps = remember(allApps, settingsState.lockedPackages, searchQuery, currentFilter, filteredApps) {
                    if (currentFilter == selectedFilter) {
                        filteredApps
                    } else {
                        filterAppsForTab(allApps, settingsState.lockedPackages, searchQuery, currentFilter)
                    }
                }
                val tabListState = listStates.getValue(currentFilter)
                when (currentDisplayState) {
                    ListDisplayState.LOADING -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = headerReserveDp, bottom = bottomPillReserveDp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = iosPalette.vaultLockAccent)
                        }
                    }
                    ListDisplayState.EMPTY -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    top = if (isSearchingQuery) compactSearchReserveDp else headerReserveDp,
                                    start = 24.dp,
                                    end = 24.dp,
                                    bottom = bottomPillReserveDp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = iosPalette.vaultSecondaryText,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (currentFilter == AppFilter.LOCKED && searchQuery.isBlank()) {
                                        "No locked apps yet"
                                    } else {
                                        "No matching apps found"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = iosPalette.vaultPrimaryText
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (currentFilter == AppFilter.LOCKED && searchQuery.isBlank()) {
                                        "Slide any app right to protect it with your ${settingsState.lockMethod.title}."
                                    } else {
                                        "Try a different app name or switch filters."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = iosPalette.vaultSecondaryText
                                )
                                if (searchQuery.isNotEmpty() || currentFilter != AppFilter.ALL) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TextButton(
                                        onClick = {
                                            searchQuery = ""
                                            selectedFilter = AppFilter.ALL
                                        }
                                    ) {
                                        Text(
                                            text = "Show all apps",
                                            color = iosPalette.vaultLockAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ListDisplayState.ITEMS -> {
                        val searchClipTopPx = with(density) { (compactSearchReserveDp + 4.dp).toPx() }
                        val searchClipPath = remember { Path() }

                        LazyColumn(
                            state = tabListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    if (isSearchingQuery) {
                                        searchClipPath.reset()
                                        searchClipPath.addRoundRect(
                                            RoundRect(
                                                left = 0f,
                                                top = searchClipTopPx,
                                                right = size.width,
                                                bottom = size.height,
                                                cornerRadius = CornerRadius.Zero
                                            )
                                        )
                                        clipPath(searchClipPath) {
                                            this@drawWithContent.drawContent()
                                        }
                                    } else {
                                        drawContent()
                                    }
                                },
                            contentPadding = PaddingValues(
                                top = if (isSearchingQuery) compactSearchReserveDp + 10.dp else headerReserveDp + 14.dp,
                                bottom = bottomPillReserveDp
                            )
                        ) {
                            itemsIndexed(
                                items = tabApps,
                                key = { _, item -> item.packageName }
                            ) { idx, app ->
                                AppLockGlassRow(
                                    app = app,
                                    showDivider = idx < tabApps.lastIndex,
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

        // Layer 2: Floating Tactile Header Chrome (zero per-frame blur overhead)
        // Scrolling down smoothly hides "Vesper" + Settings AND the reactive Status pill,
        // pinning only the Search bar cleanly at the top.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { headerHeightPx = it.height }
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    // Top Row: "Vesper" + Settings pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { topRowHeightPx = it.height }
                            .graphicsLayer {
                                val h = headerProgress.value
                                val collapse = effectiveCollapseProvider()
                                val scrollFade = (1f - collapse * 1.85f).coerceIn(0f, 1f)
                                alpha = h * scrollFade
                                translationY = tierShiftPx * (1f - h) - (with(density) { 24.dp.toPx() } * collapse)
                                val s = (0.945f + 0.055f * h) * (1f - 0.04f * collapse)
                                scaleX = s
                                scaleY = s
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Vesper",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFFF3F6FA),
                            modifier = Modifier.padding(start = 6.dp)
                        )
                        ProvideVitroBackdrop(vitroBackdrop) {
                            val settingsBtnSpec = remember(settingsState.glassStyle, iosPalette) {
                                if (settingsState.glassStyle == GlassStyle.FULL_GLASSY) {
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
                            LiquidGlassPillButton(
                                onClick = onOpenSettings,
                                enabled = !isTopChromeCollapsed,
                                specOverride = settingsBtnSpec,
                                drawInvalidator = {
                                    effectiveCollapseProvider()
                                    headerProgress.value
                                },
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 21.dp,
                                tone = GlassTone.STANDARD,
                                accessibilityLabel = "Settings",
                                contentColor = iosPalette.vaultPrimaryText
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Dynamic Status Header Pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val st = statusProgress.value
                                val collapse = effectiveCollapseProvider()
                                val scrollFade = (1f - collapse * 1.85f).coerceIn(0f, 1f)
                                alpha = st * scrollFade
                                translationY = topRowTravelPx + tierShiftPx * (1f - st) - (with(density) { 26.dp.toPx() } * collapse)
                                val s = (0.955f + 0.045f * st) * (1f - 0.04f * collapse)
                                scaleX = s
                                scaleY = s
                            }
                    ) {
                        AnimatedContent(
                            targetState = permissionsState.isCoreReady,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                            label = "protectionBanner",
                            modifier = Modifier.onSizeChanged { statusHeightPx = it.height }
                        ) { ready ->
                            if (!ready) {
                                LiquidGlassSurface(
                                    cornerRadius = 24.dp,
                                    tone = GlassTone.DANGER,
                                    useLiveBackdrop = false,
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
                                                color = iosPalette.vaultPrimaryText
                                            )
                                            Text(
                                                text = if (!permissionsState.hasUsageAccess) {
                                                    "Grant Usage access to detect app launches"
                                                } else {
                                                    "Allow Display over other apps to show lock"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = iosPalette.vaultSecondaryText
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
                                            enabled = !isTopChromeCollapsed,
                                            useLiveBackdrop = false,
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
                                val lockedCount = settingsState.lockedPackages.size
                                val hasLockedApps = lockedCount > 0
                                val pillShape = remember { RoundedCornerShape(22.dp) }
                                val pillBorderColor = if (hasLockedApps) {
                                    iosPalette.vaultStatusArmedBorder
                                } else {
                                    iosPalette.vaultCardBorder
                                }
                                val pillBackground = if (hasLockedApps) {
                                    iosPalette.vaultStatusArmedBg
                                } else {
                                    iosPalette.vaultCardSurface
                                }
                                val statusText = if (hasLockedApps) {
                                    val countLabel = if (lockedCount == 1) "1 app locked" else "$lockedCount apps locked"
                                    "$countLabel · Re-lock: ${settingsState.relockTimeout.label}"
                                } else {
                                    "Vault Open · Slide an app to lock"
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(pillShape)
                                        .background(pillBackground)
                                        .border(1.dp, pillBorderColor, pillShape)
                                        .clickable(
                                            enabled = !isTopChromeCollapsed,
                                            role = Role.Button,
                                            onClick = onOpenSettings
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (hasLockedApps) Icons.Rounded.Shield else Icons.Outlined.Shield,
                                            contentDescription = null,
                                            tint = if (hasLockedApps) iosPalette.vaultLockAccent else iosPalette.vaultSecondaryText,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (hasLockedApps) {
                                                iosPalette.vaultPrimaryText.copy(alpha = 0.92f)
                                            } else {
                                                iosPalette.vaultSecondaryText
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Adaptive glass capsule for the Search bar matching the selected GlassStyle:
                    // - FULL_GLASSY: pure transparent optical refraction & diffusion (full color when idle)
                    // - BLURRED_FROST: soft 24.dp frosted backdrop blur matching the bottom dock
                    val searchSpecOverride = remember(isSearchingQuery, settingsState.glassStyle, iosPalette) {
                        if (settingsState.glassStyle == GlassStyle.BLURRED_FROST) {
                            VitroGlassSpec(
                                blurRadius = 24.dp,
                                refractionHeight = 0.dp,
                                refractionAmount = 0.dp,
                                dispersion = 0f,
                                tint = if (isSearchingQuery) {
                                    Color(0xFF15171C).copy(alpha = 0.86f)
                                } else {
                                    iosPalette.vaultDockTint
                                },
                                highlightIntensity = 0.9f,
                                shadowOpacity = 0f,
                                fallbackScrimColor = iosPalette.vaultDockFallbackScrim,
                            )
                        } else if (isSearchingQuery) {
                            VitroGlassSpec.Clear.copy(
                                blurRadius = 4.dp,
                                refractionHeight = 12.dp,
                                refractionAmount = 22.dp,
                                saturation = 0.2f,
                                dispersion = 0f,
                                brightness = 0.10f,
                                darkFraction = 0.84f,
                                dimming = 0.52f,
                                tint = Color.Unspecified,
                                highlightIntensity = 1.15f,
                            )
                        } else {
                            VitroGlassSpec.Clear.copy(
                                blurRadius = 1.8.dp,
                                refractionHeight = 13.dp,
                                refractionAmount = 26.dp,
                                dispersion = 0.055f,
                                saturation = 1.15f,
                                brightness = 0.14f,
                                darkFraction = 0.80f,
                                tint = Color.Unspecified,
                                highlightIntensity = 1.20f,
                            )
                        }
                    }
                    ProvideVitroBackdrop(vitroBackdrop) {
                        LiquidGlassSurface(
                            cornerRadius = 25.dp,
                            tone = GlassTone.PROMINENT,
                            specOverride = searchSpecOverride,
                            drawInvalidator = {
                                effectiveCollapseProvider()
                                searchProgress.value
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .graphicsLayer {
                                    val sp = searchProgress.value
                                    val collapse = effectiveCollapseProvider()
                                    val restOffset = searchTravelPx * (1f - collapse)
                                    if (sp < 1f) {
                                        alpha = sp
                                        translationY = restOffset + tierShiftPx * (1f - sp)
                                        val s = 0.955f + 0.045f * sp
                                        scaleX = s
                                        scaleY = s
                                    } else {
                                        alpha = 1f
                                        translationY = restOffset
                                        scaleX = 1f
                                        scaleY = 1f
                                    }
                                }
                                .clickable(
                                    interactionSource = searchBoxInteractionSource,
                                    indication = null
                                ) {
                                    searchFocusRequester.requestFocus()
                                    keyboardController?.show()
                                    if (searchQuery.isEmpty() &&
                                        (activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0)
                                    ) {
                                        scrollToTopForSearchToken++
                                    }
                                }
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
                                    tint = Color(0xFF9EA7B3),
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
                                            color = Color(0xFF9EA7B3)
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = Color(0xFFF3F6FA)
                                        ),
                                        cursorBrush = SolidColor(Color(0xFFD6E2F0)),
                                        interactionSource = searchInteractionSource,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                            .focusRequester(searchFocusRequester)
                                            .onFocusChanged { isSearchFocused = it.isFocused }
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
                                            tint = Color(0xFF9EA7B3),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Reserve full expanded height so headerHeightPx measures the resting stack cleanly
                    Spacer(
                        modifier = Modifier.height(
                            with(density) { searchTravelPx.toDp() } + 48.dp
                        )
                    )
                }
            }
        }

        // Layer 3: Floating Bottom Dock with real-time API 31+ backdrop blur + #16161A 68% tint,
        // vertical specular glass rim (22% -> 6% -> 12%), ambient shadow, and sliding active pill.
        ProvideVitroBackdrop(vitroBackdrop) {
            val lockedCount = settingsState.lockedPackages.size
            val filterItems = remember(lockedCount) {
                listOf(
                    AppFilter.ALL to AppFilter.ALL.label,
                    AppFilter.LOCKED to if (lockedCount > 0) "Locked ($lockedCount)" else AppFilter.LOCKED.label,
                    AppFilter.SYSTEM to AppFilter.SYSTEM.label,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .graphicsLayer {
                        val fp = filterProgress.value
                        if (fp < 1f) {
                            alpha = fp
                            translationY = tierShiftPx * (1f - fp)
                        } else {
                            alpha = 1f
                            translationY = 0f
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                FloatingVaultDock(
                    items = filterItems,
                    selected = selectedFilter,
                    onSelected = { selectedFilter = it },
                    height = 44.dp,
                    glassStyle = settingsState.glassStyle,
                    drawInvalidator = { filterProgress.value },
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth()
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
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    val currentIsLocked by rememberUpdatedState(app.isLocked)
    val currentOnToggle by rememberUpdatedState(onToggle)

    val latchThresholdPx = with(density) { 52.dp.toPx() }
    val maxTravelPx = with(density) { 76.dp.toPx() }
    val hysteresisPx = with(density) { 6.dp.toPx() }
    val dragOffset = remember(app.packageName) { Animatable(0f) }
    var isThresholdLatched by remember(app.packageName) { mutableStateOf(false) }
    var isDraggingRow by remember(app.packageName) { mutableStateOf(false) }
    var isTouchingRow by remember(app.packageName) { mutableStateOf(false) }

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clipToBounds()
                .then(
                    if (isDraggingRow) {
                        Modifier.drawBehind {
                            val dx = dragOffset.value
                            if (dx > 0.5f) {
                                drawRect(
                                    color = iosPalette.vaultSlideTrack,
                                    topLeft = Offset.Zero,
                                    size = Size(dx + 24f, size.height)
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .pointerInput(app.packageName) {
                    var rawDragX = 0f
                    var crossed = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            rawDragX = 0f
                            crossed = false
                            isThresholdLatched = false
                            isTouchingRow = true
                            isDraggingRow = true
                        },
                        onDragEnd = {
                            if (crossed) {
                                currentOnToggle(!currentIsLocked)
                            }
                            crossed = false
                            rawDragX = 0f
                            isThresholdLatched = false
                            isTouchingRow = false
                            coroutineScope.launch {
                                dragOffset.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f)
                                )
                                if (!isTouchingRow && dragOffset.value < 0.5f) {
                                    isDraggingRow = false
                                }
                            }
                        },
                        onDragCancel = {
                            crossed = false
                            rawDragX = 0f
                            isThresholdLatched = false
                            isTouchingRow = false
                            coroutineScope.launch {
                                dragOffset.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f)
                                )
                                if (!isTouchingRow && dragOffset.value < 0.5f) {
                                    isDraggingRow = false
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rawDragX = (rawDragX + dragAmount).coerceAtLeast(0f)
                            val damped = if (rawDragX <= latchThresholdPx) {
                                rawDragX
                            } else {
                                val extra = rawDragX - latchThresholdPx
                                val cap = (maxTravelPx - latchThresholdPx).coerceAtLeast(1f)
                                latchThresholdPx + cap * (extra / (extra + cap * 1.35f))
                            }
                            if (!crossed && damped >= latchThresholdPx) {
                                crossed = true
                                isThresholdLatched = true
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                } else {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            } else if (crossed && damped < (latchThresholdPx - hysteresisPx)) {
                                crossed = false
                                isThresholdLatched = false
                            }
                            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragOffset.snapTo(damped)
                            }
                        }
                    )
                }
        ) {
            if (isDraggingRow) {
                val detentScale by animateFloatAsState(
                    targetValue = if (isThresholdLatched) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
                    label = "magneticDetentScale"
                )
                val detentLatchProgress by animateFloatAsState(
                    targetValue = if (isThresholdLatched) 1f else 0f,
                    animationSpec = tween(durationMillis = 190),
                    label = "magneticDetentLatch"
                )
                // Recessed left track bare minimal cream lock icon (no circle, no gold accent)
                val creamLockColor = Color(0xFFEFE4D0)
                val slideInPx = with(density) { 10.dp.toPx() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp)
                        .size(22.dp)
                        .graphicsLayer {
                            val dx = dragOffset.value
                            val reveal = (dx / latchThresholdPx).coerceIn(0f, 1f)
                            alpha = ((dx - 4f) / 14f).coerceIn(0f, 1f)
                            translationX = -slideInPx * (1f - reveal)
                            val baseScale = 0.86f + 0.14f * reveal
                            scaleX = baseScale * detentScale
                            scaleY = baseScale * detentScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MinimalLockIcon(
                        colorProvider = {
                            creamLockColor.copy(alpha = 0.50f + 0.50f * detentLatchProgress)
                        },
                        latchProgressProvider = {
                            if (!app.isLocked) detentLatchProgress else (1f - detentLatchProgress)
                        },
                        strokeWidth = 1.6.dp,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Sliding foreground row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .then(
                        if (isDraggingRow) {
                            Modifier.graphicsLayer {
                                translationX = dragOffset.value
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (isDraggingRow || app.isLocked) {
                            Modifier.drawBehind {
                                if (isDraggingRow && dragOffset.value > 0.5f) {
                                    drawRect(color = iosPalette.vaultCanvas)
                                }
                                if (app.isLocked) {
                                    val barW = 2.dp.toPx()
                                    val insetY = 12.dp.toPx()
                                    val barH = (size.height - insetY * 2f).coerceAtLeast(8f)
                                    drawRoundRect(
                                        color = iosPalette.vaultLockAccent,
                                        topLeft = Offset(0f, insetY),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                                    )
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (app.isLocked) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    } else {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onToggle(false)
                                }
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    contentDescription = null,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    ),
                    color = iosPalette.vaultPrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (app.isLocked) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(iosPalette.vaultLockGlowFill)
                            .border(0.85.dp, iosPalette.vaultLockGlowBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        MinimalLockIcon(
                            colorProvider = { iosPalette.vaultLockAccent },
                            latchProgressProvider = { 1f },
                            strokeWidth = 1.45.dp,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
        if (showDivider) {
            val connectStart = 310f + rowIndex * 45f
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.06f),
                thickness = 0.5.dp,
                modifier = Modifier
                    .padding(start = 68.dp, end = 16.dp)
                    .then(
                        if (shouldAnimateRow) {
                            Modifier.graphicsLayer {
                                val rawConnect = ((clockMsProvider() - connectStart) / 240f).coerceIn(0f, 1f)
                                val cp = AppleConnectEase.transform(rawConnect)
                                alpha = cp
                                scaleX = 0.25f + 0.75f * cp
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}
