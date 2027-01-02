package net.ericclark.studiare.screens.Screens

import android.os.Build
import android.view.KeyEvent as AndroidKeyEvent
import android.view.Window
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.ericclark.studiare.*
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.search.findAccentInsensitiveMatch
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

private enum class PaletteItemType(val badgeLabel: String) {
    COMMAND("Command"),
    DECK("Deck"),
    SET("Set"),
    CARD("Card"),
    SESSION("Session"),
    PRESET("Preset"),
    TAG("Tag"),
    TEMPLATE("Template"),
    SETTING("Setting"),
    HELP("Help")
}

private enum class PaletteFilterChip(val label: String) {
    ALL("All"),
    COMMANDS("Commands"),
    DECKS_SETS("Decks & Sets"),
    CARDS("Cards"),
    SESSIONS("Sessions"),
    SETTINGS("Settings"),
    HELP("Help")
}

private data class PaletteAction(
    val key: Key,
    val keyLabel: String,
    val label: String,
    val icon: ImageVector,
    val actionVerb: String
)

private data class PaletteItem(
    val id: String,
    val type: PaletteItemType,
    val title: String,
    val subtitle: String = "",
    val breadcrumb: String = "",
    val searchText: String = "",
    val primaryActionVerb: String,
    val secondaryActions: List<PaletteAction> = emptyList(),
    val isPinned: Boolean = false
)

private data class ScoredPaletteItem(
    val item: PaletteItem,
    val score: Int,
    val matchField: String?,
    val matchText: String?,
    val matchRange: IntRange?
)

private fun PaletteItemType.matchesFilter(filter: PaletteFilterChip): Boolean = when (filter) {
    PaletteFilterChip.ALL -> true
    PaletteFilterChip.COMMANDS -> this == PaletteItemType.COMMAND
    PaletteFilterChip.DECKS_SETS -> this == PaletteItemType.DECK || this == PaletteItemType.SET
    PaletteFilterChip.CARDS -> this == PaletteItemType.CARD
    PaletteFilterChip.SESSIONS -> this == PaletteItemType.SESSION || this == PaletteItemType.PRESET
    PaletteFilterChip.SETTINGS -> this == PaletteItemType.SETTING || this == PaletteItemType.TAG || this == PaletteItemType.TEMPLATE
    PaletteFilterChip.HELP -> this == PaletteItemType.HELP
}

