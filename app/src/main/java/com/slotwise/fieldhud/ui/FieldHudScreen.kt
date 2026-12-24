package com.slotwise.fieldhud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.QueueFilter
import com.slotwise.fieldhud.model.SlaWindow
import com.slotwise.fieldhud.model.WorkOrder
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun FieldHudApp(viewModel: FieldHudViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        while (true) {
            delay(20_000L)
            viewModel.refreshClock()
        }
    }

    FieldHudScreen(state = state, viewModel = viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldHudScreen(
    state: FieldHudUiState,
    viewModel: FieldHudViewModel,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(HudPalette.Background),
    ) {
        val wideLayout = maxWidth >= 920.dp
        var compactDetailOpen by rememberSaveable { mutableStateOf(false) }

        HudBackdrop(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(
                    horizontal = if (wideLayout) 20.dp else 14.dp,
                    vertical = if (wideLayout) 16.dp else 12.dp,
                ),
        ) {
            HudTopBar(state = state, compact = !wideLayout)
            Spacer(Modifier.height(if (wideLayout) 16.dp else 10.dp))

            if (wideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    QueuePane(
                        state = state,
                        onSelectJob = { jobId -> viewModel.selectJob(jobId) },
                        onSelectFilter = { filter -> viewModel.setQueueFilter(filter) },
                        showNextActionCue = false,
                        modifier = Modifier
                            .width(392.dp)
                            .fillMaxHeight(),
                    )
                    Spacer(Modifier.width(16.dp))
                    val selectedJob = state.selectedJob
                    if (selectedJob == null) {
                        EmptyDetailPane(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    } else {
                        JobDetailSheet(
                            state = state,
                            job = selectedJob,
                            onClose = null,
                            onAccept = { viewModel.acceptJob(selectedJob.id) },
                            onStart = { viewModel.startJob(selectedJob.id) },
                            onComplete = { viewModel.completeJob(selectedJob.id) },
                            onLogOverrun = { viewModel.logOverrun(selectedJob.id) },
                            onFlagMissingPart = { viewModel.flagMissingPart(selectedJob.id) },
                            onFlagMissingSku = { sku -> viewModel.flagMissingPart(selectedJob.id, sku) },
                            onMarkPartInVan = { sku -> viewModel.markPartInVan(selectedJob.id, sku) },
                            onToggleChecklist = { item -> viewModel.toggleChecklistItem(selectedJob.id, item) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            } else {
                QueuePane(
                    state = state,
                    onSelectJob = { jobId ->
                        viewModel.selectJob(jobId)
                        compactDetailOpen = true
                    },
                    onSelectFilter = { filter -> viewModel.setQueueFilter(filter) },
                    showNextActionCue = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }

        val selectedJob = state.selectedJob
        if (!wideLayout && compactDetailOpen && selectedJob != null) {
            ModalBottomSheet(
                onDismissRequest = { compactDetailOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.Transparent,
                contentColor = HudPalette.TextPrimary,
                scrimColor = Color(0xE6000409),
                tonalElevation = 0.dp,
                dragHandle = { HudSheetDragHandle() },
            ) {
                JobDetailSheet(
                    state = state,
                    job = selectedJob,
                    onClose = { compactDetailOpen = false },
                    onAccept = { viewModel.acceptJob(selectedJob.id) },
                    onStart = { viewModel.startJob(selectedJob.id) },
                    onComplete = { viewModel.completeJob(selectedJob.id) },
                    onLogOverrun = { viewModel.logOverrun(selectedJob.id) },
                    onFlagMissingPart = { viewModel.flagMissingPart(selectedJob.id) },
                    onFlagMissingSku = { sku -> viewModel.flagMissingPart(selectedJob.id, sku) },
                    onMarkPartInVan = { sku -> viewModel.markPartInVan(selectedJob.id, sku) },
                    onToggleChecklist = { item -> viewModel.toggleChecklistItem(selectedJob.id, item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f)
                        .padding(horizontal = 8.dp)
                        .navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun HudBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(HudPalette.Background, HudPalette.BackgroundGlow, HudPalette.Background),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )

        val gridStep = 48.dp.toPx()
        val gridColor = HudPalette.Cyan.copy(alpha = 0.03f)
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
            x += gridStep
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
            y += gridStep
        }

        val glowRadius = size.width * 0.55f
        val glowCenter = Offset(size.width * 0.82f, size.height * 0.06f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(HudPalette.Cyan.copy(alpha = 0.08f), Color.Transparent),
                center = glowCenter,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = glowCenter,
        )
    }
}

@Composable
private fun HudTopBar(state: FieldHudUiState, compact: Boolean) {
    val clockTime = formatClockTime(state.nowEpochMs)
    val shiftDate = formatShiftDate(state.nowEpochMs)

    if (compact) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SLOTWISE FIELD HUD",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.2.sp,
                        ),
                        color = HudPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$shiftDate · UTC",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
                        color = HudPalette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ShiftClockBlock(time = clockTime, compact = true)
            }
            Spacer(Modifier.height(10.dp))
            SummaryStrip(state = state, scrollable = true)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark(modifier = Modifier.size(52.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SLOTWISE FIELD HUD",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 25.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.4.sp,
                    ),
                    color = HudPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "TUESDAY SHIFT · $shiftDate · OFFLINE LOCAL AUDIT · UTC",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                    color = HudPalette.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(14.dp))
            SummaryStrip(state = state, scrollable = false)
            Spacer(Modifier.width(14.dp))
            ShiftClockBlock(time = clockTime, compact = false)
        }
    }
}

@Composable
private fun BrandMark(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.CyanDim)
            .border(1.dp, HudPalette.Cyan.copy(alpha = 0.7f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Box(
                Modifier
                    .width(22.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HudPalette.Cyan),
            )
            Box(
                Modifier
                    .width(14.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HudPalette.TextPrimary),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    Modifier
                        .width(9.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(HudPalette.Lime),
                )
                Box(
                    Modifier
                        .width(8.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(HudPalette.Safety),
                )
            }
        }
    }
}

@Composable
private fun ShiftClockBlock(time: String, compact: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(HudPalette.Surface.copy(alpha = 0.92f))
            .border(1.dp, HudPalette.Cyan.copy(alpha = 0.35f), shape)
            .padding(
                horizontal = if (compact) 9.dp else 15.dp,
                vertical = if (compact) 5.dp else 9.dp,
            ),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = if (compact) "SHIFT · UTC" else "SHIFT CLOCK · UTC",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 9.sp else 10.sp,
                lineHeight = if (compact) 11.sp else 13.sp,
                letterSpacing = 0.8.sp,
            ),
            color = HudPalette.TextMuted,
            maxLines = 1,
        )
        Text(
            text = time,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 19.sp else 26.sp,
                lineHeight = if (compact) 23.sp else 29.sp,
                letterSpacing = (-0.5).sp,
            ),
            color = HudPalette.Cyan,
            maxLines = 1,
        )
    }
}

@Composable
private fun SummaryStrip(state: FieldHudUiState, scrollable: Boolean) {
    val scrollState = rememberScrollState()
    val vanColor = if (state.missingSkuCount == 0) HudPalette.Lime else HudPalette.Safety
    val safetyColor = if (state.safetyHoldCount == 0) HudPalette.Lime else HudPalette.Safety
    val p1Color = if (state.p1Count == 0) HudPalette.TextSecondary else HudPalette.Emergency
    val rowModifier = if (scrollable) {
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    } else {
        Modifier
    }

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryPill(label = "VAN ${state.inVanCount}/${state.vanStock.size} READY", color = vanColor)
        SummaryPill(label = "${state.p1Count} ACTIVE P1", color = p1Color)
        SummaryPill(label = "${state.safetyHoldCount} SAFETY HOLDS", color = safetyColor)
    }
}

