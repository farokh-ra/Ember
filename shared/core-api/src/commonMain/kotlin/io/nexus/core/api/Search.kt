package io.nexus.core.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Record kinds a search can return. */
public enum class SearchKind(
    public val wire: String,
) {
    /** A published signed profile. */
    PROFILE("profile"),

    /** A published signed publication. */
    PUBLICATION("publication"),
    ;

    public companion object {
        /** Parses a returned kind, or null when the value is unknown. */
        public fun fromWire(value: String?): SearchKind? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Explainable result ordering.
 *
 * The core has no popularity or engagement signal, so ordering is limited to
 * relevance, recency, and locally observed availability.
 */
public enum class SearchSort(
    public val wire: String,
) {
    /** Full-text relevance, then recency. */
    RELEVANCE("relevance"),

    /** Publication or record recency. */
    RECENCY("recency"),

    /** Locally observed availability, then recency. */
    AVAILABILITY("availability"),
    ;

    public companion object {
        /** Parses a returned order, defaulting to [RELEVANCE]. */
        public fun fromWire(value: String?): SearchSort = entries.firstOrNull { it.wire == value } ?: RELEVANCE
    }
}

/** Where a search row was observed. */
public enum class SearchSource(
    public val wire: String,
) {
    /** The local verified index. */
    LOCAL("local"),

    /** A verified record returned by an optional index provider. */
    PROVIDER("provider"),
    ;

    public companion object {
        /** Parses a returned source, defaulting to [LOCAL]. */
        public fun fromWire(value: String?): SearchSource = entries.firstOrNull { it.wire == value } ?: LOCAL
    }
}

/** One visible conflict attached to a search row. */
public data class SearchConflict(
    /** Stable machine code such as `revision_conflict`. */
    public val code: String,
    /** Bounded plain-text explanation. */
    public val detail: String,
)

/**
 * One deduplicated search result.
 *
 * [recordId] is a profile or publication ID depending on [kind]. [verified]
 * means the signed bytes validate; it is not an endorsement. [rank] is the
 * core's explainable ordering value and has no absolute meaning.
 */
public data class SearchItem(
    public val kind: SearchKind,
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
    public val source: SearchSource,
    public val cached: Boolean,
    public val rank: Long,
    public val conflicts: List<SearchConflict>,
    public val sameContentCount: Int,
    public val verified: Boolean,
)

/** Terminal state of one optional index provider. */
public data class SearchProviderCoverage(
    /** Stable peer identifier, never an identity or authority. */
    public val providerId: String,
    /** Stable state name such as `ok`, `timeout`, or `unsupported`. */
    public val state: String,
    /** Verified records accepted from this provider. */
    public val records: Int,
    /** Optional redacted detail such as `invalid_signature`. */
    public val detail: String?,
)

/** Honest description of what one search response covered. */
public data class SearchCoverage(
    /** Stable label; `local_only` is never presented as network coverage. */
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
    public val providers: List<SearchProviderCoverage>,
)

/**
 * One validated search request.
 *
 * The core tokenizes and validates the text, so an empty or control-character
 * query is refused rather than silently rewritten.
 */
public data class SearchRequest(
    public val query: String,
    public val kind: SearchKind? = null,
    public val category: PublicationCategory? = null,
    public val tags: List<String> = emptyList(),
    public val sort: SearchSort = SearchSort.RELEVANCE,
)

/** One page of search results plus coverage. */
public data class SearchPage(
    /** Operation ID the core assigned to this search. */
    public val opId: Long,
    /** Stable hash of the normalized query. */
    public val queryHash: String,
    public val generation: Long,
    public val sort: SearchSort,
    public val indexedAtEpochMillis: Long?,
    public val deadlineMillis: Long,
    public val items: List<SearchItem>,
    public val totalMatches: Int,
    public val nextCursor: String?,
    public val pageComplete: Boolean,
    /** True when optional providers are still being queried. */
    public val providersPending: Boolean,
    public val candidateLimitReached: Boolean,
    public val coverage: SearchCoverage?,
)

/** Outcome of requesting cancellation of one search operation. */
public enum class SearchCancelOutcome(
    public val wire: String,
) {
    /** Cancellation was requested before the operation finished. */
    REQUESTED("requested"),

    /** The operation had already finished; nothing changed. */
    ALREADY_TERMINAL("already_terminal"),

    /** The core does not know this operation ID. */
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned outcome, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): SearchCancelOutcome = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Result of asking the core to cancel one search operation. */
public data class SearchCancelResult(
    public val opId: Long,
    public val outcome: SearchCancelOutcome,
    /** True only when further results from this operation were stopped. */
    public val cancelled: Boolean,
)

/**
 * Conflict metadata the core attached to one already-returned row.
 *
 * Provider merges can add conflicts to a record the first page already
 * returned, so the update is keyed by kind and record ID rather than by row
 * position.
 */
public data class SearchConflictUpdate(
    public val kind: SearchKind,
    public val recordId: String,
    public val conflicts: List<SearchConflict>,
)

/**
 * Progress events the core emits while a distributed search runs.
 *
 * The first page is always local and returns before any provider work starts.
 * Every provider that answers with verified records produces one
 * [SearchEvent.ResultPage]; the operation then ends with exactly one
 * [SearchEvent.Completed], including when there was no provider work at all.
 */
public sealed interface SearchEvent {
    /** Operation ID the core assigned to the search. */
    public val opId: Long

    /** Stable hash of the normalized query this event belongs to. */
    public val queryHash: String

    /**
     * New verified rows from one optional index provider.
     *
     * [coverage] is the core's coverage snapshot after this provider answered;
     * [items] contains only rows the local page did not already return.
     */
    public data class ResultPage(
        override val opId: Long,
        override val queryHash: String,
        public val providerId: String,
        public val items: List<SearchItem>,
        public val conflicts: List<SearchConflictUpdate>,
        public val coverage: SearchCoverage?,
    ) : SearchEvent

    /**
     * Terminal event for one search operation.
     *
     * [coverage] is final and includes every provider that was queried.
     * Counters are the core's own accounting for diagnostics; the UI should
     * describe them as observed, not as a complete network census.
     */
    public data class Completed(
        override val opId: Long,
        override val queryHash: String,
        public val coverage: SearchCoverage?,
        public val newResults: Int,
        public val rejectedRecords: Int,
        public val ignoredRecords: Int,
        public val conflictCount: Int,
        public val cancelled: Boolean,
        public val elapsedMillis: Long,
    ) : SearchEvent
}

/**
 * The verified search surface the UI can use without native handles.
 *
 * Local results come from the verified index and are returned before any
 * provider work starts. Optional providers are contacted only while the core
 * reports its network `online`; without a connected peer `distributed` stays
 * false and no remote record can appear. When providers are contacted their
 * verified additions stream through [searchEvents], ending with one completion
 * event and a final coverage snapshot.
 */
public interface SearchGateway {
    /**
     * Provider additions and the terminal completion event for active searches.
     *
     * Gateways that do not stream events keep the default empty flow.
     */
    public val searchEvents: Flow<SearchEvent> get() = emptyFlow()

    /**
     * Runs one search. Pass the returned cursor back unchanged to read the next
     * page of the same query.
     */
    public suspend fun search(
        request: SearchRequest,
        cursor: String? = null,
        limit: Int = 20,
    ): SearchPage

    /** Requests cancellation of one search operation. */
    public suspend fun cancel(opId: Long): SearchCancelResult
}
