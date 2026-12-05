package io.nexus.ui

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
import io.nexus.core.api.ImportReader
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
import io.nexus.presentation.NexusAppState
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.presentation.ThemeMode
import io.nexus.presentation.navigation.AppDestination
import io.nexus.ui.theme.InMemoryThemeStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("LargeClass")
class NexusAppControllerTest {
    @Test
    fun initialThemeComesFromTheStore() {
        val controller = NexusAppController(InMemoryThemeStore(ThemeMode.DARK))

        assertEquals(ThemeMode.DARK, controller.state.themeMode)
    }

    @Test
    fun themeSelectionIsPersisted() {
        val store = InMemoryThemeStore(ThemeMode.SYSTEM)
        val controller = NexusAppController(store)

        controller.setThemeMode(ThemeMode.LIGHT)

        assertEquals(ThemeMode.LIGHT, controller.state.themeMode)
        assertEquals(ThemeMode.LIGHT, store.load())
    }

    @Test
    fun onboardingStartsTheDemoOnExplore() {
        val controller = NexusAppController(InMemoryThemeStore())

        controller.startDemo("  Robin Chen  ")

        assertEquals(AppDestination.Explore, controller.state.destination)
        assertEquals("Robin Chen", controller.state.displayName)
        assertTrue(controller.state.demoMode)
        assertFalse(controller.state.canGoBack)
    }

    @Test
    fun navigationPushAndBackArePlatformFree() {
        val controller = NexusAppController(InMemoryThemeStore())
        controller.startDemo()

        controller.navigateTo(AppDestination.FileDetails("nx-demo"))
        assertTrue(controller.state.canGoBack)
        assertEquals(
            AppDestination.FileDetails("nx-demo"),
            controller.state.destination,
        )

        controller.back()
        assertEquals(AppDestination.Explore, controller.state.destination)
        assertFalse(controller.state.canGoBack)
    }

    @Test
    fun selectingASectionResetsItsBackStack() {
        val controller = NexusAppController(InMemoryThemeStore())
        controller.startDemo()
        controller.navigateTo(AppDestination.FileDetails("nx-demo"))

        controller.selectSection(AppDestination.Downloads)

        assertEquals(AppDestination.Downloads, controller.state.destination)
        assertEquals(AppDestination.Downloads, controller.state.activeSection)
        assertFalse(controller.state.canGoBack)
    }

    @Test
    fun previewControlsArePrototypeOnlyState() {
        val controller = NexusAppController(InMemoryThemeStore())

        controller.setPreviewScenario(PreviewScenario.ERROR)
        controller.setPreviewNetwork(PreviewNetworkState.OFFLINE)

        assertEquals(PreviewScenario.ERROR, controller.state.previewScenario)
        assertEquals(PreviewNetworkState.OFFLINE, controller.state.previewNetwork)
    }

    @Test
    fun snapshotTokensRestoreTheWholeControllerState() {
        val controller = NexusAppController(InMemoryThemeStore(ThemeMode.DARK))
        controller.startDemo("Robin Chen")
        controller.navigateTo(AppDestination.FileDetails("nx-demo"))
        controller.setPreviewScenario(PreviewScenario.OFFLINE)
        controller.setPreviewNetwork(PreviewNetworkState.DEGRADED)
        controller.setThemeMode(ThemeMode.LIGHT)

        val restoredState = NexusAppState.fromPersistenceTokens(controller.snapshotTokens())

        assertEquals(controller.state, restoredState)
    }

    @Test
    fun invalidSnapshotTokensFallBackSafely() {
        assertNull(NexusAppState.fromPersistenceTokens(listOf("broken")))
    }

    @Test
    fun inMemoryStoreStartsAtTheRequestedModeAndKeepsTheLastValue() {
        val store = InMemoryThemeStore(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, store.load())

        store.save(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, store.load())
    }

    @Test
    fun coreStatusComesFromTheShellRatherThanUiState() {
        val status = MutableStateFlow(CoreStatus.unavailable("native library is not available"))
        val controller = NexusAppController(InMemoryThemeStore(), coreStatus = status)

        assertEquals("native library is not available", controller.coreStatus.value.detail)
        assertFalse(controller.coreStatus.value.isReady)

        status.value = CoreStatus(CoreAvailability.READY, protocolVersion = "1.0")
        assertTrue(controller.coreStatus.value.isReady)
        assertEquals("1.0", controller.coreStatus.value.protocolVersion)
    }

    @Test
    fun identityCreationLandsOnExploreWithoutDemoMode() =
        runBlocking {
            val controller =
                NexusAppController(InMemoryThemeStore(), identityGateway = FakeIdentityGateway())

            val result = controller.createIdentity("  Ada Lovelace  ")

            assertTrue(result is IdentityCreationResult.Created)
            assertEquals(AppDestination.Explore, controller.state.destination)
            assertEquals("Ada Lovelace", controller.state.displayName)
            assertFalse(controller.state.demoMode)
            assertTrue(controller.identityStatus.value.isReady)
        }

