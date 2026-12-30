@file:Suppress("TooManyFunctions")

package io.nexus.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nexus.core.api.ExploreCategoryCount
import io.nexus.core.api.ExploreCoverage
import io.nexus.core.api.ExploreItem
import io.nexus.core.api.ExploreMode
import io.nexus.core.api.PublicationAvailability
import io.nexus.core.api.PublicationCategory
import io.nexus.ui.components.NexusActionRow
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusChoiceChip
import io.nexus.ui.components.NexusGroupLabel
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusInlineEmpty
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTag
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * Explore backed by the core's verified local index.
 *
 * Explore is local-only in this build. The screen shows only records from the
 * local index and never implies that a peer or index provider contributed a result.
 */
@Composable
public fun ExploreScreen(
    coreReady: Boolean,
    items: List<ExploreItem>,
    categories: List<ExploreCategoryCount>,
    coverage: ExploreCoverage?,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    mode: ExploreMode,
    category: PublicationCategory?,
    hasMore: Boolean,
    onModeChange: (ExploreMode) -> Unit,
    onCategoryChange: (PublicationCategory?) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenPublish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    NexusScreen(
        modifier = modifier,
        title = strings.exploreTitle,
        subtitle = strings.exploreSubtitle,
    ) {
        NexusInfoBanner(
            title = strings.exploreLocalOnlyTitle,
            body = strings.exploreLocalOnlyBody,
            tone = StatusTone.INFO,
            icon = NexusIcons.Lock,
        )
        if (!coreReady) {
            NexusInfoBanner(
                title = strings.exploreUnavailableTitle,
                body = strings.exploreUnavailableBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            return@NexusScreen
        }
        if (coverage != null) {
            CoverageSummary(coverage = coverage)
        }
        NexusActionRow(
            title = strings.explorePublishAction,
            subtitle = strings.publishSubtitle,
            icon = NexusIcons.Upload,
            onClick = onOpenPublish,
        )
        NexusGroupLabel(text = strings.exploreCategories)
        CategoryFilter(
            category = category,
            categories = categories,
            onCategoryChange = onCategoryChange,
        )
        NexusGroupLabel(text = strings.exploreOrderLabel)
        ModeFilter(
            mode = mode,
            onModeChange = onModeChange,
        )
        when {
            error != null -> {
                ExploreErrorCard(onRetry = onRetry)
            }

            !loaded -> {
                ExploreLoadingCard()
            }

            items.isEmpty() -> {
                ExploreEmptyState(
                    filtered = category != null,
                    onCategoryChange = onCategoryChange,
                    onOpenPublish = onOpenPublish,
                )
            }

            else -> {
                ExploreGroups(items = items, onOpenFile = onOpenFile)
                Text(
                    text = strings.recordsCount(items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasMore) {
                    NexusPrimaryButton(
                        text = strings.exploreLoadMore,
                        onClick = onLoadMore,
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        AvailabilityGuide()
    }
}

@Composable
private fun CoverageSummary(coverage: ExploreCoverage) {
    val strings = LocalNexusStrings.current
    if (coverage.label.isNotBlank()) {
        Text(
            text = coverage.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!coverage.distributed) {
        Text(
            text = strings.exploreCoverageLocalOnly,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryFilter(
    category: PublicationCategory?,
    categories: List<ExploreCategoryCount>,
    onCategoryChange: (PublicationCategory?) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val counts = categories.associate { it.category to it.count }
    val total = categories.sumOf { it.count }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        NexusChoiceChip(
            text = categoryChipLabel(strings.categoryAll, total, strings),
            selected = category == null,
            onClick = { onCategoryChange(null) },
        )
        PublicationCategory.entries.forEach { option ->
            NexusChoiceChip(
                text = categoryChipLabel(categoryLabel(option, strings), counts[option] ?: 0, strings),
                selected = category == option,
                onClick = { onCategoryChange(option) },
            )
        }
    }
}

private fun categoryChipLabel(
    name: String,
    count: Int,
    strings: NexusStrings,
): String = if (count > 0) strings.exploreCategoryCount(name, count) else name

@Composable
private fun ModeFilter(
    mode: ExploreMode,
    onModeChange: (ExploreMode) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        NexusChoiceChip(
            text = strings.exploreModeRecent,
            selected = mode == ExploreMode.RECENT,
            onClick = { onModeChange(ExploreMode.RECENT) },
        )
        NexusChoiceChip(
            text = strings.exploreModeRandom,
            selected = mode == ExploreMode.RANDOM,
            onClick = { onModeChange(ExploreMode.RANDOM) },
        )
    }
}

@Composable
private fun ExploreGroups(
    items: List<ExploreItem>,
    onOpenFile: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    ExploreGroup(
        title = strings.exploreLocalSection,
        items = items.filter { it.availability == PublicationAvailability.LOCAL },
        onOpenFile = onOpenFile,
    )
    ExploreGroup(
        title = strings.exploreAvailableSection,
        items = items.filter { it.availability == PublicationAvailability.AVAILABLE_NOW },
        onOpenFile = onOpenFile,
    )
    ExploreGroup(
        title = strings.exploreSeenSection,
        items = items.filter { it.availability == PublicationAvailability.SEEN_RECENTLY },
        onOpenFile = onOpenFile,
    )
    ExploreGroup(
        title = strings.exploreRecordSection,
        items =
            items.filter {
                it.availability == PublicationAvailability.NO_KNOWN_SOURCE ||
                    it.availability == PublicationAvailability.RECORD_ONLY ||
                    it.availability == PublicationAvailability.UNKNOWN
            },
        onOpenFile = onOpenFile,
    )
}

@Composable
private fun ExploreGroup(
    title: String,
    items: List<ExploreItem>,
    onOpenFile: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    if (items.isEmpty()) {
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
        NexusSectionHeader(
            title = title,
            subtitle = strings.recordsCount(items.size),
        )
        items.forEach { item ->
            ExploreItemCard(item = item, onClick = { onOpenFile(item.recordId) })
        }
    }
}

@Composable
private fun ExploreItemCard(
    item: ExploreItem,
    onClick: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onClickLabel = strings.openRecord(item.title),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
        ) {
            Icon(
                imageVector = NexusIcons.File,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        listOfNotNull(
                            shortId(
                                item.identityId,
                            ).takeIf { it.isNotBlank() },
                            categoryLabel(item.category ?: PublicationCategory.OTHER, strings),
                        ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = NexusIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.summary.isNotBlank()) {
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = availabilityLabel(item.availability, strings),
                tone = availabilityTone(item.availability),
                icon = availabilityIcon(item.availability),
            )
            item.tags.take(2).forEach { tag -> NexusTag(text = tag) }
            Spacer(modifier = Modifier.weight(1f))
            if (item.revision > 1L) {
                Text(
                    text = "r${item.revision}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ExploreEmptyState(
    filtered: Boolean,
    onCategoryChange: (PublicationCategory?) -> Unit,
    onOpenPublish: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    if (filtered) {
        NexusInlineEmpty(
            title = strings.exploreEmptyFilterTitle,
            body = strings.exploreEmptyFilterBody,
            actionLabel = strings.categoryAll,
            onAction = { onCategoryChange(null) },
        )
    } else {
        NexusInlineEmpty(
            title = strings.exploreEmptyTitle,
            body = strings.exploreEmptyBody,
            actionLabel = strings.publish,
            onAction = onOpenPublish,
        )
    }
}

@Composable
private fun ExploreLoadingCard() {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.exploreLoadingTitle,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = strings.exploreLoadingBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ExploreErrorCard(onRetry: () -> Unit) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.exploreErrorTitle,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = strings.exploreErrorBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NexusPrimaryButton(
            text = strings.exploreRetry,
            onClick = onRetry,
            icon = NexusIcons.Refresh,
        )
    }
}

@Composable
private fun AvailabilityGuide() {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.exploreStatusGuideTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = strings.fileGlobalNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.UNKNOWN,
            definition = strings.availabilityUnknownDefinition,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.LOCAL,
            definition = strings.availabilityLocalDefinition,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.AVAILABLE_NOW,
            definition = strings.availabilityAvailableNowDefinition,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.SEEN_RECENTLY,
            definition = strings.availabilitySeenRecentlyDefinition,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.NO_KNOWN_SOURCE,
            definition = strings.availabilityNoKnownSourceDefinition,
        )
        AvailabilityDefinition(
            availability = PublicationAvailability.RECORD_ONLY,
            definition = strings.availabilityRecordOnlyDefinition,
        )
    }
}

@Composable
private fun AvailabilityDefinition(
    availability: PublicationAvailability,
    definition: String,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
    ) {
        StatusBadge(
            text = availabilityLabel(availability, strings),
            tone = availabilityTone(availability),
            icon = availabilityIcon(availability),
        )
        Text(
            modifier = Modifier.weight(1f),
            text = definition,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun availabilityTone(availability: PublicationAvailability): StatusTone =
    when (availability) {
        PublicationAvailability.LOCAL -> StatusTone.INFO

        PublicationAvailability.AVAILABLE_NOW -> StatusTone.AVAILABLE

        PublicationAvailability.UNKNOWN,
        PublicationAvailability.SEEN_RECENTLY,
        PublicationAvailability.NO_KNOWN_SOURCE,
        PublicationAvailability.RECORD_ONLY,
        -> StatusTone.NEUTRAL
    }

private fun availabilityIcon(availability: PublicationAvailability) =
    when (availability) {
        PublicationAvailability.LOCAL,
        PublicationAvailability.AVAILABLE_NOW,
        -> NexusIcons.Check

        PublicationAvailability.SEEN_RECENTLY -> NexusIcons.Refresh

        PublicationAvailability.NO_KNOWN_SOURCE -> NexusIcons.Warning

        PublicationAvailability.UNKNOWN,
        PublicationAvailability.RECORD_ONLY,
        -> NexusIcons.Info
    }
