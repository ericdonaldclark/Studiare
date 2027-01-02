package net.ericclark.studiare.screens.Screens
import net.ericclark.studiare.*
import net.ericclark.studiare.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.material3.ripple
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import net.ericclark.studiare.BuildConfig
import net.ericclark.studiare.components.FloatingFilterOverlay
import net.ericclark.studiare.components.TagChip
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.*
import net.ericclark.studiare.screens.Dialogs.TextNormalizationDialog
import net.ericclark.studiare.screens.UI_Components.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import kotlin.math.roundToInt

/**
 * Debug-only sandbox for trying out in-progress UI components against live Compose rendering
 * (not a static mockup) before wiring them into real screens — reachable from Settings → Debug.
 * Reached the hard way: a session-card redesign shipped straight from an HTML mockup to real call
 * sites and turned out materially worse once actually running, costing a wasted round-trip this
 * screen exists to avoid next time. Each experiment is a self-contained composable below; add a
 * new one to [PlaygroundExperiment] and its `when` branch to extend.
 */
private enum class PlaygroundExperiment(val label: String) {
    SESSION_TILE("Session Tile"),
    SESSION_PRESET_CARD("Preset Card"),
    COMPLETION_SCREEN("Completion Screen"),
    TEXT_NORMALIZATION("Text Normalization"),
    DECK_TILE_REDESIGN("Deck Tile Redesign"),
    SCROLL_FIELD("Scroll Field"),
    ABOUT_REDESIGN("About Redesign"),
    PICK_AND_CHOOSE_REDESIGN("Pick & Choose Redesign"),
    COLUMN_LAYOUT("Column Layout"),
    HORIZONTAL_TREE("Horizontal Tree"),
    RICH_TOOLTIPS("Rich Tooltips"),
    TREE_SESSION_CHIPS("Tree Session Chips"),
    KEYBOARD_NAV("Keyboard Nav"),
    COMMAND_PALETTE("Command Palette")
}

@Composable
fun UiPlaygroundScreen(navController: NavController, viewModel: FlashcardViewModel) {
    var experiment by remember { mutableStateOf(PlaygroundExperiment.SESSION_TILE) }
    val dimensions = LocalStudiareDimensions.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.OTHER,
                title = { Text("UI Playground") },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (PlaygroundExperiment.entries.size > 1) {
                Box(modifier = Modifier.padding(horizontal = dimensions.paddingLarge, vertical = dimensions.paddingSmall)) {
                    TypedChipRow(
                        items = PlaygroundExperiment.entries,
                        selected = experiment,
                        labelFor = { it.label },
                        onSelected = { experiment = it }
                    )
                }
            }
            when (experiment) {
                PlaygroundExperiment.SESSION_TILE -> SessionTilePlayground()
                PlaygroundExperiment.SESSION_PRESET_CARD -> SessionPresetCardPlayground()
                PlaygroundExperiment.COMPLETION_SCREEN -> StudyCompletionPlayground()
                PlaygroundExperiment.TEXT_NORMALIZATION -> TextNormalizationPlayground()
                PlaygroundExperiment.DECK_TILE_REDESIGN -> DeckTileRedesignPlayground()
                PlaygroundExperiment.SCROLL_FIELD -> ScrollFieldPlayground()
                PlaygroundExperiment.ABOUT_REDESIGN -> AboutRedesignPlayground(viewModel)
                PlaygroundExperiment.PICK_AND_CHOOSE_REDESIGN -> PickAndChooseRedesignPlayground()
                PlaygroundExperiment.COLUMN_LAYOUT -> ColumnLayoutPlayground()
                PlaygroundExperiment.HORIZONTAL_TREE -> HorizontalTreePlayground()
                PlaygroundExperiment.RICH_TOOLTIPS -> RichTooltipsPlayground()
                PlaygroundExperiment.TREE_SESSION_CHIPS -> TreeSessionChipsPlayground()
                PlaygroundExperiment.KEYBOARD_NAV -> KeyboardNavPlayground()
                PlaygroundExperiment.COMMAND_PALETTE -> CommandPalettePlayground()
            }
        }
    }
}

@Composable
private fun SessionTilePlayground() {
    val dimensions = LocalStudiareDimensions.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    fun toast(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    // The two toggles SessionTile itself takes — see its own doc comment for how they combine
    // with the session's own name (always shown in the title when set) to decide what the
    // title/subtitle rows show.
    var showCategoryNameIcon by remember { mutableStateOf(false) }
    var showModeName by remember { mutableStateOf(false) }
    var isPinned by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(StudyCategory.PRACTICE) }
    val modesInCategory = remember(category) { modesForCategory(category) }
    var modeChoice by remember { mutableStateOf(SessionMode.FLASHCARD) }
    // Never lets `mode` sit on a value the current category doesn't offer, with no transient frame
    // where the dropdown's selection doesn't match any of its own options (a plain LaunchedEffect
    // fixup would have one, since it only reacts after a category-change recomposition).
    val mode = if (modeChoice in modesInCategory) modeChoice else modesInCategory.first()
    var showDifficulties by remember { mutableStateOf(true) }
    var isFlipped by remember { mutableStateOf(false) }
    var progressFraction by remember { mutableFloatStateOf(0.3f) }
    var sessionName by remember { mutableStateOf("") }
    var deckName by remember { mutableStateOf("Adjectives") }
    var frontText by remember { mutableStateOf("Resilient") }
    var backText by remember { mutableStateOf("Able to recover quickly from difficulties") }

    val totalCards = 40
    val currentIndex = (progressFraction * totalCards).roundToInt().coerceIn(0, totalCards)

    // Every mode-specific option (toggle, stepper, dropdown...) comes from the same registry Settings
    // → Mode Defaults and the session-creation dialog use (`modeOptionsFor`, screens/UI_Components/
    // ModeOptions.kt) — not hand-picked per mode, so every mode gets its full, real option set
    // automatically and stays correct as options are added/changed there.
    var modeOptionValues by remember(category, mode) { mutableStateOf(ModeDefaultSettings()) }
    val optionContext = remember(category, mode) {
        ModeOptionContext(maxForDifficulty = { 100 }, availableCardsCount = totalCards, category = category, mode = mode, deckDefaultPromptSide = CardSide.AUTO_BY_DECK)
    }
    val applicableOptions = remember(category, mode) { modeOptionsFor(category, mode) }

    val sampleSession = remember(mode, modeOptionValues, showDifficulties, isFlipped, currentIndex, isPinned, sessionName) {
        ActiveSession(
            id = "preview-session",
            deckId = "preview-deck",
            mode = mode,
            // 1,2,3,5 demonstrates the compressed range format ("Difficulty 1-3,5") with both a
            // run and a lone value in the same chip. This is the session's difficulty *filter*
            // (SelectionMode.DIFFICULTY), a different concept from the "Difficulty Weighting"
            // mode option below (how many cards per difficulty to pull when generating a session).
            difficulties = if (showDifficulties) listOf(1, 2, 3, 5) else emptyList(),
            totalCards = totalCards,
            currentCardIndex = currentIndex,
            furthestCardIndex = currentIndex,
            matchedPairs = if (mode == SessionMode.MEMORY || mode == SessionMode.MATCHING) List(currentIndex) { "pair-$it" } else emptyList(),
            isFlipped = isFlipped,
            isPinned = isPinned,
            name = sessionName.ifBlank { null },
            lastAccessed = System.currentTimeMillis() - 2 * 60 * 60 * 1000
            // Every mode-specific field (isWeighted, quizPromptSide, allowMultipleGuesses, etc.)
            // comes from the live-edited `modeOptionValues` below via `applyModeDefaults` — the
            // real `SessionTile` now derives its chips from the session's own fields
            // (`toModeDefaultSettings`), so the "Mode-Specific Options" controls have to land on
            // this session, not on a separately-tracked settings object, to actually show up.
        ).applyModeDefaults(modeOptionValues)
    }
    val sampleCard = remember(frontText, backText) {
        Card(id = "preview-card", front = frontText, back = backText)
    }

    // skipHiddenState = false lets the sheet be dragged all the way down and out of sight, not
    // just between peeked/expanded - PlaygroundRevealSheetFab below is the way back once it's hidden.
    val sheetState = rememberStandardBottomSheetState(skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        sheetPeekHeight = PlaygroundSheetPeekHeight,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = PlaygroundSheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensions.paddingLarge)
                    .padding(bottom = dimensions.paddingLarge),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                PlaygroundSectionLabel("Title & Subtitle")
                SettingSwitchItem("Show Category Name & Icon", "Category icon in the subtitle row's leading slot, category name in the subtitle text", showCategoryNameIcon) { showCategoryNameIcon = it }
                SettingSwitchItem("Show Mode Name", "Mode name in the subtitle row", showModeName) { showModeName = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Session")
                PlaygroundLabel("Category")
                TypedChipGrid(items = StudyCategory.entries, selected = category, labelFor = { it.asString() }, onSelected = { category = it })
                PlaygroundLabel("Mode")
                TypedChipGrid(items = modesInCategory, selected = mode, labelFor = { it.asString() }, onSelected = { modeChoice = it })
                SettingSwitchItem("Pinned", "Shows the pin badge and the overflow menu's \"Unpin\" item", isPinned) { isPinned = it }
                SettingSwitchItem("Has Difficulty Filter", "Shows the \"Difficulty\" chip (compressed range format) — the session's difficulty filter, not the Difficulty Weighting option below", showDifficulties) { showDifficulties = it }
                SettingSwitchItem("Flipped", "Preview shows the back face for flip-based modes", isFlipped) { isFlipped = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Mode-Specific Options (${mode.asString()} · ${category.asString()}) — live, drives the chips above")
                applicableOptions.filter { it.isVisible(modeOptionValues) }.forEach { option ->
                    if (option.dialogSection) {
                        Text(getText(option.labelRes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(dimensions.spacingSmall))
                    }
                    option.Control(modeOptionValues, optionContext) { modeOptionValues = it }
                    HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingSmall))
                }

                PlaygroundSectionLabel("Progress")
                Text("$currentIndex / $totalCards cards", style = MaterialTheme.typography.bodyMedium)
                Slider(value = progressFraction, onValueChange = { progressFraction = it })

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Names")
                OutlinedTextField(value = sessionName, onValueChange = { sessionName = it }, label = { Text("Custom session name — shown in the title when set") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = deckName, onValueChange = { deckName = it }, label = { Text("Deck name — only used for the pin dialog's suggested name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Sample Card")
                OutlinedTextField(value = frontText, onValueChange = { frontText = it }, label = { Text("Front") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = backText, onValueChange = { backText = it }, label = { Text("Back") }, modifier = Modifier.fillMaxWidth())
            }
        }
    ) { _ ->
        // The sheet overlays the content rather than pushing it up, so the full screen
        // (not innerPadding, which always reserves sheetPeekHeight at the bottom even when
        // the sheet is hidden) is what the preview and the reveal FAB should lay out against.
        Box(modifier = Modifier.fillMaxSize()) {
            // A darker, recessed canvas color (this app's established surfaceDim convention for
            // screen backgrounds/gutters) behind the preview card, so its edges read clearly
            // against the surrounding area instead of blending into a similarly-light tone.
            Surface(color = MaterialTheme.colorScheme.surfaceDim, modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.padding(dimensions.paddingLarge)) {
                    // The real production component, not a duplicate — now that SessionTile
                    // itself supports this design (ported from here), the playground's job is to
                    // exercise it live rather than keep a parallel copy in sync.
                    SessionTile(
                        session = sampleSession,
                        card = sampleCard,
                        deckName = deckName,
                        onResume = { toast("Resume tapped") },
                        onCopy = { toast("Copy tapped") },
                        onRestart = { toast("Restart tapped") },
                        onDelete = { toast("Delete tapped") },
                        onPin = { name -> isPinned = true; sessionName = name; toast("Pinned as \"$name\"") },
                        onUnpin = { isPinned = false; toast("Unpinned") },
                        onRename = { name -> sessionName = name ?: ""; toast(if (name != null) "Renamed to \"$name\"" else "Name cleared") },
                        showCategoryNameIcon = showCategoryNameIcon,
                        showModeName = showModeName
                    )
                }
            }
            PlaygroundRevealSheetFab(sheetState, coroutineScope)
        }
    }
}

/**
 * "Create session" shortcut: a small, always-pinned preset — mode/category plus whatever
 * mode-specific options were configured — that creates a real session (with those settings) only
 * once tapped, rather than being a session itself. Now exercises the real, promoted
 * [SessionPresetCard] (in `StudyHubTiles.kt`) against a throwaway in-memory [SessionPreset] built
 * from this screen's live controls, the same way [SessionTilePlayground] above exercises the real
 * production [SessionTile] rather than keeping its own duplicate.
 */
@Composable
private fun SessionPresetCardPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val coroutineScope = rememberCoroutineScope()
    // skipHiddenState = false lets the sheet be dragged all the way down and out of sight, not
    // just between peeked/expanded - PlaygroundRevealSheetFab below is the way back once it's hidden.
    val sheetState = rememberStandardBottomSheetState(skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    var showTitle by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf(StudyCategory.PRACTICE) }
    val modesInCategory = remember(category) { modesForCategory(category) }
    var modeChoice by remember { mutableStateOf(SessionMode.FLASHCARD) }
    val mode = if (modeChoice in modesInCategory) modeChoice else modesInCategory.first()
    var showDifficulties by remember { mutableStateOf(true) }
    var presetName by remember { mutableStateOf("") }
    var deckName by remember { mutableStateOf("Adjectives") }

    val totalCards = 40

    // Same registry-driven option set as SessionTilePlayground above, reused here so the chips
    // stay driven by the real per-mode option list rather than a hand-picked subset.
    var modeOptionValues by remember(category, mode) { mutableStateOf(ModeDefaultSettings()) }
    val optionContext = remember(category, mode) {
        ModeOptionContext(maxForDifficulty = { 100 }, availableCardsCount = totalCards, category = category, mode = mode, deckDefaultPromptSide = CardSide.AUTO_BY_DECK)
    }
    val applicableOptions = remember(category, mode) { modeOptionsFor(category, mode) }

    // A throwaway, never-persisted SessionPreset built purely to drive the real SessionPresetCard
    // live — mirrors how SessionTilePlayground builds a sample ActiveSession for the same reason.
    val samplePreset = remember(mode, modeOptionValues, showDifficulties, presetName) {
        SessionPreset(
            id = "preview-preset",
            deckId = "preview-deck",
            name = presetName.ifBlank { null },
            sessionMode = mode,
            numCards = totalCards,
            selectedDifficulties = if (showDifficulties) listOf(1, 2, 3, 5) else emptyList(),
            isGraded = category == StudyCategory.QUIZ
        ).let { preset ->
            // Overlay the live-edited mode options the same way applyModeDefaults does for a
            // sample ActiveSession — every ModeDefaultSettings field maps 1:1 by name.
            val defaults = ModeDefaultSettings()
            preset.copy(
                numberOfAnswers = modeOptionValues.numberOfAnswers ?: defaults.numberOfAnswers ?: preset.numberOfAnswers,
                showCorrectLetters = modeOptionValues.showCorrectLetters ?: preset.showCorrectLetters,
                maxMemoryTiles = modeOptionValues.maxMemoryTiles ?: preset.maxMemoryTiles,
                gridDensity = modeOptionValues.gridDensity ?: preset.gridDensity,
                freeformLayoutVertical = modeOptionValues.freeformLayoutVertical ?: preset.freeformLayoutVertical,
                quizPromptSide = modeOptionValues.quizPromptSide ?: preset.quizPromptSide,
                isWeighted = modeOptionValues.difficultyWeighted ?: preset.isWeighted,
                audioPlaybackSpeed = modeOptionValues.audioPlaybackSpeed ?: preset.audioPlaybackSpeed,
                audioReplayCount = modeOptionValues.audioReplayCount ?: preset.audioReplayCount,
                audioAutoAdvance = modeOptionValues.audioAutoAdvance ?: preset.audioAutoAdvance,
                audioAnswerDelaySeconds = modeOptionValues.audioAnswerDelaySeconds ?: preset.audioAnswerDelaySeconds,
                audioNextCardDelaySeconds = modeOptionValues.audioNextCardDelaySeconds ?: preset.audioNextCardDelaySeconds,
                freeformShowBothSides = modeOptionValues.freeformShowBothSides ?: preset.freeformShowBothSides,
                freeformSwipeNavigation = modeOptionValues.freeformSwipeNavigation ?: preset.freeformSwipeNavigation,
                typingIgnoreFormatting = modeOptionValues.typingIgnoreFormatting ?: preset.typingIgnoreFormatting,
                typingDisableAutocorrect = modeOptionValues.typingDisableAutocorrect ?: preset.typingDisableAutocorrect,
                typingShowLengthHint = modeOptionValues.typingShowLengthHint ?: preset.typingShowLengthHint,
                typedListenUseMultipleChoice = modeOptionValues.typedListenUseMultipleChoice ?: preset.typedListenUseMultipleChoice,
                hearMatchAutoPlayAllOptions = modeOptionValues.hearMatchAutoPlayAllOptions ?: preset.hearMatchAutoPlayAllOptions,
                hideDifficultySelection = modeOptionValues.hideDifficultySelection ?: preset.hideDifficultySelection,
                flashcardAutoFlipSeconds = modeOptionValues.flashcardAutoFlipSeconds ?: preset.flashcardAutoFlipSeconds,
                flashcardAutoFlip = modeOptionValues.flashcardAutoFlip ?: preset.flashcardAutoFlip,
                flashcardDoubleTapToFlip = modeOptionValues.flashcardDoubleTapToFlip ?: preset.flashcardDoubleTapToFlip,
                flashcardRandomizeFirstSide = modeOptionValues.flashcardRandomizeFirstSide ?: preset.flashcardRandomizeFirstSide,
                requireConfirmTap = modeOptionValues.requireConfirmTap ?: preset.requireConfirmTap,
                allowMultipleGuesses = modeOptionValues.allowMultipleGuesses ?: preset.allowMultipleGuesses,
                autoAdvance = modeOptionValues.autoAdvance ?: preset.autoAdvance,
                autoAdvanceDelaySeconds = modeOptionValues.autoAdvanceDelaySeconds ?: preset.autoAdvanceDelaySeconds,
                autoListen = modeOptionValues.autoListen ?: preset.autoListen,
                listenStartSound = modeOptionValues.listenStartSound ?: preset.listenStartSound,
                listenCorrectSound = modeOptionValues.listenCorrectSound ?: preset.listenCorrectSound,
                listenIncorrectSound = modeOptionValues.listenIncorrectSound ?: preset.listenIncorrectSound,
                speakingFrontSpeed = modeOptionValues.speakingFrontSpeed ?: preset.speakingFrontSpeed,
                speakingBackSpeed = modeOptionValues.speakingBackSpeed ?: preset.speakingBackSpeed,
                listResetPosition = modeOptionValues.listResetPosition ?: preset.listResetPosition,
                listDimWrongGuesses = modeOptionValues.listDimWrongGuesses ?: preset.listDimWrongGuesses,
                listRemoveGuessed = modeOptionValues.listRemoveGuessed ?: preset.listRemoveGuessed,
                matchingHighlightStyle = modeOptionValues.matchingHighlightStyle ?: preset.matchingHighlightStyle,
                matchingWrongDelayMs = modeOptionValues.matchingWrongDelayMs ?: preset.matchingWrongDelayMs,
                matchingCorrectHighlightMs = modeOptionValues.matchingCorrectHighlightMs ?: preset.matchingCorrectHighlightMs,
                matchingShowCorrectDialog = modeOptionValues.matchingShowCorrectDialog ?: preset.matchingShowCorrectDialog,
                anagramFirstLetterHint = modeOptionValues.anagramFirstLetterHint ?: preset.anagramFirstLetterHint,
                anagramUppercase = modeOptionValues.anagramUppercase ?: preset.anagramUppercase,
                anagramColorVowels = modeOptionValues.anagramColorVowels ?: preset.anagramColorVowels,
                crosswordHighlightWord = modeOptionValues.crosswordHighlightWord ?: preset.crosswordHighlightWord,
                crosswordAutoAdvanceCell = modeOptionValues.crosswordAutoAdvanceCell ?: preset.crosswordAutoAdvanceCell,
                crosswordCompactClues = modeOptionValues.crosswordCompactClues ?: preset.crosswordCompactClues,
                hangmanMaxMistakes = modeOptionValues.hangmanMaxMistakes ?: preset.hangmanMaxMistakes,
                hangmanHideVisual = modeOptionValues.hangmanHideVisual ?: preset.hangmanHideVisual,
                memoryGrayMatched = modeOptionValues.memoryGrayMatched ?: preset.memoryGrayMatched,
                memoryPeekSeconds = modeOptionValues.memoryPeekSeconds ?: preset.memoryPeekSeconds,
                memoryGridColumnsPortrait = modeOptionValues.memoryGridColumnsPortrait ?: preset.memoryGridColumnsPortrait,
                memoryGridColumnsLandscape = modeOptionValues.memoryGridColumnsLandscape ?: preset.memoryGridColumnsLandscape,
                memoryWrongPairMs = modeOptionValues.memoryWrongPairMs ?: preset.memoryWrongPairMs,
                memoryCorrectPairMs = modeOptionValues.memoryCorrectPairMs ?: preset.memoryCorrectPairMs,
                memorySubmitAnswer = modeOptionValues.memorySubmitAnswer ?: preset.memorySubmitAnswer,
                wordSearchHideFound = modeOptionValues.wordSearchHideFound ?: preset.wordSearchHideFound,
                wordSearchHighlightColor = modeOptionValues.wordSearchHighlightColor ?: preset.wordSearchHighlightColor
            )
        }
    }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        sheetPeekHeight = PlaygroundSheetPeekHeight,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = PlaygroundSheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensions.paddingLarge)
                    .padding(bottom = dimensions.paddingLarge),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                PlaygroundSectionLabel("Title & Subtitle")
                SettingSwitchItem("Show Title", "Hides just the title line and shrinks the card accordingly — the subtitle (category/mode) stays, since it's the only thing identifying the preset once the title's gone", showTitle) { showTitle = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Session")
                PlaygroundLabel("Category")
                TypedChipGrid(items = StudyCategory.entries, selected = category, labelFor = { it.asString() }, onSelected = { category = it })
                PlaygroundLabel("Mode")
                TypedChipGrid(items = modesInCategory, selected = mode, labelFor = { it.asString() }, onSelected = { modeChoice = it })
                SettingSwitchItem("Has Difficulty Filter", "Shows the \"Difficulty\" chip (compressed range format)", showDifficulties) { showDifficulties = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Mode-Specific Options (${mode.asString()} · ${category.asString()}) — live, drives the chips above")
                applicableOptions.filter { it.isVisible(modeOptionValues) }.forEach { option ->
                    if (option.dialogSection) {
                        Text(getText(option.labelRes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(dimensions.spacingSmall))
                    }
                    option.Control(modeOptionValues, optionContext) { modeOptionValues = it }
                    HorizontalDivider(modifier = Modifier.padding(vertical = dimensions.spacingSmall))
                }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Names")
                OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset name — shown in the title when set, else the deck name (never a time)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = deckName, onValueChange = { deckName = it }, label = { Text("Deck name — the title's fallback") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    ) { _ ->
        // The sheet overlays the content rather than pushing it up, so the full screen
        // (not innerPadding, which always reserves sheetPeekHeight at the bottom even when
        // the sheet is hidden) is what the preview and the reveal FAB should lay out against.
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surfaceDim, modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.padding(dimensions.paddingLarge)) {
                    SessionPresetCard(
                        preset = samplePreset,
                        deckName = deckName,
                        showTitle = showTitle,
                        decks = emptyList(),
                        onCreateSession = {},
                        onEditSettings = {},
                        onUnpin = {},
                        onRename = {},
                        onChangeDeckStartSession = {},
                        onChangeDeckSave = {},
                        onChangeDeckPinAsNew = { _, _ -> }
                    )
                }
            }
            PlaygroundRevealSheetFab(sheetState, coroutineScope)
        }
    }
}

