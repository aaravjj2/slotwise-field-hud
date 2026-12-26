# PICO Spatial SDK integration record

This project is a PICO Spatial SDK app (Track A · Android / Kotlin), not a plain Android app.

## Verified SDK wiring

- Scaffolded with PICO CLI 1.0.0:

  ```bash
  pico-cli project create --dir <tmp_dir> --sdk-type spatial --name SlotwiseFieldHUD --package com.slotwise.fieldhud --template planar
  ```

- Template SDK: PICO Spatial SDK 6.3.4.
- Maven repository: `https://artifact.bytedance.com/repository/Volcengine`.
- Dependencies in `app/build.gradle.kts`:
  - `platform("com.pico.spatial:bom:6.3.4")`
  - `com.pico.spatial.core:core`
  - `com.pico.spatial.ui:platform`
  - `com.pico.spatial.ui:foundation`
  - `com.pico.spatial.ui:design`
- The standard `androidx.compose.ui:ui`, `ui-graphics`, `ui-text`, and `androidx.compose.foundation:foundation` modules are excluded, as in the official template, because PICO's Spatial UI artifacts supply the modified Compose UI/foundation modules.
- Spatial entry point: `SpatialApplication` calls `launch(::mainApp)`. `mainApp` in `Main.kt` declares `DefaultWindowContainer` and hosts the HUD inside `PicoTheme`.
- Planar window manifest keys in `AndroidManifest.xml`: `pico.spatial.windowcontainer.id=SlotwiseFieldHud`, `style=1`, `defaultsize=1280x720`, `resizetype=2`, `materialbackground=1`.
- Floating panel: `Subwindow(placement = SubwindowPlacement.Right)` in `Main.kt`, rendering `SlaStatusPanel` from the shared `FieldHudViewModel`. The focus card shows the selected job's gate state, the next open gate action, the `WORK COMPLETE` state, and both SLA countdowns (frozen at the completion time for completed jobs and labeled `STOPPED` in a neutral color).

## Verification record (18 December 2026; tests re-run 26 December 2026)

- `./gradlew testDebugUnitTest assembleDebug`: BUILD SUCCESSFUL (re-run 26 December 2026).
- 32 unit tests, 0 failures, 0 errors (13 tests on 18 December 2026; 7 Spatial SLA panel tests added 21 December 2026; 5 completion-workflow tests added 22 December 2026; 1 stopped-clock display test added 23 December 2026; 5 next-action cue tests added 24 December 2026; 1 due-soon SLA text-label test added 25 December 2026).
- 26 December 2026: added `docs/DEMO_WALKTHROUGH.md`, a five-minute judge walkthrough for the six sample jobs. No code or test changes; the 32 unit tests were re-run.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (rebuilt 26 December 2026).
- `pico-cli project detect`: platform `spatial`, SDK `6.3.4`, `DefaultWindowContainer` id `SlotwiseFieldHud`.
- Not verified: install and launch on a PICO headset or the PICO Emulator, and the `docs/DEMO_WALKTHROUGH.md` tap route on a device. The PICO Emulator reports `"platform": "unsupported"` in this Linux VM, and no headset is connected.

## References

- PICO CLI spatial quickstart: https://developer.picoxr.com/document/pico-cli/quickstart-spatial/
- PICO Spatial UI sample: https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialUI
- PICO Spatial API 6.3.4: https://developer.picoxr.com/spatial-api/6.3.4/
