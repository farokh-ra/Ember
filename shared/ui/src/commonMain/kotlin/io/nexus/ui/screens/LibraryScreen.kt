package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nexus.core.api.ImportProgress
import io.nexus.core.api.LocalImport
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTag
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.formatByteSize
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.theme.NexusSpacing
import kotlin.math.roundToInt

/**
 * The real local library: files imported into the managed store that no
 * publication has adopted yet.
 *
 * Importing only writes to this device. The screen never claims that a file is
 * published, served, or visible to a peer, because those slices are not wired.
 */
@Composable
public fun LibraryScreen(
    imports: List<LocalImport>,
    total: Int,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    importingFileName: String?,
    progress: ImportProgress?,
    importFailed: Boolean,
    coreReady: Boolean,
    onImport: () -> Unit,
    onPublish: (LocalImport) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    NexusScreen(
        modifier = modifier,
        title = strings.libraryTitle,
        subtitle = strings.librarySubtitle,
    ) {
        NexusInfoBanner(
            title = strings.libraryLocalOnlyTitle,
            body = strings.libraryLocalOnlyBody,
            tone = StatusTone.INFO,
            icon = NexusIcons.Lock,
        )
        if (!coreReady) {
            NexusInfoBanner(
                title = strings.libraryUnavailableTitle,
                body = strings.libraryUnavailableBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            return@NexusScreen
        }
        NexusSectionHeader(
            title = strings.libraryFileCount(total),
            subtitle =
                if (imports.size < total) {
                    strings.libraryShowingCount(imports.size, total)
                } else {
                    null
                },
            trailing = {
                NexusPrimaryButton(
                    text = if (importingFileName == null) strings.libraryImport else strings.libraryImporting,
                    onClick = onImport,
                    enabled = importingFileName == null,
                    icon = NexusIcons.Upload,
                )
            },
        )
        if (importingFileName != null) {
            ImportProgressCard(name = importingFileName, progress = progress)
        }
        if (importFailed) {
            Text(
                text = strings.libraryImportFailed,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        when {
            error != null -> {
                LibraryErrorCard(onRetry = onRetry)
            }

            loading && !loaded -> {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.loadingTitle,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = strings.loadingBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            imports.isEmpty() -> {
                NexusInfoBanner(
                    title = strings.libraryEmptyTitle,
                    body = strings.libraryEmptyBody,
                    tone = StatusTone.NEUTRAL,
                    icon = NexusIcons.Folder,
                )
            }

            else -> {
                imports.forEach { item ->
                    LibraryRow(
                        item = item,
                        onPublish = { onPublish(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportProgressCard(
    name: String,
    progress: ImportProgress?,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
        ) {
            Icon(
                imageVector = NexusIcons.Upload,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = strings.libraryImporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = strings.percent(((progress?.fraction ?: 0f) * PERCENT_SCALE).roundToInt()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { progress?.fraction ?: 0f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LibraryRow(
    item: LocalImport,
    onPublish: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
        ) {
            Icon(
                imageVector = NexusIcons.File,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(NexusSpacing.xxs),
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatByteSize(item.sizeBytes)} · ${shortContentId(item.contentId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexusTag(text = strings.libraryNotPublished)
        }
        StatusBadge(
            text = if (item.verified) strings.libraryVerified else strings.libraryUnverified,
            tone = if (item.verified) StatusTone.AVAILABLE else StatusTone.CAUTION,
            icon = if (item.verified) NexusIcons.Check else NexusIcons.Warning,
        )
        NexusSecondaryButton(
            text = strings.libraryPublish,
            onClick = onPublish,
            icon = NexusIcons.Upload,
        )
    }
}

@Composable
private fun LibraryErrorCard(onRetry: () -> Unit) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.libraryErrorTitle,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = strings.libraryErrorBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NexusPrimaryButton(
            text = strings.libraryRetry,
            onClick = onRetry,
            icon = NexusIcons.Refresh,
        )
    }
}

/** Short, stable content-ID label; the full digest stays available in storage. */
private fun shortContentId(contentId: String): String =
    if (contentId.length <= SHORT_ID_LENGTH) {
        contentId
    } else {
        "${contentId.take(SHORT_ID_HEAD)}…${contentId.takeLast(SHORT_ID_TAIL)}"
    }

private const val SHORT_ID_LENGTH: Int = 12
private const val SHORT_ID_HEAD: Int = 8
private const val SHORT_ID_TAIL: Int = 4
private const val PERCENT_SCALE: Float = 100f
