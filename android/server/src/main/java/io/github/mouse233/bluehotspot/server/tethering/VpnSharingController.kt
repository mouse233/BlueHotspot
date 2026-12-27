package io.github.mouse233.bluehotspot.server.tethering

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import io.github.mouse233.bluehotspot.server.privilege.PrivilegeBackend
import io.github.mouse233.bluehotspot.server.privilege.PrivilegeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

internal enum class VpnShareState {
    OFF,
    ON,
    ROOT_REQUIRED,
    HOTSPOT_REQUIRED,
    APP_REQUIRED,
    FAILED,
    CLEANUP_FAILED,
}

internal class VpnSharingController(
    private val context: Context,
    private val tethering: AndroidTetheringController,
    private val privileges: PrivilegeController,
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(VpnShareState.HOTSPOT_REQUIRED)
    val state = _state.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            combine(tethering.wifiInterface, tethering.state, privileges.uiState) { _, _, _ -> Unit }
                .collectLatest {
                    // VPN Hotspot can also be switched from its own UI while the hotspot is up.
                    do {
                        refresh()
                        if (activeInterface() == null) break
                        delay(10_000)
                    } while (true)
                }
        }
    }

    suspend fun refresh() = update(RootVpnHotspotCommand.QUERY)

    suspend fun setEnabled(enabled: Boolean) =
        update(if (enabled) RootVpnHotspotCommand.ENABLE else RootVpnHotspotCommand.DISABLE)

    private fun activeInterface(): String? = tethering.wifiInterface.value?.takeIf {
        privileges.selectedBackend == PrivilegeBackend.ROOT && privileges.uiState.value.canContinue &&
            (tethering.state.value == TetheringState.Active || tethering.state.value == TetheringState.ExternalActive)
    }

    private fun unavailableState(): VpnShareState =
        if (privileges.selectedBackend != PrivilegeBackend.ROOT || !privileges.uiState.value.canContinue) {
            VpnShareState.ROOT_REQUIRED
        } else {
            VpnShareState.HOTSPOT_REQUIRED
        }

    private suspend fun update(operation: Int) = lock.withLock {
        val downstream = activeInterface()
        _state.value = when {
            downstream == null -> unavailableState()
            !hasVpnHotspot() -> VpnShareState.APP_REQUIRED
            else -> {
                val result = request(operation, downstream)
                if (activeInterface() == downstream) result else unavailableState()
            }
        }
    }

    private fun hasVpnHotspot(): Boolean = try {
        val component = requireNotNull(ComponentName.unflattenFromString(RootVpnHotspotCommand.SERVICE))
        val service = context.packageManager.getServiceInfo(component, PackageManager.ComponentInfoFlags.of(0))
        service.enabled && service.applicationInfo.enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private suspend fun request(operation: Int, downstream: String): VpnShareState {
        val code = try {
            privileges.rootBackend.vpnHotspot(operation, downstream).errorCode
        } catch (error: TimeoutCancellationException) {
            Log.w(TAG, "VPN Hotspot timed out", error)
            RootVpnHotspotCommand.FAILED
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "VPN Hotspot request failed", error)
            RootVpnHotspotCommand.FAILED
        }
        return when (code) {
            RootVpnHotspotCommand.ON -> VpnShareState.ON
            RootVpnHotspotCommand.OFF -> VpnShareState.OFF
            TetheringBackendResult.ERROR_NOT_ROOT -> VpnShareState.ROOT_REQUIRED
            else -> if (operation == RootVpnHotspotCommand.DISABLE) VpnShareState.CLEANUP_FAILED else VpnShareState.FAILED
        }
    }

    private companion object {
        const val TAG = "BlueHotspotVpnShare"
    }
}
