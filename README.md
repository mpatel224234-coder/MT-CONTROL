# MT CONTROL

**MT CONTROL** is a planned Android personal AI voice agent for Hindi and English.

## Product direction
- User-defined assistant name and voice.
- Hindi, English and Hinglish speech interaction.
- Natural-language intent detection, context and multi-step task planning.
- User-authorized Android Accessibility integration for screen navigation.
- Voice responses and task-result verification.
- Background operation using Android-compliant foreground services where permitted.

## Current milestone: 0.1.0 foundation
This commit establishes the Android project, a first dashboard, the Accessibility service entry point, permission declarations and a GitHub Actions debug-APK workflow.

The NLP engine, speech pipeline, wake-word detection, task planner and action executor are **not implemented yet**. Background microphone availability is subject to Android version, permissions, battery policy and foreground-service restrictions; uninterrupted always-on listening is not guaranteed.

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK installed, or trigger the **MT CONTROL Android Build** workflow from GitHub Actions.

## Safety and privacy
Screen access and microphone use require explicit user permission. Sensitive actions such as sending messages, placing calls, purchases or deleting data must require confirmation. The app should process only what is necessary for the user's requested task.
