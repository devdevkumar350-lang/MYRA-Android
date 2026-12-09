# MYRA Version 2.0 — Additional modules

## Added to source
- Picovoice Porcupine Android dependency (4.0.2) and a user-started foreground wake-word service.
- Custom wake phrase model hook: `app/src/main/assets/hey_myra.ppn`.
- Picovoice AccessKey field in setup.
- Optional notification read-aloud switch (off by default).
- Battery-low notification receiver foundation.
- Existing Gemini chat and ElevenLabs speech APIs remain in the project.
- Notification access continues to require the user to enable it in Android Settings.

## Required external setup
1. Create a Picovoice account and obtain an AccessKey.
2. In Picovoice Console, create a custom Porcupine model for `Hey Myra`, download the Android `.ppn` model, and place it at `app/src/main/assets/hey_myra.ppn`.
3. Enter the Picovoice AccessKey in MYRA setup.
4. Grant microphone permission, then tap **Start Hey Myra**. The persistent notification indicates the microphone service is active. Tap **Stop listening** to stop it.

Picovoice's Android SDK requires an AccessKey and a custom `.ppn` model for a custom phrase. Its official Android quick start documents the manager API and custom keyword path:
https://picovoice.ai/quick-start/wake-word-android/

## Not yet implemented / not claimed
- Actual notification quick-reply sending. Android exposes `RemoteInput` for notification reply actions, but each messaging app chooses whether and how to expose a compatible action. Sending must be presented for user review/confirmation.
- Gmail OAuth and sending/reading.
- CameraX in-app front/back live preview and image understanding.
- Android BiometricPrompt owner verification (do not use face recognition to identify people from camera images).
- Reliable scheduled battery monitoring across all OEM battery-management settings.
- Full volume control UI, contact lookup and reminder database.
- Wake-word background behavior must be tested on the user's specific Android version and phone; Android may restrict microphone foreground services and background starts.
- No hidden camera/microphone recording. Microphone use is visible and user-controlled; camera is user-started.
- API keys are encrypted locally, but production release should proxy provider calls through a secured backend to avoid exposing provider credentials in a distributed APK.
