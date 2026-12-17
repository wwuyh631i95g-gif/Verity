# ColorShift — Цветовая мастерская

Android application module for the Verity repository.

## What it does
- Replaces a selected hue with another hue while retaining pixel brightness and shading.
- Lets the user draw a transparent repeating texture; the texture is blended only into pixels matching the selected source hue.
- Imports a picture for an exact before/after preview and exports the result to Pictures/ColorShift.
- Offers an experimental live-screen mode using Android MediaProjection and a non-touchable overlay.

## Android 14 notes
- Live mode requests screen-capture consent each time and requires the user to grant "Display over other apps".
- The live overlay uses 78% window opacity so Android 12+ can pass taps through the single non-touchable app overlay. This means the live recolor is intentionally approximate rather than a true system framebuffer color transform.
- Protected/secure content may be blank in the capture. Some system UI surfaces (for example status/navigation bars) may remain outside the overlay.
- The capture is processed locally. No Internet permission or network upload is used.
- This is not a root/system modification and cannot install a custom display color transform into Android itself.