private fun samplePaletteItems(): List<PaletteItem> {
    val deckActions = listOf(
        PaletteAction(Key.S, "S", "Study", Icons.Default.PlayArrow, "Open Study Hub"),
        PaletteAction(Key.E, "E", "Edit", Icons.Default.Edit, "Edit Deck"),
        PaletteAction(Key.N, "N", "New Session", Icons.Default.Add, "Create Session"),
        PaletteAction(Key.P, "P", "Pin", Icons.Rounded.PushPin, "Toggle Pin")
    )
    val setActions = listOf(
        PaletteAction(Key.S, "S", "Study", Icons.Default.PlayArrow, "Open Study Hub"),
        PaletteAction(Key.E, "E", "Edit", Icons.Default.Edit, "Edit Set"),
        PaletteAction(Key.N, "N", "New Session", Icons.Default.Add, "Create Session"),
        PaletteAction(Key.P, "P", "Pin", Icons.Rounded.PushPin, "Toggle Pin")
    )
    val cardActions = listOf(
        PaletteAction(Key.V, "V", "Quick View", Icons.Default.Visibility, "Quick View Card"),
        PaletteAction(Key.P, "P", "Pin", Icons.Rounded.PushPin, "Toggle Pin")
    )
    val sessionActions = listOf(
        PaletteAction(Key.R, "R", "Restart", Icons.Default.Refresh, "Restart Session"),
        PaletteAction(Key.S, "S", "Study Hub", Icons.Default.FolderOpen, "Open Study Hub")
    )
    val presetActions = listOf(
        PaletteAction(Key.E, "E", "Customize", Icons.Default.Tune, "Customize Preset")
    )

    return listOf(
        // Decks
        PaletteItem(
            id = "deck:nouns",
            type = PaletteItemType.DECK,
            title = "Nouns",
            subtitle = "11 Sets · 487 Cards",
            breadcrumb = "Home > Nouns",
            searchText = "Italian vocabulary everyday nouns",
            primaryActionVerb = "Go to Deck on Home",
            secondaryActions = deckActions,
            isPinned = true
        ),
        PaletteItem(
            id = "deck:adjectives",
            type = PaletteItemType.DECK,
            title = "Adjectives",
            subtitle = "4 Sets · 198 Cards",
            breadcrumb = "Home > Adjectives",
            searchText = "Italian descriptive adjectives",
            primaryActionVerb = "Go to Deck on Home",
            secondaryActions = deckActions
        ),
        PaletteItem(
            id = "deck:mexican_states",
            type = PaletteItemType.DECK,
            title = "Mexican States",
            subtitle = "32 Cards",
            breadcrumb = "Home > Mexican States",
            searchText = "Geography capitals Mexico estados",
            primaryActionVerb = "Go to Deck on Home",
            secondaryActions = deckActions
        ),
        PaletteItem(
            id = "deck:showcase",
            type = PaletteItemType.DECK,
            title = "Studiare Feature Showcase",
            subtitle = "1 Set · 14 Cards",
            breadcrumb = "Home > Studiare Feature Showcase",
            searchText = "Demo features rich text notes",
            primaryActionVerb = "Go to Deck on Home",
            secondaryActions = deckActions,
            isPinned = true
        ),
        // Sets
        PaletteItem(
            id = "set:idioms",
            type = PaletteItemType.SET,
            title = "Idioms & Expressions",
            subtitle = "2 Cards",
            breadcrumb = "Home > Studiare Feature Showcase > Idioms & Expressions",
            searchText = "phrases expressions idioms",
            primaryActionVerb = "Go to Set on Home",
            secondaryActions = setActions
        ),
        PaletteItem(
            id = "set:nouns_set1",
            type = PaletteItemType.SET,
            title = "Set 1",
            subtitle = "50 Cards",
            breadcrumb = "Home > Nouns > Set 1",
            searchText = "first fifty nouns",
            primaryActionVerb = "Go to Set on Home",
            secondaryActions = setActions
        ),
        // Active Sessions
        PaletteItem(
            id = "session:adj_hangman",
            type = PaletteItemType.SESSION,
            title = "Adjectives · Hangman",
            subtitle = "Games · 0 / 198 cards",
            breadcrumb = "Recents > Adjectives",
            searchText = "hangman game adjectives",
            primaryActionVerb = "Resume Session",
            secondaryActions = sessionActions
        ),
        PaletteItem(
            id = "session:mex_matching",
            type = PaletteItemType.SESSION,
            title = "Mexican States · Matching",
            subtitle = "Quiz · 1 / 32 pairs · Timed",
            breadcrumb = "Recents > Mexican States",
            searchText = "matching timed session mexico",
            primaryActionVerb = "Resume Session",
            secondaryActions = sessionActions
        ),
        PaletteItem(
            id = "session:other_picking",
            type = PaletteItemType.SESSION,
            title = "Other · Picking",
            subtitle = "Quiz · 0 / 153 cards",
            breadcrumb = "Recents > Other",
            searchText = "list picker quiz",
            primaryActionVerb = "Resume Session",
            secondaryActions = sessionActions
        ),
        // Presets
        PaletteItem(
            id = "preset:showcase_fc",
            type = PaletteItemType.PRESET,
            title = "Quiz · Flashcard",
            subtitle = "Studiare Feature Showcase · Weighted, Auto Flip",
            breadcrumb = "Pinned > Presets",
            searchText = "flashcard preset weighted",
            primaryActionVerb = "Start Session from Preset",
            secondaryActions = presetActions,
            isPinned = true
        ),
        // Cards
        PaletteItem(
            id = "card:albero",
            type = PaletteItemType.CARD,
            title = "ALBERO",
            subtitle = "Back: TREE",
            breadcrumb = "Home > Nouns > Card",
            searchText = "tree nature wood albero",
            primaryActionVerb = "Open Card in Editor",
            secondaryActions = cardActions
        ),
        PaletteItem(
            id = "card:stanco",
            type = PaletteItemType.CARD,
            title = "stanco",
            subtitle = "Back: tired",
            breadcrumb = "Home > Adjectives > Card",
            searchText = "tired fatigued stanco",
            primaryActionVerb = "Open Card in Editor",
            secondaryActions = cardActions
        ),
        PaletteItem(
            id = "card:tabasco",
            type = PaletteItemType.CARD,
            title = "Tabasco",
            subtitle = "Back: Villahermosa (TAB)",
            breadcrumb = "Home > Mexican States > Card",
            searchText = "villahermosa tab mexico capital",
            primaryActionVerb = "Open Card in Editor",
            secondaryActions = cardActions
        ),
        // Commands
        PaletteItem(
            id = "cmd:create_deck",
            type = PaletteItemType.COMMAND,
            title = "Create New Deck",
            subtitle = "Open Bulk Editor for a blank deck",
            breadcrumb = "Command · Create",
            searchText = "new add deck create",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:switch_view",
            type = PaletteItemType.COMMAND,
            title = "Switch Home View (Tiles / Tree)",
            subtitle = "Toggle between Deck Tiles grid and Hierarchy Tree",
            breadcrumb = "Command · View",
            searchText = "tiles tree layout view switch toggle",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:toggle_theme",
            type = PaletteItemType.COMMAND,
            title = "Toggle Dark / Light Theme",
            subtitle = "Switch app color scheme",
            breadcrumb = "Command · Appearance",
            searchText = "dark light theme appearance color",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:export_decks",
            type = PaletteItemType.COMMAND,
            title = "Export Decks",
            subtitle = "Export decks to JSON, CSV, or Anki",
            breadcrumb = "Command · Data",
            searchText = "export backup anki csv json",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:import_decks",
            type = PaletteItemType.COMMAND,
            title = "Import Decks",
            subtitle = "Import from file or Anki package",
            breadcrumb = "Command · Data",
            searchText = "import anki csv json apkg",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:manage_collections",
            type = PaletteItemType.COMMAND,
            title = "Manage Collections",
            subtitle = "Create, rename, or organize deck collections",
            breadcrumb = "Command · Organize",
            searchText = "collections folders groups manage",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:keyboard_shortcuts",
            type = PaletteItemType.COMMAND,
            title = "Show Keyboard Shortcuts",
            subtitle = "View and search all keybindings (Ctrl+/)",
            breadcrumb = "Command · Help",
            searchText = "shortcuts hotkeys keybindings keyboard",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:quick_setup",
            type = PaletteItemType.COMMAND,
            title = "Open Quick Setup",
            subtitle = "Re-run initial layout & keyboard setup",
            breadcrumb = "Command · Help",
            searchText = "setup onboarding wizard quick",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:go_pinned",
            type = PaletteItemType.COMMAND,
            title = "Go to Pinned",
            subtitle = "Open pinned presets, sessions, decks & cards (Ctrl+2)",
            breadcrumb = "Command · Navigation",
            searchText = "pinned navigate tab",
            primaryActionVerb = "Run Command"
        ),
        PaletteItem(
            id = "cmd:go_recents",
            type = PaletteItemType.COMMAND,
            title = "Go to Recent Sessions",
            subtitle = "Jump to your most recently studied sessions (Ctrl+3)",
            breadcrumb = "Command · Navigation",
            searchText = "recents history sessions navigate",
            primaryActionVerb = "Run Command"
        ),
        // Settings, Tags, Templates, Help
        PaletteItem(
            id = "setting:side_sheet",
            type = PaletteItemType.SETTING,
            title = "Side sheet position",
            subtitle = "Options: Left, Right",
            breadcrumb = "Settings > Customization > Layout",
            searchText = "side sheet dock left right panel",
            primaryActionVerb = "Open Setting"
        ),
        PaletteItem(
            id = "setting:alt_hint_key",
            type = PaletteItemType.SETTING,
            title = "Alt hint overlay key",
            subtitle = "Options: Left Alt, Right Alt",
            breadcrumb = "Settings > Keyboard",
            searchText = "alt key shortcut overlay emoji picker gboard",
            primaryActionVerb = "Open Setting"
        ),
        PaletteItem(
            id = "tag:important",
            type = PaletteItemType.TAG,
            title = "Important",
            subtitle = "Card tag",
            breadcrumb = "Settings > Tags & Templates > Important",
            searchText = "tag label important",
            primaryActionVerb = "Open Tag"
        ),
        PaletteItem(
            id = "template:vocab",
            type = PaletteItemType.TEMPLATE,
            title = "Vocabulary Notes Template",
            subtitle = "Front + Back + Pronunciation + Example",
            breadcrumb = "Settings > Tags & Templates",
            searchText = "template layout fields pronunciation",
            primaryActionVerb = "Open Template"
        ),
        PaletteItem(
            id = "help:decks_sets",
            type = PaletteItemType.HELP,
            title = "Decks & Sets",
            subtitle = "Decks hold all flashcards; sets split a deck into focused slices",
            breadcrumb = "Studiare Guide > Core Concepts",
            searchText = "guide help tutorial decks sets nested",
            primaryActionVerb = "Open Guide Topic"
        )
    )
}

