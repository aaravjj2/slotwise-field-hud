# Slotwise Field HUD

An offline-first spatial field HUD for commercial HVAC technicians, built in Kotlin with Jetpack Compose and the PICO Spatial SDK 6.3.4 for the PICO Space Program hackathon (Track A · Android / Kotlin).

The Slotwise Field HUD Compose interface runs inside a PICO Spatial SDK planar `WindowContainer`, with a compact SLA status panel in a `Subwindow` beside the main window. All data is synthetic and processed on-device. There is no backend, no network permission, no cloud sync, no account, and no LLM integration.

## PICO Spatial SDK integration

The PICO parts of this project were scaffolded with PICO CLI 1.0.0 using the official `planar` Spatial SDK template (`SlotwiseFieldHUD`, package `com.slotwise.fieldhud`):

```bash
pico-cli project create --dir <tmp_dir> --sdk-type spatial --name SlotwiseFieldHUD --package com.slotwise.fieldhud --template planar
```

The template was created with PICO Spatial SDK 6.3.4. Its Gradle configuration, dependencies, manifest declarations, theme, spatial entry point, and 3D/SDF icon metadata were merged into this project. The template's launcher and 3D/SDF icon art was replaced with app-specific vector drawables in the HUD palette. See [docs/PICO_INTEGRATION.md](docs/PICO_INTEGRATION.md) for the exact SDK wiring and verification record:

- **PICO Spatial SDK 6.3.4**: `com.pico.spatial:bom:6.3.4` from the official PICO Maven repository (`https://artifact.bytedance.com/repository/Volcengine`). The app uses `com.pico.spatial.core:core`, `com.pico.spatial.ui:platform`, `com.pico.spatial.ui:foundation`, and `com.pico.spatial.ui:design`. As in the official template, the standard `androidx.compose.ui:ui`, `ui-graphics`, `ui-text`, and `androidx.compose.foundation:foundation` modules are excluded because PICO's Spatial UI artifacts provide the modified Compose UI/foundation modules (`com.pico.spatial.ui:ui-android:2.2.3`, `com.pico.spatial.ui.foundation:foundation-android:2.2.3`). `androidx.compose.material3:material3:1.4.0` is still used for the existing HUD UI.
- **Toolchain**: Android Gradle Plugin 8.13.2, Kotlin 2.1.20, Gradle 8.13 distribution via the wrapper, compileSdk/targetSdk 35, minSdk 35 (PICO OS 6), JVM target 11, `arm64-v8a` ABI filter.
- **Spatial entry point**:
  - `platform/SpatialApplication.kt` extends `Application` and calls `launch(::mainApp)` in `onCreate()`.
  - `Main.kt` declares `mainApp(scope: SpatialAppScope)` with `DefaultWindowContainer { PicoTheme { SlotwiseTheme { ... } } }`. The HUD content is constrained with `Modifier.windowConstraints(minWidth = 960.dp, minHeight = 600.dp)`.
  - `platform/LaunchActivity.kt` extends `SpatialLaunchActivity` and is the launcher activity.
- **Planar window manifest declarations** on `.platform.LaunchActivity`:
  - `pico.spatial.windowcontainer.id` = `SlotwiseFieldHud`
  - `pico.spatial.windowcontainer.style` = `1` (Planar)
  - `pico.spatial.windowcontainer.defaultsize` = `1280x720`, unit `dp`
  - `pico.spatial.windowcontainer.resizetype` = `2` (ContentSize, bounded by the Compose window constraints)
  - `pico.spatial.windowcontainer.resizerestriction` = `0` (freely resizable)
  - `pico.spatial.windowcontainer.worldscaletype` = `1` (Dynamic)
  - `pico.spatial.windowcontainer.captionbar` = `0` (always visible)
  - `pico.spatial.windowcontainer.materialbackground` = `1` (enabled)
