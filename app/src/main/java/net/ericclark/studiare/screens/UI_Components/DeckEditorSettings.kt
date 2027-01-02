package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.ConfirmationDialog
import net.ericclark.studiare.SelectableDialogItem
import net.ericclark.studiare.StudiareSwitch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.components.*
import net.ericclark.studiare.DialogSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.ui.res.stringResource
import net.ericclark.studiare.R

@Composable
fun LanguageDropdown(
    languages: List<Pair<String, String>>,
    selectedCode: String,
    onLanguageSelected: (String) -> Unit,
    label: String? = null,
    enabled: Boolean = true
) {
    val selected = languages.find { it.first == selectedCode }
        ?: (selectedCode to getText(R.string.unknown))
    ExpressiveDropdownMenuField(
        options = languages,
        selectedOption = selected,
        optionLabel = { it.second },
        onSelect = { onLanguageSelected(it.first) },
        menuMaxHeight = 300.dp,
        label = label,
        enabled = enabled
    )
}

/**
 * The repeating accent-color cycle [ExpressiveDropdownMenuField] tints its selected row with.
 * Deliberately avoids tertiary — that role is now reserved for stats/difficulty highlights
 * app-wide, and this is a purely decorative "every Nth row" accent with no such meaning.
 */
@Composable
private fun expressiveSwatchColors(): List<Color> {
    val scheme = MaterialTheme.colorScheme
    return listOf(scheme.primary, scheme.inversePrimary, scheme.secondary)
}

/**
 * Alternates section-jump buttons between two of the theme's own tonal container roles —
 * secondary and tertiary — each already paired with a matching "on" content color designed to
 * read clearly on it. These roles are muted by Material3 design intent (unlike the vivid
 * primary/error roles), so adjacent buttons land as distinct without any of them reading as a
 * loud accent that would compete with the error-red "Remove"/"Clear" buttons elsewhere in these
 * dialogs.
 */
@Composable
private fun alternatingSectionColors(index: Int): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return if (index % 2 == 0) {
        scheme.secondaryContainer to scheme.onSecondaryContainer
    } else {
        scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
}

/**
 * A standard Material3 outlined "exposed dropdown menu": a boxy, bordered trigger (rounded
 * corners, not a full pill) that opens a vertical [ExposedDropdownMenu], cycling through the
 * theme's accent roles so the selected row's text and (right-aligned) checkmark are tinted to
 * match. Used for every rounded-edge dropdown in the app — a single shared composable, so this is
 * the one place that needs to change to restyle all of them.
 */
