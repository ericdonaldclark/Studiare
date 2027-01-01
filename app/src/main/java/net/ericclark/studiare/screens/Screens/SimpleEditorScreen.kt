package net.ericclark.studiare.screens.Screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import net.ericclark.studiare.withShortcut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepSimpleGridIndex
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.launch
import net.ericclark.studiare.highlightFlash
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.snapshotFlow
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.LocalNavAnimatedVisibilityScope
import net.ericclark.studiare.TooltipIconButton
import kotlinx.coroutines.flow.first
import net.ericclark.studiare.components.CardMetadataContent
import net.ericclark.studiare.components.FlippableCardShell
import net.ericclark.studiare.components.FloatingFilterOverlay
import net.ericclark.studiare.components.TagChip
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.components.jumpThenAnimateTo
import net.ericclark.studiare.data.Card as CardEntity
import net.ericclark.studiare.data.CardDataForSave
import net.ericclark.studiare.data.CardEditorState
import net.ericclark.studiare.data.CardFlag
import net.ericclark.studiare.data.DeckSortMode
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.DifficultySetting
import net.ericclark.studiare.data.NoteField
import net.ericclark.studiare.data.matchStatus
import net.ericclark.studiare.data.NormalizationType
import net.ericclark.studiare.data.TagDefinition
import net.ericclark.studiare.data.TextCorrectionSettings
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.data.toCardDataForSave
import net.ericclark.studiare.data.toEditorState
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import java.util.UUID
import net.ericclark.studiare.screens.Dialogs.AdvancedDeckEditorDialog
import net.ericclark.studiare.screens.Dialogs.CardEditDialog
import net.ericclark.studiare.screens.Dialogs.CardEditDialogMode
import net.ericclark.studiare.screens.Dialogs.ClearCardDataConfirmDialog
import net.ericclark.studiare.screens.UI_Components.FlowRow
import net.ericclark.studiare.screens.UI_Components.SelectableTileOverlay
import net.ericclark.studiare.screens.UI_Components.SelectionAction
import net.ericclark.studiare.screens.UI_Components.SelectionActionBar
import net.ericclark.studiare.screens.UI_Components.SelectionCountTile
import net.ericclark.studiare.screens.UI_Components.rememberSelectionController
import androidx.activity.compose.BackHandler

