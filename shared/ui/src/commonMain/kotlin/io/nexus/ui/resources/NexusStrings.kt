package io.nexus.ui.resources

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * All user-facing copy used by the shared UI.
 *
 * Copy lives here rather than in screens so a resource-backed provider can be
 * added in the localisation stage without rewriting screen composables. Data
 * such as sample filenames and peer labels lives in the presentation demo
 * catalogue and is always shown with a visible demo label.
 */
@Suppress("LargeClass")
public interface NexusStrings {
    // Application and common actions.
    public val appName: String
    public val appTagline: String
    public val previewLabel: String
    public val demoBadge: String
    public val demoBannerShort: String
    public val demoBannerBody: String
    public val demoContent: String
    public val sampleRecord: String
    public val sampleDownload: String
    public val sampleReplica: String
    public val avatarDescription: (String) -> String
    public val openRecord: (String) -> String
    public val demoNoOp: String
    public val notAvailable: String
    public val notAvailableYet: String
    public val retry: String
    public val showDemoData: String
    public val back: String
    public val cancel: String
    public val close: String
    public val delete: String
    public val confirm: String
    public val open: String
    public val view: String
    public val learnMore: String
    public val selected: String
    public val status: String
    public val previewState: String
    public val previewStateHelp: String
    public val previewReady: String
    public val previewLoading: String
    public val previewEmpty: String
    public val previewOffline: String
    public val previewError: String
    public val previewNetworkLabel: String
    public val previewNetworkHelp: String
    public val globalNetwork: String
    public val demoNetwork: String
    public val profile: String
    public val settings: String
    public val networkStatus: String
    public val publish: String
    public val versionLine: String
    public val sourceCount: (Int) -> String
    public val recordsCount: (Int) -> String
    public val lastSeen: (String) -> String
    public val percent: (Int) -> String

    // Navigation.
    public val navExplore: String
    public val navSearch: String
    public val navLibrary: String
    public val navDownloads: String
    public val navHosted: String
    public val navSettings: String
    public val navProfile: String
    public val navNetwork: String
    public val navPublish: String
    public val openProfile: String
    public val openNetworkStatus: String

    // Shared content states.
    public val loadingTitle: String
    public val loadingBody: String
    public val loadingAction: String
    public val emptyTitle: String
    public val emptyBody: String
    public val emptyAction: String
    public val offlineTitle: String
    public val offlineBody: String
    public val offlineRetry: String
    public val offlineViewCached: String
    public val errorTitle: String
    public val errorBody: String
    public val errorRetry: String
    public val errorLocalStoreTitle: String
    public val errorLocalStoreBody: String
    public val stateDemoNote: String

    // Welcome.
    public val welcomeEyebrow: String
    public val welcomeTitle: String
    public val welcomeBody: String
    public val welcomePrimary: String
    public val welcomeSecondary: String
    public val welcomeSampleNoticeTitle: String
    public val welcomeSampleNoticeBody: String
    public val welcomeValueLocalTitle: String
    public val welcomeValueLocalBody: String
    public val welcomeValueHonestTitle: String
    public val welcomeValueHonestBody: String
    public val welcomeValueCrossPlatformTitle: String
    public val welcomeValueCrossPlatformBody: String
    public val welcomeFooter: String
    public val welcomeLockedTitle: String
    public val welcomeLockedBody: String

    // Identity setup.
    public val identityTitle: String
    public val identityBody: String
    public val identityNameLabel: String
    public val identityNamePlaceholder: String
    public val identityBioLabel: String
    public val identityBioPlaceholder: String
    public val identityPublicTitle: String
    public val identityPublicBody: String
    public val identityNoRecoveryTitle: String
    public val identityNoRecoveryBody: String
    public val identityLocalNote: String
    public val identityContinue: String
    public val identityCreating: String
    public val identityCreateFailed: String
    public val identityCreateFailedDetail: String
    public val identityNameErrorEmpty: String
    public val identityNameErrorTooShort: String
    public val identityNameErrorTooLong: String
    public val identityBioErrorTooLong: String
    public val identityNameCounter: (Int, Int) -> String
    public val identityBioCounter: (Int, Int) -> String

    // Explore.
    public val exploreTitle: String
    public val exploreSubtitle: String
    public val exploreCategories: String
    public val exploreCategoryCount: (String, Int) -> String
    public val explorePublishPreview: String
    public val exploreAvailableSection: String
    public val exploreSeenSection: String
    public val exploreLocalSection: String
    public val exploreRecordSection: String
    public val exploreEmptyFilterTitle: String
    public val exploreEmptyFilterBody: String
    public val exploreDemoNotice: String
    public val exploreLoadMore: String
    public val exploreStatusGuideTitle: String
    public val exploreLocalOnlyTitle: String
    public val exploreLocalOnlyBody: String
    public val exploreCoverageLocalOnly: String
    public val exploreOrderLabel: String
    public val exploreModeRecent: String
    public val exploreModeRandom: String
    public val exploreLoadingTitle: String
    public val exploreLoadingBody: String
    public val exploreEmptyTitle: String
    public val exploreEmptyBody: String
    public val exploreUnavailableTitle: String
    public val exploreUnavailableBody: String
    public val exploreErrorTitle: String
    public val exploreErrorBody: String
    public val exploreRetry: String
    public val categoryAll: String
    public val categoryDocuments: String
    public val categoryMedia: String
    public val categoryArchives: String
    public val categoryOther: String

    // Status vocabulary.
    public val availabilityUnknown: String
    public val availabilityAvailableNow: String
    public val availabilitySeenRecently: String
    public val availabilityNoKnownSource: String
    public val availabilityRecordOnly: String
    public val availabilityUnpublished: String
    public val availabilityUnknownDefinition: String
    public val availabilityAvailableNowDefinition: String
    public val availabilitySeenRecentlyDefinition: String
    public val availabilityNoKnownSourceDefinition: String
    public val availabilityRecordOnlyDefinition: String
    public val availabilityUnpublishedDefinition: String
    public val sourceOnline: String
    public val sourceOffline: String
    public val recordVerified: String
    public val contentVerified: String
    public val contentNotVerified: String

    // Search.
    public val searchTitle: String
    public val searchSubtitle: String
    public val searchPlaceholder: String
    public val searchAction: String
    public val searchClear: String
    public val searchResultCount: (Int) -> String
    public val searchBlankTitle: String
    public val searchBlankBody: String
    public val searchNoResultsTitle: String
    public val searchNoResultsBody: String
    public val searchClearFilters: String
    public val searchShowing: (Int, Int) -> String
    public val searchLoadMore: String
    public val searchLocalOnlyTitle: String
    public val searchLocalOnlyBody: String
    public val searchCoverageLocalOnly: String
    public val searchCoverageMayBeIncomplete: String
    public val searchSortLabel: String
    public val searchSortRelevance: String
    public val searchSortRecency: String
    public val searchSortAvailability: String
    public val searchKindProfile: String
    public val searchSourceProvider: String
    public val searchProfileNoPage: String
    public val searchConflictCount: (Int) -> String
    public val searchUnavailableTitle: String
    public val searchUnavailableBody: String
    public val searchErrorTitle: String
    public val searchErrorBody: String
    public val searchRetry: String
    public val searchLoadingTitle: String
    public val searchLoadingBody: String
    public val searchProvidersPendingTitle: String
    public val searchProvidersPendingBody: String
    public val searchProvidersTitle: String
    public val searchCoveragePending: String
    public val searchCancelProviders: String
    public val searchCancellingProviders: String
    public val searchCancelledProviders: String
    public val searchCoverageDistributed: (Int, Int) -> String
    public val searchProviderRecords: (Int) -> String
    public val searchProviderOk: String
    public val searchProviderFailed: String
    public val searchProviderTimeout: String
    public val searchProviderUnavailable: String
    public val searchProviderUnsupported: String
    public val searchProviderTruncated: String

    // Profile.
    public val profileTitle: String
    public val profileSubtitle: String
    public val profileDemoBadge: String
    public val profilePublications: String
    public val profileHostedReplicas: String
    public val profileJoined: String
    public val profileKeyLabel: String
    public val profileKeyNote: String
    public val profileUsernameNote: String
    public val profileEdit: String
    public val profileEditUnavailable: String
    public val profileIdentityBackup: String
    public val profileBackupUnavailable: String
    public val profileNetworkLink: String
    public val profileNoPublications: String
    public val profileSignedRecord: String
    public val profileRecordDraft: String
    public val profileRecordPending: String
    public val profileRecordPublished: String
    public val profileRevision: String
    public val profileIdentityId: String
    public val profileFreshnessLabel: String
    public val profileFreshnessCurrent: String
    public val profileFreshnessStale: String
    public val profileFreshnessUnknown: String
    public val profilePublishedAt: String
    public val profileLastChecked: String
    public val profileConflictsLabel: String
    public val profileConflictNote: String
    public val profileCollisionsLabel: String
    public val profileCollisionNote: String
    public val profileNoCollisions: String
    public val profileSignedNote: String
    public val profileNoUsername: String
    public val profileRecordRemote: String
    public val profileEditNote: String
    public val profileCreate: String
    public val profileFieldDisplayName: String
    public val profileFieldUsername: String
    public val profileFieldBio: String
    public val profileSaveDraft: String
    public val profilePublish: String
    public val profileSavedDraftTitle: String
    public val profileSavedDraftBody: String
    public val profilePublishedTitle: String
    public val profilePublishedBody: String
    public val profilePublishDeferredTitle: String
    public val profilePublishDeferredBody: String
    public val profilePublishCancelledTitle: String
    public val profilePublishCancelledBody: String
    public val profileSaveFailedTitle: String
    public val profileSaveFailedBody: String
    public val profileNoProfileTitle: String
    public val profileNoProfileBody: String
    public val profileLoadFailedTitle: String
    public val profileLoadFailedBody: String
    public val profileUnavailableTitle: String
    public val profileUnavailableBody: String
    public val profileRemoteTitle: String
    public val profileRemoteSubtitle: String
    public val profileLookupLoading: String
    public val profileLookupSource: String
    public val profileLookupStaleNote: String
    public val profileNotFoundTitle: String
    public val profileNotFoundBody: String
    public val profileLookupFailedTitle: String
    public val profileLookupFailedBody: String

