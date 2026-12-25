# SBA Mod Base 1.1.0

Android third-person 3D modding base for Super Bear Adventure. The app uses a small Java Activity and a local WebView renderer (Three.js/GLTFLoader) to load the original GLB scene data from the supplied model archive.

## Included in the map build

- Original bear player GLB, normalized to approximately 1.55 m.
- The 11 supplied world GLBs: hub, first level, snow valley, mole mines, desert, hive, arcade, giant house, backrooms, climb challenge and unknown world.
- A separate gallery entry for the supplied character-model GLB.
- Original coin groups are detected by their GLB node names and can be collected.
- Original teleporter/exit objects are detected; the nearest portal can switch to a linked or next available location.
- Hub scene animation clips are played when the GLB provides them.
- Third-person camera, on-screen movement joystick, jump, pause and mod controls.
- Spatial collision boxes, ground probing and map-bound checks.

The maps remain at their original GLB world scale. This is important: shrinking a 300–1300 unit map to a tiny 92-unit box makes the bear much too large. The player model is scaled separately to approximately 1.55 m.

## Use the supplied map pack

The APK build with maps has the 34 MB ZIP embedded in its game asset, so the first launch loads the included maps automatically. The 35 MB APK is expected: the original ZIP contains 13 GLB files with about 131 MB of expanded model data.

The binary map archive is not stored in this source-only directory. To reproduce a map-bundled APK from this repository, put the original ZIP at:

`SBAModBase/map-pack.zip`

Then run the GitHub Actions workflow **Build SBA Mod Base APK (fast)**. Its helper embeds the ZIP into the Java/WebView app's local game asset before the Android build. Without that ZIP, the source build still supports manual ZIP import, but it does not contain the original maps.

## First launch

In the map-bundled APK, no import step is required. The hub world loads automatically. Use the left joystick to move, drag on the right half to orbit the camera, press **ПРЫЖОК** to jump and **ПОРТАЛ** near a portal to travel. The **ЗАМЕНИТЬ ZIP / GLB** button can load a different custom pack.

## Known limits in 1.1.0

This is a fan-made modding base, not a complete recreation of all SBA game systems. Some map GLBs do not contain explicit spawn markers or a named exit; those levels use a safe fallback position/portal. NPCs and environmental props inside the source maps are currently static unless their scene supplies animation clips. Collision is approximated with mesh bounding boxes and may need per-location tuning.

## Build

Java 17, Android SDK 34 and Gradle 8.7 are used. The workflow downloads pinned Three.js 0.128.0 and JSZip 3.10.1 libraries, packages the Android APK and validates the package.
