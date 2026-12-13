# Pixel Bear Flight 1.1 — native renderer

Standalone Android 3D flight room, built with native OpenGL ES 2.0. It does not depend on WebView, browser WebGL, JavaScript downloads or network access.

## Model
The front-view bear is reconstructed as a 24 × 41 grid of square colored voxels sampled from the supplied image. The visible front layout and palette follow the reference; the back face uses teal, and the exposed sides are shaded to give the sprite volume.

## Controls
- Left virtual joystick: move horizontally and forward/back.
- Hold the right ▲ button: fly up.
- Hold the right ▼ button: fly down.
- Drag the open right side of the screen: orbit the camera.
- Pause, resume and restart are included.

## Device
- Android 8.0+ (API 26+)
- OpenGL ES 2.0
- No network, storage or special permissions are requested.
- Build and APK contents are verified with Android SDK 34. Direct execution on a physical Honor X8b cannot be remotely verified from this build environment.

Application ID: com.verity.pixelbearflight.native
Version: 1.1
