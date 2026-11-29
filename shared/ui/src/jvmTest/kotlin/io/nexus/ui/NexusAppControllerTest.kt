package io.nexus.ui

import io.nexus.core.api.CoreAvailability
import io.nexus.core.api.CoreStatus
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
import io.nexus.presentation.NexusAppState
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.presentation.ThemeMode
import io.nexus.presentation.navigation.AppDestination
import io.nexus.ui.theme.InMemoryThemeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