    // File details.
    public val fileDetailsTitle: String
    public val fileSectionAvailability: String
    public val fileSectionSources: String
    public val fileSectionVerification: String
    public val fileSectionMetadata: String
    public val fileSectionActions: String
    public val fileContentId: String
    public val fileSize: String
    public val fileCategory: String
    public val filePublished: String
    public val fileUploader: String
    public val fileRecordVersion: String
    public val fileSignatureVerified: String
    public val fileSignatureVerifiedBody: String
    public val fileSignatureUnverified: String
    public val fileSignatureUnverifiedBody: String
    public val fileContentVerified: String
    public val fileContentVerifiedBody: String
    public val fileContentNotVerified: String
    public val fileContentNotVerifiedBody: String
    public val fileVerificationSeparate: String
    public val fileNoSources: String
    public val fileNoSourcesBody: String
    public val fileGlobalNote: String
    public val fileDownload: String
    public val fileDownloadUnavailable: String
    public val fileDownloadBusy: String
    public val fileRemoteRecordTitle: String
    public val fileRemoteRecordBody: String
    public val fileRemoteSourcesTitle: String
    public val fileRemoteSourcesEmpty: String
    public val fileRemoteDownloadUnavailable: String
    public val fileRemoteDownloadBody: (Int) -> String
    public val fileHost: String
    public val fileHostUnavailable: String
    public val fileHostExplain: String
    public val fileUnpublish: String
    public val fileUnpublishDemo: String
    public val fileAlreadyUnpublished: String
    public val fileUnpublishedWarning: String
    public val fileOwnedByYou: String
    public val fileOpenProfile: String
    public val fileUploaderProfileUnavailable: String
    public val fileNotFoundTitle: String
    public val fileNotFoundBody: String
    public val fileBackToExplore: String
    public val fileTags: String
    public val fileDescription: String
    public val fileServingNow: String
    public val fileNotServing: String
    public val fileServingBody: String
    public val fileNotServingBody: String
    public val fileSignatureStatusLabel: String
    public val fileServingStatusLabel: String
    public val fileAvailabilityStatusLabel: String
    public val fileSectionPreview: String
    public val filePreviewSupported: String
    public val filePreviewUnsupported: String
    public val filePreviewKindLabel: String
    public val filePreviewKindText: String
    public val filePreviewKindImage: String
    public val filePreviewKindNone: String
    public val filePreviewReasonPlainText: String
    public val filePreviewReasonRasterImage: String
    public val filePreviewReasonUnsupported: String
    public val filePreviewNoAutoExecute: String
    public val fileUnpublishLimitsTitle: String
    public val fileUnpublishLimitsBody: String
    public val fileUnpublishStopsServing: String
    public val fileUnpublishRetainsLocal: String
    public val fileUnpublishNotGlobal: String
    public val fileUnpublishDialogTitle: String
    public val fileUnpublishDialogBody: String
    public val fileUnpublishDialogConfirm: String
    public val fileUnpublishDone: String

    // Publish.
    public val publishTitle: String
    public val publishSubtitle: String
    public val publishUnavailableTitle: String
    public val publishUnavailableBody: String
    public val publishDemoForm: String
    public val publishFileLabel: String
    public val publishFileValue: String
    public val publishFileUnavailable: String
    public val publishNameLabel: String
    public val publishNamePlaceholder: String
    public val publishDescriptionLabel: String
    public val publishDescriptionPlaceholder: String
    public val publishTagsLabel: String
    public val publishTagsPlaceholder: String
    public val publishCategoryLabel: String
    public val publishRightsLabel: String
    public val publishRightsPlaceholder: String
    public val publishPublicTitle: String
    public val publishPublicBody: String
    public val publishNoDeleteTitle: String
    public val publishNoDeleteBody: String
    public val publishServingTitle: String
    public val publishServingBody: String
    public val publishSignatureNote: String
    public val publishAfterTitle: String
    public val publishAfterDemo: String
    public val publishAfterContentId: String
    public val publishAfterSignature: String
    public val publishAfterServing: String
    public val publishAfterAvailability: String
    public val publishAfterSignatureVerified: String
    public val publishAfterServingOnline: String
    public val publishAfterAvailabilityValue: String
    public val publishAfterNote: String
    public val publishPlannedTitle: String
    public val publishStepOne: String
    public val publishStepTwo: String
    public val publishStepThree: String
    public val publishStepFour: String
    public val publishStepFive: String
    public val publishVerificationNote: String
    public val publishButton: String
    public val publishButtonNote: String

    // Real publication.
    public val publishLocalOnlyTitle: String
    public val publishLocalOnlyBody: String
    public val publishSelectFileTitle: String
    public val publishSelectFileBody: String
    public val publishNoFilesTitle: String
    public val publishNoFilesBody: String
    public val publishGoToLibrary: String
    public val publishSelectedFileTitle: String
    public val publishChangeFile: String
    public val publishPublishing: String
    public val publishFailed: String
    public val publishSucceededTitle: String
    public val publishSucceededBody: String
    public val publishViewDetails: String
    public val publishPublishedFilesTitle: String
    public val publishPublishedFilesEmpty: String
    public val publishAnnouncedNo: String
    public val publishAnnouncedYes: String
    public val publishAfterAnnounced: String
    public val publishServingLocal: String
    public val publishNotServing: String
    public val publishSignatureVerified: String
    public val publishFileCount: (Int) -> String
    public val publishTagsHint: String
    public val publishDetailsTitle: String
    public val publishPublicationId: String
    public val publishDetailsUnpublished: String
    public val publishDetailsRetained: String
    public val publishDetailsUnavailableBody: String
    public val publishDetailsFile: String
    public val publishDetailsTombstone: String
    public val publishDetailsPreviewKind: String
    public val publishDetailsPreviewReason: String
    public val publishDetailsNoSourcesTitle: String
    public val publishDetailsNoSourcesBody: String
    public val publishCategoryDocuments: String
    public val publishCategoryImages: String
    public val publishCategoryAudio: String
    public val publishCategoryVideo: String
    public val publishCategorySoftware: String
    public val publishCategoryData: String
    public val publishCategoryArchives: String
    public val publishCategoryOther: String
    public val availabilityLocal: String
    public val availabilityLocalDefinition: String

    // Local library.
    public val libraryTitle: String
    public val librarySubtitle: String
    public val libraryLocalOnlyTitle: String
    public val libraryLocalOnlyBody: String
    public val libraryImport: String
    public val libraryImporting: String
    public val libraryImportDone: (String) -> String
    public val libraryImportDuplicate: (String) -> String
    public val libraryImportFailed: String
    public val libraryImportUnavailable: String
    public val libraryEmptyTitle: String
    public val libraryEmptyBody: String
    public val libraryErrorTitle: String
    public val libraryErrorBody: String
    public val libraryRetry: String
    public val libraryUnavailableTitle: String
    public val libraryUnavailableBody: String
    public val libraryNotPublished: String
    public val libraryPublish: String
    public val libraryVerified: String
    public val libraryUnverified: String
    public val libraryFileCount: (Int) -> String
    public val libraryShowingCount: (Int, Int) -> String

    // Downloads.
    public val downloadsTitle: String
    public val downloadsSubtitle: String
    public val downloadsDemoNotice: String
    public val downloadsActiveSection: String
    public val downloadsCompletedSection: String
    public val downloadsStatusDownloading: String
    public val downloadsStatusPaused: String
    public val downloadsStatusVerifying: String
    public val downloadsStatusComplete: String
    public val downloadsStatusFailed: String
    public val downloadsProgressLabel: String
    public val downloadsVerified: String
    public val downloadsNotVerified: String
    public val downloadsSpeedLabel: (String) -> String
    public val downloadsSourcePeerLabel: (String) -> String
    public val downloadsPausedNote: String
    public val downloadsDelete: String
    public val downloadsDeleteDialogTitle: String
    public val downloadsDeleteDialogBody: String
    public val downloadsDeleteDialogConfirm: String
    public val downloadsDeletedDone: String
    public val downloadsEmptyTitle: String
    public val downloadsEmptyBody: String
    public val downloadsRestore: String
    public val downloadsCompleteNote: String
    public val downloadsVerifyingNote: String
    public val downloadsFailedNote: String

    // Real download rows, controls, and recovery copy.
    public val downloadsPausedSection: String
    public val downloadsStoppedSection: String
    public val downloadsStatePending: String
    public val downloadsStateDownloading: String
    public val downloadsStatePaused: String
    public val downloadsStateFailed: String
    public val downloadsStateCancelled: String
    public val downloadsStateCompleted: String
    public val downloadsActionPause: String
    public val downloadsActionResume: String
    public val downloadsActionCancel: String
    public val downloadsActionRemove: String
    public val downloadsBusy: String
    public val downloadsBytesProgress: (String, String) -> String
    public val downloadsPercent: (Int) -> String
    public val downloadsLastError: (String) -> String
    public val downloadsSafetyWarning: (String) -> String
    public val downloadsNetworkTitle: String
    public val downloadsNetworkBody: String
    public val downloadsUnavailableTitle: String
    public val downloadsUnavailableBody: String
    public val downloadsLoadingTitle: String
    public val downloadsLoadingBody: String
    public val downloadsErrorTitle: String
    public val downloadsErrorBody: String
    public val downloadsRetry: String
    public val downloadsCancelDialogTitle: String
    public val downloadsCancelDialogBody: String
    public val downloadsCancelDialogConfirm: String
    public val downloadsRemoveDialogTitle: String
    public val downloadsRemoveDialogBody: String
    public val downloadsRemoveDialogConfirm: String
    public val downloadsCommandFailed: String
    public val downloadsOpenByIdTitle: String
    public val downloadsOpenByIdBody: String
    public val downloadsOpenByIdLabel: String
    public val downloadsOpenByIdAction: String
    public val downloadsOpenByIdHint: String

    // Hosted files.
    public val hostedTitle: String
    public val hostedSubtitle: String
    public val hostedDemoNotice: String
    public val hostedHowTitle: String
    public val hostedHowBody: String
    public val hostedStatusVerified: String
    public val hostedStatusVerifying: String
    public val hostedStatusPaused: String
    public val hostedStatusFailed: String
    public val hostedOriginalUploader: String
    public val hostedPublication: (String) -> String
    public val hostedStorageUse: (String) -> String
    public val hostedServing: String
    public val hostedNotServing: String
    public val hostedLastSeen: (String) -> String
    public val hostedYouHost: String
    public val hostedPeers: (Int) -> String
    public val hostedLastVerified: (String) -> String
    public val hostedNotVerified: String
    public val hostedFailedNote: String
    public val hostedPause: String
    public val hostedResume: String
    public val hostedPausedDone: String
    public val hostedResumedDone: String
    public val hostedRemove: String
    public val hostedRemoveDialogTitle: String
    public val hostedRemoveDialogBody: String
    public val hostedRemoveDialogConfirm: String
    public val hostedRemovedDone: String
    public val hostedEmptyTitle: String
    public val hostedEmptyBody: String
    public val hostedRestore: String

