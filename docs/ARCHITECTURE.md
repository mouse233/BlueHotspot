# BlueHotspot architecture

```text
Web Client (browser, BLE central)
    ↕ encrypted BlueHotspot v1 GATT
Android Server (foreground service, BLE peripheral)
    ↕ tethering controller
Selected Shizuku or Root backend
    ↕ Android TetheringManager
Android's system-configured Wi-Fi hotspot
```

The [Web Client](../web/README.md) is a static TypeScript application. The
browser discovers the service, gives the OS an opportunity to pair on an
encrypted read, and subscribes to GATT notifications. The client checks
protocol v1 with `HELLO`, queries status, and requests battery level when
connecting. Battery reporting is optional, including when talking to older
v1 servers.

[Android Server](../android/README.md) advertises the GATT service from a
foreground service and requires a bonded, encrypted link for control. Its
tethering controller uses the privilege backend selected in the server app and
reports the resulting state. The controller tracks which hotspot sessions
BlueHotspot started and leaves externally started sessions under Android’s
control.

GitHub Pages serves the Web Client. The site host does not relay BLE traffic or
manage the hotspot. The user joins the resulting Wi-Fi network through the
controller device’s system settings.

The [protocol specification](protocol/PROTOCOL.md),
[GATT UUIDs](protocol/UUIDS.md), and [error codes](protocol/ERROR_CODES.md) are
shared between implementations. The Web-first transition keeps the wire
format and behavior compatible with existing v1 controllers and servers.
