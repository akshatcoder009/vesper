package com.kio.vesper.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Vitro-calibrated Liquid Glass parameters (`itshedimisawi/vitro`).
 * Adapted for Vesper's dark obsidian palette with real API 33+ AGSL rim refraction,
 * chromatic dispersion, specular highlights, and touch glow.
 */
@Immutable
data class VitroGlassSpec(
    val blurRadius: Dp = 2.5.dp,
    val refractionHeight: Dp = 11.dp,
    val refractionAmount: Dp = 22.dp,
    val dispersion: Float = 0.045f,
    val magnification: Float = 1f,
    val saturation: Float = 1.15f,
    val brightness: Float = 0.38f,
    val darkFraction: Float = 0.88f,
    val tint: Color = Color.Unspecified,
    val dimming: Float = 0f,
    val lightAngle: Float = -45f,
    val highlightIntensity: Float = 1.05f,
    val shadowRadius: Dp = 16.dp,
    val shadowOffset: Dp = 6.dp,
    val shadowOpacity: Float = 0.24f,
) {
    fun tint(color: Color): VitroGlassSpec = copy(tint = color)
    fun dimmed(opacity: Float = 0.30f): VitroGlassSpec = copy(dimming = opacity)

    companion object {
        val Regular = VitroGlassSpec()
        val Clear = VitroGlassSpec(
            blurRadius = 1.8.dp,
            refractionHeight = 10.dp,
            refractionAmount = 24.dp,
            dispersion = 0.055f,
            saturation = 1.08f,
            brightness = 0.22f,
            darkFraction = 0.72f,
            highlightIntensity = 1.15f,
            shadowOpacity = 0.20f,
        )
        val Prominent = VitroGlassSpec(
            blurRadius = 3.dp,
            refractionHeight = 12.dp,
            refractionAmount = 24.dp,
            dispersion = 0.045f,
            saturation = 1.2f,
            brightness = 0.45f,
            darkFraction = 0.75f,
            tint = Color(0xFFD6E2F0).copy(alpha = 0.14f),
            highlightIntensity = 1.18f,
            shadowOpacity = 0.28f,
        )
    }
}

@Stable
class VitroBackdropState internal constructor(
    internal val layer: GraphicsLayer
) {
    internal var originInWindow: Offset by mutableStateOf(Offset.Zero)
    internal var sizePx: IntSize by mutableStateOf(IntSize.Zero)
}

val LocalVitroBackdrop = staticCompositionLocalOf<VitroBackdropState?> { null }

@Composable
fun rememberVitroBackdrop(): VitroBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { VitroBackdropState(layer) }
}

@Composable
fun ProvideVitroBackdrop(
    backdrop: VitroBackdropState,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalVitroBackdrop provides backdrop, content = content)
}

/**
 * Records the wrapped content into [backdrop]'s offscreen GPU GraphicsLayer so
 * sibling glass pills/bars floating above it can sample, blur, and refract it.
 */
fun Modifier.vitroBackdropSource(backdrop: VitroBackdropState): Modifier =
    this
        .onGloballyPositioned { coords ->
            backdrop.originInWindow = coords.positionInWindow()
            backdrop.sizePx = coords.size
        }
        .drawWithContent {
            backdrop.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(backdrop.layer)
        }

/**
 * Vitro-style scroll edge softening under floating top/bottom glass chrome.
 */
fun Modifier.vitroScrollEdgeFade(
    topHeight: Dp = 0.dp,
    bottomHeight: Dp = 0.dp,
    edgeColor: Color = Color(0xFF06080B),
    topVisible: Boolean = true,
    bottomVisible: Boolean = true,
): Modifier = drawWithContent {
    drawContent()
    val topPx = if (topVisible) topHeight.toPx() else 0f
    val bottomPx = if (bottomVisible) bottomHeight.toPx() else 0f
    if (topPx > 1f) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to edgeColor.copy(alpha = 0.92f),
                0.55f to edgeColor.copy(alpha = 0.58f),
                1f to Color.Transparent,
                startY = 0f,
                endY = topPx
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, topPx)
        )
    }
    if (bottomPx > 1f) {
        val startY = (size.height - bottomPx).coerceAtLeast(0f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.48f to edgeColor.copy(alpha = 0.55f),
                1f to edgeColor.copy(alpha = 0.92f),
                startY = startY,
                endY = size.height
            ),
            topLeft = Offset(0f, startY),
            size = Size(size.width, size.height - startY)
        )
    }
}

