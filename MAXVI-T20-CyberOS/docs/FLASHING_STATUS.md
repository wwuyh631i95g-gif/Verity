# Flashing status — MAXVI T20

Current result: **no flashable custom firmware has been built or tested**.

The phone is identified from the user's photo as MAXVI T20. Public manufacturer specifications identify SC6533, 64 MB RAM, 32 MB ROM, 240×320 display, and USB Type-C PC connection. Public device references report no Bluetooth, no microSD, and no mobile data. Those facts are not sufficient to determine the exact board revision, memory layout, loader handshake, or firmware image format of this individual unit.

A second Android phone acting as a USB host is not automatically equivalent to a PC running the correct Spreadtrum/RDA download utility and drivers. No verified Android flashing app or exact T20 procedure has been established here, so there are no safe USB flashing steps to give yet.

## Required before any image can be created

- exact official T20 stock firmware package matching this unit;
- software version from the phone's About screen;
- board/revision identifiers contained in the stock package or verified from the unit;
- confirmed flash format, memory map and loader protocol;
- a recovery route and a way to verify a modified image before writing it.

Never use an image for a different phone just because it has an SC6533-family chipset. Do not flash the concept HTML, APKs, ZIP archives, Java .jar files, or this repository folder.
