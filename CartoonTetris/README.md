# Block Texture Tetris

An offline Android falling-block game for Android 8+ (minSdk 26).

## Visual assets

The playing field now draws its coloured squares from a seven-tile atlas cropped from the supplied reference image. It uses only plain, face-free square surfaces (green, red, orange, yellow, blue, pink and the purple preview tile). Character faces, logos, the score panel and other screenshot UI are not copied.

## Gameplay

- Seven standard tetromino shapes
- 10 × 20 playfield, collision and rotation
- Ghost landing guide, next-piece preview and hard drop
- Score, cleared-line count and level progression
- Touch buttons and swipe controls
- Offline synthesized sound effects

## Build

Open the `CartoonTetris` folder in Android Studio or run:

```sh
gradle -p CartoonTetris --no-daemon :app:assembleDebug
```

Debug APK: `CartoonTetris/app/build/outputs/apk/debug/app-debug.apk`