@Composable
fun <T> ExpressiveDropdownMenuField(
    options: List<T>,
    selectedOption: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    menuMaxHeight: Dp = 400.dp,
    /** Optional built-in field label, e.g. "Front"/"Back" for a language picker. Every other
     * caller leaves this null, which keeps their dropdown exactly as it was. */
    label: String? = null,
    enabled: Boolean = true,
    /** False (default) rotates each option through [expressiveSwatchColors] by position - fine for
     *  a handful of unrelated categorical choices (Theme, Card Order…), but wrong for an ordinal
     *  list like a unit picker (Seconds/Minutes/Hours), where every option is the same kind of
     *  thing and a different color per row reads as meaningful when it isn't. True gives every
     *  option the same accent (the first swatch color) instead. */
    monochromeAccent: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorFocused by remember { mutableStateOf(false) }
    val swatchColors = expressiveSwatchColors()
    val dimensions = LocalStudiareDimensions.current
    val focusManager = LocalFocusManager.current
    val keyboardFocusVisible = LocalKeyboardFocusVisible.current
    val ringColor = MaterialTheme.colorScheme.primary
    val fieldShape = RoundedCornerShape(dimensions.cornerRadiusMedium)

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier.fillMaxWidth()
    ) {
        // Host focus & menuAnchor on an outer Box while marking the inner read-only OutlinedTextField
        // non-focusable. This prevents BasicTextField from starting/stopping Android's IME session and
        // animating its 150ms border/label transition on the previous dropdown when arrowing between
        // dropdowns, gives a crisp 3.dp primary outline, and lets menuAnchor's built-in Enter/Space
        // handler open the menu cleanly without colliding with a duplicate KeyDown toggle.
        Box(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled)
                .fillMaxWidth()
                .onFocusChanged { anchorFocused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (expanded || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                        Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                        Key.DirectionLeft -> { focusManager.moveFocus(FocusDirection.Left); true }
                        Key.DirectionRight -> { focusManager.moveFocus(FocusDirection.Right); true }
                        else -> false
                    }
                }
                .focusable(enabled = enabled)
                .then(
                    if (anchorFocused && keyboardFocusVisible) {
                        Modifier.border(3.dp, ringColor, fieldShape)
                    } else Modifier
                )
        ) {
            OutlinedTextField(
                value = optionLabel(selectedOption),
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = label?.let { labelText -> { Text(labelText) } },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusGroup()
                    .focusProperties {
                        canFocus = false
                        onEnter = { cancelFocusChange() }
                    },
                shape = fieldShape // boxy, not the old full-pill CircleShape
            )
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium), // rounded menu card, not the default near-square corners
            modifier = Modifier.heightIn(max = menuMaxHeight)
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption
                val color = if (monochromeAccent) swatchColors[0] else swatchColors[index % swatchColors.size]
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = null, tint = color) }
                    } else null,
                    colors = MenuDefaults.itemColors(
                        textColor = if (isSelected) color else MaterialTheme.colorScheme.onSurface
                    ),
                    // Padding first, then clip+background — the selected pill sits inset within the
                    // row instead of washing the full-width rectangle the plain background() used to.
                    modifier = Modifier
                        .padding(horizontal = dimensions.spacingSmall, vertical = 2.dp)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                                    .background(color.copy(alpha = 0.2f))
                            } else Modifier
                        ),
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** One row in [DeckStats]'s info groups — [tertiary] mirrors the difficulty-highlight color
 * [InfoCardGroup]'s `rowValueColor` otherwise has no per-entry data to key off of. */
private data class DeckStatRow(val label: String, val value: String, val tertiary: Boolean = false)

