package com.slotwise.fieldhud.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.MILLIS_PER_MINUTE
import com.slotwise.fieldhud.model.PriorityTier
import java.util.Locale

/**
 * High-contrast tokens for a dark field HUD. Colours are tuned for quick
 * scanning on a bright or dim headset display.
 */
object HudPalette {
    val Background = Color(0xFF060A11)
    val BackgroundGlow = Color(0xFF0B1B2B)
    val Surface = Color(0xFF0C141F)
    val SurfaceRaised = Color(0xFF132133)
    val SurfaceHigh = Color(0xFF1B2E44)
    val Outline = Color(0xFF2A3F58)
    val OutlineStrong = Color(0xFF3E5878)
    val TextPrimary = Color(0xFFF2F7FC)
    val TextSecondary = Color(0xFFAFC0D5)
    val TextMuted = Color(0xFF7F95AF)
    val OnAccent = Color(0xFF04131A)
    val Cyan = Color(0xFF5FE3FF)
    val CyanDim = Color(0xFF0D3442)
    val Lime = Color(0xFFC7F36B)
    val LimeDim = Color(0xFF25350F)
    val Emergency = Color(0xFFFF5E62)
    val EmergencyDim = Color(0xFF42171B)
    val Urgent = Color(0xFFFFB454)
    val UrgentDim = Color(0xFF3E2A10)
    val Routine = Color(0xFF58DCC0)
    val RoutineDim = Color(0xFF10342F)
    val Safety = Color(0xFFFFD75E)
    val SafetyDim = Color(0xFF3B2F0D)
    val Ice = Color(0xFFB3C7DD)
}

private val HudColorScheme = darkColorScheme(
    primary = HudPalette.Cyan,
    onPrimary = HudPalette.OnAccent,
    primaryContainer = HudPalette.CyanDim,
    onPrimaryContainer = HudPalette.Cyan,
    secondary = HudPalette.Lime,
    onSecondary = HudPalette.OnAccent,
    secondaryContainer = HudPalette.LimeDim,
    onSecondaryContainer = HudPalette.Lime,
    tertiary = HudPalette.Safety,
    onTertiary = HudPalette.OnAccent,
    background = HudPalette.Background,
    onBackground = HudPalette.TextPrimary,
    surface = HudPalette.Surface,
    onSurface = HudPalette.TextPrimary,
    surfaceVariant = HudPalette.SurfaceRaised,
    onSurfaceVariant = HudPalette.TextSecondary,
    outline = HudPalette.Outline,
    outlineVariant = HudPalette.OutlineStrong,
    error = HudPalette.Emergency,
    onError = HudPalette.OnAccent,
    errorContainer = HudPalette.EmergencyDim,
    onErrorContainer = HudPalette.Emergency,
    scrim = Color(0xE6000409),
)

private val HudTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 37.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
)

private val HudShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(15.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SlotwiseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HudColorScheme,
        typography = HudTypography,
        shapes = HudShapes,
        content = content,
    )
}

fun priorityColor(priority: PriorityTier): Color = when (priority) {
    PriorityTier.P1_EMERGENCY -> HudPalette.Emergency
    PriorityTier.P2_URGENT -> HudPalette.Urgent
    PriorityTier.PM_ROUTINE -> HudPalette.Routine
}

fun priorityLabel(priority: PriorityTier): String =
    "${priority.code} · ${priority.label.uppercase(Locale.US)}"

fun statusColor(status: JobStatus): Color = when (status) {
    JobStatus.DISPATCHED -> HudPalette.TextSecondary
    JobStatus.ACCEPTED -> HudPalette.Cyan
    JobStatus.IN_PROGRESS -> HudPalette.Lime
    JobStatus.BLOCKED_MISSING_PART -> HudPalette.Emergency
    JobStatus.COMPLETED -> HudPalette.Ice
}

fun statusLabel(status: JobStatus): String = status.label.uppercase(Locale.US)

fun slaAccentColor(dueAtEpochMs: Long, nowEpochMs: Long, stopped: Boolean = false): Color {
    if (stopped) return HudPalette.Ice
    val remainingMs = dueAtEpochMs - nowEpochMs
    return when {
        remainingMs <= 0L -> HudPalette.Emergency
        remainingMs <= SLA_DUE_SOON_MINUTES * MILLIS_PER_MINUTE -> HudPalette.Safety
        else -> HudPalette.Cyan
    }
}
