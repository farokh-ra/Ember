package io.nexus.core.api

/**
 * One imported file that no publication, replica, or download has adopted yet.
 *
 * [contentId] is the lowercase SHA-256 hex digest of the bytes. [verified]
 * reports whether the core re-hashed the stored blob, which is the only check
 * available without a signed publication.
 */
public data class LocalImport(
    public val contentId: String,
    public val displayName: String,
    public val sizeBytes: Long,
    public val importedAtEpochMillis: Long,
    public val verified: Boolean,
)

/** One page of the local library listing. */
public data class LibraryPage(
    public val imports: List<LocalImport>,
    public val nextCursor: String?,
    public val total: Int,
)

/** Bytes written so far for one streaming import. */
public data class ImportProgress(
    public val bytesWritten: Long,
    public val totalBytes: Long,
) {
    /** Completion between 0 and 1, or 0 when the total is unknown. */
    public val fraction: Float
        get() =
            if (totalBytes <= 0L) {
                0f
            } else {
                (bytesWritten.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
            }
}

/**
 * A local file the shell can stream into the core.
 *
 * Implementations are platform specific (a desktop path or an Android content
 * URI) and must not read the file until [open] is called. The core receives
 * bytes only; it never learns the path.
 */
public interface ImportSource {
    /** Name shown in the library and used for the imported file. */
    public val displayName: String

    /** Exact size in bytes, or a non-positive value when it is unknown. */
    public val sizeBytes: Long

    /** Opens a one-shot reader over the whole file. */
    public fun open(): ImportReader
}

/** Sequential reader over an [ImportSource]. */
public interface ImportReader {
    /** Reads up to `buffer.size` bytes and returns the count, or 0 at end. */
    public fun read(buffer: ByteArray): Int

    /** Releases the underlying handle. */
    public fun close()
}

/** Asks the user for a local file to import. */
public fun interface ImportPicker {
    /** Returns the chosen source, or null when the user cancels. */
    public suspend fun pick(): ImportSource?
}

/** Outcome of a streaming import. */
public sealed interface ImportResult {
    /** The bytes are in the managed store and listed in the library. */
    public data class Imported(
        public val contentId: String,
        public val displayName: String,
        public val sizeBytes: Long,
        public val alreadyPresent: Boolean,
    ) : ImportResult

    /** The import failed; [detail] is short and non-sensitive. */
    public data class Failed(
        public val detail: String,
    ) : ImportResult
}

/**
 * The local library surface the UI can use without seeing native handles.
 *
 * Importing only writes to the device. Nothing is published, announced, or sent
 * to a peer, and the core keeps networking disabled in this build.
 */
public interface LibraryGateway {
    /** Reads one page of imported files, ordered by content ID. */
    public suspend fun libraryPage(
        cursor: String? = null,
        limit: Int = 50,
    ): LibraryPage

    /** Streams one local file into the managed store. */
    public suspend fun importFile(
        source: ImportSource,
        onProgress: (ImportProgress) -> Unit = {},
    ): ImportResult
}