private fun rankPaletteItems(
    rawQuery: String,
    activeFilter: PaletteFilterChip,
    items: List<PaletteItem>
): List<ScoredPaletteItem> {
    val query = rawQuery.trim()
    val filtered = items.filter { it.type.matchesFilter(activeFilter) }

    if (query.isEmpty()) {
        return if (activeFilter != PaletteFilterChip.ALL) {
            filtered.map { ScoredPaletteItem(it, score = 0, matchField = null, matchText = null, matchRange = null) }
        } else {
            emptyList()
        }
    }

    val scored = mutableListOf<ScoredPaletteItem>()
    for (item in filtered) {
        val titleRange = findAccentInsensitiveMatch(item.title, query)
        if (titleRange != null) {
            val score = when {
                titleRange.first == 0 && titleRange.last == item.title.lastIndex -> 1000
                titleRange.first == 0 -> 800
                titleRange.first > 0 && !item.title[titleRange.first - 1].isLetterOrDigit() -> 650
                else -> 500
            } + typePriorityBonus(item.type)
            scored += ScoredPaletteItem(item, score, null, item.title, titleRange)
            continue
        }
        val subtitleRange = findAccentInsensitiveMatch(item.subtitle, query)
        if (subtitleRange != null) {
            scored += ScoredPaletteItem(item, 320 + typePriorityBonus(item.type), null, item.subtitle, subtitleRange)
            continue
        }
        val extraRange = findAccentInsensitiveMatch(item.searchText, query)
        if (extraRange != null) {
            scored += ScoredPaletteItem(item, 200 + typePriorityBonus(item.type), "Matches", item.searchText, extraRange)
        }
    }
    scored.sortWith(compareByDescending<ScoredPaletteItem> { it.score }.thenBy { it.item.title.lowercase() })
    return scored
}

private fun typePriorityBonus(type: PaletteItemType): Int = when (type) {
    PaletteItemType.DECK -> 45
    PaletteItemType.SET -> 40
    PaletteItemType.COMMAND -> 35
    PaletteItemType.SESSION -> 30
    PaletteItemType.PRESET -> 25
    PaletteItemType.SETTING -> 20
    PaletteItemType.CARD -> 15
    PaletteItemType.TAG, PaletteItemType.TEMPLATE -> 10
    PaletteItemType.HELP -> 5
}

