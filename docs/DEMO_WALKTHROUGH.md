# Judge walkthrough

This five-minute route uses the six synthetic jobs that ship with Slotwise Field HUD. It shows every gate state: a clear gate, an NFPA 70E safety hold, an EPA 608 plus NFPA 70E hold, a missing-part hold, and completed work. Everything runs offline on the device.

## Before you start

1. Build, install, and launch the app from the repo root:

   ```bash
   ./gradlew assembleDebug
   pico-cli app install app/build/outputs/apk/debug/app-debug.apk
   pico-cli app launch com.slotwise.fieldhud
   ```

2. Keep the `ALL` queue filter selected. The queue starts in this order: `WO-2601`, `WO-2602`, `WO-2603`, `WO-2604`, `WO-2605`, `WO-2606`. `WO-2601` is selected at launch.
3. In the PICO window, the queue is on the left and the selected job detail is docked on the right. On a narrow screen, tap a job card to open the detail sheet and tap the `X` (`Close job detail`) to close it.
4. Check the gate state in the job detail under `START LOCKED · N OPEN` or `SAFETY GATE CLEAR`. The `NEXT ACTION` card names the next tap. The `SLA STATUS` panel on the right repeats the selected job's gate state and first open check.
5. Do not tap `Flag Missing Part` on this route. It moves the job to a missing-part hold and changes shared van stock.

The shift clock starts at `14:15Z` on Tuesday, 16 June 2026 and moves forward while the app runs. SLA due times stay fixed for each job. All state is in memory: when the app process ends, every job returns to the start state below.

## Start state

Top bar: `VAN 5/6 READY`, `2 ACTIVE P1`, `2 SAFETY HOLDS`. Filter tabs: `ALL 06`, `P1 02`, `SAFETY HOLD 02`.

| Job | Priority | Starts in | Open gate checks | Taps to finish |
| --- | --- | --- | --- | --- |
| `WO-2601` | P1 Emergency | `DISPATCHED` | 2: accept; confirm NFPA 70E second person | `Accept Job` → `NFPA 70E second person confirmed` → `Start Job` → `Complete Job` |
| `WO-2602` | P1 Emergency | `DISPATCHED` | 1: accept | `Accept Job` → `Start Job` → `Complete Job` |
| `WO-2603` | P2 Urgent | `DISPATCHED` | 3: accept; verify EPA 608 Type III; confirm NFPA 70E second person | `Accept Job` → `EPA 608 tier verified` → `NFPA 70E second person confirmed` → `Start Job` → `Complete Job` |
| `WO-2604` | P2 Urgent | `MISSING PART` | 4: resolve part hold; accept; restock `TXV-410-3T`; verify parts | `Mark in van` (`TXV-410-3T` row) → `Accept Job` → `Required parts verified on van` → `Start Job` → `Complete Job` |
| `WO-2605` | PM Routine | `ACCEPTED` | 0: gate clear | `Start Job` → `Complete Job` |
| `WO-2606` | PM Routine | `DISPATCHED` | 1: accept | `Accept Job` → `Start Job` → `Complete Job` |

| Job | Response due | Restore due |
| --- | --- | --- |
| `WO-2601` | `16:00Z` | `18:00Z` |
| `WO-2602` | `16:05Z` | `18:05Z` |
| `WO-2603` | `16:08Z` | `18:08Z` |
| `WO-2604` | `16:10Z` | `18:10Z` |
| `WO-2605` | `16:12Z` | `18:12Z` |
| `WO-2606` | `16:14Z` | `18:14Z` |

Each tap adds a newest-first note under `DISPATCH NOTES` with a `HH:MM:SSZ` UTC timestamp.

## `WO-2601` — NFPA 70E safety hold

Starts `DISPATCHED`; P1 Emergency; EPA 608 Universal; `NFPA 70E · 2-PERSON`; required SKU `P282-0321` is in van. Checklist `3/4 CHECKED`. Open gates: "Accept the job before starting.", "Confirm the second NFPA 70E safety-trained tech." Tag: `SAFETY HOLD · 1 OPEN`. `NEXT ACTION`: `Accept Job`. The card is already selected.

