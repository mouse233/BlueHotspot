package io.github.mouse233.bluehotspot.server.tethering

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VpnHotspotTest {
    @Test
    fun `only change the requested downstream with the extra type expected by VPN Hotspot`() {
        val service = listOf(
            "/system/bin/cmd", "activity", "start-foreground-service", "--user", "current",
            "-n", "be.mygod.vpnhotspot/.TetheringService",
        )
        assertEquals(
            service + listOf("--esa", "interface.add", "wlan2"),
            RootVpnHotspotCommand.serviceRequest(RootVpnHotspotCommand.ENABLE, "wlan2"),
        )
        assertEquals(
            service + listOf("--es", "interface.remove", "wlan2"),
            RootVpnHotspotCommand.serviceRequest(RootVpnHotspotCommand.DISABLE, "wlan2"),
        )
        assertNull(RootVpnHotspotCommand.serviceRequest(RootVpnHotspotCommand.QUERY, "wlan2"))
    }

    @Test
    fun `reject unknown operations and multiple interfaces`() {
        assertFailsWith<IllegalArgumentException> {
            RootVpnHotspotCommand.serviceRequest(RootVpnHotspotCommand.ENABLE, "wlan2,usb0")
        }
        assertFailsWith<IllegalStateException> { RootVpnHotspotCommand.serviceRequest(99, "wlan2") }
    }

    @Test
    fun `read the app's per-interface marker even when the upstream is absent`() {
        val rules = "17980:\tfrom all iif wlan2 unreachable \n21000:\tfrom all iif wlan2 lookup 1017"
        assertTrue(RootVpnHotspotCommand.hasDownstream(rules, "wlan2"))
        assertFalse(RootVpnHotspotCommand.hasDownstream(rules, "wlan20"))
        assertFalse(RootVpnHotspotCommand.hasDownstream("21000: from all iif wlan2 lookup 1017", "wlan2"))
        assertFalse(RootVpnHotspotCommand.hasDownstream("17980: from all iif wlan2 lookup 1029", "wlan2"))
    }
}