    // Hosting controls backed by core replica state.
    public val hostingNetworkTitle: String
    public val hostingNetworkBody: String
    public val hostingPolicyTitle: String
    public val hostingPolicyAllowed: String
    public val hostingPolicyBlocked: String
    public val hostingBlockedMetered: String
    public val hostingBlockedBattery: String
    public val hostingBlockedOther: String
    public val hostingUploadLabel: String
    public val hostingUploadUnlimited: String
    public val hostingUploadOne: String
    public val hostingUploadFive: String
    public val hostingUploadTen: String
    public val hostingUploadCustom: (String) -> String
    public val hostingMeteredLabel: String
    public val hostingMeteredAllow: String
    public val hostingMeteredDeny: String
    public val hostingMeteredNote: String
    public val hostingBatteryLabel: String
    public val hostingBatteryOff: String
    public val hostingBatteryTwenty: String
    public val hostingBatteryFifty: String
    public val hostingBatteryNote: String
    public val hostingUsageTitle: String
    public val hostingUsageCounts: (Int, Int, Int) -> String
    public val hostingUsageStorage: (String) -> String
    public val hostingSectionActive: String
    public val hostingSectionPaused: String
    public val hostingSectionFailed: String
    public val hostingStateAnnounced: String
    public val hostingStateReady: String
    public val hostingStatePaused: String
    public val hostingStateFailed: String
    public val hostingStateRemoved: String
    public val hostingUnannouncedNote: String
    public val hostingVerifiedSize: (String) -> String
    public val hostingLastError: (String) -> String
    public val hostingActionPause: String
    public val hostingActionResume: String
    public val hostingActionVerify: String
    public val hostingActionRemove: String
    public val hostingBusy: String
    public val hostingCommandFailed: String
    public val hostingRemoveDialogTitle: String
    public val hostingRemoveDialogBody: String
    public val hostingRemoveDialogConfirm: String
    public val hostingEmptyTitle: String
    public val hostingEmptyBody: String
    public val hostingUnavailableTitle: String
    public val hostingUnavailableBody: String
    public val hostingLoadingTitle: String
    public val hostingLoadingBody: String
    public val hostingErrorTitle: String
    public val hostingErrorBody: String
    public val hostingRetry: String
    public val hostingHostSectionTitle: String
    public val hostingHostSectionBody: String
    public val hostingHostAction: String
    public val hostingHostDialogTitle: String
    public val hostingHostDialogBody: String
    public val hostingHostDialogConfirm: String
    public val hostingAllHosted: String
    public val hostingNoPublications: String
    public val hostingContentId: (String) -> String

    // Settings.
    public val settingsTitle: String
    public val settingsSubtitle: String
    public val settingsAppearance: String
    public val settingsTheme: String
    public val settingsThemeSystem: String
    public val settingsThemeLight: String
    public val settingsThemeDark: String
    public val settingsThemeSaved: String
    public val settingsIdentity: String
    public val settingsBackupTitle: String
    public val settingsBackupBody: String
    public val settingsStorage: String
    public val settingsStorageTitle: String
    public val settingsStorageValue: String
    public val settingsStorageBody: String
    public val settingsBandwidth: String
    public val settingsDownloadLimit: String
    public val settingsUploadLimit: String
    public val settingsDownloadLimitValue: String
    public val settingsUploadLimitValue: String
    public val settingsBandwidthBody: String
    public val settingsNetwork: String
    public val settingsBootstrapPeers: String
    public val settingsBootstrapValue: (Int) -> String
    public val settingsBootstrapBody: String
    public val settingsRelays: String
    public val settingsRelayValue: (Int) -> String
    public val settingsNetworkState: String
    public val settingsLanguage: String
    public val settingsLanguageValue: String
    public val settingsLanguageBody: String
    public val settingsDiagnostics: String
    public val settingsDiagnosticsExport: String
    public val settingsDiagnosticsBody: String
    public val settingsCoreStatus: String
    public val settingsCoreProtocol: String
    public val settingsCoreDetail: String
    public val settingsIdentityStatus: String
    public val settingsIdentityId: String
    public val identityStatusAbsent: String
    public val identityStatusLocked: String
    public val identityStatusReady: String
    public val identityStatusUnavailable: String
    public val coreStatusReady: String
    public val coreStatusStarting: String
    public val coreStatusDegraded: String
    public val coreStatusStopped: String
    public val coreStatusUnavailable: String
    public val settingsPrivacyTitle: String
    public val settingsPrivacyBody: String
    public val settingsAbout: String
    public val settingsAboutVersion: String
    public val settingsAboutBuild: String
    public val settingsLicenses: String
    public val settingsLicensesBody: String
    public val settingsPreviewTools: String
    public val settingsPreviewToolsBody: String
    public val settingsPreviewWelcome: String
    public val settingsPreviewIdentity: String
    public val settingsPreviewStates: String

    // Network status.
    public val networkTitle: String
    public val networkSubtitle: String
    public val networkDemoNotice: String
    public val networkStateLabel: String
    public val networkNodeState: String
    public val networkOffline: String
    public val networkConnecting: String
    public val networkOnline: String
    public val networkDegraded: String
    public val networkListening: String
    public val networkOfflineBody: String
    public val networkConnectingBody: String
    public val networkOnlineBody: String
    public val networkDegradedBody: String
    public val networkPeerCount: String
    public val networkPeers: (Int) -> String
    public val networkBootstrapTitle: String
    public val networkBootstrapBody: String
    public val networkPathConnected: String
    public val networkPathConnecting: String
    public val networkPathUnreachable: String
    public val networkRecentErrors: String
    public val networkRecentErrorsBody: String
    public val networkNoErrors: String
    public val networkErrorNoUsablePath: String
    public val networkErrorBootstrapUnreachable: String
    public val networkErrorPeerTimeout: String
    public val networkDiagnosticsTitle: String
    public val networkDiagnosticsBody: String
    public val networkExport: String
    public val networkExportUnavailable: String
    public val networkSeparateTitle: String
    public val networkSeparateBody: String
    public val networkPathTitle: String
    public val networkPathBody: String
    public val networkConnectivityDirect: String
    public val networkConnectivityRelay: String
    public val networkConnectivityConnecting: String
    public val networkConnectivityNoPeers: String
    public val networkConnectivityDisabled: String
    public val networkNatLabel: String
    public val networkNatPublic: String
    public val networkNatPrivate: String
    public val networkNatUnknown: String
    public val networkNatDisabled: String
    public val networkRelayFallbackOn: String
    public val networkRelayFallbackOff: String
    public val networkRelayTitle: String
    public val networkRelayBody: String
    public val networkRelayNoRelays: String
    public val networkRelayConfigured: String
    public val networkRelayConnected: String
    public val networkRelayReservations: String
    public val networkRelayDataLimit: String
    public val networkRelayDurationLimit: String
    public val networkRelayLimitUnknown: String
    public val networkDirectConnections: String
    public val networkRelayedConnections: String
    public val networkFallbackAttempts: String
    public val networkFallbackSuccesses: String
    public val networkHolePunchFailures: String
    public val networkErrorRelayUnavailable: String
    public val networkErrorRelayReservation: String
    public val networkPreviewTitle: String
    public val networkPreviewBody: String
    public val networkDisabled: String
    public val networkUnavailable: String
    public val networkStopping: String
    public val networkUnknown: String
    public val networkDisabledBody: String
    public val networkUnavailableBody: String
    public val networkStoppingBody: String
    public val networkUnknownBody: String
    public val networkDisabledTitle: String
    public val networkDisabledNotice: String
    public val networkCoreUnavailableTitle: String
    public val networkCoreUnavailableBody: String
    public val networkRefresh: String
    public val networkRetry: String
    public val networkReadFailed: String
    public val networkCommandFailed: String
    public val networkCommandFailedTitle: String
    public val networkEntryPointsReadOnly: String
    public val networkAddressRequired: String
    public val networkPeerId: String
    public val networkTransports: String
    public val networkListenAddresses: String
    public val networkConfirmedAddresses: String
    public val networkObservedAddresses: String
    public val networkConnectionCount: String
    public val networkBootstrapConnected: String
    public val networkBootstrapEmpty: String
    public val networkBootstrapAddHint: String
    public val networkRelayAddHint: String
    public val networkAdd: String
    public val networkRemove: String
    public val networkPeersTitle: String
    public val networkPeersBody: String
    public val networkPeersEmpty: String
    public val networkLoadMorePeers: String
    public val networkPeerReconnect: String
    public val networkPeerTotal: (Int) -> String
    public val networkDhtTitle: String
    public val networkDhtBody: String
    public val networkDhtMode: String
    public val networkDhtRoutingPeers: String
    public val networkDhtBootstrapped: String
    public val networkDialAttempts: String
    public val networkDialFailures: String
    public val networkRequestsServed: String
    public val networkRequestsRejected: String
    public val networkDirectUpgrades: String
    public val networkRelayServerTitle: String
    public val networkRelayServerBody: String
    public val networkRelayServerReservations: String
    public val networkRelayServerCircuits: String
    public val networkLastPath: String
    public val networkLastError: String
    public val networkPeerConnectionCount: String
    public val networkPeerLastSeen: String
    public val networkPeerRtt: String
    public val networkPeerProtocols: String
}

/** English catalogue. The flat list is intentionally one object so lookups stay cheap. */
@Suppress("LargeClass")
public object EnglishNexusStrings : NexusStrings {
    override val appName: String = "Ember"
    override val appTagline: String = "Local-first file sharing"
    override val previewLabel: String = "Prototype UI"
    override val demoBadge: String = "DEMO DATA"
    override val demoBannerShort: String = "Prototype build — some screens use sample data"
    override val demoBannerBody: String =
        "Identity, core lifecycle, library, publish, local Explore, search, profiles, downloads, hosting, and " +
            "network state are real. Transfers and announcements need a connected peer."
    override val demoContent: String = "Demo content"
    override val sampleRecord: String = "Sample record"
    override val sampleDownload: String = "Sample transfer"
    override val sampleReplica: String = "Sample replica"
    override val avatarDescription: (String) -> String = { name -> "Profile for $name" }
    override val openRecord: (String) -> String = { title -> "Open $title" }
    override val demoNoOp: String = "Demo only — nothing was changed."
    override val notAvailable: String = "Not available in this preview"
    override val notAvailableYet: String = "Not available yet"
    override val retry: String = "Retry"
    override val showDemoData: String = "Show demo data"
    override val back: String = "Back"
    override val cancel: String = "Cancel"
    override val close: String = "Close"
    override val delete: String = "Delete"
    override val confirm: String = "Confirm"
    override val open: String = "Open"
    override val view: String = "View"
    override val learnMore: String = "Learn more"
    override val selected: String = "Selected"
    override val status: String = "Status"
    override val previewState: String = "Preview state"
    override val previewStateHelp: String = "Inspect this screen in each data state. No network request is made."
    override val previewReady: String = "Ready"
    override val previewLoading: String = "Loading"
    override val previewEmpty: String = "Empty"
    override val previewOffline: String = "Offline"
    override val previewError: String = "Error"
    override val previewNetworkLabel: String = "Demo network state"
    override val previewNetworkHelp: String = "Changes only the simulated status. No peer connection is created."
    override val globalNetwork: String = "Global network"
    override val demoNetwork: String = "Demo network"
    override val profile: String = "Profile"
    override val settings: String = "Settings"
    override val networkStatus: String = "Network status"
    override val publish: String = "Publish"
    override val versionLine: String = "Ember 0.1.0 · Prototype build"
    override val sourceCount: (Int) -> String = { count -> "Sources: $count" }
    override val recordsCount: (Int) -> String = { count -> "$count records" }
    override val lastSeen: (String) -> String = { value -> "Last seen: $value" }
    override val percent: (Int) -> String = { value -> "$value%" }

    override val navExplore: String = "Explore"
    override val navSearch: String = "Search"
    override val navDownloads: String = "Downloads"
    override val navHosted: String = "Hosted"
    override val navLibrary: String = "Library"
    override val navSettings: String = "Settings"
    override val navProfile: String = "Profile"
    override val navNetwork: String = "Network status"
    override val navPublish: String = "Publish"
    override val openProfile: String = "Open profile"
    override val openNetworkStatus: String = "Open network status"

