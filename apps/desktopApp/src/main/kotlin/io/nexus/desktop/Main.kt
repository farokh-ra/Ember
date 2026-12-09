package io.nexus.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.nexus.core.client.CoreHost
import io.nexus.core.client.DpapiSecretStore
import io.nexus.core.client.JnaNativeBridge
import io.nexus.core.client.NativeConfig
import io.nexus.ui.NexusApp
import io.nexus.ui.NexusAppController
import io.nexus.ui.theme.PreferencesThemeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.awt.Dimension
import java.nio.file.Path

private const val INITIAL_WINDOW_WIDTH_DP = 1280
private const val INITIAL_WINDOW_HEIGHT_DP = 720
private const val MINIMUM_WINDOW_WIDTH = 720
private const val MINIMUM_WINDOW_HEIGHT = 560

/**
 * Upper bound on the close-path core shutdown. The native stop path waits for
 * downloads and the network driver, so it is bounded here instead of letting
 * the window close depend on it.
 */
private const val CORE_SHUTDOWN_WAIT_MS = 2_000L

fun main() =
    application {
        val themeStore = remember { PreferencesThemeStore() }
        val coreScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
        val dataRoot = remember { desktopDataRoot() }
        val coreHost =
            remember(dataRoot) {
                CoreHost(
                    bridgeFactory = { JnaNativeBridge.load() },
                    config =
                        NativeConfig(
                            dataRoot = dataRoot,
                            appVersion = APP_VERSION,
                            // Networking is on: the core owns the listeners,
                            // discovery, and peer state, and the UI reports it.
                            networkEnabled = true,
                            // Test hook: let a local operator node store DHT
                            // records. Clients cannot publish into a network
                            // that has no server.
                            dhtMode =
                                System
                                    .getenv("EMBER_DHT_MODE")
                                    ?.takeIf { mode -> mode.isNotBlank() }
                                    ?: "client",
                            // Test hook: opt this node into the optional index
                            // provider role for the local two-node proof.
                            searchProvider =
                                System
                                    .getenv("EMBER_SEARCH_PROVIDER")
                                    ?.toBooleanStrictOrNull()
                                    ?: false,
                        ),
                    secretStore = DpapiSecretStore(dataRoot),
                    scope = coreScope,
                )
            }
        CoreLifecycleHook(coreHost, coreScope)
        val controller = remember(coreHost) { desktopController(themeStore, coreHost) }
        val importPicker = remember { DesktopImportPicker() }

        Window(
            // Windows can hang inside the AWT toolkit shutdown hook, leaving
            // Ember.exe alive with no window after the user closes it. The
            // handler below halts the JVM after a bounded core shutdown.
            onCloseRequest = { closeEmber(coreHost) },
            title = "Ember",
            state =
                rememberWindowState(
                    width = INITIAL_WINDOW_WIDTH_DP.dp,
                    height = INITIAL_WINDOW_HEIGHT_DP.dp,
                ),
            // Handle Escape at the window level so Back works even while no
            // Compose child owns focus after mouse-only navigation.
            onPreviewKeyEvent = { event ->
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
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(MINIMUM_WINDOW_WIDTH, MINIMUM_WINDOW_HEIGHT)
            }
            NexusApp(controller = controller, importPicker = importPicker)
        }
    }

/**
 * Closes the window deterministically. Windows can hang inside the AWT toolkit
 * shutdown hook (observed on Windows 10: the window closes, `WToolkit.shutdown`
 * never returns, and Ember.exe stays alive). Stop the core on a worker with a
 * bounded wait, then halt the JVM without running that hook. The core's own
 * stop path checkpoints the database, so the bounded wait keeps normal exits
 * clean; SQLite recovery covers the case where it overruns.
 */
private fun closeEmber(coreHost: CoreHost) {
    val cleanup = Thread { coreHost.close() }
    cleanup.isDaemon = true
    cleanup.start()
    cleanup.join(CORE_SHUTDOWN_WAIT_MS)
    Runtime.getRuntime().halt(0)
}

/** Builds the shell controller with the real core status and gateways. */
private fun desktopController(
    themeStore: PreferencesThemeStore,
    coreHost: CoreHost,
): NexusAppController =
    NexusAppController(
        themeStore = themeStore,
        coreStatus = coreHost.status,
        identityGateway = coreHost,
        profileGateway = coreHost,
        libraryGateway = coreHost,
        publicationGateway = coreHost,
        exploreGateway = coreHost,
        searchGateway = coreHost,
        networkGateway = coreHost,
        downloadGateway = coreHost,
        replicaGateway = coreHost,
    )

/**
 * Absolute per-user data root shared by the core database, content store, and
 * sealed local secret. `ARCHITECTURE.md` reserves `%LOCALAPPDATA%\Ember\data`,
 * which MSI upgrades preserve.
 *
 * `EMBER_DATA_ROOT` overrides the root so two instances can run as independent
 * peers for local network testing. It is a test hook, not a supported way to
 * relocate user data.
 */
private fun desktopDataRoot(): String {
    val override = System.getenv("EMBER_DATA_ROOT")
    if (!override.isNullOrBlank()) {
        return Path
            .of(override)
            .toAbsolutePath()
            .normalize()
            .toString()
    }
    val localAppData = System.getenv("LOCALAPPDATA")
    val base =
        if (!localAppData.isNullOrBlank()) {
            Path.of(localAppData)
        } else {
            Path.of(System.getProperty("user.home"), "AppData", "Local")
        }
    return base.resolve("Ember").resolve("data").toString()
}
