package com.slotwise.fieldhud.ui

import androidx.lifecycle.ViewModel
import com.slotwise.fieldhud.data.SampleData
import com.slotwise.fieldhud.model.ChecklistItem
import com.slotwise.fieldhud.model.DispatchNote
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.NoteCategory
import com.slotwise.fieldhud.model.PriorityTier
import com.slotwise.fieldhud.model.QueueFilter
import com.slotwise.fieldhud.model.VanStockItem
import com.slotwise.fieldhud.model.WorkOrder
import com.slotwise.fieldhud.model.checklistAuditLabel
import com.slotwise.fieldhud.model.missingRequiredSkus
import com.slotwise.fieldhud.model.startBlockReasons
import com.slotwise.fieldhud.model.workOrderUrgencyComparator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

fun interface TimeSource {
    fun nowEpochMs(): Long
}

/**
 * Demo clock anchored at the synthetic Tuesday shift start. It advances with
 * real elapsed time, so SLA badges and new audit notes stay coherent whenever
 * the prototype is opened.
 */
class ShiftClock(
    anchorEpochMs: Long = SampleData.SHIFT_ANCHOR_EPOCH_MS,
    private val elapsedMs: () -> Long = { System.nanoTime() / 1_000_000L },
) : TimeSource {
    private val startedAtElapsedMs: Long = elapsedMs()
    private val anchorEpochMs: Long = anchorEpochMs

    override fun nowEpochMs(): Long = anchorEpochMs + (elapsedMs() - startedAtElapsedMs)
}

data class FieldHudUiState(
    val jobs: List<WorkOrder> = emptyList(),
    val vanStock: List<VanStockItem> = emptyList(),
    val selectedJobId: String? = null,
    val queueFilter: QueueFilter = QueueFilter.ALL,
    val nowEpochMs: Long = 0L,
) {
    val selectedJob: WorkOrder?
        get() = jobs.firstOrNull { it.id == selectedJobId }

    val orderedJobs: List<WorkOrder>
        get() = jobs.sortedWith(workOrderUrgencyComparator)

    val visibleJobs: List<WorkOrder>
        get() = orderedJobs.filter { matches(it, queueFilter) }

    /** Active P1 jobs. Completed work is excluded. */
    val p1Count: Int
        get() = jobs.count { it.priority == PriorityTier.P1_EMERGENCY && it.status != JobStatus.COMPLETED }

    val safetyHoldCount: Int
        get() = jobs.count { it.isOnSafetyHold }

    val missingSkuCount: Int
        get() = vanStock.count { !it.inVan }

    val inVanCount: Int
        get() = vanStock.count { it.inVan }

    fun countFor(filter: QueueFilter): Int = orderedJobs.count { matches(it, filter) }

    fun stockFor(sku: String): VanStockItem? = vanStock.firstOrNull { it.sku == sku }

    fun missingSkus(job: WorkOrder): List<String> = job.missingRequiredSkus(vanStock)

    fun nextInVanSku(job: WorkOrder): String? =
        job.requiredSkus.firstOrNull { sku -> stockFor(sku)?.inVan == true }

    fun startGateReasons(job: WorkOrder): List<String> = job.startBlockReasons(vanStock)

    /** SLA countdown reference time. Completed work freezes at its completion time. */
    fun slaNow(job: WorkOrder): Long =
        if (job.status == JobStatus.COMPLETED) job.completedAtEpochMs ?: nowEpochMs else nowEpochMs

    private fun matches(job: WorkOrder, filter: QueueFilter): Boolean = when (filter) {
        QueueFilter.ALL -> true
        QueueFilter.P1 -> job.priority == PriorityTier.P1_EMERGENCY
        QueueFilter.SAFETY_HOLD -> job.isOnSafetyHold
    }
}

/**
 * Offline ViewModel for the field HUD. All state is immutable and exposed as a
 * single [StateFlow]. Every successful action adds one local audit note.
 */
