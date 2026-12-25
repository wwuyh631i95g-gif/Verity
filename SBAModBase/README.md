# SBA Mod Base 1.1.0

Android third-person 3D modding base for Super Bear Adventure. A compact Java Activity hosts a local WebView renderer (Three.js/GLTFLoader). The supplied archive is loaded from an APK asset or replaced by a ZIP selected on the device.

## What is in this version

- The original bear model from the archive, fitted separately to about 1.55 m.
- Eleven original world GLBs: hub, first level, snow valley, mole mines, desert, hive, arcade, giant house, backrooms, climb challenge and unknown world.
- The supplied character-model GLB as a selectable gallery scene.
- Coin groups detected from their original GLB node names and collected by the player.
- Original teleporter/exit marker detection with linked map transitions where a destination is known; other portals move through the available locations.
- Hub scene animation clips when present in the GLB, plus walk/idle movement for the bear.
- Third-person follow camera, touch joystick, jump, pause and map selection.
- Approximate mesh-bound collisions, ground probing, falling and spawn reset.

The original map scenes are fitted separately to a mobile third-person play space; the bear model is scaled independently. This preserves the map layout and avoids placing a tiny player inside a huge unscaled export.

## Bundling the user's archive

The original user archive contains 13 GLB files (11 locations, the player and a character scene). The expanded GLB data is about 131 MB; the ZIP archive is about 35 MB.

The binary ZIP is deliberately not stored in the source-only GitHub tree. To produce a map-bundled APK from this source, put the original file at:

`SBAModBase/map-pack.zip`

The workflow helper copies it to:

`SBAModBase/app/src/main/assets/map-pack.zip`

The Java WebView bridge serves that asset on first launch. A ZIP later selected in the app is saved in private app storage and takes priority over the bundled archive. If the source ZIP is not provided to the build, the APK remains a small source build and the user can import the archive manually.

## First launch

In a map-bundled APK, the hub loads automatically; no manual import is needed. Use the left joystick to move, drag on the right half to orbit the camera, **ПРЫЖОК** to jump, the location selector to choose a scene, and **ПОРТАЛ** near a portal to travel. **ЗАМЕНИТЬ ZIP / GLB** accepts a replacement mod pack.

## Known limits in 1.1.0

This is a fan-made modding base, not a complete recreation of all SBA game systems. Some scenes have no explicit player spawn or named exit and use fallback placement. NPCs and environmental props are static unless their source scene contains animation clips. Collision is approximated with mesh bounding boxes and ground meshes, so some ledges or complex shapes may need tuning. The APK is built and package-checked in CI, but must still be tested on a physical Honor X8b.

## Build

Java 17, Android SDK 34 and Gradle 8.7. The workflow downloads pinned Three.js 0.128.0 and JSZip 3.10.1 libraries, packages the Android APK and validates the package.
