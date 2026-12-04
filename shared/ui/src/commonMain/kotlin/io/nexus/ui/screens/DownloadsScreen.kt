@file:Suppress("TooManyFunctions")

package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nexus.core.api.DownloadRecord
import io.nexus.core.api.DownloadState
import io.nexus.ui.components.ContentStatePanel
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusConfirmDialog
import io.nexus.ui.components.NexusDangerButton
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTertiaryButton
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.formatByteSize
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSpacing
import kotlin.math.roundToInt

private const val PERCENT_SCALE: Float = 100f

private const val PUBLICATION_ID_LENGTH: Int = 64

/** True when the text can be a publication ID: 64 hexadecimal characters. */
private fun isPublicationId(text: String): Boolean =
    text.length == PUBLICATION_ID_LENGTH && text.all { character -> character.isHexDigit() }

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** Stored transfers reported by the core, with local-only recovery controls. */
@Composable
public fun DownloadsScreen(
    records: List<DownloadRecord>,
    coreReady: Boolean,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    busy: Boolean,
    busyTarget: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenPublicationId: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    var pendingCancel by remember { mutableStateOf<DownloadRecord?>(null) }
    var pendingRemove by remember { mutableStateOf<DownloadRecord?>(null) }
    var publicationId by remember { mutableStateOf("") }

    NexusScreen(
        modifier = modifier,
        title = strings.downloadsTitle,
        subtitle = strings.downloadsSubtitle,
    ) {
        NexusInfoBanner(
            title = strings.downloadsNetworkTitle,
            body = strings.downloadsNetworkBody,
            tone = StatusTone.CAUTION,
            icon = NexusIcons.Info,
        )
        NexusCard(modifier = Modifier.fillMaxWidth()) {
            NexusSectionHeader(
                title = strings.downloadsOpenByIdTitle,
                subtitle = strings.downloadsOpenByIdBody,
            )
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = publicationId,
                onValueChange = { publicationId = it.trim() },
                label = { Text(strings.downloadsOpenByIdLabel) },
                placeholder = { Text(strings.downloadsOpenByIdHint) },
                singleLine = true,
            )
            NexusPrimaryButton(
                text = strings.downloadsOpenByIdAction,
                onClick = { onOpenPublicationId(publicationId) },
                enabled = coreReady && isPublicationId(publicationId),
            )
        }
        when {
            !coreReady -> {
                ContentStatePanel(
                    title = strings.downloadsUnavailableTitle,
                    body = strings.downloadsUnavailableBody,
                    icon = NexusIcons.Downloads,
                    tone = StatusTone.CAUTION,
                    showDemoNote = false,
                )
            }

            loading && !loaded -> {
                ContentStatePanel(
                    title = strings.downloadsLoadingTitle,
                    body = strings.downloadsLoadingBody,
                    icon = NexusIcons.Downloads,
                    tone = StatusTone.INFO,
                    showProgress = true,
                    showDemoNote = false,
                )
            }

            error != null -> {
                ContentStatePanel(
                    title = strings.downloadsErrorTitle,
                    body = strings.downloadsErrorBody,
                    icon = NexusIcons.Error,
                    tone = StatusTone.NEGATIVE,
                    actionLabel = strings.downloadsRetry,
                    onAction = onRetry,
                    showDemoNote = false,
                )
            }

            records.isEmpty() -> {
                ContentStatePanel(
                    title = strings.downloadsEmptyTitle,
                    body = strings.downloadsEmptyBody,
                    icon = NexusIcons.Downloads,
                    tone = StatusTone.NEUTRAL,
                    showDemoNote = false,
                )
            }

            else -> {
                TransferSections(
                    records = records,
                    busy = busy,
                    busyTarget = busyTarget,
                    onPause = onPause,
                    onResume = onResume,
                    onCancel = { pendingCancel = it },
                    onRemove = { pendingRemove = it },
                )
            }
        }
    }

    val cancelling = pendingCancel
    if (cancelling != null) {
        NexusConfirmDialog(
            title = strings.downloadsCancelDialogTitle,
            body = strings.downloadsCancelDialogBody,
            confirmLabel = strings.downloadsCancelDialogConfirm,
            demo = false,
            onConfirm = {
                pendingCancel = null
                onCancel(cancelling.downloadId)
            },
            onDismiss = { pendingCancel = null },
        )
    }

    val removing = pendingRemove
    if (removing != null) {
        NexusConfirmDialog(
            title = strings.downloadsRemoveDialogTitle,
            body = strings.downloadsRemoveDialogBody,
            confirmLabel = strings.downloadsRemoveDialogConfirm,
            demo = false,
            onConfirm = {
                pendingRemove = null
                onRemove(removing.downloadId)
            },
            onDismiss = { pendingRemove = null },
        )
    }
}

