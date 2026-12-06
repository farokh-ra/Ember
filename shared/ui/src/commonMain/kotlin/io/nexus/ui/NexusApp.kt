package io.nexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.nexus.core.api.DownloadResult
import io.nexus.core.api.HostingResult
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.ImportPicker
import io.nexus.core.api.ImportResult
import io.nexus.core.api.NetworkEvent
import io.nexus.core.api.ProfilePublishResult
import io.nexus.core.api.PublishResult
import io.nexus.core.api.ReplicaResult
import io.nexus.core.api.UnpublishResult
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.presentation.demo.DemoCatalog
import io.nexus.presentation.isDark
import io.nexus.presentation.navigation.AppDestination
import io.nexus.ui.components.NexusBottomBar
import io.nexus.ui.components.NexusCompactTopBar
import io.nexus.ui.components.NexusGlobalDemoBanner
import io.nexus.ui.components.NexusSideRail
import io.nexus.ui.components.NexusSnackbarHost
import io.nexus.ui.components.navigationLabel
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.screens.DownloadsScreen
import io.nexus.ui.screens.ExploreScreen
import io.nexus.ui.screens.FileDetailsScreen
import io.nexus.ui.screens.HostedFilesScreen
import io.nexus.ui.screens.IdentitySetupScreen
import io.nexus.ui.screens.LibraryScreen
import io.nexus.ui.screens.NetworkStatusScreen
import io.nexus.ui.screens.ProfileScreen
import io.nexus.ui.screens.PublishScreen
import io.nexus.ui.screens.RemoteProfileScreen
import io.nexus.ui.screens.SearchScreen
import io.nexus.ui.screens.SettingsScreen
import io.nexus.ui.screens.WelcomeScreen
import io.nexus.ui.theme.NexusBreakpoints
import io.nexus.ui.theme.NexusSpacing
import io.nexus.ui.theme.NexusTheme
import io.nexus.ui.theme.ThemeStore
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Root composable shared by the Android and Windows shells.
 *
 * The shell owns [NexusAppController] so it can install platform back handling
 * and restore navigation tokens. All product screens are selected here.
 */
@Composable
public fun NexusApp(
    controller: NexusAppController,
    modifier: Modifier = Modifier,
    importPicker: ImportPicker? = null,
) {
    val darkTheme = controller.state.themeMode.isDark(isSystemInDarkTheme())
    val coreStatus by controller.coreStatus.collectAsState()
    val identityStatus by controller.identityStatus.collectAsState()

    LaunchedEffect(identityStatus.availability) {
        controller.syncIdentityDestination()
        if (identityStatus.isReady) {
            controller.refreshLocalProfile()
        }
    }

    LaunchedEffect(coreStatus.isReady) {
        if (coreStatus.isReady) {
            controller.refreshLibrary()
            controller.refreshPublications()
            controller.refreshExplore()
            controller.refreshDownloads()
            controller.refreshReplicas()
            controller.refreshNetwork()
            controller.refreshLocalProfile()
        }
    }

    LaunchedEffect(controller) {
        controller.downloadEvents.collect { event -> controller.applyDownloadEvent(event) }
    }

    LaunchedEffect(controller) {
        controller.replicaEvents.collect { event -> controller.applyReplicaEvent(event) }
    }

    LaunchedEffect(controller) {
        controller.networkEvents.collect { event ->
            when (event) {
                is NetworkEvent.StateChanged -> controller.applyNetworkState(event)
                is NetworkEvent.PeerEvent -> controller.refreshNetworkAfterPeerEvent()
            }
        }
    }

    LaunchedEffect(controller) {
        controller.searchEvents.collect { event -> controller.applySearchEvent(event) }
    }

    NexusTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(
            LocalCoreStatus provides coreStatus,
            LocalIdentityStatus provides identityStatus,
        ) {
            NexusAppFrame(
                controller = controller,
                importPicker = importPicker,
                modifier = modifier,
            )
        }
    }
}

/** Convenience entry point for previews and simple hosts. */
@Composable
public fun NexusApp(
    themeStore: ThemeStore,
    modifier: Modifier = Modifier,
) {
    val controller = rememberNexusAppController(themeStore)
    NexusApp(controller = controller, modifier = modifier)
}

