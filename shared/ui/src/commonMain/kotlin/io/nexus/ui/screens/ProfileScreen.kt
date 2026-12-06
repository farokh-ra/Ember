package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.ProfileLocal
import io.nexus.core.api.ProfilePublishResult
import io.nexus.core.api.ProfileState
import io.nexus.ui.components.NexusActionRow
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusInfoBanner
import io.nexus.ui.components.NexusInlineEmpty
import io.nexus.ui.components.NexusPrimaryButton
import io.nexus.ui.components.NexusScreen
import io.nexus.ui.components.NexusSecondaryButton
import io.nexus.ui.components.NexusSectionHeader
import io.nexus.ui.components.ProfileSummaryCard
import io.nexus.ui.components.StatusTone
import io.nexus.ui.components.formatByteSize
import io.nexus.ui.icons.NexusIcons
import io.nexus.ui.resources.LocalNexusStrings
import io.nexus.ui.theme.NexusSpacing

/**
 * The current identity's signed profile, edit form, and own publications.
 *
 * Drafts stay on this device. Publishing asks the core to announce the signed
 * record; when the network defers it the screen says so instead of claiming the
 * profile is discoverable.
 */
@Composable
public fun ProfileScreen(
    coreReady: Boolean,
    suggestedDisplayName: String?,
    localProfile: ProfileLocal?,
    publications: List<LocalPublication>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    saving: Boolean,
    saveError: String?,
    saveResult: ProfilePublishResult?,
    onRetry: () -> Unit,
    onSave: (String, String?, String?, Boolean) -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenNetwork: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    val profile = localProfile?.profile
    var editing by remember { mutableStateOf(profile == null) }
    var displayName by remember(profile?.revision) {
        mutableStateOf(profile?.displayName ?: suggestedDisplayName.orEmpty())
    }
    var username by remember(profile?.revision) { mutableStateOf(profile?.username.orEmpty()) }
    var bio by remember(profile?.revision) { mutableStateOf(profile?.bio.orEmpty()) }

    NexusScreen(
        modifier = modifier,
        title = strings.profileTitle,
        subtitle = strings.profileSubtitle,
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
        if (loading && !loaded) {
            Text(
                text = strings.loadingTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@NexusScreen
        }
        if (error != null) {
            NexusInfoBanner(
                title = strings.profileLoadFailedTitle,
                body = strings.profileLoadFailedBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
            NexusSecondaryButton(
                text = strings.retry,
                onClick = onRetry,
                icon = NexusIcons.Refresh,
            )
            return@NexusScreen
        }
        if (!loaded) {
            NexusInlineEmpty(
                title = strings.profileNoProfileTitle,
                body = strings.profileNoProfileBody,
            )
            return@NexusScreen
        }

        Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg)) {
            if (profile != null) {
                ProfileSummaryCard(
                    profile = profile,
                    conflicts = localProfile.conflicts,
                    onNetworkStatus = onOpenNetwork,
                )
            } else {
                NexusInfoBanner(
                    title = strings.profileNoProfileTitle,
                    body = strings.profileNoProfileBody,
                    tone = StatusTone.INFO,
                    icon = NexusIcons.User,
                )
            }

            SaveBanner(saveResult = saveResult, saveError = saveError)

            if (editing) {
                ProfileEditForm(
                    displayName = displayName,
                    username = username,
                    bio = bio,
                    saving = saving,
                    hasProfile = profile != null,
                    onDisplayNameChange = { displayName = it },
                    onUsernameChange = { username = it },
                    onBioChange = { bio = it },
                    onCancel =
                        if (profile != null) {
                            {
                                editing = false
                                displayName = profile.displayName
                                username = profile.username.orEmpty()
                                bio = profile.bio.orEmpty()
                            }
                        } else {
                            null
                        },
                    onSaveDraft = { onSave(displayName, username, bio, false) },
                    onPublish = { onSave(displayName, username, bio, true) },
                )
            } else {
                NexusActionRow(
                    title = strings.profileEdit,
                    subtitle = strings.profileEditNote,
                    icon = NexusIcons.User,
                    onClick = { editing = true },
                )
            }

            NexusSectionHeader(
                title = strings.profilePublications,
                subtitle = strings.recordsCount(publications.size),
            )
            if (publications.isEmpty()) {
                NexusInlineEmpty(
                    title = strings.profileNoPublications,
                    body = strings.emptyBody,
                )
            } else {
                publications.forEach { publication ->
                    NexusActionRow(
                        title = publication.title,
                        subtitle =
                            "${formatByteSize(publication.sizeBytes)} · " +
                                availabilityLabel(publication.availability, strings),
                        icon = NexusIcons.File,
                        onClick = { onOpenFile(publication.publicationId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveBanner(
    saveResult: ProfilePublishResult?,
    saveError: String?,
) {
    val strings = LocalNexusStrings.current
    if (saveError != null) {
        NexusInfoBanner(
            title = strings.profileSaveFailedTitle,
            body = strings.profileSaveFailedBody,
            tone = StatusTone.CAUTION,
            icon = NexusIcons.Warning,
        )
        return
    }
    when (saveResult) {
        is ProfilePublishResult.Saved -> {
            val saved =
                when (saveResult.announcement) {
                    "published" -> saveResult.discoverable
                    "deferred", "timeout", "cancelled" -> false
                    else -> saveResult.discoverable
                }
            when {
                saved -> {
                    NexusInfoBanner(
                        title = strings.profilePublishedTitle,
                        body = strings.profilePublishedBody,
                        tone = StatusTone.AVAILABLE,
                        icon = NexusIcons.Check,
                    )
                }

                saveResult.announcement == "cancelled" -> {
                    NexusInfoBanner(
                        title = strings.profilePublishCancelledTitle,
                        body = strings.profilePublishCancelledBody,
                        tone = StatusTone.CAUTION,
                        icon = NexusIcons.Clock,
                    )
                }

                saveResult.state == ProfileState.DRAFT -> {
                    NexusInfoBanner(
                        title = strings.profileSavedDraftTitle,
                        body = strings.profileSavedDraftBody,
                        tone = StatusTone.INFO,
                        icon = NexusIcons.Info,
                    )
                }

                else -> {
                    NexusInfoBanner(
                        title = strings.profilePublishDeferredTitle,
                        body = strings.profilePublishDeferredBody,
                        tone = StatusTone.CAUTION,
                        icon = NexusIcons.Clock,
                    )
                }
            }
        }

        is ProfilePublishResult.Failed -> {
            NexusInfoBanner(
                title = strings.profileSaveFailedTitle,
                body = strings.profileSaveFailedBody,
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
        }

        null -> {
        }
    }
}

@Composable
private fun ProfileEditForm(
    displayName: String,
    username: String,
    bio: String,
    saving: Boolean,
    hasProfile: Boolean,
    onDisplayNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onCancel: (() -> Unit)?,
    onSaveDraft: () -> Unit,
    onPublish: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (hasProfile) strings.profileEdit else strings.profileCreate,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = strings.profileEditNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = displayName,
            onValueChange = onDisplayNameChange,
            label = { Text(strings.profileFieldDisplayName) },
            singleLine = true,
            enabled = !saving,
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = username,
            onValueChange = onUsernameChange,
            label = { Text(strings.profileFieldUsername) },
            singleLine = true,
            enabled = !saving,
            supportingText = { Text(strings.profileUsernameNote) },
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = bio,
            onValueChange = onBioChange,
            label = { Text(strings.profileFieldBio) },
            minLines = 3,
            enabled = !saving,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            NexusSecondaryButton(
                text = strings.profileSaveDraft,
                onClick = onSaveDraft,
                enabled = !saving && displayName.isNotBlank(),
                icon = NexusIcons.Info,
            )
            NexusPrimaryButton(
                text = strings.profilePublish,
                onClick = onPublish,
                enabled = !saving && displayName.isNotBlank(),
                icon = NexusIcons.Upload,
            )
            if (onCancel != null) {
                NexusSecondaryButton(
                    text = strings.cancel,
                    onClick = onCancel,
                    enabled = !saving,
                )
            }
        }
    }
}
