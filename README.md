# BoardTrace 1.1 — Professional Offline Motherboard Bench Assistant

BoardTrace is a free, offline-first Android application for structured laptop motherboard troubleshooting. It is a rule-based decision-support tool, not a cloud AI model and not a substitute for board-specific service documentation.

## Features

- Symptom-led diagnostic paths for no-power, short-to-ground, no-display, charging, always-on rails, BIOS/SPI/EC, overheating, USB-C/PD, liquid damage, fan control and USB port faults.
- Voltage, resistance-to-ground and diode-mode interpretation prompts.
- Power-sequence checkpoints and component-level reference notes for input MOSFETs, regulators, current-sense paths, EC/KBC, SPI flash, USB-C/PD, memory and display circuits.
- Local bench notebook for board identity, fault, rail, measurement, operating state and repair observations. Entries are stored on the device in app WebView storage.
- No account, subscription, network connection or API key required for the included functions.

## Build a test APK for free

1. Install Android Studio on a Windows, macOS or Linux computer: https://developer.android.com/studio
2. Open this `BoardTrace` project folder.
3. Install Android SDK Platform 35 and Android Build Tools when prompted.
4. Allow Gradle sync to complete (internet may be needed the first time to download Android Gradle Plugin dependencies).
5. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Android Studio writes the debug APK to `app/build/outputs/apk/debug/app-debug.apk`.

Application ID: `com.boardtrace.diagnostics` · Minimum Android: 6.0 (API 23) · Target SDK: 35 · Version: 1.1.

A debug APK is suitable for local testing/sideloading. A signed release build is required for distribution through an app store.

## Diagnostic discipline and safety

- Treat every diagnosis as a hypothesis until confirmed by measurements and board documentation.
- Disconnect all power sources before resistance, continuity or diode-mode measurements.
- Never inject voltage into an unidentified net, signal line, CPU/GPU core rail or a rail still connected to a battery. Confirm rail identity, nominal voltage, connected loads and manufacturer limits first.
- Use a current-limited bench supply only with a justified, documented test plan; start conservatively and monitor current and temperature. This app intentionally does not prescribe universal injection voltages or current limits.
- Use the exact component datasheet and board schematic for pin functions. Similar package appearance does not imply identical pinout.
- Preserve verified original firmware reads and board identity data before programming.
- Stop if a battery is swollen, hot, damaged or emitting gas. Use ESD controls and insulated probes.

## Known limitations

The assistant uses offline keyword/rule matching. It does not automatically identify components from photographs, parse schematic/boardview files, communicate with test instruments, or infer a board-specific power sequence. Local case notes remain on the device and may be lost if app data is cleared or the app is uninstalled.
