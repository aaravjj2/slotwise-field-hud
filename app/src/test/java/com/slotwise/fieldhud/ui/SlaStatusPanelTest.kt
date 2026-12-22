package com.slotwise.fieldhud.ui

import com.slotwise.fieldhud.data.SampleData
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.MILLIS_PER_MINUTE
import com.slotwise.fieldhud.model.SlaKind
import com.slotwise.fieldhud.model.WorkOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlaStatusPanelTest {

    private fun minutesAfterAnchor(minutes: Long): Long =
        SampleData.SHIFT_ANCHOR_EPOCH_MS + minutes * MILLIS_PER_MINUTE

    private fun stateAt(
        nowEpochMs: Long,
        jobs: List<WorkOrder> = SampleData.workOrders,
    ): FieldHudUiState = FieldHudUiState(
        jobs = jobs,
        vanStock = SampleData.vanStock,
        selectedJobId = jobs.firstOrNull()?.id,
        nowEpochMs = nowEpochMs,
    )

    @Test
    fun nextSlaDeadline_picksEarliestUpcomingClock_acrossJobsAndKinds() {
        // Shift anchor is 14:15 UTC. The first deadline is WO-2601 response at 16:00 UTC.
        val next = nextSlaDeadline(stateAt(minutesAfterAnchor(0)))!!

        assertEquals("WO-2601", next.job.id)
        assertEquals(SlaKind.RESPONSE, next.window.kind)
        assertEquals(minutesAfterAnchor(105), next.window.dueAtEpochMs)
    }

    @Test
    fun nextSlaDeadline_keepsClockDueNow_thenMovesPastOverdueClock() {
        val dueNow = minutesAfterAnchor(105) // 16:00 UTC, exactly due.
        val onTime = nextSlaDeadline(stateAt(dueNow))!!
        assertEquals("WO-2601", onTime.job.id)
        assertEquals(SlaKind.RESPONSE, onTime.window.kind)
        val countdown = slaCountdown(onTime.window.dueAtEpochMs, dueNow)
        assertEquals("0m", countdown.value)
        assertEquals("DUE NOW", countdown.status)
        assertFalse(countdown.overdue)

        // One minute later WO-2601 is overdue, so the panel moves to WO-2602 at 16:05 UTC.
        val oneMinuteLate = minutesAfterAnchor(106)
        val next = nextSlaDeadline(stateAt(oneMinuteLate))!!
        assertEquals("WO-2602", next.job.id)
        assertEquals(SlaKind.RESPONSE, next.window.kind)
        assertEquals(minutesAfterAnchor(110), next.window.dueAtEpochMs)
        assertEquals("4m", slaCountdown(next.window.dueAtEpochMs, oneMinuteLate).value)
    }

    @Test
    fun nextSlaDeadline_usesRestoreClock_afterResponsesPass() {
        val now = minutesAfterAnchor(226) // 18:01 UTC; every response clock has passed.
        val next = nextSlaDeadline(stateAt(now))!!

        // WO-2601 restore was due at 18:00 UTC, so WO-2602 restore at 18:05 UTC is next.
        assertEquals("WO-2602", next.job.id)
        assertEquals(SlaKind.RESTORE, next.window.kind)
        assertEquals(minutesAfterAnchor(230), next.window.dueAtEpochMs)
    }

    @Test
    fun nextSlaDeadline_returnsMostRecentlyMissedClock_whenAllAreOverdue() {
        val now = minutesAfterAnchor(285) // 19:00 UTC; all response and restore clocks passed.
        val next = nextSlaDeadline(stateAt(now))!!

        assertEquals("WO-2606", next.job.id)
        assertEquals(SlaKind.RESTORE, next.window.kind)
        assertEquals(minutesAfterAnchor(239), next.window.dueAtEpochMs) // 18:14 UTC.
        val countdown = slaCountdown(next.window.dueAtEpochMs, now)
        assertEquals("46m", countdown.value)
        assertEquals("OVERDUE", countdown.status)
        assertTrue(countdown.overdue)
    }

    @Test
    fun nextSlaDeadline_returnsNull_whenShiftHasNoJobs() {
        assertNull(nextSlaDeadline(stateAt(minutesAfterAnchor(0), jobs = emptyList())))
    }

    @Test
    fun nextSlaDeadline_skipsCompletedJobs() {
        val withCompleted = SampleData.workOrders.map { job ->
            if (job.id == "WO-2601") {
                job.copy(
                    status = JobStatus.COMPLETED,
                    completedAtEpochMs = minutesAfterAnchor(10),
                )
            } else {
                job
            }
        }
        val next = nextSlaDeadline(stateAt(minutesAfterAnchor(0), withCompleted))!!
        assertEquals("WO-2602", next.job.id)
        assertEquals(SlaKind.RESPONSE, next.window.kind)
        assertEquals(minutesAfterAnchor(110), next.window.dueAtEpochMs)

        val allCompleted = SampleData.workOrders.map { job ->
            job.copy(
                status = JobStatus.COMPLETED,
                completedAtEpochMs = minutesAfterAnchor(10),
            )
        }
        assertNull(nextSlaDeadline(stateAt(minutesAfterAnchor(0), allCompleted)))
    }

    @Test
    fun onDeckJobs_keepsActiveSlaOrder_andSkipsCompleted() {
        val state = stateAt(minutesAfterAnchor(0))
        assertEquals(
            listOf("WO-2601", "WO-2602", "WO-2603", "WO-2604"),
            onDeckJobs(state).map { it.id },
        )

        val withCompleted = SampleData.workOrders.map { job ->
            if (job.id == "WO-2601") {
                job.copy(
                    status = JobStatus.COMPLETED,
                    completedAtEpochMs = minutesAfterAnchor(10),
                )
            } else {
                job
            }
        }
        assertEquals(
            listOf("WO-2602", "WO-2603", "WO-2604", "WO-2605"),
            onDeckJobs(stateAt(minutesAfterAnchor(0), withCompleted)).map { it.id },
        )

        val allCompleted = SampleData.workOrders.map { job ->
            job.copy(
                status = JobStatus.COMPLETED,
                completedAtEpochMs = minutesAfterAnchor(10),
            )
        }
        assertTrue(onDeckJobs(stateAt(minutesAfterAnchor(0), allCompleted)).isEmpty())
    }

    @Test
    fun focusGateStatus_usesSingularCount_andNamesAcceptAsNextAction() {
        val state = stateAt(minutesAfterAnchor(0))

        val oneOpen = state.jobs.first { it.id == "WO-2602" }
        val oneOpenStatus = focusGateStatus(oneOpen, state.startGateReasons(oneOpen))
        assertEquals("1 GATE CHECK OPEN", oneOpenStatus.label)
        assertEquals("Accept the job before starting.", oneOpenStatus.nextAction)

        val twoOpen = state.jobs.first { it.id == "WO-2601" }
        val twoOpenStatus = focusGateStatus(twoOpen, state.startGateReasons(twoOpen))
        assertEquals("2 GATE CHECKS OPEN", twoOpenStatus.label)
        assertEquals("Accept the job before starting.", twoOpenStatus.nextAction)
    }

    @Test
    fun focusGateStatus_coversClearHoldAndInProgressStates() {
        val state = stateAt(minutesAfterAnchor(0))

        val ready = state.jobs.first { it.id == "WO-2605" }
        val readyStatus = focusGateStatus(ready, state.startGateReasons(ready))
        assertEquals("START GATE CLEAR", readyStatus.label)
        assertNull(readyStatus.nextAction)

        val blocked = state.jobs.first { it.id == "WO-2604" }
        val blockedStatus = focusGateStatus(blocked, state.startGateReasons(blocked))
        assertEquals("PART HOLD", blockedStatus.label)
        assertNull(blockedStatus.nextAction)

        val inProgress = ready.copy(
            status = JobStatus.IN_PROGRESS,
            startedAtEpochMs = state.nowEpochMs,
        )
        val inProgressStatus = focusGateStatus(inProgress, state.startGateReasons(inProgress))
        assertEquals("WORK IN PROGRESS", inProgressStatus.label)
        assertNull(inProgressStatus.nextAction)

        val completed = inProgress.copy(
            status = JobStatus.COMPLETED,
            completedAtEpochMs = state.nowEpochMs,
        )
        val completedStatus = focusGateStatus(completed, state.startGateReasons(completed))
        assertEquals("WORK COMPLETE", completedStatus.label)
        assertNull(completedStatus.nextAction)
    }
}
