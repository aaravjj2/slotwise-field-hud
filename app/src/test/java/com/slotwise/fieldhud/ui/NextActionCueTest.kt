package com.slotwise.fieldhud.ui

import com.slotwise.fieldhud.data.SampleData
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.PreStartChecklist
import com.slotwise.fieldhud.model.VanStockItem
import com.slotwise.fieldhud.model.WorkOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class NextActionCueTest {

    private fun state(
        jobs: List<WorkOrder> = SampleData.workOrders,
        vanStock: List<VanStockItem> = SampleData.vanStock,
    ): FieldHudUiState = FieldHudUiState(
        jobs = jobs,
        vanStock = vanStock,
        selectedJobId = jobs.firstOrNull()?.id,
        nowEpochMs = SampleData.SHIFT_ANCHOR_EPOCH_MS,
    )

    private fun List<WorkOrder>.replace(updated: WorkOrder): List<WorkOrder> =
        map { job -> if (job.id == updated.id) updated else job }

    private fun sampleJob(id: String): WorkOrder = SampleData.workOrders.first { it.id == id }

    @Test
    fun dispatchedJob_pointsToAccept_andCountsRemainingGateChecks() {
        val base = state()

        val nfpaCue = nextActionCue(base, sampleJob("WO-2601"))
        assertEquals("Accept Job", nfpaCue.action)
        assertEquals(NextActionTone.NEXT, nfpaCue.tone)
        assertEquals(HudPalette.Cyan, nextActionToneColor(nfpaCue.tone))
        assertEquals(
            "Start Job stays locked until the job is accepted and 1 more gate check clears. Complete Job needs work in progress.",
            nfpaCue.whyLocked,
        )

        val partsClearCue = nextActionCue(base, sampleJob("WO-2602"))
        assertEquals("Accept Job", partsClearCue.action)
        assertEquals(
            "Start Job stays locked until the job is accepted. Complete Job needs work in progress.",
            partsClearCue.whyLocked,
        )

        val twoChecksCue = nextActionCue(base, sampleJob("WO-2603"))
        assertEquals(
            "Start Job stays locked until the job is accepted and 2 more gate checks clear. Complete Job needs work in progress.",
            twoChecksCue.whyLocked,
        )
    }

    @Test
    fun acceptedJob_pointsToStart_whenGateIsClear() {
        val cue = nextActionCue(state(), sampleJob("WO-2605"))

        assertEquals("Start Job", cue.action)
        assertEquals(NextActionTone.READY, cue.tone)
        assertEquals(HudPalette.Lime, nextActionToneColor(cue.tone))
        assertEquals("Start gate is clear. Complete Job stays locked until work starts.", cue.whyLocked)
    }

    @Test
    fun acceptedJob_pointsToFirstOpenGate_withClearPreconditions() {
        // A shared stock shortage clears parts verification on an accepted pre-start job
        // without moving it into a part hold (same as flagging the SKU from another job).
        val missingCapacitor = SampleData.vanStock.map { item ->
            if (item.sku == "CAP-4550") item.copy(inVan = false) else item
        }
        val sharedStockJob = sampleJob("WO-2605").copy(
            checklist = sampleJob("WO-2605").checklist.copy(requiredPartsOnVanVerified = false),
        )
        val restockCue = nextActionCue(
            state(jobs = SampleData.workOrders.replace(sharedStockJob), vanStock = missingCapacitor),
            sharedStockJob,
        )

        assertEquals("Restock missing SKU: CAP-4550", restockCue.action)
        assertEquals(NextActionTone.NEXT, restockCue.tone)
        assertEquals(
            "Start Job stays locked until all 2 gate checks clear. Complete Job needs work in progress.",
            restockCue.whyLocked,
        )

        val oneCheckJob = sampleJob("WO-2605").copy(
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = false,
            ),
        )
        val oneCheckCue = nextActionCue(state(jobs = SampleData.workOrders.replace(oneCheckJob)), oneCheckJob)
        assertEquals("Verify required parts on van", oneCheckCue.action)
        assertEquals(
            "Start Job stays locked until this last gate check clears. Complete Job needs work in progress.",
            oneCheckCue.whyLocked,
        )
    }

    @Test
    fun partHoldJob_pointsToRestock_basedOnJobTimestamps() {
        val anchor = SampleData.SHIFT_ANCHOR_EPOCH_MS

        val initialHold = nextActionCue(state(), sampleJob("WO-2604"))
        assertEquals("Mark TXV-410-3T in van", initialHold.action)
        assertEquals(NextActionTone.HOLD, initialHold.tone)
        assertEquals(HudPalette.Emergency, nextActionToneColor(initialHold.tone))
        assertEquals(
            "Part hold. Start Job and Complete Job stay locked. Restock every required SKU to return to Dispatched, then accept and verify parts.",
            initialHold.whyLocked,
        )

        // Accepted, not started, with both required SKUs missing.
        val acceptedHoldJob = sampleJob("WO-2602").copy(
            status = JobStatus.BLOCKED_MISSING_PART,
            acceptedAtEpochMs = anchor,
            missingPartFlaggedAtEpochMs = anchor,
            checklist = sampleJob("WO-2602").checklist.copy(requiredPartsOnVanVerified = false),
        )
        val bothMissingStock = SampleData.vanStock.map { item ->
            if (item.sku in acceptedHoldJob.requiredSkus) item.copy(inVan = false) else item
        }
        val acceptedHoldCue = nextActionCue(
            state(jobs = SampleData.workOrders.replace(acceptedHoldJob), vanStock = bothMissingStock),
            acceptedHoldJob,
        )
        assertEquals("Mark 2 missing parts in van", acceptedHoldCue.action)
        assertEquals(
            "Part hold. Start Job and Complete Job stay locked until every required SKU is back in van and parts are verified again.",
            acceptedHoldCue.whyLocked,
        )

        // Started work returns to In progress after the last SKU is restocked.
        val startedHoldJob = acceptedHoldJob.copy(startedAtEpochMs = anchor)
        val startedHoldCue = nextActionCue(
            state(jobs = SampleData.workOrders.replace(startedHoldJob), vanStock = bothMissingStock),
            startedHoldJob,
        )
        assertEquals("Mark 2 missing parts in van", startedHoldCue.action)
        assertEquals(
            "Part hold. Start Job and Complete Job are locked until every required SKU is back in van; work then resumes In progress.",
            startedHoldCue.whyLocked,
        )
    }

    @Test
    fun inProgressAndCompletedJobs_showClosingStepOrLockedComplete() {
        val anchor = SampleData.SHIFT_ANCHOR_EPOCH_MS
        val inProgressJob = sampleJob("WO-2605").copy(
            status = JobStatus.IN_PROGRESS,
            startedAtEpochMs = anchor,
        )
        val inProgressCue = nextActionCue(
            state(jobs = SampleData.workOrders.replace(inProgressJob)),
            inProgressJob,
        )
        assertEquals("Complete Job", inProgressCue.action)
        assertEquals(NextActionTone.READY, inProgressCue.tone)
        assertEquals(
            "Accept and Start Job are locked. Complete Job closes the job and stops both SLA clocks.",
            inProgressCue.whyLocked,
        )

        val completedJob = inProgressJob.copy(
            status = JobStatus.COMPLETED,
            completedAtEpochMs = anchor,
        )
        val completedCue = nextActionCue(
            state(jobs = SampleData.workOrders.replace(completedJob)),
            completedJob,
        )
        assertEquals("Work complete", completedCue.action)
        assertEquals(NextActionTone.COMPLETE, completedCue.tone)
        assertEquals(HudPalette.Ice, nextActionToneColor(completedCue.tone))
        assertEquals("SLA clocks are stopped. All job actions are locked.", completedCue.whyLocked)
    }
}