@Composable
fun DeckStats(deckWithCards: DeckWithCards, showTitle: Boolean = true) {
    val dimensions = LocalStudiareDimensions.current
    val difficultyCounts = deckWithCards.cards.groupingBy { it.difficulty }.eachCount()
    val dateFormat = remember { SimpleDateFormat("MM/dd/yy, h:mm a", Locale.getDefault()) }
    val totalCards = deckWithCards.cards.size
    val knownCount = deckWithCards.cards.count { it.isKnown }
    val unknownCount = totalCards - knownCount
    val now = remember { System.currentTimeMillis() }
    val dueNowCount = deckWithCards.cards.count { it.absoluteDueDate != null && it.absoluteDueDate <= now }

    val frontLanguageName = remember(deckWithCards.deck.frontLanguage) {
        try { Locale(deckWithCards.deck.frontLanguage).displayLanguage } catch (e: Exception) { deckWithCards.deck.frontLanguage }
    }
    val backLanguageName = remember(deckWithCards.deck.backLanguage) {
        try { Locale(deckWithCards.deck.backLanguage).displayLanguage } catch (e: Exception) { deckWithCards.deck.backLanguage }
    }

    val statsEntries = buildList {
        add(DeckStatRow(getText(R.string.date_created), dateFormat.format(Date(deckWithCards.deck.createdAt))))
        add(DeckStatRow(getText(R.string.last_updated), dateFormat.format(Date(deckWithCards.deck.updatedAt))))
        add(DeckStatRow("Last Exported", deckWithCards.deck.lastExportedAt?.let { dateFormat.format(Date(it)) } ?: getText(R.string.not_available)))
        add(DeckStatRow(getText(R.string.total_cards), "$totalCards"))
        add(DeckStatRow(getText(R.string.known_label), "$knownCount"))
        add(DeckStatRow(getText(R.string.unknown_label), "$unknownCount"))
        add(DeckStatRow(getText(R.string.due_now_label), "$dueNowCount"))
        deckWithCards.deck.averageQuizScore?.let {
            add(DeckStatRow(getText(R.string.avg_score_label), "${(it * 100).roundToInt()}%", tertiary = true))
        }
    }

    val difficultyEntries = DifficultySetting.entries.map { difficulty ->
        DeckStatRow("${getText(R.string.difficulty)} ${difficulty.value}", "${difficultyCounts[difficulty] ?: 0}", tertiary = true)
    }

    val settingsEntries = listOf(
        DeckStatRow("Type", if (deckWithCards.deck.parentDeckId != null) "Set" else "Deck"),
        DeckStatRow(getText(R.string.language_front), frontLanguageName),
        DeckStatRow(getText(R.string.language_back), backLanguageName),
        DeckStatRow(getText(R.string.case_normalization), deckWithCards.deck.normalizationType.asString()),
        DeckStatRow(getText(R.string.card_order), deckWithCards.deck.deckSortMode.asString()),
        DeckStatRow(getText(R.string.default_prompt_side), deckWithCards.deck.defaultPromptSide.asString()),
        DeckStatRow("Daily New Card Limit", "${deckWithCards.deck.dailyNewCardLimit}"),
        DeckStatRow("Daily Review Limit", "${deckWithCards.deck.dailyReviewLimit}"),
        DeckStatRow("Pinned", if (deckWithCards.deck.isPinned) "Yes" else "No")
    )

    // DeckStats sits inside the side sheet's own surfaceContainerHigh tab background — the same
    // tone InfoCardRow's default container color is drawn from, which would make every row
    // invisible against it. surfaceContainerHighest actually contrasts.
    val rowContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingLarge)) {
        // Omitted when this is already the Statistics tab's own headline (the Simple/Bulk
        // Editor side sheet) - showing both duplicated the same text twice in the same tab.
        if (showTitle) {
            Text(
                getText(R.string.deck_statistics),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingLarge)
            )
        }

        InfoCardGroup(
            title = getText(R.string.deck_stats_section_title),
            rows = statsEntries.map { it.label to it.value },
            rowValueColor = { index -> if (statsEntries[index].tertiary) MaterialTheme.colorScheme.tertiary else Color.Unspecified },
            rowContainerColor = rowContainerColor
        )

        InfoCardGroup(
            title = getText(R.string.difficulty_breakdown),
            rows = difficultyEntries.map { it.label to it.value },
            rowValueColor = { index -> if (difficultyEntries[index].tertiary) MaterialTheme.colorScheme.tertiary else Color.Unspecified },
            rowContainerColor = rowContainerColor
        )

        InfoCardGroup(
            title = getText(R.string.deck_settings),
            rows = settingsEntries.map { it.label to it.value },
            rowContainerColor = rowContainerColor
        )
    }
}

/**
 * Standard M3 Expressive sort picker for [DeckSortMode]: Filter Chips for the sort field
 * (`Alphabetical`, `Date Added`, `Date Modified`, plus optional `Difficulty`) paired with an
 * `Ascending | Descending` [ConnectedButtonGroup]. Maps 1-to-1 onto [DeckSortMode] with zero
 * persistence changes, matching [TileSortRow] and [TreeSessionSortSection].
 */
