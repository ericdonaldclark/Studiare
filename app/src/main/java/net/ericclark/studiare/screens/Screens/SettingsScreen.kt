package net.ericclark.studiare.screens.Screens

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.android.gms.auth.api.identity.AuthorizationResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import net.ericclark.studiare.screens.UI_Components.KeyboardFocusRingScope
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.directionalFormKeyboardNav
import net.ericclark.studiare.screens.UI_Components.singleLineKeyboardField
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import net.ericclark.studiare.*
import net.ericclark.studiare.components.explanationStringRes
import net.ericclark.studiare.components.DriveBackupClient
import net.ericclark.studiare.components.ScheduledBackupWorker
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.R
import net.ericclark.studiare.highlightFlash
import net.ericclark.studiare.components.speech.WhisperModelSize
import net.ericclark.studiare.components.TagChip
import net.ericclark.studiare.components.TagCleanupDialog
import net.ericclark.studiare.components.TagEditorDialog
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.*
import net.ericclark.studiare.screens.Dialogs.AdvancedDeckEditorDialog
import net.ericclark.studiare.screens.Dialogs.AnkiFieldMappingDialog
import net.ericclark.studiare.screens.Dialogs.BulkCardSelectionDialog
import net.ericclark.studiare.screens.Dialogs.CustomThemeDialog
import net.ericclark.studiare.screens.Dialogs.ExportDecksDialog
import net.ericclark.studiare.screens.Dialogs.SavedPreferencesDialog
import net.ericclark.studiare.screens.Dialogs.TextNormalizationDialog
import net.ericclark.studiare.screens.UI_Components.ConnectedButtonGroup
import net.ericclark.studiare.screens.UI_Components.ExpressiveDropdownMenuField
import net.ericclark.studiare.screens.UI_Components.InfoCardGroup
import net.ericclark.studiare.screens.UI_Components.KeyboardShortcutSettingsContent
import net.ericclark.studiare.screens.UI_Components.ModeDefaultsSettingsContent
import net.ericclark.studiare.screens.UI_Components.DeckOptionsCategoryContent
import net.ericclark.studiare.screens.UI_Components.NotificationPermissionRow
import net.ericclark.studiare.screens.UI_Components.SettingSwitchItem
import net.ericclark.studiare.screens.UI_Components.SettingsCategoryRow
import net.ericclark.studiare.screens.UI_Components.SettingsInfoRow
import net.ericclark.studiare.screens.UI_Components.SettingsSegmentedSetting
import net.ericclark.studiare.screens.UI_Components.VoiceLanguageRow
import net.ericclark.studiare.screens.UI_Components.StopwatchDisplayFrequencyDialog
import net.ericclark.studiare.screens.UI_Components.stopwatchDisplayFrequencySummaryText

internal data class SettingCategoryData(
    val id: String,
    val title: String,
    /** The names of this category's sections, in display order — [SettingsCategoryRow] (compact
     * mode's category list) joins as many as fit on one line, followed by "N More" for the rest. */
    val subtitle: List<String>,
    val content: @Composable () -> Unit
)

/** One row (Debug/Info/About/Help) inside the "App Tools & Info" category — metadata only, so
 * [SettingsScreen]'s own top app bar can show the open sub-category's title/back behavior the
 * same way it does for a top-level category, without needing its content composable. */
internal data class AppToolsSubCategory(
    val id: String,
    val title: String,
    val subtitle: String
)


