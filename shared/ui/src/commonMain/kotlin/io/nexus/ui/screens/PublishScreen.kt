package io.nexus.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import io.nexus.core.api.LocalImport
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.PublicationAvailability
import io.nexus.core.api.PublicationCategory
import io.nexus.core.api.PublishResult
import io.nexus.ui.components.NexusActionRow
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusKeyValue
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTag
import io.nexus.ui.components.NexusTertiaryButton
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.formatByteSize
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * Publish form backed by the real core.
 *
 * Only an already imported file can be published, and the core receives its
 * content ID rather than a path. The screen says plainly that networking is
 * disabled, so the signed record stays local.
 */
@Composable
public fun PublishScreen(
    imports: List<LocalImport>,
    publications: List<LocalPublication>,
    selectedImport: LocalImport?,
    publishing: Boolean,
    publishError: String?,
    lastPublished: PublishResult.Published?,
    publicationsLoaded: Boolean,
    publicationsError: String?,
    coreReady: Boolean,
    onSelectImport: (LocalImport) -> Unit,
    onPublish: (String, String, PublicationCategory, List<String>) -> Unit,
    onOpenDetails: (String) -> Unit,
    onGoToLibrary: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    var choosingFile by remember(selectedImport) { mutableStateOf(selectedImport == null) }
    var displayName by remember(selectedImport) { mutableStateOf(selectedImport?.displayName.orEmpty()) }
    var description by remember(selectedImport) { mutableStateOf("") }
    var tagsText by remember(selectedImport) { mutableStateOf("") }
    var category by remember(selectedImport) { mutableStateOf(PublicationCategory.OTHER) }

    NexusScreen(
        modifier = modifier,
        title = strings.publishTitle,
        subtitle = strings.publishSubtitle,
        onBack = onBack,
    ) {
        NexusInfoBanner(
            title = strings.publishLocalOnlyTitle,
            body = strings.publishLocalOnlyBody,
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
        lastPublished?.let { published ->
            PublishResultCard(published = published, onOpenDetails = onOpenDetails)
        }
        NexusSectionHeader(
            title = strings.publishSelectFileTitle,
            subtitle = strings.publishSelectFileBody,
        )
        val selection = selectedImport
        when {
            imports.isEmpty() -> {
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.publishNoFilesTitle,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = strings.publishNoFilesBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NexusPrimaryButton(
                        text = strings.publishGoToLibrary,
                        onClick = onGoToLibrary,
                        icon = NexusIcons.Folder,
                    )
                }
            }

            selection != null && !choosingFile -> {
                SelectedFileCard(
                    item = selection,
                    onChangeFile = { choosingFile = true },
                )
            }

            else -> {
                imports.forEach { item ->
                    NexusActionRow(
                        title = item.displayName,
                        subtitle = "${formatByteSize(item.sizeBytes)} · ${shortId(item.contentId)}",
                        icon = NexusIcons.File,
                        onClick = {
                            onSelectImport(item)
                            choosingFile = false
                        },
                    )
                }
            }
        }
        if (selection != null) {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                NexusSectionHeader(title = strings.publishFileLabel)
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(strings.publishNameLabel) },
                    placeholder = { Text(strings.publishNamePlaceholder) },
                    singleLine = true,
                    enabled = !publishing,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.publishDescriptionLabel) },
                    placeholder = { Text(strings.publishDescriptionPlaceholder) },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !publishing,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text(strings.publishTagsLabel) },
                    placeholder = { Text(strings.publishTagsPlaceholder) },
                    supportingText = { Text(strings.publishTagsHint) },
                    singleLine = true,
                    enabled = !publishing,
                )
                Text(
                    text = strings.publishCategoryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CategoryRow(
                    selected = category,
                    enabled = !publishing,
                    onSelect = { category = it },
                )
                if (publishError != null) {
                    Text(
                        text = strings.publishFailed,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                NexusPrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    text = if (publishing) strings.publishPublishing else strings.publishButton,
                    onClick = {
                        onPublish(displayName, description, category, splitTags(tagsText))
                    },
                    enabled = !publishing && displayName.isNotBlank(),
                    icon = NexusIcons.Upload,
                )
                Text(
                    text = strings.publishButtonNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PublishedFilesSection(
            publications = publications,
            loaded = publicationsLoaded,
            error = publicationsError,
            onOpenDetails = onOpenDetails,
        )
    }
}

@Composable
private fun SelectedFileCard(
    item: LocalImport,
    onChangeFile: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.publishSelectedFileTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatByteSize(item.sizeBytes)} · ${shortId(item.contentId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NexusTertiaryButton(
                text = strings.publishChangeFile,
                onClick = onChangeFile,
                icon = NexusIcons.Folder,
            )
        }
    }
}