/**
 * The default destination when editing an existing deck: a condensed grid of read-only card
 * tiles. Tapping a tile opens [CardEditDialog] for a focused single-card edit; adding a card
 * opens the same dialog blank. Every dialog action (Save/Add/Add More/Delete) persists
 * immediately via [FlashcardViewModel.saveSingleCard]/[FlashcardViewModel.deleteSingleCard] —
 * there's no top-level Save here, unlike the full "Bulk Editor" ([DeckEditorScreen]) this
 * screen's Bulk Editor button leads to for anything beyond quick per-card edits.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SimpleEditorScreen(
    navController: NavController,
    deckWithCards: DeckWithCards?,
    viewModel: FlashcardViewModel
) {
    // Confirmed via timing logs: this screen's first composition costs ~500ms (body-start to
    // committed), which is what was swallowing the NavHost's enter transition whole — any
    // transition duration shorter than that never gets a chance to paint an intermediate frame,
    // since by the time the first real frame is drawn, the animation's own clock already reports
    // past its end. Same root cause already diagnosed for Settings' "Customization" category
    // (see its own comment: "the heavy first-time class-load/JIT of that category"), not an
    // algorithmic cost in this screen's own code — grep/read of the grid and its tiles found
    // nothing expensive, and the cost doesn't scale with card count (198 cards here; the grid is
    // properly lazy, only ~6-12 tiles actually compose up front). Same fix as Settings: let the
    // transition play over empty chrome first, defer the heavy content until it's visually
    // settled instead of composing it mid-transition.
    //
    // DEBUG-only: user experimentally disabled this gate entirely and verified on-device, on a
    // release build with a baseline profile covering this screen (generated specifically to
    // exercise a many-card deck open — see baselineprofile module's BaselineProfileGenerator.kt),
    // against the largest real deck in the app (198 cards) — the transition held up reliably
    // without the gate. A release build's AOT-compiled hot paths make the first composition fast
    // enough not to need this safety net; a debug build is always JIT-interpreted regardless of
    // the baseline profile (which only applies to release-type builds at all), so the original
    // swallowed-transition risk this gate exists for is still real there. No evidence yet either
    // way for low-end release-build devices — if that turns out to be a problem, this is the
    // place to broaden the condition, not rebuild the gate from scratch.
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var mainContentReady by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        if (!BuildConfig.DEBUG) return@LaunchedEffect
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == EnterExitState.Visible }
        mainContentReady = true
    }
    val dimensions = LocalStudiareDimensions.current
    val allTags by viewModel.tags.collectAsState()
    val tagNormalization by viewModel.tagNormalization.collectAsState()
    val savedTemplateSets by viewModel.templateSets.collectAsState()
    val alwaysOpenBulkEditor by viewModel.alwaysOpenBulkEditor.collectAsState()
    val allDecksState by viewModel.allDecks.observeAsState(emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showBackupExport by remember { mutableStateOf(false) }
    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(show = showBackupExport, onDismiss = { showBackupExport = false }, viewModel = viewModel)

    var editingCard by remember { mutableStateOf<CardEntity?>(null) }
    var viewingCard by remember { mutableStateOf<CardEntity?>(null) }
    var showTagDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    var showMoveDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    var showUseTemplateDialogForSelection by remember { mutableStateOf<Set<String>?>(null) }
    // Null hides the confirmation dialog; non-null is the captured id(s) to clear once confirmed —
    // same capture-before-confirm shape as showMoveDialogForSelection/showUseTemplateDialogForSelection.
    var showClearDataConfirmForSelection by remember { mutableStateOf<Set<String>?>(null) }
    // Set only when the Template Editor was opened via the Use Template dialog's own "Open
    // Template Editor" button — Cancel/Save there should return to that dialog, not Deck Options.
    var pendingUseTemplateIds by remember { mutableStateOf<Set<String>?>(null) }
    var createCardState by remember { mutableStateOf<CardEditorState?>(null) }
    var showTemplateEditor by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showFilterOverlay by remember { mutableStateOf(false) }
    // Tags/difficulty/known-state quick filters - same shape and OR-within/AND-across-categories
    // rule as the Bulk Editor's own filterTags/filterDifficulty/filterKnownStates.
    var filterTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var filterDifficulty by remember { mutableStateOf<Int?>(null) }
    var filterKnownStates by remember { mutableStateOf<Set<Boolean>>(emptySet()) }
    // Share the persisted docked open/closed preference with Bulk Editor on desktop widths; modal
    // sheets on narrower displays still always start closed.
    val isDesktopWideSimple = net.ericclark.studiare.LocalIsDesktopWidth.current
    var deckEditorSheetTab by remember {
        mutableStateOf(
            if (isDesktopWideSimple && viewModel.editorSideSheetOpen.value) {
                net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.STATISTICS
            } else null
        )
    }
    val isChildSet = deckWithCards?.deck?.parentDeckId != null
    var showLinkageDialog by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    val lazyGridState = rememberLazyGridState()
    // Universal search's "jump to card" hand-off — see the matching comment in
    // DeckEditorScreen.kt's own LaunchedEffect. Resolved further down, once displayedCards (the
    // grid's actual item order) exists.
    var highlightedCardId by remember { mutableStateOf<String?>(null) }
    // Restores position only if Bulk Editor's toggle button just handed one off for this deck
    // (see goToBulkEditor's capture above) — any other way of arriving here (Decks list, back
    // navigation, etc.) finds nothing to consume and keeps the grid's normal default position.
    LaunchedEffect(deckWithCards?.deck?.id) {
        val deckId = deckWithCards?.deck?.id ?: return@LaunchedEffect
        val handoffPosition = viewModel.consumeSimpleEditorScrollHandoff(deckId) ?: return@LaunchedEffect
        lazyGridState.scrollToItem(handoffPosition.first, handoffPosition.second)
    }
    val selection = rememberSelectionController()
    BackHandler(enabled = selection.inSelectionMode) { selection.exit() }

    val currentDeckTags = remember(deckWithCards?.cards) {
        deckWithCards?.cards?.flatMap { it.tags }?.toSet() ?: emptySet()
    }
    val currentDeckTagDefinitions = remember(currentDeckTags, allTags) {
        allTags.filter { it.name in currentDeckTags }
    }

    val sortedCards = remember(deckWithCards?.cards, deckWithCards?.deck?.deckSortMode, deckWithCards?.deck?.sortPinnedCardsFirst) {
        val cards = deckWithCards?.cards ?: emptyList()
        val byMode = when (deckWithCards?.deck?.deckSortMode ?: DeckSortMode.DATE_ADDED_OLD_TO_NEW) {
            DeckSortMode.A_TO_Z -> cards.sortedBy { it.front.lowercase() }
            DeckSortMode.Z_TO_A -> cards.sortedByDescending { it.front.lowercase() }
            DeckSortMode.ONE_TO_FIVE -> cards.sortedWith(compareBy<CardEntity> { it.difficulty.value }.thenBy { it.front.lowercase() })
            DeckSortMode.FIVE_TO_ONE -> cards.sortedWith(compareByDescending<CardEntity> { it.difficulty.value }.thenBy { it.front.lowercase() })
            DeckSortMode.DATE_ADDED_OLD_TO_NEW -> cards.sortedWith(compareBy<CardEntity> { it.createdAt }.thenBy { it.front.lowercase() })
            DeckSortMode.DATE_ADDED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<CardEntity> { it.createdAt }.thenBy { it.front.lowercase() })
            DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<CardEntity> { it.updatedAt }.thenBy { it.front.lowercase() })
            DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> cards.sortedWith(compareBy<CardEntity> { it.updatedAt }.thenBy { it.front.lowercase() })
        }
        // Stable sort: pinned cards float to the top without disturbing byMode's order within each group.
        if (deckWithCards?.deck?.sortPinnedCardsFirst != false) byMode.sortedByDescending { it.isPinned } else byMode
    }

    val displayedCards = remember(sortedCards, filterQuery, filterTags, filterDifficulty, filterKnownStates) {
        val trimmed = filterQuery.trim()
        val textFiltered = if (trimmed.isBlank()) {
            sortedCards
        } else {
            sortedCards.filter {
                it.front.contains(trimmed, ignoreCase = true) || it.back.contains(trimmed, ignoreCase = true)
            }
        }
        // Same OR-within/AND-across-categories rule as the Bulk Editor's own filteredCards.
        val tagFiltered = if (filterTags.isEmpty()) textFiltered else textFiltered.filter { it.tags.any { tag -> tag in filterTags } }
        val difficultyFiltered = if (filterDifficulty == null) tagFiltered else tagFiltered.filter { it.difficulty.value == filterDifficulty }
        if (filterKnownStates.isEmpty()) difficultyFiltered else difficultyFiltered.filter { it.isKnown in filterKnownStates }
    }

    val simpleEditorScrollDensity = LocalDensity.current
    LaunchedEffect(deckWithCards?.deck?.id) {
        val deckId = deckWithCards?.deck?.id ?: return@LaunchedEffect
        val pendingHighlightCardId = viewModel.consumePendingHighlight(deckId) ?: return@LaunchedEffect
        val index = displayedCards.indexOfFirst { it.id == pendingHighlightCardId }
        if (index >= 0) {
            // Negative scrollOffset leaves a gap above the card instead of scrolling it flush
            // against the very top of the screen/app bar.
            val marginPx = with(simpleEditorScrollDensity) { 32.dp.toPx() }.roundToInt()
            lazyGridState.scrollToItem(index, scrollOffset = -marginPx)
            highlightedCardId = pendingHighlightCardId
        }
    }

    fun blankEditorState(): CardEditorState {
        val deck = deckWithCards?.deck
        val shouldSeed = deck?.seedNewCardsFromTemplate == true
        return CardEditorState(
            id = UUID.randomUUID().toString(),
            front = mutableStateOf(""), frontRichTextInfo = mutableStateOf(null), isFrontRichText = mutableStateOf(false),
            back = mutableStateOf(""), backRichTextInfo = mutableStateOf(null), isBackRichText = mutableStateOf(false),
            frontNotes = mutableStateOf(if (shouldSeed) deck?.frontNoteTemplates ?: emptyList() else emptyList()),
            backNotes = mutableStateOf(if (shouldSeed) deck?.backNoteTemplates ?: emptyList() else emptyList()),
            difficulty = mutableStateOf(DifficultySetting.FIVE), isKnown = mutableStateOf(false),
            reviewedCount = mutableStateOf(0), gradedAttempts = mutableStateOf(emptyList()),
            incorrectAttempts = mutableStateOf(emptyList()), reviewLogs = mutableStateOf(emptyList()),
            absoluteDueDate = mutableStateOf(null), tags = mutableStateOf(emptyList()),
            isSuspended = mutableStateOf(false), flag = mutableStateOf(CardFlag.NONE),
            isPinned = mutableStateOf(false),
            createdAt = mutableLongStateOf(System.currentTimeMillis()), updatedAt = mutableStateOf(System.currentTimeMillis())
        )
    }

    fun cardDataFrom(state: CardEditorState): CardDataForSave = CardDataForSave(
        id = state.id,
        front = state.front.value.trim(),
        frontRichText = state.frontRichTextInfo.value?.trim(),
        back = state.back.value.trim(),
        backRichText = state.backRichTextInfo.value?.trim(),
        frontNotes = state.frontNotes.value,
        backNotes = state.backNotes.value,
        difficulty = state.difficulty.value,
        isKnown = state.isKnown.value,
        reviewedCount = state.reviewedCount.value,
        gradedAttempts = state.gradedAttempts.value,
        incorrectAttempts = state.incorrectAttempts.value,
        reviewLogs = state.reviewLogs.value,
        absoluteDueDate = state.absoluteDueDate.value,
        tags = state.tags.value,
        isSuspended = state.isSuspended.value,
        flag = state.flag.value,
        isPinned = state.isPinned.value,
        createdAt = state.createdAt.value,
        updatedAt = System.currentTimeMillis()
    )

    fun goToBulkEditor() {
        val id = deckWithCards?.deck?.id ?: return
        // Saved under Simple Editor's own key, not Bulk's — lets *returning* to Simple Editor
        // (via its own toggle button) restore where Simple Editor itself was left.
        viewModel.setSimpleEditorScrollHandoff(id, lazyGridState.firstVisibleItemIndex, lazyGridState.firstVisibleItemScrollOffset)
        // Replace this screen in the back stack instead of pushing on top of it, so Bulk
        // Editor's back button (and save/discard) exits straight past Simple Editor.
        val simpleEditorRoute = navController.currentBackStackEntry?.destination?.route ?: "simpleEditor?deckId={deckId}"
        navController.navigate("deckEditor?deckId=$id") {
            popUpTo(simpleEditorRoute) { inclusive = true }
        }
    }

    fun deleteCardsWithUndo(toDelete: List<CardEntity>) {
        val deck = deckWithCards ?: return
        if (toDelete.isEmpty()) return
        val removed = viewModel.deleteCardsFromDeck(deck, toDelete.map { it.id }.toSet())
        editingCard = null
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val message = if (toDelete.size == 1) getText(context, R.string.card_deleted) else context.getString(R.string.cards_deleted_format, toDelete.size)
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = getText(context, R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreCardsToDeck(deck, removed)
            }
        }
    }

    fun deleteCard(card: CardEntity) = deleteCardsWithUndo(listOf(card))

    fun setPinnedForSelection(ids: Set<String>, pinned: Boolean) {
        val deck = deckWithCards ?: return
        deck.cards.filter { it.id in ids }.forEach { viewModel.saveSingleCard(deck, it.toCardDataForSave().copy(isPinned = pinned)) }
    }

    fun setKnownForSelection(ids: Set<String>, known: Boolean) {
        val deck = deckWithCards ?: return
        deck.cards.filter { it.id in ids }.forEach { viewModel.saveSingleCard(deck, it.toCardDataForSave().copy(isKnown = known)) }
    }

    fun applyTagsForSelection(ids: Set<String>, addTags: Set<String>, removeTags: Set<String>) {
        val deck = deckWithCards ?: return
        deck.cards.filter { it.id in ids }.forEach { card ->
            val newTags = (card.tags.toSet() + addTags - removeTags).toList()
            viewModel.saveSingleCard(deck, card.toCardDataForSave().copy(tags = newTags))
        }
    }

    fun cloneCardsForSelection(ids: Set<String>) {
        val deck = deckWithCards ?: return
        viewModel.cloneCardsForSelection(deck, ids)
    }

    /** Immediate, unstaged DB write — same "Clear Review Data" semantics as Deck Options'
     * deck-wide version, just scoped to the already-confirmed card id(s). `deckWithCards` is a
     * reactively observed Room query, so the grid/dialog reflects the reset the moment it lands. */
    fun clearDataForSelection(ids: Set<String>) {
        viewModel.clearCardReviewData(ids)
        showClearDataConfirmForSelection = null
    }

    fun moveCardsForSelectionToExisting(ids: Set<String>, toDeckId: String) {
        val deck = deckWithCards ?: return
        val cardsToMove = deck.cards.filter { it.id in ids }.map { it.toCardDataForSave() }
        viewModel.moveCardsToDeck(cardsToMove, fromDeckId = deck.deck.id, toDeckId = toDeckId)
        showMoveDialogForSelection = null
    }

    fun moveCardsForSelectionToNewDeck(ids: Set<String>, newDeckName: String) {
        val deck = deckWithCards ?: return
        val cardsToMove = deck.cards.filter { it.id in ids }.map { it.toCardDataForSave() }
        viewModel.moveCardsToNewDeck(cardsToMove, fromDeckId = deck.deck.id, newDeckName = newDeckName) {}
        showMoveDialogForSelection = null
    }

    // Use Template's own Apply/Enforce/Remove-Enforcement actions stay on the dialog so the user
    // can keep trying different templates — only Close/dismiss and Open Template Editor leave it.
    fun applyTemplateForSelection(ids: Set<String>, templateSet: net.ericclark.studiare.data.TemplateSet) {
        val deck = deckWithCards ?: return
        viewModel.applyTemplateToCards(deck, ids, templateSet)
    }

    // The Statistics/Settings tabs' content for the side sheet below - built here since both close
    // over this screen's own deck/template/linkage state.
    val deckEditorStatisticsContent: @Composable () -> Unit = {
        deckWithCards?.let { deck -> net.ericclark.studiare.screens.UI_Components.DeckStats(deckWithCards = deck, showTitle = false) }
    }
    val deckEditorSortContent: @Composable () -> Unit = {
        deckWithCards?.let { deck ->
            net.ericclark.studiare.screens.UI_Components.DeckCardOrderContent(
                currentSortMode = deck.deck.deckSortMode,
                sortPinnedCardsFirst = deck.deck.sortPinnedCardsFirst,
                onSortModeSelected = { newSort ->
                    viewModel.updateDeckOptions(
                        deck, deck.deck.name, deck.deck.normalizationType, newSort, deck.deck.sortPinnedCardsFirst,
                        deck.deck.defaultPromptSide, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.textCorrections
                    )
                },
                onSortPinnedCardsFirstChange = { newPinnedFirst ->
                    viewModel.updateDeckOptions(
                        deck, deck.deck.name, deck.deck.normalizationType, deck.deck.deckSortMode, newPinnedFirst,
                        deck.deck.defaultPromptSide, deck.deck.frontLanguage, deck.deck.backLanguage, deck.deck.textCorrections
                    )
                }
            )
        }
    }
    val deckEditorSettingsContent: @Composable () -> Unit = {
        deckWithCards?.let { deck ->
            net.ericclark.studiare.screens.UI_Components.DeckSettingsContent(
                initialDeckName = deck.deck.name,
                initialNormalizationType = deck.deck.normalizationType,
                initialDeckSort = deck.deck.deckSortMode,
                initialSortPinnedCardsFirst = deck.deck.sortPinnedCardsFirst,
                initialDefaultPromptSide = deck.deck.defaultPromptSide,
                initialFrontLanguage = deck.deck.frontLanguage,
                initialBackLanguage = deck.deck.backLanguage,
                initialTextCorrections = deck.deck.textCorrections,
                onDismiss = { deckEditorSheetTab = null },
                onSave = { newName, newNorm, newSort, newPinnedFirst, newPromptSide, newFrontLang, newBackLang, newCorrections ->
                    viewModel.updateDeckOptions(deck, newName, newNorm, newSort, newPinnedFirst, newPromptSide, newFrontLang, newBackLang, newCorrections)
                    deckEditorSheetTab = null
                },
                onOpenTemplateEditor = { _, _, _, _, _, _, _, _ ->
                    // Same reasoning as the dialog version this replaced - this screen always
                    // reflects the deck's actually persisted name/options (no separate in-progress
                    // "creating a new deck" draft), so reopening the sheet already shows the right
                    // values either way.
                    deckEditorSheetTab = null
                    showTemplateEditor = true
                },
                canOpenTemplateEditor = !(isChildSet && deck.deck.linkageSettings.linkFieldConfig),
                canEditLanguage = !(isChildSet && deck.deck.linkageSettings.linkFieldConfig),
                canEditNormalization = !(isChildSet && deck.deck.linkageSettings.linkNormalization),
                onOpenLinkageSettings = if (isChildSet) {
                    { deckEditorSheetTab = null; showLinkageDialog = true }
                } else null,
                onClearReviewData = {
                    viewModel.clearDeckReviewData(deck.deck.id) { snapshot ->
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = getText(context, R.string.review_data_cleared),
                                actionLabel = getText(context, R.string.undo),
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreClearedReviewData(snapshot)
                            }
                        }
                    }
                    deckEditorSheetTab = null
                },
                onBackupData = { showBackupExport = true },
                alwaysOpenBulkEditor = alwaysOpenBulkEditor,
                onSetAlwaysOpenBulkEditor = { viewModel.setAlwaysOpenBulkEditor(it) },
                showTitle = false,
                showCardOrderSection = false
            )
        }
    }

    val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
    val deckOptionsTipUnseen = seenInAppTipGroups != null && "editor_deck_options" !in (seenInAppTipGroups ?: emptySet())
    val cardPreviewTipUnseen = seenInAppTipGroups != null && displayedCards.isNotEmpty() && "simple_editor_card_preview" !in (seenInAppTipGroups ?: emptySet())
    val simpleEditorTipSteps = buildList {
        if (deckOptionsTipUnseen) {
            add(
                net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                    id = "editor_deck_options",
                    title = getText(R.string.tip_editor_deck_options_title),
                    body = getText(R.string.tip_editor_deck_options_body)
                )
            )
        }
        if (cardPreviewTipUnseen) {
            add(
                net.ericclark.studiare.screens.UI_Components.CoachTipStep(
                    id = "simple_editor_card_preview",
                    title = getText(R.string.tip_editor_card_preview_title),
                    body = getText(R.string.tip_editor_card_preview_body)
                )
            )
        }
    }
    var simpleEditorTipIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(simpleEditorTipSteps.size) {
        if (simpleEditorTipSteps.isEmpty() || simpleEditorTipIndex > simpleEditorTipSteps.lastIndex) {
            simpleEditorTipIndex = 0
        }
    }
    fun markShownSimpleEditorGroupsSeen() {
        if (deckOptionsTipUnseen) viewModel.markInAppTipGroupSeen("editor_deck_options")
        if (cardPreviewTipUnseen) viewModel.markInAppTipGroupSeen("simple_editor_card_preview")
    }
    val simpleEditorTipController = if (
        mainContentReady &&
        (isDesktopWideSimple || deckEditorSheetTab == null) &&
        editingCard == null &&
        createCardState == null &&
        viewingCard == null &&
        !selection.inSelectionMode &&
        !showFilterOverlay &&
        simpleEditorTipSteps.isNotEmpty()
    ) {
        net.ericclark.studiare.screens.UI_Components.CoachTipController(
            steps = simpleEditorTipSteps,
            activeStepIndex = simpleEditorTipIndex.coerceIn(0, simpleEditorTipSteps.lastIndex),
            onPrevious = { simpleEditorTipIndex = (simpleEditorTipIndex - 1).coerceAtLeast(0) },
            onNext = {
                if (simpleEditorTipIndex >= simpleEditorTipSteps.lastIndex) {
                    markShownSimpleEditorGroupsSeen()
                } else {
                    simpleEditorTipIndex++
                }
            },
            onDismissAll = { viewModel.dismissAllInAppTips() },
            onDismissOutside = { markShownSimpleEditorGroupsSeen() }
        )
    } else null

    val extraFieldsTipUnseen = seenInAppTipGroups != null && "card_editor_extra_fields" !in (seenInAppTipGroups ?: emptySet())
    val extraFieldsTipSteps = listOf(
        net.ericclark.studiare.screens.UI_Components.CoachTipStep(
            id = "card_editor_extra_fields",
            title = getText(R.string.tip_editor_extra_fields_title),
            body = getText(R.string.tip_editor_extra_fields_body)
        )
    )
    val cardEditDialogTipController = if (extraFieldsTipUnseen) {
        net.ericclark.studiare.screens.UI_Components.CoachTipController(
            steps = extraFieldsTipSteps,
            activeStepIndex = 0,
            onPrevious = {},
            onNext = { viewModel.markInAppTipGroupSeen("card_editor_extra_fields") },
            onDismissAll = { viewModel.dismissAllInAppTips() },
            onDismissOutside = { viewModel.markInAppTipGroupSeen("card_editor_extra_fields") }
        )
    } else null

    val screenFocusRequester = remember { FocusRequester() }
    var containerDirectlyFocused by remember { mutableStateOf(false) }
    var focusedCardIndex by remember { mutableStateOf<Int?>(null) }
    var editorSwitcherOpenCount by remember { mutableStateOf(0) }
    var gridColumns by remember { mutableStateOf(1) }
    val reducedMotion = net.ericclark.studiare.ui.theme.LocalReducedMotion.current
    val anyOverlayOpen = editingCard != null ||
        viewingCard != null ||
        createCardState != null ||
        showTagDialogForSelection != null ||
        showMoveDialogForSelection != null ||
        showUseTemplateDialogForSelection != null ||
        showClearDataConfirmForSelection != null ||
        showTemplateEditor ||
        showExportDialog ||
        showLinkageDialog ||
        showFilterOverlay ||
        showBackupExport ||
        (!isDesktopWideSimple && deckEditorSheetTab != null)

    LaunchedEffect(displayedCards.size) {
        val idx = focusedCardIndex ?: return@LaunchedEffect
        focusedCardIndex = if (displayedCards.isEmpty()) null else idx.coerceIn(0, displayedCards.lastIndex)
    }

    LaunchedEffect(focusedCardIndex, displayedCards.size) {
        val idx = focusedCardIndex ?: return@LaunchedEffect
        if (idx in displayedCards.indices) {
            val isVisible = lazyGridState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!isVisible) {
                if (reducedMotion) lazyGridState.scrollToItem(idx) else lazyGridState.animateScrollToItem(idx)
            }
        }
    }

    val digitKeys = remember {
        listOf(
            Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
            Key.Six, Key.Seven, Key.Eight, Key.Nine
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clearKeyboardFocusOnPointerDown { focusedCardIndex = null }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val isMod = event.isCtrlPressed || event.isMetaPressed
                if (isMod && event.key == Key.F) {
                    showFilterOverlay = !showFilterOverlay
                    return@onPreviewKeyEvent true
                }
                if (anyOverlayOpen) {
                    if (event.key == Key.Escape && showFilterOverlay) {
                        EscapeKeyGuard.suppressNextKeyUp = true
                        showFilterOverlay = false
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                // When focus is inside a docked side sheet (or any child control), yield keys to it.
                if (!containerDirectlyFocused) return@onPreviewKeyEvent false
                if (isMod || event.isAltPressed) return@onPreviewKeyEvent false

                val focusedCard = focusedCardIndex?.let { displayedCards.getOrNull(it) }
                when (event.key) {
                    Key.DirectionRight -> {
                        focusedCardIndex = stepSimpleGridIndex(focusedCardIndex, TileNavDirection.RIGHT, displayedCards.size, gridColumns, lazyGridState.firstVisibleItemIndex)
                        focusedCardIndex != null
                    }
                    Key.DirectionLeft -> {
                        focusedCardIndex = stepSimpleGridIndex(focusedCardIndex, TileNavDirection.LEFT, displayedCards.size, gridColumns, lazyGridState.firstVisibleItemIndex)
                        focusedCardIndex != null
                    }
                    Key.DirectionDown -> {
                        focusedCardIndex = stepSimpleGridIndex(focusedCardIndex, TileNavDirection.DOWN, displayedCards.size, gridColumns, lazyGridState.firstVisibleItemIndex)
                        focusedCardIndex != null
                    }
                    Key.DirectionUp -> {
                        focusedCardIndex = stepSimpleGridIndex(focusedCardIndex, TileNavDirection.UP, displayedCards.size, gridColumns, lazyGridState.firstVisibleItemIndex)
                        focusedCardIndex != null
                    }
                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        if (focusedCard != null) {
                            if (selection.inSelectionMode) selection.toggle(focusedCard.id) else viewingCard = focusedCard
                            true
                        } else false
                    }
                    Key.E -> {
                        if (focusedCard != null) { editingCard = focusedCard; true } else false
                    }
                    Key.P -> {
                        if (focusedCard != null) {
                            setPinnedForSelection(setOf(focusedCard.id), !focusedCard.isPinned)
                            true
                        } else false
                    }
                    Key.K -> {
                        if (focusedCard != null) {
                            setKnownForSelection(setOf(focusedCard.id), !focusedCard.isKnown)
                            true
                        } else false
                    }
                    Key.D, Key.Delete -> {
                        if (focusedCard != null) {
                            deleteCard(focusedCard)
                            true
                        } else false
                    }
                    Key.X -> {
                        if (focusedCard != null) {
                            if (selection.inSelectionMode) selection.toggle(focusedCard.id)
                            else selection.enterWith(focusedCard.id)
                            true
                        } else false
                    }
                    Key.N -> {
                        if (!selection.inSelectionMode) {
                            createCardState = blankEditorState()
                            true
                        } else false
                    }
                    Key.F -> {
                        showFilterOverlay = !showFilterOverlay
                        true
                    }
                    Key.B -> {
                        if (!selection.inSelectionMode && deckWithCards != null) {
                            editorSwitcherOpenCount++
                            true
                        } else false
                    }
                    Key.Escape -> {
                        when {
                            selection.inSelectionMode -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                selection.exit()
                                true
                            }
                            focusedCardIndex != null -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                focusedCardIndex = null
                                true
                            }
                            else -> false
                        }
                    }
                    else -> {
                        val digitIdx = digitKeys.indexOf(event.key)
                        if (digitIdx in displayedCards.indices) {
                            if (focusedCardIndex == digitIdx) {
                                val card = displayedCards[digitIdx]
                                if (selection.inSelectionMode) selection.toggle(card.id) else viewingCard = card
                            } else {
                                focusedCardIndex = digitIdx
                            }
                            true
                        } else false
                    }
                }
            }
            .onFocusChanged { containerDirectlyFocused = it.isFocused }
            .autoFocusable(focusRequester = screenFocusRequester, enabled = !anyOverlayOpen)
    ) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButtonPosition = FabPosition.Center,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.DECK_EDITOR,
                title = {
                    net.ericclark.studiare.screens.UI_Components.EditorModeTitleDropdown(
                        title = deckWithCards?.deck?.name ?: "",
                        isBulkEditor = false,
                        alwaysOpenBulkEditor = alwaysOpenBulkEditor,
                        onSelectBulkEditor = { selectedBulk ->
                            if (selectedBulk) goToBulkEditor()
                        },
                        onSetAlwaysOpenBulkEditor = { viewModel.setAlwaysOpenBulkEditor(it) },
                        canSwitchMode = deckWithCards != null,
                        externalOpenCount = editorSwitcherOpenCount
                    )
                },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                },
                actions = {
                    if (isChildSet) {
                        TooltipIconButton(description = getText(R.string.linkage_settings), onClick = { showLinkageDialog = true }) {
                            Icon(Icons.Default.Link, contentDescription = getText(R.string.linkage_settings))
                        }
                    }
                },
                sheetButton = {
                    net.ericclark.studiare.screens.UI_Components.CoachTooltipAnchor(
                        stepId = "editor_deck_options",
                        controller = simpleEditorTipController,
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
                // Same action set/ordering convention as the Bulk Editor's selection bar (see
                // SelectionController.kt) — Select All always present and rightmost next to
                // Close, "Edit" only once exactly one card is selected.
                val cardActions = remember(selection.selected, displayedCards) {
                    val selectAll = SelectionAction(
                        id = "selectAll",
                        icon = Icons.Default.SelectAll,
                        label = getText(context, R.string.select_all),
                        onClick = { selection.toggleAllWithin(displayedCards.map { it.id }.toSet()) }
                    )
                    if (selection.selected.isEmpty()) {
                        listOf(selectAll)
                    } else {
                        val selectedCards = displayedCards.filter { it.id in selection.selected }
                        val pinAction = if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedCards) { it.isPinned }) {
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
                        val knownAction = if (net.ericclark.studiare.screens.UI_Components.allSelectedHaveAttribute(selectedCards) { it.isKnown }) {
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
                                    cloneCardsForSelection(ids)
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
                                    editingCard = displayedCards.firstOrNull { it.id == targetId }
                                    selection.exit()
                                }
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
                                    val toDelete = displayedCards.filter { it.id in selection.selected }
                                    selection.exit()
                                    deleteCardsWithUndo(toDelete)
                                }
                            )
                        )
                        others.filter { it.id != "edit" || selection.selected.size == 1 } + selectAll
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    SelectionActionBar(
                        actions = cardActions,
                        modifier = Modifier.weight(1f)
                    )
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
                            totalCount = deckWithCards?.cards?.size ?: 0,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp)
                        )
                    }
                }
            }
            // Else-branch (the normal, non-selection floating toolbar) moved into the side sheet
            // host's own content lambda below - Scaffold's floatingActionButton slot sits outside
            // DeckEditorSheetHost entirely, so FabPosition.Center there always centers over the
            // *whole* screen, docked panel included. Nesting the toolbar inside `content` instead
            // means it naturally centers over only whatever width that lambda actually gets -
            // the full screen when the sheet is closed/modal, or just the non-panel side when a
            // standard (docked) panel is showing - with no extra width-tracking code needed.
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
            title = getText(R.string.simple_editor)
        ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (filterQuery.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(start = dimensions.paddingMedium, end = dimensions.paddingMedium, top = dimensions.paddingMedium)
                ) {
                    AssistChip(
                        onClick = { showFilterOverlay = true },
                        label = { Text(stringResource(R.string.filter_applied_format, filterQuery.trim())) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = getText(R.string.remove),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { filterQuery = "" }
                            )
                        }
                    )
                }
            }
            // Gated on mainContentReady (see the comment above) so the grid's genuinely expensive
            // first composition happens after, not during, the NavHost transition into this
            // screen — a plain fade covers its otherwise-abrupt appearance. DEBUG-only; see
            // mainContentReady's own declaration for why.
            AnimatedVisibility(
                visible = mainContentReady,
                enter = fadeIn(),
                exit = ExitTransition.None,
                modifier = Modifier.fillMaxSize()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val computedCols = ((maxWidth - dimensions.paddingMedium * 2 + dimensions.spacingSmall) / (260.dp + dimensions.spacingSmall)).toInt().coerceAtLeast(1)
                LaunchedEffect(computedCols) { gridColumns = computedCols }
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = dimensions.paddingMedium,
                        end = dimensions.paddingMedium,
                        top = dimensions.paddingMedium,
                        bottom = 120.dp
                    ),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dimensions.spacingSmall),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    itemsIndexed(displayedCards, key = { _, card -> card.id }) { index, card ->
                        CardTile(
                            card = card,
                            cardNumber = index + 1,
                            totalCards = displayedCards.size,
                            allTags = allTags,
                            toEditorState = { it.toEditorState() },
                            onClick = { if (selection.inSelectionMode) selection.toggle(card.id) else viewingCard = card },
                            onEdit = { editingCard = card },
                            selected = selection.isSelected(card.id),
                            onLongClick = { selection.enterWith(card.id) },
                            highlighted = highlightedCardId == card.id,
                            isKeyboardFocused = !net.ericclark.studiare.LocalDockedSheetHasFocus.current && focusedCardIndex == index,
                            coachTipController = if (index == 0) simpleEditorTipController else null
                        )
                    }
                }
                // Same grabbable fast-scroll slider the Bulk Editor's card list uses — stops
                // short of the bottom (matching the grid's own 120dp bottom content padding) so
                // it doesn't sit behind the selection action bar/Close FAB that floats over this
                // screen while selecting.
                if (displayedCards.size > 3) {
                    net.ericclark.studiare.screens.UI_Components.CustomVerticalScrollbar(
                        gridState = lazyGridState,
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
        // The normal (non-selection) floating toolbar - see the comment where this used to sit in
        // Scaffold's own floatingActionButton slot. Centered over this Box, which is exactly the
        // width DeckEditorSheetHost's `content` lambda was given (full screen, or just the
        // non-panel side when the standard/docked sheet is open).
        if (!selection.inSelectionMode) {
            HorizontalFloatingToolbar(
                expanded = true,
                // "Vibrant" toolbar colors tint the bar with primaryContainer instead of the
                // standard variant's surfaceContainer — matches the Bulk Editor's toolbar.
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = dimensions.paddingMedium),
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { createCardState = blankEditorState() },
                        modifier = Modifier.withShortcut(Key.N, "N") { createCardState = blankEditorState() }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = getText(R.string.card_add))
                    }
                }
            ) {
                TooltipIconButton(
                    description = getText(R.string.scroll_to_bottom),
                    onClick = { coroutineScope.launch { lazyGridState.jumpThenAnimateTo((displayedCards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE) } },
                    modifier = Modifier.withShortcut(Key.DirectionDown, "↓") {
                        coroutineScope.launch { lazyGridState.jumpThenAnimateTo((displayedCards.size - 1).coerceAtLeast(0), scrollOffset = Int.MAX_VALUE) }
                    }
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = getText(R.string.scroll_to_bottom))
                }
                TooltipIconButton(
                    description = getText(R.string.scroll_to_top),
                    onClick = { coroutineScope.launch { lazyGridState.jumpThenAnimateTo(0) } },
                    modifier = Modifier.withShortcut(Key.DirectionUp, "↑") {
                        coroutineScope.launch { lazyGridState.jumpThenAnimateTo(0) }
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
            }
        }
        }
        }
    }
    }

    showTagDialogForSelection?.let { ids ->
        val deck = deckWithCards
        if (deck != null) {
            net.ericclark.studiare.components.MultiCardTagSelectionDialog(
                selectedCardsTags = deck.cards.filter { it.id in ids }.map { it.tags.toSet() },
                allTags = allTags,
                currentDeckTags = currentDeckTags,
                onDismiss = { showTagDialogForSelection = null },
                onSave = { addTags, removeTags ->
                    applyTagsForSelection(ids, addTags, removeTags)
                    showTagDialogForSelection = null
                },
                onCreateTag = { name, color -> viewModel.saveTagDefinition(TagDefinition(name = name, color = color)) }
            )
        }
    }

    showClearDataConfirmForSelection?.let { ids ->
        ClearCardDataConfirmDialog(
            cardCount = ids.size,
            onDismiss = { showClearDataConfirmForSelection = null },
            onConfirm = { clearDataForSelection(ids) }
        )
    }

    showMoveDialogForSelection?.let { ids ->
        net.ericclark.studiare.screens.Dialogs.MoveCardsDialog(
            decks = allDecksState,
            onDismiss = { showMoveDialogForSelection = null },
            onMoveToExisting = { toDeckId -> moveCardsForSelectionToExisting(ids, toDeckId) },
            onMoveToNewDeck = { name -> moveCardsForSelectionToNewDeck(ids, name) }
        )
    }

    showUseTemplateDialogForSelection?.let { ids ->
        net.ericclark.studiare.screens.Dialogs.UseTemplateDialog(
            templateSets = savedTemplateSets,
            onDismiss = { showUseTemplateDialogForSelection = null },
            onApply = { templateSet -> applyTemplateForSelection(ids, templateSet) },
            onOpenTemplateEditor = {
                pendingUseTemplateIds = ids
                showUseTemplateDialogForSelection = null
                showTemplateEditor = true
            },
            matchStatusFor = { templateSet ->
                val single = ids.singleOrNull()?.let { singleId -> deckWithCards?.cards?.find { it.id == singleId } }
                if (single != null) templateSet.matchStatus(single.frontNotes, single.backNotes) else net.ericclark.studiare.data.TemplateMatchStatus.NOT_MATCHING
            }
        )
    }

    editingCard?.let { card ->
        val editState = remember(card.id) { card.toEditorState() }
        val totalCards = deckWithCards?.cards?.size ?: 1
        val cardNumber = ((deckWithCards?.cards?.indexOfFirst { it.id == card.id } ?: 0) + 1).coerceAtLeast(1)
        CompositionLocalProvider(net.ericclark.studiare.LocalCurrentDeckName provides deckWithCards?.deck?.name) {
        CardEditDialog(
            cardState = editState,
            cardNumber = cardNumber,
            totalCards = totalCards,
            allTags = allTags,
            currentDeckTags = currentDeckTags,
            tagNormalization = tagNormalization,
            onUpdateTags = { newTags -> editState.tags.value = newTags.toList() },
            onCreateTag = { name, color -> viewModel.saveTagDefinition(TagDefinition(name = name, color = color)) },
            onRenameTag = { tag, oldName ->
                viewModel.renameTag(tag, oldName)
                if (tag.name != oldName && oldName in editState.tags.value) {
                    editState.tags.value = editState.tags.value.map { if (it == oldName) tag.name else it }
                }
            },
            onDeleteTag = { tag -> viewModel.deleteTagDefinition(tag) },
            onSetTagNormalization = { viewModel.setTagNormalization(it) },
            mode = CardEditDialogMode.Edit(
                onSave = {
                    deckWithCards?.let { viewModel.saveSingleCard(it, cardDataFrom(editState)) }
                    editingCard = null
                },
                onDelete = { deleteCard(card) },
                onClone = {
                    cloneCardsForSelection(setOf(card.id))
                    editingCard = null
                },
                onMove = {
                    showMoveDialogForSelection = setOf(card.id)
                    editingCard = null
                },
                onUseTemplate = {
                    showUseTemplateDialogForSelection = setOf(card.id)
                    editingCard = null
                },
                onClearData = {
                    showClearDataConfirmForSelection = setOf(card.id)
                }
            ),
            onCancel = { editingCard = null },
            normalizationType = deckWithCards?.deck?.normalizationType ?: NormalizationType.NONE,
            textCorrections = deckWithCards?.deck?.textCorrections ?: TextCorrectionSettings(),
            coachTipController = cardEditDialogTipController
        )
        }
    }

    createCardState?.let { state ->
        val totalCards = (deckWithCards?.cards?.size ?: 0) + 1
        CompositionLocalProvider(net.ericclark.studiare.LocalCurrentDeckName provides deckWithCards?.deck?.name) {
        CardEditDialog(
            cardState = state,
            cardNumber = totalCards,
            totalCards = totalCards,
            allTags = allTags,
            currentDeckTags = currentDeckTags,
            tagNormalization = tagNormalization,
            onUpdateTags = { newTags -> state.tags.value = newTags.toList() },
            onCreateTag = { name, color -> viewModel.saveTagDefinition(TagDefinition(name = name, color = color)) },
            onRenameTag = { tag, oldName ->
                viewModel.renameTag(tag, oldName)
                if (tag.name != oldName && oldName in state.tags.value) {
                    state.tags.value = state.tags.value.map { if (it == oldName) tag.name else it }
                }
            },
            onDeleteTag = { tag -> viewModel.deleteTagDefinition(tag) },
            onSetTagNormalization = { viewModel.setTagNormalization(it) },
            mode = CardEditDialogMode.Create(
                onAdd = {
                    deckWithCards?.let { viewModel.saveSingleCard(it, cardDataFrom(state)) }
                    createCardState = null
                },
                onAddMore = {
                    deckWithCards?.let { viewModel.saveSingleCard(it, cardDataFrom(state)) }
                    createCardState = blankEditorState()
                }
            ),
            onCancel = { createCardState = null },
            normalizationType = deckWithCards?.deck?.normalizationType ?: NormalizationType.NONE,
            textCorrections = deckWithCards?.deck?.textCorrections ?: TextCorrectionSettings(),
            coachTipController = cardEditDialogTipController
        )
        }
    }

    if (showTemplateEditor && deckWithCards != null) {
        AdvancedDeckEditorDialog(
            frontTemplates = deckWithCards.deck.frontNoteTemplates,
            backTemplates = deckWithCards.deck.backNoteTemplates,
            onDismiss = {
                // Template Editor is reached either from Deck Settings' "Open Template Editor"
                // button, or from the Use Template dialog's own button of the same name — so
                // cancelling here (via the Cancel button, back, or tap-outside) needs to reopen
                // whichever of those it came from, or the user lands back on the editor screen
                // with both gone.
                showTemplateEditor = false
                val returnIds = pendingUseTemplateIds
                if (returnIds != null) {
                    pendingUseTemplateIds = null
                    showUseTemplateDialogForSelection = returnIds
                } else {
                    deckEditorSheetTab = net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.SETTINGS
                }
            },
            onSave = { newFront, newBack, templateId, _, applyToAll ->
                viewModel.saveNoteTemplates(deckWithCards, templateId, newFront, newBack, applyToAll)
                showTemplateEditor = false
                val returnIds = pendingUseTemplateIds
                if (returnIds != null) {
                    pendingUseTemplateIds = null
                    showUseTemplateDialogForSelection = returnIds
                } else {
                    deckEditorSheetTab = net.ericclark.studiare.screens.UI_Components.DeckEditorSheetTab.SETTINGS
                }
            },
            initialTemplateName = savedTemplateSets.find { it.id == deckWithCards.deck.activeTemplateSetId }?.name ?: "",
            initialEditingTemplateId = deckWithCards.deck.activeTemplateSetId,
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
            onRemoveTemplate = {
                viewModel.removeDeckTemplate(deckWithCards) { snapshot ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = getText(context, R.string.template_removed),
                            actionLabel = getText(context, R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreDeckTemplate(snapshot)
                        }
                    }
                }
            },
            hasExistingCards = deckWithCards.cards.isNotEmpty()
        )
    }

    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(
        show = showExportDialog,
        onDismiss = { showExportDialog = false },
        viewModel = viewModel
    )

    FloatingFilterOverlay(
        visible = showFilterOverlay,
        filterText = filterQuery,
        onFilterTextChange = { filterQuery = it },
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

    // Simple Editor has no deck-level batch save (every card edit already persists immediately
    // via saveSingleCard), so unlike Bulk Editor's deferred-to-Save linkageSettings, this applies
    // straight away.
    if (showLinkageDialog && deckWithCards != null) {
        net.ericclark.studiare.screens.UI_Components.LinkageSettingsDialog(
            currentSettings = deckWithCards.deck.linkageSettings,
            onDismiss = { showLinkageDialog = false },
            onSave = { newSettings ->
                viewModel.updateLinkageSettings(deckWithCards.deck.id, newSettings)
                showLinkageDialog = false
            }
        )
    }

    viewingCard?.let { card ->
        val tagLookup = remember(allTags) { allTags.associateBy { it.name } }
        net.ericclark.studiare.FullScreenCardViewerDialog(
            text = card.frontRichText ?: card.front,
            isRichText = card.frontRichText != null,
            notes = card.frontNotes,
            tags = card.tags.mapNotNull { tagLookup[it] },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onDismiss = { viewingCard = null },
            backText = card.backRichText ?: card.back,
            isBackRichText = card.backRichText != null,
            backNotes = card.backNotes
        )
    }

}

