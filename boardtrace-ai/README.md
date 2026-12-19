# BoardTrace AI

An Android motherboard bench workspace with guided case checklists, measurement logs, repair reports and an online AI chat.

## What is included

- Local repair cases, symptom checklists, measurements and user-entered ranges
- Editable board model/ID, board issue, symptoms, user diagnosis and findings
- Local photo/video attachments with previews, playback and optional photo questions for AI
- Free Google repair searches with editable, case-specific search terms
- AI chat with optional web search, linked sources and board-photo questions
- Optional case context attached to a chat
- Editable OpenAI model ID and session-only API key entry
- A separate Android application ID, so the app can coexist with earlier BoardTrace builds

## Build

Use Android Studio with JDK 17, Android SDK 35 and Gradle 8.9. Run `gradle :app:assembleDebug` from this project folder.

### Add to an existing GitHub Codespace

Extract this archive into a folder named `boardtrace-ai` at the repository root. Run `bash boardtrace-ai/add-to-repo.sh` from the repository root. Commit the folder and `.github/workflows/boardtrace-ai.yml`, then push. The workflow produces a `BoardTrace-AI-APK` artifact.

The workflow is also available when this project is placed directly at the root of a new repository.

## Connect AI

Google repair search works without an API key. Open Search or use Find repair guides on Google from a case. Review the query and open Google to view results in your browser. Suggested searches cover common findings, similar repairs, service documentation and component references.

Open Settings in the app and enter an OpenAI API key for your own account. The key stays in memory for the current app session. Set a model available to your account with Responses API, image and web-search support. API usage and web search can incur charges. ChatGPT subscriptions do not include API usage.

Questions, attached case details and selected photos are sent to OpenAI when you press Send. Web search can send search queries to the search service. Avoid including private customer information unless authorized. Chat history is session-only. Cases are stored in the app's local storage.

Photos and videos attached to cases are copied into app storage. Videos can be played locally. Only a photo explicitly selected for an AI question is sent to the API. Existing cases remain readable and can be edited to fill in the new fields.

The app provides reference assistance. It cannot identify every component from a photo or verify board pinouts. It does not parse proprietary boardview or schematic files. Verify AI suggestions against the exact board's documentation. Never rely on AI alone for hazardous electrical work.

## Verification

The project source and workflow are included. A live API call requires your key and billing access. Build and device testing are still required.
