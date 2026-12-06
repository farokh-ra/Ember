package io.nexus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.nexus.core.api.CoreStatus
import io.nexus.core.api.DownloadEvent
import io.nexus.core.api.DownloadGateway
import io.nexus.core.api.DownloadRecord
import io.nexus.core.api.DownloadResult
import io.nexus.core.api.DownloadState
import io.nexus.core.api.ExploreCategoryCount
import io.nexus.core.api.ExploreCoverage
import io.nexus.core.api.ExploreGateway
import io.nexus.core.api.ExploreItem
import io.nexus.core.api.ExploreMode
import io.nexus.core.api.HostingResult
import io.nexus.core.api.HostingStatus
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.IdentityGateway
import io.nexus.core.api.IdentityStatus
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.ImportResult
import io.nexus.core.api.ImportSource
import io.nexus.core.api.LibraryGateway
import io.nexus.core.api.LocalImport
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.NetworkDiagnosis
import io.nexus.core.api.NetworkEvent
import io.nexus.core.api.NetworkGateway
import io.nexus.core.api.NetworkPeer
import io.nexus.core.api.NetworkStatus
import io.nexus.core.api.ProfileGateway
import io.nexus.core.api.ProfileLocal
import io.nexus.core.api.ProfileLookup
import io.nexus.core.api.ProfilePublishResult
import io.nexus.core.api.ProfileUpdate
import io.nexus.core.api.PublicationCategory
import io.nexus.core.api.PublicationGateway
import io.nexus.core.api.PublicationLookup
import io.nexus.core.api.PublicationProvider
import io.nexus.core.api.PublishRequest
import io.nexus.core.api.PublishResult
import io.nexus.core.api.ReplicaEvent
import io.nexus.core.api.ReplicaGateway
import io.nexus.core.api.ReplicaRecord
import io.nexus.core.api.ReplicaResult
import io.nexus.core.api.ReplicaState
import io.nexus.core.api.ReplicaUsage
import io.nexus.core.api.SearchConflictUpdate
import io.nexus.core.api.SearchCoverage
import io.nexus.core.api.SearchEvent
import io.nexus.core.api.SearchGateway
import io.nexus.core.api.SearchItem
import io.nexus.core.api.SearchRequest
import io.nexus.core.api.SearchSort
import io.nexus.core.api.UnpublishResult
import io.nexus.presentation.NexusAppState
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.presentation.ThemeMode
import io.nexus.presentation.navigation.AppDestination
import io.nexus.ui.theme.ThemeStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Owns mutable UI state for the app shell.
 *
 * The controller is platform-free and can be held by either shell, which lets
 * Android install a back dispatcher and save/restore navigation tokens. All
 * transitions delegate to the tested immutable [NexusAppState].
 *
 * [coreStatus] is supplied by the platform shell, which owns the native core
 * lifecycle. Screens that still render demo content read it only to report the
 * real core state; they never infer availability from demo data.
 */
