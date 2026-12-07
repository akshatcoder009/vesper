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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kio.vesper.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

private val AppleKeypadExpoOut = CubicBezierEasing(0.16f, 1f, 0.22f, 1f)
private val KeyLadderStarts = floatArrayOf(
    90f, 120f, 150f,
    170f, 200f, 230f,
    250f, 280f, 310f,
    330f, 360f, 390f
)
private const val KeyLadderDuration = 420f

private fun ladderKeyRaw(clockMs: Float, index: Int): Float {
    if (clockMs >= 999f) return 1f
    val i = index.coerceIn(0, KeyLadderStarts.lastIndex)
    return ((clockMs - KeyLadderStarts[i]) / KeyLadderDuration).coerceIn(0f, 1f)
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
    val keyRisePx = with(density) { 16.dp.toPx() }
    val capsuleRisePx = with(density) { 12.dp.toPx() }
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
                    val capsuleP = AppleKeypadExpoOut.transform(((clockMs - 55f) / 380f).coerceIn(0f, 1f))
                    alpha = capsuleP
                    translationY = capsuleRisePx * (1f - capsuleP)
                    val cs = 0.94f + 0.06f * capsuleP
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

        Spacer(modifier = Modifier.height(28.dp))

        val rows = remember {
            listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9')
            )
        }
        val digitFill = Color(0xFF2F3134)
        val digitPressFill = Color(0xFF42454A)
        val actionFill = Color(0xFFE2E4E9)
        val actionPressFill = Color(0xFFF3F4F7)
        val actionContent = Color(0xFF1A1C1E)

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEachIndexed { rowIdx, rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)
                ) {
                    rowDigits.forEachIndexed { colIdx, digit ->
                        val keyIndex = rowIdx * 3 + colIdx
                        MaterialPinKey(
                            onClick = {
                                if (hapticEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onDigitClick(digit)
                            },
                            enabled = enabled,
                            fillColor = digitFill,
                            pressedFillColor = digitPressFill,
                            modifier = ladderKeyModifier(
                                clockProvider = entranceClockMsProvider,
                                keyIndex = keyIndex,
                                animate = runEntrance,
                                risePx = keyRisePx
                            )
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 32.sp,
                                    lineHeight = 36.sp
                                ),
                                fontWeight = FontWeight.Normal,
                                color = Color(0xFFF4F5F7)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)
            ) {
                MaterialPinKey(
                    onClick = {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onBackspace()
                    },
                    enabled = enabled && pin.isNotEmpty(),
                    fillColor = actionFill,
                    pressedFillColor = actionPressFill,
                    accessibilityLabel = "Delete last digit",
                    modifier = ladderKeyModifier(
                        clockProvider = entranceClockMsProvider,
                        keyIndex = 9,
                        animate = runEntrance,
                        risePx = keyRisePx
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = null,
                        tint = if (pin.isNotEmpty()) actionContent else actionContent.copy(alpha = 0.65f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                MaterialPinKey(
                    onClick = {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onDigitClick('0')
                    },
                    enabled = enabled,
                    fillColor = digitFill,
                    pressedFillColor = digitPressFill,
                    modifier = ladderKeyModifier(
                        clockProvider = entranceClockMsProvider,
                        keyIndex = 10,
                        animate = runEntrance,
                        risePx = keyRisePx
                    )
                ) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 32.sp,
                            lineHeight = 36.sp
                        ),
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFFF4F5F7)
                    )
                }

                if (showSubmitButton) {
                    MaterialPinKey(
                        onClick = {
                            if (hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onSubmit()
                        },
                        enabled = enabled && submitEnabled,
                        fillColor = actionFill,
                        pressedFillColor = actionPressFill,
                        accessibilityLabel = "Confirm PIN",
                        modifier = ladderKeyModifier(
                            clockProvider = entranceClockMsProvider,
                            keyIndex = 11,
                            animate = runEntrance,
                            risePx = keyRisePx
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = if (submitEnabled) actionContent else actionContent.copy(alpha = 0.65f),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(84.dp))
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
            alpha = (raw / 0.55f).coerceIn(0f, 1f)
            translationY = risePx * (1f - eased)
            val ks = 0.92f + 0.08f * eased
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
private fun MaterialPinKey(
    onClick: () -> Unit,
    enabled: Boolean,
    fillColor: Color,
    pressedFillColor: Color,
    modifier: Modifier = Modifier,
    accessibilityLabel: String? = null,
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnClick by rememberUpdatedState(onClick)
    val pressScope = rememberCoroutineScope()
    val pressProgress = remember { Animatable(0f) }

    val density = LocalDensity.current
    val circleRadiusPx = with(density) { 42.dp.toPx() }
    val morphedRadiusPx = with(density) { 22.dp.toPx() }
    val restCornerRadius = remember(circleRadiusPx) { CornerRadius(circleRadiusPx, circleRadiusPx) }

    Box(
        modifier = modifier
            .size(84.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (currentEnabled) {
                        pressScope.launch {
                            pressProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = if (reducedMotion) {
                                    tween(durationMillis = 45)
                                } else {
                                    spring(dampingRatio = 0.72f, stiffness = 860f)
                                }
                            )
                        }
                        currentOnClick()
                    }
                    waitForUpOrCancellation()
                    if (pressProgress.value > 0.005f || pressProgress.isRunning) {
                        pressScope.launch {
                            pressProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = if (reducedMotion) {
                                    tween(durationMillis = 45)
                                } else {
                                    spring(dampingRatio = 0.65f, stiffness = 420f)
                                }
                            )
                        }
                    }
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
            .drawBehind {
                val p = pressProgress.value.coerceIn(0f, 1f)
                if (p <= 0.001f) {
                    drawRoundRect(
                        color = fillColor,
                        cornerRadius = restCornerRadius
                    )
                } else {
                    val r = circleRadiusPx + (morphedRadiusPx - circleRadiusPx) * p
                    drawRoundRect(
                        color = lerp(fillColor, pressedFillColor, p),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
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
    Row(
        modifier = modifier
            .animateContentSize(
                animationSpec = if (reducedMotion) {
                    tween(80)
                } else {
                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                }
            )
            .padding(vertical = 8.dp)
            .semantics {
                contentDescription = "$enteredLength of $totalSlots digits entered"
            },
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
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

@Composable
private fun LiquidPinOrb(
    filled: Boolean,
    isError: Boolean,
    reducedMotion: Boolean
) {
    val scale by animateFloatAsState(
        targetValue = if (filled) 1.16f else 0.92f,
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
            isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.40f)
            filled -> Color(0xFFF4F5F7)
            else -> Color.White.copy(alpha = 0.34f)
        },
        animationSpec = tween(durationMillis = 90),
        label = "liquidOrbColor"
    )

    Box(
        modifier = Modifier
            .size(13.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawWithCache {
                val radius = size.minDimension * 0.44f
                val ringStroke = Stroke(width = 1.5.dp.toPx())

                onDrawBehind {
                    if (filled) {
                        drawCircle(color = coreColor, radius = radius)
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
            useLiveBackdrop = false,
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
