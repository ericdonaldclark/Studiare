package net.ericclark.studiare

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.nativeKeyCode
import net.ericclark.studiare.screens.UI_Components.sessionOptionScreens

/**
 * Every screen that can report keyboard shortcuts to [KeyboardShortcutsDialog]. Used to filter
 * the dialog down to just the current screen's shortcuts. [OTHER] is the fallback for screens
 * with no shortcuts of their own (they still see the always-shown Global entries).
 */
enum class ShortcutScreen {
    DECKS, SETS, DECK_EDITOR, SETTINGS, PINNED, RECENTS, COLLECTIONS,
    // TYPING_SCORED was QUIZ_FLASHCARD — a misleading name (it was never actually shared with
    // List's FlashcardQuizScreen/LIST_QUIZ despite the name; confirmed via full-codebase grep its
    // only usage was Typing's graded screen). Renamed alongside SessionMode.QUIZ -> TYPING_SCORED.
    STUDY_HUB, STUDY_COMPLETION, FLASHCARD, TYPING_SCORED, LIST_QUIZ, MULTIPLE_CHOICE,
    MATCHING, MEMORY, TYPING, ANAGRAM, HANGMAN, CROSSWORD, WORD_SEARCH,
    FREEFORM, AUDIO, LISTEN_TYPE, SEE_SPEAK, HEAR_MATCH, OTHER
}

/**
 * Describes a shortcut whose single base key can be rebound from Settings → Keyboard.
 * [modifierPrefix] (e.g. "Alt", "Ctrl") is kept fixed — only the base key itself is remappable,
 * since that covers every remappable shortcut in the app today (all are either bare or carry
 * exactly one fixed modifier) without the added complexity of remapping modifiers too.
 */
data class RemapSpec(
    val defaultKey: Key,
    val modifierPrefix: String? = null
)

/**
 * One documented shortcut. [screens] is the set of screens it's active on; an empty set means
 * it's global (always shown, on every screen, in every filter mode). [id] is a stable identity
 * used both as a list key and, for [remappable] entries, as the key into the user's remap
 * preferences. Shortcuts with no [remappable] spec (multi-key alternatives like "Esc / Backspace",
 * ranges like "1-9"/"A-Z", or gameplay keys embedded in many duplicated per-mode handlers) are
 * fixed — shown for reference but not rebindable, since remapping them meaningfully would need a
 * much larger change to the handlers that already branch on several keys at once. A fixed entry
 * that occupies one or two literal (non-range) keys can still list them in [fixedKeys] purely so
 * remapping *other* shortcuts can detect a collision with it — ranges/generic entries ("1-9",
 * "Arrow Keys") deliberately leave this empty, since they're not a specific key to collide with.
 */
data class ShortcutEntry(
    val id: String,
    val action: String,
    val keys: String,
    val category: String,
    val screens: Set<ShortcutScreen> = emptySet(),
    val remappable: RemapSpec? = null,
    val fixedKeys: List<RemapSpec> = emptyList()
)

/** What [entry] currently occupies: one binding for a remappable entry, or its [fixedKeys]. */
private fun currentBindings(entry: ShortcutEntry, remaps: Map<String, Long>): List<RemapSpec> {
    val spec = entry.remappable
    if (spec != null) {
        val key = remaps[entry.id]?.let { Key(it) } ?: spec.defaultKey
        return listOf(RemapSpec(key, spec.modifierPrefix))
    }
    return entry.fixedKeys
}

/**
 * Every other shortcut that would stop being reachable (or become ambiguous) if [id] were bound
 * to [candidateKey] with [candidateModifier] — same key + same modifier, on a screen [id] is
 * also active on (or either is global). Call this *before* committing a remap.
 */
fun findShortcutConflicts(
    remaps: Map<String, Long>,
    id: String,
    candidateKey: Key,
    candidateModifier: String?
): List<ShortcutEntry> {
    val changing = allShortcuts.firstOrNull { it.id == id } ?: return emptyList()
    return allShortcuts.filter { other ->
        other.id != id &&
            (changing.screens.isEmpty() || other.screens.isEmpty() || changing.screens.any { it in other.screens }) &&
            currentBindings(other, remaps).any { it.modifierPrefix == candidateModifier && it.defaultKey == candidateKey }
    }
}