@Composable
private fun NexusAppFrame(
    controller: NexusAppController,
    importPicker: ImportPicker?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    val state = controller.state
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }
    val showChrome =
        state.destination != AppDestination.Welcome &&
            state.destination != AppDestination.IdentitySetup

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.Escape &&
                        controller.state.canGoBack
                    ) {
                        controller.back()
                        true
                    } else {
                        false
                    }
                },
    ) {
        val expanded = maxWidth >= NexusBreakpoints.expanded
        Column(modifier = Modifier.fillMaxSize()) {
            NexusGlobalDemoBanner()
            if (expanded && showChrome) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NexusSideRail(
                        currentSection = state.activeSection,
                        network = controller.networkStatus?.state,
                        onNavigate = controller::selectSection,
                        onProfile = { controller.navigateTo(AppDestination.Profile) },
                        onNetwork = { controller.navigateTo(AppDestination.NetworkStatus) },
                    )
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                    ) {
                        NexusScreenHost(
                            controller = controller,
                            importPicker = importPicker,
                            onShowMessage = showMessage,
                        )
                    }
                }
            } else {
                if (showChrome) {
                    NexusCompactTopBar(
                        network = controller.networkStatus?.state,
                        canGoBack = state.canGoBack,
                        title = compactTitle(state.destination, strings, controller.publicationDetails?.title),
                        onBack = controller::back,
                        onNetwork = { controller.navigateTo(AppDestination.NetworkStatus) },
                        onProfile = { controller.navigateTo(AppDestination.Profile) },
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NexusScreenHost(
                        controller = controller,
                        importPicker = importPicker,
                        onShowMessage = showMessage,
                    )
                }
                if (showChrome) {
                    NexusBottomBar(
                        currentSection = state.activeSection,
                        onNavigate = controller::selectSection,
                    )
                }
            }
        }
        NexusSnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = if (!expanded && showChrome) 88.dp else NexusSpacing.lg,
                    ),
        )
    }
}

private fun compactTitle(
    destination: AppDestination,
    strings: NexusStrings,
    localPublicationTitle: String?,
): String =
    when (destination) {
        is AppDestination.FileDetails -> {
            DemoCatalog.publication(destination.recordId)?.title
                ?: localPublicationTitle
                ?: strings.fileDetailsTitle
        }

        else -> {
            navigationLabel(destination, strings)
        }
    }

/**
 * Routes the current destination to its screen.
 *
 * Every branch is one product destination, so the router's complexity grows
 * with the product rather than with nested logic.
 */
