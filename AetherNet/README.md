# Verity AetherNet 1.0

A polished Android 8–14 prototype that combines a real-network status dashboard, Android-mediated open-Wi-Fi discovery, a local AetherNet web node, file publishing, a Google-powered live browser, offline page archives, and a transparent VPN configuration hub.

## What works in this build

- **Glass UI and app icon:** dark teal/purple glass-style cards, four navigation sections, custom adaptive launcher icon.
- **Network diagnostics:** reads Android's current default network and reports whether Android validated internet access.
- **Open Wi-Fi radar:** requests the Android permissions needed for Wi-Fi scan results and lists nearby networks that advertise as open.
- **Wi-Fi suggestions:** can submit discovered open networks to Android's Wi-Fi suggestion API. Android controls approval and auto-join; a suggestion is not a guarantee of internet access.
- **User-approved Wi-Fi request:** the app can request a particular open network using `WifiNetworkSpecifier`. Android displays the system consent UI. The selected network is bound to this app process, not silently imposed on every app.
- **Bluetooth/file handoff:** invokes Android's share chooser so the user can choose Bluetooth, Quick Share/Nearby Share, or another installed transfer app.
- **AetherNet local node:** runs an HTTP node on port 8787 while the app process is alive. It lists published files, serves downloads, and accepts uploads from a browser on the same local network. The node uses a random unguessable path token, rejects non-local client IPs, and prefers Wi-Fi/hotspot interface addresses. It currently uses plain local HTTP (no TLS): only use it on a trusted network and do not publish confidential material.
- **AetherNet pages:** users can create simple HTML pages and publish documents, images, and other files from the app.
- **Browser/search:** built-in WebView with Google search and URL navigation.
- **Data Vault:** can save a web page as an offline MHT archive in the AetherNet library.
- **VPN hub:** opens Android VPN settings and provides an honest status for the automatic-routing idea.

## Important boundaries

AetherNet 1.0's own web is a **local/private network**, not a new worldwide internet. The local node can be reached by another device only when both devices already share a reachable local network (for example, the same Wi-Fi or a hotspot). Bluetooth transfer is user-initiated through Android's chooser. No app can create a route to the public internet when the phone has no radio connection or external network path.

Android 10+ does not allow an ordinary app to silently join arbitrary open Wi-Fi networks. The Wi-Fi suggestion and specifier APIs are deliberately mediated by Android. Captive portals may still require the user to sign in.

The VPN screen is a control/diagnostic hub only in 1.0. It does **not** contain a live VPN tunnel, free VPN servers, country exit nodes, or active per-domain automatic switching. Those features need a working tunnel implementation and real, authorized VPN endpoints. The screen does not pretend that a VPN is connected.

No hidden interception of other people's traffic, passwords, mobile plans, SIM identities, or private network sessions is implemented.

## Build

The GitHub Actions workflow builds:

`AetherNet/app/build/outputs/apk/debug/app-debug.apk`

Application ID: `com.verity.aethernet`  
Minimum Android: 8.0 (API 26)  
Target Android: 14 (API 34)  
Version: 1.0