/**
 * Exercises the real [StudyCompletionBody] (extracted from `StudyCompletion.kt` for exactly this
 * purpose) against sample data. The header now shrinks to Compact automatically once Keep/Pin is
 * on, same as the real screen - [CompletionButtonLayout] remains a live Playground-only knob.
 */
@Composable
private fun StudyCompletionPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    fun toast(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    var buttonLayout by remember { mutableStateOf(CompletionButtonLayout.TWO_COLUMN) }
    var showAccuracy by remember { mutableStateOf(true) }
    var accuracyPercent by remember { mutableFloatStateOf(92f) }
    var showMissedCardsButton by remember { mutableStateOf(true) }
    var missedCardsCount by remember { mutableFloatStateOf(4f) }
    var keep by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(false) }
    var reshuffle by remember { mutableStateOf(false) }
    var missedOnly by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var defaultName by remember { mutableStateOf("Flashcard - Adjectives - 11/05/26") }

    // skipHiddenState = false lets the sheet be dragged all the way down and out of sight, not
    // just between peeked/expanded - PlaygroundRevealSheetFab below is the way back once it's hidden.
    val sheetState = rememberStandardBottomSheetState(skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        sheetPeekHeight = PlaygroundSheetPeekHeight,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = PlaygroundSheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensions.paddingLarge)
                    .padding(bottom = dimensions.paddingLarge),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                PlaygroundSectionLabel("Space-Saving Layout")
                PlaygroundLabel("Button layout")
                TypedChipGrid(items = CompletionButtonLayout.entries, selected = buttonLayout, labelFor = { it.label }, onSelected = { buttonLayout = it })

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Session")
                SettingSwitchItem("Scored Mode (shows First Try Accuracy)", "Mirrors the real screen's notScored check - off hides the accuracy badge entirely, same as Crossword/Memory/etc.", showAccuracy) { showAccuracy = it }
                if (showAccuracy) {
                    Text("Accuracy: ${accuracyPercent.roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                    Slider(value = accuracyPercent, onValueChange = { accuracyPercent = it }, valueRange = 0f..100f)
                }
                SettingSwitchItem("Has Missed Cards", "Mirrors the real screen's missedCardsEligibleMode + missedCards.isNotEmpty() gate - drives the Review Missed Cards button and the \"Save only missed cards\" toggle", showMissedCardsButton) { showMissedCardsButton = it }
                if (showMissedCardsButton) {
                    Text("Missed cards: ${missedCardsCount.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
                    Slider(value = missedCardsCount, onValueChange = { missedCardsCount = it }, valueRange = 1f..20f)
                }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Keep / Pin / Order")
                SettingSwitchItem("Keep this session", "Expands the Pin/Name/Card order section", keep) { keep = it }
                SettingSwitchItem("Pin this session", "Also forces Keep on, same as the real toggle", pin) { checked -> pin = checked; if (checked) keep = true }
                SettingSwitchItem("Reshuffle on restart", "Hidden once \"Save only missed cards\" is on", reshuffle) { reshuffle = it }
                SettingSwitchItem("Save only missed cards", "Hides the Card Order control while on", missedOnly) { missedOnly = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Names")
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Custom session name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = defaultName, onValueChange = { defaultName = it }, label = { Text("Default name (placeholder)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    ) { _ ->
        // The sheet overlays the content rather than pushing it up, so the full screen
        // (not innerPadding, which always reserves sheetPeekHeight at the bottom even when
        // the sheet is hidden) is what the preview and the reveal FAB should lay out against.
        Box(modifier = Modifier.fillMaxSize()) {
            // A darker, recessed canvas color (this app's established surfaceDim convention for
            // screen backgrounds/gutters) behind the preview, so its edges read clearly against
            // the surrounding area instead of blending into a similarly-light tone.
            Surface(color = MaterialTheme.colorScheme.surfaceDim, modifier = Modifier.fillMaxSize()) {
                StudyCompletionBody(
                    // Mirrors the real screen exactly - the header's Full/Compact choice is made
                    // internally (see AdaptiveCompletionTop in StudyCompletion.kt), not a param here.
                    buttonLayout = buttonLayout,
                    showAccuracy = showAccuracy,
                    accuracyPercent = accuracyPercent.roundToInt(),
                    elapsedSeconds = 754L, // Playground sample only (12:34) - no slider for this yet.
                    endedByTimeout = false,
                    attemptedCount = 0,
                    totalCount = 0,
                    showMissedCardsButton = showMissedCardsButton,
                    missedCardsCount = missedCardsCount.roundToInt(),
                    keep = keep,
                    onKeepChange = { keep = it },
                    pin = pin,
                    onPinChange = { checked -> pin = checked; if (checked) keep = true },
                    reshuffle = reshuffle,
                    onReshuffleChange = { reshuffle = it },
                    missedOnly = missedOnly,
                    onMissedOnlyChange = { missedOnly = it },
                    name = name,
                    onNameChange = { name = it },
                    defaultName = defaultName,
                    onRestartSame = { toast("Restart (same order) tapped") },
                    onRestartReshuffled = { toast("Restart (reshuffled) tapped") },
                    onRestartMissedOnly = { toast("Restart (missed only) tapped") },
                    onNewSession = { toast("New Session tapped") },
                    onBackToSessions = { toast("Back to Sessions tapped") },
                    onBackToHome = { toast("Back to Home tapped") },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(dimensions.paddingMedium)
                )
            }
            PlaygroundRevealSheetFab(sheetState, coroutineScope)
        }
    }
}

/**
 * Demos the real [TextNormalizationDialog] (the shared dialog now also wired into Deck Options)
 * against a scratch [NormalizationType] that nothing persists — just somewhere to see it opened
 * and confirmed/cancelled without a real deck in context.
 */
@Composable
private fun TextNormalizationPlayground() {
    val dimensions = LocalStudiareDimensions.current
    var showDialog by remember { mutableStateOf(false) }
    var currentType by remember { mutableStateOf(NormalizationType.NONE) }
    var currentCorrections by remember { mutableStateOf(TextCorrectionSettings()) }

    Column(
        modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlaygroundSectionLabel("Text Normalization dialog")
        Text(
            "The same dialog now wired into Deck Options, replacing its old dropdown.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            "Currently selected: ${currentType.asString()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(dimensions.spacingMedium))
        Button(onClick = { showDialog = true }) {
            Text("Open Text Normalization Dialog")
        }
    }

    if (showDialog) {
        TextNormalizationDialog(
            initialType = currentType,
            initialCorrections = currentCorrections,
            onDismiss = { showDialog = false },
            onConfirm = { newType, newCorrections -> currentType = newType; currentCorrections = newCorrections; showDialog = false }
        )
    }
}

/** Seconds/Minutes/Hours options for [ScrollFieldPlayground]'s unit field - local to this
 *  experiment only, not wired to any real duration setting yet. */
private enum class ScrollFieldUnit(val label: String, val maxValue: Float) {
    SECONDS("Seconds", 59f),
    MINUTES("Minutes", 59f),
    HOURS("Hours", 23f)
}

/**
 * Tries the real Material 3 [ScrollField] component (new in the 1.5.0 library this app already
 * pulls in - a wheel-style picker, not a hand-rolled stand-in) as an alternative to a dropdown for
 * Seconds/Minutes/Hours: the neighboring options are partially visible above/below the selected
 * one and scroll/snap into place, the same shape as [TimeScrollFieldSample]/[UnitScrollFieldSample]
 * in the library's own samples. The number stays a plain, static display; only the unit picker is
 * the experiment here.
 */
@Composable
private fun ScrollFieldPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val unitState = rememberScrollFieldState(itemCount = ScrollFieldUnit.entries.size, index = ScrollFieldUnit.entries.indexOf(ScrollFieldUnit.MINUTES))
    val unit = ScrollFieldUnit.entries[unitState.selectedOption]
    var value by remember(unit) { mutableFloatStateOf(5f) }
    val scrollFieldColors = ScrollFieldDefaults.colors()
    // Live control for the ScrollField's visible window height (see the comment at its own
    // modifier below for why this - not ScrollFieldDefaults.ItemHeight, the spacing between
    // items - is the one knob the public API actually exposes). Defaults to the shorter height
    // from the last round; the full range goes from barely taller than one item's own slot up to
    // the library's own default ScrollFieldHeight.
    var scrollFieldHeight by remember { mutableFloatStateOf(84f) }
    // A second ScrollField, used here as the control for the first one's own font size (12sp to
    // 60sp in steps of 2) - a meta-demo of the same component, not a separate experiment.
    val fontSizeOptions = remember { (12..60 step 2).toList() }
    val fontSizeState = rememberScrollFieldState(itemCount = fontSizeOptions.size, index = fontSizeOptions.indexOf(24))
    val unitFontSize = fontSizeOptions[fontSizeState.selectedOption].sp

    Column(
        modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
    ) {
        PlaygroundSectionLabel("Scroll Field — a wheel of unit options, not a dropdown")

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
        ) {
            Surface(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 56.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        String.format("%.2f", value),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // scrollFieldHeight (adjustable below) can go shorter than
            // ScrollFieldDefaults.ScrollFieldHeight (120.dp) on purpose: the item slot spacing
            // itself (ScrollFieldDefaults.ItemHeight, 52.dp) is internal to the library and isn't
            // exposed as a parameter on the public ScrollField composable, so that can't actually
            // be tightened - only how much of each neighboring item peeks through this window
            // can be. A shorter window over the same 52.dp-apart items is exactly "more clipped,"
            // since less of each neighbor's slot fits inside it.
            ScrollField(
                state = unitState,
                contentDescription = "Select unit",
                modifier = Modifier.size(width = 120.dp, height = scrollFieldHeight.dp),
                fieldAccessibilityDescription = { index -> ScrollFieldUnit.entries[index].label }
            ) { index, selected, enabled ->
                Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        text = ScrollFieldUnit.entries[index].label,
                        style = TextStyle(fontSize = unitFontSize, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                        color = when {
                            enabled && selected -> scrollFieldColors.selectedContentColor
                            enabled && !selected -> scrollFieldColors.contentColor
                            !enabled && selected -> scrollFieldColors.disabledSelectedContentColor
                            else -> scrollFieldColors.disabledContentColor
                        }
                    )
                }
            }
        }

        PlaygroundSectionLabel("Font Size (${fontSizeOptions[fontSizeState.selectedOption]}sp) — drives the unit wheel's own text size above")
        ScrollField(
            state = fontSizeState,
            contentDescription = "Select font size",
            modifier = Modifier.size(width = 120.dp, height = 84.dp),
            fieldAccessibilityDescription = { index -> "${fontSizeOptions[index]}sp" }
        ) { index, selected, enabled ->
            Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(
                    text = "${fontSizeOptions[index]}sp",
                    style = if (selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    color = when {
                        enabled && selected -> scrollFieldColors.selectedContentColor
                        enabled && !selected -> scrollFieldColors.contentColor
                        !enabled && selected -> scrollFieldColors.disabledSelectedContentColor
                        else -> scrollFieldColors.disabledContentColor
                    }
                )
            }
        }

        PlaygroundSectionLabel("Visible Height (${scrollFieldHeight.roundToInt()}.dp) — ScrollFieldDefaults.ItemHeight is 52.dp, ScrollFieldHeight default is 120.dp")
        Slider(
            value = scrollFieldHeight,
            onValueChange = { scrollFieldHeight = it },
            valueRange = 40f..120f,
            modifier = Modifier.fillMaxWidth(0.9f)
        )

        PlaygroundSectionLabel("Same value/range as a plain Slider, for comparison")
        Slider(
            value = value,
            onValueChange = { value = it },
            valueRange = 0f..unit.maxValue,
            modifier = Modifier.fillMaxWidth(0.9f)
        )

        Text(
            "Scroll/flick the wheel to cycle units - it wraps around endlessly in either direction, same as the library's own time/unit scroll field samples.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Deck tile redesign exploration — "Proposal C" from the deck/set tile grid work: the deck name
 * gets up to 2 lines instead of single-line ellipsis, and the top-right "N Sets"/"N Cards" pair
 * is combined into one stack, with the Sets line given a pressable-looking filled pill (answering
 * "how do we make it obvious that's tappable" — a plain colored-text label reads as just
 * information, the way the card-count label already does; a filled tonal pill reads as a button
 * the same way it does everywhere else in this app).
 *
 * [DeckTileProposalC] below is a deliberate FORK of [DeckListItem] (DecksScreenItems.kt), not a
 * shared component or a wrapper around it — the real deck tile is untouched by this experiment,
 * on purpose, so this copy can be torn up freely. If a direction here gets picked, port it into
 * DeckListItem by hand; don't start importing this from real screens.
 */
@Composable
private fun DeckTileRedesignPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    fun toast(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    var deckName by remember { mutableStateOf("Advanced Conversational Spanish Vocabulary") }
    var cardCountText by remember { mutableStateOf("212") }
    var setsCountText by remember { mutableStateOf("6") }
    var isPinned by remember { mutableStateOf(false) }
    var deckNameFontOption by remember { mutableStateOf(DeckNameFontOption.HEADLINE_SMALL) }
    var deckCountLayout by remember { mutableStateOf(DeckCardCountLayout.COMBINED_PILL) }
    val cardCount = cardCountText.toIntOrNull() ?: 0
    val setsCount = setsCountText.toIntOrNull() ?: 0

    var setName by remember { mutableStateOf("Irregular Preterite Verbs — Part Two") }
    var setCardCountText by remember { mutableStateOf("34") }
    var setIsPinned by remember { mutableStateOf(false) }
    val setCardCount = setCardCountText.toIntOrNull() ?: 0

    val sheetState = rememberStandardBottomSheetState(skipHiddenState = false)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        sheetPeekHeight = PlaygroundSheetPeekHeight,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = PlaygroundSheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensions.paddingLarge)
                    .padding(bottom = dimensions.paddingLarge),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                PlaygroundSectionLabel("Deck Tile — Proposal C (combined Sets/Cards, pressable pill)")
                Text(
                    "Try a long name below to see the 2-line wrap, and tap the \"Sets\" pill — it's now a real filled chip, not just colored text.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Names & Counts")
                OutlinedTextField(value = deckName, onValueChange = { deckName = it }, label = { Text("Deck name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cardCountText, onValueChange = { cardCountText = it }, label = { Text("Card count") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = setsCountText, onValueChange = { setsCountText = it }, label = { Text("Sets count") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                SettingSwitchItem("Pinned", "Pin icon tint", isPinned) { isPinned = it }

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Deck Name Font Size")
                TypedChipRow(
                    items = DeckNameFontOption.entries,
                    selected = deckNameFontOption,
                    labelFor = { it.label },
                    onSelected = { deckNameFontOption = it }
                )

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Card Count / Manage Sets Position")
                Text(
                    "Production row: name gets a permanent 2nd line, Manage Sets moves down into a row with the card count — the gap above the Study button shrinks to keep the card's total height the same as decksscreen today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TypedChipRow(
                    items = DeckCardCountLayout.entries,
                    selected = deckCountLayout,
                    labelFor = { it.label },
                    onSelected = { deckCountLayout = it }
                )

                Spacer(Modifier.height(dimensions.spacingSmall))
                PlaygroundSectionLabel("Set Tile — card count moved under overflow, 2-line name")
                OutlinedTextField(value = setName, onValueChange = { setName = it }, label = { Text("Set name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = setCardCountText, onValueChange = { setCardCountText = it }, label = { Text("Set card count") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                SettingSwitchItem("Pinned", "Pin icon tint", setIsPinned) { setIsPinned = it }
            }
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surfaceDim, modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(dimensions.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(dimensions.paddingLarge)
                ) {
                    DeckTileProposalC(
                        name = deckName,
                        cardCount = cardCount,
                        setsCount = setsCount,
                        isPinned = isPinned,
                        fontOption = deckNameFontOption,
                        countLayout = deckCountLayout,
                        onEdit = { toast("Edit tapped") },
                        onTogglePin = { isPinned = !isPinned },
                        onDelete = { toast("Delete tapped") },
                        onManageSets = { toast("Manage Sets tapped") },
                        onStudy = { toast("Study tapped") }
                    )
                    SetTileProposalC(
                        name = setName,
                        cardCount = setCardCount,
                        isPinned = setIsPinned,
                        onEdit = { toast("Edit tapped") },
                        onTogglePin = { setIsPinned = !setIsPinned },
                        onDelete = { toast("Delete tapped") },
                        onManageSets = { toast("Manage Sets tapped") },
                        onStudy = { toast("Study tapped") }
                    )
                }
            }
            PlaygroundRevealSheetFab(sheetState, coroutineScope)
        }
    }
}

private enum class DeckNameFontOption(val label: String, val style: @Composable () -> TextStyle) {
    HEADLINE_SMALL("Headline Small", { MaterialTheme.typography.headlineSmall }),
    HEADLINE_MEDIUM("Headline Medium", { MaterialTheme.typography.headlineMedium })
}

private enum class DeckCardCountLayout(val label: String) {
    COMBINED_PILL("Combined pill (current)"),
    PRODUCTION_ROW("Production row (name 2 lines, count+manage below)")
}

@Composable
private fun DeckTileProposalC(
    name: String,
    cardCount: Int,
    setsCount: Int,
    isPinned: Boolean,
    fontOption: DeckNameFontOption,
    countLayout: DeckCardCountLayout,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onManageSets: () -> Unit,
    onStudy: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val density = LocalDensity.current

    // Headline Medium is the preferred size; if the name would still be ellipsized at 3 lines in
    // Headline Medium, drop to Headline Small instead (which may still truncate — that's fine,
    // there's no smaller fallback). Only applies when the user picked Headline Medium in the
    // sheet — picking Headline Small still forces it unconditionally, same as before. Resets
    // whenever fontOption itself changes, so switching back to Headline Medium always retries it
    // rather than staying stuck on a previous downgrade.
    var useMediumIfItFits by remember(fontOption) { mutableStateOf(fontOption == DeckNameFontOption.HEADLINE_MEDIUM) }
    val renderMedium = fontOption == DeckNameFontOption.HEADLINE_MEDIUM && useMediumIfItFits
    val nameStyle = (if (renderMedium) DeckNameFontOption.HEADLINE_MEDIUM.style() else DeckNameFontOption.HEADLINE_SMALL.style())
        .copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)

    // Both layout options below share this exact same scaffold — name row (always 3 lines), small
    // gap, a controls row, reduced gap — so they come out the same total height BY CONSTRUCTION,
    // not by two separate formulas trying to land on the same number (which is what kept
    // producing mismatched heights before). Only what's rendered inside the controls row differs
    // between the two options.
    var nameHeightPx by remember { mutableFloatStateOf(0f) }
    fun onNameTextLayout(result: androidx.compose.ui.text.TextLayoutResult) {
        nameHeightPx = result.size.height.toFloat()
        if (renderMedium && result.hasVisualOverflow) {
            useMediumIfItFits = false
        }
    }
    // The real reference — "the card size we currently have using Headline Small" — is this
    // style's OWN 3-line height (2 * its line height, the already-verified-matching baseline),
    // not an assumption that the rendered style is small. Computed analytically from font
    // metrics (not measured) so it doesn't depend on which style is actually on screen, and it
    // correctly scales with the device's font-size/accessibility settings the same way real
    // rendering does.
    val smallBaselineHeightPx = with(density) {
        2f * DeckNameFontOption.HEADLINE_SMALL.style().lineHeight.toPx()
    }
    // How much taller the name block is right now than that Headline Small baseline — zero when
    // actually rendering Headline Small (3-line small height minus 2-line small height is exactly
    // one small line, which is what the gaps below were already tuned to cancel), and larger when
    // Headline Medium is in use, since its lines are taller.
    val extraVsSmallBaselineDp = with(density) { (nameHeightPx - smallBaselineHeightPx).toDp() }
    val basePaddingV = dimensions.paddingMedium.coerceAtLeast(dimensions.cornerRadiusMedium)
    // Each layout's own internal gap(s) below can absorb only so much extra height before
    // flooring at 0dp — Combined Pill's one gap starts with paddingLarge+spacingSmall of slack,
    // Production Row's only real slack is its smaller post-name gap (its main gap has none, even
    // at the Headline Small baseline). Headline Medium's taller lines can exceed either budget
    // (confirmed on-device: Combined Pill alone overshot by 16px with Headline Medium), so
    // whatever's left after each branch's own gap floors at 0 comes out of the card's own
    // top/bottom padding instead, split evenly — same technique, just no longer Production-Row-only.
    val branchSlack = when (countLayout) {
        DeckCardCountLayout.COMBINED_PILL -> dimensions.paddingLarge + dimensions.spacingSmall
        DeckCardCountLayout.PRODUCTION_ROW -> dimensions.spacingSmall
    }
    val remainingDeficit = (extraVsSmallBaselineDp - branchSlack).coerceAtLeast(0.dp)
    val paddingV = (basePaddingV - remainingDeficit / 2).coerceAtLeast(0.dp)

    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = dimensions.cardElevation, pressedElevation = 8.dp),
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = basePaddingV, vertical = paddingV)) {
            if (countLayout == DeckCardCountLayout.COMBINED_PILL) {
                // Pill sits beside the name in the SAME row, same spot production's Manage Sets
                // button uses — name gets weight(1f) so the pill has room, same as production's
                // name+chip Column vs Manage Sets TextButton split. Measured on-device: the
                // pill's own height (118px) is shorter than the 2-line name (156px), so this row's
                // height is governed by the name either way — putting the pill beside it instead
                // of below it does not add any extra card height.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        name,
                        style = nameStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        minLines = 3,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = dimensions.spacingSmall),
                        onTextLayout = ::onNameTextLayout
                    )
                    Surface(
                        onClick = onManageSets,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                size = 16.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    "$setsCount Sets",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    "$cardCount Cards",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(dimensions.spacingSmall))
            } else {
                Text(
                    name,
                    style = nameStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    minLines = 3,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    onTextLayout = ::onNameTextLayout
                )

                // Production Row's main gap below is already floored at 0dp (see its measurement
                // note), so there's no room left there to absorb the new 3rd line — this smaller
                // gap is the only slack left, so the line's extra height comes out of it instead.
                Spacer(Modifier.height((dimensions.spacingSmall - extraVsSmallBaselineDp).coerceAtLeast(0.dp)))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Same positions production's DeckListItem already uses for these two
                    // controls — card count chip on the left, Manage Sets on the right.
                    SuggestionChip(
                        onClick = { },
                        label = { Text("$cardCount Cards") },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = null
                    )
                    TextButton(onClick = onManageSets) {
                        net.ericclark.studiare.components.MaterialSymbol(
                            codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                            contentDescription = null,
                            size = 18.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("$setsCount Sets")
                    }
                }
            }

            // Both gaps below are set from real on-device uiautomator measurements against the
            // actual decksscreen DeckListItem (924x530px at this device's Comfortable density),
            // not from a formula guessed on paper — the previous "shrink by half the measured
            // name height" formula was checked against real bounds and was wrong for both cases.
            // Combined Pill measured 924x527 (needs the full gap plus a small top-up, since its
            // Row 1 has no separate card-count chip stacked under the name the way production
            // does — the pill already shows the count). Production Row's own content row (name +
            // chip+button row) already reaches ~924x615 with the full gap, which overshoots by
            // 85px — a 0dp gap there measured 924x615-85=924x~530, matching production almost
            // exactly (within ~9px).
            val gap = when (countLayout) {
                DeckCardCountLayout.COMBINED_PILL ->
                    (dimensions.paddingLarge + dimensions.spacingSmall - extraVsSmallBaselineDp).coerceAtLeast(0.dp)
                DeckCardCountLayout.PRODUCTION_ROW -> 0.dp
            }
            Spacer(Modifier.height(gap))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                // Un-gapped inner Row, same as production: the outer Row's spacedBy only
                // separates this icon cluster from the Study button, not the icons from each other.
                Row(verticalAlignment = Alignment.CenterVertically) {
                TooltipIconButton(description = getText(R.string.edit), onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TooltipIconButton(
                    description = if (isPinned) getText(R.string.unpin_deck) else getText(R.string.pin_deck),
                    onClick = onTogglePin
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TooltipIconButton(description = getText(R.string.delete), onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = getText(R.string.delete), tint = MaterialTheme.colorScheme.error)
                }
                }
                StudySplitButton(onStudyMain = onStudy, enabled = cardCount > 0)
            }
        }
    }
}