@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
public class NexusAppController(
    private val themeStore: ThemeStore,
    initialState: NexusAppState? = null,
    public val coreStatus: StateFlow<CoreStatus> = MutableStateFlow(CoreStatus.unavailable()),
    private val identityGateway: IdentityGateway? = null,
    private val profileGateway: ProfileGateway? = null,
    private val libraryGateway: LibraryGateway? = null,
    private val publicationGateway: PublicationGateway? = null,
    private val exploreGateway: ExploreGateway? = null,
    private val searchGateway: SearchGateway? = null,
    private val networkGateway: NetworkGateway? = null,
    private val downloadGateway: DownloadGateway? = null,
    private val replicaGateway: ReplicaGateway? = null,
) {
    public var state: NexusAppState by mutableStateOf(
        initialState ?: NexusAppState.initial(themeMode = themeStore.load()),
    )
        private set

    private val fallbackIdentityStatus = MutableStateFlow(IdentityStatus.unavailable())

    /** Latest identity state supplied by the platform shell. */
    public val identityStatus: StateFlow<IdentityStatus> =
        identityGateway?.identityStatus ?: fallbackIdentityStatus

    /** True while an identity creation request is in flight. */
    public var creatingIdentity: Boolean by mutableStateOf(false)
        private set

    /** True when the last creation attempt failed; cleared on the next try. */
    public var identityCreationFailed: Boolean by mutableStateOf(false)
        private set

    /** Local identity's stored profile, or null before the first read. */
    public var localProfile: ProfileLocal? by mutableStateOf(null)
        private set

    /** True while the local profile is being read. */
    public var profileLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a local profile read finished, successfully or not. */
    public var profileLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last profile read failed, or null. */
    public var profileError: String? by mutableStateOf(null)
        private set

    /** True while a profile save or publish command runs. */
    public var profileSaving: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last profile save failed, or null. */
    public var profileSaveError: String? by mutableStateOf(null)
        private set

    /** Outcome of the last save, retained to explain announcement state. */
    public var profileSaveResult: ProfilePublishResult? by mutableStateOf(null)
        private set

    /** Remote profile lookup currently open, or null. */
    public var remoteProfile: ProfileLookup? by mutableStateOf(null)
        private set

    /** True while a remote profile lookup runs. */
    public var remoteProfileLoading: Boolean by mutableStateOf(false)
        private set

    /** Identity ID the current remote lookup belongs to, or null. */
    public var remoteProfileIdentityId: String? by mutableStateOf(null)
        private set

    /** Imported files that no publication has adopted yet. */
    public var libraryImports: List<LocalImport> by mutableStateOf(emptyList())
        private set

    /** Total number of imports the core reported for the last listing. */
    public var libraryTotal: Int by mutableStateOf(0)
        private set

    /** True while the library listing is being read. */
    public var libraryLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a listing attempt finished, successfully or not. */
    public var libraryLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last listing failed, or null. */
    public var libraryError: String? by mutableStateOf(null)
        private set

    /** Name of the file currently being imported, or null. */
    public var importingFileName: String? by mutableStateOf(null)
        private set

    /** Progress of the import in flight, or null. */
    public var importProgress: ImportProgress? by mutableStateOf(null)
        private set

    /** True when the last import failed; cleared on the next attempt. */
    public var importFailed: Boolean by mutableStateOf(false)
        private set

    /** Locally owned signed publications, newest listing first from the core. */
    public var publications: List<LocalPublication> by mutableStateOf(emptyList())
        private set

    /** Total number of local publications the core reported. */
    public var publicationsTotal: Int by mutableStateOf(0)
        private set

    /** True while the publication listing is being read. */
    public var publicationsLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a publication listing attempt finished. */
    public var publicationsLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last publication listing failed. */
    public var publicationsError: String? by mutableStateOf(null)
        private set

    /** Verified records in the current Explore page set. */
    public var exploreItems: List<ExploreItem> by mutableStateOf(emptyList())
        private set

    /** Honest coverage for the last Explore page, or null before the first read. */
    public var exploreCoverage: ExploreCoverage? by mutableStateOf(null)
        private set

    /** Category counts reported with the first Explore page. */
    public var exploreCategories: List<ExploreCategoryCount> by mutableStateOf(emptyList())
        private set

    /** Ordering currently requested from the core. */
    public var exploreMode: ExploreMode by mutableStateOf(ExploreMode.RECENT)
        private set

    /** Category filter currently requested from the core, or null for all. */
    public var exploreCategory: PublicationCategory? by mutableStateOf(null)
        private set

    /** True while an Explore page is being read. */
    public var exploreLoading: Boolean by mutableStateOf(false)
        private set

    /** True once an Explore read finished, successfully or not. */
    public var exploreLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last Explore read failed, or null. */
    public var exploreError: String? by mutableStateOf(null)
        private set

    /** True when the core reported another Explore page. */
    public var exploreHasMore: Boolean by mutableStateOf(false)
        private set

    private var exploreSeed: ULong? = null
    private var exploreNextCursor: String? = null
    private var exploreRequest: Int = 0

    /** Verified search rows for the current query. */
    public var searchItems: List<SearchItem> by mutableStateOf(emptyList())
        private set

    /** Honest coverage for the last search response, or null before the first read. */
    public var searchCoverage: SearchCoverage? by mutableStateOf(null)
        private set

    /** Submitted query the current rows belong to; blank before the first search. */
    public var searchQuery: String by mutableStateOf("")
        private set

    /** Ordering currently requested from the core. */
    public var searchSort: SearchSort by mutableStateOf(SearchSort.RELEVANCE)
        private set

    /** Category filter currently requested from the core, or null for all. */
    public var searchCategory: PublicationCategory? by mutableStateOf(null)
        private set

    /** Number of verified rows the core reported for this query. */
    public var searchTotalMatches: Int by mutableStateOf(0)
        private set

    /** True while a search page is being read. */
    public var searchLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a search attempt finished, successfully or not. */
    public var searchLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last search failed, or null. */
    public var searchError: String? by mutableStateOf(null)
        private set

    /** True when the core reported another search page. */
    public var searchHasMore: Boolean by mutableStateOf(false)
        private set

    /** True while optional index providers are still being queried. */
    public var searchProvidersPending: Boolean by mutableStateOf(false)
        private set

    /** True while a cancellation request for the current search is in flight. */
    public var searchCancelling: Boolean by mutableStateOf(false)
        private set

    /** True when the last search ended before every provider answered. */
    public var searchCancelled: Boolean by mutableStateOf(false)
        private set

    private var searchNextCursor: String? = null
    private var searchRequest: Int = 0
    private var searchQueryHash: String? = null
    private var searchOpId: Long? = null
    private val searchOpIds = mutableSetOf<Long>()
    private val deferredSearchEvents = mutableListOf<SearchEvent>()

    /** Last aggregate network status, or null before the first read. */
    public var networkStatus: NetworkStatus? by mutableStateOf(null)
        private set

    /** Last compact connectivity diagnosis, or null before the first read. */
    public var networkDiagnosis: NetworkDiagnosis? by mutableStateOf(null)
        private set

    /** Observed peers for the current page set. */
    public var networkPeers: List<NetworkPeer> by mutableStateOf(emptyList())
        private set

    /** Number of peers the core reported for the last peers read. */
    public var networkPeerTotal: Int by mutableStateOf(0)
        private set

    /** Configured bootstrap entries reported by the core. */
    public var networkBootstrap: List<String> by mutableStateOf(emptyList())
        private set

    /** Configured community relays reported by the core. */
    public var networkRelays: List<String> by mutableStateOf(emptyList())
        private set

    /** True while the network snapshot is being read. */
    public var networkLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a network snapshot attempt finished, successfully or not. */
    public var networkLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last network read or command failed. */
    public var networkError: String? by mutableStateOf(null)
        private set

    /** True while a network settings command is in flight. */
    public var networkCommandBusy: Boolean by mutableStateOf(false)
        private set

    /** True when the core reported another peer page. */
    public var networkHasMorePeers: Boolean by mutableStateOf(false)
        private set

    private var networkPeerCursor: String? = null

    /** Stored download rows reported by the core. */
    public var downloads: List<DownloadRecord> by mutableStateOf(emptyList())
        private set

    /** True while the download listing is being read. */
    public var downloadsLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a download listing attempt finished. */
    public var downloadsLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last download listing failed. */
    public var downloadsError: String? by mutableStateOf(null)
        private set

    /** True while one download command is in flight. */
    public var downloadCommandRunning: Boolean by mutableStateOf(false)
        private set

    /** Row the current command targets, or null for a start request. */
    public var downloadCommandTarget: String? by mutableStateOf(null)
        private set

    /** Short reason the last download command failed, or null. */
    public var downloadCommandError: String? by mutableStateOf(null)
        private set

    /** Download events pushed by the core, empty when no gateway is wired. */
    public val downloadEvents: Flow<DownloadEvent> =
        downloadGateway?.events ?: emptyFlow()

    /** Explicitly hosted replicas reported by the core. */
    public var replicas: List<ReplicaRecord> by mutableStateOf(emptyList())
        private set

    /** Aggregate replica counts and storage reported with the last listing. */
    public var replicaUsage: ReplicaUsage? by mutableStateOf(null)
        private set

    /** Effective hosting policy and host signals from the core. */
    public var hostingStatus: HostingStatus? by mutableStateOf(null)
        private set

    /** True while the replica listing is being read. */
    public var replicasLoading: Boolean by mutableStateOf(false)
        private set

    /** True once a replica listing attempt finished. */
    public var replicasLoaded: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last replica listing failed. */
    public var replicasError: String? by mutableStateOf(null)
        private set

    /** True while one replica or hosting command is in flight. */
    public var replicaCommandRunning: Boolean by mutableStateOf(false)
        private set

    /** Replica the current command targets, or null for a new host request. */
    public var replicaCommandTarget: String? by mutableStateOf(null)
        private set

    /** Short reason the last replica command failed, or null. */
    public var replicaCommandError: String? by mutableStateOf(null)
        private set

    /** Replica and hosting events pushed by the core. */
    public val replicaEvents: Flow<ReplicaEvent> =
        replicaGateway?.replicaEvents ?: emptyFlow()

    /** Network state and peer events pushed by the core. */
    public val networkEvents: Flow<NetworkEvent> =
        networkGateway?.networkEvents ?: emptyFlow()

    /** Provider additions and completion events for active searches. */
    public val searchEvents: Flow<SearchEvent> =
        searchGateway?.searchEvents ?: emptyFlow()

    /** Imported file chosen on the publish screen, or null. */
    public var publishSelection: LocalImport? by mutableStateOf(null)
        private set

    /** True while a publication request is in flight. */
    public var publishing: Boolean by mutableStateOf(false)
        private set

    /** Short, non-sensitive reason the last publication failed, or null. */
    public var publishError: String? by mutableStateOf(null)
        private set

    /** The most recent successful publication, shown as a result card. */
    public var lastPublished: PublishResult.Published? by mutableStateOf(null)
        private set

    /** Publication currently shown on the details screen, or null. */
    public var publicationDetails: LocalPublication? by mutableStateOf(null)
        private set

    /** True while one publication record is being read. */
    public var publicationDetailsLoading: Boolean by mutableStateOf(false)
        private set

    /** Short reason the requested publication could not be read, or null. */
    public var publicationDetailsError: String? by mutableStateOf(null)
        private set

    /** True when the details record came from the network instead of local storage. */
    public var publicationDetailsRemote: Boolean by mutableStateOf(false)
        private set

    /** Peers that advertised the details record's content, empty for local records. */
    public var publicationDetailsProviders: List<PublicationProvider> by mutableStateOf(emptyList())
        private set

    /** True while one publication download request is in flight. */
    public var publicationDownloading: Boolean by mutableStateOf(false)
        private set

    /** Short reason the last publication download failed, or null. */
    public var publicationDownloadError: String? by mutableStateOf(null)
        private set

    /** True while a withdrawal request is in flight. */
    public var unpublishing: Boolean by mutableStateOf(false)
        private set

    /** True when the last withdrawal failed; cleared on the next attempt. */
    public var unpublishFailed: Boolean by mutableStateOf(false)
        private set

    /** Pushes a screen onto the current journey. */
    public fun navigateTo(destination: AppDestination) {
        state = state.navigateTo(destination)
    }

    /** Switches a primary section and resets that section's stack. */
    public fun selectSection(destination: AppDestination) {
        state = state.selectSection(destination)
    }

    /** Pops one screen when possible. */
    public fun back() {
        state = state.back()
    }

    /** Completes demo onboarding and opens Explore. */
    public fun startDemo(displayName: String? = null) {
        state = state.completeDemoOnboarding(displayName)
    }

    /**
     * Creates the real local identity and lands in the app when it succeeds.
     *
     * The display name is only saved as a local profile draft; nothing is
     * published or sent to a peer.
     */
    public suspend fun createIdentity(displayName: String?): IdentityCreationResult {
        val gateway = identityGateway
        return when {
            creatingIdentity -> {
                IdentityCreationResult.Failed("identity_in_progress")
            }

            gateway == null -> {
                identityCreationFailed = true
                IdentityCreationResult.Failed("core_unavailable")
            }

            else -> {
                creatingIdentity = true
                identityCreationFailed = false
                try {
                    val result = gateway.create(displayName)
                    if (result is IdentityCreationResult.Created) {
                        state = state.completeIdentityOnboarding(displayName)
                    } else {
                        identityCreationFailed = true
                    }
                    result
                } finally {
                    creatingIdentity = false
                }
            }
        }
    }

    /** Re-reads identity state after the shell resumes the core. */
    public suspend fun refreshIdentity() {
        identityGateway?.refresh()
    }

    /**
     * Reads the local identity's stored signed profile.
     *
     * Without a ready identity there is nothing to read, so the controller
     * clears the record and reports a completed, empty attempt.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshLocalProfile() {
        val gateway = profileGateway
        if (gateway == null) {
            profileError = "core_unavailable"
            profileLoaded = true
        } else if (!identityStatus.value.isReady) {
            localProfile = null
            profileError = null
            profileLoaded = true
        } else if (!profileLoading) {
            profileLoading = true
            profileError = null
            try {
                localProfile = gateway.localProfile()
                profileLoaded = true
            } catch (_: Exception) {
                profileError = "profile_unavailable"
                profileLoaded = true
            } finally {
                profileLoading = false
            }
        }
    }

    /**
     * Saves the editable fields, optionally publishing the signed record.
     *
     * A draft keeps the record local. A publish still stores the signed bytes
     * first; if the network defers or refuses the announcement the result
     * reports that honestly instead of pretending the profile is discoverable.
     */
    public suspend fun saveProfile(
        displayName: String,
        username: String?,
        bio: String?,
        publish: Boolean,
    ): ProfilePublishResult {
        val gateway = profileGateway
        if (gateway == null || profileSaving) {
            return if (gateway == null) {
                failProfileSave("core_unavailable")
            } else {
                ProfilePublishResult.Failed("profile_in_progress")
            }
        }
        profileSaving = true
        profileSaveError = null
        profileSaveResult = null
        return try {
            val result =
                gateway.publish(
                    ProfileUpdate(
                        displayName = displayName.trim(),
                        username = username?.trim()?.takeIf { it.isNotEmpty() },
                        bio = bio?.trim()?.takeIf { it.isNotEmpty() },
                        publish = publish,
                        expectedRevision = localProfile?.profile?.revision,
                    ),
                )
            profileSaveResult = result
            when (result) {
                is ProfilePublishResult.Saved -> refreshLocalProfile()
                is ProfilePublishResult.Failed -> profileSaveError = result.detail
            }
            result
        } catch (_: Exception) {
            failProfileSave("profile_unavailable")
        } finally {
            profileSaving = false
        }
    }

    private fun failProfileSave(detail: String): ProfilePublishResult {
        profileSaveError = detail
        return ProfilePublishResult.Failed(detail)
    }

    /**
     * Looks one remote identity's profile up and verifies it.
     *
     * The lookup is cache-first in the core and reports a missing record
     * separately from a failed or cancelled network attempt.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshRemoteProfile(identityId: String) {
        remoteProfileIdentityId = identityId
        val gateway = profileGateway
        if (gateway == null) {
            remoteProfile = ProfileLookup.Failed("core_unavailable")
            return
        }
        remoteProfileLoading = true
        remoteProfile = null
        try {
            remoteProfile = gateway.lookupProfile(identityId)
        } catch (_: Exception) {
            remoteProfile = ProfileLookup.Failed("lookup_unavailable")
        } finally {
            remoteProfileLoading = false
        }
    }

    /**
     * Reads every page of the local library.
     *
     * Only imported files that no publication has adopted are listed. The
     * listing stays local and never contacts a peer.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshLibrary() {
        val gateway = libraryGateway
        if (gateway == null) {
            libraryError = "core_unavailable"
            libraryLoaded = true
            return
        }
        if (libraryLoading) {
            return
        }
        libraryLoading = true
        libraryError = null
        try {
            val collected = mutableListOf<LocalImport>()
            var cursor: String? = null
            var total = 0
            do {
                val page = gateway.libraryPage(cursor, LIBRARY_PAGE_SIZE)
                collected += page.imports
                total = page.total
                cursor = page.nextCursor
            } while (cursor != null && collected.size < LIBRARY_MAX_ITEMS)
            libraryImports = collected
            libraryTotal = maxOf(total, collected.size)
            libraryLoaded = true
        } catch (_: Exception) {
            libraryError = "library_unavailable"
            libraryLoaded = true
        } finally {
            libraryLoading = false
        }
    }

    /**
     * Streams one picked file into the managed store.
     *
     * The bytes stay on this device: nothing is published, announced, or
     * served. A successful import refreshes the library listing.
     */
    public suspend fun importFile(source: ImportSource): ImportResult {
        val gateway = libraryGateway
        if (gateway == null || importingFileName != null) {
            return ImportResult.Failed(
                if (gateway == null) "core_unavailable" else "import_in_progress",
            )
        }
        importingFileName = source.displayName
        importProgress = ImportProgress(bytesWritten = 0L, totalBytes = source.sizeBytes)
        importFailed = false
        return try {
            val result = gateway.importFile(source) { progress -> importProgress = progress }
            if (result is ImportResult.Imported) {
                refreshLibrary()
            } else {
                importFailed = true
            }
            result
        } finally {
            importingFileName = null
            importProgress = null
        }
    }

    /**
     * Chooses an imported file for the publish form.
     *
     * Selecting a file does not publish or announce anything.
     */
    public fun selectPublishFile(item: LocalImport) {
        publishSelection = item
        publishError = null
        lastPublished = null
    }

    /** Chooses a file and opens the publish form. */
    public fun beginPublish(item: LocalImport) {
        selectPublishFile(item)
        navigateTo(AppDestination.Publish)
    }

    /** Clears the last publish result so the form can be reused. */
    public fun clearPublishResult() {
        lastPublished = null
        publishError = null
    }

    /**
     * Reads every page of locally owned publications.
     *
     * The listing is local metadata only; it never contacts a peer.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshPublications() {
        val gateway = publicationGateway
        if (gateway == null) {
            publicationsError = "core_unavailable"
            publicationsLoaded = true
            return
        }
        if (publicationsLoading) {
            return
        }
        publicationsLoading = true
        publicationsError = null
        try {
            val collected = mutableListOf<LocalPublication>()
            var cursor: String? = null
            var total = 0
            do {
                val page = gateway.listLocal(cursor, PUBLICATIONS_PAGE_SIZE)
                collected += page.publications
                total = page.total
                cursor = page.nextCursor
            } while (cursor != null && collected.size < PUBLICATIONS_MAX_ITEMS)
            publications = collected
            publicationsTotal = maxOf(total, collected.size)
            publicationsLoaded = true
        } catch (_: Exception) {
            publicationsError = "publications_unavailable"
            publicationsLoaded = true
        } finally {
            publicationsLoading = false
        }
    }

    /**
     * Reads the first Explore page from the local verified index.
     *
     * The core never contacts a provider, so this can only return records that
     * are already stored or cached on this device.
     */
    public suspend fun refreshExplore() {
        loadExplore(reset = true)
    }

    /** Reads the next Explore page when the core reported one. */
    public suspend fun loadMoreExplore() {
        if (exploreHasMore) {
            loadExplore(reset = false)
        }
    }

    /** Changes the Explore ordering and reloads from the first page. */
    public suspend fun selectExploreMode(mode: ExploreMode) {
        if (mode == exploreMode) {
            return
        }
        exploreMode = mode
        refreshExplore()
    }

    /** Changes the Explore category filter and reloads from the first page. */
    public suspend fun selectExploreCategory(category: PublicationCategory?) {
        if (category == exploreCategory) {
            return
        }
        exploreCategory = category
        refreshExplore()
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun loadExplore(reset: Boolean) {
        val gateway = exploreGateway
        if (gateway == null) {
            exploreError = "core_unavailable"
            exploreLoaded = true
            return
        }
        val request = ++exploreRequest
        exploreLoading = true
        exploreError = null
        if (reset) {
            exploreNextCursor = null
            exploreSeed = null
        }
        try {
            val page =
                gateway.explore(
                    mode = exploreMode,
                    category = exploreCategory,
                    seed = exploreSeed,
                    cursor = exploreNextCursor,
                    limit = EXPLORE_PAGE_SIZE,
                )
            if (request != exploreRequest) {
                return
            }
            val collected = if (reset) page.items else exploreItems + page.items
            exploreItems = collected.take(EXPLORE_MAX_ITEMS)
            exploreSeed = page.seed
            exploreNextCursor = page.nextCursor
            exploreHasMore = page.nextCursor != null && exploreItems.size < EXPLORE_MAX_ITEMS
            exploreCoverage = page.coverage
            if (reset) {
                exploreCategories = page.categories
            }
            exploreLoaded = true
        } catch (_: Exception) {
            if (request == exploreRequest) {
                exploreError = "explore_unavailable"
                exploreLoaded = true
            }
        } finally {
            if (request == exploreRequest) {
                exploreLoading = false
            }
        }
    }

    /**
     * Runs one verified search for [query].
     *
     * The core validates and tokenizes the text; an empty query clears the
     * results instead of reaching the core. Every returned row starts from the
     * verified local index. Verified provider additions are merged by
     * [applySearchEvent] as the core reports them.
     */
    public suspend fun search(query: String) {
        val trimmed = query.trim()
        searchQuery = trimmed
        if (trimmed.isEmpty()) {
            clearSearchResults()
            searchLoaded = true
            return
        }
        loadSearch(reset = true)
    }

    /** Reads the next search page when the core reported one. */
    public suspend fun loadMoreSearch() {
        if (searchHasMore) {
            loadSearch(reset = false)
        }
    }

    /** Retries the current query from the first page. */
    public suspend fun retrySearch() {
        if (searchQuery.isNotBlank()) {
            loadSearch(reset = true)
        }
    }

    /** Changes the search ordering and reruns the submitted query. */
    public suspend fun setSearchSort(sort: SearchSort) {
        if (sort == searchSort) {
            return
        }
        searchSort = sort
        if (searchQuery.isNotBlank()) {
            loadSearch(reset = true)
        }
    }

    /** Changes the search category filter and reruns the submitted query. */
    public suspend fun setSearchCategory(category: PublicationCategory?) {
        if (category == searchCategory) {
            return
        }
        searchCategory = category
        if (searchQuery.isNotBlank()) {
            loadSearch(reset = true)
        }
    }

    /**
     * Requests cancellation of the current search operation.
     *
     * Cancellation is best effort. Local rows already returned stay visible;
     * the terminal [SearchEvent.Completed] reports whether providers stopped.
     */
    public suspend fun cancelSearch() {
        val gateway = searchGateway
        val opId = searchOpId
        if (gateway == null || opId == null || searchCancelling) {
            return
        }
        searchCancelling = true
        try {
            gateway.cancel(opId)
        } catch (_: Exception) {
            // Best effort: the completion event is the source of truth.
        } finally {
            searchCancelling = false
        }
    }

    /**
     * Applies one streamed search event.
     *
     * Events for another query or operation are ignored. An event that arrives
     * before the initiating [search] call has recorded its operation ID is
     * held briefly and replayed once the page returns.
     */
    public fun applySearchEvent(event: SearchEvent) {
        if (event.opId in searchOpIds && event.queryHash == searchQueryHash) {
            applyAcceptedSearchEvent(event)
            return
        }
        if (searchLoading && deferredSearchEvents.size < SEARCH_EVENT_QUEUE_LIMIT) {
            deferredSearchEvents += event
        }
    }

    private fun applyAcceptedSearchEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.ResultPage -> applySearchResultPage(event)
            is SearchEvent.Completed -> applySearchCompleted(event)
        }
    }

    private fun applySearchResultPage(page: SearchEvent.ResultPage) {
        var merged = mergeSearchItems(searchItems, page.items).take(SEARCH_MAX_ITEMS)
        if (page.conflicts.isNotEmpty()) {
            merged = mergeSearchConflicts(merged, page.conflicts)
        }
        searchItems = merged
        page.coverage?.let { coverage -> searchCoverage = coverage }
        searchTotalMatches = maxOf(searchTotalMatches, searchItems.size)
        searchProvidersPending = true
        searchLoaded = true
    }

    private fun applySearchCompleted(completed: SearchEvent.Completed) {
        completed.coverage?.let { coverage -> searchCoverage = coverage }
        searchProvidersPending = false
        searchCancelled = completed.cancelled
        searchTotalMatches = maxOf(searchTotalMatches, searchItems.size)
        searchLoaded = true
    }

    private fun drainDeferredSearchEvents() {
        if (deferredSearchEvents.isEmpty()) {
            return
        }
        val ready =
            deferredSearchEvents.filter { event ->
                event.opId in searchOpIds && event.queryHash == searchQueryHash
            }
        deferredSearchEvents.clear()
        ready.forEach(::applyAcceptedSearchEvent)
    }

    private fun mergeSearchItems(
        existing: List<SearchItem>,
        additions: List<SearchItem>,
    ): List<SearchItem> {
        if (additions.isEmpty()) {
            return existing
        }
        val seen = existing.mapTo(HashSet(), ::searchItemKey)
        val merged = existing.toMutableList()
        additions.forEach { item ->
            if (seen.add(searchItemKey(item))) {
                merged += item
            }
        }
        return merged
    }

    private fun mergeSearchConflicts(
        items: List<SearchItem>,
        updates: List<SearchConflictUpdate>,
    ): List<SearchItem> {
        if (updates.isEmpty()) {
            return items
        }
        val byKey = updates.associateBy { update -> "${update.kind.wire}:${update.recordId}" }
        return items.map { item ->
            val update = byKey[searchItemKey(item)]
            if (update == null || update.conflicts.isEmpty()) {
                item
            } else {
                item.copy(conflicts = update.conflicts)
            }
        }
    }

    private fun searchItemKey(item: SearchItem): String = "${item.kind.wire}:${item.recordId}"

    /** Clears the query, rows, and filters. */
    public fun clearSearch() {
        searchRequest++
        searchQuery = ""
        searchSort = SearchSort.RELEVANCE
        searchCategory = null
        searchLoaded = false
        searchLoading = false
        searchError = null
        clearSearchResults()
    }

    private fun clearSearchResults() {
        searchItems = emptyList()
        searchCoverage = null
        searchTotalMatches = 0
        searchHasMore = false
        searchNextCursor = null
        searchProvidersPending = false
        searchCancelling = false
        searchCancelled = false
        searchQueryHash = null
        searchOpId = null
        searchOpIds.clear()
        deferredSearchEvents.clear()
    }

    private fun prepareSearchReset() {
        searchNextCursor = null
        searchQueryHash = null
        searchOpId = null
        searchOpIds.clear()
        deferredSearchEvents.clear()
        searchProvidersPending = false
        searchCancelled = false
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun loadSearch(reset: Boolean) {
        val gateway = searchGateway
        if (gateway == null) {
            searchError = "core_unavailable"
            searchLoaded = true
            return
        }
        val request = ++searchRequest
        searchLoading = true
        searchError = null
        if (reset) {
            prepareSearchReset()
        }
        try {
            val page =
                gateway.search(
                    request =
                        SearchRequest(
                            query = searchQuery,
                            category = searchCategory,
                            sort = searchSort,
                        ),
                    cursor = searchNextCursor,
                    limit = SEARCH_PAGE_SIZE,
                )
            if (request != searchRequest) {
                return
            }
            if (reset) {
                searchItems = page.items.take(SEARCH_MAX_ITEMS)
            } else {
                searchItems = mergeSearchItems(searchItems, page.items).take(SEARCH_MAX_ITEMS)
            }
            searchQueryHash = page.queryHash
            searchOpId = page.opId
            searchOpIds += page.opId
            searchNextCursor = page.nextCursor
            searchHasMore = page.nextCursor != null && searchItems.size < SEARCH_MAX_ITEMS
            searchTotalMatches = maxOf(page.totalMatches, searchItems.size)
            searchCoverage = page.coverage
            searchProvidersPending = page.providersPending
            searchLoaded = true
            drainDeferredSearchEvents()
        } catch (_: Exception) {
            if (request == searchRequest) {
                searchError = "search_unavailable"
                searchLoaded = true
            }
        } finally {
            if (request == searchRequest) {
                searchLoading = false
            }
        }
    }

    /**
     * Reads the core's network snapshot and its configured entries.
     *
     * This is a read-only refresh. Counters and states are the core's own
     * observations; no value here implies that a transfer will succeed.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshNetwork() {
        val gateway = networkGateway
        if (gateway == null) {
            networkError = "core_unavailable"
            networkLoaded = true
            return
        }
        if (networkLoading) {
            return
        }
        networkLoading = true
        networkError = null
        try {
            networkStatus = gateway.status()
            networkDiagnosis = gateway.diagnose()
            networkBootstrap = gateway.bootstrap()
            networkRelays = gateway.relays()
            readNetworkPeers(gateway, reset = true)
            networkLoaded = true
        } catch (_: Exception) {
            networkError = "network_unavailable"
            networkLoaded = true
        } finally {
            networkLoading = false
        }
    }

    /** Reads the next peer page when the core reported one. */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun loadMoreNetworkPeers() {
        val gateway = networkGateway
        if (gateway == null || !networkHasMorePeers || networkLoading) {
            return
        }
        networkLoading = true
        networkError = null
        try {
            readNetworkPeers(gateway, reset = false)
        } catch (_: Exception) {
            networkError = "network_unavailable"
        } finally {
            networkLoading = false
        }
    }

    /**
     * Applies a pushed state change without waiting for a full refresh.
     *
     * The event carries the state snapshot only; the remaining counters are
     * refreshed by the next [refreshNetwork].
     */
    public fun applyNetworkState(event: NetworkEvent.StateChanged) {
        val current = networkStatus ?: return
        networkStatus =
            current.copy(
                state = event.state,
                peerCount = event.peerCount,
                transports = event.transports.ifEmpty { current.transports },
            )
        networkDiagnosis = networkDiagnosis?.copy(state = event.state)
    }

    /**
     * Re-reads status and the first peer page after the core reported a peer
     * connection change.
     *
     * The event is only a hint: the core owns the peer table, so the UI never
     * rebuilds rows from individual events.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshNetworkAfterPeerEvent() {
        val gateway = networkGateway ?: return
        if (networkLoading) {
            return
        }
        networkLoading = true
        try {
            networkStatus = gateway.status()
            networkDiagnosis = gateway.diagnose()
            readNetworkPeers(gateway, reset = true)
        } catch (_: Exception) {
            networkError = "network_unavailable"
        } finally {
            networkLoading = false
        }
    }

    private suspend fun readNetworkPeers(
        gateway: NetworkGateway,
        reset: Boolean,
    ) {
        if (reset) {
            networkPeerCursor = null
            networkPeers = emptyList()
            networkHasMorePeers = false
        }
        val page = gateway.peers(cursor = networkPeerCursor, limit = NETWORK_PAGE_SIZE)
        val collected = if (reset) page.peers else networkPeers + page.peers
        networkPeers = collected.take(NETWORK_MAX_PEERS)
        networkPeerTotal = page.total
        networkPeerCursor = page.nextCursor
        networkHasMorePeers = page.nextCursor != null && networkPeers.size < NETWORK_MAX_PEERS
    }

    /** Adds one bootstrap entry and returns true when the core accepted it. */
    public suspend fun addBootstrapNode(multiaddr: String): Boolean =
        updateNetworkList(
            multiaddr = multiaddr,
            command = { gateway, address -> gateway.addBootstrap(address) },
            apply = { updated -> networkBootstrap = updated },
        )

    /** Removes one bootstrap entry and returns true when the core accepted it. */
    public suspend fun removeBootstrapNode(multiaddr: String): Boolean =
        updateNetworkList(
            multiaddr = multiaddr,
            command = { gateway, address -> gateway.removeBootstrap(address) },
            apply = { updated -> networkBootstrap = updated },
        )

    /** Adds one community relay and returns true when the core accepted it. */
    public suspend fun addRelay(multiaddr: String): Boolean =
        updateNetworkList(
            multiaddr = multiaddr,
            command = { gateway, address -> gateway.addRelay(address) },
            apply = { updated -> networkRelays = updated },
        )

    /** Removes one community relay and returns true when the core accepted it. */
    public suspend fun removeRelay(multiaddr: String): Boolean =
        updateNetworkList(
            multiaddr = multiaddr,
            command = { gateway, address -> gateway.removeRelay(address) },
            apply = { updated -> networkRelays = updated },
        )

    /**
     * Asks the core to redial one peer, or every configured peer when null.
     *
     * The request is asynchronous. When the core is not running its networking
     * layer it refuses the request and this returns false; no connection is
     * attempted or implied.
     */
    public suspend fun reconnectNetworkPeer(peerId: String? = null): Boolean {
        val gateway = networkGateway
        if (gateway == null) {
            networkError = "core_unavailable"
            return false
        }
        networkCommandBusy = true
        networkError = null
        return try {
            gateway.reconnect(peerId)
            true
        } catch (_: Exception) {
            networkError = "network_command_failed"
            false
        } finally {
            networkCommandBusy = false
        }
    }

    /** Clears a displayed network error after the user acknowledges it. */
    public fun clearNetworkError() {
        networkError = null
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun updateNetworkList(
        multiaddr: String,
        command: suspend (NetworkGateway, String) -> List<String>,
        apply: (List<String>) -> Unit,
    ): Boolean {
        val gateway = networkGateway
        val address = multiaddr.trim()
        if (gateway == null || address.isEmpty()) {
            networkError = if (gateway == null) "core_unavailable" else "network_address_required"
            return false
        }
        networkCommandBusy = true
        networkError = null
        return try {
            apply(command(gateway, address))
            true
        } catch (_: Exception) {
            networkError = "network_command_failed"
            false
        } finally {
            networkCommandBusy = false
        }
    }

    /**
     * Reads every page of stored download rows.
     *
     * Completed downloads are promoted into the library and do not appear here.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshDownloads() {
        val gateway = downloadGateway
        if (gateway == null) {
            downloadsError = "core_unavailable"
            downloadsLoaded = true
            return
        }
        if (downloadsLoading) {
            return
        }
        downloadsLoading = true
        downloadsError = null
        try {
            val collected = mutableListOf<DownloadRecord>()
            var cursor: String? = null
            do {
                val page = gateway.list(cursor = cursor, limit = DOWNLOADS_PAGE_SIZE)
                collected += page.items
                cursor = page.nextCursor
            } while (cursor != null && collected.size < DOWNLOADS_MAX_ITEMS)
            downloads = collected.take(DOWNLOADS_MAX_ITEMS)
            downloadsLoaded = true
        } catch (_: Exception) {
            downloadsError = "downloads_unavailable"
            downloadsLoaded = true
        } finally {
            downloadsLoading = false
        }
    }

    /**
     * Starts a transfer from a publication or content ID and known peers.
     *
     * The core needs a running network and a connected source; without one it
     * returns `network_unavailable` and creates no row.
     */
    public suspend fun startDownload(
        publicationId: String? = null,
        contentId: String? = null,
        sources: List<String> = emptyList(),
    ): DownloadResult =
        runDownloadCommand(target = null) { gateway ->
            gateway.start(publicationId = publicationId, contentId = contentId, sources = sources)
        }

    /** Asks a running transfer to pause and keep its verified chunks. */
    public suspend fun pauseDownload(downloadId: String): DownloadResult =
        runDownloadCommand(target = downloadId) { gateway -> gateway.pause(downloadId) }

    /** Resumes a paused or failed transfer. */
    public suspend fun resumeDownload(
        downloadId: String,
        sources: List<String> = emptyList(),
    ): DownloadResult =
        runDownloadCommand(target = downloadId) { gateway ->
            gateway.resume(downloadId = downloadId, sources = sources)
        }

    /** Stops a transfer, deleting its partial bytes unless [keepPartial]. */
    public suspend fun cancelDownload(
        downloadId: String,
        keepPartial: Boolean = false,
    ): DownloadResult =
        runDownloadCommand(target = downloadId) { gateway ->
            gateway.cancel(downloadId = downloadId, keepPartial = keepPartial)
        }

    /** Removes an incomplete row and its partial bytes. */
    public suspend fun removeDownload(downloadId: String): DownloadResult =
        runDownloadCommand(target = downloadId) { gateway -> gateway.remove(downloadId) }

    /**
     * Applies one core download event to the visible rows.
     *
     * Progress never moves a row backwards, and a completed event removes it
     * because the core promotes the file into the library.
     */
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    public suspend fun applyDownloadEvent(event: DownloadEvent) {
        when (event) {
            is DownloadEvent.Started -> {
                upsertDownload(
                    DownloadRecord(
                        downloadId = event.downloadId,
                        contentId = event.contentId,
                        displayName = event.displayName,
                        expectedSize = event.totalBytes,
                        verifiedBytes = 0L,
                        state = DownloadState.DOWNLOADING,
                        sourcePeer = event.sourcePeer,
                        lastError = null,
                        createdAtEpochSeconds = 0L,
                        updatedAtEpochSeconds = 0L,
                        safety = event.safety,
                    ),
                )
            }

            is DownloadEvent.Resumed -> {
                upsertDownload(
                    DownloadRecord(
                        downloadId = event.downloadId,
                        contentId = event.contentId,
                        displayName = event.displayName,
                        expectedSize = event.totalBytes,
                        verifiedBytes = event.verifiedBytes,
                        state = DownloadState.DOWNLOADING,
                        sourcePeer = null,
                        lastError = null,
                        createdAtEpochSeconds = 0L,
                        updatedAtEpochSeconds = 0L,
                        safety = event.safety,
                    ),
                )
            }

            is DownloadEvent.Progress -> {
                updateDownload(event.downloadId) { record ->
                    record.copy(
                        expectedSize = if (event.totalBytes > 0L) event.totalBytes else record.expectedSize,
                        verifiedBytes = maxOf(record.verifiedBytes, event.verifiedBytes),
                        state = DownloadState.DOWNLOADING,
                        sourcePeer = event.sourcePeer ?: record.sourcePeer,
                    )
                }
            }

            is DownloadEvent.Paused -> {
                updateDownload(event.downloadId) { record ->
                    record.copy(
                        verifiedBytes = maxOf(record.verifiedBytes, event.verifiedBytes),
                        state = DownloadState.PAUSED,
                    )
                }
            }

            is DownloadEvent.Failed -> {
                updateDownload(event.downloadId) { record ->
                    record.copy(
                        verifiedBytes = maxOf(record.verifiedBytes, event.verifiedBytes),
                        state = DownloadState.FAILED,
                        lastError = event.code,
                    )
                }
            }

            is DownloadEvent.Cancelled -> {
                updateDownload(event.downloadId) { record -> record.copy(state = DownloadState.CANCELLED) }
            }

            is DownloadEvent.Removed -> {
                downloads = downloads.filterNot { record -> record.downloadId == event.downloadId }
            }

            is DownloadEvent.Completed -> {
                downloads = downloads.filterNot { record -> record.downloadId == event.downloadId }
                refreshLibrary()
            }
        }
    }

    private fun upsertDownload(record: DownloadRecord) {
        downloads =
            listOf(record) + downloads.filterNot { existing -> existing.downloadId == record.downloadId }
    }

    private fun updateDownload(
        downloadId: String,
        transform: (DownloadRecord) -> DownloadRecord,
    ) {
        downloads =
            downloads.map { record ->
                if (record.downloadId == downloadId) transform(record) else record
            }
    }

    @Suppress("TooGenericExceptionCaught", "ReturnCount")
    private suspend fun runDownloadCommand(
        target: String?,
        command: suspend (DownloadGateway) -> DownloadResult,
    ): DownloadResult {
        val gateway = downloadGateway ?: return DownloadResult.Failed("core_unavailable")
        if (downloadCommandRunning) {
            return DownloadResult.Failed("download_in_progress")
        }
        downloadCommandRunning = true
        downloadCommandTarget = target
        downloadCommandError = null
        return try {
            val result = command(gateway)
            when (result) {
                is DownloadResult.Done -> {
                    refreshDownloads()
                }

                is DownloadResult.Failed -> {
                    downloadCommandError = result.detail
                }
            }
            result
        } catch (_: Exception) {
            downloadCommandError = "download_unavailable"
            DownloadResult.Failed("download_unavailable")
        } finally {
            downloadCommandRunning = false
            downloadCommandTarget = null
        }
    }

    /**
     * Reads every page of explicitly hosted replicas.
     *
     * The listing is local. It never contacts a peer and does not imply that
     * any hosted file was announced or fetched.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun refreshReplicas() {
        val gateway = replicaGateway
        if (gateway == null) {
            replicasError = "core_unavailable"
            replicasLoaded = true
            return
        }
        if (replicasLoading) {
            return
        }
        replicasLoading = true
        replicasError = null
        try {
            val collected = mutableListOf<ReplicaRecord>()
            var cursor: String? = null
            var usage: ReplicaUsage? = null
            var hosting: HostingStatus? = null
            do {
                val page = gateway.list(cursor = cursor, limit = REPLICAS_PAGE_SIZE)
                collected += page.replicas
                usage = page.usage
                hosting = page.hosting
                cursor = page.nextCursor
            } while (cursor != null && collected.size < REPLICAS_MAX_ITEMS)
            replicas = collected.take(REPLICAS_MAX_ITEMS)
            replicaUsage = usage
            hostingStatus = hosting
            replicasLoaded = true
        } catch (_: Exception) {
            replicasError = "hosting_unavailable"
            replicasLoaded = true
        } finally {
            replicasLoading = false
        }
    }

    /** Re-reads the hosting policy without touching the replica rows. */
    public suspend fun refreshHosting() {
        val gateway = replicaGateway ?: return
        try {
            hostingStatus = gateway.hosting()
        } catch (_: Exception) {
            // The next listing reports the failure; keep the last known policy.
        }
    }

    /** Explicitly hosts a verified local publication. */
    public suspend fun hostPublication(publicationId: String): ReplicaResult =
        runReplicaCommand(target = publicationId) { gateway -> gateway.host(publicationId = publicationId) }

    /** Suspends hosting without deleting bytes or the original record. */
    public suspend fun pauseReplica(replicaId: String): ReplicaResult =
        runReplicaCommand(target = replicaId) { gateway -> gateway.pauseReplica(replicaId) }

    /** Re-verifies and resumes a paused or failed replica. */
    public suspend fun resumeReplica(replicaId: String): ReplicaResult =
        runReplicaCommand(target = replicaId) { gateway -> gateway.resumeReplica(replicaId) }

    /** Stops hosting and releases the local hosting reference. */
    public suspend fun removeReplica(replicaId: String): ReplicaResult =
        runReplicaCommand(target = replicaId) { gateway -> gateway.removeReplica(replicaId) }

    /** Starts an asynchronous full re-verification. */
    public suspend fun verifyReplica(replicaId: String): ReplicaResult =
        runReplicaCommand(target = replicaId) { gateway -> gateway.verifyReplica(replicaId) }

    /** Updates the persisted hosting limits and reports the new policy. */
    @Suppress("TooGenericExceptionCaught", "ReturnCount")
    public suspend fun setHostingLimits(
        uploadBytesPerSecond: Long? = null,
        allowMetered: Boolean? = null,
        batteryMinPercent: Int? = null,
    ): HostingResult {
        val gateway = replicaGateway ?: return HostingResult.Failed("core_unavailable")
        if (replicaCommandRunning) {
            return HostingResult.Failed("hosting_in_progress")
        }
        replicaCommandRunning = true
        replicaCommandTarget = null
        replicaCommandError = null
        return try {
            val result =
                gateway.setHosting(
                    uploadBytesPerSecond = uploadBytesPerSecond,
                    allowMetered = allowMetered,
                    batteryMinPercent = batteryMinPercent,
                )
            when (result) {
                is HostingResult.Done -> {
                    hostingStatus = result.hosting
                    applyHostingToRows(result.hosting)
                }

                is HostingResult.Failed -> {
                    replicaCommandError = result.detail
                }
            }
            result
        } catch (_: Exception) {
            replicaCommandError = "hosting_unavailable"
            HostingResult.Failed("hosting_unavailable")
        } finally {
            replicaCommandRunning = false
            replicaCommandTarget = null
        }
    }

    /**
     * Applies one core replica event to the visible rows.
     *
     * Rows are updated locally so the screen reacts immediately; the next
     * listing replaces them with the authoritative counts.
     */
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    public fun applyReplicaEvent(event: ReplicaEvent) {
        when (event) {
            is ReplicaEvent.Verifying -> {
                // The core keeps the previous state while verification runs.
            }

            is ReplicaEvent.Active -> {
                updateReplica(event.replicaId) { record ->
                    record.copy(
                        state = ReplicaState.ACTIVE,
                        announced = event.announced,
                        serving = hostingStatus?.servingAllowed ?: record.serving,
                        lastError = event.errorCode,
                        attributionPreserved = event.attributionPreserved,
                    )
                }
            }

            is ReplicaEvent.Failed -> {
                markReplicaFailed(event.replicaId, event.errorCode)
            }

            is ReplicaEvent.Paused -> {
                updateReplica(event.replicaId) { record ->
                    record.copy(state = ReplicaState.PAUSED, announced = false, serving = false)
                }
            }

            is ReplicaEvent.Resumed -> {
                updateReplica(event.replicaId) { record ->
                    record.copy(
                        state = ReplicaState.ACTIVE,
                        announced = false,
                        serving = hostingStatus?.servingAllowed ?: record.serving,
                    )
                }
            }

            is ReplicaEvent.Removed -> {
                replicas = replicas.filterNot { record -> record.replicaId == event.replicaId }
            }

            is ReplicaEvent.Verified -> {
                updateReplica(event.replicaId) { record ->
                    val state = event.state ?: record.state
                    record.copy(
                        state = state,
                        verifiedSizeBytes = event.verifiedSizeBytes ?: record.verifiedSizeBytes,
                        announced = event.announced,
                        lastCheckedAtMs = event.checkedAtMs ?: record.lastCheckedAtMs,
                        lastError = if (event.verified) null else event.errorCode,
                        serving = state == ReplicaState.ACTIVE && (hostingStatus?.servingAllowed ?: record.serving),
                    )
                }
            }

            is ReplicaEvent.VerificationFailed -> {
                markReplicaFailed(event.replicaId, event.errorCode)
            }

            is ReplicaEvent.Cancelled -> {
                // The row keeps the state it had before the operation.
            }

            is ReplicaEvent.MaintenanceCompleted -> {
                // A later listing picks up maintenance results.
            }

            is ReplicaEvent.LimitsChanged -> {
                hostingStatus = event.hosting
                applyHostingToRows(event.hosting)
            }
        }
        recomputeReplicaUsage()
    }

    private fun updateReplica(
        replicaId: String,
        transform: (ReplicaRecord) -> ReplicaRecord,
    ) {
        replicas =
            replicas.map { record ->
                if (record.replicaId == replicaId) transform(record) else record
            }
    }

    private fun markReplicaFailed(
        replicaId: String,
        errorCode: String?,
    ) {
        updateReplica(replicaId) { record ->
            record.copy(
                state = ReplicaState.VERIFICATION_FAILED,
                announced = false,
                serving = false,
                lastError = errorCode,
            )
        }
    }

    private fun applyHostingToRows(hosting: HostingStatus) {
        replicas =
            replicas.map { record ->
                record.copy(
                    serving = record.state == ReplicaState.ACTIVE && hosting.servingAllowed,
                )
            }
    }

    private fun recomputeReplicaUsage() {
        val current = replicaUsage ?: return
        replicaUsage =
            current.copy(
                totalCount = replicas.size,
                activeCount = replicas.count { record -> record.state == ReplicaState.ACTIVE },
                pausedCount = replicas.count { record -> record.state == ReplicaState.PAUSED },
                failedCount = replicas.count { record -> record.state == ReplicaState.VERIFICATION_FAILED },
                storageBytes = replicas.sumOf { record -> record.verifiedSizeBytes ?: 0L },
            )
    }

    @Suppress("TooGenericExceptionCaught", "ReturnCount")
    private suspend fun runReplicaCommand(
        target: String,
        command: suspend (ReplicaGateway) -> ReplicaResult,
    ): ReplicaResult {
        val gateway = replicaGateway ?: return ReplicaResult.Failed("core_unavailable")
        if (replicaCommandRunning) {
            return ReplicaResult.Failed("hosting_in_progress")
        }
        replicaCommandRunning = true
        replicaCommandTarget = target
        replicaCommandError = null
        return try {
            val result = command(gateway)
            when (result) {
                is ReplicaResult.Done -> {
                    result.hosting?.let { hosting -> hostingStatus = hosting }
                    result.usage?.let { usage -> replicaUsage = usage }
                    refreshReplicas()
                }

                is ReplicaResult.Failed -> {
                    replicaCommandError = result.detail
                }
            }
            result
        } catch (_: Exception) {
            replicaCommandError = "hosting_unavailable"
            ReplicaResult.Failed("hosting_unavailable")
        } finally {
            replicaCommandRunning = false
            replicaCommandTarget = null
        }
    }

    /**
     * Signs and stores the selected file, then refreshes both local lists.
     *
     * Without a connected peer the record is stored and served only on this
     * device; nothing is announced until a peer connects and you publish again.
     */
    public suspend fun publishSelected(
        displayName: String,
        description: String,
        category: PublicationCategory,
        tags: List<String>,
    ): PublishResult {
        val gateway = publicationGateway
        val selection = publishSelection
        val name = displayName.trim()
        val failure =
            when {
                gateway == null -> "core_unavailable"
                selection == null -> "no_file_selected"
                name.isEmpty() -> "display_name_required"
                publishing -> "publish_in_progress"
                else -> null
            }
        if (failure != null || gateway == null || selection == null) {
            publishError = failure
            return PublishResult.Failed(failure ?: "core_unavailable")
        }
        publishing = true
        publishError = null
        lastPublished = null
        return try {
            val result =
                gateway.publish(
                    PublishRequest(
                        contentId = selection.contentId,
                        displayName = name,
                        description = description.trim(),
                        category = category,
                        tags = normalizeTags(tags),
                    ),
                )
            when (result) {
                is PublishResult.Published -> {
                    lastPublished = result
                    publishSelection = null
                    refreshLibrary()
                    refreshPublications()
                    refreshExplore()
                }

                is PublishResult.Failed -> {
                    publishError = result.detail
                }
            }
            result
        } finally {
            publishing = false
        }
    }

    /**
     * Reads one publication for the details screen.
     *
     * A record this device signed opens from local storage. Anything else is
     * looked up on the network so a peer's publication can be opened and
     * downloaded; [publicationDetailsProviders] then lists the peers that
     * advertised the content. A record cached by an earlier lookup is shown as
     * remote even when the network is unreachable now.
     */
    @Suppress("TooGenericExceptionCaught")
    public suspend fun openPublication(publicationId: String) {
        publicationDetails = null
        publicationDetailsProviders = emptyList()
        publicationDetailsRemote = false
        publicationDownloadError = null
        val gateway = publicationGateway
        if (gateway == null) {
            publicationDetailsError = "core_unavailable"
            return
        }
        publicationDetailsLoading = true
        publicationDetailsError = null
        try {
            val cached = gateway.publication(publicationId)
            if (cached != null && cached.local) {
                publicationDetails = cached
                return
            }
            when (val lookup = gateway.lookup(publicationId)) {
                is PublicationLookup.Found -> {
                    publicationDetails = lookup.publication
                    publicationDetailsProviders = lookup.providers
                    publicationDetailsRemote = true
                }

                is PublicationLookup.Missing -> {
                    if (cached == null) {
                        publicationDetailsError = "not_found"
                    } else {
                        publicationDetails = cached
                        publicationDetailsRemote = true
                    }
                }

                is PublicationLookup.Failed -> {
                    if (cached == null) {
                        publicationDetailsError = "publication_unavailable"
                    } else {
                        publicationDetails = cached
                        publicationDetailsRemote = true
                    }
                }
            }
        } catch (_: Exception) {
            publicationDetails = null
            publicationDetailsError = "publication_unavailable"
        } finally {
            publicationDetailsLoading = false
        }
    }

    /**
     * Starts a download for the open remote publication from its known providers.
     *
     * The core needs a running network and a connected source, so a failure is
     * reported in [publicationDownloadError] and creates no row.
     */
    public suspend fun downloadOpenPublication(publicationId: String): DownloadResult {
        publicationDownloading = true
        publicationDownloadError = null
        try {
            val result =
                startDownload(
                    publicationId = publicationId,
                    sources = publicationDetailsProviders.map { provider -> provider.peerId },
                )
            if (result is DownloadResult.Failed) {
                publicationDownloadError = result.detail
            }
            return result
        } finally {
            publicationDownloading = false
        }
    }

    /**
     * Signs a tombstone for one local publication.
     *
     * Local bytes are retained; only this device stops serving the record.
     */
    @Suppress("ReturnCount")
    public suspend fun unpublishPublication(publicationId: String): UnpublishResult {
        val gateway = publicationGateway ?: return UnpublishResult.Failed("core_unavailable")
        if (unpublishing) {
            return UnpublishResult.Failed("unpublish_in_progress")
        }
        unpublishing = true
        unpublishFailed = false
        return try {
            val result = gateway.unpublish(publicationId)
            if (result is UnpublishResult.Unpublished) {
                refreshPublications()
                refreshExplore()
                openPublication(publicationId)
            } else {
                unpublishFailed = true
            }
            result
        } finally {
            unpublishing = false
        }
    }

    private fun normalizeTags(tags: List<String>): List<String> =
        tags
            .map { tag -> tag.trim() }
            .filter { tag -> tag.isNotEmpty() }
            .distinct()
            .take(MAX_PUBLICATION_TAGS)

    /**
     * Advances a first-launch shell that already has a real identity.
     *
     * The screen only moves once, when identity availability changes, so a
     * user can still open Welcome from Settings later.
     */
    public fun syncIdentityDestination() {
        if (!identityStatus.value.isReady || state.demoMode) {
            return
        }
        if (state.destination == AppDestination.Welcome ||
            state.destination == AppDestination.IdentitySetup
        ) {
            state = state.completeIdentityOnboarding(state.displayName)
        }
    }

    /** Changes and persists the appearance preference. */
    public fun setThemeMode(mode: ThemeMode) {
        state = state.setThemeMode(mode)
        themeStore.save(mode)
    }

    /** Changes the simulated content state. */
    public fun setPreviewScenario(scenario: PreviewScenario) {
        state = state.setPreviewScenario(scenario)
    }

    /** Changes the simulated global network state. */
    public fun setPreviewNetwork(network: PreviewNetworkState) {
        state = state.setPreviewNetwork(network)
    }

    /** Platform-saveable navigation and preference tokens. */
    public fun snapshotTokens(): List<String> = state.toPersistenceTokens()

    private companion object {
        const val LIBRARY_PAGE_SIZE: Int = 50
        const val LIBRARY_MAX_ITEMS: Int = 500
        const val PUBLICATIONS_PAGE_SIZE: Int = 50
        const val PUBLICATIONS_MAX_ITEMS: Int = 500
        const val EXPLORE_PAGE_SIZE: Int = 50
        const val EXPLORE_MAX_ITEMS: Int = 500
        const val SEARCH_PAGE_SIZE: Int = 20
        const val SEARCH_MAX_ITEMS: Int = 500
        const val SEARCH_EVENT_QUEUE_LIMIT: Int = 32
        const val NETWORK_PAGE_SIZE: Int = 64
        const val NETWORK_MAX_PEERS: Int = 512
        const val DOWNLOADS_PAGE_SIZE: Int = 50
        const val DOWNLOADS_MAX_ITEMS: Int = 500
        const val REPLICAS_PAGE_SIZE: Int = 50
        const val REPLICAS_MAX_ITEMS: Int = 500
        const val MAX_PUBLICATION_TAGS: Int = 10
    }
}

/** Remembers a controller for shells that do not need platform restoration. */
@Composable
public fun rememberNexusAppController(themeStore: ThemeStore): NexusAppController =
    remember(themeStore) { NexusAppController(themeStore) }
