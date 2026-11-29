package io.nexus.core.api

import kotlinx.coroutines.flow.StateFlow

/** Availability of the local identity as seen by the application shell. */
public enum class IdentityAvailability {
    /** The core has no identity yet. */
    ABSENT,

    /** An identity file exists but the local secret cannot open it. */
    LOCKED,

    /** The identity is unlocked and can sign local records. */
    READY,

    /** The core is not available, so identity state is unknown. */
    UNAVAILABLE,
}

/**
 * User-facing identity state.
 *
 * [reason] is a short, non-sensitive token such as `identity_locked`. It never
 * contains a key, a path, or other private data.
 */
public data class IdentityStatus(
    public val availability: IdentityAvailability,
    public val identityId: String? = null,
    public val reason: String? = null,
    public val keyFormatVersion: Int = 1,
) {
    /** True when the identity can sign local records. */
    public val isReady: Boolean
        get() = availability == IdentityAvailability.READY

    public companion object {
        /** No identity has been created on this device. */
        public fun absent(): IdentityStatus = IdentityStatus(IdentityAvailability.ABSENT)

        /** The identity exists but the local secret could not unlock it. */
        public fun locked(reason: String? = null): IdentityStatus =
            IdentityStatus(IdentityAvailability.LOCKED, reason = reason)

        /** The identity is unlocked. */
        public fun ready(
            identityId: String,
            keyFormatVersion: Int = 1,
        ): IdentityStatus =
            IdentityStatus(
                availability = IdentityAvailability.READY,
                identityId = identityId,
                keyFormatVersion = keyFormatVersion,
            )

        /** The core is unavailable, so no identity state can be read. */
        public fun unavailable(detail: String? = null): IdentityStatus =
            IdentityStatus(IdentityAvailability.UNAVAILABLE, reason = detail)
    }
}

/** Outcome of a local identity creation request. */
public sealed interface IdentityCreationResult {
    /** The identity was created and is ready. */
    public data class Created(
        public val status: IdentityStatus,
        public val createdAtMs: Long,
    ) : IdentityCreationResult

    /** The identity was not created; [detail] is short and non-sensitive. */
    public data class Failed(
        public val detail: String,
    ) : IdentityCreationResult
}

/**
 * The identity surface the UI can use without seeing native handles.
 *
 * The platform shell owns the implementation and keeps [status] current.
 */
public interface IdentityGateway {
    /** Latest known identity state. */
    public val identityStatus: StateFlow<IdentityStatus>

    /** Re-reads the identity state from the core. */
    public suspend fun refresh(): IdentityStatus

    /**
     * Creates the local identity and, when supplied, saves the display name as
     * a local profile draft. It never publishes or announces anything.
     */
    public suspend fun create(displayName: String?): IdentityCreationResult
}
