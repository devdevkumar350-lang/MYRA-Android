# MYRA Version 2.1 — Camera, owner verification and battery monitor

## Added
- CameraX live preview screen with front/back switching. It opens only after the user taps Camera and grants CAMERA permission.
- Android BiometricPrompt owner verification using the phone's enrolled biometric or device credential. It does not identify faces from camera footage.
- WorkManager battery monitor scheduled every 15 minutes. Android may defer it due to power management, so the 20% warning is not guaranteed to be instantaneous.
- Porcupine wake-word service integration remains in source and needs the custom model described below.
- Notification read-aloud remains disabled until the user switches it on.

## Still requires user-supplied setup
- `hey_myra.ppn` custom wake word model + Picovoice AccessKey.
- Gemini API key, ElevenLabs API key and Voice ID.
- Gmail OAuth client configuration and consent screen for Gmail features.
- Device testing for camera switching, biometric prompt, notifications, microphone foreground service and battery worker.

## Important boundaries
- No covert recording or camera operation in the background.
- No automatic sending of messages. Replies must be shown to the user and explicitly confirmed.
- Biometric verification uses Android's device authentication UI, not face recognition or face templates.
