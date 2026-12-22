package com.slotwise.fieldhud.model

const val MILLIS_PER_MINUTE: Long = 60_000L

enum class PriorityTier(val code: String, val label: String, val urgencyRank: Int) {
    P1_EMERGENCY("P1", "Emergency", 0),
    P2_URGENT("P2", "Urgent", 1),
    PM_ROUTINE("PM", "Routine", 2),
}

enum class EpaCertTier(val label: String) {
    TYPE_II("Type II"),
    TYPE_III("Type III"),
    UNIVERSAL("Universal"),
}

enum class JobStatus(val label: String) {
    DISPATCHED("Dispatched"),
    ACCEPTED("Accepted"),
    IN_PROGRESS("In progress"),
    BLOCKED_MISSING_PART("Missing part"),
    COMPLETED("Complete"),
}

enum class QueueFilter(val label: String) {
    ALL("All"),
    P1("P1"),
    SAFETY_HOLD("Safety Hold"),
}

enum class SlaKind(val label: String) {
    RESPONSE("Response"),
    RESTORE("Restore"),
}

enum class ChecklistItem(val title: String) {
    EPA_608_TIER_VERIFIED("EPA 608 tier verified"),
    NFPA_70E_SECOND_PERSON_CONFIRMED("NFPA 70E second person confirmed"),
    LOCK_OUT_TAG_OUT_APPLIED("Lock-out/tag-out applied"),
    REQUIRED_PARTS_VERIFIED_ON_VAN("Required parts verified on van"),
}

enum class NoteCategory(val label: String) {
    DISPATCH("DISPATCH"),
    STATUS("STATUS"),
    CHECKLIST("CHECKLIST"),
    INVENTORY("INVENTORY"),
    OVERRUN("OVERRUN"),
}

data class SlaWindow(
    val kind: SlaKind,
    val windowMinutes: Int,
    val startedAtEpochMs: Long,
    val dueAtEpochMs: Long,
) {
    fun extendedBy(minutes: Int): SlaWindow =
        copy(dueAtEpochMs = dueAtEpochMs + minutes * MILLIS_PER_MINUTE)

    fun isOverdue(nowEpochMs: Long): Boolean = nowEpochMs > dueAtEpochMs
}

data class PreStartChecklist(
    val epa608TierVerified: Boolean = false,
    val nfpa70eSecondPersonConfirmed: Boolean = false,
    val lockOutTagOutApplied: Boolean = false,
    val requiredPartsOnVanVerified: Boolean = false,
) {
    fun isChecked(item: ChecklistItem): Boolean = when (item) {
        ChecklistItem.EPA_608_TIER_VERIFIED -> epa608TierVerified
        ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED -> nfpa70eSecondPersonConfirmed
        ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED -> lockOutTagOutApplied
        ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN -> requiredPartsOnVanVerified
    }

    fun withItem(item: ChecklistItem, checked: Boolean): PreStartChecklist = when (item) {
        ChecklistItem.EPA_608_TIER_VERIFIED -> copy(epa608TierVerified = checked)
        ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED -> copy(nfpa70eSecondPersonConfirmed = checked)
        ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED -> copy(lockOutTagOutApplied = checked)
        ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN -> copy(requiredPartsOnVanVerified = checked)
    }
}

data class DispatchNote(
    val id: String,
    val timestampEpochMs: Long,
    val category: NoteCategory,
    val message: String,
)

data class VanStockItem(
    val sku: String,
    val name: String,
    val binLocation: String,
    val inVan: Boolean,
)