@Composable
private fun TransferSections(
    records: List<DownloadRecord>,
    busy: Boolean,
    busyTarget: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (DownloadRecord) -> Unit,
    onRemove: (DownloadRecord) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val active = records.filter { it.state == DownloadState.PENDING || it.state == DownloadState.DOWNLOADING }
    val paused = records.filter { it.state == DownloadState.PAUSED }
    val stopped = records.filter { it.state == DownloadState.FAILED || it.state == DownloadState.CANCELLED }

    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg)) {
        if (active.isNotEmpty()) {
            TransferSection(
                title = strings.downloadsActiveSection,
                records = active,
                busy = busy,
                busyTarget = busyTarget,
                onPause = onPause,
                onResume = onResume,
                onCancel = onCancel,
                onRemove = onRemove,
            )
        }
        if (paused.isNotEmpty()) {
            TransferSection(
                title = strings.downloadsPausedSection,
                records = paused,
                busy = busy,
                busyTarget = busyTarget,
                onPause = onPause,
                onResume = onResume,
                onCancel = onCancel,
                onRemove = onRemove,
            )
        }
        if (stopped.isNotEmpty()) {
            TransferSection(
                title = strings.downloadsStoppedSection,
                records = stopped,
                busy = busy,
                busyTarget = busyTarget,
                onPause = onPause,
                onResume = onResume,
                onCancel = onCancel,
                onRemove = onRemove,
            )
        }
    }
}

@Composable
private fun TransferSection(
    title: String,
    records: List<DownloadRecord>,
    busy: Boolean,
    busyTarget: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (DownloadRecord) -> Unit,
    onRemove: (DownloadRecord) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
        NexusSectionHeader(
            title = title,
            subtitle = strings.recordsCount(records.size),
        )
        records.forEach { record ->
            TransferCard(
                record = record,
                busy = busy && busyTarget == record.downloadId,
                enabled = !busy,
                onPause = { onPause(record.downloadId) },
                onResume = { onResume(record.downloadId) },
                onCancel = { onCancel(record) },
                onRemove = { onRemove(record) },
            )
        }
    }
}

@Composable
private fun TransferCard(
    record: DownloadRecord,
    busy: Boolean,
    enabled: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = record.contentId,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(
                text = downloadStateLabel(record.state, strings),
                tone = downloadStateTone(record.state),
                icon = downloadStateIcon(record.state),
            )
        }

        LinearProgressIndicator(
            progress = { record.progress },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text =
                    strings.downloadsBytesProgress(
                        formatByteSize(record.verifiedBytes),
                        formatByteSize(record.expectedSize),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = strings.downloadsPercent((record.progress * PERCENT_SCALE).roundToInt()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        record.sourcePeer?.let { peer ->
            Text(
                text = strings.downloadsSourcePeerLabel(peer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        record.lastError?.let { code ->
            Text(
                text = strings.downloadsLastError(code),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (record.safety.warn) {
            Text(
                text = strings.downloadsSafetyWarning(record.safety.message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = NexusSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (record.state) {
                DownloadState.PENDING, DownloadState.DOWNLOADING -> {
                    NexusSecondaryButton(
                        text = strings.downloadsActionPause,
                        onClick = onPause,
                        enabled = enabled && !busy,
                    )
                    NexusDangerButton(
                        text = strings.downloadsActionCancel,
                        onClick = onCancel,
                        enabled = enabled,
                    )
                }

                DownloadState.PAUSED, DownloadState.FAILED -> {
                    NexusSecondaryButton(
                        text = strings.downloadsActionResume,
                        onClick = onResume,
                        enabled = enabled && !busy,
                    )
                    NexusTertiaryButton(
                        text = strings.downloadsActionRemove,
                        onClick = onRemove,
                        enabled = enabled && !busy,
                    )
                }

                DownloadState.CANCELLED -> {
                    NexusTertiaryButton(
                        text = strings.downloadsActionRemove,
                        onClick = onRemove,
                        enabled = enabled && !busy,
                    )
                }

                DownloadState.COMPLETED -> {
                    // Completed rows are promoted into the library and do not stay here.
                }
            }
            if (busy) {
                Text(
                    text = strings.downloadsBusy,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun downloadStateLabel(
    state: DownloadState,
    strings: NexusStrings,
): String =
    when (state) {
        DownloadState.PENDING -> strings.downloadsStatePending
        DownloadState.DOWNLOADING -> strings.downloadsStateDownloading
        DownloadState.PAUSED -> strings.downloadsStatePaused
        DownloadState.FAILED -> strings.downloadsStateFailed
        DownloadState.CANCELLED -> strings.downloadsStateCancelled
        DownloadState.COMPLETED -> strings.downloadsStateCompleted
    }

private fun downloadStateTone(state: DownloadState): StatusTone =
    when (state) {
        DownloadState.PENDING -> StatusTone.NEUTRAL
        DownloadState.DOWNLOADING -> StatusTone.INFO
        DownloadState.PAUSED -> StatusTone.CAUTION
        DownloadState.FAILED -> StatusTone.NEGATIVE
        DownloadState.CANCELLED -> StatusTone.NEUTRAL
        DownloadState.COMPLETED -> StatusTone.AVAILABLE
    }

private fun downloadStateIcon(state: DownloadState): ImageVector =
    when (state) {
        DownloadState.PENDING -> NexusIcons.Clock
        DownloadState.DOWNLOADING -> NexusIcons.Downloads
        DownloadState.PAUSED -> NexusIcons.Pause
        DownloadState.FAILED -> NexusIcons.Error
        DownloadState.CANCELLED -> NexusIcons.Stop
        DownloadState.COMPLETED -> NexusIcons.Check
    }
