package com.slotwise.fieldhud.ui

import com.slotwise.fieldhud.model.SlaKind
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ClockTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm'Z'", Locale.US).withZone(ZoneOffset.UTC)

private val ClockSecondsFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss'Z'", Locale.US).withZone(ZoneOffset.UTC)

private val ShiftDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.US).withZone(ZoneOffset.UTC)

data class SlaCountdown(
    val value: String,
    val status: String,
    val overdue: Boolean,
)

fun formatClockTime(epochMs: Long): String = ClockTimeFormatter.format(Instant.ofEpochMilli(epochMs))

fun formatNoteTime(epochMs: Long): String = ClockSecondsFormatter.format(Instant.ofEpochMilli(epochMs))

fun formatShiftDate(epochMs: Long): String =
    ShiftDateFormatter.format(Instant.ofEpochMilli(epochMs)).uppercase(Locale.US)

fun formatSlaWindowLabel(kind: SlaKind, windowMinutes: Int): String {
    val duration = when {
        windowMinutes > 0 && windowMinutes % 60 == 0 -> "${windowMinutes / 60}h"
        else -> "${windowMinutes}m"
    }
    return "$duration ${kind.name}"
}

fun slaCountdown(dueAtEpochMs: Long, nowEpochMs: Long): SlaCountdown {
    val remainingMs = dueAtEpochMs - nowEpochMs
    if (remainingMs > 0L) {
        val minutes = (remainingMs + 59_999L) / 60_000L
        return SlaCountdown(value = formatDurationMinutes(minutes), status = "LEFT", overdue = false)
    }
    if (remainingMs == 0L) {
        return SlaCountdown(value = "0m", status = "DUE NOW", overdue = false)
    }
    val overdueMinutes = (-remainingMs + 59_999L) / 60_000L
    return SlaCountdown(
        value = formatDurationMinutes(overdueMinutes),
        status = "OVERDUE",
        overdue = true,
    )
}

private fun formatDurationMinutes(totalMinutes: Long): String {
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
        hours > 0L -> "${hours}h"
        else -> "${minutes}m"
    }
}