/**
 * [SetTileProposalC] is a deliberate FORK of [SetListItem] (DecksScreenItems.kt), not a shared
 * component or a wrapper around it — the real set tile is untouched by this experiment.
 *
 * Two changes versus production: (1) the card count moves from under the name to under the
 * overflow button on the far right, and (2) the set name is allowed to wrap to 2 lines instead
 * of being truncated to 1.
 *
 * The overflow trigger is a plain Icon with an explicit 24dp clickable/ripple box, NOT
 * TooltipIconButton/IconButton — Material3's IconButton enforces an internal minimum 48dp
 * interactive size no matter what size modifier you give it, which is what made a plain
 * Alignment.Top placement (and, before that, runtime pixel-offset math trying to compensate for
 * it) put the visible glyph well below the name's top instead of flush with it. With no hidden
 * minimum to correct for, Alignment.Top alone puts the glyph exactly where it's placed — no
 * measurement, no offset modifier, nothing to get subtly wrong. Trade-off: this loses the
 * tooltip-on-long-press and the full 48dp accessibility touch target TooltipIconButton gives for
 * free; worth revisiting before this ever reaches production code.
 */
@Composable
private fun SetTileProposalC(
    name: String,
    cardCount: Int,
    isPinned: Boolean,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onManageSets: () -> Unit,
    onStudy: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var showOverflow by remember { mutableStateOf(false) }
    val overflowInteractionSource = remember { MutableInteractionSource() }

    ElevatedCard(
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = dimensions.cardElevation, pressedElevation = 8.dp),
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.width(dimensions.setTileWidth)
    ) {
        Column(modifier = Modifier.padding(dimensions.paddingMedium.coerceAtLeast(dimensions.cornerRadiusMedium))) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        hyphens = Hyphens.Auto,
                        lineBreak = LineBreak.Paragraph
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = dimensions.spacingSmall)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Box {
                        // Deliberately NOT TooltipIconButton/IconButton here: Material3's
                        // IconButton enforces an internal minimum 48dp interactive size no
                        // matter what size you request (the same thing that made shrinking the
                        // touch target in production not work), so the glyph ends up centered in
                        // an invisible box well below where it's placed. A plain, explicitly-sized
                        // clickable box has no hidden minimum, so top-aligning it next to the name
                        // puts the glyph flush with the name's top with no measurement/offset math
                        // needed at all.
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = getText(R.string.options_more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = overflowInteractionSource,
                                    indication = ripple(bounded = false, radius = 20.dp),
                                    onClickLabel = getText(R.string.options_more)
                                ) { showOverflow = true }
                        )
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(
                                text = { Text(getText(R.string.edit)) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { showOverflow = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text(getText(if (isPinned) R.string.unpin_set else R.string.pin_set)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = if (isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                    )
                                },
                                onClick = { showOverflow = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showOverflow = false; onDelete() }
                            )
                            DropdownMenuItem(
                                text = { Text(getText(R.string.manage_sets)) },
                                leadingIcon = {
                                    net.ericclark.studiare.components.MaterialSymbol(
                                        codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                                        contentDescription = null,
                                        size = 24.dp
                                    )
                                },
                                onClick = { showOverflow = false; onManageSets() }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        pluralStringResource(R.plurals.cards_count_lowercase, cardCount, cardCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(dimensions.paddingLarge))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                StudySplitButton(onStudyMain = onStudy, enabled = cardCount > 0)
            }
        }
    }
}

