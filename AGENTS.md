# BlueHotspot agent instructions

## Project scope

BlueHotspot maintains Android Server and the official Web Client. The MVP
remotely starts and stops the Android device's already-configured Wi-Fi hotspot
over authenticated BLE. Keep the v1 protocol backward compatible. Do not add
SSID/password generation, storage, or transport to the MVP.

## Validation workflow

- For Android Server changes, run lint, unit tests, and a debug build with the
  Gradle Wrapper from `android/`. Android CI runs those checks on Ubuntu and
  uploads `BlueHotspot-android-server-debug`.
- For Web Client changes, use Node.js 24 and run `npm ci`, `npm test`, and
  `npm run build` from `web/`. The Pages workflow tests and builds changes
  and deploys `web/dist` from `main`.
- For release workflow changes, verify the Android Server release build and
  artifact paths. The workflow publishes the signed server APK for `v*` tags.
- When pushing is authorized, check the affected GitHub Actions runs and
  report the run, commit, artifacts, and any failures. For local-only work,
  report the local checks and any pending remote validation.

GitHub Actions workflows explicitly use the Node 24 runtime.

## Source layout

- `android/server/` contains the Android Server app and tethering control.
- `web/` contains the official Web Client.
- `docs/protocol/` contains the shared BLE protocol specification.
- `docs/` contains the project architecture and specification.

The retired native controllers are preserved on
[`legacy-native-clients`](https://github.com/mouse233/BlueHotspot/tree/legacy-native-clients).
