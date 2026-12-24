package com.slotwise.fieldhud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slotwise.fieldhud.model.ChecklistItem
import com.slotwise.fieldhud.model.DispatchNote
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.NoteCategory
import com.slotwise.fieldhud.model.SlaWindow
import com.slotwise.fieldhud.model.VanStockItem
import com.slotwise.fieldhud.model.WorkOrder
import java.util.Locale

/**
 * Full job detail sheet. On wide displays it is docked as the right pane; on
 * compact displays the same composable is hosted inside a modal bottom sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobDetailSheet(
    state: FieldHudUiState,
    job: WorkOrder,
    onClose: (() -> Unit)?,
    onAccept: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit,
    onLogOverrun: () -> Unit,
    onFlagMissingPart: () -> Unit,
    onFlagMissingSku: (String) -> Unit,
    onMarkPartInVan: (String) -> Unit,
    onToggleChecklist: (ChecklistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val scrollState = rememberScrollState()
    val missingSkus = state.missingSkus(job)
    val gateReasons = state.startGateReasons(job)
    val nextSku = state.nextInVanSku(job)
    val checklistItems = job.requiredChecklistItems
    val checkedCount = checklistItems.count { job.checklist.isChecked(it) }
    val checklistLocked = job.startedAtEpochMs != null
    val allInVan = missingSkus.isEmpty()
    val slaNowEpochMs = state.slaNow(job)

    LaunchedEffect(job.id) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Surface)
            .border(1.dp, HudPalette.Outline, shape)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "JOB DETAIL",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.8.sp),
                        color = HudPalette.Cyan,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(HudPalette.TextMuted),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = job.id,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp,
                        ),
                        color = HudPalette.TextSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = job.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 25.sp,
                        lineHeight = 30.sp,
                    ),
                    color = HudPalette.TextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = job.siteName,
                    style = MaterialTheme.typography.titleMedium,
                    color = HudPalette.TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = job.siteAddress,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudPalette.TextSecondary,
                )
            }
            if (onClose != null) {
                Spacer(Modifier.width(10.dp))
                CloseButton(onClick = onClose)
            }
        }

        Spacer(Modifier.height(14.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            HudTag(
                text = priorityLabel(job.priority),
                color = priorityColor(job.priority),
                filled = true,
            )
            HudTag(text = statusLabel(job.status), color = statusColor(job.status))
            HudTag(
                text = "EPA 608 · ${job.requiredEpaTier.label.uppercase(Locale.US)}",
                color = HudPalette.Cyan,
            )
            if (job.requiresNfpa70eTwoPerson) {
                HudTag(text = "NFPA 70E · 2-PERSON", color = HudPalette.Safety)
            }
            if (job.isOnSafetyHold) {
                HudTag(
                    text = "SAFETY HOLD · ${job.openSafetyHoldItems.size} OPEN",
                    color = HudPalette.Safety,
                    filled = true,
                )
            }
            if (missingSkus.isNotEmpty()) {
                HudTag(
                    text = "PART MISSING · ${missingSkus.joinToString(" + ")}",
                    color = HudPalette.Emergency,
                    filled = true,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = "SLA WINDOWS",
            trailing = "DUAL CLOCK · UTC",
            accent = HudPalette.Cyan,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SlaClockCard(
                window = job.responseSla,
                nowEpochMs = slaNowEpochMs,
                overrunMinutes = job.overrunMinutes,
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
            SlaClockCard(
                window = job.restoreSla,
                nowEpochMs = slaNowEpochMs,
                overrunMinutes = job.overrunMinutes,
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = "QUICK ACTIONS",
            trailing = job.id,
            accent = HudPalette.Lime,
        )
        Spacer(Modifier.height(8.dp))
        NextActionCueCard(cue = nextActionCue(state, job))
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionButton(
                label = "Accept Job",
                supporting = acceptSupportingText(job),
                enabled = job.status == JobStatus.DISPATCHED,
                onClick = onAccept,
                accent = HudPalette.Cyan,
                solid = true,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "Log +30m Overrun",
                supporting = when {
                    job.status == JobStatus.COMPLETED -> "SLA clocks stopped"
                    job.overrunMinutes > 0 -> "+${job.overrunMinutes}m logged"
                    else -> "Extend both SLA clocks"
                },
                enabled = job.status != JobStatus.COMPLETED,
                onClick = onLogOverrun,
                accent = HudPalette.Safety,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionButton(
                label = "Flag Missing Part",
                supporting = when {
                    job.status == JobStatus.COMPLETED -> "Work complete"
                    nextSku != null -> "Next: $nextSku"
                    else -> "All parts flagged"
                },
                enabled = nextSku != null && job.status != JobStatus.COMPLETED,
                onClick = onFlagMissingPart,
                accent = HudPalette.Emergency,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "Start Job",
                supporting = startSupportingText(job, gateReasons),
                enabled = job.status == JobStatus.ACCEPTED && gateReasons.isEmpty(),
                onClick = onStart,
                accent = HudPalette.Lime,
                solid = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))
        ActionButton(
            label = "Complete Job",
            supporting = completeSupportingText(job),
            enabled = job.status == JobStatus.IN_PROGRESS,
            onClick = onComplete,
            accent = HudPalette.Lime,
            solid = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        StartGatePanel(job = job, gateReasons = gateReasons)

        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = "PRE-START COMPLIANCE",
            trailing = if (checklistLocked) {
                "LOCKED · $checkedCount/${checklistItems.size}"
            } else {
                "$checkedCount/${checklistItems.size} CHECKED"
            },
            accent = if (checkedCount == checklistItems.size) HudPalette.Lime else HudPalette.Safety,
        )
        if (checklistLocked) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Checklist locked when work started at ${job.startedAtEpochMs?.let { formatClockTime(it) } ?: "--"}.",
                style = MaterialTheme.typography.bodySmall,
                color = HudPalette.TextMuted,
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            checklistItems.forEach { item ->
                val checked = job.checklist.isChecked(item)
                val partsBlocked =
                    item == ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN && missingSkus.isNotEmpty() && !checked
                val enabled = !checklistLocked && !partsBlocked
                ChecklistRow(
                    title = item.title,
                    supporting = checklistSupportingText(job, item, missingSkus),
                    checked = checked,
                    enabled = enabled,
                    accent = checklistItemAccent(item, checked, enabled),
                    onClick = { onToggleChecklist(item) },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = "REQUIRED TRUCK STOCK",
            trailing = if (allInVan) "ALL IN VAN" else "${missingSkus.size} MISSING",
            accent = if (allInVan) HudPalette.Lime else HudPalette.Emergency,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            job.requiredSkus.forEach { sku ->
                val stock = state.stockFor(sku)
                RequiredStockRow(
                    sku = sku,
                    stock = stock,
                    actionsEnabled = job.status != JobStatus.COMPLETED,
                    onFlagMissing = { onFlagMissingSku(sku) },
                    onMarkInVan = { onMarkPartInVan(sku) },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = "DISPATCH NOTES",
            trailing = "LOCAL AUDIT · ${job.notes.size}",
            accent = HudPalette.Cyan,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Newest first. Every status change is recorded on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = HudPalette.TextMuted,
        )
        Spacer(Modifier.height(10.dp))
        val newestFirst = job.notes.asReversed()
        if (newestFirst.isEmpty()) {
            Text(
                text = "No local audit notes recorded.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextSecondary,
            )
        } else {
            Column {
                newestFirst.forEach { note ->
                    AuditNoteRow(note = note)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailing: String? = null,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
            color = HudPalette.TextPrimary,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SlaClockCard(
    window: SlaWindow,
    nowEpochMs: Long,
    overrunMinutes: Int,
    stopped: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = slaAccentColor(window.dueAtEpochMs, nowEpochMs, stopped)
    val countdown = slaCountdown(window.dueAtEpochMs, nowEpochMs, stopped)
    val shape = RoundedCornerShape(16.dp)
    val valueFontSize = if (countdown.value.length > 6) 18.sp else 23.sp

    Column(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Background.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.42f), shape)
            .padding(horizontal = 11.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatSlaWindowLabel(window.kind, window.windowMinutes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 0.5.sp,
                ),
                color = accent,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (overrunMinutes > 0) {
                Text(
                    text = "+${overrunMinutes}m",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.2.sp,
                    ),
                    color = HudPalette.Safety,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = countdown.value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = valueFontSize,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.6).sp,
                ),
                color = accent,
                maxLines = 1,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = countdown.status,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.4.sp,
                ),
                color = accent.copy(alpha = 0.9f),
                maxLines = 1,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "DUE ${formatClockTime(window.dueAtEpochMs)}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.4.sp,
            ),
            color = HudPalette.TextMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    supporting: String,
    enabled: Boolean,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val background = when {
        !enabled -> HudPalette.SurfaceRaised.copy(alpha = 0.55f)
        solid -> accent
        else -> accent.copy(alpha = 0.12f)
    }
    val borderColor = when {
        !enabled -> HudPalette.Outline.copy(alpha = 0.6f)
        solid -> accent
        else -> accent.copy(alpha = 0.65f)
    }
    val contentColor = when {
        !enabled -> HudPalette.TextMuted
        solid -> HudPalette.OnAccent
        else -> accent
    }
    val supportingColor = when {
        !enabled -> HudPalette.TextMuted.copy(alpha = 0.8f)
        solid -> HudPalette.OnAccent.copy(alpha = 0.78f)
        else -> HudPalette.TextSecondary
    }

    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                lineHeight = 17.sp,
                letterSpacing = 0.15.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = supporting,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.15.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = supportingColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StartGatePanel(job: WorkOrder, gateReasons: List<String>) {
    val shape = RoundedCornerShape(16.dp)
    val isComplete = job.status == JobStatus.COMPLETED
    val isInProgress = job.status == JobStatus.IN_PROGRESS
    val isClear = !isComplete && !isInProgress && gateReasons.isEmpty()
    val accent = if (isComplete || isInProgress || isClear) HudPalette.Lime else HudPalette.Safety
    val heading = when {
        isComplete -> "WORK COMPLETE"
        isInProgress -> "WORK IN PROGRESS"
        isClear -> "SAFETY GATE CLEAR"
        else -> "START LOCKED · ${gateReasons.size} OPEN"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = heading,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                color = accent,
            )
        }
        Spacer(Modifier.height(6.dp))
        when {
            isComplete -> Text(
                text = "Completed at ${formatClockTime(job.completedAtEpochMs ?: job.lastUpdatedAtEpochMs)}. SLA clocks stopped and the pre-start checklist is locked in the local audit log.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextPrimary,
            )
            isInProgress -> Text(
                text = "Started at ${formatClockTime(job.startedAtEpochMs ?: job.lastUpdatedAtEpochMs)}. The pre-start checklist is locked in the local audit log.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextPrimary,
            )
            isClear -> Text(
                text = "Acceptance, safety checks, and van stock are clear. Start Job is unlocked.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextPrimary,
            )
            else -> gateReasons.forEach { reason ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudPalette.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    supporting: String,
    checked: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    val borderColor = when {
        checked -> accent.copy(alpha = 0.55f)
        enabled -> HudPalette.Outline
        else -> HudPalette.Outline.copy(alpha = 0.5f)
    }
    val background = when {
        checked -> accent.copy(alpha = 0.08f)
        enabled -> HudPalette.Background.copy(alpha = 0.6f)
        else -> HudPalette.SurfaceRaised.copy(alpha = 0.32f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudCheckBox(checked = checked, accent = accent, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (enabled || checked) HudPalette.TextPrimary else HudPalette.TextMuted,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled || checked) HudPalette.TextSecondary else HudPalette.TextMuted,
            )
        }
    }
}

@Composable
private fun HudCheckBox(checked: Boolean, accent: Color, enabled: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    val checkedColor = accent.copy(alpha = if (enabled) 1f else 0.65f)
    val borderColor = when {
        checked -> checkedColor
        enabled -> HudPalette.TextSecondary
        else -> HudPalette.Outline
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(if (checked) checkedColor else Color.Transparent)
            .border(2.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            CheckGlyph(color = HudPalette.OnAccent)
        }
    }
}

@Composable
private fun CheckGlyph(color: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val stroke = 2.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.54f),
            end = Offset(size.width * 0.42f, size.height * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.42f, size.height * 0.80f),
            end = Offset(size.width * 0.88f, size.height * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun RequiredStockRow(
    sku: String,
    stock: VanStockItem?,
    actionsEnabled: Boolean,
    onFlagMissing: () -> Unit,
    onMarkInVan: () -> Unit,
) {
    val inVan = stock?.inVan == true
    val accent = if (inVan) HudPalette.Lime else HudPalette.Emergency
    val shape = RoundedCornerShape(15.dp)
    val binLocation = stock?.binLocation

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HudPalette.Background.copy(alpha = 0.6f))
            .border(1.dp, accent.copy(alpha = 0.38f), shape)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = sku,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.4.sp,
                    ),
                    color = HudPalette.TextPrimary,
                    maxLines = 1,
                )
                if (binLocation != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BIN $binLocation",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp,
                        ),
                        color = HudPalette.TextMuted,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = stock?.name ?: "Unlisted SKU",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextSecondary,
            )
            Spacer(Modifier.height(7.dp))
            HudTag(
                text = if (inVan) "IN VAN" else "MISSING",
                color = accent,
            )
        }
        Spacer(Modifier.width(10.dp))
        StockActionButton(
            label = if (inVan) "Flag missing" else "Mark in van",
            accent = if (inVan) HudPalette.Urgent else HudPalette.Lime,
            enabled = stock != null && actionsEnabled,
            onClick = if (inVan) onFlagMissing else onMarkInVan,
        )
    }
}

@Composable
private fun StockActionButton(
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (enabled) accent.copy(alpha = 0.13f) else HudPalette.SurfaceRaised)
            .border(1.dp, if (enabled) accent.copy(alpha = 0.65f) else HudPalette.Outline, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.1.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = if (enabled) accent else HudPalette.TextMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun AuditNoteRow(note: DispatchNote) {
    val accent = noteAccent(note.category)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(9.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatNoteTime(note.timestampEpochMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.3.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = HudPalette.TextSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                HudTag(text = note.category.label, color = accent)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = note.message,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = HudPalette.TextPrimary,
            )
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(HudPalette.SurfaceRaised)
            .border(1.dp, HudPalette.Outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Close job detail" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 2.4.dp.toPx()
            drawLine(
                color = HudPalette.TextPrimary,
                start = Offset(size.width * 0.15f, size.height * 0.15f),
                end = Offset(size.width * 0.85f, size.height * 0.85f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = HudPalette.TextPrimary,
                start = Offset(size.width * 0.85f, size.height * 0.15f),
                end = Offset(size.width * 0.15f, size.height * 0.85f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun acceptSupportingText(job: WorkOrder): String = when {
    job.status == JobStatus.DISPATCHED -> "Acknowledge dispatch"
    job.acceptedAtEpochMs != null -> "Accepted ${formatClockTime(job.acceptedAtEpochMs)}"
    job.status == JobStatus.BLOCKED_MISSING_PART -> "Restock part first"
    else -> "Already accepted"
}

private fun startSupportingText(job: WorkOrder, gateReasons: List<String>): String = when {
    job.status == JobStatus.COMPLETED -> "Completed ${formatClockTime(job.completedAtEpochMs ?: job.lastUpdatedAtEpochMs)}"
    job.status == JobStatus.IN_PROGRESS -> "Work in progress"
    job.status == JobStatus.BLOCKED_MISSING_PART -> "Resolve part hold"
    gateReasons.isEmpty() -> "Gate clear"
    gateReasons.size == 1 -> "1 check open"
    else -> "${gateReasons.size} checks open"
}

private fun completeSupportingText(job: WorkOrder): String = when (job.status) {
    JobStatus.IN_PROGRESS -> "Close the job and stop SLA clocks"
    JobStatus.COMPLETED -> "Completed ${formatClockTime(job.completedAtEpochMs ?: job.lastUpdatedAtEpochMs)}"
    JobStatus.BLOCKED_MISSING_PART -> "Resolve part hold"
    JobStatus.DISPATCHED, JobStatus.ACCEPTED -> "Start the job first"
}

private fun checklistSupportingText(
    job: WorkOrder,
    item: ChecklistItem,
    missingSkus: List<String>,
): String = when (item) {
    ChecklistItem.EPA_608_TIER_VERIFIED ->
        "Required: EPA Section 608 ${job.requiredEpaTier.label} certification."
    ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED ->
        "June 2026 NFPA 70E two-person energized-panel flag: second safety-trained tech must confirm."
    ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED ->
        "Isolate and lock out energy before work begins."
    ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN -> when {
        missingSkus.isNotEmpty() -> "Blocked: restock ${missingSkus.joinToString(", ")} before verifying."
        job.requiredSkus.size == 1 -> "Required SKU is in the van."
        else -> "All ${job.requiredSkus.size} required SKUs are in the van."
    }
}

private fun checklistItemAccent(item: ChecklistItem, checked: Boolean, enabled: Boolean): Color = when {
    checked -> HudPalette.Lime
    !enabled -> HudPalette.TextMuted
    item == ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED -> HudPalette.Safety
    else -> HudPalette.Cyan
}

private fun noteAccent(category: NoteCategory): Color = when (category) {
    NoteCategory.DISPATCH -> HudPalette.Ice
    NoteCategory.STATUS -> HudPalette.Lime
    NoteCategory.CHECKLIST -> HudPalette.Cyan
    NoteCategory.INVENTORY -> HudPalette.Urgent
    NoteCategory.OVERRUN -> HudPalette.Safety
}