/**
 * Calibrated Vitro AGSL Liquid Glass single-capsule shader (Android 13+ / API 33+):
 * SDF rounded capsule + cubic rim refraction + optional chromatic dispersion +
 * calibrated light/dark glass veil + directional specular rim highlight + touch glow.
 */
private const val VITRO_SINGLE_GLASS_AGSL = """
uniform shader backdrop;
uniform float2 viewSize;
uniform float cornerRadius;
uniform float density;
uniform float bevel;
uniform float depth;
uniform float dispersion;
uniform float zoom;
uniform float saturation;
uniform float brightness;
uniform float dark;
uniform float dimming;
uniform float4 tint;
uniform float2 light;
uniform float highlight;
uniform float glow;

float signedDistance(float2 p, float2 halfSize, float r) {
    float rr = min(r, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + rr;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - rr;
}

float2 outward(float2 p, float2 halfSize, float r) {
    float rr = min(r, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + rr;
    float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    if (q.x > 0.0 && q.y > 0.0) {
        return normalize(q) * s;
    }
    return q.x > q.y ? float2(s.x, 0.0) : float2(0.0, s.y);
}

float3 sampleBackdrop(float2 p) {
    float2 clamped = clamp(p, float2(0.5), max(viewSize - 0.5, float2(0.5)));
    return backdrop.eval(clamped).rgb;
}

half4 main(float2 coord) {
    float2 halfSize = max(viewSize * 0.5, float2(1.0));
    float2 p = coord - halfSize;
    float sd = signedDistance(p, halfSize, cornerRadius);
    float cover = clamp(0.5 - sd, 0.0, 1.0);
    if (cover <= 0.0) {
        return half4(0.0);
    }

    float inset = max(-sd, 0.0);
    float2 dir = outward(p, halfSize, cornerRadius);
    dir = dir / max(length(dir), 0.0001);
    float slope = 1.0 - clamp(inset / max(bevel, 1.0), 0.0, 1.0);
    float2 shift = -dir * depth * slope * slope * slope;

    float fringe = 2.0 * dispersion;
    float3 color;
    if (fringe <= 0.0001 || slope <= 0.0001) {
        color = sampleBackdrop(halfSize + (p + shift) * zoom);
    } else {
        color = float3(
            sampleBackdrop(halfSize + (p + shift * (1.0 - fringe)) * zoom).r,
            sampleBackdrop(halfSize + (p + shift) * zoom).g,
            sampleBackdrop(halfSize + (p + shift * (1.0 + fringe)) * zoom).b
        );
    }

    float3 weights = float3(0.2126, 0.7152, 0.0722);
    color = max(mix(float3(dot(color, weights)), color, saturation), 0.0);

    float facing = dot(dir, light);
    float rim = 1.0 - smoothstep(0.65 * density, 1.45 * density, inset);
    float edge = rim * (0.14 + 0.86 * abs(facing)) * highlight;

    float veil = brightness;
    float luma = min(dot(color, weights), 1.0);
    float3 pale = color * (1.0 + veil);
    float3 deep = pale;
    if (veil >= 0.0) {
        pale = mix(color, float3(luma), 0.58 * veil) + veil * (1.32 - 1.34 * luma);
        float lift = 0.19 * pow(1.0 - luma, 16.0);
        float shade = 1.0 * pow(max(luma - 0.33, 0.0), 1.5);
        float3 vivid = max(mix(float3(luma), color, 1.0 + 0.18 * veil), 0.0);
        deep = max(vivid * (1.0 + 0.08 * veil) + veil * (lift - shade), 0.0);
    }

    float3 paleSeen = min(pale, 1.0);
    float paleLit = clamp(dot(paleSeen, weights), 0.02, 1.0);
    float3 paleVivid = max(mix(float3(paleLit), paleSeen, 1.0 + 0.2 * edge), 0.0);
    pale += paleVivid * (1.0 + 0.91 * edge * (1.0 - paleLit) / paleLit) - paleSeen;

    float3 deepSeen = min(deep, 1.0);
    float deepLit = clamp(dot(deepSeen, weights), 0.02, 1.0);
    float3 deepVivid = max(mix(float3(deepLit), deepSeen, 1.0 + 0.58 * edge), 0.0);
    deep += max(deepVivid * (1.0 + edge * (0.35 + 0.12 / deepLit)) - deepSeen, 0.0);

    color = mix(pale, deep, dark);
    color = mix(color, tint.rgb, tint.a * 0.85);
    color *= 1.0 - dimming;
    color = clamp(color + glow, 0.0, 1.0);

    return half4(color * cover, cover);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildVitroRenderEffect(
    shader: RuntimeShader,
    spec: VitroGlassSpec,
    size: Size,
    cornerRadiusPx: Float,
    density: Float,
    pressGlow: Float,
): RenderEffect {
    val w = size.width.coerceAtLeast(1f)
    val h = size.height.coerceAtLeast(1f)
    val minHalf = min(w, h) * 0.5f
    val clampedRadius = cornerRadiusPx.coerceIn(0f, minHalf)
    val rad = Math.toRadians(spec.lightAngle.toDouble())
    val lx = sin(rad).toFloat()
    val ly = -cos(rad).toFloat()

    shader.setFloatUniform("viewSize", w, h)
    shader.setFloatUniform("cornerRadius", clampedRadius)
    shader.setFloatUniform("density", density)
    shader.setFloatUniform("bevel", spec.refractionHeight.value * density)
    shader.setFloatUniform("depth", spec.refractionAmount.value * density)
    shader.setFloatUniform("dispersion", spec.dispersion)
    shader.setFloatUniform("zoom", (1f / spec.magnification.coerceAtLeast(0.5f)))
    shader.setFloatUniform("saturation", spec.saturation)
    shader.setFloatUniform("brightness", spec.brightness)
    shader.setFloatUniform("dark", spec.darkFraction)
    shader.setFloatUniform("dimming", spec.dimming)
    if (spec.tint.isSpecified) {
        shader.setFloatUniform("tint", spec.tint.red, spec.tint.green, spec.tint.blue, spec.tint.alpha)
    } else {
        shader.setFloatUniform("tint", 0f, 0f, 0f, 0f)
    }
    shader.setFloatUniform("light", lx, ly)
    shader.setFloatUniform("highlight", spec.highlightIntensity)
    shader.setFloatUniform("glow", pressGlow)

    val glassEffect = RenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    val blurPx = spec.blurRadius.value * density
    val sigma = blurPx * 0.57735f + 0.5f
    return if (blurPx > 0.25f && sigma >= 0.6f) {
        val blur = RenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
        RenderEffect.createChainEffect(glassEffect, blur)
    } else {
        glassEffect
    }
}

/**
 * Draws a real Vitro-calibrated Liquid Glass surface (refraction + blur + specular rim +
 * soft shadow) over the nearest [LocalVitroBackdrop] when available on Android 13+,
 * falling back cleanly to a calibrated translucent glass surface on older APIs or when no
 * backdrop host is present.
 */
@Composable
fun VitroRealGlassBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    spec: VitroGlassSpec = VitroGlassSpec.Regular,
    pressProgressProvider: () -> Float = { 0f },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalVitroBackdrop.current
    val density = LocalDensity.current
    val densityPx = density.density
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val shadowOffsetPx = with(density) { spec.shadowOffset.toPx() }

    val canUseAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null
    val runtimeShader = remember(canUseAgsl) {
        if (canUseAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(VITRO_SINGLE_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    var myWindowOrigin by remember { mutableStateOf(Offset.Zero) }
    var mySize by remember { mutableStateOf(Size.Zero) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                myWindowOrigin = coords.positionInWindow()
                mySize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
            .drawBehind {
                if (spec.shadowOpacity > 0.005f) {
                    val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                    val cr = CornerRadius(r, r)
                    drawRoundRect(
                        color = Color.Black.copy(alpha = spec.shadowOpacity * 0.55f),
                        topLeft = Offset(0f, shadowOffsetPx * 0.45f),
                        size = size,
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = spec.shadowOpacity * 0.35f),
                        topLeft = Offset(-1.dp.toPx(), shadowOffsetPx * 0.85f),
                        size = Size(size.width + 2.dp.toPx(), size.height + 1.dp.toPx()),
                        cornerRadius = CornerRadius(r + 1.dp.toPx(), r + 1.dp.toPx())
                    )
                }
            },
        contentAlignment = contentAlignment
    ) {
        if (runtimeShader != null && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val cachedStaticEffect = remember(runtimeShader, spec, mySize, cornerRadiusPx, densityPx) {
                if (mySize.width > 1f && mySize.height > 1f) {
                    runCatching {
                        buildVitroRenderEffect(
                            shader = runtimeShader,
                            spec = spec,
                            size = mySize,
                            cornerRadiusPx = cornerRadiusPx,
                            density = densityPx,
                            pressGlow = 0f
                        ).asComposeRenderEffect()
                    }.getOrNull()
                } else {
                    null
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val press = pressProgressProvider().coerceIn(0f, 1.2f)
                        compositingStrategy = CompositingStrategy.Offscreen
                        renderEffect = if (press > 0.005f && size.width > 1f && size.height > 1f) {
                            runCatching {
                                buildVitroRenderEffect(
                                    shader = runtimeShader,
                                    spec = spec,
                                    size = size,
                                    cornerRadiusPx = cornerRadiusPx,
                                    density = densityPx,
                                    pressGlow = 0.07f * press
                                ).asComposeRenderEffect()
                            }.getOrNull() ?: cachedStaticEffect
                        } else {
                            cachedStaticEffect
                        }
                    }
                    .drawBehind {
                        if (backdrop.sizePx.width > 0 && backdrop.sizePx.height > 0) {
                            val dx = myWindowOrigin.x - backdrop.originInWindow.x
                            val dy = myWindowOrigin.y - backdrop.originInWindow.y
                            clipRect(0f, 0f, size.width, size.height) {
                                translate(left = -dx, top = -dy) {
                                    drawLayer(backdrop.layer)
                                }
                            }
                        } else {
                            val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.09f),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                    }
            )
            // Crisp hairline specular overlay for ultra-clean optical definition over dark backgrounds
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val stroke = 0.85.dp.toPx()
                        val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                        val rimBrush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.34f * spec.highlightIntensity),
                                Color.White.copy(alpha = 0.11f),
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.24f * spec.highlightIntensity),
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                        drawRoundRect(
                            brush = rimBrush,
                            topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                            size = Size(
                                (size.width - stroke).coerceAtLeast(0f),
                                (size.height - stroke).coerceAtLeast(0f)
                            ),
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(width = stroke)
                        )
                    }
            )
        } else {
            // Clean fallback for API 26–32 or screens without a VitroBackdrop
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                        val cr = CornerRadius(r, r)
                        val tintOverlay = if (spec.tint.isSpecified) spec.tint else Color.Transparent
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.13f),
                                0.5f to Color.White.copy(alpha = 0.08f),
                                1f to Color.White.copy(alpha = 0.05f)
                            ),
                            cornerRadius = cr
                        )
                        if (tintOverlay.alpha > 0f) {
                            drawRoundRect(color = tintOverlay, cornerRadius = cr)
                        }
                        val press = pressProgressProvider().coerceIn(0f, 1.2f)
                        if (press > 0.01f) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.10f * press),
                                cornerRadius = cr
                            )
                        }
                        val stroke = 0.9.dp.toPx()
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.20f)
                                )
                            ),
                            topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                            size = Size(
                                (size.width - stroke).coerceAtLeast(0f),
                                (size.height - stroke).coerceAtLeast(0f)
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = stroke)
                        )
                    }
            )
        }

        content()
    }
}