    @Test
    fun identityCreationFailureKeepsTheUserOnOnboarding() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    initialState = NexusAppState.initial(),
                    identityGateway = FakeIdentityGateway(failNext = true),
                )

            val result = controller.createIdentity("Ada Lovelace")

            assertTrue(result is IdentityCreationResult.Failed)
            assertEquals(AppDestination.Welcome, controller.state.destination)
            assertFalse(controller.identityStatus.value.isReady)
            assertFalse(controller.creatingIdentity)
            assertTrue(controller.identityCreationFailed)
        }

    @Test
    fun aSuccessfulRetryClearsTheFailureFlag() =
        runBlocking {
            val gateway = FakeIdentityGateway(failNext = true)
            val controller =
                NexusAppController(InMemoryThemeStore(), identityGateway = gateway)

            controller.createIdentity("Ada Lovelace")
            assertTrue(controller.identityCreationFailed)

            gateway.failNext = false
            val result = controller.createIdentity("Ada Lovelace")

            assertTrue(result is IdentityCreationResult.Created)
            assertFalse(controller.identityCreationFailed)
            assertFalse(controller.creatingIdentity)
        }

    @Test
    fun creationWithoutAGatewayReportsFailureInsteadOfCrashing() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            val result = controller.createIdentity("Ada Lovelace")

            assertTrue(result is IdentityCreationResult.Failed)
            assertTrue(controller.identityCreationFailed)
        }

    @Test
    fun aReadyIdentitySkipsTheFirstLaunchWelcome() {
        val controller =
            NexusAppController(
                InMemoryThemeStore(),
                initialState = NexusAppState.initial(),
                identityGateway = FakeIdentityGateway(initial = IdentityStatus.ready("nx1ready")),
            )

        controller.syncIdentityDestination()

        assertEquals(AppDestination.Explore, controller.state.destination)
        assertFalse(controller.state.demoMode)
    }

    @Test
    fun importProgressReportsAFraction() {
        assertEquals(0.5f, ImportProgress(512, 1_024).fraction)
        assertEquals(0f, ImportProgress(1, 0).fraction)
        assertEquals(1f, ImportProgress(2_048, 1_024).fraction)
    }

    @Test
    fun theLibraryLoadsEveryPage() =
        runBlocking {
            val gateway =
                FakeLibraryGateway(
                    pages =
                        mutableListOf(
                            LibraryPage(listOf(libraryItem("a"), libraryItem("b")), "p1", 3),
                            LibraryPage(listOf(libraryItem("c")), null, 3),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), libraryGateway = gateway)

            controller.refreshLibrary()

            assertEquals(3, controller.libraryImports.size)
            assertEquals(3, controller.libraryTotal)
            assertTrue(controller.libraryLoaded)
            assertNull(controller.libraryError)
            assertFalse(controller.libraryLoading)
            assertEquals(2, gateway.listCalls)
        }

    @Test
    fun aLibraryListingFailureIsReportedWithoutThrowing() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    libraryGateway = FakeLibraryGateway(failListing = true),
                )

            controller.refreshLibrary()

            assertEquals("library_unavailable", controller.libraryError)
            assertTrue(controller.libraryLoaded)
            assertFalse(controller.libraryLoading)
            assertTrue(controller.libraryImports.isEmpty())
        }

    @Test
    fun theLibraryWithoutAGatewayReportsCoreUnavailable() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            controller.refreshLibrary()

            assertEquals("core_unavailable", controller.libraryError)
            assertTrue(controller.libraryLoaded)
        }

    @Test
    fun aSuccessfulImportRefreshesTheLibrary() =
        runBlocking {
            val gateway = FakeLibraryGateway()
            val controller = NexusAppController(InMemoryThemeStore(), libraryGateway = gateway)

            val result = controller.importFile(FakeImportSource())

            assertIs<ImportResult.Imported>(result)
            assertFalse(controller.importFailed)
            assertNull(controller.importingFileName)
            assertNull(controller.importProgress)
            assertEquals(1, gateway.listCalls)
        }

    @Test
    fun aFailedImportSetsTheFailureFlagAndSkipsTheRefresh() =
        runBlocking {
            val gateway = FakeLibraryGateway(importResult = ImportResult.Failed("io_error"))
            val controller = NexusAppController(InMemoryThemeStore(), libraryGateway = gateway)

            val result = controller.importFile(FakeImportSource())

            assertIs<ImportResult.Failed>(result)
            assertTrue(controller.importFailed)
            assertNull(controller.importingFileName)
            assertEquals(0, gateway.listCalls)
        }

    @Test
    fun importingWithoutAGatewayFailsInsteadOfCrashing() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            val result = controller.importFile(FakeImportSource())

            assertEquals(ImportResult.Failed("core_unavailable"), result)
            assertNull(controller.importingFileName)
        }

    @Test
    fun publicationsLoadEveryPage() =
        runBlocking {
            val gateway =
                FakePublicationGateway(
                    pages =
                        mutableListOf(
                            PublicationPage(listOf(localPublication("a"), localPublication("b")), "p1", 3),
                            PublicationPage(listOf(localPublication("c")), null, 3),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)

            controller.refreshPublications()

            assertEquals(3, controller.publications.size)
            assertEquals(3, controller.publicationsTotal)
            assertTrue(controller.publicationsLoaded)
            assertNull(controller.publicationsError)
            assertFalse(controller.publicationsLoading)
            assertEquals(2, gateway.listCalls)
        }

    @Test
    fun aPublicationListingFailureIsReportedWithoutThrowing() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway = FakePublicationGateway(failListing = true),
                )

            controller.refreshPublications()

            assertEquals("publications_unavailable", controller.publicationsError)
            assertTrue(controller.publicationsLoaded)
            assertFalse(controller.publicationsLoading)
            assertTrue(controller.publications.isEmpty())
        }

    @Test
    fun publicationsWithoutAGatewayReportCoreUnavailable() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            controller.refreshPublications()

            assertEquals("core_unavailable", controller.publicationsError)
            assertTrue(controller.publicationsLoaded)
        }

    @Test
    fun openPublicationFallsBackToANetworkLookup() =
        runBlocking {
            val provider =
                PublicationProvider(peerId = "12D3KooWProvider", addresses = listOf("/ip4/127.0.0.1/tcp/4001"))
            val gateway =
                FakePublicationGateway(
                    lookupResult =
                        PublicationLookup.Found(
                            publication = localPublication("remote"),
                            providers = listOf(provider),
                            source = "network",
                            stale = false,
                            conflict = false,
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)

            controller.openPublication("remote")

            assertEquals("remote", controller.publicationDetails?.publicationId)
            assertTrue(controller.publicationDetailsRemote)
            assertEquals(listOf(provider), controller.publicationDetailsProviders)
            assertNull(controller.publicationDetailsError)
            assertFalse(controller.publicationDetailsLoading)
            assertEquals(1, gateway.lookupCalls)
        }

    @Test
    fun openPublicationReportsAMissingLookup() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway = FakePublicationGateway(lookupResult = PublicationLookup.Missing()),
                )

            controller.openPublication("unknown")

            assertNull(controller.publicationDetails)
            assertFalse(controller.publicationDetailsRemote)
            assertEquals("not_found", controller.publicationDetailsError)
        }

    @Test
    fun openPublicationReportsALookupFailure() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway = FakePublicationGateway(lookupResult = PublicationLookup.Failed("offline")),
                )

            controller.openPublication("unknown")

            assertEquals("publication_unavailable", controller.publicationDetailsError)
        }

    @Test
    fun aCachedRemoteRecordOpensAsRemoteAndKeepsItsProviders() =
        runBlocking {
            val cached = localPublication("remote").copy(local = false)
            val provider = PublicationProvider("peer-a", emptyList())
            val gateway =
                FakePublicationGateway(
                    detail = cached,
                    lookupResult =
                        PublicationLookup.Found(
                            publication = cached,
                            providers = listOf(provider),
                            source = "network",
                            stale = false,
                            conflict = false,
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)

            controller.openPublication("remote")

            assertTrue(controller.publicationDetailsRemote)
            assertEquals(listOf(provider), controller.publicationDetailsProviders)
            assertEquals(1, gateway.lookupCalls)
        }

    @Test
    fun aCachedRemoteRecordStaysVisibleWhenTheLookupFails() =
        runBlocking {
            val cached = localPublication("remote").copy(local = false)
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway =
                        FakePublicationGateway(
                            detail = cached,
                            lookupResult = PublicationLookup.Failed("offline"),
                        ),
                )

            controller.openPublication("remote")

            assertEquals(cached, controller.publicationDetails)
            assertTrue(controller.publicationDetailsRemote)
            assertTrue(controller.publicationDetailsProviders.isEmpty())
            assertNull(controller.publicationDetailsError)
        }

    @Test
    fun downloadingAnOpenRemotePublicationUsesEveryProviderPeer() =
        runBlocking {
            val gateway =
                FakePublicationGateway(
                    lookupResult =
                        PublicationLookup.Found(
                            publication = localPublication("remote"),
                            providers =
                                listOf(
                                    PublicationProvider("peer-a", emptyList()),
                                    PublicationProvider("peer-b", emptyList()),
                                ),
                            source = "network",
                            stale = false,
                            conflict = false,
                        ),
                )
            val downloads = FakeDownloadGateway()
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway = gateway,
                    downloadGateway = downloads,
                )

            controller.openPublication("remote")
            val result = controller.downloadOpenPublication("remote")

            assertTrue(result is DownloadResult.Done)
            assertEquals(listOf("peer-a", "peer-b"), downloads.lastSources)
            assertFalse(controller.publicationDownloading)
            assertNull(controller.publicationDownloadError)
        }

    @Test
    fun exploreLoadsEveryPageAndKeepsCoverage() =
        runBlocking {
            val gateway =
                FakeExploreGateway(
                    pages =
                        mutableListOf(
                            explorePage(listOf(exploreItem("a"), exploreItem("b")), nextCursor = "p1"),
                            explorePage(listOf(exploreItem("c")), nextCursor = null),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), exploreGateway = gateway)

            controller.refreshExplore()

            assertEquals(2, controller.exploreItems.size)
            assertTrue(controller.exploreLoaded)
            assertNull(controller.exploreError)
            assertFalse(controller.exploreLoading)
            assertTrue(controller.exploreHasMore)
            assertEquals(ExploreMode.RECENT, gateway.lastMode)
            assertEquals(1, gateway.calls)
            assertEquals(PublicationCategory.DOCUMENTS, controller.exploreCategories.single().category)
            assertEquals(2, controller.exploreCategories.single().count)

            controller.loadMoreExplore()

            assertEquals(3, controller.exploreItems.size)
            assertEquals("p1", gateway.lastCursor)
            assertFalse(controller.exploreHasMore)
            assertEquals(2, gateway.calls)
            assertEquals("Local verified index", controller.exploreCoverage?.label)
        }

    @Test
    fun changingExploreModeOrCategoryRestartsFromTheFirstPage() =
        runBlocking {
            val gateway = FakeExploreGateway()
            val controller = NexusAppController(InMemoryThemeStore(), exploreGateway = gateway)

            controller.selectExploreMode(ExploreMode.RANDOM)
            controller.selectExploreCategory(PublicationCategory.DOCUMENTS)

            assertEquals(ExploreMode.RANDOM, controller.exploreMode)
            assertEquals(PublicationCategory.DOCUMENTS, controller.exploreCategory)
            assertEquals(ExploreMode.RANDOM, gateway.lastMode)
            assertEquals(PublicationCategory.DOCUMENTS, gateway.lastCategory)
            assertNull(gateway.lastCursor)
            assertEquals(2, gateway.calls)
        }

    @Test
    fun anExploreFailureIsReportedWithoutThrowing() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    exploreGateway = FakeExploreGateway(fail = true),
                )

            controller.refreshExplore()

            assertEquals("explore_unavailable", controller.exploreError)
            assertTrue(controller.exploreLoaded)
            assertFalse(controller.exploreLoading)
            assertTrue(controller.exploreItems.isEmpty())
        }

    @Test
    fun exploreWithoutAGatewayReportsCoreUnavailable() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            controller.refreshExplore()

            assertEquals("core_unavailable", controller.exploreError)
            assertTrue(controller.exploreLoaded)
        }

    @Test
    fun searchLoadsPagesAndKeepsCoverage() =
        runBlocking {
            val gateway =
                FakeSearchGateway(
                    pages =
                        mutableListOf(
                            searchPage(listOf(searchItem("a"), searchItem("b")), nextCursor = "p1"),
                            searchPage(listOf(searchItem("c")), nextCursor = null),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)

            controller.search("  garden  ")

            assertEquals("garden", controller.searchQuery)
            assertEquals(2, controller.searchItems.size)
            assertTrue(controller.searchLoaded)
            assertNull(controller.searchError)
            assertFalse(controller.searchLoading)
            assertTrue(controller.searchHasMore)
            assertEquals(7, controller.searchTotalMatches)
            assertEquals("garden", gateway.lastRequest?.query)
            assertEquals(SearchSort.RELEVANCE, gateway.lastRequest?.sort)
            assertNull(gateway.lastCursor)
            assertEquals(1, gateway.calls)
            assertEquals("Local verified index", controller.searchCoverage?.label)

            controller.loadMoreSearch()

            assertEquals(3, controller.searchItems.size)
            assertEquals("p1", gateway.lastCursor)
            assertFalse(controller.searchHasMore)
            assertEquals(2, gateway.calls)
        }

    @Test
    fun searchEventsMergeProviderRowsAndKeepFinalCoverage() =
        runBlocking {
            val gateway = FakeSearchGateway(pages = mutableListOf(searchPage(listOf(searchItem("a")))))
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)
            val local = searchItem("a")
            controller.search("garden")

            val provider = searchItem("b").copy(source = SearchSource.PROVIDER)
            val coverage = distributedCoverage()
            controller.applySearchEvent(
                SearchEvent.ResultPage(
                    opId = 41,
                    queryHash = "hash",
                    providerId = "peer-index",
                    items = listOf(provider, local.copy(title = "Duplicate row")),
                    conflicts =
                        listOf(
                            SearchConflictUpdate(
                                kind = SearchKind.PUBLICATION,
                                recordId = "record-b",
                                conflicts = listOf(SearchConflict("revision_conflict", "newer revision")),
                            ),
                        ),
                    coverage = coverage,
                ),
            )

            assertEquals(listOf("record-a", "record-b"), controller.searchItems.map { it.recordId })
            assertEquals(SearchSource.PROVIDER, controller.searchItems[1].source)
            assertEquals(
                "newer revision",
                controller.searchItems[1]
                    .conflicts
                    .single()
                    .detail,
            )
            assertEquals(7, controller.searchTotalMatches)
            assertEquals("Distributed index", controller.searchCoverage?.label)
            assertTrue(controller.searchProvidersPending)

            controller.applySearchEvent(
                SearchEvent.Completed(
                    opId = 41,
                    queryHash = "hash",
                    coverage = coverage,
                    newResults = 1,
                    rejectedRecords = 0,
                    ignoredRecords = 0,
                    conflictCount = 1,
                    cancelled = true,
                    elapsedMillis = 1_200,
                ),
            )

            assertFalse(controller.searchProvidersPending)
            assertTrue(controller.searchCancelled)
            assertEquals(2, controller.searchCoverage?.providersSucceeded)
        }

    @Test
    fun providerOnlyResultsAppearWhileProvidersArePending() =
        runBlocking {
            val gateway = FakeSearchGateway(pages = mutableListOf(searchPage(emptyList())))
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)
            controller.search("garden")
            assertTrue(controller.searchItems.isEmpty())
            assertFalse(controller.searchProvidersPending)

            val coverage = distributedCoverage()
            controller.applySearchEvent(
                SearchEvent.ResultPage(
                    opId = 41,
                    queryHash = "hash",
                    providerId = "peer-index",
                    items = listOf(searchItem("b").copy(source = SearchSource.PROVIDER)),
                    conflicts = emptyList(),
                    coverage = coverage,
                ),
            )

            assertEquals(listOf("record-b"), controller.searchItems.map { it.recordId })
            assertTrue(controller.searchProvidersPending)

            controller.applySearchEvent(
                SearchEvent.Completed(
                    opId = 41,
                    queryHash = "hash",
                    coverage = coverage,
                    newResults = 1,
                    rejectedRecords = 0,
                    ignoredRecords = 0,
                    conflictCount = 0,
                    cancelled = false,
                    elapsedMillis = 25,
                ),
            )

            assertFalse(controller.searchProvidersPending)
            assertFalse(controller.searchCancelled)

            controller.clearSearch()
            assertTrue(controller.searchItems.isEmpty())
            assertFalse(controller.searchProvidersPending)
            assertFalse(controller.searchCancelled)
        }

    @Test
    fun searchEventsForAnotherOperationOrQueryAreIgnored() =
        runBlocking {
            val gateway = FakeSearchGateway(pages = mutableListOf(searchPage(listOf(searchItem("a")))))
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)
            controller.search("garden")

            controller.applySearchEvent(
                SearchEvent.ResultPage(
                    opId = 99,
                    queryHash = "hash",
                    providerId = "peer-stale",
                    items = listOf(searchItem("stale")),
                    conflicts = emptyList(),
                    coverage = distributedCoverage(),
                ),
            )
            controller.applySearchEvent(
                SearchEvent.ResultPage(
                    opId = 41,
                    queryHash = "other-hash",
                    providerId = "peer-other",
                    items = listOf(searchItem("other")),
                    conflicts = emptyList(),
                    coverage = distributedCoverage(),
                ),
            )

            assertEquals(listOf("record-a"), controller.searchItems.map { it.recordId })
            assertFalse(controller.searchProvidersPending)
        }

    @Test
    fun searchEventArrivingBeforeThePageIsReplayedAfterIt() =
        runBlocking {
            var controller: NexusAppController? = null
            val coverage = distributedCoverage()
            val gateway =
                object : SearchGateway {
                    override suspend fun search(
                        request: SearchRequest,
                        cursor: String?,
                        limit: Int,
                    ): SearchPage {
                        controller?.applySearchEvent(
                            SearchEvent.Completed(
                                opId = 41,
                                queryHash = "hash",
                                coverage = coverage,
                                newResults = 0,
                                rejectedRecords = 0,
                                ignoredRecords = 0,
                                conflictCount = 0,
                                cancelled = true,
                                elapsedMillis = 50,
                            ),
                        )
                        return searchPage(listOf(searchItem("a")))
                    }

                    override suspend fun cancel(opId: Long): SearchCancelResult =
                        SearchCancelResult(opId, SearchCancelOutcome.ALREADY_TERMINAL, false)
                }
            val created = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)
            controller = created

            created.search("garden")

            assertTrue(created.searchCancelled)
            assertEquals("Distributed index", created.searchCoverage?.label)
            assertFalse(created.searchProvidersPending)
        }

    @Test
    fun cancellingSearchTargetsTheCurrentOperation() =
        runBlocking {
            val gateway = FakeSearchGateway(pages = mutableListOf(searchPage(listOf(searchItem("a")))))
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)
            controller.search("garden")

            controller.cancelSearch()

            assertEquals(41L, gateway.cancelledOpId)
            assertFalse(controller.searchCancelling)

            val missing = NexusAppController(InMemoryThemeStore())
            missing.cancelSearch()
        }

    @Test
    fun changingSearchSortOrCategoryRestartsFromTheFirstPage() =
        runBlocking {
            val gateway = FakeSearchGateway()
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)

            controller.search("garden")
            controller.setSearchSort(SearchSort.AVAILABILITY)
            controller.setSearchCategory(PublicationCategory.DOCUMENTS)

            assertEquals(SearchSort.AVAILABILITY, controller.searchSort)
            assertEquals(PublicationCategory.DOCUMENTS, controller.searchCategory)
            assertEquals(SearchSort.AVAILABILITY, gateway.lastRequest?.sort)
            assertEquals(PublicationCategory.DOCUMENTS, gateway.lastRequest?.category)
            assertNull(gateway.lastCursor)
            assertEquals(3, gateway.calls)
        }

    @Test
    fun aBlankSearchClearsRowsAndFiltersWithoutCallingTheCore() =
        runBlocking {
            val gateway = FakeSearchGateway()
            val controller = NexusAppController(InMemoryThemeStore(), searchGateway = gateway)

            controller.search("garden")
            controller.clearSearch()
            controller.search("   ")

            assertEquals("", controller.searchQuery)
            assertTrue(controller.searchItems.isEmpty())
            assertNull(controller.searchCoverage)
            assertEquals(0, controller.searchTotalMatches)
            assertTrue(controller.searchLoaded)
            assertEquals(1, gateway.calls)
        }

    @Test
    fun searchFailuresAndAMissingGatewayAreReportedWithoutThrowing() =
        runBlocking {
            val failing = NexusAppController(InMemoryThemeStore(), searchGateway = FakeSearchGateway(fail = true))
            failing.search("garden")
            assertEquals("search_unavailable", failing.searchError)
            assertTrue(failing.searchLoaded)
            assertFalse(failing.searchLoading)

            val missing = NexusAppController(InMemoryThemeStore())
            missing.search("garden")
            assertEquals("core_unavailable", missing.searchError)
            assertTrue(missing.searchLoaded)
        }

    @Test
    fun networkRefreshLoadsStatusPeersAndEntryPoints() =
        runBlocking {
            val gateway = FakeNetworkGateway()
            val controller = NexusAppController(InMemoryThemeStore(), networkGateway = gateway)

            controller.refreshNetwork()

            assertEquals(NetworkState.DISABLED, controller.networkStatus?.state)
            assertEquals(NetworkConnectivity.DISABLED, controller.networkStatus?.connectivity)
            assertEquals(NatReachability.DISABLED, controller.networkStatus?.natStatus)
            assertEquals(1, controller.networkPeers.size)
            assertEquals(1, controller.networkPeerTotal)
            assertEquals(listOf(BOOTSTRAP_ADDRESS), controller.networkBootstrap)
            assertEquals(listOf(RELAY_ADDRESS), controller.networkRelays)
            assertEquals("Networking is disabled.", controller.networkDiagnosis?.hint)
            assertTrue(controller.networkLoaded)
            assertFalse(controller.networkLoading)
            assertNull(controller.networkError)
            assertEquals(1, gateway.statusCalls)
        }

    @Test
    fun networkSettingsCommandsApplyReturnedListsAndRejectBlankInput() =
        runBlocking {
            val gateway = FakeNetworkGateway()
            val controller = NexusAppController(InMemoryThemeStore(), networkGateway = gateway)
            controller.refreshNetwork()

            assertTrue(controller.addBootstrapNode("  $SECOND_BOOTSTRAP  "))
            assertEquals(SECOND_BOOTSTRAP, gateway.lastBootstrap)
            assertEquals(listOf(BOOTSTRAP_ADDRESS, SECOND_BOOTSTRAP), controller.networkBootstrap)

            assertTrue(controller.removeBootstrapNode(SECOND_BOOTSTRAP))
            assertEquals(listOf(BOOTSTRAP_ADDRESS), controller.networkBootstrap)

            val bootstrapCalls = gateway.bootstrapCalls
            assertFalse(controller.addBootstrapNode("   "))
            assertEquals("network_address_required", controller.networkError)
            assertEquals(bootstrapCalls, gateway.bootstrapCalls)

            assertTrue(controller.addRelay(SECOND_RELAY))
            assertEquals(SECOND_RELAY, gateway.lastRelay)
            assertEquals(listOf(RELAY_ADDRESS, SECOND_RELAY), controller.networkRelays)

            assertTrue(controller.reconnectNetworkPeer("peer-a"))
            assertEquals("peer-a", gateway.lastReconnect)
            assertTrue(gateway.reconnectAccepted)
        }

    @Test
    fun networkFailuresAndAMissingGatewayAreReportedWithoutThrowing() =
        runBlocking {
            val failing = NexusAppController(InMemoryThemeStore(), networkGateway = FakeNetworkGateway(fail = true))
            failing.refreshNetwork()
            assertEquals("network_unavailable", failing.networkError)
            assertTrue(failing.networkLoaded)
            assertFalse(failing.networkLoading)

            val missing = NexusAppController(InMemoryThemeStore())
            missing.refreshNetwork()
            assertEquals("core_unavailable", missing.networkError)
            assertTrue(missing.networkLoaded)
        }

    @Test
    fun aPushedNetworkStateUpdatesTheLoadedSnapshot() =
        runBlocking {
            val gateway = FakeNetworkGateway()
            val controller = NexusAppController(InMemoryThemeStore(), networkGateway = gateway)
            controller.refreshNetwork()

            controller.applyNetworkState(
                NetworkEvent.StateChanged(
                    state = NetworkState.ONLINE,
                    peerCount = 2,
                    transports = listOf("quic"),
                    reason = null,
                ),
            )

            assertEquals(NetworkState.ONLINE, controller.networkStatus?.state)
            assertEquals(2, controller.networkStatus?.peerCount)
            assertEquals(listOf("quic"), controller.networkStatus?.transports)
            assertEquals(NetworkState.ONLINE, controller.networkDiagnosis?.state)
        }

    @Test
    fun aPeerEventRefreshesStatusAndTheFirstPeerPage() =
        runBlocking {
            val gateway = FakeNetworkGateway()
            val controller = NexusAppController(InMemoryThemeStore(), networkGateway = gateway)
            controller.refreshNetwork()
            val calls = gateway.statusCalls

            controller.refreshNetworkAfterPeerEvent()

            assertEquals(calls + 1, gateway.statusCalls)
            assertEquals(1, controller.networkPeers.size)
            assertFalse(controller.networkLoading)
            assertNull(controller.networkError)
        }

    @Test
    fun aPushedStateIsIgnoredBeforeTheFirstSnapshot() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore(), networkGateway = FakeNetworkGateway())

            controller.applyNetworkState(
                NetworkEvent.StateChanged(NetworkState.ONLINE, 1, listOf("quic"), null),
            )

            assertNull(controller.networkStatus)
        }

    @Test
    fun publishingWithoutASelectionFails() =
        runBlocking {
            val gateway = FakePublicationGateway()
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)

            val result = controller.publishSelected("Notes", "", PublicationCategory.OTHER, emptyList())

            assertEquals(PublishResult.Failed("no_file_selected"), result)
            assertEquals(0, gateway.publishCalls)
        }

    @Test
    fun aSuccessfulPublishRefreshesBothListsAndNormalizesTags() =
        runBlocking {
            val gateway = FakePublicationGateway()
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    libraryGateway = FakeLibraryGateway(),
                    publicationGateway = gateway,
                )
            controller.selectPublishFile(libraryItem("notes"))

            val result =
                controller.publishSelected(
                    displayName = "Notes",
                    description = "A note",
                    category = PublicationCategory.DOCUMENTS,
                    tags = listOf(" a ", "a", "b"),
                )

            assertIs<PublishResult.Published>(result)
            assertEquals(1, gateway.publishCalls)
            assertEquals("Notes", gateway.lastRequest?.displayName)
            assertEquals(listOf("a", "b"), gateway.lastRequest?.tags)
            assertNull(controller.publishSelection)
            assertFalse(controller.publishing)
            assertNull(controller.publishError)
            assertEquals(result, controller.lastPublished)
            assertEquals(1, gateway.listCalls)
        }

    @Test
    fun aFailedPublishKeepsTheSelectionAndReportsTheError() =
        runBlocking {
            val gateway = FakePublicationGateway(publishResult = PublishResult.Failed("network_disabled"))
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)
            controller.selectPublishFile(libraryItem("notes"))

            val result = controller.publishSelected("Notes", "", PublicationCategory.OTHER, emptyList())

            assertIs<PublishResult.Failed>(result)
            assertEquals("network_disabled", controller.publishError)
            assertEquals("notes.txt", controller.publishSelection?.displayName)
            assertNull(controller.lastPublished)
        }

    @Test
    fun openingAndUnpublishingAPublicationRefreshesTheDetails() =
        runBlocking {
            val detail = localPublication("pub-1")
            val gateway = FakePublicationGateway(detail = detail)
            val controller = NexusAppController(InMemoryThemeStore(), publicationGateway = gateway)

            controller.openPublication("pub-1")
            assertEquals(detail, controller.publicationDetails)

            val result = controller.unpublishPublication("pub-1")

            assertIs<UnpublishResult.Unpublished>(result)
            assertEquals(1, gateway.unpublishCalls)
            assertFalse(controller.unpublishing)
            assertFalse(controller.unpublishFailed)
        }

    @Test
    fun anUnknownPublicationReportsNotFound() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    publicationGateway =
                        FakePublicationGateway(
                            detail = null,
                            lookupResult = PublicationLookup.Missing(),
                        ),
                )

            controller.openPublication("missing")

            assertNull(controller.publicationDetails)
            assertEquals("not_found", controller.publicationDetailsError)
            assertFalse(controller.publicationDetailsLoading)
        }

    @Test
    fun downloadsLoadEveryPageAndExposeProgress() =
        runBlocking {
            val gateway =
                FakeDownloadGateway(
                    pages =
                        mutableListOf(
                            DownloadPage(listOf(downloadRecord("a", 1_024)), "p1"),
                            DownloadPage(listOf(downloadRecord("b", 1_024)), null),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), downloadGateway = gateway)

            controller.refreshDownloads()

            assertEquals(2, controller.downloads.size)
            assertEquals(0.25f, controller.downloads.first().progress)
            assertTrue(controller.downloadsLoaded)
            assertNull(controller.downloadsError)
            assertFalse(controller.downloadsLoading)
            assertEquals(2, gateway.listCalls)
        }

    @Test
    fun aDownloadListingFailureIsReportedWithoutThrowing() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    downloadGateway = FakeDownloadGateway(failList = true),
                )

            controller.refreshDownloads()

            assertEquals("downloads_unavailable", controller.downloadsError)
            assertTrue(controller.downloadsLoaded)
            assertFalse(controller.downloadsLoading)
        }

    @Test
    fun downloadsWithoutAGatewayReportCoreUnavailable() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            controller.refreshDownloads()

            assertEquals("core_unavailable", controller.downloadsError)
            assertTrue(controller.downloadsLoaded)
        }

    @Test
    fun aRefusedDownloadCommandKeepsTheRowsAndReportsTheReason() =
        runBlocking {
            val gateway =
                FakeDownloadGateway(
                    pages = mutableListOf(DownloadPage(listOf(downloadRecord("a", 512)), null)),
                    commandResult = DownloadResult.Failed("network_unavailable"),
                )
            val controller = NexusAppController(InMemoryThemeStore(), downloadGateway = gateway)
            controller.refreshDownloads()

            val result = controller.resumeDownload("dl-a")

            assertEquals(DownloadResult.Failed("network_unavailable"), result)
            assertEquals("network_unavailable", controller.downloadCommandError)
            assertEquals(1, controller.downloads.size)
            assertFalse(controller.downloadCommandRunning)
        }

    @Test
    fun progressEventsAdvanceRowsWithoutGoingBackwards() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    downloadGateway = FakeDownloadGateway(),
                )
            controller.applyDownloadEvent(
                DownloadEvent.Started(
                    downloadId = "dl-a",
                    contentId = "content-a",
                    totalBytes = 4_096,
                    totalChunks = 16,
                    sourcePeer = "peer-1",
                    sources = listOf("peer-1"),
                    publicationId = null,
                    displayName = "a.bin",
                    safety = downloadSafety(),
                ),
            )

            controller.applyDownloadEvent(
                DownloadEvent.Progress("dl-a", 2_048, 4_096, 65_536, 8, 16, "peer-1"),
            )
            controller.applyDownloadEvent(
                DownloadEvent.Progress("dl-a", 1_024, 4_096, 65_536, 4, 16, "peer-1"),
            )

            val record = controller.downloads.single()
            assertEquals(2_048L, record.verifiedBytes)
            assertEquals(DownloadState.DOWNLOADING, record.state)
            assertEquals(0.5f, record.progress)
        }

    @Test
    fun aCompletedEventRemovesTheRowAndRefreshesTheLibrary() =
        runBlocking {
            val library = FakeLibraryGateway(pages = mutableListOf(LibraryPage(emptyList(), null, 0)))
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    libraryGateway = library,
                    downloadGateway = FakeDownloadGateway(),
                )
            controller.applyDownloadEvent(
                DownloadEvent.Started(
                    downloadId = "dl-a",
                    contentId = "content-a",
                    totalBytes = 4_096,
                    totalChunks = 16,
                    sourcePeer = "peer-1",
                    sources = listOf("peer-1"),
                    publicationId = null,
                    displayName = "a.bin",
                    safety = downloadSafety(),
                ),
            )

            controller.applyDownloadEvent(
                DownloadEvent.Completed("dl-a", "content-a", 4_096, "a.bin", downloadSafety()),
            )

            assertTrue(controller.downloads.isEmpty())
            assertEquals(1, library.listCalls)
        }

    @Test
    fun replicasLoadEveryPageWithUsageAndHosting() =
        runBlocking {
            val first = replicaRecord("a", announced = false)
            val second = replicaRecord("b", announced = true)
            val gateway =
                FakeReplicaGateway(
                    pages =
                        mutableListOf(
                            replicaPage(listOf(first), "1"),
                            replicaPage(listOf(second), null, replicaUsage(listOf(first, second))),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), replicaGateway = gateway)

            controller.refreshReplicas()

            assertEquals(2, controller.replicas.size)
            assertTrue(controller.replicasLoaded)
            assertNull(controller.replicasError)
            assertFalse(controller.replicasLoading)
            assertEquals(2, gateway.listCalls)
            assertEquals(2, controller.replicaUsage?.totalCount)
            assertEquals(1_048_576L, controller.hostingStatus?.limits?.uploadBytesPerSecond)
        }

    @Test
    fun aReplicaListingFailureIsReportedWithoutThrowing() =
        runBlocking {
            val controller =
                NexusAppController(
                    InMemoryThemeStore(),
                    replicaGateway = FakeReplicaGateway(failList = true),
                )

            controller.refreshReplicas()

            assertEquals("hosting_unavailable", controller.replicasError)
            assertTrue(controller.replicasLoaded)
            assertFalse(controller.replicasLoading)
        }

    @Test
    fun replicasWithoutAGatewayReportCoreUnavailable() =
        runBlocking {
            val controller = NexusAppController(InMemoryThemeStore())

            controller.refreshReplicas()

            assertEquals("core_unavailable", controller.replicasError)
            assertTrue(controller.replicasLoaded)
        }

    @Test
    fun aRefusedReplicaCommandKeepsRowsAndReportsTheReason() =
        runBlocking {
            val gateway =
                FakeReplicaGateway(
                    pages = mutableListOf(replicaPage(listOf(replicaRecord("a")), null)),
                    commandResult = ReplicaResult.Failed("verification_failed"),
                )
            val controller = NexusAppController(InMemoryThemeStore(), replicaGateway = gateway)
            controller.refreshReplicas()

            val result = controller.resumeReplica("r-a")

            assertEquals(ReplicaResult.Failed("verification_failed"), result)
            assertEquals("verification_failed", controller.replicaCommandError)
            assertEquals(1, controller.replicas.size)
            assertFalse(controller.replicaCommandRunning)
        }

    @Test
    fun hostingLimitChangesBlockServingImmediately() =
        runBlocking {
            val gateway =
                FakeReplicaGateway(
                    pages = mutableListOf(replicaPage(listOf(replicaRecord("a")), null)),
                    hostingCommandResult =
                        HostingResult.Done(
                            hostingStatus(servingAllowed = false, blocked = HostingBlockedReason.METERED_NETWORK),
                        ),
                )
            val controller = NexusAppController(InMemoryThemeStore(), replicaGateway = gateway)
            controller.refreshReplicas()

            val result = controller.setHostingLimits(allowMetered = false)

            assertIs<HostingResult.Done>(result)
            assertFalse(controller.hostingStatus?.servingAllowed ?: true)
            assertFalse(controller.replicas.single().serving)
            assertFalse(controller.replicaCommandRunning)
        }

    @Test
    fun replicaEventsUpdateRowsAndPolicy() =
        runBlocking {
            val gateway =
                FakeReplicaGateway(
                    pages = mutableListOf(replicaPage(listOf(replicaRecord("a")), null)),
                )
            val controller = NexusAppController(InMemoryThemeStore(), replicaGateway = gateway)
            controller.refreshReplicas()
            controller.applyReplicaEvent(
                ReplicaEvent.Active(
                    replicaId = "r-a",
                    contentId = "content-a",
                    announced = true,
                    verified = true,
                    attributionPreserved = true,
                    errorCode = null,
                ),
            )
            assertEquals(ReplicaState.ACTIVE, controller.replicas.single().state)
            assertTrue(controller.replicas.single().announced)

            controller.applyReplicaEvent(
                ReplicaEvent.LimitsChanged(
                    hosting = hostingStatus(servingAllowed = false, blocked = HostingBlockedReason.BATTERY_LOW),
                ),
            )
            assertFalse(controller.replicas.single().serving)
            assertEquals(HostingBlockedReason.BATTERY_LOW, controller.hostingStatus?.blockedReason)

            controller.applyReplicaEvent(
                ReplicaEvent.VerificationFailed("r-a", "content-a", "hash_mismatch"),
            )
            assertEquals(ReplicaState.VERIFICATION_FAILED, controller.replicas.single().state)
            assertEquals("hash_mismatch", controller.replicas.single().lastError)

            controller.applyReplicaEvent(ReplicaEvent.Removed("r-a", "content-a", true, true))
            assertTrue(controller.replicas.isEmpty())
        }

    private fun localPublication(id: String): LocalPublication =
        LocalPublication(
            publicationId = id,
            contentId = "content-$id",
            title = "Title $id",
            filename = "$id.txt",
            description = null,
            category = PublicationCategory.DOCUMENTS,
            sizeBytes = 8,
            tags = emptyList(),
            revision = 1,
            publishedAtEpochMillis = 0,
            serving = true,
            announced = false,
            tombstoned = false,
            availability = PublicationAvailability.LOCAL,
            signatureVerified = true,
            preview = PublicationPreview("text", true, false, "plain_text"),
        )

    private fun libraryItem(name: String): LocalImport =
        LocalImport(
            contentId = "id-$name",
            displayName = "$name.txt",
            sizeBytes = 4,
            importedAtEpochMillis = 0,
            verified = true,
        )

    private class FakeLibraryGateway(
        private val pages: MutableList<LibraryPage> = mutableListOf(LibraryPage(emptyList(), null, 0)),
        private val importResult: ImportResult = ImportResult.Imported("id", "notes.txt", 4, false),
        private val failListing: Boolean = false,
    ) : LibraryGateway {
        var listCalls: Int = 0
            private set

        override suspend fun libraryPage(
            cursor: String?,
            limit: Int,
        ): LibraryPage {
            listCalls++
            if (failListing) {
                error("library listing failed")
            }
            val index = cursor?.removePrefix("p")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) { LibraryPage(emptyList(), null, pages.lastOrNull()?.total ?: 0) }
        }

        override suspend fun importFile(
            source: ImportSource,
            onProgress: (ImportProgress) -> Unit,
        ): ImportResult {
            onProgress(ImportProgress(source.sizeBytes, source.sizeBytes))
            return importResult
        }
    }

    private class FakePublicationGateway(
        private val pages: MutableList<PublicationPage> = mutableListOf(PublicationPage(emptyList(), null, 0)),
        private val publishResult: PublishResult =
            PublishResult.Published(
                publicationId = "pub-1",
                contentId = "id",
                revision = 1,
                announced = false,
                serving = true,
                availability = PublicationAvailability.LOCAL,
            ),
        private val unpublishResult: UnpublishResult =
            UnpublishResult.Unpublished(
                publicationId = "pub-1",
                tombstoneId = "pub-1:1",
                announced = false,
                serving = false,
                localBytesRetained = true,
            ),
        private val failListing: Boolean = false,
        private val detail: LocalPublication? = null,
        private val lookupResult: PublicationLookup = PublicationLookup.Failed("unsupported"),
    ) : PublicationGateway {
        var listCalls: Int = 0
            private set
        var publishCalls: Int = 0
            private set
        var unpublishCalls: Int = 0
            private set
        var lookupCalls: Int = 0
            private set
        var lastRequest: PublishRequest? = null
            private set

        override suspend fun listLocal(
            cursor: String?,
            limit: Int,
        ): PublicationPage {
            listCalls++
            if (failListing) {
                error("publication listing failed")
            }
            val index = cursor?.removePrefix("p")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) {
                PublicationPage(emptyList(), null, pages.lastOrNull()?.total ?: 0)
            }
        }

        override suspend fun publication(publicationId: String): LocalPublication? = detail

        override suspend fun lookup(publicationId: String): PublicationLookup {
            lookupCalls++
            return lookupResult
        }

        override suspend fun publish(request: PublishRequest): PublishResult {
            publishCalls++
            lastRequest = request
            return publishResult
        }

        override suspend fun unpublish(publicationId: String): UnpublishResult {
            unpublishCalls++
            return unpublishResult
        }
    }

    private class FakeExploreGateway(
        private val pages: MutableList<ExplorePage> = mutableListOf(explorePage(emptyList())),
        private val fail: Boolean = false,
    ) : ExploreGateway {
        var calls: Int = 0
            private set
        var lastMode: ExploreMode? = null
            private set
        var lastCategory: PublicationCategory? = null
            private set
        var lastCursor: String? = null
            private set

        override suspend fun explore(
            mode: ExploreMode,
            category: PublicationCategory?,
            seed: ULong?,
            cursor: String?,
            limit: Int,
        ): ExplorePage {
            calls++
            lastMode = mode
            lastCategory = category
            lastCursor = cursor
            if (fail) {
                error("explore failed")
            }
            val index = cursor?.removePrefix("p")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) { pages.last() }
        }
    }

    private class FakeSearchGateway(
        private val pages: MutableList<SearchPage> = mutableListOf(searchPage(emptyList())),
        private val fail: Boolean = false,
    ) : SearchGateway {
        var calls: Int = 0
            private set
        var lastRequest: SearchRequest? = null
            private set
        var lastCursor: String? = null
            private set
        var cancelledOpId: Long? = null
            private set

        override suspend fun search(
            request: SearchRequest,
            cursor: String?,
            limit: Int,
        ): SearchPage {
            calls++
            lastRequest = request
            lastCursor = cursor
            if (fail) {
                error("search failed")
            }
            val index = cursor?.removePrefix("p")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) { pages.last() }
        }

        override suspend fun cancel(opId: Long): SearchCancelResult {
            cancelledOpId = opId
            return SearchCancelResult(opId, SearchCancelOutcome.ALREADY_TERMINAL, false)
        }
    }

    private class FakeNetworkGateway(
        private val fail: Boolean = false,
    ) : NetworkGateway {
        private val bootstrap = mutableListOf(BOOTSTRAP_ADDRESS)
        private val relays = mutableListOf(RELAY_ADDRESS)

        override val networkEvents: Flow<NetworkEvent> = emptyFlow()

        var statusCalls: Int = 0
            private set
        var bootstrapCalls: Int = 0
            private set
        var lastBootstrap: String? = null
            private set
        var lastRelay: String? = null
            private set
        var lastReconnect: String? = null
            private set
        var reconnectAccepted: Boolean = false
            private set

        override suspend fun status(): NetworkStatus {
            statusCalls++
            failIfNeeded()
            return networkStatus()
        }

        override suspend fun diagnose(): NetworkDiagnosis {
            failIfNeeded()
            return networkDiagnosis()
        }

        override suspend fun peers(
            cursor: String?,
            limit: Int,
        ): NetworkPeerPage {
            failIfNeeded()
            return NetworkPeerPage(listOf(networkPeer("peer-a")), null, 1)
        }

        override suspend fun bootstrap(): List<String> {
            failIfNeeded()
            return bootstrap.toList()
        }

        override suspend fun addBootstrap(multiaddr: String): List<String> {
            bootstrapCalls++
            failIfNeeded()
            lastBootstrap = multiaddr
            bootstrap += multiaddr
            return bootstrap.toList()
        }

        override suspend fun removeBootstrap(multiaddr: String): List<String> {
            bootstrapCalls++
            failIfNeeded()
            lastBootstrap = multiaddr
            bootstrap.remove(multiaddr)
            return bootstrap.toList()
        }

        override suspend fun relays(): List<String> {
            failIfNeeded()
            return relays.toList()
        }

        override suspend fun addRelay(multiaddr: String): List<String> {
            failIfNeeded()
            lastRelay = multiaddr
            relays += multiaddr
            return relays.toList()
        }

        override suspend fun removeRelay(multiaddr: String): List<String> {
            failIfNeeded()
            lastRelay = multiaddr
            relays.remove(multiaddr)
            return relays.toList()
        }

        override suspend fun reconnect(peerId: String?): NetworkOperation {
            failIfNeeded()
            lastReconnect = peerId
            reconnectAccepted = true
            return NetworkOperation(51L, true)
        }

        private fun failIfNeeded() {
            if (fail) {
                error("network failed")
            }
        }
    }

    private class FakeDownloadGateway(
        private val pages: MutableList<DownloadPage> = mutableListOf(DownloadPage(emptyList(), null)),
        private val commandResult: DownloadResult = DownloadResult.Done("dl-a"),
        private val failList: Boolean = false,
    ) : DownloadGateway {
        override val events: Flow<DownloadEvent> = emptyFlow()

        var listCalls: Int = 0
            private set

        var lastCommand: String? = null
            private set

        var lastSources: List<String> = emptyList()
            private set

        override suspend fun list(
            state: DownloadState?,
            cursor: String?,
            limit: Int,
        ): DownloadPage {
            listCalls++
            if (failList) {
                error("download listing failed")
            }
            val index = cursor?.removePrefix("p")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) { pages.last() }
        }

        override suspend fun start(
            publicationId: String?,
            contentId: String?,
            sources: List<String>,
            downloadId: String?,
        ): DownloadResult {
            lastCommand = "start"
            lastSources = sources
            return commandResult
        }

        override suspend fun resume(
            downloadId: String,
            publicationId: String?,
            contentId: String?,
            sources: List<String>,
        ): DownloadResult {
            lastCommand = "resume"
            return commandResult
        }

        override suspend fun pause(downloadId: String): DownloadResult {
            lastCommand = "pause"
            return commandResult
        }

        override suspend fun cancel(
            downloadId: String,
            keepPartial: Boolean,
        ): DownloadResult {
            lastCommand = "cancel"
            return commandResult
        }

        override suspend fun remove(downloadId: String): DownloadResult {
            lastCommand = "remove"
            return commandResult
        }
    }

    private class FakeReplicaGateway(
        private val pages: MutableList<ReplicaPage> = mutableListOf(replicaPage(emptyList(), null)),
        private val commandResult: ReplicaResult = ReplicaResult.Done(),
        private val hostingCommandResult: HostingResult = HostingResult.Done(hostingStatus()),
        private val failList: Boolean = false,
    ) : ReplicaGateway {
        override val replicaEvents: Flow<ReplicaEvent> = emptyFlow()

        var listCalls: Int = 0
            private set

        var lastCommand: String? = null
            private set

        override suspend fun list(
            cursor: String?,
            limit: Int,
            includeRemoved: Boolean,
        ): ReplicaPage {
            listCalls++
            if (failList) {
                error("replica listing failed")
            }
            val index = cursor?.removePrefix("r-")?.toIntOrNull() ?: 0
            return pages.getOrElse(index) { pages.last() }
        }

        override suspend fun hosting(): HostingStatus = hostingStatus()

        override suspend fun setHosting(
            uploadBytesPerSecond: Long?,
            allowMetered: Boolean?,
            batteryMinPercent: Int?,
            metered: Boolean?,
            batteryPercent: Int?,
        ): HostingResult {
            lastCommand = "setHosting"
            return hostingCommandResult
        }

        override suspend fun host(
            publicationId: String?,
            contentId: String?,
            sourcePeer: String?,
        ): ReplicaResult {
            lastCommand = "host"
            return commandResult
        }

        override suspend fun pauseReplica(replicaId: String): ReplicaResult {
            lastCommand = "pauseReplica"
            return commandResult
        }

        override suspend fun resumeReplica(
            replicaId: String,
            metered: Boolean?,
            batteryPercent: Int?,
        ): ReplicaResult {
            lastCommand = "resumeReplica"
            return commandResult
        }

        override suspend fun removeReplica(replicaId: String): ReplicaResult {
            lastCommand = "removeReplica"
            return commandResult
        }

        override suspend fun verifyReplica(replicaId: String): ReplicaResult {
            lastCommand = "verifyReplica"
            return commandResult
        }
    }

    private class FakeImportSource : ImportSource {
        override val displayName: String = "notes.txt"

        override val sizeBytes: Long = 4

        override fun open(): ImportReader =
            object : ImportReader {
                override fun read(buffer: ByteArray): Int = 0

                override fun close() = Unit
            }
    }

    private class FakeIdentityGateway(
        initial: IdentityStatus = IdentityStatus.absent(),
        var failNext: Boolean = false,
    ) : IdentityGateway {
        private val mutableStatus = MutableStateFlow(initial)

        override val identityStatus: StateFlow<IdentityStatus> = mutableStatus

        override suspend fun refresh(): IdentityStatus = mutableStatus.value

        override suspend fun create(displayName: String?): IdentityCreationResult =
            if (failNext) {
                IdentityCreationResult.Failed("conflict")
            } else {
                val status = IdentityStatus.ready("nx1created")
                mutableStatus.value = status
                IdentityCreationResult.Created(status, createdAtMs = 1_700_000_000_000)
            }
    }
}

