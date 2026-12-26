# Room Rush — Verity Android Game

An original, offline 2D precision platformer inspired by the short-room parkour concept in the supplied clip. It uses its own pixel-style hero, environments, hazards, level layouts and interface.

## Gameplay
- Landscape 2D parkour with scrolling rooms.
- Left/right movement and jump controls designed for touch screens.
- Spike strips, rotating saw hazards, floating platforms and glowing collectible shards.
- Checkpoint flag in each room; retrying after reaching it starts from the saved checkpoint.
- Endless room progression with increasing room length and difficulty.
- Daily challenge: a date-seeded three-room run.
- Four selectable hero color skins and locally saved shard/record totals.
- No account, ads, network permissions or third-party assets.

## Build
- Android Studio / Gradle 8.9
- Java 17
- Android SDK 35
- Minimum Android 8.0 (API 26)
- Package: `com.verity.roomrush`

GitHub Actions builds a debug APK on pushes that change this project and uploads it as an artifact.
