# MemeFusion Survival — Verity Android

A landscape Android arcade prototype combining the visual themes and supplied images from the user's meme collage: Golden Freddy, Plants vs. Zombies-style lane defense, GTA-inspired money/stars HUD, Minecraft hunger and hearts, chess, Minesweeper, Pac-Man, Mario-style Lucky Blocks, a Brawl Stars-inspired super button, and a Clash Royale-style lane boss.

## Build

- Android Studio / Gradle 8.9
- Android SDK 35
- Java 17
- `gradle :app:assembleDebug`

The project targets Android 8.0+ (API 26) and runs on Android 14. The GitHub Actions workflow builds the debug APK.

## Controls

- Left virtual stick: move Golden Freddy.
- Right virtual stick: choose the lane to aim at.
- ATTACK: fire a stylised pea-energy shot (or use the crowbar after switching tools).
- ULTA: a Shelly-inspired sweeping energy burst; it charges when enemies are defeated.
- SHOP: buy a Lucky Block, receive a random plant, then tap a lane to plant it.
- COLLECT: eat dropped rotten flesh to restore hunger and a heart.
- CHESS and SAPER tabs: complete both mini-games; Pac-Man occasionally eats a chess piece and can be stunned.
- Alarm: turn off the 10-second alert. At the one-minute warning, rewind the timer before the 10-second deadline.
- Ronaldo / knight / X7 events: tap ATTACK before they reach the player. The seventh star triggers the X7 danger event.

## Win condition

Defeat 18 zombies, complete at least 12 player chess moves, reveal all 20 safe Minesweeper cells, defeat the lane King, and survive the hazards.

## Multiplayer prototype

The room code is `HOST_IP:43777`. Both phones must be on the same Wi-Fi network. The current prototype synchronizes the second Golden Freddy's position/health so the other player appears in the arena. Enemy waves, plant placement, and mini-game state are still local to each device; this is not yet a full shared-world online mode.

## Asset note

Supplied user textures were cropped/resized and stored in `app/src/main/assets_bundle.zip` locally as WebP. The repository keeps the binary sprite pack optional. After installing the APK, download the supplied `assets_bundle.zip`, open the game menu, tap `ИМПОРТ ТЕКСТУР`, and select the ZIP in Android's file picker. The app copies the ZIP into its private app storage, loads the WebP sprites, and keeps them for later launches. No broad storage permission is requested. The product-page rifle image and watermarked stock images were not used; the attack is a custom arcade energy projectile, the airdrop is drawn in-game, and Pac-Man is a clean pixel sprite.
