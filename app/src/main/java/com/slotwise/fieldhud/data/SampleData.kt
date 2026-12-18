package com.slotwise.fieldhud.data

import com.slotwise.fieldhud.model.ChecklistItem
import com.slotwise.fieldhud.model.DispatchNote
import com.slotwise.fieldhud.model.EpaCertTier
import com.slotwise.fieldhud.model.JobStatus
import com.slotwise.fieldhud.model.MILLIS_PER_MINUTE
import com.slotwise.fieldhud.model.NoteCategory
import com.slotwise.fieldhud.model.PreStartChecklist
import com.slotwise.fieldhud.model.PriorityTier
import com.slotwise.fieldhud.model.SlaKind
import com.slotwise.fieldhud.model.SlaWindow
import com.slotwise.fieldhud.model.VanStockItem
import com.slotwise.fieldhud.model.WorkOrder
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Synthetic Tuesday shift for a commercial HVAC field technician.
 *
 * Every customer, address, timestamp and work order is fabricated for the
 * prototype. Timestamps are UTC so the demo clock is consistent on any device.
 */
object SampleData {

    const val SHIFT_DATE_LABEL = "Tuesday, 16 June 2026"
    const val PRIMARY_CONTACTOR_SKU = "P282-0321"
    const val FILTER_DRIER_SKU = "DHY01470"

    val SHIFT_ANCHOR_EPOCH_MS: Long = utcAt(14, 15)

    val vanStock: List<VanStockItem> = listOf(
        VanStockItem(
            sku = PRIMARY_CONTACTOR_SKU,
            name = "Carrier 2-pole 30A contactor",
            binLocation = "A-03",
            inVan = true,
        ),
        VanStockItem(
            sku = FILTER_DRIER_SKU,
            name = "Trane liquid-line filter drier",
            binLocation = "B-07",
            inVan = true,
        ),
        VanStockItem(
            sku = "CAP-4550",
            name = "45/5 µF dual run capacitor",
            binLocation = "A-01",
            inVan = true,
        ),
        VanStockItem(
            sku = "IGN-HSI-01",
            name = "Hot surface igniter kit",
            binLocation = "C-02",
            inVan = true,
        ),
        VanStockItem(
            sku = "TXV-410-3T",
            name = "R-410A thermal expansion valve (3-ton)",
            binLocation = "B-04",
            inVan = false,
        ),
        VanStockItem(
            sku = "ECM-13HP",
            name = "1/3 HP ECM blower motor",
            binLocation = "D-01",
            inVan = true,
        ),
    )

