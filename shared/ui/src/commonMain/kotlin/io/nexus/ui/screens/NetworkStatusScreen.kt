@file:Suppress("TooManyFunctions")

package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nexus.core.api.NatReachability
import io.nexus.core.api.NetworkConnectivity
import io.nexus.core.api.NetworkDiagnosis
import io.nexus.core.api.NetworkPeer
import io.nexus.core.api.NetworkPeerState
import io.nexus.core.api.NetworkState
import io.nexus.core.api.NetworkStatus
import io.nexus.ui.components.NexusActionRow
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusKeyValue
import io.nexus.ui.components.NexusMetric
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.coreNetworkStateIcon
import io.nexus.ui.components.coreNetworkStateLabel
import io.nexus.ui.components.coreNetworkStateTone
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusBreakpoints
import io.nexus.ui.theme.NexusSpacing

/**
 * Network state, peers, and entry points read from the core.
 *
 * The screen never shows a simulated state. Both shells keep networking
 * disabled, so the reachable state is the core's own disabled status with no
 * peers and no transfer. The core also refuses topology edits while its
 * networking layer is off, so the entry-point fields stay read-only until a
 * later slice enables networking.
 */
@Composable
public fun NetworkStatusScreen(
    coreReady: Boolean,
    status: NetworkStatus?,
    diagnosis: NetworkDiagnosis?,
    peers: List<NetworkPeer>,
    peerTotal: Int,
    hasMorePeers: Boolean,
    bootstrap: List<String>,
    relays: List<String>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    commandBusy: Boolean,
    onRefresh: () -> Unit,
    onLoadMorePeers: () -> Unit,
    onAddBootstrap: (String) -> Unit,
    onRemoveBootstrap: (String) -> Unit,
    onAddRelay: (String) -> Unit,
    onRemoveRelay: (String) -> Unit,
    onReconnectPeer: (String) -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    NexusScreen(
        modifier = modifier,
        title = strings.networkTitle,
        subtitle = strings.networkSubtitle,
        onBack = onBack,
    ) {
        if (!coreReady) {
            NexusInfoBanner(
                title = strings.networkCoreUnavailableTitle,
                body = strings.networkCoreUnavailableBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            return@NexusScreen
        }
        if (status?.state == NetworkState.DISABLED) {
            NexusInfoBanner(
                title = strings.networkDisabledTitle,
                body = strings.networkDisabledNotice,
                tone = StatusTone.INFO,
                icon = NexusIcons.Lock,
            )
        }
        if (error != null) {
            NexusInfoBanner(
                title =
                    if (error == "network_command_failed" || error == "network_address_required") {
                        strings.networkCommandFailedTitle
                    } else {
                        strings.networkReadFailed
                    },
                body = networkErrorText(error, strings),
                tone = StatusTone.NEGATIVE,
                icon = NexusIcons.Warning,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            ) {
                NexusPrimaryButton(
                    text = strings.networkRetry,
                    onClick = onRefresh,
                    enabled = !loading,
                    icon = NexusIcons.Refresh,
                )
                NexusPrimaryButton(
                    text = strings.networkRemove,
                    onClick = onDismissError,
                    enabled = !loading,
                    icon = NexusIcons.Close,
                )
            }
        }
        if (loading && !loaded) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (status == null) {
            if (loaded && error == null) {
                Text(
                    text = strings.networkReadFailed,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@NexusScreen
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexusPrimaryButton(
                text = strings.networkRefresh,
                onClick = onRefresh,
                enabled = !loading,
                icon = NexusIcons.Refresh,
            )
            if (loading) {
                LinearProgressIndicator(modifier = Modifier.weight(1f))
            }
        }
        // The core refuses topology edits while its networking layer is off, so
        // the entry-point fields stay read-only instead of failing every add.
        val editable = status.state != NetworkState.DISABLED
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val expanded = maxWidth >= NexusBreakpoints.expanded
            if (expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(NexusSpacing.lg),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg),
                    ) {
                        NodeStateSection(status)
                        PathSection(status, diagnosis)
                        PeersSection(
                            peers = peers,
                            total = peerTotal,
                            hasMore = hasMorePeers,
                            loading = loading,
                            busy = commandBusy,
                            onLoadMore = onLoadMorePeers,
                            onReconnect = onReconnectPeer,
                        )
                        EntryPointSection(
                            title = strings.networkBootstrapTitle,
                            body = strings.networkBootstrapBody,
                            empty = strings.networkBootstrapEmpty,
                            hint = strings.networkBootstrapAddHint,
                            entries = bootstrap,
                            busy = commandBusy,
                            editable = editable,
                            onAdd = onAddBootstrap,
                            onRemove = onRemoveBootstrap,
                        )
                        EntryPointSection(
                            title = strings.networkRelayTitle,
                            body = strings.networkRelayBody,
                            empty = strings.networkRelayNoRelays,
                            hint = strings.networkRelayAddHint,
                            entries = relays,
                            busy = commandBusy,
                            editable = editable,
                            onAdd = onAddRelay,
                            onRemove = onRemoveRelay,
                        )
                    }
                    Column(
                        modifier = Modifier.widthIn(max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg),
                    ) {
                        CountersSection(status)
                        DiagnosticsSection()
                        NexusInfoBanner(
                            title = strings.networkSeparateTitle,
                            body = strings.networkSeparateBody,
                            tone = StatusTone.INFO,
                            icon = NexusIcons.Info,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg)) {
                    NodeStateSection(status)
                    PathSection(status, diagnosis)
                    PeersSection(
                        peers = peers,
                        total = peerTotal,
                        hasMore = hasMorePeers,
                        loading = loading,
                        busy = commandBusy,
                        onLoadMore = onLoadMorePeers,
                        onReconnect = onReconnectPeer,
                    )
                    EntryPointSection(
                        title = strings.networkBootstrapTitle,
                        body = strings.networkBootstrapBody,
                        empty = strings.networkBootstrapEmpty,
                        hint = strings.networkBootstrapAddHint,
                        entries = bootstrap,
                        busy = commandBusy,
                        editable = editable,
                        onAdd = onAddBootstrap,
                        onRemove = onRemoveBootstrap,
                    )
                    EntryPointSection(
                        title = strings.networkRelayTitle,
                        body = strings.networkRelayBody,
                        empty = strings.networkRelayNoRelays,
                        hint = strings.networkRelayAddHint,
                        entries = relays,
                        busy = commandBusy,
                        editable = editable,
                        onAdd = onAddRelay,
                        onRemove = onRemoveRelay,
                    )
                    CountersSection(status)
                    DiagnosticsSection()
                    NexusInfoBanner(
                        title = strings.networkSeparateTitle,
                        body = strings.networkSeparateBody,
                        tone = StatusTone.INFO,
                        icon = NexusIcons.Info,
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeStateSection(status: NetworkStatus) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.networkNodeState)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = coreNetworkStateLabel(status.state, strings),
                tone = coreNetworkStateTone(status.state),
                icon = coreNetworkStateIcon(status.state),
            )
            Text(
                modifier = Modifier.weight(1f),
                text = networkStateBody(status.state, strings),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            NexusMetric(
                modifier = Modifier.weight(1f),
                value = status.peerCount.toString(),
                label = strings.networkPeerCount,
                icon = NexusIcons.Globe,
            )
            NexusMetric(
                modifier = Modifier.weight(1f),
                value = status.connectionCount.toString(),
                label = strings.networkConnectionCount,
                icon = NexusIcons.Globe,
            )
        }
        NexusKeyValue(
            label = strings.networkPeerId,
            value = status.peerId.ifBlank { strings.notAvailable },
            monospace = true,
        )
        NexusKeyValue(
            label = strings.networkTransports,
            value = status.transports.joinToString(", ").ifBlank { strings.notAvailable },
        )
        NexusKeyValue(
            label = strings.networkListenAddresses,
            value = addressListText(status.listenAddresses, strings),
            monospace = true,
        )
        NexusKeyValue(
            label = strings.networkBootstrapTitle,
            value = "${status.bootstrapConfigured} / ${status.bootstrapConnected}",
        )
        NexusKeyValue(label = strings.networkDialAttempts, value = status.dialAttempts.toString())
        NexusKeyValue(label = strings.networkDialFailures, value = status.dialFailures.toString())
    }
}

@Composable
private fun PathSection(
    status: NetworkStatus,
    diagnosis: NetworkDiagnosis?,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(
            title = strings.networkPathTitle,
            subtitle = strings.networkPathBody,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = connectivityLabel(status.connectivity, strings),
                tone = connectivityTone(status.connectivity),
                icon = connectivityIcon(status.connectivity),
            )
            Text(
                modifier = Modifier.weight(1f),
                text = diagnosis?.hint ?: networkStateBody(status.state, strings),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            NexusMetric(
                modifier = Modifier.weight(1f),
                value = natLabel(status.natStatus, strings),
                label = strings.networkNatLabel,
                icon = NexusIcons.Globe,
            )
            NexusMetric(
                modifier = Modifier.weight(1f),
                value =
                    if (status.relay.fallbackEnabled) {
                        strings.networkRelayFallbackOn
                    } else {
                        strings.networkRelayFallbackOff
                    },
                label = strings.networkRelayTitle,
                icon = NexusIcons.Refresh,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            NexusMetric(
                modifier = Modifier.weight(1f),
                value = status.directConnections.toString(),
                label = strings.networkDirectConnections,
                icon = NexusIcons.Check,
            )
            NexusMetric(
                modifier = Modifier.weight(1f),
                value = status.relayedConnections.toString(),
                label = strings.networkRelayedConnections,
                icon = NexusIcons.Refresh,
            )
        }
        NexusKeyValue(
            label = strings.networkFallbackAttempts,
            value = status.fallbackAttempts.toString(),
        )
        NexusKeyValue(
            label = strings.networkFallbackSuccesses,
            value = status.fallbackSuccesses.toString(),
        )
        status.natPublicAddress?.let { address ->
            NexusKeyValue(label = strings.networkNatPublic, value = address, monospace = true)
        }
        status.lastPath?.let { path ->
            NexusKeyValue(label = strings.networkLastPath, value = path)
        }
        status.lastError?.let { error ->
            NexusKeyValue(label = strings.networkLastError, value = error, monospace = true)
        }
    }
}

@Composable
private fun PeersSection(
    peers: List<NetworkPeer>,
    total: Int,
    hasMore: Boolean,
    loading: Boolean,
    busy: Boolean,
    onLoadMore: () -> Unit,
    onReconnect: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(
            title = strings.networkPeersTitle,
            subtitle = strings.networkPeersBody,
        )
        Text(
            text = strings.networkPeerTotal(total),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (peers.isEmpty()) {
            Text(
                text = strings.networkPeersEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            peers.forEach { peer ->
                PeerRow(peer = peer, busy = busy, onReconnect = onReconnect)
            }
        }
        if (hasMore) {
            Spacer(modifier = Modifier.height(NexusSpacing.xs))
            NexusPrimaryButton(
                text = strings.networkLoadMorePeers,
                onClick = onLoadMore,
                enabled = !loading,
                icon = NexusIcons.Refresh,
            )
        }
    }
}

@Composable
private fun PeerRow(
    peer: NetworkPeer,
    busy: Boolean,
    onReconnect: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.xxs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = peerStateLabel(peer.state, strings),
                tone = peerStateTone(peer.state),
                icon = NexusIcons.Globe,
            )
            Text(
                modifier = Modifier.weight(1f),
                text = peer.peerId,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NexusPrimaryButton(
                text = strings.networkPeerReconnect,
                onClick = { onReconnect(peer.peerId) },
                enabled = !busy,
                icon = NexusIcons.Refresh,
            )
        }
        Text(
            text =
                listOfNotNull(
                    peer.direction?.let { "$it path" },
                    peer.transport,
                    peer.remoteAddress,
                    peer.path,
                    strings.networkPeerRtt + ": " + (peer.rttMillis?.let { "$it ms" } ?: strings.notAvailable),
                    strings.networkPeerLastSeen + ": " + peer.lastSeenEpochMillis,
                ).joinToString(" - "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (peer.protocols.isNotEmpty()) {
            Text(
                text = strings.networkPeerProtocols + ": " + peer.protocols.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        peer.error?.let { error ->
            Text(
                text = "${strings.networkLastError}: $error",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun EntryPointSection(
    title: String,
    body: String,
    empty: String,
    hint: String,
    entries: List<String>,
    busy: Boolean,
    editable: Boolean,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    var entry by remember { mutableStateOf("") }
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = title, subtitle = body)
        if (entries.isEmpty()) {
            Text(
                text = empty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            entries.forEach { address ->
                NexusActionRow(
                    title = address,
                    icon = NexusIcons.Trash,
                    onClick = { onRemove(address) },
                    enabled = !busy && editable,
                )
            }
        }
        if (editable) {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = entry,
                onValueChange = { entry = it },
                label = { Text(hint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd(entry) }),
            )
            NexusPrimaryButton(
                text = strings.networkAdd,
                onClick = { onAdd(entry) },
                enabled = !busy && entry.isNotBlank(),
                icon = NexusIcons.Check,
            )
        } else {
            Text(
                text = strings.networkEntryPointsReadOnly,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CountersSection(status: NetworkStatus) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.networkDhtTitle, subtitle = strings.networkDhtBody)
        NexusKeyValue(label = strings.networkDhtMode, value = status.dht.mode)
        NexusKeyValue(label = strings.networkDhtRoutingPeers, value = status.dht.routingPeers.toString())
        NexusKeyValue(label = strings.networkDhtBootstrapped, value = status.dht.bootstrapped.toString())
        NexusKeyValue(label = strings.networkRequestsServed, value = status.requestsServed.toString())
        NexusKeyValue(label = strings.networkRequestsRejected, value = status.requestsRejected.toString())
        NexusKeyValue(label = strings.networkDirectUpgrades, value = status.directUpgrades.toString())
        NexusKeyValue(label = strings.networkHolePunchFailures, value = status.holePunchFailures.toString())
    }
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.networkRelayTitle, subtitle = strings.networkRelayBody)
        NexusKeyValue(label = strings.networkRelayConfigured, value = status.relay.configured.toString())
        NexusKeyValue(label = strings.networkRelayConnected, value = status.relay.connected.toString())
        NexusKeyValue(label = strings.networkRelayReservations, value = status.relay.reservations.toString())
        NexusKeyValue(
            label = strings.networkRelayDataLimit,
            value = status.relay.dataLimitBytes?.toString() ?: strings.networkRelayLimitUnknown,
        )
        NexusKeyValue(
            label = strings.networkRelayDurationLimit,
            value = status.relay.durationLimitSeconds?.toString() ?: strings.networkRelayLimitUnknown,
        )
    }
    if (status.relayServer.enabled) {
        NexusCard(modifier = Modifier.fillMaxWidth()) {
            NexusSectionHeader(
                title = strings.networkRelayServerTitle,
                subtitle = strings.networkRelayServerBody,
            )
            NexusKeyValue(
                label = strings.networkRelayServerReservations,
                value = status.relayServer.reservations.toString(),
            )
            NexusKeyValue(
                label = strings.networkRelayServerCircuits,
                value = status.relayServer.circuits.toString(),
            )
        }
    }
}

@Composable
private fun DiagnosticsSection() {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.networkDiagnosticsTitle)
        Text(
            text = strings.networkDiagnosticsBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NexusActionRow(
            title = strings.networkExport,
            subtitle = strings.networkExportUnavailable,
            icon = NexusIcons.File,
            enabled = false,
        )
    }
}

private fun addressListText(
    addresses: List<String>,
    strings: NexusStrings,
): String = if (addresses.isEmpty()) strings.notAvailable else addresses.joinToString("\n")

private fun networkStateBody(
    state: NetworkState,
    strings: NexusStrings,
): String =
    when (state) {
        NetworkState.DISABLED -> strings.networkDisabledBody
        NetworkState.STARTING -> strings.networkConnectingBody
        NetworkState.ONLINE -> strings.networkOnlineBody
        NetworkState.DEGRADED -> strings.networkDegradedBody
        NetworkState.UNAVAILABLE -> strings.networkUnavailableBody
        NetworkState.STOPPING -> strings.networkStoppingBody
        NetworkState.UNKNOWN -> strings.networkUnknownBody
    }

private fun networkErrorText(
    code: String,
    strings: NexusStrings,
): String =
    when (code) {
        "core_unavailable" -> strings.networkCoreUnavailableBody
        "network_address_required" -> strings.networkAddressRequired
        "network_command_failed" -> strings.networkCommandFailed
        else -> strings.networkReadFailed
    }

private fun connectivityLabel(
    connectivity: NetworkConnectivity,
    strings: NexusStrings,
): String =
    when (connectivity) {
        NetworkConnectivity.DIRECT -> strings.networkConnectivityDirect
        NetworkConnectivity.RELAY -> strings.networkConnectivityRelay
        NetworkConnectivity.CONNECTING -> strings.networkConnectivityConnecting
        NetworkConnectivity.NO_PEERS -> strings.networkConnectivityNoPeers
        NetworkConnectivity.DISABLED -> strings.networkConnectivityDisabled
        NetworkConnectivity.UNKNOWN -> strings.networkUnknown
    }

private fun connectivityTone(connectivity: NetworkConnectivity): StatusTone =
    when (connectivity) {
        NetworkConnectivity.DIRECT -> StatusTone.AVAILABLE
        NetworkConnectivity.RELAY -> StatusTone.INFO
        NetworkConnectivity.CONNECTING -> StatusTone.CAUTION
        NetworkConnectivity.NO_PEERS -> StatusTone.NEUTRAL
        NetworkConnectivity.DISABLED -> StatusTone.NEUTRAL
        NetworkConnectivity.UNKNOWN -> StatusTone.NEUTRAL
    }

private fun connectivityIcon(connectivity: NetworkConnectivity) =
    when (connectivity) {
        NetworkConnectivity.DIRECT -> NexusIcons.Check
        NetworkConnectivity.RELAY -> NexusIcons.Refresh
        NetworkConnectivity.CONNECTING -> NexusIcons.Clock
        NetworkConnectivity.NO_PEERS -> NexusIcons.Search
        NetworkConnectivity.DISABLED -> NexusIcons.Lock
        NetworkConnectivity.UNKNOWN -> NexusIcons.Info
    }

private fun natLabel(
    status: NatReachability,
    strings: NexusStrings,
): String =
    when (status) {
        NatReachability.PUBLIC -> strings.networkNatPublic
        NatReachability.PRIVATE -> strings.networkNatPrivate
        NatReachability.UNKNOWN -> strings.networkNatUnknown
        NatReachability.DISABLED -> strings.networkNatDisabled
    }

private fun peerStateLabel(
    state: NetworkPeerState,
    strings: NexusStrings,
): String =
    when (state) {
        NetworkPeerState.CONNECTED -> strings.networkPathConnected
        NetworkPeerState.CONNECTING -> strings.networkPathConnecting
        NetworkPeerState.DISCONNECTED, NetworkPeerState.FAILED -> strings.networkPathUnreachable
        NetworkPeerState.UNKNOWN -> strings.networkUnknown
    }

private fun peerStateTone(state: NetworkPeerState): StatusTone =
    when (state) {
        NetworkPeerState.CONNECTED -> StatusTone.AVAILABLE
        NetworkPeerState.CONNECTING -> StatusTone.INFO
        NetworkPeerState.DISCONNECTED, NetworkPeerState.FAILED -> StatusTone.NEGATIVE
        NetworkPeerState.UNKNOWN -> StatusTone.NEUTRAL
    }
