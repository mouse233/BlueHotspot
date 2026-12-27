import assert from 'node:assert/strict';
import { test } from 'node:test';
import { BluetoothSession } from '../src/bluetooth.ts';
import { encodeFrame, FrameDecoder, message, uuid } from '../src/protocol.ts';

function mockPeripheral({
  legacyWrite = false,
  vpnSharing = false,
  respondToBattery = (requestId, notify) => notify(message.battery, '87', requestId),
} = {}) {
  const device = new EventTarget();
  const notifications = new EventTarget();
  const operations = [];
  let hotspot = 'IDLE';
  let vpn = 'OFF';
  const decoder = new FrameDecoder();

  function notify(type, payload, requestId = crypto.randomUUID()) {
    const bytes = encodeFrame({ type, payload, requestId });
    for (let offset = 0; offset < bytes.length; offset += 20) {
      const chunk = bytes.subarray(offset, offset + 20);
      notifications.value = new DataView(chunk.buffer, chunk.byteOffset, chunk.byteLength);
      notifications.dispatchEvent(new Event('characteristicvaluechanged'));
    }
  }

  notifications.startNotifications = async () => operations.push('subscribe');
  const command = {
    [legacyWrite ? 'writeValue' : 'writeValueWithResponse']: async (bytes) => {
      assert.ok(bytes.length <= 20);
      const [frame] = decoder.append(bytes);
      if (!frame) return;
      operations.push(frame.type);
      if (frame.type === message.hello) {
        assert.equal(frame.payload, 'VPN_SHARE');
        notify(message.helloAck, vpnSharing ? 'v1+vpn-share' : 'v1', frame.requestId);
      }
      if (vpnSharing && frame.type === message.getVpnShare) {
        notify(message.vpnShareStatus, vpn, frame.requestId);
      }
      if (vpnSharing && frame.type === message.enableVpnShare) {
        vpn = 'ON';
        notify(message.vpnShareStatus, vpn, frame.requestId);
      }
      if (vpnSharing && frame.type === message.disableVpnShare) {
        vpn = 'OFF';
        notify(message.vpnShareStatus, vpn, frame.requestId);
      }
      if (frame.type === message.getStatus) {
        notify(message.status, hotspot, frame.requestId);
      }
      if (frame.type === message.getBattery) await respondToBattery(frame.requestId, notify);
      if (frame.type === message.start) {
        hotspot = 'ACTIVE';
        notify(message.ready, hotspot);
      }
      if (frame.type === message.stop) {
        hotspot = 'IDLE';
        notify(message.stopped, hotspot);
      }
    },
  };
  const service = {
    getCharacteristic: async (id) => ({
      [uuid.deviceInfo]: { readValue: async () => operations.push('encrypted read') },
      [uuid.command]: command,
      [uuid.event]: notifications,
    })[id],
  };
  device.gatt = {
    connect: async () => device.gatt,
    disconnect: () => {},
    getPrimaryService: async (id) => {
      assert.equal(id, uuid.service);
      return service;
    },
  };
  return { device, service, operations, notify };
}

function openSession(device, overrides = {}) {
  const events = { status: () => {}, battery: () => {}, warning: () => {}, disconnected: () => {}, ...overrides };
  return new BluetoothSession(device, events);
}

test('the session pairs through an encrypted read, subscribes, and confirms start and stop', async () => {
  const { device, operations } = mockPeripheral();
  const statuses = [];
  const vpnStatuses = [];
  const session = openSession(device, {
    status: (value) => statuses.push(value),
    vpnStatus: (value) => vpnStatuses.push(value),
  });
  try {
    await session.open();
    await session.setHotspot(true);
    await session.setHotspot(false);
    assert.deepEqual(operations, ['encrypted read', 'subscribe', message.hello, message.getStatus,
      message.getBattery, message.start, message.getStatus, message.stop, message.getStatus]);
    assert.deepEqual(statuses, ['IDLE', 'ACTIVE', 'ACTIVE', 'IDLE', 'IDLE']);
    assert.deepEqual(vpnStatuses, ['UNSUPPORTED']);
  } finally {
    session.disconnect();
  }
});

test('unfiltered discovery works when the bridge misses individual UUIDs', async () => {
  const { device, service, operations } = mockPeripheral();
  const channels = await Promise.all([uuid.event, uuid.command, uuid.deviceInfo].map(async id =>
    Object.assign(await service.getCharacteristic(id), { uuid: id.toUpperCase() })));
  service.getCharacteristics = async () => channels;
  service.getCharacteristic = async () => assert.fail('unexpected filtered lookup');
  const session = openSession(device);
  try {
    await session.open();
    assert.deepEqual(operations.slice(0, 4), ['encrypted read', 'subscribe', message.hello, message.getStatus]);
  } finally {
    session.disconnect();
  }
});

test('unsupported enumeration falls back to individual lookups', async () => {
  const { device, service } = mockPeripheral();
  service.getCharacteristics = async () => { throw new DOMException('Unsupported', 'NotSupportedError'); };
  const session = openSession(device);
  try {
    await session.open();
  } finally {
    session.disconnect();
  }
});

test('a discovery transport failure is preserved without starting pairing', async () => {
  const { device, service, operations } = mockPeripheral();
  const failure = new DOMException('Disconnected', 'NetworkError');
  service.getCharacteristics = async () => { throw failure; };
  const session = openSession(device);
  try {
    await assert.rejects(session.open(), error => error === failure);
    assert.deepEqual(operations, []);
  } finally {
    session.disconnect();
  }
});

