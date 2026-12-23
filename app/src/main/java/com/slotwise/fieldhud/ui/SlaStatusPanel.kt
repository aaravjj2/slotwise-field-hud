package com.slotwise.fieldhud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.SlaWindow
import com.slotwise.fieldhud.model.WorkOrder

data class NextSlaDeadline(
    val job: WorkOrder,
    val window: SlaWindow,
)

/**
 * Earliest response or restore deadline on active (not completed) work that is
 * still ahead. When every active clock is overdue, returns the most recently
 * missed deadline. Returns null when no active job has SLA clocks.
 */
fun nextSlaDeadline(state: FieldHudUiState): NextSlaDeadline? {
    val now = state.nowEpochMs
    val deadlines = state.jobs
        .filter { it.status != JobStatus.COMPLETED }
        .flatMap { job ->
            listOf(
                NextSlaDeadline(job, job.responseSla),
                NextSlaDeadline(job, job.restoreSla),
            )
        }
    return deadlines.filter { it.window.dueAtEpochMs >= now }.minByOrNull { it.window.dueAtEpochMs }
        ?: deadlines.maxByOrNull { it.window.dueAtEpochMs }
}

const val ON_DECK_LIMIT: Int = 4

/**
 * Top active jobs in SLA order for the Spatial panel. Completed jobs stay in
 * the main queue, so the panel only lists work still to do.
 */
fun onDeckJobs(state: FieldHudUiState, limit: Int = ON_DECK_LIMIT): List<WorkOrder> =
    state.orderedJobs.asSequence()
        .filter { it.status != JobStatus.COMPLETED }
        .take(limit)
        .toList()

data class FocusGateStatus(
    val label: String,
    val nextAction: String?,
)

/**
 * Gate summary for the Spatial focus card. The count matches
 * [FieldHudUiState.startGateReasons]; one open reason uses the singular label,
 * and [nextAction] names the first check the tech must clear next. A
 * missing-part hold leaves the missing SKU list to the card.
 */
fun focusGateStatus(job: WorkOrder, gateReasons: List<String>): FocusGateStatus = when {
    job.status == JobStatus.COMPLETED -> FocusGateStatus("WORK COMPLETE", null)
    job.status == JobStatus.IN_PROGRESS -> FocusGateStatus("WORK IN PROGRESS", null)
    job.status == JobStatus.BLOCKED_MISSING_PART -> FocusGateStatus("PART HOLD", null)
    gateReasons.isEmpty() -> FocusGateStatus("START GATE CLEAR", null)
    gateReasons.size == 1 -> FocusGateStatus("1 GATE CHECK OPEN", gateReasons.first())
    else -> FocusGateStatus("${gateReasons.size} GATE CHECKS OPEN", gateReasons.first())
}

/**
 * Compact SLA status panel shown in the PICO Spatial UI Subwindow beside the
 * main planar window. It reads the same [FieldHudUiState] as the HUD, so every
 * queue action and clock refresh is reflected here immediately.
 */
@Composable
fun SlaStatusPanel(
    state: FieldHudUiState,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    val nextDeadline = nextSlaDeadline(state)

    Column(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Surface)
            .border(1.dp, HudPalette.Cyan.copy(alpha = 0.45f), shape)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SLA STATUS",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
                    color = HudPalette.Cyan,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "SPATIAL PANEL · LIVE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                    ),
                    color = HudPalette.TextMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatClockTime(state.nowEpochMs),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 25.sp,
                    ),
                    color = HudPalette.Cyan,
                    maxLines = 1,
                )
                Text(
                    text = formatShiftDate(state.nowEpochMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp,
                    ),
                    color = HudPalette.TextMuted,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelStatTile(
                label = "P1 ACTIVE",
                value = state.p1Count.toString(),
                accent = if (state.p1Count > 0) HudPalette.Emergency else HudPalette.Lime,
                modifier = Modifier.weight(1f),
            )
            PanelStatTile(
                label = "SAFETY HOLDS",
                value = state.safetyHoldCount.toString(),
                accent = if (state.safetyHoldCount > 0) HudPalette.Safety else HudPalette.Lime,
                modifier = Modifier.weight(1f),
            )
            PanelStatTile(
                label = "VAN READY",
                value = "${state.inVanCount}/${state.vanStock.size}",
                accent = if (state.missingSkuCount == 0) HudPalette.Lime else HudPalette.Safety,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(16.dp))
        PanelSectionLabel("NEXT SLA DEADLINE")
        Spacer(Modifier.height(6.dp))
        if (nextDeadline != null) {
            NextDeadlineCard(deadline = nextDeadline, nowEpochMs = state.nowEpochMs)
        } else {
            PanelEmptyRow("No active SLA clocks.")
        }

        val selectedJob = state.selectedJob
        if (selectedJob != null) {
            Spacer(Modifier.height(16.dp))
            PanelSectionLabel("FOCUS · ${selectedJob.id}")
            Spacer(Modifier.height(6.dp))
            FocusJobCard(state = state, job = selectedJob)
        }

        Spacer(Modifier.height(16.dp))
        PanelSectionLabel("ON DECK · SLA ORDER")
        Spacer(Modifier.height(6.dp))
        val onDeck = onDeckJobs(state)
        if (onDeck.isEmpty()) {
            PanelEmptyRow("No active jobs on deck.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                onDeck.forEach { job ->
                    OnDeckRow(
                        job = job,
                        nowEpochMs = state.nowEpochMs,
                        selected = job.id == state.selectedJobId,
                    )
                }
            }
        }

        if (state.missingSkuCount > 0) {
            Spacer(Modifier.height(14.dp))
            MissingStockRow(state = state)
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "OFFLINE · ON-DEVICE STATE · NO NETWORK",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 0.5.sp,
            ),
            color = HudPalette.TextMuted,
        )
    }
}

