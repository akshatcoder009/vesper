package com.kio.vesper.ui.theme

import android.app.Activity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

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
    error = Color(0xFFFF8A80),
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

private val AppLockShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val AppLockTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.05.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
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

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = SmokedLiquidDarkColors,
            typography = AppLockTypography,
            shapes = AppLockShapes,
            content = content
        )
    }
}

private fun readReducedMotion(context: android.content.Context): Boolean {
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
