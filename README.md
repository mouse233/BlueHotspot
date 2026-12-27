# BlueHotspot

BlueHotspot provides browser-based control of a nearby Android device’s Wi-Fi
hotspot. The Web Client connects directly to the Android Server over encrypted
Bluetooth Low Energy (BLE) to check the hotspot status and turn it on or off.

> [!IMPORTANT]
> The **Web Client** is the official controller for BlueHotspot.
> Maintenance of the native Android, iOS, and HarmonyOS NEXT controllers has
> ended. Their source code and build instructions are available on the
> [legacy-native-clients branch](https://github.com/mouse233/BlueHotspot/tree/legacy-native-clients)
> and at the
> [native-clients-final tag](https://github.com/mouse233/BlueHotspot/tree/native-clients-final).
> Previously published installers remain available in
> [GitHub Releases](https://github.com/mouse233/BlueHotspot/releases).

## Screenshots

| Android Server | Web Client |
| :---: | :---: |
| <img src="docs/images/android-server.png" width="320" alt="Android Server showing the permission setup prompt and hotspot controls"> | <img src="docs/images/web-client.png" width="320" alt="Web Client showing the Connect button and Wi-Fi hotspot switch"> |

## Quick start

Enable Bluetooth on both devices.

1. On the hotspot device (Android 16 or later), configure the Wi-Fi hotspot in
   Android settings. Install the APK ending in `-android-server-release.apk`
   from the [latest release](https://github.com/mouse233/BlueHotspot/releases/latest).
2. Open BlueHotspot and grant the requested Bluetooth permissions. Tap
   **Permission setup required**, then grant BlueHotspot access through
   [Shizuku or Root](android/README.md#tethering-permissions).
3. On the other device, open the [Web Client](https://mouse233.github.io/BlueHotspot/)
   in a [compatible browser](web/README.md#browser-and-platform-support).
   Select **Connect**, choose the Android device, and confirm pairing if prompted.
4. Turn on **Wi-Fi hotspot** in the Web Client, then join the network in your
   device’s Wi-Fi settings. Use the same switch to turn the hotspot off.