// Shared across every experiment's BottomSheetScaffold: tall enough to peek a section label plus
// a couple of controls without covering most of the preview; capped so a fully-dragged-up sheet on
// a long options list still scrolls internally instead of pushing past the top of the screen.
private val PlaygroundSheetPeekHeight = 220.dp
private val PlaygroundSheetMaxHeight = 520.dp

/**
 * Lets the options sheet be dragged all the way down and out of sight (not just peeked/expanded) -
 * `skipHiddenState = false` on the sheet's own state is what allows that; this is just the way
 * back once it's hidden, since the drag handle itself is off-screen at that point.
 */
@Composable
private fun BoxScope.PlaygroundRevealSheetFab(sheetState: SheetState, scope: CoroutineScope) {
    AnimatedVisibility(
        visible = sheetState.currentValue == SheetValue.Hidden,
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        SmallFloatingActionButton(onClick = { scope.launch { sheetState.show() } }) {
            Icon(Icons.Default.Tune, contentDescription = "Show options")
        }
    }
}

/**
 * Mockup of the About section restyled after Android Settings' own "About phone" screen — plain
 * (non-collapsible) section labels, each group rendered as one continuous rounded card with its
 * rows stacked label-over-value and separated by hairline dividers, instead of the current
 * expand/collapse subsections with alternating-stripe rows. Preview-only: pulls real device/build
 * data so it reads like the actual screen, but isn't wired up as a replacement yet.
 */
@Composable
private fun AboutRedesignPlayground(viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current
    val context = LocalContext.current

    val versionNum = remember { BuildConfig.VERSION_NAME.split("-")[0] }
    val dateFormat = remember { SimpleDateFormat("MM/dd/yy, h:mm a", Locale.getDefault()) }
    val buildDateString = remember(viewModel.buildTime) { dateFormat.format(Date(viewModel.buildTime)) }
    val lastExportTimestamp by viewModel.lastExportTimestamp.collectAsState()
    val lastImportTimestamp by viewModel.lastImportTimestamp.collectAsState()
    val notAvailableText = getText(R.string.not_available)
    val formatTimestamp = { timestamp: Long ->
        if (timestamp == 0L) notAvailableText else dateFormat.format(Date(timestamp))
    }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = dimensions.paddingLarge)
    ) {
        Spacer(Modifier.height(dimensions.spacingSmall))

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
            )
        )

        Spacer(Modifier.height(dimensions.spacingLarge))

        InfoCardGroup(
            title = "Device",
            rows = listOf(
                "Model" to "${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL}",
                "Android" to "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
            )
        )

        Spacer(Modifier.height(dimensions.spacingLarge))

        InfoCardGroup(
            title = "Backup",
            rows = listOf(
                "Last Export" to formatTimestamp(lastExportTimestamp),
                "Last Import" to formatTimestamp(lastImportTimestamp)
            )
        )

        Spacer(Modifier.height(dimensions.spacingLarge))

        InfoCardGroup(title = "Libraries Included", rows = libraries)

        Spacer(Modifier.height(dimensions.paddingLarge))
    }
}

@Composable
private fun PlaygroundSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun PlaygroundLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private enum class PickChoosePreviewLayout(val label: String) { WIDE("Wide"), COMPACT("Compact") }

private fun sortedPickChooseCards(cards: List<Card>, sortMode: DeckSortMode): List<Card> = when (sortMode) {
    DeckSortMode.A_TO_Z -> cards.sortedBy { it.front.lowercase() }
    DeckSortMode.Z_TO_A -> cards.sortedByDescending { it.front.lowercase() }
    DeckSortMode.ONE_TO_FIVE -> cards.sortedWith(compareBy<Card> { it.difficulty.value }.thenBy { it.front.lowercase() })
    DeckSortMode.FIVE_TO_ONE -> cards.sortedWith(compareByDescending<Card> { it.difficulty.value }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_ADDED_OLD_TO_NEW -> cards.sortedWith(compareBy<Card> { it.createdAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_ADDED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<Card> { it.createdAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_MODIFIED_NEW_TO_OLD -> cards.sortedWith(compareByDescending<Card> { it.updatedAt }.thenBy { it.front.lowercase() })
    DeckSortMode.DATE_MODIFIED_OLD_TO_NEW -> cards.sortedWith(compareBy<Card> { it.updatedAt }.thenBy { it.front.lowercase() })
}

/**
 * Pick & Choose (Manual Set Creator) redesign: adds the same sort/filter vocabulary the deck
 * editors already use ([DeckSortMode] for ordering, [FloatingFilterOverlay] for text + tag +
 * difficulty + known/unknown filtering) to the Available/Selected word picker, replacing the
 * flag-color mockup with real tags ([TagChip]) since cards don't carry flags here. "Wide" vs
 * "Compact" is a manual toggle (not actual window-width detection) so both of
 * [ManualSetCreatorDialog]'s layout branches can be reviewed side by side on one device.
 */
@Composable
private fun PickAndChooseRedesignPlayground() {
    val dimensions = LocalStudiareDimensions.current

    val sampleTags = remember {
        listOf(
            TagDefinition(name = "Travel", color = "#42A5F5"),
            TagDefinition(name = "Nature", color = "#66BB6A"),
            TagDefinition(name = "Emotion", color = "#AB47BC"),
            TagDefinition(name = "Food", color = "#FFA726")
        )
    }
    val tagLookup = remember(sampleTags) { sampleTags.associateBy { it.name } }

    val sampleCards = remember {
        val base = System.currentTimeMillis()
        listOf(
            Card(front = "CENTRO", tags = listOf("Travel"), difficulty = DifficultySetting.TWO, createdAt = base + 1, updatedAt = base + 40),
            Card(front = "CHIAVE", tags = listOf("Travel"), difficulty = DifficultySetting.ONE, createdAt = base + 2, updatedAt = base + 10),
            Card(front = "CIELO", tags = listOf("Nature"), difficulty = DifficultySetting.ONE, createdAt = base + 3, updatedAt = base + 60),
            Card(front = "CORAGGIO", tags = listOf("Emotion"), difficulty = DifficultySetting.FOUR, createdAt = base + 4, updatedAt = base + 20),
            Card(front = "ELEMENTO", tags = listOf("Nature"), difficulty = DifficultySetting.THREE, createdAt = base + 5, updatedAt = base + 50),
            Card(front = "ESTATE", tags = listOf("Nature", "Travel"), difficulty = DifficultySetting.ONE, createdAt = base + 6, updatedAt = base + 15),
            Card(front = "FIDUCIA", tags = listOf("Emotion"), difficulty = DifficultySetting.FIVE, createdAt = base + 7, updatedAt = base + 70),
            Card(front = "FINE", tags = emptyList(), difficulty = DifficultySetting.TWO, createdAt = base + 8, updatedAt = base + 5),
            Card(front = "GENTE", tags = listOf("Emotion"), difficulty = DifficultySetting.THREE, createdAt = base + 9, updatedAt = base + 65),
            Card(front = "GIOIA", tags = listOf("Emotion"), difficulty = DifficultySetting.TWO, createdAt = base + 10, updatedAt = base + 25),
            Card(front = "LIBRO", tags = emptyList(), difficulty = DifficultySetting.ONE, createdAt = base + 11, updatedAt = base + 35),
            Card(front = "MARE", tags = listOf("Nature", "Travel"), difficulty = DifficultySetting.TWO, createdAt = base + 12, updatedAt = base + 45),
            Card(front = "NOTTE", tags = emptyList(), difficulty = DifficultySetting.THREE, createdAt = base + 13, updatedAt = base + 55),
            Card(front = "OCEANO", tags = listOf("Nature"), difficulty = DifficultySetting.FOUR, createdAt = base + 14, updatedAt = base + 30),
            Card(front = "PAROLA", tags = emptyList(), difficulty = DifficultySetting.TWO, createdAt = base + 15, updatedAt = base + 12),
            Card(front = "VIAGGIO", tags = listOf("Travel"), difficulty = DifficultySetting.FIVE, createdAt = base + 16, updatedAt = base + 75)
        )
    }

    var previewLayout by remember { mutableStateOf(PickChoosePreviewLayout.WIDE) }
    var setName by remember { mutableStateOf("Italian Vocab — Set 2") }
    var cardToPreview by remember { mutableStateOf<Card?>(null) }
    var sortMode by remember { mutableStateOf(DeckSortMode.A_TO_Z) }
    var filterOverlayVisible by remember { mutableStateOf(false) }
    var filterText by remember { mutableStateOf("") }
    val selectedTagNames = remember { mutableStateListOf<String>() }
    var selectedDifficulty by remember { mutableStateOf<Int?>(null) }
    val selectedKnownStates = remember { mutableStateListOf<Boolean>() }
    val selectedIds = remember { mutableStateListOf(sampleCards.last().id) }
    // Compact's split-view pane divider: how tall the Selected pane is, in px, dragged between
    // minPanePx and maxPanePx. The Available pane always gets whatever's left of the fixed total.
    val density = LocalDensity.current
    val totalListHeightDp = 440.dp
    val dividerHeightDp = 28.dp
    val minPanePx = with(density) { 70.dp.toPx() }
    val maxPanePx = with(density) { (totalListHeightDp - dividerHeightDp - 70.dp).toPx() }
    var selectedPanePx by remember { mutableFloatStateOf(with(density) { 170.dp.toPx() }.coerceIn(minPanePx, maxPanePx)) }

    fun matches(card: Card): Boolean {
        if (filterText.isNotBlank() && !card.front.contains(filterText, ignoreCase = true)) return false
        if (selectedTagNames.isNotEmpty() && card.tags.none { it in selectedTagNames }) return false
        if (selectedDifficulty != null && card.difficulty.value != selectedDifficulty) return false
        if (selectedKnownStates.isNotEmpty() && card.isKnown !in selectedKnownStates) return false
        return true
    }

    val matchingCards = sampleCards.filter(::matches)
    val available = sortedPickChooseCards(matchingCards.filter { it.id !in selectedIds }, sortMode)
    val selected = sortedPickChooseCards(sampleCards.filter { it.id in selectedIds && matches(it) }, sortMode)
    val activeFilterCount = selectedTagNames.size + (if (selectedDifficulty != null) 1 else 0) + selectedKnownStates.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(dimensions.paddingLarge),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
    ) {
        PlaygroundSectionLabel("Preview width")
        TypedChipRow(
            items = PickChoosePreviewLayout.entries,
            selected = previewLayout,
            labelFor = { it.label },
            onSelected = { previewLayout = it }
        )

        val frameModifier = if (previewLayout == PickChoosePreviewLayout.COMPACT) {
            Modifier.widthIn(max = 420.dp).align(Alignment.CenterHorizontally)
        } else {
            Modifier.fillMaxWidth()
        }

        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = frameModifier
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge), verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)) {
                Text("Pick & Choose", style = MaterialTheme.typography.headlineSmall)
                // Was a static subtitle — the redesign had no way to name/rename the set at all,
                // so this is now the same inline OutlinedTextField shape DeckEditorSettings uses
                // for Deck Name.
                OutlinedTextField(
                    value = setName,
                    onValueChange = { setName = it },
                    label = { Text("Set Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                )

                if (previewLayout == PickChoosePreviewLayout.WIDE) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        // One scrolling row, never wrapping — plain Row + horizontalScroll instead
                        // of StableWrapChipRows (which wraps onto new lines), since there's always
                        // enough width here to scroll rather than stack.
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            DeckSortMode.entries.forEach { option ->
                                SequencedSelectionChip(
                                    selected = option == sortMode,
                                    onClick = { sortMode = option },
                                    label = { Text(option.asString(), maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                            FilledTonalIconButton(onClick = { filterOverlayVisible = true }) {
                                Icon(Icons.Default.FilterList, contentDescription = getText(R.string.filter))
                            }
                        }
                    }
                } else {
                    // Compact: sort uses the same labeled ExposedDropdownMenuBox pattern the
                    // export dialog's format picker uses (single-pick, closes on selection);
                    // filter reverts to the same badged icon button + floating overlay wide
                    // uses, at the end of the same row.
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        PickChooseSortDropdown(
                            sortMode = sortMode,
                            onSortModeChange = { sortMode = it },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                            FilledTonalIconButton(onClick = { filterOverlayVisible = true }) {
                                Icon(Icons.Default.FilterList, contentDescription = getText(R.string.filter))
                            }
                        }
                    }
                }

                if (previewLayout == PickChoosePreviewLayout.WIDE) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)) {
                        PickChooseColumn(
                            title = "${getText(R.string.available)} (${available.size})",
                            cards = available,
                            tagLookup = tagLookup,
                            modifier = Modifier.weight(1f),
                            isSelected = false,
                            onToggle = { card -> selectedIds.add(card.id) },
                            onLongPress = { card -> cardToPreview = card }
                        )
                        PickChooseColumn(
                            title = "${getText(R.string.selected_label)} (${selected.size})",
                            cards = selected,
                            tagLookup = tagLookup,
                            modifier = Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            isSelected = true,
                            onToggle = { card -> selectedIds.remove(card.id) },
                            onLongPress = { card -> cardToPreview = card }
                        )
                    }
                } else {
                    // No tabs — both panes stay visible at once, split by a draggable divider
                    // instead of switching between them, so there's no single-list view to toggle.
                    val selectedPaneHeightDp = with(density) { selectedPanePx.toDp() }
                    val availablePaneHeightDp = totalListHeightDp - dividerHeightDp - selectedPaneHeightDp

                    PickChooseColumn(
                        title = "${getText(R.string.selected_label)} (${selected.size})",
                        cards = selected,
                        tagLookup = tagLookup,
                        listModifier = Modifier.fillMaxWidth().height(selectedPaneHeightDp),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        isSelected = true,
                        onToggle = { card -> selectedIds.remove(card.id) },
                        onLongPress = { card -> cardToPreview = card }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dividerHeightDp)
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    selectedPanePx = (selectedPanePx + delta).coerceIn(minPanePx, maxPanePx)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }

                    PickChooseColumn(
                        title = "${getText(R.string.available)} (${available.size})",
                        cards = available,
                        tagLookup = tagLookup,
                        listModifier = Modifier.fillMaxWidth().height(availablePaneHeightDp),
                        isSelected = false,
                        onToggle = { card -> selectedIds.add(card.id) },
                        onLongPress = { card -> cardToPreview = card }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {}) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(onClick = {}, enabled = selected.isNotEmpty()) { Text(getText(R.string.save_set)) }
                }
            }
        }
    }

    FloatingFilterOverlay(
        visible = filterOverlayVisible,
        filterText = filterText,
        onFilterTextChange = { filterText = it },
        onDismiss = { filterOverlayVisible = false },
        availableTags = sampleTags,
        selectedTags = selectedTagNames.toSet(),
        onToggleTag = { tag -> if (tag in selectedTagNames) selectedTagNames.remove(tag) else selectedTagNames.add(tag) },
        showQuickFilters = true,
        selectedDifficulty = selectedDifficulty,
        onDifficultySelected = { selectedDifficulty = it },
        selectedKnownStates = selectedKnownStates.toSet(),
        onToggleKnown = { known -> if (known in selectedKnownStates) selectedKnownStates.remove(known) else selectedKnownStates.add(known) }
    )

    // Same full-screen card viewer a long-press opens on a study-session card — reused as-is
    // here for a long-press on a Pick & Choose row, showing the card's front side + its notes.
    cardToPreview?.let { card ->
        FullScreenCardViewerDialog(
            text = card.frontRichText ?: card.front,
            isRichText = card.frontRichText != null,
            notes = card.frontNotes,
            tags = card.tags.mapNotNull { tagLookup[it] },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onDismiss = { cardToPreview = null }
        )
    }
}

