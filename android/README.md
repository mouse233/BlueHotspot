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

## Build

Open `android/` in Android Studio or use the checked-in Gradle Wrapper.
The app compiles against Android SDK Platform 37.1. Build versions are pinned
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

## BLE control

The server implements the [BlueHotspot v1 protocol](../docs/protocol/PROTOCOL.md).
Android’s BLE pairing and link encryption protect access to the control
characteristics. The command characteristic accepts only the defined v1
requests, including optional battery queries.
