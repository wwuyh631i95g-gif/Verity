# Verity CraftWorld 2D 0.1.0

A new independent Android 2D sandbox project. It is isolated in this directory and does not replace older Minecraft-related projects.

## Included in this first playable prototype
- Landscape Android game with generated side-view terrain, five biome zones, caves, ores, water, lava and trees.
- The supplied 84-creature sprite atlas is used for all visible creature sprites.
- Basic creature roaming, flying, aquatic movement, simple hostile pursuit and a small set of special movement behaviours.
- Mining, placing blocks, hotbar, inventory panel, health/hunger meters, XP, day/night sky, particles and local world save.
- Two block visual modes in Settings: advanced decorative animated overlays, and simple static textures.

This is a first prototype, not a complete recreation of Minecraft. Many original-game systems and the individual AI behaviours still need implementation and testing. The 100+ mechanics request is a project target, not a claim that all those features are present in this build.

## Art
- `app/craft-art-source/mobs.part` and `mobs.tail` are the original sprite-atlas bytes split into two Git blobs and joined before build.
- `blocks_simple.png` contains the simple supplied block textures.
- `blocks_advanced.png` contains 2D block art derived from the animated-block visual reference.

## Build
`gradle -p VerityCraft2D clean assembleRelease` (Java 17, Android SDK 35).
