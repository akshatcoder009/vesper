package com.kio.vesper.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kio.vesper.data.GlassStyle
import com.kio.vesper.ui.theme.ContinuousRoundedShape
import com.kio.vesper.ui.theme.LocalReducedMotion
import com.kio.vesper.ui.theme.LocalVesperIosPalette
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GlassTone {
    STANDARD,
    PROMINENT,
    ACCENT,
    DANGER,
    SHEET_BACKING
}

private fun GlassTone.toVitroSpec(errorColor: Color): VitroGlassSpec = when (this) {
    GlassTone.STANDARD -> VitroGlassSpec.Clear
    GlassTone.PROMINENT -> VitroGlassSpec.Prominent
    GlassTone.ACCENT -> VitroGlassSpec.Regular.tint(Color(0xFFD4B483).copy(alpha = 0.22f))
    GlassTone.DANGER -> VitroGlassSpec.Regular.tint(errorColor.copy(alpha = 0.24f))
    GlassTone.SHEET_BACKING -> VitroGlassSpec.Regular.dimmed(0.55f)
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    tone: GlassTone = GlassTone.STANDARD,
    isPressed: Boolean = false,
    tiltShift: Float = 0f,
    useLiveBackdrop: Boolean = true,
    specOverride: VitroGlassSpec? = null,
    drawInvalidator: () -> Unit = {},
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit
) {
    val glowAlphaState = if (isPressed) {
        animateFloatAsState(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180),
            label = "glassTapGlow"
        )
    } else {
        null
    }
    LiquidGlassSurfaceInternal(
        modifier = modifier,
        cornerRadius = cornerRadius,
        tone = tone,
        glowAlphaState = glowAlphaState,
        tiltShift = tiltShift,
        useLiveBackdrop = useLiveBackdrop,
        specOverride = specOverride,
        drawInvalidator = drawInvalidator,
        contentColor = contentColor,
        content = content
    )
}

