# VERITY CYBER-20 — MAXVI T20 research & interface prototype

**Status: preview only. This folder does NOT contain a flashable MAXVI T20 firmware image.**

CYBER-20 is a concept for a dark, cyber-terminal-style interface for the MAXVI T20. The current preview is a self-contained offline HTML demo that can be opened in a browser on an Android phone. It is not installed on, and does not modify, the MAXVI T20.

## What the preview contains

- terminal-inspired home screen and navigation;
- local demonstration console (HELP, SYS, TIME, ABOUT, CLEAR);
- keypad input test for the browser preview;
- memory-pairs mini-game;
- Morse encoder;
- hardware information page;
- Java runtime status page that clearly marks Java as unsupported/unconfirmed.

## Confirmed device constraints

MAXVI's product page lists the T20 with an SC6533 processor, 64 MB RAM, 32 MB internal ROM, a 240×320 display, no memory-card slot, and no GPRS/WAP internet. Public reference pages also list no Bluetooth. These limits rule out Android/Google Play and make a Java runtime a substantial firmware-porting project, not a menu/theme toggle.

## Why there is no .lod / .bin image yet

A safe, model-specific flash image requires at minimum:

1. the original firmware dump or the exact official firmware package for this T20;
2. confirmation of the board / hardware revision and firmware version;
3. identification of the exact boot/download protocol and partition map;
4. the matching low-level SDK, drivers, display/keypad/GSM/audio drivers, and a tested recovery path.

A firmware listing for another MAXVI model, or even a file with T20 in its name, is not enough to prove compatibility with an individual unit. This project intentionally does not output a fake or guessed flash image.

## Next technical input

Use the official MAXVI software page on your own device and enter the phone's IMEI or serial number there privately. Do not post the IMEI/serial in GitHub or this chat. Download the matching package, then share the archive here only after checking that it contains no personal identifiers. Also provide the version shown in the phone's About / Software version screen (hide IMEI and serial number).

Even with the stock package, a working modified image and a safe flashing method from a second Android phone are not guaranteed. The official support material and available device information do not currently establish that Android-to-T20 flashing is supported.

## Open the preview

Open [preview/index.html](preview/index.html) in a browser. It works offline and uses no external scripts, fonts, or services.

## Safety note

Do not flash an image built for INOI 101, another MAXVI model, another SC6533 board, or a random download page. A shared chipset name does not make firmware interchangeable.
