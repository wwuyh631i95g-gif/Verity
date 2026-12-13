# Snowfall Craft — Verity alpha 0.1

This is a new, independent Verity project. The complete Android Studio/Gradle source is stored in `SnowfallCraft-alpha-0.1.tar.xz`. It includes the Android snow-overlay launcher and three Minecraft Bedrock add-ons (Bear Morph, Villager Life, Mesa Snow).

The branch `snowfallcraft-alpha-0.1` includes a GitHub Actions workflow that extracts the source archive, validates the add-on JSON, builds a debug APK, and publishes the APK plus three `.mcaddon` files as a workflow artifact.

The supplied clips show the results but do not include the original add-on archives, textures, models, UUIDs, or source code. These are original first-pass analogues of the visible mechanics, not byte-for-byte copies. The Android overlay follows portrait/landscape screen-size changes, but Android may suppress overlay windows over secure or protected game surfaces.

Project notes and phone installation/build instructions are in `SnowfallCraft/README.md` inside the source archive.
