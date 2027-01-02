package net.ericclark.studiare.screens.Screens

import androidx.activity.compose.BackHandler
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.highlightFlash
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.EscapeKeyGuard
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import net.ericclark.studiare.screens.UI_Components.KeyboardFocusRingScope
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepVerticalListIndex
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import net.ericclark.studiare.components.*
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.LocalNavAnimatedVisibilityScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.TextField
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.mutableLongStateOf
import net.ericclark.studiare.R
import androidx.compose.ui.platform.LocalContext
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.screens.Dialogs.AdvancedDeckEditorDialog
import net.ericclark.studiare.screens.Dialogs.ClearCardDataConfirmDialog
import net.ericclark.studiare.screens.Dialogs.DuplicateWarningDialog
import net.ericclark.studiare.screens.Dialogs.RichTextEditorDialog
import net.ericclark.studiare.screens.Dialogs.UnsavedChangesDialog
import net.ericclark.studiare.screens.UI_Components.CardEditor
import net.ericclark.studiare.screens.UI_Components.CardSelectionTable
import net.ericclark.studiare.screens.UI_Components.CustomVerticalScrollbar
import net.ericclark.studiare.screens.UI_Components.LinkageSettingsDialog
import net.ericclark.studiare.screens.UI_Components.SelectionAction
import net.ericclark.studiare.screens.UI_Components.SelectionActionBar
import net.ericclark.studiare.screens.UI_Components.SelectionCountTile
import net.ericclark.studiare.screens.UI_Components.SortCardsDialog
import net.ericclark.studiare.screens.UI_Components.rememberSelectionController
import net.ericclark.studiare.screens.UI_Components.sortCardStates
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult

