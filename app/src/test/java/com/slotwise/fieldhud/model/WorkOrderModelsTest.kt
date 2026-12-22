package com.slotwise.fieldhud.model

import com.slotwise.fieldhud.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkOrderModelsTest {

    @Test
    fun urgencyComparator_ordersP1ThenP2ThenPm_andEarliestDeadlineFirst() {
        val ordered = SampleData.workOrders.sortedWith(workOrderUrgencyComparator).map { it.id }

        assertEquals(
            listOf("WO-2601", "WO-2602", "WO-2603", "WO-2604", "WO-2605", "WO-2606"),
            ordered,
        )
        assertEquals(
            PriorityTier.P1_EMERGENCY,
            SampleData.workOrders.first { it.id == "WO-2601" }.priority,
        )
    }

    @Test
    fun startBlockReasons_reportsAcceptanceSafetyAndStockGaps() {
        val job = SampleData.workOrders.first { it.id == "WO-2603" }
        val reasons = job.startBlockReasons(SampleData.vanStock)

        assertTrue(reasons.any { it.contains("Accept the job") })
        assertTrue(reasons.any { it.contains("EPA 608 Type III") })
        assertTrue(reasons.any { it.contains("NFPA 70E") })
        assertEquals(
            listOf("TXV-410-3T"),
            SampleData.workOrders.first { it.id == "WO-2604" }.missingRequiredSkus(SampleData.vanStock),
        )
    }

    @Test
    fun safetyHoldTracksOnlyOpenEpaNfpaAndLotoItems_notMissingParts() {
        val nfpaJob = SampleData.workOrders.first { it.id == "WO-2601" }
        assertEquals(
            listOf(ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED),
            nfpaJob.openSafetyHoldItems,
        )
        assertTrue(nfpaJob.isOnSafetyHold)

        val missingPartJob = SampleData.workOrders.first { it.id == "WO-2604" }
        assertFalse(missingPartJob.isOnSafetyHold)
        assertEquals(JobStatus.BLOCKED_MISSING_PART, missingPartJob.status)
    }

    @Test
    fun completedWorkSortsAfterActiveJobs_andReportsCompleteStartBlock() {
        val completedP1 = SampleData.workOrders.first { it.id == "WO-2601" }.copy(
            status = JobStatus.COMPLETED,
            acceptedAtEpochMs = SampleData.SHIFT_ANCHOR_EPOCH_MS,
            startedAtEpochMs = SampleData.SHIFT_ANCHOR_EPOCH_MS,
            completedAtEpochMs = SampleData.SHIFT_ANCHOR_EPOCH_MS,
        )
        val jobs = SampleData.workOrders.filter { it.id != "WO-2601" } + completedP1
        val ordered = jobs.sortedWith(workOrderUrgencyComparator).map { it.id }

        assertEquals(
            listOf("WO-2602", "WO-2603", "WO-2604", "WO-2605", "WO-2606", "WO-2601"),
            ordered,
        )
        assertEquals(
            listOf("Work is already complete."),
            completedP1.startBlockReasons(SampleData.vanStock),
        )
    }
}
