package com.kio.vesper.ui.theme

import android.app.Activity
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlin.math.min

private val SmokedLiquidDarkColors = darkColorScheme(
    primary = Color(0xFFD6E2F0),
    onPrimary = Color(0xFF0D141C),
    primaryContainer = Color(0xFF253240),
    onPrimaryContainer = Color(0xFFEDF4FC),
    secondary = Color(0xFFB3C0CC),
    onSecondary = Color(0xFF19222B),
    secondaryContainer = Color(0xFF232C36),
    onSecondaryContainer = Color(0xFFE0E8F0),
    tertiary = Color(0xFFA4D4D8),
    onTertiary = Color(0xFF102729),
    tertiaryContainer = Color(0xFF1C3638),
    onTertiaryContainer = Color(0xFFD6F1F3),
    error = Color(0xFFFF453A),
    onError = Color(0xFF4D0D09),
    errorContainer = Color(0xFF6B1A15),
    onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF040507),
    onSurface = Color(0xFFF3F6FA),
    onSurfaceVariant = Color(0xFF9EA7B3),
    surfaceContainerLowest = Color(0xFF020305),
    surfaceContainerLow = Color(0xFF090B0F),
    surfaceContainer = Color(0xFF101319),
    surfaceContainerHigh = Color(0xFF171C24),
    surfaceContainerHighest = Color(0xFF202732),
    outline = Color(0xFF5A636E),
    outlineVariant = Color(0xFF232A34)
)

@Immutable
data class VesperIosPalette(
    val iosGreen: Color = Color(0xFF30D158),
    val iosRed: Color = Color(0xFFFF453A),
    val iosAmber: Color = Color(0xFFFF9F0A),
    val iosBlue: Color = Color(0xFF0A84FF),
    val iosTeal: Color = Color(0xFF64D2FF),
    val iosSilver: Color = Color(0xFFD6E2F0),
    val groupedSurface: Color = Color(0xFF11141B).copy(alpha = 0.72f),
    val groupedSurfaceBorder: Color = Color.White.copy(alpha = 0.14f),
    val separator: Color = Color.White.copy(alpha = 0.085f),
    val secondaryLabel: Color = Color(0xB2EBEBF5),
    val tertiaryLabel: Color = Color(0x52EBEBF5),
)

val LocalVesperIosPalette = staticCompositionLocalOf { VesperIosPalette() }

/**
 * Apple-inspired continuous-curvature rounded rectangle (squircle-blended corners)
 * that smoothly eases straight edges into corner arcs.
 */
@Immutable
class ContinuousRoundedShape(val cornerRadius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { cornerRadius.toPx() }.coerceIn(0f, min(w, h) * 0.5f)
        if (r <= 0.5f) return Outline.Rectangle(Rect(0f, 0f, w, h))

        // When close to a full pill/circle, RoundRect matches Apple's capsule
        val minHalf = min(w, h) * 0.5f
        if (r >= minHalf * 0.92f) {
            return Outline.Rounded(RoundRect(0f, 0f, w, h, CornerRadius(r, r)))
        }

        val ext = min(r * 1.28f, minHalf)
        val c1 = r * 0.44f
        val c2 = r * 0.12f

        val path = Path().apply {
            moveTo(ext, 0f)
            lineTo(w - ext, 0f)
            cubicTo(w - c1, 0f, w - c2, c2, w - c2, c2)
            cubicTo(w, c1, w, ext, w, ext)
            lineTo(w, h - ext)
            cubicTo(w, h - c1, w - c2, h - c2, w - c2, h - c2)
            cubicTo(w - c1, h, w - ext, h, w - ext, h)
            lineTo(ext, h)
            cubicTo(c1, h, c2, h - c2, c2, h - c2)
            cubicTo(0f, h - c1, 0f, h - ext, 0f, h - ext)
            lineTo(0f, ext)
            cubicTo(0f, c1, c2, c2, c2, c2)
            cubicTo(c1, 0f, ext, 0f, ext, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is ContinuousRoundedShape && other.cornerRadius == cornerRadius)

    override fun hashCode(): Int = cornerRadius.hashCode()
}

private val AppLockShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

private val AppLockTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.05).sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun PixelAppLockTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var reducedMotion by remember(context) {
        mutableStateOf(readReducedMotion(context))
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = readReducedMotion(context)
            }
        }
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalVesperIosPalette provides VesperIosPalette()
    ) {
        MaterialTheme(
            colorScheme = SmokedLiquidDarkColors,
            typography = AppLockTypography,
            shapes = AppLockShapes,
            content = content
        )
    }
}

private fun readReducedMotion(context: Context): Boolean {
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    return scale == 0f
}

@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current
