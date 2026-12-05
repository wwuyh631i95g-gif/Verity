# VERITY CYBER-20 v0.2 — MAXVI T20-style prototype

**Important: browser prototype only. This is not a flashable firmware image and does not change the MAXVI T20.**

## What's new
- More realistic rugged keypad-phone shell with status bar, soft keys, directional pad and numeric keypad.
- Feature-phone style demo menus: simulated dialer, local contacts, local SMS drafts, call log, SIM/network info, settings, calculator, stopwatch and Morse.
- Built-in games: Snake, Byte Pairs and Reaction Test.
- Java Studio: paste or edit a Java ME MIDlet class, set the game and class names, save source projects to a local library, export .java, or export a ZIP containing .java, a .jad template and documentation.
- Download Center links to a third-party collection of 100 Java ME games and offers source templates.
- Saved projects and local contacts/drafts remain in the browser's local storage on the Android phone.

## Java and JAR limitations
The editor does **not** compile a runnable .jar. A Java ME JAR must contain compiled class bytecode; this project exports Java source and a JAD template only. MAXVI's product information does not list a Java ME/MIDP runtime or third-party application installation. The T20's Java capability remains unconfirmed. Do not rename a ZIP or .java file to .jar.

The external J2ME 100 Games collection says its 100 games are build-verified and tested in its reference runtime and MicroEmulator, but **0/100 have been verified on real phone hardware**. Its install guide requires Java ME MIDP 2.0 with CLDC 1.0 or 1.1. That is not established for the MAXVI T20.

## Run
Open index.html in Chrome on Android. No Internet connection is needed for the local demo itself. The external games collection requires Internet to download.

## Firmware status
No .bin, .lod, .pac or other flash image is included. This project does not provide safe USB flashing steps. USB Type-C alone does not establish a supported Android-to-T20 flashing procedure. A matching original firmware package, exact hardware revision, loader protocol, memory map and tested recovery route would be needed before making a custom image.
