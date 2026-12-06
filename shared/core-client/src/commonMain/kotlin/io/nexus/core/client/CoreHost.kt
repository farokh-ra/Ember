package io.nexus.core.client

import io.nexus.core.api.CoreAvailability
import io.nexus.core.api.CoreStatus
import io.nexus.core.api.DownloadEvent
import io.nexus.core.api.DownloadGateway
import io.nexus.core.api.DownloadPage
import io.nexus.core.api.DownloadRecord
import io.nexus.core.api.DownloadResult
import io.nexus.core.api.DownloadSafety
import io.nexus.core.api.DownloadSafetyCategory
import io.nexus.core.api.DownloadState
import io.nexus.core.api.ExploreCategoryCount
import io.nexus.core.api.ExploreCoverage
import io.nexus.core.api.ExploreGateway
import io.nexus.core.api.ExploreItem
import io.nexus.core.api.ExploreMode
import io.nexus.core.api.ExplorePage
import io.nexus.core.api.ExploreSource
import io.nexus.core.api.HostingBlockedReason
import io.nexus.core.api.HostingLimits
import io.nexus.core.api.HostingResult
import io.nexus.core.api.HostingStatus
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.IdentityGateway
import io.nexus.core.api.IdentityStatus
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.ImportResult
import io.nexus.core.api.ImportSource
import io.nexus.core.api.LibraryGateway
import io.nexus.core.api.LibraryPage
import io.nexus.core.api.LocalImport
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.NatReachability
import io.nexus.core.api.NetworkConnectivity
import io.nexus.core.api.NetworkDht
import io.nexus.core.api.NetworkDiagnosis
import io.nexus.core.api.NetworkEvent
import io.nexus.core.api.NetworkGateway
import io.nexus.core.api.NetworkOperation
import io.nexus.core.api.NetworkPeer
import io.nexus.core.api.NetworkPeerPage
import io.nexus.core.api.NetworkPeerState
import io.nexus.core.api.NetworkRelay
import io.nexus.core.api.NetworkRelayServer
import io.nexus.core.api.NetworkState
import io.nexus.core.api.NetworkStatus
import io.nexus.core.api.ProfileConflict
import io.nexus.core.api.ProfileFreshness
import io.nexus.core.api.ProfileGateway
import io.nexus.core.api.ProfileLocal
import io.nexus.core.api.ProfileLookup
import io.nexus.core.api.ProfilePublishResult
import io.nexus.core.api.ProfileRecord
import io.nexus.core.api.ProfileState
import io.nexus.core.api.ProfileSummary
import io.nexus.core.api.ProfileUpdate
import io.nexus.core.api.PublicationAvailability
import io.nexus.core.api.PublicationCategory
import io.nexus.core.api.PublicationGateway
import io.nexus.core.api.PublicationLookup
import io.nexus.core.api.PublicationPage
import io.nexus.core.api.PublicationPreview
import io.nexus.core.api.PublicationProvider
import io.nexus.core.api.PublishRequest
import io.nexus.core.api.PublishResult
import io.nexus.core.api.ReplicaEvent
import io.nexus.core.api.ReplicaGateway
import io.nexus.core.api.ReplicaPage
import io.nexus.core.api.ReplicaRecord
import io.nexus.core.api.ReplicaResult
import io.nexus.core.api.ReplicaState
import io.nexus.core.api.ReplicaUsage
import io.nexus.core.api.SearchCancelOutcome
import io.nexus.core.api.SearchCancelResult
import io.nexus.core.api.SearchConflict
import io.nexus.core.api.SearchConflictUpdate
import io.nexus.core.api.SearchCoverage
import io.nexus.core.api.SearchEvent
import io.nexus.core.api.SearchGateway
import io.nexus.core.api.SearchItem
import io.nexus.core.api.SearchKind
import io.nexus.core.api.SearchPage
import io.nexus.core.api.SearchProviderCoverage
import io.nexus.core.api.SearchRequest
import io.nexus.core.api.SearchSort
import io.nexus.core.api.SearchSource
import io.nexus.core.api.UnpublishResult
import io.nexus.model.NexusEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
@Suppress("TooManyFunctions", "LargeClass")
public class CoreHost(
    private val bridgeFactory: () -> NativeBridge,
    private val config: NativeConfig,
    private val secretStore: LocalSecretStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : IdentityGateway,
    ProfileGateway,
    LibraryGateway,
    PublicationGateway,
    ExploreGateway,
    DownloadGateway,
    ReplicaGateway,
    SearchGateway,
    NetworkGateway,
    AutoCloseable {
    private val mutableStatus = MutableStateFlow(CoreStatus.unavailable())
    private val mutableIdentityStatus = MutableStateFlow(IdentityStatus.unavailable())
    private val mutableDownloadEvents =
        MutableSharedFlow<DownloadEvent>(extraBufferCapacity = DOWNLOAD_EVENT_BUFFER)
    private val mutableReplicaEvents =
        MutableSharedFlow<ReplicaEvent>(extraBufferCapacity = REPLICA_EVENT_BUFFER)
    private val mutableNetworkEvents =
        MutableSharedFlow<NetworkEvent>(extraBufferCapacity = NETWORK_EVENT_BUFFER)
    private val mutableSearchEvents =
        MutableSharedFlow<SearchEvent>(extraBufferCapacity = SEARCH_EVENT_BUFFER)
    private var client: NativeCoreClient? = null
    private var statusJob: Job? = null
    private var identityJob: Job? = null
    private var downloadJob: Job? = null
    private var replicaJob: Job? = null
    private var networkJob: Job? = null
    private var searchJob: Job? = null
    private var starting: Job? = null
    private var closed: Boolean = false

    /** Download events pushed by the core. */
    override val events: Flow<DownloadEvent> = mutableDownloadEvents.asSharedFlow()

    /** Replica and hosting events pushed by the core. */
    override val replicaEvents: Flow<ReplicaEvent> = mutableReplicaEvents.asSharedFlow()

    /** Network state and peer events pushed by the core. */
    override val networkEvents: Flow<NetworkEvent> = mutableNetworkEvents.asSharedFlow()

    /** Provider additions and completion events for active searches. */
    override val searchEvents: Flow<SearchEvent> = mutableSearchEvents.asSharedFlow()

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
        downloadJob = scope.launch { collectDownloadEvents(created) }
        replicaJob = scope.launch { collectReplicaEvents(created) }
        networkJob = scope.launch { collectNetworkEvents(created) }
        searchJob = scope.launch { collectSearchEvents(created) }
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
     * Reads the local identity's stored signed profile.
     *
     * The core rejects the call when no identity is ready. The returned record
     * is already verified; conflicts are retained for review, never merged.
     */
    override suspend fun localProfile(): ProfileLocal {
        val value = invoke(PROFILE_GET_LOCAL_METHOD_ID)
        val identityId = value.text("identity_id") ?: throw NexusException.Decode("profile response is malformed")
        val profile = (value.mapGet("profile") as? CborValue.Map)?.let(::decodeProfileRecord)
        return ProfileLocal(
            identityId = identityId,
            hasProfile = value.boolean("has_profile") ?: (profile != null),
            profile = profile,
            conflicts = decodeProfileConflicts(value.mapGet("conflicts")),
        )
    }

    /**
     * Signs, stores, and optionally publishes the local profile.
     *
     * The core stores the record before any network work starts. The terminal
     * event only reports whether the announcement succeeded; a deferred
     * announcement still leaves a valid local record.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun publish(update: ProfileUpdate): ProfilePublishResult {
        val current = client ?: return ProfilePublishResult.Failed(CORE_UNAVAILABLE)
        val params =
            mutableListOf<Pair<String, CborValue>>(
                "display_name" to CborValue.Text(update.displayName.trim()),
                "username" to nullableText(update.username),
                "bio" to nullableText(update.bio),
                "publish" to CborValue.Bool(update.publish),
            )
        update.expectedRevision?.let { revision ->
            params += "expected_revision" to CborValue.Unsigned(revision.toULong())
        }
        return try {
            publishAwaiting(current, params)
        } catch (error: NexusException) {
            ProfilePublishResult.Failed(describe(error))
        } catch (error: IllegalStateException) {
            ProfilePublishResult.Failed(CORE_UNAVAILABLE)
        }
    }

    private suspend fun publishAwaiting(
        current: NativeCoreClient,
        params: List<Pair<String, CborValue>>,
    ): ProfilePublishResult {
        val accepted = invoke(PROFILE_PUBLISH_METHOD_ID, paramMap(params))
        val opId = accepted.unsigned("op_id") ?: return ProfilePublishResult.Failed("malformed_response")
        val revision = accepted.unsigned("revision") ?: 0L
        val acceptedState = ProfileState.fromWire(accepted.text("state"))
        val event =
            withTimeoutOrNull(PROFILE_EVENT_TIMEOUT_MS) {
                current.nativeEvents.first { candidate ->
                    candidate.opId == opId && candidate.type in PROFILE_PUBLISH_TERMINAL_EVENTS
                }
            }
        return if (event == null) {
            ProfilePublishResult.Saved(
                opId = opId,
                revision = revision,
                state = acceptedState,
                discoverable = false,
                announcement = "timeout",
                error = "timeout",
            )
        } else {
            profilePublishOutcome(event, opId, revision, acceptedState)
        }
    }

    /**
     * Looks another identity's profile up and verifies it.
     *
     * The core answers from cache or the DHT and emits exactly one terminal
     * event. A missing record is [ProfileLookup.Missing], not an error.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun lookupProfile(identityId: String): ProfileLookup {
        val current = client ?: return ProfileLookup.Failed(CORE_UNAVAILABLE)
        return try {
            lookupProfileAwaiting(current, identityId)
        } catch (error: NexusException) {
            ProfileLookup.Failed(describe(error))
        } catch (error: IllegalStateException) {
            ProfileLookup.Failed(CORE_UNAVAILABLE)
        }
    }

    private suspend fun lookupProfileAwaiting(
        current: NativeCoreClient,
        identityId: String,
    ): ProfileLookup {
        val accepted =
            invoke(
                PROFILE_LOOKUP_METHOD_ID,
                CborValue.textMap("identity_id" to CborValue.Text(identityId)),
            )
        val opId = accepted.unsigned("op_id") ?: return ProfileLookup.Failed("malformed_response")
        val event =
            withTimeoutOrNull(PROFILE_LOOKUP_TIMEOUT_MS) {
                current.nativeEvents.first { candidate ->
                    candidate.opId == opId && candidate.type in PROFILE_LOOKUP_TERMINAL_EVENTS
                }
            }
        return if (event == null) {
            ProfileLookup.Failed("lookup_timeout")
        } else {
            when (event.type) {
                PROFILE_LOOKUP_CANCELLED_EVENT -> ProfileLookup.Failed("lookup_cancelled")
                PROFILE_LOOKUP_FAILED_EVENT -> ProfileLookup.Failed(event.data.errorCode() ?: "lookup_failed")
                else -> decodeProfileLookup(event.data)
            }
        }
    }

    private fun profilePublishOutcome(
        event: NativeEvent,
        opId: Long,
        revision: Long,
        acceptedState: ProfileState,
    ): ProfilePublishResult {
        if (event.type == PROFILE_PUBLISH_CANCELLED_EVENT) {
            return ProfilePublishResult.Saved(
                opId = opId,
                revision = event.data.unsigned("revision") ?: revision,
                state = ProfileState.PENDING,
                discoverable = false,
                announcement = "cancelled",
                error = null,
            )
        }
        val data = event.data
        val state = ProfileState.fromWire(data.text("state") ?: acceptedState.wire)
        return ProfilePublishResult.Saved(
            opId = opId,
            revision = data.unsigned("revision") ?: revision,
            state = state,
            discoverable = data.boolean("discoverable") ?: (state == ProfileState.PUBLISHED),
            announcement = data.text("announcement") ?: if (event.type == PROFILE_DRAFT_SAVED_EVENT) "draft" else null,
            error = data.errorCode(),
        )
    }

    private fun decodeProfileLookup(data: CborValue): ProfileLookup {
        val identityId = data.text("identity_id") ?: return ProfileLookup.Failed("malformed_response")
        val checkedAt = data.unsigned("checked_at_ms") ?: 0L
        val record = (data.mapGet("record") as? CborValue.Map)?.let(::decodeProfileRecord)
        return if (record == null) {
            if (data.boolean("found") == true) {
                ProfileLookup.Failed("malformed_response")
            } else {
                ProfileLookup.Missing(identityId = identityId, checkedAtEpochMillis = checkedAt)
            }
        } else {
            ProfileLookup.Found(
                profile = record,
                conflicts = decodeProfileConflicts(data.mapGet("conflicts")),
                collisions = decodeProfileCollisions(data.mapGet("username_collisions")),
                source = data.text("source") ?: "network",
                freshness = ProfileFreshness.fromWire(data.text("freshness") ?: record.freshness.wire),
                stale = data.boolean("stale") ?: record.stale,
                conflict = data.boolean("conflict") ?: false,
                usernameIsLabel = data.boolean("username_is_label") ?: true,
                checkedAtEpochMillis = checkedAt,
                error = data.errorCode(),
            )
        }
    }

    private fun decodeProfileRecord(value: CborValue): ProfileRecord? {
        val identityId = value.text("identity_id")
        val displayName = value.text("display_name")
        if (identityId == null || displayName == null) {
            return null
        }
        return ProfileRecord(
            identityId = identityId,
            revision = value.unsigned("revision") ?: 0L,
            displayName = displayName,
            username = value.text("username"),
            usernameIsLabel = value.boolean("username_is_label") ?: true,
            bio = value.text("bio"),
            avatarContentId = value.text("avatar_content_id"),
            publicationRefs =
                (value.mapGet("publication_refs") as? CborValue.Array)
                    ?.values
                    .orEmpty()
                    .mapNotNull { reference -> reference.asText() },
            state = ProfileState.fromWire(value.text("state")),
            freshness = ProfileFreshness.fromWire(value.text("freshness")),
            stale = value.boolean("stale") ?: false,
            discoverable = value.boolean("discoverable") ?: false,
            signed = value.boolean("signed") ?: false,
            recordVerified = value.boolean("record_verified") ?: false,
            updatedAtEpochMillis = value.unsigned("updated_at_ms") ?: 0L,
            publishedAtEpochMillis = value.unsigned("published_at"),
            lastCheckedAtEpochMillis = value.unsigned("last_checked_at"),
            conflictCount = value.count("conflict_count"),
        )
    }

    private fun decodeProfileConflicts(value: CborValue?): List<ProfileConflict> =
        (value as? CborValue.Array)
            ?.values
            .orEmpty()
            .mapNotNull { entry ->
                val revision = entry.unsigned("revision") ?: return@mapNotNull null
                ProfileConflict(
                    revision = revision,
                    observedAtEpochMillis = entry.unsigned("observed_at") ?: 0L,
                )
            }

    private fun decodeProfileCollisions(value: CborValue?): List<ProfileSummary> =
        (value as? CborValue.Array)
            ?.values
            .orEmpty()
            .mapNotNull { entry ->
                val identityId = entry.text("identity_id") ?: return@mapNotNull null
                val displayName = entry.text("display_name") ?: return@mapNotNull null
                ProfileSummary(
                    identityId = identityId,
                    revision = entry.unsigned("revision") ?: 0L,
                    displayName = displayName,
                    username = entry.text("username"),
                    state = ProfileState.fromWire(entry.text("state")),
                )
            }

    private fun nullableText(value: String?): CborValue {
        val text = value?.trim()?.takeIf { it.isNotEmpty() }
        return if (text == null) CborValue.Null else CborValue.Text(text)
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

    /**
     * Reads one page of locally owned publications.
     *
     * The list is local metadata only. It does not imply that any peer can see
     * or fetch the publication.
     */
    override suspend fun listLocal(
        cursor: String?,
        limit: Int,
    ): PublicationPage {
        require(limit in 1..MAX_PUBLICATION_LIMIT) { "limit must be between 1 and $MAX_PUBLICATION_LIMIT" }
        val params =
            if (cursor == null) {
                CborValue.textMap("limit" to CborValue.unsigned(limit.toLong()))
            } else {
                CborValue.textMap(
                    "cursor" to CborValue.Text(cursor),
                    "limit" to CborValue.unsigned(limit.toLong()),
                )
            }
        return decodePublicationPage(invoke(PUBLICATION_LIST_METHOD_ID, params))
    }

    /**
     * Runs one local Explore query.
     *
     * The core reads its verified local index. It does not contact a provider
     * or a peer.
     */
    override suspend fun explore(
        mode: ExploreMode,
        category: PublicationCategory?,
        seed: ULong?,
        cursor: String?,
        limit: Int,
    ): ExplorePage {
        require(limit in 1..MAX_EXPLORE_LIMIT) { "limit must be between 1 and $MAX_EXPLORE_LIMIT" }
        val params =
            mutableListOf<Pair<String, CborValue>>(
                "mode" to CborValue.Text(mode.wire),
                "limit" to CborValue.unsigned(limit.toLong()),
            )
        if (category != null) {
            params += "category" to CborValue.Text(category.wire)
        }
        if (seed != null) {
            params += "seed" to CborValue.Unsigned(seed)
        }
        if (cursor != null) {
            params += "cursor" to CborValue.Text(cursor)
        }
        return decodeExplorePage(
            invoke(
                EXPLORE_METHOD_ID,
                CborValue.Map(params.map { (key, value) -> CborValue.Text(key) to value }),
            ),
        )
    }

    /**
     * Runs one verified search.
     *
     * The first page is local. Optional index providers are queried only while
     * the core reports its network `online`, so without a connected peer every
     * returned row comes from the local verified index.
     */
    override suspend fun search(
        request: SearchRequest,
        cursor: String?,
        limit: Int,
    ): SearchPage {
        require(limit in 1..MAX_SEARCH_LIMIT) { "limit must be between 1 and $MAX_SEARCH_LIMIT" }
        val params =
            mutableListOf<Pair<String, CborValue>>(
                "query" to CborValue.Text(request.query),
                "sort" to CborValue.Text(request.sort.wire),
                "limit" to CborValue.unsigned(limit.toLong()),
            )
        val kind = request.kind
        if (kind != null) {
            params += "kind" to CborValue.Text(kind.wire)
        }
        val category = request.category
        if (category != null) {
            params += "category" to CborValue.Text(category.wire)
        }
        if (request.tags.isNotEmpty()) {
            params += "tags" to CborValue.Array(request.tags.map { tag -> CborValue.Text(tag) })
        }
        if (cursor != null) {
            params += "cursor" to CborValue.Text(cursor)
        }
        return decodeSearchPage(invoke(SEARCH_QUERY_METHOD_ID, paramMap(params)))
    }

    /** Requests cancellation of one running search operation. */
    override suspend fun cancel(opId: Long): SearchCancelResult {
        val value =
            invoke(
                SEARCH_CANCEL_METHOD_ID,
                paramMap(mutableListOf("op_id" to CborValue.Unsigned(opId.toULong()))),
            )
        return SearchCancelResult(
            opId = value.unsigned("op_id") ?: opId,
            outcome = SearchCancelOutcome.fromWire(value.text("outcome")),
            cancelled = value.boolean("cancelled") ?: false,
        )
    }

    /**
     * Reads the core's aggregate network status.
     *
     * The values are observations from this process. A public NAT status and a
     * confirmed address are not a promise that a peer can reach this node now.
     */
    override suspend fun status(): NetworkStatus = decodeNetworkStatus(invoke(NETWORK_STATUS_METHOD_ID))

    /** Reads the compact connectivity diagnosis, including the core's hint. */
    override suspend fun diagnose(): NetworkDiagnosis = decodeNetworkDiagnosis(invoke(NETWORK_CONNECTIVITY_METHOD_ID))

    /** Reads one page of observed peers, ordered by peer ID. */
    override suspend fun peers(
        cursor: String?,
        limit: Int,
    ): NetworkPeerPage {
        require(limit in 1..MAX_NETWORK_PEER_LIMIT) {
            "limit must be between 1 and $MAX_NETWORK_PEER_LIMIT"
        }
        val params = mutableListOf<Pair<String, CborValue>>("limit" to CborValue.unsigned(limit.toLong()))
        if (cursor != null) {
            params += "cursor" to CborValue.Text(cursor)
        }
        return decodeNetworkPeerPage(invoke(NETWORK_PEERS_METHOD_ID, paramMap(params)))
    }

    /** Reads the configured bootstrap entries. */
    override suspend fun bootstrap(): List<String> = invoke(NETWORK_BOOTSTRAP_LIST_METHOD_ID).stringList("bootstrap")

    /** Adds one bootstrap entry and returns the updated list. */
    override suspend fun addBootstrap(multiaddr: String): List<String> =
        networkMultiaddrCommand(NETWORK_BOOTSTRAP_ADD_METHOD_ID, multiaddr, "bootstrap")

    /** Removes one bootstrap entry and returns the updated list. */
    override suspend fun removeBootstrap(multiaddr: String): List<String> =
        networkMultiaddrCommand(NETWORK_BOOTSTRAP_REMOVE_METHOD_ID, multiaddr, "bootstrap")

    /** Reads the configured community relays. */
    override suspend fun relays(): List<String> = invoke(NETWORK_RELAY_LIST_METHOD_ID).stringList("relays")

    /** Adds one community relay and returns the updated list. */
    override suspend fun addRelay(multiaddr: String): List<String> =
        networkMultiaddrCommand(NETWORK_RELAY_ADD_METHOD_ID, multiaddr, "relays")

    /** Removes one community relay and returns the updated list. */
    override suspend fun removeRelay(multiaddr: String): List<String> =
        networkMultiaddrCommand(NETWORK_RELAY_REMOVE_METHOD_ID, multiaddr, "relays")

    /** Asks the core to redial one peer, or every configured peer when null. */
    override suspend fun reconnect(peerId: String?): NetworkOperation {
        val params = mutableListOf<Pair<String, CborValue>>()
        if (peerId != null) {
            require(peerId.isNotEmpty() && peerId.length <= MAX_NETWORK_PEER_ID) {
                "peer_id is out of bounds"
            }
            params += "peer_id" to CborValue.Text(peerId)
        }
        val value = invoke(NETWORK_RECONNECT_METHOD_ID, paramMap(params))
        return NetworkOperation(
            opId = value.unsigned("op_id") ?: 0L,
            accepted = value.boolean("accepted") ?: false,
        )
    }

    private suspend fun networkMultiaddrCommand(
        methodId: Int,
        multiaddr: String,
        key: String,
    ): List<String> {
        require(multiaddr.isNotEmpty() && multiaddr.length <= MAX_NETWORK_MULTIADDR) {
            "multiaddr is out of bounds"
        }
        val value =
            invoke(methodId, paramMap(mutableListOf("multiaddr" to CborValue.Text(multiaddr))))
        return value.stringList(key)
    }

    /**
     * Reads one page of stored download rows.
     *
     * A row is local metadata plus verified-prefix progress. Reading the list
     * never contacts a peer.
     */
    override suspend fun list(
        state: DownloadState?,
        cursor: String?,
        limit: Int,
    ): DownloadPage {
        require(limit in 1..MAX_DOWNLOAD_LIMIT) { "limit must be between 1 and $MAX_DOWNLOAD_LIMIT" }
        val params =
            mutableListOf<Pair<String, CborValue>>(
                "limit" to CborValue.unsigned(limit.toLong()),
            )
        if (state != null) {
            params += "state" to CborValue.Text(state.wire)
        }
        if (cursor != null) {
            val offset = cursor.toULongOrNull() ?: throw IllegalArgumentException("cursor must be a page offset")
            params += "cursor" to CborValue.Unsigned(offset)
        }
        return decodeDownloadPage(invoke(DOWNLOAD_LIST_METHOD_ID, paramMap(params)))
    }

    /**
     * Starts a download from a publication or content ID.
     *
     * The core requires a running network and at least one already-connected
     * source. Without one it returns `network_unavailable` without creating a
     * row.
     */
    override suspend fun start(
        publicationId: String?,
        contentId: String?,
        sources: List<String>,
        downloadId: String?,
    ): DownloadResult {
        val params = downloadSelectorParams(publicationId, contentId, sources)
        if (downloadId != null) {
            params += "download_id" to CborValue.Text(downloadId)
        }
        return downloadCommand(DOWNLOAD_START_METHOD_ID, params)
    }

    /** Resumes a stored transfer, optionally with different sources. */
    override suspend fun resume(
        downloadId: String,
        publicationId: String?,
        contentId: String?,
        sources: List<String>,
    ): DownloadResult {
        val params = downloadSelectorParams(publicationId, contentId, sources)
        params.add(0, "download_id" to CborValue.Text(downloadId))
        return downloadCommand(DOWNLOAD_RESUME_METHOD_ID, params)
    }

    /** Asks a running transfer to stop and keep its verified chunks. */
    override suspend fun pause(downloadId: String): DownloadResult =
        downloadCommand(
            DOWNLOAD_PAUSE_METHOD_ID,
            mutableListOf("download_id" to CborValue.Text(downloadId)),
        )

    /** Stops a transfer, deleting its partial file unless [keepPartial]. */
    override suspend fun cancel(
        downloadId: String,
        keepPartial: Boolean,
    ): DownloadResult =
        downloadCommand(
            DOWNLOAD_CANCEL_METHOD_ID,
            mutableListOf(
                "download_id" to CborValue.Text(downloadId),
                "keep_partial" to CborValue.Bool(keepPartial),
            ),
        )

    /** Removes an incomplete row and its partial bytes. */
    override suspend fun remove(downloadId: String): DownloadResult =
        downloadCommand(
            DOWNLOAD_REMOVE_METHOD_ID,
            mutableListOf(
                "download_id" to CborValue.Text(downloadId),
                "confirmation" to CborValue.Bool(true),
            ),
        )

    /**
     * Reads one page of explicitly hosted replicas with usage and policy.
     *
     * Reading the list is local: it never contacts a peer.
     */
    override suspend fun list(
        cursor: String?,
        limit: Int,
        includeRemoved: Boolean,
    ): ReplicaPage {
        require(limit in 1..MAX_REPLICA_LIMIT) { "limit must be between 1 and $MAX_REPLICA_LIMIT" }
        val params = mutableListOf<Pair<String, CborValue>>("limit" to CborValue.unsigned(limit.toLong()))
        if (cursor != null) {
            params += "cursor" to CborValue.Text(cursor)
        }
        if (includeRemoved) {
            params += "include_removed" to CborValue.Bool(true)
        }
        return decodeReplicaPage(invoke(REPLICA_LIST_METHOD_ID, paramMap(params)))
    }

    /** Reads the effective hosting policy and host-reported signals. */
    override suspend fun hosting(): HostingStatus =
        decodeHostingStatus(invoke(HOSTING_LIMITS_GET_METHOD_ID))
            ?: throw NexusException.Decode("hosting policy is malformed")

    /**
     * Updates supplied hosting limits or host signals.
     *
     * Omitted fields keep their stored value. Signals are not persisted; they
     * describe the current device state and are accepted for completeness.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun setHosting(
        uploadBytesPerSecond: Long?,
        allowMetered: Boolean?,
        batteryMinPercent: Int?,
        metered: Boolean?,
        batteryPercent: Int?,
    ): HostingResult {
        val params = mutableListOf<Pair<String, CborValue>>()
        if (uploadBytesPerSecond != null) {
            params += "upload_bytes_per_second" to CborValue.unsigned(uploadBytesPerSecond)
        }
        if (allowMetered != null) {
            params += "allow_metered" to CborValue.Bool(allowMetered)
        }
        if (batteryMinPercent != null) {
            params += "battery_min_percent" to CborValue.unsigned(batteryMinPercent.toLong())
        }
        if (metered != null) {
            params += "metered" to CborValue.Bool(metered)
        }
        if (batteryPercent != null) {
            params += "battery_percent" to CborValue.unsigned(batteryPercent.toLong())
        }
        return try {
            val status =
                decodeHostingStatus(invoke(HOSTING_LIMITS_SET_METHOD_ID, paramMap(params)))
                    ?: throw NexusException.Decode("hosting policy is malformed")
            HostingResult.Done(status)
        } catch (error: NexusException) {
            HostingResult.Failed(describe(error))
        } catch (error: IllegalStateException) {
            HostingResult.Failed(CORE_UNAVAILABLE)
        }
    }

    /**
     * Explicitly hosts a verified local copy.
     *
     * The core verifies the complete local file and manifest before the row
     * becomes active. Without a connected peer it stays unannounced.
     */
    override suspend fun host(
        publicationId: String?,
        contentId: String?,
        sourcePeer: String?,
    ): ReplicaResult {
        val params = mutableListOf<Pair<String, CborValue>>("confirmation" to CborValue.Bool(true))
        if (publicationId != null) {
            params += "publication_id" to CborValue.Text(publicationId)
        }
        if (contentId != null) {
            params += "content_id" to CborValue.Text(contentId)
        }
        if (sourcePeer != null) {
            params += "source_peer" to CborValue.Text(sourcePeer)
        }
        return replicaCommand(REPLICA_ADD_METHOD_ID, params)
    }

    /** Suspends hosting without deleting bytes or the original record. */
    override suspend fun pauseReplica(replicaId: String): ReplicaResult =
        replicaCommand(
            REPLICA_PAUSE_METHOD_ID,
            mutableListOf("replica_id" to CborValue.Text(replicaId)),
        )

    /** Re-verifies and resumes a paused or failed replica. */
    override suspend fun resumeReplica(
        replicaId: String,
        metered: Boolean?,
        batteryPercent: Int?,
    ): ReplicaResult {
        val params = mutableListOf<Pair<String, CborValue>>("replica_id" to CborValue.Text(replicaId))
        if (metered != null) {
            params += "metered" to CborValue.Bool(metered)
        }
        if (batteryPercent != null) {
            params += "battery_percent" to CborValue.Unsigned(batteryPercent.toULong())
        }
        return replicaCommand(REPLICA_RESUME_METHOD_ID, params)
    }

    /** Stops hosting after explicit confirmation. */
    override suspend fun removeReplica(replicaId: String): ReplicaResult =
        replicaCommand(
            REPLICA_REMOVE_METHOD_ID,
            mutableListOf(
                "replica_id" to CborValue.Text(replicaId),
                "confirmation" to CborValue.Bool(true),
            ),
        )

    /** Starts an asynchronous full re-verification. */
    override suspend fun verifyReplica(replicaId: String): ReplicaResult =
        replicaCommand(
            REPLICA_VERIFY_METHOD_ID,
            mutableListOf("replica_id" to CborValue.Text(replicaId)),
        )

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun replicaCommand(
        methodId: Int,
        params: List<Pair<String, CborValue>>,
    ): ReplicaResult =
        try {
            decodeReplicaResult(invoke(methodId, paramMap(params)))
        } catch (error: NexusException) {
            ReplicaResult.Failed(describe(error))
        } catch (error: IllegalStateException) {
            ReplicaResult.Failed(CORE_UNAVAILABLE)
        }

    private fun paramMap(params: List<Pair<String, CborValue>>): CborValue.Map =
        CborValue.Map(params.map { (key, value) -> CborValue.Text(key) to value })

    private fun downloadSelectorParams(
        publicationId: String?,
        contentId: String?,
        sources: List<String>,
    ): MutableList<Pair<String, CborValue>> {
        val params = mutableListOf<Pair<String, CborValue>>()
        if (publicationId != null) {
            params += "publication_id" to CborValue.Text(publicationId)
        }
        if (contentId != null) {
            params += "content_id" to CborValue.Text(contentId)
        }
        if (sources.isNotEmpty()) {
            params += "sources" to CborValue.Array(sources.map { CborValue.Text(it) })
        }
        return params
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun downloadCommand(
        methodId: Int,
        params: List<Pair<String, CborValue>>,
    ): DownloadResult =
        try {
            val value = invoke(methodId, paramMap(params))
            DownloadResult.Done(
                downloadId = value.text("download_id").orEmpty(),
                record = decodeDownloadRecord(value),
            )
        } catch (error: NexusException) {
            DownloadResult.Failed(describe(error))
        } catch (error: IllegalStateException) {
            DownloadResult.Failed(CORE_UNAVAILABLE)
        }

    /** Reads one stored publication, or null when the core does not know it. */
    override suspend fun publication(publicationId: String): LocalPublication? {
        if (!isStarted) {
            return null
        }
        val params = CborValue.textMap("publication_id" to CborValue.Text(publicationId))
        return try {
            val value = invoke(PUBLICATION_GET_METHOD_ID, params)
            val found = (value.mapGet("found") as? CborValue.Bool)?.value ?: false
            if (found) decodePublication(value.mapGet("publication")) else null
        } catch (error: NexusException.Domain) {
            if (error.code == NOT_FOUND) null else throw error
        }
    }

    /**
     * Looks one publication up through the network.
     *
     * The core answers from its cache or the DHT and emits one terminal event.
     * A missing record is reported as [PublicationLookup.Missing], not an error.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun lookup(publicationId: String): PublicationLookup {
        val current = client ?: return PublicationLookup.Failed(CORE_UNAVAILABLE)
        return try {
            val accepted =
                invoke(
                    PUBLICATION_LOOKUP_METHOD_ID,
                    CborValue.textMap("publication_id" to CborValue.Text(publicationId)),
                )
            val opId = accepted.unsigned("op_id")
            if (opId == null) {
                PublicationLookup.Failed("malformed_response")
            } else {
                awaitLookup(current, opId)
            }
        } catch (error: NexusException) {
            PublicationLookup.Failed(describe(error))
        } catch (error: IllegalStateException) {
            PublicationLookup.Failed(CORE_UNAVAILABLE)
        }
    }

    private suspend fun awaitLookup(
        current: NativeCoreClient,
        opId: Long,
    ): PublicationLookup {
        val event =
            withTimeoutOrNull(PUBLICATION_LOOKUP_TIMEOUT_MS) {
                current.nativeEvents.first { candidate ->
                    candidate.opId == opId &&
                        candidate.type in LOOKUP_TERMINAL_EVENTS
                }
            }
        return if (event == null) PublicationLookup.Failed("lookup_timeout") else lookupOutcome(event)
    }

    private fun lookupOutcome(event: NativeEvent): PublicationLookup =
        when (event.type) {
            LOOKUP_CANCELLED_EVENT -> PublicationLookup.Failed("lookup_cancelled")
            LOOKUP_FAILED_EVENT -> PublicationLookup.Failed(event.data.errorCode() ?: "lookup_failed")
            else -> foundLookup(event.data)
        }

    private fun foundLookup(data: CborValue): PublicationLookup {
        if (data.boolean("found") != true) {
            return PublicationLookup.Missing(data.errorCode())
        }
        val record = decodePublication(data.mapGet("record"))
        return if (record == null) {
            PublicationLookup.Failed("malformed_response")
        } else {
            PublicationLookup.Found(
                publication = record,
                providers = decodeProviders(data.mapGet("providers")),
                source = data.text("source") ?: "network",
                stale = data.boolean("stale") ?: false,
                conflict = data.boolean("conflict") ?: false,
            )
        }
    }

    private fun decodeProviders(value: CborValue?): List<PublicationProvider> =
        (value as? CborValue.Array)
            ?.values
            .orEmpty()
            .mapNotNull { entry ->
                val peerId = entry.text("peer_id") ?: return@mapNotNull null
                val addresses =
                    (entry.mapGet("addresses") as? CborValue.Array)
                        ?.values
                        .orEmpty()
                        .mapNotNull { it.asText() }
                PublicationProvider(peerId = peerId, addresses = addresses)
            }

    /**
     * Signs and stores a publication for an already imported content ID.
     *
     * The core stores the record and starts serving locally before it tries the
     * network. The terminal event is awaited only to report whether the record
     * was announced; without a connected peer it reports `announced = false`.
     */
    @Suppress("TooGenericExceptionCaught", "ReturnCount")
    override suspend fun publish(request: PublishRequest): PublishResult {
        val current = client ?: return PublishResult.Failed(CORE_UNAVAILABLE)
        val tags =
            CborValue.Array(request.tags.map { tag -> CborValue.Text(tag) })
        val params =
            CborValue.textMap(
                "content_id" to CborValue.Text(request.contentId),
                "display_filename" to CborValue.Text(request.displayName),
                "description" to CborValue.Text(request.description),
                "category" to CborValue.Text(request.category.wire),
                "tags" to tags,
            )
        return try {
            val created = invoke(PUBLICATION_CREATE_METHOD_ID, params)
            val publicationId = created.text("publication_id") ?: return PublishResult.Failed("malformed_response")
            val contentId = created.text("content_id") ?: request.contentId
            val revision = created.unsigned("revision") ?: 1L
            val opId = created.unsigned("op_id")
            val event =
                opId?.let { id ->
                    withTimeoutOrNull(PUBLICATION_EVENT_TIMEOUT_MS) {
                        current.nativeEvents.first { it.opId == id && it.type == PUBLISHED_EVENT }
                    }
                }
            PublishResult.Published(
                publicationId = publicationId,
                contentId = contentId,
                revision = revision,
                announced = event?.data?.boolean("announced") ?: false,
                serving = event?.data?.boolean("serving") ?: true,
                availability = PublicationAvailability.fromWire(event?.data?.text("availability") ?: "local"),
                detail = event?.data?.errorCode(),
            )
        } catch (error: NexusException) {
            PublishResult.Failed(describe(error))
        }
    }

    /**
     * Signs a tombstone and stops local serving.
     *
     * Local bytes are retained. The terminal event is awaited only to report
     * whether the withdrawal was announced; without a connected peer it is not.
     */
    @Suppress("TooGenericExceptionCaught")
    override suspend fun unpublish(publicationId: String): UnpublishResult {
        val current = client ?: return UnpublishResult.Failed(CORE_UNAVAILABLE)
        val params =
            CborValue.textMap(
                "publication_id" to CborValue.Text(publicationId),
                "confirmation" to CborValue.Bool(true),
            )
        return try {
            val accepted = invoke(PUBLICATION_UNPUBLISH_METHOD_ID, params)
            val tombstoneId = accepted.text("tombstone_id") ?: "$publicationId:1"
            val opId = accepted.unsigned("op_id")
            val event =
                opId?.let { id ->
                    withTimeoutOrNull(PUBLICATION_EVENT_TIMEOUT_MS) {
                        current.nativeEvents.first { it.opId == id && it.type == UNPUBLISHED_EVENT }
                    }
                }
            UnpublishResult.Unpublished(
                publicationId = publicationId,
                tombstoneId = event?.data?.text("tombstone_id") ?: tombstoneId,
                announced = event?.data?.boolean("tombstone_announced") ?: false,
                serving = event?.data?.boolean("serving") ?: false,
                localBytesRetained = event?.data?.boolean("local_bytes_retained") ?: true,
                detail = event?.data?.errorCode(),
            )
        } catch (error: NexusException) {
            UnpublishResult.Failed(describe(error))
        }
    }

    private fun decodePublicationPage(value: CborValue): PublicationPage {
        val entries = (value.mapGet("publications") as? CborValue.Array)?.values.orEmpty()
        val publications =
            entries.map { entry ->
                decodePublication(entry) ?: throw NexusException.Decode("publication entry is malformed")
            }
        val cursor = value.text("next_cursor")
        val total = value.unsigned("total")?.toInt() ?: publications.size
        return PublicationPage(publications = publications, nextCursor = cursor, total = total)
    }

    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    private fun decodePublication(value: CborValue?): LocalPublication? {
        if (value == null || value is CborValue.Null) {
            return null
        }
        val publicationId = value.text("publication_id") ?: return null
        val contentId = value.text("content_id") ?: return null
        val title = value.text("title") ?: return null
        val filename = value.text("filename") ?: title
        val sizeBytes = value.unsigned("size_bytes") ?: return null
        val preview =
            (value.mapGet("preview") as? CborValue.Map)?.let(::decodePreview)
                ?: PublicationPreview(
                    kind = "none",
                    supported = false,
                    autoExecute = false,
                    reason = "unsupported_format",
                )
        return LocalPublication(
            publicationId = publicationId,
            contentId = contentId,
            title = title,
            filename = filename,
            description = value.text("description"),
            category = PublicationCategory.fromWire(value.text("category")),
            sizeBytes = sizeBytes,
            tags = (value.mapGet("tags") as? CborValue.Array)?.values.orEmpty().mapNotNull { it.asText() },
            revision = value.unsigned("revision") ?: 1L,
            publishedAtEpochMillis = value.unsigned("published_at_ms") ?: 0L,
            serving = value.boolean("serving") ?: false,
            announced = value.boolean("announced") ?: false,
            tombstoned = value.boolean("tombstoned") ?: false,
            availability = PublicationAvailability.fromWire(value.text("availability")),
            signatureVerified = value.boolean("signature_verified") ?: false,
            preview = preview,
            local = value.boolean("local") ?: true,
        )
    }

    private fun decodePreview(value: CborValue): PublicationPreview =
        PublicationPreview(
            kind = value.text("kind") ?: "none",
            supported = value.boolean("supported") ?: false,
            autoExecute = value.boolean("auto_execute") ?: false,
            reason = value.text("reason") ?: "unsupported_format",
        )

    private fun decodeExplorePage(value: CborValue): ExplorePage {
        val categories =
            (value.mapGet("categories") as? CborValue.Array)?.values.orEmpty().mapNotNull { entry ->
                val category = entry.text("category") ?: return@mapNotNull null
                ExploreCategoryCount(
                    category = PublicationCategory.fromWire(category),
                    count = entry.unsigned("count")?.toInt() ?: 0,
                )
            }
        val items =
            (value.mapGet("results") as? CborValue.Array)?.values.orEmpty().mapNotNull(::decodeExploreItem)
        val coverage = (value.mapGet("coverage") as? CborValue.Map)?.let(::decodeExploreCoverage)
        return ExplorePage(
            mode = ExploreMode.fromWire(value.text("mode")),
            categories = categories,
            items = items,
            seed = (value.mapGet("seed") as? CborValue.Unsigned)?.value ?: 0uL,
            nextCursor = value.text("next_cursor"),
            pageComplete = value.boolean("page_complete") ?: true,
            coverage = coverage,
        )
    }

    private fun decodeExploreItem(value: CborValue): ExploreItem? {
        val recordId = value.text("record_id")
        val title = value.text("title")
        if (recordId == null || title == null) {
            return null
        }
        return ExploreItem(
            recordId = recordId,
            contentId = value.text("content_id"),
            identityId = value.text("identity_id").orEmpty(),
            title = title,
            summary = value.text("summary").orEmpty(),
            category = value.text("category")?.let(PublicationCategory::fromWire),
            tags = (value.mapGet("tags") as? CborValue.Array)?.values.orEmpty().mapNotNull { it.asText() },
            revision = value.unsigned("revision") ?: 1L,
            publishedAtEpochMillis = value.unsigned("published_at_ms") ?: 0L,
            updatedAtEpochMillis = value.unsigned("updated_at_ms") ?: 0L,
            availability = PublicationAvailability.fromWire(value.text("availability")),
            source = ExploreSource.fromWire(value.text("source")),
            cached = value.boolean("cached") ?: false,
            sameContentCount = value.unsigned("same_content_count")?.toInt() ?: 0,
            verified = value.boolean("verified") ?: false,
        )
    }

    private fun decodeExploreCoverage(value: CborValue): ExploreCoverage =
        ExploreCoverage(
            label = value.text("label").orEmpty(),
            local = value.boolean("local") ?: false,
            cached = value.boolean("cached") ?: false,
            distributed = value.boolean("distributed") ?: false,
            complete = value.boolean("complete") ?: false,
            mayBeIncomplete = value.boolean("may_be_incomplete") ?: true,
            providersQueried = value.unsigned("providers_queried")?.toInt() ?: 0,
            providersSucceeded = value.unsigned("providers_succeeded")?.toInt() ?: 0,
            providersFailed = value.unsigned("providers_failed")?.toInt() ?: 0,
            providersTimedOut = value.unsigned("providers_timed_out")?.toInt() ?: 0,
            providersUnsupported = value.unsigned("providers_unsupported")?.toInt() ?: 0,
            indexedAtEpochMillis = value.unsigned("indexed_at_ms"),
            deadlineMillis = value.unsigned("deadline_ms") ?: 0L,
            notes = (value.mapGet("notes") as? CborValue.Array)?.values.orEmpty().mapNotNull { it.asText() },
        )

    private fun decodeSearchPage(value: CborValue): SearchPage {
        val items =
            (value.mapGet("results") as? CborValue.Array)
                ?.values
                .orEmpty()
                .mapNotNull(::decodeSearchItem)
        return SearchPage(
            opId = value.unsigned("op_id") ?: 0L,
            queryHash = value.text("query_hash").orEmpty(),
            generation = value.unsigned("generation") ?: 0L,
            sort = SearchSort.fromWire(value.text("sort")),
            indexedAtEpochMillis = value.unsigned("indexed_at_ms"),
            deadlineMillis = value.unsigned("deadline_ms") ?: 0L,
            items = items,
            totalMatches = value.unsigned("total_matches")?.toInt() ?: items.size,
            nextCursor = value.text("next_cursor"),
            pageComplete = value.boolean("page_complete") ?: true,
            providersPending = value.boolean("providers_pending") ?: false,
            candidateLimitReached = value.boolean("candidate_limit_reached") ?: false,
            coverage = (value.mapGet("coverage") as? CborValue.Map)?.let(::decodeSearchCoverage),
        )
    }

    @Suppress("ReturnCount")
    private fun decodeSearchItem(value: CborValue): SearchItem? {
        val kind = SearchKind.fromWire(value.text("kind")) ?: return null
        val recordId = value.text("record_id") ?: return null
        return SearchItem(
            kind = kind,
            recordId = recordId,
            contentId = value.text("content_id"),
            identityId = value.text("identity_id").orEmpty(),
            title = value.text("title").orEmpty(),
            summary = value.text("summary").orEmpty(),
            category = value.text("category")?.let(PublicationCategory::fromWire),
            tags = value.stringList("tags"),
            revision = value.unsigned("revision") ?: 1L,
            publishedAtEpochMillis = value.unsigned("published_at_ms") ?: 0L,
            updatedAtEpochMillis = value.unsigned("updated_at_ms") ?: 0L,
            availability = PublicationAvailability.fromWire(value.text("availability")),
            source = SearchSource.fromWire(value.text("source")),
            cached = value.boolean("cached") ?: false,
            rank = value.mapGet("rank")?.asLong() ?: 0L,
            conflicts =
                (value.mapGet("conflicts") as? CborValue.Array)
                    ?.values
                    .orEmpty()
                    .mapNotNull(::decodeSearchConflict),
            sameContentCount = value.unsigned("same_content_count")?.toInt() ?: 0,
            verified = value.boolean("verified") ?: false,
        )
    }

    private fun decodeSearchConflict(value: CborValue): SearchConflict? {
        val code = value.text("code") ?: return null
        return SearchConflict(code = code, detail = value.text("detail").orEmpty())
    }

    private fun decodeSearchCoverage(value: CborValue): SearchCoverage =
        SearchCoverage(
            label = value.text("label").orEmpty(),
            local = value.boolean("local") ?: false,
            cached = value.boolean("cached") ?: false,
            distributed = value.boolean("distributed") ?: false,
            complete = value.boolean("complete") ?: false,
            mayBeIncomplete = value.boolean("may_be_incomplete") ?: true,
            providersQueried = value.unsigned("providers_queried")?.toInt() ?: 0,
            providersSucceeded = value.unsigned("providers_succeeded")?.toInt() ?: 0,
            providersFailed = value.unsigned("providers_failed")?.toInt() ?: 0,
            providersTimedOut = value.unsigned("providers_timed_out")?.toInt() ?: 0,
            providersUnsupported = value.unsigned("providers_unsupported")?.toInt() ?: 0,
            indexedAtEpochMillis = value.unsigned("indexed_at_ms"),
            deadlineMillis = value.unsigned("deadline_ms") ?: 0L,
            notes = (value.mapGet("notes") as? CborValue.Array)?.values.orEmpty().mapNotNull { it.asText() },
            providers =
                (value.mapGet("providers") as? CborValue.Array)
                    ?.values
                    .orEmpty()
                    .mapNotNull(::decodeSearchProvider),
        )

    private fun decodeSearchProvider(value: CborValue): SearchProviderCoverage? {
        val providerId = value.text("provider_id") ?: return null
        return SearchProviderCoverage(
            providerId = providerId,
            state = value.text("state").orEmpty(),
            records = value.unsigned("records")?.toInt() ?: 0,
            detail = value.text("detail"),
        )
    }

    private fun decodeSearchResultPage(event: NativeEvent): SearchEvent.ResultPage? {
        val opId = event.opId ?: return null
        val data = event.data
        return SearchEvent.ResultPage(
            opId = opId,
            queryHash = data.text("query_hash").orEmpty(),
            providerId = data.text("provider_id").orEmpty(),
            items = (data.mapGet("items") as? CborValue.Array)?.values.orEmpty().mapNotNull(::decodeSearchItem),
            conflicts =
                (data.mapGet("conflicts") as? CborValue.Array)
                    ?.values
                    .orEmpty()
                    .mapNotNull(::decodeSearchConflictUpdate),
            coverage = (data.mapGet("coverage") as? CborValue.Map)?.let(::decodeSearchCoverage),
        )
    }

    private fun decodeSearchConflictUpdate(value: CborValue): SearchConflictUpdate? {
        val kind = SearchKind.fromWire(value.text("kind"))
        val recordId = value.text("record_id")
        if (kind == null || recordId == null) {
            return null
        }
        val conflicts =
            (value.mapGet("conflicts") as? CborValue.Array)
                ?.values
                .orEmpty()
                .mapNotNull(::decodeSearchConflict)
        return SearchConflictUpdate(kind = kind, recordId = recordId, conflicts = conflicts)
    }

    private fun decodeSearchCompleted(event: NativeEvent): SearchEvent.Completed? {
        val opId = event.opId ?: return null
        val data = event.data
        return SearchEvent.Completed(
            opId = opId,
            queryHash = data.text("query_hash").orEmpty(),
            coverage = (data.mapGet("coverage") as? CborValue.Map)?.let(::decodeSearchCoverage),
            newResults = data.unsigned("new_results")?.toInt() ?: 0,
            rejectedRecords = data.unsigned("rejected_records")?.toInt() ?: 0,
            ignoredRecords = data.unsigned("ignored_records")?.toInt() ?: 0,
            conflictCount = data.unsigned("conflict_count")?.toInt() ?: 0,
            cancelled = data.boolean("cancelled") ?: false,
            elapsedMillis = data.unsigned("elapsed_ms") ?: 0L,
        )
    }

    private fun decodeNetworkStatus(value: CborValue): NetworkStatus =
        NetworkStatus(
            state = NetworkState.fromWire(value.text("state")),
            connectivity = NetworkConnectivity.fromWire(value.text("connectivity")),
            peerId = value.text("peer_id").orEmpty(),
            transports = value.stringList("transports"),
            listenAddresses = value.stringList("listen_addresses"),
            observedAddresses = value.stringList("observed_addresses"),
            confirmedAddresses = value.stringList("confirmed_addresses"),
            peerCount = value.count("peer_count"),
            connectionCount = value.count("connection_count"),
            bootstrapConfigured = value.count("bootstrap_configured"),
            bootstrapConnected = value.count("bootstrap_connected"),
            dialAttempts = value.unsigned("dial_attempts") ?: 0L,
            dialFailures = value.unsigned("dial_failures") ?: 0L,
            requestsServed = value.unsigned("requests_served") ?: 0L,
            requestsRejected = value.unsigned("requests_rejected") ?: 0L,
            dht = decodeNetworkDht(value),
            natStatus = NatReachability.fromWire(value.text("nat_status")),
            natPublicAddress = value.text("nat_public_address"),
            natProbes = value.unsigned("nat_probes") ?: 0L,
            relay = decodeNetworkRelay(value),
            fallbackAttempts = value.unsigned("fallback_attempts") ?: 0L,
            fallbackSuccesses = value.unsigned("fallback_successes") ?: 0L,
            directConnections = value.count("direct_connections"),
            relayedConnections = value.count("relayed_connections"),
            directUpgrades = value.unsigned("direct_upgrades") ?: 0L,
            holePunchFailures = value.unsigned("hole_punch_failures") ?: 0L,
            relayServer = decodeNetworkRelayServer(value),
            lastPath = value.text("last_path"),
            lastError = value.text("last_error"),
        )

    private fun decodeNetworkDht(value: CborValue): NetworkDht =
        NetworkDht(
            mode = value.text("dht_mode").orEmpty(),
            routingPeers = value.count("dht_routing_peers"),
            bootstrapped = value.boolean("dht_bootstrapped") ?: false,
            queriesStarted = value.unsigned("dht_queries_started") ?: 0L,
            queriesFailed = value.unsigned("dht_queries_failed") ?: 0L,
            recordsAccepted = value.unsigned("dht_records_accepted") ?: 0L,
            recordsRejected = value.unsigned("dht_records_rejected") ?: 0L,
            providersAccepted = value.unsigned("dht_providers_accepted") ?: 0L,
            providersRejected = value.unsigned("dht_providers_rejected") ?: 0L,
            publishSuccesses = value.unsigned("dht_publish_successes") ?: 0L,
            publishFailures = value.unsigned("dht_publish_failures") ?: 0L,
        )

    private fun decodeNetworkRelay(value: CborValue): NetworkRelay =
        NetworkRelay(
            clientEnabled = value.boolean("relay_client_enabled") ?: false,
            fallbackEnabled = value.boolean("relay_fallback_enabled") ?: false,
            configured = value.count("relays_configured"),
            connected = value.count("relays_connected"),
            reservations = value.count("relay_reservations"),
            reservationFailures = value.unsigned("relay_reservation_failures") ?: 0L,
            circuitsEstablished = value.unsigned("relay_circuits_established") ?: 0L,
            dataLimitBytes = value.unsigned("relay_data_limit_bytes"),
            durationLimitSeconds = value.unsigned("relay_duration_limit_secs"),
        )

    private fun decodeNetworkRelayServer(value: CborValue): NetworkRelayServer =
        NetworkRelayServer(
            enabled = value.boolean("relay_server_enabled") ?: false,
            reservations = value.count("relay_server_reservations"),
            circuits = value.count("relay_server_circuits"),
            circuitsAccepted = value.unsigned("relay_server_circuits_accepted") ?: 0L,
            circuitsClosed = value.unsigned("relay_server_circuits_closed") ?: 0L,
            denied = value.unsigned("relay_server_denied") ?: 0L,
            maxCircuitBytes = value.unsigned("relay_server_max_circuit_bytes"),
            maxCircuitDurationSeconds = value.unsigned("relay_server_max_circuit_duration_secs"),
        )

    private fun decodeNetworkDiagnosis(value: CborValue): NetworkDiagnosis =
        NetworkDiagnosis(
            connectivity = NetworkConnectivity.fromWire(value.text("connectivity")),
            state = NetworkState.fromWire(value.text("state")),
            natStatus = NatReachability.fromWire(value.text("nat_status")),
            natPublicAddress = value.text("nat_public_address"),
            relayFallbackEnabled = value.boolean("relay_fallback_enabled") ?: false,
            relaysConfigured = value.count("relays_configured"),
            relaysConnected = value.count("relays_connected"),
            relayReservations = value.count("relay_reservations"),
            relayReservationFailures = value.unsigned("relay_reservation_failures") ?: 0L,
            relayCircuitsEstablished = value.unsigned("relay_circuits_established") ?: 0L,
            relayDataLimitBytes = value.unsigned("relay_data_limit_bytes"),
            relayDurationLimitSeconds = value.unsigned("relay_duration_limit_secs"),
            directConnections = value.count("direct_connections"),
            relayedConnections = value.count("relayed_connections"),
            fallbackAttempts = value.unsigned("fallback_attempts") ?: 0L,
            fallbackSuccesses = value.unsigned("fallback_successes") ?: 0L,
            directUpgrades = value.unsigned("direct_upgrades") ?: 0L,
            holePunchFailures = value.unsigned("hole_punch_failures") ?: 0L,
            lastPath = value.text("last_path"),
            lastError = value.text("last_error"),
            hint = value.text("hint").orEmpty(),
        )

    private fun decodeNetworkPeerPage(value: CborValue): NetworkPeerPage {
        val peers =
            (value.mapGet("peers") as? CborValue.Array)
                ?.values
                .orEmpty()
                .mapNotNull(::decodeNetworkPeer)
        return NetworkPeerPage(
            peers = peers,
            nextCursor = value.text("next_cursor"),
            total = value.count("total"),
        )
    }

    private fun decodeNetworkPeer(value: CborValue): NetworkPeer? {
        val peerId = value.text("peer_id").orEmpty()
        if (peerId.isEmpty()) {
            return null
        }
        return NetworkPeer(
            peerId = peerId,
            state = NetworkPeerState.fromWire(value.text("state")),
            direction = value.text("direction"),
            transport = value.text("transport"),
            remoteAddress = value.text("remote_address"),
            lastSeenEpochMillis = value.unsigned("last_seen_ms") ?: 0L,
            rttMillis = value.unsigned("rtt_ms"),
            protocols = value.stringList("protocols"),
            agentVersion = value.text("agent_version"),
            connections = value.count("connections"),
            path = value.text("path"),
            relayPeerId = value.text("relay_peer_id"),
            error = value.text("error"),
        )
    }

    private fun decodeDownloadPage(value: CborValue): DownloadPage {
        val items =
            (value.mapGet("items") as? CborValue.Array)
                ?.values
                .orEmpty()
                .map { entry ->
                    decodeDownloadRecord(entry)
                        ?: throw NexusException.Decode("download entry is malformed")
                }
        val cursor = (value.mapGet("next_cursor") as? CborValue.Unsigned)?.value?.toString()
        return DownloadPage(items = items, nextCursor = cursor)
    }

    @Suppress("ReturnCount")
    private fun decodeDownloadRecord(value: CborValue?): DownloadRecord? {
        if (value == null || value is CborValue.Null) {
            return null
        }
        val downloadId = value.text("download_id") ?: return null
        val contentId = value.text("content_id") ?: return null
        val expectedSize = value.unsigned("expected_size") ?: return null
        val state = DownloadState.fromWire(value.text("state")) ?: return null
        return DownloadRecord(
            downloadId = downloadId,
            contentId = contentId,
            displayName = value.text("display_name") ?: contentId,
            expectedSize = expectedSize,
            verifiedBytes = value.unsigned("verified_prefix") ?: 0L,
            state = state,
            sourcePeer = value.text("source_peer"),
            lastError = value.text("last_error"),
            createdAtEpochSeconds = value.unsigned("created_at") ?: 0L,
            updatedAtEpochSeconds = value.unsigned("updated_at") ?: 0L,
            safety = decodeDownloadSafety(value.mapGet("safety")) ?: DownloadSafety.unknown(),
        )
    }

    private fun decodeDownloadSafety(value: CborValue?): DownloadSafety? {
        if (value !is CborValue.Map) {
            return null
        }
        return DownloadSafety(
            category = DownloadSafetyCategory.fromWire(value.text("category")),
            warn = value.boolean("warn") ?: true,
            message = value.text("message").orEmpty(),
            autoExecute = value.boolean("auto_execute") ?: false,
            preview = value.text("preview") ?: "delegated",
        )
    }

    private suspend fun collectDownloadEvents(current: NativeCoreClient) {
        current.nativeEvents.collect { event ->
            if (event.type.startsWith(DOWNLOAD_EVENT_PREFIX)) {
                decodeDownloadEvent(event)?.let { decoded -> mutableDownloadEvents.tryEmit(decoded) }
            }
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun decodeDownloadEvent(event: NativeEvent): DownloadEvent? {
        val data = event.data
        val downloadId = data.text("download_id") ?: return null
        return when (event.type) {
            "download.started" -> {
                DownloadEvent.Started(
                    downloadId = downloadId,
                    contentId = data.text("content_id").orEmpty(),
                    totalBytes = data.unsigned("total_bytes") ?: 0L,
                    totalChunks = data.unsigned("total_chunks")?.toInt() ?: 0,
                    sourcePeer = data.text("source_peer"),
                    sources = data.stringList("sources"),
                    publicationId = data.text("publication_id"),
                    displayName = data.text("display_name").orEmpty(),
                    safety = decodeDownloadSafety(data.mapGet("safety")) ?: DownloadSafety.unknown(),
                )
            }

            "download.progress" -> {
                DownloadEvent.Progress(
                    downloadId = downloadId,
                    verifiedBytes = data.unsigned("verified_bytes") ?: 0L,
                    totalBytes = data.unsigned("total_bytes") ?: 0L,
                    rateBps = data.unsigned("rate_bps") ?: 0L,
                    verifiedChunks = data.unsigned("verified_chunks")?.toInt() ?: 0,
                    totalChunks = data.unsigned("total_chunks")?.toInt() ?: 0,
                    sourcePeer = data.text("source_peer"),
                )
            }

            "download.resumed" -> {
                DownloadEvent.Resumed(
                    downloadId = downloadId,
                    contentId = data.text("content_id").orEmpty(),
                    verifiedBytes = data.unsigned("verified_bytes") ?: 0L,
                    totalBytes = data.unsigned("total_bytes") ?: 0L,
                    totalChunks = data.unsigned("total_chunks")?.toInt() ?: 0,
                    displayName = data.text("display_name").orEmpty(),
                    safety = decodeDownloadSafety(data.mapGet("safety")) ?: DownloadSafety.unknown(),
                )
            }

            "download.paused" -> {
                DownloadEvent.Paused(
                    downloadId = downloadId,
                    verifiedBytes = data.unsigned("verified_bytes") ?: 0L,
                    reason = data.text("reason").orEmpty(),
                )
            }

            "download.completed" -> {
                DownloadEvent.Completed(
                    downloadId = downloadId,
                    contentId = data.text("content_id").orEmpty(),
                    sizeBytes = data.unsigned("size") ?: 0L,
                    displayName = data.text("display_name").orEmpty(),
                    safety = decodeDownloadSafety(data.mapGet("safety")) ?: DownloadSafety.unknown(),
                )
            }

            "download.failed" -> {
                val error = data.mapGet("error") as? CborValue.Map
                DownloadEvent.Failed(
                    downloadId = downloadId,
                    code = error?.text("code") ?: "download_failed",
                    message = error?.text("message"),
                    verifiedBytes = data.unsigned("verified_bytes") ?: 0L,
                )
            }

            "download.cancelled" -> {
                DownloadEvent.Cancelled(downloadId, data.boolean("partial_kept") ?: false)
            }

            "download.removed" -> {
                DownloadEvent.Removed(downloadId, data.boolean("removed") ?: false)
            }

            else -> {
                null
            }
        }
    }

    private fun decodeReplicaPage(value: CborValue): ReplicaPage {
        val replicas =
            (value.mapGet("replicas") as? CborValue.Array)
                ?.values
                .orEmpty()
                .map { entry ->
                    decodeReplicaRecord(entry)
                        ?: throw NexusException.Decode("replica entry is malformed")
                }
        return ReplicaPage(
            replicas = replicas,
            nextCursor = value.text("next_cursor"),
            total = value.unsigned("total")?.toInt() ?: replicas.size,
            usage = decodeReplicaUsage(value.mapGet("usage")) ?: ReplicaUsage.empty(),
            hosting = decodeHostingStatus(value.mapGet("hosting")) ?: HostingStatus.unknown(),
        )
    }

    @Suppress("ReturnCount")
    private fun decodeReplicaRecord(value: CborValue?): ReplicaRecord? {
        if (value == null || value is CborValue.Null) {
            return null
        }
        val replicaId = value.text("replica_id") ?: return null
        val contentId = value.text("content_id") ?: return null
        val state = ReplicaState.fromWire(value.text("state")) ?: return null
        return ReplicaRecord(
            replicaId = replicaId,
            contentId = contentId,
            publicationId = value.text("publication_id"),
            state = state,
            sourcePeer = value.text("source_peer"),
            verifiedSizeBytes = value.unsigned("verified_size_bytes"),
            lastVerifiedAtMs = value.unsigned("last_verified_at_ms"),
            lastCheckedAtMs = value.unsigned("last_checked_at_ms"),
            lastSeenAtMs = value.unsigned("last_seen_at_ms"),
            failureCount = value.unsigned("failure_count")?.toInt() ?: 0,
            lastError = value.text("last_error"),
            announced = value.boolean("announced") ?: false,
            serving = value.boolean("serving") ?: false,
            attributionPreserved = value.boolean("attribution_preserved") ?: true,
            createdAtMs = value.unsigned("created_at_ms") ?: 0L,
            updatedAtMs = value.unsigned("updated_at_ms") ?: 0L,
        )
    }

    private fun decodeReplicaUsage(value: CborValue?): ReplicaUsage? {
        if (value !is CborValue.Map) {
            return null
        }
        return ReplicaUsage(
            totalCount = value.unsigned("total_count")?.toInt() ?: 0,
            activeCount = value.unsigned("active_count")?.toInt() ?: 0,
            pausedCount = value.unsigned("paused_count")?.toInt() ?: 0,
            failedCount = value.unsigned("failed_count")?.toInt() ?: 0,
            storageBytes = value.unsigned("storage_bytes") ?: 0L,
        )
    }

    private fun decodeHostingLimits(value: CborValue?): HostingLimits? {
        if (value !is CborValue.Map) {
            return null
        }
        return HostingLimits(
            uploadBytesPerSecond = value.unsigned("upload_bytes_per_second") ?: 0L,
            allowMetered = value.boolean("allow_metered") ?: false,
            batteryMinPercent = value.unsigned("battery_min_percent")?.toInt() ?: 0,
        )
    }

    private fun decodeHostingStatus(value: CborValue?): HostingStatus? {
        if (value !is CborValue.Map) {
            return null
        }
        return HostingStatus(
            limits = decodeHostingLimits(value.mapGet("limits")) ?: HostingLimits(0L, false, 0),
            metered = value.boolean("metered") ?: false,
            batteryPercent = value.unsigned("battery_percent")?.toInt(),
            servingAllowed = value.boolean("serving_allowed") ?: true,
            blockedReason = HostingBlockedReason.fromWire(value.text("blocked_reason")),
            limitsNotice = value.text("limits_notice").orEmpty(),
        )
    }

    private fun decodeReplicaResult(value: CborValue): ReplicaResult =
        ReplicaResult.Done(
            replica = decodeReplicaRecord(value.mapGet("replica")),
            opId = value.unsigned("op_id"),
            usage = decodeReplicaUsage(value.mapGet("usage")),
            hosting = decodeHostingStatus(value.mapGet("hosting")),
        )

    private suspend fun collectReplicaEvents(current: NativeCoreClient) {
        current.nativeEvents.collect { event ->
            val replicaEvent =
                if (event.type.startsWith(REPLICA_EVENT_PREFIX) || event.type == HOSTING_LIMITS_EVENT) {
                    decodeReplicaEvent(event)
                } else {
                    null
                }
            replicaEvent?.let { decoded -> mutableReplicaEvents.tryEmit(decoded) }
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod", "ReturnCount")
    private fun decodeReplicaEvent(event: NativeEvent): ReplicaEvent? {
        val data = event.data
        val replicaId = data.text("replica_id")
        if (event.type == HOSTING_LIMITS_EVENT) {
            return decodeHostingStatus(data.mapGet("hosting"))?.let { ReplicaEvent.LimitsChanged(hosting = it) }
        }
        val id = replicaId ?: if (event.type == REPLICA_MAINTENANCE_EVENT) null else return null
        return when (event.type) {
            "replica.verifying" -> {
                ReplicaEvent.Verifying(replicaId = id ?: return null, contentId = data.text("content_id").orEmpty())
            }

            "replica.active" -> {
                ReplicaEvent.Active(
                    replicaId = id ?: return null,
                    contentId = data.text("content_id").orEmpty(),
                    announced = data.boolean("announced") ?: false,
                    verified = data.boolean("verified") ?: true,
                    attributionPreserved = data.boolean("attribution_preserved") ?: true,
                    errorCode = data.errorCode(),
                )
            }

            "replica.failed" -> {
                ReplicaEvent.Failed(replicaId = id ?: return null, errorCode = data.errorCode())
            }

            "replica.paused" -> {
                ReplicaEvent.Paused(replicaId = id ?: return null, contentId = data.text("content_id").orEmpty())
            }

            "replica.resumed" -> {
                ReplicaEvent.Resumed(replicaId = id ?: return null, contentId = data.text("content_id").orEmpty())
            }

            "replica.removed" -> {
                ReplicaEvent.Removed(
                    replicaId = id ?: return null,
                    contentId = data.text("content_id").orEmpty(),
                    publicationPreserved = data.boolean("publication_preserved") ?: true,
                    attributionPreserved = data.boolean("attribution_preserved") ?: true,
                )
            }

            "replica.verified" -> {
                ReplicaEvent.Verified(
                    replicaId = id ?: return null,
                    contentId = data.text("content_id").orEmpty(),
                    verified = data.boolean("verified") ?: false,
                    verifiedSizeBytes = data.unsigned("verified_size_bytes"),
                    state = ReplicaState.fromWire(data.text("state")),
                    announced = data.boolean("announced") ?: false,
                    checkedAtMs = data.unsigned("checked_at_ms"),
                    errorCode = data.errorCode(),
                )
            }

            "replica.verification_failed" -> {
                ReplicaEvent.VerificationFailed(
                    replicaId = id ?: return null,
                    contentId = data.text("content_id").orEmpty(),
                    errorCode = data.errorCode(),
                )
            }

            "replica.cancelled" -> {
                ReplicaEvent.Cancelled(
                    replicaId = id ?: return null,
                    action = data.text("action").orEmpty(),
                )
            }

            REPLICA_MAINTENANCE_EVENT -> {
                ReplicaEvent.MaintenanceCompleted(
                    checked = data.unsigned("checked")?.toInt() ?: 0,
                    failed = data.unsigned("failed")?.toInt() ?: 0,
                    skipped = data.unsigned("skipped")?.toInt() ?: 0,
                    cancelled = data.boolean("cancelled") ?: false,
                )
            }

            else -> {
                null
            }
        }
    }

    private suspend fun collectNetworkEvents(current: NativeCoreClient) {
        current.nativeEvents.collect { event ->
            when (event.type) {
                NETWORK_STATE_EVENT -> {
                    mutableNetworkEvents.tryEmit(
                        NetworkEvent.StateChanged(
                            state = NetworkState.fromWire(event.data.text("state")),
                            peerCount = event.data.count("peer_count"),
                            transports = event.data.stringList("transports"),
                            reason = event.data.text("reason"),
                        ),
                    )
                }

                NETWORK_PEER_EVENT -> {
                    val peerId = event.data.text("peer_id")
                    if (peerId != null) {
                        mutableNetworkEvents.tryEmit(
                            NetworkEvent.PeerEvent(
                                peerId = peerId,
                                event = event.data.text("event").orEmpty(),
                                direction = event.data.text("direction"),
                                transport = event.data.text("transport"),
                                path = event.data.text("path"),
                                relayPeerId = event.data.text("relay_peer_id"),
                                reason = event.data.text("reason"),
                            ),
                        )
                    }
                }
            }
        }
    }

    private suspend fun collectSearchEvents(current: NativeCoreClient) {
        current.nativeEvents.collect { event ->
            val searchEvent =
                when (event.type) {
                    SEARCH_RESULT_PAGE_EVENT -> decodeSearchResultPage(event)
                    SEARCH_COMPLETED_EVENT -> decodeSearchCompleted(event)
                    else -> null
                }
            searchEvent?.let { decoded -> mutableSearchEvents.tryEmit(decoded) }
        }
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
        downloadJob?.cancel()
        downloadJob = null
        replicaJob?.cancel()
        replicaJob = null
        networkJob?.cancel()
        networkJob = null
        searchJob?.cancel()
        searchJob = null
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

    private fun CborValue.text(key: String): String? = (mapGet(key) as? CborValue.Text)?.value

    private fun CborValue.unsigned(key: String): Long? =
        (mapGet(key) as? CborValue.Unsigned)?.value?.takeIf { it <= Long.MAX_VALUE.toULong() }?.toLong()

    private fun CborValue.count(key: String): Int = unsigned(key)?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: 0

    private fun CborValue.boolean(key: String): Boolean? = (mapGet(key) as? CborValue.Bool)?.value

    private fun CborValue.asText(): String? = (this as? CborValue.Text)?.value

    private fun CborValue.stringList(key: String): List<String> =
        (mapGet(key) as? CborValue.Array)?.values.orEmpty().mapNotNull { it.asText() }

    private fun CborValue.errorCode(): String? = (mapGet("error") as? CborValue.Map)?.let { it.text("code") }

    public companion object {
        /** `identity.create` method ID. */
        public const val IDENTITY_CREATE_METHOD_ID: Int = 0x0201

        /** `identity.status` method ID. */
        public const val IDENTITY_STATUS_METHOD_ID: Int = 0x0202

        /** `profile.get_local` method ID. */
        public const val PROFILE_GET_LOCAL_METHOD_ID: Int = 0x0301

        /** `profile.publish` method ID. */
        public const val PROFILE_PUBLISH_METHOD_ID: Int = 0x0302

        /** `profile.lookup` method ID. */
        public const val PROFILE_LOOKUP_METHOD_ID: Int = 0x0303

        /** `store.list_imports` method ID. */
        public const val LIBRARY_LIST_METHOD_ID: Int = 0x0405

        /** Largest page the core accepts for `store.list_imports`. */
        public const val MAX_LIBRARY_LIMIT: Int = 100

        /** `publication.create` method ID. */
        public const val PUBLICATION_CREATE_METHOD_ID: Int = 0x0501

        /** `publication.unpublish` method ID. */
        public const val PUBLICATION_UNPUBLISH_METHOD_ID: Int = 0x0502

        /** `publication.get` method ID. */
        public const val PUBLICATION_GET_METHOD_ID: Int = 0x0503

        /** `publication.list_local` method ID. */
        public const val PUBLICATION_LIST_METHOD_ID: Int = 0x0504

        /** `publication.lookup` method ID. */
        public const val PUBLICATION_LOOKUP_METHOD_ID: Int = 0x0505

        /** Largest page the core accepts for `publication.list_local`. */
        public const val MAX_PUBLICATION_LIMIT: Int = 100

        /** `discovery.explore` method ID. */
        public const val EXPLORE_METHOD_ID: Int = 0x0701

        /** Largest page the core accepts for `discovery.explore`. */
        public const val MAX_EXPLORE_LIMIT: Int = 50

        /** `search.query` method ID. */
        public const val SEARCH_QUERY_METHOD_ID: Int = 0x0702

        /** `search.cancel` method ID. */
        public const val SEARCH_CANCEL_METHOD_ID: Int = 0x0703

        /** Largest page the core accepts for `search.query`. */
        public const val MAX_SEARCH_LIMIT: Int = 20

        /** `network.status` method ID. */
        public const val NETWORK_STATUS_METHOD_ID: Int = 0x0601

        /** `network.peers` method ID. */
        public const val NETWORK_PEERS_METHOD_ID: Int = 0x0602

        /** `network.bootstrap_list` method ID. */
        public const val NETWORK_BOOTSTRAP_LIST_METHOD_ID: Int = 0x0603

        /** `network.bootstrap_add` method ID. */
        public const val NETWORK_BOOTSTRAP_ADD_METHOD_ID: Int = 0x0604

        /** `network.bootstrap_remove` method ID. */
        public const val NETWORK_BOOTSTRAP_REMOVE_METHOD_ID: Int = 0x0605

        /** `network.reconnect` method ID. */
        public const val NETWORK_RECONNECT_METHOD_ID: Int = 0x0606

        /** `network.relay_list` method ID. */
        public const val NETWORK_RELAY_LIST_METHOD_ID: Int = 0x060A

        /** `network.relay_add` method ID. */
        public const val NETWORK_RELAY_ADD_METHOD_ID: Int = 0x060B

        /** `network.relay_remove` method ID. */
        public const val NETWORK_RELAY_REMOVE_METHOD_ID: Int = 0x060C

        /** `network.connectivity` method ID. */
        public const val NETWORK_CONNECTIVITY_METHOD_ID: Int = 0x060D

        /** Largest page the core accepts for `network.peers`. */
        public const val MAX_NETWORK_PEER_LIMIT: Int = 128

        /** Longest multiaddr the core accepts for network settings. */
        public const val MAX_NETWORK_MULTIADDR: Int = 512

        /** Longest peer ID the core accepts for a reconnect request. */
        public const val MAX_NETWORK_PEER_ID: Int = 128

        /** `download.start` method ID. */
        public const val DOWNLOAD_START_METHOD_ID: Int = 0x0801

        /** `download.list` method ID. */
        public const val DOWNLOAD_LIST_METHOD_ID: Int = 0x0802

        /** `download.pause` method ID. */
        public const val DOWNLOAD_PAUSE_METHOD_ID: Int = 0x0803

        /** `download.resume` method ID. */
        public const val DOWNLOAD_RESUME_METHOD_ID: Int = 0x0804

        /** `download.cancel` method ID. */
        public const val DOWNLOAD_CANCEL_METHOD_ID: Int = 0x0805

        /** `download.remove` method ID. */
        public const val DOWNLOAD_REMOVE_METHOD_ID: Int = 0x0806

        /** Largest page the core accepts for `download.list`. */
        public const val MAX_DOWNLOAD_LIMIT: Int = 100

        /** `replica.add` method ID. */
        public const val REPLICA_ADD_METHOD_ID: Int = 0x0901

        /** `replica.list` method ID. */
        public const val REPLICA_LIST_METHOD_ID: Int = 0x0902

        /** `replica.pause` method ID. */
        public const val REPLICA_PAUSE_METHOD_ID: Int = 0x0903

        /** `replica.resume` method ID. */
        public const val REPLICA_RESUME_METHOD_ID: Int = 0x0904

        /** `replica.remove` method ID. */
        public const val REPLICA_REMOVE_METHOD_ID: Int = 0x0905

        /** `replica.verify` method ID. */
        public const val REPLICA_VERIFY_METHOD_ID: Int = 0x0906

        /** `hosting.limits_get` method ID. */
        public const val HOSTING_LIMITS_GET_METHOD_ID: Int = 0x0907

        /** `hosting.limits_set` method ID. */
        public const val HOSTING_LIMITS_SET_METHOD_ID: Int = 0x0908

        /** Largest page the core accepts for `replica.list`. */
        public const val MAX_REPLICA_LIMIT: Int = 100

        /** Largest file the streaming import API accepts (4 GiB). */
        public const val MAX_IMPORT_BYTES: Long = 4L * 1024L * 1024L * 1024L

        private const val PUBLICATION_EVENT_TIMEOUT_MS: Long = 10_000L
        private const val PUBLICATION_LOOKUP_TIMEOUT_MS: Long = 30_000L
        private const val PROFILE_EVENT_TIMEOUT_MS: Long = 10_000L
        private const val PROFILE_LOOKUP_TIMEOUT_MS: Long = 30_000L
        private const val PROFILE_DRAFT_SAVED_EVENT: String = "profile.draft_saved"
        private const val PROFILE_PUBLISHED_EVENT: String = "profile.published"
        private const val PROFILE_PUBLISH_CANCELLED_EVENT: String = "profile.publish_cancelled"
        private const val PROFILE_LOOKUP_COMPLETED_EVENT: String = "profile.lookup_completed"
        private const val PROFILE_LOOKUP_FAILED_EVENT: String = "profile.lookup_failed"
        private const val PROFILE_LOOKUP_CANCELLED_EVENT: String = "profile.lookup_cancelled"
        private val PROFILE_PUBLISH_TERMINAL_EVENTS: Set<String> =
            setOf(PROFILE_DRAFT_SAVED_EVENT, PROFILE_PUBLISHED_EVENT, PROFILE_PUBLISH_CANCELLED_EVENT)
        private val PROFILE_LOOKUP_TERMINAL_EVENTS: Set<String> =
            setOf(PROFILE_LOOKUP_COMPLETED_EVENT, PROFILE_LOOKUP_FAILED_EVENT, PROFILE_LOOKUP_CANCELLED_EVENT)
        private const val PUBLISHED_EVENT: String = "publication.published"
        private const val UNPUBLISHED_EVENT: String = "publication.unpublished"
        private const val LOOKUP_COMPLETED_EVENT: String = "publication.lookup_completed"
        private const val LOOKUP_FAILED_EVENT: String = "publication.lookup_failed"
        private const val LOOKUP_CANCELLED_EVENT: String = "publication.lookup_cancelled"
        private val LOOKUP_TERMINAL_EVENTS: Set<String> =
            setOf(LOOKUP_COMPLETED_EVENT, LOOKUP_FAILED_EVENT, LOOKUP_CANCELLED_EVENT)
        private const val NOT_FOUND: String = "not_found"
        private const val CORE_UNAVAILABLE: String = "core_unavailable"
        private const val IDENTITY_READY_EVENT: String = "identity.ready"
        private const val IDENTITY_LOCKED_EVENT: String = "identity.locked"
        private const val CORE_STATE_EVENT: String = "core.state"
        private const val DOWNLOAD_EVENT_PREFIX: String = "download."
        private const val DOWNLOAD_EVENT_BUFFER: Int = 64
        private const val REPLICA_EVENT_PREFIX: String = "replica."
        private const val HOSTING_LIMITS_EVENT: String = "hosting.limits_changed"
        private const val REPLICA_MAINTENANCE_EVENT: String = "replica.maintenance_completed"
        private const val REPLICA_EVENT_BUFFER: Int = 64
        private const val NETWORK_STATE_EVENT: String = "network.state"
        private const val NETWORK_PEER_EVENT: String = "network.peer_event"
        private const val NETWORK_EVENT_BUFFER: Int = 64
        private const val SEARCH_RESULT_PAGE_EVENT: String = "search.result_page"
        private const val SEARCH_COMPLETED_EVENT: String = "search.completed"
        private const val SEARCH_EVENT_BUFFER: Int = 64
    }
}