/**
 * Compact layout's sort control — the exact labeled `ExposedDropdownMenuBox` +
 * `DropdownMenu` pattern [ExportDecksDialog]'s format picker uses (see
 * `exposed_dropdown_menu_pattern.md`): a single-pick field that closes the menu on selection,
 * with the selected row's tertiary-container "pill" + checkmark the same as that pattern.
 */
@Composable
private fun PickChooseSortDropdown(sortMode: DeckSortMode, onSortModeChange: (DeckSortMode) -> Unit, modifier: Modifier = Modifier) {
    val dimensions = LocalStudiareDimensions.current
    var menuExpanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = menuExpanded,
        onExpandedChange = { menuExpanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = sortMode.asString(),
            onValueChange = {},
            readOnly = true,
            label = { Text(getText(R.string.sort)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge,
            singleLine = true,
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            DeckSortMode.entries.forEach { option ->
                val isSelected = option == sortMode
                DropdownMenuItem(
                    text = { Text(option.asString()) },
                    onClick = { onSortModeChange(option); menuExpanded = false },
                    trailingIcon = if (isSelected) { { Icon(Icons.Filled.Check, contentDescription = null) } } else null,
                    colors = if (isSelected) {
                        MenuDefaults.itemColors(
                            textColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            trailingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    } else {
                        MenuDefaults.itemColors()
                    },
                    modifier = Modifier
                        .padding(horizontal = dimensions.spacingSmall)
                        .let {
                            if (isSelected) it.clip(RoundedCornerShape(dimensions.cornerRadiusMedium)).background(MaterialTheme.colorScheme.tertiaryContainer)
                            else it
                        }
                )
            }
        }
    }
}

// Matches SettingsComponents.kt's private InfoGroupCornerLarge/Small exactly, for the same
// "About phone"-style joined-card look: only the group's outer top/bottom edge gets the large
// radius, every other corner (including each row's own opposite edge) stays small.
private val PickChooseCardCornerLarge = 24.dp
private val PickChooseCardCornerSmall = 4.dp

@Composable
private fun PickChooseColumn(
    title: String?,
    cards: List<Card>,
    tagLookup: Map<String, TagDefinition>,
    modifier: Modifier = Modifier,
    // Defaults to the old wrap-with-a-cap behavior (wide/tabbed-compact callers); the
    // draggable-split compact layout instead passes an exact `.height(...)` here so each pane
    // occupies precisely its share of the divider-adjusted total.
    listModifier: Modifier = Modifier.heightIn(max = 360.dp),
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isSelected: Boolean,
    onToggle: (Card) -> Unit,
    onLongPress: (Card) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = modifier) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = dimensions.spacingSmall))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(listModifier)
                .verticalScroll(rememberScrollState()),
            // A 2dp gap instead of spacingSmall, same as InfoCardGroup, so the stack of cards
            // reads as one continuous rounded group rather than fully separate cards.
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (cards.isEmpty()) {
                Text(
                    "No words match the current search and filters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(dimensions.paddingSmall)
                )
            }
            cards.forEachIndexed { index, card ->
                val isFirst = index == 0
                val isLast = index == cards.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (isFirst) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    topEnd = if (isFirst) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    bottomStart = if (isLast) PickChooseCardCornerLarge else PickChooseCardCornerSmall,
                    bottomEnd = if (isLast) PickChooseCardCornerLarge else PickChooseCardCornerSmall
                )
                Card(
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                    // The whole card toggles add/remove now, not just its trailing button (the
                    // button stays only as a visual affordance of which way tapping will go), and
                    // a long-press opens the same full-screen card viewer study sessions use.
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onToggle(card) },
                        onLongClick = { onLongPress(card) }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Front text + tags share one scrollable row instead of stacking, so a
                        // long front/tag combination scrolls horizontally in place instead of
                        // wrapping or growing the card's height; the toggle button stays pinned
                        // outside this scrollable area.
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            Text(card.front, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            card.tags.forEach { tagName ->
                                val def = tagLookup[tagName]
                                TagChip(text = tagName, colorHex = def?.color ?: "#9E9E9E")
                            }
                        }
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        IconButton(onClick = { onToggle(card) }) {
                            Icon(
                                if (isSelected) Icons.Default.Remove else Icons.Default.Add,
                                contentDescription = getText(if (isSelected) R.string.card_remove else R.string.card_add)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sandbox for the Windows 11 Snap Layouts / ChromeOS Multitask-style column layout picker,
 * shown in Column 2's empty placeholder state (below the placeholder icon and text) with a plain
 * divider and no drag handle.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ColumnLayoutPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val dividerThickness = DividerDefaults.Thickness
        val minPaneWidth = 320.dp

        val snapStops = remember(screenWidth, dimensions.deckTileWidth, dimensions.spacingLarge, dimensions.paddingLarge) {
            val realStops = buildList {
                var k = 1
                while (true) {
                    val width = dimensions.deckTileWidth * k + dimensions.spacingLarge * (k - 1) + dimensions.paddingLarge * 2
                    if (screenWidth - dividerThickness - width < minPaneWidth) break
                    add(width)
                    k++
                }
            }
            if (realStops.size >= 2) {
                realStops
            } else {
                // Fallback stops for narrower windows so the picker remains interactive.
                val maxLeft = (screenWidth - dividerThickness - 140.dp).coerceAtLeast(140.dp)
                val minLeft = (screenWidth * 0.28f).coerceIn(120.dp, maxLeft)
                val midLeft = ((minLeft + maxLeft) / 2f).coerceIn(minLeft, maxLeft)
                listOf(minLeft, midLeft, maxLeft).distinct()
            }
        }

        // Fixed tile width matching real DecksScreen (cards never stretch/shrink across column counts).
        val mockTileWidth = minOf(
            dimensions.deckTileWidth,
            (snapStops.first() - dimensions.paddingLarge * 2).coerceAtLeast(100.dp)
        )

        var selectedStopIndex by remember(snapStops) { mutableIntStateOf(0) }
        val safeStopIndex = selectedStopIndex.coerceIn(0, snapStops.lastIndex)
        val targetColumn1Width = snapStops[safeStopIndex]

        val animatedColumn1Width by animateDpAsState(
            targetValue = targetColumn1Width,
            animationSpec = motionScheme.defaultSpatialSpec(),
            label = "playgroundColumn1Width"
        )
        val clampedColumn1Width = animatedColumn1Width.coerceIn(snapStops.first(), snapStops.last())

        val sampleDecks = remember {
            listOf(
                "Spanish Vocabulary" to "50 cards",
                "Feature Showcase" to "14 cards",
                "Irregular Verbs" to "32 cards",
                "Idioms & Phrases" to "28 cards",
                "Medical Terms" to "64 cards",
                "World Capitals" to "45 cards"
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Column 1: Mock deck tiles with fixed tile width
            val displayCols = (safeStopIndex + 1).coerceAtLeast(1)
            Box(
                modifier = Modifier
                    .width(clampedColumn1Width)
                    .fillMaxHeight()
                    .clipToBounds()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(dimensions.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                ) {
                    Text(
                        text = "Decks ($displayCols ${if (displayCols == 1) "col" else "cols"})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sampleDecks.chunked(displayCols).forEach { rowDecks ->
                        Row(horizontalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)) {
                            rowDecks.forEach { (title, subtitle) ->
                                Card(
                                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    modifier = Modifier.width(mockTileWidth).height(128.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(dimensions.paddingMedium),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                "Study",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Plain divider — no drag handle
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Column 2: Empty placeholder state with the Snap-Layouts-style column picker below it
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(dimensions.paddingLarge),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = getText(R.string.decks_column2_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(28.dp))
                    ColumnLayoutSnapPicker(
                        snapStops = snapStops,
                        screenWidth = screenWidth,
                        selectedStopIndex = safeStopIndex,
                        onSelectStop = { selectedStopIndex = it }
                    )
                }
            }
        }
    }
}

private data class MockHorizontalTreeNode(
    val id: String,
    val actionCount: Int = 4,
    val sessionCount: Int = 0,
    val children: List<MockHorizontalTreeNode> = emptyList()
)

private fun collectAllMockTreeIds(nodes: List<MockHorizontalTreeNode>): Set<String> = buildSet {
    fun visit(node: MockHorizontalTreeNode) {
        add(node.id)
        node.children.forEach(::visit)
    }
    nodes.forEach(::visit)
}

/**
 * Sandbox transforming the vertical accordion tree (`DrawerDeckHierarchyNode`) directly into a
 * left-to-right branching horizontal tree inside a 2D scrollable canvas (scrolling left/right as
 * branches expand deeper), using simplified blank cards and buttons.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalTreePlayground() {
    val dimensions = LocalStudiareDimensions.current
    val roots = remember {
        listOf(
            MockHorizontalTreeNode(
                id = "r1",
                actionCount = 4,
                sessionCount = 2,
                children = listOf(
                    MockHorizontalTreeNode(
                        id = "r1_s1",
                        actionCount = 4,
                        sessionCount = 1,
                        children = listOf(
                            MockHorizontalTreeNode(
                                id = "r1_s1_a",
                                actionCount = 4,
                                sessionCount = 2,
                                children = listOf(
                                    MockHorizontalTreeNode(id = "r1_s1_a_i", actionCount = 4, sessionCount = 1)
                                )
                            ),
                            MockHorizontalTreeNode(id = "r1_s1_b", actionCount = 4, sessionCount = 1)
                        )
                    ),
                    MockHorizontalTreeNode(id = "r1_s2", actionCount = 4, sessionCount = 2)
                )
            ),
            MockHorizontalTreeNode(
                id = "r2",
                actionCount = 4,
                sessionCount = 1,
                children = listOf(
                    MockHorizontalTreeNode(
                        id = "r2_s1",
                        actionCount = 4,
                        sessionCount = 1,
                        children = listOf(
                            MockHorizontalTreeNode(id = "r2_s1_a", actionCount = 4, sessionCount = 1)
                        )
                    )
                )
            ),
            MockHorizontalTreeNode(id = "r3", actionCount = 4, sessionCount = 2),
            MockHorizontalTreeNode(
                id = "r4",
                actionCount = 4,
                sessionCount = 0,
                children = listOf(
                    MockHorizontalTreeNode(id = "r4_s1", actionCount = 4, sessionCount = 1)
                )
            )
        )
    }
    val allIds = remember(roots) { collectAllMockTreeIds(roots) }
    val expandedIds = remember { mutableStateListOf("r1", "r1_s1") }
    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dimensions.paddingLarge, vertical = dimensions.paddingSmall),
            horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    expandedIds.clear()
                    expandedIds.addAll(allIds)
                },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Text(getText(R.string.expand))
            }
            OutlinedButton(
                onClick = { expandedIds.clear() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Text(getText(R.string.collapse))
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .horizontalScroll(horizontalScrollState)
                .verticalScroll(verticalScrollState)
                .padding(dimensions.paddingLarge)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                roots.forEach { root ->
                    MockHorizontalTreeBranchNode(
                        node = root,
                        expandedIds = expandedIds
                    )
                }
            }
        }
    }
}

private class BranchAnchorHolder {
    var anchorYs: List<Float> = emptyList()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MockHorizontalTreeBranchNode(
    node: MockHorizontalTreeNode,
    expandedIds: MutableList<String>
) {
    val dimensions = LocalStudiareDimensions.current
    val motionScheme = MaterialTheme.motionScheme
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val expanded = node.id in expandedIds
    val hasContent = node.actionCount > 0 || node.sessionCount > 0 || node.children.isNotEmpty()

    val nodeCardWidth = 180.dp
    val nodeCardHeight = 56.dp
    val actionRowHeight = 36.dp
    val sessionRowHeight = 44.dp

    Row(verticalAlignment = Alignment.Top) {
        ElevatedCard(
            onClick = {
                if (hasContent) {
                    if (expanded) expandedIds.remove(node.id) else expandedIds.add(node.id)
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.size(width = nodeCardWidth, height = nodeCardHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (hasContent) {
                    val rotation by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        label = "horizontalTreeChevron"
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = getText(if (expanded) R.string.collapse else R.string.expand),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && hasContent,
            enter = expandHorizontally(
                animationSpec = motionScheme.defaultSpatialSpec(),
                expandFrom = Alignment.Start
            ) + fadeIn(animationSpec = motionScheme.defaultEffectsSpec()),
            exit = shrinkHorizontally(
                animationSpec = motionScheme.defaultSpatialSpec(),
                shrinkTowards = Alignment.Start
            ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec())
        ) {
            val childAnchorOffsets = buildList {
                if (node.actionCount > 0) add(actionRowHeight / 2)
                if (node.sessionCount > 0) add(sessionRowHeight / 2)
                repeat(node.children.size) { add(nodeCardHeight / 2) }
            }
            HorizontalTreeBranchLayout(
                parentAnchorY = nodeCardHeight / 2,
                stemWidth = 18.dp,
                branchWidth = 18.dp,
                verticalSpacing = 8.dp,
                lineColor = outlineColor,
                childAnchorOffsets = childAnchorOffsets
            ) {
                if (node.actionCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(actionRowHeight)
                    ) {
                        repeat(node.actionCount) {
                            FilledTonalButton(
                                onClick = {},
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(width = 56.dp, height = actionRowHeight)
                            ) {}
                        }
                    }
                }

                if (node.sessionCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(sessionRowHeight)
                    ) {
                        repeat(node.sessionCount) {
                            ElevatedCard(
                                onClick = {},
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.size(width = 116.dp, height = sessionRowHeight)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                                    )
                                }
                            }
                        }
                    }
                }

                node.children.forEach { child ->
                    MockHorizontalTreeBranchNode(
                        node = child,
                        expandedIds = expandedIds
                    )
                }
            }
        }
    }
}

/**
 * Places child branches stacked vertically to the right of a parent node and draws a pixel-exact
 * horizontal stem, vertical spine, and horizontal branch ticks connecting the parent's center to
 * every child's anchor offset.
 */
@Composable
private fun HorizontalTreeBranchLayout(
    parentAnchorY: androidx.compose.ui.unit.Dp,
    stemWidth: androidx.compose.ui.unit.Dp,
    branchWidth: androidx.compose.ui.unit.Dp,
    verticalSpacing: androidx.compose.ui.unit.Dp,
    lineColor: Color,
    childAnchorOffsets: List<androidx.compose.ui.unit.Dp>,
    content: @Composable () -> Unit
) {
    val anchorHolder = remember { BranchAnchorHolder() }

    Layout(
        content = content,
        modifier = Modifier.drawBehind {
            val anchors = anchorHolder.anchorYs
            if (anchors.isEmpty()) return@drawBehind
            val strokePx = 2.dp.toPx()
            val stemX = stemWidth.toPx()
            val branchEndX = (stemWidth + branchWidth).toPx()
            val parentY = parentAnchorY.toPx()

            // Horizontal stem leaving parent card center
            drawLine(
                color = lineColor,
                start = Offset(0f, parentY),
                end = Offset(stemX, parentY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            // Vertical spine spanning from parent stem to all child anchors
            val spineTop = minOf(parentY, anchors.first())
            val spineBottom = maxOf(parentY, anchors.last())
            if (spineBottom > spineTop) {
                drawLine(
                    color = lineColor,
                    start = Offset(stemX, spineTop),
                    end = Offset(stemX, spineBottom),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            // Horizontal branch ticks into each child's vertical anchor
            anchors.forEach { ay ->
                drawLine(
                    color = lineColor,
                    start = Offset(stemX, ay),
                    end = Offset(branchEndX, ay),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }
    ) { measurables, constraints ->
        val stemPx = stemWidth.roundToPx()
        val branchPx = branchWidth.roundToPx()
        val spacingPx = verticalSpacing.roundToPx()
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }

        val childYs = IntArray(placeables.size)
        val anchors = ArrayList<Float>(placeables.size)
        var currentY = 0
        placeables.forEachIndexed { index, placeable ->
            childYs[index] = currentY
            val offsetPx = childAnchorOffsets.getOrElse(index) { 28.dp }.toPx()
            anchors.add(currentY + offsetPx)
            currentY += placeable.height
            if (index < placeables.lastIndex) currentY += spacingPx
        }
        anchorHolder.anchorYs = anchors

        val maxChildWidth = placeables.maxOfOrNull { it.width } ?: 0
        val totalWidth = stemPx + branchPx + maxChildWidth
        val totalHeight = maxOf(currentY, (parentAnchorY * 2).roundToPx())

        layout(totalWidth, totalHeight) {
            val childX = stemPx + branchPx
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(x = childX, y = childYs[index])
            }
        }
    }
}

private data class PlaygroundRichTip(
    val id: String,
    val title: String,
    val body: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RichTooltipsPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val allTips = remember {
        listOf(
            PlaygroundRichTip(
                id = "collections",
                title = "Switch Collections",
                body = "Tap the header to filter your decks by collection or manage custom collections."
            ),
            PlaygroundRichTip(
                id = "search",
                title = "Universal Search",
                body = "Find decks, sets, cards, settings, and guide topics from one place."
            ),
            PlaygroundRichTip(
                id = "options",
                title = "Layout & Sort Options",
                body = "Open the side panel to switch between Tiles and Tree views, adjust columns, or sort decks."
            ),
            PlaygroundRichTip(
                id = "fab",
                title = "Create or Import Decks",
                body = "Tap + to create a new deck, import from Anki, CSV, or JSON, or export backups."
            )
        )
    }

    var singleTipMode by remember { mutableStateOf(false) }
    val activeTips = if (singleTipMode) listOf(allTips.first()) else allTips
    var activeStepIndex by remember { mutableStateOf<Int?>(0) }
    var dismissedAll by remember { mutableStateOf(false) }
    var replayNonce by remember { mutableIntStateOf(0) }

    fun restart() {
        dismissedAll = false
        activeStepIndex = 0
        replayNonce++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dimensions.paddingLarge),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
    ) {
        // Playground controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilterChip(
                selected = !singleTipMode,
                onClick = {
                    singleTipMode = false
                    restart()
                },
                label = { Text("4-Step Sequence") },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            )
            FilterChip(
                selected = singleTipMode,
                onClick = {
                    singleTipMode = true
                    restart()
                },
                label = { Text("Single Tip") },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            )
            Spacer(Modifier.weight(1f))
            FilledTonalButton(
                onClick = { restart() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restart Tips")
            }
        }

        val statusText = when {
            dismissedAll -> "Status: Dismissed all (would turn off in-app tips)"
            activeStepIndex == null -> "Status: Completed"
            else -> "Status: Showing tip ${activeStepIndex!! + 1} of ${activeTips.size}"
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Mock Home-screen surface hosting the 4 anchored controls
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusLarge),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Mock top app bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            // Step 0: Collection switcher (centered)
                            Box(modifier = Modifier.align(Alignment.Center)) {
                                PlaygroundCoachTooltipAnchor(
                                    tip = activeTips.getOrNull(0),
                                    stepIndex = 0,
                                    totalSteps = activeTips.size,
                                    isActive = !dismissedAll && activeStepIndex == 0,
                                    replayNonce = replayNonce,
                                    positioning = TooltipAnchorPosition.Below,
                                    onPrevious = { activeStepIndex = ((activeStepIndex ?: 0) - 1).coerceAtLeast(0) },
                                    onNext = {
                                        val next = (activeStepIndex ?: 0) + 1
                                        activeStepIndex = if (next < activeTips.size) next else null
                                    },
                                    onDismissAll = {
                                        dismissedAll = true
                                        activeStepIndex = null
                                    }
                                ) { highlighted ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                                        border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "All Decks",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    }
                                }
                            }

                            // Steps 1 & 2: Search & Options buttons on trailing edge
                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PlaygroundCoachTooltipAnchor(
                                    tip = activeTips.getOrNull(1),
                                    stepIndex = 1,
                                    totalSteps = activeTips.size,
                                    isActive = !dismissedAll && activeStepIndex == 1,
                                    replayNonce = replayNonce,
                                    positioning = TooltipAnchorPosition.Below,
                                    onPrevious = { activeStepIndex = 0 },
                                    onNext = {
                                        val next = 2
                                        activeStepIndex = if (next < activeTips.size) next else null
                                    },
                                    onDismissAll = {
                                        dismissedAll = true
                                        activeStepIndex = null
                                    }
                                ) { highlighted ->
                                    Surface(
                                        shape = CircleShape,
                                        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                                        border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        IconButton(onClick = {}) {
                                            Icon(Icons.Default.Search, contentDescription = null)
                                        }
                                    }
                                }

                                PlaygroundCoachTooltipAnchor(
                                    tip = activeTips.getOrNull(2),
                                    stepIndex = 2,
                                    totalSteps = activeTips.size,
                                    isActive = !dismissedAll && activeStepIndex == 2,
                                    replayNonce = replayNonce,
                                    positioning = TooltipAnchorPosition.Below,
                                    onPrevious = { activeStepIndex = 1 },
                                    onNext = {
                                        val next = 3
                                        activeStepIndex = if (next < activeTips.size) next else null
                                    },
                                    onDismissAll = {
                                        dismissedAll = true
                                        activeStepIndex = null
                                    }
                                ) { highlighted ->
                                    Surface(
                                        shape = CircleShape,
                                        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                                        border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        IconButton(onClick = {}) {
                                            Icon(Icons.Default.Tune, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Neutral placeholder deck tiles
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(dimensions.paddingLarge),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(4) {
                            Surface(
                                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(104.dp)
                            ) {}
                        }
                    }
                }

                // Step 3: Add Deck FAB in bottom-right corner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(dimensions.paddingLarge)
                ) {
                    PlaygroundCoachTooltipAnchor(
                        tip = activeTips.getOrNull(3),
                        stepIndex = 3,
                        totalSteps = activeTips.size,
                        isActive = !dismissedAll && activeStepIndex == 3,
                        replayNonce = replayNonce,
                        positioning = TooltipAnchorPosition.Above,
                        onPrevious = { activeStepIndex = 2 },
                        onNext = { activeStepIndex = null },
                        onDismissAll = {
                            dismissedAll = true
                            activeStepIndex = null
                        }
                    ) { highlighted ->
                        Surface(
                            shape = RoundedCornerShape(dimensions.cornerRadiusLarge),
                            border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            color = Color.Transparent,
                            modifier = Modifier.padding(if (highlighted) 2.dp else 0.dp)
                        ) {
                            FloatingActionButton(
                                onClick = {},
                                shape = RoundedCornerShape(dimensions.cornerRadiusLarge)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaygroundCoachTooltipAnchor(
    tip: PlaygroundRichTip?,
    stepIndex: Int,
    totalSteps: Int,
    isActive: Boolean,
    replayNonce: Int,
    positioning: TooltipAnchorPosition,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismissAll: () -> Unit,
    content: @Composable (highlighted: Boolean) -> Unit
) {
    val tooltipState = rememberTooltipState(initialIsVisible = false, isPersistent = true)

    LaunchedEffect(isActive, replayNonce) {
        if (isActive && tip != null) {
            tooltipState.show()
        } else {
            tooltipState.dismiss()
        }
    }

    val showTooltip = isActive && tip != null
    val tooltipShape = TooltipDefaults.richTooltipContainerShape
    val tooltipColors = TooltipDefaults.richTooltipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        actionContentColor = MaterialTheme.colorScheme.primary
    )
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            positioning = positioning,
            spacingBetweenTooltipAndAnchor = 8.dp
        ),
        tooltip = {
            if (tip != null) {
                RichTooltip(
                    modifier = Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = tooltipShape
                    ),
                    caretShape = TooltipDefaults.caretShape(),
                    shape = tooltipShape,
                    colors = tooltipColors,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tip.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (totalSteps > 1) {
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "${stepIndex + 1} of $totalSteps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    action = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    tooltipState.dismiss()
                                    onDismissAll()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Dismiss all")
                            }
                            Spacer(Modifier.weight(1f))
                            if (totalSteps > 1) {
                                TextButton(
                                    onClick = onPrevious,
                                    enabled = stepIndex > 0,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Previous")
                                }
                                TextButton(
                                    onClick = {
                                        if (stepIndex == totalSteps - 1) tooltipState.dismiss()
                                        onNext()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(if (stepIndex == totalSteps - 1) "Done" else "Next")
                                }
                            } else {
                                TextButton(
                                    onClick = {
                                        tooltipState.dismiss()
                                        onNext()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Got it")
                                }
                            }
                        }
                    }
                ) {
                    Text(text = tip.body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        state = tooltipState,
        enableUserInput = false
    ) {
        content(showTooltip && tooltipState.isVisible)
    }
}

private data class MockTreeSession(
    val id: String,
    val customName: String?,
    val modeLabel: String,
    val categoryLabel: String,
    val categoryIcon: ImageVector,
    val timeAgo: String,
    val progressText: String,
    val progress: Float,
    val isPinned: Boolean
)

private enum class UnnamedSubtitleStyle(val label: String) {
    CATEGORY_AND_TIME("Category · Time"),
    PROGRESS_AND_TIME("Progress · Time"),
    TIME_ONLY("Time only")
}

@Composable
private fun TreeSessionChipsPlayground() {
    val dimensions = LocalStudiareDimensions.current
    var showOverflowButton by remember { mutableStateOf(true) }
    var showPinIcons by remember { mutableStateOf(true) }
    var unnamedStyle by remember { mutableStateOf(UnnamedSubtitleStyle.CATEGORY_AND_TIME) }

    val samples = remember {
        listOf(
            MockTreeSession(
                id = "s1",
                customName = null,
                modeLabel = "Flashcard",
                categoryLabel = "Learn",
                categoryIcon = Icons.Default.School,
                timeAgo = "11d",
                progressText = "12/50",
                progress = 0.24f,
                isPinned = false
            ),
            MockTreeSession(
                id = "s2",
                customName = "Hard Verbs",
                modeLabel = "Flashcard",
                categoryLabel = "Practice",
                categoryIcon = Icons.AutoMirrored.Filled.MenuBook,
                timeAgo = "2h",
                progressText = "18/30",
                progress = 0.60f,
                isPinned = true
            ),
            MockTreeSession(
                id = "s3",
                customName = null,
                modeLabel = "Crossword",
                categoryLabel = "Games",
                categoryIcon = Icons.Default.SportsEsports,
                timeAgo = "1d",
                progressText = "8/20",
                progress = 0.40f,
                isPinned = true
            ),
            MockTreeSession(
                id = "s4",
                customName = "Chapter 4 Irregular Preterite Review",
                modeLabel = "Multiple Choice",
                categoryLabel = "Quiz",
                categoryIcon = Icons.Default.Quiz,
                timeAgo = "5m",
                progressText = "17/20",
                progress = 0.85f,
                isPinned = false
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(dimensions.paddingLarge),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
    ) {
        // Controls card
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(dimensions.paddingMedium),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
            ) {
                Text(
                    "Tree Session Tile Options",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show ⋮ overflow icon (touch menu)", style = MaterialTheme.typography.bodyMedium)
                    StudiareSwitch(checked = showOverflowButton, onCheckedChange = { showOverflowButton = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show inline pin icon", style = MaterialTheme.typography.bodyMedium)
                    StudiareSwitch(checked = showPinIcons, onCheckedChange = { showPinIcons = it })
                }
                Text(
                    "Option 1 unnamed subtitle:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ConnectedButtonGroup(
                    items = UnnamedSubtitleStyle.entries,
                    selected = unnamedStyle,
                    onSelected = { unnamedStyle = it },
                    labelFor = { it.label },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Option 1 preview in realistic tree context
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingMedium),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        "Option 1 — Compact 2-Line Tile",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Renamed: custom name on line 1, Mode · time on line 2. Unnamed: Mode on line 1 so every tile shares one height.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MockTreeActionPreviewRow()
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(samples, key = { "opt1-${it.id}" }) { session ->
                        MockTreeSessionTileOption1(
                            session = session,
                            showOverflowButton = showOverflowButton,
                            showPin = showPinIcons && session.isPinned,
                            unnamedStyle = unnamedStyle
                        )
                    }
                }
            }
        }

        // Option 2 preview in realistic tree context
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = dimensions.paddingMedium),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        "Option 2 — Single-Line Inline",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Same single-line pill height as before; renamed sessions show Custom Name · Mode · time inline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MockTreeActionPreviewRow()
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(samples, key = { "opt2-${it.id}" }) { session ->
                        MockTreeSessionTileOption2(
                            session = session,
                            showOverflowButton = showOverflowButton,
                            showPin = showPinIcons && session.isPinned
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MockTreeActionPreviewRow() {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        ReversedActionButton(Icons.Default.Edit, getText(R.string.edit)) {}
        StudySplitButton(
            onStudyMain = {},
            onResumeSession = {},
            onRestartSession = {},
            onCreateSession = null
        )
        ReversedActionButton(Icons.Default.Add, getText(R.string.new_study_session)) {}
    }
}

@Composable
private fun MockTreeSessionOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Details") }, leadingIcon = { Icon(Icons.Default.Info, null) }, onClick = onDismiss)
        DropdownMenuItem(text = { Text("Copy") }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = onDismiss)
        DropdownMenuItem(text = { Text("Restart") }, leadingIcon = { Icon(Icons.Default.Refresh, null) }, onClick = onDismiss)
        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = onDismiss)
        DropdownMenuItem(text = { Text("Pin") }, leadingIcon = { Icon(Icons.Default.PushPin, null) }, onClick = onDismiss)
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDismiss
        )
    }
}

@Composable
private fun MockTreeSessionTileOption1(
    session: MockTreeSession,
    showOverflowButton: Boolean,
    showPin: Boolean,
    unnamedStyle: UnnamedSubtitleStyle
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hasCustomName = !session.customName.isNullOrBlank()
    val titleText = if (hasCustomName) session.customName!! else session.modeLabel
    val subtitleText = if (hasCustomName) {
        "${session.modeLabel} · ${session.timeAgo}"
    } else {
        when (unnamedStyle) {
            UnnamedSubtitleStyle.CATEGORY_AND_TIME -> "${session.categoryLabel} · ${session.timeAgo}"
            UnnamedSubtitleStyle.PROGRESS_AND_TIME -> "${session.progressText} · ${session.timeAgo}"
            UnnamedSubtitleStyle.TIME_ONLY -> session.timeAgo
        }
    }

    Box {
        ElevatedCard(
            onClick = {},
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.widthIn(min = 160.dp, max = 276.dp)
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                Row(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = if (showOverflowButton) 0.dp else 12.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        session.categoryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (showPin) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (showOverflowButton) {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = getText(R.string.options_more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(session.progress)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        MockTreeSessionOverflowMenu(expanded = menuExpanded, onDismiss = { menuExpanded = false })
    }
}

@Composable
private fun MockTreeSessionTileOption2(
    session: MockTreeSession,
    showOverflowButton: Boolean,
    showPin: Boolean
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hasCustomName = !session.customName.isNullOrBlank()

    Box {
        ElevatedCard(
            onClick = {},
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                Row(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = if (showOverflowButton) 4.dp else 12.dp,
                        top = 8.dp,
                        bottom = 8.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        session.categoryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    if (hasCustomName) {
                        Text(
                            text = session.customName!!,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = " · ${session.modeLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Text(
                            text = session.modeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = session.timeAgo,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (showPin) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (showOverflowButton) {
                        Spacer(Modifier.width(2.dp))
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = getText(R.string.options_more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(session.progress)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        MockTreeSessionOverflowMenu(expanded = menuExpanded, onDismiss = { menuExpanded = false })
    }
}

// =================================================================================================
// Experiment: Card-Level Keyboard Navigation + Single-Key Actions + Dynamic Alt Hint Badges
// =================================================================================================

private data class MockKbSet(
    val id: String,
    val name: String,
    val cardCount: Int,
    val isPinned: Boolean = false
)

private data class MockKbDeck(
    val id: String,
    val name: String,
    val cardCount: Int,
    val isPinned: Boolean = false,
    val sets: List<MockKbSet> = emptyList()
)

private enum class NumberKeyBehavior(val label: String) {
    FOCUS_DECK("1-9: Focus Deck"),
    DIRECT_STUDY("1-9: Study Immediately")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun KeyboardNavPlayground() {
    val dimensions = LocalStudiareDimensions.current
    val focusRequester = remember { FocusRequester() }
    val gridListState = rememberLazyListState()
    val setListStates = remember { mutableMapOf<String, androidx.compose.foundation.lazy.LazyListState>() }

    var decks by remember {
        mutableStateOf(
            listOf(
                MockKbDeck(
                    id = "d1",
                    name = "Nouns",
                    cardCount = 487,
                    isPinned = true,
                    sets = (1..6).map { MockKbSet("d1-s$it", "Set $it", 50, isPinned = it == 1) }
                ),
                MockKbDeck(
                    id = "d2",
                    name = "Studiare Feature Showcase",
                    cardCount = 14,
                    isPinned = true,
                    sets = listOf(
                        MockKbSet("d2-s1", "Idioms & Expressions", 6),
                        MockKbSet("d2-s2", "Formatting Samples", 8)
                    )
                ),
                MockKbDeck(
                    id = "d3",
                    name = "Adjectives",
                    cardCount = 198,
                    sets = (1..4).map { MockKbSet("d3-s$it", "Set $it", 49) }
                ),
                MockKbDeck(
                    id = "d4",
                    name = "Mexican States",
                    cardCount = 32,
                    sets = emptyList()
                ),
                MockKbDeck(
                    id = "d5",
                    name = "Other",
                    cardCount = 130,
                    sets = (1..3).map { MockKbSet("d5-s$it", "Chapter $it", 40) }
                ),
                MockKbDeck(
                    id = "d6",
                    name = "Verbs",
                    cardCount = 304,
                    sets = (1..5).map { MockKbSet("d6-s$it", "Conjugations $it", 60) }
                )
            )
        )
    }

    var showSetsUnderDecks by remember { mutableStateOf(true) }
    var numberKeyBehavior by remember { mutableStateOf(NumberKeyBehavior.FOCUS_DECK) }
    var focusedDeckIndex by remember { mutableIntStateOf(0) }
    var focusedSetIndex by remember { mutableStateOf<Int?>(null) }
    val lastSetIndexByDeck = remember { mutableMapOf<String, Int>() }
    val selectedIds = remember { mutableStateListOf<String>() }
    var openMenuKey by remember { mutableStateOf<String?>(null) }
    var lastActionText by remember { mutableStateOf("Use Arrows to move card-to-card, single keys to act, or hold Alt for badges") }
    var gridColumns by remember { mutableIntStateOf(2) }

    fun recordAction(msg: String) {
        lastActionText = msg
    }

    fun toggleSelect(id: String) {
        if (id in selectedIds) selectedIds.remove(id) else selectedIds.add(id)
    }

    fun togglePinDeck(deckId: String) {
        decks = decks.map { d ->
            if (d.id == deckId) {
                val next = !d.isPinned
                recordAction(if (next) "Pinned \"${d.name}\"" else "Unpinned \"${d.name}\"")
                d.copy(isPinned = next)
            } else d
        }
    }

    fun togglePinSet(deckId: String, setId: String) {
        decks = decks.map { d ->
            if (d.id == deckId) {
                d.copy(
                    sets = d.sets.map { s ->
                        if (s.id == setId) {
                            val next = !s.isPinned
                            recordAction(if (next) "Pinned \"${d.name} → ${s.name}\"" else "Unpinned \"${d.name} → ${s.name}\"")
                            s.copy(isPinned = next)
                        } else s
                    }
                )
            } else d
        }
    }

    // Clear sub-set focus if sets are toggled off.
    LaunchedEffect(showSetsUnderDecks) {
        if (!showSetsUnderDecks) focusedSetIndex = null
    }

    // Auto-scroll vertical grid & horizontal set carousel to keep focused target in view.
    LaunchedEffect(focusedDeckIndex, focusedSetIndex, gridColumns) {
        val rowIndex = (focusedDeckIndex / gridColumns.coerceAtLeast(1)).coerceAtLeast(0)
        gridListState.animateScrollToItem(rowIndex)
        val deck = decks.getOrNull(focusedDeckIndex)
        val sIdx = focusedSetIndex
        if (deck != null && sIdx != null) {
            setListStates[deck.id]?.animateScrollToItem(sIdx)
        }
    }

    fun focusDeck(index: Int, enterSets: Boolean = false) {
        if (decks.isEmpty()) return
        val clamped = index.coerceIn(0, decks.lastIndex)
        focusedDeckIndex = clamped
        val deck = decks[clamped]
        focusedSetIndex = if (enterSets && showSetsUnderDecks && deck.sets.isNotEmpty()) {
            (lastSetIndexByDeck[deck.id] ?: 0).coerceIn(0, deck.sets.lastIndex)
        } else {
            null
        }
    }

    val focusedDeck = decks.getOrNull(focusedDeckIndex)
    val focusedSet = focusedDeck?.let { d -> focusedSetIndex?.let { d.sets.getOrNull(it) } }

    fun triggerStudyCurrent() {
        val d = focusedDeck ?: return
        if (focusedSet != null) {
            recordAction("Study Set: ${d.name} → ${focusedSet.name}")
        } else {
            recordAction("Study Deck: ${d.name}")
        }
    }

    fun triggerManageSetsCurrent() {
        val d = focusedDeck ?: return
        if (focusedSet != null) {
            recordAction("Manage Sub-Sets of: ${d.name} → ${focusedSet.name}")
        } else {
            recordAction("Manage Sets: ${d.name} (${d.sets.size} sets)")
        }
    }

    fun triggerEditCurrent() {
        val d = focusedDeck ?: return
        if (focusedSet != null) {
            recordAction("Edit Set: ${d.name} → ${focusedSet.name}")
        } else {
            recordAction("Edit Deck: ${d.name}")
        }
    }

    fun triggerPinCurrent() {
        val d = focusedDeck ?: return
        if (focusedSet != null) togglePinSet(d.id, focusedSet.id)
        else togglePinDeck(d.id)
    }

    fun triggerDeleteCurrent() {
        val d = focusedDeck ?: return
        if (focusedSet != null) {
            recordAction("Delete confirmation for Set: ${d.name} → ${focusedSet.name}")
        } else {
            recordAction("Delete confirmation for Deck: ${d.name}")
        }
    }

    fun triggerMenuCurrent() {
        val d = focusedDeck ?: return
        openMenuKey = if (focusedSet != null) {
            recordAction("Opened overflow menu: ${d.name} → ${focusedSet.name}")
            "set-${focusedSet.id}"
        } else {
            recordAction("Opened Study split menu: ${d.name}")
            "deck-${d.id}"
        }
    }

    fun triggerSelectCurrent() {
        val d = focusedDeck ?: return
        val id = focusedSet?.id ?: d.id
        val label = if (focusedSet != null) "${d.name} → ${focusedSet.name}" else d.name
        toggleSelect(id)
        recordAction(if (id in selectedIds) "Selected: $label (${selectedIds.size} selected)" else "Deselected: $label")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .autoFocusable(focusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.Escape -> {
                        when {
                            openMenuKey != null -> {
                                openMenuKey = null
                                recordAction("Closed menu")
                                true
                            }
                            selectedIds.isNotEmpty() -> {
                                selectedIds.clear()
                                recordAction("Cleared selection")
                                true
                            }
                            focusedSetIndex != null -> {
                                focusedSetIndex = null
                                recordAction("Stepped up to ${focusedDeck?.name.orEmpty()}")
                                true
                            }
                            else -> false
                        }
                    }
                    Key.DirectionRight -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        val d = focusedDeck ?: return@onPreviewKeyEvent false
                        val sIdx = focusedSetIndex
                        if (sIdx != null) {
                            if (sIdx < d.sets.lastIndex) {
                                focusedSetIndex = sIdx + 1
                                lastSetIndexByDeck[d.id] = sIdx + 1
                            }
                        } else if (focusedDeckIndex < decks.lastIndex) {
                            focusDeck(focusedDeckIndex + 1)
                        }
                        true
                    }
                    Key.DirectionLeft -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        val d = focusedDeck ?: return@onPreviewKeyEvent false
                        val sIdx = focusedSetIndex
                        if (sIdx != null) {
                            if (sIdx > 0) {
                                focusedSetIndex = sIdx - 1
                                lastSetIndexByDeck[d.id] = sIdx - 1
                            }
                        } else if (focusedDeckIndex > 0) {
                            focusDeck(focusedDeckIndex - 1)
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        val d = focusedDeck ?: return@onPreviewKeyEvent false
                        if (focusedSetIndex == null && showSetsUnderDecks && d.sets.isNotEmpty()) {
                            // Step from deck card into its inline sub-set carousel
                            val targetSet = (lastSetIndexByDeck[d.id] ?: 0).coerceIn(0, d.sets.lastIndex)
                            focusedSetIndex = targetSet
                        } else {
                            // Move to the deck card directly below in the next grid row
                            val nextRowDeck = focusedDeckIndex + gridColumns
                            if (nextRowDeck <= decks.lastIndex) {
                                focusDeck(nextRowDeck)
                            }
                        }
                        true
                    }
                    Key.DirectionUp -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        if (focusedSetIndex != null) {
                            // Step back up from sub-set carousel to its parent deck card
                            focusedSetIndex = null
                        } else {
                            val prevRowDeck = focusedDeckIndex - gridColumns
                            if (prevRowDeck >= 0) {
                                // Landing from below: enter that deck's sets if visible, else deck card
                                focusDeck(prevRowDeck, enterSets = showSetsUnderDecks && decks[prevRowDeck].sets.isNotEmpty())
                            }
                        }
                        true
                    }
                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerStudyCurrent()
                        true
                    }
                    Key.S -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerManageSetsCurrent()
                        true
                    }
                    Key.E -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerEditCurrent()
                        true
                    }
                    Key.P -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerPinCurrent()
                        true
                    }
                    Key.D, Key.Delete -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerDeleteCurrent()
                        true
                    }
                    Key.M -> {
                        triggerMenuCurrent()
                        true
                    }
                    Key.X -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        triggerSelectCurrent()
                        true
                    }
                    Key.One, Key.NumPad1,
                    Key.Two, Key.NumPad2,
                    Key.Three, Key.NumPad3,
                    Key.Four, Key.NumPad4,
                    Key.Five, Key.NumPad5,
                    Key.Six, Key.NumPad6,
                    Key.Seven, Key.NumPad7,
                    Key.Eight, Key.NumPad8,
                    Key.Nine, Key.NumPad9 -> {
                        if (openMenuKey != null) return@onPreviewKeyEvent false
                        val idx = when (event.key) {
                            Key.One, Key.NumPad1 -> 0
                            Key.Two, Key.NumPad2 -> 1
                            Key.Three, Key.NumPad3 -> 2
                            Key.Four, Key.NumPad4 -> 3
                            Key.Five, Key.NumPad5 -> 4
                            Key.Six, Key.NumPad6 -> 5
                            Key.Seven, Key.NumPad7 -> 6
                            Key.Eight, Key.NumPad8 -> 7
                            else -> 8
                        }
                        if (idx in decks.indices) {
                            focusDeck(idx)
                            if (numberKeyBehavior == NumberKeyBehavior.DIRECT_STUDY) {
                                recordAction("1-9 Direct Study: ${decks[idx].name}")
                            } else {
                                recordAction("Focused Deck #${idx + 1}: ${decks[idx].name} — press E / P / D / S / Enter / Down")
                            }
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        // Controls strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = dimensions.paddingLarge, vertical = dimensions.paddingSmall),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sets under decks", style = MaterialTheme.typography.labelLarge)
                    StudiareSwitch(checked = showSetsUnderDecks, onCheckedChange = { showSetsUnderDecks = it })
                }
                ConnectedButtonGroup(
                    items = NumberKeyBehavior.entries,
                    selected = numberKeyBehavior,
                    onSelected = { numberKeyBehavior = it },
                    labelFor = { it.label }
                )
                if (selectedIds.isNotEmpty()) {
                    AssistChip(
                        onClick = { selectedIds.clear(); recordAction("Cleared selection") },
                        label = { Text("${selectedIds.size} selected (Esc to clear)") }
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Responsive Tiles Grid
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val cols = computeColumns(maxWidth, dimensions.deckTileWidth).coerceIn(1, 3)
            SideEffect { gridColumns = cols }
            val chunkedRows = remember(decks, cols) {
                decks.withIndex().chunked(cols)
            }

            LazyColumn(
                state = gridListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(dimensions.paddingLarge),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)
            ) {
                itemsIndexed(chunkedRows, key = { idx, _ -> "kb-row-$idx" }) { _, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                    ) {
                        rowItems.forEach { (deckIdx, deck) ->
                            val isDeckCardFocused = focusedDeckIndex == deckIdx && focusedSetIndex == null
                            val isDeckSelected = deck.id in selectedIds
                            val deckMenuOpen = openMenuKey == "deck-${deck.id}"
                            val deckKeyList = listOf(
                                Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
                                Key.Six, Key.Seven, Key.Eight, Key.Nine
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                // Main Deck Tile
                                SelectableTileOverlay(
                                    selected = isDeckSelected,
                                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                ) {
                                    ElevatedCard(
                                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                        colors = CardDefaults.elevatedCardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .let {
                                                if (deckIdx in deckKeyList.indices) {
                                                    it.withShortcut(deckKeyList[deckIdx], "${deckIdx + 1}") {
                                                        focusDeck(deckIdx)
                                                        if (numberKeyBehavior == NumberKeyBehavior.DIRECT_STUDY) {
                                                            recordAction("Study Deck: ${deck.name}")
                                                        } else {
                                                            recordAction("Focused Deck #${deckIdx + 1}: ${deck.name}")
                                                        }
                                                    }
                                                } else it
                                            }
                                            .border(
                                                width = if (isDeckCardFocused) 3.dp else 0.dp,
                                                color = if (isDeckCardFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                            )
                                            .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                                            .clickable {
                                                focusDeck(deckIdx)
                                                recordAction("Focused Deck: ${deck.name}")
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(dimensions.paddingMedium)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = deck.name,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                // Manage Sets pill
                                                Surface(
                                                    onClick = {
                                                        focusDeck(deckIdx)
                                                        recordAction("Manage Sets: ${deck.name} (${deck.sets.size} sets)")
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = if (isDeckCardFocused) {
                                                        Modifier.withShortcut(Key.S, "S") { triggerManageSetsCurrent() }
                                                    } else Modifier
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        net.ericclark.studiare.components.MaterialSymbol(
                                                            codepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            size = 16.dp
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Column {
                                                            Text(
                                                                "${deck.sets.size} Sets",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                                            )
                                                            Text(
                                                                "${deck.cardCount} Cards",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.height(16.dp))

                                            // Action bar: Edit, Pin, Delete, Study Split
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    IconButton(
                                                        onClick = { focusDeck(deckIdx); recordAction("Edit Deck: ${deck.name}") },
                                                        modifier = if (isDeckCardFocused) {
                                                            Modifier.withShortcut(Key.E, "E") { triggerEditCurrent() }
                                                        } else Modifier
                                                    ) {
                                                        Icon(Icons.Default.Edit, contentDescription = getText(R.string.edit))
                                                    }
                                                    IconButton(
                                                        onClick = { focusDeck(deckIdx); togglePinDeck(deck.id) },
                                                        modifier = if (isDeckCardFocused) {
                                                            Modifier.withShortcut(Key.P, "P") { triggerPinCurrent() }
                                                        } else Modifier
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.PushPin,
                                                            contentDescription = getText(R.string.pin),
                                                            tint = if (deck.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { focusDeck(deckIdx); recordAction("Delete Deck: ${deck.name}") },
                                                        modifier = if (isDeckCardFocused) {
                                                            Modifier.withShortcut(Key.D, "D") { triggerDeleteCurrent() }
                                                        } else Modifier
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = getText(R.string.delete),
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }

                                                Box {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Button(
                                                            onClick = { focusDeck(deckIdx); recordAction("Study Deck: ${deck.name}") },
                                                            shape = RoundedCornerShape(
                                                                topStart = dimensions.cornerRadiusButton,
                                                                bottomStart = dimensions.cornerRadiusButton,
                                                                topEnd = 4.dp,
                                                                bottomEnd = 4.dp
                                                            ),
                                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                            modifier = if (isDeckCardFocused) {
                                                                Modifier.withShortcut(Key.Enter, "↵") { triggerStudyCurrent() }
                                                            } else Modifier
                                                        ) {
                                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(getText(R.string.study), fontWeight = FontWeight.Bold)
                                                        }
                                                        Spacer(Modifier.width(2.dp))
                                                        FilledTonalIconButton(
                                                            onClick = {
                                                                focusDeck(deckIdx)
                                                                openMenuKey = if (deckMenuOpen) null else "deck-${deck.id}"
                                                            },
                                                            shape = RoundedCornerShape(
                                                                topStart = 4.dp,
                                                                bottomStart = 4.dp,
                                                                topEnd = dimensions.cornerRadiusButton,
                                                                bottomEnd = dimensions.cornerRadiusButton
                                                            ),
                                                            modifier = (if (isDeckCardFocused) {
                                                                Modifier.withShortcut(Key.M, "M") { triggerMenuCurrent() }
                                                            } else Modifier).size(40.dp)
                                                        ) {
                                                            Icon(Icons.Default.ArrowDropDown, contentDescription = getText(R.string.options_more))
                                                        }
                                                    }
                                                    DropdownMenu(
                                                        expanded = deckMenuOpen,
                                                        onDismissRequest = { openMenuKey = null }
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text(getText(R.string.resume_last_session)) },
                                                            leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                                                            onClick = { openMenuKey = null; recordAction("Resume Last Session: ${deck.name}") }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text(getText(R.string.restart_last_session)) },
                                                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                                            onClick = { openMenuKey = null; recordAction("Restart Last Session: ${deck.name}") }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text(getText(R.string.create_session_label)) },
                                                            leadingIcon = { Icon(Icons.Default.Add, null) },
                                                            onClick = { openMenuKey = null; recordAction("Create Session: ${deck.name}") }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Inline Sub-Set Mini-Tiles Carousel
                                if (showSetsUnderDecks && deck.sets.isNotEmpty()) {
                                    val setRowState = setListStates.getOrPut(deck.id) { androidx.compose.foundation.lazy.LazyListState() }
                                    Spacer(Modifier.height(8.dp))
                                    LazyRow(
                                        state = setRowState,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        itemsIndexed(deck.sets, key = { _, s -> s.id }) { setIdx, set ->
                                            val isSetFocused = focusedDeckIndex == deckIdx && focusedSetIndex == setIdx
                                            val isSetSelected = set.id in selectedIds
                                            val setMenuOpen = openMenuKey == "set-${set.id}"

                                            SelectableTileOverlay(
                                                selected = isSetSelected,
                                                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                            ) {
                                                Card(
                                                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                                    ),
                                                    modifier = Modifier
                                                        .width(156.dp)
                                                        .let { m ->
                                                            if (isSetFocused) {
                                                                m.withShortcut(Key.E, "E") { triggerEditCurrent() }
                                                                    .withShortcut(Key.P, "P") { triggerPinCurrent() }
                                                                    .withShortcut(Key.D, "D") { triggerDeleteCurrent() }
                                                                    .withShortcut(Key.S, "S") { triggerManageSetsCurrent() }
                                                            } else m
                                                        }
                                                        .border(
                                                            width = if (isSetFocused) 3.dp else 0.dp,
                                                            color = if (isSetFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                            shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                                                        )
                                                        .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                                                        .clickable {
                                                            focusedDeckIndex = deckIdx
                                                            focusedSetIndex = setIdx
                                                            lastSetIndexByDeck[deck.id] = setIdx
                                                            recordAction("Focused Set: ${deck.name} → ${set.name}")
                                                        }
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.Top
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                                    Text(
                                                                        text = set.name,
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f, fill = false)
                                                                    )
                                                                    if (set.isPinned) {
                                                                        Spacer(Modifier.width(4.dp))
                                                                        Icon(
                                                                            Icons.Rounded.PushPin,
                                                                            contentDescription = null,
                                                                            tint = MaterialTheme.colorScheme.primary,
                                                                            modifier = Modifier.size(13.dp)
                                                                        )
                                                                    }
                                                                }
                                                                Text(
                                                                    "${set.cardCount} cards",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            Box {
                                                                IconButton(
                                                                    onClick = {
                                                                        focusedDeckIndex = deckIdx
                                                                        focusedSetIndex = setIdx
                                                                        openMenuKey = if (setMenuOpen) null else "set-${set.id}"
                                                                    },
                                                                    modifier = (if (isSetFocused) {
                                                                        Modifier.withShortcut(Key.M, "M") { triggerMenuCurrent() }
                                                                    } else Modifier).size(28.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Default.MoreVert,
                                                                        contentDescription = getText(R.string.options_more),
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                                DropdownMenu(
                                                                    expanded = setMenuOpen,
                                                                    onDismissRequest = { openMenuKey = null }
                                                                ) {
                                                                    DropdownMenuItem(
                                                                        text = { Text(getText(R.string.edit)) },
                                                                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                                        onClick = { openMenuKey = null; recordAction("Edit Set: ${deck.name} → ${set.name}") }
                                                                    )
                                                                    DropdownMenuItem(
                                                                        text = { Text(if (set.isPinned) getText(R.string.unpin) else getText(R.string.pin)) },
                                                                        leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                                                        onClick = { openMenuKey = null; togglePinSet(deck.id, set.id) }
                                                                    )
                                                                    DropdownMenuItem(
                                                                        text = { Text("Manage sub-sets") },
                                                                        leadingIcon = { Icon(Icons.Default.Folder, null) },
                                                                        onClick = { openMenuKey = null; recordAction("Manage Sub-Sets: ${deck.name} → ${set.name}") }
                                                                    )
                                                                    DropdownMenuItem(
                                                                        text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                                                        onClick = { openMenuKey = null; recordAction("Delete Set: ${deck.name} → ${set.name}") }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Spacer(Modifier.height(8.dp))
                                                        Button(
                                                            onClick = {
                                                                focusedDeckIndex = deckIdx
                                                                focusedSetIndex = setIdx
                                                                recordAction("Study Set: ${deck.name} → ${set.name}")
                                                            },
                                                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = (if (isSetFocused) {
                                                                Modifier.withShortcut(Key.Enter, "↵") { triggerStudyCurrent() }
                                                            } else Modifier).fillMaxWidth()
                                                        ) {
                                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(getText(R.string.study), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        // Pad partial final row so card widths stay identical
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Live Keyboard HUD Bar
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = dimensions.paddingLarge, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val targetLabel = when {
                        focusedDeck == null -> "None"
                        focusedSet != null -> "${focusedDeck.name} → ${focusedSet.name} (Set)"
                        else -> "${focusedDeck.name} (Deck #${focusedDeckIndex + 1})"
                    }
                    Text(
                        text = "Focused: $targetLabel",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = lastActionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Arrows: Move card/set  ·  Enter: Study  ·  S: Sets  ·  E: Edit  ·  P: Pin  ·  D: Delete  ·  M: Menu  ·  X: Select  ·  Esc: Up/Clear  ·  Hold Alt: Badges",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
