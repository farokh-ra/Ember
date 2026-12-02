package io.nexus.core.api

import kotlinx.coroutines.flow.Flow

/** Lifecycle of one explicit hosting replica. */
public enum class ReplicaState(
    public val wire: String,
) {
    /** Verified and currently allowed to serve. */
    ACTIVE("active"),

    /** Hosting is suspended; bytes and the record are kept. */
    PAUSED("paused"),

    /** Full verification failed; serving and advertisement stopped. */
    VERIFICATION_FAILED("verification_failed"),

    /** This device no longer hosts the content. */
    REMOVED("removed"),
    ;

    public companion object {
        /** Parses a stored or returned state, or null when the value is unknown. */
        public fun fromWire(value: String?): ReplicaState? = entries.firstOrNull { it.wire == value }
    }
}

/** Why the hosting policy currently refuses to serve. */
public enum class HostingBlockedReason(
    public val wire: String,
) {
    /** The network is metered and metered hosting is not allowed. */
    METERED_NETWORK("metered_network"),

    /** A known battery level is below the configured minimum. */
    BATTERY_LOW("battery_low"),

    /** A reason this build does not recognise. */
    OTHER("other"),
    ;

    public companion object {
        /** Parses a returned reason, mapping unknown values to [OTHER]. */
        public fun fromWire(value: String?): HostingBlockedReason? =
            when (value) {
                null -> null
                else -> entries.firstOrNull { it.wire == value } ?: OTHER
            }
    }
}

/** Persisted upload, metered-network, and battery limits. */
public data class HostingLimits(
    /** Upload cap in bytes per second; `0` means unlimited. */
    public val uploadBytesPerSecond: Long,
    public val allowMetered: Boolean,
    /** Minimum battery percentage; `0` disables the battery gate. */
    public val batteryMinPercent: Int,
)

/** The effective hosting policy plus host-reported signals. */
public data class HostingStatus(
    public val limits: HostingLimits,
    public val metered: Boolean,
    public val batteryPercent: Int?,
    /** True when the policy currently allows serving. */
    public val servingAllowed: Boolean,
    public val blockedReason: HostingBlockedReason?,
    public val limitsNotice: String,
) {
    public companion object {
        /** Conservative placeholder used when the core returned no policy map. */
        public fun unknown(): HostingStatus =
            HostingStatus(
                limits = HostingLimits(uploadBytesPerSecond = 0L, allowMetered = false, batteryMinPercent = 0),
                metered = false,
                batteryPercent = null,
                servingAllowed = false,
                blockedReason = null,
                limitsNotice = "",
            )
    }
}

/** Aggregate counts and storage for hosted replicas. */
public data class ReplicaUsage(
    public val totalCount: Int,
    public val activeCount: Int,
    public val pausedCount: Int,
    public val failedCount: Int,
    public val storageBytes: Long,
) {
    public companion object {
        /** Placeholder used when the core returned no usage map. */
        public fun empty(): ReplicaUsage =
            ReplicaUsage(totalCount = 0, activeCount = 0, pausedCount = 0, failedCount = 0, storageBytes = 0L)
    }
}

/**
 * One explicit hosting row.
 *
 * [announced] means this device advertised the content to the network; it stays
 * false until a peer is connected when the replica is published. [serving] means
 * the row is active and the hosting policy allows serving, which the core may
 * report as true even offline because the policy does not depend on the network.
 * Neither flag is a claim that a peer fetched the file.
 */
public data class ReplicaRecord(
    public val replicaId: String,
    public val contentId: String,
    public val publicationId: String?,
    public val state: ReplicaState,
    public val sourcePeer: String?,
    public val verifiedSizeBytes: Long?,
    public val lastVerifiedAtMs: Long?,
    public val lastCheckedAtMs: Long?,
    public val lastSeenAtMs: Long?,
    public val failureCount: Int,
    public val lastError: String?,
    public val announced: Boolean,
    public val serving: Boolean,
    public val attributionPreserved: Boolean,
    public val createdAtMs: Long,
    public val updatedAtMs: Long,
)

/** One page of hosted replicas plus current usage and policy. */
public data class ReplicaPage(
    public val replicas: List<ReplicaRecord>,
    public val nextCursor: String?,
    public val total: Int,
    public val usage: ReplicaUsage,
    public val hosting: HostingStatus,
)

/** Outcome of a replica command. */
public sealed interface ReplicaResult {
    /**
     * The core accepted the command.
     *
     * [replica] is present for add, pause, resume, and remove; [opId] is present
     * for add and verify, whose advertisement or verification continues in a
     * worker.
     */
    public data class Done(
        public val replica: ReplicaRecord? = null,
        public val opId: Long? = null,
        public val usage: ReplicaUsage? = null,
        public val hosting: HostingStatus? = null,
    ) : ReplicaResult

    /** The command was refused; [detail] is a short non-sensitive reason code. */
    public data class Failed(
        public val detail: String,
    ) : ReplicaResult
}