private fun replicaPage(
    records: List<ReplicaRecord>,
    nextCursor: String?,
    usage: ReplicaUsage = replicaUsage(records),
): ReplicaPage =
    ReplicaPage(
        replicas = records,
        nextCursor = nextCursor,
        total = usage.totalCount,
        usage = usage,
        hosting = hostingStatus(),
    )

private fun replicaUsage(records: List<ReplicaRecord>): ReplicaUsage =
    ReplicaUsage(
        totalCount = records.size,
        activeCount = records.count { it.state == ReplicaState.ACTIVE },
        pausedCount = records.count { it.state == ReplicaState.PAUSED },
        failedCount = records.count { it.state == ReplicaState.VERIFICATION_FAILED },
        storageBytes = records.sumOf { it.verifiedSizeBytes ?: 0L },
    )

private fun hostingStatus(
    servingAllowed: Boolean = true,
    blocked: HostingBlockedReason? = null,
): HostingStatus =
    HostingStatus(
        limits = HostingLimits(uploadBytesPerSecond = 1_048_576L, allowMetered = true, batteryMinPercent = 20),
        metered = blocked == HostingBlockedReason.METERED_NETWORK,
        batteryPercent = if (blocked == HostingBlockedReason.BATTERY_LOW) 10 else 80,
        servingAllowed = servingAllowed,
        blockedReason = blocked,
        limitsNotice = "Local hosting policy.",
    )