/** A short, human-readable name for any [Key], used both for badges and the remap picker. */
fun Key.displayLabel(): String {
    val raw = android.view.KeyEvent.keyCodeToString(this.nativeKeyCode)
    return raw.removePrefix("KEYCODE_").replace('_', ' ')
}

/** What a [ShortcutEntry] should currently display, honoring any user remap. */
fun ShortcutEntry.displayKeys(remaps: Map<String, Long>): String {
    val spec = remappable ?: return keys
    val key = remaps[id]?.let { Key(it) } ?: spec.defaultKey
    val label = key.displayLabel()
    return if (spec.modifierPrefix != null) "${spec.modifierPrefix} + $label" else label
}

/** The key currently bound to [id] (remapped if the user changed it, else [default]). */
fun resolveShortcutKey(remaps: Map<String, Long>, id: String, default: Key): Key =
    remaps[id]?.let { Key(it) } ?: default

/**
 * The user's shortcut remaps, as {shortcut id -> key code}, provided once near the app root
 * (see MainActivity) so any composable that dispatches a remappable shortcut can cheaply read
 * the current binding without threading the ViewModel through every call site.
 */
val LocalShortcutRemaps = compositionLocalOf<Map<String, Long>> { emptyMap() }

// Shared by every "flip a card" study mode: practice Flashcard, the flip-quiz variant, Multiple
// Choice, the list-picker quiz, and Typing/Anagram/Hangman (each layers its own extra entries
// on top of this common set).
private val cardFlipScreens = setOf(
    ShortcutScreen.FLASHCARD, ShortcutScreen.TYPING_SCORED, ShortcutScreen.LIST_QUIZ,
    ShortcutScreen.MULTIPLE_CHOICE, ShortcutScreen.TYPING, ShortcutScreen.ANAGRAM, ShortcutScreen.HANGMAN
)

