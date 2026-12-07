package com.kio.vesper.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kio.vesper.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.hypot

private val ApplePatternExpoOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val PatternNodeStarts = floatArrayOf(50f, 88f, 124f, 158f, 190f, 220f, 248f, 274f, 298f)
private val PatternNodeDurs = floatArrayOf(360f, 350f, 340f, 330f, 320f, 310f, 300f, 290f, 280f)

@Composable
fun PatternLockView(
    enabled: Boolean = true,
    isError: Boolean = false,
    errorTrigger: Int = 0,
    resetKey: Any? = null,
    hapticEnabled: Boolean = true,
    animateEntrance: Boolean = false,
    entranceClockMsProvider: () -> Float = { 1000f },
    onPatternStart: () -> Unit = {},
    onPatternComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val runEntrance = animateEntrance && !reducedMotion
    val containerRisePx = with(density) { 14.dp.toPx() }
    val selectedNodes = remember { mutableStateListOf<Int>() }
    var currentTouch by remember { mutableStateOf<Offset?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showErrorFlash by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    val currentOnPatternStart by rememberUpdatedState(onPatternStart)
    val currentOnPatternComplete by rememberUpdatedState(onPatternComplete)

    LaunchedEffect(resetKey) {
        selectedNodes.clear()
        currentTouch = null
        showErrorFlash = false
        isDragging = false
    }

    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0) {
            showErrorFlash = true
            if (!reducedMotion) {
                shakeOffset.snapTo(0f)
                shakeOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 240
                        (-16f) at 38
                        (16f) at 80
                        (-10f) at 122
                        (10f) at 164
                        (-5f) at 205
                        0f at 240
                    }
                )
            }
            delay(380L)
            if (!isDragging) {
                selectedNodes.clear()
                currentTouch = null
                showErrorFlash = false
            }
        }
    }

    val activeColor = Color(0xFFF5F6FA)
    val haloColor = Color.White.copy(alpha = 0.24f)
    val idleRingColor = Color.White.copy(alpha = 0.30f)
    val errorColor = MaterialTheme.colorScheme.error
    val errorHaloColor = MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
    val linePath = remember { Path() }
    val outerLineStroke = remember(density) {
        with(density) { Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round) }
    }
    val innerLineStroke = remember(density) {
        with(density) { Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round) }
    }
    val selectedRingStroke = remember(density) {
        with(density) { Stroke(width = 1.dp.toPx()) }
    }
    val idleRingStroke = remember(density) {
        with(density) { Stroke(width = 1.2.dp.toPx()) }
    }

    val nodeCenters = remember(canvasSize) {
        if (canvasSize.width == 0 || canvasSize.height == 0) {
            emptyList()
        } else {
            val w = canvasSize.width.toFloat()
            val h = canvasSize.height.toFloat()
            val padX = w * 0.16f
            val padY = h * 0.16f
            val stepX = (w - padX * 2f) / 2f
            val stepY = (h - padY * 2f) / 2f
            (0 until 9).map { idx ->
                val row = idx / 3
                val col = idx % 3
                Offset(padX + col * stepX, padY + row * stepY)
            }
        }
    }

    val patternShape = remember { RoundedCornerShape(34.dp) }
    val showDanger = showErrorFlash || isError

    Box(
        modifier = modifier
            .widthIn(max = 310.dp)
            .aspectRatio(1f)
            .graphicsLayer {
                translationX = shakeOffset.value
                val clockMs = entranceClockMsProvider()
                if (runEntrance && clockMs < 999f) {
                    val containerP = ApplePatternExpoOut.transform((clockMs / 460f).coerceIn(0f, 1f))
                    alpha = 0.08f + 0.92f * containerP
                    translationY = containerRisePx * (1f - containerP)
                    val cs = 0.955f + 0.045f * containerP
                    scaleX = cs
                    scaleY = cs
                } else {
                    alpha = 1f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                }
            }
            .clip(patternShape)
            .drawWithCache {
                val r = 34.dp.toPx()
                val cr = CornerRadius(r, r)
                val strokePx = 0.9.dp.toPx()
                val strokeStyle = Stroke(width = strokePx)
                val bodyBrush = if (showDanger) {
                    Brush.verticalGradient(
                        0f to errorColor.copy(alpha = 0.24f),
                        0.45f to errorColor.copy(alpha = 0.175f),
                        1f to errorColor.copy(alpha = 0.12f)
                    )
                } else {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.095f),
                        0.45f to Color.White.copy(alpha = 0.072f),
                        1f to Color.White.copy(alpha = 0.048f)
                    )
                }
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.09f),
                        Color.White.copy(alpha = 0.04f),
                        Color(0xFFD4B483).copy(alpha = 0.18f)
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
                    drawRoundRect(brush = bodyBrush, cornerRadius = cr)
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(inset, inset),
                        size = rimSize,
                        cornerRadius = cr,
                        style = strokeStyle
                    )
                }
            }
            .semantics {
                contentDescription = "3 by 3 liquid glass pattern unlock grid"
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(enabled, nodeCenters) {
                        if (!enabled || nodeCenters.isEmpty()) return@pointerInput
                        val hitRadius = size.width * 0.115f
                        val hitRadiusSq = hitRadius * hitRadius

                        fun handlePoint(pos: Offset) {
                            currentTouch = pos
                            val hitIndex = nodeCenters.indexOfFirst { center ->
                                val dx = pos.x - center.x
                                val dy = pos.y - center.y
                                dx * dx + dy * dy <= hitRadiusSq
                            }
                            if (hitIndex != -1 && !selectedNodes.contains(hitIndex)) {
                                val last = selectedNodes.lastOrNull()
                                if (last != null) {
                                    val mid = middleNodeBetween(last, hitIndex)
                                    if (mid != null && !selectedNodes.contains(mid)) {
                                        selectedNodes.add(mid)
                                    }
                                }
                                selectedNodes.add(hitIndex)
                                if (hapticEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            down.consume()
                            isDragging = true
                            showErrorFlash = false
                            selectedNodes.clear()
                            currentOnPatternStart()
                            handlePoint(down.position)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    break
                                }
                                change.consume()
                                handlePoint(change.position)
                            }

                            isDragging = false
                            currentTouch = null
                            if (selectedNodes.isNotEmpty()) {
                                currentOnPatternComplete(selectedNodes.joinToString("-"))
                            }
                        }
                    }
            ) {
                if (nodeCenters.isEmpty()) return@Canvas

                val strokeColor = if (showErrorFlash || isError) errorColor else activeColor
                val nodeHalo = if (showErrorFlash || isError) errorHaloColor else haloColor

                if (selectedNodes.isNotEmpty()) {
                    linePath.reset()
                    val first = nodeCenters[selectedNodes.first()]
                    linePath.moveTo(first.x, first.y)
                    for (i in 1 until selectedNodes.size) {
                        val pt = nodeCenters[selectedNodes[i]]
                        linePath.lineTo(pt.x, pt.y)
                    }
                    currentTouch?.let { touch ->
                        linePath.lineTo(touch.x, touch.y)
                    }
                    drawPath(
                        path = linePath,
                        color = strokeColor.copy(alpha = 0.25f),
                        style = outerLineStroke
                    )
                    drawPath(
                        path = linePath,
                        color = strokeColor.copy(alpha = 0.88f),
                        style = innerLineStroke
                    )
                }

                val clockMs = entranceClockMsProvider()
                val animatingNodes = runEntrance && clockMs < 999f
                nodeCenters.forEachIndexed { idx, center ->
                    val isSelected = selectedNodes.contains(idx)
                    val nodeP = if (animatingNodes && !isSelected) {
                        val raw = ((clockMs - PatternNodeStarts[idx]) / PatternNodeDurs[idx]).coerceIn(0f, 1f)
                        ApplePatternExpoOut.transform(raw)
                    } else {
                        1f
                    }
                    if (isSelected) {
                        drawCircle(
                            color = nodeHalo,
                            radius = 22.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.48f),
                            radius = 22.dp.toPx(),
                            center = center,
                            style = selectedRingStroke
                        )
                        drawCircle(
                            color = strokeColor,
                            radius = 8.dp.toPx(),
                            center = center
                        )
                    } else if (nodeP > 0.01f) {
                        val nodeCenter = Offset(center.x, center.y + 10.dp.toPx() * (1f - nodeP))
                        val nodeScale = 0.35f + 0.65f * nodeP
                        val nodeColor = idleRingColor.copy(alpha = idleRingColor.alpha * nodeP)
                        drawCircle(
                            color = nodeColor,
                            radius = 12.dp.toPx() * nodeScale,
                            center = nodeCenter,
                            style = idleRingStroke
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = 4.5.dp.toPx() * nodeScale,
                            center = nodeCenter
                        )
                    }
                }
            }
        }
    }
}

private fun middleNodeBetween(a: Int, b: Int): Int? {
    val rowA = a / 3
    val colA = a % 3
    val rowB = b / 3
    val colB = b % 3
    val dRow = kotlin.math.abs(rowA - rowB)
    val dCol = kotlin.math.abs(colA - colB)
    return if ((dRow == 2 && dCol == 0) || (dRow == 0 && dCol == 2) || (dRow == 2 && dCol == 2)) {
        val midRow = (rowA + rowB) / 2
        val midCol = (colA + colB) / 2
        midRow * 3 + midCol
    } else {
        null
    }
}