private fun replicaRecord(
    id: String,
    state: ReplicaState = ReplicaState.ACTIVE,
    announced: Boolean = false,
): ReplicaRecord =
    ReplicaRecord(
        replicaId = "r-$id",
        contentId = "content-$id",
        publicationId = "pub-$id",
        state = state,
        sourcePeer = null,
        verifiedSizeBytes = 2_048,
        lastVerifiedAtMs = 1_700_000_000_000,
        lastCheckedAtMs = 1_700_000_000_000,
        lastSeenAtMs = null,
        failureCount = 0,
        lastError = null,
        announced = announced,
        serving = state == ReplicaState.ACTIVE,
        attributionPreserved = true,
        createdAtMs = 1_700_000_000_000,
        updatedAtMs = 1_700_000_000_000,
    )

private fun downloadSafety(): DownloadSafety =
    DownloadSafety(
        category = DownloadSafetyCategory.DOCUMENT,
        warn = false,
        message = "Documents open in the system viewer.",
    )

private fun downloadRecord(
    name: String,
    verifiedBytes: Long,
): DownloadRecord =
    DownloadRecord(
        downloadId = "dl-$name",
        contentId = "content-$name",
        displayName = "$name.bin",
        expectedSize = 4_096,
        verifiedBytes = verifiedBytes,
        state = DownloadState.DOWNLOADING,
        sourcePeer = "peer-1",
        lastError = null,
        createdAtEpochSeconds = 0,
        updatedAtEpochSeconds = 0,
        safety = downloadSafety(),
    )