@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SettingsScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard ==
        android.content.res.Configuration.KEYBOARD_QWERTY
    val forceShowKeyboardSettings by viewModel.forceShowKeyboardSettings.collectAsState()

    // --- State Collection ---
    val isUserAnonymous by viewModel.isUserAnonymous.collectAsState()
    val userEmail by viewModel.userEmail.collectAsState()
    val showConflictDialog by viewModel.showConflictDialog.collectAsState()
    val isSyncSetupPending by viewModel.isSyncSetupPending.collectAsState()

    // Collect Sync Preferences
    val syncDecksAndCards by viewModel.syncDecksAndCards.collectAsState()
    val syncReviewData by viewModel.syncReviewData.collectAsState()
    val syncSavedSessions by viewModel.syncSavedSessions.collectAsState()
    val syncOnlyOnWifi by viewModel.syncOnlyOnWifi.collectAsState()

    // --- Sync Trackers ---
    val isSyncing by viewModel.isSyncing.collectAsState()
    val hasPendingChanges by viewModel.hasPendingChanges.collectAsState()

    // --- Info Stats ---
    val totalDecks by viewModel.totalDecks.collectAsState()
    val totalSets by viewModel.totalSets.collectAsState()
    val totalCards by viewModel.totalCards.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.checkPendingChanges()
    }

    // Customization States
    val themeMode by viewModel.themeMode.collectAsState()
    val customColors by viewModel.customThemeColors.collectAsState()
    val spacingMode by viewModel.spacingMode.collectAsState()
    val storedDeckSetsDisplayMode by viewModel.deckSetsDisplayMode.collectAsState()
    val deckSetsDisplayMode = DeckSetsDisplayMode.resolve(storedDeckSetsDisplayMode, windowWidthSizeClass, windowHeightSizeClass)
    val storedTreeLargeScreenLayout by viewModel.treeLargeScreenLayout.collectAsState()
    val treeLargeScreenLayout = DeckSetsDisplayMode.resolveTreeDirection(storedTreeLargeScreenLayout, windowWidthSizeClass, windowHeightSizeClass)
    val reduceMotion by viewModel.reduceMotion.collectAsState()
    val disableCardFlipAnimations by viewModel.disableCardFlipAnimations.collectAsState()
    val alwaysOpenBulkEditor by viewModel.alwaysOpenBulkEditor.collectAsState()
    val isDebug by viewModel.isDebug.collectAsState()
    val showSizeOverlay by viewModel.showSizeOverlay.collectAsState()

    // Map Spacing Mode to Dimensions
    val dimensions = LocalStudiareDimensions.current

    val lastExportTimestamp by viewModel.lastExportTimestamp.collectAsState()
    val lastImportTimestamp by viewModel.lastImportTimestamp.collectAsState()

    val tags by viewModel.tags.collectAsState()
    val showTagEditorState = remember { mutableStateOf(false) }
    var showTagEditor by showTagEditorState
    val tagToEditState = remember { mutableStateOf<TagDefinition?>(null) }
    var tagToEdit by tagToEditState
    val tagToCleanupState = remember { mutableStateOf<TagDefinition?>(null) }
    var tagToCleanup by tagToCleanupState

    val templateSets by viewModel.templateSets.collectAsState()
    val allDecksForTemplates by viewModel.allDecks.observeAsState(emptyList())
    val templateToEditState = remember { mutableStateOf<TemplateSet?>(null) }
    var templateToEdit by templateToEditState
    val showTemplateEditorState = remember { mutableStateOf(false) }
    var showTemplateEditor by showTemplateEditorState
    val templateToApplyState = remember { mutableStateOf<TemplateSet?>(null) }
    var templateToApply by templateToApplyState
    val templateToDeleteState = remember { mutableStateOf<TemplateSet?>(null) }
    var templateToDelete by templateToDeleteState

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    val isBackendConnected by viewModel.isBackendConnected.collectAsState()
    val backendProjectId by viewModel.backendProjectId.collectAsState()

    // BYOB Loading State
    var isImportingJson by remember { mutableStateOf(false) }

    val jsonPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            isImportingJson = true
            viewModel.importBackendConfig(context, it)
        }
    }

    // Clear JSON loading state on connection or timeout if error
    LaunchedEffect(isBackendConnected) {
        if (isBackendConnected) isImportingJson = false
    }
    LaunchedEffect(isImportingJson) {
        if (isImportingJson) {
            kotlinx.coroutines.delay(3000)
            isImportingJson = false
        }
    }

    // Observables for Language Management
    val detectedLanguages = viewModel.getUniqueDeckLanguages()
    val downloadedLanguages by viewModel.downloadedHdLanguages.collectAsState()

    // Observables for Whisper speech-recognition model management
    val whisperModelSizeId by viewModel.whisperModelSize.collectAsState()
    val currentWhisperSize = remember(whisperModelSizeId) { WhisperModelSize.fromId(whisperModelSizeId) }
    // Held as MutableState (not just `var x by remember {...}`) so the Audio & Voice category's own
    // extracted composable (see AudioVoiceCategoryContent) and the confirmation dialogs below, which
    // stay here since they're not category-specific UI, can share the same state objects.
    val whisperSizeToDownloadState = remember { mutableStateOf<WhisperModelSize?>(null) }
    var whisperSizeToDownload by whisperSizeToDownloadState
    val whisperSizeToDeleteState = remember { mutableStateOf<WhisperModelSize?>(null) }
    var whisperSizeToDelete by whisperSizeToDeleteState
    val downloadingWhisperSizeState = remember { mutableStateOf<WhisperModelSize?>(null) }
    var downloadingWhisperSize by downloadingWhisperSizeState
    val whisperDownloadProgressState = remember { mutableFloatStateOf(0f) }
    var whisperDownloadProgress by whisperDownloadProgressState
    val whisperDownloadJobState = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var whisperDownloadJob by whisperDownloadJobState

    // Dialog States
    var showCustomThemeDialog by remember { mutableStateOf(false) }

    // Dialog States for Language Management
    val languageToDownloadState = remember { mutableStateOf<String?>(null) }
    var languageToDownload by languageToDownloadState
    val languageToDeleteState = remember { mutableStateOf<String?>(null) }
    var languageToDelete by languageToDeleteState
    val showDownloadAllConfirmState = remember { mutableStateOf(false) }
    var showDownloadAllConfirm by showDownloadAllConfirmState
    val showDeleteAllConfirmState = remember { mutableStateOf(false) }
    var showDeleteAllConfirm by showDeleteAllConfirmState
    var showWipeLocalConfirm by rememberSaveable { mutableStateOf(false) }
    var showWipeCloudConfirm by rememberSaveable { mutableStateOf(false) }
    val showFieldMapperState = rememberSaveable { mutableStateOf(false) }
    var showFieldMapper by showFieldMapperState

    // --- Dialogs (Conflict, Delete, Tags, Langs) ---
    if (showConflictDialog) {
        AnimatedDialog(onDismissRequest = { /* Prevent dismissing without choice */ }, dismissOnScrimClick = false) {
            Surface(
                modifier = Modifier.dialogKeyboardNav(onDismiss = null),
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 560.dp)) {
                    Text(getText(R.string.sync_conflict), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    Text(getText(R.string.sync_conflict_desc), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(dimensions.spacingLarge))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { viewModel.resolveConflict(ConflictResolutionStrategy.MERGE_KEEP_LOCAL) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                            Text(getText(R.string.merge_overwrite_cloud))
                        }
                        Button(onClick = { viewModel.resolveConflict(ConflictResolutionStrategy.MERGE_KEEP_CLOUD) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                            Text(getText(R.string.merge_keep_cloud))
                        }
                        OutlinedButton(
                            onClick = { showWipeCloudConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                        ) {
                            Text(getText(R.string.use_local_wipe_cloud))
                        }
                        OutlinedButton(
                            onClick = { showWipeLocalConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                        ) {
                            Text(getText(R.string.use_cloud_wipe_local))
                        }
                    }
                }
            }
        }
    }

    if (showFieldMapper) {
        AnkiFieldMappingDialog(
            ankiFields = listOf(
                Pair("State", MediaType.PLAIN_TEXT), Pair("Capital", MediaType.PLAIN_TEXT), Pair("StateSnd", MediaType.AUDIO), Pair("CapitalSnd", MediaType.AUDIO), Pair("Map", MediaType.IMAGE),
                Pair("Postal", MediaType.PLAIN_TEXT)),
            originalAnkiName = "Test",
            onDismiss = { showFieldMapper = false },
            onSaveMapping = { configs ->
                configs.forEach { config ->
                    android.util.Log.d("AnkiMapper", "Deck: ${config.deckName}")
                    config.mapping.forEach { (dest, items) ->
                        android.util.Log.d("AnkiMapper", "  $dest -> ${items.map { it.text }}")
                    }
                }
            }
        )
    }

    if (showCustomThemeDialog) {
        CustomThemeDialog(
            initialColors = customColors,
            isCustomThemeActive = themeMode == ThemeMode.CUSTOM,
            onDismiss = { showCustomThemeDialog = false },
            onSave = { p, s, t, b ->
                viewModel.setCustomThemeColors(p, s, t, b)
                showCustomThemeDialog = false
            }
        )
    }

    if (showTagEditor) {
        TagEditorDialog(
            tag = tagToEdit,
            existingTags = tags,
            onDismiss = { showTagEditor = false; tagToEdit = null },
            onSave = { name, color ->
                if (tagToEdit == null) {
                    val newTag = TagDefinition(name = name, color = color)
                    viewModel.saveTagDefinition(newTag)
                } else {
                    val updatedTag = tagToEdit!!.copy(name = name, color = color)
                    viewModel.renameTag(updatedTag, tagToEdit!!.name)
                }
                showTagEditor = false; tagToEdit = null
            }
        )
    }

    if (tagToCleanup != null) {
        val tag = tagToCleanup!!
        BulkCardSelectionDialog(
            titlePrefix = getText(R.string.bulk_edit_tag_title_prefix),
            subtitleContent = { TagChip(text = tag.name, colorHex = tag.color) },
            decks = allDecksForTemplates,
            initialMatch = { card -> tag.name in card.tags },
            onDismiss = { tagToCleanup = null },
            onApply = { toAdd, toRemove ->
                viewModel.applyTagChangesToCards(tag.name, toAdd, toRemove) { snapshot ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.card_changes_applied),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreCardsSnapshot(snapshot)
                        }
                    }
                }
                tagToCleanup = null
            }
        )
    }

    if (showTemplateEditor) {
        val editing = templateToEdit
        AdvancedDeckEditorDialog(
            frontTemplates = editing?.frontFields ?: emptyList(),
            backTemplates = editing?.backFields ?: emptyList(),
            onDismiss = { showTemplateEditor = false; templateToEdit = null },
            // Only reached via the bottom Save button (footerShowsApplyButtons = false below),
            // which already dismisses itself — nothing left for this screen to do with the
            // resolved id/fields.
            onSave = { _, _, _, _, _ -> },
            initialTemplateName = editing?.name ?: "",
            initialEditingTemplateId = editing?.id,
            savedTemplateSets = templateSets,
            onPersistTemplate = { id, name, front, back -> viewModel.upsertDeckTemplateSet(id, name, front, back) },
            onDeleteTemplateSet = { templateSet ->
                viewModel.deleteTemplateSet(templateSet) { deletedTemplate, affectedDecks ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.template_deleted),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedTemplateSet(deletedTemplate, affectedDecks)
                        }
                    }
                }
                if (editing?.id == templateSet.id) { showTemplateEditor = false; templateToEdit = null }
            },
            decksUsingTemplate = { templateId -> allDecksForTemplates.filter { it.deck.activeTemplateSetId == templateId }.map { it.deck.name } },
            footerShowsApplyButtons = false,
            onBackupData = { showBackupExport = true }
        )
    }

    templateToApply?.let { templateSet ->
        BulkCardSelectionDialog(
            titlePrefix = getText(R.string.bulk_edit_template_title_prefix),
            subtitleContent = { Text(templateSet.name, style = MaterialTheme.typography.titleMedium) },
            decks = allDecksForTemplates,
            initialMatch = { card -> cardHasAllTemplateFields(card, templateSet) },
            onDismiss = { templateToApply = null },
            onApply = { toAdd, toRemove ->
                viewModel.applyTemplateFieldChangesToCards(templateSet, toAdd, toRemove) { snapshot ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.card_changes_applied),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreCardsSnapshot(snapshot)
                        }
                    }
                }
                templateToApply = null
            }
        )
    }

    templateToDelete?.let { templateSet ->
        val usedByDecks = remember(templateSet.id, allDecksForTemplates) {
            allDecksForTemplates.filter { deck -> deck.cards.any { cardHasAllTemplateFields(it, templateSet) } }.map { it.deck.name }
        }
        ConfirmationDialog(
            title = getText(R.string.delete_template_question),
            text = stringResource(R.string.delete_template_confirm, templateSet.name) + "\n\n" + (
                if (usedByDecks.isEmpty()) getText(R.string.delete_template_not_in_use)
                else pluralStringResource(R.plurals.delete_template_in_use, usedByDecks.size, usedByDecks.size, usedByDecks.joinToString(", "))
            ),
            confirmButtonText = getText(R.string.delete),
            onConfirm = {
                viewModel.deleteTemplateSet(templateSet) { deletedTemplate, affectedDecks ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.template_deleted),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeletedTemplateSet(deletedTemplate, affectedDecks)
                        }
                    }
                }
                templateToDelete = null
            },
            onDismiss = { templateToDelete = null },
            onBackupData = { showBackupExport = true }
        )
    }

    if (languageToDownload != null) {
        ConfirmationDialog(
            title = getText(R.string.download_language_question),
            text = stringResource(R.string.download_language_confirm, Locale(languageToDownload!!).displayLanguage),
            confirmButtonText = getText(R.string.download),
            onConfirm = { viewModel.startHdLanguageDownload(context, listOf(languageToDownload!!)); languageToDownload = null },
            onDismiss = { languageToDownload = null }
        )
    }

    if (languageToDelete != null) {
        ConfirmationDialog(
            title = getText(R.string.delete_language_question),
            text = stringResource(R.string.delete_language_confirm, Locale(languageToDelete!!).displayLanguage),
            confirmButtonText = getText(R.string.delete),
            onConfirm = {
                val deletedLanguage = languageToDelete!!
                viewModel.deleteHdLanguage(context, deletedLanguage)
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = getText(context, R.string.language_model_deleted),
                        actionLabel = getText(context, R.string.redownload),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.startHdLanguageDownload(context, listOf(deletedLanguage))
                    }
                }
                languageToDelete = null
            },
            onDismiss = { languageToDelete = null },
            onBackupData = { showBackupExport = true }
        )
    }

    if (showDownloadAllConfirm) {
        val missingLanguages = detectedLanguages.filter { !downloadedLanguages.contains(it) }
        ConfirmationDialog(
            title = getText(R.string.download_all_question),
            text = stringResource(R.string.download_all_confirm, missingLanguages.size),
            confirmButtonText = getText(R.string.download_all),
            onConfirm = { viewModel.startHdLanguageDownload(context, missingLanguages); showDownloadAllConfirm = false },
            onDismiss = { showDownloadAllConfirm = false }
        )
    }

    if (showDeleteAllConfirm) {
        ConfirmationDialog(
            title = getText(R.string.delete_all_models_question),
            text = getText(R.string.delete_all_models_confirm),
            confirmButtonText = getText(R.string.delete_all),
            onConfirm = {
                val deletedLanguages = downloadedLanguages.toList()
                viewModel.deleteAllHdLanguages(context)
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = getText(context, R.string.all_language_models_deleted),
                        actionLabel = getText(context, R.string.redownload),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && deletedLanguages.isNotEmpty()) {
                        viewModel.startHdLanguageDownload(context, deletedLanguages)
                    }
                }
                showDeleteAllConfirm = false
            },
            onDismiss = { showDeleteAllConfirm = false },
            onBackupData = { showBackupExport = true }
        )
    }

    if (whisperSizeToDownload != null) {
        val targetSize = whisperSizeToDownload!!
        val replacing = currentWhisperSize
        val downloadFailedMessage = getText(R.string.download_failed)
        ConfirmationDialog(
            title = if (replacing != null) {
                stringResource(R.string.replace_whisper_model_question, replacing.asString(), targetSize.asString())
            } else {
                stringResource(R.string.download_whisper_model_question, targetSize.asString())
            },
            text = stringResource(R.string.download_size_format, stringResource(targetSize.descriptionResId), stringResource(targetSize.downloadSizeLabelResId)),
            confirmButtonText = getText(R.string.download),
            onConfirm = {
                whisperSizeToDownload = null
                downloadingWhisperSize = targetSize
                whisperDownloadProgress = 0f
                whisperDownloadJob = viewModel.startWhisperModelDownload(
                    size = targetSize,
                    onProgress = { progress -> whisperDownloadProgress = progress },
                    onComplete = { success ->
                        downloadingWhisperSize = null
                        whisperDownloadJob = null
                        if (!success) {
                            Toast.makeText(context, downloadFailedMessage, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            },
            onDismiss = { whisperSizeToDownload = null }
        )
    }

    if (whisperSizeToDelete != null) {
        val size = whisperSizeToDelete!!
        val downloadFailedMessage = getText(R.string.download_failed)
        ConfirmationDialog(
            title = stringResource(R.string.delete_whisper_model_question, size.asString()),
            text = getText(R.string.delete_whisper_model_confirm),
            confirmButtonText = getText(R.string.delete),
            onConfirm = {
                viewModel.deleteWhisperModel(size)
                whisperSizeToDelete = null
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = getText(context, R.string.whisper_model_deleted),
                        actionLabel = getText(context, R.string.redownload),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        downloadingWhisperSize = size
                        whisperDownloadProgress = 0f
                        whisperDownloadJob = viewModel.startWhisperModelDownload(
                            size = size,
                            onProgress = { progress -> whisperDownloadProgress = progress },
                            onComplete = { success ->
                                downloadingWhisperSize = null
                                whisperDownloadJob = null
                                if (!success) {
                                    Toast.makeText(context, downloadFailedMessage, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            },
            onDismiss = { whisperSizeToDelete = null },
            onBackupData = { showBackupExport = true }
        )
    }

    if (showWipeLocalConfirm) {
        ConfirmationDialog(
            title = getText(R.string.use_cloud_wipe_local),
            text = getText(R.string.action_cannot_be_undone),
            confirmButtonText = getText(R.string.confirm),
            onConfirm = {
                viewModel.resolveConflict(ConflictResolutionStrategy.USE_CLOUD_WIPE_LOCAL)
                showWipeLocalConfirm = false
            },
            onDismiss = { showWipeLocalConfirm = false },
            onBackupData = { showBackupExport = true }
        )
    }

    if (showWipeCloudConfirm) {
        ConfirmationDialog(
            title = getText(R.string.use_local_wipe_cloud),
            text = getText(R.string.action_cannot_be_undone),
            confirmButtonText = getText(R.string.confirm),
            onConfirm = {
                viewModel.resolveConflict(ConflictResolutionStrategy.USE_LOCAL_WIPE_CLOUD)
                showWipeCloudConfirm = false
            },
            onDismiss = { showWipeCloudConfirm = false },
            onBackupData = { showBackupExport = true }
        )
    }

    // --- Pre-compute variables for categories ---
    val downloadedCount = detectedLanguages.count { downloadedLanguages.contains(it) }

    val themeName = when(themeMode) {
        0 -> getText(context, R.string.light_mode)
        1 -> getText(context, R.string.dark_mode)
        2 -> getText(context, R.string.bw_mode)
        3 -> getText(context, R.string.custom)
        else -> getText(context, R.string.unknown_theme_mode)
    }

    val spacingName = when(spacingMode) {
        0 -> getText(context, R.string.compact_mode)
        1 -> getText(context, R.string.normal_mode)
        2 -> getText(context, R.string.comfortable_mode)
        else -> getText(context, R.string.unknown_theme_mode)
    }

    val fullVersionInfo = BuildConfig.VERSION_NAME
    val versionNum = fullVersionInfo.split("-")[0]
    val dateFormat = remember { SimpleDateFormat("MM/dd/yy, h:mm a", Locale.getDefault()) }
    val buildDateString = remember(viewModel.buildTime) { dateFormat.format(Date(viewModel.buildTime)) }

    // --- Info / About data ---
    val cardStats by viewModel.cardStats.collectAsState()
    val activeSessionCount = viewModel.allActiveSessions.collectAsState().value.size
    val collectionCount = viewModel.allCollectionsWithDecks.collectAsState().value.size
    val storageUsage by produceState(Pair(0L, 0L), totalCards, totalDecks) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val dbBytes = listOf("", "-wal", "-shm").sumOf { context.getDatabasePath("studiare_database$it").let { f -> if (f.exists()) f.length() else 0L } }
            val fileBytes = context.filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                    context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            Pair(dbBytes, fileBytes)
        }
    }

    // Hoisted (rather than local to AppToolsAndInfoCategoryContent) so the top app bar below can
    // show the open sub-category's own title/back behavior, the same way it does for a
    // top-level category.
    val openAppToolsSubCategoryId by viewModel.settingsOpenAppToolsSubCategoryId.collectAsState()
    val appToolsSubCategories = listOfNotNull(
        if (!isDebug) null else AppToolsSubCategory(
            id = "debug", title = getText(R.string.debug), subtitle = getText(R.string.developer_tools)
        ),
        AppToolsSubCategory(
            id = "info", title = getText(R.string.info), subtitle = getText(R.string.stats_for_nerds)
        ),
        AppToolsSubCategory(
            id = "about", title = getText(R.string.about), subtitle = stringResource(R.string.app_info)
        )
    )

    val density = androidx.compose.ui.platform.LocalDensity.current
    var settingsHostWidth by remember { mutableStateOf(0.dp) }

    // --- Data-Driven Category Definitions ---
    val categories = listOfNotNull(
        SettingCategoryData(
            id = "customization",
            title = getText(R.string.customization),
            subtitle = listOf(
                getText(R.string.theme), getText(R.string.spacing), getText(R.string.layout_header),
                getText(R.string.motion_header), getText(R.string.editor_header)
            ),
            content = {
                CustomizationCategoryContent(
                    viewModel = viewModel,
                    screenContentWidth = settingsHostWidth
                ) { showCustomThemeDialog = true }
            }
        ),
        if (hasHardwareKeyboard || forceShowKeyboardSettings) {
            SettingCategoryData(
                id = "keyboard",
                title = getText(R.string.keyboard_settings_title),
                subtitle = listOf(getText(R.string.keyboard_settings_subtitle)),
                content = { KeyboardShortcutSettingsContent(viewModel) }
            )
        } else null,
        SettingCategoryData(
            id = "mode_defaults",
            title = getText(R.string.mode_defaults_title),
            subtitle = listOf(getText(R.string.mode_defaults_subtitle)),
            content = { ModeDefaultsSettingsContent(viewModel, snackbarHostState) }
        ),
        SettingCategoryData(
            id = "backup",
            title = getText(R.string.backup_and_sync),
            subtitle = listOf(
                getText(R.string.media_storage_header), getText(R.string.cloud_sync_section_title), getText(R.string.automatic_backups)
            ),
            content = { BackupSyncCategoryContent(viewModel, isImportingJson, jsonPickerLauncher, snackbarHostState) }
        ),
        SettingCategoryData(
            id = "audio_voice",
            title = getText(R.string.audio_voice_category),
            subtitle = listOf(getText(R.string.audio_output), getText(R.string.speech_recognition_category)),
            content = {
                AudioVoiceCategoryContent(
                    viewModel = viewModel,
                    currentWhisperSize = currentWhisperSize,
                    whisperSizeToDownloadState = whisperSizeToDownloadState,
                    whisperSizeToDeleteState = whisperSizeToDeleteState,
                    downloadingWhisperSizeState = downloadingWhisperSizeState,
                    whisperDownloadProgressState = whisperDownloadProgressState,
                    whisperDownloadJobState = whisperDownloadJobState,
                    languageToDownloadState = languageToDownloadState,
                    languageToDeleteState = languageToDeleteState,
                    showDownloadAllConfirmState = showDownloadAllConfirmState,
                    showDeleteAllConfirmState = showDeleteAllConfirmState
                )
            }
        ),
        SettingCategoryData(
            id = "deck_options",
            title = getText(R.string.deck_options_title),
            subtitle = listOf(
                getText(R.string.sort_card_order), getText(R.string.default_prompt_side),
                getText(R.string.language_set), getText(R.string.case_normalization)
            ),
            content = { DeckOptionsCategoryContent(viewModel, snackbarHostState) }
        ),
        SettingCategoryData(
            id = "tags",
            title = getText(R.string.tags_and_templates),
            subtitle = listOf(getText(R.string.tags_section_title), getText(R.string.templates_section_title)),
            content = {
                TagsCategoryContent(
                    viewModel, tags, tagToEditState, tagToCleanupState, showTagEditorState,
                    templateSets, allDecksForTemplates,
                    templateToEditState, showTemplateEditorState,
                    templateToApplyState, templateToDeleteState
                )
            }
        ),
        SettingCategoryData(
            id = "help",
            title = getText(R.string.help),
            subtitle = listOf(
                getText(R.string.studiare_guide_title),
                getText(R.string.import_sample_deck),
                getText(R.string.reset_in_app_tips)
            ),
            content = { HelpCategoryContent(viewModel) }
        ),
        SettingCategoryData(
            id = "app_tools_info",
            title = getText(R.string.app_tools_and_info),
            subtitle = appToolsSubCategories.map { it.title },
            content = {
                AppToolsAndInfoCategoryContent(
                    viewModel = viewModel,
                    navController = navController,
                    subCategories = appToolsSubCategories,
                    openSubCategoryId = openAppToolsSubCategoryId,
                    onOpenSubCategory = { viewModel.setSettingsOpenAppToolsSubCategoryId(it) },
                    snackbarHostState = snackbarHostState,
                    showFieldMapperState = showFieldMapperState,
                    tagCount = tags.size,
                    totalDecks = totalDecks,
                    totalSets = totalSets,
                    totalCards = totalCards,
                    collectionCount = collectionCount,
                    activeSessionCount = activeSessionCount,
                    cardStats = cardStats,
                    storageUsage = storageUsage,
                    versionNum = versionNum,
                    buildDateString = buildDateString,
                    lastExportTimestamp = lastExportTimestamp,
                    lastImportTimestamp = lastImportTimestamp,
                    onBackupData = { showBackupExport = true }
                )
            }
        )
    )

    // Phone: the list opens one category at a time on its own page (like Android Settings).
    // Wide: the nav rail always has one category selected, shown alone in the content pane —
    // composing only that one category instead of every category at once (and never a scrolling
    // list of them) is what keeps the wide layout's first paint cheap.
    val openCategoryId by viewModel.settingsOpenCategoryId.collectAsState()
    val selectedWideCategoryIndex by viewModel.settingsSelectedWideCategoryIndex.collectAsState()
    val isWideLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val openCategory = if (isWideLayout) null else categories.firstOrNull { it.id == openCategoryId }
    val currentCategoryId = if (isWideLayout) categories.getOrNull(selectedWideCategoryIndex)?.id else openCategory?.id
    val openAppToolsSubCategory = if (currentCategoryId == "app_tools_info") {
        appToolsSubCategories.firstOrNull { it.id == openAppToolsSubCategoryId }
    } else null
    BackHandler(enabled = openAppToolsSubCategory != null) { viewModel.setSettingsOpenAppToolsSubCategoryId(null) }
    BackHandler(enabled = openAppToolsSubCategory == null && !isWideLayout && openCategory != null) { viewModel.setSettingsOpenCategoryId(null) }

    var showSettingsSearch by remember { mutableStateOf(false) }
    var tutorialTopicToShow by remember { mutableStateOf<String?>(null) }

    if (showSettingsSearch) {
        val staticCandidates = net.ericclark.studiare.screens.UI_Components.rememberStaticSearchCandidates()
        val settingsRecentItems by viewModel.settingsRecentItems.collectAsState()
        net.ericclark.studiare.screens.UI_Components.UniversalSearchOverlay(
            candidates = staticCandidates,
            recentItems = settingsRecentItems,
            onClearRecentItems = { viewModel.clearSettingsRecentItems() },
            onItemSelected = { result -> viewModel.addSettingsRecentItem(result.type, result.id) },
            onNavigate = { result ->
                when (result.type) {
                    net.ericclark.studiare.search.SearchResultType.SETTING -> {
                        val directRoute = net.ericclark.studiare.search.directRouteForSettingSearchId(result.id)
                        if (directRoute != null) {
                            navController.navigate(directRoute)
                        } else {
                            val parts = result.id.split(":")
                            val categoryId = parts.getOrNull(0)
                            val subCategoryId = parts.getOrNull(1)?.takeIf { it != "null" }
                            viewModel.setSettingsOpenAppToolsSubCategoryId(subCategoryId)
                            viewModel.setSettingsOpenCategoryId(categoryId)
                            if (isWideLayout && categoryId != null) {
                                val idx = categories.indexOfFirst { it.id == categoryId }
                                if (idx >= 0) viewModel.setSettingsSelectedWideCategoryIndex(idx)
                            }
                            viewModel.setPendingHighlight("settings-row", result.id)
                        }
                    }
                    net.ericclark.studiare.search.SearchResultType.TUTORIAL -> {
                        tutorialTopicToShow = result.id
                    }
                    else -> {}
                }
            },
            onDismiss = { showSettingsSearch = false },
            showFilterChips = false,
            scopeSubtitle = getText(R.string.settings_search_scope)
        )
    }

    tutorialTopicToShow?.let { topicId ->
        net.ericclark.studiare.screens.Dialogs.TutorialDialog(
            onDismiss = { tutorialTopicToShow = null },
            startTopicId = topicId
        )
    }

    // --- Main UI Scaffold ---
    Scaffold(
        modifier = Modifier.onSizeChanged { settingsHostWidth = with(density) { it.width.toDp() } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.SETTINGS,
                title = {
                    val title = openAppToolsSubCategory?.title
                        ?: (if (isWideLayout) categories.getOrNull(selectedWideCategoryIndex)?.title else openCategory?.title)
                    Text(title ?: getText(R.string.settings))
                },
                navigationIcon = {
                    TooltipIconButton(
                        description = getText(R.string.back),
                        onClick = {
                            when {
                                openAppToolsSubCategory != null -> viewModel.setSettingsOpenAppToolsSubCategoryId(null)
                                !isWideLayout && openCategory != null -> viewModel.setSettingsOpenCategoryId(null)
                                else -> navController.popBackStack()
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                },
                actions = {
                    TooltipIconButton(
                        description = getText(R.string.universal_search),
                        onClick = { showSettingsSearch = true }
                    ) {
                        Icon(Icons.Default.Search, contentDescription = getText(R.string.universal_search))
                    }
                },
                suppressShortcutsButton = true
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val settingsRootFocusRequester = remember { FocusRequester() }
        val rightPaneFocusRequester = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        val compactCategoryListState = rememberLazyListState()
        val settingsReducedMotion = LocalReducedMotion.current
        var focusedCategoryIndex by remember { mutableStateOf<Int?>(null) }
        var detailPaneHasFocus by remember { mutableStateOf(false) }

        LaunchedEffect(focusedCategoryIndex, isWideLayout, openCategoryId, categories.size) {
            if (!isWideLayout && openCategoryId == null) {
                val idx = focusedCategoryIndex ?: return@LaunchedEffect
                if (idx in categories.indices) {
                    val isVisible = compactCategoryListState.layoutInfo.visibleItemsInfo.any { it.index == idx }
                    if (!isVisible) {
                        if (settingsReducedMotion) compactCategoryListState.scrollToItem(idx)
                        else compactCategoryListState.animateScrollToItem(idx)
                    }
                }
            }
        }

        KeyboardFocusRingScope(modifier = Modifier.padding(padding).fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clearKeyboardFocusOnPointerDown { focusedCategoryIndex = null }
                .autoFocusable(
                    focusRequester = settingsRootFocusRequester,
                    enabled = !showSettingsSearch && !detailPaneHasFocus && (isWideLayout || openCategoryId == null),
                    reclaimKey = listOf(isWideLayout, openCategoryId, openAppToolsSubCategoryId)
                )
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (showSettingsSearch || DialogTracker.openCount.intValue > 0) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false

                    if (isWideLayout) {
                        if (detailPaneHasFocus) {
                            if (event.key == Key.Escape) {
                                if (openAppToolsSubCategoryId != null) {
                                    viewModel.setSettingsOpenAppToolsSubCategoryId(null)
                                } else {
                                    focusedCategoryIndex = selectedWideCategoryIndex.coerceIn(0, (categories.size - 1).coerceAtLeast(0))
                                    runCatching { settingsRootFocusRequester.requestFocus() }
                                }
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            return@onPreviewKeyEvent false
                        }

                        if (event.key == Key.Escape) {
                            if (openAppToolsSubCategoryId != null) {
                                viewModel.setSettingsOpenAppToolsSubCategoryId(null)
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            if (focusedCategoryIndex != null) {
                                focusedCategoryIndex = null
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            return@onPreviewKeyEvent false
                        }

                        val navDir = when (event.key) {
                            Key.DirectionUp -> TileNavDirection.UP
                            Key.DirectionDown -> TileNavDirection.DOWN
                            else -> null
                        }
                        if (navDir != null) {
                            val current = focusedCategoryIndex ?: selectedWideCategoryIndex
                            val nextIdx = stepVerticalListIndex(
                                currentIndex = if (focusedCategoryIndex != null) current else null,
                                direction = navDir,
                                itemCount = categories.size,
                                firstVisibleIndex = selectedWideCategoryIndex
                            )
                            if (nextIdx != null) {
                                focusedCategoryIndex = nextIdx
                                viewModel.setSettingsSelectedWideCategoryIndex(nextIdx)
                            }
                            return@onPreviewKeyEvent true
                        }

                        if (event.key == Key.DirectionRight || event.key == Key.Enter || event.key == Key.NumPadEnter) {
                            val idx = focusedCategoryIndex ?: selectedWideCategoryIndex
                            if (idx in categories.indices) {
                                viewModel.setSettingsSelectedWideCategoryIndex(idx)
                                runCatching {
                                    rightPaneFocusRequester.requestFocus()
                                    focusManager.moveFocus(FocusDirection.Next)
                                }
                                return@onPreviewKeyEvent true
                            }
                        }

                        val digitIndex = when (event.key) {
                            Key.One, Key.NumPad1 -> 0
                            Key.Two, Key.NumPad2 -> 1
                            Key.Three, Key.NumPad3 -> 2
                            Key.Four, Key.NumPad4 -> 3
                            Key.Five, Key.NumPad5 -> 4
                            Key.Six, Key.NumPad6 -> 5
                            Key.Seven, Key.NumPad7 -> 6
                            Key.Eight, Key.NumPad8 -> 7
                            Key.Nine, Key.NumPad9 -> 8
                            else -> -1
                        }
                        if (digitIndex in categories.indices) {
                            focusedCategoryIndex = digitIndex
                            viewModel.setSettingsSelectedWideCategoryIndex(digitIndex)
                            return@onPreviewKeyEvent true
                        }
                        false
                    } else {
                        // Compact layout: category list <-> open category page
                        if (openCategoryId != null) {
                            if (event.key == Key.Escape) {
                                if (openAppToolsSubCategoryId != null) {
                                    viewModel.setSettingsOpenAppToolsSubCategoryId(null)
                                } else {
                                    val idx = categories.indexOfFirst { it.id == openCategoryId }
                                    if (idx >= 0) focusedCategoryIndex = idx
                                    viewModel.setSettingsOpenCategoryId(null)
                                }
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            return@onPreviewKeyEvent false
                        }

                        if (event.key == Key.Escape) {
                            if (focusedCategoryIndex != null) {
                                focusedCategoryIndex = null
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            return@onPreviewKeyEvent false
                        }

                        val navDir = when (event.key) {
                            Key.DirectionUp -> TileNavDirection.UP
                            Key.DirectionDown -> TileNavDirection.DOWN
                            else -> null
                        }
                        if (navDir != null) {
                            val nextIdx = stepVerticalListIndex(
                                currentIndex = focusedCategoryIndex,
                                direction = navDir,
                                itemCount = categories.size,
                                firstVisibleIndex = compactCategoryListState.firstVisibleItemIndex
                            )
                            if (nextIdx != null) focusedCategoryIndex = nextIdx
                            return@onPreviewKeyEvent true
                        }

                        val digitIndex = when (event.key) {
                            Key.One, Key.NumPad1 -> 0
                            Key.Two, Key.NumPad2 -> 1
                            Key.Three, Key.NumPad3 -> 2
                            Key.Four, Key.NumPad4 -> 3
                            Key.Five, Key.NumPad5 -> 4
                            Key.Six, Key.NumPad6 -> 5
                            Key.Seven, Key.NumPad7 -> 6
                            Key.Eight, Key.NumPad8 -> 7
                            Key.Nine, Key.NumPad9 -> 8
                            else -> -1
                        }
                        if (digitIndex in categories.indices) {
                            if (focusedCategoryIndex == digitIndex) {
                                viewModel.setSettingsOpenCategoryId(categories[digitIndex].id)
                            } else {
                                focusedCategoryIndex = digitIndex
                            }
                            return@onPreviewKeyEvent true
                        }

                        val activeIdx = focusedCategoryIndex ?: return@onPreviewKeyEvent false
                        if (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar || event.key == Key.DirectionRight) {
                            categories.getOrNull(activeIdx)?.let { viewModel.setSettingsOpenCategoryId(it.id) }
                            return@onPreviewKeyEvent true
                        }
                        false
                    }
                }
        ) {
            val categoryKeyMap = listOf(
                Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                Key.Six, Key.Seven, Key.Eight, Key.Nine
            )

            // Folding devices: switching between the compact outer screen and the larger inner
            // screen (or back) carries the current category along instead of dropping back to the
            // list / losing place — compact's open category becomes the wide pane's selection, and
            // the wide pane's selected category becomes compact's open category.
            var previousWindowWidthSizeClass by remember { mutableStateOf(windowWidthSizeClass) }
            LaunchedEffect(windowWidthSizeClass) {
                val wasExpanded = previousWindowWidthSizeClass >= WindowWidthSizeClass.Expanded
                val isExpanded = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
                if (!wasExpanded && isExpanded) {
                    viewModel.setSettingsSelectedWideCategoryIndex(categories.indexOfFirst { it.id == openCategoryId }.takeIf { it >= 0 } ?: 0)
                } else if (wasExpanded && !isExpanded) {
                    viewModel.setSettingsOpenCategoryId(categories.getOrNull(selectedWideCategoryIndex)?.id)
                }
                previousWindowWidthSizeClass = windowWidthSizeClass
            }

            // Wide layout's content pane is driven by selectedWideCategoryIndex, not
            // openCategoryId (that's compact's own "which category is drilled into" state) — so
            // a caller that only sets openCategoryId, like universal search's SETTING/TAG/TEMPLATE
            // navigation, otherwise lands on whatever category selectedWideCategoryIndex already
            // held (index 0 by default) instead of the one it asked for. Keep the wide index in
            // sync whenever openCategoryId changes while already wide, same resolution the
            // fold-transition effect above already does for the expand case.
            LaunchedEffect(openCategoryId, isWideLayout) {
                if (isWideLayout && openCategoryId != null) {
                    val idx = categories.indexOfFirst { it.id == openCategoryId }
                    if (idx >= 0) viewModel.setSettingsSelectedWideCategoryIndex(idx)
                }
            }

            val motionScheme = MaterialTheme.motionScheme

            // The very first composition of a freshly-navigated-to Settings screen renders with
            // nothing between it and the NavHost's own enter transition — an AnimatedContent
            // wrapper sitting there even on a non-animating first mount was swallowing that outer
            // transition entirely in the wide layout (never in compact, which has its own nested
            // AnimatedContent below regardless). Only once already composed once does a live
            // fold/unfold get its own scale+fade transition, same as compact's list<->category
            // switch below.
            var hasComposedSettingsOnce by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { hasComposedSettingsOnce = true }

            // Confirmed by isolation testing: the wide-layout first-visit delay/no-transition is
            // the cost of composing whichever category's content happens to be selected (opening
            // on a cheap category showed no delay at all; opening on Customization did). The nav
            // rail itself is cheap. So the rail composes immediately, but the selected category's
            // content pane waits until the NavHost's enter/pop transition into Settings has
            // actually finished playing before it composes — the heavy first-time class-load/JIT
            // of that category then happens after the screen is already visible, not during the
            // transition that was getting eaten by it.
            val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
            // `isRunning` is racy to read this early — it can still report false before the
            // animation clock has ticked even once, which let both panes through immediately on
            // the first try. `currentState` doesn't have that race: it moves off PreEnter/PostExit
            // to Visible only once the enter/pop transition has actually settled.
            //
            // DEBUG-only — see SimpleEditorScreen.kt's matching mainContentReady comment for why:
            // a release build's AOT-compiled hot paths (baseline profile) were confirmed on-device
            // not to need this safety net, while debug is always JIT-interpreted regardless.
            var mainContentReady by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
            LaunchedEffect(navAnimatedVisibilityScope) {
                if (!BuildConfig.DEBUG) return@LaunchedEffect
                val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
                snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
                mainContentReady = true
            }

            @Composable
            fun SettingsWideOrCompactLayout(wideLayout: Boolean) {
            if (wideLayout) {
                // --- TABLET / INNER FOLD LAYOUT (Two-Pane) ---
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(dimensions.paddingLarge)
                ) {
                    // Left Pane: Navigation Rail. Gated on mainContentReady too (previously only
                    // the right pane was) — confirmed via frame-by-frame video that composing this
                    // list of ~11 category rows immediately, unprotected, was itself enough first-
                    // composition cost to delay the NavHost transition's first real paint past the
                    // exit fade's own short 200ms window, swallowing Decks' exit fade entirely (the
                    // right pane's own heavy category content was already deferred for exactly this
                    // reason, but this list wasn't). Fades in together with the right pane now.
                    androidx.compose.animation.AnimatedVisibility(
                        visible = mainContentReady,
                        enter = fadeIn(motionScheme.defaultEffectsSpec()),
                        exit = ExitTransition.None,
                        modifier = Modifier.weight(1f)
                    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = dimensions.paddingLarge, top = dimensions.paddingLarge),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEachIndexed { index, category ->
                            val isSelected = selectedWideCategoryIndex == index
                            val isKeyboardFocused = !net.ericclark.studiare.LocalDockedSheetHasFocus.current && !detailPaneHasFocus && focusedCategoryIndex == index
                            val selectCategory = { viewModel.setSettingsSelectedWideCategoryIndex(index) }
                            val itemShape = RoundedCornerShape(dimensions.cornerRadiusMedium)

                            // M3 Expressive Side Menu Item
                            Surface(
                                shape = itemShape,
                                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { m -> if (isKeyboardFocused) m.border(3.dp, MaterialTheme.colorScheme.primary, itemShape) else m }
                                    .clip(itemShape)
                                    .clickable { selectCategory() }
                                    .let {
                                        if (index in 0..8) it.withShortcut(categoryKeyMap[index], "${index + 1}", centerOnTarget = true) { selectCategory() } else it
                                    }
                            ) {
                                Text(
                                    text = category.title,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    }

                    // Right Pane: only the selected category composes — switching categories no
                    // longer means scrolling a list of every category's full content at once.
                    // Also gated on mainContentReady (see above) so its first composition happens
                    // after, not during, the Settings nav transition; its own scale+fade in below
                    // covers that otherwise-abrupt appearance. Pulled into its own function (rather
                    // than inlined here) because AnimatedVisibility's plain overload is otherwise
                    // ambiguous with RowScope.AnimatedVisibility while still lexically inside Row.
                    if (selectedWideCategoryIndex in categories.indices) {
                        SettingsWideRightPane(
                            modifier = Modifier
                                .weight(2.5f)
                                .focusRequester(rightPaneFocusRequester)
                                .focusGroup()
                                .onFocusChanged { detailPaneHasFocus = it.hasFocus },
                            visible = mainContentReady,
                            motionScheme = motionScheme,
                            dimensions = dimensions,
                            categoryIndex = selectedWideCategoryIndex,
                            contentForIndex = { idx -> categories.getOrNull(idx)?.content?.invoke() }
                        )
                    }
                }
            } else {
                // --- PHONE LAYOUT: list <-> one category's own page, same slide+fade forward/
                // backward transition used to navigate elsewhere in the app (the NavHost's
                // enter/exit transitions in MainActivity.kt) — opening uses the forward spec,
                // closing (back) uses the pop spec. Plain tween+easing, not motionScheme: M3's
                // own Transitions doc says page transitions should use the legacy easing/duration
                // system, not the physics-based motion system — confirmed the hard way in
                // MainActivity.kt's NavHost (see its own comment) that the spring specs settle
                // too fast to reliably perceive. Needs its own reducedMotion branch again since
                // it no longer rides motionScheme's automatic substitution.
                val categoryReducedMotion = LocalReducedMotion.current
                val maxSlideOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                    MaxHorizontalSlideOffset.roundToPx()
                }
                AnimatedContent(
                    targetState = openCategoryId,
                    transitionSpec = {
                        // Slide+fade, matching the rest of the app's hierarchy navigation
                        // (MainActivity.kt's NavHost) — opening a category slides in from the
                        // right, returning to the list slides in from the left.
                        val enteringCategory = targetState != null
                        if (categoryReducedMotion) {
                            fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                        } else if (enteringCategory) {
                            (fadeIn(animationSpec = tween(300, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(animationSpec = tween(300, easing = FastOutSlowInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                                (fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(200, easing = FastOutLinearInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                        } else {
                            (fadeIn(animationSpec = tween(300, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(animationSpec = tween(300, easing = FastOutSlowInEasing)) { fullWidth -> -cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) }) togetherWith
                                (fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(200, easing = FastOutLinearInEasing)) { fullWidth -> cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx) })
                        }
                    },
                    label = "settingsCategoryTransition"
                ) { categoryId ->
                    val category = categories.firstOrNull { it.id == categoryId }
                    if (category == null) {
                        // --- PHONE LAYOUT: one row per category, no dividers; a row opens that category's page ---
                        LazyColumn(
                            state = compactCategoryListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 100.dp)
                        ) {
                            items(categories.size) { index ->
                                val c = categories[index]
                                SettingsCategoryRow(
                                    title = c.title,
                                    subtitle = c.subtitle,
                                    dimensions = dimensions,
                                    isKeyboardFocused = !net.ericclark.studiare.LocalDockedSheetHasFocus.current && focusedCategoryIndex == index,
                                    onClick = { viewModel.setSettingsOpenCategoryId(c.id) }
                                )
                            }
                        }
                    } else {
                        // --- PHONE LAYOUT: one category's settings on its own page ---
                        // This AnimatedContent's own transition (not the NavHost one — this is a
                        // local list<->category switch) can be swallowed the same way: a heavy
                        // category's content() (Customization, per the isolation testing noted
                        // above) composes immediately on entry otherwise, outlasting this slide's
                        // own duration. Same fix as the wide right pane: hold the real content
                        // back until this transition settles, then fade it in.
                        //
                        // DEBUG-only — see SimpleEditorScreen.kt's matching mainContentReady
                        // comment for why: a release build's AOT-compiled hot paths (baseline
                        // profile) were confirmed on-device not to need this safety net, while
                        // debug is always JIT-interpreted regardless.
                        var categoryContentReady by remember(categoryId) { mutableStateOf(!BuildConfig.DEBUG) }
                        LaunchedEffect(categoryId) {
                            if (!BuildConfig.DEBUG) return@LaunchedEffect
                            snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
                            categoryContentReady = true
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = categoryContentReady,
                            enter = fadeIn(),
                            exit = ExitTransition.None,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = dimensions.paddingLarge)
                                    .padding(bottom = 100.dp)
                            ) {
                                // So the category's first section title isn't flush against the
                                // top app bar above it.
                                Spacer(Modifier.height(dimensions.spacingMedium))
                                category.content()
                            }
                        }
                    }
                }
            }
            }

            if (hasComposedSettingsOnce) {
                AnimatedContent(
                    targetState = isWideLayout,
                    // No separate reducedMotion branch needed — see the category-drill
                    // AnimatedContent above for why.
                    transitionSpec = {
                        (scaleIn(initialScale = 0.95f, animationSpec = motionScheme.defaultSpatialSpec()) +
                            fadeIn(animationSpec = motionScheme.defaultEffectsSpec())) togetherWith
                            (scaleOut(targetScale = 1.05f, animationSpec = motionScheme.defaultSpatialSpec()) +
                                fadeOut(animationSpec = motionScheme.defaultEffectsSpec()))
                    },
                    label = "settingsLayoutTransition"
                ) { wideLayout ->
                    SettingsWideOrCompactLayout(wideLayout)
                }
            } else {
                SettingsWideOrCompactLayout(isWideLayout)
            }
        }
        }
    }
}

// Pulled out of SettingsWideOrCompactLayout's Row because the plain (non-scoped) overload of
// AnimatedVisibility is otherwise ambiguous with RowScope.AnimatedVisibility for as long as
// RowScope is still an implicit receiver in the lexical scope of the call.
@Composable
private fun SettingsWideRightPane(
    modifier: Modifier,
    visible: Boolean,
    motionScheme: MotionScheme,
    dimensions: StudiareDimensions,
    categoryIndex: Int,
    contentForIndex: @Composable (Int) -> Unit
) {
    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = visible,
            // No separate reducedMotion branch needed — see the category-drill AnimatedContent
            // above for why.
            enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec()),
            exit = ExitTransition.None
        ) {
            // Switching categories via the left rail used to just swap `content()` in place with
            // no animation at all. Pure fade, not a slide — unlike compact's list<->category
            // switch (a genuine forward/back hierarchy navigation), this is lateral selection from
            // a rail that stays on screen the whole time, so a directional slide implies a spatial
            // journey that doesn't exist here. A horizontal slide in particular read oddly against
            // the rail's own vertical layout. Plain tween, not motionScheme (see the compact
            // category-drill AnimatedContent above for why), so it needs its own reducedMotion
            // branch too.
            val wideCategoryReducedMotion = LocalReducedMotion.current
            AnimatedContent(
                targetState = categoryIndex,
                transitionSpec = {
                    if (wideCategoryReducedMotion) {
                        fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                    } else {
                        fadeIn(animationSpec = tween(300, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing))
                    }
                },
                label = "settingsWideCategoryTransition"
            ) { targetCategoryIndex ->
                // Resolves the category from targetCategoryIndex (not a single outer lambda) so
                // the fading-out slot keeps rendering the previous category during the exit fade.
                key(targetCategoryIndex) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(end = dimensions.paddingLarge, bottom = 100.dp)
                    ) {
                        // So the category's first section title isn't flush against the top of
                        // the pane, matching the phone layout's own top spacer.
                        Spacer(Modifier.height(dimensions.spacingMedium))
                        contentForIndex(targetCategoryIndex)
                    }
                }
            }
        }
    }
}

// Settings categories below are each their own top-level composable (rather than lambdas defined
// inline inside SettingsScreen's giant category list) so that opening Settings only has to
// class-load/JIT the one category actually being shown, not all ten at once — this was real,
// measurable cost on top of everything else fixed in this screen so far.
private fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.getDefault(), "%.2f GB", bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> String.format(Locale.getDefault(), "%.0f KB", bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}

private fun formatTimestamp(timestamp: Long, context: android.content.Context): String {
    if (timestamp == 0L) return context.getString(R.string.not_available)
    val dateFormat = SimpleDateFormat("MM/dd/yy, h:mm a", Locale.getDefault())
    return dateFormat.format(Date(timestamp))
}

/**
 * Best-effort human-readable path for a SAF tree URI, e.g. "Internal storage/Documents/Backups" —
 * [DocumentFile.getName] alone only gives the trailing folder name ("Backups"), which doesn't show
 * *where* that folder lives when there are several same-named folders to choose between. The tree
 * document ID for Android's built-in storage picker (`ExternalStorageProvider`) is formatted as
 * "<volume>:<relative path>" (e.g. "primary:Documents/Backups" or "1A2B-3C4D:Backups" for an SD
 * card/USB volume) — not guaranteed for every possible document provider, but this app's folder
 * picker is always the system's own, so it covers the real case.
 */
private fun formatTreeUriPath(context: android.content.Context, uri: android.net.Uri): String? = runCatching {
    val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
    val colonIndex = docId.indexOf(':')
    val volume = if (colonIndex >= 0) docId.substring(0, colonIndex) else docId
    val relativePath = if (colonIndex >= 0) docId.substring(colonIndex + 1) else ""
    val volumeLabel = if (volume == "primary") context.getString(R.string.internal_storage) else context.getString(R.string.removable_storage)
    if (relativePath.isNotEmpty()) "$volumeLabel/$relativePath" else volumeLabel
}.getOrNull()

@Composable
private fun AboutCategoryContent(
    viewModel: FlashcardViewModel,
    versionNum: String,
    buildDateString: String,
    lastExportTimestamp: Long,
    lastImportTimestamp: Long,
    snackbarHostState: SnackbarHostState,
    onOpenDebugSettings: () -> Unit
) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current
    val scope = rememberCoroutineScope()
    val debugModeEnabledMessage = getText(R.string.debug_mode_enabled_snackbar)
    val debugModeEnabledAction = getText(R.string.debug_mode_enabled_snackbar_action)
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val libraries = remember {
        listOf(
            "Jetpack Compose & Material 3" to "User interface",
            "AndroidX Navigation, Lifecycle & DataStore" to "App structure and preferences",
            "Room" to "Local database",
            "Firebase (Auth, Firestore, Analytics, Crashlytics)" to "Sync, sign-in and diagnostics",
            "Google Play Services Auth" to "Google sign-in",
            "Ktor" to "Model downloads",
            "sherpa-onnx" to "Offline speech recognition and synthesis",
            "Kotlin Coroutines" to "Background work",
            "Coil" to "Image loading",
            "Compose Rich Editor" to "Rich text editing",
            "OpenCSV" to "CSV import and export",
            "Gson" to "JSON serialization",
            "Apache Commons Compress & zstd-jni" to "Anki package import",
            "AndroidX Security Crypto" to "Encrypted preferences",
            "Compose Shimmer" to "Loading placeholders",
            "AndroidX Core SplashScreen & ProfileInstaller" to "Startup"
        )
    }

    // Tap "App Version" 7 times to enable the hidden Debug category, mirroring
    // Android's own build-number Easter egg. The count resets if the user leaves this
    // screen (composition disposed) or backgrounds the app (ON_STOP) before reaching 7;
    // isDebug itself is one-way (see FlashcardViewModel.enableDebugMode) so it's never
    // un-set once earned.
    var appVersionTapCount by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) appVersionTapCount = 0
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier.padding(horizontal = dimensions.paddingLarge),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
    ) {
        InfoCardGroup(
            title = "App",
            rows = listOf(
                "App Version" to versionNum,
                "Build Date" to buildDateString,
                "Build Type" to if (BuildConfig.DEBUG) "Debug" else "Release",
                "Version Code" to "${BuildConfig.VERSION_CODE}",
                "Package" to context.packageName,
                "Database Version" to "${net.ericclark.studiare.data.DATABASE_VERSION}",
                "Target / Min SDK" to "${context.applicationInfo.targetSdkVersion} / ${context.applicationInfo.minSdkVersion}"
            ),
            // Only the "App Version" row (index 0) gets a tap handler — the 7-tap debug-mode
            // Easter egg mirroring Android's own build-number trick.
            rowOnClick = { index ->
                val handler: (() -> Unit)? = if (index != 0) null else {
                    {
                        appVersionTapCount++
                        // == 7, not >=, so the snackbar only fires on the tap that actually flips
                        // isDebug — further taps past 7 would otherwise requeue it every time.
                        if (appVersionTapCount == 7) {
                            viewModel.enableDebugMode()
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = debugModeEnabledMessage,
                                    actionLabel = debugModeEnabledAction
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onOpenDebugSettings()
                                }
                            }
                        }
                    }
                }
                handler
            }
        )

        InfoCardGroup(
            title = "Device",
            rows = listOf(
                "Model" to "${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL}",
                "Android" to "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
                "Width size class" to windowWidthSizeClass.toString(),
                "Height size class" to windowHeightSizeClass.toString(),
                getText(R.string.window_size) to "${androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp} × ${androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp} dp"
            )
        )

        InfoCardGroup(
            title = "Backup",
            rows = listOf(
                "Last Export" to formatTimestamp(lastExportTimestamp, context),
                "Last Import" to formatTimestamp(lastImportTimestamp, context)
            )
        )

        InfoCardGroup(title = "Libraries Included", rows = libraries)
    }
}

@Composable
private fun HelpCategoryContent(viewModel: FlashcardViewModel) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(dimensions.paddingSmall))

        val importSampleDeckConfirmation = getText(R.string.import_sample_deck_confirmation)
        val importSampleDeckInteractionSource = remember { MutableInteractionSource() }
        val resetTipsConfirmation = getText(R.string.in_app_tips_reset)
        val resetTipsInteractionSource = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    viewModel.importSampleDeck()
                    Toast.makeText(context, importSampleDeckConfirmation, Toast.LENGTH_SHORT).show()
                },
                interactionSource = importSampleDeckInteractionSource,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp)
                    .pressSquish(importSampleDeckInteractionSource)
                    .then(rememberSettingsRowHighlight(viewModel, "help", null, R.string.import_sample_deck, dimensions.cornerRadiusButton)),
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Text(
                    getText(R.string.import_sample_deck),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Button(
                onClick = {
                    viewModel.resetInAppTips()
                    Toast.makeText(context, resetTipsConfirmation, Toast.LENGTH_SHORT).show()
                },
                interactionSource = resetTipsInteractionSource,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp)
                    .pressSquish(resetTipsInteractionSource)
                    .then(rememberSettingsRowHighlight(viewModel, "help", null, R.string.reset_in_app_tips, dimensions.cornerRadiusButton)),
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Text(
                    getText(R.string.reset_in_app_tips),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(dimensions.spacingLarge))

        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .fillMaxWidth()
                .then(rememberSettingsRowHighlight(viewModel, "help", null, R.string.studiare_guide_title, dimensions.cornerRadiusDialog))
        ) {
            net.ericclark.studiare.screens.Dialogs.StudiareGuideContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(dimensions.paddingLarge),
                scrollableBody = false
            )
        }
    }
}

