@file:Suppress("TooManyFunctions")

package io.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import io.nexus.core.api.HostingBlockedReason
import io.nexus.core.api.HostingStatus
import io.nexus.core.api.LocalPublication
import io.nexus.core.api.ReplicaRecord
import io.nexus.core.api.ReplicaState
import io.nexus.core.api.ReplicaUsage
import io.nexus.ui.components.ContentStatePanel
import io.nexus.ui.components.NexusCard
import io.nexus.ui.components.NexusChoiceChip
import io.nexus.ui.components.NexusConfirmDialog
import io.nexus.ui.components.NexusInfoBanner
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

private const val BYTES_PER_MIB: Long = 1_048_576L
private const val UPLOAD_ONE_MIB: Long = BYTES_PER_MIB
private const val UPLOAD_FIVE_MIB: Long = 5L * BYTES_PER_MIB
private const val UPLOAD_TEN_MIB: Long = 10L * BYTES_PER_MIB
private const val BATTERY_TWENTY: Int = 20
private const val BATTERY_FIFTY: Int = 50

/** Hosting controls and replica rows backed by the core. */
@Composable
public fun HostedFilesScreen(
    replicas: List<ReplicaRecord>,
    usage: ReplicaUsage?,
    hosting: HostingStatus?,
    publications: List<LocalPublication>,
    coreReady: Boolean,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    busy: Boolean,
    busyTarget: String?,
    commandError: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (String) -> Unit,
    onVerify: (String) -> Unit,
    onHost: (String) -> Unit,
    onSetHosting: (Long?, Boolean?, Int?) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalNexusStrings.current
    var pendingRemove by remember { mutableStateOf<ReplicaRecord?>(null) }
    var pendingHost by remember { mutableStateOf<LocalPublication?>(null) }

    NexusScreen(
        modifier = modifier,
        title = strings.hostedTitle,
        subtitle = strings.hostedSubtitle,
    ) {
        NexusInfoBanner(
            title = strings.hostingNetworkTitle,
            body = strings.hostingNetworkBody,
            tone = StatusTone.CAUTION,
            icon = NexusIcons.Info,
        )
        when {
            !coreReady -> {
                ContentStatePanel(
                    title = strings.hostingUnavailableTitle,
                    body = strings.hostingUnavailableBody,
                    icon = NexusIcons.Hosted,
                    tone = StatusTone.CAUTION,
                    showDemoNote = false,
                )
            }

            loading && !loaded -> {
                ContentStatePanel(
                    title = strings.hostingLoadingTitle,
                    body = strings.hostingLoadingBody,
                    icon = NexusIcons.Hosted,
                    tone = StatusTone.INFO,
                    showProgress = true,
                    showDemoNote = false,
                )
            }

            error != null -> {
                ContentStatePanel(
                    title = strings.hostingErrorTitle,
                    body = strings.hostingErrorBody,
                    icon = NexusIcons.Error,
                    tone = StatusTone.NEGATIVE,
                    actionLabel = strings.hostingRetry,
                    onAction = onRetry,
                    showDemoNote = false,
                )
            }

            else -> {
                if (commandError != null) {
                    NexusInfoBanner(
                        title = strings.hostingCommandFailed,
                        body = strings.hostingLastError(commandError),
                        tone = StatusTone.NEGATIVE,
                        icon = NexusIcons.Error,
                    )
                }
                hosting?.let { policy ->
                    HostingPolicyCard(
                        hosting = policy,
                        enabled = !busy,
                        onSetHosting = onSetHosting,
                    )
                }
                ReplicaSummary(usage = usage ?: derivedUsage(replicas))
                if (replicas.isEmpty()) {
                    ContentStatePanel(
                        title = strings.hostingEmptyTitle,
                        body = strings.hostingEmptyBody,
                        icon = NexusIcons.Hosted,
                        tone = StatusTone.NEUTRAL,
                        showDemoNote = false,
                    )
                } else {
                    ReplicaSections(
                        replicas = replicas,
                        busy = busy,
                        busyTarget = busyTarget,
                        onPause = onPause,
                        onResume = onResume,
                        onRemove = { pendingRemove = it },
                        onVerify = onVerify,
                    )
                }
                AvailableHosts(
                    publications = publications,
                    replicas = replicas,
                    busy = busy,
                    onHost = { pendingHost = it },
                )
            }
        }
    }

    val removing = pendingRemove
    if (removing != null) {
        NexusConfirmDialog(
            title = strings.hostingRemoveDialogTitle,
            body = strings.hostingRemoveDialogBody,
            confirmLabel = strings.hostingRemoveDialogConfirm,
            demo = false,
            onConfirm = {
                pendingRemove = null
                onRemove(removing.replicaId)
            },
            onDismiss = { pendingRemove = null },
        )
    }

    val hostingCandidate = pendingHost
    if (hostingCandidate != null) {
        NexusConfirmDialog(
            title = strings.hostingHostDialogTitle,
            body = strings.hostingHostDialogBody,
            confirmLabel = strings.hostingHostDialogConfirm,
            demo = false,
            onConfirm = {
                pendingHost = null
                onHost(hostingCandidate.publicationId)
            },
            onDismiss = { pendingHost = null },
        )
    }
}