| Tap | Expected result |
| --- | --- |
| `Accept Job` | Status `ACCEPTED`. Gate panel changes to `START LOCKED · 1 OPEN` with "Confirm the second NFPA 70E safety-trained tech." `NEXT ACTION` becomes `Confirm the second NFPA 70E safety-trained tech` with "Start Job stays locked until this last gate check clears. Complete Job needs work in progress." `Start Job` shows `1 check open`. Newest note: "Job accepted by field tech. Status: Dispatched → Accepted." |
| Checklist row `NFPA 70E second person confirmed` | Checklist `4/4 CHECKED`. `SAFETY HOLD · 1 OPEN` disappears from the card and detail; safety hold count drops by 1. Gate panel changes to `SAFETY GATE CLEAR` with "Acceptance, safety checks, and van stock are clear. Start Job is unlocked." `NEXT ACTION` becomes `Start Job`; `Start Job` is enabled with `Gate clear`. Newest note: "Checklist checked: NFPA 70E second person confirmed." |
| `Start Job` | Status `IN PROGRESS`. Gate panel changes to `WORK IN PROGRESS`; checklist becomes `LOCKED · 4/4`. `NEXT ACTION` becomes `Complete Job`; `Complete Job` is enabled with `Close the job and stop SLA clocks`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`. Both SLA clocks show `STOPPED` with the value frozen at completion. Gate panel changes to `WORK COMPLETE`. `NEXT ACTION` becomes `Work complete` with "SLA clocks are stopped. All job actions are locked." All five action buttons and the stock buttons are disabled. The card moves to the bottom of the queue; active P1 count drops by 1; the job leaves the SLA panel on-deck list and next-deadline choice. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## `WO-2602` — no safety hold

Select the `WO-2602` queue card. Starts `DISPATCHED`; P1 Emergency; EPA 608 Type II. Required SKUs `P282-0321` and `CAP-4550` are in van. Checklist `3/3 CHECKED`. Open gate: "Accept the job before starting." `NEXT ACTION`: `Accept Job`; `Start Job` shows `1 check open`.

| Tap | Expected result |
| --- | --- |
| `Accept Job` | Status `ACCEPTED`. Gate panel changes to `SAFETY GATE CLEAR`. `NEXT ACTION` becomes `Start Job` with "Start gate is clear. Complete Job stays locked until work starts." `Start Job` is enabled with `Gate clear`. Newest note: "Job accepted by field tech. Status: Dispatched → Accepted." |
| `Start Job` | Status `IN PROGRESS`. Gate panel `WORK IN PROGRESS`; checklist `LOCKED · 3/3`; `NEXT ACTION` `Complete Job`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`; both SLA clocks `STOPPED`; gate panel `WORK COMPLETE`; `NEXT ACTION` `Work complete`; actions locked; card moves to the bottom of the queue; active P1 count drops by 1. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## `WO-2603` — EPA 608 and NFPA 70E hold

Select the `WO-2603` queue card. Starts `DISPATCHED`; P2 Urgent; EPA 608 Type III; `NFPA 70E · 2-PERSON`; required SKU `P282-0321` is in van. Checklist `2/4 CHECKED` (EPA 608 and NFPA 70E unchecked). Open gates: "Accept the job before starting.", "Verify EPA 608 Type III certification.", "Confirm the second NFPA 70E safety-trained tech." Tag: `SAFETY HOLD · 2 OPEN`. `NEXT ACTION`: `Accept Job`; `Start Job` shows `3 checks open`.

