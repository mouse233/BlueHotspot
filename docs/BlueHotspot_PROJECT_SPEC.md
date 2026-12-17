# BlueHotspot project specification

## Product scope

BlueHotspot controls the Android device’s system-configured Wi-Fi hotspot at
BLE range. Android Server owns access to Android’s tethering APIs, and the
official Web Client provides discovery, pairing, hotspot status and control, and
optional device battery reporting. A user joins the hotspot manually through
their device’s Wi-Fi settings.

SSID and passphrase generation, storage, and transport are outside the MVP.
The v1 trust boundary is system BLE pairing and link encryption.

## Maintained components

- [Android Server](../android/README.md) supports Android 16 (API 36) or newer.
  It runs as a BLE peripheral and provides tethering through the selected
  Shizuku or direct Root backend.
- [Web Client](../web/README.md) uses Web Bluetooth as the BLE central. It
  requires a compatible browser and a secure context. See the
  [platform support table](../web/README.md#browser-and-platform-support) for
  browser, operating system, and installed web app limitations.

The [architecture](ARCHITECTURE.md) describes the component boundaries.
The [BLE v1 specification](protocol/PROTOCOL.md) defines the shared wire
protocol and backward-compatibility requirements.

## Validation and distribution

- Android CI runs lint, unit tests, and debug packaging. Version tags trigger
  the signed Android Server APK release workflow.
- Web CI tests the BLE session, v1 framing, and web app metadata and builds
  the static site. GitHub Pages publishes the build from `main`.
- End-to-end device validation covers discovery, system pairing, status,
  start and stop, disconnect and reconnect, and using older v1 servers
  without battery reporting.

The original native-client project specification and build instructions are
preserved on the
[legacy-native-clients branch](https://github.com/mouse233/BlueHotspot/tree/legacy-native-clients).
