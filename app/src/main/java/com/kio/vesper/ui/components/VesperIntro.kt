package com.kio.vesper.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.vesper.ui.theme.LocalReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val AppleHeavyOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val AppleSineInOut = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

private val WordmarkLetters = listOf("V", "e", "s", "p", "e", "r")
private val SetupHeadlineWords = listOf("Let's", "set", "it", "up.")

/**
 * Zero-recomposition Apple-inspired brand entrance for Vesper.
 * All animation states are sampled exclusively inside graphicsLayer / draw scopes.
 */
@Composable
fun VesperIntroHero(
    handoffProgressProvider: () -> Float,
    skipSignal: Int,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val ringProgress = remember { Animatable(0f) }
    val vProgress = remember { Animatable(0f) }
    val dotProgress = remember { Animatable(0f) }
    val dotHaloAlpha = remember { Animatable(0f) }
    val markScale = remember { Animatable(0.86f) }
    val auraAlpha = remember { Animatable(0f) }
    val trackingFactor = remember { Animatable(1f) }
    val sheenProgress = remember { Animatable(-0.35f) }

    val letterAlphas = remember { List(WordmarkLetters.size) { Animatable(0f) } }
    val letterRise = remember { List(WordmarkLetters.size) { Animatable(1f) } }

    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        // Let initial window inflation & shader compilation finish before frame 0 of the reveal
        withFrameNanos {}
        withFrameNanos {}

        coroutineScope {
            launch {
                auraAlpha.animateTo(1f, tween(600, easing = AppleHeavyOut))
                delay(420L)
                auraAlpha.animateTo(0.45f, tween(560, easing = AppleSineInOut))
            }

            launch {
                markScale.animateTo(1f, tween(860, easing = AppleHeavyOut))
            }

            launch {
                ringProgress.animateTo(1f, tween(620, easing = AppleHeavyOut))
            }

            launch {
                delay(120L)
                vProgress.animateTo(1f, tween(540, easing = AppleHeavyOut))
            }

            launch {
                delay(340L)
                launch {
                    dotProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                launch {
                    dotHaloAlpha.animateTo(0.5f, tween(180, easing = AppleHeavyOut))
                    dotHaloAlpha.animateTo(0f, tween(480, easing = AppleHeavyOut))
                }
            }

            launch {
                delay(260L)
                launch {
                    trackingFactor.animateTo(0f, tween(780, easing = AppleHeavyOut))
                }
                WordmarkLetters.indices.forEach { index ->
                    launch {
                        delay(index * 46L)
                        launch { letterAlphas[index].animateTo(1f, tween(420, easing = AppleHeavyOut)) }
                        launch { letterRise[index].animateTo(0f, tween(640, easing = AppleHeavyOut)) }
                    }
                }
            }

            launch {
                delay(650L)
                sheenProgress.animateTo(1.35f, tween(620, easing = AppleSineInOut))
            }

            delay(1420L)
            onIntroFinished()
        }
    }

    LaunchedEffect(skipSignal) {
        if (skipSignal > 0) {
            onIntroFinished()
        }
    }

    val riseDistancePx = with(density) { 20.dp.toPx() }
    val handoffLiftPx = with(density) { 100.dp.toPx() }
    val trackingSpreadPx = with(density) { 4.8.dp.toPx() }
    val trackingTightPx = with(density) { (-0.7).dp.toPx() }

    Box(
        modifier = modifier.graphicsLayer {
            val h = handoffProgressProvider()
            val heroAlpha = (1f - (h / 0.72f)).coerceIn(0f, 1f)
            val heroScale = 1f - 0.14f * h
            alpha = heroAlpha
            scaleX = heroScale
            scaleY = heroScale
            translationY = -handoffLiftPx * h
        },
        contentAlignment = Alignment.Center
    ) {
        val auraBrush = remember {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFFD4B483).copy(alpha = 0.15f),
                    Color(0xFF6E9B84).copy(alpha = 0.05f),
                    Color.Transparent
                )
            )
        }

        Canvas(modifier = Modifier.size(260.dp)) {
            val heroAlpha = (1f - (handoffProgressProvider() / 0.72f)).coerceIn(0f, 1f)
            val a = auraAlpha.value * heroAlpha
            if (a > 0.005f) {
                drawCircle(
                    brush = auraBrush,
                    alpha = a,
                    center = center,
                    radius = size.minDimension * 0.5f
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .graphicsLayer {
                    val s = sheenProgress.value
                    compositingStrategy = if (s > -0.3f && s < 1.3f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    drawContent()
                    val s = sheenProgress.value
                    if (s > -0.3f && s < 1.3f) {
                        val bandWidth = size.width * 0.34f
                        val startX = s * (size.width + bandWidth) - bandWidth
                        val slant = size.height * 0.28f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFF2F0EC).copy(alpha = 0.42f),
                                    Color.White.copy(alpha = 0.62f),
                                    Color(0xFFD4B483).copy(alpha = 0.36f),
                                    Color.Transparent
                                ),
                                start = Offset(startX, 0f),
                                end = Offset(startX + bandWidth, slant)
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
                }
        ) {
            VesperSealEmblem(
                ringProgressProvider = { ringProgress.value },
                vProgressProvider = { vProgress.value },
                dotProgressProvider = { dotProgress.value },
                dotHaloAlphaProvider = { dotHaloAlpha.value },
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        val s = markScale.value
                        scaleX = s
                        scaleY = s
                    }
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val centerIndex = (WordmarkLetters.size - 1) * 0.5f
                WordmarkLetters.forEachIndexed { index, glyph ->
                    val offsetFactor = index - centerIndex
                    Text(
                        text = glyph,
                        color = Color(0xFFF3F6FA),
                        fontSize = 38.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.graphicsLayer {
                            val rise = letterRise[index].value
                            val tf = trackingFactor.value
                            alpha = letterAlphas[index].value
                            translationY = rise * riseDistancePx
                            translationX = offsetFactor * (trackingTightPx + trackingSpreadPx * tf)
                            val gs = 1f - 0.14f * rise
                            scaleX = gs
                            scaleY = gs
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VesperSealEmblem(
    ringProgressProvider: () -> Float,
    vProgressProvider: () -> Float,
    dotProgressProvider: () -> Float,
    dotHaloAlphaProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val ringMeasure = remember { PathMeasure() }
    val vMeasure = remember { PathMeasure() }
    val ringSegment = remember { Path() }
    val vSegment = remember { Path() }
    val ringFullPath = remember { Path() }
    val vFullPath = remember { Path() }
    val cachedSizePx = remember { floatArrayOf(0f) }
    val cachedStroke = remember { arrayOfNulls<Stroke>(1) }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        val scale = minDim / 108f

        if (cachedSizePx[0] != minDim || cachedStroke[0] == null) {
            cachedSizePx[0] = minDim
            cachedStroke[0] = Stroke(
                width = 4.4f * scale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            val radius = 22.5f * scale
            val cx = 54f * scale
            val cy = 55.5f * scale
            ringFullPath.reset()
            ringFullPath.addArc(
                oval = Rect(cx - radius, cy - radius, cx + radius, cy + radius),
                startAngleDegrees = -56f,
                sweepAngleDegrees = 292f
            )
            ringMeasure.setPath(ringFullPath, false)

            vFullPath.reset()
            vFullPath.moveTo(42.5f * scale, 47.0f * scale)
            vFullPath.lineTo(52.53f * scale, 64.88f * scale)
            vFullPath.quadraticTo(54f * scale, 67.5f * scale, 55.47f * scale, 64.88f * scale)
            vFullPath.lineTo(65.5f * scale, 47.0f * scale)
            vMeasure.setPath(vFullPath, false)
        }

        val strokeStyle = cachedStroke[0]!!

        val ringP = ringProgressProvider()
        if (ringP > 0.001f) {
            ringSegment.reset()
            ringMeasure.getSegment(0f, ringMeasure.length * ringP.coerceIn(0f, 1f), ringSegment, true)
            drawPath(
                path = ringSegment,
                color = Color(0xFFEBF2FA),
                style = strokeStyle
            )
        }

        val vP = vProgressProvider()
        if (vP > 0.001f) {
            vSegment.reset()
            vMeasure.getSegment(0f, vMeasure.length * vP.coerceIn(0f, 1f), vSegment, true)
            drawPath(
                path = vSegment,
                color = Color(0xFFFFFFFF),
                style = strokeStyle
            )
        }

        val dotP = dotProgressProvider()
        val haloA = dotHaloAlphaProvider()
        val dotCenter = Offset(54f * scale, (33f - 5f * (1f - dotP.coerceIn(0f, 1f))) * scale)
        if (haloA > 0.005f) {
            val haloRadius = (2.7f + (1f - haloA) * 8f) * scale
            drawCircle(
                color = Color(0xFFD6E2F0).copy(alpha = haloA * 0.45f),
                radius = haloRadius,
                center = dotCenter
            )
        }

        if (dotP > 0.01f) {
            drawCircle(
                color = Color(0xFFFFFFFF).copy(alpha = dotP.coerceIn(0f, 1f)),
                radius = 2.7f * scale * dotP.coerceAtLeast(0f),
                center = dotCenter
            )
        }
    }
}

/**
 * First-run Apple Setup Assistant welcome sequence:
 * Vesper crest settle -> staggered "Let's set it up." headline with titanium sheen ->
 * cascading guiding text lines -> frosted "Get started" button.
 */
@Composable
fun VesperSetupWelcome(
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current

    val welcomeClock = remember { Animatable(if (reducedMotion) 1000f else 0f) }
    val sheenProgress = remember { Animatable(if (reducedMotion) 1.35f else -0.35f) }
    var ctaReady by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            welcomeClock.snapTo(1000f)
            sheenProgress.snapTo(1.35f)
            ctaReady = true
            return@LaunchedEffect
        }
        coroutineScope {
            launch {
                welcomeClock.animateTo(
                    targetValue = 1000f,
                    animationSpec = tween(
                        durationMillis = 1280,
                        easing = androidx.compose.animation.core.LinearEasing
                    )
                )
            }
            launch {
                delay(520L)
                sheenProgress.animateTo(1.35f, tween(600, easing = AppleSineInOut))
            }
            launch {
                delay(620L)
                ctaReady = true
            }
        }
    }

    val wordRisePx = with(density) { 22.dp.toPx() }
    val lineRisePx = with(density) { 18.dp.toPx() }
    val ctaRisePx = with(density) { 26.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VesperSealEmblem(
                ringProgressProvider = { 1f },
                vProgressProvider = { 1f },
                dotProgressProvider = { 1f },
                dotHaloAlphaProvider = { 0f },
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        val c = welcomeClock.value
                        val p = AppleHeavyOut.transform((c / 300f).coerceIn(0f, 1f))
                        alpha = p
                        translationY = lineRisePx * (1f - p)
                        val s = 0.84f + 0.16f * p
                        scaleX = s
                        scaleY = s
                    }
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .graphicsLayer {
                        val s = sheenProgress.value
                        compositingStrategy = if (s > -0.3f && s < 1.3f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        val s = sheenProgress.value
                        if (s > -0.3f && s < 1.3f) {
                            val bandWidth = size.width * 0.34f
                            val startX = s * (size.width + bandWidth) - bandWidth
                            val slant = size.height * 0.3f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFEDF4FC).copy(alpha = 0.36f),
                                        Color.White.copy(alpha = 0.56f),
                                        Color(0xFFEDF4FC).copy(alpha = 0.36f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + bandWidth, slant)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }
            ) {
                SetupHeadlineWords.forEachIndexed { idx, word ->
                    val startMs = 70f + idx * 65f
                    Text(
                        text = word,
                        color = Color(0xFFF3F6FA),
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.6).sp,
                        modifier = Modifier.graphicsLayer {
                            val raw = ((welcomeClock.value - startMs) / 360f).coerceIn(0f, 1f)
                            val p = AppleHeavyOut.transform(raw)
                            alpha = (raw / 0.6f).coerceIn(0f, 1f)
                            translationY = wordRisePx * (1f - p)
                            val ws = 0.90f + 0.10f * p
                            scaleX = ws
                            scaleY = ws
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Choose a PIN or pattern to protect your apps.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFF2F0EC).copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val raw = ((welcomeClock.value - 350f) / 380f).coerceIn(0f, 1f)
                    val p = AppleHeavyOut.transform(raw)
                    alpha = (raw / 0.65f).coerceIn(0f, 1f)
                    translationY = lineRisePx * (1f - p)
                    val ls = 0.95f + 0.05f * p
                    scaleX = ls
                    scaleY = ls
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Everything stays encrypted on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF8C8D94),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val raw = ((welcomeClock.value - 510f) / 380f).coerceIn(0f, 1f)
                    val p = AppleHeavyOut.transform(raw)
                    alpha = (raw / 0.65f).coerceIn(0f, 1f)
                    translationY = lineRisePx * (1f - p)
                    val ls = 0.95f + 0.05f * p
                    scaleX = ls
                    scaleY = ls
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Private · Instant · Minimal",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.4.sp),
                color = Color(0xFFD4B483).copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val raw = ((welcomeClock.value - 660f) / 340f).coerceIn(0f, 1f)
                    val p = AppleHeavyOut.transform(raw)
                    alpha = (raw / 0.65f).coerceIn(0f, 1f)
                    translationY = lineRisePx * 0.7f * (1f - p)
                }
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    val raw = ((welcomeClock.value - 740f) / 260f).coerceIn(0f, 1f)
                    val p = AppleHeavyOut.transform(raw)
                    alpha = (raw / 0.65f).coerceIn(0f, 1f)
                    translationY = lineRisePx * 0.5f * (1f - p)
                }
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(1.dp)
                        .background(Color(0xFF9EA7B3).copy(alpha = 0.28f))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF9EA7B3).copy(alpha = 0.72f))) {
                            append("by ")
                        }
                        withStyle(SpanStyle(color = Color(0xFFA4D4D8).copy(alpha = 0.92f))) {
                            append("kio")
                        }
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 1.8.sp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(1.dp)
                        .background(Color(0xFF9EA7B3).copy(alpha = 0.28f))
                )
            }
        }

        LiquidGlassPillButton(
            onClick = onGetStarted,
            enabled = ctaReady,
            cornerRadius = 28.dp,
            tone = GlassTone.ACCENT,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(54.dp)
                .graphicsLayer {
                    val raw = ((welcomeClock.value - 720f) / 280f).coerceIn(0f, 1f)
                    val p = AppleHeavyOut.transform(raw)
                    alpha = (raw / 0.6f).coerceIn(0f, 1f)
                    translationY = ctaRisePx * (1f - p)
                    val bs = 0.94f + 0.06f * p
                    scaleX = bs
                    scaleY = bs
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Get started",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
