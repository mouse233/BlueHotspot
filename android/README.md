# BlueHotspot Android Server

Android Server runs on the Android device that provides Internet tethering.
It advertises the BLE control service, reports hotspot status and device
battery level, and controls Android’s existing Wi-Fi hotspot. The
[Web Client](../web/README.md) is the official remote controller.

## Install and configure

1. On an Android 16 (API 36) or newer device, configure the Wi-Fi hotspot in
   Android’s settings and enable Bluetooth.
2. Install the APK ending in `-android-server-release.apk` from
   [GitHub Releases](https://github.com/mouse233/BlueHotspot/releases/latest).
3. Open the app, grant the requested Bluetooth permissions, and allow its
   connected-device foreground service to keep running. Choose **Shizuku** or
   **Root** in the app’s privilege settings.
4. From another device, [connect with the Web Client](../web/README.md#connect-to-android-server).
   The server app also shows local status and controls for diagnostics.

## Tethering permissions

- **Shizuku** requires v13+ started through Root or ADB debugging. Start
  Shizuku and grant BlueHotspot access when prompted. The app verifies the
  Shizuku UserService’s identity and its `TETHER_PRIVILEGED` permission.
  ADB mode works only if the ROM grants that permission to the shell user.
- **Root** requires a compatible rooted device that grants BlueHotspot
  superuser access. Grant access in the root manager and tap **Test again** if
  the previous check failed.

Android’s `TetheringManager` path requires API 36+ and a privileged caller.
A regular app cannot acquire `TETHER_PRIVILEGED` by declaring it in its
manifest. The server reports failures from the selected backend. Both
backends use the hotspot already configured in Android settings.

## Sharing the server's VPN

1. Install and open [VPN Hotspot](https://github.com/Mygod/VPNHotspot)
   (`be.mygod.vpnhotspot`) on the Android server. Grant VPN Hotspot Root
   access and configure the upstream and fallback settings in that app.
2. Select and authorize **Root** in BlueHotspot, then start the Wi-Fi hotspot.
3. Turn on **Share via VPN Hotspot** in BlueHotspot or **Share Android VPN**
   in the [Web Client](../web/README.md). Turn the switch off to remove the
   active Wi-Fi interface from VPN Hotspot.

BlueHotspot calls VPN Hotspot's `TetheringService` through its Root helper.
VPN Hotspot manages forwarding, DNS and cleanup when the interface goes away.
**On** means VPN Hotspot manages that interface. Check the upstream in VPN
Hotspot, especially if a fallback is configured.

The service extras and read-only status check were tested with VPN Hotspot
2.19.1. These internal details can change between versions. If sharing is
active in the previous built-in implementation, turn it off before upgrading
or reboot once to clear temporary rules.

## Build

Open `android/` in Android Studio or use the checked-in Gradle Wrapper.
The app compiles against Android SDK Platform 37.2. Build versions are pinned
in the [version catalog](gradle/libs.versions.toml) and
[Gradle Wrapper configuration](gradle/wrapper/gradle-wrapper.properties).

On Windows, run the CI checks from this directory.

```powershell
.\gradlew.bat :server:lint :server:test :server:assembleDebug
```

On macOS or Linux, use the shell wrapper.

```sh
sh ./gradlew :server:lint :server:test :server:assembleDebug
```

The debug APK is written to `server/build/outputs/apk/debug/server-debug.apk`.
The Android application ID is `io.github.mouse233.bluehotspot.server`.

Local builds default to `versionCode = 5` and `versionName = "1.1.1"`. Release
and rolling Beta CI builds pass deterministic `-PversionCode` and `-PversionName`
properties from [`scripts/resolve-version.sh`](../scripts/resolve-version.sh).
Because Beta builds share the same application ID and signing key as Stable
with a higher `versionCode` (`1000 + commit_count * 2`), installing Beta lets
you upgrade in place without losing data, but Android will not downgrade back
to an older Stable release without uninstalling first.

## BLE control

The server implements the [BlueHotspot v1 protocol](../docs/protocol/PROTOCOL.md).
Android’s BLE pairing and link encryption protect access to the control
characteristics. The command characteristic accepts only the defined v1
requests, including optional battery queries and the negotiated VPN sharing
extension. Commands carry no shell text or hotspot credentials.
