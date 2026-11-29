package io.nexus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.nexus.core.api.CoreStatus
import io.nexus.core.api.IdentityCreationResult
import io.nexus.core.api.IdentityGateway
import io.nexus.core.api.IdentityStatus
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.ImportResult
import io.nexus.core.api.ImportSource
import io.nexus.core.api.LibraryGateway
import io.nexus.core.api.LocalImport
import io.nexus.presentation.NexusAppState
import io.nexus.presentation.PreviewNetworkState
import io.nexus.presentation.PreviewScenario
import io.nexus.presentation.ThemeMode
import io.nexus.presentation.navigation.AppDestination
import io.nexus.ui.theme.ThemeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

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
public class NexusAppController(
    private val themeStore: ThemeStore,
    initialState: NexusAppState? = null,
    public val coreStatus: StateFlow<CoreStatus> = MutableStateFlow(CoreStatus.unavailable()),
    private val identityGateway: IdentityGateway? = null,
    private val libraryGateway: LibraryGateway? = null,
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
    }
}

/** Remembers a controller for shells that do not need platform restoration. */
@Composable
public fun rememberNexusAppController(themeStore: ThemeStore): NexusAppController =
    remember(themeStore) { NexusAppController(themeStore) }