- **Floating compact SLA panel**: `ui/SlaStatusPanel.kt` is hosted in `Subwindow(placement = SubwindowPlacement.Right)` inside the planar window's Compose content. The subwindow and the main HUD share one `FieldHudViewModel`, so the panel updates live. It shows the UTC shift clock, active P1 / safety hold / van ready counts, the next active SLA deadline, the selected job's gate state with its next open gate action (or `WORK COMPLETE`), the top four active urgency-ordered on-deck jobs, and missing van stock.
- **Spatial app resources**: adaptive launcher icon `mipmap-anydpi-v26/ic_spatial_launcher.xml` with vector foreground and monochrome layers, vector `icon_3d_layer_*` / `icon_3d_sdf_*` drawables registered through `values/drawables_3d.xml` and the `icon.3d.list` / `icon.sdf.list` manifest metadata, `values/themes.xml` and `values-night/themes.xml` using the template's translucent fullscreen theme (`Theme.SlotwiseFieldHUDTheme`), and `proguard-rules.pro`.
- **Removed**: the previous `MainActivity.kt` (a standard Android `ComponentActivity`) is replaced by `SpatialApplication` + `LaunchActivity`. All model, data, ViewModel, HUD screen, job detail sheet, theme, formatter, and test code is preserved.

## What is built

- **Assigned job queue** sorted by SLA urgency (P1 Emergency, then P2 Urgent, then PM Routine; inside a tier, earliest response deadline first), with All / P1 / Safety Hold filters. Completed jobs move to the bottom of the queue.
- **SLA text states**: every SLA badge and clock shows `LEFT`, `DUE SOON` (30 minutes or less remaining), `DUE NOW`, `OVERDUE`, or `STOPPED` next to the countdown. The due-soon warning uses the same threshold as the yellow warning color, so it carries a text label and does not rely on color alone.
- **Synthetic Tuesday data**: six jobs for Tuesday, 16 June 2026, each with a 2-hour response and 4-hour restore SLA clock, an EPA Section 608 tier (Type II, Type III, or Universal), an optional June 2026 NFPA 70E two-person energized-panel flag, and required truck-stock SKUs.
- **Van stock**: six synthetic SKUs with live IN VAN / MISSING state, including Carrier 2-pole 30A contactor `P282-0321` and Trane liquid-line filter drier `DHY01470`.
- **Job detail**: a compact `NEXT ACTION` cue, dual SLA countdown badges, quick actions, pre-start compliance checklist, required truck-stock rows with per-SKU stock actions, and a dispatch notes log. The cue names the next step for the selected job (for example `Accept Job`, `Start Job`, `Complete Job`, or `Mark TXV-410-3T in van`) and says why the other workflow actions stay locked. It sits above Quick Actions in job detail and above the queue on compact screens.
- **One-tap actions**:
  - `Accept Job`: Dispatched → Accepted. Logs a timestamped status note.
  - `Log +30m Overrun`: extends both SLA deadlines by 30 minutes and appends an audit note. Status does not change.
  - `Flag Missing Part`: flags the next in-van required SKU (or a specific SKU from its stock row) as missing. Moves the job to the Missing part hold, updates missing-part timestamps, clears required-part verification, updates live van stock, and logs the change for every affected job.
  - `Start Job`: Accepted → In progress, but only when the pre-start gate is clear. The checklist locks once work starts.
  - `Complete Job`: In progress → Complete. Stops both SLA clocks at the completion time, logs a timestamped status note, and locks out further job actions. Completed jobs move to the bottom of the queue and leave active P1 counts, the next SLA deadline, and the panel's on-deck list. Their SLA badges, detail clocks, and focus-card clocks show `STOPPED` in a neutral color, with the value the clock held at completion.
- **Safety gate**: `Start Job` is disabled and rejected by the ViewModel until the job is accepted, every required checklist item is checked, and all required SKUs are in the van. The checklist covers EPA 608 tier verified, NFPA 70E second person confirmed (only when the job carries the two-person flag), lock-out/tag-out, and required parts verified on van. Parts verification cannot be checked while a required SKU is missing. `Complete Job` is enabled and accepted only while the job is in progress.
- **Missing-part recovery**: marking a missing SKU back in van releases a job from the Missing part hold only when all of its required SKUs are present. It returns to Dispatched, Accepted, or In progress based on its timestamps; pre-start jobs must re-verify parts before starting. Later stock changes on active jobs do not change completed jobs.
- **Local audit log**: dispatch notes are stored on the WorkOrder in StateFlow state. Every status transition is recorded with its old and new status on this device (flagging an extra SKU while already on hold notes that status remains Missing part). Checklist, inventory, and overrun events are also recorded. Notes display newest first with UTC timestamps.
- **Spatial layout**: the existing adaptive Compose HUD (two-pane queue + docked job detail at 920dp and wider, queue + modal bottom sheet below that) is hosted in the PICO planar window, and the live SLA status panel is attached in a Spatial UI `Subwindow` on the right.

