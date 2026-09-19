# Prahari / Nova

Personal Android assistant with local memory search, notification privacy,
trusted-contact responses, device commands and a floating companion.

## Face verification removal

The app opens directly on the dashboard. Face enrollment, simulated face
matching, biometric authentication logs and the associated voice-passphrase
step have been removed. Device access uses the phone's normal Android lock.
Private notification contents remain hidden on the lock-screen overlay;
they can be read in the app after unlocking the phone.

Database version 13 removes the old face-template and authentication-log
tables and their settings. The 12-to-13 migration preserves notifications,
trusted contacts, security events and Nova memories. Camera permissions and
CameraX remain for the separate camera features.

## Build and test

Use JDK 21 and Android SDK Platform 36. Set `JAVA_HOME` and `ANDROID_HOME`,
or configure the SDK location in Android Studio.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is produced under `app/build/outputs/apk/debug/`. Debug builds
use Android's default local debug key. Updating an already installed app
requires the same signing key as the installed version; keep that key when
building an update to preserve the existing installation and its data.

API keys are not included. The existing `.env.example` documents build-time
configuration; the app also has provider-key settings. Release signing still
uses the existing keystore environment variables.

Regression tests cover the 12-to-13 database migration and notification
privacy without face verification.