private fun exploreItem(name: String): ExploreItem =
    ExploreItem(
        recordId = "pub-$name",
        contentId = "content-$name",
        identityId = "nx1owner",
        title = "Record $name",
        summary = "Summary $name",
        category = PublicationCategory.DOCUMENTS,
        tags = listOf("tag-$name"),
        revision = 1,
        publishedAtEpochMillis = 0,
        updatedAtEpochMillis = 0,
        availability = PublicationAvailability.LOCAL,
        source = ExploreSource.LOCAL,
        cached = false,
        sameContentCount = 1,
        verified = true,
    )

private fun explorePage(
    items: List<ExploreItem>,
    nextCursor: String? = null,
): ExplorePage =
    ExplorePage(
        mode = ExploreMode.RECENT,
        categories =
            if (items.isEmpty()) {
                emptyList()
            } else {
                listOf(ExploreCategoryCount(PublicationCategory.DOCUMENTS, items.size))
            },
        items = items,
        seed = 7uL,
        nextCursor = nextCursor,
        pageComplete = nextCursor == null,
        coverage =
            ExploreCoverage(
                label = "Local verified index",
                local = true,
                cached = false,
                distributed = false,
                complete = false,
                mayBeIncomplete = true,
                providersQueried = 0,
                providersSucceeded = 0,
                providersFailed = 0,
                providersTimedOut = 0,
                providersUnsupported = 0,
                indexedAtEpochMillis = null,
                deadlineMillis = 2_000,
                notes = listOf("networking_disabled"),
            ),
    )

