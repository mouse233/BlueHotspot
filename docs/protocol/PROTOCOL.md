# BlueHotspot BLE Protocol v1

This is the canonical cross-platform protocol specification.

## MVP scope

The controller is the BLE central and Android is the BLE peripheral/GATT server.
The protocol controls the Android device's system-configured Wi-Fi hotspot.

Hotspot SSID and passphrase are deliberately outside this protocol. BlueHotspot
does not read, create, modify, transmit, or persist them.

## Characteristics

- Device Info: Android → controller, read-only.
- Command: controller → Android, write.
- Event: Android → controller, notify.
- Pairing: bidirectional, used during first trust establishment.

The Android GATT server requires an encrypted bonded Bluetooth link for all
control characteristics. The platform pairing prompt is the first-trust step;
implementations must not use a Bluetooth MAC address as an identity decision.

## MVP messages

```text
HELLO HELLO_ACK GET_STATUS STATUS START_HOTSPOT HOTSPOT_STARTING
HOTSPOT_READY HOTSPOT_FAILED STOP_HOTSPOT HOTSPOT_STOPPED PING PONG ERROR
GET_BATTERY BATTERY
GET_VPN_SHARE ENABLE_VPN_SHARE DISABLE_VPN_SHARE VPN_SHARE_STATUS
```

Every request has a request ID. Implementations must reject malformed frames,
oversized messages, unauthenticated commands, and replayed commands.

## Binary framing

Characteristic writes and notifications carry a stream of frames. A frame is
prefixed by a two-byte unsigned big-endian body length. The body is:

| Offset | Size | Meaning |
| --- | ---: | --- |
| 0 | 1 | Protocol version (`1`) |
| 1 | 1 | Message type code |
| 2 | 16 | Request ID, UUID bytes in network order |
| 18 | N | UTF-8 payload, at most 512 bytes |

The length prefix is part of the stream, not part of each BLE write. Receivers
buffer incomplete frames and may return multiple frames from one write. A body
larger than 530 bytes, an unknown type, or invalid UTF-8 payload is rejected
with `INVALID_MESSAGE`.

| Code | Message |
| ---: | --- |
| 1 | `HELLO` |
| 2 | `HELLO_ACK` |
| 3 | `GET_STATUS` |
| 4 | `STATUS` |
| 5 | `START_HOTSPOT` |
| 6 | `HOTSPOT_STARTING` |
| 7 | `HOTSPOT_READY` |
| 8 | `HOTSPOT_FAILED` |
| 9 | `STOP_HOTSPOT` |
| 10 | `HOTSPOT_STOPPED` |
| 11 | `PING` |
| 12 | `PONG` |
| 13 | `ERROR` |
| 14 | `GET_BATTERY` |
| 15 | `BATTERY` |
| 16 | `GET_VPN_SHARE` |
| 17 | `ENABLE_VPN_SHARE` |
| 18 | `DISABLE_VPN_SHARE` |
| 19 | `VPN_SHARE_STATUS` |

`GET_STATUS` and `GET_BATTERY` have an empty payload (`HELLO` is empty or
`VPN_SHARE`). `STATUS` and
hotspot events use `IDLE`, `STARTING`, `ACTIVE`, `STOPPING`, `FAILED`, or
`UNSUPPORTED`. Error payloads use the stable names in `ERROR_CODES.md`.

`BATTERY` payloads are the Android device's battery level as a decimal integer
from `0` to `100`, without a percent sign. A server that cannot read the level
replies with `ERROR` and the `BATTERY_UNAVAILABLE` code. Servers built before
`GET_BATTERY` existed may reject the unknown message type with `INVALID_MESSAGE`
and an unrelated request ID. A client can also receive `UNKNOWN_REQUEST` with
the original request ID. Battery reporting is optional. A client must allow
hotspot control while awaiting a battery reply and leave the level unavailable
if the request is rejected or goes unanswered.

## VPN sharing extension

A controller sends `HELLO` with payload `VPN_SHARE` to request this extension.
A supporting server replies with `HELLO_ACK` payload `v1+vpn-share`, and a legacy
server replies `v1`. The ordinary empty `HELLO` still receives `v1`. Only
controllers that negotiated the extension receive its messages.

| Code | Message | Payload |
| ---: | --- | --- |
| 16 | `GET_VPN_SHARE` | Empty |
| 17 | `ENABLE_VPN_SHARE` | Empty |
| 18 | `DISABLE_VPN_SHARE` | Empty |
| 19 | `VPN_SHARE_STATUS` | State token |

All three requests return `VPN_SHARE_STATUS` with the request ID. The server
also broadcasts this status with a fresh UUID when the state changes. Clients
update the switch from server state and wait for the matching response to
finish an operation.

| State | Meaning |
| --- | --- |
| `OFF` | VPN sharing is off. |
| `ON` | The active hotspot is using the server's IPv4 VPN. |
| `WAITING_FOR_VPN` | Sharing is still enabled, and forwarding is blocked until the VPN becomes available again. |
| `ROOT_REQUIRED` | Direct Root is required. |
| `HOTSPOT_REQUIRED` | Start the Wi-Fi hotspot first. |
| `NO_VPN` | A single active VPN with an IPv4 default route and DNS is required. |
| `OFFLOAD_ACTIVE` | The server cannot verify that hardware and eBPF tethering offload are disabled. |
| `FAILED` | The server could not enable VPN sharing. |
| `CLEANUP_FAILED` | A routing change failed and the state of the remaining rules requires a cleanup retry. |

`PAIR_REQUEST`, `PAIR_APPROVED`, and `PAIR_REJECTED` are reserved for a future
app-level trust flow; BLE link encryption is the v1 authentication boundary.