@Composable
private fun SummaryPill(label: String, color: Color) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.11f))
            .border(1.dp, color.copy(alpha = 0.42f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun QueuePane(
    state: FieldHudUiState,
    onSelectJob: (String) -> Unit,
    onSelectFilter: (QueueFilter) -> Unit,
    showNextActionCue: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ASSIGNED QUEUE · ${state.visibleJobs.size} SHOWN",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
                    color = HudPalette.Cyan,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Sorted by SLA urgency",
                    style = MaterialTheme.typography.titleLarge,
                    color = HudPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            HudTag(text = "SLA SORTED", color = HudPalette.Cyan)
        }
        Spacer(Modifier.height(10.dp))
        QueueFilterBar(state = state, onSelectFilter = onSelectFilter)
        Spacer(Modifier.height(10.dp))
        if (showNextActionCue) {
            val selectedJob = state.selectedJob
            if (selectedJob != null) {
                NextActionCueCard(cue = nextActionCue(state, selectedJob))
                Spacer(Modifier.height(10.dp))
            }
        }

        if (state.visibleJobs.isEmpty()) {
            EmptyQueue(
                filter = state.queueFilter,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(items = state.visibleJobs, key = { job -> job.id }) { job ->
                    JobQueueCard(
                        job = job,
                        state = state,
                        selected = job.id == state.selectedJobId,
                        onClick = { onSelectJob(job.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueFilterBar(
    state: FieldHudUiState,
    onSelectFilter: (QueueFilter) -> Unit,
) {
    val containerShape = RoundedCornerShape(15.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(HudPalette.Surface.copy(alpha = 0.92f))
            .border(1.dp, HudPalette.Outline, containerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QueueFilter.entries.forEach { filter ->
            val selected = filter == state.queueFilter
            val accent = when (filter) {
                QueueFilter.ALL -> HudPalette.Cyan
                QueueFilter.P1 -> HudPalette.Emergency
                QueueFilter.SAFETY_HOLD -> HudPalette.Safety
            }
            val itemShape = RoundedCornerShape(11.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(itemShape)
                    .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (selected) accent.copy(alpha = 0.7f) else Color.Transparent,
                        shape = itemShape,
                    )
                    .selectable(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        role = Role.Tab,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = filter.label.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.6.sp,
                    ),
                    color = if (selected) accent else HudPalette.TextSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.countFor(filter).toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.4.sp,
                    ),
                    color = if (selected) accent else HudPalette.TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobQueueCard(
    job: WorkOrder,
    state: FieldHudUiState,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = priorityColor(job.priority)
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) HudPalette.Cyan else HudPalette.Outline
    val borderWidth = if (selected) 2.dp else 1.dp
    val background = if (selected) HudPalette.SurfaceRaised else HudPalette.Surface.copy(alpha = 0.92f)
    val missing = state.missingSkus(job)
    val openSafetyItems = job.openSafetyHoldItems.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .drawBehind {
                drawRect(
                    color = accent,
                    size = Size(6.dp.toPx(), this.size.height),
                )
            }
            .border(borderWidth, borderColor, shape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Button,
            )
            .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudTag(text = priorityLabel(job.priority), color = accent, filled = true)
            Spacer(Modifier.weight(1f))
            StatusTag(status = job.status)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = job.id,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                ),
                color = HudPalette.Cyan,
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(HudPalette.TextMuted),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = job.siteName,
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = job.title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = HudPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SlaMiniBadge(
                window = job.responseSla,
                nowEpochMs = state.slaNow(job),
                overrunMinutes = job.overrunMinutes,
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
            SlaMiniBadge(
                window = job.restoreSla,
                nowEpochMs = state.slaNow(job),
                overrunMinutes = job.overrunMinutes,
                stopped = job.status == JobStatus.COMPLETED,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HudTag(
                text = "EPA 608 · ${job.requiredEpaTier.label.uppercase(Locale.US)}",
                color = HudPalette.Cyan,
            )
            if (job.requiresNfpa70eTwoPerson) {
                HudTag(text = "NFPA 70E · 2-PERSON", color = HudPalette.Safety)
            }
            if (openSafetyItems > 0) {
                HudTag(
                    text = "SAFETY HOLD · $openSafetyItems OPEN",
                    color = HudPalette.Safety,
                    filled = true,
                )
            }
            if (missing.isNotEmpty()) {
                HudTag(
                    text = "PART MISSING · ${missing.joinToString(" + ")}",
                    color = HudPalette.Emergency,
                    filled = true,
                )
            }
        }
    }
}

@Composable
private fun SlaMiniBadge(
    window: SlaWindow,
    nowEpochMs: Long,
    overrunMinutes: Int,
    stopped: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = slaAccentColor(window.dueAtEpochMs, nowEpochMs, stopped)
    val countdown = slaCountdown(window.dueAtEpochMs, nowEpochMs, stopped)
    val shape = RoundedCornerShape(13.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Background.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.38f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatSlaWindowLabel(window.kind, window.windowMinutes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.7.sp,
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
                        letterSpacing = 0.2.sp,
                    ),
                    color = HudPalette.Safety,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = countdown.value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = accent,
                maxLines = 1,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = countdown.status,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.5.sp,
                ),
                color = accent.copy(alpha = 0.9f),
                maxLines = 1,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun StatusTag(status: JobStatus) {
    val color = statusColor(status)
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyQueue(filter: QueueFilter, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Surface.copy(alpha = 0.78f))
            .border(1.dp, HudPalette.Outline, shape)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "QUEUE CLEAR",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.8.sp),
                color = HudPalette.Cyan,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "No jobs match ${filter.label}.",
                style = MaterialTheme.typography.titleLarge,
                color = HudPalette.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Choose another filter. Safety Hold shows jobs with an open EPA 608, NFPA 70E, or lock-out/tag-out checklist item.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudPalette.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EmptyDetailPane(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(HudPalette.Surface.copy(alpha = 0.7f))
            .border(1.dp, HudPalette.Outline, shape)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "NO JOB SELECTED",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.8.sp),
                color = HudPalette.Cyan,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Choose a work order from the queue.",
                style = MaterialTheme.typography.headlineSmall,
                color = HudPalette.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Its safety gate, required truck stock, and local audit log will appear here.",
                style = MaterialTheme.typography.bodyLarge,
                color = HudPalette.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun HudTag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (filled) color else color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = if (filled) 1f else 0.45f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.65.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = if (filled) HudPalette.OnAccent else color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun HudSheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(44.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(HudPalette.OutlineStrong),
        )
    }
}