@Composable
private fun CategoryRow(
    selected: PublicationCategory,
    enabled: Boolean,
    onSelect: (PublicationCategory) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        PublicationCategory.entries.forEach { category ->
            if (category == selected) {
                NexusPrimaryButton(
                    text = categoryLabel(category, strings),
                    onClick = { onSelect(category) },
                    enabled = enabled,
                )
            } else {
                NexusSecondaryButton(
                    text = categoryLabel(category, strings),
                    onClick = { onSelect(category) },
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun PublishResultCard(
    published: PublishResult.Published,
    onOpenDetails: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        NexusInfoBanner(
            title = strings.publishSucceededTitle,
            body = strings.publishSucceededBody,
            tone = StatusTone.AVAILABLE,
            icon = NexusIcons.Check,
        )
        NexusKeyValue(
            label = strings.publishAfterContentId,
            value = shortId(published.contentId),
            monospace = true,
        )
        NexusKeyValue(
            label = strings.publishPublicationId,
            value = shortId(published.publicationId),
            monospace = true,
        )
        NexusKeyValue(
            label = strings.fileRecordVersion,
            value = published.revision.toString(),
        )
        NexusKeyValue(
            label = strings.publishAfterSignature,
            value = strings.publishSignatureVerified,
        )
        NexusKeyValue(
            label = strings.publishAfterServing,
            value = if (published.serving) strings.publishServingLocal else strings.publishNotServing,
        )
        NexusKeyValue(
            label = strings.publishAfterAvailability,
            value =
                if (published.announced) {
                    strings.availabilityAvailableNow
                } else {
                    strings.publishAnnouncedNo
                },
        )
        NexusPrimaryButton(
            text = strings.publishViewDetails,
            onClick = { onOpenDetails(published.publicationId) },
            icon = NexusIcons.ChevronRight,
        )
    }
}

@Composable
private fun PublishedFilesSection(
    publications: List<LocalPublication>,
    loaded: Boolean,
    error: String?,
    onOpenDetails: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusSectionHeader(
        title = strings.publishPublishedFilesTitle,
        subtitle = if (loaded) strings.publishFileCount(publications.size) else null,
    )
    when {
        error != null -> {
            NexusCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.libraryErrorBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        !loaded -> {
            Text(
                text = strings.loadingTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        publications.isEmpty() -> {
            Text(
                text = strings.publishPublishedFilesEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> {
            publications.forEach { publication ->
                NexusActionRow(
                    title = publication.title,
                    subtitle =
                        "${formatByteSize(
                            publication.sizeBytes,
                        )} · ${availabilityLabel(publication.availability, strings)}",
                    icon = NexusIcons.File,
                    onClick = { onOpenDetails(publication.publicationId) },
                )
            }
        }
    }
}

private fun splitTags(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

internal fun categoryLabel(
    category: PublicationCategory,
    strings: NexusStrings,
): String =
    when (category) {
        PublicationCategory.DOCUMENTS -> strings.publishCategoryDocuments
        PublicationCategory.IMAGES -> strings.publishCategoryImages
        PublicationCategory.AUDIO -> strings.publishCategoryAudio
        PublicationCategory.VIDEO -> strings.publishCategoryVideo
        PublicationCategory.SOFTWARE -> strings.publishCategorySoftware
        PublicationCategory.DATA -> strings.publishCategoryData
        PublicationCategory.ARCHIVES -> strings.publishCategoryArchives
        PublicationCategory.OTHER -> strings.publishCategoryOther
    }

internal fun availabilityLabel(
    availability: PublicationAvailability,
    strings: NexusStrings,
): String =
    when (availability) {
        PublicationAvailability.UNKNOWN -> strings.availabilityUnknown
        PublicationAvailability.LOCAL -> strings.availabilityLocal
        PublicationAvailability.AVAILABLE_NOW -> strings.availabilityAvailableNow
        PublicationAvailability.SEEN_RECENTLY -> strings.availabilitySeenRecently
        PublicationAvailability.NO_KNOWN_SOURCE -> strings.availabilityNoKnownSource
        PublicationAvailability.RECORD_ONLY -> strings.availabilityRecordOnly
    }

internal fun availabilityDefinition(
    availability: PublicationAvailability,
    strings: NexusStrings,
): String =
    when (availability) {
        PublicationAvailability.UNKNOWN -> strings.availabilityUnknownDefinition
        PublicationAvailability.LOCAL -> strings.availabilityLocalDefinition
        PublicationAvailability.AVAILABLE_NOW -> strings.availabilityAvailableNowDefinition
        PublicationAvailability.SEEN_RECENTLY -> strings.availabilitySeenRecentlyDefinition
        PublicationAvailability.NO_KNOWN_SOURCE -> strings.availabilityNoKnownSourceDefinition
        PublicationAvailability.RECORD_ONLY -> strings.availabilityRecordOnlyDefinition
    }

internal fun shortId(value: String): String =
    if (value.length <= SHORT_ID_LENGTH) {
        value
    } else {
        "${value.take(SHORT_ID_HEAD)}…${value.takeLast(SHORT_ID_TAIL)}"
    }

private const val SHORT_ID_LENGTH: Int = 12
private const val SHORT_ID_HEAD: Int = 8
private const val SHORT_ID_TAIL: Int = 4
