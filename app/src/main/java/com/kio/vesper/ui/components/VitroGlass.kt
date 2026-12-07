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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kio.vesper.ui.theme.LocalPowerSaveMode
import kotlin.math.abs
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
    val fallbackScrimColor: Color = Color.Unspecified,
) {
    fun tint(color: Color): VitroGlassSpec = copy(tint = color)
    fun dimmed(opacity: Float = 0.30f): VitroGlassSpec = copy(dimming = opacity)

    companion object {
        val Regular = VitroGlassSpec()
        val Clear = VitroGlassSpec(
            blurRadius = 1.6.dp,
            refractionHeight = 12.dp,
            refractionAmount = 26.dp,
            dispersion = 0.06f,
            saturation = 1.14f,
            brightness = 0.24f,
            darkFraction = 0.70f,
            highlightIntensity = 1.18f,
            shadowOpacity = 0.22f,
        )
        val Prominent = VitroGlassSpec(
            blurRadius = 2.0.dp,
            refractionHeight = 13.dp,
            refractionAmount = 26.dp,
            dispersion = 0.055f,
            saturation = 1.22f,
            brightness = 0.34f,
            darkFraction = 0.72f,
            tint = Color(0xFFD6E2F0).copy(alpha = 0.09f),
            highlightIntensity = 1.22f,
            shadowOpacity = 0.26f,
        )
    }
}

@Stable
class VitroBackdropState internal constructor(
    internal val layer: GraphicsLayer,
    internal var invalidator: () -> Unit = {}
) {
    internal var originInWindow: Offset = Offset.Zero
    internal var sizePx: IntSize = IntSize.Zero
    internal var coords: LayoutCoordinates? = null
}

private class VitroOriginHolder {
    var origin: Offset = Offset.Zero
    var coords: LayoutCoordinates? = null
}

private class VitroEffectCache {
    var size: Size = Size.Zero
    var spec: VitroGlassSpec? = null
    var cornerRadiusPx: Float = -1f
    var densityPx: Float = -1f
    var staticEffect: androidx.compose.ui.graphics.RenderEffect? = null
}

val LocalVitroBackdrop = staticCompositionLocalOf<VitroBackdropState?> { null }

@Composable
fun rememberVitroBackdrop(
    invalidator: () -> Unit = {}
): VitroBackdropState {
    val layer = rememberGraphicsLayer()
    val state = remember(layer) { VitroBackdropState(layer) }
    state.invalidator = invalidator
    return state
}

@Composable
fun ProvideVitroBackdrop(
    backdrop: VitroBackdropState?,
    content: @Composable () -> Unit
) {
    if (backdrop != null) {
        CompositionLocalProvider(LocalVitroBackdrop provides backdrop, content = content)
    } else {
        content()
    }
}

/**
 * Records the wrapped content into [backdrop]'s offscreen GPU GraphicsLayer so
 * sibling glass pills/bars floating above it can sample, blur, and refract it.
 */
fun Modifier.vitroBackdropSource(
    backdrop: VitroBackdropState,
    enabled: Boolean = true
): Modifier = if (!enabled) {
    this
} else {
    this
        .onGloballyPositioned { coords ->
            backdrop.coords = coords
            backdrop.originInWindow = coords.positionInWindow()
            backdrop.sizePx = coords.size
        }
        .drawWithContent {
            backdrop.invalidator()
            backdrop.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(backdrop.layer)
        }
}

/**
 * Vitro-style scroll edge softening under floating top/bottom glass chrome.
 * Caches gradient brushes across steady scroll frames to avoid per-frame allocations.
 */