@Composable
fun DeckSortPicker(
    sortMode: DeckSortMode,
    onSortModeChange: (DeckSortMode) -> Unit,
    includeDifficulty: Boolean,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val fields = remember(includeDifficulty) {
        if (includeDifficulty) {
            listOf(
                DeckSortField.ALPHABETICAL,
                DeckSortField.DATE_ADDED,
                DeckSortField.DATE_MODIFIED,
                DeckSortField.DIFFICULTY
            )
        } else {
            listOf(
                DeckSortField.ALPHABETICAL,
                DeckSortField.DATE_ADDED,
                DeckSortField.DATE_MODIFIED
            )
        }
    }
    val (rawField, direction) = sortMode.toFieldAndDirection()
    val selectedField = if (rawField in fields) rawField else DeckSortField.ALPHABETICAL

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
    ) {
        TypedChipGrid(
            items = fields,
            selected = selectedField,
            labelFor = { it.asString() },
            onSelected = { newField -> onSortModeChange(deckSortModeOf(newField, direction)) },
            showCheckmarkWhenSelected = true
        )
        ConnectedButtonGroup(
            items = listOf(Direction.ASC, Direction.DESC),
            selected = direction,
            onSelected = { newDir -> onSortModeChange(deckSortModeOf(selectedField, newDir)) },
            labelFor = { if (it == Direction.ASC) getText(R.string.ascending) else getText(R.string.descending) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * The Simple & Bulk Editors' Sort tab — the deck's own card-order settings, rendered with the
 * app-standard [DeckSortPicker] (Filter Chips + Ascending/Descending Connected Button Group).
 * Live-apply: each tap takes effect immediately.
 */
@Composable
fun DeckCardOrderContent(
    currentSortMode: DeckSortMode,
    sortPinnedCardsFirst: Boolean,
    onSortModeSelected: (DeckSortMode) -> Unit,
    onSortPinnedCardsFirstChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        SideSheetSection(
            title = stringResource(R.string.sort_card_order),
            description = getText(R.string.sort_card_order_explainer),
            showDivider = false
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Text(getText(R.string.show_pinned_cards_first), modifier = Modifier.weight(1f))
                StudiareSwitch(checked = sortPinnedCardsFirst, onCheckedChange = onSortPinnedCardsFirstChange)
            }
            DeckSortPicker(
                sortMode = currentSortMode,
                onSortModeChange = onSortModeSelected,
                includeDifficulty = true
            )
        }
    }
}

/** Shown under a section disabled because its value is currently linked to the parent set/deck
 * (see [net.ericclark.studiare.data.LinkageSettings] / [net.ericclark.studiare.components.DeckLinkageResolver])
 * — editing it here would be silently overwritten the next time decks recombine, so the control
 * itself is disabled instead, with this as the explanation and a shortcut to actually change it. */
@Composable
private fun LinkedFieldNotice(onOpenLinkageSettings: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    Column {
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            getText(R.string.linked_to_parent_deck_explainer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onOpenLinkageSettings, contentPadding = PaddingValues(0.dp)) {
            Text(getText(R.string.open_linkage_settings))
        }
    }
}

/**
 * The deck's settings (name, card order, prompt side, language, normalization, template editor,
 * default editor, review data) — the Settings tab's body in both the Simple Editor's and Bulk
 * Editor's side sheet ([net.ericclark.studiare.screens.UI_Components.DeckEditorSheetHost]).
 * Self-contained (its own outer `Column(fillMaxSize())`) so it works embedded in a sheet's tab
 * body without needing an ambient `ColumnScope`. [showTitle] is false whenever the host sheet
 * already shows its own tab title (every current caller); kept as a param rather than removed
 * outright in case a future bare/dialog-style caller needs its own heading again.
 */
@Composable
fun DeckSettingsContent(
    initialDeckName: String,
    initialNormalizationType: NormalizationType,
    initialDeckSort: DeckSortMode,
    initialSortPinnedCardsFirst: Boolean = true,
    initialDefaultPromptSide: CardSide,
    initialFrontLanguage: String,
    initialBackLanguage: String,
    initialTextCorrections: TextCorrectionSettings = TextCorrectionSettings(),
    isCreatingNewDeck: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String, NormalizationType, DeckSortMode, Boolean, CardSide, String, String, TextCorrectionSettings) -> Unit,
    onClearReviewData: () -> Unit,
    onBackupData: (() -> Unit)? = null,
    /** Carries this content's current (possibly-unsaved) draft values out before it's torn down to
     * open the Template Editor — otherwise, for a deck that hasn't been saved/created yet, nothing
     * here has landed anywhere else, and this composable's own `remember`ed state (including
     * whatever the user just typed) is simply lost when it's no longer composed. The caller is
     * expected to stash these into whatever it hands back as `initialX` next time this reopens. */
    onOpenTemplateEditor: (
        deckName: String,
        normalizationType: NormalizationType,
        sortType: DeckSortMode,
        sortPinnedCardsFirst: Boolean,
        defaultPromptSide: CardSide,
        frontLanguage: String,
        backLanguage: String,
        textCorrections: TextCorrectionSettings
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    canOpenTemplateEditor: Boolean = true,
    // Same linkage gating as canOpenTemplateEditor, but for the Language and Card Text
    // Normalization sections — both get silently overwritten by DeckLinkageResolver on a linked
    // set, so editing them here would be a no-op. Non-null onOpenLinkageSettings (only passed for
    // an actual child set) shows a shortcut under whichever of these three sections is disabled.
    canEditLanguage: Boolean = true,
    canEditNormalization: Boolean = true,
    onOpenLinkageSettings: (() -> Unit)? = null,
    // Global (not per-deck) default-editor preference — same StateFlow/setter FlashcardViewModel
    // exposes to Settings' Customization > Editor section, shown here too as a shortcut so it
    // doesn't need its own trip to Settings.
    alwaysOpenBulkEditor: Boolean = false,
    onSetAlwaysOpenBulkEditor: (Boolean) -> Unit = {},
    // Non-null only when this was auto-opened right after a multi-select Merge — shows a one-tap
    // "put it back" section at the top, since this is the one moment undoing is simple (nothing
    // else has touched the survivor deck yet).
    onRevertMerge: (() -> Unit)? = null,
    showTitle: Boolean = true,
    // False only for the Simple Editor's side sheet, which moved Card Order into its own Sort tab
    // ([DeckCardOrderContent]) - the standalone dialog (Bulk Editor) has no such tab, so it keeps
    // this section inline as before.
    showCardOrderSection: Boolean = true,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    var deckName by remember { mutableStateOf(initialDeckName) }
    var normalizationType by remember { mutableStateOf(initialNormalizationType) }
    var sortType by remember { mutableStateOf(initialDeckSort) }
    var sortPinnedCardsFirst by remember { mutableStateOf(initialSortPinnedCardsFirst) }
    var defaultPromptSide by remember { mutableStateOf(initialDefaultPromptSide) }
    var frontLanguage by remember { mutableStateOf(initialFrontLanguage) }
    var backLanguage by remember { mutableStateOf(initialBackLanguage) }
    var textCorrections by remember { mutableStateOf(initialTextCorrections) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showTextNormalizationDialog by remember { mutableStateOf(false) }

    // Scrolls the main content area so a tapped section lands at the very top of the visible
    // area (not just "somewhere visible") — a plain BringIntoViewRequester only nudges a target
    // into view by the minimum amount, which stops short of the top for anything already partly
    // visible. Each section reports its absolute offset from the top of the scrollable content
    // (independent of the current scroll position) via onGloballyPositioned below; jumping there
    // is then just an animateScrollTo, clamped to maxValue so the last section(s) — which can
    // never reach the very top without overscrolling past the end of the content — settle as far
    // up as the content allows instead of being treated as a failure.
    val jumpScope = rememberCoroutineScope()
    val mainScrollState = rememberScrollState()
    val containerCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sectionOffsets = remember { mutableMapOf<String, Float>() }
    fun jumpTo(key: String) {
        val target = sectionOffsets[key] ?: return
        jumpScope.launch {
            mainScrollState.animateScrollTo(target.roundToInt().coerceIn(0, mainScrollState.maxValue))
        }
    }
    fun trackSection(key: String): Modifier = Modifier.onGloballyPositioned { coordinates ->
        val container = containerCoordinates[0] ?: return@onGloballyPositioned
        sectionOffsets[key] = mainScrollState.value + (coordinates.positionInRoot().y - container.positionInRoot().y)
    }

    // Each section-jump button alternates between two of the theme's muted container roles (see
    // alternatingSectionColors) so they read as distinct destinations at a glance instead of a
    // row of identical outlined buttons. On wider screens the same list is pinned in a left-hand
    // column instead of scrolling away with the rest of the content, matching the
    // "always-visible nav rail" pattern used elsewhere in the app for wide layouts (e.g.
    // NavigationDrawerTree).
    val navItems = remember(showCardOrderSection) {
        listOfNotNull(
            "deckName" to R.string.deck_name,
            ("cardOrder" to R.string.sort_card_order).takeIf { showCardOrderSection },
            "promptSide" to R.string.default_prompt_side,
            "language" to R.string.language_set,
            "normalization" to R.string.case_normalization,
            "templateEditor" to R.string.advanced_editor,
            "defaultEditor" to R.string.default_deck_editor,
            "reviewData" to R.string.review_data_section_title
        )
    }
    val navColors = navItems.indices.map { alternatingSectionColors(it) }

    // Moved from the old LanguageSelectionDialog
    val availableLanguages = remember {
        Locale.getAvailableLocales()
            .map { it.language to it.displayLanguage }
            .filter { it.second.isNotEmpty() }
            .distinctBy { it.first }
            .sortedBy { it.second }
    }

    if (showClearConfirm) {
        ConfirmationDialog(
            title = getText(R.string.review_data_clear_question),
            text = getText(R.string.review_data_clear_message),
            confirmButtonText = getText(R.string.clear_data),
            confirmButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onConfirm = {
                showClearConfirm = false
                onClearReviewData()
            },
            onDismiss = { showClearConfirm = false },
            onBackupData = onBackupData
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
                if (showTitle) {
                    Text(getText(R.string.deck_options), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(dimensions.spacingSmall))
                }

                // Each section-jump button alternates between two theme container roles
                // (navColors) so they read as distinct destinations rather than a row of
                // identical outlined buttons. On a wide screen the whole nav list is pinned in a
                // left-hand rail instead of scrolling away with the rest of the content; on a
                // narrow screen it stays inline at the top of the scrollable content, scrolling
                // horizontally since the section names don't all fit at once.
                val sectionNavButton: @Composable (Int, Modifier) -> Unit = { index, buttonModifier ->
                    val (key, labelRes) = navItems[index]
                    val (bg, onBg) = navColors[index]
                    Button(
                        onClick = { jumpTo(key) },
                        modifier = buttonModifier,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = bg,
                            contentColor = onBg
                        )
                    ) {
                        Text(getText(labelRes), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                val sectionsContent: @Composable () -> Unit = {
                    if (onRevertMerge != null) {
                        SideSheetSection(
                            title = getText(R.string.revert_merge_section_title),
                            description = getText(R.string.revert_merge_message)
                        ) {
                            FilledTonalButton(
                                onClick = onRevertMerge,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Text(getText(R.string.revert_merge))
                            }
                        }
                    }

                    // Deck Name Section
                    SideSheetSection(
                        title = getText(R.string.deck_name),
                        description = getText(R.string.deck_name_explainer),
                        modifier = trackSection("deckName")
                    ) {
                        val deckNameShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                        OutlinedTextField(
                            value = deckName,
                            onValueChange = { deckName = it },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .singleLineKeyboardField(deckNameShape),
                            shape = deckNameShape
                        )
                    }

                    // Sorting Section (Card Order) - moved into its own Sort tab
                    // ([DeckCardOrderContent]) on the Simple Editor's side sheet, so this inline
                    // version only renders for the standalone dialog (Bulk Editor).
                    if (showCardOrderSection) {
                        SideSheetSection(
                            title = stringResource(R.string.sort_card_order),
                            description = getText(R.string.sort_card_order_explainer),
                            modifier = trackSection("cardOrder")
                        ) {
                            ExpressiveDropdownMenuField(
                                options = DeckSortMode.entries,
                                selectedOption = sortType,
                                optionLabel = { it.asString() },
                                onSelect = { sortType = it }
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(getText(R.string.show_pinned_cards_first), modifier = Modifier.weight(1f))
                                StudiareSwitch(checked = sortPinnedCardsFirst, onCheckedChange = { sortPinnedCardsFirst = it })
                            }
                        }
                    }

                    // Default Prompt Side Section
                    SideSheetSection(
                        title = getText(R.string.default_prompt_side),
                        description = getText(R.string.default_prompt_side_explainer),
                        modifier = trackSection("promptSide")
                    ) {
                        ExpressiveDropdownMenuField(
                            options = listOf(CardSide.AUTO_BY_DECK, CardSide.AUTO_BY_CARD, CardSide.FRONT, CardSide.BACK),
                            selectedOption = defaultPromptSide,
                            optionLabel = { it.asString() },
                            onSelect = { defaultPromptSide = it }
                        )
                    }

                    // NEW: Language Section
                    SideSheetSection(
                        title = getText(R.string.language_set),
                        description = getText(R.string.language_set_explainer),
                        modifier = trackSection("language")
                    ) {
                        LanguageDropdown(
                            languages = availableLanguages,
                            selectedCode = frontLanguage,
                            onLanguageSelected = { frontLanguage = it },
                            label = getText(R.string.language_front),
                            enabled = canEditLanguage
                        )
                        LanguageDropdown(
                            languages = availableLanguages,
                            selectedCode = backLanguage,
                            onLanguageSelected = { backLanguage = it },
                            label = getText(R.string.language_back),
                            enabled = canEditLanguage
                        )
                        if (!canEditLanguage && onOpenLinkageSettings != null) {
                            LinkedFieldNotice(onOpenLinkageSettings)
                        }
                    }

                // Normalization Section
                SideSheetSection(
                    title = getText(R.string.case_normalization),
                    description = getText(R.string.case_normalization_explainer),
                    modifier = trackSection("normalization")
                ) {
                    Text(
                        normalizationType.asString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FilledTonalButton(
                        onClick = { showTextNormalizationDialog = true },
                        enabled = canEditNormalization,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        // Text centered on the full button width — not just the remaining space
                        // next to the icon — so the icon sits at the trailing edge without
                        // pulling the label off-center. Matches the Template Editor button below.
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(getText(R.string.case_normalization), modifier = Modifier.align(Alignment.Center))
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                    if (!canEditNormalization && onOpenLinkageSettings != null) {
                        LinkedFieldNotice(onOpenLinkageSettings)
                    }
                }

                if (showTextNormalizationDialog) {
                    net.ericclark.studiare.screens.Dialogs.TextNormalizationDialog(
                        initialType = normalizationType,
                        initialCorrections = textCorrections,
                        onDismiss = { showTextNormalizationDialog = false },
                        onConfirm = { newType, newCorrections ->
                            normalizationType = newType
                            textCorrections = newCorrections
                            showTextNormalizationDialog = false
                        }
                    )
                }

                // Template Editor Section
                SideSheetSection(
                    title = getText(R.string.advanced_editor),
                    description = getText(R.string.define_default_note_fields_desc),
                    modifier = trackSection("templateEditor")
                ) {
                    FilledTonalButton(
                        // Not `onDismiss()` — for a brand-new deck that dismiss also abandons
                        // deck creation (pops the whole screen), which closed both dialogs with
                        // nothing saved. `onOpenTemplateEditor` is responsible for hiding this
                        // dialog itself (and reopening it later), independent of Cancel/dismiss —
                        // and is handed the live draft values so they aren't lost in the meantime.
                        onClick = {
                            onOpenTemplateEditor(
                                deckName.trim(), normalizationType, sortType, sortPinnedCardsFirst,
                                defaultPromptSide, frontLanguage, backLanguage, textCorrections
                            )
                        },
                        enabled = canOpenTemplateEditor,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) {
                        // Text centered on the full button width — not just the remaining space
                        // next to the icon — so the icon sits at the trailing edge without
                        // pulling the label off-center.
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(getText(R.string.advanced_editor), modifier = Modifier.align(Alignment.Center))
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                    if (!canOpenTemplateEditor && onOpenLinkageSettings != null) {
                        LinkedFieldNotice(onOpenLinkageSettings)
                    }
                }

                // Default Deck Editor Section (global, not per-deck)
                SideSheetSection(
                    title = getText(R.string.default_deck_editor),
                    description = getText(R.string.select_global_default_deck_editor_desc),
                    modifier = trackSection("defaultEditor")
                ) {
                    ConnectedButtonGroup(
                        items = listOf(false, true),
                        selected = alwaysOpenBulkEditor,
                        onSelected = onSetAlwaysOpenBulkEditor,
                        labelFor = { if (it) getText(R.string.bulk_editor) else getText(R.string.simple_editor) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Review Data Section
                SideSheetSection(
                    title = getText(R.string.review_data_section_title),
                    description = getText(R.string.review_data_clear_message),
                    modifier = trackSection("reviewData"),
                    showDivider = false
                ) {
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(getText(R.string.review_data_clear))
                    }
                }
                }

                // Always the horizontal section-jump row at the top, scrolling with the rest of
                // the content (not pinned) and scrolling horizontally itself since the section
                // names don't all fit — the vertical left-hand rail this used to switch to on
                // extended displays (LocalWindowWidthSizeClass >= Expanded) was dropped per the
                // user's own call, so this one layout now covers every width.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false) // Allows scrolling without forcing full screen height
                        .verticalScroll(mainScrollState)
                        .onGloballyPositioned { containerCoordinates[0] = it }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                    ) {
                        navItems.indices.forEach { index ->
                            sectionNavButton(index, Modifier)
                        }
                    }
                    Spacer(Modifier.height(dimensions.spacingSmall))

                    sectionsContent()
                }
                Spacer(Modifier.height(dimensions.spacingMedium))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onSave(deckName.trim(), normalizationType, sortType, sortPinnedCardsFirst, defaultPromptSide, frontLanguage, backLanguage, textCorrections) },
                            enabled = deckName.isNotBlank(),
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                        ) {
                            Text(getText(if (isCreatingNewDeck) R.string.create else R.string.save_and_close))
                        }
                    }
                }
    }
}

@Composable
fun LinkageSettingsDialog(
    currentSettings: LinkageSettings,
    onDismiss: () -> Unit,
    onSave: (LinkageSettings) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var settings by remember { mutableStateOf(currentSettings) }

    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .heightIn(max = 600.dp)
            ) {
                Text(
                    "Set Linkage Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingMedium))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        getText(R.string.linkage_set_sync_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(dimensions.spacingMedium))

                    LinkageToggleRow(
                        label = getText(R.string.linkage_sync_card_additions),
                        isLinked = settings.syncCardAdditions,
                        onToggle = { settings = settings.copy(syncCardAdditions = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_sync_card_deletions),
                        isLinked = settings.syncCardDeletions,
                        onToggle = { settings = settings.copy(syncCardDeletions = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_link_card_data),
                        isLinked = settings.linkCardData,
                        onToggle = { settings = settings.copy(linkCardData = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_link_field_config),
                        isLinked = settings.linkFieldConfig,
                        onToggle = { settings = settings.copy(linkFieldConfig = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_link_normalization),
                        isLinked = settings.linkNormalization,
                        onToggle = { settings = settings.copy(linkNormalization = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_link_scoring),
                        isLinked = settings.linkScoring,
                        onToggle = { settings = settings.copy(linkScoring = it) }
                    )
                    LinkageToggleRow(
                        label = getText(R.string.linkage_link_metadata),
                        isLinked = settings.linkMetadata,
                        onToggle = { settings = settings.copy(linkMetadata = it) }
                    )
                }

                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = { onSave(settings) },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSave(settings) }
                    ) { Text(getText(R.string.apply)) }
                }
            }
        }
    }
}

/**
 * Just the Card Order section of [DeckSettingsContent], standalone — used by the Bulk Editor's
 * multi-select table, where sorting only reorders that table (applies while the selection mode is
 * open, never the deck's own saved sort) rather than the deck's actual [DeckSortMode].
 */
@Composable
fun SortCardsDialog(
    sortType: DeckSortMode,
    sortPinnedCardsFirst: Boolean,
    onDismiss: () -> Unit,
    onSortTypeChange: (DeckSortMode) -> Unit,
    onSortPinnedCardsFirstChange: (Boolean) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.dialogKeyboardNav(onDismiss = onDismiss),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 560.dp)) {
                Text(getText(R.string.sort_and_priority), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(dimensions.spacingSmall))
                Text(
                    getText(R.string.sort_card_order_explainer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(getText(R.string.show_pinned_cards_first), modifier = Modifier.weight(1f))
                    StudiareSwitch(checked = sortPinnedCardsFirst, onCheckedChange = onSortPinnedCardsFirstChange)
                }
                Spacer(Modifier.height(dimensions.spacingSmall))
                DeckSortPicker(
                    sortMode = sortType,
                    onSortModeChange = onSortTypeChange,
                    includeDifficulty = true
                )
                Spacer(Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) {
                        Text(getText(R.string.done))
                    }
                }
            }
        }
    }
}

@Composable
fun LinkageToggleRow(label: String, isLinked: Boolean, onToggle: (Boolean) -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!isLinked) }
            .padding(vertical = dimensions.paddingSmall, horizontal = dimensions.paddingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isLinked) Icons.Default.Link else Icons.Default.LinkOff,
            contentDescription = null,
            tint = if (isLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(dimensions.spacingMedium))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f) // This forces the text to wrap instead of cutting off the switch
        )
        Spacer(Modifier.width(dimensions.spacingSmall))
        StudiareSwitch(checked = isLinked, onCheckedChange = onToggle)
    }
}
