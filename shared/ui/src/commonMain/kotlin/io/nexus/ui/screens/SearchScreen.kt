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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.nexus.core.api.PublicationAvailability
import io.nexus.core.api.PublicationCategory
import io.nexus.core.api.SearchCoverage
import io.nexus.core.api.SearchItem
import io.nexus.core.api.SearchKind
import io.nexus.core.api.SearchProviderCoverage
import io.nexus.core.api.SearchSort
import io.nexus.core.api.SearchSource
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusChoiceChip
import io.nexus.ui.components.NexusGroupLabel
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusInlineEmpty
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.NexusTag
import io.nexus.ui.components.StatusBadge
import io.nexus.ui.components.StatusTone
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSizes
import io.nexus.ui.theme.NexusSpacing

/**
 * Search backed by the core's verified index.
 *
 * Search never shows sample records. The response starts with rows from records
 * this device already verified; provider rows appear only when the core has a
 * connected peer, and the screen reports the coverage the core returned.
 */
@Composable
public fun SearchScreen(
    coreReady: Boolean,
    query: String,
    items: List<SearchItem>,
    coverage: SearchCoverage?,
    totalMatches: Int,
    sort: SearchSort,
    category: PublicationCategory?,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    hasMore: Boolean,
    providersPending: Boolean,
    cancelling: Boolean,
    cancelled: Boolean,
    onSearch: (String) -> Unit,
    onSortChange: (SearchSort) -> Unit,
    onCategoryChange: (PublicationCategory?) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    val focusManager = LocalFocusManager.current
    var queryText by remember { mutableStateOf(query) }

    fun submitSearch() {
        focusManager.clearFocus()
        if (queryText.isBlank()) {
            onClear()
        } else {
            onSearch(queryText)
        }
    }

    fun clearSearch() {
        queryText = ""
        focusManager.clearFocus()
        onClear()
    }

    NexusScreen(
        modifier = modifier,
        title = strings.searchTitle,
        subtitle = strings.searchSubtitle,
    ) {
        NexusInfoBanner(
            title = strings.searchLocalOnlyTitle,
            body = strings.searchLocalOnlyBody,
            tone = StatusTone.INFO,
            icon = NexusIcons.Lock,
        )
        if (!coreReady) {
            NexusInfoBanner(
                title = strings.searchUnavailableTitle,
                body = strings.searchUnavailableBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            return@NexusScreen
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                modifier = Modifier.weight(1f),
                value = queryText,
                onValueChange = { queryText = it },
                label = { Text(strings.searchTitle) },
                placeholder = { Text(strings.searchPlaceholder) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = NexusIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (queryText.isNotEmpty()) {
                        IconButton(
                            modifier = Modifier.size(NexusSizes.minimumTouchTarget),
                            onClick = { clearSearch() },
                        ) {
                            Icon(
                                imageVector = NexusIcons.Close,
                                contentDescription = strings.searchClear,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
            )
            NexusPrimaryButton(
                text = strings.searchAction,
                onClick = { submitSearch() },
                icon = NexusIcons.Search,
            )
        }
        NexusGroupLabel(text = strings.exploreCategories)
        CategoryFilter(category = category, onCategoryChange = onCategoryChange)
        NexusGroupLabel(text = strings.searchSortLabel)
        SortFilter(sort = sort, onSortChange = onSortChange)
        if (coverage != null) {
            CoverageSummary(
                coverage = coverage,
                providersPending = providersPending,
                cancelling = cancelling,
                cancelled = cancelled,
                onCancel = onCancel,
            )
        }
        when {
            error != null -> {
                SearchErrorCard(onRetry = onRetry)
            }

            query.isBlank() -> {
                NexusInlineEmpty(
                    title = strings.searchBlankTitle,
                    body = strings.searchBlankBody,
                )
            }

            !loaded -> {
                SearchLoadingCard()
            }

            items.isEmpty() && providersPending -> {
                NexusInlineEmpty(
                    title = strings.searchProvidersPendingTitle,
                    body = strings.searchProvidersPendingBody,
                )
            }

            items.isEmpty() -> {
                NexusInlineEmpty(
                    title = strings.searchNoResultsTitle,
                    body = strings.searchNoResultsBody,
                    actionLabel = strings.searchClearFilters,
                    onAction = { clearSearch() },
                )
            }

            else -> {
                SearchResults(
                    items = items,
                    totalMatches = totalMatches,
                    hasMore = hasMore,
                    loading = loading,
                    onLoadMore = onLoadMore,
                    onOpenFile = onOpenFile,
                    onOpenProfile = onOpenProfile,
                )
            }
        }
        AvailabilityGuide()
    }
}

@Composable
private fun CategoryFilter(
    category: PublicationCategory?,
    onCategoryChange: (PublicationCategory?) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        NexusChoiceChip(
            text = strings.categoryAll,
            selected = category == null,
            onClick = { onCategoryChange(null) },
        )
        PublicationCategory.entries.forEach { option ->
            NexusChoiceChip(
                text = categoryLabel(option, strings),
                selected = category == option,
                onClick = { onCategoryChange(option) },
            )
        }
    }
}

@Composable
private fun SortFilter(
    sort: SearchSort,
    onSortChange: (SearchSort) -> Unit,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        SearchSort.entries.forEach { option ->
            NexusChoiceChip(
                text = sortLabel(option, strings),
                selected = sort == option,
                onClick = { onSortChange(option) },
            )
        }
    }
}

@Composable
private fun CoverageSummary(
    coverage: SearchCoverage,
    providersPending: Boolean,
    cancelling: Boolean,
    cancelled: Boolean,
    onCancel: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        if (coverage.label.isNotBlank()) {
            Text(
                text = coverage.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (coverage.distributed) {
            Text(
                text =
                    strings.searchCoverageDistributed(
                        coverage.providersSucceeded,
                        coverage.providersQueried,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = strings.searchCoverageLocalOnly,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (coverage.mayBeIncomplete) {
            Text(
                text = strings.searchCoverageMayBeIncomplete,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (providersPending) {
            Text(
                text = strings.searchCoveragePending,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            NexusSecondaryButton(
                text = if (cancelling) strings.searchCancellingProviders else strings.searchCancelProviders,
                onClick = onCancel,
                enabled = !cancelling,
            )
        }
        if (cancelled) {
            Text(
                text = strings.searchCancelledProviders,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (coverage.providers.isNotEmpty()) {
            NexusGroupLabel(text = strings.searchProvidersTitle)
            coverage.providers.forEach { provider -> ProviderRow(provider = provider) }
        }
    }
}

@Composable
private fun ProviderRow(provider: SearchProviderCoverage) {
    val strings = LocalNexusStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shortId(provider.providerId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = strings.searchProviderRecords(provider.records),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StatusBadge(
            text = providerStateLabel(provider.state, strings),
            tone = providerStateTone(provider.state),
            icon = providerStateIcon(provider.state),
        )
    }
    val detail = provider.detail
    if (!detail.isNullOrBlank() && provider.state != "ok") {
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchResults(
    items: List<SearchItem>,
    totalMatches: Int,
    hasMore: Boolean,
    loading: Boolean,
    onLoadMore: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val total = maxOf(totalMatches, items.size)
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
        NexusSectionHeader(
            title = strings.searchResultCount(total),
            subtitle = strings.searchShowing(items.size, total),
        )
        items.forEach { item ->
            SearchResultCard(
                item = item,
                onOpenFile = onOpenFile,
                onOpenProfile = onOpenProfile,
            )
        }
        if (hasMore) {
            NexusPrimaryButton(
                text = strings.searchLoadMore,
                onClick = onLoadMore,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SearchResultCard(
    item: SearchItem,
    onOpenFile: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val publication = item.kind == SearchKind.PUBLICATION
    val onClick =
        if (publication) {
            { onOpenFile(item.recordId) }
        } else {
            { onOpenProfile(item.identityId) }
        }
    NexusCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onClickLabel = if (publication) strings.openRecord(item.title) else strings.openProfile,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.md),
        ) {
            Icon(
                imageVector = if (publication) NexusIcons.File else NexusIcons.User,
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
                            shortId(item.identityId).takeIf { it.isNotBlank() },
                            item.category?.let { categoryLabel(it, strings) },
                            if (publication) null else strings.searchKindProfile,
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
            if (item.source == SearchSource.PROVIDER) {
                StatusBadge(
                    text = strings.searchSourceProvider,
                    tone = StatusTone.NEUTRAL,
                    icon = NexusIcons.Globe,
                )
            }
            item.tags.take(2).forEach { tag -> NexusTag(text = tag) }
            Spacer(modifier = Modifier.weight(1f))
            if (item.conflicts.isNotEmpty()) {
                StatusBadge(
                    text = strings.searchConflictCount(item.conflicts.size),
                    tone = StatusTone.CAUTION,
                    icon = NexusIcons.Warning,
                )
            }
            if (item.revision > 1L) {
                Text(
                    text = "r${item.revision}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!publication) {
            Text(
                text = strings.searchProfileNoPage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchLoadingCard() {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.searchLoadingTitle,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = strings.searchLoadingBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SearchErrorCard(onRetry: () -> Unit) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.searchErrorTitle,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = strings.searchErrorBody,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NexusPrimaryButton(
            text = strings.searchRetry,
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

private fun sortLabel(
    sort: SearchSort,
    strings: NexusStrings,
): String =
    when (sort) {
        SearchSort.RELEVANCE -> strings.searchSortRelevance
        SearchSort.RECENCY -> strings.searchSortRecency
        SearchSort.AVAILABILITY -> strings.searchSortAvailability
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

private fun providerStateLabel(
    state: String,
    strings: NexusStrings,
): String =
    when (state) {
        "ok" -> strings.searchProviderOk
        "failed" -> strings.searchProviderFailed
        "timeout" -> strings.searchProviderTimeout
        "unavailable" -> strings.searchProviderUnavailable
        "unsupported" -> strings.searchProviderUnsupported
        "truncated" -> strings.searchProviderTruncated
        else -> state
    }

private fun providerStateTone(state: String): StatusTone =
    when (state) {
        "ok" -> StatusTone.AVAILABLE
        "truncated" -> StatusTone.NEUTRAL
        else -> StatusTone.CAUTION
    }

private fun providerStateIcon(state: String) =
    when (state) {
        "ok" -> NexusIcons.Check
        "truncated" -> NexusIcons.Info
        else -> NexusIcons.Warning
    }