| Tap | Expected result |
| --- | --- |
| `Accept Job` | Status `ACCEPTED`. Gate panel `START LOCKED · 2 OPEN` (EPA 608 Type III and NFPA 70E). `NEXT ACTION` becomes `Verify EPA 608 Type III certification` with "Start Job stays locked until all 2 gate checks clear. Complete Job needs work in progress." `Start Job` shows `2 checks open`. Newest note: "Job accepted by field tech. Status: Dispatched → Accepted." |
| Checklist row `EPA 608 tier verified` | Checklist `3/4 CHECKED`. Tag changes from `SAFETY HOLD · 2 OPEN` to `SAFETY HOLD · 1 OPEN`; the job stays in the safety hold count because the NFPA 70E item is still open. Gate panel `START LOCKED · 1 OPEN` with "Confirm the second NFPA 70E safety-trained tech." `NEXT ACTION` becomes `Confirm the second NFPA 70E safety-trained tech` with "Start Job stays locked until this last gate check clears. Complete Job needs work in progress." `Start Job` shows `1 check open`. Newest note: "Checklist checked: EPA 608 tier verified (Type III)." |
| Checklist row `NFPA 70E second person confirmed` | Checklist `4/4 CHECKED`; safety hold tag disappears and the job leaves the Safety Hold list; safety hold count drops by 1. Gate panel `SAFETY GATE CLEAR`; `NEXT ACTION` `Start Job`; `Start Job` is enabled with `Gate clear`. Newest note: "Checklist checked: NFPA 70E second person confirmed." |
| `Start Job` | Status `IN PROGRESS`; gate panel `WORK IN PROGRESS`; checklist `LOCKED · 4/4`; `NEXT ACTION` `Complete Job`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`; both SLA clocks `STOPPED`; gate panel `WORK COMPLETE`; `NEXT ACTION` `Work complete`; actions locked; card moves to the bottom of the queue. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## `WO-2604` — missing-part hold

Select the `WO-2604` queue card. Starts `MISSING PART`; P2 Urgent; EPA 608 Type II. Required SKUs: `DHY01470` is `IN VAN`; `TXV-410-3T` is `MISSING`. Checklist `2/3 CHECKED`; `Required parts verified on van` is unchecked and disabled with "Blocked: restock TXV-410-3T before verifying." Open gates: "Resolve the missing-part hold.", "Accept the job before starting.", "Restock missing SKU: TXV-410-3T.", "Verify required parts on van." Gate panel `START LOCKED · 4 OPEN`. `NEXT ACTION`: `Mark TXV-410-3T in van`.

| Tap | Expected result |
| --- | --- |
| `Mark in van` on the `TXV-410-3T` stock row | Row shows `IN VAN` and the button becomes `Flag missing`; stock section shows `ALL IN VAN`; van count changes from `VAN 5/6 READY` to `VAN 6/6 READY`; the `VAN STOCK · 1 MISSING` row leaves the SLA panel. Status returns to `DISPATCHED`; `PART MISSING · TXV-410-3T` tag disappears. Gate panel `START LOCKED · 2 OPEN` with "Accept the job before starting." and "Verify required parts on van." The `Required parts verified on van` row is now enabled with "All 2 required SKUs are in the van." `NEXT ACTION` becomes `Accept Job`. Two new notes: "All required parts are in van. Status: Missing part → Dispatched." and "Van stock restocked: TXV-410-3T — R-410A thermal expansion valve (3-ton)." |
| `Accept Job` | Status `ACCEPTED`. Gate panel `START LOCKED · 1 OPEN` with "Verify required parts on van." `NEXT ACTION` becomes `Verify required parts on van` with "Start Job stays locked until this last gate check clears. Complete Job needs work in progress." `Start Job` shows `1 check open`. Newest note: "Job accepted by field tech. Status: Dispatched → Accepted." |
| Checklist row `Required parts verified on van` | Checklist `3/3 CHECKED`. Gate panel `SAFETY GATE CLEAR`; `NEXT ACTION` `Start Job`; `Start Job` is enabled with `Gate clear`. Newest note: "Checklist checked: Required parts verified on van." |
| `Start Job` | Status `IN PROGRESS`; gate panel `WORK IN PROGRESS`; checklist `LOCKED · 3/3`; `NEXT ACTION` `Complete Job`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`; both SLA clocks `STOPPED`; gate panel `WORK COMPLETE`; `NEXT ACTION` `Work complete`; actions locked; card moves to the bottom of the queue. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## `WO-2605` — accepted, gate clear