private const val BOOTSTRAP_ADDRESS = "/ip4/203.0.113.10/udp/4001/quic-v1/p2p/peer-a"
private const val SECOND_BOOTSTRAP = "/ip4/203.0.113.11/udp/4001/quic-v1/p2p/peer-b"
private const val RELAY_ADDRESS = "/ip4/203.0.113.20/udp/4001/quic-v1/p2p/relay-a"
private const val SECOND_RELAY = "/ip4/203.0.113.21/udp/4001/quic-v1/p2p/relay-b"

private fun networkStatus(): NetworkStatus =
    NetworkStatus(
        state = NetworkState.DISABLED,
        connectivity = NetworkConnectivity.DISABLED,
        peerId = "",
        transports = listOf("quic", "tcp"),
        listenAddresses = emptyList(),
        observedAddresses = emptyList(),
        confirmedAddresses = emptyList(),
        peerCount = 0,
        connectionCount = 0,
        bootstrapConfigured = 1,
        bootstrapConnected = 0,
        dialAttempts = 0,
        dialFailures = 0,
        requestsServed = 0,
        requestsRejected = 0,
        dht = networkDht(),
        natStatus = NatReachability.DISABLED,
        natPublicAddress = null,
        natProbes = 0,
        relay = networkRelay(),
        fallbackAttempts = 0,
        fallbackSuccesses = 0,
        directConnections = 0,
        relayedConnections = 0,
        directUpgrades = 0,
        holePunchFailures = 0,
        relayServer = networkRelayServer(),
        lastPath = null,
        lastError = null,
    )

