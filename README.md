# BoardTrace

An offline-first starter Android app for laptop motherboard repair workflows.

## Build an APK
Upload the extracted contents of this project to the `main` branch of your GitHub repository. GitHub Actions will start a build after the upload. You can also run it manually from the Actions tab using **Build BoardTrace APK**.

When the run completes, download the **BoardTrace-debug-apk** artifact.

## Included in this starter
- Repair dashboard and safety reminders
- Guided symptom checklist
- Bench notes
- Common power-rail reference guide

## Limitations and safety
This app is a diagnostic aid, not an automatic motherboard tester. It cannot measure voltages or identify faults by itself. Confirm rail values and procedures against the exact motherboard schematic/boardview and use proper bench instruments. Never inject voltage without verifying the rail and safe current limit.