    override val loadingTitle: String = "Loading demo data"
    override val loadingBody: String =
        "This is the loading state. No network request is in flight in the preview."
    override val loadingAction: String = "Show loaded demo data"
    override val emptyTitle: String = "No demo data in this view"
    override val emptyBody: String =
        "This is the empty state. Switch the preview state or restore the sample content."
    override val emptyAction: String = "Show demo data"
    override val offlineTitle: String = "Offline (demo)"
    override val offlineBody: String =
        "Local data can remain usable while the network is unavailable. This offline state is simulated."
    override val offlineRetry: String = "Retry"
    override val offlineViewCached: String = "View local demo data"
    override val errorTitle: String = "Could not load demo data"
    override val errorBody: String =
        "This is an actionable error preview. No stack trace, secret, or local path is shown."
    override val errorRetry: String = "Retry"
    override val errorLocalStoreTitle: String = "Could not read local metadata"
    override val errorLocalStoreBody: String =
        "The local data store is unavailable. Retry, or open Settings for diagnostics."
    override val stateDemoNote: String = "Demo state — no real operation is running."

    override val welcomeEyebrow: String = "LOCAL-FIRST / NO ACCOUNT"
    override val welcomeTitle: String = "Find files. Keep the network human."
    override val welcomeBody: String =
        "Ember is a local-first way to publish and discover files. Your identity lives on your device, " +
            "and no central account is required."
    override val welcomePrimary: String = "Create your identity"
    override val welcomeSecondary: String = "Preview the interface with sample data"
    override val welcomeSampleNoticeTitle: String = "Sample screens stay labelled"
    override val welcomeSampleNoticeBody: String =
        "Your identity is real and stored on this device, and the network status screen reads the " +
            "core's real network state. Profile editing and publishing are backed by the core too."
    override val welcomeValueLocalTitle: String = "Local-first"
    override val welcomeValueLocalBody: String =
        "Browse local records and saved downloads without waiting for a network."
    override val welcomeValueHonestTitle: String = "Honest states"
    override val welcomeValueHonestBody: String =
        "Availability, verification, and connectivity stay separate and clearly labelled."
    override val welcomeValueCrossPlatformTitle: String = "One shared UI"
    override val welcomeValueCrossPlatformBody: String =
        "The same journeys on Android and Windows, with platform-native integration."
    override val welcomeFooter: String = "No account. No central feed. No telemetry enabled by default."
    override val welcomeLockedTitle: String = "This identity is locked"
    override val welcomeLockedBody: String =
        "An identity exists on this device, but the local secret could not unlock it. " +
            "Open Settings diagnostics. Do not delete data unless you have a backup."

    override val identityTitle: String = "Create your local identity"
    override val identityBody: String =
        "Ember generates a keypair on this device. It is sealed with your operating system's " +
            "secure storage, and there is no account or recovery service."
    override val identityNameLabel: String = "Display name"
    override val identityNamePlaceholder: String = "How peers will see you"
    override val identityBioLabel: String = "Short bio (optional)"
    override val identityBioPlaceholder: String = "A sentence about you or your work"
    override val identityPublicTitle: String = "Your profile is public when published"
    override val identityPublicBody: String =
        "Display name, bio, and publications you choose to publish can be seen by peers. " +
            "Usernames are labels, not unique accounts. A signature proves key control, not real-world identity."
    override val identityNoRecoveryTitle: String = "There is no central recovery"
    override val identityNoRecoveryBody: String =
        "If you lose this device before making a backup, this identity cannot be recovered. " +
            "Ember has no account or password reset."
    override val identityLocalNote: String =
        "Only the identity and a local profile draft with your display name are saved. " +
            "Nothing is published or sent to a peer."
    override val identityContinue: String = "Create identity"
    override val identityCreating: String = "Creating identity..."
    override val identityCreateFailed: String =
        "The identity could not be created. Check diagnostics in Settings."
    override val identityCreateFailedDetail: String =
        "Nothing was saved on this device. Check Settings diagnostics, then try again."
    override val identityNameErrorEmpty: String = "Enter a display name."
    override val identityNameErrorTooShort: String = "Use at least 2 characters."
    override val identityNameErrorTooLong: String = "Use 48 characters or fewer."
    override val identityBioErrorTooLong: String = "Use 280 characters or fewer."
    override val identityNameCounter: (Int, Int) -> String = { used, max -> "$used/$max" }
    override val identityBioCounter: (Int, Int) -> String = { used, max -> "$used/$max" }

    override val exploreTitle: String = "Explore"
    override val exploreSubtitle: String =
        "Browse verified local records by category. Explore is not a popularity feed."
    override val exploreCategories: String = "Filter by category"
    override val exploreCategoryCount: (String, Int) -> String = { name, count -> "$name ($count)" }
    override val explorePublishPreview: String = "Preview the publish screen"
    override val exploreAvailableSection: String = "Available now"
    override val exploreSeenSection: String = "Seen recently"
    override val exploreRecordSection: String = "Record only and no known source"
    override val exploreEmptyFilterTitle: String = "No records in this category"
    override val exploreEmptyFilterBody: String = "Choose another category or show all records."
    override val exploreDemoNotice: String =
        "All records are sample data. Availability is simulated and is not a live observation."
    override val exploreLoadMore: String = "Load more records"
    override val exploreStatusGuideTitle: String = "Status terms"
    override val exploreLocalSection: String = "On this device"
    override val exploreLocalOnlyTitle: String = "Local records only"
    override val exploreLocalOnlyBody: String =
        "Explore reads this device's verified index. It does not query peers, so a record " +
            "published elsewhere is not discovered here."
    override val exploreCoverageLocalOnly: String = "Local index only. Explore does not query peers."
    override val exploreOrderLabel: String = "Order"
    override val exploreModeRecent: String = "Newest"
    override val exploreModeRandom: String = "Shuffle"
    override val exploreLoadingTitle: String = "Reading local records"
    override val exploreLoadingBody: String = "The core is reading its verified index on this device."
    override val exploreEmptyTitle: String = "Nothing published yet"
    override val exploreEmptyBody: String = "Publish a file from your library to see it here."
    override val exploreUnavailableTitle: String = "Local core is not running"
    override val exploreUnavailableBody: String =
        "Explore needs the local core. No records can be read until it starts."
    override val exploreErrorTitle: String = "Explore could not be read"
    override val exploreErrorBody: String = "The local index did not answer. Try again."
    override val exploreRetry: String = "Try again"
    override val categoryAll: String = "All"
    override val categoryDocuments: String = "Documents"
    override val categoryMedia: String = "Media"
    override val categoryArchives: String = "Archives"
    override val categoryOther: String = "Other"

    override val availabilityUnknown: String = "Unknown"
    override val availabilityAvailableNow: String = "Available now"
    override val availabilitySeenRecently: String = "Seen recently"
    override val availabilityNoKnownSource: String = "No known source"
    override val availabilityRecordOnly: String = "Record only"
    override val availabilityUnpublished: String = "Unpublished by uploader"
    override val availabilityUnknownDefinition: String =
        "No availability observation is known for this record."
    override val availabilityAvailableNowDefinition: String =
        "At least one source recently proved it can serve this content."
    override val availabilitySeenRecentlyDefinition: String =
        "A source was observed recently but is not responding now."
    override val availabilityNoKnownSourceDefinition: String =
        "A verified record exists, but no source is known right now."
    override val availabilityRecordOnlyDefinition: String =
        "Only the signed metadata record is stored; the content is not available locally or online."
    override val availabilityUnpublishedDefinition: String =
        "The uploader signed an unpublish statement. Copies held by other peers may still exist."
    override val sourceOnline: String = "Online"
    override val sourceOffline: String = "Offline"
    override val recordVerified: String = "Record verified"
    override val contentVerified: String = "Content verified"
    override val contentNotVerified: String = "Content not verified"

    override val searchTitle: String = "Search"
    override val searchSubtitle: String =
        "Search verified records on this device and, when peers are online, optional index providers."
    override val searchPlaceholder: String = "Search titles, tags, or uploader"
    override val searchAction: String = "Search"
    override val searchClear: String = "Clear search"
    override val searchResultCount: (Int) -> String = { count -> "Results: $count" }
    override val searchBlankTitle: String = "Search this device"
    override val searchBlankBody: String =
        "Enter a title, tag, or uploader. Search starts from records this device verified, then " +
            "asks optional index providers only while a peer is online."
    override val searchNoResultsTitle: String = "No matching records"
    override val searchNoResultsBody: String = "No verified record matches this query and filter."
    override val searchClearFilters: String = "Clear filters"
    override val searchShowing: (Int, Int) -> String = { shown, total ->
        "Showing $shown of $total results"
    }
    override val searchLoadMore: String = "Load more results"
    override val searchLocalOnlyTitle: String = "Verified local index"
    override val searchLocalOnlyBody: String =
        "Search starts from records this device has verified. Optional index providers are queried " +
            "only while a peer is online, so without a peer the results are local."
    override val searchCoverageLocalOnly: String = "Local results only; no provider contributed rows."
    override val searchCoverageMayBeIncomplete: String =
        "Results may be incomplete; the local candidate set is bounded."
    override val searchSortLabel: String = "Order"
    override val searchSortRelevance: String = "Relevance"
    override val searchSortRecency: String = "Recent"
    override val searchSortAvailability: String = "Available"
    override val searchKindProfile: String = "Profile"
    override val searchSourceProvider: String = "From provider"
    override val searchProfileNoPage: String = "Profile pages are not available yet."
    override val searchConflictCount: (Int) -> String = { count ->
        if (count == 1) "1 conflict" else "$count conflicts"
    }
    override val searchUnavailableTitle: String = "Core unavailable"
    override val searchUnavailableBody: String =
        "Search needs the local core. Start the core to read verified records."
    override val searchErrorTitle: String = "Search failed"
    override val searchErrorBody: String =
        "The core could not complete this search. Nothing was fetched from a peer."
    override val searchRetry: String = "Retry search"
    override val searchLoadingTitle: String = "Searching the local index"
    override val searchLoadingBody: String = "The core is reading verified records on this device."
    override val searchProvidersPendingTitle: String = "Checking index providers"
    override val searchProvidersPendingBody: String =
        "No verified local record matched yet. Optional index providers are still being queried; " +
            "their verified rows appear here if any answer."
    override val searchProvidersTitle: String = "Index providers"
    override val searchCoveragePending: String =
        "Optional index providers are still being queried. Local results are already shown."
    override val searchCancelProviders: String = "Stop provider search"
    override val searchCancellingProviders: String = "Stopping provider search…"
    override val searchCancelledProviders: String =
        "Provider search stopped before every provider answered. Local results are unchanged."
    override val searchCoverageDistributed: (Int, Int) -> String = { answered, queried ->
        "$answered of $queried index providers answered with verified records."
    }
    override val searchProviderRecords: (Int) -> String = { count ->
        if (count == 1) "1 verified record" else "$count verified records"
    }
    override val searchProviderOk: String = "Answered"
    override val searchProviderFailed: String = "Rejected"
    override val searchProviderTimeout: String = "Timed out"
    override val searchProviderUnavailable: String = "Unreachable"
    override val searchProviderUnsupported: String = "Unsupported"
    override val searchProviderTruncated: String = "Partial"

