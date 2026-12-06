package io.nexus.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.nexus.core.api.ProfileConflict
import io.nexus.core.api.ProfileFreshness
import io.nexus.core.api.ProfileRecord
import io.nexus.core.api.ProfileState
import io.nexus.core.api.ProfileSummary
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.resources.NexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * Signed profile summary for either the local identity or a looked-up peer.
 *
 * The card never implies that a username is unique or that a valid signature
 * says anything about the person behind the key.
 */
@Composable
public fun ProfileSummaryCard(
    profile: ProfileRecord,
    conflicts: List<ProfileConflict> = emptyList(),
    collisions: List<ProfileSummary> = emptyList(),
    onNetworkStatus: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.lg),
        ) {
            NexusAvatar(name = profile.displayName, size = 64.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        profile.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                            ?: strings.profileNoUsername,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (profile.usernameIsLabel) {
                    Text(
                        text = strings.profileUsernameNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        profile.bio?.takeIf { it.isNotBlank() }?.let { bio ->
            Text(
                text = bio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProfileRecordBadges(profile = profile)
        ProfileRecordMetadata(profile = profile)
        ProfileTrustNotices(conflicts = conflicts, collisions = collisions)
        Text(
            text = strings.profileSignedNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onNetworkStatus != null) {
            NexusActionRow(
                title = strings.profileNetworkLink,
                icon = NexusIcons.Globe,
                onClick = onNetworkStatus,
            )
        }
    }
}

@Composable
private fun ProfileRecordBadges(profile: ProfileRecord) {
    val strings = LocalNexusStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
    ) {
        StatusBadge(
            text = strings.profileSignedRecord,
            tone = if (profile.recordVerified) StatusTone.AVAILABLE else StatusTone.CAUTION,
            icon = NexusIcons.Shield,
        )
        StatusBadge(
            text = profileStateLabel(strings, profile.state),
            tone = profileStateTone(profile.state),
            icon = profileStateIcon(profile.state),
        )
        StatusBadge(
            text = profileFreshnessLabel(strings, profile.freshness),
            tone = profileFreshnessTone(profile.freshness),
            icon = profileFreshnessIcon(profile.freshness),
        )
    }
}

private fun profileStateLabel(
    strings: NexusStrings,
    state: ProfileState,
): String =
    when (state) {
        ProfileState.DRAFT -> strings.profileRecordDraft
        ProfileState.PENDING -> strings.profileRecordPending
        ProfileState.PUBLISHED -> strings.profileRecordPublished
        ProfileState.REMOTE -> strings.profileRecordRemote
    }

private fun profileStateTone(state: ProfileState): StatusTone =
    when (state) {
        ProfileState.DRAFT -> StatusTone.NEUTRAL
        ProfileState.PENDING -> StatusTone.CAUTION
        ProfileState.PUBLISHED -> StatusTone.AVAILABLE
        ProfileState.REMOTE -> StatusTone.INFO
    }

private fun profileStateIcon(state: ProfileState): ImageVector =
    when (state) {
        ProfileState.DRAFT -> NexusIcons.Info
        ProfileState.PENDING -> NexusIcons.Clock
        ProfileState.PUBLISHED -> NexusIcons.Check
        ProfileState.REMOTE -> NexusIcons.Globe
    }

private fun profileFreshnessLabel(
    strings: NexusStrings,
    freshness: ProfileFreshness,
): String =
    when (freshness) {
        ProfileFreshness.CURRENT -> strings.profileFreshnessCurrent
        ProfileFreshness.STALE -> strings.profileFreshnessStale
        ProfileFreshness.UNKNOWN -> strings.profileFreshnessUnknown
    }

private fun profileFreshnessTone(freshness: ProfileFreshness): StatusTone =
    when (freshness) {
        ProfileFreshness.CURRENT -> StatusTone.AVAILABLE
        ProfileFreshness.STALE -> StatusTone.CAUTION
        ProfileFreshness.UNKNOWN -> StatusTone.NEUTRAL
    }

private fun profileFreshnessIcon(freshness: ProfileFreshness): ImageVector =
    when (freshness) {
        ProfileFreshness.CURRENT -> NexusIcons.Check
        ProfileFreshness.STALE -> NexusIcons.Clock
        ProfileFreshness.UNKNOWN -> NexusIcons.Info
    }

@Composable
private fun ProfileRecordMetadata(profile: ProfileRecord) {
    val strings = LocalNexusStrings.current
    NexusKeyValue(
        label = strings.profileIdentityId,
        value = profile.identityId,
        monospace = true,
    )
    NexusKeyValue(
        label = strings.profileRevision,
        value = profile.revision.toString(),
    )
    Text(
        text =
            "${strings.profilePublishedAt}: ${formatEpochDate(profile.publishedAtEpochMillis)} · " +
                "${strings.profileLastChecked}: ${formatEpochDate(profile.lastCheckedAtEpochMillis)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProfileTrustNotices(
    conflicts: List<ProfileConflict>,
    collisions: List<ProfileSummary>,
) {
    val strings = LocalNexusStrings.current
    if (conflicts.isNotEmpty()) {
        NexusInfoBanner(
            title = "${strings.profileConflictsLabel}: ${conflicts.size}",
            body = strings.profileConflictNote,
            tone = StatusTone.CAUTION,
            icon = NexusIcons.Info,
        )
    }
    if (collisions.isEmpty()) {
        Text(
            text = strings.profileNoCollisions,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        NexusInfoBanner(
            title = strings.profileCollisionsLabel,
            body = strings.profileCollisionNote,
            tone = StatusTone.INFO,
            icon = NexusIcons.User,
        )
        collisions.forEach { collision ->
            NexusKeyValue(
                label = collisionLabel(collision),
                value = collision.identityId,
                monospace = true,
            )
        }
    }
}

private fun collisionLabel(collision: ProfileSummary): String {
    val username =
        collision.username
            ?.takeIf { it.isNotBlank() }
            ?.let { " (@$it)" }
            .orEmpty()
    return "${collision.displayName}$username"
}
