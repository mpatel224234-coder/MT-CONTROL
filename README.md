# MT CONTROL

MT CONTROL is an Android personal voice assistant project focused on Hindi and English voice interaction and user-authorized phone control.

## Implemented in the current source

- Assistant name can be selected and changed; saved locally.
- Male/female voice preference can be selected. Actual voice availability depends on installed Android TTS voices.
- Offline Vosk speech recognition for Hindi and Indian English. The selected language model is downloaded once after user confirmation and then runs locally.
- Optional background assistant-name detection through an Android microphone foreground service. It keeps a persistent notification, listens with the selected offline model, and posts a notification when the chosen assistant name is heard; the user taps that notification to open the app and continue.
- Android system Text-to-Speech replies.
- Optional Groq-hosted AI chat using the OpenAI-compatible `openai/gpt-oss-20b` endpoint. A user-supplied Groq API key and internet connection are required for free-form AI chat; free-tier limits apply. The key is encrypted at rest with an AES-GCM key held by Android Keystore; older plaintext app settings are migrated on first read. No shared API key is embedded in the app.
- Basic local commands for media volume, opening apps, YouTube/Google search, Back, Home and scrolling.
- Accessibility features for reading visible screen text, swiping, typing into an already-focused non-password field, and tapping visible non-sensitive text.
- Accessibility tap actions are blocked on Android permission-controller/package-installer screens and for common sensitive-action labels. This is a safety guard, not a guarantee that every app's UI can be classified correctly.

## Not yet complete

- A fully offline conversational LLM is not bundled.
- The background listener is not a low-power dedicated wake-word engine: it continuously runs offline speech recognition while enabled, may use noticeable battery/RAM, and only opens a notification when the assistant name is detected. It does not autonomously complete commands while the app is closed.
- The AI planner supports a limited list of app/navigation actions. It stops the remaining plan when a step reports failure, but it does not yet independently verify every resulting screen or reliably execute arbitrary workflows.
- Screen understanding is limited to text exposed by Android Accessibility; canvas/video/game content and inaccessible controls cannot be understood.
- Automated messaging, calls, payments, purchases, account/security changes and deletion are not implemented.
- The app has not yet been runtime-tested on the target phone. CI build success alone does not prove device compatibility.

## Offline speech models

The first use of each speech language requires a one-time download:
- Hindi small Vosk model: approximately 42 MB.
- Indian English small Vosk model: approximately 36 MB.

After download, speech recognition for that selected model works without internet. Model files are stored in the app's private files directory. Vosk small models can use several hundred MB of RAM while running, so performance depends on the phone.

## Permissions and privacy

- Microphone permission is requested by Android and must be granted by the user.
- Accessibility access must be enabled manually in Android Settings.
- AI chat sends the text prompt and limited recent conversation context to Groq when the user has configured a key.
- Screen reading and local commands are processed on-device. Do not enter passwords or sensitive personal data into the assistant.
- Sensitive actions must remain user-confirmed and must not be executed silently.

## Build

Use JDK 17 and Android SDK 35, then run:

```bash
gradle --no-daemon assembleDebug
```

Or use the **MT CONTROL Android Build** GitHub Actions workflow.