@Composable
private fun LiquidGlassSurfaceInternal(
    modifier: Modifier = Modifier,
    cornerRadius: Dp,
    tone: GlassTone,
    glowAlphaState: State<Float>?,
    tiltShift: Float,
    useLiveBackdrop: Boolean,
    specOverride: VitroGlassSpec? = null,
    drawInvalidator: () -> Unit = {},
    contentColor: Color,
    content: @Composable BoxScope.() -> Unit
) {
    val hasBackdrop = useLiveBackdrop && LocalVitroBackdrop.current != null && tone != GlassTone.SHEET_BACKING
    val errorColor = MaterialTheme.colorScheme.error

    if (hasBackdrop) {
        VitroRealGlassBox(
            modifier = modifier,
            cornerRadius = cornerRadius,
            spec = specOverride ?: tone.toVitroSpec(errorColor),
            pressProgressProvider = { glowAlphaState?.value ?: 0f },
            drawInvalidator = drawInvalidator,
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
        return
    }

    val shape = remember(cornerRadius) { ContinuousRoundedShape(cornerRadius) }

    val bodyTintTop = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.095f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.145f)
            GlassTone.ACCENT -> Color(0xFFD4B483).copy(alpha = 0.22f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.24f)
            GlassTone.SHEET_BACKING -> Color(0xFF15171C).copy(alpha = 0.95f)
        }
    }

    val bodyTintMid = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.072f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.118f)
            GlassTone.ACCENT -> Color(0xFFC2A06E).copy(alpha = 0.175f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.175f)
            GlassTone.SHEET_BACKING -> Color(0xFF101216).copy(alpha = 0.96f)
        }
    }

    val bodyTintBottom = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.048f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.082f)
            GlassTone.ACCENT -> Color(0xFFA8895C).copy(alpha = 0.13f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.12f)
            GlassTone.SHEET_BACKING -> Color(0xFF0A0B0D).copy(alpha = 0.97f)
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val radiusPx = cornerRadius.toPx()
                val cr = CornerRadius(radiusPx, radiusPx)
                val strokePx = 0.9.dp.toPx()

                val bodyBrush = Brush.verticalGradient(
                    0f to bodyTintTop,
                    0.45f to bodyTintMid,
                    1f to bodyTintBottom
                )

                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.09f),
                        Color.White.copy(alpha = 0.04f),
                        Color(0xFFD4B483).copy(alpha = 0.18f)
                    ),
                    start = Offset(tiltShift, 0f),
                    end = Offset(size.width + tiltShift, size.height)
                )

                val tapGlowBrush = if (glowAlphaState != null) {
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF2F0EC).copy(alpha = 0.22f),
                            Color(0xFFD4B483).copy(alpha = 0.09f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.68f
                    )
                } else {
                    null
                }

                onDrawBehind {
                    drawRoundRect(brush = bodyBrush, cornerRadius = cr)

                    if (glowAlphaState != null && tapGlowBrush != null) {
                        val gAlpha = glowAlphaState.value
                        if (gAlpha > 0.01f) {
                            drawRoundRect(
                                brush = tapGlowBrush,
                                alpha = gAlpha,
                                cornerRadius = cr
                            )
                        }
                    }

                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(
                            (size.width - strokePx).coerceAtLeast(0f),
                            (size.height - strokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = cr,
                        style = Stroke(width = strokePx)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 32.dp,
    tone: GlassTone = GlassTone.STANDARD,
    enabled: Boolean = true,
    elasticity: Float = 0.10f,
    triggerOnTouchDown: Boolean = false,
    useLiveBackdrop: Boolean = true,
    specOverride: VitroGlassSpec? = null,
    drawInvalidator: () -> Unit = {},
    accessibilityLabel: String? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnClick by rememberUpdatedState(onClick)

    val touchDownPressed = remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val interactionPressed by interactionSource.collectIsPressedAsState()
    val isPressed = if (triggerOnTouchDown) touchDownPressed.value else interactionPressed

    val pressAnimState = animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 60)
        } else if (isPressed) {
            spring(dampingRatio = 0.72f, stiffness = 820f)
        } else {
            spring(dampingRatio = 0.56f, stiffness = 360f)
        },
        label = "liquidPillPress"
    )

    val interactionModifier = if (triggerOnTouchDown) {
        Modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (currentEnabled) {
                        touchDownPressed.value = true
                        currentOnClick()
                    }
                    waitForUpOrCancellation()
                    touchDownPressed.value = false
                }
            }
            .semantics {
                role = Role.Button
                if (!currentEnabled) disabled()
                if (accessibilityLabel != null) {
                    contentDescription = accessibilityLabel
                }
                onClick {
                    if (currentEnabled) {
                        currentOnClick()
                        true
                    } else {
                        false
                    }
                }
            }
    } else {
        Modifier
            .clip(ContinuousRoundedShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                if (accessibilityLabel != null) {
                    contentDescription = accessibilityLabel
                }
            }
    }

    LiquidGlassSurfaceInternal(
        cornerRadius = cornerRadius,
        tone = tone,
        glowAlphaState = pressAnimState,
        tiltShift = 0f,
        useLiveBackdrop = useLiveBackdrop,
        specOverride = specOverride,
        drawInvalidator = drawInvalidator,
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .graphicsLayer {
                if (!reducedMotion) {
                    val p = pressAnimState.value
                    // Vitro-style gentle swell on interactive glass pills (subtle negative scale on touchDown pads)
                    val delta = if (triggerOnTouchDown) -elasticity * 0.45f * p else elasticity * 0.36f * p
                    scaleX = 1f + delta
                    scaleY = 1f + delta
                }
            }
            .then(interactionModifier),
        content = content
    )
}

/**
 * Classic iOS / Glasmio-style Liquid Glass segmented pill control with a spring-animated
 * sliding glass lens across a single unified glass capsule.
 */
