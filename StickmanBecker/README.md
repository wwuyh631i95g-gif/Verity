# Color Gang: Возвращение — Android fan game

A self-contained 2D landscape action game inspired by the uploaded short clip with the colored stick figures in a laboratory and the returning black stickman.

## Gameplay
- Choose Yellow, Green, Orange, or Blue as the controllable hero.
- Three short chapters: the laboratory, the server corridor, and the reactor chamber.
- Fight corrupted stickmen, then face the black "Chosen One".
- Touch controls: left/right, jump, melee strike, and an energy projectile.
- Health and energy bars, enemy hit effects, particles, boss health, pause, and replay.
- All scenery and character art are drawn in Java Canvas. The game is offline and asks for no special permissions.

This is an unofficial fan-made project and is not affiliated with or endorsed by Alan Becker. It uses original gameplay code and hand-drawn game shapes, not extracted show footage.

## Build
From the repository root:

```bash
gradle -p StickmanBecker assembleDebug
```

APK output:

`StickmanBecker/app/build/outputs/apk/debug/app-debug.apk`

The GitHub Actions workflow `.github/workflows/build-stickman-becker.yml` builds the debug APK and uploads it as an artifact.

Build workflow trigger confirmed: this file update runs the Android APK workflow on the main branch.
