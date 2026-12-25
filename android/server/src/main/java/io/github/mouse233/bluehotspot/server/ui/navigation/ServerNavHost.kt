package io.github.mouse233.bluehotspot.server.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.mouse233.bluehotspot.server.ui.AppViewModel
import io.github.mouse233.bluehotspot.server.ui.HomeScreen
import io.github.mouse233.bluehotspot.server.ui.PrivilegeSettingsScreen

@Composable
internal fun ServerNavHost(viewModel: AppViewModel) {
    val backStack = rememberNavBackStack(ServerDestination.Home)
    val tetheringState by viewModel.state.collectAsStateWithLifecycle()
    val privilegeState by viewModel.privilegeState.collectAsStateWithLifecycle()
    val connectedDevices by viewModel.connectedDevices.collectAsStateWithLifecycle()
    val vpnShareState by viewModel.vpnShareState.collectAsStateWithLifecycle()
    val vpnSharePending by viewModel.vpnSharePending.collectAsStateWithLifecycle()

    val popBackStack: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    // Scenes are translucent while they move and fade, so the window surface behind them shows
    // through. Keep a fixed, opaque themed layer behind NavDisplay so only the scenes animate.
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            onBack = popBackStack,
            transitionSpec = { ServerNavigationTransitions.forward() },
            popTransitionSpec = { ServerNavigationTransitions.backward() },
            entryProvider = { key ->
                when (val destination = key as? ServerDestination) {
                    ServerDestination.Home -> NavEntry(key) {
                        HomeScreen(
                            state = tetheringState,
                            privilegeState = privilegeState,
                            connectedDevices = connectedDevices,
                            vpnShareState = vpnShareState,
                            vpnSharePending = vpnSharePending,
                            onVpnSharingChange = viewModel::setVpnSharing,
                            onStart = viewModel::start,
                            onStop = viewModel::stop,
                            onOpenPrivilegeSettings = {
                                if (backStack.lastOrNull() != ServerDestination.PrivilegeSettings) {
                                    backStack.add(ServerDestination.PrivilegeSettings)
                                }
                            },
                        )
                    }

                    ServerDestination.PrivilegeSettings -> NavEntry(key) {
                        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshSelectedPrivilege()
                        }
                        PrivilegeSettingsScreen(
                            state = privilegeState,
                            onSelectBackend = viewModel::selectBackend,
                            onRequestAuthorization = viewModel::requestAuthorization,
                            onRefresh = viewModel::refreshPrivilege,
                            onBack = popBackStack,
                            onContinue = popBackStack,
                        )
                    }

                    null -> error("Unknown navigation destination: $key")
                }
            },
        )
    }
}