## Safety Hold filter

`Safety Hold` shows jobs with at least one open safety checklist item: EPA 608 tier not verified, NFPA 70E second person not confirmed on a flagged job, or lock-out/tag-out not applied. A missing-part hold is shown separately as `PART MISSING`; it also blocks `Start Job` but is not counted as a safety hold.

## Project layout

```
app/src/main/java/com/slotwise/fieldhud/
  Main.kt                      # PICO Spatial SDK entry point (DefaultWindowContainer + Subwindow)
  platform/LaunchActivity.kt   # SpatialLaunchActivity (launcher activity)
  platform/SpatialApplication.kt
  model/WorkOrderModels.kt
  data/SampleData.kt
  ui/Theme.kt
  ui/FieldHudViewModel.kt
  ui/FieldHudScreen.kt
  ui/JobDetailSheet.kt
  ui/SlaStatusPanel.kt         # Compact Spatial UI Subwindow panel
  ui/HudFormatters.kt
  ui/NextActionCue.kt          # Next-action cue for the selected job
app/src/test/java/com/slotwise/fieldhud/ui/FieldHudViewModelTest.kt
app/src/test/java/com/slotwise/fieldhud/ui/HudFormattersTest.kt
app/src/test/java/com/slotwise/fieldhud/ui/NextActionCueTest.kt
app/src/test/java/com/slotwise/fieldhud/ui/SlaStatusPanelTest.kt
app/src/test/java/com/slotwise/fieldhud/model/WorkOrderModelsTest.kt
app/src/main/AndroidManifest.xml   # Planar WindowContainer metadata
gradle/libs.versions.toml          # PICO Spatial SDK 6.3.4 version catalog
docs/PICO_INTEGRATION.md           # PICO Spatial SDK wiring and verification record
docs/DEMO_WALKTHROUGH.md           # Five-minute judge walkthrough for the six sample jobs
```

- `WorkOrderModels.kt`: immutable enums and data classes, urgency comparator, safety-hold and start-gate rules.
- `SampleData.kt`: synthetic Tuesday work orders, van stock, and seed audit notes.
- `FieldHudViewModel.kt`: single immutable `FieldHudUiState` exposed as `StateFlow`, with accept, start, overrun, missing-part, restock, checklist, selection, and filter actions.
- `FieldHudScreen.kt` / `JobDetailSheet.kt`: the existing Material 3 Compose HUD.
- `NextActionCue.kt`: pure `nextActionCue` helper (tested) and the compact HUD-palette `NEXT ACTION` card used by job detail and the compact queue.
- `SlaStatusPanel.kt`: compact SLA panel for the PICO Spatial UI `Subwindow`, including `nextSlaDeadline` selection among active response/restore deadlines, `onDeckJobs` selection of the top four active jobs, and `focusGateStatus` gate guidance (singular/plural count, the next open gate action, and the `WORK COMPLETE` state).
- `Theme.kt`: high-contrast dark palette, typography, shapes, and status colors.

## Demo clock and offline scope

- State is held in memory in the ViewModel. It resets when the app process ends; there is no disk database or preferences persistence.
- The default `ShiftClock` anchors the synthetic shift at 14:15 UTC on Tuesday, 16 June 2026 and advances with real elapsed time. SLA badges and new audit notes therefore stay in the Tuesday scenario whenever the prototype is opened. All displayed times are UTC.
- Sample data starts mid-morning with a mix of states. `WO-2604` is on a missing-part hold because `TXV-410-3T` starts missing. `WO-2601` is held by the NFPA 70E second-person item, and `WO-2603` is held by both its EPA 608 Type III and NFPA 70E items. `WO-2605` starts accepted with its gate clear, so `Start Job` can be tried immediately.
- There is no internet permission, HTTP client, backend API, cloud sync, login, push notification, or generative AI feature.

