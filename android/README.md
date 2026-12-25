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

Select and authorize the **Root** backend, connect a VPN with an IPv4 default
route and IPv4 DNS, and start the hotspot. Turn on **Share current VPN** on the
server or **Share Android VPN** in the [Web Client](../web/README.md). Only one
tethered Wi-Fi interface and one Android VPN are supported at a time.

Sharing is off by default and ends when the hotspot stops. It redirects
IPv4 DNS to the VPN's configured resolver and blocks IPv6 forwarding on the
hotspot interface. When the VPN disappears and the hotspot remains up, the
server keeps forwarding blocked and resumes when a usable VPN returns.
Turning sharing off restores the hotspot's regular routing.

Tethering hardware and eBPF offload can bypass firewall rules. For sharing,
the server requires the Android developer option **Tethering hardware
acceleration** to be off and the ROM's tethering BPF offload to be disabled.
The ROM controls the BPF setting separately. The server checks both in
`dumpsys tethering` and leaves the device settings to the system or ROM.
If the controller reports an offload error, check the server log for the
failed check. Leave both off while sharing is active.

If the server process is killed, its next launch attempts to clean up any
saved rules. Rebooting also clears the kernel's temporary rules.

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
