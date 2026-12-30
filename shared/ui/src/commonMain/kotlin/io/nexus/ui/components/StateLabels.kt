package io.nexus.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import io.nexus.core.api.NetworkState
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.NexusStrings

/** Label for the core's reported network state. */
public fun coreNetworkStateLabel(
    state: NetworkState?,
    strings: NexusStrings,
): String =
    when (state) {
        NetworkState.DISABLED -> strings.networkDisabled
        NetworkState.STARTING -> strings.networkConnecting
        NetworkState.ONLINE -> strings.networkOnline
        NetworkState.DEGRADED -> strings.networkListening
        NetworkState.UNAVAILABLE -> strings.networkUnavailable
        NetworkState.STOPPING -> strings.networkStopping
        NetworkState.UNKNOWN, null -> strings.networkUnknown
    }

/** Icon paired with the core's network state so colour is never the only signal. */
public fun coreNetworkStateIcon(state: NetworkState?): ImageVector =
    when (state) {
        NetworkState.ONLINE -> NexusIcons.Check
        NetworkState.STARTING -> NexusIcons.Refresh
        NetworkState.DEGRADED -> NexusIcons.Globe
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
        NetworkState.DEGRADED -> StatusTone.NEUTRAL
        NetworkState.UNAVAILABLE -> StatusTone.NEGATIVE
        NetworkState.DISABLED, NetworkState.STOPPING, NetworkState.UNKNOWN, null -> StatusTone.NEUTRAL
    }
