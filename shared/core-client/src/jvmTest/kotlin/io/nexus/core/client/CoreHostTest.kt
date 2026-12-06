package io.nexus.core.client

import io.nexus.core.api.CoreAvailability
import io.nexus.core.api.DownloadEvent
import io.nexus.core.api.DownloadGateway
import io.nexus.core.api.DownloadResult
import io.nexus.core.api.DownloadSafetyCategory
import io.nexus.core.api.DownloadState
import io.nexus.core.api.ExploreMode
import io.nexus.core.api.ExploreSource
import io.nexus.core.api.HostingBlockedReason
import io.nexus.core.api.HostingResult
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.IdentityStatus
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.ImportReader
import io.nexus.core.api.ImportResult
import io.nexus.core.api.ImportSource
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.NatReachability
import io.nexus.core.api.NetworkConnectivity
import io.nexus.core.api.NetworkEvent
import io.nexus.core.api.NetworkGateway
import io.nexus.core.api.NetworkPeerState
import io.nexus.core.api.NetworkState
import io.nexus.core.api.ProfileFreshness
import io.nexus.core.api.ProfileGateway
import io.nexus.core.api.ProfileLookup
import io.nexus.core.api.ProfilePublishResult
import io.nexus.core.api.ProfileState
import io.nexus.core.api.ProfileUpdate
import io.nexus.core.api.PublicationAvailability
import io.nexus.core.api.PublicationCategory
import io.nexus.core.api.PublishRequest
import io.nexus.core.api.PublishResult
import io.nexus.core.api.ReplicaEvent
import io.nexus.core.api.ReplicaGateway
import io.nexus.core.api.ReplicaResult
import io.nexus.core.api.ReplicaState
import io.nexus.core.api.SearchCancelOutcome
import io.nexus.core.api.SearchEvent
import io.nexus.core.api.SearchGateway
import io.nexus.core.api.SearchKind
import io.nexus.core.api.SearchRequest
import io.nexus.core.api.SearchSort
import io.nexus.core.api.SearchSource
import io.nexus.core.api.UnpublishResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("LargeClass")
class CoreHostTest {
    private val config = NativeConfig(dataRoot = "/tmp/ember-core-host-test", appVersion = "0.1.0-test")

    @Test
    fun aMissingLibraryLeavesTheShellRunning() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { throw UnsatisfiedLinkError("nexus_core") },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                host.start()

