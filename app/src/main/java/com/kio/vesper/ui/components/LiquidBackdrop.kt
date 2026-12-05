package com.kio.vesper.ui.components

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kio.vesper.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val CLOUDY_DARK_GLASS_AGSL = """
uniform float2 iResolution;
uniform float iTime;

float cloudField(float2 uv, float t) {
    float2 p = uv * 2.1;
    float w1 = sin(p.x * 1.4 + t + cos(p.y * 1.2 - t));
    float w2 = cos(p.y * 1.6 - t + sin(p.x * 1.1 + t));
    float w3 = sin((p.x + p.y) * 1.15 + t);
    return clamp((w1 * 0.4 + w2 * 0.35 + w3 * 0.25) * 0.5 + 0.5, 0.0, 1.0);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0));
    float t = iTime;

    float cA = cloudField(uv, t);
    float cB = cloudField(uv * 1.45 + float2(1.7, 0.9), -t);
    float mist = smoothstep(0.18, 0.88, cA * 0.62 + cB * 0.38);

    float2 pTop = float2(0.24 + 0.08 * sin(t), 0.20 + 0.06 * cos(t));
    float2 pBot = float2(0.55 + 0.10 * cos(t), 0.74 + 0.07 * sin(t));
    float dTop = max(0.0, 1.0 - dot(uv - pTop, uv - pTop) * 1.35);
    float dBot = max(0.0, 1.0 - dot(uv - pBot, uv - pBot) * 1.25);
    float pocketTop = dTop * dTop;
    float pocketBot = dBot * dBot;

    half3 deepCharcoal = half3(0.032, 0.037, 0.046);
    half3 cloudySmoke = half3(0.115, 0.134, 0.162);
    half3 slateFog = half3(0.085, 0.110, 0.130);

    half3 col = mix(deepCharcoal, cloudySmoke, mist * 0.72);
    col += slateFog * pocketTop * 0.42;
    col += cloudySmoke * pocketBot * 0.45;

    float grain = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) * 0.006;
    col = clamp(col + half3(grain), 0.0, 1.0);
    return half4(col, 1.0);
}
"""

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var powerSaveMode by remember(context) {
        mutableStateOf(
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
            }.getOrDefault(false)
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                powerSaveMode = runCatching {
                    (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
                }.getOrDefault(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = animated && !reducedMotion && !powerSaveMode
    val phaseState = remember { mutableFloatStateOf(0.7f) }

    LaunchedEffect(shouldAnimate, lifecycleOwner) {
        if (!shouldAnimate) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val stepRad = (2.0 * PI / 360.0).toFloat() // ~24s seamless cycle at ~15fps
            while (isActive) {
                delay(66L)
                val next = phaseState.floatValue + stepRad
                phaseState.floatValue = if (next >= (2.0 * PI).toFloat()) {
                    next - (2.0 * PI).toFloat()
                } else {
                    next
                }
            }
        }
    }

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(CLOUDY_DARK_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val cachedShaderBrush = remember(runtimeShader) {
        if (runtimeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ShaderBrush(runtimeShader)
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF080A0D))
    ) {
        if (runtimeShader != null && cachedShaderBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // 1/4-resolution GPU offscreen pass without subcomposition (zero BoxWithConstraints overhead)
            Canvas(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val qw = (constraints.maxWidth / 4).coerceAtLeast(1)
                        val qh = (constraints.maxHeight / 4).coerceAtLeast(1)
                        val placeable = measurable.measure(Constraints.fixed(qw, qh))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(0, 0)
                        }
                    }
                    .graphicsLayer {
                        scaleX = 4f
                        scaleY = 4f
                        transformOrigin = TransformOrigin(0f, 0f)
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                runtimeShader.setFloatUniform("iResolution", size.width, size.height)
                runtimeShader.setFloatUniform("iTime", phaseState.floatValue)
                drawRect(brush = cachedShaderBrush)
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = phaseState.floatValue

                val c1 = Offset(w * (0.24f + 0.08f * sin(p)), h * (0.20f + 0.06f * cos(p)))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1F2630).copy(alpha = 0.78f), Color.Transparent),
                        center = c1,
                        radius = w * 1.05f
                    ),
                    center = c1,
                    radius = w * 1.05f
                )

                val c2 = Offset(w * (0.62f + 0.10f * cos(p)), h * (0.72f + 0.08f * sin(p)))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1D232B).copy(alpha = 0.75f), Color.Transparent),
                        center = c2,
                        radius = w * 1.10f
                    ),
                    center = c2,
                    radius = w * 1.10f
                )
            }
        }

        content()
    }
}
