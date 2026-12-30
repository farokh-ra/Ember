@file:Suppress("TooManyFunctions")

package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.PublicationProvider
import io.nexus.ui.components.ContentStatePanel
import io.nexus.ui.components.NexusActionRow
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusConfirmDialog
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusKeyValue
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTag
import io.nexus.ui.components.RecordVerificationBadge
import io.nexus.ui.components.ServingBadge
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.UnpublishedBadge
import io.nexus.ui.components.formatByteSize
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * Details for one publication record.
 *
 * The record is read from the core, local or looked up on the network; the
 * screen never fetches a peer copy without a download action.
 */
@Composable
public fun FileDetailsScreen(
    recordId: String,
    localPublication: LocalPublication?,
    localLoading: Boolean,
    localError: String?,
    unpublishing: Boolean,
    unpublishFailed: Boolean,
    remote: Boolean,
    providers: List<PublicationProvider>,
    downloading: Boolean,
    downloadError: String?,
    onRetry: () -> Unit,
    onUnpublish: (String) -> Unit,
    onDownload: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LocalPublicationDetails(
        publicationId = recordId,
        publication = localPublication,
        loading = localLoading,
        error = localError,
        unpublishing = unpublishing,
        unpublishFailed = unpublishFailed,
        remote = remote,
        providers = providers,
        downloading = downloading,
        downloadError = downloadError,
        onRetry = onRetry,
        onUnpublish = onUnpublish,
        onDownload = onDownload,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Real details for a signed publication, local or looked up on the network. */
@Composable
private fun LocalPublicationDetails(
    publicationId: String,
    publication: LocalPublication?,
    loading: Boolean,
    error: String?,
    unpublishing: Boolean,
    unpublishFailed: Boolean,
    remote: Boolean,
    providers: List<PublicationProvider>,
    downloading: Boolean,
    downloadError: String?,
    onRetry: () -> Unit,
    onUnpublish: (String) -> Unit,
    onDownload: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val strings = LocalNexusStrings.current
    var showUnpublishDialog by remember { mutableStateOf(false) }

    if (publication == null) {
        NexusScreen(
            modifier = modifier,
            title = strings.fileDetailsTitle,
            onBack = onBack,
        ) {
            if (loading) {
                Text(
                    text = strings.loadingTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ContentStatePanel(
                    title =
                        if (error == null) {
                            strings.fileNotFoundTitle
                        } else {
                            strings.libraryErrorTitle
                        },
                    body = strings.publishDetailsUnavailableBody,
                    icon = NexusIcons.File,
                    tone = StatusTone.NEUTRAL,
                    actionLabel = strings.libraryRetry,
                    onAction = onRetry,
                )
            }
        }
        return
    }

    NexusScreen(
        modifier = modifier,
        title = publication.title,
        subtitle =
            if (remote) {
                "${strings.fileRemoteRecordTitle} · ${availabilityLabel(publication.availability, strings)}"
            } else {
                "${strings.fileOwnedByYou} · ${strings.availabilityLocal}"
            },
        onBack = onBack,
    ) {
        if (remote) {
            NexusInfoBanner(
                title = strings.fileRemoteRecordTitle,
                body = strings.fileRemoteRecordBody,
                tone = StatusTone.INFO,
                icon = NexusIcons.Globe,
            )
        } else {
            NexusInfoBanner(
                title = strings.publishLocalOnlyTitle,
                body = strings.publishLocalOnlyBody,
                tone = StatusTone.INFO,
                icon = NexusIcons.Lock,
            )
        }
        if (publication.tombstoned) {
            NexusInfoBanner(
                title = strings.fileUnpublishedWarning,
                body = strings.publishDetailsUnpublished,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
        }
        LocalAvailabilitySection(publication, remote)
        LocalActionsSection(
            publication = publication,
            remote = remote,
            providers = providers,
            downloading = downloading,
            downloadError = downloadError,
            unpublishing = unpublishing,
            unpublishFailed = unpublishFailed,
            onDownload = onDownload,
            onUnpublish = { showUnpublishDialog = true },
        )
        if (remote) {
            RemoteProvidersSection(providers)
        }
        LocalVerificationSection(publication)
        LocalPreviewSection(publication)
        LocalMetadataSection(publication)
        val description = publication.description
        if (!description.isNullOrBlank()) {
            LocalDescriptionSection(description)
        }
    }

    if (showUnpublishDialog) {
        NexusConfirmDialog(
            title = strings.fileUnpublishDialogTitle,
            body = strings.fileUnpublishDialogBody,
            confirmLabel = strings.fileUnpublishDialogConfirm,
            onConfirm = {
                showUnpublishDialog = false
                onUnpublish(publicationId)
            },
            onDismiss = { showUnpublishDialog = false },
        )
    }
}

@Composable
private fun RemoteProvidersSection(providers: List<PublicationProvider>) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(
            title = strings.fileRemoteSourcesTitle,
            subtitle = strings.sourceCount(providers.size),
        )
        if (providers.isEmpty()) {
            Text(
                text = strings.fileRemoteSourcesEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            providers.forEach { provider ->
                NexusKeyValue(
                    label = strings.networkPeerId,
                    value = provider.peerId,
                    monospace = true,
                )
            }
        }
    }
}

@Composable
private fun LocalAvailabilitySection(
    publication: LocalPublication,
    remote: Boolean,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileSectionAvailability)
        Row(horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
            StatusBadge(
                text = availabilityLabel(publication.availability, strings),
                tone =
                    if (publication.availability == io.nexus.core.api.PublicationAvailability.LOCAL) {
                        StatusTone.INFO
                    } else {
                        StatusTone.NEUTRAL
                    },
                icon = NexusIcons.Hosted,
            )
            ServingBadge(serving = publication.serving)
            if (publication.tombstoned) {
                UnpublishedBadge()
            }
            if (!remote) {
                NexusTag(text = strings.fileOwnedByYou)
            }
        }
        Text(
            text = availabilityDefinition(publication.availability, strings),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text =
                if (publication.serving) {
                    strings.publishDetailsRetained
                } else {
                    strings.publishNotServing
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!remote) {
            NexusInfoBanner(
                title = strings.publishDetailsNoSourcesTitle,
                body = strings.publishDetailsNoSourcesBody,
                tone = StatusTone.NEUTRAL,
                icon = NexusIcons.Info,
            )
        }
    }
}

@Composable
private fun LocalActionsSection(
    publication: LocalPublication,
    remote: Boolean,
    providers: List<PublicationProvider>,
    downloading: Boolean,
    downloadError: String?,
    unpublishing: Boolean,
    unpublishFailed: Boolean,
    onDownload: () -> Unit,
    onUnpublish: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    val canDownload = remote && providers.isNotEmpty() && !downloading
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileSectionActions)
        NexusActionRow(
            title = strings.fileDownload,
            subtitle =
                when {
                    downloading -> strings.fileDownloadBusy
                    remote && providers.isNotEmpty() -> strings.fileRemoteDownloadBody(providers.size)
                    remote -> strings.fileRemoteDownloadUnavailable
                    else -> strings.fileDownloadUnavailable
                },
            icon = NexusIcons.Downloads,
            onClick = if (canDownload) onDownload else null,
            enabled = canDownload,
        )
        if (downloadError != null) {
            Text(
                text = strings.downloadsCommandFailed,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        NexusActionRow(
            title = strings.fileHost,
            subtitle = strings.fileHostUnavailable,
            icon = NexusIcons.Hosted,
            enabled = false,
        )
        if (!remote) {
            if (!publication.tombstoned) {
                NexusActionRow(
                    title = strings.fileUnpublish,
                    subtitle =
                        if (unpublishing) {
                            strings.publishPublishing
                        } else {
                            strings.fileUnpublishSubtitle
                        },
                    icon = NexusIcons.Trash,
                    onClick = onUnpublish,
                    enabled = !unpublishing,
                )
            } else {
                NexusActionRow(
                    title = strings.fileUnpublish,
                    subtitle = strings.fileAlreadyUnpublished,
                    icon = NexusIcons.Trash,
                    enabled = false,
                )
            }
            if (unpublishFailed) {
                Text(
                    text = strings.publishFailed,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            NexusSectionHeader(title = strings.fileUnpublishLimitsTitle)
            Text(
                text = strings.fileUnpublishLimitsBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "• ${strings.fileUnpublishStopsServing}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "• ${strings.fileUnpublishRetainsLocal}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "• ${strings.fileUnpublishNotGlobal}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LocalVerificationSection(publication: LocalPublication) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileSectionVerification)
        RecordVerificationBadge(verified = publication.signatureVerified)
        NexusKeyValue(
            label = strings.fileSignatureStatusLabel,
            value =
                if (publication.signatureVerified) {
                    strings.fileSignatureVerified
                } else {
                    strings.fileSignatureUnverified
                },
        )
        NexusKeyValue(
            label = strings.fileServingStatusLabel,
            value = if (publication.serving) strings.fileServingNow else strings.fileNotServing,
        )
        NexusKeyValue(
            label = strings.fileAvailabilityStatusLabel,
            value = availabilityLabel(publication.availability, strings),
        )
        NexusKeyValue(
            label = strings.publishAfterAnnounced,
            value = if (publication.announced) strings.publishAnnouncedYes else strings.publishAnnouncedNo,
        )
        Text(
            text = strings.fileVerificationSeparate,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocalPreviewSection(publication: LocalPublication) {
    val strings = LocalNexusStrings.current
    val preview = publication.preview
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileSectionPreview)
        StatusBadge(
            text =
                if (preview.supported) {
                    strings.filePreviewSupported
                } else {
                    strings.filePreviewUnsupported
                },
            tone = if (preview.supported) StatusTone.INFO else StatusTone.NEUTRAL,
            icon = NexusIcons.File,
        )
        NexusKeyValue(
            label = strings.publishDetailsPreviewKind,
            value = corePreviewKind(preview.kind, strings),
        )
        Text(
            text = corePreviewReason(preview.reason, strings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = strings.filePreviewNoAutoExecute,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocalMetadataSection(publication: LocalPublication) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileSectionMetadata)
        NexusKeyValue(label = strings.publishDetailsFile, value = publication.filename)
        NexusKeyValue(label = strings.fileSize, value = formatByteSize(publication.sizeBytes))
        NexusKeyValue(label = strings.fileCategory, value = categoryLabel(publication.category, strings))
        NexusKeyValue(label = strings.fileRecordVersion, value = publication.revision.toString())
        NexusKeyValue(
            label = strings.fileContentId,
            value = shortId(publication.contentId),
            monospace = true,
        )
        NexusKeyValue(
            label = strings.publishPublicationId,
            value = shortId(publication.publicationId),
            monospace = true,
        )
        if (publication.tags.isNotEmpty()) {
            Text(
                text = strings.fileTags,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            ) {
                publication.tags.forEach { tag -> NexusTag(text = tag) }
            }
        }
    }
}

@Composable
private fun LocalDescriptionSection(description: String) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusSectionHeader(title = strings.fileDescription)
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun corePreviewKind(
    kind: String,
    strings: NexusStrings,
): String =
    when (kind) {
        "text" -> strings.filePreviewKindText
        "image" -> strings.filePreviewKindImage
        else -> strings.filePreviewKindNone
    }

private fun corePreviewReason(
    reason: String,
    strings: NexusStrings,
): String =
    when (reason) {
        "plain_text" -> strings.filePreviewReasonPlainText
        "raster_image" -> strings.filePreviewReasonRasterImage
        else -> strings.filePreviewReasonUnsupported
    }
