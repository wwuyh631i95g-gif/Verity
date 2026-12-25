# SBA Mod Base 1.0.0

A lightweight Android 3D playground and modding base built in Java + WebView + Three.js.

## Included in the first version
- Third-person bear movement, camera orbit, jump, simple walk/idle animation.
- Static-location mode rather than the earlier infinite-world or VR projects.
- ZIP import for the user-provided GLB pack; the ZIP is stored in app-private storage after selection.
- Location selector for the hub, level 1, snow valley, mole mines, desert, hive, arcade, giant house, backrooms, climb challenge and unknown world.
- GLB player import, scene animation playback when a file contains animation clips, named coin detection, portal detection and fallback portal markers.
- Basic spatial collision boxes, ground probing, collectible coins and portal travel.
- A mod mode for iterative testing and code changes.

## First launch
1. Press **ИМПОРТ ZIP / GLB**.
2. Select the supplied super_bear_adventure_12.x.x_model_by_chebureksba.zip.
3. Wait for the player and the first map to load. The archive is saved inside the app, so the import is reused after restarting.
4. Use the left joystick to move, drag on the right half to rotate the camera, and press **ПРЫЖОК** or **ПОРТАЛ**.

The original archive is not copied into this public repository or bundled into the APK. The application reads the archive that the user selects on the device. This keeps the APK small and avoids redistributing the supplied model files.

## Build
The GitHub Actions workflow downloads pinned Three.js and JSZip packages, builds the Android APK, and performs an Android 14 launch smoke test.
