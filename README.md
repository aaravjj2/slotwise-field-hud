# Slotwise Field HUD

An offline-first Android companion prototype for commercial HVAC field technicians, built in Kotlin and Jetpack Compose for the PICO Space Program hackathon (Track A).

The app is a single-screen, dark, high-contrast field HUD. It runs entirely on-device with a synthetic Tuesday shift of six commercial HVAC work orders. There is no backend, no network permission, no cloud sync, no account, and no LLM integration.

## What is built

- **Assigned job queue** sorted by SLA urgency (P1 Emergency, then P2 Urgent, then PM Routine; inside a tier, earliest response deadline first), with All / P1 / Safety Hold filters.
- **Synthetic Tuesday data**: six jobs for Tuesday, 16 June 2026, each with a 2-hour response and 4-hour restore SLA clock, an EPA Section 608 tier (Type II, Type III, or Universal), an optional June 2026 NFPA 70E two-person energized-panel flag, and required truck-stock SKUs.
- **Van stock**: six synthetic SKUs with live IN VAN / MISSING state, including Carrier 2-pole 30A contactor `P282-0321` and Trane liquid-line filter drier `DHY01470`.
- **Job detail**: dual SLA countdown badges, quick actions, pre-start compliance checklist, required truck-stock rows with per-SKU stock actions, and a dispatch notes log.
- **One-tap actions**:
  - `Accept Job`: Dispatched → Accepted. Logs a timestamped status note.
  - `Log +30m Overrun`: extends both SLA deadlines by 30 minutes and appends an audit note. Status does not change.
  - `Flag Missing Part`: flags the next in-van required SKU (or a specific SKU from its stock row) as missing. Moves the job to the Missing part hold, updates missing-part timestamps, clears required-part verification, updates live van stock, and logs the change for every affected job.
  - `Start Job`: Accepted → In progress, but only when the pre-start gate is clear. The checklist locks once work starts.
- **Safety gate**: `Start Job` is disabled and rejected by the ViewModel until the job is accepted, every required checklist item is checked, and all required SKUs are in the van. The checklist covers EPA 608 tier verified, NFPA 70E second person confirmed (only when the job carries the two-person flag), lock-out/tag-out, and required parts verified on van. Parts verification cannot be checked while a required SKU is missing.
- **Missing-part recovery**: marking a missing SKU back in van releases a job from the Missing part hold only when all of its required SKUs are present. It returns to Dispatched, Accepted, or In progress based on its timestamps; pre-start jobs must re-verify parts before starting.
- **Local audit log**: dispatch notes are stored on the WorkOrder in StateFlow state. Every status transition is recorded with its old and new status on this device (flagging an extra SKU while already on hold notes that status remains Missing part). Checklist, inventory, and overrun events are also recorded. Notes display newest first with UTC timestamps.

## Safety Hold filter

`Safety Hold` shows jobs with at least one open safety checklist item: EPA 608 tier not verified, NFPA 70E second person not confirmed on a flagged job, or lock-out/tag-out not applied. A missing-part hold is shown separately as `PART MISSING`; it also blocks `Start Job` but is not counted as a safety hold.

## Project layout

```
app/src/main/java/com/slotwise/fieldhud/
  MainActivity.kt
  model/WorkOrderModels.kt
  data/SampleData.kt
  ui/Theme.kt
  ui/FieldHudViewModel.kt
  ui/FieldHudScreen.kt
  ui/JobDetailSheet.kt
  ui/HudFormatters.kt
app/src/test/java/com/slotwise/fieldhud/ui/FieldHudViewModelTest.kt
```

- `WorkOrderModels.kt`: immutable enums and data classes, urgency comparator, safety-hold and start-gate rules.
- `SampleData.kt`: synthetic Tuesday work orders, van stock, and seed audit notes.
- `FieldHudViewModel.kt`: single immutable `FieldHudUiState` exposed as `StateFlow`, with accept, start, overrun, missing-part, restock, checklist, selection, and filter actions.
- `FieldHudScreen.kt` / `JobDetailSheet.kt`: adaptive two-pane Compose HUD on wide displays (920dp and above) and a queue plus modal bottom sheet on phones. No XR or OpenXR SDK is used; this is a standard 2D Android app that can run on Android devices and headsets that support Android apps.
- `Theme.kt`: high-contrast dark palette, typography, shapes, and status colors.

## Demo clock and offline scope

- State is held in memory in the ViewModel. It resets when the app process ends; there is no disk database or preferences persistence.
- The default `ShiftClock` anchors the synthetic shift at 14:15 UTC on Tuesday, 16 June 2026 and advances with real elapsed time. SLA badges and new audit notes therefore stay in the Tuesday scenario whenever the prototype is opened. All displayed times are UTC.
- Sample data starts mid-morning with a mix of states. `WO-2604` is on a missing-part hold because `TXV-410-3T` starts missing. `WO-2601` is held by the NFPA 70E second-person item, and `WO-2603` is held by both its EPA 608 Type III and NFPA 70E items. `WO-2605` starts accepted with its gate clear, so `Start Job` can be tried immediately.
- There is no internet permission, HTTP client, backend API, cloud sync, login, push notification, or generative AI feature.

## Build and test

Requirements: JDK 17, Android SDK Platform 35, Build-Tools, and network access on the first Gradle run for dependencies.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

If the executable bit is not set on your checkout, run `bash ./gradlew ...`.

Toolchain used for verification:

- Gradle 8.9 (wrapper), Android Gradle Plugin 8.7.3, Kotlin 2.0.21
- Jetpack Compose BOM 2024.12.01, Material 3, compileSdk and targetSdk 35, minSdk 26
- JDK 17

Verification result: `./gradlew testDebugUnitTest assembleDebug` passes all 10 unit tests and builds `app/build/outputs/apk/debug/app-debug.apk`. The UI was compiled and packaged, but it was not run on a physical device or emulator in this environment.

## Notes

All customers, addresses, timestamps, work orders, and stock levels are synthetic and intended for a hackathon prototype. This app is a workflow demonstration, not a certified EPA 608 or NFPA 70E compliance system.
