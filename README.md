# BlueHotspot

BlueHotspot lets you check, start, and stop a nearby Android device’s
already-configured Wi-Fi hotspot over encrypted Bluetooth Low Energy (BLE).

[Open the official Web Client](https://mouse233.github.io/BlueHotspot/) ·
[Download Android Server](https://github.com/mouse233/BlueHotspot/releases/latest)

## A Web-first project

BlueHotspot now maintains two components. **Android Server** runs on the device
that provides the hotspot. **Web Client** is the official controller and
already covers the main tasks of checking, starting, and stopping the hotspot.
One client keeps the experience consistent across supported platforms, reduces
maintenance work, and lets development focus on hotspot control and BLE
reliability.

Maintenance of the native Android, iOS, and HarmonyOS NEXT controllers has
ended. Their source code and build instructions are available on the
[legacy-native-clients branch](https://github.com/mouse233/BlueHotspot/tree/legacy-native-clients)
and at the
[native-clients-final tag](https://github.com/mouse233/BlueHotspot/tree/native-clients-final).
Previously published installers remain available in
[GitHub Releases](https://github.com/mouse233/BlueHotspot/releases).

## Install and connect

1. On the hotspot device, configure Wi-Fi tethering in Android settings.
   Install the APK ending in `-android-server-release.apk` from
   [GitHub Releases](https://github.com/mouse233/BlueHotspot/releases/latest).
2. Open Android Server, grant the requested Bluetooth permissions, and choose
   Shizuku or direct Root in the app’s settings. Android Server requires Android
   16 (API 36) or newer. See the [Android Server guide](android/README.md) for
   privilege requirements and setup.
3. On a nearby device, open the [Web Client](https://mouse233.github.io/BlueHotspot/)
   in a [compatible browser](web/README.md#browser-and-platform-support).
   Select **Connect device**, choose the server, and accept the system pairing
   prompt if it appears.
4. Check or change the hotspot state in the Web Client. After starting the
   hotspot, join its Wi-Fi network from your device’s system settings.

Chrome provides Web Bluetooth on Android, Windows, macOS, and ChromeOS.
Chromium-based Edge is also an option on Windows and macOS. Linux support is
experimental. Firefox and Safari lack built-in Web Bluetooth. On iPhone and
iPad, beacio in a regular Safari tab is an experimental option that BlueHotspot
has yet to verify on-device. Standalone Home Screen web apps cannot load the
extension. See the [compatibility table](web/README.md#browser-and-platform-support)
and the [Web Bluetooth API compatibility reference](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/requestDevice#browser_compatibility).

## BLE and hotspot scope

The website delivers the interface. The Web Client connects directly to Android
Server over BLE and uses system pairing and link encryption. The
[v1 protocol](docs/protocol/PROTOCOL.md) includes hotspot status, start and stop
commands, and optional battery reporting. The project keeps hotspot credentials
in Android’s system settings and leaves Wi-Fi joining to the user.

## Build and deployment

- **Android Server** uses the checked-in Gradle Wrapper under `android/`.
  [Android CI](.github/workflows/android.yml) runs lint, unit tests, and a debug
  build, then uploads `BlueHotspot-android-server-debug`. The
  [Release workflow](.github/workflows/release.yml) builds and publishes signed
  server APKs with `SHA256SUMS.txt`: immutable releases for `v*` tags, and a
  rolling `beta` pre-release when Android Server or release workflow files
  change on `main`. Version names and `versionCode` values are derived
  deterministically from git history via `scripts/resolve-version.sh`. See the
  [local build instructions](android/README.md#build).
- **Web Client** requires Node.js 24 for the CI-equivalent build. From `web/`,
  run `npm ci`, `npm test`, and `npm run build`. The
  [GitHub Pages workflow](.github/workflows/web-pages.yml) publishes
  `web/dist` from `main`. The same static files can be
  [self-hosted over HTTPS](web/README.md#develop-locally-or-self-host).

## Repository layout

```text
android/server/     Android Server app, BLE service, and tethering control
android/            Gradle project, wrapper, and Android Server setup guide
web/                Official Web Client, tests, and deployment guide
docs/protocol/      BLE v1 framing, UUIDs, and error codes
docs/               Architecture and project specification
.github/workflows/  Android CI, Android Server releases, and GitHub Pages
```

[Architecture](docs/ARCHITECTURE.md) ·
[Project specification](docs/BlueHotspot_PROJECT_SPEC.md)