## Build and run

Requirements:

- JDK 17 or later
- Android SDK Platform 35 and Build-Tools 35.0.0
- Network access on the first Gradle run (Gradle 8.13 wrapper and PICO/Android dependencies)
- For install and launch: PICO CLI (install with `npm install -g @picoxr/pico-cli`, Node.js 20 or later) plus either a PICO OS 6 headset with USB debugging enabled or the PICO Emulator.

Build the debug APK:

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

Install the APK on the connected PICO device or running PICO Emulator:

```bash
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
```

Launch the app:

```bash
pico-cli app launch com.slotwise.fieldhud
```

For a five-minute judge walkthrough that maps all six sample jobs to their gate state and the taps that clear each one, see [docs/DEMO_WALKTHROUGH.md](docs/DEMO_WALKTHROUGH.md).

Prepare a target first if needed:

```bash
pico-cli device list                       # check a headset is connected
pico-cli emulator install                  # first time only: download the PICO Emulator bundle
pico-cli emulator create                   # first time only: create an AVD
pico-cli emulator start                    # start the PICO Emulator
pico-cli device connect <ip>:5555          # connect a headset over Wi-Fi
```

If the executable bit is not set on your checkout, run `bash ./gradlew ...`.

## Verification status

Verified in this environment (Linux cloud VM, 18 December 2026; tests and debug build re-run 26 December 2026):

- `pico-cli project create --sdk-type spatial --name SlotwiseFieldHUD --package com.slotwise.fieldhud --template planar` succeeded with PICO CLI 1.0.0 and created a template pinned to Spatial SDK 6.3.4.
- `./gradlew testDebugUnitTest assembleDebug`: **BUILD SUCCESSFUL**; all **32 unit tests pass** (0 failures, 0 errors) and `app/build/outputs/apk/debug/app-debug.apk` (about 36 MB) is built. Dependency resolution uses PICO Spatial SDK `6.3.4` with PICO's modified Compose UI/foundation `2.2.3`, Compose runtime `1.10.4`, and Material 3 `1.4.0`.
- The merged manifest and built APK contain the `.platform.SpatialApplication` application class, the `.platform.LaunchActivity` launcher, all `pico.spatial.windowcontainer.*` planar window entries (`SlotwiseFieldHud`, `1280x720`, style `1`, resize type `2`), and the `icon.3d.list` / `icon.sdf.list` spatial icon metadata.
- `pico-cli project detect` recognizes the project as platform `spatial`, SDK `6.3.4`, with a `DefaultWindowContainer` with id `SlotwiseFieldHud` sourced from `Main.kt` and `AndroidManifest.xml`.

Not verified in this environment:

- **Install and launch on a PICO headset or PICO Emulator.** No headset is connected, and the PICO Emulator is not supported in this Linux cloud VM (`pico-cli emulator doctor` reports `"platform": "unsupported"`). `pico-cli app install` and `pico-cli app launch com.slotwise.fieldhud` were therefore not run.
- **On-device spatial behavior and visuals**: the planar window rendering, the right-side SLA `Subwindow`, the material background, PICO's modified Compose rendering of the Material 3 HUD, headset input, and window resizing still need emulator or device verification.
- **Screen-reader and on-device accessibility behavior**: not tested with TalkBack or on a headset or emulator. The accessibility audit was a code review of status text labels, 48dp touch targets, and the close-button content description; the `DUE SOON` SLA label is covered by a unit test.
- **Judge walkthrough on a device or emulator**: the tap sequence and expected results in [docs/DEMO_WALKTHROUGH.md](docs/DEMO_WALKTHROUGH.md) were traced from the Compose UI, ViewModel rules, and unit tests; the route was not executed on a headset or emulator in this environment.
- **Release build and signing** (only the debug APK was built).

## Notes

All customers, addresses, timestamps, work orders, and stock levels are synthetic and intended for a hackathon prototype. This app is a workflow demonstration, not a certified EPA 608 or NFPA 70E compliance system.

## License

MIT. See [LICENSE](LICENSE).
