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
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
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
    primary = Color(0xFFD4B483),
    onPrimary = Color(0xFF1A150E),
    primaryContainer = Color(0xFF282219),
    onPrimaryContainer = Color(0xFFF2ECE1),
    secondary = Color(0xFF9EA2AB),
    onSecondary = Color(0xFF16181D),
    secondaryContainer = Color(0xFF1E2127),
    onSecondaryContainer = Color(0xFFE7E5E0),
    tertiary = Color(0xFF6E9B84),
    onTertiary = Color(0xFF0E1B15),
    tertiaryContainer = Color(0xFF1A2921),
    onTertiaryContainer = Color(0xFFD7EAE0),
    error = Color(0xFFD47A5C),
    onError = Color(0xFF29120B),
    errorContainer = Color(0xFF3A1D15),
    onErrorContainer = Color(0xFFF6DCD4),
    surface = Color(0xFF0A0B0D),
    onSurface = Color(0xFFF2F0EC),
    onSurfaceVariant = Color(0xFF8C8D94),
    surfaceContainerLowest = Color(0xFF060708),
    surfaceContainerLow = Color(0xFF101216),
    surfaceContainer = Color(0xFF15171C),
    surfaceContainerHigh = Color(0xFF1C1F26),
    surfaceContainerHighest = Color(0xFF23262E),
    outline = Color(0xFF565961),
    outlineVariant = Color(0xFF23262C)
)

@Immutable
data class VesperIosPalette(
    val iosGreen: Color = Color(0xFF6E9B84),
    val iosRed: Color = Color(0xFFD47A5C),
    val iosAmber: Color = Color(0xFFD4B483),
    val iosBlue: Color = Color(0xFF7B93A8),
    val iosTeal: Color = Color(0xFF6E9B84),
    val iosSilver: Color = Color(0xFFD8D5CE),
    val groupedSurface: Color = Color(0xFF15171C).copy(alpha = 0.82f),
    val groupedSurfaceBorder: Color = Color(0xFFF2F0EC).copy(alpha = 0.09f),
    val separator: Color = Color.White.copy(alpha = 0.07f),
    val secondaryLabel: Color = Color(0xFF8C8D94),
    val tertiaryLabel: Color = Color(0xFF5E6068),
    // Obsidian Titanium & Warm Champagne vault tokens
    val vaultCanvas: Color = Color(0xFF0A0B0D),
    val vaultCardSurface: Color = Color(0xFF15171C),
    val vaultCardBorder: Color = Color(0xFFF2F0EC).copy(alpha = 0.08f),
    val vaultPrimaryText: Color = Color(0xFFF2F0EC),
    val vaultSecondaryText: Color = Color(0xFF8C8D94),
    val vaultMutedIcon: Color = Color(0xFF6B6D74),
    val vaultLockAccent: Color = Color(0xFFD4B483),
    val vaultLockGlowFill: Color = Color(0xFF211D16),
    val vaultLockGlowBorder: Color = Color(0xFFD4B483).copy(alpha = 0.28f),
    val vaultStatusArmedBg: Color = Color(0xFF171512),
    val vaultStatusArmedBorder: Color = Color(0xFFD4B483).copy(alpha = 0.28f),
    val vaultSlideTrack: Color = Color(0xFF060708),
    val vaultCapsuleUnlockedBg: Color = Color(0xFF17191E),
    val vaultCapsuleUnlockedBorder: Color = Color(0xFFF2F0EC).copy(alpha = 0.09f),
    val vaultCapsuleLockedBg: Color = Color(0xFF211D16),
    val vaultCapsuleLockedBorder: Color = Color(0xFFD4B483).copy(alpha = 0.55f),
    val vaultDockTint: Color = Color(0xFF15171C).copy(alpha = 0.72f),
    val vaultDockFallbackScrim: Color = Color(0xEB15171C),
    val vaultDockActiveTab: Color = Color(0xFFF2F0EC).copy(alpha = 0.12f),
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
val LocalPowerSaveMode = staticCompositionLocalOf { false }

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

    var powerSaveMode by remember(context) {
        mutableStateOf(readPowerSaveMode(context))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                powerSaveMode = readPowerSaveMode(context)
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalPowerSaveMode provides powerSaveMode,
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

private fun readPowerSaveMode(context: Context): Boolean {
    return runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }.getOrDefault(false)
}

@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current