    override val profileTitle: String = "Profile"
    override val profileSubtitle: String = "A public profile is a signed record that only your identity can update."
    override val profileDemoBadge: String = "Demo profile"
    override val profilePublications: String = "Publications"
    override val profileHostedReplicas: String = "Hosted replicas"
    override val profileJoined: String = "Profile created"
    override val profileKeyLabel: String = "Public key fingerprint"
    override val profileKeyNote: String =
        "A signature proves key control, not real-world identity. This fingerprint is sample data."
    override val profileUsernameNote: String = "Usernames are labels, not unique accounts."
    override val profileEdit: String = "Edit profile"
    override val profileEditUnavailable: String = "Profile editing is not available in this preview."
    override val profileIdentityBackup: String = "Identity backup and restore"
    override val profileBackupUnavailable: String =
        "Not available in this preview. There is no central recovery."
    override val profileNetworkLink: String = "View network status"
    override val profileNoPublications: String = "No local publications yet."
    override val profileSignedRecord: String = "Signed record"
    override val profileRecordDraft: String = "Draft, not announced"
    override val profileRecordPending: String = "Pending announcement"
    override val profileRecordPublished: String = "Published"
    override val profileRevision: String = "Revision"
    override val profileIdentityId: String = "Identity ID"
    override val profileFreshnessLabel: String = "Freshness"
    override val profileFreshnessCurrent: String = "Current"
    override val profileFreshnessStale: String = "Stale"
    override val profileFreshnessUnknown: String = "Unknown"
    override val profilePublishedAt: String = "Published"
    override val profileLastChecked: String = "Last checked"
    override val profileConflictsLabel: String = "Retained conflicts"
    override val profileConflictNote: String =
        "A same-revision record with different bytes was kept for review. The accepted revision was not overwritten."
    override val profileCollisionsLabel: String = "Username collisions"
    override val profileCollisionNote: String =
        "Usernames are labels, not unique accounts. These distinct identities also use this label."
    override val profileNoCollisions: String = "No other known identity uses this label."
    override val profileSignedNote: String =
        "The Rust core signs and verifies profile records. A valid signature proves key control, " +
            "not real-world identity."
    override val profileNoUsername: String = "No username label"
    override val profileRecordRemote: String = "Remote record"
    override val profileEditNote: String =
        "A username is a label, not a reserved account. Drafts stay on this device until you publish."
    override val profileCreate: String = "Create your profile"
    override val profileFieldDisplayName: String = "Display name"
    override val profileFieldUsername: String = "Username label (optional)"
    override val profileFieldBio: String = "Bio (optional)"
    override val profileSaveDraft: String = "Save draft"
    override val profilePublish: String = "Publish profile"
    override val profileSavedDraftTitle: String = "Draft saved"
    override val profileSavedDraftBody: String =
        "The signed record is stored on this device. No peer can discover it until you publish."
    override val profilePublishedTitle: String = "Profile published"
    override val profilePublishedBody: String =
        "The core announced the signed record. Peers that can reach this node may now find it."
    override val profilePublishDeferredTitle: String = "Saved, announcement deferred"
    override val profilePublishDeferredBody: String =
        "The signed record is stored locally, but no connected peer accepted the announcement. " +
            "It is not discoverable yet."
    override val profilePublishCancelledTitle: String = "Saved, announcement cancelled"
    override val profilePublishCancelledBody: String =
        "The signed record is stored locally. The announcement was cancelled before it completed."
    override val profileSaveFailedTitle: String = "Could not save the profile"
    override val profileSaveFailedBody: String =
        "The core rejected the update. Check the display name and try again."
    override val profileNoProfileTitle: String = "No signed profile yet"
    override val profileNoProfileBody: String =
        "Add a display name to create a local draft, then publish it when you want peers to find it."
    override val profileLoadFailedTitle: String = "Could not read the local profile"
    override val profileLoadFailedBody: String =
        "The core did not return a stored profile. Retry after the core is running and the identity is unlocked."
    override val profileUnavailableTitle: String = "Profile unavailable"
    override val profileUnavailableBody: String =
        "The core is not running, so no signed profile can be read or published."
    override val profileRemoteTitle: String = "Profile details"
    override val profileRemoteSubtitle: String =
        "A verified record looked up by identity ID. The core reports its source and freshness."
    override val profileLookupLoading: String = "Looking up the verified profile…"
    override val profileLookupSource: String = "Answer source"
    override val profileLookupStaleNote: String =
        "The cached record could not be confirmed on the network. Treat it as stale."
    override val profileNotFoundTitle: String = "No verified profile found"
    override val profileNotFoundBody: String =
        "No peer returned a signed record for this identity. The identity ID may be new, offline, or unpublished."
    override val profileLookupFailedTitle: String = "Profile lookup failed"
    override val profileLookupFailedBody: String =
        "The core could not complete the lookup. The identity may be unreachable or the network may be disabled."

    override val fileDetailsTitle: String = "File details"
    override val fileSectionAvailability: String = "Availability"
    override val fileSectionSources: String = "Known sources"
    override val fileSectionVerification: String = "Verification"
    override val fileSectionMetadata: String = "Metadata"
    override val fileSectionActions: String = "Actions"
    override val fileContentId: String = "Content ID"
    override val fileSize: String = "Size"
    override val fileCategory: String = "Category"
    override val filePublished: String = "Published"
    override val fileUploader: String = "Published by"
    override val fileRecordVersion: String = "Record version"
    override val fileSignatureVerified: String = "Signature verified"
    override val fileSignatureVerifiedBody: String =
        "The signed record is intact. This proves key control, not real-world identity."
    override val fileSignatureUnverified: String = "Signature not verified"
    override val fileSignatureUnverifiedBody: String =
        "The record signature could not be verified. Do not treat this metadata as authentic."
    override val fileContentVerified: String = "Content verified"
    override val fileContentVerifiedBody: String =
        "The local bytes match the content ID and every chunk proof."
    override val fileContentNotVerified: String = "Content not verified"
    override val fileContentNotVerifiedBody: String = "No complete verified local copy exists."
    override val fileVerificationSeparate: String =
        "Signature, content, serving, and availability are separate states."
    override val fileNoSources: String = "No known source"
    override val fileNoSourcesBody: String =
        "The record exists, but the content is not available now. This does not mean the file was deleted."
    override val fileGlobalNote: String =
        "Global network status is separate from this file's availability."
    override val fileDownload: String = "Download"
    override val fileDownloadUnavailable: String = "Downloads are not active in this preview."
    override val fileDownloadBusy: String = "Starting download…"
    override val fileRemoteRecordTitle: String = "Remote record"
    override val fileRemoteRecordBody: String =
        "This signed record came from the network. Downloading needs at least one provider that serves the " +
            "content and a connected peer."
    override val fileRemoteSourcesTitle: String = "Known providers"
    override val fileRemoteSourcesEmpty: String =
        "No provider has advertised this content yet. The record can be opened, but the bytes are not reachable now."
    override val fileRemoteDownloadUnavailable: String =
        "No provider is known for this content, so a download cannot start."
    override val fileRemoteDownloadBody: (Int) -> String = { count ->
        if (count == 1) "Start from 1 known provider." else "Start from $count known providers."
    }
    override val fileHost: String = "Host a verified replica"
    override val fileHostUnavailable: String = "Hosting is not active in this preview."
    override val fileHostExplain: String =
        "Downloading does not make you a host. Hosting requires an explicit action."
    override val fileUnpublish: String = "Unpublish"
    override val fileUnpublishDemo: String =
        "Stops serving and records an unpublish statement (demo)."
    override val fileAlreadyUnpublished: String = "Already unpublished by the uploader."
    override val fileUnpublishedWarning: String =
        "Unpublished by the uploader. Copies held by other peers may still exist."
    override val fileOwnedByYou: String = "Published by you"
    override val fileOpenProfile: String = "View uploader profile"
    override val fileUploaderProfileUnavailable: String =
        "Only your own demo profile is available in this preview."
    override val fileNotFoundTitle: String = "Demo record not found"
    override val fileNotFoundBody: String = "This record is not part of the sample catalogue."
    override val fileBackToExplore: String = "Back to Explore"
    override val fileTags: String = "Tags"
    override val fileDescription: String = "Description"
    override val fileServingNow: String = "Serving from this device"
    override val fileNotServing: String = "Not serving"
    override val fileServingBody: String =
        "This device is sharing verified content while the app is online. " +
            "Closing the app or unpublishing stops serving."
    override val fileNotServingBody: String =
        "This device is not sharing the content now. The signed record can still be discovered, " +
            "but availability depends on another source."
    override val fileSignatureStatusLabel: String = "Signature"
    override val fileServingStatusLabel: String = "Serving"
    override val fileAvailabilityStatusLabel: String = "Availability"
    override val fileSectionPreview: String = "Safe preview"
    override val filePreviewSupported: String = "Preview available"
    override val filePreviewUnsupported: String = "No preview"
    override val filePreviewKindLabel: String = "Preview type"
    override val filePreviewKindText: String = "Plain text"
    override val filePreviewKindImage: String = "Raster image"
    override val filePreviewKindNone: String = "Not previewable"
    override val filePreviewReasonPlainText: String =
        "Plain text is shown as inert text. Links and scripts are not run."
    override val filePreviewReasonRasterImage: String =
        "Raster images are decoded for display only. SVG and HTML are never previewed."
    override val filePreviewReasonUnsupported: String =
        "This format is not previewed. Open it only after downloading and verifying it."
    override val filePreviewNoAutoExecute: String =
        "Previews never run or open a file automatically."
    override val fileUnpublishLimitsTitle: String = "Unpublish limits"
    override val fileUnpublishLimitsBody: String =
        "Unpublishing stops this device from serving the file and publishes a signed unpublish statement. " +
            "The local copy stays in your library."
    override val fileUnpublishStopsServing: String = "Serving stops immediately."
    override val fileUnpublishRetainsLocal: String = "Local bytes are retained."
    override val fileUnpublishNotGlobal: String = "Copies held by other peers may remain."
    override val fileUnpublishDialogTitle: String = "Unpublish this demo publication?"
    override val fileUnpublishDialogBody: String =
        "Unpublishing stops this device from serving the publication and records a signed unpublish " +
            "statement. The local copy stays, and copies other peers already hold may remain. " +
            "In this preview, no network action is performed."
    override val fileUnpublishDialogConfirm: String = "Unpublish (demo)"
    override val fileUnpublishDone: String =
        "Demo only — the publication was not changed."

