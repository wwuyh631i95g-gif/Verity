# Verity CraftWorld 2D 0.2.0

A separate Android 2D sandbox project in Verity. This update builds on the 0.1.0 CraftWorld2D branch and does not modify the repository's older Minecraft projects.

## 0.2.0 changes
- Reworked on-screen controls: large left/right movement buttons, jump, mine, place, attack, hotbar, help and a world/dimension menu.
- Added separate generated Overworld, Nether and End maps with different terrain palettes and backgrounds.
- Reworked creature spawning by dimension instead of placing all atlas sprites together in one map.
- Added role-based behaviours for the 84 supplied sprite cells, including ranged attacks for Blaze/Ghast/Skeleton/Witch, Enderman teleporting, Creeper charge/explosion, Spider climbing, aquatic movement, and Ender Dragon movement/attacks.
- Added pixel overlays/animation cues for selected creature roles and projectile visuals.
- Replaced the previous advanced block artwork with a flat 2D pixel atlas. Both settings modes use square 2D block textures; the advanced mode switches between two small frame variations, while eco mode uses the static sheet.
- Separate local saves for each dimension and migration of the earlier 0.1.0 Overworld save.

## Important scope note
This remains an early playable prototype, not a complete Minecraft port. The custom sprite sheet does not contain enough information to verify every creature's exact identity, so some atlas-cell-to-role assignments are provisional. The behaviour set is expanded but does not yet reproduce every original Minecraft rule, item, crafting recipe, boss phase, or the full 100+ mechanics target.

## Art sources
- The original supplied 84-creature atlas is preserved in lossless WebP form and assembled at build time from the four app/craft-art-source/mobs.* binary segments.
- blocks_simple.png is the static flat 2D pixel texture atlas.
- blocks_advanced.png is a flat 2D pixel atlas with two small animation-frame variants for each of the eight base tile types. It is not a crop of 3D cube models.

## Build
Java 17, Android SDK 35: gradle -p VerityCraft2D clean assembleRelease.