@Suppress("CyclomaticComplexMethod")
@Composable
private fun NexusScreenHost(
    controller: NexusAppController,
    importPicker: ImportPicker?,
    onShowMessage: (String) -> Unit,
) {
    val state = controller.state
    val strings = LocalNexusStrings.current
    val scope = rememberCoroutineScope()
    val scenario: PreviewScenario = state.previewScenario
    val network: PreviewNetworkState = state.previewNetwork
    val onScenarioChange: (PreviewScenario) -> Unit = controller::setPreviewScenario
    val onNetworkChange: (PreviewNetworkState) -> Unit = controller::setPreviewNetwork

    when (val destination = state.destination) {
        AppDestination.Welcome -> {
            WelcomeScreen(
                onCreateIdentity = { controller.navigateTo(AppDestination.IdentitySetup) },
                onPreviewDemo = { controller.startDemo() },
                onBack = if (state.canGoBack) controller::back else null,
            )
        }

        AppDestination.IdentitySetup -> {
            IdentitySetupScreen(
                busy = controller.creatingIdentity,
                failed = controller.identityCreationFailed,
                onContinue = { displayName ->
                    scope.launch {
                        val result = controller.createIdentity(displayName)
                        if (result is IdentityCreationResult.Failed) {
                            onShowMessage(strings.identityCreateFailed)
                        }
                    }
                },
                onBack = controller::back,
            )
        }

        AppDestination.Explore -> {
            ExploreScreen(
                coreReady = LocalCoreStatus.current.isReady,
                items = controller.exploreItems,
                categories = controller.exploreCategories,
                coverage = controller.exploreCoverage,
                loading = controller.exploreLoading,
                loaded = controller.exploreLoaded,
                error = controller.exploreError,
                mode = controller.exploreMode,
                category = controller.exploreCategory,
                hasMore = controller.exploreHasMore,
                onModeChange = { mode -> scope.launch { controller.selectExploreMode(mode) } },
                onCategoryChange = { category -> scope.launch { controller.selectExploreCategory(category) } },
                onLoadMore = { scope.launch { controller.loadMoreExplore() } },
                onRetry = { scope.launch { controller.refreshExplore() } },
                onOpenFile = { recordId -> controller.navigateTo(AppDestination.FileDetails(recordId)) },
                onOpenPublish = { controller.navigateTo(AppDestination.Publish) },
            )
        }

        AppDestination.Search -> {
            SearchScreen(
                coreReady = LocalCoreStatus.current.isReady,
                query = controller.searchQuery,
                items = controller.searchItems,
                coverage = controller.searchCoverage,
                totalMatches = controller.searchTotalMatches,
                sort = controller.searchSort,
                category = controller.searchCategory,
                loading = controller.searchLoading,
                loaded = controller.searchLoaded,
                error = controller.searchError,
                hasMore = controller.searchHasMore,
                providersPending = controller.searchProvidersPending,
                cancelling = controller.searchCancelling,
                cancelled = controller.searchCancelled,
                onSearch = { text -> scope.launch { controller.search(text) } },
                onSortChange = { sort -> scope.launch { controller.setSearchSort(sort) } },
                onCategoryChange = { category -> scope.launch { controller.setSearchCategory(category) } },
                onLoadMore = { scope.launch { controller.loadMoreSearch() } },
                onRetry = { scope.launch { controller.retrySearch() } },
                onCancel = { scope.launch { controller.cancelSearch() } },
                onClear = controller::clearSearch,
                onOpenFile = { recordId -> controller.navigateTo(AppDestination.FileDetails(recordId)) },
                onOpenProfile = { identityId -> controller.navigateTo(AppDestination.ProfileDetails(identityId)) },
            )
        }

        AppDestination.Profile -> {
            ProfileScreen(
                coreReady = LocalCoreStatus.current.isReady,
                suggestedDisplayName = state.displayName,
                localProfile = controller.localProfile,
                publications = controller.publications,
                loading = controller.profileLoading,
                loaded = controller.profileLoaded,
                error = controller.profileError,
                saving = controller.profileSaving,
                saveError = controller.profileSaveError,
                saveResult = controller.profileSaveResult,
                onRetry = { scope.launch { controller.refreshLocalProfile() } },
                onSave = { displayName, username, bio, publish ->
                    scope.launch {
                        val result = controller.saveProfile(displayName, username, bio, publish)
                        if (result is ProfilePublishResult.Failed) {
                            onShowMessage(strings.profileSaveFailedTitle)
                        }
                    }
                },
                onOpenFile = { recordId -> controller.navigateTo(AppDestination.FileDetails(recordId)) },
                onOpenNetwork = { controller.navigateTo(AppDestination.NetworkStatus) },
                onBack = controller::back,
            )
        }

        is AppDestination.ProfileDetails -> {
            LaunchedEffect(destination.identityId) {
                controller.refreshRemoteProfile(destination.identityId)
            }
            RemoteProfileScreen(
                coreReady = LocalCoreStatus.current.isReady,
                identityId = destination.identityId,
                lookup = controller.remoteProfile,
                loading = controller.remoteProfileLoading,
                onRetry = { scope.launch { controller.refreshRemoteProfile(destination.identityId) } },
                onOpenNetwork = { controller.navigateTo(AppDestination.NetworkStatus) },
                onBack = controller::back,
            )
        }

        is AppDestination.FileDetails -> {
            val isDemoRecord = DemoCatalog.publication(destination.recordId) != null
            LaunchedEffect(destination.recordId, isDemoRecord) {
                if (!isDemoRecord) {
                    controller.openPublication(destination.recordId)
                }
            }
            FileDetailsScreen(
                recordId = destination.recordId,
                scenario = scenario,
                network = network,
                localPublication =
                    if (isDemoRecord) {
                        null
                    } else {
                        controller.publicationDetails?.takeIf { it.publicationId == destination.recordId }
                    },
                localLoading = controller.publicationDetailsLoading,
                localError = controller.publicationDetailsError,
                unpublishing = controller.unpublishing,
                unpublishFailed = controller.unpublishFailed,
                remote = controller.publicationDetailsRemote,
                providers = controller.publicationDetailsProviders,
                downloading = controller.publicationDownloading,
                downloadError = controller.publicationDownloadError,
                onRetry = { scope.launch { controller.openPublication(destination.recordId) } },
                onDownload = {
                    scope.launch {
                        val result = controller.downloadOpenPublication(destination.recordId)
                        if (result is DownloadResult.Done) {
                            controller.navigateTo(AppDestination.Downloads)
                        } else {
                            onShowMessage(strings.downloadsCommandFailed)
                        }
                    }
                },
                onUnpublish = { publicationId ->
                    scope.launch {
                        val result = controller.unpublishPublication(publicationId)
                        onShowMessage(
                            if (result is UnpublishResult.Unpublished) {
                                strings.fileUnpublishDone
                            } else {
                                strings.publishFailed
                            },
                        )
                    }
                },
                onOpenProfile = { controller.navigateTo(AppDestination.Profile) },
                onShowMessage = onShowMessage,
                onScenarioChange = onScenarioChange,
                onNetworkChange = onNetworkChange,
                onBack = controller::back,
            )
        }

        AppDestination.Publish -> {
            PublishScreen(
                imports = controller.libraryImports,
                publications = controller.publications,
                selectedImport = controller.publishSelection,
                publishing = controller.publishing,
                publishError = controller.publishError,
                lastPublished = controller.lastPublished,
                publicationsLoaded = controller.publicationsLoaded,
                publicationsError = controller.publicationsError,
                coreReady = LocalCoreStatus.current.isReady,
                onSelectImport = controller::selectPublishFile,
                onPublish = { displayName, description, category, tags ->
                    scope.launch {
                        val result = controller.publishSelected(displayName, description, category, tags)
                        if (result is PublishResult.Failed) {
                            onShowMessage(strings.publishFailed)
                        }
                    }
                },
                onOpenDetails = { publicationId ->
                    controller.navigateTo(AppDestination.FileDetails(publicationId))
                },
                onGoToLibrary = { controller.navigateTo(AppDestination.Library) },
                onBack = controller::back,
            )
        }

        AppDestination.Library -> {
            LibraryDestination(
                controller = controller,
                importPicker = importPicker,
                onShowMessage = onShowMessage,
            )
        }

        AppDestination.Downloads -> {
            DownloadsScreen(
                records = controller.downloads,
                coreReady = LocalCoreStatus.current.isReady,
                loading = controller.downloadsLoading,
                loaded = controller.downloadsLoaded,
                error = controller.downloadsError,
                busy = controller.downloadCommandRunning,
                busyTarget = controller.downloadCommandTarget,
                onPause = { downloadId ->
                    scope.launch {
                        val result = controller.pauseDownload(downloadId)
                        if (result is DownloadResult.Failed) {
                            onShowMessage(strings.downloadsCommandFailed)
                        }
                    }
                },
                onResume = { downloadId ->
                    scope.launch {
                        val result = controller.resumeDownload(downloadId)
                        if (result is DownloadResult.Failed) {
                            onShowMessage(strings.downloadsCommandFailed)
                        }
                    }
                },
                onCancel = { downloadId ->
                    scope.launch {
                        val result = controller.cancelDownload(downloadId)
                        if (result is DownloadResult.Failed) {
                            onShowMessage(strings.downloadsCommandFailed)
                        }
                    }
                },
                onRemove = { downloadId ->
                    scope.launch {
                        val result = controller.removeDownload(downloadId)
                        if (result is DownloadResult.Failed) {
                            onShowMessage(strings.downloadsCommandFailed)
                        }
                    }
                },
                onRetry = { scope.launch { controller.refreshDownloads() } },
                onOpenPublicationId = { publicationId ->
                    controller.navigateTo(AppDestination.FileDetails(publicationId))
                },
            )
        }

        AppDestination.HostedFiles -> {
            HostedFilesScreen(
                replicas = controller.replicas,
                usage = controller.replicaUsage,
                hosting = controller.hostingStatus,
                publications = controller.publications,
                coreReady = LocalCoreStatus.current.isReady,
                loading = controller.replicasLoading,
                loaded = controller.replicasLoaded,
                error = controller.replicasError,
                busy = controller.replicaCommandRunning,
                busyTarget = controller.replicaCommandTarget,
                commandError = controller.replicaCommandError,
                onPause = { replicaId ->
                    scope.launch {
                        if (controller.pauseReplica(replicaId) is ReplicaResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onResume = { replicaId ->
                    scope.launch {
                        if (controller.resumeReplica(replicaId) is ReplicaResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onRemove = { replicaId ->
                    scope.launch {
                        if (controller.removeReplica(replicaId) is ReplicaResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onVerify = { replicaId ->
                    scope.launch {
                        if (controller.verifyReplica(replicaId) is ReplicaResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onHost = { publicationId ->
                    scope.launch {
                        if (controller.hostPublication(publicationId) is ReplicaResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onSetHosting = { upload, metered, battery ->
                    scope.launch {
                        val result =
                            controller.setHostingLimits(
                                uploadBytesPerSecond = upload,
                                allowMetered = metered,
                                batteryMinPercent = battery,
                            )
                        if (result is HostingResult.Failed) {
                            onShowMessage(strings.hostingCommandFailed)
                        }
                    }
                },
                onRetry = { scope.launch { controller.refreshReplicas() } },
            )
        }

        AppDestination.Settings -> {
            SettingsScreen(
                themeMode = state.themeMode,
                onThemeChange = controller::setThemeMode,
                onOpenWelcome = { controller.navigateTo(AppDestination.Welcome) },
                onOpenIdentity = { controller.navigateTo(AppDestination.IdentitySetup) },
                networkState = controller.networkStatus?.state,
                bootstrapCount = controller.networkBootstrap.size,
                relayCount = controller.networkRelays.size,
                networkLoaded = controller.networkLoaded,
            )
        }

        AppDestination.NetworkStatus -> {
            NetworkStatusScreen(
                coreReady = LocalCoreStatus.current.isReady,
                status = controller.networkStatus,
                diagnosis = controller.networkDiagnosis,
                peers = controller.networkPeers,
                peerTotal = controller.networkPeerTotal,
                hasMorePeers = controller.networkHasMorePeers,
                bootstrap = controller.networkBootstrap,
                relays = controller.networkRelays,
                loading = controller.networkLoading,
                loaded = controller.networkLoaded,
                error = controller.networkError,
                commandBusy = controller.networkCommandBusy,
                onRefresh = { scope.launch { controller.refreshNetwork() } },
                onLoadMorePeers = { scope.launch { controller.loadMoreNetworkPeers() } },
                onAddBootstrap = { address -> scope.launch { controller.addBootstrapNode(address) } },
                onRemoveBootstrap = { address -> scope.launch { controller.removeBootstrapNode(address) } },
                onAddRelay = { address -> scope.launch { controller.addRelay(address) } },
                onRemoveRelay = { address -> scope.launch { controller.removeRelay(address) } },
                onReconnectPeer = { peerId -> scope.launch { controller.reconnectNetworkPeer(peerId) } },
                onDismissError = controller::clearNetworkError,
                onBack = controller::back,
            )
        }
    }
}

/**
 * Library destination: real imported files plus the platform picker.
 *
 * Importing never publishes or shares; the message only reports what the local
 * core did with the bytes.
 */
@Composable
private fun LibraryDestination(
    controller: NexusAppController,
    importPicker: ImportPicker?,
    onShowMessage: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val scope = rememberCoroutineScope()
    LibraryScreen(
        imports = controller.libraryImports,
        total = controller.libraryTotal,
        loading = controller.libraryLoading,
        loaded = controller.libraryLoaded,
        error = controller.libraryError,
        importingFileName = controller.importingFileName,
        progress = controller.importProgress,
        importFailed = controller.importFailed,
        coreReady = LocalCoreStatus.current.isReady,
        onImport = {
            scope.launch {
                val picker = importPicker
                if (picker == null) {
                    onShowMessage(strings.libraryImportUnavailable)
                    return@launch
                }
                val source = picker.pick() ?: return@launch
                when (val result = controller.importFile(source)) {
                    is ImportResult.Imported -> {
                        onShowMessage(
                            if (result.alreadyPresent) {
                                strings.libraryImportDuplicate(result.displayName)
                            } else {
                                strings.libraryImportDone(result.displayName)
                            },
                        )
                    }

                    is ImportResult.Failed -> {
                        onShowMessage(strings.libraryImportFailed)
                    }
                }
            }
        },
        onRetry = { scope.launch { controller.refreshLibrary() } },
        onPublish = controller::beginPublish,
    )
}