    override val publishTitle: String = "Publish a file"
    override val publishSubtitle: String =
        "Publishing signs a record on this device. It is announced to the network only while a " +
            "peer is connected."
    override val publishUnavailableTitle: String = "Publishing is a demo in this preview"
    override val publishUnavailableBody: String =
        "The Rust core supports signed publications, but this form is sample data. " +
            "It does not import, sign, or announce a file."
    override val publishDemoForm: String = "Demo form — nothing is uploaded."
    override val publishFileLabel: String = "File"
    override val publishFileValue: String = "Choose a file"
    override val publishFileUnavailable: String =
        "File selection is demo-only here. Real publishing imports the file into the managed store."
    override val publishNameLabel: String = "Title"
    override val publishNamePlaceholder: String = "A clear, descriptive title"
    override val publishDescriptionLabel: String = "Description"
    override val publishDescriptionPlaceholder: String = "What is this file, and why is it useful?"
    override val publishTagsLabel: String = "Tags"
    override val publishTagsPlaceholder: String = "comma-separated, up to 10"
    override val publishCategoryLabel: String = "Category"
    override val publishRightsLabel: String = "Rights and license"
    override val publishRightsPlaceholder: String = "Confirm that you have the right to share this file."
    override val publishPublicTitle: String = "Publishing is explicit and public"
    override val publishPublicBody: String =
        "Peers can discover the signed record and the metadata you choose to share. " +
            "The file itself is served only while this device is online and serving it. " +
            "Peers may see network addresses; Ember does not guarantee anonymity."
    override val publishNoDeleteTitle: String = "Unpublishing is not a global delete"
    override val publishNoDeleteBody: String =
        "Unpublishing stops your device from serving and records a signed statement. " +
            "It cannot delete copies other peers already hold."
    override val publishServingTitle: String = "Serving while online"
    override val publishServingBody: String =
        "After publishing, this device serves the verified file only while the app is running " +
            "and the publication is serving. Availability is not permanent."
    override val publishSignatureNote: String =
        "The Rust core signs the publication with your local identity. " +
            "The private key never enters the record or the network."
    override val publishAfterTitle: String = "Publication states"
    override val publishAfterDemo: String = "Sample states — no record exists."
    override val publishAfterContentId: String = "Content ID"
    override val publishAfterSignature: String = "Signature"
    override val publishAfterServing: String = "Serving"
    override val publishAfterAvailability: String = "Availability"
    override val publishAfterSignatureVerified: String = "Verified (sample)"
    override val publishAfterServingOnline: String = "While this device is online (sample)"
    override val publishAfterAvailabilityValue: String = "Available now (sample)"
    override val publishAfterNote: String =
        "These states are independent. A verified signature does not promise that a source is online."
    override val publishPlannedTitle: String = "What publishing does"
    override val publishStepOne: String = "Choose a file and confirm its title, category, tags, and description."
    override val publishStepTwo: String = "Import and hash the bytes locally to create a stable content ID."
    override val publishStepThree: String = "Sign the publication record with your local identity."
    override val publishStepFour: String = "Announce the signed record and serve the file while this device is online."
    override val publishStepFive: String =
        "Unpublish at any time to stop serving and publish a signed unpublish statement."
    override val publishVerificationNote: String =
        "The signed record can be discovered before anyone downloads it. Serving depends on this device staying online."
    override val publishButton: String = "Publish locally"
    override val publishButtonNote: String =
        "The record is signed and stored on this device. It is announced only while a peer is " +
            "connected; otherwise publish again once one is."

    override val publishLocalOnlyTitle: String = "Stored on this device"
    override val publishLocalOnlyBody: String =
        "The core signs the record and keeps the file on this device. A peer can discover and fetch it " +
            "only while this node is connected and serving."
    override val publishSelectFileTitle: String = "Choose an imported file"
    override val publishSelectFileBody: String =
        "Only files already imported into the managed store can be published. Import a file in the Library first."
    override val publishNoFilesTitle: String = "No imported files to publish"
    override val publishNoFilesBody: String =
        "Import a file first. Publishing never reads an arbitrary path or content URI."
    override val publishGoToLibrary: String = "Go to Library"
    override val publishSelectedFileTitle: String = "Selected file"
    override val publishChangeFile: String = "Change file"
    override val publishPublishing: String = "Signing the record…"
    override val publishFailed: String =
        "The publication was not created. The file stays in your library and nothing was announced."
    override val publishSucceededTitle: String = "Published locally"
    override val publishSucceededBody: String =
        "The signed record is stored on this device. It was announced only if a peer was connected " +
            "when you published; otherwise no peer can find it yet."
    override val publishViewDetails: String = "View details"
    override val publishPublishedFilesTitle: String = "Published files"
    override val publishPublishedFilesEmpty: String =
        "Nothing has been published from this device yet."
    override val publishAnnouncedNo: String = "Not announced"
    override val publishAnnouncedYes: String = "Announced to the network"
    override val publishAfterAnnounced: String = "Announcement"
    override val publishServingLocal: String = "Serving on this device"
    override val publishNotServing: String = "Not serving"
    override val publishSignatureVerified: String = "Signature verified"
    override val publishFileCount: (Int) -> String = { count ->
        if (count == 1) "1 published file" else "$count published files"
    }
    override val publishTagsHint: String = "Comma-separated, up to 10 tags of 32 bytes each."
    override val publishDetailsTitle: String = "Publication details"
    override val publishPublicationId: String = "Publication ID"
    override val publishDetailsUnpublished: String =
        "This publication is unpublished. The local bytes are retained and this device no longer serves it."
    override val publishDetailsRetained: String = "Local bytes retained"
    override val publishDetailsUnavailableBody: String =
        "The signed record is not cached on this device. Nothing was fetched from a peer."
    override val publishDetailsFile: String = "File"
    override val publishDetailsTombstone: String = "Tombstone"
    override val publishDetailsPreviewKind: String = "Preview kind"
    override val publishDetailsPreviewReason: String = "Preview rule"
    override val publishDetailsNoSourcesTitle: String = "No remote sources"
    override val publishDetailsNoSourcesBody: String =
        "Only this device holds the record. No peer source is known or contacted."
    override val publishCategoryDocuments: String = "Documents"
    override val publishCategoryImages: String = "Images"
    override val publishCategoryAudio: String = "Audio"
    override val publishCategoryVideo: String = "Video"
    override val publishCategorySoftware: String = "Software"
    override val publishCategoryData: String = "Data"
    override val publishCategoryArchives: String = "Archives"
    override val publishCategoryOther: String = "Other"
    override val availabilityLocal: String = "Local only"
    override val availabilityLocalDefinition: String =
        "The verified bytes and signed record are on this device, and no peer has served them yet."

    override val libraryTitle: String = "Library"
    override val librarySubtitle: String =
        "Files on this device: imports and completed downloads. They are stored locally and are not " +
            "published or shared."
    override val libraryLocalOnlyTitle: String = "Local files only"
    override val libraryLocalOnlyBody: String =
        "Files on this device stay here until you publish or delete them. You can publish a local record " +
            "and host a verified copy, but nothing here is announced or shared until a peer connects."
    override val libraryImport: String = "Import a file"
    override val libraryImporting: String = "Importing…"
    override val libraryImportDone: (String) -> String = { name -> "Imported $name" }
    override val libraryImportDuplicate: (String) -> String =
        { name -> "$name was already in the library; its name was updated." }
    override val libraryImportFailed: String =
        "The file could not be imported. Nothing was saved."
    override val libraryImportUnavailable: String =
        "This build cannot open a file picker, so importing is unavailable."
    override val libraryEmptyTitle: String = "No local files yet"
    override val libraryEmptyBody: String =
        "Import a file or download one from Explore to keep a verified local copy. A file leaves this " +
            "list once you publish it; published files appear in Explore."
    override val libraryErrorTitle: String = "The library could not be read"
    override val libraryErrorBody: String =
        "The local core did not return the file list. Your files were not changed."
    override val libraryRetry: String = "Try again"
    override val libraryUnavailableTitle: String = "Local core is not running"
    override val libraryUnavailableBody: String =
        "The library needs the local core. Restart Ember to try again; no file was changed."
    override val libraryNotPublished: String = "Not published"
    override val libraryPublish: String = "Publish"
    override val libraryVerified: String = "Bytes verified"
    override val libraryUnverified: String = "Not verified yet"
    override val libraryFileCount: (Int) -> String = { count ->
        if (count == 1) "1 imported file" else "$count imported files"
    }
    override val libraryShowingCount: (Int, Int) -> String = { shown, total ->
        "Showing $shown of $total imported files."
    }

    override val downloadsTitle: String = "Downloads"
    override val downloadsSubtitle: String =
        "Stored transfers reported by the core. A completed file moves into the library only after full verification."
    override val downloadsDemoNotice: String =
        "Demo transfers. No bytes are moving and no files are stored."
    override val downloadsActiveSection: String = "Active transfers"
    override val downloadsCompletedSection: String = "Completed downloads"
    override val downloadsStatusDownloading: String = "Downloading"
    override val downloadsStatusPaused: String = "Paused"
    override val downloadsStatusVerifying: String = "Verifying"
    override val downloadsStatusComplete: String = "Complete — verified"
    override val downloadsStatusFailed: String = "Failed"
    override val downloadsProgressLabel: String = "Progress"
    override val downloadsVerified: String = "Content verified"
    override val downloadsNotVerified: String = "Not verified yet"
    override val downloadsSpeedLabel: (String) -> String = { speed -> "Speed: $speed" }
    override val downloadsSourcePeerLabel: (String) -> String = { peer -> "Serving peer: $peer" }
    override val downloadsPausedNote: String = "Transfer controls are not active in this preview."
    override val downloadsDelete: String = "Delete download"
    override val downloadsDeleteDialogTitle: String = "Delete this demo download?"
    override val downloadsDeleteDialogBody: String =
        "Deleting a download removes the local copy only. It does not affect other peers' copies or the " +
            "publication record. In this preview, no file is deleted."
    override val downloadsDeleteDialogConfirm: String = "Delete (demo)"
    override val downloadsDeletedDone: String = "Demo only — no file was deleted."
    override val downloadsEmptyTitle: String = "No stored transfers"
    override val downloadsEmptyBody: String =
        "Nothing is downloading and no incomplete transfer is stored on this device. A transfer needs a " +
            "connected peer that serves the content."
    override val downloadsRestore: String = "Restore demo downloads"
    override val downloadsCompleteNote: String =
        "Completed downloads remain in the library until you delete or export them."
    override val downloadsVerifyingNote: String =
        "Verifying chunks — completion is not claimed until every chunk proof passes."
    override val downloadsFailedNote: String =
        "The source disappeared. Retrying a transfer is not active in this preview."