private fun networkDht(): NetworkDht =
    NetworkDht(
        mode = "disabled",
        routingPeers = 0,
        bootstrapped = false,
        queriesStarted = 0,
        queriesFailed = 0,
        recordsAccepted = 0,
        recordsRejected = 0,
        providersAccepted = 0,
        providersRejected = 0,
        publishSuccesses = 0,
        publishFailures = 0,
    )

private fun networkRelay(): NetworkRelay =
    NetworkRelay(
        clientEnabled = false,
        fallbackEnabled = false,
        configured = 1,
        connected = 0,
        reservations = 0,
        reservationFailures = 0,
        circuitsEstablished = 0,
        dataLimitBytes = null,
        durationLimitSeconds = null,
    )

private fun networkRelayServer(): NetworkRelayServer =
    NetworkRelayServer(
        enabled = false,
        reservations = 0,
        circuits = 0,
        circuitsAccepted = 0,
        circuitsClosed = 0,
        denied = 0,
        maxCircuitBytes = null,
        maxCircuitDurationSeconds = null,
    )

private fun networkDiagnosis(): NetworkDiagnosis =
    NetworkDiagnosis(
        connectivity = NetworkConnectivity.DISABLED,
        state = NetworkState.DISABLED,
        natStatus = NatReachability.DISABLED,
        natPublicAddress = null,
        relayFallbackEnabled = false,
        relaysConfigured = 1,
        relaysConnected = 0,
        relayReservations = 0,
        relayReservationFailures = 0,
        relayCircuitsEstablished = 0,
        relayDataLimitBytes = null,
        relayDurationLimitSeconds = null,
        directConnections = 0,
        relayedConnections = 0,
        fallbackAttempts = 0,
        fallbackSuccesses = 0,
        directUpgrades = 0,
        holePunchFailures = 0,
        lastPath = null,
        lastError = null,
        hint = "Networking is disabled.",
    )