/**
 * Groups the four lower-priority categories (Debug, Info, About, Help) behind one entry in the
 * main Settings list, instead of each taking its own top-level slot — a second, nested level of
 * the same list-row-opens-a-page pattern [SettingsScreen] already uses for its top-level
 * categories. [openSubCategoryId] is local to this composable (not hoisted to [SettingsScreen])
 * since nothing outside this page ever needs to know which of the four is open.
 */
@Composable
private fun AppToolsAndInfoCategoryContent(
    viewModel: FlashcardViewModel,
    navController: NavController,
    subCategories: List<AppToolsSubCategory>,
    openSubCategoryId: String?,
    onOpenSubCategory: (String?) -> Unit,
    snackbarHostState: SnackbarHostState,
    showFieldMapperState: MutableState<Boolean>,
    tagCount: Int,
    totalDecks: Int,
    totalSets: Int,
    totalCards: Int,
    collectionCount: Int,
    activeSessionCount: Int,
    cardStats: FlashcardViewModel.CardStats,
    storageUsage: Pair<Long, Long>,
    versionNum: String,
    buildDateString: String,
    lastExportTimestamp: Long,
    lastImportTimestamp: Long,
    onBackupData: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val openSubCategory = subCategories.firstOrNull { it.id == openSubCategoryId }

    // Title/back for the open sub-category are handled by SettingsScreen's own top app bar
    // (same as a top-level category), so this only ever renders either the row list or the
    // chosen sub-category's bare content — no title/back row of its own.
    if (openSubCategory == null) {
        // Not SettingsCategoryRow: its horizontal = dimensions.paddingLarge is meant for the main
        // category list, which isn't nested inside any other category's own content wrapper. This
        // list IS that wrapper's content (SettingsScreen already applies horizontal =
        // dimensions.paddingLarge around whichever category's content is showing), so reusing it
        // here doubled the left/right inset. AppToolsSubCategoryRow is the same row, just without
        // its own horizontal padding.
        Column {
            subCategories.forEach { sub ->
                AppToolsSubCategoryRow(
                    title = sub.title,
                    subtitle = sub.subtitle,
                    onClick = { onOpenSubCategory(sub.id) }
                )
            }
        }
    } else {
        when (openSubCategory.id) {
            "debug" -> TroubleshootingCategoryContent(viewModel, navController, showFieldMapperState, onBackupData = onBackupData)
            "info" -> InfoCategoryContent(tagCount, totalDecks, totalSets, totalCards, collectionCount, activeSessionCount, cardStats, storageUsage)
            "about" -> AboutCategoryContent(
                viewModel, versionNum, buildDateString, lastExportTimestamp, lastImportTimestamp,
                snackbarHostState = snackbarHostState,
                onOpenDebugSettings = { onOpenSubCategory("debug") }
            )
        }
    }
}

