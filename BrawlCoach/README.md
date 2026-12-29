# Brawl Coach — Verity

Brawl Coach is an Android screenshot-analysis companion for Brawl Stars.

## What this first build does
- Select a match screenshot from the phone.
- Send that single image to a vision model through OpenRouter.
- Receive Russian-language tactical observations and suggestions about positioning, cover, threats, ammunition, Super, teammates and enemies.
- Add optional context such as the game mode or selected brawler.
- Choose another OpenRouter-compatible vision model by editing the model ID.

Default model: `nvidia/nemotron-3.5-super-vl:free`.

## Important boundary
This app does **not** operate Brawl Stars. It has no Accessibility Service, no screen overlay, no auto-clicker, no touch injection and no background gameplay automation. Supercell explicitly identifies bots and gameplay automation as prohibited third-party software; using them can lead to account penalties. Brawl Coach is limited to human-readable coaching from screenshots.

## Privacy and API key
- The API key is held in memory only and is not saved by this app.
- A selected screenshot is sent to OpenRouter and its chosen model for analysis.
- Do not enter account passwords or send screenshots containing private information.
- Free model availability, limits and provider data practices can change.

## Build
GitHub Actions workflow: `.github/workflows/build-brawl-coach.yml`

- Package: `com.verity.brawlcoach.debug`
- Minimum Android: 8.0 (API 26)
- Target Android: 14 (API 34)
- Language: Java 17
