package io.nexus.core.api

/** Ordering the core applies to one Explore page. */
public enum class ExploreMode(
    public val wire: String,
) {
    /** Category counts for the local verified index. */
    CATEGORIES("categories"),

    /** Most recently published records first. */
    RECENT("recent"),

    /** Deterministic seed-based sample. */
    RANDOM("random"),
    ;

    public companion object {
        /** Parses a returned mode, defaulting to [RECENT]. */
        public fun fromWire(value: String?): ExploreMode = entries.firstOrNull { it.wire == value } ?: RECENT
    }
}

/** Where an Explore row came from. */
public enum class ExploreSource(
    public val wire: String,
) {
    /** The local verified index. */
    LOCAL("local"),

    /** A verified record returned by an optional index provider. */
    PROVIDER("provider"),
    ;

    public companion object {
        /** Parses a returned source, defaulting to [LOCAL]. */
        public fun fromWire(value: String?): ExploreSource = entries.firstOrNull { it.wire == value } ?: LOCAL
    }
}

/** One category and the number of local records it holds. */
public data class ExploreCategoryCount(
    public val category: PublicationCategory,
    public val count: Int,
)

/**
 * One verified record in an Explore page.
 *
 * [recordId] is a publication ID, so the existing publication details surface
 * can open it. [verified] means the signed bytes validate; it is not an
 * endorsement.
 */
public data class ExploreItem(
    public val recordId: String,
    public val contentId: String?,
    public val identityId: String,
    public val title: String,
    public val summary: String,
    public val category: PublicationCategory?,
    public val tags: List<String>,
    public val revision: Long,
    public val publishedAtEpochMillis: Long,
    public val updatedAtEpochMillis: Long,
    public val availability: PublicationAvailability,
    public val source: ExploreSource,
    public val cached: Boolean,
    public val sameContentCount: Int,
    public val verified: Boolean,
)

/** Honest description of what one Explore page covered. */
public data class ExploreCoverage(
    public val label: String,
    public val local: Boolean,
    public val cached: Boolean,
    public val distributed: Boolean,
    public val complete: Boolean,
    public val mayBeIncomplete: Boolean,
    public val providersQueried: Int,
    public val providersSucceeded: Int,
    public val providersFailed: Int,
    public val providersTimedOut: Int,
    public val providersUnsupported: Int,
    public val indexedAtEpochMillis: Long?,
    public val deadlineMillis: Long,
    public val notes: List<String>,
)

/** One page of Explore results. */
public data class ExplorePage(
    public val mode: ExploreMode,
    public val categories: List<ExploreCategoryCount>,
    public val items: List<ExploreItem>,
    /** Opaque seed; pass it back unchanged to keep random mode stable. */
    public val seed: ULong,
    public val nextCursor: String?,
    public val pageComplete: Boolean,
    public val coverage: ExploreCoverage?,
)

/**
 * The local Explore surface the UI can use without seeing native handles.
 *
 * Explore is local-only in this build: the core reads its verified index and
 * never contacts a provider, because networking stays disabled. Remote records
 * cannot appear here.
 */
public interface ExploreGateway {
    /** Runs one Explore query against the local verified index. */
    public suspend fun explore(
        mode: ExploreMode = ExploreMode.RECENT,
        category: PublicationCategory? = null,
        seed: ULong? = null,
        cursor: String? = null,
        limit: Int = 50,
    ): ExplorePage
}
