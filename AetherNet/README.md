# Verity AetherNet 1.1

Android app prototype for a transparent network dashboard, a local content web node, and an offline peer-to-peer content mesh.

## Added in 1.1

- **Offline AetherNet Mesh:** uses Google Play services Nearby Connections with a P2P-cluster topology to discover other running AetherNet apps nearby.
- **Mutual connection approval:** both devices must accept the request and compare the short authentication code before connecting.
- **Peer catalogue exchange:** after connecting, devices exchange a small index of files/pages the user has published in their AetherNet library.
- **On-demand file transfer:** the receiving user taps a file in the peer catalogue; the other device sends that file through the nearby connection. Received files are saved in the local AetherNet library.
- **Local independent web node:** a small local HTTP server on port 8787 lists and serves locally published pages and files to devices on the same local network.
- **Glass-style UI:** dark glass cards, teal/violet accents, four navigation tabs, and a custom adaptive icon.

## Existing features

- Network diagnostics using Android's validated-network state.
- Nearby open-Wi-Fi discovery. Android still controls whether/how a newly discovered network can be joined.
- Android Wi-Fi suggestions and user-approved Wi-Fi network requests.
- Android share chooser for Bluetooth / Quick Share / other transfer apps.
- AetherNet library: upload files, create HTML pages, and share them.
- Built-in web browser with Google search.
- Save web pages as MHT archives for offline reading.
- Android VPN settings shortcut.

## What the "own internet" means in this build

AetherNet 1.1 now has a real **offline content mesh**: two or more nearby phones with the app can discover each other, approve a connection, exchange catalogues, and transfer published content without a SIM or live internet connection. This is a private content network, not an unrestricted global replacement for the public internet.

Nearby discovery relies on device radios and Google Play services. Both devices must run AetherNet, have Bluetooth/Wi-Fi radios available, grant the relevant Android permissions, keep the app open, and accept the connection. Discovery and throughput depend on the handset and Android version.

The mesh does **not** tunnel arbitrary internet traffic through another person's phone, silently access another device, or provide global reach between distant users. A public global network would still need a real reachable transport path between distant devices (for example, ordinary internet access or dedicated infrastructure).

## VPN scope

This version keeps a shortcut to Android's VPN settings for a user's own private/home network. It does not include public VPN server discovery, foreign exit nodes, or automatic country/domain routing.

## Security notes

- Nearby connections are not accepted automatically. Both sides see an authentication code and must confirm it.
- Only files explicitly present in the AetherNet library are listed in the peer catalogue.
- Peer file transfers are user-initiated.
- The local HTTP node uses plain HTTP, not TLS. Use it only on a trusted LAN and do not publish confidential material.
- The local HTTP node rejects clients outside local/private address ranges and uses a random path token.

## Build

GitHub Actions builds:

`AetherNet/app/build/outputs/apk/debug/app-debug.apk`

Application ID: `com.verity.aethernet`  
Minimum Android: 8.0 (API 26)  
Target Android: 14 (API 34)  
Version: 1.1
