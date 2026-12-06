package io.nexus.core.api

/** Lifecycle of one stored profile record. */
public enum class ProfileState(
    public val wire: String,
) {
    /** Saved locally and never announced. */
    DRAFT("draft"),

    /** Signed and stored, with network publication still in flight or deferred. */
    PENDING("pending"),

    /** Signed, stored, and accepted by the network. */
    PUBLISHED("published"),

    /** A verified profile cached from another identity. */
    REMOTE("remote"),
    ;

    public companion object {
        /** Parses a returned state, defaulting to [DRAFT] for unknown values. */
        public fun fromWire(value: String?): ProfileState = entries.firstOrNull { it.wire == value } ?: DRAFT
    }
}

/** How recently a cached profile was confirmed. */
public enum class ProfileFreshness(
    public val wire: String,
) {
    /** A local record or a remote record confirmed recently. */
    CURRENT("current"),

    /** A cached remote record that the network did not confirm. */
    STALE("stale"),

    /** No record or no verification attempt yet. */
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned freshness, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): ProfileFreshness = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** One retained same-revision conflict for a profile. */
public data class ProfileConflict(
    /** Revision that was observed with different bytes. */
    public val revision: Long,
    /** When this device first retained the conflicting record. */
    public val observedAtEpochMillis: Long,
)

/** Compact description of another identity that uses the same username label. */
public data class ProfileSummary(
    public val identityId: String,
    public val revision: Long,
    public val displayName: String,
    public val username: String?,
    public val state: ProfileState,
)

/**
 * One signed profile record.
 *
 * A username is a label, not a unique account. [recordVerified] means the
 * signed bytes validate; it is not an endorsement of the person.
 */
public data class ProfileRecord(
    public val identityId: String,
    public val revision: Long,
    public val displayName: String,
    public val username: String?,
    public val usernameIsLabel: Boolean,
    public val bio: String?,
    public val avatarContentId: String?,
    public val publicationRefs: List<String>,
    public val state: ProfileState,
    public val freshness: ProfileFreshness,
    public val stale: Boolean,
    public val discoverable: Boolean,
    public val signed: Boolean,
    public val recordVerified: Boolean,
    public val updatedAtEpochMillis: Long,
    public val publishedAtEpochMillis: Long?,
    public val lastCheckedAtEpochMillis: Long?,
    public val conflictCount: Int,
)

/** The local identity's stored profile plus any retained conflicts. */
public data class ProfileLocal(
    public val identityId: String,
    public val hasProfile: Boolean,
    public val profile: ProfileRecord?,
    public val conflicts: List<ProfileConflict>,
)

/**
 * The fields this slice can change.
 *
 * [displayName] is always sent. A null [username] or [bio] clears that field;
 * avatar and publication references are left untouched.
 */
public data class ProfileUpdate(
    public val displayName: String,
    public val username: String? = null,
    public val bio: String? = null,
    public val publish: Boolean = true,
    public val expectedRevision: Long? = null,
)

/** Outcome of saving and optionally announcing the local profile. */
public sealed interface ProfilePublishResult {
    /**
     * The core stored the signed record.
     *
     * [discoverable] is false for a draft and for a publish the network
     * deferred. [announcement] is the core's own word: `published`, `deferred`,
     * `draft`, or `cancelled`. [error] carries a stable code when the network
     * refused the announcement.
     */
    public data class Saved(
        public val opId: Long,
        public val revision: Long,
        public val state: ProfileState,
        public val discoverable: Boolean,
        public val announcement: String?,
        public val error: String?,
    ) : ProfilePublishResult

    /** The core rejected the update before storing a record. */
    public data class Failed(
        public val detail: String,
    ) : ProfilePublishResult
}

/** Outcome of looking another identity's profile up through the core. */
public sealed interface ProfileLookup {
    /** A verified record, possibly served from cache or stale. */
    public data class Found(
        public val profile: ProfileRecord,
        public val conflicts: List<ProfileConflict>,
        public val collisions: List<ProfileSummary>,
        public val source: String,
        public val freshness: ProfileFreshness,
        public val stale: Boolean,
        public val conflict: Boolean,
        public val usernameIsLabel: Boolean,
        public val checkedAtEpochMillis: Long,
        public val error: String?,
    ) : ProfileLookup

    /** The lookup completed but no verified record exists for this identity. */
    public data class Missing(
        public val identityId: String,
        public val checkedAtEpochMillis: Long,
    ) : ProfileLookup

    /** The lookup timed out, was cancelled, or failed before completing. */
    public data class Failed(
        public val detail: String,
    ) : ProfileLookup
}

/**
 * The signed profile surface the UI can use without native handles.
 *
 * The core owns signing, DHT keys, verification, conflict retention, and
 * freshness. The UI only sends bounded text fields and reports the outcome.
 */
public interface ProfileGateway {
    /** Reads the local identity's stored profile. */
    public suspend fun localProfile(): ProfileLocal

    /** Signs, stores, and optionally publishes the local profile. */
    public suspend fun publish(update: ProfileUpdate): ProfilePublishResult

    /** Looks another identity's profile up and verifies it. */
    public suspend fun lookupProfile(identityId: String): ProfileLookup
}