class FieldHudViewModel(
    initialJobs: List<WorkOrder> = SampleData.workOrders,
    initialVanStock: List<VanStockItem> = SampleData.vanStock,
    private val clock: TimeSource = ShiftClock(),
) : ViewModel() {

    private var noteSequence: Long = 0L
    private val initialNowEpochMs: Long = clock.nowEpochMs()

    private val _uiState = MutableStateFlow(
        FieldHudUiState(
            jobs = initialJobs,
            vanStock = initialVanStock,
            selectedJobId = initialJobs.sortedWith(workOrderUrgencyComparator).firstOrNull()?.id,
            queueFilter = QueueFilter.ALL,
            nowEpochMs = initialNowEpochMs,
        ),
    )
    val uiState: StateFlow<FieldHudUiState> = _uiState.asStateFlow()

    fun refreshClock() {
        val now = clock.nowEpochMs()
        _uiState.update { it.copy(nowEpochMs = now) }
    }

    fun selectJob(jobId: String) {
        val state = _uiState.value
        if (state.jobs.none { it.id == jobId }) return
        _uiState.value = state.copy(
            selectedJobId = jobId,
            nowEpochMs = clock.nowEpochMs(),
        )
    }

    fun setQueueFilter(filter: QueueFilter) {
        _uiState.update { state ->
            state.copy(queueFilter = filter, nowEpochMs = clock.nowEpochMs())
        }
    }

    fun acceptJob(jobId: String): Boolean {
        val state = _uiState.value
        val job = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (job.status != JobStatus.DISPATCHED) return false

        val now = clock.nowEpochMs()
        val updated = job.copy(
            status = JobStatus.ACCEPTED,
            acceptedAtEpochMs = now,
            lastUpdatedAtEpochMs = now,
            notes = job.notes + auditNote(
                at = now,
                category = NoteCategory.STATUS,
                message = "Job accepted by field tech. Status: Dispatched → Accepted.",
            ),
        )
        replaceJob(updated, now)
        return true
    }

    /**
     * Enforces the pre-start safety gate. A job must be accepted, every
     * required checklist item must be checked, and every required SKU must be
     * in the van. Rejected calls do not change state or add audit notes.
     */
    fun startJob(jobId: String): Boolean {
        val state = _uiState.value
        val job = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (job.status != JobStatus.ACCEPTED) return false
        if (job.startedAtEpochMs != null) return false
        if (job.startBlockReasons(state.vanStock).isNotEmpty()) return false

        val now = clock.nowEpochMs()
        val updated = job.copy(
            status = JobStatus.IN_PROGRESS,
            startedAtEpochMs = now,
            lastUpdatedAtEpochMs = now,
            notes = job.notes + auditNote(
                at = now,
                category = NoteCategory.STATUS,
                message = "Work started by field tech. Status: Accepted → In progress. Safety gate cleared.",
            ),
        )
        replaceJob(updated, now)
        return true
    }

    /**
     * Closes a job that is in progress. The status becomes Complete, both SLA
     * clocks stop at the completion time, and one local audit note is added.
     * Any other status is rejected without changing state.
     */
    fun completeJob(jobId: String): Boolean {
        val state = _uiState.value
        val job = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (job.status != JobStatus.IN_PROGRESS) return false

        val now = clock.nowEpochMs()
        val updated = job.copy(
            status = JobStatus.COMPLETED,
            completedAtEpochMs = now,
            lastUpdatedAtEpochMs = now,
            notes = job.notes + auditNote(
                at = now,
                category = NoteCategory.STATUS,
                message = "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped.",
            ),
        )
        replaceJob(updated, now)
        return true
    }

    /**
     * Logs a 30-minute overrun and extends both SLA clocks. The job status does
     * not change. Completed work is rejected.
     */
    fun logOverrun(jobId: String): Boolean {
        val state = _uiState.value
        val job = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (job.status == JobStatus.COMPLETED) return false

        val now = clock.nowEpochMs()
        val extendedResponse = job.responseSla.extendedBy(OVERRUN_STEP_MINUTES)
        val extendedRestore = job.restoreSla.extendedBy(OVERRUN_STEP_MINUTES)
        val updated = job.copy(
            responseSla = extendedResponse,
            restoreSla = extendedRestore,
            overrunMinutes = job.overrunMinutes + OVERRUN_STEP_MINUTES,
            lastUpdatedAtEpochMs = now,
            notes = job.notes + auditNote(
                at = now,
                category = NoteCategory.OVERRUN,
                message = "Overrun logged: +${OVERRUN_STEP_MINUTES}m. Response due ${formatClockTime(extendedResponse.dueAtEpochMs)}, restore due ${formatClockTime(extendedRestore.dueAtEpochMs)}.",
            ),
        )
        replaceJob(updated, now)
        return true
    }

    /**
     * Flags one required SKU as missing from the van and moves the job into the
     * missing-part hold. When [sku] is null, the first required SKU that is
     * currently in the van is flagged. The live stock item becomes missing,
     * the job timestamp is recorded, and every affected active job gets an
     * audit note. Completed jobs are rejected and receive no stock notes.
     */
    fun flagMissingPart(jobId: String, sku: String? = null): Boolean {
        val state = _uiState.value
        val sourceJob = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (sourceJob.status == JobStatus.COMPLETED) return false
        val stockBySku = state.vanStock.associateBy { it.sku }

        val targetSku = if (sku != null) {
            sku.takeIf { sourceJob.requiredSkus.contains(it) && stockBySku[it]?.inVan == true }
                ?: return false
        } else {
            sourceJob.requiredSkus.firstOrNull { stockBySku[it]?.inVan == true } ?: return false
        }
        val targetStock = stockBySku.getValue(targetSku)
        val now = clock.nowEpochMs()

        val newStock = state.vanStock.map { stock ->
            if (stock.sku == targetSku) stock.copy(inVan = false) else stock
        }

        val updatedJobs = state.jobs.map { job ->
            if (!job.requiredSkus.contains(targetSku) || job.status == JobStatus.COMPLETED) {
                job
            } else if (job.id == sourceJob.id) {
                val previousStatus = job.status
                val transition = if (previousStatus == JobStatus.BLOCKED_MISSING_PART) {
                    "Status remains Missing part."
                } else {
                    "Status: ${previousStatus.label} → Missing part."
                }
                val message = "Missing part flagged: ${targetStock.sku} — ${targetStock.name}. $transition"
                job.copy(
                    status = JobStatus.BLOCKED_MISSING_PART,
                    checklist = job.checklist.withItem(
                        ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN,
                        false,
                    ),
                    missingPartFlaggedAtEpochMs = now,
                    missingPartClearedAtEpochMs = null,
                    lastUpdatedAtEpochMs = now,
                    notes = job.notes + auditNote(now, NoteCategory.STATUS, message),
                )
            } else {
                val affectedBeforeStart = job.startedAtEpochMs == null
                val hadPartsVerified = job.checklist.requiredPartsOnVanVerified
                val clearVerification = affectedBeforeStart && hadPartsVerified
                val message = if (clearVerification) {
                    "Van stock update: ${targetStock.sku} marked missing. Required-part verification cleared."
                } else {
                    "Van stock update: ${targetStock.sku} marked missing."
                }
                job.copy(
                    checklist = if (clearVerification) {
                        job.checklist.withItem(ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN, false)
                    } else {
                        job.checklist
                    },
                    lastUpdatedAtEpochMs = now,
                    notes = job.notes + auditNote(now, NoteCategory.INVENTORY, message),
                )
            }
        }

        _uiState.value = state.copy(
            jobs = updatedJobs,
            vanStock = newStock,
            nowEpochMs = now,
        )
        return true
    }

    /**
     * Marks a required SKU as back in the van. If that restores every required
     * SKU for a job on missing-part hold, the hold is released to its prior
     * stage: Dispatched, Accepted, or In progress. Completed jobs are rejected
     * and receive no stock notes.
     */
    fun markPartInVan(jobId: String, sku: String): Boolean {
        val state = _uiState.value
        val sourceJob = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (sourceJob.status == JobStatus.COMPLETED) return false
        if (!sourceJob.requiredSkus.contains(sku)) return false
        val targetStock = state.vanStock.firstOrNull { it.sku == sku } ?: return false
        if (targetStock.inVan) return false

        val now = clock.nowEpochMs()
        val newStock = state.vanStock.map { stock ->
            if (stock.sku == sku) stock.copy(inVan = true) else stock
        }
        val skusInVan = newStock.asSequence().filter { it.inVan }.map { it.sku }.toSet()

        val updatedJobs = state.jobs.map { job ->
            if (!job.requiredSkus.contains(sku) || job.status == JobStatus.COMPLETED) {
                job
            } else {
                val inventoryNote = auditNote(
                    at = now,
                    category = NoteCategory.INVENTORY,
                    message = "Van stock restocked: ${targetStock.sku} — ${targetStock.name}.",
                )
                val allPartsInVan = job.requiredSkus.all { it in skusInVan }
                if (job.status == JobStatus.BLOCKED_MISSING_PART && allPartsInVan) {
                    val resumedStatus = when {
                        job.startedAtEpochMs != null -> JobStatus.IN_PROGRESS
                        job.acceptedAtEpochMs != null -> JobStatus.ACCEPTED
                        else -> JobStatus.DISPATCHED
                    }
                    val resumedChecklist = if (job.startedAtEpochMs != null) {
                        job.checklist.withItem(ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN, true)
                    } else {
                        job.checklist
                    }
                    val statusNote = auditNote(
                        at = now,
                        category = NoteCategory.STATUS,
                        message = "All required parts are in van. Status: Missing part → ${resumedStatus.label}.",
                    )
                    job.copy(
                        status = resumedStatus,
                        checklist = resumedChecklist,
                        missingPartClearedAtEpochMs = now,
                        lastUpdatedAtEpochMs = now,
                        notes = job.notes + inventoryNote + statusNote,
                    )
                } else {
                    job.copy(
                        lastUpdatedAtEpochMs = now,
                        notes = job.notes + inventoryNote,
                    )
                }
            }
        }

        _uiState.value = state.copy(
            jobs = updatedJobs,
            vanStock = newStock,
            nowEpochMs = now,
        )
        return true
    }

    /**
     * Toggles a required pre-start checklist item. NFPA 70E confirmation is
     * valid only when the job carries that flag, parts verification cannot be
     * checked while a required SKU is missing, and the checklist locks once
     * work has started.
     */
    fun toggleChecklistItem(jobId: String, item: ChecklistItem): Boolean {
        val state = _uiState.value
        val job = state.jobs.firstOrNull { it.id == jobId } ?: return false
        if (item !in job.requiredChecklistItems) return false
        if (job.startedAtEpochMs != null) return false

        val nextValue = !job.checklist.isChecked(item)
        if (
            nextValue &&
            item == ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN &&
            job.missingRequiredSkus(state.vanStock).isNotEmpty()
        ) {
            return false
        }

        val now = clock.nowEpochMs()
        val action = if (nextValue) "Checklist checked" else "Checklist cleared"
        val updated = job.copy(
            checklist = job.checklist.withItem(item, nextValue),
            lastUpdatedAtEpochMs = now,
            notes = job.notes + auditNote(
                at = now,
                category = NoteCategory.CHECKLIST,
                message = "$action: ${job.checklistAuditLabel(item)}.",
            ),
        )
        replaceJob(updated, now)
        return true
    }

    private fun replaceJob(updatedJob: WorkOrder, now: Long) {
        _uiState.update { state ->
            state.copy(
                jobs = state.jobs.map { job ->
                    if (job.id == updatedJob.id) updatedJob else job
                },
                nowEpochMs = now,
            )
        }
    }

    private fun auditNote(at: Long, category: NoteCategory, message: String): DispatchNote {
        noteSequence += 1L
        return DispatchNote(
            id = "local-$at-$noteSequence",
            timestampEpochMs = at,
            category = category,
            message = message,
        )
    }

    companion object {
        const val OVERRUN_STEP_MINUTES: Int = 30
    }
}
