# TinyCraft 3D — minimum Android build

A tiny Java-only voxel sandbox. It has no third-party libraries, no textures, no audio files and no downloaded assets. Cubes are projected from 3D coordinates with a small perspective renderer written directly against Android Canvas.

## Controls
- Drag the right/upper area to look around.
- Hold the left virtual stick to walk.
- Tap **ЛОМАТЬ** to remove the block under the crosshair.
- Tap **СТАВИТЬ** to place a grass block against the targeted block.

## Build
GitHub Actions builds signed, minified debug and release APKs. The app uses Android's built-in APIs only (Java Activity + Canvas), with R8 shrinking enabled.

The project intentionally contains only one Java source file and no binary assets. The final APK size is measured by the workflow; the Android package/signature overhead means the 27 KB contest target cannot be promised before the actual output is measured.
