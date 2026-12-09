# MYRA Android App — Source Project 1.0.0

This is a substantial Android source-code starter, not a verified release APK. It includes:
- Jetpack Compose setup/dashboard
- EncryptedSharedPreferences storage for Gemini and ElevenLabs credentials
- Gemini text chat REST integration
- ElevenLabs multilingual speech generation using a supplied Voice ID
- Android speech input launched by an explicit microphone tap
- Android NotificationListenerService foundation and recent notification display
- User-triggered camera app launch
- Torch, alarm intent and manual battery check
- Permission and notification-access entry points

## Not included / not claimed
- No always-on "Hey Myra" wake-word engine. Android speech recognition is started by a user tap. Always-on wake-word needs a dedicated SDK such as Picovoice Porcupine, its AccessKey, foreground-service design, battery testing and device-specific validation.
- Notification content is only available after the user enables Android Notification Access. This app does not send WhatsApp/Instagram replies yet. Notification reply actions vary by app and Android version; sending requires a deliberate user confirmation.
- Camera opens the Android camera app only after the user taps. No hidden or continuous camera monitoring, no face recognition or biometric identity database.
- Battery warning currently appears when the user manually checks; an OS-scheduled monitor needs to be added and tested.
- No Gmail OAuth integration, calendar sync, contact lookup or arbitrary control of third-party apps.
- Gemini endpoint/model availability can change; update the model name if Google retires the configured model.
- ElevenLabs usage is metered and may incur charges.

## Build APK on Windows
1. Install Android Studio (current stable) and JDK 17.
2. Open this folder in Android Studio.
3. Install Android SDK Platform 35 when prompted.
4. Allow Gradle sync to finish.
5. Build > Build Bundle(s) / APK(s) > Build APK(s).
6. Debug APK path: `app/build/outputs/apk/debug/app-debug.apk`.

If you prefer terminal, after Android Studio creates the Gradle wrapper:
```powershell
.\gradlew.bat assembleDebug
```

## First run
1. Enter your display name and preferred form of address.
2. Add a Google Gemini API key, ElevenLabs API key and ElevenLabs Voice ID.
3. Save setup.
4. Use Ask MYRA for a text response.
5. Use the speaker icon to generate speech with ElevenLabs.
6. Grant permissions only when you use the related feature.
7. Enable Notification Access in Android settings if you want notifications displayed inside MYRA.

## API credentials
- Gemini API key: Google AI Studio / Gemini API key page.
- ElevenLabs API key: ElevenLabs account developer/API settings.
- ElevenLabs Voice ID: select a voice in ElevenLabs and copy its Voice ID.
Never paste API keys into public chats or share screenshots that reveal them.

## Testing checklist before personal use
- Test Gemini with a low-cost request and review provider usage.
- Test ElevenLabs voice ID and billing/character quota.
- Test notification access with non-sensitive test messages.
- Test torch on/off and alarm on your exact phone.
- Test Android 13+ notification permission.
- Review Android battery optimization and background restrictions.