                assertEquals(CoreAvailability.UNAVAILABLE, host.status.value.availability)
                assertEquals("native library is not available", host.status.value.detail)
                assertFalse(host.isStarted)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun anAbiMismatchIsReportedBeforeTheCoreOpens() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge(abiVersion = NativeCoreClient.ABI_VERSION + 1) },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                host.start()

                assertEquals(CoreAvailability.UNAVAILABLE, host.status.value.availability)
                assertEquals(
                    "ABI mismatch: expected ${NativeCoreClient.ABI_VERSION}, found ${NativeCoreClient.ABI_VERSION + 1}",
                    host.status.value.detail,
                )
                assertFalse(host.isStarted)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aReadyEventPublishesTheProtocolVersion() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val ready = withTimeout(5_000) { host.status.first { it.availability == CoreAvailability.READY } }
                assertEquals("1.0", ready.protocolVersion)
                assertTrue(host.isStarted)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun closeReleasesTheNativeHandle() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()
                withTimeout(5_000) { host.status.first { it.availability == CoreAvailability.READY } }

                host.close()

                assertEquals(CoreAvailability.UNAVAILABLE, host.status.value.availability)
                assertTrue(bridge.destroyed)
                assertFalse(host.isStarted)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun invokingBeforeStartFailsExplicitly() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalStateException> { host.invoke(NativeCoreClient.SYSTEM_INFO_METHOD_ID) }
                Unit
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun identityStatusIsUnavailableBeforeTheCoreStarts() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertEquals(IdentityStatus.unavailable(), host.refresh())
                assertEquals(IdentityStatus.unavailable(), host.identityStatus.value)
                assertEquals(IdentityCreationResult.Failed("core_unavailable"), host.create("Ada"))
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun identityStatusIsReadAfterStart() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                assertEquals(IdentityStatus.absent(), host.identityStatus.value)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun creatingAnIdentityPublishesReadyStatus() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val result = host.create("Ada Lovelace")

                assertTrue(result is IdentityCreationResult.Created)
                assertEquals("nx1testidentity", result.status.identityId)
                assertEquals(1_700_000_000_000L, result.createdAtMs)
                assertTrue(host.identityStatus.value.isReady)
                assertEquals("nx1testidentity", host.identityStatus.value.identityId)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aDomainFailureIsReturnedAsAFailedCreation() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")), failCreate = true)
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val result = host.create("Ada Lovelace")

                assertEquals(IdentityCreationResult.Failed("conflict"), result)
                assertFalse(host.identityStatus.value.isReady)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun theLibraryDecodesImportedFiles() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val entry =
                CborValue.textMap(
                    "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                    "display_name" to CborValue.Text("Report.pdf"),
                    "size_bytes" to CborValue.Unsigned(1_024u),
                    "imported_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                    "verified" to CborValue.Bool(true),
                )
            val bridge =
                FakeBridge(events = listOf(coreStateEvent("ready")), libraryEntries = listOf(entry))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page = host.libraryPage()

                assertEquals(1, page.imports.size)
                assertEquals(LIBRARY_CONTENT_ID, page.imports[0].contentId)
                assertEquals("Report.pdf", page.imports[0].displayName)
                assertEquals(1_024L, page.imports[0].sizeBytes)
                assertEquals(1_700_000_000_000L, page.imports[0].importedAtEpochMillis)
                assertTrue(page.imports[0].verified)
                assertEquals(null, page.nextCursor)
                assertEquals(1, page.total)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aLocalPublicationPageDecodesSummaries() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    publicationEntries = listOf(publicationSummary()),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page = host.listLocal()

                assertEquals(1, page.publications.size)
                assertEquals(1, page.total)
                assertNull(page.nextCursor)
                val publication = page.publications[0]
                assertEquals(PUBLICATION_ID, publication.publicationId)
                assertEquals(LIBRARY_CONTENT_ID, publication.contentId)
                assertEquals("Garden notes", publication.title)
                assertEquals("garden.txt", publication.filename)
                assertEquals(PublicationCategory.DOCUMENTS, publication.category)
                assertEquals(listOf("garden"), publication.tags)
                assertEquals(2_048L, publication.sizeBytes)
                assertEquals(PublicationAvailability.LOCAL, publication.availability)
                assertTrue(publication.serving)
                assertFalse(publication.announced)
                assertTrue(publication.signatureVerified)
                assertEquals("text", publication.preview.kind)
                assertTrue(publication.preview.supported)
                assertFalse(publication.preview.autoExecute)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun anExplorePageDecodesVerifiedLocalRecords() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    explorePage = exploreResult(),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page = host.explore(mode = ExploreMode.RECENT, limit = 20)

                assertEquals(ExploreMode.RECENT, page.mode)
                assertEquals(listOf(PublicationCategory.DOCUMENTS), page.categories.map { it.category })
                assertEquals(2, page.categories[0].count)
                assertEquals(1, page.items.size)
                assertNull(page.nextCursor)
                assertTrue(page.pageComplete)
                assertEquals(9uL, page.seed)
                val item = page.items[0]
                assertEquals(PUBLICATION_ID, item.recordId)
                assertEquals(LIBRARY_CONTENT_ID, item.contentId)
                assertEquals(IDENTITY_ID, item.identityId)
                assertEquals("Garden notes", item.title)
                assertEquals(PublicationCategory.DOCUMENTS, item.category)
                assertEquals(listOf("garden"), item.tags)
                assertEquals(PublicationAvailability.LOCAL, item.availability)
                assertEquals(ExploreSource.LOCAL, item.source)
                assertFalse(item.cached)
                assertTrue(item.verified)
                val coverage = requireNotNull(page.coverage)
                assertTrue(coverage.local)
                assertFalse(coverage.distributed)
                assertEquals(0, coverage.providersQueried)
                assertTrue(coverage.mayBeIncomplete)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun exploreRejectsPagesLargerThanTheCoreAccepts() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalArgumentException> {
                    host.explore(limit = CoreHost.MAX_EXPLORE_LIMIT + 1)
                }
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun searchDecodesRowsCoverageAndCursor() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page =
                    (host as SearchGateway).search(
                        request =
                            SearchRequest(
                                query = "garden",
                                kind = SearchKind.PUBLICATION,
                                category = PublicationCategory.DOCUMENTS,
                                tags = listOf("garden"),
                                sort = SearchSort.RECENCY,
                            ),
                        limit = 20,
                    )

                assertEquals(41L, page.opId)
                assertEquals("hash-41", page.queryHash)
                assertEquals(SearchSort.RECENCY, page.sort)
                assertEquals(7, page.totalMatches)
                assertEquals("search-cursor", page.nextCursor)
                assertFalse(page.pageComplete)
                assertFalse(page.providersPending)
                assertTrue(page.candidateLimitReached)
                val item = page.items.single()
                assertEquals(SearchKind.PUBLICATION, item.kind)
                assertEquals(PUBLICATION_ID, item.recordId)
                assertEquals(2L, item.revision)
                assertEquals(-3L, item.rank)
                assertEquals(SearchSource.LOCAL, item.source)
                assertEquals(PublicationAvailability.LOCAL, item.availability)
                assertEquals("revision_conflict", item.conflicts.single().code)
                assertEquals(2, item.sameContentCount)
                assertTrue(item.cached)
                assertTrue(item.verified)
                val coverage = page.coverage
                assertTrue(coverage != null)
                assertEquals("Local verified index", coverage.label)
                assertFalse(coverage.distributed)
                assertEquals(1, coverage.providersUnsupported)
                assertEquals("peer-search", coverage.providers.single().providerId)
                assertEquals("unsupported", coverage.providers.single().state)

                assertEquals(CoreHost.SEARCH_QUERY_METHOD_ID, bridge.lastMethodId)
                val params = bridge.lastParams
                assertEquals("garden", (params?.mapGet("query") as? CborValue.Text)?.value)
                assertEquals("publication", (params?.mapGet("kind") as? CborValue.Text)?.value)
                assertEquals("documents", (params?.mapGet("category") as? CborValue.Text)?.value)
                assertEquals("recency", (params?.mapGet("sort") as? CborValue.Text)?.value)
                assertEquals(20L, (params?.mapGet("limit") as? CborValue.Unsigned)?.value?.toLong())
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun searchRejectsPagesLargerThanTheCoreAccepts() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalArgumentException> {
                    (host as SearchGateway).search(SearchRequest("garden"), limit = CoreHost.MAX_SEARCH_LIMIT + 1)
                }
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun searchCancelDecodesTheTerminalOutcome() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge(events = listOf(coreStateEvent("ready"))) },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                host.start()

                val result = (host as SearchGateway).cancel(41L)

                assertEquals(41L, result.opId)
                assertEquals(SearchCancelOutcome.ALREADY_TERMINAL, result.outcome)
                assertFalse(result.cancelled)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun searchStreamsProviderPageAndCompletion() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events =
                        listOf(
                            coreStateEvent("ready"),
                            searchResultPageEvent(),
                            searchCompletedEvent(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            val received = CompletableDeferred<List<SearchEvent>>()
            val collector =
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    received.complete(host.searchEvents.take(2).toList())
                }
            try {
                host.start()

                val events = withTimeout(5_000) { received.await() }
                val page = assertIs<SearchEvent.ResultPage>(events[0])
                assertEquals(41L, page.opId)
                assertEquals("hash-41", page.queryHash)
                assertEquals("peer-index", page.providerId)
                val item = page.items.single()
                assertEquals(SearchSource.PROVIDER, item.source)
                assertEquals("nx1pubprovider", item.recordId)
                assertEquals(
                    "revision_conflict",
                    page.conflicts
                        .single()
                        .conflicts
                        .single()
                        .code,
                )
                assertEquals(2, page.coverage?.providersSucceeded)

                val completed = assertIs<SearchEvent.Completed>(events[1])
                assertEquals(41L, completed.opId)
                assertEquals("hash-41", completed.queryHash)
                assertEquals(3, completed.newResults)
                assertEquals(1, completed.rejectedRecords)
                assertEquals(2, completed.ignoredRecords)
                assertEquals(1, completed.conflictCount)
                assertFalse(completed.cancelled)
                assertEquals(2_400L, completed.elapsedMillis)
                assertEquals(2, completed.coverage?.providers?.size)
            } finally {
                host.close()
                collector.cancel()
                scope.cancel()
            }
        }

    @Test
    fun networkStatusDecodesTopologyCountersAndDiagnosis() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val status = (host as NetworkGateway).status()

                assertEquals(NetworkState.DISABLED, status.state)
                assertEquals(NetworkConnectivity.DISABLED, status.connectivity)
                assertEquals(0, status.peerCount)
                assertEquals(1, status.bootstrapConfigured)
                assertEquals("client", status.dht.mode)
                assertEquals(NatReachability.PRIVATE, status.natStatus)
                assertEquals(1, status.relay.configured)
                assertEquals(2_048L, status.relay.dataLimitBytes)
                assertNull(status.lastError)
                assertEquals(CoreHost.NETWORK_STATUS_METHOD_ID, bridge.lastMethodId)

                val diagnosis = (host as NetworkGateway).diagnose()

                assertEquals(NetworkState.DISABLED, diagnosis.state)
                assertEquals("Networking is disabled.", diagnosis.hint)
                assertEquals(1, diagnosis.relaysConfigured)
                assertEquals(CoreHost.NETWORK_CONNECTIVITY_METHOD_ID, bridge.lastMethodId)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun networkPeersAndSettingsRoundTripThroughTheGateway() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()
                val gateway = host as NetworkGateway

                val page = gateway.peers(limit = 64)

                assertEquals(1, page.total)
                assertNull(page.nextCursor)
                val peer = page.peers.single()
                assertEquals("peer-a", peer.peerId)
                assertEquals(NetworkPeerState.CONNECTED, peer.state)
                assertEquals("quic", peer.transport)
                assertEquals(12L, peer.rttMillis)
                assertEquals(listOf("/nexus/1"), peer.protocols)
                assertEquals(CoreHost.NETWORK_PEERS_METHOD_ID, bridge.lastMethodId)
                assertEquals(64L, (bridge.lastParams?.mapGet("limit") as? CborValue.Unsigned)?.value?.toLong())

                assertEquals(listOf(NETWORK_BOOTSTRAP), gateway.bootstrap())
                assertEquals(listOf(NETWORK_BOOTSTRAP), gateway.addBootstrap(NETWORK_BOOTSTRAP))
                assertEquals(CoreHost.NETWORK_BOOTSTRAP_ADD_METHOD_ID, bridge.lastMethodId)
                assertEquals(
                    NETWORK_BOOTSTRAP,
                    (bridge.lastParams?.mapGet("multiaddr") as? CborValue.Text)?.value,
                )

                assertEquals(listOf(NETWORK_RELAY), gateway.relays())
                assertEquals(listOf(NETWORK_RELAY), gateway.removeRelay(NETWORK_RELAY))
                assertEquals(CoreHost.NETWORK_RELAY_REMOVE_METHOD_ID, bridge.lastMethodId)

                val operation = gateway.reconnect("peer-a")

                assertEquals(51L, operation.opId)
                assertTrue(operation.accepted)
                assertEquals(CoreHost.NETWORK_RECONNECT_METHOD_ID, bridge.lastMethodId)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun networkPeerPagesRejectLimitsLargerThanTheCoreAccepts() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalArgumentException> {
                    (host as NetworkGateway).peers(limit = CoreHost.MAX_NETWORK_PEER_LIMIT + 1)
                }
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun downloadListDecodesStoredRowsAndCursor() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    downloadPage =
                        CborValue.textMap(
                            "items" to CborValue.Array(listOf(downloadRecord())),
                            "next_cursor" to CborValue.Unsigned(50u),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page = host.list(state = DownloadState.PAUSED, limit = 50)

                assertEquals("50", page.nextCursor)
                val record = page.items.single()
                assertEquals(DOWNLOAD_ID, record.downloadId)
                assertEquals(LIBRARY_CONTENT_ID, record.contentId)
                assertEquals("garden.pdf", record.displayName)
                assertEquals(4_096L, record.expectedSize)
                assertEquals(1_024L, record.verifiedBytes)
                assertEquals(0.25f, record.progress)
                assertEquals(DownloadState.PAUSED, record.state)
                assertEquals("peer-1", record.sourcePeer)
                assertEquals(DownloadSafetyCategory.DOCUMENT, record.safety.category)
                assertFalse(record.safety.warn)
                assertFalse(record.safety.autoExecute)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun downloadListRejectsPagesLargerThanTheCoreAccepts() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalArgumentException> {
                    (host as DownloadGateway).list(limit = CoreHost.MAX_DOWNLOAD_LIMIT + 1)
                }
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun downloadCommandsReturnTypedResults() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    downloadCommandResponse = downloadRecord(),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val started = host.start(contentId = LIBRARY_CONTENT_ID, sources = listOf("peer-1"))

                val done = assertIs<DownloadResult.Done>(started)
                assertEquals(DOWNLOAD_ID, done.downloadId)
                assertEquals(DownloadState.PAUSED, done.record?.state)
                assertIs<DownloadResult.Done>(host.pause(DOWNLOAD_ID))
                assertIs<DownloadResult.Done>(host.resume(DOWNLOAD_ID))
                assertIs<DownloadResult.Done>(host.cancel(DOWNLOAD_ID, keepPartial = true))
                assertIs<DownloadResult.Done>(host.remove(DOWNLOAD_ID))
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aRefusedDownloadCommandKeepsItsReasonCode() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    downloadCommandError =
                        CborValue.textMap(
                            "code" to CborValue.Text("network_unavailable"),
                            "message" to CborValue.Text("Networking is disabled."),
                            "retryable" to CborValue.Bool(true),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val result = host.start(contentId = LIBRARY_CONTENT_ID, sources = listOf("peer-1"))

                assertEquals(DownloadResult.Failed("network_unavailable"), result)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun downloadProgressEventsAreCollected() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready"), downloadProgressEvent()))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            val received = CompletableDeferred<DownloadEvent>()
            val collector =
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    host.events.first { it is DownloadEvent.Progress }.let { received.complete(it) }
                }
            try {
                host.start()

                val event = assertIs<DownloadEvent.Progress>(withTimeout(5_000) { received.await() })
                assertEquals(DOWNLOAD_ID, event.downloadId)
                assertEquals(2_048L, event.verifiedBytes)
                assertEquals(4_096L, event.totalBytes)
                assertEquals(8, event.verifiedChunks)
                assertEquals(16, event.totalChunks)
            } finally {
                collector.cancel()
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun downloadRequestsWithoutACoreFailCleanly() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertEquals(
                    DownloadResult.Failed("core_unavailable"),
                    host.start(contentId = LIBRARY_CONTENT_ID),
                )
                assertFailsWith<IllegalStateException> { (host as DownloadGateway).list() }
                Unit
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun replicaListDecodesRowsUsageAndHosting() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    replicaPage =
                        CborValue.textMap(
                            "replicas" to CborValue.Array(listOf(replicaRecord())),
                            "next_cursor" to CborValue.Text(REPLICA_ID),
                            "total" to CborValue.Unsigned(1u),
                            "usage" to replicaUsage(),
                            "hosting" to hostingValue(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val page = (host as ReplicaGateway).list(limit = 50)

                assertEquals(REPLICA_ID, page.nextCursor)
                assertEquals(1, page.total)
                val record = page.replicas.single()
                assertEquals(REPLICA_ID, record.replicaId)
                assertEquals(LIBRARY_CONTENT_ID, record.contentId)
                assertEquals(PUBLICATION_ID, record.publicationId)
                assertEquals(ReplicaState.ACTIVE, record.state)
                assertEquals(2_048L, record.verifiedSizeBytes)
                assertFalse(record.announced)
                assertTrue(record.serving)
                assertEquals(1, page.usage?.activeCount)
                assertEquals(2_048L, page.usage?.storageBytes)
                assertEquals(1_048_576L, page.hosting.limits.uploadBytesPerSecond)
                assertTrue(page.hosting.limits.allowMetered)
                assertEquals(20, page.hosting.limits.batteryMinPercent)
                assertEquals(80, page.hosting.batteryPercent)
                assertTrue(page.hosting.servingAllowed)
                assertNull(page.hosting.blockedReason)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun replicaListRejectsPagesLargerThanTheCoreAccepts() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertFailsWith<IllegalArgumentException> {
                    (host as ReplicaGateway).list(limit = CoreHost.MAX_REPLICA_LIMIT + 1)
                }
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun hostingPolicyIsReadAndUpdated() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    hostingStatus =
                        hostingValue(
                            metered = true,
                            allowMetered = false,
                            servingAllowed = false,
                            blocked = "metered_network",
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val status = host.hosting()
                assertFalse(status.servingAllowed)
                assertEquals(HostingBlockedReason.METERED_NETWORK, status.blockedReason)
                assertTrue(status.metered)

                val updated = host.setHosting(uploadBytesPerSecond = 0L, allowMetered = true)
                val done = assertIs<HostingResult.Done>(updated)
                assertFalse(done.hosting.servingAllowed)
                assertEquals(REPLICA_LIMITS_NOTICE, done.hosting.limitsNotice)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun replicaCommandsReturnTypedResults() =
        runBlocking<Unit> {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    replicaCommandResponse =
                        CborValue.textMap(
                            "op_id" to CborValue.Unsigned(91u),
                            "accepted" to CborValue.Bool(true),
                            "replica" to replicaRecord(),
                            "usage" to replicaUsage(),
                            "hosting" to hostingValue(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val added = assertIs<ReplicaResult.Done>(host.host(publicationId = PUBLICATION_ID))
                assertEquals(91L, added.opId)
                assertEquals(ReplicaState.ACTIVE, added.replica?.state)
                assertEquals(1, added.usage?.totalCount)
                assertTrue(added.hosting?.servingAllowed == true)
                assertIs<ReplicaResult.Done>(host.pauseReplica(REPLICA_ID))
                assertIs<ReplicaResult.Done>(host.resumeReplica(REPLICA_ID))
                assertIs<ReplicaResult.Done>(host.removeReplica(REPLICA_ID))
                assertIs<ReplicaResult.Done>(host.verifyReplica(REPLICA_ID))
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aRefusedReplicaCommandKeepsItsReasonCode() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    replicaCommandError =
                        CborValue.textMap(
                            "code" to CborValue.Text("verification_failed"),
                            "message" to CborValue.Text("The hosted file failed complete verification."),
                            "retryable" to CborValue.Bool(false),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                assertEquals(
                    ReplicaResult.Failed("verification_failed"),
                    host.host(contentId = LIBRARY_CONTENT_ID),
                )
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun replicaAndHostingEventsAreCollected() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events =
                        listOf(
                            coreStateEvent("ready"),
                            replicaActiveEvent(),
                            hostingLimitsChangedEvent(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            val received = CompletableDeferred<List<ReplicaEvent>>()
            val collector =
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    received.complete(host.replicaEvents.take(2).toList())
                }
            try {
                host.start()

                val events = withTimeout(5_000) { received.await() }
                val active = assertIs<ReplicaEvent.Active>(events[0])
                assertEquals(REPLICA_ID, active.replicaId)
                assertTrue(active.announced)
                val limits = assertIs<ReplicaEvent.LimitsChanged>(events[1])
                assertFalse(limits.hosting.servingAllowed)
                assertEquals(HostingBlockedReason.METERED_NETWORK, limits.hosting.blockedReason)
            } finally {
                collector.cancel()
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun networkStateAndPeerEventsAreCollected() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events =
                        listOf(
                            coreStateEvent("ready"),
                            networkStateEvent(),
                            networkPeerEvent(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            val received = CompletableDeferred<List<NetworkEvent>>()
            val collector =
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    received.complete(host.networkEvents.take(2).toList())
                }
            try {
                host.start()

                val events = withTimeout(5_000) { received.await() }
                val state = assertIs<NetworkEvent.StateChanged>(events[0])
                assertEquals(NetworkState.DEGRADED, state.state)
                assertEquals(0, state.peerCount)
                assertEquals(listOf("quic", "tcp"), state.transports)
                assertEquals("no_peers", state.reason)
                val peer = assertIs<NetworkEvent.PeerEvent>(events[1])
                assertEquals(NETWORK_PEER_ID, peer.peerId)
                assertEquals("connected", peer.event)
                assertEquals("outbound", peer.direction)
                assertEquals("tcp", peer.transport)
                assertNull(peer.relayPeerId)
            } finally {
                collector.cancel()
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun replicaRequestsWithoutACoreFailCleanly() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                assertEquals(
                    ReplicaResult.Failed("core_unavailable"),
                    host.host(contentId = LIBRARY_CONTENT_ID),
                )
                assertEquals(
                    HostingResult.Failed("core_unavailable"),
                    host.setHosting(allowMetered = true),
                )
                assertFailsWith<IllegalStateException> { (host as ReplicaGateway).list() }
                assertFailsWith<IllegalStateException> { host.hosting() }
                Unit
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun aStoredPublicationDecodesItsDescription() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events = listOf(coreStateEvent("ready")),
                    publicationDetail =
                        CborValue.textMap(
                            "publication_id" to CborValue.Text(PUBLICATION_ID),
                            "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                            "identity_id" to CborValue.Text(IDENTITY_ID),
                            "title" to CborValue.Text("Garden notes"),
                            "filename" to CborValue.Text("garden.txt"),
                            "description" to CborValue.Text("Notes for the garden plan."),
                            "category" to CborValue.Text("documents"),
                            "size_bytes" to CborValue.Unsigned(2_048u),
                            "tags" to CborValue.Array(listOf(CborValue.Text("garden"))),
                            "revision" to CborValue.Unsigned(1u),
                            "published_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                            "serving" to CborValue.Bool(true),
                            "announced" to CborValue.Bool(false),
                            "tombstoned" to CborValue.Bool(false),
                            "local" to CborValue.Bool(true),
                            "availability" to CborValue.Text("local"),
                            "signature_verified" to CborValue.Bool(true),
                            "preview" to publicationPreview(),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val publication = assertIs<LocalPublication>(host.publication(PUBLICATION_ID))

                assertEquals("Notes for the garden plan.", publication.description)
                assertTrue(publication.signatureVerified)
                assertFalse(publication.tombstoned)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun anUnknownPublicationIsNull() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                assertNull(host.publication(PUBLICATION_ID))
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun publishingWaitsForTheTerminalEventAndReportsNoAnnouncement() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events =
                        listOf(
                            coreStateEvent("ready"),
                            publishedEvent(PUBLISH_OP_ID, announced = false),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val result =
                    host.publish(
                        PublishRequest(
                            contentId = LIBRARY_CONTENT_ID,
                            displayName = "garden.txt",
                            description = "Notes",
                            category = PublicationCategory.DOCUMENTS,
                            tags = listOf("garden"),
                        ),
                    )

                val published = assertIs<PublishResult.Published>(result)
                assertEquals(PUBLICATION_ID, published.publicationId)
                assertEquals(LIBRARY_CONTENT_ID, published.contentId)
                assertEquals(1L, published.revision)
                assertFalse(published.announced)
                assertTrue(published.serving)
                assertEquals(PublicationAvailability.LOCAL, published.availability)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun unpublishingReportsTheTombstoneAndRetainedBytes() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge =
                FakeBridge(
                    events =
                        listOf(
                            coreStateEvent("ready"),
                            unpublishedEvent(UNPUBLISH_OP_ID),
                        ),
                )
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()

                val result = host.unpublish(PUBLICATION_ID)

                val unpublished = assertIs<UnpublishResult.Unpublished>(result)
                assertEquals(PUBLICATION_ID, unpublished.publicationId)
                assertEquals("$PUBLICATION_ID:1", unpublished.tombstoneId)
                assertFalse(unpublished.announced)
                assertFalse(unpublished.serving)
                assertTrue(unpublished.localBytesRetained)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun publicationRequestsWithoutACoreFailCleanly() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                val result = host.publish(PublishRequest(contentId = LIBRARY_CONTENT_ID, displayName = "garden.txt"))

                assertEquals(PublishResult.Failed("core_unavailable"), result)
                assertEquals(UnpublishResult.Failed("core_unavailable"), host.unpublish(PUBLICATION_ID))
                assertNull(host.publication(PUBLICATION_ID))
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun importingAFileStreamsBytesAndReturnsTheSummary() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(bridgeFactory = { bridge }, config = config, secretStore = FakeSecretStore(), scope = scope)
            try {
                host.start()
                var progress: ImportProgress? = null

                val result =
                    host.importFile(ByteImportSource("notes.txt", "12345678".encodeToByteArray())) {
                        progress =
                            it
                    }

                val imported = assertIs<ImportResult.Imported>(result)
                assertEquals("notes.txt", imported.displayName)
                assertEquals(LIBRARY_CONTENT_ID, imported.contentId)
                assertEquals(8L, imported.sizeBytes)
                assertFalse(imported.alreadyPresent)
                assertEquals(8L, bridge.bytesWritten)
                assertEquals("notes.txt", bridge.importedDisplayName)
                assertEquals(8L, progress?.bytesWritten)
                assertEquals(1f, progress?.fraction)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun importingWithoutACoreFailsInsteadOfCrashing() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val host =
                CoreHost(
                    bridgeFactory = { FakeBridge() },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                val result = host.importFile(ByteImportSource("notes.txt", "1234".encodeToByteArray()))

                assertEquals(ImportResult.Failed("core_unavailable"), result)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    @Test
    fun importingAFileWithUnknownSizeIsRejected() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val bridge = FakeBridge(events = listOf(coreStateEvent("ready")))
            val host =
                CoreHost(
                    bridgeFactory = { bridge },
                    config = config,
                    secretStore = FakeSecretStore(),
                    scope = scope,
                )
            try {
                host.start()
                val result = host.importFile(ByteImportSource("empty.bin", ByteArray(0)))

                assertEquals(ImportResult.Failed("file_size_unknown"), result)
                assertEquals(0L, bridge.bytesWritten)
            } finally {
                host.close()
                scope.cancel()
            }
        }

    private class ByteImportSource(
        override val displayName: String,
        private val bytes: ByteArray,
    ) : ImportSource {
        override val sizeBytes: Long = bytes.size.toLong()

        override fun open(): ImportReader =
            object : ImportReader {
                private var position = 0

                override fun read(buffer: ByteArray): Int {
                    if (position >= bytes.size) {
                        return 0
                    }
                    val count = minOf(buffer.size, bytes.size - position)
                    bytes.copyInto(buffer, 0, position, position + count)
                    position += count
                    return count
                }

                override fun close() = Unit
            }
    }

    private class FakeSecretStore : LocalSecretStore {
        override fun loadOrCreate(): ByteArray = ByteArray(32) { 7 }
    }

    @Suppress("LongParameterList")
    private class FakeBridge(
        private val events: List<ByteArray> = emptyList(),
        override val abiVersion: Int = NativeCoreClient.ABI_VERSION,
        private val failCreate: Boolean = false,
        private val libraryEntries: List<CborValue> = emptyList(),
        private val publicationEntries: List<CborValue> = emptyList(),
        private val publicationDetail: CborValue? = null,
        private val explorePage: CborValue? = null,
        private val searchPage: CborValue? = null,
        private val searchCancelResponse: CborValue? = null,
        private val networkStatusResponse: CborValue? = null,
        private val networkDiagnosisResponse: CborValue? = null,
        private val networkPeerPage: CborValue? = null,
        private val downloadPage: CborValue? = null,
        private val downloadCommandResponse: CborValue? = null,
        private val downloadCommandError: CborValue? = null,
        private val replicaPage: CborValue? = null,
        private val replicaCommandResponse: CborValue? = null,
        private val replicaCommandError: CborValue? = null,
        private val hostingStatus: CborValue? = null,
    ) : NativeBridge {
        override val version: String = "0.1.0-test"

        @Volatile
        var destroyed: Boolean = false

        @Volatile
        var lastMethodId: Int = 0
            private set

        @Volatile
        var lastParams: CborValue? = null
            private set

        @Volatile
        var bytesWritten: Long = 0L
            private set

        @Volatile
        var importedDisplayName: String? = null
            private set

        @Volatile
        private var created: Boolean = false

        private val pending = ArrayDeque(events)

        override fun create(
            config: ByteArray,
            localSecret: ByteArray,
        ): NativeHandleResult {
            assertTrue(localSecret.size == 32)
            return NativeHandleResult(NativeStatus.OK, HANDLE)
        }

        override fun start(handle: Long): NativeStatus = NativeStatus.OK

        override fun stop(handle: Long): NativeStatus = NativeStatus.OK

        override fun destroy(handle: Long): NativeStatus {
            destroyed = true
            return NativeStatus.OK
        }

        @Suppress("ReturnCount")
        override fun invoke(
            handle: Long,
            methodId: Int,
            request: ByteArray,
        ): NativeBytesResult {
            lastMethodId = methodId
            lastParams = decodeCbor(request, CborLimits.Default).mapGet("params")
            if (methodId == CoreHost.IDENTITY_CREATE_METHOD_ID && failCreate) {
                return NativeBytesResult(
                    NativeStatus.OK,
                    encodeCbor(
                        CborValue.textMap(
                            "ok" to CborValue.Bool(false),
                            "error" to
                                CborValue.textMap(
                                    "code" to CborValue.Text("conflict"),
                                    "message" to CborValue.Text("An identity already exists on this device."),
                                    "retryable" to CborValue.Bool(false),
                                ),
                        ),
                        CborLimits.Default,
                    ),
                )
            }
            if (downloadCommandError != null && methodId in DOWNLOAD_COMMAND_METHOD_IDS) {
                return NativeBytesResult(
                    NativeStatus.OK,
                    encodeCbor(
                        CborValue.textMap(
                            "ok" to CborValue.Bool(false),
                            "error" to downloadCommandError,
                        ),
                        CborLimits.Default,
                    ),
                )
            }
            if (replicaCommandError != null && methodId in REPLICA_COMMAND_METHOD_IDS) {
                return NativeBytesResult(
                    NativeStatus.OK,
                    encodeCbor(
                        CborValue.textMap(
                            "ok" to CborValue.Bool(false),
                            "error" to replicaCommandError,
                        ),
                        CborLimits.Default,
                    ),
                )
            }
            val result = resultFor(methodId)
            return NativeBytesResult(
                NativeStatus.OK,
                encodeCbor(
                    CborValue.textMap(
                        "ok" to CborValue.Bool(true),
                        "result" to result,
                    ),
                    CborLimits.Default,
                ),
            )
        }

        private fun resultFor(methodId: Int): CborValue =
            exploreResultFor(methodId)
                ?: searchResultFor(methodId)
                ?: networkResultFor(methodId)
                ?: publicationResultFor(methodId)
                ?: downloadResultFor(methodId)
                ?: replicaResultFor(methodId)
                ?: when (methodId) {
                    CoreHost.IDENTITY_STATUS_METHOD_ID -> {
                        if (created) {
                            CborValue.textMap(
                                "state" to CborValue.Text("ready"),
                                "identity_id" to CborValue.Text(IDENTITY_ID),
                                "key_format_version" to CborValue.Unsigned(1u),
                            )
                        } else {
                            CborValue.textMap("state" to CborValue.Text("absent"))
                        }
                    }

                    CoreHost.IDENTITY_CREATE_METHOD_ID -> {
                        created = true
                        CborValue.textMap(
                            "state" to CborValue.Text("ready"),
                            "identity_id" to CborValue.Text(IDENTITY_ID),
                            "created_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                            "key_format_version" to CborValue.Unsigned(1u),
                            "backup_warning" to CborValue.Bool(true),
                            "profile_saved" to CborValue.Bool(true),
                        )
                    }

                    CoreHost.LIBRARY_LIST_METHOD_ID -> {
                        CborValue.textMap(
                            "imports" to CborValue.Array(libraryEntries),
                            "next_cursor" to CborValue.Null,
                            "total" to CborValue.Unsigned(libraryEntries.size.toULong()),
                        )
                    }

                    else -> {
                        CborValue.textMap("protocol_version" to CborValue.Text("1.0"))
                    }
                }

        private fun exploreResultFor(methodId: Int): CborValue? =
            if (methodId == CoreHost.EXPLORE_METHOD_ID) {
                explorePage ?: exploreResult()
            } else {
                null
            }

        private fun searchResultFor(methodId: Int): CborValue? =
            when (methodId) {
                CoreHost.SEARCH_QUERY_METHOD_ID -> {
                    searchPage ?: searchResult()
                }

                CoreHost.SEARCH_CANCEL_METHOD_ID -> {
                    searchCancelResponse
                        ?: CborValue.textMap(
                            "op_id" to CborValue.Unsigned(41u),
                            "outcome" to CborValue.Text("already_terminal"),
                            "cancelled" to CborValue.Bool(false),
                        )
                }

                else -> {
                    null
                }
            }

        private fun networkResultFor(methodId: Int): CborValue? =
            when (methodId) {
                CoreHost.NETWORK_STATUS_METHOD_ID -> {
                    networkStatusResponse ?: networkStatusValue()
                }

                CoreHost.NETWORK_CONNECTIVITY_METHOD_ID -> {
                    networkDiagnosisResponse ?: networkDiagnosisValue()
                }

                CoreHost.NETWORK_PEERS_METHOD_ID -> {
                    networkPeerPage
                        ?: CborValue.textMap(
                            "peers" to CborValue.Array(listOf(networkPeerValue())),
                            "next_cursor" to CborValue.Null,
                            "total" to CborValue.Unsigned(1u),
                        )
                }

                CoreHost.NETWORK_BOOTSTRAP_LIST_METHOD_ID,
                CoreHost.NETWORK_BOOTSTRAP_ADD_METHOD_ID,
                CoreHost.NETWORK_BOOTSTRAP_REMOVE_METHOD_ID,
                -> {
                    CborValue.textMap("bootstrap" to CborValue.Array(listOf(CborValue.Text(NETWORK_BOOTSTRAP))))
                }

                CoreHost.NETWORK_RELAY_LIST_METHOD_ID,
                CoreHost.NETWORK_RELAY_ADD_METHOD_ID,
                CoreHost.NETWORK_RELAY_REMOVE_METHOD_ID,
                -> {
                    CborValue.textMap("relays" to CborValue.Array(listOf(CborValue.Text(NETWORK_RELAY))))
                }

                CoreHost.NETWORK_RECONNECT_METHOD_ID -> {
                    CborValue.textMap(
                        "op_id" to CborValue.Unsigned(51u),
                        "accepted" to CborValue.Bool(true),
                    )
                }

                else -> {
                    null
                }
            }

        private fun networkStatusValue(): CborValue =
            CborValue.textMap(
                "state" to CborValue.Text("disabled"),
                "connectivity" to CborValue.Text("disabled"),
                "peer_id" to CborValue.Text("peer-a"),
                "transports" to CborValue.Array(listOf(CborValue.Text("quic"), CborValue.Text("tcp"))),
                "listen_addresses" to CborValue.Array(listOf(CborValue.Text("/ip4/127.0.0.1/udp/4001/quic-v1"))),
                "observed_addresses" to CborValue.Array(listOf(CborValue.Text("/ip4/198.51.100.7/udp/4001/quic-v1"))),
                "confirmed_addresses" to CborValue.Array(emptyList()),
                "peer_count" to CborValue.Unsigned(0u),
                "connection_count" to CborValue.Unsigned(0u),
                "bootstrap_configured" to CborValue.Unsigned(1u),
                "bootstrap_connected" to CborValue.Unsigned(0u),
                "dial_attempts" to CborValue.Unsigned(0u),
                "dial_failures" to CborValue.Unsigned(0u),
                "requests_served" to CborValue.Unsigned(4u),
                "requests_rejected" to CborValue.Unsigned(1u),
                "dht_mode" to CborValue.Text("client"),
                "dht_routing_peers" to CborValue.Unsigned(0u),
                "dht_bootstrapped" to CborValue.Bool(false),
                "dht_queries_started" to CborValue.Unsigned(2u),
                "dht_queries_failed" to CborValue.Unsigned(1u),
                "dht_records_accepted" to CborValue.Unsigned(3u),
                "dht_records_rejected" to CborValue.Unsigned(0u),
                "dht_providers_accepted" to CborValue.Unsigned(1u),
                "dht_providers_rejected" to CborValue.Unsigned(0u),
                "dht_publish_successes" to CborValue.Unsigned(1u),
                "dht_publish_failures" to CborValue.Unsigned(0u),
                "nat_status" to CborValue.Text("private"),
                "nat_public_address" to CborValue.Null,
                "nat_probes" to CborValue.Unsigned(2u),
                "relay_client_enabled" to CborValue.Bool(false),
                "relay_fallback_enabled" to CborValue.Bool(false),
                "relays_configured" to CborValue.Unsigned(1u),
                "relays_connected" to CborValue.Unsigned(0u),
                "relay_reservations" to CborValue.Unsigned(0u),
                "relay_reservation_failures" to CborValue.Unsigned(0u),
                "relay_circuits_established" to CborValue.Unsigned(0u),
                "relay_data_limit_bytes" to CborValue.Unsigned(2_048u),
                "relay_duration_limit_secs" to CborValue.Unsigned(60u),
                "fallback_attempts" to CborValue.Unsigned(0u),
                "fallback_successes" to CborValue.Unsigned(0u),
                "direct_connections" to CborValue.Unsigned(0u),
                "relayed_connections" to CborValue.Unsigned(0u),
                "direct_upgrades" to CborValue.Unsigned(0u),
                "hole_punch_failures" to CborValue.Unsigned(0u),
                "relay_server_enabled" to CborValue.Bool(false),
                "relay_server_reservations" to CborValue.Unsigned(0u),
                "relay_server_circuits" to CborValue.Unsigned(0u),
                "relay_server_circuits_accepted" to CborValue.Unsigned(0u),
                "relay_server_circuits_closed" to CborValue.Unsigned(0u),
                "relay_server_denied" to CborValue.Unsigned(0u),
                "relay_server_max_circuit_bytes" to CborValue.Null,
                "relay_server_max_circuit_duration_secs" to CborValue.Null,
                "last_path" to CborValue.Null,
                "last_error" to CborValue.Null,
            )

        private fun networkDiagnosisValue(): CborValue =
            CborValue.textMap(
                "state" to CborValue.Text("disabled"),
                "connectivity" to CborValue.Text("disabled"),
                "nat_status" to CborValue.Text("private"),
                "nat_public_address" to CborValue.Null,
                "relay_fallback_enabled" to CborValue.Bool(false),
                "relays_configured" to CborValue.Unsigned(1u),
                "relays_connected" to CborValue.Unsigned(0u),
                "relay_reservations" to CborValue.Unsigned(0u),
                "relay_reservation_failures" to CborValue.Unsigned(0u),
                "relay_circuits_established" to CborValue.Unsigned(0u),
                "relay_data_limit_bytes" to CborValue.Unsigned(2_048u),
                "relay_duration_limit_secs" to CborValue.Unsigned(60u),
                "direct_connections" to CborValue.Unsigned(0u),
                "relayed_connections" to CborValue.Unsigned(0u),
                "fallback_attempts" to CborValue.Unsigned(0u),
                "fallback_successes" to CborValue.Unsigned(0u),
                "direct_upgrades" to CborValue.Unsigned(0u),
                "hole_punch_failures" to CborValue.Unsigned(0u),
                "last_path" to CborValue.Null,
                "last_error" to CborValue.Null,
                "hint" to CborValue.Text("Networking is disabled."),
            )

        private fun networkPeerValue(): CborValue =
            CborValue.textMap(
                "peer_id" to CborValue.Text("peer-a"),
                "state" to CborValue.Text("connected"),
                "direction" to CborValue.Text("outbound"),
                "transport" to CborValue.Text("quic"),
                "remote_address" to CborValue.Text("203.0.113.10:4001"),
                "last_seen_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "rtt_ms" to CborValue.Unsigned(12u),
                "protocols" to CborValue.Array(listOf(CborValue.Text("/nexus/1"))),
                "agent_version" to CborValue.Text("ember/test"),
                "connections" to CborValue.Unsigned(1u),
                "path" to CborValue.Text("direct"),
                "relay_peer_id" to CborValue.Null,
                "error" to CborValue.Null,
            )

        private fun publicationResultFor(methodId: Int): CborValue? =
            when (methodId) {
                CoreHost.PUBLICATION_LIST_METHOD_ID -> {
                    CborValue.textMap(
                        "identity_id" to CborValue.Text(IDENTITY_ID),
                        "publications" to CborValue.Array(publicationEntries),
                        "next_cursor" to CborValue.Null,
                        "total" to CborValue.Unsigned(publicationEntries.size.toULong()),
                    )
                }

                CoreHost.PUBLICATION_GET_METHOD_ID -> {
                    val detail = publicationDetail ?: publicationEntries.firstOrNull()
                    if (detail == null) {
                        CborValue.textMap("found" to CborValue.Bool(false))
                    } else {
                        CborValue.textMap(
                            "found" to CborValue.Bool(true),
                            "publication" to detail,
                            "serving" to CborValue.Bool(true),
                            "availability" to CborValue.Text("local"),
                        )
                    }
                }

                CoreHost.PUBLICATION_CREATE_METHOD_ID -> {
                    CborValue.textMap(
                        "op_id" to CborValue.Unsigned(PUBLISH_OP_ID.toULong()),
                        "accepted" to CborValue.Bool(true),
                        "publication_id" to CborValue.Text(PUBLICATION_ID),
                        "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                        "revision" to CborValue.Unsigned(1u),
                    )
                }

                CoreHost.PUBLICATION_UNPUBLISH_METHOD_ID -> {
                    CborValue.textMap(
                        "op_id" to CborValue.Unsigned(UNPUBLISH_OP_ID.toULong()),
                        "accepted" to CborValue.Bool(true),
                        "tombstone_id" to CborValue.Text("$PUBLICATION_ID:1"),
                    )
                }

                else -> {
                    null
                }
            }

        private fun downloadResultFor(methodId: Int): CborValue? =
            when (methodId) {
                CoreHost.DOWNLOAD_LIST_METHOD_ID -> {
                    downloadPage
                        ?: CborValue.textMap(
                            "items" to CborValue.Array(emptyList()),
                            "next_cursor" to CborValue.Null,
                        )
                }

                in DOWNLOAD_COMMAND_METHOD_IDS -> {
                    downloadCommandResponse ?: CborValue.textMap("download_id" to CborValue.Text(DOWNLOAD_ID))
                }

                else -> {
                    null
                }
            }

        private fun replicaResultFor(methodId: Int): CborValue? =
            when (methodId) {
                CoreHost.REPLICA_LIST_METHOD_ID -> {
                    replicaPage
                        ?: CborValue.textMap(
                            "replicas" to CborValue.Array(emptyList()),
                            "next_cursor" to CborValue.Null,
                            "total" to CborValue.Unsigned(0u),
                            "usage" to replicaUsage(),
                            "hosting" to hostingValue(),
                        )
                }

                CoreHost.HOSTING_LIMITS_GET_METHOD_ID,
                CoreHost.HOSTING_LIMITS_SET_METHOD_ID,
                -> {
                    hostingStatus ?: hostingValue()
                }

                in REPLICA_COMMAND_METHOD_IDS -> {
                    replicaCommandResponse
                        ?: CborValue.textMap(
                            "op_id" to CborValue.Unsigned(91u),
                            "accepted" to CborValue.Bool(true),
                        )
                }

                else -> {
                    null
                }
            }

        override fun nextEvent(
            handle: Long,
            timeoutMs: Int,
        ): NativeBytesResult {
            val next = pending.removeFirstOrNull() ?: return NativeBytesResult(NativeStatus.QUEUE_CLOSED)
            return NativeBytesResult(NativeStatus.OK, next)
        }

        override fun cancel(
            handle: Long,
            opId: Long,
        ): NativeStatus = NativeStatus.OK

        override fun importBegin(
            handle: Long,
            displayName: ByteArray,
            expectedSize: Long,
        ): NativeHandleResult {
            importedDisplayName = displayName.decodeToString()
            return NativeHandleResult(NativeStatus.OK, 1)
        }

        override fun importWrite(
            handle: Long,
            importId: Long,
            data: ByteArray,
        ): NativeStatus {
            bytesWritten += data.size.toLong()
            return NativeStatus.OK
        }

        override fun importFinish(
            handle: Long,
            importId: Long,
        ): NativeBytesResult =
            NativeBytesResult(
                NativeStatus.OK,
                encodeCbor(
                    CborValue.textMap(
                        "content_id" to CborValue.Text(CONTENT_ID),
                        "size" to CborValue.Unsigned(bytesWritten.toULong()),
                        "manifest_root" to CborValue.Text("manifest-root"),
                        "chunk_size" to CborValue.Unsigned(4u),
                        "display_name" to CborValue.Text(importedDisplayName.orEmpty()),
                        "already_present" to CborValue.Bool(false),
                    ),
                    CborLimits.Default,
                ),
            )

        override fun importAbort(
            handle: Long,
            importId: Long,
        ): NativeStatus = NativeStatus.OK

        override fun exportOpen(
            handle: Long,
            contentId: ByteArray,
        ): NativeHandleResult = NativeHandleResult(NativeStatus.OK, 1)

        override fun exportRead(
            handle: Long,
            exportId: Long,
            maxLen: Int,
        ): NativeBytesResult = NativeBytesResult(NativeStatus.OK)

        override fun exportClose(
            handle: Long,
            exportId: Long,
        ): NativeStatus = NativeStatus.OK

        private companion object {
            private const val HANDLE: Long = 42
            private const val IDENTITY_ID: String = "nx1testidentity"
            private const val CONTENT_ID: String =
                "21eb3e82000000000000000000000000000000000000000000000000000088ac7"
        }
    }

    private companion object {
        private const val LIBRARY_CONTENT_ID: String =
            "21eb3e82000000000000000000000000000000000000000000000000000088ac7"
        private const val PUBLICATION_ID: String = "nx1pubtestpublication"
        private const val IDENTITY_ID: String = "nx1testidentity"
        private const val NETWORK_BOOTSTRAP: String = "/ip4/203.0.113.10/udp/4001/quic-v1/p2p/peer-a"
        private const val NETWORK_RELAY: String = "/ip4/203.0.113.20/udp/4001/quic-v1/p2p/relay-a"
        private const val PUBLISH_OP_ID: Long = 77L
        private const val UNPUBLISH_OP_ID: Long = 78L
        private const val DOWNLOAD_ID: String = "nx1download0000000000000000000001"
        private const val REPLICA_ID: String = "nx1replica00000000000000000000001"
        private const val NETWORK_PEER_ID: String = "12D3KooWPeerEventTest"
        private const val REPLICA_LIMITS_NOTICE: String =
            "Seven-day re-verification; upload caps apply to peers."

        private val DOWNLOAD_COMMAND_METHOD_IDS: Set<Int> =
            setOf(
                CoreHost.DOWNLOAD_START_METHOD_ID,
                CoreHost.DOWNLOAD_PAUSE_METHOD_ID,
                CoreHost.DOWNLOAD_RESUME_METHOD_ID,
                CoreHost.DOWNLOAD_CANCEL_METHOD_ID,
                CoreHost.DOWNLOAD_REMOVE_METHOD_ID,
            )

        private val REPLICA_COMMAND_METHOD_IDS: Set<Int> =
            setOf(
                CoreHost.REPLICA_ADD_METHOD_ID,
                CoreHost.REPLICA_PAUSE_METHOD_ID,
                CoreHost.REPLICA_RESUME_METHOD_ID,
                CoreHost.REPLICA_REMOVE_METHOD_ID,
                CoreHost.REPLICA_VERIFY_METHOD_ID,
            )

        private fun coreStateEvent(state: String): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(1u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("core.state"),
                    "data" to CborValue.textMap("state" to CborValue.Text(state)),
                ),
                CborLimits.Default,
            )

        private fun publicationPreview(): CborValue =
            CborValue.textMap(
                "kind" to CborValue.Text("text"),
                "supported" to CborValue.Bool(true),
                "auto_execute" to CborValue.Bool(false),
                "reason" to CborValue.Text("plain_text"),
            )

        private fun publicationSummary(): CborValue =
            CborValue.textMap(
                "publication_id" to CborValue.Text(PUBLICATION_ID),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "title" to CborValue.Text("Garden notes"),
                "filename" to CborValue.Text("garden.txt"),
                "category" to CborValue.Text("documents"),
                "size_bytes" to CborValue.Unsigned(2_048u),
                "tags" to CborValue.Array(listOf(CborValue.Text("garden"))),
                "revision" to CborValue.Unsigned(1u),
                "published_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "serving" to CborValue.Bool(true),
                "announced" to CborValue.Bool(false),
                "tombstoned" to CborValue.Bool(false),
                "availability" to CborValue.Text("local"),
                "signature_verified" to CborValue.Bool(true),
                "preview" to publicationPreview(),
            )

        private fun exploreCoverage(): CborValue =
            CborValue.textMap(
                "label" to CborValue.Text("Local verified index"),
                "local" to CborValue.Bool(true),
                "cached" to CborValue.Bool(false),
                "distributed" to CborValue.Bool(false),
                "complete" to CborValue.Bool(false),
                "may_be_incomplete" to CborValue.Bool(true),
                "providers_queried" to CborValue.Unsigned(0u),
                "providers_succeeded" to CborValue.Unsigned(0u),
                "providers_failed" to CborValue.Unsigned(0u),
                "providers_timed_out" to CborValue.Unsigned(0u),
                "providers_unsupported" to CborValue.Unsigned(0u),
                "indexed_at_ms" to CborValue.Null,
                "deadline_ms" to CborValue.Unsigned(2_000u),
                "notes" to CborValue.Array(listOf(CborValue.Text("networking_disabled"))),
            )

        private fun exploreItem(): CborValue =
            CborValue.textMap(
                "kind" to CborValue.Text("publication"),
                "record_id" to CborValue.Text(PUBLICATION_ID),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "identity_id" to CborValue.Text(IDENTITY_ID),
                "title" to CborValue.Text("Garden notes"),
                "summary" to CborValue.Text("Notes for the garden plan."),
                "category" to CborValue.Text("documents"),
                "tags" to CborValue.Array(listOf(CborValue.Text("garden"))),
                "revision" to CborValue.Unsigned(1u),
                "published_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "updated_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "availability" to CborValue.Text("local"),
                "source" to CborValue.Text("local"),
                "cached" to CborValue.Bool(false),
                "rank" to CborValue.Unsigned(0u),
                "conflicts" to CborValue.Array(emptyList()),
                "same_content_count" to CborValue.Unsigned(1u),
                "verified" to CborValue.Bool(true),
            )

        private fun exploreResult(): CborValue =
            CborValue.textMap(
                "mode" to CborValue.Text("recent"),
                "categories" to
                    CborValue.Array(
                        listOf(
                            CborValue.textMap(
                                "category" to CborValue.Text("documents"),
                                "count" to CborValue.Unsigned(2u),
                            ),
                        ),
                    ),
                "results" to CborValue.Array(listOf(exploreItem())),
                "seed" to CborValue.Unsigned(9u),
                "next_cursor" to CborValue.Null,
                "page_complete" to CborValue.Bool(true),
                "coverage" to exploreCoverage(),
            )

        private fun searchItem(): CborValue =
            CborValue.textMap(
                "kind" to CborValue.Text("publication"),
                "record_id" to CborValue.Text(PUBLICATION_ID),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "identity_id" to CborValue.Text(IDENTITY_ID),
                "title" to CborValue.Text("Garden notes"),
                "summary" to CborValue.Text("Notes for the garden plan."),
                "category" to CborValue.Text("documents"),
                "tags" to CborValue.Array(listOf(CborValue.Text("garden"))),
                "revision" to CborValue.Unsigned(2u),
                "published_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "updated_at_ms" to CborValue.Unsigned(1_700_000_100_000u),
                "availability" to CborValue.Text("local"),
                "source" to CborValue.Text("local"),
                "cached" to CborValue.Bool(true),
                "rank" to CborValue.Negative(-3),
                "conflicts" to
                    CborValue.Array(
                        listOf(
                            CborValue.textMap(
                                "code" to CborValue.Text("revision_conflict"),
                                "detail" to CborValue.Text("A newer revision exists on this device."),
                            ),
                        ),
                    ),
                "same_content_count" to CborValue.Unsigned(2u),
                "verified" to CborValue.Bool(true),
            )

        private fun searchCoverage(): CborValue =
            CborValue.textMap(
                "label" to CborValue.Text("Local verified index"),
                "local" to CborValue.Bool(true),
                "cached" to CborValue.Bool(true),
                "distributed" to CborValue.Bool(false),
                "complete" to CborValue.Bool(false),
                "may_be_incomplete" to CborValue.Bool(true),
                "providers_queried" to CborValue.Unsigned(1u),
                "providers_succeeded" to CborValue.Unsigned(0u),
                "providers_failed" to CborValue.Unsigned(0u),
                "providers_timed_out" to CborValue.Unsigned(0u),
                "providers_unsupported" to CborValue.Unsigned(1u),
                "indexed_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "deadline_ms" to CborValue.Unsigned(10_000u),
                "notes" to CborValue.Array(listOf(CborValue.Text("networking_disabled"))),
                "providers" to
                    CborValue.Array(
                        listOf(
                            CborValue.textMap(
                                "provider_id" to CborValue.Text("peer-search"),
                                "state" to CborValue.Text("unsupported"),
                                "records" to CborValue.Unsigned(0u),
                                "detail" to CborValue.Text("protocol_unsupported"),
                            ),
                        ),
                    ),
            )

        private fun searchResult(): CborValue =
            CborValue.textMap(
                "op_id" to CborValue.Unsigned(41u),
                "query_hash" to CborValue.Text("hash-41"),
                "generation" to CborValue.Unsigned(3u),
                "sort" to CborValue.Text("recency"),
                "indexed_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "deadline_ms" to CborValue.Unsigned(10_000u),
                "results" to CborValue.Array(listOf(searchItem())),
                "total_matches" to CborValue.Unsigned(7u),
                "next_cursor" to CborValue.Text("search-cursor"),
                "page_complete" to CborValue.Bool(false),
                "providers_pending" to CborValue.Bool(false),
                "candidate_limit_reached" to CborValue.Bool(true),
                "coverage" to searchCoverage(),
            )

        private fun downloadRecord(): CborValue =
            CborValue.textMap(
                "download_id" to CborValue.Text(DOWNLOAD_ID),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "display_name" to CborValue.Text("garden.pdf"),
                "expected_size" to CborValue.Unsigned(4_096u),
                "verified_prefix" to CborValue.Unsigned(1_024u),
                "state" to CborValue.Text("paused"),
                "source_peer" to CborValue.Text("peer-1"),
                "manifest_root" to CborValue.Text("manifest-root"),
                "last_error" to CborValue.Null,
                "created_at" to CborValue.Unsigned(1_700_000_000u),
                "updated_at" to CborValue.Unsigned(1_700_000_100u),
                "safety" to
                    CborValue.textMap(
                        "category" to CborValue.Text("document"),
                        "warn" to CborValue.Bool(false),
                        "message" to CborValue.Text("Documents open in the system viewer."),
                        "auto_execute" to CborValue.Bool(false),
                        "preview" to CborValue.Text("delegated"),
                    ),
            )

        private fun downloadProgressEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(4u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("download.progress"),
                    "data" to
                        CborValue.textMap(
                            "download_id" to CborValue.Text(DOWNLOAD_ID),
                            "verified_bytes" to CborValue.Unsigned(2_048u),
                            "total_bytes" to CborValue.Unsigned(4_096u),
                            "rate_bps" to CborValue.Unsigned(65_536u),
                            "verified_chunks" to CborValue.Unsigned(8u),
                            "total_chunks" to CborValue.Unsigned(16u),
                            "source_peer" to CborValue.Text("peer-1"),
                        ),
                ),
                CborLimits.Default,
            )

        private fun replicaRecord(): CborValue =
            CborValue.textMap(
                "replica_id" to CborValue.Text(REPLICA_ID),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "publication_id" to CborValue.Text(PUBLICATION_ID),
                "state" to CborValue.Text("active"),
                "source_peer" to CborValue.Null,
                "verified_size_bytes" to CborValue.Unsigned(2_048u),
                "last_verified_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "last_checked_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "last_seen_at_ms" to CborValue.Null,
                "failure_count" to CborValue.Unsigned(0u),
                "last_error" to CborValue.Null,
                "announced" to CborValue.Bool(false),
                "serving" to CborValue.Bool(true),
                "attribution_preserved" to CborValue.Bool(true),
                "created_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "updated_at_ms" to CborValue.Unsigned(1_700_000_100_000u),
            )

        private fun replicaUsage(): CborValue =
            CborValue.textMap(
                "total_count" to CborValue.Unsigned(1u),
                "active_count" to CborValue.Unsigned(1u),
                "paused_count" to CborValue.Unsigned(0u),
                "failed_count" to CborValue.Unsigned(0u),
                "storage_bytes" to CborValue.Unsigned(2_048u),
            )

        private fun hostingValue(
            allowMetered: Boolean = true,
            metered: Boolean = false,
            servingAllowed: Boolean = true,
            blocked: String? = null,
        ): CborValue {
            val blockedValue: CborValue = blocked?.let { CborValue.Text(it) } ?: CborValue.Null
            val limits =
                CborValue.textMap(
                    "upload_bytes_per_second" to CborValue.Unsigned(1_048_576u),
                    "allow_metered" to CborValue.Bool(allowMetered),
                    "battery_min_percent" to CborValue.Unsigned(20u),
                )
            return CborValue.textMap(
                "limits" to limits,
                "metered" to CborValue.Bool(metered),
                "battery_percent" to CborValue.Unsigned(80u),
                "serving_allowed" to CborValue.Bool(servingAllowed),
                "blocked_reason" to blockedValue,
                "limits_notice" to CborValue.Text(REPLICA_LIMITS_NOTICE),
            )
        }

        private fun replicaActiveEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(5u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("replica.active"),
                    "data" to
                        CborValue.textMap(
                            "replica_id" to CborValue.Text(REPLICA_ID),
                            "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                            "state" to CborValue.Text("active"),
                            "announced" to CborValue.Bool(true),
                            "verified" to CborValue.Bool(true),
                            "attribution_preserved" to CborValue.Bool(true),
                        ),
                ),
                CborLimits.Default,
            )

        private fun hostingLimitsChangedEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(6u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("hosting.limits_changed"),
                    "data" to
                        CborValue.textMap(
                            "hosting" to
                                hostingValue(
                                    metered = true,
                                    allowMetered = false,
                                    servingAllowed = false,
                                    blocked = "metered_network",
                                ),
                        ),
                ),
                CborLimits.Default,
            )

        private fun networkStateEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(7u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("network.state"),
                    "data" to
                        CborValue.textMap(
                            "state" to CborValue.Text("degraded"),
                            "peer_count" to CborValue.Unsigned(0u),
                            "transports" to
                                CborValue.Array(
                                    listOf(CborValue.Text("quic"), CborValue.Text("tcp")),
                                ),
                            "reason" to CborValue.Text("no_peers"),
                        ),
                ),
                CborLimits.Default,
            )

        private fun networkPeerEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(8u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("network.peer_event"),
                    "data" to
                        CborValue.textMap(
                            "peer_id" to CborValue.Text(NETWORK_PEER_ID),
                            "event" to CborValue.Text("connected"),
                            "direction" to CborValue.Text("outbound"),
                            "transport" to CborValue.Text("tcp"),
                            "path" to CborValue.Text("direct"),
                            "relay_peer_id" to CborValue.Null,
                            "reason" to CborValue.Null,
                        ),
                ),
                CborLimits.Default,
            )

        private fun searchResultPageEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(9u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("search.result_page"),
                    "op_id" to CborValue.Unsigned(41u),
                    "data" to
                        CborValue.textMap(
                            "query_hash" to CborValue.Text("hash-41"),
                            "provider_id" to CborValue.Text("peer-index"),
                            "items" to CborValue.Array(listOf(searchProviderItem())),
                            "conflicts" to
                                CborValue.Array(
                                    listOf(
                                        CborValue.textMap(
                                            "kind" to CborValue.Text("publication"),
                                            "record_id" to CborValue.Text("nx1pubprovider"),
                                            "conflicts" to
                                                CborValue.Array(
                                                    listOf(
                                                        CborValue.textMap(
                                                            "code" to CborValue.Text("revision_conflict"),
                                                            "detail" to
                                                                CborValue.Text("A newer revision arrived."),
                                                        ),
                                                    ),
                                                ),
                                        ),
                                    ),
                                ),
                            "coverage" to searchDistributedCoverage(),
                        ),
                ),
                CborLimits.Default,
            )

        private fun searchCompletedEvent(): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(10u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("search.completed"),
                    "op_id" to CborValue.Unsigned(41u),
                    "data" to
                        CborValue.textMap(
                            "query_hash" to CborValue.Text("hash-41"),
                            "coverage" to searchDistributedCoverage(),
                            "new_results" to CborValue.Unsigned(3u),
                            "rejected_records" to CborValue.Unsigned(1u),
                            "ignored_records" to CborValue.Unsigned(2u),
                            "conflict_count" to CborValue.Unsigned(1u),
                            "cancelled" to CborValue.Bool(false),
                            "elapsed_ms" to CborValue.Unsigned(2_400u),
                        ),
                ),
                CborLimits.Default,
            )

        private fun searchProviderItem(): CborValue =
            CborValue.textMap(
                "kind" to CborValue.Text("publication"),
                "record_id" to CborValue.Text("nx1pubprovider"),
                "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                "identity_id" to CborValue.Text(IDENTITY_ID),
                "title" to CborValue.Text("Provider garden notes"),
                "summary" to CborValue.Text("Notes verified from an index provider."),
                "category" to CborValue.Text("documents"),
                "tags" to CborValue.Array(listOf(CborValue.Text("garden"))),
                "revision" to CborValue.Unsigned(1u),
                "published_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "updated_at_ms" to CborValue.Unsigned(1_700_000_100_000u),
                "availability" to CborValue.Text("available_now"),
                "source" to CborValue.Text("provider"),
                "cached" to CborValue.Bool(false),
                "rank" to CborValue.Unsigned(1u),
                "conflicts" to CborValue.Array(emptyList()),
                "same_content_count" to CborValue.Unsigned(1u),
                "verified" to CborValue.Bool(true),
            )

        private fun searchDistributedCoverage(): CborValue =
            CborValue.textMap(
                "label" to CborValue.Text("Verified local index plus index providers"),
                "local" to CborValue.Bool(true),
                "cached" to CborValue.Bool(false),
                "distributed" to CborValue.Bool(true),
                "complete" to CborValue.Bool(true),
                "may_be_incomplete" to CborValue.Bool(false),
                "providers_queried" to CborValue.Unsigned(2u),
                "providers_succeeded" to CborValue.Unsigned(2u),
                "providers_failed" to CborValue.Unsigned(0u),
                "providers_timed_out" to CborValue.Unsigned(0u),
                "providers_unsupported" to CborValue.Unsigned(0u),
                "indexed_at_ms" to CborValue.Unsigned(1_700_000_000_000u),
                "deadline_ms" to CborValue.Unsigned(10_000u),
                "notes" to CborValue.Array(emptyList()),
                "providers" to
                    CborValue.Array(
                        listOf(
                            CborValue.textMap(
                                "provider_id" to CborValue.Text("peer-index"),
                                "state" to CborValue.Text("ok"),
                                "records" to CborValue.Unsigned(2u),
                                "detail" to CborValue.Null,
                            ),
                            CborValue.textMap(
                                "provider_id" to CborValue.Text("peer-second"),
                                "state" to CborValue.Text("ok"),
                                "records" to CborValue.Unsigned(1u),
                                "detail" to CborValue.Null,
                            ),
                        ),
                    ),
            )

        private fun publishedEvent(
            opId: Long,
            announced: Boolean,
        ): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(2u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("publication.published"),
                    "op_id" to CborValue.Unsigned(opId.toULong()),
                    "data" to
                        CborValue.textMap(
                            "publication_id" to CborValue.Text(PUBLICATION_ID),
                            "content_id" to CborValue.Text(LIBRARY_CONTENT_ID),
                            "revision" to CborValue.Unsigned(1u),
                            "announced" to CborValue.Bool(announced),
                            "serving" to CborValue.Bool(true),
                            "availability" to CborValue.Text("local"),
                        ),
                ),
                CborLimits.Default,
            )

        private fun unpublishedEvent(opId: Long): ByteArray =
            encodeCbor(
                CborValue.textMap(
                    "seq" to CborValue.Unsigned(3u),
                    "ts" to CborValue.Unsigned(0u),
                    "type" to CborValue.Text("publication.unpublished"),
                    "op_id" to CborValue.Unsigned(opId.toULong()),
                    "data" to
                        CborValue.textMap(
                            "publication_id" to CborValue.Text(PUBLICATION_ID),
                            "tombstone_id" to CborValue.Text("$PUBLICATION_ID:1"),
                            "tombstone_announced" to CborValue.Bool(false),
                            "serving" to CborValue.Bool(false),
                            "local_bytes_retained" to CborValue.Bool(true),
                        ),
                ),
                CborLimits.Default,
            )
    }
}