data class WorkOrder(
    val id: String,
    val title: String,
    val siteName: String,
    val siteAddress: String,
    val priority: PriorityTier,
    val status: JobStatus,
    val requiredEpaTier: EpaCertTier,
    val requiresNfpa70eTwoPerson: Boolean,
    val requiredSkus: List<String>,
    val checklist: PreStartChecklist,
    val responseSla: SlaWindow,
    val restoreSla: SlaWindow,
    val overrunMinutes: Int = 0,
    val acceptedAtEpochMs: Long? = null,
    val startedAtEpochMs: Long? = null,
    val completedAtEpochMs: Long? = null,
    val missingPartFlaggedAtEpochMs: Long? = null,
    val missingPartClearedAtEpochMs: Long? = null,
    val lastUpdatedAtEpochMs: Long = responseSla.startedAtEpochMs,
    val notes: List<DispatchNote> = emptyList(),
) {
    val dispatchedAtEpochMs: Long
        get() = responseSla.startedAtEpochMs

    val requiredChecklistItems: List<ChecklistItem>
        get() = buildList {
            add(ChecklistItem.EPA_608_TIER_VERIFIED)
            if (requiresNfpa70eTwoPerson) add(ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED)
            add(ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED)
            add(ChecklistItem.REQUIRED_PARTS_VERIFIED_ON_VAN)
        }

    val openSafetyHoldItems: List<ChecklistItem>
        get() = buildList {
            if (!checklist.epa608TierVerified) add(ChecklistItem.EPA_608_TIER_VERIFIED)
            if (requiresNfpa70eTwoPerson && !checklist.nfpa70eSecondPersonConfirmed) {
                add(ChecklistItem.NFPA_70E_SECOND_PERSON_CONFIRMED)
            }
            if (!checklist.lockOutTagOutApplied) add(ChecklistItem.LOCK_OUT_TAG_OUT_APPLIED)
        }

    val isOnSafetyHold: Boolean
        get() = openSafetyHoldItems.isNotEmpty()
}

/**
 * Active jobs sort before completed jobs. Inside active work, P1 jobs sort
 * first, then P2, then PM; the earliest response deadline wins, and restore
 * deadline and job id break remaining ties. Completed jobs keep the same
 * relative order at the end of the queue.
 */
val workOrderUrgencyComparator: Comparator<WorkOrder> =
    compareBy<WorkOrder>(
        { it.status == JobStatus.COMPLETED },
        { it.priority.urgencyRank },
        { it.responseSla.dueAtEpochMs },
        { it.restoreSla.dueAtEpochMs },
        { it.id },
    )

fun WorkOrder.checklistAuditLabel(item: ChecklistItem): String = when (item) {
    ChecklistItem.EPA_608_TIER_VERIFIED -> "${item.title} (${requiredEpaTier.label})"
    else -> item.title
}

fun WorkOrder.missingRequiredSkus(vanStock: List<VanStockItem>): List<String> {
    val skusInVan = vanStock.asSequence().filter { it.inVan }.map { it.sku }.toSet()
    return requiredSkus.filterNot { it in skusInVan }
}

/**
 * Every reason the Start Job action is locked. The returned list is empty only
 * when the job is already in progress or all acceptance, safety and stock gates
 * are clear. Completed work reports that it is already complete.
 */
fun WorkOrder.startBlockReasons(vanStock: List<VanStockItem>): List<String> {
    if (status == JobStatus.IN_PROGRESS) return emptyList()
    if (status == JobStatus.COMPLETED) return listOf("Work is already complete.")

    val reasons = mutableListOf<String>()

    if (status == JobStatus.BLOCKED_MISSING_PART) {
        reasons += "Resolve the missing-part hold."
    }
    if (acceptedAtEpochMs == null) {
        reasons += "Accept the job before starting."
    }
    if (!checklist.epa608TierVerified) {
        reasons += "Verify EPA 608 ${requiredEpaTier.label} certification."
    }
    if (requiresNfpa70eTwoPerson && !checklist.nfpa70eSecondPersonConfirmed) {
        reasons += "Confirm the second NFPA 70E safety-trained tech."
    }
    if (!checklist.lockOutTagOutApplied) {
        reasons += "Apply lock-out/tag-out."
    }

    val missingSkus = missingRequiredSkus(vanStock)
    if (missingSkus.isNotEmpty()) {
        reasons += "Restock missing SKU: ${missingSkus.joinToString(", ")}."
    }
    if (!checklist.requiredPartsOnVanVerified) {
        reasons += "Verify required parts on van."
    }

    return reasons
}
