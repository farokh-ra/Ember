package io.nexus.core.api

import kotlinx.coroutines.flow.Flow

/** Lifecycle state the core reports for its networking layer. */
public enum class NetworkState(
    public val wire: String,
) {
    /** Networking is disabled by configuration. */
    DISABLED("disabled"),

    /** The core is loading its peer key or starting listeners. */
    STARTING("starting"),

    /** At least one peer is connected. */
    ONLINE("online"),

    /** Listeners are active but no peer is connected, or peers are failing. */
    DEGRADED("degraded"),

    /** No listener or usable path is available. */
    UNAVAILABLE("unavailable"),

    /** The node is shutting down. */
    STOPPING("stopping"),

    /** The core reported a state this client does not understand. */
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned state, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): NetworkState = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Compact path classification the core derives from observed connections. */
public enum class NetworkConnectivity(
    public val wire: String,
) {
    /** At least one established connection uses a direct path. */
    DIRECT("direct"),

    /** Established connections use a community relay. */
    RELAY("relay"),

    /** The core is still looking for a path. */
    CONNECTING("connecting"),

    /** No established connection exists. */
    NO_PEERS("no_peers"),

    /** Networking is disabled. */
    DISABLED("disabled"),

    /** The core reported a classification this client does not understand. */
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned classification, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): NetworkConnectivity = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Estimated NAT reachability. Never treated as confirmed reachability. */
public enum class NatReachability(
    public val wire: String,
) {
    /** A remote probe confirmed a public address. */
    PUBLIC("public"),

    /** Probes indicate the node is behind NAT. */
    PRIVATE("private"),

    /** No probe result is available. */
    UNKNOWN("unknown"),

    /** Networking is disabled. */
    DISABLED("disabled"),
    ;

    public companion object {
        /** Parses a returned status, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): NatReachability = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Connection state of one observed peer. */
public enum class NetworkPeerState(
    public val wire: String,
) {
    /** A dial is in progress. */
    CONNECTING("connecting"),

    /** At least one authenticated connection is established. */
    CONNECTED("connected"),

    /** The peer disconnected and may be retried. */
    DISCONNECTED("disconnected"),

    /** The last attempt failed. */
    FAILED("failed"),

    /** The core reported a state this client does not understand. */
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned state, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): NetworkPeerState = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Push events the core emits while its networking layer runs. */
public sealed interface NetworkEvent {
    /**
     * The aggregate state changed.
     *
     * [peerCount] and [transports] are the core's snapshot at the moment of the
     * change; use [NetworkGateway.status] for the full counters. [reason] is a
     * short, redacted explanation when the core has one.
     */
    public data class StateChanged(
        public val state: NetworkState,
        public val peerCount: Int,
        public val transports: List<String>,
        public val reason: String?,
    ) : NetworkEvent

    /**
     * One peer connection event.
     *
     * The core also updates its peer table, so the UI should re-read the table
     * instead of reconstructing it from individual events. Path fields describe
     * observed transport metadata only; they are not a reachability promise.
     */
    public data class PeerEvent(
        public val peerId: String,
        public val event: String,
        public val direction: String?,
        public val transport: String?,
        public val path: String?,
        public val relayPeerId: String?,
        public val reason: String?,
    ) : NetworkEvent
}

/** Kademlia role and counters reported with the network status. */
public data class NetworkDht(
    /** `client`, `server`, or `disabled`. */
    public val mode: String,
    /** Peers currently present in the local routing table. */
    public val routingPeers: Int,
    /** True once at least one bootstrap query succeeded. */
    public val bootstrapped: Boolean,
    public val queriesStarted: Long,
    public val queriesFailed: Long,
    public val recordsAccepted: Long,
    public val recordsRejected: Long,
    public val providersAccepted: Long,
    public val providersRejected: Long,
    public val publishSuccesses: Long,
    public val publishFailures: Long,
)

/** Relay client state and negotiated limits. */
public data class NetworkRelay(
    /** True when reservations and circuits are enabled. */
    public val clientEnabled: Boolean,
    /** True when a failed direct dial falls back to a relay. */
    public val fallbackEnabled: Boolean,
    /** Configured community relays. */
    public val configured: Int,
    /** Configured relays with an active connection. */
    public val connected: Int,
    /** Active relay reservations. */
    public val reservations: Int,
    /** Reservation requests denied or timed out since start. */
    public val reservationFailures: Long,
    /** Relayed circuits established since start. */
    public val circuitsEstablished: Long,
    /** Negotiated reservation data cap, when the relay advertises one. */
    public val dataLimitBytes: Long?,
    /** Negotiated reservation duration cap, when the relay advertises one. */
    public val durationLimitSeconds: Long?,
)

/** Relay server counters, populated only when this node serves as a relay. */
public data class NetworkRelayServer(
    public val enabled: Boolean,
    public val reservations: Int,
    public val circuits: Int,
    public val circuitsAccepted: Long,
    public val circuitsClosed: Long,
    public val denied: Long,
    /** Per-circuit byte cap advertised by this node, when enabled. */
    public val maxCircuitBytes: Long?,
    /** Per-circuit duration cap advertised by this node, when enabled. */
    public val maxCircuitDurationSeconds: Long?,
)

/**
 * Aggregate network state reported by `network.status`.
 *
 * Counters are observations from this process. A public NAT status and a
 * confirmed address do not mean a peer can reach this node right now, and
 * [PeerId] is a transport identifier, never an identity or authority.
 */
public data class NetworkStatus(
    public val state: NetworkState,
    public val connectivity: NetworkConnectivity,
    /** This node's transport peer ID, or blank while disabled. */
    public val peerId: String,
    /** Enabled transports in preference order. */
    public val transports: List<String>,
    /** Local addresses that accepted a listener. */
    public val listenAddresses: List<String>,
    /** Addresses a remote peer observed, not confirmed reachable. */
    public val observedAddresses: List<String>,
    /** Addresses confirmed by an external address event. */
    public val confirmedAddresses: List<String>,
    public val peerCount: Int,
    public val connectionCount: Int,
    public val bootstrapConfigured: Int,
    public val bootstrapConnected: Int,
    public val dialAttempts: Long,
    public val dialFailures: Long,
    public val requestsServed: Long,
    public val requestsRejected: Long,
    public val dht: NetworkDht,
    public val natStatus: NatReachability,
    /** Address a remote probe confirmed, when public. */
    public val natPublicAddress: String?,
    public val natProbes: Long,
    public val relay: NetworkRelay,
    public val fallbackAttempts: Long,
    public val fallbackSuccesses: Long,
    public val directConnections: Int,
    public val relayedConnections: Int,
    public val directUpgrades: Long,
    public val holePunchFailures: Long,
    public val relayServer: NetworkRelayServer,
    /** Most recent successful path: `direct` or `relay`. */
    public val lastPath: String?,
    /** Stable code for the most recent failure, already redacted by the core. */
    public val lastError: String?,
)

/**
 * Compact diagnosis reported by `network.connectivity`.
 *
 * [hint] is the core's own plain-language explanation for the current
 * classification. It describes observations only and never promises that a
 * transfer or lookup will succeed.
 */
public data class NetworkDiagnosis(
    public val connectivity: NetworkConnectivity,
    public val state: NetworkState,
    public val natStatus: NatReachability,
    public val natPublicAddress: String?,
    public val relayFallbackEnabled: Boolean,
    public val relaysConfigured: Int,
    public val relaysConnected: Int,
    public val relayReservations: Int,
    public val relayReservationFailures: Long,
    public val relayCircuitsEstablished: Long,
    public val relayDataLimitBytes: Long?,
    public val relayDurationLimitSeconds: Long?,
    public val directConnections: Int,
    public val relayedConnections: Int,
    public val fallbackAttempts: Long,
    public val fallbackSuccesses: Long,
    public val directUpgrades: Long,
    public val holePunchFailures: Long,
    public val lastPath: String?,
    public val lastError: String?,
    public val hint: String,
)

/** One observed peer, with the core's bounded and redacted fields. */
public data class NetworkPeer(
    public val peerId: String,
    public val state: NetworkPeerState,
    /** `inbound` or `outbound` for the active connection. */
    public val direction: String?,
    /** `quic` or `tcp` for the active connection. */
    public val transport: String?,
    public val remoteAddress: String?,
    /** Unix milliseconds of the last connection or disconnection. */
    public val lastSeenEpochMillis: Long,
    /** Latest ping round-trip in milliseconds. */
    public val rttMillis: Long?,
    public val protocols: List<String>,
    public val agentVersion: String?,
    public val connections: Int,
    /** Preferred data path: `direct` or `relay`. */
    public val path: String?,
    public val relayPeerId: String?,
    /** Stable failure code, already redacted by the core. */
    public val error: String?,
)

/** One page of observed peers. */
public data class NetworkPeerPage(
    public val peers: List<NetworkPeer>,
    /** Opaque cursor for the next page, or null at the end. */
    public val nextCursor: String?,
    /** Number of peers the core observed for this request. */
    public val total: Int,
)

/** Accepted asynchronous network operation. */
public data class NetworkOperation(
    public val opId: Long,
    public val accepted: Boolean,
)

/**
 * Network state and settings the UI can read without native handles.
 *
 * Every method reads the core's own observations. Bootstrap entries and relays
 * are entry points the operator chose; they are not identity, content, or
 * availability authorities. State changes and peer connections are pushed
 * through [networkEvents], so the UI can react without polling.
 */
public interface NetworkGateway {
    /** State and peer events pushed by the core while networking runs. */
    public val networkEvents: Flow<NetworkEvent>

    /** Reads the aggregate network status. */
    public suspend fun status(): NetworkStatus

    /** Reads the compact connectivity diagnosis, including the core's hint. */
    public suspend fun diagnose(): NetworkDiagnosis

    /** Reads one page of observed peers, ordered by peer ID. */
    public suspend fun peers(
        cursor: String? = null,
        limit: Int = 64,
    ): NetworkPeerPage

    /** Reads the configured bootstrap entries. */
    public suspend fun bootstrap(): List<String>

    /** Adds one bootstrap entry and returns the updated list. */
    public suspend fun addBootstrap(multiaddr: String): List<String>

    /** Removes one bootstrap entry and returns the updated list. */
    public suspend fun removeBootstrap(multiaddr: String): List<String>

    /** Reads the configured community relays. */
    public suspend fun relays(): List<String>

    /** Adds one community relay and returns the updated list. */
    public suspend fun addRelay(multiaddr: String): List<String>

    /** Removes one community relay and returns the updated list. */
    public suspend fun removeRelay(multiaddr: String): List<String>

    /** Asks the core to redial one peer, or every configured peer when null. */
    public suspend fun reconnect(peerId: String? = null): NetworkOperation
}
