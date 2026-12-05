package com.kio.vesper.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kio.vesper.ui.theme.LocalReducedMotion
import kotlin.math.roundToInt

enum class GlassTone {
    STANDARD,
    PROMINENT,
    ACCENT,
    DANGER,
    SHEET_BACKING
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    tone: GlassTone = GlassTone.STANDARD,
    isPressed: Boolean = false,
    tiltShift: Float = 0f,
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
    contentColor: Color,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    val errorColor = MaterialTheme.colorScheme.error
    val bodyTintTop = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.095f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.145f)
            GlassTone.ACCENT -> Color(0xFFD0DCEB).copy(alpha = 0.21f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.22f)
            GlassTone.SHEET_BACKING -> Color(0xFF141820).copy(alpha = 0.94f)
        }
    }

    val bodyTintMid = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.078f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.128f)
            GlassTone.ACCENT -> Color(0xFFB5C3D4).copy(alpha = 0.175f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.165f)
            GlassTone.SHEET_BACKING -> Color(0xFF11151C).copy(alpha = 0.95f)
        }
    }

    val bodyTintBottom = remember(tone, errorColor) {
        when (tone) {
            GlassTone.STANDARD -> Color.White.copy(alpha = 0.050f)
            GlassTone.PROMINENT -> Color.White.copy(alpha = 0.085f)
            GlassTone.ACCENT -> Color(0xFF94A5BA).copy(alpha = 0.13f)
            GlassTone.DANGER -> errorColor.copy(alpha = 0.11f)
            GlassTone.SHEET_BACKING -> Color(0xFF0C0F15).copy(alpha = 0.96f)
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
                    0.42f to bodyTintMid,
                    1f to bodyTintBottom
                )

                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE0E9F5).copy(alpha = 0.12f),
                        Color.White.copy(alpha = 0.20f),
                        Color.White.copy(alpha = 0.06f),
                        Color(0xFFB5C0CD).copy(alpha = 0.11f)
                    ),
                    start = Offset(tiltShift, 0f),
                    end = Offset(size.width + tiltShift, size.height)
                )

                val tapGlowBrush = if (glowAlphaState != null) {
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFEAF1FA).copy(alpha = 0.20f),
                            Color(0xFFD4E0EE).copy(alpha = 0.08f),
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
            tween(durationMillis = 85)
        } else {
            spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.64f)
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
            .clip(RoundedCornerShape(cornerRadius))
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
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                if (!reducedMotion) {
                    val p = pressAnimState.value
                    scaleX = 1f - elasticity * 0.42f * p
                    scaleY = 1f - elasticity * 0.56f * p
                }
            }
            .then(interactionModifier),
        content = content
    )
}

@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    showLockIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 80)
        } else {
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        },
        label = "liquidSwitchThumb"
    )

    val trackTint by animateColorAsState(
        targetValue = if (checked) {
            Color(0xFF9EB5E5).copy(alpha = 0.44f)
        } else {
            Color.White.copy(alpha = 0.10f)
        },
        animationSpec = tween(160),
        label = "liquidSwitchTrack"
    )

    val rimColor = Color.White.copy(alpha = if (checked) 0.36f else 0.20f)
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
        modifier = modifier
            .then(toggleModifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(32.dp)
                .clip(CircleShape)
                .drawWithCache {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    val strokePx = 1.dp.toPx()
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
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val travelPx = with(LocalDensity.current) { 22.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((thumbProgress * travelPx).roundToInt(), 0) }
                    .size(26.dp)
                    .clip(CircleShape)
                    .drawWithCache {
                        val gloss = Brush.verticalGradient(
                            colors = listOf(Color.White, Color(0xFFE3E9F5))
                        )
                        onDrawBehind {
                            drawCircle(brush = gloss)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (showLockIcon && checked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color(0xFF101726),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
