# GameBridge 1.0 — Verity

GameBridge is a first Android-side prototype for analyzing game files and planning ports to Android.

## Included in 1.0
- Import a local file using Android's Storage Access Framework.
- Inspect Android APK metadata: package, version, minSdk, targetSdk and native ABI folders.
- Scan ZIP/JAR/IPA archives for common fingerprints: HTML5, Android source, iOS payloads, Unity, Godot and Windows binaries.
- Preview zipped HTML5 projects containing `index.html` inside an offline WebView with virtual arrow / A / B keys.
- Optional AI diagnostics through an OpenAI-compatible HTTPS Chat Completions endpoint. The entered key is not stored by the app.
- A target-device selector using the current Android build and common Android/ABI targets.

## Important limits
This is an honest first prototype, not a universal binary converter. Renaming files or changing Android SDK numbers does not translate machine code or supply missing APIs. An iOS IPA, Windows executable, console image, Java ME archive and Android APK each need a suitable runtime, source port, build chain or emulator core. GameBridge 1.0 detects these classes and reports likely routes; it does not bypass DRM or licenses.

HTML5 ZIP preview is a player inside GameBridge, not a separately installable APK export yet. Android source projects are detected but not compiled inside the app in this release. Later platform adapters can add lawful export pipelines one engine/runtime at a time.

## Build
GitHub Actions workflow: `.github/workflows/build-gamebridge.yml`

- Package: `com.verity.gamebridge.debug`
- Minimum Android: 8.0 (API 26)
- Compile / target SDK: 35
- Language: Java 17
