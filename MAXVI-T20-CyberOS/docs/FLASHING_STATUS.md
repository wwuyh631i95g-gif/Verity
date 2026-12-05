# MAXVI T20 — firmware and Java compatibility status

**CYBER-20 v0.2 is a browser prototype, not a firmware image. No custom firmware has been built or tested.**

The device is identified from the user's photo as MAXVI T20. MAXVI's public product listing specifies SC6533, 64 MB RAM, 32 MB ROM and a 240×320 display; it also lists no Internet, Bluetooth or memory-card support. Public specifications do not confirm a Java ME / MIDP / CLDC runtime or a way to install third-party applications.

The v0.2 Java Studio is a source editor/project organizer. It can save MIDlet source and export .java plus a .jad template in a ZIP. It does not compile a runnable .jar. A separate public collection offers 100 J2ME games, but its maintainer reports zero real-device tests; it requires MIDP 2.0 / CLDC 1.0 or 1.1. Therefore no claim is made that those games will run on this MAXVI T20.

USB Type-C does not by itself prove the phone can be flashed by another Android device. No verified Android flashing tool/procedure for this exact MAXVI T20 has been established here.

Before any custom firmware could be considered, the exact official stock package, board/hardware revision, flash layout, download protocol, matching drivers and a tested recovery route would be required. Do not flash images made for other SC6533 phones.
