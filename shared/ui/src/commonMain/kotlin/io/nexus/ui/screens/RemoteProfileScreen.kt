package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.nexus.core.api.ProfileLookup
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.ProfileSummaryCard
import io.nexus.ui.components.StatusTone
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * A verified profile looked up from another identity.
 *
 * A missing record and a failed lookup are different states. The screen reports
 * the core's own freshness and source instead of assuming the cached bytes are
 * current.
 */
@Composable
public fun RemoteProfileScreen(
    coreReady: Boolean,
    identityId: String,
    lookup: ProfileLookup?,
    loading: Boolean,
    onRetry: () -> Unit,
    onOpenNetwork: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    NexusScreen(
        modifier = modifier,
        title = strings.profileRemoteTitle,
        subtitle = strings.profileRemoteSubtitle,
        onBack = onBack,
    ) {
        if (!coreReady) {
            NexusInfoBanner(
                title = strings.profileUnavailableTitle,
                body = strings.profileUnavailableBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            return@NexusScreen
        }
        if (loading) {
            Text(
                text = strings.profileLookupLoading,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@NexusScreen
        }
        when (lookup) {
            is ProfileLookup.Found -> {
                Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg)) {
                    ProfileSummaryCard(
                        profile = lookup.profile,
                        conflicts = lookup.conflicts,
                        collisions = lookup.collisions,
                        onNetworkStatus = onOpenNetwork,
                    )
                    Text(
                        text = "${strings.profileLookupSource}: ${lookup.source}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (lookup.error != null) {
                        Text(
                            text = strings.profileLookupStaleNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            is ProfileLookup.Missing -> {
                NexusInfoBanner(
                    title = strings.profileNotFoundTitle,
                    body = strings.profileNotFoundBody,
                    tone = StatusTone.NEUTRAL,
                    icon = NexusIcons.Info,
                )
                NexusSecondaryButton(
                    text = strings.retry,
                    onClick = onRetry,
                    icon = NexusIcons.Refresh,
                )
            }

            is ProfileLookup.Failed -> {
                NexusInfoBanner(
                    title = strings.profileLookupFailedTitle,
                    body = strings.profileLookupFailedBody,
                    tone = StatusTone.CAUTION,
                    icon = NexusIcons.Warning,
                )
                Text(
                    text = lookup.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NexusSecondaryButton(
                    text = strings.retry,
                    onClick = onRetry,
                    icon = NexusIcons.Refresh,
                )
            }

            null -> {
                Text(
                    text = strings.profileLookupLoading,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = identityId,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