fun Modifier.vitroScrollEdgeFade(
    topHeight: Dp = 0.dp,
    bottomHeight: Dp = 0.dp,
    edgeColor: Color = Color(0xFF06080B),
    topVisible: Boolean = true,
    bottomVisible: Boolean = true,
    topHeightCollapsePxProvider: () -> Float = { 0f },
): Modifier = drawWithCache {
    var cachedTopPx = -1f
    var cachedTopBrush: Brush? = null
    val topColors = listOf(
        edgeColor.copy(alpha = 0.92f),
        edgeColor.copy(alpha = 0.58f),
        Color.Transparent
    )
    val bottomPx = if (bottomVisible) bottomHeight.toPx() else 0f
    val bottomStartY = (size.height - bottomPx).coerceAtLeast(0f)
    val bottomBrush = if (bottomPx > 1f) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.48f to edgeColor.copy(alpha = 0.55f),
            1f to edgeColor.copy(alpha = 0.92f),
            startY = bottomStartY,
            endY = size.height
        )
    } else null

    onDrawWithContent {
        drawContent()
        val topPx = if (topVisible) {
            (topHeight.toPx() - topHeightCollapsePxProvider()).coerceAtLeast(0f)
        } else 0f
        if (topPx > 1f) {
            if (cachedTopBrush == null || abs(topPx - cachedTopPx) > 0.5f) {
                cachedTopPx = topPx
                cachedTopBrush = Brush.verticalGradient(
                    0f to topColors[0],
                    0.55f to topColors[1],
                    1f to topColors[2],
                    startY = 0f,
                    endY = topPx
                )
            }
            cachedTopBrush?.let {
                drawRect(
                    brush = it,
                    topLeft = Offset.Zero,
                    size = Size(size.width, topPx)
                )
            }
        }
        if (bottomBrush != null && bottomPx > 1f) {
            drawRect(
                brush = bottomBrush,
                topLeft = Offset(0f, bottomStartY),
                size = Size(size.width, size.height - bottomStartY)
            )
        }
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
    val sigma = (blurPx * 0.50f + 0.5f).coerceAtMost(35f)
    return if (blurPx > 0.25f && sigma >= 0.6f) {
        val blur = RenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
        RenderEffect.createChainEffect(glassEffect, blur)
    } else {
        glassEffect
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun buildBackdropBlurEffect(
    blurRadius: Dp,
    density: Float,
): RenderEffect? {
    val blurPx = blurRadius.value * density
    val sigma = (blurPx * 0.50f + 0.5f).coerceAtMost(35f)
    return if (blurPx > 0.25f && sigma >= 0.6f) {
        RenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
    } else {
        null
    }
}

/**
 * Draws a real Vitro-calibrated Liquid Glass surface (refraction + blur + specular rim +
 * soft shadow) over the nearest [LocalVitroBackdrop] when available on Android 13+,
 * real-time RenderEffect blur on Android 12 (API 31–32), and a calibrated frosted scrim
 * fallback on API 26–30.
 */
@Composable
fun VitroRealGlassBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    spec: VitroGlassSpec = VitroGlassSpec.Regular,
    pressProgressProvider: () -> Float = { 0f },
    drawInvalidator: () -> Unit = {},
    borderWidth: Dp = 0.85.dp,
    verticalRimColors: List<Color>? = null,
    shadowElevation: Dp = 0.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalVitroBackdrop.current
    val lowPowerMode = LocalPowerSaveMode.current
    val density = LocalDensity.current
    val densityPx = density.density
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val shadowOffsetPx = with(density) { spec.shadowOffset.toPx() }
    val clipShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    val allowLiveBackdrop = backdrop != null && !lowPowerMode
    val wantsRefraction = spec.refractionAmount > 0.1.dp
    val canUseAgsl = allowLiveBackdrop && wantsRefraction && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val canUseApi31Blur = allowLiveBackdrop && !canUseAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val runtimeShader = remember(canUseAgsl) {
        if (canUseAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(VITRO_SINGLE_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val originHolder = remember { VitroOriginHolder() }
    val effectCache = remember { VitroEffectCache() }
    val glassLayer = if (canUseAgsl || canUseApi31Blur) rememberGraphicsLayer() else null

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = clipShape,
                        clip = false,
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                val cr = CornerRadius(r, r)
                val expandedCr = CornerRadius(r + 1.dp.toPx(), r + 1.dp.toPx())
                val padX = 1.dp.toPx()
                val padY = 1.dp.toPx()
                val c1 = Color.Black.copy(alpha = spec.shadowOpacity * 0.55f)
                val c2 = Color.Black.copy(alpha = spec.shadowOpacity * 0.35f)
                onDrawBehind {
                    if (shadowElevation <= 0.dp && spec.shadowOpacity > 0.005f) {
                        drawRoundRect(
                            color = c1,
                            topLeft = Offset(0f, shadowOffsetPx * 0.45f),
                            size = size,
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = c2,
                            topLeft = Offset(-padX, shadowOffsetPx * 0.85f),
                            size = Size(size.width + padX * 2f, size.height + padY),
                            cornerRadius = expandedCr
                        )
                    }
                }
            },
        contentAlignment = contentAlignment
    ) {
        if (runtimeShader != null && backdrop != null && glassLayer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .onGloballyPositioned { coords ->
                        originHolder.coords = coords
                        originHolder.origin = coords.positionInWindow()
                    }
                    .drawBehind {
                        backdrop.invalidator()
                        drawInvalidator()
                        val press = pressProgressProvider().coerceIn(0f, 1.2f)
                        if (backdrop.sizePx.width > 0 && backdrop.sizePx.height > 0 && size.width > 1f && size.height > 1f) {
                            val effect = if (press > 0.005f) {
                                runCatching {
                                    buildVitroRenderEffect(
                                        shader = runtimeShader,
                                        spec = spec,
                                        size = size,
                                        cornerRadiusPx = cornerRadiusPx,
                                        density = densityPx,
                                        pressGlow = 0.07f * press
                                    ).asComposeRenderEffect()
                                }.getOrNull() ?: effectCache.staticEffect
                            } else {
                                if (effectCache.staticEffect == null ||
                                    effectCache.size != size ||
                                    effectCache.spec != spec ||
                                    effectCache.cornerRadiusPx != cornerRadiusPx ||
                                    effectCache.densityPx != densityPx
                                ) {
                                    effectCache.staticEffect = runCatching {
                                        buildVitroRenderEffect(
                                            shader = runtimeShader,
                                            spec = spec,
                                            size = size,
                                            cornerRadiusPx = cornerRadiusPx,
                                            density = densityPx,
                                            pressGlow = 0f
                                        ).asComposeRenderEffect()
                                    }.getOrNull()
                                    effectCache.size = size
                                    effectCache.spec = spec
                                    effectCache.cornerRadiusPx = cornerRadiusPx
                                    effectCache.densityPx = densityPx
                                }
                                effectCache.staticEffect
                            }

                            var dx = originHolder.origin.x - backdrop.originInWindow.x
                            var dy = originHolder.origin.y - backdrop.originInWindow.y
                            var sx = 1f
                            var sy = 1f
                            val bCoords = backdrop.coords
                            val mCoords = originHolder.coords
                            if (bCoords != null && bCoords.isAttached && mCoords != null && mCoords.isAttached) {
                                val topLeft = bCoords.localPositionOf(mCoords, Offset.Zero)
                                val bottomRight = bCoords.localPositionOf(mCoords, Offset(size.width, size.height))
                                dx = topLeft.x
                                dy = topLeft.y
                                sx = ((bottomRight.x - topLeft.x) / size.width).takeIf { it > 0.05f } ?: 1f
                                sy = ((bottomRight.y - topLeft.y) / size.height).takeIf { it > 0.05f } ?: 1f
                            }

                            glassLayer.compositingStrategy = CompositingStrategy.Offscreen
                            glassLayer.renderEffect = effect
                            glassLayer.record {
                                clipRect(0f, 0f, size.width, size.height) {
                                    if (abs(sx - 1f) < 0.002f && abs(sy - 1f) < 0.002f) {
                                        translate(left = -dx, top = -dy) {
                                            drawLayer(backdrop.layer)
                                        }
                                    } else {
                                        scale(scaleX = 1f / sx, scaleY = 1f / sy, pivot = Offset.Zero) {
                                            translate(left = -dx, top = -dy) {
                                                drawLayer(backdrop.layer)
                                            }
                                        }
                                    }
                                }
                            }
                            drawLayer(glassLayer)
                        } else {
                            val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.09f),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                    }
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .vitroSpecularRim(
                        cornerRadiusPx = cornerRadiusPx,
                        borderWidth = borderWidth,
                        verticalRimColors = verticalRimColors,
                        highlightIntensity = spec.highlightIntensity,
                        detailedDefault = true
                    )
            )
        } else if (canUseApi31Blur && backdrop != null && glassLayer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val api31Blur = remember(spec.blurRadius, densityPx) {
                runCatching { buildBackdropBlurEffect(spec.blurRadius, densityPx)?.asComposeRenderEffect() }.getOrNull()
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(clipShape)
                    .onGloballyPositioned { coords ->
                        originHolder.coords = coords
                        originHolder.origin = coords.positionInWindow()
                    }
                    .drawBehind {
                        backdrop.invalidator()
                        drawInvalidator()
                        if (backdrop.sizePx.width > 0 && backdrop.sizePx.height > 0 && size.width > 1f && size.height > 1f) {
                            var dx = originHolder.origin.x - backdrop.originInWindow.x
                            var dy = originHolder.origin.y - backdrop.originInWindow.y
                            var sx = 1f
                            var sy = 1f
                            val bCoords = backdrop.coords
                            val mCoords = originHolder.coords
                            if (bCoords != null && bCoords.isAttached && mCoords != null && mCoords.isAttached) {
                                val topLeft = bCoords.localPositionOf(mCoords, Offset.Zero)
                                val bottomRight = bCoords.localPositionOf(mCoords, Offset(size.width, size.height))
                                dx = topLeft.x
                                dy = topLeft.y
                                sx = ((bottomRight.x - topLeft.x) / size.width).takeIf { it > 0.05f } ?: 1f
                                sy = ((bottomRight.y - topLeft.y) / size.height).takeIf { it > 0.05f } ?: 1f
                            }
                            glassLayer.compositingStrategy = CompositingStrategy.Offscreen
                            glassLayer.renderEffect = api31Blur
                            glassLayer.record {
                                clipRect(0f, 0f, size.width, size.height) {
                                    if (abs(sx - 1f) < 0.002f && abs(sy - 1f) < 0.002f) {
                                        translate(left = -dx, top = -dy) {
                                            drawLayer(backdrop.layer)
                                        }
                                    } else {
                                        scale(scaleX = 1f / sx, scaleY = 1f / sy, pivot = Offset.Zero) {
                                            translate(left = -dx, top = -dy) {
                                                drawLayer(backdrop.layer)
                                            }
                                        }
                                    }
                                }
                            }
                            drawLayer(glassLayer)
                        }
                    }
            )
            val tintFill = if (spec.tint.isSpecified) spec.tint else Color(0xFF16161A).copy(alpha = 0.68f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(clipShape)
                    .drawBehind {
                        val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                        val cr = CornerRadius(r, r)
                        drawRoundRect(color = tintFill, cornerRadius = cr)
                        val press = pressProgressProvider().coerceIn(0f, 1.2f)
                        if (press > 0.01f) {
                            drawRoundRect(color = Color.White.copy(alpha = 0.08f * press), cornerRadius = cr)
                        }
                    }
                    .vitroSpecularRim(
                        cornerRadiusPx = cornerRadiusPx,
                        borderWidth = borderWidth,
                        verticalRimColors = verticalRimColors,
                        highlightIntensity = spec.highlightIntensity,
                        detailedDefault = false
                    )
            )
        } else {
            // API < 31, low-power fast path, or no backdrop host: calibrated single-pass frosted scrim
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
                        val cr = CornerRadius(r, r)
                        val fallbackBrush = if (!spec.fallbackScrimColor.isSpecified) {
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.13f),
                                0.5f to Color.White.copy(alpha = 0.08f),
                                1f to Color.White.copy(alpha = 0.05f)
                            )
                        } else null
                        val tintOverlay = if (spec.tint.isSpecified) spec.tint else Color.Transparent
                        onDrawBehind {
                            if (spec.fallbackScrimColor.isSpecified) {
                                drawRoundRect(color = spec.fallbackScrimColor, cornerRadius = cr)
                            } else if (fallbackBrush != null) {
                                drawRoundRect(brush = fallbackBrush, cornerRadius = cr)
                                if (tintOverlay.alpha > 0f) {
                                    drawRoundRect(color = tintOverlay, cornerRadius = cr)
                                }
                            }
                            val press = pressProgressProvider().coerceIn(0f, 1.2f)
                            if (press > 0.01f) {
                                drawRoundRect(color = Color.White.copy(alpha = 0.10f * press), cornerRadius = cr)
                            }
                        }
                    }
                    .vitroSpecularRim(
                        cornerRadiusPx = cornerRadiusPx,
                        borderWidth = borderWidth,
                        verticalRimColors = verticalRimColors,
                        highlightIntensity = spec.highlightIntensity,
                        detailedDefault = false
                    )
            )
        }

        content()
    }
}