@Composable
fun <T> IosSegmentedGlassPill(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    trackSpec: VitroGlassSpec? = null,
    lensSpec: VitroGlassSpec? = null,
) {
    if (items.isEmpty()) return
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    val animatedIndexState = animateFloatAsState(
        targetValue = if (isDragging) dragFraction else selectedIndex.toFloat(),
        animationSpec = if (reducedMotion || isDragging) {
            tween(durationMillis = 40)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 440f)
        },
        label = "iosSegmentedPillSlide"
    )
    val pressScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "iosSegmentedPillLift"
    )

    LiquidGlassSurface(
        cornerRadius = height / 2f,
        tone = GlassTone.STANDARD,
        specOverride = trackSpec,
        modifier = modifier
            .height(height)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .pointerInput(items.size) {
                    val count = items.size.coerceAtLeast(1)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val slotW = size.width.toFloat() / count
                            dragFraction = ((offset.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = dragFraction.roundToInt().coerceIn(0, count - 1)
                            if (targetIdx != selectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelected(items[targetIdx].first)
                            }
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val slotW = size.width.toFloat() / count
                            dragFraction = ((change.position.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        }
                    )
                }
        ) {
            val count = items.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
            val pillHeight = (height - 6.dp).coerceAtLeast(24.dp)

            // Sliding Liquid Glass lens pill
            VitroRealGlassBox(
                cornerRadius = pillHeight / 2f,
                spec = lensSpec ?: VitroGlassSpec.Prominent.copy(
                    blurRadius = 2.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                    tint = Color.White.copy(alpha = 0.16f),
                    highlightIntensity = 1.25f,
                    shadowOpacity = 0.22f,
                    shadowOffset = 3.dp,
                ),
                pressProgressProvider = { if (isDragging) 0.85f else 0f },
                drawInvalidator = {
                    animatedIndexState.value
                    pressScaleState.value
                },
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndexState.value * slotWidthPx
                        val s = pressScaleState.value
                        scaleX = s
                        scaleY = s
                    }
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, (itemKey, label) ->
                    val isItemSelected = index == selectedIndex
                    val textAlpha = if (isItemSelected) 1f else 0.72f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(
                                selected = isItemSelected,
                                role = Role.Tab,
                                onClick = {
                                    if (!isItemSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelected(itemKey)
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = if (height <= 40.dp) 12.5.sp else 13.5.sp
                            ),
                            fontWeight = if (isItemSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating Tactile Vault segmented dock supporting both user-selectable glass modes:
 * - [GlassStyle.FULL_GLASSY]: Optical crystal refraction & diffusion tuned monochrome
 *   (`saturation = 0.03f, dispersion = 0f`) so text/luminance refract cleanly without
 *   colored app-icon bleed, paired with a refracting monochrome lens active pill.
 * - [GlassStyle.BLURRED_FROST]: Soft `24.dp` frosted backdrop blur with `#15171C` @ 72% tint,
 *   `1.dp` vertical specular rim, and `#F2F0EC` @ 12% sliding active pill (falling back to
 *   `rgba(21, 23, 28, 0.92)` on API < 31).
 */
@Composable
fun <T> FloatingVaultDock(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    glassStyle: GlassStyle = GlassStyle.FULL_GLASSY,
    drawInvalidator: () -> Unit = {},
) {
    if (items.isEmpty()) return
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalVesperIosPalette.current
    val haptics = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    val animatedIndexState = animateFloatAsState(
        targetValue = if (isDragging) dragFraction else selectedIndex.toFloat(),
        animationSpec = if (reducedMotion || isDragging) {
            tween(durationMillis = 40)
        } else {
            spring(dampingRatio = 0.80f, stiffness = 330f)
        },
        label = "vaultDockTabSlide"
    )
    val pressScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
        label = "vaultDockLift"
    )

    val isFullGlassy = glassStyle == GlassStyle.FULL_GLASSY
    val dockSpec = remember(palette, isFullGlassy) {
        if (isFullGlassy) {
            VitroGlassSpec.Clear.copy(
                blurRadius = 1.8.dp,
                refractionHeight = 12.dp,
                refractionAmount = 24.dp,
                dispersion = 0f,
                saturation = 0f,
                brightness = 0.10f,
                darkFraction = 0.85f,
                tint = Color.Unspecified,
                highlightIntensity = 1.20f,
                shadowOpacity = 0f,
                fallbackScrimColor = palette.vaultDockFallbackScrim,
            )
        } else {
            VitroGlassSpec(
                blurRadius = 24.dp,
                refractionHeight = 0.dp,
                refractionAmount = 0.dp,
                dispersion = 0f,
                saturation = 1f,
                brightness = 0f,
                darkFraction = 0.92f,
                tint = palette.vaultDockTint,
                highlightIntensity = 0.9f,
                shadowOpacity = 0f,
                fallbackScrimColor = palette.vaultDockFallbackScrim,
            )
        }
    }
    val dockBorderColors = remember {
        listOf(
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.12f),
        )
    }
    val glassyLensSpec = remember(palette) {
        VitroGlassSpec.Clear.copy(
            blurRadius = 1.4.dp,
            refractionHeight = 8.dp,
            refractionAmount = 16.dp,
            dispersion = 0f,
            saturation = 0f,
            brightness = 0.14f,
            darkFraction = 0.80f,
            tint = Color.White.copy(alpha = 0.05f),
            highlightIntensity = 1.25f,
            shadowOpacity = 0.14f,
            shadowOffset = 2.dp,
            fallbackScrimColor = palette.vaultDockActiveTab,
        )
    }

    VitroRealGlassBox(
        cornerRadius = height / 2f,
        spec = dockSpec,
        pressProgressProvider = { if (isDragging) 0.5f else 0f },
        drawInvalidator = drawInvalidator,
        borderWidth = 1.dp,
        verticalRimColors = dockBorderColors,
        shadowElevation = 12.dp,
        modifier = modifier.height(height)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .pointerInput(items.size) {
                    val count = items.size.coerceAtLeast(1)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val slotW = size.width.toFloat() / count
                            dragFraction = ((offset.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = dragFraction.roundToInt().coerceIn(0, count - 1)
                            if (targetIdx != selectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelected(items[targetIdx].first)
                            }
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val slotW = size.width.toFloat() / count
                            dragFraction = ((change.position.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        }
                    )
                }
        ) {
            val count = items.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
            val activePillColor = palette.vaultDockActiveTab
            val lensHeight = (height - 8.dp).coerceAtLeast(24.dp)

            if (isFullGlassy) {
                VitroRealGlassBox(
                    cornerRadius = lensHeight / 2f,
                    spec = glassyLensSpec,
                    pressProgressProvider = { if (isDragging) 0.85f else 0f },
                    drawInvalidator = {
                        drawInvalidator()
                        animatedIndexState.value
                        pressScaleState.value
                    },
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = animatedIndexState.value * slotWidthPx
                            val s = pressScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                ) {}
            } else {
                // Smooth horizontal sliding raised inner pill (#F2F0EC @ 12% alpha)
                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = animatedIndexState.value * slotWidthPx
                            val s = pressScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                        .drawWithCache {
                            val cr = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                            val stroke = 0.75.dp.toPx()
                            val strokeStyle = Stroke(width = stroke)
                            val rimBrush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.04f)
                                )
                            )
                            val rimOffset = Offset(stroke * 0.5f, stroke * 0.5f)
                            val rimSize = Size(
                                (size.width - stroke).coerceAtLeast(0f),
                                (size.height - stroke).coerceAtLeast(0f)
                            )
                            onDrawBehind {
                                drawRoundRect(
                                    color = activePillColor,
                                    cornerRadius = cr
                                )
                                drawRoundRect(
                                    brush = rimBrush,
                                    topLeft = rimOffset,
                                    size = rimSize,
                                    cornerRadius = cr,
                                    style = strokeStyle
                                )
                            }
                        }
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, (itemKey, label) ->
                    val isItemSelected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(
                                selected = isItemSelected,
                                role = Role.Tab,
                                onClick = {
                                    if (!isItemSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelected(itemKey)
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            fontWeight = if (isItemSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isItemSelected) {
                                Color.White
                            } else if (isFullGlassy) {
                                Color.White.copy(alpha = 0.65f)
                            } else {
                                palette.vaultSecondaryText
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Glasmio / iOS 27-proportioned Liquid Glass switch (`56dp × 31dp`) with iOS green active
 * tint, glossy capsule thumb, and spring motion.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    showLockIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val iosPalette = LocalVesperIosPalette.current

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 80)
        } else {
            spring(dampingRatio = 0.74f, stiffness = 340f)
        },
        label = "liquidSwitchThumb"
    )

    val trackTint by animateColorAsState(
        targetValue = if (checked) {
            iosPalette.iosGreen.copy(alpha = 0.92f)
        } else {
            Color.White.copy(alpha = 0.14f)
        },
        animationSpec = tween(220),
        label = "liquidSwitchTrack"
    )

    val rimColor = if (checked) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.20f)
    }

    val toggleModifier = if (onCheckedChange != null) {
        Modifier
            .defaultMinSize(minHeight = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(toggleModifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(31.dp)
                .clip(CircleShape)
                .drawWithCache {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    val strokePx = 0.9.dp.toPx()
                    onDrawBehind {
                        drawRoundRect(color = trackTint, cornerRadius = cr)
                        drawRoundRect(
                            color = rimColor,
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = cr,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
                .padding(horizontal = 2.5.dp, vertical = 2.5.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val travelPx = with(LocalDensity.current) { 21.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((thumbProgress * travelPx).roundToInt(), 0) }
                    .width(30.dp)
                    .height(26.dp)
                    .graphicsLayer {
                        if (!reducedMotion) {
                            // Subtle iOS 27 spring stretch mid-flight
                            val mid = (1f - abs(thumbProgress * 2f - 1f)).coerceIn(0f, 1f)
                            scaleX = 1f + 0.08f * mid
                            scaleY = 1f + 0.04f * mid
                        }
                    }
                    .clip(CircleShape)
                    .drawWithCache {
                        val gloss = Brush.verticalGradient(
                            colors = listOf(Color(0xFFF2F0EC), Color(0xFFE3DFD7))
                        )
                        onDrawBehind {
                            drawRoundRect(
                                brush = gloss,
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (showLockIcon && checked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color(0xFF0E1D13),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * Minimal architectural padlock drawn with uniform precision strokes (no solid blob
 * or cartoon keyhole). [latchProgressProvider] smoothly lowers the shackle from open
 * (`0f`) to locked (`1f`) cleanly inside Canvas with zero recomposition.
 */
@Composable
fun MinimalLockIcon(
    colorProvider: () -> Color,
    latchProgressProvider: () -> Float = { 1f },
    strokeWidth: Dp = 1.55.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val p = latchProgressProvider().coerceIn(0f, 1f)
        val tint = colorProvider()
        val sw = strokeWidth.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val bodyW = size.width * 0.68f
        val bodyH = size.height * 0.45f
        val bodyLeft = (size.width - bodyW) * 0.5f
        val bodyTop = size.height * 0.47f
        val bodyR = size.minDimension * 0.14f

        drawRoundRect(
            color = tint,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyR, bodyR),
            style = stroke
        )

        val pinX = size.width * 0.5f
        val pinTop = bodyTop + bodyH * 0.36f
        val pinBottom = bodyTop + bodyH * 0.64f
        drawLine(
            color = tint,
            start = Offset(pinX, pinTop),
            end = Offset(pinX, pinBottom),
            strokeWidth = sw * 0.90f,
            cap = StrokeCap.Round
        )

        val shackleW = bodyW * 0.56f
        val shackleLeft = (size.width - shackleW) * 0.5f
        val shackleRight = shackleLeft + shackleW
        val archRadius = shackleW * 0.5f
        val archCenterY = bodyTop - size.height * 0.13f
        val lift = (1f - p) * (size.height * 0.15f)

        val shacklePath = Path().apply {
            moveTo(shackleLeft, bodyTop)
            lineTo(shackleLeft, archCenterY)
            arcTo(
                rect = Rect(
                    left = shackleLeft,
                    top = archCenterY - archRadius,
                    right = shackleRight,
                    bottom = archCenterY + archRadius
                ),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(shackleRight, bodyTop - lift)
        }
        drawPath(path = shacklePath, color = tint, style = stroke)
    }
}

/**
 * Glasmio-style iOS grouped inset card with continuous squircle corners and hairline rim.
 */
@Composable
fun IosGroupedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalVesperIosPalette.current
    val shape = remember(cornerRadius) { ContinuousRoundedShape(cornerRadius) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.groupedSurface)
            .drawWithCache {
                val stroke = 0.85.dp.toPx()
                val r = cornerRadius.toPx()
                val cr = CornerRadius(r, r)
                val rim = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.20f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.14f)
                    )
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = rim,
                        topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = cr,
                        style = Stroke(width = stroke)
                    )
                }
            },
        content = content
    )
}

@Composable
fun IosGroupedDivider(
    startIndent: Dp = 56.dp,
    endIndent: Dp = 16.dp,
) {
    val palette = LocalVesperIosPalette.current
    HorizontalDivider(
        color = palette.separator,
        thickness = 0.75.dp,
        modifier = Modifier.padding(start = startIndent, end = endIndent)
    )
}