/** [SettingsCategoryRow] without its own horizontal padding — see [AppToolsAndInfoCategoryContent]. */
@Composable
private fun AppToolsSubCategoryRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 20.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TroubleshootingCategoryContent(viewModel: FlashcardViewModel, navController: NavController, showFieldMapperState: MutableState<Boolean>, onBackupData: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val isWideSettingsLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val showSizeOverlay by viewModel.showSizeOverlay.collectAsState()
    val forceShowKeyboardSettings by viewModel.forceShowKeyboardSettings.collectAsState()
    var showFieldMapper by showFieldMapperState

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingSwitchItem(
            getText(R.string.show_size_overlay), getText(R.string.show_size_overlay_desc), showSizeOverlay,
            rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.show_size_overlay, dimensions.cornerRadiusMedium)
        ) { viewModel.setShowSizeOverlay(it) }
        SettingSwitchItem(
            getText(R.string.force_show_keyboard_settings), getText(R.string.force_show_keyboard_settings_desc), forceShowKeyboardSettings,
            rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.force_show_keyboard_settings, dimensions.cornerRadiusMedium)
        ) { viewModel.setForceShowKeyboardSettings(it) }
        var showSavedPreferences by remember { mutableStateOf(false) }
        val savedPrefsInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { showSavedPreferences = true },
            interactionSource = savedPrefsInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(savedPrefsInteractionSource)
                .then(rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.manage_saved_preferences, dimensions.cornerRadiusButton)),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(getText(R.string.manage_saved_preferences))
        }
        if (showSavedPreferences) {
            SavedPreferencesDialog(viewModel = viewModel, onDismiss = { showSavedPreferences = false }, onBackupData = onBackupData)
        }

        Spacer(Modifier.height(dimensions.spacingSmall))

        val quickSetupInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { viewModel.requestShowFirstTimeSetup() },
            interactionSource = quickSetupInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(quickSetupInteractionSource)
                .then(rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.open_quick_setup, dimensions.cornerRadiusButton)),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(getText(R.string.open_quick_setup))
        }

        Spacer(Modifier.height(dimensions.spacingSmall))

        val forceCrashInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { throw RuntimeException("Test Crash from Settings") },
            interactionSource = forceCrashInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(forceCrashInteractionSource)
                .then(rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.force_crash, dimensions.cornerRadiusButton)),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(getText(R.string.force_crash))
        }

        Spacer(Modifier.height(dimensions.spacingSmall))

        val fieldMapperInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { showFieldMapper = true },
            interactionSource = fieldMapperInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(fieldMapperInteractionSource)
                .then(rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.field_mapper, dimensions.cornerRadiusButton)),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(getText(R.string.field_mapper))
        }

        Spacer(Modifier.height(dimensions.spacingSmall))

        // Sandbox for trying out in-progress UI components against real Compose rendering before
        // wiring them into actual screens — see UiPlaygroundScreen.kt's own doc comment for why.
        val uiPlaygroundInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { navController.navigate("uiPlayground") },
            interactionSource = uiPlaygroundInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(uiPlaygroundInteractionSource)
                .then(rememberSettingsRowHighlight(viewModel, "app_tools_info", "debug", R.string.ui_playground, dimensions.cornerRadiusButton)),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(getText(R.string.ui_playground))
        }
    }
}

