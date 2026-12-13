# Pixel Bear Flight 1.1 — native renderer

Standalone Android 3D flight room, built around native OpenGL ES 2.0 instead of WebView/WebGL.
This avoids depending on the device's WebView WebGL implementation.

## Model
The front-view bear is reconstructed as a 24 × 41 grid of square colored voxels sampled from the supplied image. The visible front palette and pixel layout follow the reference; the back face uses a teal color as permitted in the brief. The sides are shaded to give the sprite volume.

## Controls
- Left virtual joystick: move horizontally and forward/back.
- Hold the right ▲ button: fly up.
- Hold the right ▼ button: fly down.
- Drag the open right side of the screen: orbit the camera.
- Pause, resume and restart are included.

## Device
- Android 8.0+ (API 26+)
- OpenGL ES 2.0
- Tested by Android 14 emulator launch smoke test in GitHub Actions.
- No network, storage or special permissions are requested.

Application ID: com.verity.pixelbearflight.native
Version: 1.1