    override val downloadsPausedSection: String = "Paused transfers"
    override val downloadsStoppedSection: String = "Stopped transfers"
    override val downloadsStatePending: String = "Waiting for a source"
    override val downloadsStateDownloading: String = "Downloading"
    override val downloadsStatePaused: String = "Paused"
    override val downloadsStateFailed: String = "Failed"
    override val downloadsStateCancelled: String = "Cancelled"
    override val downloadsStateCompleted: String = "Complete — verified"
    override val downloadsActionPause: String = "Pause"
    override val downloadsActionResume: String = "Resume"
    override val downloadsActionCancel: String = "Stop"
    override val downloadsActionRemove: String = "Remove"
    override val downloadsBusy: String = "Working…"
    override val downloadsBytesProgress: (String, String) -> String = { verified, total ->
        "$verified of $total verified"
    }
    override val downloadsPercent: (Int) -> String = { percent -> "$percent%" }
    override val downloadsLastError: (String) -> String = { code -> "Last error: $code" }
    override val downloadsSafetyWarning: (String) -> String = { message -> "Safety: $message" }
    override val downloadsNetworkTitle: String = "Transfers need a connected source"
    override val downloadsNetworkBody: String =
        "A transfer needs a connected peer that serves the content. Rows below are read from the core " +
            "and stay on this device until a source completes."
    override val downloadsUnavailableTitle: String = "Downloads are unavailable"
    override val downloadsUnavailableBody: String =
        "The core is not running, so stored transfers cannot be read."
    override val downloadsLoadingTitle: String = "Reading stored transfers"
    override val downloadsLoadingBody: String = "The core is returning its download rows."
    override val downloadsErrorTitle: String = "Could not read downloads"
    override val downloadsErrorBody: String =
        "The core did not return its download rows. Nothing was changed; try again."
    override val downloadsRetry: String = "Try again"
    override val downloadsCancelDialogTitle: String = "Stop this transfer?"
    override val downloadsCancelDialogBody: String =
        "Stopping deletes the verified partial bytes, so the download would start again from the " +
            "beginning. Nothing on other peers or in the publication record is changed."
    override val downloadsCancelDialogConfirm: String = "Stop transfer"
    override val downloadsRemoveDialogTitle: String = "Remove this transfer?"
    override val downloadsRemoveDialogBody: String =
        "Removes the stored row and any partial bytes from this device. Publications, completed " +
            "library files, and other peers are not changed."
    override val downloadsRemoveDialogConfirm: String = "Remove"
    override val downloadsCommandFailed: String = "The download command was not accepted."
    override val downloadsOpenByIdTitle: String = "Open a shared file"
    override val downloadsOpenByIdBody: String =
        "Paste a publication ID to look its record up on the network. Search can also surface records from " +
            "optional index providers when a peer is online; this manual lookup is the fallback when you already " +
            "have the ID."
    override val downloadsOpenByIdLabel: String = "Publication ID"
    override val downloadsOpenByIdAction: String = "Open"
    override val downloadsOpenByIdHint: String = "64-character hexadecimal ID"

    override val hostedTitle: String = "Hosted files"
    override val hostedSubtitle: String =
        "Hosting is an explicit choice. A replica serves the original signed record and never becomes the uploader."
    override val hostedDemoNotice: String = "Demo replicas. Nothing is being served to peers."
    override val hostedHowTitle: String = "Hosting is an explicit choice"
    override val hostedHowBody: String =
        "Ember never silently seeds content. Downloading a file does not create a hosting obligation. " +
            "A replica keeps the original uploader's attribution."
    override val hostedStatusVerified: String = "Verified replica"
    override val hostedStatusVerifying: String = "Verifying copy"
    override val hostedStatusPaused: String = "Hosting paused"
    override val hostedStatusFailed: String = "Verification failed"
    override val hostedOriginalUploader: String = "Original uploader"
    override val hostedPublication: (String) -> String = { value -> "Publication: $value" }
    override val hostedStorageUse: (String) -> String = { value -> "Storage use: $value" }
    override val hostedServing: String = "Serving to peers"
    override val hostedNotServing: String = "Not serving"
    override val hostedLastSeen: (String) -> String = { value -> "Last served: $value" }
    override val hostedYouHost: String = "You host this replica"
    override val hostedPeers: (Int) -> String = { count -> "Peers served (demo): $count" }
    override val hostedLastVerified: (String) -> String = { value -> "Last verified: $value" }
    override val hostedNotVerified: String = "Not verified yet"
    override val hostedFailedNote: String =
        "Verification failed. This replica is not advertised or served."
    override val hostedPause: String = "Pause hosting (demo)"
    override val hostedResume: String = "Resume hosting (demo)"
    override val hostedPausedDone: String = "Demo only — hosting was paused in this preview."
    override val hostedResumedDone: String = "Demo only — hosting was resumed in this preview."
    override val hostedRemove: String = "Stop hosting"
    override val hostedRemoveDialogTitle: String = "Stop hosting this demo replica?"
    override val hostedRemoveDialogBody: String =
        "This removes your replica and stops serving it. It does not change the original uploader's record " +
            "or copies held by other peers. In this preview, nothing is changed."
    override val hostedRemoveDialogConfirm: String = "Stop hosting (demo)"
    override val hostedRemovedDone: String = "Demo only — hosting was not changed."
    override val hostedEmptyTitle: String = "No demo hosted files"
    override val hostedEmptyBody: String =
        "Hosting actions are simulated. Restore the sample list to keep exploring."
    override val hostedRestore: String = "Restore demo hosted files"

    override val hostingNetworkTitle: String = "Hosting is local until a peer connects"
    override val hostingNetworkBody: String =
        "The core verifies and stores a hosted copy on this device. A replica is announced and served " +
            "only while this node is online and has a connected peer."
    override val hostingPolicyTitle: String = "Hosting limits"
    override val hostingPolicyAllowed: String = "Serving allowed by policy"
    override val hostingPolicyBlocked: String = "Serving blocked by policy"
    override val hostingBlockedMetered: String =
        "The current network is metered and metered hosting is not allowed."
    override val hostingBlockedBattery: String =
        "The reported battery level is below the configured minimum."
    override val hostingBlockedOther: String =
        "The core refused to serve for a reason this build does not recognise."
    override val hostingUploadLabel: String = "Upload limit"
    override val hostingUploadUnlimited: String = "Unlimited"
    override val hostingUploadOne: String = "1 MiB/s"
    override val hostingUploadFive: String = "5 MiB/s"
    override val hostingUploadTen: String = "10 MiB/s"
    override val hostingUploadCustom: (String) -> String = { value -> "Current: $value" }
    override val hostingMeteredLabel: String = "Allow hosting on metered networks"
    override val hostingMeteredAllow: String = "Allow"
    override val hostingMeteredDeny: String = "Do not allow"
    override val hostingMeteredNote: String =
        "Metered hosting stays off by default. This build does not detect the network type, " +
            "so the block cannot trigger yet."
    override val hostingBatteryLabel: String = "Minimum battery level"
    override val hostingBatteryOff: String = "Off"
    override val hostingBatteryTwenty: String = "20%"
    override val hostingBatteryFifty: String = "50%"
    override val hostingBatteryNote: String =
        "The limit is stored, but this build does not report a battery level, so the battery gate cannot trigger yet."
    override val hostingUsageTitle: String = "Hosted storage"
    override val hostingUsageCounts: (Int, Int, Int) -> String = { active, paused, failed ->
        "$active active, $paused paused, $failed failed"
    }
    override val hostingUsageStorage: (String) -> String = { value -> "Verified bytes held: $value" }
    override val hostingSectionActive: String = "Active replicas"
    override val hostingSectionPaused: String = "Paused replicas"
    override val hostingSectionFailed: String = "Replicas needing attention"
    override val hostingStateAnnounced: String = "Announced"
    override val hostingStateReady: String = "Verified, not announced"
    override val hostingStatePaused: String = "Paused"
    override val hostingStateFailed: String = "Verification failed"
    override val hostingStateRemoved: String = "Removed"
    override val hostingUnannouncedNote: String =
        "The local copy is verified. No peer is connected, so nothing has been told about it yet."
    override val hostingVerifiedSize: (String) -> String = { value -> "Verified size: $value" }
    override val hostingLastError: (String) -> String = { code -> "Last error: $code" }
    override val hostingActionPause: String = "Pause"
    override val hostingActionResume: String = "Resume"
    override val hostingActionVerify: String = "Verify again"
    override val hostingActionRemove: String = "Stop hosting"
    override val hostingBusy: String = "Working…"
    override val hostingCommandFailed: String = "The hosting command was not accepted."
    override val hostingRemoveDialogTitle: String = "Stop hosting this replica?"
    override val hostingRemoveDialogBody: String =
        "This removes your hosting reference and stops serving the copy. The original signed record and " +
            "copies held by other peers are not changed."
    override val hostingRemoveDialogConfirm: String = "Stop hosting"
    override val hostingEmptyTitle: String = "Nothing is hosted yet"
    override val hostingEmptyBody: String =
        "Hosting is always an explicit choice. Pick a published file below to verify and host it on this device."
    override val hostingUnavailableTitle: String = "Hosting is unavailable"
    override val hostingUnavailableBody: String =
        "The core is not running, so hosting state cannot be read or changed."
    override val hostingLoadingTitle: String = "Reading hosted replicas"
    override val hostingLoadingBody: String = "The core is returning its replica rows and hosting limits."
    override val hostingErrorTitle: String = "Could not read hosting state"
    override val hostingErrorBody: String =
        "The core did not return its replica rows. Nothing was changed; try again."
    override val hostingRetry: String = "Try again"
    override val hostingHostSectionTitle: String = "Available to host"
    override val hostingHostSectionBody: String =
        "These published files still exist on this device and are not hosted yet. Hosting verifies the complete " +
            "local copy before the row becomes active."
    override val hostingHostAction: String = "Host"
    override val hostingHostDialogTitle: String = "Host this published file?"
    override val hostingHostDialogBody: String =
        "The core verifies the complete local file and manifest, then stores a hosting replica. The " +
            "replica is announced only while a peer is connected."
    override val hostingHostDialogConfirm: String = "Verify and host"
    override val hostingAllHosted: String =
        "Every published file on this device is already hosted."
    override val hostingNoPublications: String =
        "No published files are stored on this device yet. Publish a file first to make it available for hosting."
    override val hostingContentId: (String) -> String = { value -> "Content: $value" }

