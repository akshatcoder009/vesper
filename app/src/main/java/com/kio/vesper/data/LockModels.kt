package com.kio.vesper.data

enum class LockMethod(val title: String, val description: String) {
    PIN("PIN", "Unlock with a 4 to 8 digit numeric PIN"),
    PATTERN("Pattern", "Unlock by connecting at least 4 dots on a 3×3 grid")
}

enum class RelockTimeout(
    val label: String,
    val subtitle: String,
    val durationMs: Long
) {
    IMMEDIATE(
        label = "Immediately",
        subtitle = "Re-locks as soon as you leave the app",
        durationMs = 0L
    ),
    AFTER_SCREEN_OFF(
        label = "When screen turns off",
        subtitle = "Stays unlocked until your screen turns off",
        durationMs = -1L
    ),
    ONE_MINUTE(
        label = "1 minute",
        subtitle = "Re-locks 1 minute after unlocking",
        durationMs = 60_000L
    ),
    FIVE_MINUTES(
        label = "5 minutes",
        subtitle = "Re-locks 5 minutes after unlocking",
        durationMs = 5 * 60_000L
    ),
    FIFTEEN_MINUTES(
        label = "15 minutes",
        subtitle = "Re-locks 15 minutes after unlocking",
        durationMs = 15 * 60_000L
    ),
    THIRTY_MINUTES(
        label = "30 minutes",
        subtitle = "Re-locks 30 minutes after unlocking",
        durationMs = 30 * 60_000L
    ),
    ONE_HOUR(
        label = "1 hour",
        subtitle = "Re-locks 1 hour after unlocking",
        durationMs = 60 * 60_000L
    )
}

enum class GlassStyle(
    val label: String,
    val subtitle: String
) {
    FULL_GLASSY(
        label = "Full Glassy",
        subtitle = "Refractive crystal glass on search and dock"
    ),
    BLURRED_FROST(
        label = "Blurred",
        subtitle = "Soft frosted diffusion across search and dock"
    )
}

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isLocked: Boolean
)

data class LockSettingsState(
    val setupCompleted: Boolean = false,
    val lockMethod: LockMethod = LockMethod.PIN,
    val pinLength: Int = 4,
    val lockedPackages: Set<String> = emptySet(),
    val relockTimeout: RelockTimeout = RelockTimeout.IMMEDIATE,
    val lockSelf: Boolean = true,
    val maxBrightness: Boolean = false,
    val showAppInfo: Boolean = true,
    val hapticFeedback: Boolean = true,
    val glassStyle: GlassStyle = GlassStyle.FULL_GLASSY,
    val failedAttempts: Int = 0,
    val lockoutUntilElapsed: Long = 0L
)