/**
 * A screen for creating a new deck or editing an existing one.
 * It provides fields for the deck name and a list of cards with fronts, backs, and difficulties.
 * @param navController The NavController for navigating back.
 * @param deckWithCards The existing deck to edit, or null if creating a new one.
 * @param viewModel The ViewModel providing data and business logic.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeckEditorScreen(
    navController: NavController,
    deckWithCards: DeckWithCards?,
    viewModel: FlashcardViewModel,
    cameFromMerge: Boolean = false
) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current

    // Defers the card list's genuinely expensive first composition (mapping every card into a
    // CardEditorState, one text field pair + difficulty/tags/etc. state per card) until after the
    // NavHost transition into this screen visually settles, instead of it swallowing the
    // transition whole — same proven pattern as SimpleEditorScreen.kt's grid/RecentsScreen.kt's
    // list. DEBUG-only: a release build's baseline profile already covers this screen's first
    // composition cost (verified for SimpleEditorScreen with a large deck), but a debug build is
    // always JIT-interpreted regardless of the baseline profile, so the risk is still real there.
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var mainContentReady by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        if (!BuildConfig.DEBUG) return@LaunchedEffect
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
        mainContentReady = true
    }

    // State for the deck name
    var deckName by remember { mutableStateOf(deckWithCards?.deck?.name ?: "") }

    // Settings → Deck Options' "All future decks"/"All current and future decks" choice — a
    // brand-new deck (deckWithCards == null) starts from this instead of the plain literals
    // below, whenever the user has saved one. Read once at first composition (same timing as
    // every other `?: literal` fallback here): it's a hot StateFlow that's already loaded its
    // persisted value well before the user ever reaches "create a new deck".
    val defaultDeckOptions = viewModel.defaultDeckOptions.value

    // State for deck settings
    var normalizationType by remember { mutableStateOf(deckWithCards?.deck?.normalizationType ?: defaultDeckOptions?.normalizationType ?: NormalizationType.NONE) }
    var textCorrections by remember { mutableStateOf(deckWithCards?.deck?.textCorrections ?: defaultDeckOptions?.textCorrections ?: TextCorrectionSettings()) }
    var sortType by remember { mutableStateOf(deckWithCards?.deck?.deckSortMode ?: defaultDeckOptions?.deckSortMode ?: DeckSortMode.DATE_ADDED_OLD_TO_NEW) }
    var sortPinnedCardsFirst by remember { mutableStateOf(deckWithCards?.deck?.sortPinnedCardsFirst ?: true) }
    var defaultPromptSide by remember { mutableStateOf(deckWithCards?.deck?.defaultPromptSide ?: defaultDeckOptions?.defaultPromptSide ?: CardSide.AUTO_BY_DECK) }

    // State for Languages (Default to system default if new, or load from deck)
    var frontLanguage by remember { mutableStateOf(deckWithCards?.deck?.frontLanguage ?: defaultDeckOptions?.frontLanguage ?: Locale.getDefault().language) }
    var backLanguage by remember { mutableStateOf(deckWithCards?.deck?.backLanguage ?: defaultDeckOptions?.backLanguage ?: Locale.getDefault().language) }

    // State for Note Templates and Advanced Editor
    // Keyed on the deck's id so that if `deckWithCards` is still null/loading on this screen's
    // first composition (e.g. the ViewModel's deck list hasn't finished loading yet) and then
    // resolves moments later, this re-initializes from the real saved templates instead of
    // permanently locking onto the empty-list fallback it saw on that first pass.
    var frontNoteTemplates by remember(deckWithCards?.deck?.id) { mutableStateOf(deckWithCards?.deck?.frontNoteTemplates ?: emptyList()) }
    var backNoteTemplates by remember(deckWithCards?.deck?.id) { mutableStateOf(deckWithCards?.deck?.backNoteTemplates ?: emptyList()) }
    var seedNewCardsFromTemplate by remember(deckWithCards?.deck?.id) { mutableStateOf(deckWithCards?.deck?.seedNewCardsFromTemplate ?: false) }
    var activeTemplateSetId by remember(deckWithCards?.deck?.id) { mutableStateOf(deckWithCards?.deck?.activeTemplateSetId) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAdvancedEditor by remember { mutableStateOf(false) }

    // Linkage State
    var linkageSettings by remember { mutableStateOf(deckWithCards?.deck?.linkageSettings ?: LinkageSettings()) }
    var showLinkageDialog by remember { mutableStateOf(false) }
    val isChildSet = deckWithCards?.deck?.parentDeckId != null

    // Rich Text Editor State
    var richTextCardIndex by remember { mutableStateOf<Int?>(null) }
    var richTextEditorTarget by remember { mutableStateOf<String?>(null) } // "front", "back", "frontNote_X", "backNote_X"
    var richTextInitialHtml by remember { mutableStateOf("") }
    var richTextTitle by remember { mutableStateOf("") }

    // State for the filter text to search for specific cards
    var filterText by remember { mutableStateOf("") }
    // Tags selected in the filter overlay's chip row — a card must carry at least one to pass
    // (OR across tags), same as filterText narrows further (AND with the text filter).
    var filterTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Difficulty (only one at a time, chosen via SetDifficultyDialog) and known/unknown
    // quick-filter buttons, same OR-within/AND-across-categories rule as filterTags.
    var filterDifficulty by remember { mutableStateOf<Int?>(null) }
    var filterKnownStates by remember { mutableStateOf<Set<Boolean>>(emptySet()) }
    // Whether the floating filter search bar (opened from the bottom toolbar) is showing
    var showFilterOverlay by remember { mutableStateOf(false) }
    val lazyListState = rememberLazyListState()
    // The selection table's own scroll state — deliberately NOT shared with lazyListState above.
    // Before the card-editor-list/selection-table swap was animated (see the AnimatedContent
    // below), only one of the two LazyColumns was ever actually composed at a time, so sharing one
    // LazyListState between them was harmless. AnimatedContent keeps the outgoing and incoming
    // content both composed for the length of the crossfade, which meant two LazyColumns were
    // briefly attached to the very same LazyListState at once — undefined behavior for that state,
    // and the cause of a stale extra row rendering behind the real ones after the first
    // enter/exit. Scroll position isn't synced between the two: selectionCards' own sort/filter can
    // already differ from the editor list's, so "same index" was never a reliable mapping anyway.
    val selectionLazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    // Multi-select (see the roadmap plan file's "App-wide multi-select" section). This screen's
    // cards are too large to usably select against one at a time, so it enters via a toolbar
    // button (see the floating toolbar below) into a compact table, not via long-press on a card
    // like every other multi-select screen.
    val selection = rememberSelectionController()
    BackHandler(enabled = selection.inSelectionMode) { selection.exit() }
    // Sort/filter while the selection table is open — deliberately separate from the deck's own
    // sortType/filterText above: these only reorder/narrow that table and reset once selection
    // mode is left, they never touch the deck's actual saved sort order.
    var selectionSortType by remember { mutableStateOf(sortType) }
    var selectionSortPinnedCardsFirst by remember { mutableStateOf(sortPinnedCardsFirst) }
    var selectionFilterText by remember { mutableStateOf("") }
    var selectionFilterTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionFilterDifficulty by remember { mutableStateOf<Int?>(null) }
    var selectionFilterKnownStates by remember { mutableStateOf<Set<Boolean>>(emptySet()) }
    var showSelectionSortDialog by remember { mutableStateOf(false) }
    var showSelectionFilterOverlay by remember { mutableStateOf(false) }
    // State for Language Dialog

    // State for the duplicate card warning dialog
    val editorDuplicateResult by viewModel.editorDuplicateResult.collectAsState()
    // The side sheet replacing the old standalone Deck Info/Deck Settings dialogs - same tabs
    // (Statistics/Sort/Settings/Shortcuts) as the Simple Editor's own sheet. New decks open
    // straight into the Settings tab so the user sets a name (and other properties) before
    // landing on the empty card list; otherwise it still opens by default (to Statistics) on
    // extended displays, where it docks as a standard, always-visible panel rather than a
    // dismissible modal.
    var deckEditorSheetTab by remember {
        mutableStateOf(
            when {
                deckWithCards == null || cameFromMerge -> net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.SETTINGS
                windowWidthSizeClass != WindowWidthSizeClass.Compact && viewModel.editorSideSheetOpen.value ->
                    net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.STATISTICS
                else -> null
            }
        )
    }
    var showTagDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    var showMoveDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    // Null hides the confirmation dialog; non-null is the captured id(s) to clear once confirmed.
    var showClearDataConfirmForSelection by remember { mutableStateOf<Set<String>?>(null) }
    var showDifficultyDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    var viewingCardState by remember { mutableStateOf<CardEditorState?>(null) }
    var showUseTemplateDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    // Set only when the Template Editor was opened via the Use Template dialog's "Open Template
    // Editor" button — Cancel/Save there should return to that dialog (with the same selection),
    // not to Deck Options, which is where this screen's *other* entry point (the gear icon) leads.
    var pendingUseTemplateIds by remember { mutableStateOf<Set<String>?>(null) }
    // True only for that very first auto-opened dialog — Cancel there abandons deck creation
    // entirely (navigates back) instead of just closing to reveal the empty editor. Cleared after
    // the first save so a later re-open (gear icon) cancels normally.
    var isInitialNewDeckDialog by remember { mutableStateOf(deckWithCards == null) }
    // State for showing the unsaved changes dialog
    var showUnsavedDialog by remember { mutableStateOf(false) }
    // What "Discard" does; defaults to a plain pop (back navigation) when null.
    var pendingDiscardAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Where saveAction() navigates to after a successful save, instead of its default pop — e.g.
    // the Simple Editor button's own unsaved-changes check needs "Save" to land in Simple Editor,
    // not wherever Bulk Editor itself was opened from.
    var postSaveNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }

    val allTags by viewModel.tags.collectAsState()
    val tagNormalization by viewModel.tagNormalization.collectAsState()
    val savedTemplateSets by viewModel.templateSets.collectAsState()
    val alwaysOpenBulkEditor by viewModel.alwaysOpenBulkEditor.collectAsState()
    val allDecksState by viewModel.allDecks.observeAsState(emptyList())

    // Builds a brand-new empty card. The editor always keeps exactly one of these at the end of
    // `cards` (see the trailing-blank-card effect below), so it behaves like an endless growing
    // form instead of needing an explicit "add card" action.
    fun blankCardState(): CardEditorState = CardEditorState(
        id = UUID.randomUUID().toString(),
        front = mutableStateOf(""),
        frontRichTextInfo = mutableStateOf(null),
        isFrontRichText = mutableStateOf(false),
        back = mutableStateOf(""),
        backRichTextInfo = mutableStateOf(null),
        isBackRichText = mutableStateOf(false),
        frontNotes = mutableStateOf(if (seedNewCardsFromTemplate) frontNoteTemplates else emptyList()),
        backNotes = mutableStateOf(if (seedNewCardsFromTemplate) backNoteTemplates else emptyList()),
        difficulty = mutableStateOf(DifficultySetting.FIVE),
        isKnown = mutableStateOf(false),
        reviewedCount = mutableStateOf(0),
        gradedAttempts = mutableStateOf(emptyList()),
        incorrectAttempts = mutableStateOf(emptyList()),
        reviewLogs = mutableStateOf(emptyList()),
        absoluteDueDate = mutableStateOf(null),
        tags = mutableStateOf(emptyList()),
        isSuspended = mutableStateOf(false),
        flag = mutableStateOf(CardFlag.NONE),
        isPinned = mutableStateOf(false),
        createdAt = mutableLongStateOf(System.currentTimeMillis()),
        updatedAt = mutableStateOf(System.currentTimeMillis())
    )

    // State for the list of cards in the editor
    val cards = remember {
        val initialCards = deckWithCards?.cards?.map {
            CardEditorState(
                id = it.id,
                front = mutableStateOf(it.front),
                frontRichTextInfo = mutableStateOf(it.frontRichText),
                isFrontRichText = mutableStateOf(it.frontRichText != null && it.frontRichText!!.isNotBlank()),
                back = mutableStateOf(it.back),
                backRichTextInfo = mutableStateOf(it.backRichText),
                isBackRichText = mutableStateOf(it.backRichText != null && it.backRichText!!.isNotBlank()),
                frontNotes = mutableStateOf(it.frontNotes),
                backNotes = mutableStateOf(it.backNotes),
                difficulty = mutableStateOf(it.difficulty),
                isKnown = mutableStateOf(it.isKnown),
                reviewedCount = mutableStateOf(it.reviewedCount),
                gradedAttempts = mutableStateOf(it.gradedAttempts),
                incorrectAttempts = mutableStateOf(it.incorrectAttempts),
                reviewLogs = mutableStateOf(it.reviewLogs),
                absoluteDueDate = mutableStateOf(it.absoluteDueDate),
                tags = mutableStateOf(it.tags),
                isSuspended = mutableStateOf(it.isSuspended),
                flag = mutableStateOf(it.flag),
                isPinned = mutableStateOf(it.isPinned),
                createdAt = mutableLongStateOf(it.createdAt),
                updatedAt = mutableStateOf(it.updatedAt),
                fsrsStability = mutableStateOf(it.fsrsStability),
                fsrsDifficulty = mutableStateOf(it.fsrsDifficulty),
                fsrsElapsedDays = mutableStateOf(it.fsrsElapsedDays),
                fsrsScheduledDays = mutableStateOf(it.fsrsScheduledDays),
                fsrsState = mutableStateOf(it.fsrsState),
                fsrsLastReview = mutableStateOf(it.fsrsLastReview),
                fsrsLapses = mutableStateOf(it.fsrsLapses),
                lastReviewDurationMs = mutableStateOf(it.lastReviewDurationMs)
            )
        } ?: emptyList()
        val sorted = sortCardStates(initialCards, sortType, sortPinnedCardsFirst)
        val endsBlank = sorted.lastOrNull()?.let { it.front.value.isBlank() && it.back.value.isBlank() } ?: false
        mutableStateListOf(*(if (endsBlank) sorted else sorted + blankCardState()).toTypedArray())
    }

    // Endless-form behavior: as soon as the trailing card gets any content (or the list is
    // empty — its one blank card having just been deleted), append a fresh blank one. No
    // scrolling/focus change, so typing is never interrupted.
    val needsTrailingBlankCard by remember {
        derivedStateOf {
            val last = cards.lastOrNull()
            last == null || last.front.value.isNotBlank() || last.back.value.isNotBlank()
        }
    }
    LaunchedEffect(needsTrailingBlankCard) {
        if (needsTrailingBlankCard) cards.add(blankCardState())
    }

    // --- State Change Detection ---
    val isDirty by remember(deckName, normalizationType, sortType, defaultPromptSide, frontLanguage, backLanguage, cards.toList(), cards.map { it.tags.value }) {
        derivedStateOf {
            val originalName = deckWithCards?.deck?.name ?: ""
            val originalNorm = deckWithCards?.deck?.normalizationType ?: 0
            val originalSort = deckWithCards?.deck?.deckSortMode ?: 0
            val originalDefaultPromptSide = deckWithCards?.deck?.defaultPromptSide ?: CardSide.AUTO_BY_DECK
            val originalFrontLang = deckWithCards?.deck?.frontLanguage ?: Locale.getDefault().language
            val originalBackLang = deckWithCards?.deck?.backLanguage ?: Locale.getDefault().language

            val originalCards = deckWithCards?.cards?.map {
                CardDataForSave(
                    id = it.id,
                    front = it.front,
                    frontRichText = it.frontRichText,
                    back = it.back,
                    backRichText = it.backRichText,
                    frontNotes = it.frontNotes,
                    backNotes = it.backNotes,
                    difficulty = it.difficulty,
                    isKnown = it.isKnown,
                    reviewedCount = it.reviewedCount,
                    gradedAttempts = it.gradedAttempts,
                    incorrectAttempts = it.incorrectAttempts,
                    reviewLogs = it.reviewLogs,
                    absoluteDueDate = it.absoluteDueDate,
                    tags = it.tags,
                    isSuspended = it.isSuspended,
                    flag = it.flag,
                    isPinned = it.isPinned,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            } ?: emptyList()

            // The trailing blank placeholder card (see blankCardState()) is never persisted, so it
            // doesn't count toward dirtiness either — otherwise an untouched existing deck would
            // always look "dirty" just because that placeholder is always present.
            val currentCards = cards.filter { it.front.value.isNotBlank() || it.back.value.isNotBlank() }.map {
                CardDataForSave(
                    id = it.id,
                    front = it.front.value,
                    frontRichText = it.frontRichTextInfo.value,
                    back = it.back.value,
                    backRichText = it.backRichTextInfo.value,
                    frontNotes = it.frontNotes.value,
                    backNotes = it.backNotes.value,
                    difficulty = it.difficulty.value,
                    isKnown = it.isKnown.value,
                    reviewedCount = it.reviewedCount.value,
                    gradedAttempts = it.gradedAttempts.value,
                    incorrectAttempts = it.incorrectAttempts.value,
                    reviewLogs = it.reviewLogs.value,
                    absoluteDueDate = it.absoluteDueDate.value,
                    tags = it.tags.value,
                    isSuspended = it.isSuspended.value,
                    flag = it.flag.value,
                    isPinned = it.isPinned.value,
                    createdAt = it.createdAt.value,
                    updatedAt = it.updatedAt.value
                )
            }

            deckName != originalName ||
                    normalizationType != originalNorm ||
                    sortType != originalSort ||
                    defaultPromptSide != originalDefaultPromptSide ||
                    frontLanguage != originalFrontLang ||
                    backLanguage != originalBackLang ||
                    frontNoteTemplates != (deckWithCards?.deck?.frontNoteTemplates ?: emptyList<NoteField>()) ||
                    backNoteTemplates != (deckWithCards?.deck?.backNoteTemplates ?: emptyList<NoteField>()) ||
                    currentCards.size != originalCards.size ||
                    !currentCards.containsAll(originalCards) ||
                    !originalCards.containsAll(currentCards)
        }
    }

    // --- Back Navigation Handler ---
    BackHandler(enabled = isDirty) {
        pendingDiscardAction = null
        postSaveNavigation = null
        showUnsavedDialog = true
    }

    // --- Helper Functions for Applying Settings ---
    fun applyNormalization(type: NormalizationType, corrections: TextCorrectionSettings = textCorrections) {
        fun normalizeOne(text: String) = normalizeText(type, applyTextCorrections(corrections, text))
        cards.forEach { card ->
            card.front.value = normalizeOne(card.front.value)
            card.back.value = normalizeOne(card.back.value)
            card.frontNotes.value = card.frontNotes.value.map { note ->
                if (note.type == MediaType.PLAIN_TEXT) note.copy(content = normalizeOne(note.content)) else note
            }
            card.backNotes.value = card.backNotes.value.map { note ->
                if (note.type == MediaType.PLAIN_TEXT) note.copy(content = normalizeOne(note.content)) else note
            }
        }
    }

    fun applySorting(type: DeckSortMode, pinnedFirst: Boolean = sortPinnedCardsFirst) {
        // The trailing blank placeholder card always stays last, regardless of sort order.
        val (blank, filled) = cards.partition { it.front.value.isBlank() && it.back.value.isBlank() }
        val sorted = sortCardStates(filled, type, pinnedFirst)
        cards.clear()
        cards.addAll(sorted)
        cards.addAll(blank)
    }

    // --- Card deletion with undo (shared by the single-card delete button on every CardEditor and
    // the multi-select table's bulk/per-row delete, instead of three copies of the same snackbar
    // logic) ---
    fun deleteCardsWithUndo(toDelete: List<CardEditorState>) {
        if (toDelete.isEmpty()) return
        val removed = toDelete.map { it to cards.indexOf(it) }.sortedBy { it.second }
        cards.removeAll(toDelete)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val snackbarJob = launch {
                val message = if (removed.size == 1) getText(context, R.string.card_deleted) else context.getString(R.string.cards_deleted_format, removed.size)
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = getText(context, R.string.undo),
                    duration = SnackbarDuration.Indefinite
                )
                if (result == SnackbarResult.ActionPerformed) {
                    removed.forEach { (card, index) -> cards.add(index.coerceIn(0, cards.size), card) }
                }
            }
            kotlinx.coroutines.delay(5000)
            snackbarJob.cancel()
        }
    }

    // True independent duplicates, same reset-metadata semantics as the Simple Editor's/decks'
    // own Clone (see CardDataForSave.asClone) — built as fresh CardEditorState here instead of
    // going through the ViewModel, since this screen's `cards` is in-memory/unsaved until Save.
    // Inserted right after each source card (reversed so earlier insertions don't shift later
    // sources' indices) rather than appended at the end, so a clone stays next to what it came from.
    fun cloneCardStates(ids: Set<String>) {
        val sources = cards.withIndex().filter { (_, card) -> card.id in ids }
        sources.reversed().forEach { (index, source) ->
            val clone = CardEditorState(
                id = UUID.randomUUID().toString(),
                front = mutableStateOf(source.front.value),
                frontRichTextInfo = mutableStateOf(source.frontRichTextInfo.value),
                isFrontRichText = mutableStateOf(source.isFrontRichText.value),
                back = mutableStateOf(source.back.value),
                backRichTextInfo = mutableStateOf(source.backRichTextInfo.value),
                isBackRichText = mutableStateOf(source.isBackRichText.value),
                frontNotes = mutableStateOf(source.frontNotes.value),
                backNotes = mutableStateOf(source.backNotes.value),
                difficulty = mutableStateOf(source.difficulty.value),
                isKnown = mutableStateOf(false),
                reviewedCount = mutableStateOf(0),
                gradedAttempts = mutableStateOf(emptyList()),
                incorrectAttempts = mutableStateOf(emptyList()),
                reviewLogs = mutableStateOf(emptyList()),
                absoluteDueDate = mutableStateOf(null),
                tags = mutableStateOf(source.tags.value),
                isSuspended = mutableStateOf(false),
                flag = mutableStateOf(CardFlag.NONE),
                isPinned = mutableStateOf(false),
                createdAt = mutableLongStateOf(System.currentTimeMillis()),
                updatedAt = mutableStateOf(System.currentTimeMillis())
            )
            cards.add(index + 1, clone)
        }
    }

    fun cardDataFrom(cardState: CardEditorState): CardDataForSave = CardDataForSave(
        id = cardState.id,
        front = cardState.front.value.trim(),
        frontRichText = cardState.frontRichTextInfo.value?.trim(),
        back = cardState.back.value.trim(),
        backRichText = cardState.backRichTextInfo.value?.trim(),
        frontNotes = cardState.frontNotes.value,
        backNotes = cardState.backNotes.value,
        difficulty = cardState.difficulty.value,
        isKnown = cardState.isKnown.value,
        reviewedCount = cardState.reviewedCount.value,
        gradedAttempts = cardState.gradedAttempts.value,
        incorrectAttempts = cardState.incorrectAttempts.value,
        reviewLogs = cardState.reviewLogs.value,
        absoluteDueDate = cardState.absoluteDueDate.value,
        tags = cardState.tags.value,
        isSuspended = cardState.isSuspended.value,
        flag = cardState.flag.value,
        isPinned = cardState.isPinned.value,
        createdAt = cardState.createdAt.value,
        updatedAt = cardState.updatedAt.value
    )

    // Move is an immediate cross-deck DB write (unlike every other action here, which only
    // touches the in-memory `cards` list until the screen's own Save) — there's no destination
    // CardEditorState list loaded in this screen to move into, so it goes straight through
    // FlashcardViewModel.moveCardsToDeck/moveCardsToNewDeck (built from this card's *current*
    // in-memory edits, so a move also commits any in-progress change), then the moved rows are
    // dropped from this screen's own `cards` list so they stop appearing here immediately.
    fun moveCardStatesToExisting(ids: Set<String>, toDeckId: String) {
        val fromDeckId = deckWithCards?.deck?.id ?: return
        val toMove = cards.filter { it.id in ids }
        if (toMove.isEmpty()) return
        viewModel.moveCardsToDeck(toMove.map { cardDataFrom(it) }, fromDeckId = fromDeckId, toDeckId = toDeckId)
        cards.removeAll(toMove)
        showMoveDialogForSelection = null
    }

    fun moveCardStatesToNewDeck(ids: Set<String>, newDeckName: String) {
        val fromDeckId = deckWithCards?.deck?.id ?: return
        val toMove = cards.filter { it.id in ids }
        if (toMove.isEmpty()) return
        viewModel.moveCardsToNewDeck(toMove.map { cardDataFrom(it) }, fromDeckId = fromDeckId, newDeckName = newDeckName) {}
        cards.removeAll(toMove)
        showMoveDialogForSelection = null
    }

    // Unlike Move, "Use Template" never needs a persisted deck — it only mutates this screen's
    // in-memory `cards`, same as Clone/Tag/Known/Pin, deferred to this screen's own Save.
    // Use Template's own Apply/Enforce/Remove-Enforcement actions stay on the dialog so the user
    // can keep trying different templates — only Close/dismiss and Open Template Editor leave it.
    fun applyTemplateToCardStates(ids: Set<String>, templateSet: net.ericclark.studiare.data.TemplateSet) {
        cards.filter { it.id in ids }.forEach { card ->
            val currentFront = card.frontNotes.value.map { it.name to it.type }
            val currentBack = card.backNotes.value.map { it.name to it.type }
            val missingFront = templateSet.frontFields.filter { (it.name to it.type) !in currentFront }.map { it.copy(content = "") }
            val missingBack = templateSet.backFields.filter { (it.name to it.type) !in currentBack }.map { it.copy(content = "") }
            if (missingFront.isNotEmpty()) card.frontNotes.value = card.frontNotes.value + missingFront
            if (missingBack.isNotEmpty()) card.backNotes.value = card.backNotes.value + missingBack
        }
    }

    fun setKnownForSelection(ids: Set<String>, known: Boolean) {
        cards.filter { it.id in ids }.forEach { it.isKnown.value = known }
    }

    fun setPinnedForSelection(ids: Set<String>, pinned: Boolean) {
        cards.filter { it.id in ids }.forEach { it.isPinned.value = pinned }
    }

    fun setDifficultyForSelection(ids: Set<String>, difficulty: DifficultySetting) {
        cards.filter { it.id in ids }.forEach { it.difficulty.value = difficulty }
    }

    /** Immediate, unstaged DB write — same "Clear Review Data" semantics as Deck Options'
     * deck-wide version, just scoped to the already-confirmed card id(s). Also resets the
     * matching local [CardEditorState]s so this editor's still-open, in-memory cards reflect the
     * clear right away instead of showing stale values until the screen is reopened — unlike
     * isKnown/isPinned above, the FSRS fields cleared here are otherwise never written back by
     * this editor's own Save (see CardEditorState's fsrs* doc comment), so without this they'd
     * only catch up the next time the deck is loaded fresh from the DB. */
    fun clearDataForSelection(ids: Set<String>) {
        viewModel.clearCardReviewData(ids)
        cards.filter { it.id in ids }.forEach { card ->
            card.isKnown.value = false
            card.reviewedCount.value = 0
            card.gradedAttempts.value = emptyList()
            card.incorrectAttempts.value = emptyList()
            card.reviewLogs.value = emptyList()
            card.absoluteDueDate.value = null
            card.fsrsStability.value = null
            card.fsrsDifficulty.value = null
            card.fsrsElapsedDays.value = null
            card.fsrsScheduledDays.value = null
            card.fsrsState.value = FsrsState.NEW
            card.fsrsLastReview.value = null
            card.fsrsLapses.value = 0
        }
        showClearDataConfirmForSelection = null
    }

    fun applyTagsForSelection(ids: Set<String>, addTags: Set<String>, removeTags: Set<String>) {
        cards.filter { it.id in ids }.forEach { card ->
            card.tags.value = (card.tags.value.toSet() + addTags - removeTags).toList()
        }
    }

    // --- Save Action ---
    val saveAction = {
        // Sanitize field names to prevent empty or duplicate fields
        var templateCounter = 1
        val usedTemplateNames = mutableSetOf<String>()
        fun sanitizeTemplates(templates: List<NoteField>): List<NoteField> {
            return templates.map { temp ->
                var finalName = temp.name.trim()
                if (finalName.isBlank()) finalName = "Field $templateCounter"
                while (usedTemplateNames.contains(finalName) || finalName == "Front" || finalName == "Back") {
                    templateCounter++
                    finalName = if (temp.name.trim().isBlank()) "Field $templateCounter" else "${temp.name.trim()} $templateCounter"
                }
                usedTemplateNames.add(finalName)
                temp.copy(name = finalName)
            }
        }
        frontNoteTemplates = sanitizeTemplates(frontNoteTemplates)
        backNoteTemplates = sanitizeTemplates(backNoteTemplates)

        cards.forEach { cardState ->
            var fieldCounter = 1
            val usedNames = mutableSetOf<String>()

            fun sanitizeNotes(notes: List<NoteField>): List<NoteField> {
                return notes.map { note ->
                    var finalName = note.name.trim()
                    if (finalName.isBlank()) finalName = "Field $fieldCounter"
                    while (usedNames.contains(finalName) || finalName == "Front" || finalName == "Back") {
                        fieldCounter++
                        finalName = if (note.name.trim().isBlank()) "Field $fieldCounter" else "${note.name.trim()} $fieldCounter"
                    }
                    usedNames.add(finalName)
                    note.copy(name = finalName)
                }
            }
            cardState.frontNotes.value = sanitizeNotes(cardState.frontNotes.value)
            cardState.backNotes.value = sanitizeNotes(cardState.backNotes.value)
        }

        val cardData = cards.mapIndexed { index, it ->
            CardDataForSave(
                id = it.id,
                front = it.front.value.trim(),
                frontRichText = it.frontRichTextInfo.value?.trim(),
                back = it.back.value.trim(),
                backRichText = it.backRichTextInfo.value?.trim(),
                frontNotes = it.frontNotes.value,
                backNotes = it.backNotes.value,
                difficulty = it.difficulty.value,
                isKnown = it.isKnown.value,
                reviewedCount = it.reviewedCount.value,
                gradedAttempts = it.gradedAttempts.value,
                incorrectAttempts = it.incorrectAttempts.value,
                reviewLogs = it.reviewLogs.value,
                absoluteDueDate = it.absoluteDueDate.value,
                tags = it.tags.value,
                isSuspended = it.isSuspended.value,
                flag = it.flag.value,
                isPinned = it.isPinned.value,
                createdAt = it.createdAt.value,
                updatedAt = it.updatedAt.value
            )
        }.filter { it.front.isNotBlank() && it.back.isNotBlank() }

        viewModel.checkForDuplicatesInEditor(
            deckWithCards?.deck?.id,
            deckName,
            cardData,
            normalizationType,
            sortType,
            deckWithCards?.deck?.parentDeckId,
            frontLanguage,
            backLanguage,
            // Pass existing Deck fields (since no UI exists to edit them)
            deckWithCards?.deck?.description ?: "",
            deckWithCards?.deck?.dailyNewCardLimit ?: 20,
            deckWithCards?.deck?.dailyReviewLimit ?: 200,
            frontNoteTemplates, // NEW: Pass templates
            backNoteTemplates,  // NEW: Pass templates
            defaultPromptSide,
            sortPinnedCardsFirst,
            seedNewCardsFromTemplate,
            activeTemplateSetId,
            // This screen always knows the deck's definitive current template link (even when
            // null, meaning Remove was pressed) — never "unspecified, preserve whatever's saved."
            clearActiveTemplateSetId = true,
            textCorrections = textCorrections
        )

        if (viewModel.editorDuplicateResult.value == null) {
            if (isChildSet && deckWithCards != null) {
                viewModel.updateLinkageSettings(deckWithCards.deck.id, linkageSettings)
            }
            val navigateAfterSave = postSaveNavigation
            postSaveNavigation = null
            if (navigateAfterSave != null) navigateAfterSave() else navController.popBackStack()
        }
    }

    // --- Side sheet content (Statistics/Sort/Settings tabs - Shortcuts is built in, generic) ---
    // Same tab set as the Simple Editor's own sheet, but Settings/Sort write into this screen's
    // own local editor state (deckName/sortType/etc.) rather than straight to the ViewModel —
    // Bulk Editor defers everything to its own explicit Save action, so there's nothing to persist
    // here until then. Sort is the one exception worth calling out: it applies live (immediately
    // re-sorting the in-memory `cards` via applySorting), matching the Simple Editor's Sort tab's
    // own live-apply behavior, even though nothing is actually saved to the database until Save.
    val deckEditorStatisticsContent: @Composable () -> Unit = {
        deckWithCards?.let { net.ericclark.studiare.screens.UI_Components.DeckStats(deckWithCards = it, showTitle = false) }
    }
    val deckEditorSortContent: @Composable () -> Unit = {
        net.ericclark.studiare.screens.UI_Components.DeckCardOrderContent(
            currentSortMode = sortType,
            sortPinnedCardsFirst = sortPinnedCardsFirst,
            onSortModeSelected = { newSort ->
                sortType = newSort
                applySorting(newSort, sortPinnedCardsFirst)
            },
            onSortPinnedCardsFirstChange = { newPinnedFirst ->
                sortPinnedCardsFirst = newPinnedFirst
                applySorting(sortType, newPinnedFirst)
            }
        )
    }
    val deckEditorSettingsContent: @Composable () -> Unit = {
        net.ericclark.studiare.screens.UI_Components.DeckSettingsContent(
            initialDeckName = deckName,
            initialNormalizationType = normalizationType,
            initialDeckSort = sortType,
            initialSortPinnedCardsFirst = sortPinnedCardsFirst,
            initialDefaultPromptSide = defaultPromptSide,
            initialFrontLanguage = frontLanguage,
            initialBackLanguage = backLanguage,
            initialTextCorrections = textCorrections,
            isCreatingNewDeck = deckWithCards == null,
            onDismiss = {
                if (isInitialNewDeckDialog) {
                    navController.popBackStack()
                } else {
                    deckEditorSheetTab = null
                }
            },
            onSave = { newName, newNorm, newSort, newPinnedFirst, newPromptSide, newFrontLang, newBackLang, newCorrections ->
                deckName = newName
                normalizationType = newNorm
                sortType = newSort
                sortPinnedCardsFirst = newPinnedFirst
                defaultPromptSide = newPromptSide
                frontLanguage = newFrontLang
                backLanguage = newBackLang
                textCorrections = newCorrections
                applyNormalization(newNorm, newCorrections)
                applySorting(newSort, newPinnedFirst)
                isInitialNewDeckDialog = false
                deckEditorSheetTab = null
            },
            onOpenTemplateEditor = { newName, newNorm, newSort, newPinnedFirst, newPromptSide, newFrontLang, newBackLang, newCorrections ->
                deckName = newName
                normalizationType = newNorm
                sortType = newSort
                sortPinnedCardsFirst = newPinnedFirst
                defaultPromptSide = newPromptSide
                frontLanguage = newFrontLang
                backLanguage = newBackLang
                textCorrections = newCorrections
                deckEditorSheetTab = null
                showAdvancedEditor = true
            },
            canOpenTemplateEditor = !(isChildSet && linkageSettings.linkFieldConfig),
            canEditLanguage = !(isChildSet && linkageSettings.linkFieldConfig),
            canEditNormalization = !(isChildSet && linkageSettings.linkNormalization),
            onOpenLinkageSettings = if (isChildSet) {
                { deckEditorSheetTab = null; showLinkageDialog = true }
            } else null,
            onClearReviewData = {
                // 1. Snapshot the local editor state so undo can restore it alongside the DB rows.
                data class LocalReviewSnapshot(
                    val reviewedCount: Int,
                    val isKnown: Boolean,
                    val gradedAttempts: List<Long>,
                    val incorrectAttempts: List<Long>,
                    val reviewLogs: List<ReviewLog>
                )
                val localSnapshot = cards.map { card ->
                    card to LocalReviewSnapshot(card.reviewedCount.value, card.isKnown.value, card.gradedAttempts.value, card.incorrectAttempts.value, card.reviewLogs.value)
                }
                // 2. Call ViewModel to reset persistent data (if deck exists)
                if (deckWithCards != null) {
                    viewModel.clearDeckReviewData(deckWithCards.deck.id) { snapshot ->
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = getText(context, R.string.review_data_cleared),
                                actionLabel = getText(context, R.string.undo),
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreClearedReviewData(snapshot)
                                localSnapshot.forEach { (card, prior) ->
                                    card.reviewedCount.value = prior.reviewedCount
                                    card.isKnown.value = prior.isKnown
                                    card.gradedAttempts.value = prior.gradedAttempts
                                    card.incorrectAttempts.value = prior.incorrectAttempts
                                    card.reviewLogs.value = prior.reviewLogs
                                }
                            }
                        }
                    }
                }
                // 3. Reset Local Editor State immediately
                cards.forEach { card ->
                    card.reviewedCount.value = 0
                    card.isKnown.value = false
                    card.gradedAttempts.value = emptyList()
                    card.incorrectAttempts.value = emptyList()
                    card.reviewLogs.value = emptyList()
                }
                deckEditorSheetTab = null
            },
            onBackupData = { showBackupExport = true },
            alwaysOpenBulkEditor = alwaysOpenBulkEditor,
            onSetAlwaysOpenBulkEditor = { viewModel.setAlwaysOpenBulkEditor(it) },
            onRevertMerge = if (cameFromMerge) {
                {
                    viewModel.revertLastMerge()
                    navController.popBackStack()
                }
            } else null,
            showTitle = false,
            showCardOrderSection = false
        )
    }

    // Unsaved Changes Dialog Logic
    if (showUnsavedDialog) {
        UnsavedChangesDialog(
            onDismiss = { showUnsavedDialog = false },
            onDiscard = {
                val discard = pendingDiscardAction
                pendingDiscardAction = null
                showUnsavedDialog = false
                if (discard != null) discard() else navController.popBackStack()
            },
            onSave = {
                saveAction()
                showUnsavedDialog = false
            }
        )
    }

    if (showAdvancedEditor) {
        AdvancedDeckEditorDialog(
            frontTemplates = frontNoteTemplates,
            backTemplates = backNoteTemplates,
            onDismiss = {
                // Template Editor is reached either from Deck Options' "Open Template Editor"
                // button, or from the Use Template dialog's own button of the same name — so
                // cancelling here (via the Cancel button, back, or tap-outside) needs to reopen
                // whichever of those it came from, or the user lands back on the editor screen
                // with both dialogs gone.
                showAdvancedEditor = false
                val returnIds = pendingUseTemplateIds
                if (returnIds != null) {
                    pendingUseTemplateIds = null
                    showUseTemplateDialogForSelection = returnIds
                } else {
                    deckEditorSheetTab = net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.SETTINGS
                }
            },
            onSave = { newFront, newBack, resolvedTemplateSetId, _, applyToAll ->
                frontNoteTemplates = newFront
                backNoteTemplates = newBack
                seedNewCardsFromTemplate = true
                // The template itself was already persisted by the dialog before calling onSave
                // — this screen only needs to adopt the resolved id; the deck's own
                // seedNewCardsFromTemplate/activeTemplateSetId fields stay deferred to this
                // screen's own main Save button below, same as frontNoteTemplates/backNoteTemplates
                // always have been.
                activeTemplateSetId = resolvedTemplateSetId

                if (applyToAll) {
                    cards.forEach { card ->
                        val currentFrontNames = card.frontNotes.value.map { it.name }
                        val currentBackNames = card.backNotes.value.map { it.name }

                        val missingFront = newFront
                            .filter { it.name !in currentFrontNames }
                            .map { it.copy(content = "") } // Clear content just in case

                        val missingBack = newBack
                            .filter { it.name !in currentBackNames }
                            .map { it.copy(content = "") }

                        if (missingFront.isNotEmpty()) {
                            card.frontNotes.value = card.frontNotes.value + missingFront
                        }
                        if (missingBack.isNotEmpty()) {
                            card.backNotes.value = card.backNotes.value + missingBack
                        }
                    }
                }
                // The still-unfilled trailing placeholder represents "the next new card," not an
                // existing one — re-seed it immediately to match the new template. Without this,
                // Apply had no visible effect until you first typed something (which spawns a
                // *different* fresh blank card under the new policy) and came back to this one.
                cards.lastOrNull()?.let { trailing ->
                    if (trailing.front.value.isBlank() && trailing.back.value.isBlank()) {
                        trailing.frontNotes.value = newFront
                        trailing.backNotes.value = newBack
                    }
                }

                showAdvancedEditor = false
                val returnIds = pendingUseTemplateIds
                if (returnIds != null) {
                    pendingUseTemplateIds = null
                    showUseTemplateDialogForSelection = returnIds
                } else {
                    deckEditorSheetTab = net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.SETTINGS
                }
            },
            initialTemplateName = savedTemplateSets.find { it.id == activeTemplateSetId }?.name ?: "",
            initialEditingTemplateId = activeTemplateSetId,
            savedTemplateSets = savedTemplateSets,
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
            },
            decksUsingTemplate = { templateId -> allDecksState.filter { it.deck.activeTemplateSetId == templateId }.map { it.deck.name } },
            onOpenExportDialog = { showExportDialog = true },
            onBackupData = { showBackupExport = true },
            // Deferred to this screen's own main Save button below, same as every other field
            // here — the Template Editor dialog stays open afterward, resetting its own fields to
            // blank, so this only needs to clear the screen's own state in step with that.
            onRemoveTemplate = {
                frontNoteTemplates = emptyList()
                backNoteTemplates = emptyList()
                seedNewCardsFromTemplate = false
                activeTemplateSetId = null
                // Mirrors the trailing-placeholder re-seed in onSave above — without this, the
                // still-unfilled last row keeps whatever fields it was seeded with by the template
                // this deck no longer uses, even after Cancel (since it was already stamped onto
                // that in-memory CardEditorState before Remove was ever pressed).
                cards.lastOrNull()?.let { trailing ->
                    if (trailing.front.value.isBlank() && trailing.back.value.isBlank()) {
                        trailing.frontNotes.value = emptyList()
                        trailing.backNotes.value = emptyList()
                    }
                }
            },
            hasExistingCards = cards.any { it.front.value.isNotBlank() || it.back.value.isNotBlank() }
        )
    }

    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(
        show = showExportDialog,
        onDismiss = { showExportDialog = false },
        viewModel = viewModel
    )

    // Linkage Dialog Trigger
    if (showLinkageDialog) {
        LinkageSettingsDialog(
            currentSettings = linkageSettings,
            onDismiss = { showLinkageDialog = false },
            onSave = { newSettings ->
                linkageSettings = newSettings
                showLinkageDialog = false
            }
        )
    }

    if (richTextCardIndex != null && richTextEditorTarget != null) {
        val cardState = cards[richTextCardIndex!!]
        RichTextEditorDialog(
            initialHtml = richTextInitialHtml,
            title = richTextTitle,
            onDismiss = {
                richTextCardIndex = null
                richTextEditorTarget = null
            },
            onSave = { savedHtml ->
                val plainText = savedHtml.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim()

                when {
                    richTextEditorTarget == "front" -> {
                        cardState.frontRichTextInfo.value = savedHtml
                        cardState.front.value = plainText
                    }
                    richTextEditorTarget == "back" -> {
                        cardState.backRichTextInfo.value = savedHtml
                        cardState.back.value = plainText
                    }
                    richTextEditorTarget?.startsWith("frontNote_") == true -> {
                        val index = richTextEditorTarget!!.substringAfter("_").toInt()
                        val currentList = cardState.frontNotes.value.toMutableList()
                        currentList[index] = currentList[index].copy(content = savedHtml)
                        cardState.frontNotes.value = currentList
                    }
                    richTextEditorTarget?.startsWith("backNote_") == true -> {
                        val index = richTextEditorTarget!!.substringAfter("_").toInt()
                        val currentList = cardState.backNotes.value.toMutableList()
                        currentList[index] = currentList[index].copy(content = savedHtml)
                        cardState.backNotes.value = currentList
                    }
                }
                richTextCardIndex = null
                richTextEditorTarget = null
            }
        )
    }

    // Restore position only if the Simple Editor toggle button just handed one off for this deck
    // (see goToSimpleEditor's capture below) — any other way of arriving here (Decks list, back
    // navigation, etc.) finds nothing to consume and falls back to the original behavior: start
    // scrolled all the way to the bottom (past the trailing placeholder, including the bottom
    // content padding) instead of the first card. scrollToItem alone only pins the last item's
    // top at the viewport's start, not its bottom at the viewport's end; a scrollOffset of
    // Int.MAX_VALUE is the standard trick to clamp to the true end of scrollable content instead.
    //
    // cardAnimationsEnabled stays false until this jump finishes, so none of the cards have
    // Modifier.animateItem() attached while it happens — otherwise this initial jump-to-bottom
    // was exactly what the per-item placement animation picked up, playing as a visible "cards
    // scrolling into place" on every entry instead of the instant jump it's meant to be.
    // animateItem is still wanted for genuine later changes (add/delete/reorder a card), so it's
    // only suppressed for this one initial settle, not turned off altogether.
    var cardAnimationsEnabled by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // Universal search's "jump to card" hand-off — same shape as the Simple Editor toggle's own
    // scroll hand-off above, but resolved by card id (via FlashcardViewModel.consumePendingHighlight)
    // instead of a raw index, since the index is only known once this screen's own card list exists.
    var highlightedCardId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val deckId = deckWithCards?.deck?.id
        val pendingHighlightCardId = deckId?.let { viewModel.consumePendingHighlight(it) }
        val handoffPosition = deckId?.let { viewModel.consumeBulkEditorScrollHandoff(it) }
        val highlightIndex = pendingHighlightCardId?.let { id -> cards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        if (highlightIndex != null) {
            // Negative scrollOffset leaves a gap above the card instead of scrolling it flush
            // against the very top of the screen/app bar.
            val marginPx = with(density) { 32.dp.toPx() }.roundToInt()
            lazyListState.scrollToItem(highlightIndex, scrollOffset = -marginPx)
            highlightedCardId = pendingHighlightCardId
        } else if (handoffPosition != null) {
            lazyListState.scrollToItem(handoffPosition.first.coerceIn(0, (cards.size - 1).coerceAtLeast(0)), handoffPosition.second)
        } else {
            lazyListState.scrollToItem((cards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE)
        }
        cardAnimationsEnabled = true
    }

    // Show a dialog if duplicate cards are found when saving
    if (editorDuplicateResult != null) {
        DuplicateWarningDialog(
            result = editorDuplicateResult!!,
            onDismiss = { viewModel.dismissEditorDuplicateWarning() },
            onConfirmRemove = {
                viewModel.saveEditorWithDuplicatesRemoved()
                navController.popBackStack()
            },
            onConfirmSaveAnyway = {
                viewModel.saveEditorIgnoringDuplicates()
                navController.popBackStack()
            }
        )
    }

    val currentDeckTags = remember(cards.map { it.tags.value }) {
        cards.flatMap { it.tags.value }.toSet()
    }
    val currentDeckTagDefinitions = remember(currentDeckTags, allTags) {
        allTags.filter { it.name in currentDeckTags }
    }

    // Filter the cards based on the filter text and any selected tag/difficulty/known chips (OR
    // within each category, AND across categories — see filterTags' doc comment above).
    val filteredCards = remember(filterText.trim(), filterTags, filterDifficulty, filterKnownStates, cards.toList()) {
        val trimmedFilterText = filterText.trim()
        val textFiltered = if (trimmedFilterText.isBlank()) {
            cards
        } else {
            cards.filter {
                it.front.value.contains(trimmedFilterText, ignoreCase = true) ||
                        it.back.value.contains(trimmedFilterText, ignoreCase = true)
            }
        }
        val tagFiltered = if (filterTags.isEmpty()) textFiltered else textFiltered.filter { it.tags.value.any { tag -> tag in filterTags } }
        val difficultyFiltered = if (filterDifficulty == null) tagFiltered else tagFiltered.filter { it.difficulty.value.value == filterDifficulty }
        if (filterKnownStates.isEmpty()) difficultyFiltered else difficultyFiltered.filter { it.isKnown.value in filterKnownStates }
    }

    showTagDialogForSelection?.let { ids ->
        net.ericclark.studiare.components.MultiCardTagSelectionDialog(
            selectedCardsTags = cards.filter { it.id in ids }.map { it.tags.value.toSet() },
            allTags = allTags,
            currentDeckTags = currentDeckTags,
            onDismiss = { showTagDialogForSelection = null },
            onSave = { addTags, removeTags ->
                applyTagsForSelection(ids, addTags, removeTags)
                showTagDialogForSelection = null
            },
            onCreateTag = { name, color ->
                viewModel.saveTagDefinition(TagDefinition(name = name, color = color))
            }
        )
    }

    showClearDataConfirmForSelection?.let { ids ->
        ClearCardDataConfirmDialog(
            cardCount = ids.size,
            onDismiss = { showClearDataConfirmForSelection = null },
            onConfirm = { clearDataForSelection(ids) }
        )
    }

    showDifficultyDialogForSelection?.let { ids ->
        net.ericclark.studiare.screens.Dialogs.SetDifficultyDialog(
            message = androidx.compose.ui.res.pluralStringResource(R.plurals.set_difficulty_message, ids.size, ids.size),
            onDismiss = { showDifficultyDialogForSelection = null },
            onConfirm = { difficulty ->
                setDifficultyForSelection(ids, difficulty)
                showDifficultyDialogForSelection = null
            }
        )
    }

    viewingCardState?.let { cs ->
        val tagLookup = remember(allTags) { allTags.associateBy { it.name } }
        val isFrontRich = cs.isFrontRichText.value && cs.frontRichTextInfo.value != null
        val isBackRich = cs.isBackRichText.value && cs.backRichTextInfo.value != null
        net.ericclark.studiare.FullScreenCardViewerDialog(
            text = if (isFrontRich) cs.frontRichTextInfo.value!! else cs.front.value,
            isRichText = isFrontRich,
            notes = cs.frontNotes.value,
            tags = cs.tags.value.mapNotNull { tagLookup[it] },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onDismiss = { viewingCardState = null },
            backText = if (isBackRich) cs.backRichTextInfo.value!! else cs.back.value,
            isBackRichText = isBackRich,
            backNotes = cs.backNotes.value
        )
    }

    showMoveDialogForSelection?.let { ids ->
        net.ericclark.studiare.screens.Dialogs.MoveCardsDialog(
            decks = allDecksState,
            onDismiss = { showMoveDialogForSelection = null },
            onMoveToExisting = { toDeckId -> moveCardStatesToExisting(ids, toDeckId) },
            onMoveToNewDeck = { name -> moveCardStatesToNewDeck(ids, name) }
        )
    }

    showUseTemplateDialogForSelection?.let { ids ->
        net.ericclark.studiare.screens.Dialogs.UseTemplateDialog(
            templateSets = savedTemplateSets,
            onDismiss = { showUseTemplateDialogForSelection = null },
            onApply = { templateSet -> applyTemplateToCardStates(ids, templateSet) },
            onOpenTemplateEditor = {
                pendingUseTemplateIds = ids
                showUseTemplateDialogForSelection = null
                showAdvancedEditor = true
            },
            matchStatusFor = { templateSet ->
                val single = ids.singleOrNull()?.let { singleId -> cards.find { it.id == singleId } }
                if (single != null) templateSet.matchStatus(single.frontNotes.value, single.backNotes.value) else TemplateMatchStatus.NOT_MATCHING
            }
        )
    }

    // Selection table's own filtered/sorted list — see selectionSortType/selectionFilterText
    // above. Hoisted here (not local to the table's own render block) since the toolbar's Select
    // All button and count tile need it too.
    val totalRealCards = remember(cards.toList()) { cards.count { it.front.value.isNotBlank() || it.back.value.isNotBlank() } }
    val selectionCards = remember(cards.toList(), selectionFilterText.trim(), selectionFilterTags, selectionFilterDifficulty, selectionFilterKnownStates, selectionSortType, selectionSortPinnedCardsFirst) {
        val base = cards.filter { it.front.value.isNotBlank() || it.back.value.isNotBlank() }
        val trimmed = selectionFilterText.trim()
        val textFiltered = if (trimmed.isBlank()) base else base.filter {
            it.front.value.contains(trimmed, ignoreCase = true) || it.back.value.contains(trimmed, ignoreCase = true)
        }
        val tagFiltered = if (selectionFilterTags.isEmpty()) textFiltered else textFiltered.filter { it.tags.value.any { tag -> tag in selectionFilterTags } }
        val difficultyFiltered = if (selectionFilterDifficulty == null) tagFiltered else tagFiltered.filter { it.difficulty.value.value == selectionFilterDifficulty }
        val knownFiltered = if (selectionFilterKnownStates.isEmpty()) difficultyFiltered else difficultyFiltered.filter { it.isKnown.value in selectionFilterKnownStates }
        sortCardStates(knownFiltered, selectionSortType, selectionSortPinnedCardsFirst)
    }

    // Adding cards is automatic now (see the trailing-blank-card effect above) — the floating
    // toolbar's trailing action is Save instead. Keeps the old top-bar Save button's
    // enabled/disabled color change (FABs have no built-in `enabled`, so that's done manually
    // here) - hoisted out of the floating toolbar itself (now inside the side sheet host's
    // content lambda, see below) since Scaffold's own floatingActionButton slot no longer needs it.
    val canSave = deckName.isNotBlank() && cards.any { it.front.value.isNotBlank() && it.back.value.isNotBlank() }
    val fabContainerColor = if (canSave) FloatingActionButtonDefaults.containerColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val fabContentColor = if (canSave) contentColorFor(fabContainerColor) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
    val bulkDeckOptionsUnseen = seenInAppTipGroups != null && "editor_deck_options" !in (seenInAppTipGroups ?: emptySet())
    val bulkExtraFieldsUnseen = seenInAppTipGroups != null && filteredCards.isNotEmpty() && "card_editor_extra_fields" !in (seenInAppTipGroups ?: emptySet())
    val bulkEditorTipSteps = buildList {
        if (bulkDeckOptionsUnseen) {
            add(
                net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                    id = "editor_deck_options",
                    title = getText(R.string.tip_editor_deck_options_title),
                    body = getText(R.string.tip_editor_deck_options_body)
                )
            )
        }
        if (bulkExtraFieldsUnseen) {
            add(
                net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                    id = "card_editor_extra_fields",
                    title = getText(R.string.tip_editor_extra_fields_title),
                    body = getText(R.string.tip_editor_extra_fields_body)
                )
            )
        }
    }
    var bulkEditorTipIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(bulkEditorTipSteps.size) {
        if (bulkEditorTipSteps.isEmpty() || bulkEditorTipIndex > bulkEditorTipSteps.lastIndex) {
            bulkEditorTipIndex = 0
        }
    }
    fun markShownBulkEditorGroupsSeen() {
        if (bulkDeckOptionsUnseen) viewModel.markInAppTipGroupSeen("editor_deck_options")
        if (bulkExtraFieldsUnseen) viewModel.markInAppTipGroupSeen("card_editor_extra_fields")
    }
    val isDesktopWideBulk = net.ericclark.studiare.LocalIsDesktopWidth.current
    val bulkEditorTipController = if (
        !selection.inSelectionMode &&
        viewingCardState == null &&
        richTextEditorTarget == null &&
        !showFilterOverlay &&
        (isDesktopWideBulk || deckEditorSheetTab == null) &&
        bulkEditorTipSteps.isNotEmpty()
    ) {
        net.ericclark.studiare.screens.UI_Components.CoachTipController(
            steps = bulkEditorTipSteps,
            activeStepIndex = bulkEditorTipIndex.coerceIn(0, bulkEditorTipSteps.lastIndex),
            onPrevious = { bulkEditorTipIndex = (bulkEditorTipIndex - 1).coerceAtLeast(0) },
            onNext = {
                if (bulkEditorTipIndex >= bulkEditorTipSteps.lastIndex) {
                    markShownBulkEditorGroupsSeen()
                } else {
                    bulkEditorTipIndex++
                }
            },
            onDismissAll = { viewModel.dismissAllInAppTips() },
            onDismissOutside = { markShownBulkEditorGroupsSeen() }
        )
    } else null

    val bulkFocusManager = LocalFocusManager.current
    val bulkScreenFocusRequester = remember { FocusRequester() }
    val reducedMotion = LocalReducedMotion.current
    val isCompactBulkLayout = windowWidthSizeClass == WindowWidthSizeClass.Compact
    val cardListItemOffset = if (isCompactBulkLayout) 1 else 0
    var focusedCardIndex by remember { mutableStateOf<Int?>(null) }
    var editorSwitcherOpenCount by remember { mutableStateOf(0) }
    var overflowMenuCardId by remember { mutableStateOf<String?>(null) }
    var infoToggleTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var containerDirectlyFocused by remember { mutableStateOf(false) }
    var sheetHasFocus by remember { mutableStateOf(false) }

    val bulkNavEnabled = !selection.inSelectionMode &&
        !showFilterOverlay &&
        !showSelectionFilterOverlay &&
        !showSelectionSortDialog &&
        overflowMenuCardId == null

    LaunchedEffect(filteredCards.size, selection.inSelectionMode) {
        if (selection.inSelectionMode) {
            focusedCardIndex = null
            overflowMenuCardId = null
        } else {
            val idx = focusedCardIndex ?: return@LaunchedEffect
            focusedCardIndex = if (filteredCards.isEmpty()) null else idx.coerceIn(0, filteredCards.lastIndex)
        }
    }

    LaunchedEffect(focusedCardIndex, filteredCards.size, cardListItemOffset) {
        val idx = focusedCardIndex ?: return@LaunchedEffect
        if (idx in filteredCards.indices) {
            val listIndex = idx + cardListItemOffset
            val isVisible = lazyListState.layoutInfo.visibleItemsInfo.any { it.index == listIndex }
            if (!isVisible) {
                if (reducedMotion) lazyListState.scrollToItem(listIndex)
                else lazyListState.animateScrollToItem(listIndex)
            }
        }
    }

    fun focusCardTextField(targetCardIndex: Int, focusBack: Boolean) {
        val targetCard = filteredCards.getOrNull(targetCardIndex) ?: return
        focusedCardIndex = targetCardIndex
        val requester = if (focusBack) targetCard.backFocusRequester else targetCard.frontFocusRequester
        coroutineScope.launch {
            val listIndex = targetCardIndex + cardListItemOffset
            val isVisible = lazyListState.layoutInfo.visibleItemsInfo.any { it.index == listIndex }
            if (!isVisible) {
                lazyListState.scrollToItem(listIndex)
                withFrameNanos {}
            }
            if (runCatching { requester.requestFocus() }.isFailure) {
                lazyListState.scrollToItem(listIndex)
                withFrameNanos {}
                runCatching { requester.requestFocus() }
            }
        }
    }

    KeyboardFocusRingScope(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clearKeyboardFocusOnPointerDown { focusedCardIndex = null }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val isMod = event.isCtrlPressed || event.isMetaPressed
                when {
                    isMod && event.key == Key.S -> {
                        if (canSave) saveAction()
                        true
                    }
                    isMod && !selection.inSelectionMode && (event.key == Key.DirectionDown || event.key == Key.DirectionUp) -> {
                        if (filteredCards.isNotEmpty()) {
                            val delta = if (event.key == Key.DirectionDown) 1 else -1
                            val visibleCardIdx = (lazyListState.firstVisibleItemIndex - cardListItemOffset)
                                .coerceIn(0, filteredCards.lastIndex)
                            val base = focusedCardIndex?.coerceIn(0, filteredCards.lastIndex) ?: visibleCardIdx
                            val nextIdx = (base + delta).coerceIn(0, filteredCards.lastIndex)
                            focusCardTextField(nextIdx, focusBack = false)
                            true
                        } else false
                    }
                    event.key == Key.Escape -> {
                        when {
                            overflowMenuCardId != null -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                overflowMenuCardId = null
                                true
                            }
                            showFilterOverlay -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                showFilterOverlay = false
                                true
                            }
                            showSelectionFilterOverlay -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                showSelectionFilterOverlay = false
                                true
                            }
                            selection.inSelectionMode -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                selection.exit()
                                true
                            }
                            sheetHasFocus -> false
                            !containerDirectlyFocused -> {
                                // Focus is inside a card TextField or child control (not the docked
                                // side sheet). Intercept Esc in preview phase before BasicTextField
                                // clears focus to null and immediately return focus to the screen
                                // container so a second Esc can dismiss the editor cleanly.
                                EscapeKeyGuard.suppressNextKeyUp = true
                                runCatching { bulkScreenFocusRequester.requestFocus() }
                                true
                            }
                            focusedCardIndex != null -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                focusedCardIndex = null
                                true
                            }
                            isDirty -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                bulkFocusManager.clearFocus()
                                pendingDiscardAction = null
                                postSaveNavigation = null
                                showUnsavedDialog = true
                                true
                            }
                            else -> false
                        }
                    }
                    // Card-level navigation & contextual shortcuts only run when the screen container
                    // itself holds focus (not while typing in a text field or navigating a docked sheet).
                    !containerDirectlyFocused || !bulkNavEnabled || isMod || event.isAltPressed -> false
                    else -> {
                        val focusedIdx = focusedCardIndex
                        val focusedCard = focusedIdx?.let { filteredCards.getOrNull(it) }
                        val canModifyFocused = focusedCard != null &&
                            (focusedCard.front.value.isNotBlank() || focusedCard.back.value.isNotBlank())
                        val firstVisibleCard = (lazyListState.firstVisibleItemIndex - cardListItemOffset)
                            .coerceIn(0, (filteredCards.size - 1).coerceAtLeast(0))
                        when (event.key) {
                            Key.DirectionDown -> {
                                focusedCardIndex = stepVerticalListIndex(focusedCardIndex, TileNavDirection.DOWN, filteredCards.size, firstVisibleCard)
                                focusedCardIndex != null
                            }
                            Key.DirectionUp -> {
                                focusedCardIndex = stepVerticalListIndex(focusedCardIndex, TileNavDirection.UP, filteredCards.size, firstVisibleCard)
                                focusedCardIndex != null
                            }
                            // Consume Left/Right so arrows only step between cards (never top bar or card controls).
                            Key.DirectionLeft, Key.DirectionRight -> true
                            Key.Enter, Key.NumPadEnter -> {
                                if (focusedCard != null && focusedIdx != null) {
                                    if (focusedCard.isFrontRichText.value) {
                                        richTextCardIndex = focusedIdx
                                        richTextEditorTarget = "front"
                                        richTextInitialHtml = focusedCard.frontRichTextInfo.value ?: focusedCard.front.value
                                        richTextTitle = "Edit Front (Rich Text)"
                                    } else {
                                        focusCardTextField(focusedIdx, focusBack = false)
                                    }
                                    true
                                } else false
                            }
                            Key.V -> {
                                if (focusedCard != null && canModifyFocused) {
                                    viewingCardState = focusedCard
                                    true
                                } else false
                            }
                            Key.D, Key.Delete -> {
                                if (focusedCard != null && canModifyFocused) {
                                    deleteCardsWithUndo(listOf(focusedCard))
                                    true
                                } else false
                            }
                            Key.P -> {
                                if (focusedCard != null) {
                                    focusedCard.isPinned.value = !focusedCard.isPinned.value
                                    true
                                } else false
                            }
                            Key.K -> {
                                if (focusedCard != null) {
                                    focusedCard.isKnown.value = !focusedCard.isKnown.value
                                    true
                                } else false
                            }
                            Key.M -> {
                                if (focusedCard != null && canModifyFocused) {
                                    overflowMenuCardId = focusedCard.id
                                    true
                                } else false
                            }
                            Key.I -> {
                                if (focusedCard != null) {
                                    val nextCount = (infoToggleTarget?.second ?: 0) + 1
                                    infoToggleTarget = focusedCard.id to nextCount
                                    true
                                } else false
                            }
                            Key.One, Key.NumPad1 -> if (focusedCard != null) { focusedCard.difficulty.value = DifficultySetting.ONE; true } else false
                            Key.Two, Key.NumPad2 -> if (focusedCard != null) { focusedCard.difficulty.value = DifficultySetting.TWO; true } else false
                            Key.Three, Key.NumPad3 -> if (focusedCard != null) { focusedCard.difficulty.value = DifficultySetting.THREE; true } else false
                            Key.Four, Key.NumPad4 -> if (focusedCard != null) { focusedCard.difficulty.value = DifficultySetting.FOUR; true } else false
                            Key.Five, Key.NumPad5 -> if (focusedCard != null) { focusedCard.difficulty.value = DifficultySetting.FIVE; true } else false
                            else -> false
                        }
                    }
                }
            }
            .onKeyEvent { event ->
                // Bubbling phase: if a child (e.g. a card TextField) did not consume Escape,
                // exit the child control back to card-level focus. Docked side sheets consume
                // Escape themselves before it ever bubbles here.
                if (event.type == KeyEventType.KeyDown &&
                    event.key == Key.Escape &&
                    !containerDirectlyFocused &&
                    !selection.inSelectionMode
                ) {
                    EscapeKeyGuard.suppressNextKeyUp = true
                    runCatching { bulkScreenFocusRequester.requestFocus() }
                    true
                } else false
            }
            .onFocusChanged { containerDirectlyFocused = it.isFocused }
            .autoFocusable(focusRequester = bulkScreenFocusRequester, enabled = bulkNavEnabled && !sheetHasFocus)
    ) {
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        floatingActionButtonPosition = if (windowWidthSizeClass == WindowWidthSizeClass.Compact) FabPosition.Center else FabPosition.End,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.DECK_EDITOR,
                title = {
                    net.ericclark.studiare.screens.UI_Components.EditorModeTitleDropdown(
                        title = if (deckWithCards == null) getText(R.string.deck_create) else deckName,
                        isBulkEditor = true,
                        alwaysOpenBulkEditor = alwaysOpenBulkEditor,
                        onSelectBulkEditor = { selectedBulk ->
                            if (!selectedBulk && deckWithCards != null) {
                                // Replace this screen in the back stack instead of pushing on top of
                                // it, so Simple Editor's back button (and save/discard) exits straight
                                // past Bulk Editor too — mirrors Simple Editor's own Bulk Editor switch.
                                val goToSimpleEditor = {
                                    // Saved under Bulk Editor's own key, not Simple's — this is
                                    // what lets *returning* to Bulk Editor restore where Bulk Editor
                                    // itself was left, not a position borrowed from Simple Editor's
                                    // different layout.
                                    viewModel.setBulkEditorScrollHandoff(
                                        deckWithCards.deck.id,
                                        lazyListState.firstVisibleItemIndex,
                                        lazyListState.firstVisibleItemScrollOffset
                                    )
                                    val bulkEditorRoute = navController.currentBackStackEntry?.destination?.route ?: "deckEditor?deckId={deckId}"
                                    navController.navigate("simpleEditor?deckId=${deckWithCards.deck.id}") {
                                        popUpTo(bulkEditorRoute) { inclusive = true }
                                    }
                                }
                                if (isDirty) {
                                    // "Discard" abandons changes and goes straight to Simple Editor;
                                    // "Save" should land there too, not wherever Bulk Editor was
                                    // opened from, so saveAction's own navigation is overridden.
                                    pendingDiscardAction = goToSimpleEditor
                                    postSaveNavigation = goToSimpleEditor
                                    showUnsavedDialog = true
                                } else {
                                    goToSimpleEditor()
                                }
                            }
                        },
                        onSetAlwaysOpenBulkEditor = { viewModel.setAlwaysOpenBulkEditor(it) },
                        canSwitchMode = deckWithCards != null,
                        externalOpenCount = editorSwitcherOpenCount
                    )
                },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = {
                        if (isDirty) {
                            pendingDiscardAction = null
                            postSaveNavigation = null
                            showUnsavedDialog = true
                        } else {
                            navController.popBackStack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                },
                actions = {
                    // Template Editor and Deck Options moved into the bottom floating toolbar —
                    // see floatingActionButton below. Linkage Settings stays here (child sets only).
                    if (isChildSet) {
                        TooltipIconButton(description = getText(R.string.linkage_settings), onClick = { showLinkageDialog = true }) {
                            Icon(Icons.Default.Link, contentDescription = getText(R.string.linkage_settings))
                        }
                    }
                },
                sheetButton = {
                    net.ericclark.studiare.screens.UI_Components.CoachTooltipAnchor(
                        stepId = "editor_deck_options",
                        controller = bulkEditorTipController,
                        positioning = androidx.compose.material3.TooltipAnchorPosition.Below,
                        highlightShape = androidx.compose.foundation.shape.CircleShape,
                        highlightContainerAlpha = 0.4f
                    ) {
                        net.ericclark.studiare.screens.UI_Components.DeckEditorSheetButton(
                            onClick = {
                                deckEditorSheetTab = if (deckEditorSheetTab != null) null else net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.STATISTICS
                            }
                        )
                    }
                },
                suppressShortcutsButton = true
            )
        },
        floatingActionButton = {
            if (selection.inSelectionMode) {
                // Ordered least- to most-important, left to right — the end of this list sits
                // immediately next to Close on the right, so the most-used actions are the ones
                // that never need a scroll to reach. "Select All" is always present (it applies
                // equally with nothing selected) and stays rightmost, nearest Close; "Edit" only
                // ever applies to exactly one selected card, so it's the one action that animates
                // in/out as the selection count crosses between 1 and 2+ — kept close to the right
                // edge too, so it surfaces right next to Select All/Close instead of appearing
                // off-screen at a scrolled-away end of the list.
                // The 4th key is a value snapshot (not an identity one): selectionCards holds
                // long-lived CardEditorState instances whose isPinned/isKnown are MutableStates
                // mutated in place (setPinnedForSelection/setKnownForSelection below never replace
                // the CardEditorState itself), so the list's own identity/structural equality never
                // changes just from toggling one - without this, the pin/known action below would
                // go stale (keep showing the action just clicked) until something else forced a
                // different key, instead of flipping to the opposite action right away.
                val selectedAttributeSnapshot = selectionCards.filter { it.id in selection.selected }
                    .map { it.isPinned.value to it.isKnown.value }
                val cardActions = remember(selection.selected, filteredCards.toList(), selectionCards, selectedAttributeSnapshot) {
                    val selectAll = SelectionAction(
                        id = "selectAll",
                        icon = Icons.Default.SelectAll,
                        label = getText(context, R.string.select_all),
                        onClick = { selection.toggleAllWithin(selectionCards.map { it.id }.toSet()) }
                    )
                    if (selection.selected.isEmpty()) {
                        listOf(selectAll)
                    } else {
                        val selectedCardStates = selectionCards.filter { it.id in selection.selected }
                        val pinAction = if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedCardStates) { it.isPinned.value }) {
                            SelectionAction(
                                id = "unpin",
                                icon = Icons.Outlined.PushPin,
                                label = getText(context, R.string.mark_as_not_pinned),
                                onClick = { setPinnedForSelection(selection.selected, false) }
                            )
                        } else {
                            SelectionAction(
                                id = "pin",
                                icon = Icons.Default.PushPin,
                                label = getText(context, R.string.mark_as_pinned),
                                onClick = { setPinnedForSelection(selection.selected, true) }
                            )
                        }
                        val knownAction = if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedCardStates) { it.isKnown.value }) {
                            SelectionAction(
                                id = "unknown",
                                icon = Icons.Default.Close,
                                label = getText(context, R.string.mark_as_not_known),
                                iconContent = {
                                    net.ericclark.studiare.components.MaterialSymbol(
                                        codepoint = net.ericclark.studiare.components.MaterialSymbols.PENDING,
                                        contentDescription = null,
                                        fill = 0f,
                                        size = 24.dp
                                    )
                                },
                                onClick = { setKnownForSelection(selection.selected, false) }
                            )
                        } else {
                            SelectionAction(
                                id = "known",
                                icon = Icons.Default.Check,
                                label = getText(context, R.string.mark_as_known),
                                iconContent = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                onClick = { setKnownForSelection(selection.selected, true) }
                            )
                        }
                        val others = listOf(
                            pinAction,
                            knownAction,
                            SelectionAction(
                                id = "tag",
                                icon = Icons.Default.Label,
                                label = getText(context, R.string.tag),
                                onClick = { showTagDialogForSelection = selection.selected }
                            ),
                            SelectionAction(
                                id = "clone",
                                icon = Icons.Default.ContentCopy,
                                label = getText(context, R.string.clone),
                                onClick = {
                                    val ids = selection.selected
                                    selection.exit()
                                    cloneCardStates(ids)
                                }
                            ),
                            SelectionAction(
                                id = "move",
                                icon = Icons.Default.DriveFileMove,
                                label = getText(context, R.string.move),
                                onClick = {
                                    val ids = selection.selected
                                    selection.exit()
                                    showMoveDialogForSelection = ids
                                }
                            ),
                            SelectionAction(
                                id = "useTemplate",
                                icon = Icons.Default.Description,
                                label = getText(context, R.string.use_template),
                                onClick = {
                                    val ids = selection.selected
                                    selection.exit()
                                    showUseTemplateDialogForSelection = ids
                                }
                            ),
                            SelectionAction(
                                id = "edit",
                                icon = Icons.Default.Edit,
                                label = getText(context, R.string.edit),
                                onClick = {
                                    val targetId = selection.selected.firstOrNull()
                                    selection.exit()
                                    val index = filteredCards.indexOfFirst { it.id == targetId }
                                    if (index >= 0) coroutineScope.launch { lazyListState.jumpThenAnimateTo(index) }
                                }
                            ),
                            SelectionAction(
                                id = "difficulty",
                                icon = Icons.Default.Speed,
                                label = getText(context, R.string.difficulty),
                                onClick = { showDifficultyDialogForSelection = selection.selected }
                            ),
                            SelectionAction(
                                id = "clearData",
                                icon = Icons.Default.RestartAlt,
                                label = getText(context, R.string.clear_data),
                                isDestructive = true,
                                // Doesn't exit selection — clearing data removes nothing, so
                                // (unlike clone/move/delete) there's no reason to drop out of
                                // multi-select; the confirmation dialog floats on top of it.
                                onClick = { showClearDataConfirmForSelection = selection.selected }
                            ),
                            SelectionAction(
                                id = "delete",
                                icon = Icons.Default.Delete,
                                label = getText(context, R.string.delete),
                                isDestructive = true,
                                onClick = {
                                    val toDelete = cards.filter { it.id in selection.selected }
                                    selection.exit()
                                    deleteCardsWithUndo(toDelete)
                                }
                            )
                        )
                        // "Edit" only once exactly one card is selected; "Move" needs an existing,
                        // already-persisted deck to move out of (see moveCardStatesToExisting/
                        // ...ToNewDeck). Everything else needs ≥1.
                        others.filter { it.id != "edit" || selection.selected.size == 1 }
                            .filter { it.id != "move" || deckWithCards != null } + selectAll
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    // Same mini toolbar as the normal screen's — scroll-to-top/bottom and search —
                    // minus Save/Deck-Info/Deck-Settings, plus a Sort icon in their place: sorting
                    // and filtering here only rearrange/narrow this table (see
                    // selectionSortType/selectionFilterText above), never the deck's own saved sort.
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
                    ) {
                        TooltipIconButton(
                            description = getText(R.string.scroll_to_bottom),
                            onClick = { coroutineScope.launch { selectionLazyListState.jumpThenAnimateTo((selectionCards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE) } }
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = getText(R.string.scroll_to_bottom))
                        }
                        TooltipIconButton(
                            description = getText(R.string.scroll_to_top),
                            onClick = { coroutineScope.launch { selectionLazyListState.jumpThenAnimateTo(0) } }
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = getText(R.string.scroll_to_top))
                        }
                        TooltipIconButton(description = getText(R.string.cards_filter_), onClick = { showSelectionFilterOverlay = !showSelectionFilterOverlay }) {
                            Icon(Icons.Default.Search, contentDescription = getText(R.string.cards_filter_))
                        }
                        TooltipIconButton(description = getText(R.string.sort_and_priority), onClick = { showSelectionSortDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = getText(R.string.sort_and_priority))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                    ) {
                        SelectionActionBar(
                            actions = cardActions,
                            modifier = Modifier.weight(1f)
                        )
                        // The count tile floats above Close via a pure visual offset (doesn't add
                        // to this Box's measured size), so Close/the action bar's top edges stay
                        // aligned with each other. Select All now lives inside the scrollable bar
                        // itself (see cardActions above), always rightmost next to Close.
                        Box {
                            FloatingActionButton(
                                onClick = { selection.exit() },
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ) {
                                Icon(Icons.Default.Close, contentDescription = getText(R.string.cancel))
                            }
                            SelectionCountTile(
                                selectedCount = selection.selected.size,
                                totalCount = totalRealCards,
                                modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                            )
                        }
                    }
                }
            }
            // Else-branch (the normal, non-selection floating toolbar) moved into the side sheet
            // host's own content lambda below - see the comment there for why.
        }
    ) { padding ->
        net.ericclark.studiare.screens.UI_Components.DeckEditorSheetHost(
            viewModel = viewModel,
            screenId = ShortcutScreen.DECK_EDITOR,
            sheetTab = deckEditorSheetTab,
            onTabChange = { deckEditorSheetTab = it },
            onDismiss = { deckEditorSheetTab = null },
            padding = padding,
            statisticsContent = deckEditorStatisticsContent,
            sortContent = deckEditorSortContent,
            settingsContent = deckEditorSettingsContent,
            // Looser than the Simple Editor's own LocalIsDesktopWidth default - docks starting at
            // the same width this screen's old inline wide-screen stats column already appeared
            // at, so Deck Statistics stays visible under the same circumstances as before.
            isWideLayout = windowWidthSizeClass != WindowWidthSizeClass.Compact,
            persistOpenState = !isInitialNewDeckDialog,
            title = getText(R.string.bulk_editor),
            onSheetHasFocusChange = { sheetHasFocus = it }
        ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Gated on mainContentReady (see its declaration above) so the card list's genuinely
            // expensive first composition happens after, not during, the NavHost transition into
            // this screen — a plain fade covers its otherwise-abrupt appearance. DEBUG-only.
            AnimatedVisibility(
                visible = mainContentReady,
                enter = fadeIn(),
                exit = ExitTransition.None,
                modifier = Modifier.fillMaxSize()
            ) {
                // selection.inSelectionMode swaps the whole content area between the spacious
                // card-editor list and the compact multi-select table — a density/mode change on
                // this same screen, not a "deeper/back" navigation, so a symmetric scale+fade
                // crossfade is used rather than a directional slide (that's reserved for the
                // Decks screen's pane-depth navigation). Same transitionSpec shape as
                // SettingsScreen.kt's wide/compact layout swap (the other non-hierarchical
                // "mode swap" in this app) for consistency, and genuinely M3 Expressive: both
                // specs resolve to real spring tokens via motionScheme (see Theme.kt's
                // `motionScheme = MotionScheme.expressive()`), not a legacy tween. No separate
                // transitionSettled/debug gate needed here — this AnimatedContent is already
                // nested inside the mainContentReady-gated AnimatedVisibility above, so it never
                // composes (let alone animates) until that NavHost-entrance gate has already
                // settled, same as SettingsScreen.kt nests its own layout-swap inside
                // hasComposedSettingsOnce.
                AnimatedContent(
                    targetState = selection.inSelectionMode,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.95f, animationSpec = motionScheme.defaultSpatialSpec()) +
                            fadeIn(animationSpec = motionScheme.defaultEffectsSpec())) togetherWith
                            (scaleOut(targetScale = 1.05f, animationSpec = motionScheme.defaultSpatialSpec()) +
                                fadeOut(animationSpec = motionScheme.defaultEffectsSpec()))
                    },
                    // scaleOut's 1.05x is a pure graphicsLayer transform on the exiting child, not
                    // a layout-bounds change — with both sides here being tall scrolling lists
                    // (not SettingsScreen.kt's static content, where the same 1.05x is imperceptible),
                    // that extra 5% drew past the exiting list's own edge and revealed a sliver of
                    // one more row underneath the entering content until the exit animation's
                    // composition was disposed. clipToBounds() keeps both children's drawing inside
                    // this container's real bounds regardless of their enter/exit scale.
                    modifier = Modifier.clipToBounds(),
                    label = "cardSelectionTableTransition"
                ) { inSelectionMode ->
                if (inSelectionMode) {
                    // Same compact table regardless of window width — it's already dense enough
                    // not to need a separate wide-screen arrangement like the normal card list has.
                    // selectionCards (sorted/filtered by the selection-local state, not the deck's
                    // own) is hoisted to the outer function body — the toolbar below needs it too.
                    Box(modifier = Modifier.fillMaxSize()) {
                        CardSelectionTable(
                            cards = selectionCards,
                            selected = selection.selected,
                            onToggle = { id -> selection.toggle(id) },
                            onDeleteOne = { card -> deleteCardsWithUndo(listOf(card)) },
                            onToggleKnownOne = { card -> card.isKnown.value = !card.isKnown.value },
                            onTogglePinOne = { card -> card.isPinned.value = !card.isPinned.value },
                            listState = selectionLazyListState,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (selectionCards.size > 3) {
                            // Same grabbable fast-scroll slider the normal card list uses.
                            CustomVerticalScrollbar(
                                listState = selectionLazyListState,
                                bottomClearance = 120.dp,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .padding(top = dimensions.paddingMedium)
                            )
                        }
                    }
                } else if (windowWidthSizeClass != WindowWidthSizeClass.Compact) {
                    // WIDE SCREEN LAYOUT — Deck Statistics used to show here as a left-hand column;
                    // it now lives in the side sheet's own Statistics tab (docked at this same
                    // width threshold via DeckEditorSheetHost's isWideLayout). On Expanded widths
                    // (>=840dp), cap card width to 1/2 of the full screen width and center them
                    // horizontally inside the card pane.
                    val isExpandedWidth = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
                    val fullScreenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
                    val expandedMaxCardWidth = fullScreenWidth / 2f
                    Row(
                        modifier = Modifier.padding(dimensions.paddingMedium),
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.weight(1f)) {
                                LazyColumn(
                                    state = lazyListState,
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = if (isExpandedWidth) Alignment.CenterHorizontally else Alignment.Start,
                                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                                    contentPadding = PaddingValues(bottom = 120.dp)
                                ) {
                                    itemsIndexed (
                                        filteredCards,
                                        key = { _, item -> item.id }) { index, cardState ->
                                      CompositionLocalProvider(net.ericclark.studiare.LocalCurrentDeckName provides deckName) {
                                        CardEditor(
                                            cardState = cardState,
                                            cardNumber = index + 1,
                                            totalCards = filteredCards.count { it.front.value.isNotBlank() || it.back.value.isNotBlank() },
                                            canDelete = cardState.front.value.isNotBlank() || cardState.back.value.isNotBlank(),
                                            onDelete = { deleteCardsWithUndo(listOf(cardState)) },
                                            onKnownClick = {
                                                cardState.isKnown.value = !cardState.isKnown.value
                                            },
                                            onPinClick = {
                                                cardState.isPinned.value = !cardState.isPinned.value
                                            },
                                            onViewFullScreen = { viewingCardState = cardState },
                                            onCloneClick = { cloneCardStates(setOf(cardState.id)) },
                                            onMoveClick = if (deckWithCards != null) { { showMoveDialogForSelection = setOf(cardState.id) } } else null,
                                            onUseTemplateClick = { showUseTemplateDialogForSelection = setOf(cardState.id) },
                                            onClearDataClick = { showClearDataConfirmForSelection = setOf(cardState.id) },
                                            allTags = allTags,
                                            currentDeckTags = currentDeckTags,
                                            tagNormalization = tagNormalization,
                                            onUpdateTags = { newTags ->
                                                cardState.tags.value = newTags.toList()
                                            },
                                            onCreateTag = { name, color ->
                                                viewModel.saveTagDefinition(
                                                    TagDefinition(
                                                        name = name,
                                                        color = color
                                                    )
                                                )
                                            },
                                            onSetTagNormalization = { viewModel.setTagNormalization(it) },
                                            onRenameTag = { tag, oldName ->
                                                viewModel.renameTag(tag, oldName)
                                                if (tag.name != oldName) {
                                                    cards.forEach { cs ->
                                                        if (oldName in cs.tags.value) {
                                                            cs.tags.value = cs.tags.value.map { if (it == oldName) tag.name else it }
                                                        }
                                                    }
                                                }
                                            },
                                            onDeleteTag = { tag -> viewModel.deleteTagDefinition(tag) },
                                            onOpenRichTextEditor = { target, initialHtml, title ->
                                                richTextCardIndex = index
                                                richTextEditorTarget = target
                                                richTextInitialHtml = initialHtml
                                                richTextTitle = title
                                            },
                                            snackbarHostState = snackbarHostState,
                                            coroutineScope = coroutineScope,
                                            modifier = Modifier
                                                .let { if (isExpandedWidth) it.widthIn(max = expandedMaxCardWidth) else it }
                                                .let {
                                                    if (cardAnimationsEnabled) it.animateItem(
                                                        fadeInSpec = motionScheme.defaultEffectsSpec(),
                                                        fadeOutSpec = motionScheme.defaultEffectsSpec(),
                                                        placementSpec = motionScheme.defaultSpatialSpec()
                                                    ) else it
                                                },
                                            normalizationType = normalizationType,
                                            textCorrections = textCorrections,
                                            nextCardFocusRequester = filteredCards.getOrNull(index + 1)?.frontFocusRequester,
                                            previousCardFocusRequester = filteredCards.getOrNull(index - 1)?.backFocusRequester,
                                            onTabToNextCard = if (index + 1 < filteredCards.size) {
                                                { focusCardTextField(index + 1, focusBack = false) }
                                            } else null,
                                            onTabToPreviousCard = if (index > 0) {
                                                { focusCardTextField(index - 1, focusBack = true) }
                                            } else null,
                                            isKeyboardFocused = !net.ericclark.studiare.LocalDockedSheetHasFocus.current && focusedCardIndex == index,
                                            externalShowOverflowMenu = overflowMenuCardId == cardState.id,
                                            onDismissExternalOverflowMenu = {
                                                if (overflowMenuCardId == cardState.id) overflowMenuCardId = null
                                            },
                                            externalInfoToggleCount = if (infoToggleTarget?.first == cardState.id) infoToggleTarget!!.second else 0,
                                            playNoteEntranceAnimations = cardAnimationsEnabled,
                                            coachTipController = if (index == 0) bulkEditorTipController else null
                                        )
                                      }
                                    }
                                }
                                if (filteredCards.size > 3)
                                {
                                    // Custom Fast Scroll Slider (Wide Mode)
                                    CustomVerticalScrollbar(
                                        listState = lazyListState,
                                        bottomClearance = 120.dp,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(30.dp)
                                            .fillMaxHeight()
                                            .padding(top = dimensions.paddingMedium)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // NARROW SCREEN LAYOUT
                    Column {
                        Box(modifier = Modifier.weight(1f)) {
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = dimensions.paddingMedium,
                                    end = dimensions.paddingMedium,
                                    top = dimensions.paddingMedium,
                                    bottom = 120.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                            ) {
                                item {
                                    // Deck info now opens as a dialog from the bottom toolbar (see
                                    // floatingActionButton) instead of expanding inline here.
                                    Text(getText(R.string.cards), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = dimensions.paddingSmall))
                                }
                                itemsIndexed(filteredCards, key = { _, item -> item.id }) { index, cardState ->
                                  CompositionLocalProvider(net.ericclark.studiare.LocalCurrentDeckName provides deckName) {
                                    CardEditor(
                                        cardState = cardState,
                                        cardNumber = index + 1,
                                        totalCards = filteredCards.count { it.front.value.isNotBlank() || it.back.value.isNotBlank() },
                                        canDelete = cardState.front.value.isNotBlank() || cardState.back.value.isNotBlank(),
                                        onDelete = { deleteCardsWithUndo(listOf(cardState)) },
                                        onKnownClick = { cardState.isKnown.value = !cardState.isKnown.value },
                                        onPinClick = { cardState.isPinned.value = !cardState.isPinned.value },
                                        onViewFullScreen = { viewingCardState = cardState },
                                        onCloneClick = { cloneCardStates(setOf(cardState.id)) },
                                        onMoveClick = if (deckWithCards != null) { { showMoveDialogForSelection = setOf(cardState.id) } } else null,
                                        onUseTemplateClick = { showUseTemplateDialogForSelection = setOf(cardState.id) },
                                        onClearDataClick = { showClearDataConfirmForSelection = setOf(cardState.id) },
                                        allTags = allTags,
                                        currentDeckTags = currentDeckTags,
                                        tagNormalization = tagNormalization,
                                        onUpdateTags = { newTags -> cardState.tags.value = newTags.toList() },
                                        onCreateTag = { name, color -> viewModel.saveTagDefinition(
                                            TagDefinition(
                                                name = name,
                                                color = color
                                            )
                                        ) },
                                        onSetTagNormalization = { viewModel.setTagNormalization(it) },
                                        onRenameTag = { tag, oldName ->
                                            viewModel.renameTag(tag, oldName)
                                            if (tag.name != oldName) {
                                                cards.forEach { cs ->
                                                    if (oldName in cs.tags.value) {
                                                        cs.tags.value = cs.tags.value.map { if (it == oldName) tag.name else it }
                                                    }
                                                }
                                            }
                                        },
                                        onDeleteTag = { tag -> viewModel.deleteTagDefinition(tag) },
                                        onOpenRichTextEditor = { target, initialHtml, title ->
                                            richTextCardIndex = index
                                            richTextEditorTarget = target
                                            richTextInitialHtml = initialHtml
                                            richTextTitle = title
                                        },
                                        snackbarHostState = snackbarHostState,
                                        coroutineScope = coroutineScope,
                                        modifier = (if (cardAnimationsEnabled) Modifier.animateItem(
                                            fadeInSpec = motionScheme.defaultEffectsSpec(),
                                            fadeOutSpec = motionScheme.defaultEffectsSpec(),
                                            placementSpec = motionScheme.defaultSpatialSpec()
                                        ) else Modifier).highlightFlash(highlightedCardId == cardState.id, dimensions.cornerRadiusMedium),
                                        normalizationType = normalizationType,
                                        textCorrections = textCorrections,
                                        nextCardFocusRequester = filteredCards.getOrNull(index + 1)?.frontFocusRequester,
                                        previousCardFocusRequester = filteredCards.getOrNull(index - 1)?.backFocusRequester,
                                        onTabToNextCard = if (index + 1 < filteredCards.size) {
                                            { focusCardTextField(index + 1, focusBack = false) }
                                        } else null,
                                        onTabToPreviousCard = if (index > 0) {
                                            { focusCardTextField(index - 1, focusBack = true) }
                                        } else null,
                                        isKeyboardFocused = !net.ericclark.studiare.LocalDockedSheetHasFocus.current && focusedCardIndex == index,
                                        externalShowOverflowMenu = overflowMenuCardId == cardState.id,
                                        onDismissExternalOverflowMenu = {
                                            if (overflowMenuCardId == cardState.id) overflowMenuCardId = null
                                        },
                                        externalInfoToggleCount = if (infoToggleTarget?.first == cardState.id) infoToggleTarget!!.second else 0,
                                        playNoteEntranceAnimations = cardAnimationsEnabled,
                                        coachTipController = if (index == 0) bulkEditorTipController else null
                                    )
                                  }
                                }
                            }

                            if (filteredCards.size > 3)
                            {
                                // Custom Fast Scroll Slider (Narrow Mode)
                                CustomVerticalScrollbar(
                                    listState = lazyListState,
                                    bottomClearance = 120.dp,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(30.dp)
                                        .fillMaxHeight()
                                        .padding(top = dimensions.paddingMedium)
                                )
                            }
                        }
                    }
                }
                }
            }
            // The normal (non-selection) floating toolbar - moved out of Scaffold's own
            // floatingActionButton slot (which sits outside DeckEditorSheetHost entirely, so
            // FabPosition there always centers/ends over the *whole* screen, docked panel
            // included) and into this content lambda instead, so it's centered over exactly the
            // width this lambda was given - the full screen when the sheet is closed/modal, or
            // just the non-panel side when a standard (docked) panel is showing. Previously
            // right-aligned (FabPosition.End) on wide screens; now always centered, per the
            // explicit ask to move it to center on extended screens.
            if (!selection.inSelectionMode) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    // "Vibrant" toolbar colors tint the bar with primaryContainer instead of the
                    // standard variant's surfaceContainer — the latter sat too close in tone to the
                    // cards behind it in dark mode; this stays theme/dynamic-color-aware either way.
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = dimensions.paddingMedium),
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = { if (canSave) saveAction() },
                            modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S") { if (canSave) saveAction() },
                            containerColor = fabContainerColor,
                            contentColor = fabContentColor
                        ) {
                            Icon(Icons.Default.Check, contentDescription = getText(R.string.save))
                        }
                    }
                ) {
                    TooltipIconButton(
                        description = getText(R.string.scroll_to_bottom),
                        onClick = { coroutineScope.launch { lazyListState.jumpThenAnimateTo((filteredCards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE) } },
                        modifier = Modifier.withShortcut(Key.DirectionDown, "↓") {
                            coroutineScope.launch { lazyListState.jumpThenAnimateTo((filteredCards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE) }
                        }
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = getText(R.string.scroll_to_bottom))
                    }
                    TooltipIconButton(
                        description = getText(R.string.scroll_to_top),
                        onClick = { coroutineScope.launch { lazyListState.jumpThenAnimateTo(0) } },
                        modifier = Modifier.withShortcut(Key.DirectionUp, "↑") {
                            coroutineScope.launch { lazyListState.jumpThenAnimateTo(0) }
                        }
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = getText(R.string.scroll_to_top))
                    }
                    TooltipIconButton(
                        description = getText(R.string.cards_filter_),
                        onClick = { showFilterOverlay = !showFilterOverlay },
                        modifier = Modifier.withShortcut(Key.F, "F") { showFilterOverlay = !showFilterOverlay }
                    ) {
                        Icon(Icons.Default.Search, contentDescription = getText(R.string.cards_filter_))
                    }
                    TooltipIconButton(
                        description = getText(R.string.select_cards),
                        onClick = { selection.enter() },
                        modifier = Modifier.withShortcut(Key.X, "X") { selection.enter() }
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = getText(R.string.select_cards))
                    }
                }
            }
        }
        }
    }
    }
    }

    FloatingFilterOverlay(
        visible = showFilterOverlay,
        filterText = filterText,
        onFilterTextChange = { filterText = it },
        onDismiss = { showFilterOverlay = false },
        availableTags = currentDeckTagDefinitions,
        selectedTags = filterTags,
        onToggleTag = { name -> filterTags = if (name in filterTags) filterTags - name else filterTags + name },
        showQuickFilters = true,
        selectedDifficulty = filterDifficulty,
        onDifficultySelected = { d -> filterDifficulty = d },
        selectedKnownStates = filterKnownStates,
        onToggleKnown = { k -> filterKnownStates = if (k in filterKnownStates) filterKnownStates - k else filterKnownStates + k },
        extraBottomSpacing = 32.dp
    )

    FloatingFilterOverlay(
        visible = showSelectionFilterOverlay,
        filterText = selectionFilterText,
        onFilterTextChange = { selectionFilterText = it },
        onDismiss = { showSelectionFilterOverlay = false },
        availableTags = currentDeckTagDefinitions,
        selectedTags = selectionFilterTags,
        onToggleTag = { name -> selectionFilterTags = if (name in selectionFilterTags) selectionFilterTags - name else selectionFilterTags + name },
        showQuickFilters = true,
        selectedDifficulty = selectionFilterDifficulty,
        onDifficultySelected = { d -> selectionFilterDifficulty = d },
        selectedKnownStates = selectionFilterKnownStates,
        onToggleKnown = { k -> selectionFilterKnownStates = if (k in selectionFilterKnownStates) selectionFilterKnownStates - k else selectionFilterKnownStates + k },
        // Taller than the non-selection overlay's clearance: selection mode's own bottom content
        // (Scaffold's floatingActionButton slot here) stacks two rows - the scroll/filter/sort
        // HorizontalFloatingToolbar, then the SelectionActionBar + Close FAB row below it - not
        // the single-row toolbar the base 96.dp + 32.dp clearance was sized for.
        extraBottomSpacing = 112.dp
    )

    if (showSelectionSortDialog) {
        SortCardsDialog(
            sortType = selectionSortType,
            sortPinnedCardsFirst = selectionSortPinnedCardsFirst,
            onDismiss = { showSelectionSortDialog = false },
            onSortTypeChange = { selectionSortType = it },
            onSortPinnedCardsFirstChange = { selectionSortPinnedCardsFirst = it }
        )
    }
}
