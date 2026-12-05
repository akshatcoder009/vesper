package com.kio.vesper.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kio.vesper.ui.theme.LocalReducedMotion

private val AppleKeypadExpoOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val KeyLadderStarts = floatArrayOf(180f, 254f, 320f, 378f, 428f, 471f, 508f, 540f, 567f, 590f, 610f, 626f)
private val KeyLadderDurs = floatArrayOf(420f, 405f, 390f, 375f, 360f, 345f, 332f, 320f, 310f, 300f, 292f, 285f)

private fun ladderKeyRaw(clockMs: Float, index: Int): Float {
    if (clockMs >= 999f) return 1f
    val i = index.coerceIn(0, KeyLadderStarts.lastIndex)
    return ((clockMs - KeyLadderStarts[i]) / KeyLadderDurs[i]).coerceIn(0f, 1f)
}

@Composable
fun PinLockPad(
    pin: String,
    dotCount: Int,
    onDigitClick: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    isError: Boolean,
    errorTrigger: Int,
    enabled: Boolean = true,
    hapticEnabled: Boolean = true,
    showSubmitButton: Boolean = true,
    submitEnabled: Boolean = pin.length >= 4,
    animateEntrance: Boolean = false,
    entranceClockMsProvider: () -> Float = { 1000f },
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val shakeOffset = remember { Animatable(0f) }
    val keyRisePx = with(density) { 24.dp.toPx() }
    val capsuleRisePx = with(density) { 16.dp.toPx() }
    val runEntrance = animateEntrance && !reducedMotion

    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0 && !reducedMotion) {
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 260
                    (-18f) at 40
                    (18f) at 85
                    (-12f) at 130
                    (12f) at 175
                    (-5f) at 220
                    0f at 260
                }
            )
        }
    }

    Column(
        modifier = modifier.widthIn(max = 340.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiquidPinIndicatorCapsule(
            enteredLength = pin.length,
            totalSlots = dotCount.coerceAtLeast(pin.length.coerceAtLeast(4)),
            isError = isError,
            reducedMotion = reducedMotion,
            modifier = Modifier.graphicsLayer {
                translationX = shakeOffset.value
                val clockMs = entranceClockMsProvider()
                if (runEntrance && clockMs < 999f) {
                    val capsuleP = AppleKeypadExpoOut.transform(((clockMs - 120f) / 310f).coerceIn(0f, 1f))
                    alpha = capsuleP
                    translationY = capsuleRisePx * (1f - capsuleP)
                    val cs = 0.92f + 0.08f * capsuleP
                    scaleX = cs
                    scaleY = cs
                } else {
                    alpha = 1f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                }
            }
        )

        Spacer(modifier = Modifier.height(26.dp))

        val rows = remember {
            listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9')
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEachIndexed { rowIdx, rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
                ) {
                    rowDigits.forEachIndexed { colIdx, digit ->
                        val keyIndex = rowIdx * 3 + colIdx
                        LiquidDigitKey(
                            label = digit.toString(),
                            enabled = enabled,
                            keyModifier = ladderKeyModifier(
                                clockProvider = entranceClockMsProvider,
                                keyIndex = keyIndex,
                                animate = runEntrance,
                                risePx = keyRisePx
                            ),
                            onClick = {
                                if (hapticEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onDigitClick(digit)
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
            ) {
                LiquidGlassPillButton(
                    onClick = {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onBackspace()
                    },
                    modifier = Modifier
                        .size(76.dp)
                        .then(
                            ladderKeyModifier(
                                clockProvider = entranceClockMsProvider,
                                keyIndex = 9,
                                animate = runEntrance,
                                risePx = keyRisePx
                            )
                        ),
                    cornerRadius = 38.dp,
                    tone = GlassTone.ACCENT,
                    enabled = enabled && pin.isNotEmpty(),
                    elasticity = 0.09f,
                    triggerOnTouchDown = true,
                    accessibilityLabel = "Delete last digit",
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }

                LiquidDigitKey(
                    label = "0",
                    enabled = enabled,
                    keyModifier = ladderKeyModifier(
                        clockProvider = entranceClockMsProvider,
                        keyIndex = 10,
                        animate = runEntrance,
                        risePx = keyRisePx
                    ),
                    onClick = {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onDigitClick('0')
                    }
                )

                if (showSubmitButton) {
                    LiquidGlassPillButton(
                        onClick = {
                            if (hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onSubmit()
                        },
                        modifier = Modifier
                            .size(76.dp)
                            .then(
                                ladderKeyModifier(
                                    clockProvider = entranceClockMsProvider,
                                    keyIndex = 11,
                                    animate = runEntrance,
                                    risePx = keyRisePx
                                )
                            ),
                        cornerRadius = 38.dp,
                        tone = if (submitEnabled) GlassTone.ACCENT else GlassTone.STANDARD,
                        enabled = enabled && submitEnabled,
                        elasticity = 0.09f,
                        triggerOnTouchDown = true,
                        accessibilityLabel = "Confirm PIN",
                        contentColor = if (submitEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(76.dp))
                }
            }
        }
    }
}

private fun ladderKeyModifier(
    clockProvider: () -> Float,
    keyIndex: Int,
    animate: Boolean,
    risePx: Float
): Modifier {
    if (!animate) return Modifier
    return Modifier.graphicsLayer {
        val clockMs = clockProvider()
        if (clockMs < 999f) {
            val raw = ladderKeyRaw(clockMs, keyIndex)
            val eased = AppleKeypadExpoOut.transform(raw)
            alpha = (raw / 0.62f).coerceIn(0f, 1f)
            translationY = risePx * (1f - eased)
            val ks = 0.86f + 0.14f * eased
            scaleX = ks
            scaleY = ks
        } else {
            alpha = 1f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        }
    }
}

@Composable
private fun LiquidDigitKey(
    label: String,
    enabled: Boolean,
    keyModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    LiquidGlassPillButton(
        onClick = onClick,
        modifier = Modifier
            .size(76.dp)
            .then(keyModifier),
        cornerRadius = 38.dp,
        tone = GlassTone.PROMINENT,
        enabled = enabled,
        elasticity = 0.09f,
        triggerOnTouchDown = true,
        accessibilityLabel = null,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LiquidPinIndicatorCapsule(
    enteredLength: Int,
    totalSlots: Int,
    isError: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier
            .animateContentSize(
                animationSpec = if (reducedMotion) {
                    tween(80)
                } else {
                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                }
            )
            .semantics {
                contentDescription = "$enteredLength of $totalSlots digits entered"
            },
        cornerRadius = 24.dp,
        tone = if (isError) GlassTone.DANGER else GlassTone.STANDARD
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0 until totalSlots) {
                LiquidPinOrb(
                    filled = index < enteredLength,
                    isError = isError,
                    reducedMotion = reducedMotion
                )
            }
        }
    }
}

@Composable
private fun LiquidPinOrb(
    filled: Boolean,
    isError: Boolean,
    reducedMotion: Boolean
) {
    val scale by animateFloatAsState(
        targetValue = if (filled) 1.18f else 0.88f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 60)
        } else {
            spring(dampingRatio = 0.66f, stiffness = 780f)
        },
        label = "liquidOrbScale"
    )

    val coreColor by animateColorAsState(
        targetValue = when {
            isError && filled -> MaterialTheme.colorScheme.error
            isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
            filled -> Color(0xFFF3F6FC)
            else -> Color.White.copy(alpha = 0.22f)
        },
        animationSpec = tween(durationMillis = 90),
        label = "liquidOrbColor"
    )

    val errorColor = MaterialTheme.colorScheme.error

    Box(
        modifier = Modifier
            .size(16.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawWithCache {
                val boxCenter = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.42f
                val glowRadius = size.minDimension * 0.72f
                val ringStroke = Stroke(width = 1.4.dp.toPx())
                val normalGlow = Brush.radialGradient(
                    colors = listOf(Color(0xFFD0DCFA).copy(alpha = 0.42f), Color.Transparent),
                    center = boxCenter,
                    radius = glowRadius
                )
                val errorGlow = Brush.radialGradient(
                    colors = listOf(errorColor.copy(alpha = 0.45f), Color.Transparent),
                    center = boxCenter,
                    radius = glowRadius
                )
                val specOffset = Offset(boxCenter.x - radius * 0.26f, boxCenter.y - radius * 0.28f)

                onDrawBehind {
                    if (filled) {
                        drawCircle(
                            brush = if (isError) errorGlow else normalGlow,
                            radius = glowRadius
                        )
                        drawCircle(color = coreColor, radius = radius)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.72f),
                            radius = radius * 0.35f,
                            center = specOffset
                        )
                    } else {
                        drawCircle(
                            color = coreColor,
                            radius = radius * 0.85f,
                            style = ringStroke
                        )
                    }
                }
            }
    )
}

@Composable
fun ErrorBannerPill(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(140)),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        LiquidGlassSurface(
            cornerRadius = 18.dp,
            tone = GlassTone.DANGER,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