val allShortcuts: List<ShortcutEntry> = listOf(
    // ── Global (every screen) ──────────────────────────────────────────────
    ShortcutEntry("global.hint_overlay", "Show Hint Overlay", "Alt (Hold)", "Global"),
    ShortcutEntry("global.show_dialog", "Show Keyboard Shortcuts", "Alt + K", "Global", remappable = RemapSpec(Key.K, "Alt")),
    ShortcutEntry("global.go_back", "Go Back / Up", "Esc / Backspace", "Global", fixedKeys = listOf(RemapSpec(Key.Escape), RemapSpec(Key.Backspace))),
    ShortcutEntry("global.go_home", "Go Home", "Ctrl + H / Ctrl + 1", "Global", remappable = RemapSpec(Key.H, "Ctrl")),
    ShortcutEntry("global.open_pinned", "Open Pinned", "Ctrl + 2", "Global", fixedKeys = listOf(RemapSpec(Key.Two, "Ctrl"))),
    ShortcutEntry("global.open_recents", "Open Recents", "Ctrl + 3", "Global", fixedKeys = listOf(RemapSpec(Key.Three, "Ctrl"))),
    ShortcutEntry("global.open_settings", "Open Settings", "Ctrl + S / Ctrl + , / Ctrl + 4", "Global", fixedKeys = listOf(RemapSpec(Key.S, "Ctrl"), RemapSpec(Key.Comma, "Ctrl"), RemapSpec(Key.Four, "Ctrl"))),
    ShortcutEntry("global.universal_search", "Universal Search", "Ctrl + K", "Global", fixedKeys = listOf(RemapSpec(Key.K, "Ctrl"))),
    ShortcutEntry("global.focus_dock", "Focus Global Dock", "Ctrl + D", "Global", fixedKeys = listOf(RemapSpec(Key.D, "Ctrl"))),
    ShortcutEntry("global.open_options_sheet", "Open / Close Options Side Sheet", "Alt + O", "Global"),
    ShortcutEntry("global.focus_docked_sheet", "Focus / Leave Docked Side Sheet", "Alt + ← / →", "Global"),
    ShortcutEntry("global.sheet_switch_tabs", "Switch Side Sheet Tabs", "[ / ] / Ctrl + Tab", "Global"),
    ShortcutEntry("global.dialogs_nav", "Navigate & Close Dialogs", "Arrow Keys / Enter / Esc", "Global"),
    ShortcutEntry("global.select_all", "Select All (Multi-Select Mode)", "Ctrl + A", "Global", fixedKeys = listOf(RemapSpec(Key.A, "Ctrl"))),

    // ── Decks ───────────────────────────────────────────────────────────────
    ShortcutEntry("decks.navigate_tiles", "Navigate Decks, Sets & Sessions", "Arrow Keys", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.quick_open_grid", "Focus / Study Deck (Tiles View)", "1-9 / Alt + 1-9", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.quick_open_tree", "Focus / Expand Deck (Tree View)", "1-9 / Alt + 1-9", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_study", "Study / Resume Focused Item", "Enter", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_expand", "Expand / Collapse or Open Pane (Tree)", "Space", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_sets", "Manage / Create Set (Focused)", "S", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_new_session", "New Session / Copy Session (Tree)", "C", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_edit", "Edit / Rename (Focused)", "E", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_pin", "Pin / Unpin (Focused)", "P", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_restart_session", "Restart Saved Session (Tree)", "R", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_session_info", "Session Details (Tree)", "I", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_delete", "Delete (Focused)", "D / Delete", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_menu", "Open Menu (Focused)", "M", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.focused_select", "Toggle Select (Focused)", "X", "Decks", setOf(ShortcutScreen.DECKS)),
    ShortcutEntry("decks.create_new", "Create New Deck", "N", "Decks", setOf(ShortcutScreen.DECKS), RemapSpec(Key.N)),
    ShortcutEntry("decks.sort", "Open Options", "Alt + O", "Decks", setOf(ShortcutScreen.DECKS), RemapSpec(Key.O, "Alt")),
    ShortcutEntry("decks.import", "Import Decks", "Alt + I", "Decks", setOf(ShortcutScreen.DECKS), RemapSpec(Key.I, "Alt")),
    ShortcutEntry("decks.export", "Export Decks", "Alt + E", "Decks", setOf(ShortcutScreen.DECKS), RemapSpec(Key.E, "Alt")),
    ShortcutEntry("decks.settings", "Open Settings", "Alt + S", "Decks", setOf(ShortcutScreen.DECKS), RemapSpec(Key.S, "Alt")),

    // ── Sets ────────────────────────────────────────────────────────────────
    ShortcutEntry("sets.navigate_tiles", "Navigate Sets & Sub-Sets", "Arrow Keys", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.quick_focus", "Focus / Study Set", "1-9 / Alt + 1-9", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_study", "Study Focused Set", "Enter / Space", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_sets", "Manage Sub-Sets (Focused)", "S", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_edit", "Edit Set (Focused)", "E", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_pin", "Pin / Unpin Set (Focused)", "P", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_delete", "Delete Set (Focused)", "D / Delete", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_menu", "Open Menu (Focused)", "M", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.focused_select", "Toggle Select (Focused)", "X", "Sets", setOf(ShortcutScreen.SETS)),
    ShortcutEntry("sets.open_create_menu", "Open Create-Set Menu", "N", "Sets", setOf(ShortcutScreen.SETS), RemapSpec(Key.N)),
    ShortcutEntry("sets.automatic", "Automatic (Filter & Sort)", "Alt + A", "Sets", setOf(ShortcutScreen.SETS), RemapSpec(Key.A, "Alt")),
    ShortcutEntry("sets.manual", "Manual (Pick & Choose)", "Alt + M", "Sets", setOf(ShortcutScreen.SETS), RemapSpec(Key.M, "Alt")),
    ShortcutEntry("sets.clone", "Clone Entire Deck", "Alt + C", "Sets", setOf(ShortcutScreen.SETS), RemapSpec(Key.C, "Alt")),
    ShortcutEntry("sets.delete_all", "Delete All Sets", "Alt + Del", "Sets", setOf(ShortcutScreen.SETS), RemapSpec(Key.Delete, "Alt")),

    // ── Deck Editor ─────────────────────────────────────────────────────────
    ShortcutEntry("deck_editor.navigate_cards", "Navigate Card Grid (Simple Editor)", "Arrow Keys", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.quick_focus", "Focus / Preview Card (Simple Editor)", "1-9", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_preview", "Preview Focused Card", "Enter / Space", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_edit", "Edit Focused Card", "E", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_pin", "Pin / Unpin Focused Card", "P", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_known", "Toggle Known (Focused Card)", "K", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_delete", "Delete Focused Card", "D / Delete", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.focused_select", "Toggle Select / Multi-Select", "X / Alt + X", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.new_card", "Add New Card (Simple Editor)", "N", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.filter", "Filter Cards", "F / Ctrl + F", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.bulk_switch", "Switch Editor Mode (Simple / Bulk)", "B / Alt + B", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.save_ctrl", "Save Deck / Card / Rich Text", "Ctrl + S / Ctrl + Enter", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.add_more", "Add More (Create Card Dialog)", "Ctrl + Shift + Enter", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.bulk_jump_cards", "Jump Previous / Next Card (Bulk Editor)", "Ctrl + Up / Down", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.card_dialog_actions", "Pin / Known / Tags / Delete / Menu (Card Edit)", "Alt + P / K / T / D / M", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.card_viewer_flip", "Flip / Expand / Close Card Viewer", "Space / F / Esc", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    ShortcutEntry("deck_editor.rich_text", "Bold / Italic / Underline (Rich Text)", "Ctrl + B / I / U", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR)),
    // id/key kept as-is (cards are added automatically now) so any existing user remap still applies to Save.
    ShortcutEntry("deck_editor.add_card", "Save", "Alt + N", "Deck Editor", setOf(ShortcutScreen.DECK_EDITOR), RemapSpec(Key.N, "Alt")),

    // ── Settings ────────────────────────────────────────────────────────────
    ShortcutEntry("settings.navigate_categories", "Navigate Categories", "Up / Down Arrows", "Settings", setOf(ShortcutScreen.SETTINGS)),
    ShortcutEntry("settings.enter_category", "Open Category / Focus Settings Pane", "Enter / Right Arrow", "Settings", setOf(ShortcutScreen.SETTINGS)),
    ShortcutEntry("settings.jump_to_category", "Jump to Category", "1-9 / Alt + 1-9", "Settings", setOf(ShortcutScreen.SETTINGS)),

    // ── Pinned ──────────────────────────────────────────────────────────────
    ShortcutEntry("pinned.navigate_tiles", "Navigate Pinned Carousels", "Arrow Keys", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.quick_focus", "Focus / Open Pinned Item", "1-9", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_open", "Study / Resume / View (Focused)", "Enter / Space", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_edit", "Edit / Rename (Focused)", "E", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_sets", "Manage Sets (Focused Deck/Set)", "S", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_info", "Session Details (Focused)", "I", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_copy", "Copy Session / Change Preset Deck", "C", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_restart", "Restart Session / Rename Preset", "R", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_unpin", "Unpin (Focused)", "P", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_delete", "Delete / Unpin (Focused)", "D / Delete", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_menu", "Open Menu (Focused)", "M", "Pinned", setOf(ShortcutScreen.PINNED)),
    ShortcutEntry("pinned.focused_select", "Toggle Select (Focused)", "X", "Pinned", setOf(ShortcutScreen.PINNED)),

    // ── Recents ─────────────────────────────────────────────────────────────
    ShortcutEntry("recents.navigate_sessions", "Navigate Recent Sessions", "Up / Down Arrows", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.open_session", "Focus / Open Recent Session", "1-9 / Alt + 1-9", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_resume", "Resume Session (Focused)", "Enter / Space", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_info", "Session Details (Focused)", "I", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_copy", "Copy Session (Focused)", "C", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_restart", "Restart Session (Focused)", "R", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_rename", "Rename Session (Focused)", "E", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_pin", "Pin / Unpin Session (Focused)", "P", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_delete", "Delete Session (Focused)", "D / Delete", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_menu", "Open Menu (Focused)", "M", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.focused_select", "Toggle Select (Focused)", "X", "Recents", setOf(ShortcutScreen.RECENTS)),
    ShortcutEntry("recents.toggle_hidden", "Toggle Hidden Sessions", "H", "Recents", setOf(ShortcutScreen.RECENTS)),

    // ── Collections ─────────────────────────────────────────────────────────
    ShortcutEntry("collections.navigate", "Navigate Collections & Decks", "Arrow Keys", "Collections", setOf(ShortcutScreen.COLLECTIONS)),
    ShortcutEntry("collections.toggle", "Focus / Expand Collection", "1-9 / Alt + 1-9", "Collections", setOf(ShortcutScreen.COLLECTIONS)),
    ShortcutEntry("collections.activate", "Expand / Toggle Deck Assignment", "Enter / Space", "Collections", setOf(ShortcutScreen.COLLECTIONS)),
    ShortcutEntry("collections.new", "Create New Collection", "N", "Collections", setOf(ShortcutScreen.COLLECTIONS)),
    ShortcutEntry("collections.rename", "Rename Collection (Focused)", "E", "Collections", setOf(ShortcutScreen.COLLECTIONS)),
    ShortcutEntry("collections.delete", "Delete Collection (Focused)", "D / Delete", "Collections", setOf(ShortcutScreen.COLLECTIONS)),

    // ── Study Completion ────────────────────────────────────────────────────
    ShortcutEntry("completion.navigate", "Navigate Action Buttons", "Arrow Keys", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.activate", "Activate Focused Button", "Enter / Space", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.restart", "Restart Session", "R", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.review_missed", "Review Missed Cards", "M", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.new_session", "New Session", "N", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.back_sessions", "Back to Sessions", "B / Esc", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.back_home", "Back to Home", "H", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.keep", "Toggle Keep Session", "K", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),
    ShortcutEntry("completion.pin", "Toggle Pin Session", "P", "Study Completion", setOf(ShortcutScreen.STUDY_COMPLETION)),

    // ── Study Sessions (the "start a session" hub for a deck) ──────────────
    ShortcutEntry("study_hub.navigate_tiles", "Navigate Sessions & Presets", "Arrow Keys", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.quick_focus", "Focus / Resume Session or Preset", "1-9", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_resume", "Resume / Start Focused Tile", "Enter / Space", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_info", "Session Details (Focused)", "I", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_edit", "Rename Session / Edit Preset", "E", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_copy", "Copy Session / Change Preset Deck", "C", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_restart", "Restart Session / Rename Preset", "R", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_pin", "Pin / Unpin (Focused)", "P", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_delete", "Delete Session / Unpin Preset", "D / Delete", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_menu", "Open Menu (Focused)", "M", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.focused_select", "Toggle Select (Focused)", "X", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.new_session", "Create New Session", "N", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB)),
    ShortcutEntry("study_hub.start_learn", "Start Learn", "L", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.L)),
    ShortcutEntry("study_hub.start_study", "Start Study (Practice)", "P", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.P)),
    ShortcutEntry("study_hub.start_quiz", "Start Quiz", "Q", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.Q)),
    ShortcutEntry("study_hub.start_game", "Start Game", "G", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.G)),
    ShortcutEntry("study_hub.start_spaced_repetition", "Start Guided", "S", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.S)),
    ShortcutEntry("study_hub.delete_all_sessions", "Delete All Sessions", "Alt + Del", "Study Sessions", setOf(ShortcutScreen.STUDY_HUB), RemapSpec(Key.Delete, "Alt")),

    // ── Study Sessions (General) — shared across the card-flip modes ───────
    ShortcutEntry("study_general.flip_next", "Flip / Next Card", "Space / Enter", "Study Sessions (General)", cardFlipScreens),
    ShortcutEntry("flashcard.flip_arrows", "Flip Card", "Up / Down Arrows", "Flashcard", setOf(ShortcutScreen.FLASHCARD)),
    ShortcutEntry("study_general.previous", "Previous Card", "Left Arrow", "Study Sessions (General)", cardFlipScreens),
    ShortcutEntry("study_general.mark_known", "Mark Known / Unknown", "K / U", "Study Sessions (General)", cardFlipScreens),
    ShortcutEntry("study_general.rate_difficulty", "Rate Difficulty", "1 - 5 / Alt + 1 - 5", "Study Sessions (General)", cardFlipScreens),
    ShortcutEntry("study_general.edit_card", "Edit Current Card", "Alt + E", "Study Sessions (General)", sessionOptionScreens),
    ShortcutEntry("session.options", "Session Options", "Alt + O", "Study Sessions (General)", sessionOptionScreens, RemapSpec(Key.O, "Alt")),

    // ── Multiple Choice ─────────────────────────────────────────────────────
    ShortcutEntry("mc.select_option", "Select Option", "1-9 / Arrow Keys + Enter", "Multiple Choice", setOf(ShortcutScreen.MULTIPLE_CHOICE)),

    // ── Hear & Match ────────────────────────────────────────────────────────
    ShortcutEntry("hear_match.arm_play", "Arm & Play Audio Option", "1-9 / Arrow Keys + Space", "Hear & Match", setOf(ShortcutScreen.HEAR_MATCH)),
    ShortcutEntry("hear_match.replay", "Replay Armed Option", "R", "Hear & Match", setOf(ShortcutScreen.HEAR_MATCH)),
    ShortcutEntry("hear_match.submit", "Submit Armed Option", "Enter / Space", "Hear & Match", setOf(ShortcutScreen.HEAR_MATCH)),
    ShortcutEntry("hear_match.next", "Next / Previous Card", "Enter / Left / Right Arrows", "Hear & Match", setOf(ShortcutScreen.HEAR_MATCH)),
    ShortcutEntry("hear_match.rate", "Rate Difficulty / Known", "1-5 / K", "Hear & Match", setOf(ShortcutScreen.HEAR_MATCH)),

    // ── Listen & Type / Speech-to-Text ──────────────────────────────────────
    ShortcutEntry("listen_type.replay", "Replay Audio", "Alt + R / R", "Listen & Type", setOf(ShortcutScreen.LISTEN_TYPE)),
    ShortcutEntry("listen_type.submit", "Submit Answer / Select Choice", "Enter / 1-9 / Arrow Keys", "Listen & Type", setOf(ShortcutScreen.LISTEN_TYPE)),
    ShortcutEntry("listen_type.reveal", "Get Answer", "Alt + G", "Listen & Type", setOf(ShortcutScreen.LISTEN_TYPE)),
    ShortcutEntry("listen_type.next", "Next / Previous Card", "Enter / Left / Right Arrows", "Listen & Type", setOf(ShortcutScreen.LISTEN_TYPE)),
    ShortcutEntry("listen_type.rate", "Rate Difficulty / Known", "1-5 / K", "Listen & Type", setOf(ShortcutScreen.LISTEN_TYPE)),

    // ── Listen & Speak / Text-to-Speech ─────────────────────────────────────
    ShortcutEntry("see_speak.mic", "Tap to Speak (Mic)", "Space / M / Alt + Space", "Listen & Speak", setOf(ShortcutScreen.SEE_SPEAK)),
    ShortcutEntry("see_speak.replay", "Replay Prompt Audio", "R / Alt + R", "Listen & Speak", setOf(ShortcutScreen.SEE_SPEAK)),
    ShortcutEntry("see_speak.primary", "Get Answer / I Said It", "Enter / Alt + G", "Listen & Speak", setOf(ShortcutScreen.SEE_SPEAK)),
    ShortcutEntry("see_speak.next", "Next / Previous Card", "Enter / Left / Right Arrows", "Listen & Speak", setOf(ShortcutScreen.SEE_SPEAK)),
    ShortcutEntry("see_speak.rate", "Rate Difficulty / Known", "1-5 / K", "Listen & Speak", setOf(ShortcutScreen.SEE_SPEAK)),

    // ── List-Picker Quiz ────────────────────────────────────────────────────
    ShortcutEntry("list_quiz.navigate", "Navigate List", "Up / Down Arrows", "List-Picker Quiz", setOf(ShortcutScreen.LIST_QUIZ)),
    ShortcutEntry("list_quiz.jump_to_letter", "Jump to Letter", "A-Z", "List-Picker Quiz", setOf(ShortcutScreen.LIST_QUIZ)),
    ShortcutEntry("list_quiz.confirm", "Confirm Selection", "Enter", "List-Picker Quiz", setOf(ShortcutScreen.LIST_QUIZ)),
    ShortcutEntry("list_quiz.reveal", "Reveal Answer", "Space", "List-Picker Quiz", setOf(ShortcutScreen.LIST_QUIZ)),

    // ── Typing / Anagram / Hangman — reveal/submit on top of the general set ─
    ShortcutEntry("typing.submit", "Submit Answer", "Enter", "Typing", setOf(ShortcutScreen.TYPING, ShortcutScreen.TYPING_SCORED)),
    ShortcutEntry("anagram.reveal", "Reveal Answer", "Enter", "Anagram", setOf(ShortcutScreen.ANAGRAM)),
    ShortcutEntry("hangman.reveal", "Reveal Answer", "Enter", "Hangman", setOf(ShortcutScreen.HANGMAN)),

    // ── Matching ────────────────────────────────────────────────────────────
    ShortcutEntry("matching.navigate", "Navigate Item", "Up / Down Arrows", "Matching", setOf(ShortcutScreen.MATCHING)),
    ShortcutEntry("matching.switch_column", "Switch Column", "Left / Right Arrows", "Matching", setOf(ShortcutScreen.MATCHING)),
    ShortcutEntry("matching.select", "Select Tile", "Space / Enter", "Matching", setOf(ShortcutScreen.MATCHING)),

    // ── Memory ──────────────────────────────────────────────────────────────
    ShortcutEntry("memory.navigate", "Navigate Grid", "Arrow Keys", "Memory", setOf(ShortcutScreen.MEMORY)),
    ShortcutEntry("memory.select", "Select Tile", "Space / Enter", "Memory", setOf(ShortcutScreen.MEMORY)),
    ShortcutEntry("memory.undo", "Deselect / Undo Pick", "Esc / Backspace", "Memory", setOf(ShortcutScreen.MEMORY)),
    ShortcutEntry("memory.new_round", "Start New Round (When Complete)", "Space / Enter", "Memory", setOf(ShortcutScreen.MEMORY)),

    // ── Crossword ───────────────────────────────────────────────────────────
    ShortcutEntry("crossword.jump_to_clue", "Jump to Clue", "/ / Ctrl + J", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.toggle_clue_focus", "Toggle Clue List Focus", "Alt + C", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.switch_tabs", "Switch Across/Down Tabs", "Tab", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.navigate_clues", "Navigate Clue List", "Up / Down Arrows", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.hint", "Get Hint", "H", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.hint_full", "Get Full-Word Hint", "Shift + H", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.unfocus_clues", "Unfocus Clue List", "Enter / Esc", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.move_cursor", "Move Cursor (Grid)", "Arrow Keys", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.clear_letter", "Clear Letter", "Backspace / Delete", "Crossword", setOf(ShortcutScreen.CROSSWORD)),
    ShortcutEntry("crossword.switch_direction", "Switch Across/Down (At Intersection)", "Enter", "Crossword", setOf(ShortcutScreen.CROSSWORD)),

    // ── Word Search ─────────────────────────────────────────────────────────
    ShortcutEntry("word_search.toggle_clue_focus", "Toggle Clue List Focus", "Alt + C", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),
    ShortcutEntry("word_search.navigate_clues", "Navigate Clue List", "Arrow Keys", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),
    ShortcutEntry("word_search.select_word", "Select Word (List Focused)", "Enter", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),
    ShortcutEntry("word_search.move_cursor", "Move Cursor (Grid)", "Arrow Keys", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),
    ShortcutEntry("word_search.select_range", "Start/End Selection", "Space / Enter", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),
    ShortcutEntry("word_search.cancel", "Cancel Selection / Hide Cursor", "Esc", "Word Search", setOf(ShortcutScreen.WORD_SEARCH)),

    // ── Audio ───────────────────────────────────────────────────────────────
    ShortcutEntry("audio.play_pause", "Play / Pause", "Space", "Audio", setOf(ShortcutScreen.AUDIO)),
    ShortcutEntry("audio.advance", "Reveal / Advance", "Enter", "Audio", setOf(ShortcutScreen.AUDIO)),
    ShortcutEntry("audio.skip", "Previous / Next Prompt", "Left / Right Arrows", "Audio", setOf(ShortcutScreen.AUDIO)),
    ShortcutEntry("audio.rate_difficulty", "Rate Difficulty", "1 - 5", "Audio", setOf(ShortcutScreen.AUDIO)),
    ShortcutEntry("audio.play_shown", "Play Shown Side (Paused)", "P", "Audio", setOf(ShortcutScreen.AUDIO), RemapSpec(Key.P)),
    ShortcutEntry("audio.flip_shown", "Flip Card (Paused)", "F / Up / Down Arrows", "Audio", setOf(ShortcutScreen.AUDIO), RemapSpec(Key.F)),

    // ── Freeform ────────────────────────────────────────────────────────────
    ShortcutEntry("freeform.navigate", "Previous / Next Card", "Arrow Keys", "Freeform", setOf(ShortcutScreen.FREEFORM)),
    ShortcutEntry("freeform.reveal", "Flip Card (One-Side View)", "Space / Up / Down Arrows", "Freeform", setOf(ShortcutScreen.FREEFORM), RemapSpec(Key.Spacebar))
)
