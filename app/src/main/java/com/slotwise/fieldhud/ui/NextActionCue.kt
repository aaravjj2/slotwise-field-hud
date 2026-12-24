package com.slotwise.fieldhud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.WorkOrder

enum class NextActionTone { NEXT, READY, HOLD, COMPLETE }

/**
 * First-use guide for the selected job: [action] is the next step that moves
 * the job forward, and [whyLocked] says why the other workflow actions stay
 * locked until that step is done.
 */
data class NextActionCue(
    val action: String,
    val whyLocked: String,
    val tone: NextActionTone,
)

fun nextActionToneColor(tone: NextActionTone): Color = when (tone) {
    NextActionTone.NEXT -> HudPalette.Cyan
    NextActionTone.READY -> HudPalette.Lime
    NextActionTone.HOLD -> HudPalette.Emergency
    NextActionTone.COMPLETE -> HudPalette.Ice
}

fun nextActionCue(state: FieldHudUiState, job: WorkOrder): NextActionCue {
    val gateReasons = state.startGateReasons(job)
    val missingSkus = state.missingSkus(job)

    return when (job.status) {
        JobStatus.COMPLETED -> NextActionCue(
            action = "Work complete",
            whyLocked = "SLA clocks are stopped. All job actions are locked.",
            tone = NextActionTone.COMPLETE,
        )
        JobStatus.IN_PROGRESS -> NextActionCue(
            action = "Complete Job",
            whyLocked = "Accept and Start Job are locked. Complete Job closes the job and stops both SLA clocks.",
            tone = NextActionTone.READY,
        )
        JobStatus.BLOCKED_MISSING_PART -> {
            val action = when (missingSkus.size) {
                0 -> "Resolve the part hold"
                1 -> "Mark ${missingSkus.first()} in van"
                else -> "Mark ${missingSkus.size} missing parts in van"
            }
            val whyLocked = when {
                job.startedAtEpochMs != null ->
                    "Part hold. Start Job and Complete Job are locked until every required SKU is back in van; work then resumes In progress."
                job.acceptedAtEpochMs != null ->
                    "Part hold. Start Job and Complete Job stay locked until every required SKU is back in van and parts are verified again."
                else ->
                    "Part hold. Start Job and Complete Job stay locked. Restock every required SKU to return to Dispatched, then accept and verify parts."
            }
            NextActionCue(
                action = action,
                whyLocked = whyLocked,
                tone = NextActionTone.HOLD,
            )
        }
        JobStatus.DISPATCHED -> {
            val acceptanceOpen = job.acceptedAtEpochMs == null
            val otherChecks = (gateReasons.size - if (acceptanceOpen) 1 else 0).coerceAtLeast(0)
            val startLine = when (otherChecks) {
                0 -> "Start Job stays locked until the job is accepted."
                1 -> "Start Job stays locked until the job is accepted and 1 more gate check clears."
                else -> "Start Job stays locked until the job is accepted and $otherChecks more gate checks clear."
            }
            NextActionCue(
                action = "Accept Job",
                whyLocked = "$startLine Complete Job needs work in progress.",
                tone = NextActionTone.NEXT,
            )
        }
        JobStatus.ACCEPTED -> if (gateReasons.isEmpty()) {
            NextActionCue(
                action = "Start Job",
                whyLocked = "Start gate is clear. Complete Job stays locked until work starts.",
                tone = NextActionTone.READY,
            )
        } else {
            val startLine = if (gateReasons.size == 1) {
                "Start Job stays locked until this last gate check clears."
            } else {
                "Start Job stays locked until all ${gateReasons.size} gate checks clear."
            }
            NextActionCue(
                action = gateReasons.first().removeSuffix("."),
                whyLocked = "$startLine Complete Job needs work in progress.",
                tone = NextActionTone.NEXT,
            )
        }
    }
}

@Composable
internal fun NextActionCueCard(cue: NextActionCue, modifier: Modifier = Modifier) {
    val accent = nextActionToneColor(cue.tone)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.5f), shape)
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "NEXT ACTION",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = cue.action,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = HudPalette.TextPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = cue.whyLocked,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
            ),
            color = HudPalette.TextSecondary,
        )
    }
}
