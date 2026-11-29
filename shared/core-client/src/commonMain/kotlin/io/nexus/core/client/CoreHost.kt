package io.nexus.core.client

import io.nexus.core.api.CoreAvailability
import io.nexus.core.api.CoreStatus
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.IdentityGateway
import io.nexus.core.api.IdentityStatus
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.ImportResult
import io.nexus.core.api.ImportSource
import io.nexus.core.api.LibraryGateway
import io.nexus.core.api.LibraryPage
import io.nexus.core.api.LocalImport
import io.nexus.model.NexusEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the native core for one application process.
 *
 * Creation is explicit and fallible: a missing library, an unavailable secure
 * store, or an ABI mismatch leaves the app running with [status] reporting why
 * the core is unavailable instead of crashing the shell. The UI never sees
 * secrets or native handles.
 *
 * [bridgeFactory] is invoked once during [start] so a shell can load the
 * platform library lazily and stay usable when it is absent.
 */
@Suppress("TooManyFunctions")
public class CoreHost(
    private val bridgeFactory: () -> NativeBridge,
    private val config: NativeConfig,
    private val secretStore: LocalSecretStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : IdentityGateway,
    LibraryGateway,
    AutoCloseable {
    private val mutableStatus = MutableStateFlow(CoreStatus.unavailable())
    private val mutableIdentityStatus = MutableStateFlow(IdentityStatus.unavailable())
    private var client: NativeCoreClient? = null
    private var statusJob: Job? = null
    private var identityJob: Job? = null
    private var starting: Job? = null
    private var closed: Boolean = false

    /** Current lifecycle status; safe to collect from UI code. */
    public val status: StateFlow<CoreStatus> = mutableStatus.asStateFlow()

    /** Current identity status; safe to collect from UI code. */
    override val identityStatus: StateFlow<IdentityStatus> = mutableIdentityStatus.asStateFlow()

    /** True once the core is started and its handle is open. */
    public val isStarted: Boolean
        get() = client != null

    /**
     * Starts the core once. Repeated calls are no-ops after success.
     *
     * This function never throws: every failure is reported through [status]
     * with a short, non-sensitive reason.
     */
    public suspend fun start() {
        if (closed || starting != null) {
            return
        }
        val existing = client
        if (existing != null) {
            resume(existing)
            return
        }
        mutableStatus.value = CoreStatus(CoreAvailability.STARTING, protocolVersion = "unknown")
        val job = scope.launch { createAndStart() }
        starting = job
        try {
            job.join()
        } finally {
            starting = null
        }
    }

    /** Restarts an already created core, for example after [stop]. */
    private suspend fun resume(existing: NativeCoreClient) {
        try {
            existing.start()
        } catch (error: NexusException) {
            mutableStatus.value = CoreStatus.unavailable(describe(error))
            return
        }
        publish(existing)
        refreshIdentityStatusQuietly()
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun createAndStart() {
        val created =
            try {
                NativeCoreClient.create(bridgeFactory(), config, secretStore.loadOrCreate(), scope)
            } catch (error: Throwable) {
                // Loading a platform library raises LinkageError subclasses, not
                // Exception subclasses, and the shell must stay usable.
                mutableStatus.value = CoreStatus.unavailable(describe(error))
                null
            }
        if (created == null) {
            return
        }
        val started =
            try {
                created.start()
                true
            } catch (error: NexusException) {
                mutableStatus.value = CoreStatus.unavailable(describe(error))
                false
            }
        if (!started || closed) {
            created.close()
            return
        }
        client = created
        statusJob =
            scope.launch {
                created.events.collect { event ->
                    if (event is NexusEvent.StateChanged) {
                        publish(created)
                    }
                }
            }
        identityJob = scope.launch { collectIdentityEvents(created) }
        publish(created)
        refreshIdentityStatusQuietly()
    }

    /**
     * Invokes one stable method ID with a request envelope.
     *
     * The call runs on an IO dispatcher because the native bridge is
     * synchronous. A domain error is thrown as [NexusException.Domain].
     */
    public suspend fun invoke(
        methodId: Int,
        params: CborValue = CborValue.emptyMap(),
    ): CborValue {
        val current = checkNotNull(client) { "the core is not available" }
        return withContext(Dispatchers.IO) { current.invoke(methodId, params) }
    }

    /** Re-reads the identity state from the running core. */
    override suspend fun refresh(): IdentityStatus {
        val status =
            if (isStarted) {
                decodeIdentityStatus(invoke(IDENTITY_STATUS_METHOD_ID))
            } else {
                IdentityStatus.unavailable()
            }
        mutableIdentityStatus.value = status
        return status
    }

    /**
     * Creates the local identity.
     *
     * A supplied display name is saved only as a local profile draft. Nothing
     * is published, announced, or sent to a peer.
     */
    override suspend fun create(displayName: String?): IdentityCreationResult {
        val name = displayName?.trim()?.takeIf { it.isNotEmpty() }
        val params =
            if (name == null) {
                CborValue.emptyMap()
            } else {
                CborValue.textMap("display_name" to CborValue.Text(name))
            }
        val result =
            if (isStarted) {
                try {
                    val created = invoke(IDENTITY_CREATE_METHOD_ID, params)
                    val status = decodeIdentityStatus(created)
                    mutableIdentityStatus.value = status
                    val createdAtMs = (created.mapGet("created_at_ms") as? CborValue.Unsigned)?.value?.toLong() ?: 0L
                    IdentityCreationResult.Created(status, createdAtMs)
                } catch (error: NexusException) {
                    IdentityCreationResult.Failed(describe(error))
                }
            } else {
                IdentityCreationResult.Failed("core_unavailable")
            }
        return result
    }

    /**
     * Reads one page of imported files that no publication has adopted.
     *
     * The call never publishes, announces, or contacts a peer.
     */
    override suspend fun libraryPage(
        cursor: String?,
        limit: Int,
    ): LibraryPage {
        require(limit in 1..MAX_LIBRARY_LIMIT) { "limit must be between 1 and $MAX_LIBRARY_LIMIT" }
        val params =
            if (cursor == null) {
                CborValue.textMap("limit" to CborValue.unsigned(limit.toLong()))
            } else {
                CborValue.textMap(
                    "cursor" to CborValue.Text(cursor),
                    "limit" to CborValue.unsigned(limit.toLong()),
                )
            }
        return decodeLibraryPage(invoke(LIBRARY_LIST_METHOD_ID, params))
    }

    /**
     * Streams one local file into the managed store.
     *
     * The file is written in [NativeCoreClient.MAX_STREAM_CHUNK] pieces so the
     * caller's memory use stays bounded. A failure aborts the import, which
     * removes the temporary file, and is reported as
     * [ImportResult.Failed] instead of escaping to the UI.
     */
    @Suppress("TooGenericExceptionCaught")
    override suspend fun importFile(
        source: ImportSource,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        val current = client
        if (current == null || source.sizeBytes <= 0L || source.sizeBytes > MAX_IMPORT_BYTES) {
            return ImportResult.Failed(
                when {
                    current == null -> CORE_UNAVAILABLE
                    source.sizeBytes <= 0L -> "file_size_unknown"
                    else -> "file_too_large"
                },
            )
        }
        return withContext(Dispatchers.IO) {
            var importId: Long? = null
            try {
                val started = current.importBegin(source.displayName, source.sizeBytes)
                importId = started
                streamInto(current, started, source, onProgress)
                val summary = current.importFinish(started)
                importId = null
                ImportResult.Imported(
                    contentId = (summary.mapGet("content_id") as? CborValue.Text)?.value.orEmpty(),
                    displayName = (summary.mapGet("display_name") as? CborValue.Text)?.value ?: source.displayName,
                    sizeBytes = (summary.mapGet("size") as? CborValue.Unsigned)?.value?.toLong() ?: source.sizeBytes,
                    alreadyPresent = (summary.mapGet("already_present") as? CborValue.Bool)?.value ?: false,
                )
            } catch (error: Throwable) {
                val pending = importId
                if (pending != null) {
                    runCatching { current.importAbort(pending) }
                }
                ImportResult.Failed(describe(error))
            }
        }
    }

    private fun streamInto(
        current: NativeCoreClient,
        importId: Long,
        source: ImportSource,
        onProgress: (ImportProgress) -> Unit,
    ) {
        val buffer = ByteArray(NativeCoreClient.MAX_STREAM_CHUNK)
        val reader = source.open()
        var written = 0L
        try {
            while (true) {
                val read = reader.read(buffer)
                if (read <= 0) {
                    break
                }
                val chunk = if (read == buffer.size) buffer else buffer.copyOf(read)
                current.importWrite(importId, chunk)
                written += read.toLong()
                onProgress(ImportProgress(written, source.sizeBytes))
            }
        } finally {
            runCatching { reader.close() }
        }
        check(written == source.sizeBytes) { "file changed while it was being imported" }
    }

    private suspend fun refreshIdentityStatusQuietly() {
        try {
            refresh()
        } catch (_: NexusException) {
            mutableIdentityStatus.value = IdentityStatus.unavailable()
        }
    }

    private suspend fun collectIdentityEvents(current: NativeCoreClient) {
        current.nativeEvents.collect { event ->
            when (event.type) {
                IDENTITY_READY_EVENT -> {
                    val identityId = (event.data.mapGet("identity_id") as? CborValue.Text)?.value
                    if (identityId != null) {
                        mutableIdentityStatus.value = IdentityStatus.ready(identityId)
                    }
                }

                IDENTITY_LOCKED_EVENT -> {
                    val reason = (event.data.mapGet("reason") as? CborValue.Text)?.value
                    mutableIdentityStatus.value = IdentityStatus.locked(reason)
                }

                CORE_STATE_EVENT -> {
                    val state = (event.data.mapGet("state") as? CborValue.Text)?.value
                    if (state == "running") {
                        refreshIdentityStatusQuietly()
                    }
                }
            }
        }
    }

    /** Stops the core while keeping the process able to start it again. */
    public suspend fun stop() {
        val current = client ?: return
        current.stop()
        publish(current)
        mutableIdentityStatus.value = IdentityStatus.unavailable()
    }

    /** Releases the native handle and stops status collection. */
    override fun close() {
        if (closed) {
            return
        }
        closed = true
        starting?.cancel()
        starting = null
        statusJob?.cancel()
        statusJob = null
        identityJob?.cancel()
        identityJob = null
        client?.close()
        client = null
        mutableStatus.value = CoreStatus.unavailable()
        mutableIdentityStatus.value = IdentityStatus.unavailable()
    }

    private fun publish(current: NativeCoreClient) {
        val snapshot = current.snapshot()
        mutableStatus.value = CoreStatus.from(snapshot.state, snapshot.protocolVersion)
    }

    private fun decodeIdentityStatus(value: CborValue): IdentityStatus {
        val state = (value.mapGet("state") as? CborValue.Text)?.value
        return when (state) {
            "absent" -> {
                IdentityStatus.absent()
            }

            "locked" -> {
                IdentityStatus.locked((value.mapGet("reason") as? CborValue.Text)?.value)
            }

            "ready" -> {
                val identityId = (value.mapGet("identity_id") as? CborValue.Text)?.value
                val version =
                    (value.mapGet("key_format_version") as? CborValue.Unsigned)?.value?.toInt()
                        ?: 1
                if (identityId == null) {
                    IdentityStatus.locked("identity_unavailable")
                } else {
                    IdentityStatus.ready(identityId, version)
                }
            }

            else -> {
                IdentityStatus.locked("identity_unavailable")
            }
        }
    }

    private fun decodeLibraryPage(value: CborValue): LibraryPage {
        val entries = (value.mapGet("imports") as? CborValue.Array)?.values.orEmpty()
        val imports =
            entries.map { entry ->
                decodeLocalImport(entry) ?: throw NexusException.Decode("library entry is malformed")
            }
        val cursor = (value.mapGet("next_cursor") as? CborValue.Text)?.value
        val total = (value.mapGet("total") as? CborValue.Unsigned)?.value?.toInt() ?: imports.size
        return LibraryPage(imports = imports, nextCursor = cursor, total = total)
    }

    private fun decodeLocalImport(value: CborValue): LocalImport? {
        val contentId = (value.mapGet("content_id") as? CborValue.Text)?.value
        val displayName = (value.mapGet("display_name") as? CborValue.Text)?.value
        val size = (value.mapGet("size_bytes") as? CborValue.Unsigned)?.value?.toLong()
        if (contentId == null || displayName == null || size == null) {
            return null
        }
        return LocalImport(
            contentId = contentId,
            displayName = displayName,
            sizeBytes = size,
            importedAtEpochMillis = (value.mapGet("imported_at_ms") as? CborValue.Unsigned)?.value?.toLong() ?: 0L,
            verified = (value.mapGet("verified") as? CborValue.Bool)?.value ?: false,
        )
    }

    private fun describe(error: Throwable): String =
        when (error) {
            is NexusException.Status -> "native status ${error.status.name.lowercase()}"
            is NexusException.AbiMismatch -> "ABI mismatch: expected ${error.expected}, found ${error.actual}"
            is NexusException.Domain -> error.code
            is NexusException.Decode -> "native response could not be decoded"
            is UnsatisfiedLinkError -> "native library is not available"
            else -> error.message?.takeIf { it.isNotBlank() } ?: "core unavailable"
        }

    public companion object {
        /** `identity.create` method ID. */
        public const val IDENTITY_CREATE_METHOD_ID: Int = 0x0201

        /** `identity.status` method ID. */
        public const val IDENTITY_STATUS_METHOD_ID: Int = 0x0202

        /** `store.list_imports` method ID. */
        public const val LIBRARY_LIST_METHOD_ID: Int = 0x0405

        /** Largest page the core accepts for `store.list_imports`. */
        public const val MAX_LIBRARY_LIMIT: Int = 100

        /** Largest file the streaming import API accepts (4 GiB). */
        public const val MAX_IMPORT_BYTES: Long = 4L * 1024L * 1024L * 1024L

        private const val CORE_UNAVAILABLE: String = "core_unavailable"
        private const val IDENTITY_READY_EVENT: String = "identity.ready"
        private const val IDENTITY_LOCKED_EVENT: String = "identity.locked"
        private const val CORE_STATE_EVENT: String = "core.state"
    }
}