@Composable
private fun InfoCategoryContent(
    tagCount: Int,
    totalDecks: Int,
    totalSets: Int,
    totalCards: Int,
    collectionCount: Int,
    activeSessionCount: Int,
    cardStats: FlashcardViewModel.CardStats,
    storageUsage: Pair<Long, Long>
) {
    val dimensions = LocalStudiareDimensions.current
    Column(
        modifier = Modifier.padding(horizontal = dimensions.paddingLarge),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
    ) {
        InfoCardGroup(
            title = "Collection",
            rows = listOf(
                getText(R.string.total_decks) to "$totalDecks",
                getText(R.string.total_sets) to "$totalSets",
                getText(R.string.total_cards) to "$totalCards",
                "Tags" to "$tagCount",
                "Collections" to "$collectionCount"
            )
        )

        InfoCardGroup(
            title = "Study Activity",
            rows = listOf(
                "Saved sessions" to "$activeSessionCount",
                "Total reviews" to "${cardStats.totalReviews}",
                "Cards reviewed today" to "${cardStats.reviewedToday}"
            )
        )

        InfoCardGroup(
            title = "Card Status",
            rows = listOf(
                FsrsState.NEW.asString() to "${cardStats.newCards}",
                FsrsState.LEARNING.asString() to "${cardStats.learning}",
                FsrsState.REVIEW.asString() to "${cardStats.review}",
                FsrsState.RELEARNING.asString() to "${cardStats.relearning}",
                getText(R.string.suspended) to "${cardStats.suspended}",
                "Known" to if (totalCards > 0) "${cardStats.known} (${cardStats.known * 100 / totalCards}%)" else "0"
            )
        )

        InfoCardGroup(
            title = "Difficulty Spread",
            rows = DifficultySetting.entries.map { level -> level.asString() to "${cardStats.difficultyCounts[level] ?: 0}" },
            rowValueColor = { MaterialTheme.colorScheme.tertiary }
        )

        InfoCardGroup(
            title = "Storage Used",
            rows = listOf(
                "Database" to formatBytes(storageUsage.first),
                "Downloaded files & cache" to formatBytes(storageUsage.second),
                "Total" to formatBytes(storageUsage.first + storageUsage.second)
            )
        )
    }
}

/** Whether [card] already has every one of [templateSet]'s fields (matched by name+type) — the
 * single source of truth for "does this card use this template" across the Templates section: the
 * row's "used by" subtitle, the delete-confirmation warning, and the Add/Remove dialog's starting
 * checked state all call this, so they can never drift from each other or from what the dialog's
 * own add/remove actions actually changed on the card. */
private fun cardHasAllTemplateFields(card: Card, templateSet: TemplateSet): Boolean {
    val frontKeys = card.frontNotes.map { it.name to it.type }
    val backKeys = card.backNotes.map { it.name to it.type }
    return templateSet.frontFields.all { (it.name to it.type) in frontKeys } &&
        templateSet.backFields.all { (it.name to it.type) in backKeys }
}

