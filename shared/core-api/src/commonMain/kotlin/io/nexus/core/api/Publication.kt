package io.nexus.core.api

/** Categories the signed publication record accepts. */
public enum class PublicationCategory(
    public val wire: String,
) {
    DOCUMENTS("documents"),
    IMAGES("images"),
    AUDIO("audio"),
    VIDEO("video"),
    SOFTWARE("software"),
    DATA("data"),
    ARCHIVES("archives"),
    OTHER("other"),
    ;

    public companion object {
        /** Parses a stored or returned category, defaulting to [OTHER]. */
        public fun fromWire(value: String?): PublicationCategory = entries.firstOrNull { it.wire == value } ?: OTHER
    }
}

/** Last observed ability to reach a publication's content. */
public enum class PublicationAvailability(
    public val wire: String,
) {
    /** No availability observation is known for this record. */
    UNKNOWN("unknown"),

    /** Verified bytes are on this device and the record is serving. */
    LOCAL("local"),

    /** At least one provider responded during the last check. */
    AVAILABLE_NOW("available_now"),

    /** A provider was seen recently but none responded now. */
    SEEN_RECENTLY("seen_recently"),

    /** The signed record is known, but no source is known right now. */
    NO_KNOWN_SOURCE("no_known_source"),

    /** Only the signed record is stored. */
    RECORD_ONLY("record_only"),
    ;

    public companion object {
        /** Parses a returned availability, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): PublicationAvailability =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Inert preview capability derived from the file name by the core. */
public data class PublicationPreview(
    public val kind: String,
    public val supported: Boolean,
    public val autoExecute: Boolean,
    public val reason: String,
)

/**
 * One locally owned signed publication.
 *
 * [signatureVerified] means the exact record bytes verify. [serving] means this
 * device is willing to serve the content. [announced] means the record was
 * actually announced to the network, which stays false while networking is
 * disabled.
 */
public data class LocalPublication(
    public val publicationId: String,
    public val contentId: String,
    public val title: String,
    public val filename: String,
    public val description: String?,
    public val category: PublicationCategory,
    public val sizeBytes: Long,
    public val tags: List<String>,
    public val revision: Long,
    public val publishedAtEpochMillis: Long,
    public val serving: Boolean,
    public val announced: Boolean,
    public val tombstoned: Boolean,
    public val availability: PublicationAvailability,
    public val signatureVerified: Boolean,
    public val preview: PublicationPreview,
)

/** One page of locally owned publications, ordered by publication ID. */
public data class PublicationPage(
    public val publications: List<LocalPublication>,
    public val nextCursor: String?,
    public val total: Int,
)

/** Metadata for publishing one already imported file. */
public data class PublishRequest(
    public val contentId: String,
    public val displayName: String,
    public val description: String = "",
    public val category: PublicationCategory = PublicationCategory.OTHER,
    public val tags: List<String> = emptyList(),
)

/** Outcome of a publication request. */
public sealed interface PublishResult {
    /** The signed record is stored locally and listed in the library. */
    public data class Published(
        public val publicationId: String,
        public val contentId: String,
        public val revision: Long,
        public val announced: Boolean,
        public val serving: Boolean,
        public val availability: PublicationAvailability,
        public val detail: String? = null,
    ) : PublishResult

    /** The publication failed; [detail] is short and non-sensitive. */
    public data class Failed(
        public val detail: String,
    ) : PublishResult
}

/** Outcome of a withdrawal request. */
public sealed interface UnpublishResult {
    /** The signed tombstone is stored and the local record is no longer serving. */
    public data class Unpublished(
        public val publicationId: String,
        public val tombstoneId: String,
        public val announced: Boolean,
        public val serving: Boolean,
        public val localBytesRetained: Boolean,
        public val detail: String? = null,
    ) : UnpublishResult

    /** The withdrawal failed; [detail] is short and non-sensitive. */
    public data class Failed(
        public val detail: String,
    ) : UnpublishResult
}

/**
 * The local publication surface the UI can use without seeing native handles.
 *
 * Publishing signs a record that binds this identity to bytes already in the
 * managed store. The record is stored locally and announced to the network only
 * while a peer is connected; without one it stays local until it is published
 * again.
 */
public interface PublicationGateway {
    /** Reads one page of locally owned publications, ordered by publication ID. */
    public suspend fun listLocal(
        cursor: String? = null,
        limit: Int = 50,
    ): PublicationPage

    /** Reads one stored publication, or null when it is not cached locally. */
    public suspend fun publication(publicationId: String): LocalPublication?

    /** Signs and stores a publication for an imported, verified content ID. */
    public suspend fun publish(request: PublishRequest): PublishResult

    /** Signs a tombstone and stops this device from serving the publication. */
    public suspend fun unpublish(publicationId: String): UnpublishResult
}