/** A note's content as shown in [CardTile]'s preview text. Media notes (image/video/audio) hold a
 * shared-folder `content://` Uri there — shown as just its filename via
 * [MediaStorageUtils.displayName]. Checked by content, not just [NoteField.type]: a note can end
 * up holding a media Uri while still tagged [MediaType.PLAIN_TEXT] (e.g. imported/legacy data
 * whose type never got corrected), and that's just as unreadable untruncated regardless of what
 * the field is nominally tagged. */
private fun noteDisplayContent(note: NoteField, context: android.content.Context): String =
    if (net.ericclark.studiare.components.MediaStorageUtils.isManagedMediaContent(note.content))
        net.ericclark.studiare.components.MediaStorageUtils.displayName(context, note.content)
    else note.content

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
/**
 * Reused as-is by [net.ericclark.studiare.screens.Screens.PinnedScreen]'s Cards section — that
 * screen doesn't wire multi-select up yet, so it leaves [selected]/[onLongClick] at their defaults
 * and behaves exactly as before.
 */
@Composable
internal fun CardTile(
    card: CardEntity,
    cardNumber: Int,
    totalCards: Int,
    allTags: List<TagDefinition>,
    toEditorState: (CardEntity) -> CardEditorState,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
    selected: Boolean = false,
    onLongClick: () -> Unit = {},
    highlighted: Boolean = false,
    isKeyboardFocused: Boolean = false,
    coachTipController: net.ericclark.studiare.screens.UI_Components.CoachTipController? = null
) {
    val dimensions = LocalStudiareDimensions.current
    var showInfo by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    net.ericclark.studiare.screens.UI_Components.CoachTooltipAnchor(
        stepId = "simple_editor_card_preview",
        controller = coachTipController,
        positioning = androidx.compose.material3.TooltipAnchorPosition.Below,
        highlightShape = cardShape
    ) {
    SelectableTileOverlay(selected = selected, modifier = Modifier.fillMaxWidth()) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .let { m ->
                if (isKeyboardFocused) {
                    m.border(3.dp, MaterialTheme.colorScheme.primary, cardShape)
                        .withShortcut(androidx.compose.ui.input.key.Key.Enter, "↵") { onClick() }
                } else m
            }
            .highlightFlash(highlighted, dimensions.cornerRadiusMedium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FlippableCardShell(
            cardNumber = cardNumber,
            totalCards = totalCards,
            showInfo = showInfo,
            onToggleInfo = { showInfo = !showInfo },
            modifier = Modifier.padding(
                start = dimensions.paddingMedium,
                end = dimensions.paddingMedium,
                bottom = dimensions.paddingMedium,
                top = dimensions.paddingSmall
            ),
            contentTopSpacing = 0.dp,
            frontTopBarExtra = {
                if (card.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = getText(R.string.pinned_label),
                        modifier = Modifier.size(18.dp).padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (onEdit != null) {
                    TooltipIconButton(
                        description = getText(R.string.edit),
                        onClick = onEdit,
                        modifier = Modifier
                            .size(28.dp)
                            .let { m ->
                                if (isKeyboardFocused) {
                                    m.withShortcut(androidx.compose.ui.input.key.Key.E, "E") { onEdit() }
                                } else m
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = getText(R.string.edit),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))
                }
            },
            infoContent = { CardMetadataContent(remember(card.id) { toEditorState(card) }) },
            frontContent = {
                @Composable
                fun DifficultyBadge() {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = getText(R.string.difficulty),
                        modifier = Modifier.size(18.dp)
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))
                    Text(
                        card.difficulty.value.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (card.isKnown) {
                        androidx.compose.foundation.layout.Spacer(Modifier.width(dimensions.spacingSmall))
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = getText(R.string.mark_as_not_known),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    val dimColor = MaterialTheme.colorScheme.onSurfaceVariant
                    val noteDisplayContext = LocalContext.current
                    val paragraph = buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = MaterialTheme.typography.titleMedium.fontSize, fontWeight = FontWeight.Bold)) {
                            append(card.front)
                        }
                        card.frontNotes.filter { it.content.isNotBlank() }.forEach { note ->
                            withStyle(SpanStyle(color = dimColor, fontStyle = FontStyle.Italic)) {
                                append(" ${note.name}")
                            }
                            withStyle(SpanStyle(color = dimColor)) {
                                append(": ${noteDisplayContent(note, noteDisplayContext)}")
                            }
                        }
                        withStyle(SpanStyle(color = dimColor)) {
                            append(" → ")
                        }
                        withStyle(SpanStyle(fontSize = MaterialTheme.typography.titleMedium.fontSize, fontWeight = FontWeight.Bold)) {
                            append(card.back)
                        }
                        card.backNotes.filter { it.content.isNotBlank() }.forEach { note ->
                            withStyle(SpanStyle(color = dimColor, fontStyle = FontStyle.Italic)) {
                                append(" ${note.name}")
                            }
                            withStyle(SpanStyle(color = dimColor)) {
                                append(": ${noteDisplayContent(note, noteDisplayContext)}")
                            }
                        }
                    }

                    if (card.tags.isEmpty()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                paragraph,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.foundation.layout.Spacer(Modifier.width(dimensions.spacingSmall))
                            Row(verticalAlignment = Alignment.CenterVertically) { DifficultyBadge() }
                        }
                    } else {
                        Text(
                            paragraph,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = dimensions.spacingSmall),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.layout.FlowRow(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dimensions.spacingSmall)
                            ) {
                                card.tags.forEach { tagName ->
                                    val def = allTags.find { it.name == tagName }
                                    TagChip(text = tagName, colorHex = def?.color ?: "#9E9E9E")
                                }
                            }
                            androidx.compose.foundation.layout.Spacer(Modifier.width(dimensions.spacingSmall))
                            Row(verticalAlignment = Alignment.CenterVertically) { DifficultyBadge() }
                        }
                    }
                }
            }
        )
    }
    }
    }
}

