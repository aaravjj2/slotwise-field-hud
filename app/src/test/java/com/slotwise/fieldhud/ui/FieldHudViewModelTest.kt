package com.slotwise.fieldhud.ui

import com.slotwise.fieldhud.data.SampleData
import com.slotwise.fieldhud.model.ChecklistItem
import com.slotwise.fieldhud.model.EpaCertTier
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.MILLIS_PER_MINUTE
import com.slotwise.fieldhud.model.NoteCategory
import com.slotwise.fieldhud.model.PriorityTier
import com.slotwise.fieldhud.model.QueueFilter
import com.slotwise.fieldhud.model.WorkOrder
import com.slotwise.fieldhud.model.missingRequiredSkus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldHudViewModelTest {

    private class FakeClock(var now: Long) : TimeSource {
        override fun nowEpochMs(): Long = now

        fun advanceMinutes(minutes: Long) {
            now += minutes * MILLIS_PER_MINUTE
        }
    }

    private fun fixture(): Pair<FieldHudViewModel, FakeClock> {
        val clock = FakeClock(SampleData.SHIFT_ANCHOR_EPOCH_MS)
        return FieldHudViewModel(clock = clock) to clock
    }

    private fun FieldHudViewModel.job(id: String): WorkOrder =
        uiState.value.jobs.first { it.id == id }

    @Test
    fun sampleData_hasSixTuesdayJobsWithRequiredComplianceData() {
        assertEquals(6, SampleData.workOrders.size)
        assertEquals(6, SampleData.workOrders.map { it.id }.toSet().size)
        assertEquals("TUE 16 JUN 2026", formatShiftDate(SampleData.SHIFT_ANCHOR_EPOCH_MS))

        val contractor = SampleData.vanStock.first { it.sku == "P282-0321" }
        assertEquals("Carrier 2-pole 30A contactor", contractor.name)
        assertTrue(contractor.inVan)

        val filterDrier = SampleData.vanStock.first { it.sku == "DHY01470" }
        assertEquals("Trane liquid-line filter drier", filterDrier.name)
        assertTrue(filterDrier.inVan)

        assertTrue(SampleData.workOrders.any { "P282-0321" in it.requiredSkus })
        assertTrue(SampleData.workOrders.any { "DHY01470" in it.requiredSkus })
        assertEquals(
            setOf(PriorityTier.P1_EMERGENCY, PriorityTier.P2_URGENT, PriorityTier.PM_ROUTINE),
            SampleData.workOrders.map { it.priority }.toSet(),
        )
        assertEquals(
            setOf(EpaCertTier.TYPE_II, EpaCertTier.TYPE_III, EpaCertTier.UNIVERSAL),
            SampleData.workOrders.map { it.requiredEpaTier }.toSet(),
        )
        assertTrue(SampleData.workOrders.all { it.responseSla.windowMinutes == 120 })
        assertTrue(SampleData.workOrders.all { it.restoreSla.windowMinutes == 240 })
        assertTrue(SampleData.workOrders.any { it.requiresNfpa70eTwoPerson })
        assertTrue(SampleData.workOrders.any { !it.requiresNfpa70eTwoPerson })
    }

    @Test
    fun initialQueue_isSortedBySlaUrgency_andFiltersWork() {
        val (viewModel, _) = fixture()
        val state = viewModel.uiState.value

        assertEquals(
            listOf("WO-2601", "WO-2602", "WO-2603", "WO-2604", "WO-2605", "WO-2606"),
            state.orderedJobs.map { it.id },
        )
        assertEquals("WO-2601", state.selectedJobId)
        assertEquals(6, state.countFor(QueueFilter.ALL))
        assertEquals(2, state.countFor(QueueFilter.P1))
        assertEquals(2, state.countFor(QueueFilter.SAFETY_HOLD))

        viewModel.setQueueFilter(QueueFilter.P1)
        assertEquals(
            listOf("WO-2601", "WO-2602"),
            viewModel.uiState.value.visibleJobs.map { it.id },
        )

        viewModel.setQueueFilter(QueueFilter.SAFETY_HOLD)
        assertEquals(
            listOf("WO-2601", "WO-2603"),
            viewModel.uiState.value.visibleJobs.map { it.id },
        )
        assertFalse(viewModel.uiState.value.visibleJobs.any { it.id == "WO-2604" })

        viewModel.setQueueFilter(QueueFilter.ALL)
        assertEquals(6, viewModel.uiState.value.visibleJobs.size)

        viewModel.selectJob("WO-2605")
        assertEquals("WO-2605", viewModel.uiState.value.selectedJob?.id)
        viewModel.selectJob("WO-UNKNOWN")
        assertEquals("WO-2605", viewModel.uiState.value.selectedJob?.id)
    }

    @Test
    fun nfpaJob_cannotStartUntilAcceptedAndSecondPersonConfirmed() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2601"

        val dispatched = viewModel.job(jobId)
        assertEquals(
            listOf(ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED),
            dispatched.openSafetyHoldItems,
        )
        assertFalse(viewModel.startJob(jobId))

        assertTrue(viewModel.acceptJob(jobId))
        val accepted = viewModel.job(jobId)
        assertEquals(JobStatus.ACCEPTED, accepted.status)
        assertEquals(SampleData.SHIFT_ANCHOR_EPOCH_MS, accepted.acceptedAtEpochMs)
        assertEquals("Job accepted by field tech. Status: Dispatched → Accepted.", accepted.notes.last().message)

        // Accepted, but the NFPA 70E gate is still open.
        assertFalse(viewModel.startJob(jobId))
        assertTrue(viewModel.uiState.value.startGateReasons(accepted).any { it.contains("NFPA 70E") })

        clock.advanceMinutes(2)
        assertTrue(viewModel.toggleChecklistItem(jobId, ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED))
        val ready = viewModel.job(jobId)
        assertFalse(ready.isOnSafetyHold)
        assertTrue(viewModel.uiState.value.startGateReasons(ready).isEmpty())
        assertTrue(ready.notes.last().message.contains("NFPA 70E second person confirmed"))

        clock.advanceMinutes(1)
        assertTrue(viewModel.startJob(jobId))
        val started = viewModel.job(jobId)
        assertEquals(JobStatus.IN_PROGRESS, started.status)
        assertEquals(clock.now, started.startedAtEpochMs)
        assertEquals("Work started by field tech. Status: Accepted → In progress. Safety gate cleared.", started.notes.last().message)
        assertFalse(started.isOnSafetyHold)

        // Once cleared, the job leaves the Safety Hold queue.
        viewModel.setQueueFilter(QueueFilter.SAFETY_HOLD)
        assertEquals(listOf("WO-2603"), viewModel.uiState.value.visibleJobs.map { it.id })
    }

    @Test
    fun missingEpaJob_cannotStartUntilEpaAndNfpaAreChecked() {
        val (viewModel, _) = fixture()
        val jobId = "WO-2603"
        val dispatched = viewModel.job(jobId)

        assertFalse(dispatched.checklist.epa608TierVerified)
        assertFalse(dispatched.checklist.nfpa70eSecondPersonConfirmed)
        assertEquals(
            listOf(
                ChecklistItem.EPA_608_TIER_VERIFIED,
                ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED,
            ),
            dispatched.openSafetyHoldItems,
        )

        assertTrue(viewModel.acceptJob(jobId))
        assertFalse(viewModel.startJob(jobId))

        assertTrue(viewModel.toggleChecklistItem(jobId, ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED))
        assertFalse(viewModel.startJob(jobId))
        val stillMissingEpa = viewModel.job(jobId)
        assertTrue(stillMissingEpa.isOnSafetyHold)
        assertTrue(
            viewModel.uiState.value.startGateReasons(stillMissingEpa)
                .any { it.contains("EPA 608 Type III") },
        )

        assertTrue(viewModel.toggleChecklistItem(jobId, ChecklistItem.EPA_608_TIER_VERIFIED))
        assertFalse(viewModel.job(jobId).isOnSafetyHold)
        assertTrue(viewModel.uiState.value.startGateReasons(viewModel.job(jobId)).isEmpty())
        assertTrue(viewModel.startJob(jobId))
        assertEquals(JobStatus.IN_PROGRESS, viewModel.job(jobId).status)
        // WO-2601 remains on NFPA 70E hold; only it is left in the Safety Hold view.
        assertEquals(1, viewModel.uiState.value.countFor(QueueFilter.SAFETY_HOLD))
        viewModel.setQueueFilter(QueueFilter.SAFETY_HOLD)
        assertEquals(listOf("WO-2601"), viewModel.uiState.value.visibleJobs.map { it.id })
    }

    @Test
    fun invalidTransitions_areRejectedWithoutMutatingState() {
        val (viewModel, _) = fixture()
        val before = viewModel.uiState.value

        assertFalse(viewModel.acceptJob("WO-2605")) // already accepted
        assertFalse(viewModel.acceptJob("WO-2604")) // missing-part hold
        assertFalse(viewModel.startJob("WO-2602")) // not accepted
        assertFalse(viewModel.startJob("WO-2604")) // missing-part hold
        assertFalse(viewModel.completeJob("WO-2601")) // not started
        assertFalse(viewModel.completeJob("WO-2605")) // accepted, not started
        assertFalse(viewModel.completeJob("WO-2604")) // missing-part hold
        assertFalse(viewModel.acceptJob("WO-UNKNOWN"))
        assertFalse(viewModel.startJob("WO-UNKNOWN"))
        assertFalse(viewModel.completeJob("WO-UNKNOWN"))
        assertFalse(viewModel.logOverrun("WO-UNKNOWN"))
        assertFalse(viewModel.flagMissingPart("WO-UNKNOWN"))
        assertFalse(viewModel.markPartInVan("WO-UNKNOWN", "P282-0321"))
        assertFalse(
            viewModel.toggleChecklistItem(
                "WO-2602",
                ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED, // not flagged for this job
            ),
        )
        assertFalse(viewModel.flagMissingPart("WO-2602", "DHY01470")) // not required by WO-2602
        assertFalse(viewModel.flagMissingPart("WO-2602", "NO-SUCH-SKU"))
        assertFalse(viewModel.markPartInVan("WO-2602", "P282-0321")) // already in van
        assertFalse(viewModel.markPartInVan("WO-2602", "DHY01470")) // not required by WO-2602

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun logOverrun_extendsBothSlaClocks_andAuditsWithoutStatusChange() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2605"
        val original = viewModel.job(jobId)
        assertEquals(JobStatus.ACCEPTED, original.status)

        clock.advanceMinutes(5)
        assertTrue(viewModel.logOverrun(jobId))

        val once = viewModel.job(jobId)
        assertEquals(original.responseSla.dueAtEpochMs + 30 * MILLIS_PER_MINUTE, once.responseSla.dueAtEpochMs)
        assertEquals(original.restoreSla.dueAtEpochMs + 30 * MILLIS_PER_MINUTE, once.restoreSla.dueAtEpochMs)
        assertEquals(30, once.overrunMinutes)
        assertEquals(JobStatus.ACCEPTED, once.status)
        assertEquals(clock.now, once.lastUpdatedAtEpochMs)
        val firstNote = once.notes.last()
        assertEquals(NoteCategory.OVERRUN, firstNote.category)
        assertEquals(clock.now, firstNote.timestampEpochMs)
        assertEquals(
            "Overrun logged: +30m. Response due 16:42Z, restore due 18:42Z.",
            firstNote.message,
        )

        assertTrue(viewModel.logOverrun(jobId))
        val twice = viewModel.job(jobId)
        assertEquals(60, twice.overrunMinutes)
        assertEquals(original.responseSla.dueAtEpochMs + 60 * MILLIS_PER_MINUTE, twice.responseSla.dueAtEpochMs)
        assertEquals(original.restoreSla.dueAtEpochMs + 60 * MILLIS_PER_MINUTE, twice.restoreSla.dueAtEpochMs)
        assertEquals(JobStatus.ACCEPTED, twice.status)
        assertTrue(twice.notes.last().message.contains("Response due 17:12Z, restore due 19:12Z."))
    }

    @Test
    fun flagMissingPart_updatesStatusStockAndEveryAffectedAuditLog() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2602" // requires P282-0321 and CAP-4550, both in van
        assertTrue(viewModel.acceptJob(jobId))
        clock.advanceMinutes(1)
        val flagTime = clock.now

        // No SKU argument: the one-tap action flags the first in-van required SKU.
        assertTrue(viewModel.flagMissingPart(jobId))
        val state = viewModel.uiState.value
        val flagged = state.jobs.first { it.id == jobId }

        assertEquals(JobStatus.BLOCKED_MISSING_PART, flagged.status)
        assertEquals(flagTime, flagged.missingPartFlaggedAtEpochMs)
        assertNull(flagged.missingPartClearedAtEpochMs)
        assertEquals(flagTime, flagged.lastUpdatedAtEpochMs)
        assertFalse(flagged.checklist.requiredPartsOnVanVerified)
        assertFalse(state.stockFor("P282-0321")!!.inVan)
        assertTrue(state.stockFor("CAP-4550")!!.inVan)
        assertEquals(
            "Missing part flagged: P282-0321 — Carrier 2-pole 30A contactor. Status: Accepted → Missing part.",
            flagged.notes.last().message,
        )
        assertEquals(NoteCategory.STATUS, flagged.notes.last().category)
        // TXV-410-3T was already missing, so P282-0321 drops van readiness from 5/6 to 4/6.
        assertEquals(4, state.inVanCount)
        assertEquals(2, state.missingSkuCount)

        // Start remains locked while the job is on missing-part hold.
        assertFalse(viewModel.startJob(jobId))
        assertTrue(
            state.startGateReasons(flagged).any { it.contains("Restock missing SKU: P282-0321") },
        )

        // Every other job using P282-0321 loses pre-start part verification.
        for (otherId in listOf("WO-2601", "WO-2603")) {
            val affected = state.jobs.first { it.id == otherId }
            assertFalse("$otherId should clear part verification", affected.checklist.requiredPartsOnVanVerified)
            assertEquals(NoteCategory.INVENTORY, affected.notes.last().category)
            assertTrue(affected.notes.last().message.contains("P282-0321"))
            assertEquals(flagTime, affected.lastUpdatedAtEpochMs)
            assertTrue(state.startGateReasons(affected).any { it.contains("Verify required parts on van") })
        }

        // A job that does not use the SKU is untouched.
        val unrelated = state.jobs.first { it.id == "WO-2606" }
        assertTrue(unrelated.checklist.requiredPartsOnVanVerified)

        // One-tap again flags the next in-van SKU for this job without changing status.
        assertTrue(viewModel.flagMissingPart(jobId))
        val doubleFlagged = viewModel.job(jobId)
        assertFalse(viewModel.uiState.value.stockFor("CAP-4550")!!.inVan)
        assertEquals(JobStatus.BLOCKED_MISSING_PART, doubleFlagged.status)
        assertTrue(doubleFlagged.notes.last().message.contains("CAP-4550"))
        assertTrue(doubleFlagged.notes.last().message.contains("Status remains Missing part."))
        assertFalse(viewModel.flagMissingPart(jobId)) // all required SKUs are already flagged

        // Restocking one of two SKUs does not release the hold.
        assertTrue(viewModel.markPartInVan(jobId, "P282-0321"))
        val oneBack = viewModel.job(jobId)
        assertTrue(viewModel.uiState.value.stockFor("P282-0321")!!.inVan)
        assertEquals(JobStatus.BLOCKED_MISSING_PART, oneBack.status)
        assertNull(oneBack.missingPartClearedAtEpochMs)
        assertFalse(oneBack.checklist.requiredPartsOnVanVerified)

        // Restocking the last missing SKU releases the hold to the prior stage.
        assertTrue(viewModel.markPartInVan(jobId, "CAP-4550"))
        val released = viewModel.job(jobId)
        assertEquals(JobStatus.ACCEPTED, released.status)
        assertEquals(clock.now, released.missingPartClearedAtEpochMs)
        assertFalse(released.checklist.requiredPartsOnVanVerified)
        assertEquals(
            "All required parts are in van. Status: Missing part → Accepted.",
            released.notes.last().message,
        )
        assertFalse(viewModel.startJob(jobId)) // parts must be re-verified first

        assertTrue(viewModel.toggleChecklistItem(jobId, ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN))
        assertTrue(viewModel.startJob(jobId))
        assertEquals(JobStatus.IN_PROGRESS, viewModel.job(jobId).status)
    }

    @Test
    fun flagMissingPart_onInProgressJob_resumesOnlyAfterRestockAndLocksChecklist() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2602"
        assertTrue(viewModel.acceptJob(jobId))
        clock.advanceMinutes(1)
        assertTrue(viewModel.startJob(jobId))
        val startedAt = clock.now

        clock.advanceMinutes(3)
        val flagTime = clock.now
        assertTrue(viewModel.flagMissingPart(jobId, "CAP-4550"))

        var job = viewModel.job(jobId)
        assertEquals(JobStatus.BLOCKED_MISSING_PART, job.status)
        assertEquals(startedAt, job.startedAtEpochMs)
        assertFalse(job.checklist.requiredPartsOnVanVerified)
        assertEquals(flagTime, job.missingPartFlaggedAtEpochMs)
        assertTrue(job.notes.last().message.contains("Status: In progress → Missing part."))

        // Pre-start checklist is locked after work has started.
        assertFalse(viewModel.toggleChecklistItem(jobId, ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED))
        assertTrue(job.checklist.lockOutTagOutApplied)
        val notesAfterRejectedToggle = job.notes.size

        clock.advanceMinutes(4)
        val restockTime = clock.now
        assertTrue(viewModel.markPartInVan(jobId, "CAP-4550"))
        job = viewModel.job(jobId)
        assertEquals(JobStatus.IN_PROGRESS, job.status)
        assertTrue(job.checklist.requiredPartsOnVanVerified)
        assertEquals(restockTime, job.missingPartClearedAtEpochMs)
        assertEquals(
            "All required parts are in van. Status: Missing part → In progress.",
            job.notes.last().message,
        )
        assertEquals(notesAfterRejectedToggle + 2, job.notes.size) // restock + status release
        assertFalse(viewModel.startJob(jobId)) // already in progress

        viewModel.selectJob(jobId)
        viewModel.setQueueFilter(QueueFilter.SAFETY_HOLD)
        assertFalse(viewModel.uiState.value.visibleJobs.any { it.id == jobId })
    }

    @Test
    fun missingStockBlocksPartsVerification_andRestockReleasesInitialHold() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2604"
        val initial = viewModel.job(jobId)

        assertEquals(JobStatus.BLOCKED_MISSING_PART, initial.status)
        assertFalse(initial.checklist.requiredPartsOnVanVerified)
        assertEquals(listOf("TXV-410-3T"), initial.missingRequiredSkus(viewModel.uiState.value.vanStock))
        assertFalse(initial.isOnSafetyHold) // safety items are complete; this is a parts hold
        assertFalse(viewModel.startJob(jobId))

        val notesBefore = initial.notes.size
        assertFalse(viewModel.toggleChecklistItem(jobId, ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN))
        assertFalse(viewModel.job(jobId).checklist.requiredPartsOnVanVerified)
        assertEquals(notesBefore, viewModel.job(jobId).notes.size)

        clock.advanceMinutes(2)
        assertTrue(viewModel.markPartInVan(jobId, "TXV-410-3T"))
        val released = viewModel.job(jobId)
        assertTrue(viewModel.uiState.value.stockFor("TXV-410-3T")!!.inVan)
        assertEquals(JobStatus.DISPATCHED, released.status) // never accepted, so back to Dispatched
        assertEquals(clock.now, released.missingPartClearedAtEpochMs)
        assertFalse(released.checklist.requiredPartsOnVanVerified) // manual verification still required
        assertTrue(released.notes.last().message.contains("Status: Missing part → Dispatched."))

        assertTrue(viewModel.toggleChecklistItem(jobId, ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN))
        assertTrue(viewModel.acceptJob(jobId))
        assertTrue(viewModel.startJob(jobId))
        assertEquals(JobStatus.IN_PROGRESS, viewModel.job(jobId).status)
    }

    @Test
    fun completeJob_closesStartedWork_freezesSlaAndRejectsFurtherActions() {
        val (viewModel, clock) = fixture()
        val jobId = "WO-2602" // P1, no NFPA flag, all gates clear once accepted.
        assertTrue(viewModel.acceptJob(jobId))
        clock.advanceMinutes(2)
        assertTrue(viewModel.startJob(jobId))
        clock.advanceMinutes(20)

        assertEquals(2, viewModel.uiState.value.p1Count)
        assertTrue(viewModel.completeJob(jobId))
        val completedAt = clock.now
        val completed = viewModel.job(jobId)

        assertEquals(JobStatus.COMPLETED, completed.status)
        assertEquals(completedAt, completed.completedAtEpochMs)
        assertEquals(completedAt, completed.lastUpdatedAtEpochMs)
        assertEquals(NoteCategory.STATUS, completed.notes.last().category)
        assertEquals(
            "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped.",
            completed.notes.last().message,
        )

        // Completion freezes SLA countdowns at the completion time.
        clock.advanceMinutes(30)
        viewModel.refreshClock()
        val state = viewModel.uiState.value
        assertEquals(clock.now, state.nowEpochMs)
        assertEquals(completedAt, state.slaNow(completed))
        assertEquals(
            slaCountdown(completed.responseSla.dueAtEpochMs, completedAt),
            slaCountdown(completed.responseSla.dueAtEpochMs, state.slaNow(completed)),
        )

        // Completed P1 work leaves the active P1 count and sinks to the queue end.
        assertEquals(1, viewModel.uiState.value.p1Count)
        assertEquals(jobId, viewModel.uiState.value.orderedJobs.last().id)
        assertFalse(viewModel.completeJob(jobId)) // already complete

        // Finished work rejects every follow-up action and keeps its audit log and stock.
        val notesBefore = completed.notes.size
        val stockBefore = viewModel.uiState.value.vanStock
        assertFalse(viewModel.logOverrun(jobId))
        assertFalse(viewModel.flagMissingPart(jobId))
        assertFalse(viewModel.acceptJob(jobId))
        assertFalse(viewModel.startJob(jobId))
        assertFalse(viewModel.toggleChecklistItem(jobId, ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED))
        assertEquals(completed, viewModel.job(jobId))
        assertEquals(notesBefore, viewModel.job(jobId).notes.size)
        assertEquals(stockBefore, viewModel.uiState.value.vanStock)
        assertEquals(
            listOf("Work is already complete."),
            viewModel.uiState.value.startGateReasons(completed),
        )
    }

    @Test
    fun completedJob_isUntouchedBySharedStockChanges_andRejectsStockActions() {
        val (viewModel, clock) = fixture()
        val completedId = "WO-2605" // requires CAP-4550 and IGN-HSI-01; starts accepted with gate clear.
        assertTrue(viewModel.startJob(completedId))
        clock.advanceMinutes(1)
        assertTrue(viewModel.completeJob(completedId))
        val completedBefore = viewModel.job(completedId)

        // A completed job cannot flag or restock its own required SKUs.
        assertFalse(viewModel.flagMissingPart(completedId, "IGN-HSI-01"))
        assertTrue(viewModel.uiState.value.stockFor("IGN-HSI-01")!!.inVan)

        // Flagging a shared SKU from active work does not touch the completed job.
        val activeId = "WO-2602" // also requires CAP-4550.
        assertTrue(viewModel.acceptJob(activeId))
        clock.advanceMinutes(1)
        assertTrue(viewModel.flagMissingPart(activeId, "CAP-4550"))
        assertFalse(viewModel.uiState.value.stockFor("CAP-4550")!!.inVan)
        assertEquals(completedBefore, viewModel.job(completedId))

        // Restock stays on the active job; the completed job remains frozen.
        assertFalse(viewModel.markPartInVan(completedId, "CAP-4550"))
        assertTrue(viewModel.markPartInVan(activeId, "CAP-4550"))
        assertTrue(viewModel.uiState.value.stockFor("CAP-4550")!!.inVan)
        assertEquals(completedBefore, viewModel.job(completedId))
    }

    @Test
    fun formatters_markTuesdayShiftAndSlaCountdown() {
        val now = SampleData.SHIFT_ANCHOR_EPOCH_MS
        assertEquals("TUE 16 JUN 2026", formatShiftDate(now))
        assertEquals("14:15Z", formatClockTime(now))
        assertEquals("14:15:00Z", formatNoteTime(now))

        val onTime = slaCountdown(now + 105 * MILLIS_PER_MINUTE, now)
        assertEquals("1h 45m", onTime.value)
        assertEquals("LEFT", onTime.status)
        assertFalse(onTime.overdue)

        val overdue = slaCountdown(now - 5 * MILLIS_PER_MINUTE, now)
        assertEquals("5m", overdue.value)
        assertEquals("OVERDUE", overdue.status)
        assertTrue(overdue.overdue)
    }
}