    override val settingsTitle: String = "Settings"
    override val settingsSubtitle: String =
        "Appearance and network entry points are live on this device. Identity backup, storage quota, " +
            "and bandwidth limits are not available yet."
    override val settingsAppearance: String = "Appearance"
    override val settingsTheme: String = "Theme"
    override val settingsThemeSystem: String = "System"
    override val settingsThemeLight: String = "Light"
    override val settingsThemeDark: String = "Dark"
    override val settingsThemeSaved: String = "Your theme choice is saved on this device."
    override val settingsIdentity: String = "Identity"
    override val settingsBackupTitle: String = "Identity backup and restore"
    override val settingsBackupBody: String =
        "Not available yet. Losing your key will mean losing your identity; there is no central recovery."
    override val settingsStorage: String = "Storage"
    override val settingsStorageTitle: String = "Demo library usage"
    override val settingsStorageValue: String = "1.8 GB of 10 GB (sample)"
    override val settingsStorageBody: String =
        "Quota enforcement and cleanup arrive with the local store."
    override val settingsBandwidth: String = "Bandwidth"
    override val settingsDownloadLimit: String = "Download limit"
    override val settingsUploadLimit: String = "Hosting limit"
    override val settingsDownloadLimitValue: String = "8 Mbps (demo)"
    override val settingsUploadLimitValue: String = "2 Mbps (demo)"
    override val settingsBandwidthBody: String = "Limits are placeholders in this preview."
    override val settingsNetwork: String = "Network"
    override val settingsBootstrapPeers: String = "Bootstrap peers"
    override val settingsBootstrapValue: (Int) -> String = { count -> "$count configured" }
    override val settingsBootstrapBody: String =
        "Bootstrap peers are entry points, not identity or content authorities. Add one on the Network " +
            "screen to find peers."
    override val settingsRelays: String = "Community relays"
    override val settingsRelayValue: (Int) -> String = { count -> "$count configured" }
    override val settingsNetworkState: String = "Core state"
    override val settingsLanguage: String = "Language"
    override val settingsLanguageValue: String = "English (United States)"
    override val settingsLanguageBody: String = "Language selection is not active in this preview."
    override val settingsDiagnostics: String = "Diagnostics and privacy"
    override val settingsDiagnosticsExport: String = "Export redacted diagnostics"
    override val settingsDiagnosticsBody: String =
        "Diagnostics export arrives in a later stage. A redacted bundle will never include keys, " +
            "passphrases, or local paths."
    override val settingsCoreStatus: String = "Core"
    override val settingsCoreProtocol: String = "Protocol"
    override val settingsCoreDetail: String = "Detail"
    override val settingsIdentityStatus: String = "Identity"
    override val settingsIdentityId: String = "Identity ID"
    override val identityStatusAbsent: String = "Not created"
    override val identityStatusLocked: String = "Locked"
    override val identityStatusReady: String = "Ready"
    override val identityStatusUnavailable: String = "Unavailable"
    override val coreStatusReady: String = "Ready"
    override val coreStatusStarting: String = "Starting"
    override val coreStatusDegraded: String = "Degraded"
    override val coreStatusStopped: String = "Stopped"
    override val coreStatusUnavailable: String = "Unavailable"
    override val settingsPrivacyTitle: String = "Privacy"
    override val settingsPrivacyBody: String =
        "No telemetry is enabled by default. Demo settings and sample data stay on this device."
    override val settingsAbout: String = "About"
    override val settingsAboutVersion: String = "Ember 0.1.0"
    override val settingsAboutBuild: String =
        "Prototype UI - identity and core are real; other screens show sample data"
    override val settingsLicenses: String = "Open-source licenses"
    override val settingsLicensesBody: String =
        "License inventory is documented in the repository."
    override val settingsPreviewTools: String = "Preview tools"
    override val settingsPreviewToolsBody: String =
        "Open the onboarding screens or inspect data states. Identity setup is real; no network action is performed."
    override val settingsPreviewWelcome: String = "View welcome screen"
    override val settingsPreviewIdentity: String = "View identity setup"
    override val settingsPreviewStates: String =
        "The Preview state bar on data-driven screens switches between ready, loading, empty, offline, and error."

    override val networkTitle: String = "Network status"
    override val networkSubtitle: String =
        "Global connectivity is separate from any file's availability."
    override val networkDemoNotice: String =
        "Simulated network status. No peer connection exists."
    override val networkStateLabel: String = "Global state"
    override val networkNodeState: String = "Node state"
    override val networkOffline: String = "Offline"
    override val networkConnecting: String = "Connecting"
    override val networkOnline: String = "Online"
    override val networkDegraded: String = "Degraded"
    override val networkListening: String = "Listening"
    override val networkOfflineBody: String =
        "No usable network path exists. Local data is still usable."
    override val networkConnectingBody: String =
        "Attempting to reach bootstrap peers. No content is available yet."
    override val networkOnlineBody: String =
        "At least one usable path exists. This does not mean any specific file is available."
    override val networkDegradedBody: String =
        "This node is listening but no peer is connected. Add a bootstrap peer or relay, or check the " +
            "configured ones."
    override val networkPeerCount: String = "Connected peers"
    override val networkPeers: (Int) -> String = { count -> "$count peers (demo)" }
    override val networkBootstrapTitle: String = "Bootstrap paths"
    override val networkBootstrapBody: String =
        "Bootstrap peers are entry points, not identity or content authorities."
    override val networkPathConnected: String = "Connected"
    override val networkPathConnecting: String = "Connecting"
    override val networkPathUnreachable: String = "Unreachable"
    override val networkRecentErrors: String = "Recent errors"
    override val networkRecentErrorsBody: String =
        "Errors are redacted. No raw stack traces, secrets, or local paths are shown."
    override val networkNoErrors: String = "No recent demo errors."
    override val networkErrorNoUsablePath: String = "No usable network path was found."
    override val networkErrorBootstrapUnreachable: String = "A bootstrap path was unreachable."
    override val networkErrorPeerTimeout: String = "A peer connection timed out."
    override val networkDiagnosticsTitle: String = "Diagnostics"
    override val networkDiagnosticsBody: String =
        "A redacted diagnostics export will be available in a later stage."
    override val networkExport: String = "Export redacted diagnostics"
    override val networkExportUnavailable: String = "Not available in this preview"
    override val networkSeparateTitle: String = "Global state vs file availability"
    override val networkSeparateBody: String =
        "A file can be record-only while the node is online, or seen recently while the node is degraded. " +
            "Check both before expecting a download to work."
    override val networkPathTitle: String = "Path and NAT"
    override val networkPathBody: String =
        "The best available route to another peer. Relay fallback is tried only after a direct path fails."
    override val networkConnectivityDirect: String = "Direct"
    override val networkConnectivityRelay: String = "Relayed"
    override val networkConnectivityConnecting: String = "Connecting"
    override val networkConnectivityNoPeers: String = "No peers"
    override val networkConnectivityDisabled: String = "Disabled"
    override val networkNatLabel: String = "NAT reachability"
    override val networkNatPublic: String = "Public"
    override val networkNatPrivate: String = "Behind NAT"
    override val networkNatUnknown: String = "Unknown"
    override val networkNatDisabled: String = "Disabled"
    override val networkRelayFallbackOn: String = "Relay fallback on"
    override val networkRelayFallbackOff: String = "Relay fallback off"
    override val networkRelayTitle: String = "Community relays"
    override val networkRelayBody: String =
        "Optional relay nodes forward traffic when direct connections fail. Each circuit is bounded."
    override val networkRelayNoRelays: String = "No community relay is configured."
    override val networkRelayConfigured: String = "Configured"
    override val networkRelayConnected: String = "Connected"
    override val networkRelayReservations: String = "Reservations"
    override val networkRelayDataLimit: String = "Circuit data limit"
    override val networkRelayDurationLimit: String = "Circuit time limit"
    override val networkRelayLimitUnknown: String = "Not reported"
    override val networkDirectConnections: String = "Direct connections"
    override val networkRelayedConnections: String = "Relayed connections"
    override val networkFallbackAttempts: String = "Fallback attempts"
    override val networkFallbackSuccesses: String = "Fallback successes"
    override val networkHolePunchFailures: String = "Hole punch failures"
    override val networkErrorRelayUnavailable: String = "No community relay was reachable."
    override val networkErrorRelayReservation: String =
        "A relay reservation was refused or timed out."
    override val networkPreviewTitle: String = "Demo network state"
    override val networkPreviewBody: String =
        "Switch the simulated global state. This does not change a real network or file availability."
    override val networkDisabled: String = "Networking disabled"
    override val networkUnavailable: String = "Unavailable"
    override val networkStopping: String = "Stopping"
    override val networkUnknown: String = "Unknown"
    override val networkDisabledBody: String =
        "The core is not running its networking layer. Nothing is listening, dialing, or transferring."
    override val networkUnavailableBody: String = "No listener or usable path is available."
    override val networkStoppingBody: String = "The core is shutting down its networking layer."
    override val networkUnknownBody: String =
        "The core reported a state this build does not understand."
    override val networkDisabledTitle: String = "Networking is disabled by configuration"
    override val networkDisabledNotice: String =
        "The core is not running its networking layer. No listener is active, no bootstrap or relay " +
            "is contacted, and no peer can connect or transfer."
    override val networkCoreUnavailableTitle: String = "The core is not running"
    override val networkCoreUnavailableBody: String =
        "Network state cannot be read until the core starts."
    override val networkRefresh: String = "Refresh"
    override val networkRetry: String = "Retry"
    override val networkReadFailed: String = "The core could not read its network state."
    override val networkCommandFailed: String = "The core refused that network change."
    override val networkCommandFailedTitle: String = "The network change was refused."
    override val networkEntryPointsReadOnly: String =
        "Entry points can be edited while the core is running its networking layer. The core refuses " +
            "topology changes while networking is off."
    override val networkAddressRequired: String = "Enter a multiaddr before adding an entry."
    override val networkPeerId: String = "Peer ID"
    override val networkTransports: String = "Transports"
    override val networkListenAddresses: String = "Listening on"
    override val networkConfirmedAddresses: String = "Confirmed addresses"
    override val networkObservedAddresses: String = "Observed addresses"
    override val networkConnectionCount: String = "Connections"
    override val networkBootstrapConnected: String = "Connected entry points"
    override val networkBootstrapEmpty: String =
        "No bootstrap entry is configured. Without one this node only accepts inbound connections."
    override val networkBootstrapAddHint: String =
        "Add a multiaddr such as /ip4/203.0.113.10/udp/4001/quic-v1/p2p/12D3KooW..."
    override val networkRelayAddHint: String =
        "Add the relay's multiaddr. Each circuit is bounded by the relay's data and time limits."
    override val networkAdd: String = "Add"
    override val networkRemove: String = "Remove"
    override val networkPeersTitle: String = "Observed peers"
    override val networkPeersBody: String =
        "Peers this process authenticated. The list stays empty until a peer connects."
    override val networkPeersEmpty: String = "No peer has connected."
    override val networkLoadMorePeers: String = "Load more peers"
    override val networkPeerReconnect: String = "Reconnect"
    override val networkPeerTotal: (Int) -> String = { count -> "$count observed" }
    override val networkDhtTitle: String = "Discovery (DHT)"
    override val networkDhtBody: String =
        "Kademlia counters from this process. They describe observed routing state, not record availability."
    override val networkDhtMode: String = "Mode"
    override val networkDhtRoutingPeers: String = "Routing peers"
    override val networkDhtBootstrapped: String = "Bootstrapped"
    override val networkDialAttempts: String = "Dial attempts"
    override val networkDialFailures: String = "Dial failures"
    override val networkRequestsServed: String = "Checks served"
    override val networkRequestsRejected: String = "Checks rejected"
    override val networkDirectUpgrades: String = "Direct upgrades"
    override val networkRelayServerTitle: String = "Relay server"
    override val networkRelayServerBody: String =
        "This node advertises relay service. Counters are bounded by the limits below."
    override val networkRelayServerReservations: String = "Reservations served"
    override val networkRelayServerCircuits: String = "Circuits served"
    override val networkLastPath: String = "Last path"
    override val networkLastError: String = "Last error"
    override val networkPeerConnectionCount: String = "Connections"
    override val networkPeerLastSeen: String = "Last seen"
    override val networkPeerRtt: String = "Round trip"
    override val networkPeerProtocols: String = "Protocols"
}

/** Composition-local string provider for future locale overrides. */
public val LocalNexusStrings: androidx.compose.runtime.ProvidableCompositionLocal<NexusStrings> =
    staticCompositionLocalOf { EnglishNexusStrings }