/** Outcome of reading or changing hosting limits. */
public sealed interface HostingResult {
    /** The current effective policy. */
    public data class Done(
        public val hosting: HostingStatus,
    ) : HostingResult

    /** The request was refused; [detail] is a short non-sensitive reason code. */
    public data class Failed(
        public val detail: String,
    ) : HostingResult
}

/** One core replica or hosting event. */
public sealed interface ReplicaEvent {
    /** Replica identifier this event belongs to, or null for maintenance runs. */
    public val replicaId: String?

    /** A full verification started. */
    public data class Verifying(
        override val replicaId: String,
        public val contentId: String,
    ) : ReplicaEvent

    /** Verification succeeded and advertisement was attempted. */
    public data class Active(
        override val replicaId: String,
        public val contentId: String,
        public val announced: Boolean,
        public val verified: Boolean,
        public val attributionPreserved: Boolean,
        public val errorCode: String?,
    ) : ReplicaEvent

    /** Hosting or resume verification failed. */
    public data class Failed(
        override val replicaId: String,
        public val errorCode: String?,
    ) : ReplicaEvent

    /** Hosting paused; bytes and the record are retained. */
    public data class Paused(
        override val replicaId: String,
        public val contentId: String,
    ) : ReplicaEvent

    /** A paused or failed replica verified and resumed. */
    public data class Resumed(
        override val replicaId: String,
        public val contentId: String,
    ) : ReplicaEvent

    /** Hosting stopped and the local reference was released. */
    public data class Removed(
        override val replicaId: String,
        public val contentId: String,
        public val publicationPreserved: Boolean,
        public val attributionPreserved: Boolean,
    ) : ReplicaEvent

    /** An explicit re-verification succeeded. */
    public data class Verified(
        override val replicaId: String,
        public val contentId: String,
        public val verified: Boolean,
        public val verifiedSizeBytes: Long?,
        public val state: ReplicaState?,
        public val announced: Boolean,
        public val checkedAtMs: Long?,
        public val errorCode: String?,
    ) : ReplicaEvent

    /** A full verification failed; advertisement and serving stopped. */
    public data class VerificationFailed(
        override val replicaId: String,
        public val contentId: String,
        public val errorCode: String?,
    ) : ReplicaEvent

    /** A verification or announcement operation was cancelled. */
    public data class Cancelled(
        override val replicaId: String,
        public val action: String,
    ) : ReplicaEvent

    /** A startup or periodic verification pass finished. */
    public data class MaintenanceCompleted(
        override val replicaId: String? = null,
        public val checked: Int,
        public val failed: Int,
        public val skipped: Int,
        public val cancelled: Boolean,
    ) : ReplicaEvent

    /** Hosting limits or host signals changed. */
    public data class LimitsChanged(
        override val replicaId: String? = null,
        public val hosting: HostingStatus,
    ) : ReplicaEvent
}

/**
 * The explicit hosting surface the UI can use without native handles.
 *
 * Hosting a local copy works offline: the core verifies the complete file and
 * stores the row. Advertising a replica needs a running network with a
 * connected peer, and serving it to a peer needs discovery and transfer. The
 * screen must not claim that a peer can fetch a hosted file until the core
 * reports an announcement.
 */
public interface ReplicaGateway {
    /** Replica and hosting events pushed by the core. */
    public val replicaEvents: Flow<ReplicaEvent>

    /** Reads one page of hosted replicas with usage and policy. */
    public suspend fun list(
        cursor: String? = null,
        limit: Int = 50,
        includeRemoved: Boolean = false,
    ): ReplicaPage

    /** Reads the effective hosting policy and host signals. */
    public suspend fun hosting(): HostingStatus

    /**
     * Updates supplied limits or host signals.
     *
     * Omitted fields keep their stored value. [metered] and [batteryPercent]
     * are host-reported signals and are not persisted as limits.
     */
    public suspend fun setHosting(
        uploadBytesPerSecond: Long? = null,
        allowMetered: Boolean? = null,
        batteryMinPercent: Int? = null,
        metered: Boolean? = null,
        batteryPercent: Int? = null,
    ): HostingResult

    /** Explicitly hosts a verified local copy selected by publication or content ID. */
    public suspend fun host(
        publicationId: String? = null,
        contentId: String? = null,
        sourcePeer: String? = null,
    ): ReplicaResult

    /** Suspends hosting without deleting bytes or the original record. */
    public suspend fun pauseReplica(replicaId: String): ReplicaResult

    /** Re-verifies and resumes a paused or failed replica. */
    public suspend fun resumeReplica(
        replicaId: String,
        metered: Boolean? = null,
        batteryPercent: Int? = null,
    ): ReplicaResult

    /** Stops hosting after explicit confirmation. */
    public suspend fun removeReplica(replicaId: String): ReplicaResult

    /** Starts an asynchronous full verification. */
    public suspend fun verifyReplica(replicaId: String): ReplicaResult
}