@Composable
private fun TagsCategoryContent(
    viewModel: FlashcardViewModel,
    tags: List<TagDefinition>,
    tagToEditState: MutableState<TagDefinition?>,
    tagToCleanupState: MutableState<TagDefinition?>,
    showTagEditorState: MutableState<Boolean>,
    templateSets: List<TemplateSet>,
    allDecksForTemplates: List<DeckWithCards>,
    templateToEditState: MutableState<TemplateSet?>,
    showTemplateEditorState: MutableState<Boolean>,
    templateToApplyState: MutableState<TemplateSet?>,
    templateToDeleteState: MutableState<TemplateSet?>
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val isWideSettingsLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val sortTagsMode by viewModel.sortTagsMode.collectAsState()
    val sortTemplatesByDateCreated by viewModel.sortTemplatesByDateCreated.collectAsState()
    val tagNormalization by viewModel.tagNormalization.collectAsState()
    var showTagNormalizationDialog by remember { mutableStateOf(false) }
    var tagToEdit by tagToEditState
    var tagToCleanup by tagToCleanupState
    var showTagEditor by showTagEditorState
    var templateToEdit by templateToEditState
    var showTemplateEditor by showTemplateEditorState
    var templateToApply by templateToApplyState
    var templateToDelete by templateToDeleteState

    // Universal search's "jump to tag/template" hand-off. Which of the two this resolves to
    // depends on which list the pending id actually belongs to - a tag id and a template id are
    // both UUIDs with no shared namespace, so checking each list in turn is unambiguous. Unlike
    // the Decks screen's plain-Column grid, this doesn't need to track its own scroll container:
    // BringIntoViewRequester finds whichever scrollable ancestor is already wrapping this content
    // (one of three different call sites depending on layout - see SettingsScreen's own
    // verticalScroll usages) without this composable needing to know which one it is.
    var highlightedTagId by remember { mutableStateOf<String?>(null) }
    var highlightedTemplateId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tags, templateSets) {
        val pendingId = viewModel.consumePendingHighlight("tags") ?: return@LaunchedEffect
        if (tags.any { it.id == pendingId }) highlightedTagId = pendingId
        else if (templateSets.any { it.id == pendingId }) highlightedTemplateId = pendingId
    }

    Column {
        Text(
            getText(R.string.tags_section_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = dimensions.paddingSmall)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            TagSortMode.entries.forEach { option ->
                SequencedSelectionChip(
                    selected = option == sortTagsMode,
                    onClick = { viewModel.setSortTagsMode(option) },
                    label = { Text(option.asString(), maxLines = 1, softWrap = false) }
                )
            }
        }
        Spacer(Modifier.height(dimensions.spacingSmall))

        if (tags.isEmpty()) {
            Text(
                getText(R.string.no_tags_created),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingSmall)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val sortedTags = when (sortTagsMode) {
                    TagSortMode.A_TO_Z -> tags.sortedBy { it.name.lowercase() }
                    TagSortMode.Z_TO_A -> tags.sortedByDescending { it.name.lowercase() }
                    TagSortMode.OLDEST_TO_NEWEST -> tags.sortedBy { it.createdAt }
                    TagSortMode.NEWEST_TO_OLDEST -> tags.sortedByDescending { it.createdAt }
                }
                sortedTags.forEach { tag ->
                    val tagRowRequester = remember(tag.id) { BringIntoViewRequester() }
                    var tagRowSize by remember(tag.id) { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
                    val isTagHighlighted = highlightedTagId == tag.id
                    val tagRowMarginPx = with(LocalDensity.current) { 32.dp.toPx() }
                    LaunchedEffect(isTagHighlighted, tagRowSize) {
                        if (isTagHighlighted) tagRowRequester.bringIntoViewWithMargin(tagRowSize, tagRowMarginPx)
                    }
                    // A plain Row, not ListItem — see TemplateSettingsRow's own doc comment on
                    // why, and kept the same padding/structure as that row so the two sections'
                    // trailing buttons land at identical x/y positions.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { tagRowSize = it }
                            .bringIntoViewRequester(tagRowRequester)
                            .highlightFlash(isTagHighlighted, dimensions.cornerRadiusMedium)
                            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            // Less inset on the end than the start — pushes the buttons back out
                            // toward the trailing edge, matching where they sat before (ListItem's
                            // own layout, unlike a plain Row, doesn't inset its trailing content by
                            // the full content padding).
                            .padding(start = dimensions.paddingMedium, top = dimensions.paddingSmall, end = dimensions.paddingSmall, bottom = dimensions.paddingSmall)
                    ) {
                        Box(modifier = Modifier.weight(1f)) { TagChip(text = tag.name, colorHex = tag.color) }
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TooltipFilledTonalIconButton(description = getText(R.string.tag_remove_from_cards_icon), onClick = { tagToCleanup = tag }) {
                                Icon(Icons.Default.Checklist, getText(R.string.tag_remove_from_cards_icon))
                            }
                            TooltipFilledTonalIconButton(description = getText(R.string.edit), onClick = { tagToEdit = tag; showTagEditor = true }) {
                                Icon(Icons.Default.Edit, getText(R.string.edit))
                            }
                            TooltipFilledTonalIconButton(description = getText(R.string.delete),
                                onClick = { viewModel.deleteTagDefinition(tag) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Icon(Icons.Default.Delete, getText(R.string.delete))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        val createTagInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { tagToEdit = null; showTagEditor = true },
            interactionSource = createTagInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(createTagInteractionSource),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(dimensions.spacingSmall))
            Text(getText(R.string.tag_create_new))
        }

        Spacer(Modifier.height(dimensions.spacingLarge))
        Column(modifier = rememberSettingsRowHighlight(viewModel, "tags", null, R.string.tag_text_normalization, dimensions.cornerRadiusMedium)) {
        Text(
            getText(R.string.tag_text_normalization),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = dimensions.paddingSmall)
        )
        Text(
            getText(R.string.tag_text_normalization_explainer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            tagNormalization.normalizationType.asString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        FilledTonalButton(
            onClick = { showTagNormalizationDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            // Centered on the full button width, same as the Card Text Normalization/Template
            // Editor buttons in DeckEditorSettings — the icon sits at the trailing edge without
            // pulling the label off-center.
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(getText(R.string.tag_text_normalization), modifier = Modifier.align(Alignment.Center))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        }

        if (showTagNormalizationDialog) {
            TextNormalizationDialog(
                initialType = tagNormalization.normalizationType,
                initialCorrections = tagNormalization.textCorrections,
                title = getText(R.string.tag_text_normalization),
                subtitle = getText(R.string.tag_text_normalization_dialog_subtitle),
                onDismiss = { showTagNormalizationDialog = false },
                onConfirm = { newType, newCorrections ->
                    viewModel.setTagNormalization(TagNormalizationSettings(newType, newCorrections))
                    showTagNormalizationDialog = false
                }
            )
        }

        Spacer(Modifier.height(dimensions.spacingLarge))
        androidx.compose.material3.HorizontalDivider()
        Spacer(Modifier.height(dimensions.spacingLarge))

        Text(
            getText(R.string.templates_section_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = dimensions.paddingSmall)
        )
        SettingSwitchItem(
            getText(R.string.sort_templates_by_date_created),
            getText(R.string.sort_templates_by_date_created_desc),
            sortTemplatesByDateCreated
        ) { viewModel.setSortTemplatesByDateCreated(it) }
        Spacer(Modifier.height(dimensions.spacingSmall))

        if (templateSets.isEmpty()) {
            Text(
                getText(R.string.no_templates_created),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingSmall)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                val sortedTemplates = if (sortTemplatesByDateCreated) templateSets.sortedByDescending { it.createdAt } else templateSets.sortedBy { it.name.lowercase() }
                sortedTemplates.forEach { templateSet ->
                    val usedByDecks = remember(templateSet.id, allDecksForTemplates) {
                        allDecksForTemplates.filter { deck -> deck.cards.any { cardHasAllTemplateFields(it, templateSet) } }.map { it.deck.name }
                    }
                    val templateRowRequester = remember(templateSet.id) { BringIntoViewRequester() }
                    var templateRowSize by remember(templateSet.id) { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
                    val isTemplateHighlighted = highlightedTemplateId == templateSet.id
                    val templateRowMarginPx = with(LocalDensity.current) { 32.dp.toPx() }
                    LaunchedEffect(isTemplateHighlighted, templateRowSize) {
                        if (isTemplateHighlighted) templateRowRequester.bringIntoViewWithMargin(templateRowSize, templateRowMarginPx)
                    }
                    TemplateSettingsRow(
                        templateSet = templateSet,
                        usedByDecks = usedByDecks,
                        modifier = Modifier
                            .onSizeChanged { templateRowSize = it }
                            .bringIntoViewRequester(templateRowRequester)
                            .highlightFlash(isTemplateHighlighted, dimensions.cornerRadiusMedium),
                        onEdit = { templateToEdit = templateSet; showTemplateEditor = true },
                        onDelete = { templateToDelete = templateSet },
                        onApply = { templateToApply = templateSet }
                    )
                }
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        val createTemplateInteractionSource = remember { MutableInteractionSource() }
        Button(
            onClick = { templateToEdit = null; showTemplateEditor = true },
            interactionSource = createTemplateInteractionSource,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(createTemplateInteractionSource),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(dimensions.spacingSmall))
            Text(getText(R.string.template_create_new))
        }
    }
}

/**
 * One row of Settings' Templates section — name, which decks (if any) currently use it, and
 * Edit/Delete/Apply actions. Apply opens [onApply]'s deck picker (same place in the row tags'
 * "remove from cards" checklist icon occupies) rather than linking anywhere by itself.
 */
@Composable
private fun TemplateSettingsRow(
    templateSet: TemplateSet,
    usedByDecks: List<String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current

    // A plain Row, not ListItem — ListItem's own layout always top-aligns leading/trailing
    // content against a two-line headline+supporting pairing like this one (matching the M3
    // spec for list items), which is what kept these buttons pinned to the top no matter what
    // alignment was set on the Row inside its trailing slot. Building the row directly is the
    // only way to actually center them against the full two-line height.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            // Less inset on the end than the start — see the matching Tags row for why.
            .padding(start = dimensions.paddingMedium, top = dimensions.paddingSmall, end = dimensions.paddingSmall, bottom = dimensions.paddingSmall)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(templateSet.name, style = MaterialTheme.typography.titleMedium)
            Text(
                if (usedByDecks.isEmpty()) getText(R.string.template_not_used_by_any_deck)
                else pluralStringResource(R.plurals.delete_template_in_use, usedByDecks.size, usedByDecks.size, usedByDecks.joinToString(", ") {"\"$it\""}),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(dimensions.spacingSmall))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // Same place/icon as the Tags row's "remove from cards" checklist button —
            // opens the power-user bulk add/remove picker (BulkCardSelectionDialog) instead.
            TooltipFilledTonalIconButton(description = getText(R.string.apply), onClick = onApply) {
                Icon(Icons.Default.Checklist, getText(R.string.apply))
            }
            TooltipFilledTonalIconButton(description = getText(R.string.edit), onClick = onEdit) {
                Icon(Icons.Default.Edit, getText(R.string.edit))
            }
            TooltipFilledTonalIconButton(
                description = getText(R.string.delete),
                onClick = onDelete,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Icon(Icons.Default.Delete, getText(R.string.delete))
            }
        }
    }
}

@Composable
private fun AudioVoiceCategoryContent(
    viewModel: FlashcardViewModel,
    currentWhisperSize: WhisperModelSize?,
    whisperSizeToDownloadState: MutableState<WhisperModelSize?>,
    whisperSizeToDeleteState: MutableState<WhisperModelSize?>,
    downloadingWhisperSizeState: MutableState<WhisperModelSize?>,
    whisperDownloadProgressState: MutableState<Float>,
    whisperDownloadJobState: MutableState<kotlinx.coroutines.Job?>,
    languageToDownloadState: MutableState<String?>,
    languageToDeleteState: MutableState<String?>,
    showDownloadAllConfirmState: MutableState<Boolean>,
    showDeleteAllConfirmState: MutableState<Boolean>
) {
    val dimensions = LocalStudiareDimensions.current
    val detectedLanguages = viewModel.getUniqueDeckLanguages()
    val downloadedLanguages by viewModel.downloadedHdLanguages.collectAsState()
    val voiceDownload by viewModel.voiceDownload.collectAsState()
    var whisperSizeToDownload by whisperSizeToDownloadState
    var whisperSizeToDelete by whisperSizeToDeleteState
    var downloadingWhisperSize by downloadingWhisperSizeState
    var whisperDownloadProgress by whisperDownloadProgressState
    var whisperDownloadJob by whisperDownloadJobState
    var languageToDownload by languageToDownloadState
    var languageToDelete by languageToDeleteState
    var showDownloadAllConfirm by showDownloadAllConfirmState
    var showDeleteAllConfirm by showDeleteAllConfirmState

    Column {
        Text(
            getText(R.string.audio_output),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = dimensions.paddingSmall)
        )
        Column(modifier = rememberSettingsRowHighlight(viewModel, "audio_voice", null, R.string.audio_output, dimensions.cornerRadiusMedium)) {
                NotificationPermissionRow()

                run {
                    val audioSessionNotificationsEnabled by viewModel.audioSessionNotificationsEnabled.collectAsState()
                    val (gatedAudioNotificationsEnabled, onAudioNotificationsCheckedChange) =
                        net.ericclark.studiare.screens.UI_Components.rememberNotificationGatedToggle(
                            checked = audioSessionNotificationsEnabled,
                            onCheckedChange = { viewModel.setAudioSessionNotificationsEnabled(it) }
                        )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAudioNotificationsCheckedChange(!gatedAudioNotificationsEnabled) }
                            .padding(vertical = dimensions.paddingSmall)
                            .then(rememberSettingsRowHighlight(viewModel, "audio_voice", null, R.string.audio_session_notifications_toggle, dimensions.cornerRadiusMedium))
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(getText(R.string.audio_session_notifications_toggle), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                getText(R.string.audio_session_notifications_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StudiareSwitch(checked = gatedAudioNotificationsEnabled, onCheckedChange = onAudioNotificationsCheckedChange)
                    }
                }

                Text(
                    getText(R.string.languages_detected_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = dimensions.paddingSmall)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (detectedLanguages.isEmpty()) {
                        Text(
                            getText(R.string.no_languages_detected),
                            modifier = Modifier.padding(dimensions.paddingMedium),
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detectedLanguages.forEachIndexed { index, lang ->
                            val isDownloaded = downloadedLanguages.contains(lang)
                            val isDownloadingThis = voiceDownload?.language == lang
                            val isQueued = voiceDownload?.queued?.contains(lang) == true
                            val langName = try { Locale(lang).displayLanguage } catch (e: Exception) { lang }
                            val sizeInfo = viewModel.getFormattedModelSize(lang)

                            VoiceLanguageRow(
                                languageName = langName,
                                sizeText = sizeInfo,
                                isDownloaded = isDownloaded,
                                isDownloading = isDownloadingThis,
                                isQueued = isQueued,
                                progress = voiceDownload?.fraction ?: 0f,
                                onDownload = { languageToDownload = lang },
                                onCancel = { viewModel.cancelVoiceDownload() },
                                onDelete = { languageToDelete = lang }
                            )
                            if (index < detectedLanguages.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(dimensions.spacingMedium))

                Row(horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    val downloadAllInteractionSource = remember { MutableInteractionSource() }
                    // While voices download, this becomes Cancel downloads: it stops at once and keeps nothing
                    val voicesBusy = voiceDownload != null
                    Button(
                        onClick = { if (voicesBusy) viewModel.cancelVoiceDownload() else showDownloadAllConfirm = true },
                        interactionSource = downloadAllInteractionSource,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 56.dp).pressSquish(downloadAllInteractionSource),
                        enabled = voicesBusy || detectedLanguages.any { !downloadedLanguages.contains(it) },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(if (voicesBusy) R.string.cancel_downloads else R.string.download_all))
                    }

                    val deleteAllLangInteractionSource = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = { showDeleteAllConfirm = true },
                        interactionSource = deleteAllLangInteractionSource,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 56.dp).pressSquish(deleteAllLangInteractionSource),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        enabled = downloadedLanguages.isNotEmpty(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.delete_all))
                    }
                }
            }
        HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

        Text(
            getText(R.string.speech_recognition_category),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = dimensions.paddingSmall)
        )
        Column(modifier = rememberSettingsRowHighlight(viewModel, "audio_voice", null, R.string.speech_recognition_category, dimensions.cornerRadiusMedium)) {
            Text(
                getText(R.string.speech_recognition_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = dimensions.paddingSmall)
            )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    WhisperModelSize.entries.forEachIndexed { index, size ->
                        val isActive = currentWhisperSize == size
                        val isDownloadingThis = downloadingWhisperSize == size
                        val rowClickable = downloadingWhisperSize == null && !isActive

                        ListItem(
                            leadingContent = {
                                RadioButton(selected = isActive, onClick = null, enabled = rowClickable)
                            },
                            headlineContent = {
                                Text(
                                    stringResource(R.string.whisper_model_name_and_size_format, size.asString(), stringResource(size.downloadSizeLabelResId)),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = {
                                Column {
                                    Text(stringResource(size.descriptionResId), style = MaterialTheme.typography.bodyMedium)
                                    if (isDownloadingThis) {
                                        Spacer(Modifier.height(dimensions.spacingSmall))
                                        LinearProgressIndicator(
                                            progress = { whisperDownloadProgress },
                                            modifier = Modifier.fillMaxWidth(),
                                            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    }
                                }
                            },
                            trailingContent = when {
                                isDownloadingThis -> {
                                    {
                                        TextButton(
                                            onClick = {
                                                // Stops at once and keeps nothing (the downloader removes the partial model)
                                                whisperDownloadJob?.cancel()
                                                whisperDownloadJob = null
                                                downloadingWhisperSize = null
                                                whisperDownloadProgress = 0f
                                            },
                                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                        ) { Text(getText(R.string.cancel)) }
                                    }
                                }
                                isActive -> {
                                    {
                                        TooltipFilledTonalIconButton(
                                            description = getText(R.string.delete),
                                            onClick = { whisperSizeToDelete = size },
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        ) { Icon(Icons.Default.Delete, getText(R.string.delete)) }
                                    }
                                }
                                else -> null
                            },
                            modifier = if (rowClickable) {
                                Modifier.clickable { whisperSizeToDownload = size }
                            } else {
                                Modifier
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                        if (index < WhisperModelSize.entries.size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
    }
}

@Composable
private fun CustomizationCategoryContent(
    viewModel: FlashcardViewModel,
    screenContentWidth: androidx.compose.ui.unit.Dp,
    onShowCustomThemeDialog: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val themeMode by viewModel.themeMode.collectAsState()
    val useSystemTheme by viewModel.useSystemTheme.collectAsState()
    val spacingMode by viewModel.spacingMode.collectAsState()
    val currentViewModeInt by viewModel.deckViewMode.collectAsState()
    val currentViewMode = if (currentViewModeInt == 1) DeckViewMode.TREE else DeckViewMode.GRID
    val storedDeckSetsDisplayMode by viewModel.deckSetsDisplayMode.collectAsState()
    val deckSetsDisplayMode = DeckSetsDisplayMode.resolve(storedDeckSetsDisplayMode, windowWidthSizeClass, windowHeightSizeClass)
    val treeLayoutPrefState by viewModel.treeLayoutModeState.collectAsState()
    val storedTreeLayoutMode = (treeLayoutPrefState as? FlashcardViewModel.TreeLayoutPrefState.Loaded)?.mode
    val resolvedTreeLayoutMode = net.ericclark.studiare.data.TreeLayoutMode.resolve(
        storedTreeLayoutMode,
        windowWidthSizeClass,
        windowHeightSizeClass
    )
    val savedColumnSplitStop by viewModel.decksColumnSplitStop.collectAsState()
    val reduceMotion by viewModel.reduceMotion.collectAsState()
    val disableCardFlipAnimations by viewModel.disableCardFlipAnimations.collectAsState()
    val alwaysOpenBulkEditor by viewModel.alwaysOpenBulkEditor.collectAsState()
    val sideSheetOnLeft by viewModel.sideSheetOnLeft.collectAsState()
    val startupTab by viewModel.startupTab.collectAsState()
    // 1 here is just a harmless placeholder for the brief not-yet-loaded instant before the real
    // DataStore-persisted value arrives, matching DataAndPreferences' own real default.
    val stopwatchDisplayUpdateSeconds by viewModel.stopwatchDisplayUpdateSeconds.collectAsState()
    val stopwatchDisplayUpdateSecondsOrDefault = stopwatchDisplayUpdateSeconds ?: 1
    val isDesktopWidth = LocalIsDesktopWidth.current
    val effectiveDecksWidth = if (screenContentWidth > 0.dp) {
        screenContentWidth
    } else {
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    }
    val deckTileMetrics = net.ericclark.studiare.screens.UI_Components.rememberDeckTileMetrics(dimensions)
    val column1SnapWidths = remember(
        effectiveDecksWidth,
        deckTileMetrics.fullActionsDeckWidth,
        dimensions.spacingLarge,
        dimensions.paddingLarge
    ) {
        net.ericclark.studiare.screens.UI_Components.computeDecksColumnSnapWidths(
            screenWidth = effectiveDecksWidth,
            dimensions = dimensions,
            columnTileWidth = deckTileMetrics.fullActionsDeckWidth
        )
    }
    val canSplitColumns = isDesktopWidth && column1SnapWidths.isNotEmpty()
    val activeColumnStopIndex = if (column1SnapWidths.isEmpty()) 0
        else (savedColumnSplitStop?.takeIf { it >= 0 } ?: 1).coerceIn(0, column1SnapWidths.lastIndex)

    // Wide/two-pane settings layout only — the single-column phone accordion below
    // keeps its original stacked (label above, control below) rows unchanged.
    val isWideSettingsLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    Column {
        // --- Theme ---
        Text(getText(R.string.theme), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = dimensions.paddingSmall))
        SettingsSegmentedSetting(
            // Always stacked (header above, switch row, then button group below), never paired
            // side-by-side with the header: this section has two separate controls (the switch
            // and the button group), not a single line that can sit beside a title.
            isWideScreen = false,
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.theme, dimensions.cornerRadiusMedium),
            title = {}
        ) { segmentedModifier ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = segmentedModifier.fillMaxWidth().padding(bottom = dimensions.spacingSmall)
            ) {
                Text(getText(R.string.use_system_theme), style = MaterialTheme.typography.bodyLarge)
                StudiareSwitch(checked = useSystemTheme, onCheckedChange = { viewModel.setUseSystemTheme(it) })
            }
            val themes = listOf(
                getText(R.string.light_mode) to 0,
                getText(R.string.dark_mode) to 1,
                getText(R.string.bw_mode) to 2,
                getText(R.string.custom) to 3
            )
            // While following the system theme, the group shows whichever of Light/Dark is
            // actually in effect right now (not whatever was last manually picked) — Light and
            // Dark are the only two the system can resolve to, so B&W/Custom never highlight here.
            val displayedThemeMode = if (useSystemTheme) {
                if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT
            } else themeMode
            ConnectedButtonGroup(
                items = themes.map { it.second },
                selected = displayedThemeMode,
                onSelected = { mode -> if (mode == 3) onShowCustomThemeDialog() else viewModel.setThemeMode(mode) },
                labelFor = { mode -> themes.first { it.second == mode }.first },
                iconFor = { mode, checked ->
                    if (mode == 3 && checked) {
                        Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit_custom_theme), modifier = Modifier.size(ToggleButtonDefaults.IconSize))
                    } else if (checked) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
                    }
                },
                modifier = segmentedModifier.padding(bottom = dimensions.spacingMedium),
                equalWidth = false,
                enabled = !useSystemTheme
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingSmall))

        // --- Spacing ---
        Text(getText(R.string.spacing), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = dimensions.paddingSmall))
        val currentSpacingDesc = when(spacingMode) {
            0 -> getText(R.string.tighter_layout)
            1 -> getText(R.string.standard_material_3)
            2 -> getText(R.string.expressive_airy)
            else -> ""
        }
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.spacing, dimensions.cornerRadiusMedium),
            // The description (e.g. "Expressive (Airy)") is what the button group is paired
            // beside on wide screens — unlike the other sections, this one has no separate
            // control label distinct from it, and the header above is now its own standalone line.
            title = { Text(currentSpacingDesc, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            val spacings = listOf(
                getText(R.string.compact_mode) to 0,
                getText(R.string.normal_mode) to 1,
                getText(R.string.comfortable_mode) to 2
            )
            ConnectedButtonGroup(
                items = spacings.map { it.second },
                selected = spacingMode,
                onSelected = { viewModel.setSpacingMode(it) },
                labelFor = { mode -> spacings.first { it.second == mode }.first },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

        // --- Layout Header --- (Home view + gated view-specific layout controls + app-wide layout)
        Text(getText(R.string.layout_header), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = dimensions.paddingSmall))

        // Home View: Tiles vs Tree — gates Display Sets / Column Layout vs Tree Layout below,
        // mirrored with the Home side sheet's Layout tab.
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.home_view_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.home_view, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.home_view), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(DeckViewMode.GRID, DeckViewMode.TREE),
                selected = currentViewMode,
                onSelected = { newMode ->
                    viewModel.setDeckViewMode(if (newMode == DeckViewMode.GRID) 0 else 1)
                },
                labelFor = { mode ->
                    if (mode == DeckViewMode.GRID) getText(R.string.tiles_view_label)
                    else getText(R.string.tree_view_label)
                },
                alwaysShowIcon = true,
                iconFor = { mode, checked ->
                    val isGrid = mode == DeckViewMode.GRID
                    net.ericclark.studiare.components.MaterialSymbol(
                        codepoint = if (isGrid) net.ericclark.studiare.components.MaterialSymbols.CARDS_STACK
                        else net.ericclark.studiare.components.MaterialSymbols.ACCOUNT_TREE,
                        contentDescription = null,
                        fill = if (checked) 1f else 0f,
                        size = ToggleButtonDefaults.IconSize
                    )
                },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        AnimatedContent(
            targetState = currentViewMode,
            transitionSpec = {
                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
            },
            label = "settingsHomeLayoutGatedControls"
        ) { selectedViewMode ->
            if (selectedViewMode == DeckViewMode.GRID) {
                Column {
                    SettingsSegmentedSetting(
                        isWideScreen = isWideSettingsLayout,
                        description = getText(R.string.display_sets_desc),
                        modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.display_sets, dimensions.cornerRadiusMedium),
                        title = { Text(getText(R.string.display_sets), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
                    ) { segmentedModifier ->
                        ConnectedButtonGroup(
                            items = listOf(DeckSetsDisplayMode.OFF, DeckSetsDisplayMode.UNDER_DECKS, DeckSetsDisplayMode.BESIDE_DECKS),
                            selected = deckSetsDisplayMode,
                            onSelected = { viewModel.setDeckSetsDisplayMode(it) },
                            labelFor = { it.asString() },
                            modifier = segmentedModifier,
                            equalWidth = false
                        )
                    }

                    if (canSplitColumns && savedColumnSplitStop != null) {
                        Spacer(Modifier.height(dimensions.spacingMedium))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    rememberSettingsRowHighlight(
                                        viewModel,
                                        "customization",
                                        null,
                                        R.string.decks_column_layout_title,
                                        dimensions.cornerRadiusMedium
                                    )
                                )
                                .padding(vertical = dimensions.paddingSmall),
                            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            Text(getText(R.string.decks_column_layout_title), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                getText(R.string.decks_column_layout_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            net.ericclark.studiare.screens.UI_Components.ColumnLayoutSnapPicker(
                                snapStops = column1SnapWidths,
                                screenWidth = effectiveDecksWidth,
                                selectedStopIndex = if (savedColumnSplitStop == -1) -1 else activeColumnStopIndex,
                                onSelectStop = { idx -> viewModel.setDecksColumnSplitStop(idx) },
                                showContainer = false,
                                includeSingleOption = true,
                                showTitle = false,
                                wrapFlow = true,
                                horizontalAlignment = Alignment.Start
                            )
                        }
                    }
                }
            } else {
                val canUseHorizontalTree = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
                val treeOptions = if (canUseHorizontalTree) {
                    listOf(
                        net.ericclark.studiare.data.TreeLayoutMode.VERTICAL,
                        net.ericclark.studiare.data.TreeLayoutMode.HORIZONTAL,
                        net.ericclark.studiare.data.TreeLayoutMode.PANES
                    )
                } else {
                    listOf(
                        net.ericclark.studiare.data.TreeLayoutMode.VERTICAL,
                        net.ericclark.studiare.data.TreeLayoutMode.PANES
                    )
                }
                SettingsSegmentedSetting(
                    isWideScreen = isWideSettingsLayout,
                    description = getText(R.string.tree_layout_desc),
                    modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.tree_layout, dimensions.cornerRadiusMedium),
                    title = { Text(getText(R.string.tree_layout), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
                ) { segmentedModifier ->
                    ConnectedButtonGroup(
                        items = treeOptions,
                        selected = resolvedTreeLayoutMode,
                        onSelected = { mode -> viewModel.setTreeLayoutMode(mode) },
                        labelFor = { mode ->
                            when (mode) {
                                net.ericclark.studiare.data.TreeLayoutMode.VERTICAL -> getText(R.string.tree_layout_vertical)
                                net.ericclark.studiare.data.TreeLayoutMode.HORIZONTAL -> getText(R.string.tree_layout_horizontal)
                                net.ericclark.studiare.data.TreeLayoutMode.PANES -> getText(R.string.tree_layout_panes)
                            }
                        },
                        alwaysShowIcon = true,
                        iconFor = { mode, checked ->
                            val codepoint = when (mode) {
                                net.ericclark.studiare.data.TreeLayoutMode.VERTICAL -> net.ericclark.studiare.components.MaterialSymbols.LAN
                                net.ericclark.studiare.data.TreeLayoutMode.HORIZONTAL -> net.ericclark.studiare.components.MaterialSymbols.ACCOUNT_TREE
                                net.ericclark.studiare.data.TreeLayoutMode.PANES -> net.ericclark.studiare.components.MaterialSymbols.VIEW_WEEK
                            }
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = codepoint,
                                contentDescription = null,
                                fill = if (checked) 1f else 0f,
                                size = ToggleButtonDefaults.IconSize
                            )
                        },
                        modifier = segmentedModifier,
                        equalWidth = false
                    )
                }
            }
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.side_sheet_position_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.side_sheet_position, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.side_sheet_position), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(true, false),
                selected = sideSheetOnLeft,
                onSelected = { viewModel.setSideSheetOnLeft(it) },
                labelFor = { if (it) getText(R.string.left) else getText(R.string.right) },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.startup_tab_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.startup_tab, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.startup_tab), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(StartupTab.HOME, StartupTab.PINNED, StartupTab.RECENTS),
                selected = startupTab,
                onSelected = { viewModel.setStartupTab(it) },
                labelFor = { it.asString() },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        // Only meaningful once the side sheet is actually docked (standard, not modal) - a modal
        // sheet is only ever open while being actively looked at, so there's no "distracting
        // ticking number in the background" problem for this to solve there.
        if (isDesktopWidth) {
            var showStopwatchFrequencyDialog by remember { mutableStateOf(false) }
            Spacer(Modifier.height(dimensions.spacingMedium))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(rememberSettingsRowHighlight(viewModel, "customization", null, R.string.stopwatch_display_frequency, dimensions.cornerRadiusMedium))
                    .clickable { showStopwatchFrequencyDialog = true }
                    .padding(vertical = dimensions.paddingSmall)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(getText(R.string.stopwatch_display_frequency), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stopwatchDisplayFrequencySummaryText(stopwatchDisplayUpdateSecondsOrDefault),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showStopwatchFrequencyDialog = true }) { Text(getText(R.string.edit)) }
            }
            if (showStopwatchFrequencyDialog) {
                StopwatchDisplayFrequencyDialog(
                    currentSeconds = stopwatchDisplayUpdateSecondsOrDefault,
                    onConfirm = {
                        viewModel.setStopwatchDisplayUpdateSeconds(it)
                        showStopwatchFrequencyDialog = false
                    },
                    onDismiss = { showStopwatchFrequencyDialog = false }
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))
        Text(getText(R.string.motion_header), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = dimensions.paddingSmall))
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.reduce_motion_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.reduce_motion, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.reduce_motion), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(true, false),
                selected = reduceMotion,
                onSelected = { viewModel.setReduceMotion(it) },
                labelFor = { if (it) getText(R.string.on) else getText(R.string.off) },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.disable_card_flip_animations_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.disable_card_flip_animations, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.disable_card_flip_animations), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(true, false),
                selected = disableCardFlipAnimations,
                onSelected = { viewModel.setDisableCardFlipAnimations(it) },
                labelFor = { if (it) getText(R.string.on) else getText(R.string.off) },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingSmall))
        Text(getText(R.string.editor_header), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = dimensions.paddingSmall))
        SettingsSegmentedSetting(
            isWideScreen = isWideSettingsLayout,
            description = getText(R.string.always_open_bulk_editor_desc),
            modifier = rememberSettingsRowHighlight(viewModel, "customization", null, R.string.always_open_bulk_editor, dimensions.cornerRadiusMedium),
            title = { Text(getText(R.string.always_open_bulk_editor), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp)) }
        ) { segmentedModifier ->
            ConnectedButtonGroup(
                items = listOf(false, true),
                selected = alwaysOpenBulkEditor,
                onSelected = { viewModel.setAlwaysOpenBulkEditor(it) },
                labelFor = { if (it) getText(R.string.bulk_editor) else getText(R.string.simple_editor) },
                modifier = segmentedModifier,
                equalWidth = false
            )
        }
    }
}

