# BlueHotspot Web Client

The [official Web Client](https://mouse233.github.io/BlueHotspot/) checks,
starts, and stops the existing Wi-Fi hotspot on a nearby Android device. The
[Android Server](../android/README.md) handles tethering. Commands travel
directly over encrypted Bluetooth Low Energy (BLE) using the
[BlueHotspot v1 protocol](../docs/protocol/PROTOCOL.md).

## Browser and platform support

Use a device with a working BLE adapter and Bluetooth enabled. The page needs
a secure context, either HTTPS or localhost, and the browser opens the device
picker when you select **Connect device**. OS permissions and browser policy
can affect access. [Web Bluetooth API reference](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/requestDevice)

| Platform | Browser and limitations |
| --- | --- |
| Android | Use current Chrome. Android WebView and Firefox for Android lack built-in Web Bluetooth. |
| Windows and macOS | Use current Chrome or Chromium-based Edge on a supported OS version. Safari on macOS and Firefox lack built-in Web Bluetooth. |
| ChromeOS | Chrome exposes Web Bluetooth GATT access. Bluetooth hardware and device policy still apply. |
| Linux | Chrome’s GATT support is experimental and generally requires the `enable-experimental-web-platform-features` flag. Availability varies with the distribution, the BlueZ stack, and the browser build. |
| iOS and iPadOS | Safari and standard browsers such as Chrome and Edge lack built-in Web Bluetooth. On iOS or iPadOS 18+, try the third-party [beacio extension](https://beacio.com/setup) in a regular Safari tab. BlueHotspot pairing, hotspot control, and offline use with beacio have yet to be verified on-device. Standalone Home Screen web apps cannot load the extension. |
| HarmonyOS NEXT | Web Bluetooth support for BlueHotspot has not been verified in HarmonyOS NEXT browsers. |

See the [Web Bluetooth implementation status](https://github.com/whatwg/bluetooth/blob/main/implementation-status.md)
and the [MDN browser compatibility table](https://developer.mozilla.org/en-US/docs/Web/API/Bluetooth/requestDevice#browser_compatibility).

## Connect to Android Server

1. Run the [Android Server](../android/README.md#install-and-configure) on the
   hotspot device with its permission method configured and Bluetooth enabled.
2. Open the Web Client in a compatible browser. Select **Connect device**,
   choose the nearby server, and accept the system pairing prompt if it
   appears. The device picker may show an unnamed device.
3. Use the switch to start or stop the hotspot. After starting it, join from
   your device’s Wi-Fi settings.
4. Install and authorize [VPN Hotspot](https://github.com/Mygod/VPNHotspot)
   on the Android server and select Root in BlueHotspot. **Share Android VPN**
   toggles the active Wi-Fi interface in VPN Hotspot. Its upstream and fallback
   settings determine how connected clients reach the internet.

If you see repeated timeouts, update Android Server. Current server builds
support small GATT notification packets when the browser or operating system
does not negotiate a larger MTU. Hotspot control remains available on older
v1 server builds that do not report battery level or support VPN sharing.

## Install as a web app and use offline

Open the hosted page once while online. A browser with service worker support
can cache it for later offline use. Chrome and Edge offer installation on
supported platforms. An installed copy can open from its offline cache while
the cache is available. Hotspot control still requires working Web Bluetooth.

For beacio on iPhone or iPad, open the page in a regular Safari tab and grant
the extension access to the site. A standalone Home Screen copy cannot use
beacio for hotspot control.

## Develop locally or self-host

Run the following commands from `web/` with Node.js 24 and npm.

```sh
npm ci
npm test
npm run dev
```

Open the localhost URL printed by Vite. Run `npm run build` to create
`dist/`, then `npm run preview` to preview that production build.
For remote access, serve the contents of `dist/` over HTTPS. The build uses
relative asset URLs and works at the root or in a subdirectory. Deploy the
entire directory, including its manifest, icons, and service worker.

## Publish a fork on GitHub Pages

In the fork’s **Settings → Pages**, choose **GitHub Actions** as the source.
Run [Web client and GitHub Pages](../.github/workflows/web-pages.yml) on
`main`, or push a change to `web/` on `main`. The workflow tests, builds,
and publishes `web/dist` and reports the site URL.