@Composable
private fun PanelSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.3.sp,
            fontSize = 10.5.sp,
        ),
        color = HudPalette.Cyan,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PanelStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.4f), shape)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 24.sp,
            ),
            color = accent,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                letterSpacing = 0.4.sp,
            ),
            color = accent.copy(alpha = 0.9f),
            maxLines = 1,
        )
    }
}

@Composable
private fun PanelEmptyRow(text: String) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = HudPalette.TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HudPalette.Background.copy(alpha = 0.55f))
            .border(1.dp, HudPalette.Outline, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    )
}

@Composable
private fun NextDeadlineCard(deadline: NextSlaDeadline, nowEpochMs: Long) {
    val job = deadline.job
    val window = deadline.window
    val accent = slaAccentColor(window.dueAtEpochMs, nowEpochMs)
    val countdown = slaCountdown(window.dueAtEpochMs, nowEpochMs)
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.5f), shape)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudTag(
                text = priorityLabel(job.priority),
                color = priorityColor(job.priority),
                filled = true,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = job.id,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                ),
                color = HudPalette.TextSecondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = countdown.value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 29.sp,
                ),
                color = accent,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = countdown.status,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.5.sp,
                ),
                color = accent.copy(alpha = 0.9f),
                maxLines = 1,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = "${formatSlaWindowLabel(window.kind, window.windowMinutes)} · DUE ${formatClockTime(window.dueAtEpochMs)} UTC",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.4.sp,
                fontFamily = FontFamily.Monospace,
            ),
            color = HudPalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = job.title,
            style = MaterialTheme.typography.bodySmall,
            color = HudPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FocusJobCard(state: FieldHudUiState, job: WorkOrder) {
    val shape = RoundedCornerShape(16.dp)
    val gateReasons = state.startGateReasons(job)
    val gate = focusGateStatus(job, gateReasons)
    val gateColor = when {
        job.status == JobStatus.COMPLETED -> HudPalette.Lime
        job.status == JobStatus.IN_PROGRESS -> HudPalette.Lime
        job.status == JobStatus.BLOCKED_MISSING_PART -> HudPalette.Emergency
        gateReasons.isEmpty() -> HudPalette.Lime
        else -> HudPalette.Safety
    }
    val missing = state.missingSkus(job)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HudPalette.Background.copy(alpha = 0.62f))
            .border(1.dp, HudPalette.Outline, shape)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudTag(text = statusLabel(job.status), color = statusColor(job.status))
            Spacer(Modifier.weight(1f))
            HudTag(text = gate.label, color = gateColor)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = job.title,
            style = MaterialTheme.typography.bodyMedium,
            color = HudPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (gate.nextAction != null) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = "NEXT · ${gate.nextAction}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = HudPalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FocusSlaValue(
                window = job.responseSla,
                nowEpochMs = state.slaNow(job),
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
            FocusSlaValue(
                window = job.restoreSla,
                nowEpochMs = state.slaNow(job),
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
        }
        if (missing.isNotEmpty()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = "MISSING · ${missing.joinToString(" + ")}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                ),
                color = HudPalette.Emergency,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FocusSlaValue(
    window: SlaWindow,
    nowEpochMs: Long,
    stopped: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = slaAccentColor(window.dueAtEpochMs, nowEpochMs, stopped)
    val countdown = slaCountdown(window.dueAtEpochMs, nowEpochMs, stopped)
    Column(modifier = modifier) {
        Text(
            text = formatSlaWindowLabel(window.kind, window.windowMinutes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 0.4.sp,
            ),
            color = accent,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${countdown.value} ${countdown.status}",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                letterSpacing = 0.sp,
            ),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun OnDeckRow(job: WorkOrder, nowEpochMs: Long, selected: Boolean) {
    val shape = RoundedCornerShape(12.dp)
    val accent = priorityColor(job.priority)
    val window =
        if (job.responseSla.dueAtEpochMs <= job.restoreSla.dueAtEpochMs) {
            job.responseSla
        } else {
            job.restoreSla
        }
    val slaAccent = slaAccentColor(window.dueAtEpochMs, nowEpochMs)
    val countdown = slaCountdown(window.dueAtEpochMs, nowEpochMs)
    val borderColor = if (selected) HudPalette.Cyan else HudPalette.Outline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) HudPalette.SurfaceRaised else HudPalette.Background.copy(alpha = 0.55f))
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = job.id,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.4.sp,
                ),
                color = HudPalette.TextPrimary,
                maxLines = 1,
            )
            Text(
                text = "${job.priority.code} · ${statusLabel(job.status)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = HudPalette.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = countdown.value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                ),
                color = slaAccent,
                maxLines = 1,
            )
            Text(
                text = "${formatSlaWindowLabel(window.kind, window.windowMinutes)} · ${countdown.status}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = slaAccent.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MissingStockRow(state: FieldHudUiState) {
    val missing = state.vanStock.filter { !it.inVan }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HudPalette.Emergency.copy(alpha = 0.1f))
            .border(1.dp, HudPalette.Emergency.copy(alpha = 0.45f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = "VAN STOCK · ${missing.size} MISSING",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = HudPalette.Emergency,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = missing.joinToString(" · ") { it.sku },
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 0.3.sp,
            ),
            color = HudPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