private fun networkPeer(peerId: String): NetworkPeer =
    NetworkPeer(
        peerId = peerId,
        state = NetworkPeerState.CONNECTED,
        direction = "outbound",
        transport = "quic",
        remoteAddress = "203.0.113.10:4001",
        lastSeenEpochMillis = 1_700_000_000_000,
        rttMillis = 12,
        protocols = listOf("/nexus/1"),
        agentVersion = "ember/test",
        connections = 1,
        path = "direct",
        relayPeerId = null,
        error = null,
    )

private fun searchItem(
    name: String,
    kind: SearchKind = SearchKind.PUBLICATION,
): SearchItem =
    SearchItem(
        kind = kind,
        recordId = "record-$name",
        contentId = "content-$name",
        identityId = "nx1owner",
        title = "Result $name",
        summary = "Summary $name",
        category = PublicationCategory.DOCUMENTS,
        tags = listOf("tag-$name"),
        revision = 1,
        publishedAtEpochMillis = 0,
        updatedAtEpochMillis = 0,
        availability = PublicationAvailability.LOCAL,
        source = SearchSource.LOCAL,
        cached = false,
        rank = 0,
        conflicts = emptyList(),
        sameContentCount = 1,
        verified = true,
    )

private fun searchPage(
    items: List<SearchItem>,
    nextCursor: String? = null,
): SearchPage =
    SearchPage(
        opId = 41,
        queryHash = "hash",
        generation = 1,
        sort = SearchSort.RELEVANCE,
        indexedAtEpochMillis = null,
        deadlineMillis = 10_000,
        items = items,
        totalMatches = 7,
        nextCursor = nextCursor,
        pageComplete = nextCursor == null,
        providersPending = false,
        candidateLimitReached = false,
        coverage =
            SearchCoverage(
                label = "Local verified index",
                local = true,
                cached = false,
                distributed = false,
                complete = nextCursor == null,
                mayBeIncomplete = true,
                providersQueried = 0,
                providersSucceeded = 0,
                providersFailed = 0,
                providersTimedOut = 0,
                providersUnsupported = 0,
                indexedAtEpochMillis = null,
                deadlineMillis = 10_000,
                notes = listOf("networking_disabled"),
                providers = emptyList(),
            ),
    )

private fun distributedCoverage(): SearchCoverage =
    searchPage(emptyList()).coverage!!.copy(
        label = "Distributed index",
        distributed = true,
        mayBeIncomplete = false,
        providersQueried = 2,
        providersSucceeded = 2,
        providers =
            listOf(
                SearchProviderCoverage("peer-index", "ok", 2, null),
                SearchProviderCoverage("peer-second", "ok", 1, null),
            ),
    )