private fun Modifier.vitroSpecularRim(
    cornerRadiusPx: Float,
    borderWidth: Dp,
    verticalRimColors: List<Color>?,
    highlightIntensity: Float,
    detailedDefault: Boolean
): Modifier = drawWithCache {
    val strokePx = borderWidth.toPx()
    val strokeStyle = Stroke(width = strokePx)
    val r = cornerRadiusPx.coerceAtMost(min(size.width, size.height) * 0.5f)
    val cr = CornerRadius(r, r)
    val halfStroke = strokePx * 0.5f
    val rectSize = Size(
        (size.width - strokePx).coerceAtLeast(0f),
        (size.height - strokePx).coerceAtLeast(0f)
    )
    val rimBrush = when {
        verticalRimColors != null -> Brush.verticalGradient(colors = verticalRimColors)
        detailedDefault -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f * highlightIntensity),
                Color.White.copy(alpha = 0.11f),
                Color.White.copy(alpha = 0.05f),
                Color.White.copy(alpha = 0.24f * highlightIntensity)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.20f)
            )
        )
    }
    onDrawBehind {
        drawRoundRect(
            brush = rimBrush,
            topLeft = Offset(halfStroke, halfStroke),
            size = rectSize,
            cornerRadius = cr,
            style = strokeStyle
        )
    }
}
