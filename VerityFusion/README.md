# Verity Fusion 1.0.0

Verity Fusion is a glass-style Android home launcher for Android 8.0+ (minSdk 26), with a unified visual library for Android apps and a limited bridge to the existing Verity iOS Game Hub.

## Included in the first version

- Android HOME launcher registration. The user can set Verity Fusion as the default Home app in Android settings and switch back later.
- Installed Android launchable apps are enumerated through Android LauncherApps and launched by Android itself.
- Original app icons are used, with frosted translucent icon tiles and a blue/aurora glass theme.
- Home dashboard with clock, battery, quick actions and dock.
- App drawer with text search.
- Long-press app menu: favorites, create a folder, open Android app info, hide from Fusion. Hidden apps remain installed.
- Persistent user-created folders and favorites.
- iOS library for importing and cataloguing IPA document references through Android's file picker.
- IPA hand-off to the existing separate Verity iOS Game Hub package (app.verity.iosgamehub), when installed.
- The simulator includes a local Verity mini-app catalogue. Installing a catalogue item stores it in the simulator library and adds its icon to the virtual iPhone home screen; user-created and imported `.iosapp` mini-app packages work the same way.
- The iOS 18-style virtual phone interface is embedded directly in the Verity Fusion APK. App Store, Safari, Photos, Notes, Maps, Weather, Clock, Settings, Messages, Calendar, Calculator and Game Center icons open the corresponding in-app simulator screens. No second simulator APK is required.
- IPSW file selection and a note of the selected file. IPSW does not boot iOS on Android.
- Control-center-style panel that hands Wi-Fi, Bluetooth, sound, display and notification settings to Android. A media-volume slider changes the media stream volume.
- Verity Assistant with voice-to-text via the installed Android speech-recognition service, local commands and optional OpenRouter chat.
- The OpenRouter key is encrypted with an AES-GCM key held in Android Keystore. The app sends only the prompt and the entered API key to OpenRouter when the user requests an AI answer.
- Theme gradient switch and settings shortcut to Android's default Home-app picker.
- Smooth fade/scale page transitions and translucent card layers.

## iOS compatibility boundary

This project does **not** contain Apple's iOS firmware, a running iOS kernel, Apple's App Store app or the iOS app-signing services. The embedded iOS 18-style environment is a visual/interaction simulator written for Android; it is not a virtual machine running Apple code and does not provide genuine iOS system services. Its App Store is a local Verity catalogue of installable mini-apps and imported `.iosapp` packages, not Apple's production store; the icons open their corresponding simulated app screens. A normal Android launcher cannot install or boot an IPSW image. The separate Verity iOS Game Hub / touchHLE build can run only a subset of early decrypted 32-bit iPhone OS 2.x–4.0.x apps. Modern App Store apps, current iOS games and 64-bit IPA files are not supported. The iOS 18-style interface and its local mini-app catalogue are part of this single Fusion APK.

## Permissions and privacy

- INTERNET: OpenRouter assistant requests and opening web content through Android.
- IPA and IPSW selection uses Android's Storage Access Framework. There is no broad storage permission.
- Voice input is handed to Android's installed speech-recognition app using the system recognizer intent.
- The assistant key is encrypted locally with Android Keystore AES-GCM.
- The launcher does not request Accessibility, contacts, location, SMS, call-log, camera or microphone permissions.

## Build

Open this folder as an Android Gradle project, or run the repository workflow **Build Verity Fusion APK**. It builds a debug APK targeting Android 14 (API 34), minimum Android 8.0 / API 26.

Package: com.verity.fusion
