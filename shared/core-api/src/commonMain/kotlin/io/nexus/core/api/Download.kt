package io.nexus.core.api

import kotlinx.coroutines.flow.Flow

/** Lifecycle of one resumable download record. */
public enum class DownloadState(
    public val wire: String,
) {
    /** Registered, but no chunks have been verified yet. */
    PENDING("pending"),

    /** A transfer is running. */
    DOWNLOADING("downloading"),

    /** The transfer stopped and can resume from its verified chunks. */
    PAUSED("paused"),

    /** Every chunk verified and the file moved into the local library. */
    COMPLETED("completed"),

    /** The transfer stopped with an error and can be retried. */
    FAILED("failed"),

    /** The user cancelled the transfer. */
    CANCELLED("cancelled"),
    ;

    public companion object {
        /** Parses a stored or returned state, or null when the value is unknown. */
        public fun fromWire(value: String?): DownloadState? = entries.firstOrNull { it.wire == value }
    }
}

/** Inert safety classification attached to every download record. */
public enum class DownloadSafetyCategory(
    public val wire: String,
) {
    DOCUMENT("document"),
    MEDIA("media"),
    ARCHIVE("archive"),
    EXECUTABLE("executable"),
    SCRIPT("script"),
    UNKNOWN("unknown"),
    ;

    public companion object {
        /** Parses a returned category, defaulting to [UNKNOWN]. */
        public fun fromWire(value: String?): DownloadSafetyCategory =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/**
 * What the interface must show before delegating a completed file.
 *
 * The core never executes a download. [autoExecute] is always false and
 * [preview] is always `delegated`, so opening the file stays a user action.
 */
public data class DownloadSafety(
    public val category: DownloadSafetyCategory,
    public val warn: Boolean,
    public val message: String,
    public val autoExecute: Boolean = false,
    public val preview: String = "delegated",
) {
    public companion object {
        /** A conservative placeholder for records the core predates. */
        public fun unknown(): DownloadSafety =
            DownloadSafety(
                category = DownloadSafetyCategory.UNKNOWN,
                warn = true,
                message = "This file type is not previewed. Open it only if you trust its source.",
            )
    }
}

/** One stored download row. */
public data class DownloadRecord(
    public val downloadId: String,
    public val contentId: String,
    public val displayName: String,
    public val expectedSize: Long,
    public val verifiedBytes: Long,
    public val state: DownloadState,
    public val sourcePeer: String?,
    public val lastError: String?,
    public val createdAtEpochSeconds: Long,
    public val updatedAtEpochSeconds: Long,
    public val safety: DownloadSafety,
) {
    /** Verified fraction in `0.0..1.0`, safe for an empty or unknown size. */
    public val progress: Float
        get() {
            if (expectedSize <= 0L) {
                return 0f
            }
            return (verifiedBytes.toDouble() / expectedSize.toDouble()).toFloat().coerceIn(0f, 1f)
        }
}

/** One page of stored download rows. */
public data class DownloadPage(
    public val items: List<DownloadRecord>,
    public val nextCursor: String?,
)

/** Outcome of a download command (start, pause, resume, cancel, or remove). */
public sealed interface DownloadResult {
    /** The core accepted the command; [record] is present when it returned one. */
    public data class Done(
        public val downloadId: String,
        public val record: DownloadRecord? = null,
    ) : DownloadResult

    /** The command was refused; [detail] is a short non-sensitive reason code. */
    public data class Failed(
        public val detail: String,
    ) : DownloadResult
}

/**
 * One core download event.
 *
 * Progress and terminal events are advisory: the stored rows read through
 * [DownloadGateway.list] remain the source of truth after a restart.
 */
public sealed interface DownloadEvent {
    /** Download identifier this event belongs to. */
    public val downloadId: String

    /** Metadata verified and the transfer accepted. */
    public data class Started(
        override val downloadId: String,
        public val contentId: String,
        public val totalBytes: Long,
        public val totalChunks: Int,
        public val sourcePeer: String?,
        public val sources: List<String>,
        public val publicationId: String?,
        public val displayName: String,
        public val safety: DownloadSafety,
    ) : DownloadEvent

    /** Verified progress of a running transfer. */
    public data class Progress(
        override val downloadId: String,
        public val verifiedBytes: Long,
        public val totalBytes: Long,
        public val rateBps: Long,
        public val verifiedChunks: Int,
        public val totalChunks: Int,
        public val sourcePeer: String?,
    ) : DownloadEvent

    /** A stored transfer resumed from verified chunks. */
    public data class Resumed(
        override val downloadId: String,
        public val contentId: String,
        public val verifiedBytes: Long,
        public val totalBytes: Long,
        public val totalChunks: Int,
        public val displayName: String,
        public val safety: DownloadSafety,
    ) : DownloadEvent

    /** The transfer stopped and kept its verified chunks. */
    public data class Paused(
        override val downloadId: String,
        public val verifiedBytes: Long,
        public val reason: String,
    ) : DownloadEvent

    /** Final verification passed and the file moved into the library. */
    public data class Completed(
        override val downloadId: String,
        public val contentId: String,
        public val sizeBytes: Long,
        public val displayName: String,
        public val safety: DownloadSafety,
    ) : DownloadEvent

    /** Terminal failure; [code] is a stable reason code. */
    public data class Failed(
        override val downloadId: String,
        public val code: String,
        public val message: String?,
        public val verifiedBytes: Long,
    ) : DownloadEvent

    /** The user cancelled the transfer. */
    public data class Cancelled(
        override val downloadId: String,
        public val partialKept: Boolean,
    ) : DownloadEvent

    /** An incomplete row was removed. */
    public data class Removed(
        override val downloadId: String,
        public val removed: Boolean,
    ) : DownloadEvent
}

/**
 * The download surface the UI can use without seeing native handles.
 *
 * `start` and `resume` require a running network and at least one connected
 * source peer. Both shells keep networking disabled in this build, so a
 * command can be accepted by this interface and still fail in the core with
 * `network_unavailable`.
 */
public interface DownloadGateway {
    /** Download events pushed by the core. */
    public val events: Flow<DownloadEvent>

    /** Reads one page of stored download rows. */
    public suspend fun list(
        state: DownloadState? = null,
        cursor: String? = null,
        limit: Int = 50,
    ): DownloadPage

    /** Starts a transfer from a publication or content ID using known peers. */
    public suspend fun start(
        publicationId: String? = null,
        contentId: String? = null,
        sources: List<String> = emptyList(),
        downloadId: String? = null,
    ): DownloadResult

    /** Resumes a paused or failed transfer, optionally with new sources. */
    public suspend fun resume(
        downloadId: String,
        publicationId: String? = null,
        contentId: String? = null,
        sources: List<String> = emptyList(),
    ): DownloadResult

    /** Asks a running transfer to stop and keep its verified chunks. */
    public suspend fun pause(downloadId: String): DownloadResult

    /** Stops a transfer, deleting the partial file unless [keepPartial]. */
    public suspend fun cancel(
        downloadId: String,
        keepPartial: Boolean = false,
    ): DownloadResult

    /** Removes an incomplete row and its partial bytes. */
    public suspend fun remove(downloadId: String): DownloadResult
}