@Composable
private fun BackupSyncCategoryContent(
    viewModel: FlashcardViewModel,
    isImportingJson: Boolean,
    jsonPickerLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    snackbarHostState: SnackbarHostState
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val context = LocalContext.current
    val isBackendConnected by viewModel.isBackendConnected.collectAsState()
    val isUserAnonymous by viewModel.isUserAnonymous.collectAsState()
    val backendProjectId by viewModel.backendProjectId.collectAsState()
    val isSyncSetupPending by viewModel.isSyncSetupPending.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val hasPendingChanges by viewModel.hasPendingChanges.collectAsState()
    val syncDecksAndCards by viewModel.syncDecksAndCards.collectAsState()
    val syncReviewData by viewModel.syncReviewData.collectAsState()
    val syncSavedSessions by viewModel.syncSavedSessions.collectAsState()
    val syncOnlyOnWifi by viewModel.syncOnlyOnWifi.collectAsState()

    val isWideSettingsLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val scope = rememberCoroutineScope()

    // Where deck media (photos/audio/video attached to cards) is stored — an entirely separate
    // concern from the backup destination below (where exported backups are written to). This
    // section only moves/renames media files and rewrites card/deck references to them; it never
    // touches backup settings.
    var isChangingExistingMediaFolder by remember { mutableStateOf(false) }
    var mediaFolderMigrationProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val mediaFolderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            if (isChangingExistingMediaFolder) {
                mediaFolderMigrationProgress = 0 to 0
                viewModel.migrateMediaFolder(
                    context = context,
                    newFolderUri = uri.toString(),
                    onProgress = { copied, total -> mediaFolderMigrationProgress = copied to total },
                    onResult = { result ->
                        mediaFolderMigrationProgress = null
                        val message = when (result) {
                            is FlashcardViewModel.MediaFolderMigrationResult.Success,
                            is FlashcardViewModel.MediaFolderMigrationResult.NothingToMigrate -> context.getString(R.string.media_folder_migration_success)
                            is FlashcardViewModel.MediaFolderMigrationResult.Failed -> context.getString(R.string.media_folder_migration_failed, result.reason)
                        }
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                )
            } else {
                viewModel.setMediaFolderUri(uri.toString())
            }
        }
    }
    // Only shown for a first-time grant — "Change Folder" (the user already has one and knows
    // what it's for) skips straight to the picker, same as everywhere else that reuses an
    // existing grant without re-explaining it.
    var showMediaFolderExplainer by remember { mutableStateOf(false) }
    if (showMediaFolderExplainer) {
        MediaFolderExplainerDialog(
            onConfirm = {
                showMediaFolderExplainer = false
                isChangingExistingMediaFolder = false
                mediaFolderPickerLauncher.launch(null)
            },
            onDismiss = { showMediaFolderExplainer = false }
        )
    }
    if (mediaFolderMigrationProgress != null) {
        val (copied, total) = mediaFolderMigrationProgress!!
        AnimatedDialog(onDismissRequest = {}, dismissOnScrimClick = false) {
            Surface(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 400.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    Text(
                        if (total > 0) context.getString(R.string.media_folder_migrating_progress, copied, total) else getText(R.string.media_folder_migrating),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    Column(modifier = rememberSettingsRowHighlight(viewModel, "backup", null, R.string.media_storage_header, dimensions.cornerRadiusMedium)) {
        Text(getText(R.string.media_storage_header), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            getText(R.string.media_storage_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(dimensions.spacingSmall))

        val mediaFolderUri by viewModel.mediaFolderUri.collectAsState()
        val hasMediaFolder = net.ericclark.studiare.components.MediaStorageUtils.hasPersistedFolderAccess(context, mediaFolderUri)
        val mediaFolderName = mediaFolderUri?.takeIf { hasMediaFolder }?.let { uriString ->
            val uri = android.net.Uri.parse(uriString)
            formatTreeUriPath(context, uri) ?: runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
        }
        Text(
            mediaFolderName ?: getText(R.string.media_folder_not_chosen),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        FilledTonalButton(
            onClick = {
                if (hasMediaFolder) {
                    isChangingExistingMediaFolder = true
                    mediaFolderPickerLauncher.launch(null)
                } else {
                    showMediaFolderExplainer = true
                }
            },
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(if (hasMediaFolder) getText(R.string.change_media_folder) else getText(R.string.choose_media_folder)) }
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

    Text(
        getText(R.string.cloud_sync_section_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = dimensions.paddingSmall)
    )

    if (!isBackendConnected) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.CloudOff, null, modifier = Modifier.size(48.dp), tint = Color.Gray)
            Spacer(Modifier.height(dimensions.spacingMedium))
            Text(
                "Set up your own backend to safely sync your data across all your devices.",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = dimensions.paddingSmall)
            )
            TextButton(
                onClick = {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/ericdonaldclark/Studiare"))
                    context.startActivity(intent)
                },
                modifier = Modifier.padding(top = 8.dp),
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Text(getText(R.string.learn_firebase_setup))
            }
            Spacer(Modifier.height(dimensions.spacingMedium))
            if (isImportingJson) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(8.dp))
                Text(getText(R.string.connecting_to_firebase), style = MaterialTheme.typography.bodyMedium)
            } else {
                Button(
                    onClick = { jsonPickerLauncher.launch("application/json") },
                    modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp),
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    Text(getText(R.string.import_firebase_config))
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            var showBackendInfo by remember { mutableStateOf(false) }
            SuggestionChip(
                onClick = { showBackendInfo = true },
                label = { Text(getText(R.string.backend_set_up)) },
                icon = { Icon(Icons.Default.Info, null) },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                border = null
            )

            if (showBackendInfo) {
                AnimatedDialog(onDismissRequest = { showBackendInfo = false }) {
                    Surface(
                        modifier = Modifier.dialogKeyboardNav(onDismiss = { showBackendInfo = false }),
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp
                    ) {
                        Column(modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 560.dp)) {
                            Text(getText(R.string.firebase_details), style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(dimensions.spacingSmall))
                            Text(stringResource(R.string.project_id_format, backendProjectId ?: getText(R.string.unknown)), style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(dimensions.spacingLarge))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { showBackendInfo = false },
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                    modifier = Modifier.withShortcut(Key.Escape, "Esc") { showBackendInfo = false }
                                ) { Text(getText(R.string.close_capitalized)) }
                            }
                        }
                    }
                }
            }

            if (isSyncSetupPending) {
                CircularWavyProgressIndicator()
                Spacer(Modifier.height(dimensions.spacingMedium))
                Text(getText(R.string.finishing_sync), style = MaterialTheme.typography.bodyLarge)
            } else {
                if (isUserAnonymous) {
                    var showAuthDialog by remember { mutableStateOf(false) }

                    if (showAuthDialog) {
                        var emailInput by remember { mutableStateOf("") }
                        var passwordInput by remember { mutableStateOf("") }

                        AnimatedDialog(onDismissRequest = { showAuthDialog = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                            Surface(
                                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                modifier = Modifier
                                    .widthIn(min = 280.dp, max = 560.dp)
                                    .directionalFormKeyboardNav(
                                        autoFocusOnMount = true,
                                        onPreviewKey = { event ->
                                            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                                EscapeKeyGuard.suppressNextKeyUp = true
                                                showAuthDialog = false
                                                true
                                            } else false
                                        }
                                    )
                            ) {
                                Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                                    Text(getText(R.string.sync_account), style = MaterialTheme.typography.headlineSmall)
                                    Spacer(Modifier.height(dimensions.spacingMedium))
                                    val authFieldShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(getText(R.string.sync_account_desc))
                                        OutlinedTextField(
                                            value = emailInput,
                                            onValueChange = { emailInput = it },
                                            label = { Text(getText(R.string.email)) },
                                            singleLine = true,
                                            shape = authFieldShape,
                                            modifier = Modifier.fillMaxWidth().singleLineKeyboardField(authFieldShape)
                                        )
                                        OutlinedTextField(
                                            value = passwordInput,
                                            onValueChange = { passwordInput = it },
                                            label = { Text(getText(R.string.password)) },
                                            singleLine = true,
                                            shape = authFieldShape,
                                            modifier = Modifier.fillMaxWidth().singleLineKeyboardField(authFieldShape),
                                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                                        )
                                    }
                                    Spacer(Modifier.height(dimensions.spacingLarge))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { showAuthDialog = false }, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) { Text(getText(R.string.cancel)) }
                                        Spacer(Modifier.width(dimensions.spacingSmall))
                                        Button(
                                            onClick = {
                                                if (emailInput.isNotBlank() && passwordInput.isNotBlank()) {
                                                    viewModel.linkEmailAccount(emailInput, passwordInput, context)
                                                    showAuthDialog = false
                                                }
                                            },
                                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                        ) { Text(getText(R.string.submit)) }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        "Create an account on your backend to link your devices and secure your data.",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = dimensions.paddingMedium)
                    )
                    val connectInteractionSource = remember { MutableInteractionSource() }
                    Button(
                        onClick = { showAuthDialog = true },
                        interactionSource = connectInteractionSource,
                        modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(connectInteractionSource),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.create_log_in_sync_account))
                    }

                    OutlinedButton(
                        onClick = { viewModel.removeBackendConnection() },
                        modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).padding(top = dimensions.spacingSmall),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.remove_firebase_setup))
                    }
                } else {
                    Text(
                        getText(R.string.data_synced_desc),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = dimensions.paddingMedium)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        modifier = Modifier.fillMaxWidth().padding(bottom = dimensions.paddingMedium)
                    ) {
                        Column(
                            modifier = Modifier.padding(dimensions.paddingMedium),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AnimatedContent(
                                targetState = isSyncing,
                                transitionSpec = {
                                    (slideInVertically() + fadeIn() + expandVertically()).togetherWith(
                                        slideOutVertically() + fadeOut() + shrinkVertically()
                                    )
                                },
                                label = "syncStatusTransition"
                            ) { syncing ->
                                if (syncing) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularWavyProgressIndicator(modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = getText(R.string.syncing_with_cloud),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val statusText = if (hasPendingChanges) getText(R.string.pending_changes_upload) else getText(R.string.all_data_backed_up)
                                        val icon = if (hasPendingChanges) Icons.Default.CloudUpload else Icons.Default.CloudDone
                                        val tint = if (hasPendingChanges) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(dimensions.spacingSmall))
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = tint
                                            )
                                        }
                                        Text(
                                            text = getText(R.string.sync_automatically_minimized),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                                        )

                                        val syncInteractionSource = remember { MutableInteractionSource() }
                                        FilledTonalButton(
                                            onClick = { viewModel.triggerSync() },
                                            interactionSource = syncInteractionSource,
                                            modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 56.dp).pressSquish(syncInteractionSource),
                                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(dimensions.spacingSmall))
                                            Text(getText(R.string.sync_now))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.signOut() },
                        modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = dimensions.paddingSmall),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.log_out_only))
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.signOut()
                            viewModel.removeBackendConnection()
                        },
                        modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f).defaultMinSize(minHeight = 36.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        Text(getText(R.string.log_out_remove_setup))
                    }
                }
            }

            // Sync Toggles Section ---
            HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    getText(R.string.sync_preferences),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = dimensions.paddingSmall)
                )

                // Toggle 1: Decks and Cards
                val syncDecksInteractionSource = remember { MutableInteractionSource() }
                ListItem(
                    headlineContent = { Text(getText(R.string.sync_decks_cards)) },
                    supportingContent = { Text(getText(R.string.sync_decks_cards_desc)) },
                    trailingContent = {
                        StudiareSwitch(
                            checked = syncDecksAndCards,
                            onCheckedChange = { viewModel.setSyncDecksAndCards(it) }
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSquish(syncDecksInteractionSource)
                        .clickable(
                            interactionSource = syncDecksInteractionSource,
                            indication = LocalIndication.current
                        ) { viewModel.setSyncDecksAndCards(!syncDecksAndCards) }
                        .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.sync_decks_cards, dimensions.cornerRadiusMedium))
                )

                // Toggle 2: Review Data
                val syncReviewInteractionSource = remember { MutableInteractionSource() }
                ListItem(
                    headlineContent = { Text(getText(R.string.sync_review_data)) },
                    supportingContent = { Text(getText(R.string.sync_review_data_desc)) },
                    trailingContent = {
                        StudiareSwitch(
                            checked = syncReviewData,
                            onCheckedChange = { viewModel.setSyncReviewData(it) }
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSquish(syncReviewInteractionSource)
                        .clickable(
                            interactionSource = syncReviewInteractionSource,
                            indication = LocalIndication.current
                        ) { viewModel.setSyncReviewData(!syncReviewData) }
                        .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.sync_review_data, dimensions.cornerRadiusMedium))
                )

                // Toggle 3: Saved Sessions
                val syncSessionsInteractionSource = remember { MutableInteractionSource() }
                ListItem(
                    headlineContent = { Text(getText(R.string.sync_saved_sessions)) },
                    supportingContent = { Text(getText(R.string.sync_saved_sessions_desc)) },
                    trailingContent = {
                        StudiareSwitch(
                            checked = syncSavedSessions,
                            onCheckedChange = { viewModel.setSyncSavedSessions(it) }
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSquish(syncSessionsInteractionSource)
                        .clickable(
                            interactionSource = syncSessionsInteractionSource,
                            indication = LocalIndication.current
                        ) { viewModel.setSyncSavedSessions(!syncSavedSessions) }
                        .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.sync_saved_sessions, dimensions.cornerRadiusMedium))
                )

                // Data Usage Section
                HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        getText(R.string.data_usage),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = dimensions.paddingSmall)
                    )

                    val syncWifiInteractionSource = remember { MutableInteractionSource() }
                    ListItem(
                        headlineContent = { Text(getText(R.string.sync_wifi_only)) },
                        supportingContent = { Text(getText(R.string.sync_wifi_only_desc)) },
                        trailingContent = {
                            StudiareSwitch(
                                checked = syncOnlyOnWifi,
                                onCheckedChange = { viewModel.setSyncOnlyOnWifi(it) }
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressSquish(syncWifiInteractionSource)
                            .clickable(
                                interactionSource = syncWifiInteractionSource,
                                indication = LocalIndication.current
                            ) { viewModel.setSyncOnlyOnWifi(!syncOnlyOnWifi) }
                            .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.sync_wifi_only, dimensions.cornerRadiusMedium))
                    )
                }
            }
        }
    }

    AutomaticBackupsSection(viewModel)
}

