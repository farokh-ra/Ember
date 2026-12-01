package io.nexus.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import io.nexus.core.api.NetworkState
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.NexusStrings

/** Canonical label for a simulated global network state. */
public fun networkStateLabel(
    state: PreviewNetworkState,
    strings: NexusStrings,
): String =
    when (state) {
        PreviewNetworkState.OFFLINE -> strings.networkOffline
        PreviewNetworkState.CONNECTING -> strings.networkConnecting
        PreviewNetworkState.ONLINE -> strings.networkOnline
        PreviewNetworkState.DEGRADED -> strings.networkDegraded
    }

/** Icon paired with every network state so colour is never the only signal. */
public fun networkStateIcon(state: PreviewNetworkState): ImageVector =
    when (state) {
        PreviewNetworkState.OFFLINE -> NexusIcons.Error
        PreviewNetworkState.CONNECTING -> NexusIcons.Refresh
        PreviewNetworkState.ONLINE -> NexusIcons.Check
        PreviewNetworkState.DEGRADED -> NexusIcons.Warning
    }

/** Semantic tone for a network state. */
public fun networkStateTone(state: PreviewNetworkState): StatusTone =
    when (state) {
        PreviewNetworkState.OFFLINE -> StatusTone.NEGATIVE
        PreviewNetworkState.CONNECTING -> StatusTone.INFO
        PreviewNetworkState.ONLINE -> StatusTone.AVAILABLE
        PreviewNetworkState.DEGRADED -> StatusTone.CAUTION
    }

/** Label for the core's reported network state. */
public fun coreNetworkStateLabel(
    state: NetworkState?,
    strings: NexusStrings,
): String =
    when (state) {
        NetworkState.DISABLED -> strings.networkDisabled
        NetworkState.STARTING -> strings.networkConnecting
        NetworkState.ONLINE -> strings.networkOnline
        NetworkState.DEGRADED -> strings.networkDegraded
        NetworkState.UNAVAILABLE -> strings.networkUnavailable
        NetworkState.STOPPING -> strings.networkStopping
        NetworkState.UNKNOWN, null -> strings.networkUnknown
    }

/** Icon paired with the core's network state so colour is never the only signal. */
public fun coreNetworkStateIcon(state: NetworkState?): ImageVector =
    when (state) {
        NetworkState.ONLINE -> NexusIcons.Check
        NetworkState.STARTING -> NexusIcons.Refresh
        NetworkState.DEGRADED -> NexusIcons.Warning
        NetworkState.UNAVAILABLE -> NexusIcons.Error
        NetworkState.STOPPING -> NexusIcons.Stop
        NetworkState.UNKNOWN, null -> NexusIcons.More
        NetworkState.DISABLED -> NexusIcons.Info
    }

/** Semantic tone for the core's network state. */
public fun coreNetworkStateTone(state: NetworkState?): StatusTone =
    when (state) {
        NetworkState.ONLINE -> StatusTone.AVAILABLE
        NetworkState.STARTING -> StatusTone.INFO
        NetworkState.DEGRADED -> StatusTone.CAUTION
        NetworkState.UNAVAILABLE -> StatusTone.NEGATIVE
        NetworkState.DISABLED, NetworkState.STOPPING, NetworkState.UNKNOWN, null -> StatusTone.NEUTRAL
    }

/** Label for the selected content-state preview. */
public fun previewScenarioLabel(
    scenario: PreviewScenario,
    strings: NexusStrings,
): String =
    when (scenario) {
        PreviewScenario.READY -> strings.previewReady
        PreviewScenario.LOADING -> strings.previewLoading
        PreviewScenario.EMPTY -> strings.previewEmpty
        PreviewScenario.OFFLINE -> strings.previewOffline
        PreviewScenario.ERROR -> strings.previewError
    }
