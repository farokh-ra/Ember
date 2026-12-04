package io.nexus.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.nexus.core.api.DownloadGateway
import io.nexus.core.api.DownloadResult
import io.nexus.core.api.ImportResult
import io.nexus.core.api.PublicationLookup
import io.nexus.core.api.PublishRequest
import io.nexus.core.api.PublishResult
import io.nexus.core.client.CoreHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import java.io.File
import java.nio.file.Path

private const val STATUS_POLL_MS = 1_000L
private const val COMMAND_POLL_MS = 500L
private const val DEFAULT_PUBLICATION_TITLE = "Shared file"
private const val PAGE_LIMIT = 50

/** Starts the core, keeps the test hooks running, and closes the core on exit. */
@Composable
internal fun CoreLifecycleHook(
    coreHost: CoreHost,
    scope: CoroutineScope,
) {
    LaunchedEffect(coreHost) { coreHost.start() }
    NodeStatusFileHook(coreHost)
    CoreCommandFileHook(coreHost)
    DisposableEffect(coreHost) {
        onDispose {
            coreHost.close()
            scope.cancel()
        }
    }
}

/**
 * Test hook: mirrors the live network status to a file so local multi-node runs
 * can read each node's peer ID and listen addresses.
 */
@Composable
internal fun NodeStatusFileHook(coreHost: CoreHost) {
    val statusFile = remember { System.getenv("EMBER_STATUS_FILE") }
    if (statusFile.isNullOrBlank()) return
    LaunchedEffect(coreHost, statusFile) {
        while (true) {
            runCatching { File(statusFile).writeText(statusText(coreHost)) }
            delay(STATUS_POLL_MS)
        }
    }
}

private suspend fun statusText(coreHost: CoreHost): String {
    val network = coreHost.status()
    return buildString {
        appendLine("state=${network.state.wire}")
        appendLine("peer_id=${network.peerId}")
        network.listenAddresses.forEach { appendLine("listen=$it") }
        appendLine("peers=${network.peerCount}")
        appendLine("connections=${network.connectionCount}")
        appendLine("bootstrap_configured=${network.bootstrapConfigured}")
        appendLine("bootstrap_connected=${network.bootstrapConnected}")
        appendLine("dial_attempts=${network.dialAttempts}")
        appendLine("dial_failures=${network.dialFailures}")
        appendLine("dht_mode=${network.dht.mode}")
        appendLine("dht_bootstrapped=${network.dht.bootstrapped}")
        appendLine("last_error=${network.lastError.orEmpty()}")
    }
}

/**
 * Test hook: runs queued core commands from a file so local multi-node runs can
 * wire bootstrap entries once each node knows its listen addresses.
 *
 * Commands are `bootstrap_add <multiaddr>`, `bootstrap_remove <multiaddr>`,
 * `relay_add <multiaddr>`, `identity_create <display name>`, `import <path>`,
 * `publish <content id>|<title>`, `lookup <publication id>`,
 * `download <publication id>`, `downloads`, and `publications`, one per line.
 * Results append to `<file>.log`.
 */
@Composable
internal fun CoreCommandFileHook(coreHost: CoreHost) {
    val commandFile = remember { System.getenv("EMBER_COMMAND_FILE") }
    if (commandFile.isNullOrBlank()) return
    LaunchedEffect(coreHost, commandFile) {
        val file = File(commandFile)
        while (true) {
            runCatching { runPendingCommands(coreHost, file) }
            delay(COMMAND_POLL_MS)
        }
    }
}

private suspend fun runPendingCommands(
    coreHost: CoreHost,
    file: File,
) {
    if (!file.isFile) return
    val commands = file.readLines()
    file.delete()
    val results = commands.mapNotNull { line -> runCommandLine(coreHost, line.trim()) }
    if (results.isNotEmpty()) {
        File("${file.path}.log").appendText(results.joinToString("\n", postfix = "\n"))
    }
}

private suspend fun runCommandLine(
    coreHost: CoreHost,
    trimmed: String,
): String? {
    if (trimmed.isEmpty() || trimmed.startsWith("#")) return null
    val parts = trimmed.split(' ', limit = 2)
    val argument = parts.getOrElse(1) { "" }
    val outcome = runCatching { runCoreCommand(coreHost, parts[0], argument) }
    val result = outcome.getOrElse { "error:${it.message ?: it::class.simpleName}" }
    return "$trimmed => $result"
}

private suspend fun runCoreCommand(
    coreHost: CoreHost,
    name: String,
    argument: String,
): Any =
    when (name) {
        "bootstrap_add" -> coreHost.addBootstrap(argument).size
        "bootstrap_remove" -> coreHost.removeBootstrap(argument).size
        "relay_add" -> coreHost.addRelay(argument).size
        "identity_create" -> coreHost.create(argument).toString()
        "import" -> importOutcome(coreHost, argument)
        "publish" -> publishOutcome(coreHost, argument)
        "lookup" -> lookupOutcome(coreHost, argument)
        "download" -> downloadOutcome(coreHost, argument)
        "downloads" -> downloadsOutcome(coreHost)
        "publications" -> publicationsOutcome(coreHost)
        else -> "unknown:$name"
    }

private suspend fun importOutcome(
    coreHost: CoreHost,
    argument: String,
): String =
    when (val imported = coreHost.importFile(PathImportSource(Path.of(argument))) {}) {
        is ImportResult.Imported -> "${imported.contentId}|${imported.displayName}|${imported.sizeBytes}"
        is ImportResult.Failed -> "failed:${imported.detail}"
    }

private suspend fun publishOutcome(
    coreHost: CoreHost,
    argument: String,
): String {
    val fields = argument.split('|')
    val request =
        PublishRequest(
            contentId = fields[0].trim(),
            displayName = fields.getOrElse(1) { DEFAULT_PUBLICATION_TITLE }.trim(),
        )
    return when (val published = coreHost.publish(request)) {
        is PublishResult.Published -> "${published.publicationId}|${published.announced}|${published.serving}"
        is PublishResult.Failed -> "failed:${published.detail}"
    }
}

private suspend fun lookupOutcome(
    coreHost: CoreHost,
    argument: String,
): String =
    when (val found = coreHost.lookup(argument)) {
        is PublicationLookup.Found -> {
            "found:${found.publication.title}|" +
                found.providers.joinToString(",") { it.peerId }
        }

        is PublicationLookup.Missing -> {
            "missing"
        }

        is PublicationLookup.Failed -> {
            "failed:${found.detail}"
        }
    }

private suspend fun downloadOutcome(
    coreHost: CoreHost,
    argument: String,
): String {
    val publicationId = argument.trim()
    val providers =
        (coreHost.lookup(publicationId) as? PublicationLookup.Found)
            ?.providers
            .orEmpty()
            .map { provider -> provider.peerId }
    val started = coreHost.start(publicationId = publicationId, contentId = null, sources = providers)
    return when (started) {
        is DownloadResult.Done -> "started:${started.downloadId}"
        is DownloadResult.Failed -> "failed:${started.detail}"
    }
}

private suspend fun downloadsOutcome(coreHost: CoreHost): String =
    (coreHost as DownloadGateway)
        .list(limit = PAGE_LIMIT)
        .items
        .joinToString(";") { download ->
            "${download.displayName}|${download.state}|${download.verifiedBytes}/${download.expectedSize}"
        }

private suspend fun publicationsOutcome(coreHost: CoreHost): String =
    coreHost
        .listLocal(limit = PAGE_LIMIT)
        .publications
        .joinToString(";") { publication ->
            "${publication.publicationId}|${publication.title}|${publication.serving}"
        }