test('a partial service listing falls back to individual discovery and identifies a missing command', async () => {
  const { device, service, operations } = mockPeripheral();
  const info = await service.getCharacteristic(uuid.deviceInfo);
  service.getCharacteristics = async () => [{ ...info, uuid: uuid.deviceInfo }];
  service.getCharacteristic = async (id) => {
    assert.equal(id, uuid.command);
    throw new Error(`No Characteristics matching UUID ${id} found in Service with UUID ${uuid.service}.`);
  };
  const session = openSession(device);
  try {
    await assert.rejects(session.open(), /command characteristic .*Restart the Android server/);
    assert.deepEqual(operations, []);
  } finally {
    session.disconnect();
  }
});

test('older Web Bluetooth write APIs work and disconnect removes notification listeners', async () => {
  const { device, notify } = mockPeripheral({ legacyWrite: true });
  const statuses = [];
  const disconnects = [];
  const session = openSession(device, {
    status: (value) => statuses.push(value),
    disconnected: (text) => disconnects.push(text),
  });
  await session.open();
  device.dispatchEvent(new Event('gattserverdisconnected'));
  notify(message.ready, 'ACTIVE');
  assert.deepEqual(statuses, ['IDLE']);
  assert.equal(disconnects.length, 1);
  await assert.rejects(session.readStatus(), /connection closed/);
});

test('the session reads the device battery level after connecting', async () => {
  const { device } = mockPeripheral();
  const levels = [];
  const session = openSession(device, { battery: (level) => levels.push(level) });
  try {
    await session.open();
    assert.deepEqual(levels, [87]);
  } finally {
    session.disconnect();
  }
});

test('a legacy server rejects the battery command with an unrelated request ID', { timeout: 1_000 }, async () => {
  const { device, notify } = mockPeripheral({
    respondToBattery: (_requestId, notify) => notify(message.error, 'INVALID_MESSAGE'),
  });
  const levels = [];
  const warnings = [];
  const session = openSession(device, {
    battery: (level) => levels.push(level),
    warning: (text) => warnings.push(text),
  });
  try {
    await session.open();
    assert.deepEqual(levels, []);
    assert.deepEqual(warnings, []);
    assert.equal(await session.readStatus(), 'IDLE');
    notify(message.error, 'INVALID_MESSAGE');
    assert.deepEqual(warnings, ['The Android server could not read the command.']);
  } finally {
    session.disconnect();
  }
});

test('a pending battery write and a missing battery reply do not delay opening the session', { timeout: 1_000 }, async () => {
  const batteryWrite = Promise.withResolvers();
  const { device, operations } = mockPeripheral({ respondToBattery: () => batteryWrite.promise });
  const session = openSession(device);
  try {
    await session.open();
    const status = session.readStatus();
    await Promise.resolve();
    assert.deepEqual(operations.slice(-2), [message.getStatus, message.getBattery]);
    batteryWrite.resolve();
    assert.equal(await status, 'IDLE');
    assert.deepEqual(operations.slice(-2), [message.getBattery, message.getStatus]);
  } finally {
    batteryWrite.resolve();
    session.disconnect();
  }
});

test('an unavailable battery level is silently ignored', async () => {
  const { device } = mockPeripheral({
    respondToBattery: (requestId, notify) => notify(message.error, 'BATTERY_UNAVAILABLE', requestId),
  });
  const levels = [];
  const warnings = [];
  const session = openSession(device, {
    battery: (level) => levels.push(level),
    warning: (text) => warnings.push(text),
  });
  try {
    await session.open();
    assert.deepEqual(levels, []);
    assert.deepEqual(warnings, []);
  } finally {
    session.disconnect();
  }
});

test('battery replies require the matching ID and an integer percentage', async () => {
  let batteryRequestId;
  const { device, notify } = mockPeripheral({
    respondToBattery: (requestId) => { batteryRequestId = requestId; },
  });
  const levels = [];
  const session = openSession(device, { battery: (level) => levels.push(level) });
  try {
    await session.open();
    assert.ok(batteryRequestId);
    notify(message.battery, '99');
    assert.deepEqual(levels, []);
    notify(message.battery, '87junk', batteryRequestId);
    assert.deepEqual(levels, []);
  } finally {
    session.disconnect();
  }
});

test('a negotiated VPN switch tracks responses and changes from other controllers', async () => {
  const { device, operations, notify } = mockPeripheral({ vpnSharing: true });
  const vpnStatuses = [];
  const levels = [];
  const session = openSession(device, {
    vpnStatus: (value) => vpnStatuses.push(value),
    battery: (level) => levels.push(level),
  });
  try {
    await session.open();
    notify(message.vpnShareStatus, 'APP_REQUIRED');
    await session.setVpnSharing(true);
    notify(message.vpnShareStatus, 'WAITING_FOR_VPN');
    await session.setVpnSharing(false);
    assert.deepEqual(operations, ['encrypted read', 'subscribe', message.hello, message.getStatus,
      message.getVpnShare, message.getBattery, message.enableVpnShare, message.disableVpnShare]);
    assert.deepEqual(vpnStatuses, ['OFF', 'APP_REQUIRED', 'ON', 'WAITING_FOR_VPN', 'OFF']);
    assert.deepEqual(levels, [87]);
  } finally {
    session.disconnect();
  }
});