    val workOrders: List<WorkOrder> = listOf(
        WorkOrder(
            id = "WO-2601",
            title = "Data hall CRAC down — 24 racks at heat risk",
            siteName = "Northgate Colocation",
            siteAddress = "4100 Mercer Way, Building B",
            priority = PriorityTier.P1_EMERGENCY,
            status = JobStatus.DISPATCHED,
            requiredEpaTier = EpaCertTier.UNIVERSAL,
            requiresNfpa70eTwoPerson = true,
            requiredSkus = listOf(PRIMARY_CONTACTOR_SKU),
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = true,
            ),
            responseSla = responseFrom(utcAt(14, 0)),
            restoreSla = restoreFrom(utcAt(14, 0)),
            lastUpdatedAtEpochMs = utcAt(14, 6),
            notes = listOf(
                note(
                    id = "seed-2601-01",
                    at = utcAt(14, 0),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as P1 Emergency. EPA 608 Universal and NFPA 70E two-person energized-panel requirements attached.",
                ),
                note(
                    id = "seed-2601-02",
                    at = utcAt(14, 4),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: EPA 608 tier verified (Universal).",
                ),
                note(
                    id = "seed-2601-03",
                    at = utcAt(14, 5),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2601-04",
                    at = utcAt(14, 6),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Required parts verified on van.",
                ),
            ),
        ),
        WorkOrder(
            id = "WO-2602",
            title = "RTU-3 tripped on high-head pressure — cold storage at 41°F",
            siteName = "Harborview Cold Storage",
            siteAddress = "88 Dock Street, Roof Bay 3",
            priority = PriorityTier.P1_EMERGENCY,
            status = JobStatus.DISPATCHED,
            requiredEpaTier = EpaCertTier.TYPE_II,
            requiresNfpa70eTwoPerson = false,
            requiredSkus = listOf(PRIMARY_CONTACTOR_SKU, "CAP-4550"),
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = true,
            ),
            responseSla = responseFrom(utcAt(14, 5)),
            restoreSla = restoreFrom(utcAt(14, 5)),
            lastUpdatedAtEpochMs = utcAt(14, 9),
            notes = listOf(
                note(
                    id = "seed-2602-01",
                    at = utcAt(14, 5),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as P1 Emergency. EPA 608 Type II requirement attached.",
                ),
                note(
                    id = "seed-2602-02",
                    at = utcAt(14, 7),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: EPA 608 tier verified (Type II).",
                ),
                note(
                    id = "seed-2602-03",
                    at = utcAt(14, 8),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2602-04",
                    at = utcAt(14, 9),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Required parts verified on van.",
                ),
            ),
        ),
        WorkOrder(
            id = "WO-2603",
            title = "RTU-5 contactor chattering at energized 480V panel",
            siteName = "Lakeside Medical Plaza",
            siteAddress = "1200 Lakeside Drive, Mechanical Penthouse",
            priority = PriorityTier.P2_URGENT,
            status = JobStatus.DISPATCHED,
            requiredEpaTier = EpaCertTier.TYPE_III,
            requiresNfpa70eTwoPerson = true,
            requiredSkus = listOf(PRIMARY_CONTACTOR_SKU),
            checklist = PreStartChecklist(
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = true,
            ),
            responseSla = responseFrom(utcAt(14, 8)),
            restoreSla = restoreFrom(utcAt(14, 8)),
            lastUpdatedAtEpochMs = utcAt(14, 10),
            notes = listOf(
                note(
                    id = "seed-2603-01",
                    at = utcAt(14, 8),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as P2 Urgent. EPA 608 Type III and NFPA 70E two-person energized-panel requirements attached.",
                ),
                note(
                    id = "seed-2603-02",
                    at = utcAt(14, 9),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2603-03",
                    at = utcAt(14, 10),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Required parts verified on van.",
                ),
            ),
        ),
        WorkOrder(
            id = "WO-2604",
            title = "Walk-in cooler icing — restricted liquid-line filter drier",
            siteName = "Cedar & Oak Grocery",
            siteAddress = "245 Cedar Avenue, Rear Mechanical Room",
            priority = PriorityTier.P2_URGENT,
            status = JobStatus.BLOCKED_MISSING_PART,
            requiredEpaTier = EpaCertTier.TYPE_II,
            requiresNfpa70eTwoPerson = false,
            requiredSkus = listOf(FILTER_DRIER_SKU, "TXV-410-3T"),
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = false,
            ),
            responseSla = responseFrom(utcAt(14, 10)),
            restoreSla = restoreFrom(utcAt(14, 10)),
            missingPartFlaggedAtEpochMs = utcAt(14, 12),
            lastUpdatedAtEpochMs = utcAt(14, 12),
            notes = listOf(
                note(
                    id = "seed-2604-01",
                    at = utcAt(14, 10),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as P2 Urgent. EPA 608 Type II requirement attached.",
                ),
                note(
                    id = "seed-2604-02",
                    at = utcAt(14, 10, 20),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: EPA 608 tier verified (Type II).",
                ),
                note(
                    id = "seed-2604-03",
                    at = utcAt(14, 10, 40),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2604-04",
                    at = utcAt(14, 12),
                    category = NoteCategory.STATUS,
                    message = "Missing part flagged: TXV-410-3T — R-410A thermal expansion valve (3-ton). Status: Dispatched → Missing part.",
                ),
            ),
        ),
        WorkOrder(
            id = "WO-2605",
            title = "Quarterly PM — RTU-2 heating sequence and capacitor check",
            siteName = "Summit Ridge Apartments",
            siteAddress = "700 Summit Ridge Road, Building C Roof",
            priority = PriorityTier.PM_ROUTINE,
            status = JobStatus.ACCEPTED,
            requiredEpaTier = EpaCertTier.TYPE_II,
            requiresNfpa70eTwoPerson = false,
            requiredSkus = listOf("CAP-4550", "IGN-HSI-01"),
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = true,
            ),
            responseSla = responseFrom(utcAt(14, 12)),
            restoreSla = restoreFrom(utcAt(14, 12)),
            acceptedAtEpochMs = utcAt(14, 13),
            lastUpdatedAtEpochMs = utcAt(14, 13),
            notes = listOf(
                note(
                    id = "seed-2605-01",
                    at = utcAt(14, 12),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as PM Routine. EPA 608 Type II requirement attached.",
                ),
                note(
                    id = "seed-2605-02",
                    at = utcAt(14, 12, 10),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: EPA 608 tier verified (Type II).",
                ),
                note(
                    id = "seed-2605-03",
                    at = utcAt(14, 12, 20),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2605-04",
                    at = utcAt(14, 12, 30),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Required parts verified on van.",
                ),
                note(
                    id = "seed-2605-05",
                    at = utcAt(14, 13),
                    category = NoteCategory.STATUS,
                    message = "Job accepted by field tech. Status: Dispatched → Accepted.",
                ),
            ),
        ),
        WorkOrder(
            id = "WO-2606",
            title = "PM — low-pressure chiller purge unit inspection and drier swap",
            siteName = "Willow Creek Medical Center",
            siteAddress = "900 Willow Creek Boulevard, Central Plant",
            priority = PriorityTier.PM_ROUTINE,
            status = JobStatus.DISPATCHED,
            requiredEpaTier = EpaCertTier.TYPE_III,
            requiresNfpa70eTwoPerson = false,
            requiredSkus = listOf(FILTER_DRIER_SKU),
            checklist = PreStartChecklist(
                epa608TierVerified = true,
                lockOutTagOutApplied = true,
                requiredPartsOnVanVerified = true,
            ),
            responseSla = responseFrom(utcAt(14, 14)),
            restoreSla = restoreFrom(utcAt(14, 14)),
            lastUpdatedAtEpochMs = utcAt(14, 14, 30),
            notes = listOf(
                note(
                    id = "seed-2606-01",
                    at = utcAt(14, 14),
                    category = NoteCategory.DISPATCH,
                    message = "Job dispatched as PM Routine. EPA 608 Type III requirement attached.",
                ),
                note(
                    id = "seed-2606-02",
                    at = utcAt(14, 14, 10),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: EPA 608 tier verified (Type III).",
                ),
                note(
                    id = "seed-2606-03",
                    at = utcAt(14, 14, 20),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Lock-out/tag-out applied.",
                ),
                note(
                    id = "seed-2606-04",
                    at = utcAt(14, 14, 30),
                    category = NoteCategory.CHECKLIST,
                    message = "Checklist checked: Required parts verified on van.",
                ),
            ),
        ),
    )

    private fun utcAt(hour: Int, minute: Int, second: Int = 0): Long =
        LocalDateTime.of(2026, 6, 16, hour, minute, second)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

    private fun responseFrom(dispatchedAtEpochMs: Long): SlaWindow = SlaWindow(
        kind = SlaKind.RESPONSE,
        windowMinutes = 120,
        startedAtEpochMs = dispatchedAtEpochMs,
        dueAtEpochMs = dispatchedAtEpochMs + 120 * MILLIS_PER_MINUTE,
    )

    private fun restoreFrom(dispatchedAtEpochMs: Long): SlaWindow = SlaWindow(
        kind = SlaKind.RESTORE,
        windowMinutes = 240,
        startedAtEpochMs = dispatchedAtEpochMs,
        dueAtEpochMs = dispatchedAtEpochMs + 240 * MILLIS_PER_MINUTE,
    )

    private fun note(
        id: String,
        at: Long,
        category: NoteCategory,
        message: String,
    ): DispatchNote = DispatchNote(
        id = id,
        timestampEpochMs = at,
        category = category,
        message = message,
    )
}