private fun iconForPaletteType(type: PaletteItemType): ImageVector = when (type) {
    PaletteItemType.COMMAND -> Icons.Default.Terminal
    PaletteItemType.DECK -> Icons.Default.Style
    PaletteItemType.SET -> Icons.Default.Folder
    PaletteItemType.CARD -> Icons.Default.Description
    PaletteItemType.SESSION -> Icons.Default.PlayCircleOutline
    PaletteItemType.PRESET -> Icons.Rounded.PushPin
    PaletteItemType.TAG -> Icons.Default.Tag
    PaletteItemType.TEMPLATE -> Icons.Default.DashboardCustomize
    PaletteItemType.SETTING -> Icons.Default.Settings
    PaletteItemType.HELP -> Icons.AutoMirrored.Filled.HelpOutline
}

@Composable
internal fun CommandPalettePlayground() {
    val dimensions = LocalStudiareDimensions.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var useFloatingDesktopPalette by remember { mutableStateOf(true) }
    var showCategoryChips by remember { mutableStateOf(true) }
    var showInlineActionPills by remember { mutableStateOf(true) }
    var showFooterBar by remember { mutableStateOf(true) }

    var paletteOpen by remember { mutableStateOf(false) }
    var initialFilter by remember { mutableStateOf(PaletteFilterChip.ALL) }
    val actionLog = remember { mutableStateListOf<String>() }

    val items = remember { samplePaletteItems() }
    val recentIds = remember { mutableStateListOf("deck:nouns", "session:adj_hangman", "cmd:switch_view", "setting:side_sheet") }
    val recentQueries = remember { mutableStateListOf("mexico", "side sheet", "hangman") }

    fun recordAction(message: String) {
        actionLog.add(0, message)
        if (actionLog.size > 12) actionLog.removeAt(actionLog.lastIndex)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(dimensions.paddingLarge),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
        ) {
            Text(
                text = "Option 3 — Actionable Universal Search / Command Palette",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Test the desktop layout, keyboard navigation, Deck/Set Home navigation with inline quick actions, '.' Commands shorthand, Esc-always-closes, and Hold-Delete / Ctrl+Backspace query clearing before wiring into production.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Launch buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        initialFilter = PaletteFilterChip.ALL
                        paletteOpen = true
                    },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                    modifier = Modifier.withShortcut(Key.F, "F") {
                        initialFilter = PaletteFilterChip.ALL
                        paletteOpen = true
                    }
                ) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Search Palette")
                }
                FilledTonalButton(
                    onClick = {
                        initialFilter = PaletteFilterChip.COMMANDS
                        paletteOpen = true
                    },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                    modifier = Modifier.withShortcut(Key.P, "P") {
                        initialFilter = PaletteFilterChip.COMMANDS
                        paletteOpen = true
                    }
                ) {
                    Icon(Icons.Default.Terminal, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Commands ('.')")
                }
            }

            // Layout switches card
            Card(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(dimensions.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    Text(
                        text = "Desktop Layout & Presentation Switches",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PlaygroundSwitchRow(
                        title = "Floating Command Palette on desktop",
                        subtitle = if (useFloatingDesktopPalette) {
                            "Centered floating card (max 680dp) with dimmed scrim keeping the screen visible behind it"
                        } else {
                            "Full-screen overlay filling the entire window (current UniversalSearchOverlay layout)"
                        },
                        checked = useFloatingDesktopPalette,
                        onCheckedChange = { useFloatingDesktopPalette = it }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PlaygroundSwitchRow(
                        title = "Show category filter chips",
                        subtitle = "All / Commands / Decks & Sets / Cards / Sessions / Settings / Help (Alt + 1–7)",
                        checked = showCategoryChips,
                        onCheckedChange = { showCategoryChips = it }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PlaygroundSwitchRow(
                        title = "Show inline quick-action pills on focused row",
                        subtitle = "Displays Study / Edit / New Session / Pin pills right on the active Deck/Set/Session row",
                        checked = showInlineActionPills,
                        onCheckedChange = { showInlineActionPills = it }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PlaygroundSwitchRow(
                        title = "Show keyboard legend footer",
                        subtitle = "Bottom hint bar summarizing arrows, Enter, Hold Del / Ctrl+⌫ clear, and Esc close",
                        checked = showFooterBar,
                        onCheckedChange = { showFooterBar = it }
                    )
                }
            }

            // Quick test instructions + Action log
            Card(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(dimensions.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Triggered Actions Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (actionLog.isNotEmpty()) {
                            TextButton(onClick = { actionLog.clear() }) { Text("Clear Log") }
                        }
                    }
                    if (actionLog.isEmpty()) {
                        Text(
                            text = "Open the palette above and try:\n" +
                                "• ↑ / ↓ + Enter on a Deck/Set (goes to Home location)\n" +
                                "• Alt + S / E / N / P on a highlighted Deck/Set for quick actions\n" +
                                "• Type '.' (no Shift!) to activate the Commands filter chip (Backspace returns to All)\n" +
                                "• Hold Delete (or Ctrl+Delete / Ctrl+Backspace) to clear the query\n" +
                                "• Press Esc at any time to close immediately",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        actionLog.forEachIndexed { idx, entry ->
                            Text(
                                text = "${idx + 1}. $entry",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (idx == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }

    if (paletteOpen) {
        CommandPalettePrototypeDialog(
            items = items,
            recentItems = recentIds.mapNotNull { id -> items.find { it.id == id } },
            recentSearches = recentQueries.toList(),
            initialFilter = initialFilter,
            useFloatingDesktopLayout = useFloatingDesktopPalette,
            showCategoryChips = showCategoryChips,
            showInlineActionPills = showInlineActionPills,
            showFooterBar = showFooterBar,
            onClearRecentItems = { recentIds.clear() },
            onClearRecentSearches = { recentQueries.clear() },
            onExecutePrimary = { item, usedQuery ->
                if (usedQuery.isNotBlank()) {
                    recentQueries.removeAll { it.equals(usedQuery.trim(), ignoreCase = true) }
                    recentQueries.add(0, usedQuery.trim())
                }
                recentIds.remove(item.id)
                recentIds.add(0, item.id)
                recordAction("${item.primaryActionVerb}: ${item.title}")
                paletteOpen = false
            },
            onExecuteSecondary = { item, action ->
                recentIds.remove(item.id)
                recentIds.add(0, item.id)
                recordAction("${action.actionVerb}: ${item.title} (Alt+${action.keyLabel})")
                paletteOpen = false
            },
            onDismiss = {
                recordAction("Closed palette (Esc)")
                paletteOpen = false
            }
        )
    }
}

@Composable
private fun PlaygroundSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        StudiareSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private sealed class PaletteRow {
    data class RecentItem(val item: PaletteItem) : PaletteRow()
    data class RecentQuery(val query: String) : PaletteRow()
    data class Result(val scored: ScoredPaletteItem) : PaletteRow()
}

@Composable
private fun CommandPalettePrototypeDialog(
    items: List<PaletteItem>,
    recentItems: List<PaletteItem>,
    recentSearches: List<String>,
    initialFilter: PaletteFilterChip,
    useFloatingDesktopLayout: Boolean,
    showCategoryChips: Boolean,
    showInlineActionPills: Boolean,
    showFooterBar: Boolean,
    onClearRecentItems: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onExecutePrimary: (PaletteItem, String) -> Unit,
    onExecuteSecondary: (PaletteItem, PaletteAction) -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val isDesktopWidth = LocalIsDesktopWidth.current
    val useFloating = useFloatingDesktopLayout && isDesktopWidth

    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(initialFilter) }
    var highlightedIndex by remember { mutableIntStateOf(0) }
    var deleteHeldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val inputFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val isCommandFilter = activeFilter == PaletteFilterChip.COMMANDS
    val scoredResults = remember(query, activeFilter, items) {
        rankPaletteItems(query, activeFilter, items)
    }

    val isBlankDefault = query.isBlank() && activeFilter == PaletteFilterChip.ALL
    val navigableRows: List<PaletteRow> = remember(isBlankDefault, recentItems, recentSearches, scoredResults) {
        if (isBlankDefault) {
            recentItems.map { PaletteRow.RecentItem(it) } + recentSearches.map { PaletteRow.RecentQuery(it) }
        } else {
            scoredResults.map { PaletteRow.Result(it) }
        }
    }

    LaunchedEffect(navigableRows.size, query, activeFilter) {
        highlightedIndex = if (navigableRows.isEmpty()) -1 else 0
    }

    LaunchedEffect(highlightedIndex, navigableRows.size) {
        if (highlightedIndex in navigableRows.indices) {
            // Account for optional section headers when scrolling in blank default mode
            val scrollTarget = if (isBlankDefault) {
                var offset = 0
                if (recentItems.isNotEmpty()) offset += 1 // "Recent items" header
                if (highlightedIndex >= recentItems.size && recentSearches.isNotEmpty()) {
                    offset += if (recentItems.isNotEmpty()) 2 else 1 // divider + "Recent searches" header
                }
                highlightedIndex + offset
            } else {
                highlightedIndex
            }
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == scrollTarget }
            if (!visible) {
                listState.animateScrollToItem(scrollTarget.coerceAtLeast(0))
            }
        }
    }

    val highlightedRow = navigableRows.getOrNull(highlightedIndex)
    val highlightedItem: PaletteItem? = when (highlightedRow) {
        is PaletteRow.RecentItem -> highlightedRow.item
        is PaletteRow.Result -> highlightedRow.scored.item
        else -> null
    }

    fun activateRow(row: PaletteRow) {
        when (row) {
            is PaletteRow.RecentItem -> onExecutePrimary(row.item, "")
            is PaletteRow.RecentQuery -> query = row.query
            is PaletteRow.Result -> onExecutePrimary(row.scored.item, query)
        }
    }

    val topPadding = rememberDesktopSafeDialogTopPadding()
    val chipKeys = remember {
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven)
    }

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = useFloating
        ),
        dismissOnScrimClick = useFloating,
        contentAlignment = if (useFloating) Alignment.TopCenter else Alignment.Center,
        scrimColor = if (useFloating) Color.Black.copy(alpha = 0.45f) else null
    ) {
        // Request focus INSIDE the AnimatedDialog window (with retry until attached) so typing,
        // arrow keys, and Esc work immediately without clicking into the dialog first.
        var dialogHasFocus by remember { mutableStateOf(false) }
        var dismissed by remember { mutableStateOf(false) }
        val dismissOnce = {
            if (!dismissed) {
                dismissed = true
                EscapeKeyGuard.suppressNextKeyUp = true
                onDismiss()
            }
        }
        val containerFocusRequester = remember { FocusRequester() }
        LaunchedEffect(dialogHasFocus) {
            if (!dialogHasFocus) {
                for (attempt in 0 until 6) {
                    if (attempt > 0) delay(40)
                    if (runCatching { inputFocusRequester.requestFocus() }.isSuccess) break
                    runCatching { containerFocusRequester.requestFocus() }
                }
            }
        }

        // Handle Esc / Back at EVERY Android 14+ Dialog layer so it closes immediately even while
        // focused inside OutlinedTextField (where IME / predictive-back can otherwise swallow Back):
        // 1. BackHandler for OnBackPressedDispatcher
        // 2. Dialog Window's OnBackInvokedDispatcher at PRIORITY_OVERLAY (API 33+)
        // 3. Dialog Window.Callback.dispatchKeyEvent for hardware KEYCODE_ESCAPE / KEYCODE_BACK
        BackHandler(enabled = true) { dismissOnce() }
        val dialogView = LocalView.current
        val dialogWindow = remember(dialogView) {
            var current: Any? = dialogView
            while (current != null) {
                if (current is DialogWindowProvider) return@remember current.window
                current = (current as? android.view.View)?.parent
            }
            null
        }
        DisposableEffect(dialogWindow) {
            val window = dialogWindow
            if (window == null) {
                onDispose {}
            } else {
                val originalCallback = window.callback
                if (originalCallback != null) {
                    window.callback = object : Window.Callback by originalCallback {
                        override fun dispatchKeyEvent(event: AndroidKeyEvent): Boolean {
                            val code = event.keyCode
                            if ((code == AndroidKeyEvent.KEYCODE_ESCAPE || code == AndroidKeyEvent.KEYCODE_BACK) &&
                                !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed
                            ) {
                                if (event.action == AndroidKeyEvent.ACTION_DOWN || event.action == AndroidKeyEvent.ACTION_UP) {
                                    dismissOnce()
                                }
                                return true
                            }
                            return originalCallback.dispatchKeyEvent(event)
                        }
                    }
                }
                val backCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OnBackInvokedCallback { dismissOnce() }.also { cb ->
                        window.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                            OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                            cb
                        )
                    }
                } else null
                onDispose {
                    if (originalCallback != null) {
                        window.callback = originalCallback
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backCallback != null) {
                        window.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback)
                    }
                }
            }
        }

        // When inline action pills are hidden, keep Alt+S/E/N/P/R/V registered in the dialog's
        // ShortcutRegistry so contextual shortcuts still work while typing in the search field.
        val dialogShortcutRegistry = LocalShortcutRegistry.current
        DisposableEffect(highlightedItem, showInlineActionPills, dialogShortcutRegistry) {
            val active = highlightedItem
            if (!showInlineActionPills && active != null && dialogShortcutRegistry != null) {
                val registered = active.secondaryActions.map { action ->
                    val fn: () -> Unit = { onExecuteSecondary(active, action) }
                    dialogShortcutRegistry.register(action.key, fn)
                    action.key to fn
                }
                onDispose {
                    registered.forEach { (k, fn) -> dialogShortcutRegistry.unregister(k, fn) }
                }
            } else {
                onDispose {}
            }
        }
        val shellModifier = if (useFloating) {
            Modifier
                .padding(top = topPadding + 48.dp, bottom = 32.dp, start = 24.dp, end = 24.dp)
                .widthIn(min = 360.dp, max = 680.dp)
                .heightIn(min = 240.dp, max = 620.dp)
                .fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        }

        val handlePaletteKey: (KeyEvent) -> Boolean = keyHandler@{ event ->
            val isMod = event.isCtrlPressed || event.isMetaPressed

            // Track hold-Delete (~320ms or key repeat) to clear the entire query while leaving Esc strictly to close.
            if (event.key == Key.Delete || event.key == Key.Backspace) {
                if (event.type == KeyEventType.KeyUp) {
                    deleteHeldJob?.cancel()
                    deleteHeldJob = null
                } else if (event.type == KeyEventType.KeyDown) {
                    if (isMod && query.isNotEmpty()) {
                        deleteHeldJob?.cancel()
                        deleteHeldJob = null
                        query = ""
                        return@keyHandler true
                    }
                    // Backspace on an empty query resets any active category chip (e.g. Commands) back to All.
                    if (event.key == Key.Backspace && !isMod && !event.isAltPressed && query.isEmpty() && activeFilter != PaletteFilterChip.ALL) {
                        activeFilter = PaletteFilterChip.ALL
                        return@keyHandler true
                    }
                    if (event.key == Key.Delete && query.isNotEmpty()) {
                        val repeatCount = (event.nativeKeyEvent as android.view.KeyEvent).repeatCount
                        if (repeatCount >= 1) {
                            deleteHeldJob?.cancel()
                            deleteHeldJob = null
                            query = ""
                            return@keyHandler true
                        }
                        if (deleteHeldJob == null) {
                            deleteHeldJob = coroutineScope.launch {
                                delay(320)
                                query = ""
                                deleteHeldJob = null
                            }
                        }
                        return@keyHandler true
                    }
                }
            }

            // Esc / Back ALWAYS closes immediately — even while focused inside the search text box
            // (intercepted pre-IME so Android's IME/text field never consumes Back/Esc first).
            if ((event.key == Key.Escape || event.key == Key.Back) && !isMod && !event.isAltPressed) {
                dismissOnce()
                return@keyHandler true
            }

            if (event.type != KeyEventType.KeyDown) return@keyHandler false

            // Alt + Backspace also clears the query immediately.
            if (event.isAltPressed && (event.key == Key.Backspace || event.key == Key.Delete) && query.isNotEmpty()) {
                query = ""
                return@keyHandler true
            }

            // Alt + contextual quick action on the currently highlighted row.
            if (event.isAltPressed && !isMod) {
                val activeItem = highlightedItem
                val matchedAction = activeItem?.secondaryActions?.firstOrNull { it.key == event.key }
                if (activeItem != null && matchedAction != null) {
                    onExecuteSecondary(activeItem, matchedAction)
                    return@keyHandler true
                }
                if (showCategoryChips) {
                    val chipIdx = chipKeys.indexOf(event.key)
                    if (chipIdx in PaletteFilterChip.entries.indices) {
                        activeFilter = PaletteFilterChip.entries[chipIdx]
                        return@keyHandler true
                    }
                }
                return@keyHandler false
            }

            if (isMod) return@keyHandler false

            when (event.key) {
                Key.DirectionDown -> {
                    if (navigableRows.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex + 1).coerceAtMost(navigableRows.lastIndex)
                    }
                    true
                }
                Key.DirectionUp -> {
                    if (navigableRows.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex - 1).coerceAtLeast(0)
                    }
                    true
                }
                Key.Enter, Key.NumPadEnter -> {
                    val target = highlightedRow ?: navigableRows.firstOrNull()
                    if (target != null) {
                        activateRow(target)
                        true
                    } else false
                }
                else -> false
            }
        }

        Surface(
            modifier = shellModifier
                .onFocusChanged { dialogHasFocus = it.hasFocus }
                .onPreInterceptKeyBeforeSoftKeyboard(handlePaletteKey)
                .onPreviewKeyEvent(handlePaletteKey)
                .focusRequester(containerFocusRequester)
                .focusable(),
            shape = if (useFloating) RoundedCornerShape(dimensions.cornerRadiusLarge) else RoundedCornerShape(0.dp),
            color = if (useFloating) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
            tonalElevation = if (useFloating) 8.dp else 0.dp,
            shadowElevation = if (useFloating) 16.dp else 0.dp,
            border = if (useFloating) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (useFloating) it
                        else it.fillMaxSize()
                            .padding(top = topPadding)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    }
            ) {
                // Search header row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = dimensions.paddingMedium,
                            vertical = if (useFloating) dimensions.paddingSmall else dimensions.paddingMedium
                        )
                ) {
                    if (!useFloating) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.hintBadge("Esc")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.back))
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { incoming ->
                            // Leading '.' on an empty search box activates the Commands filter chip
                            // (no Shift needed!) without leaving a stray '.' in the query.
                            if (query.isEmpty() && incoming == "." && activeFilter != PaletteFilterChip.COMMANDS) {
                                activeFilter = PaletteFilterChip.COMMANDS
                            } else {
                                query = incoming
                            }
                        },
                        placeholder = {
                            Text(
                                text = if (isCommandFilter) "Run a command..." else "Search or type '.' for commands...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCommandFilter) Icons.Default.Terminal else Icons.Default.Search,
                                contentDescription = null,
                                tint = if (isCommandFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                TooltipIconButton(
                                    description = "Clear (Hold Delete / Ctrl+⌫)",
                                    onClick = {
                                        query = ""
                                        runCatching { inputFocusRequester.requestFocus() }
                                    },
                                    modifier = Modifier.hintBadge("Del")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = getText(R.string.clear))
                                }
                            }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(inputFocusRequester)
                    )
                }

                // Optional Category Filter Chips (with leading checkmark on selected chip)
                AnimatedVisibility(visible = showCategoryChips) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = dimensions.paddingMedium, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaletteFilterChip.entries.forEachIndexed { idx, chip ->
                            val selected = activeFilter == chip
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    activeFilter = chip
                                    runCatching { inputFocusRequester.requestFocus() }
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else null,
                                label = { Text(chip.label, maxLines = 1) },
                                modifier = Modifier.withShortcut(chipKeys[idx], "${idx + 1}", centerOnTarget = true) {
                                    activeFilter = chip
                                    runCatching { inputFocusRequester.requestFocus() }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Results / Recents list
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (navigableRows.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBlankDefault) "Start typing to search or type '.' for commands"
                                else "No matching results for \"$query\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = dimensions.paddingSmall)
                        ) {
                            if (isBlankDefault) {
                                if (recentItems.isNotEmpty()) {
                                    item(key = "hdr:recent_items") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Recent items",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = onClearRecentItems) { Text("Clear") }
                                        }
                                    }
                                    itemsIndexed(recentItems, key = { _, it -> "recent:${it.id}" }) { idx, item ->
                                        PaletteResultRowView(
                                            item = item,
                                            scored = null,
                                            isHighlighted = highlightedIndex == idx,
                                            showInlineActions = showInlineActionPills,
                                            onClick = { onExecutePrimary(item, "") },
                                            onActionClick = { action -> onExecuteSecondary(item, action) }
                                        )
                                    }
                                }
                                if (recentSearches.isNotEmpty()) {
                                    if (recentItems.isNotEmpty()) {
                                        item(key = "div:recent") {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = dimensions.paddingMedium, vertical = 4.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                        }
                                    }
                                    item(key = "hdr:recent_queries") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Recent searches",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = onClearRecentSearches) { Text("Clear") }
                                        }
                                    }
                                    itemsIndexed(recentSearches, key = { _, q -> "q:$q" }) { qIdx, qText ->
                                        val flatIdx = recentItems.size + qIdx
                                        val isHighlighted = highlightedIndex == flatIdx
                                        val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = dimensions.paddingSmall, vertical = 2.dp)
                                                .clip(rowShape)
                                                .background(if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                                .then(if (isHighlighted) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, rowShape) else Modifier)
                                                .clickable { query = qText }
                                                .padding(horizontal = dimensions.paddingMedium, vertical = 10.dp)
                                        ) {
                                            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Text(qText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                            if (isHighlighted) {
                                                Text(
                                                    text = "↵ Fill query",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(scoredResults, key = { _, it -> "res:${it.item.id}" }) { idx, scored ->
                                    PaletteResultRowView(
                                        item = scored.item,
                                        scored = scored,
                                        isHighlighted = highlightedIndex == idx,
                                        showInlineActions = showInlineActionPills,
                                        onClick = { onExecutePrimary(scored.item, query) },
                                        onActionClick = { action -> onExecuteSecondary(scored.item, action) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Optional Footer Shortcut Bar
                if (showFooterBar) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = dimensions.paddingMedium, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val primaryHint = highlightedItem?.primaryActionVerb ?: "Open"
                        val secondarySummary = highlightedItem?.secondaryActions
                            ?.joinToString(" · ") { "Alt+${it.keyLabel} ${it.label}" }
                            .orEmpty()
                        Text(
                            text = buildString {
                                append("↑↓ Navigate · ↵ $primaryHint")
                                if (secondarySummary.isNotEmpty()) append(" · $secondarySummary")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Hold Del / Ctrl+⌫ Clear · Esc Close",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteResultRowView(
    item: PaletteItem,
    scored: ScoredPaletteItem?,
    isHighlighted: Boolean,
    showInlineActions: Boolean,
    onClick: () -> Unit,
    onActionClick: (PaletteAction) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimensions.paddingSmall, vertical = 2.dp)
            .clip(rowShape)
            .background(
                if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .then(
                if (isHighlighted) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, rowShape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = dimensions.paddingMedium, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = iconForPaletteType(item.type),
                contentDescription = null,
                tint = if (item.type == PaletteItemType.COMMAND || isHighlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val titleAnnotated = if (scored?.matchText == item.title && scored.matchRange != null) {
                        highlightTextRange(item.title, scored.matchRange)
                    } else {
                        AnnotatedString(item.title)
                    }
                    Text(
                        text = titleAnnotated,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isPinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                        color = if (item.type == PaletteItemType.COMMAND) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = item.type.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.type == PaletteItemType.COMMAND) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (item.subtitle.isNotBlank()) {
                    val subtitleAnnotated = if (scored?.matchText == item.subtitle && scored.matchRange != null) {
                        highlightTextRange(item.subtitle, scored.matchRange)
                    } else {
                        AnnotatedString(item.subtitle)
                    }
                    Text(
                        text = subtitleAnnotated,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.breadcrumb.isNotBlank()) {
                    Text(
                        text = item.breadcrumb,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isHighlighted) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "↵",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Inline quick-action pills shown on the currently highlighted row
        if (isHighlighted && showInlineActions && item.secondaryActions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item.secondaryActions.forEach { action ->
                    Surface(
                        shape = RoundedCornerShape(dimensions.cornerRadiusSmall),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(dimensions.cornerRadiusSmall))
                            .clickable { onActionClick(action) }
                            .withShortcut(action.key, action.keyLabel, centerOnTarget = true) {
                                onActionClick(action)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Alt+${action.keyLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun highlightTextRange(text: String, range: IntRange): AnnotatedString = buildAnnotatedString {
    val start = range.first.coerceIn(0, text.length)
    val endExclusive = (range.last + 1).coerceIn(start, text.length)
    append(text.substring(0, start))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(text.substring(start, endExclusive))
    }
    append(text.substring(endExclusive))
}