@Composable
private fun HostingPolicyCard(
    hosting: HostingStatus,
    enabled: Boolean,
    onSetHosting: (Long?, Boolean?, Int?) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val limits = hosting.limits
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = strings.hostingPolicyTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusBadge(
                text = if (hosting.servingAllowed) strings.hostingPolicyAllowed else strings.hostingPolicyBlocked,
                tone = if (hosting.servingAllowed) StatusTone.AVAILABLE else StatusTone.CAUTION,
                icon = if (hosting.servingAllowed) NexusIcons.Check else NexusIcons.Warning,
            )
        }
        if (!hosting.servingAllowed) {
            NexusInfoBanner(
                title = strings.hostingPolicyBlocked,
                body = blockedReasonText(hosting.blockedReason, strings),
                tone = StatusTone.CAUTION,
                icon = NexusIcons.Warning,
            )
        }
        if (hosting.limitsNotice.isNotBlank()) {
            Text(
                text = hosting.limitsNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = strings.hostingUploadLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
            NexusChoiceChip(
                text = strings.hostingUploadUnlimited,
                selected = limits.uploadBytesPerSecond == 0L,
                onClick = { onSetHosting(0L, null, null) },
                modifier = Modifier.weight(1f),
            )
            NexusChoiceChip(
                text = strings.hostingUploadOne,
                selected = limits.uploadBytesPerSecond == UPLOAD_ONE_MIB,
                onClick = { onSetHosting(UPLOAD_ONE_MIB, null, null) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
            NexusChoiceChip(
                text = strings.hostingUploadFive,
                selected = limits.uploadBytesPerSecond == UPLOAD_FIVE_MIB,
                onClick = { onSetHosting(UPLOAD_FIVE_MIB, null, null) },
                modifier = Modifier.weight(1f),
            )
            NexusChoiceChip(
                text = strings.hostingUploadTen,
                selected = limits.uploadBytesPerSecond == UPLOAD_TEN_MIB,
                onClick = { onSetHosting(UPLOAD_TEN_MIB, null, null) },
                modifier = Modifier.weight(1f),
            )
        }
        if (!isPresetUpload(limits.uploadBytesPerSecond)) {
            Text(
                text = strings.hostingUploadCustom(formatByteSize(limits.uploadBytesPerSecond)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = strings.hostingMeteredLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
            NexusChoiceChip(
                text = strings.hostingMeteredDeny,
                selected = !limits.allowMetered,
                onClick = { onSetHosting(null, false, null) },
                modifier = Modifier.weight(1f),
            )
            NexusChoiceChip(
                text = strings.hostingMeteredAllow,
                selected = limits.allowMetered,
                onClick = { onSetHosting(null, true, null) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = strings.hostingMeteredNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = strings.hostingBatteryLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
            NexusChoiceChip(
                text = strings.hostingBatteryOff,
                selected = limits.batteryMinPercent == 0,
                onClick = { onSetHosting(null, null, 0) },
                modifier = Modifier.weight(1f),
            )
            NexusChoiceChip(
                text = strings.hostingBatteryTwenty,
                selected = limits.batteryMinPercent == BATTERY_TWENTY,
                onClick = { onSetHosting(null, null, BATTERY_TWENTY) },
                modifier = Modifier.weight(1f),
            )
            NexusChoiceChip(
                text = strings.hostingBatteryFifty,
                selected = limits.batteryMinPercent == BATTERY_FIFTY,
                onClick = { onSetHosting(null, null, BATTERY_FIFTY) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = strings.hostingBatteryNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!enabled) {
            Text(
                text = strings.hostingBusy,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReplicaSummary(usage: ReplicaUsage) {
    val strings = LocalNexusStrings.current
    NexusSectionHeader(
        title = strings.hostingUsageTitle,
        subtitle = strings.recordsCount(usage.totalCount),
    )
    Text(
        text = strings.hostingUsageCounts(usage.activeCount, usage.pausedCount, usage.failedCount),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = strings.hostingUsageStorage(formatByteSize(usage.storageBytes)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ReplicaSections(
    replicas: List<ReplicaRecord>,
    busy: Boolean,
    busyTarget: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (ReplicaRecord) -> Unit,
    onVerify: (String) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val active = replicas.filter { it.state == ReplicaState.ACTIVE }
    val paused = replicas.filter { it.state == ReplicaState.PAUSED }
    val failed = replicas.filter { it.state == ReplicaState.VERIFICATION_FAILED }
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.lg)) {
        ReplicaSection(
            title = strings.hostingSectionActive,
            records = active,
            busy = busy,
            busyTarget = busyTarget,
            onPause = onPause,
            onResume = onResume,
            onRemove = onRemove,
            onVerify = onVerify,
        )
        ReplicaSection(
            title = strings.hostingSectionPaused,
            records = paused,
            busy = busy,
            busyTarget = busyTarget,
            onPause = onPause,
            onResume = onResume,
            onRemove = onRemove,
            onVerify = onVerify,
        )
        ReplicaSection(
            title = strings.hostingSectionFailed,
            records = failed,
            busy = busy,
            busyTarget = busyTarget,
            onPause = onPause,
            onResume = onResume,
            onRemove = onRemove,
            onVerify = onVerify,
        )
    }
}

@Composable
private fun ReplicaSection(
    title: String,
    records: List<ReplicaRecord>,
    busy: Boolean,
    busyTarget: String?,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRemove: (ReplicaRecord) -> Unit,
    onVerify: (String) -> Unit,
) {
    if (records.isEmpty()) {
        return
    }
    val strings = LocalNexusStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(NexusSpacing.sm)) {
        NexusSectionHeader(
            title = title,
            subtitle = strings.recordsCount(records.size),
        )
        records.forEach { record ->
            ReplicaCard(
                record = record,
                busy = busy && busyTarget == record.replicaId,
                enabled = !busy,
                onPause = { onPause(record.replicaId) },
                onResume = { onResume(record.replicaId) },
                onRemove = { onRemove(record) },
                onVerify = { onVerify(record.replicaId) },
            )
        }
    }
}

@Composable
private fun ReplicaCard(
    record: ReplicaRecord,
    busy: Boolean,
    enabled: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onVerify: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    val status = replicaStatus(record, strings)
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.publicationId ?: record.contentId,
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
            StatusBadge(text = status.label, tone = status.tone, icon = status.icon)
        }
        record.verifiedSizeBytes?.let { size ->
            Text(
                text = strings.hostingVerifiedSize(formatByteSize(size)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        record.publicationId?.let { publicationId ->
            Text(
                text = strings.hostedPublication(publicationId),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (record.state == ReplicaState.ACTIVE && !record.announced) {
            Text(
                text = strings.hostingUnannouncedNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        record.lastError?.let { code ->
            Text(
                text = strings.hostingLastError(code),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        ReplicaActions(
            state = record.state,
            busy = busy,
            enabled = enabled,
            onPause = onPause,
            onResume = onResume,
            onRemove = onRemove,
            onVerify = onVerify,
        )
    }
}

@Composable
private fun ReplicaActions(
    state: ReplicaState,
    busy: Boolean,
    enabled: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onVerify: () -> Unit,
) {
    val strings = LocalNexusStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = NexusSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            ReplicaState.ACTIVE -> {
                NexusTertiaryButton(
                    text = strings.hostingActionPause,
                    onClick = onPause,
                    enabled = enabled && !busy,
                    icon = NexusIcons.Pause,
                )
            }

            ReplicaState.PAUSED, ReplicaState.VERIFICATION_FAILED -> {
                NexusSecondaryButton(
                    text = strings.hostingActionResume,
                    onClick = onResume,
                    enabled = enabled && !busy,
                )
            }

            ReplicaState.REMOVED -> {
                // Removed rows are excluded from the default listing.
            }
        }
        NexusTertiaryButton(
            text = strings.hostingActionVerify,
            onClick = onVerify,
            enabled = enabled && !busy,
            icon = NexusIcons.Refresh,
        )
        NexusTertiaryButton(
            text = strings.hostingActionRemove,
            onClick = onRemove,
            enabled = enabled && !busy,
            icon = NexusIcons.Trash,
        )
        if (busy) {
            Text(
                text = strings.hostingBusy,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AvailableHosts(
    publications: List<LocalPublication>,
    replicas: List<ReplicaRecord>,
    busy: Boolean,
    onHost: (LocalPublication) -> Unit,
) {
    val strings = LocalNexusStrings.current
    val hostedContent = replicas.map { it.contentId }.toSet()
    val candidates = publications.filter { !it.tombstoned && it.contentId !in hostedContent }
    NexusSectionHeader(
        title = strings.hostingHostSectionTitle,
        subtitle = strings.hostingHostSectionBody,
    )
    when {
        publications.isEmpty() -> {
            Text(
                text = strings.hostingNoPublications,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        candidates.isEmpty() -> {
            Text(
                text = strings.hostingAllHosted,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> {
            candidates.forEach { publication ->
                NexusCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.sm),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = publication.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${publication.filename} · ${formatByteSize(publication.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = strings.hostingContentId(publication.contentId),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        NexusSecondaryButton(
                            text = strings.hostingHostAction,
                            onClick = { onHost(publication) },
                            enabled = !busy,
                        )
                    }
                }
            }
        }
    }
}

private fun isPresetUpload(value: Long): Boolean =
    value == 0L || value == UPLOAD_ONE_MIB || value == UPLOAD_FIVE_MIB || value == UPLOAD_TEN_MIB

private fun derivedUsage(replicas: List<ReplicaRecord>): ReplicaUsage =
    ReplicaUsage(
        totalCount = replicas.size,
        activeCount = replicas.count { it.state == ReplicaState.ACTIVE },
        pausedCount = replicas.count { it.state == ReplicaState.PAUSED },
        failedCount = replicas.count { it.state == ReplicaState.VERIFICATION_FAILED },
        storageBytes = replicas.sumOf { it.verifiedSizeBytes ?: 0L },
    )

private fun blockedReasonText(
    reason: HostingBlockedReason?,
    strings: NexusStrings,
): String =
    when (reason) {
        HostingBlockedReason.METERED_NETWORK -> strings.hostingBlockedMetered
        HostingBlockedReason.BATTERY_LOW -> strings.hostingBlockedBattery
        HostingBlockedReason.OTHER, null -> strings.hostingBlockedOther
    }

private data class ReplicaStatus(
    val label: String,
    val tone: StatusTone,
    val icon: ImageVector,
)

private fun replicaStatus(
    record: ReplicaRecord,
    strings: NexusStrings,
): ReplicaStatus =
    when (record.state) {
        ReplicaState.ACTIVE -> {
            if (record.announced) {
                ReplicaStatus(strings.hostingStateAnnounced, StatusTone.AVAILABLE, NexusIcons.Check)
            } else {
                ReplicaStatus(strings.hostingStateReady, StatusTone.INFO, NexusIcons.Check)
            }
        }

        ReplicaState.PAUSED -> {
            ReplicaStatus(strings.hostingStatePaused, StatusTone.CAUTION, NexusIcons.Pause)
        }

        ReplicaState.VERIFICATION_FAILED -> {
            ReplicaStatus(strings.hostingStateFailed, StatusTone.NEGATIVE, NexusIcons.Error)
        }

        ReplicaState.REMOVED -> {
            ReplicaStatus(strings.hostingStateRemoved, StatusTone.NEUTRAL, NexusIcons.Stop)
        }
    }