Select the `WO-2605` queue card. Starts `ACCEPTED`; PM Routine; EPA 608 Type II. Required SKUs `CAP-4550` and `IGN-HSI-01` are in van. Checklist `3/3 CHECKED`; no open gate checks; gate panel `SAFETY GATE CLEAR`. `NEXT ACTION`: `Start Job` with "Start gate is clear. Complete Job stays locked until work starts." `Accept Job` is disabled and shows `Accepted 14:13Z`.

| Tap | Expected result |
| --- | --- |
| `Start Job` | Status `IN PROGRESS`. Gate panel `WORK IN PROGRESS`; checklist `LOCKED · 3/3`; `NEXT ACTION` `Complete Job`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`; both SLA clocks `STOPPED`; gate panel `WORK COMPLETE`; `NEXT ACTION` `Work complete`; actions locked; card moves to the bottom of the queue; active P1 count does not change. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## `WO-2606` — routine PM, ready to accept

Select the `WO-2606` queue card. Starts `DISPATCHED`; PM Routine; EPA 608 Type III; required SKU `DHY01470` is in van. Checklist `3/3 CHECKED`. Open gate: "Accept the job before starting." `NEXT ACTION`: `Accept Job`; `Start Job` shows `1 check open`.

| Tap | Expected result |
| --- | --- |
| `Accept Job` | Status `ACCEPTED`; gate panel `SAFETY GATE CLEAR`; `NEXT ACTION` `Start Job`; `Start Job` is enabled with `Gate clear`. Newest note: "Job accepted by field tech. Status: Dispatched → Accepted." |
| `Start Job` | Status `IN PROGRESS`; gate panel `WORK IN PROGRESS`; checklist `LOCKED · 3/3`; `NEXT ACTION` `Complete Job`. Newest note: "Work started by field tech. Status: Accepted → In progress. Safety gate cleared." |
| `Complete Job` | Status `COMPLETE`; both SLA clocks `STOPPED`; gate panel `WORK COMPLETE`; `NEXT ACTION` `Work complete`; actions locked. Newest note: "Work completed by field tech. Status: In progress → Complete. SLA clocks stopped." |

## After all six jobs

- Queue: all six cards show `COMPLETE` with `STOPPED` SLA badges. Top bar: `VAN 6/6 READY`, `0 ACTIVE P1`, `0 SAFETY HOLDS`.
- Filter tabs: `ALL 06`, `P1 02`, `SAFETY HOLD 00`. Both P1 jobs remain listed under `P1` after completion.
- SLA panel: `P1 ACTIVE 0`, `SAFETY HOLDS 0`, `VAN READY 6/6`; `NEXT SLA DEADLINE` shows "No active SLA clocks."; `ON DECK · SLA ORDER` shows "No active jobs on deck."
- Each job detail shows `WORK COMPLETE`, the `Work complete` cue, and both clocks `STOPPED`.

## Optional checks

- Queue filters: `SAFETY HOLD` shows `WO-2601` and `WO-2603` at the start. A job leaves this list as soon as its last safety item is checked. `P1` shows `WO-2601` and `WO-2602`. Changing the filter does not change the selected job detail.
- `Log +30m Overrun` (active job only): adds 30 minutes to both SLA due times, shows `+30m` beside both clocks, and adds the note "Overrun logged: +30m. Response due HH:MMZ, restore due HH:MMZ." Status does not change.
- `Flag Missing Part` (active job only): flags the next in-van required SKU named on the button, or the SKU on a stock row's `Flag missing` button. The job enters `MISSING PART`; shared stock changes, and other active pre-start jobs that need that SKU get an inventory note and lose part verification if it was checked.
- Restart: all state is in memory. When the app process ends, every job, clock, stock level, and note returns to the start state in this guide.