/**
 * Scheduled automatic export of all decks to a local folder or the user's own Google Drive (a
 * single destination, chosen via a segmented button — not independent toggles) — distinct from
 * the Firebase sync UI above (hence rendered regardless of backend-connection state). None of
 * this content is hidden behind the master toggle: that toggle only controls whether the periodic
 * schedule runs, so the interval/destination/retention are always visible and configurable, and
 * "Back up now" always works regardless of its state. The Drive consent flow mirrors the existing
 * SAF `CreateDocument` launchers elsewhere in the app (an Activity-scoped launcher that resolves a
 * pending intent only when first-time consent is needed).
 */
@Composable
private fun AutomaticBackupsSection(viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val isWideSettingsLayout = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scheduledBackupEnabled by viewModel.scheduledBackupEnabled.collectAsState()
    val backupNotificationsEnabled by viewModel.backupNotificationsEnabled.collectAsState()
    val intervalUnit by viewModel.scheduledBackupIntervalUnit.collectAsState()
    val intervalCount by viewModel.scheduledBackupIntervalCount.collectAsState()
    val backupDestination by viewModel.backupDestination.collectAsState()
    val localBackupFolderUri by viewModel.localBackupFolderUri.collectAsState()
    val backupRetentionCount by viewModel.backupRetentionCount.collectAsState()
    val backupLastRunAt by viewModel.backupLastRunAt.collectAsState()
    val backupLastRunSuccess by viewModel.backupLastRunSuccess.collectAsState()
    val backupLastRunFailureReason by viewModel.backupLastRunFailureReason.collectAsState()
    val driveBackupAccountEmail by viewModel.driveBackupAccountEmail.collectAsState()
    val driveBackupFolderId by viewModel.driveBackupFolderId.collectAsState()
    val driveBackupNeedsReauth by viewModel.driveBackupNeedsReauth.collectAsState()

    var isConnectingDrive by remember { mutableStateOf(false) }

    val intervalUnitOptions = remember { listOf(BackupIntervalUnit.HOURS, BackupIntervalUnit.DAYS, BackupIntervalUnit.WEEKS, BackupIntervalUnit.MONTHS) }

    fun finishDriveConnect(authResult: AuthorizationResult?) {
        val accessToken = authResult?.accessToken
        if (accessToken == null) {
            isConnectingDrive = false
            return
        }
        scope.launch {
            val email = DriveBackupClient.fetchAccountEmail(accessToken)
            val folderId = DriveBackupClient.ensureBackupFolder(accessToken, driveBackupFolderId)
            if (email != null && folderId != null) {
                viewModel.setDriveBackupAccountEmail(email)
                viewModel.setDriveBackupFolderId(folderId)
            }
            isConnectingDrive = false
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            finishDriveConnect(DriveBackupClient.resultFromIntent(context, data))
        } else {
            isConnectingDrive = false
        }
    }

    fun startDriveConnect() {
        isConnectingDrive = true
        scope.launch {
            val authResult = DriveBackupClient.authorize(context)
            if (authResult == null) {
                isConnectingDrive = false
                return@launch
            }
            if (authResult.hasResolution()) {
                val pendingIntent = authResult.pendingIntent
                if (pendingIntent != null) {
                    driveConsentLauncher.launch(IntentSenderRequest.Builder(pendingIntent).build())
                } else {
                    isConnectingDrive = false
                }
            } else {
                finishDriveConnect(authResult)
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.setLocalBackupFolderUri(uri.toString())
        }
    }

    val manualBackupWorkInfosLiveData = remember(context) {
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(ScheduledBackupWorker.MANUAL_WORK_NAME)
    }
    val manualBackupWorkInfos by manualBackupWorkInfosLiveData.observeAsState(emptyList())
    val isBackupRunning = manualBackupWorkInfos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }

    val backupFormat by viewModel.backupFormat.collectAsState()
    val backupDeckIds by viewModel.backupDeckIds.collectAsState()
    val backupIncludeMetadata by viewModel.backupIncludeMetadata.collectAsState()
    val allDecksWithCards by viewModel.allDecks.observeAsState(emptyList())
    var showContentDialog by remember { mutableStateOf(false) }

    if (showContentDialog) {
        val initialDeckIds = remember(backupDeckIds) {
            backupDeckIds?.let { json ->
                runCatching {
                    val array = org.json.JSONArray(json)
                    (0 until array.length()).map { array.getString(it) }.toSet()
                }.getOrNull()
            }
        }
        ExportDecksDialog(
            decks = allDecksWithCards,
            onDismiss = { showContentDialog = false },
            onExport = { selectedDecks, format, includeMetadata ->
                val allDeckIds = allDecksWithCards.map { it.deck.id }.toSet()
                val selectedIds = selectedDecks.map { it.deck.id }
                // Selecting literally everything currently available is saved as "all decks" (null)
                // rather than a frozen snapshot, so decks added later are still included by default.
                val deckIdsToSave = if (selectedIds.toSet() == allDeckIds) null else selectedIds
                viewModel.setScheduledBackupContent(format, deckIdsToSave, includeMetadata)
                showContentDialog = false
            },
            actionLabel = getText(R.string.apply),
            initialFormat = backupFormat,
            initialSelectedDeckIds = initialDeckIds,
            initialIncludeMetadata = backupIncludeMetadata,
            title = getText(R.string.select_format_and_content)
        )
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingMedium))

    Text(
        getText(R.string.automatic_backups),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = dimensions.paddingSmall)
    )
    Column {
        Text(
            getText(R.string.automatic_backups_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.setScheduledBackupEnabled(!scheduledBackupEnabled) }
                .padding(vertical = dimensions.paddingSmall)
                .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.scheduled_backup_enable, dimensions.cornerRadiusMedium))
        ) {
            Text(getText(R.string.scheduled_backup_enable), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            StudiareSwitch(checked = scheduledBackupEnabled, onCheckedChange = { viewModel.setScheduledBackupEnabled(it) })
        }

        // Shown even while automatic backups are off (rather than hidden) so the setting is
        // discoverable ahead of time, but disabled then since there's nothing to notify about.
        // Gated through rememberNotificationGatedToggle so turning this ON when the app doesn't
        // have POST_NOTIFICATIONS yet asks for it first (same ask-then-explain-then-system-
        // settings flow as NotificationPermissionRow), instead of silently flipping a setting that
        // would never actually post anything - see BackupResultNotifier's own permission check.
        val (gatedBackupNotificationsEnabled, onBackupNotificationsCheckedChange) =
            net.ericclark.studiare.screens.UI_Components.rememberNotificationGatedToggle(
                checked = backupNotificationsEnabled,
                onCheckedChange = { viewModel.setBackupNotificationsEnabled(it) }
            )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = scheduledBackupEnabled) { onBackupNotificationsCheckedChange(!gatedBackupNotificationsEnabled) }
                .padding(vertical = dimensions.paddingSmall)
                .then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.backup_notifications_toggle, dimensions.cornerRadiusMedium))
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    getText(R.string.backup_notifications_toggle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (scheduledBackupEnabled) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    getText(R.string.backup_notifications_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StudiareSwitch(
                checked = gatedBackupNotificationsEnabled,
                onCheckedChange = onBackupNotificationsCheckedChange,
                enabled = scheduledBackupEnabled
            )
        }

        OutlinedButton(
            onClick = { showContentDialog = true },
            modifier = Modifier.fillMaxWidth().then(rememberSettingsRowHighlight(viewModel, "backup", null, R.string.select_format_and_content, dimensions.cornerRadiusButton)),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(getText(R.string.select_format_and_content)) }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = dimensions.spacingSmall)
        ) {
            val formatLabel = when (backupFormat) {
                "CSV" -> getText(R.string.format_csv)
                "ANKI_APKG" -> getText(R.string.format_apkg)
                "ANKI_COLPKG" -> getText(R.string.format_colpkg)
                else -> getText(R.string.format_json)
            }
            Text(
                stringResource(R.string.backup_format_label, formatLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (backupDeckIds == null && backupIncludeMetadata) getText(R.string.backup_content_all) else getText(R.string.backup_content_selected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column {
            Spacer(Modifier.height(dimensions.spacingSmall))
            Column(modifier = rememberSettingsRowHighlight(viewModel, "backup", null, R.string.backup_interval, dimensions.cornerRadiusMedium)) {
                Text(getText(R.string.backup_interval), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(dimensions.spacingSmall))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    BackupIntervalStepper(value = intervalCount, onValueChange = { viewModel.setScheduledBackupIntervalCount(it) })
                    ExpressiveDropdownMenuField(
                        options = intervalUnitOptions,
                        selectedOption = intervalUnit,
                        optionLabel = {
                            when (it) {
                                BackupIntervalUnit.HOURS -> getText(R.string.backup_interval_hours)
                                BackupIntervalUnit.WEEKS -> getText(R.string.backup_interval_weeks)
                                BackupIntervalUnit.MONTHS -> getText(R.string.backup_interval_months)
                                else -> getText(R.string.backup_interval_days)
                            }
                        },
                        onSelect = { viewModel.setScheduledBackupIntervalUnit(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(dimensions.spacingMedium))

            Text(
                getText(R.string.backup_destination),
                style = MaterialTheme.typography.bodyMedium,
                modifier = rememberSettingsRowHighlight(viewModel, "backup", null, R.string.backup_destination, dimensions.cornerRadiusMedium)
            )
            Spacer(Modifier.height(dimensions.spacingSmall))

            // Destination choice + whichever controls finish setting it up — grouped by a tonal
            // card (same soft-grouping pattern as the Firebase "data synced" status block above in
            // this screen) rather than a divider, since picking a destination and configuring it
            // is one step, not two separate sections.
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(dimensions.paddingMedium)) {
                    ConnectedButtonGroup(
                        items = listOf(BackupDestination.LOCAL, BackupDestination.DRIVE),
                        selected = backupDestination,
                        onSelected = { viewModel.setBackupDestination(it) },
                        labelFor = { if (it == BackupDestination.LOCAL) getText(R.string.local_backup) else getText(R.string.google_drive_backup) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(dimensions.spacingMedium))

                    if (backupDestination == BackupDestination.LOCAL) {
                        val folderName = localBackupFolderUri?.let { uriString ->
                            val uri = android.net.Uri.parse(uriString)
                            formatTreeUriPath(context, uri)
                                ?: runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { folderPickerLauncher.launch(null) },
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                            ) { Text(getText(R.string.choose_backup_folder)) }
                            Text(
                                folderName ?: getText(R.string.backup_folder_not_chosen),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = dimensions.spacingSmall)
                            )
                        }
                    } else {
                        when {
                            isConnectingDrive -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = dimensions.spacingSmall)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(dimensions.spacingSmall))
                                Text(getText(R.string.connect_google_drive))
                            }
                            driveBackupNeedsReauth -> {
                                // The explicit button that launches the Google Drive consent/setup flow,
                                // paired on the same row with why it's needed again.
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { startDriveConnect() },
                                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                    ) { Text(getText(R.string.connect_google_drive)) }
                                    Text(
                                        getText(R.string.drive_needs_reauth),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            driveBackupAccountEmail == null -> {
                                // The explicit button that launches the Google Drive consent/setup flow.
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Button(
                                        onClick = { startDriveConnect() },
                                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                    ) { Text(getText(R.string.connect_google_drive)) }
                                }
                            }
                            else -> {
                                Text(
                                    driveBackupAccountEmail.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    getText(R.string.drive_disconnect_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp, bottom = dimensions.spacingSmall)
                                )
                                OutlinedButton(
                                    onClick = { viewModel.disconnectDriveBackup() },
                                    modifier = Modifier.fillMaxWidth(if (isWideSettingsLayout) 0.5f else 1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                                ) { Text(getText(R.string.disconnect)) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(dimensions.spacingMedium))

            Column(modifier = rememberSettingsRowHighlight(viewModel, "backup", null, R.string.retention_header, dimensions.cornerRadiusMedium)) {
                Text(getText(R.string.retention_header), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    getText(R.string.retention_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                BackupIntervalStepper(
                    value = backupRetentionCount,
                    onValueChange = { viewModel.setBackupRetentionCount(it) },
                    min = BackupRetention.UNLIMITED,
                    max = 50,
                    skipZero = true,
                    valueLabel = { if (it == BackupRetention.UNLIMITED) getText(R.string.backup_retention_unlimited) else it.toString() }
                )
            }
            Spacer(Modifier.height(dimensions.spacingMedium))

            val backUpNowInteractionSource = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(getText(R.string.last_backup_status), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                        Text(formatTimestamp(backupLastRunAt, context), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        when (backupLastRunSuccess) {
                            true -> Icon(Icons.Default.CheckCircle, contentDescription = getText(R.string.backup_status_success), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            false -> Icon(Icons.Default.Error, contentDescription = getText(R.string.backup_status_failed), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            null -> {}
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { viewModel.triggerScheduledBackupNow() },
                    enabled = !isBackupRunning,
                    interactionSource = backUpNowInteractionSource,
                    modifier = Modifier.defaultMinSize(minHeight = 56.dp).pressSquish(backUpNowInteractionSource),
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) {
                    if (isBackupRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Text(getText(R.string.back_up_now))
                }
            }

            // The error icon is already shown next to the timestamp above - this just adds the
            // specific reason underneath it (see BackupFailureReason/ScheduledBackupManager).
            if (backupLastRunSuccess == false) {
                Spacer(Modifier.height(dimensions.spacingSmall))
                Text(
                    getText(backupLastRunFailureReason.explanationStringRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** The -/[value]/+ stepper row (see [CountPicker] for the fuller label+slider+presets version this borrows its look from). */
@Composable
private fun BackupIntervalStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    min: Int = 1,
    max: Int = 99,
    // Retention's stepper runs min=-1 (Unlimited) through positive counts — 0 backups kept is a
    // meaningless state (the run that just finished would delete itself), so stepping skips over it.
    skipZero: Boolean = false,
    valueLabel: @Composable (Int) -> String = { it.toString() }
) {
    val dimensions = LocalStudiareDimensions.current
    val nextDown = if (skipZero && value - 1 == 0) value - 2 else value - 1
    val nextUp = if (skipZero && value + 1 == 0) value + 2 else value + 1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
        TooltipFilledTonalIconButton(description = getText(R.string.decrease), onClick = { if (value > min) onValueChange(nextDown) }, enabled = value > min) {
            Icon(Icons.Default.Remove, getText(R.string.decrease))
        }
        EditableStepperPill(
            valueText = valueLabel(value),
            onCommit = { text ->
                text.toIntOrNull()?.let { raw ->
                    val clamped = raw.coerceIn(min, max)
                    onValueChange(if (skipZero && clamped == 0) 1 else clamped)
                }
            },
            // Digit-only keyboard can't type "-1" (Unlimited) or decimals, so in-range is enough here.
            isValid = { text -> text.toIntOrNull()?.let { it in min..max } == true },
            // Capped the same way CountPicker caps its own pill: an unweighted Row child still gets
            // the Row's full incoming max width, so without a cap the pill's inner fillMaxWidth Box
            // greedily claims that whole width - at both of this stepper's call sites that row sits
            // beside a Modifier.weight(1f) sibling (the interval-unit/retention-unit dropdown), which
            // this was squeezing down to nothing instead of sharing the row with it.
            modifier = Modifier.widthIn(max = 120.dp)
        )
        TooltipFilledTonalIconButton(description = getText(R.string.increase), onClick = { if (value < max) onValueChange(nextUp) }, enabled = value < max) {
            Icon(Icons.Default.Add, getText(R.string.increase))
        }
    }
}
