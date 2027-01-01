package net.ericclark.studiare

import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.data.*
import androidx.compose.ui.graphics.Color
import net.ericclark.studiare.components.getText
import kotlinx.coroutines.delay
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * The category switcher shown by both [KeyboardShortcutsDialog] and the Settings →
 * Keyboard remapping screen, so browsing "which part of the app" a shortcut belongs to always
 * looks and behaves the same.
 */
@Composable
fun ShortcutCategoryChips(
    categories: List<String>,
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
    ) {
        categories.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onCategorySelected(category) },
                label = { Text(category, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
        }
    }
}

@Composable
fun KeyboardShortcutsDialog(
    onDismiss: () -> Unit,
    viewModel: FlashcardViewModel,
    currentScreen: ShortcutScreen
) {
    val dimensions = LocalStudiareDimensions.current

    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(min = 280.dp, max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                Text(getText(R.string.keyboard_shortcuts), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(dimensions.spacingMedium))

                KeyboardShortcutsContent(
                    viewModel = viewModel,
                    currentScreen = currentScreen,
                    listMaxHeight = 420.dp // Cap height to prevent dialog overflow; scrolls beyond that.
                )

                Spacer(Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
                        Text(getText(R.string.close_capitalized))
                    }
                }
            }
        }
    }
}

/**
 * The "current screen only" switch, category chips, and shortcut list — the body of
 * [KeyboardShortcutsDialog], factored out so the Shortcuts tab of the study-session side sheet
 * ([net.ericclark.studiare.screens.UI_Components.SessionSheetTabs]) can host the same content
 * without a second copy of this filtering logic. [listMaxHeight] lets each caller cap the
 * scrollable list to whatever vertical space it actually has (the dialog's fixed cap vs. the
 * side sheet's available height).
 */
@Composable
fun KeyboardShortcutsContent(
    viewModel: FlashcardViewModel,
    currentScreen: ShortcutScreen,
    listMaxHeight: androidx.compose.ui.unit.Dp,
    // Additional screens to include in "current screen only" mode - lets a merged side sheet
    // (e.g. Decks + whatever pane is open) show both screens' shortcuts in one tab. Conflicts
    // between the two screens' bindings aren't resolved here - that's a separate, later task.
    extraScreens: List<ShortcutScreen> = emptyList()
) {
    val dimensions = LocalStudiareDimensions.current
    val currentScreenOnly by viewModel.shortcutsCurrentScreenOnly.collectAsState()
    val remaps by viewModel.shortcutRemaps.collectAsState()

    // Stable order of categories as they first appear in allShortcuts.
    val categories = remember { allShortcuts.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf(categories.first()) }

    val displayedShortcuts = remember(currentScreenOnly, currentScreen, extraScreens, selectedCategory) {
        if (currentScreenOnly) {
            allShortcuts.filter {
                it.screens.isEmpty() || currentScreen in it.screens || it.screens.any { s -> s in extraScreens }
            }
        } else {
            allShortcuts.filter { it.category == selectedCategory }
        }
    }
    // In "current screen" mode, group the (already screen-filtered) list by category so
    // related shortcuts still read as sections, just without any tab/chip switcher.
    val groupedForCurrentScreen = remember(displayedShortcuts, currentScreenOnly) {
        if (currentScreenOnly) displayedShortcuts.groupBy { it.category } else emptyMap()
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(getText(R.string.current_screen_only), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Only show shortcuts that work here",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StudiareSwitch(
                checked = currentScreenOnly,
                onCheckedChange = { viewModel.setShortcutsCurrentScreenOnly(it) }
            )
        }

        Spacer(Modifier.height(dimensions.spacingMedium))
        HorizontalDivider()
        Spacer(Modifier.height(dimensions.spacingMedium))

        // Tabs only make sense when browsing everything; filtered-to-this-screen mode
        // is already a short, flat list with nothing to switch between.
        if (!currentScreenOnly) {
            ShortcutCategoryChips(
                categories = categories,
                selectedCategory = selectedCategory,
                onCategorySelected = { selectedCategory = it }
            )
            Spacer(Modifier.height(dimensions.spacingMedium))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = listMaxHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            if (currentScreenOnly) {
                groupedForCurrentScreen.forEach { (category, entries) ->
                    ShortcutSection(category)
                    entries.forEach { ShortcutItem(it.action, it.displayKeys(remaps)) }
                }
            } else {
                displayedShortcuts.forEach { ShortcutItem(it.action, it.displayKeys(remaps)) }
            }
        }
    }
}

@Composable
fun ShortcutSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
fun ShortcutItem(action: String, shortcut: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = action,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp)
        )
        ShortcutKeys(shortcut)
    }
}

/** Renders a key combo string (e.g. "Ctrl + S / Ctrl + ,") as small rounded key badges. */
@Composable
internal fun ShortcutKeys(keys: String) {
    val alternatives = keys.split(" / ")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        alternatives.forEachIndexed { altIndex, alternative ->
            if (altIndex > 0) {
                Text(
                    "or",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            val parts = alternative.split(" + ")
            parts.forEachIndexed { partIndex, part ->
                if (partIndex > 0) {
                    Text(
                        "+",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                KeyBadge(part.trim())
            }
        }
    }
}

@Composable
internal fun KeyBadge(token: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = token,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

class ShortcutRegistry {
    private val stacks = mutableMapOf<Key, MutableList<() -> Unit>>()

    fun register(key: Key, action: () -> Unit) {
        stacks.getOrPut(key) { mutableListOf() }.add(action)
    }

    // Removes only the matching action reference from this key's stack so overlays (like
    // SelectionActionBar or modal side sheets) cleanly restore underlying screen shortcuts on
    // dispose, and navigation transitions never wipe out a newly mounted screen's shortcut.
    fun unregister(key: Key, action: () -> Unit) {
        val list = stacks[key] ?: return
        val idx = list.indexOfLast { it === action }
        if (idx >= 0) {
            list.removeAt(idx)
            if (list.isEmpty()) stacks.remove(key)
        }
    }

    fun trigger(key: Key): Boolean {
        val action = stacks[key]?.lastOrNull()
        if (action != null) {
            action()
            return true
        }
        return false
    }
}

/**
 * Lightweight bridge allowing [net.ericclark.studiare.screens.UI_Components.SelectionActionBar]
 * to expose `Ctrl + A` (Select All) globally while any multi-select bar is mounted, without each
 * screen wiring its own `Ctrl + A` handler.
 */
object ActiveSelectionShortcutBridge {
    private var activeOwner: Any? = null
    private var onSelectAllAction: (() -> Unit)? = null

    fun register(owner: Any, onSelectAll: (() -> Unit)?) {
        activeOwner = owner
        onSelectAllAction = onSelectAll
    }

    fun unregister(owner: Any) {
        if (activeOwner === owner) {
            activeOwner = null
            onSelectAllAction = null
        }
    }

    fun triggerSelectAll(): Boolean {
        val action = onSelectAllAction ?: return false
        action()
        return true
    }
}

/**
 * Bridge allowing the currently open docked side sheet to respond to `F6` (the cross-app pane
 * focus cycle shortcut) from [MainActivity] even when focus is inside a `TextField`.
 */
object ActivePaneFocusBridge {
    private var activeOwner: Any? = null
    private var onToggleFocus: (() -> Unit)? = null

    fun register(owner: Any, onToggle: () -> Unit) {
        activeOwner = owner
        onToggleFocus = onToggle
    }

    fun unregister(owner: Any) {
        if (activeOwner === owner) {
            activeOwner = null
            onToggleFocus = null
        }
    }

    fun toggleFocus(): Boolean {
        val action = onToggleFocus ?: return false
        action()
        return true
    }
}

/**
 * Bridge allowing an active anchored [net.ericclark.studiare.screens.UI_Components.CoachTooltipAnchor]
 * to intercept keyboard navigation (`Esc` dismiss, `Enter`/`Space`/`→` Next, `←` Previous,
 * `Alt + D` Dismiss all, and consuming `↑`/`↓`/`Tab`) at the top of [MainActivity] before
 * underlying screen handlers receive the keys.
 */
object ActiveCoachTipKeyBridge {
    private var activeOwner: Any? = null
    private var onKeyHandler: ((androidx.compose.ui.input.key.KeyEvent, Boolean) -> Boolean)? = null

    fun register(owner: Any, handler: (androidx.compose.ui.input.key.KeyEvent, Boolean) -> Boolean) {
        activeOwner = owner
        onKeyHandler = handler
    }

    fun unregister(owner: Any) {
        if (activeOwner === owner) {
            activeOwner = null
            onKeyHandler = null
        }
    }

    fun dispatch(event: androidx.compose.ui.input.key.KeyEvent, isHintMode: Boolean): Boolean =
        onKeyHandler?.invoke(event, isHintMode) ?: false
}

/** Which physical Alt key(s) trigger the shortcut hint overlay and are intercepted pre-IME. */
data class AltHintKeyConfig(
    val useLeftAlt: Boolean = true,
    val useRightAlt: Boolean = false
) {
    fun matches(key: Key): Boolean =
        (useLeftAlt && key == Key.AltLeft) || (useRightAlt && key == Key.AltRight)
}

val LocalHintMode = compositionLocalOf { false }
val LocalAltHintKeyConfig = compositionLocalOf { AltHintKeyConfig() }
val LocalShortcutRegistry = compositionLocalOf<ShortcutRegistry?> { null }
val LocalCtrlShortcutRegistry = compositionLocalOf<ShortcutRegistry?> { null }

/**
 * Registers the global "Show Keyboard Shortcuts" shortcut (`global.show_dialog`, default `Ctrl + /`)
 * silently (no badge) in the active [LocalCtrlShortcutRegistry], so screens using a side sheet
 * instead of [CustomTopAppBar]'s standalone dialog button respond to `Ctrl + /` by opening or
 * toggling their Shortcuts tab.
 */
@Composable
fun RegisterGlobalShortcutsKey(onTrigger: () -> Unit) {
    val registry = LocalCtrlShortcutRegistry.current
    val remaps = LocalShortcutRemaps.current
    val key = resolveShortcutKey(remaps, "global.show_dialog", Key.Slash)
    val latestOnTrigger by rememberUpdatedState(onTrigger)
    DisposableEffect(key, registry) {
        val action: () -> Unit = { latestOnTrigger() }
        registry?.register(key, action)
        onDispose { registry?.unregister(key, action) }
    }
}

/** How many [AnimatedDialog]s are currently on top of the screen, anywhere in the app. */
object DialogTracker {
    val openCount = mutableIntStateOf(0)
}

/**
 * True inside a screen's main content slot while its sibling docked side sheet currently holds
 * keyboard focus (or a modal side sheet is open), so [autoFocusable] on the main content pauses
 * focus reclaim instead of stealing focus back from the side sheet.
 */
val LocalDockedSheetHasFocus = compositionLocalOf { false }

/**
 * Coordinates Escape KeyDown handlers in screens (e.g. clearing card focus or closing an overflow
 * menu) with [MainActivity]'s Escape KeyUp handler so a single Escape press that clears focus
 * does not also pop a pane or navigate up on KeyUp.
 */
object EscapeKeyGuard {
    var suppressNextKeyUp: Boolean = false

    fun consumeSuppression(): Boolean {
        if (!suppressNextKeyUp) return false
        suppressNextKeyUp = false
        return true
    }
}

/**
 * A screen's root key-handling container often loses Compose focus for good once something
 * else (most commonly a dialog, side sheet, or dock rail button) briefly takes it — nothing else
 * in this app ever asks for it back, so bare single-key shortcuts silently stop firing until the
 * screen is re-entered. This is a drop-in replacement for the usual `.focusRequester(fr).focusable()`
 * (plus a one-shot `LaunchedEffect(Unit) { fr.requestFocus() }`) that keeps re-claiming focus
 * whenever it's lost and no dialog/overlay is active.
 *
 * It only fires when [FocusState.hasFocus] is false (true for this node *or any descendant*), so
 * a legitimately-focused child already inside this same screen (a search field, an answer input,
 * a child screen inside a NavHost) is left alone. Ancestor containers (like [MainActivity]'s root
 * Surface or content wrapper) pass a larger [reclaimDelayMs] so leaf screens always win focus
 * first without getting focus stolen back upward.
 */
fun Modifier.autoFocusable(
    focusRequester: FocusRequester,
    initialDelayMs: Long = 0,
    reclaimDelayMs: Long = 60,
    enabled: Boolean = true,
    reclaimKey: Any? = Unit
): Modifier = composed {
    var hasFocusWithin by remember { mutableStateOf(false) }
    var hasRunInitial by remember { mutableStateOf(false) }
    val openDialogs = DialogTracker.openCount.intValue
    val dockedSheetHasFocus = LocalDockedSheetHasFocus.current
    val effectiveEnabled = enabled && !dockedSheetHasFocus

    LaunchedEffect(hasFocusWithin, effectiveEnabled, openDialogs, reclaimKey) {
        if (!hasFocusWithin && effectiveEnabled && openDialogs == 0) {
            val delayMs = if (hasRunInitial) reclaimDelayMs else initialDelayMs
            if (delayMs > 0) kotlinx.coroutines.delay(delayMs)
            hasRunInitial = true
            if (!hasFocusWithin && effectiveEnabled && DialogTracker.openCount.intValue == 0) {
                runCatching { focusRequester.requestFocus() }
            }
            // If initial immediate request ran before window/layout attach or while a dock click
            // was completing, retry once after reclaimDelayMs if nothing inside took focus.
            if (delayMs == 0L) {
                kotlinx.coroutines.delay(reclaimDelayMs)
                if (!hasFocusWithin && effectiveEnabled && DialogTracker.openCount.intValue == 0) {
                    runCatching { focusRequester.requestFocus() }
                }
            }
        }
    }

    this
        .focusRequester(focusRequester)
        .focusable()
        .onFocusChanged { hasFocusWithin = it.hasFocus }
}

/** One shortcut hint badge to draw: its label and where its target is, in window coordinates. */
data class HintBadge(
    val label: String,
    val bounds: androidx.compose.ui.geometry.Rect,
    val centerOnTarget: Boolean = false
)

/**
 * Where every on-screen [withShortcut] target reports its bounds, so [ShortcutHintOverlay] can
 * draw all the hint badges in one layer above the whole UI. Drawing each badge inside its own
 * target (as this used to) put it under anything composed later — e.g. the top app bar's badges
 * sat beneath the collection header row directly below it — and inside any parent's clip.
 */
class HintOverlayState {
    val badges = androidx.compose.runtime.mutableStateMapOf<Any, HintBadge>()
}

val LocalHintOverlay = compositionLocalOf<HintOverlayState?> { null }

/**
 * Displays a visual-only shortcut hint badge anchored to this element while Alt is held, without
 * registering an Alt-key action in [LocalShortcutRegistry]. Used for global `Ctrl + …` dock items
 * (NavigationRail / NavigationBar) so they stay discoverable on the Alt hint overlay without
 * shadowing per-screen `Alt + 1..4` / `Alt + K` bindings.
 */
fun Modifier.hintBadge(
    label: String,
    showBadge: Boolean = true,
    centerOnTarget: Boolean = false
): Modifier = composed {
    val overlay = LocalHintOverlay.current
    val badgeKey = remember { Any() }
    DisposableEffect(badgeKey, overlay, showBadge) {
        if (!showBadge) overlay?.badges?.remove(badgeKey)
        onDispose { overlay?.badges?.remove(badgeKey) }
    }
    SideEffect {
        if (showBadge) {
            val existing = overlay?.badges?.get(badgeKey)
            if (existing != null && (existing.label != label || existing.centerOnTarget != centerOnTarget)) {
                overlay.badges[badgeKey] = existing.copy(label = label, centerOnTarget = centerOnTarget)
            }
        }
    }
    if (!showBadge) {
        this
    } else {
        this.onGloballyPositioned { coordinates ->
            if (overlay != null) {
                val bounds = if (coordinates.isAttached) coordinates.boundsInWindow() else androidx.compose.ui.geometry.Rect.Zero
                if (bounds.isEmpty) {
                    overlay.badges.remove(badgeKey)
                } else if (overlay.badges[badgeKey]?.bounds != bounds ||
                    overlay.badges[badgeKey]?.label != label ||
                    overlay.badges[badgeKey]?.centerOnTarget != centerOnTarget
                ) {
                    overlay.badges[badgeKey] = HintBadge(label, bounds, centerOnTarget)
                }
            }
        }
    }
}

/**
 * Registers a `Ctrl + <key>` shortcut in [LocalCtrlShortcutRegistry] (plus optional [aliasKeys],
 * e.g. `Ctrl + \` alongside `Ctrl + O`) and displays its hint badge on the Alt hint overlay.
 */
fun Modifier.withCtrlShortcut(
    key: Key,
    keyLabel: String,
    aliasKeys: List<Key> = emptyList(),
    id: String? = null,
    showBadge: Boolean = true,
    centerOnTarget: Boolean = false,
    action: () -> Unit
): Modifier = composed {
    val registry = LocalCtrlShortcutRegistry.current
    val remaps = LocalShortcutRemaps.current
    val remappedCode = id?.let { remaps[it] }
    val effectiveKey = if (remappedCode != null) Key(remappedCode) else key
    val effectiveLabel = if (remappedCode != null) "Ctrl+${effectiveKey.displayLabel()}" else keyLabel
    val latestAction by rememberUpdatedState(action)

    DisposableEffect(effectiveKey, aliasKeys, registry) {
        val wrapped: () -> Unit = { latestAction() }
        registry?.register(effectiveKey, wrapped)
        aliasKeys.forEach { alias ->
            if (alias != effectiveKey) registry?.register(alias, wrapped)
        }
        onDispose {
            registry?.unregister(effectiveKey, wrapped)
            aliasKeys.forEach { alias ->
                if (alias != effectiveKey) registry?.unregister(alias, wrapped)
            }
        }
    }

    this.hintBadge(label = effectiveLabel, showBadge = showBadge, centerOnTarget = centerOnTarget)
}

fun Modifier.withShortcut(
    key: Key,
    keyLabel: String,
    id: String? = null,
    showBadge: Boolean = true,
    centerOnTarget: Boolean = false,
    action: () -> Unit
): Modifier = composed {
    val registry = LocalShortcutRegistry.current
    val overlay = LocalHintOverlay.current

    // Settings → Keyboard lets the user rebind this shortcut's key; when it has, register and
    // show the badge for the remapped key instead of the default one passed in.
    val remaps = LocalShortcutRemaps.current
    val remappedCode = id?.let { remaps[it] }
    val effectiveKey = if (remappedCode != null) Key(remappedCode) else key
    val effectiveLabel = if (remappedCode != null) effectiveKey.displayLabel() else keyLabel

    DisposableEffect(effectiveKey, registry) {
        registry?.register(effectiveKey, action)
        onDispose { registry?.unregister(effectiveKey, action) }
    }

    val badgeKey = remember { Any() }
    DisposableEffect(badgeKey, overlay, showBadge) {
        if (!showBadge) overlay?.badges?.remove(badgeKey)
        onDispose { overlay?.badges?.remove(badgeKey) }
    }
    // A remap changes the label without necessarily moving the target, so refresh it here.
    SideEffect {
        if (showBadge) {
            val existing = overlay?.badges?.get(badgeKey)
            if (existing != null && (existing.label != effectiveLabel || existing.centerOnTarget != centerOnTarget)) {
                overlay.badges[badgeKey] = existing.copy(label = effectiveLabel, centerOnTarget = centerOnTarget)
            }
        }
    }

    if (!showBadge) {
        this
    } else {
        this.onGloballyPositioned { coordinates ->
            if (overlay != null) {
                // boundsInWindow is clipped by ancestors, so a target scrolled or clipped fully out
                // of view reports an empty rect and gets no badge instead of one clamped on-screen.
                val bounds = if (coordinates.isAttached) coordinates.boundsInWindow() else androidx.compose.ui.geometry.Rect.Zero
                if (bounds.isEmpty) {
                    overlay.badges.remove(badgeKey)
                } else if (overlay.badges[badgeKey]?.bounds != bounds ||
                    overlay.badges[badgeKey]?.label != effectiveLabel ||
                    overlay.badges[badgeKey]?.centerOnTarget != centerOnTarget
                ) {
                    overlay.badges[badgeKey] = HintBadge(effectiveLabel, bounds, centerOnTarget)
                }
            }
        }
    }
}

internal data class MeasuredHintBadge(
    val label: String,
    val desiredX: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

/**
 * Adjusts [badges] so none overlap the pinned bottom-center [anchor] (e.g. the 4-arrow navigation
 * hint pill): any badge whose bounding box would intersect [anchor] is lifted cleanly above
 * [anchor] (clamped to [minY]) before horizontal collision resolution runs.
 */
internal fun avoidPinnedHintAnchor(
    badges: List<MeasuredHintBadge>,
    anchor: MeasuredHintBadge,
    minY: Float,
    minGap: Float
): List<MeasuredHintBadge> = badges.map { b ->
    val horizontalOverlap = b.desiredX < anchor.desiredX + anchor.width + minGap &&
        anchor.desiredX < b.desiredX + b.width + minGap
    val verticalOverlap = b.y < anchor.y + anchor.height + minGap &&
        anchor.y < b.y + b.height + minGap
    if (horizontalOverlap && verticalOverlap) {
        b.copy(y = (anchor.y - minGap - b.height).coerceAtLeast(minY))
    } else {
        b
    }
}

/**
 * Resolves horizontal overlaps between hint badges that occupy overlapping vertical bands (e.g.
 * adjacent 48dp icon buttons or two badges anchored to the same card) by pushing them apart
 * symmetrically with at least [minGap] spacing while staying within `[minX, maxX]`.
 */
internal fun resolveHintBadgePositions(
    badges: List<MeasuredHintBadge>,
    minX: Float,
    maxX: Float,
    minGap: Float
): List<Pair<MeasuredHintBadge, Float>> {
    if (badges.isEmpty()) return emptyList()
    val xs = FloatArray(badges.size) { i ->
        badges[i].desiredX.coerceIn(minX, (maxX - badges[i].width).coerceAtLeast(minX))
    }
    val order = badges.indices.sortedWith(
        compareBy<Int>({ badges[it].desiredX }, { badges[it].y }, { badges[it].label })
    )
    repeat(6) {
        var moved = false
        for (aPos in order.indices) {
            val i = order[aPos]
            val bi = badges[i]
            for (bPos in (aPos + 1) until order.size) {
                val j = order[bPos]
                val bj = badges[j]
                val verticalOverlap = bi.y < bj.y + bj.height && bj.y < bi.y + bi.height
                if (!verticalOverlap) continue
                val overlap = (xs[i] + bi.width + minGap) - xs[j]
                if (overlap > 0.5f) {
                    val shift = overlap / 2f
                    val newI = (xs[i] - shift).coerceIn(minX, (maxX - bi.width).coerceAtLeast(minX))
                    val newJ = (xs[j] + shift).coerceIn(minX, (maxX - bj.width).coerceAtLeast(minX))
                    val remaining = (newI + bi.width + minGap) - newJ
                    if (remaining > 0.5f) {
                        val pushedRight = (newJ + remaining).coerceIn(minX, (maxX - bj.width).coerceAtLeast(minX))
                        val stillRemaining = (newI + bi.width + minGap) - pushedRight
                        val pushedLeft = if (stillRemaining > 0.5f) {
                            (newI - stillRemaining).coerceIn(minX, (maxX - bi.width).coerceAtLeast(minX))
                        } else newI
                        xs[i] = pushedLeft
                        xs[j] = pushedRight
                    } else {
                        xs[i] = newI
                        xs[j] = newJ
                    }
                    moved = true
                }
            }
        }
        if (!moved) return@repeat
    }
    return order.map { idx -> badges[idx] to xs[idx] }
}

/**
 * Draws every registered hint badge above the rest of the UI while Alt is held. Each badge sits
 * below its target by default, flips above if that wouldn't fit, resolves horizontal collisions
 * with nearby badges, and is clamped to stay fully in frame.
 */
@Composable
fun ShortcutHintOverlay(state: HintOverlayState, visible: Boolean) {
    if (!visible) return
    val dimensions = LocalStudiareDimensions.current
    val textMeasurer = rememberTextMeasurer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Badges must stay inside the area the user can actually see: on a Chromebook the shelf (and
    // on phones the system bars/keyboard) can cover part of the window without shrinking it.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    val insetLeft = safe.getLeft(density, layoutDirection).toFloat()
    val insetTop = safe.getTop(density).toFloat()
    val insetRight = safe.getRight(density, layoutDirection).toFloat()
    val insetBottom = safe.getBottom(density).toFloat()
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
    ) {
        val style = TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        val gap = 4.dp.toPx()
        val horizontalPadding = 16.dp.toPx()
        val verticalPadding = 8.dp.toPx()
        val minBadgeGap = 6.dp.toPx()
        val minX = insetLeft
        val maxX = size.width - insetRight
        val minY = insetTop
        val maxY = size.height - insetBottom

        val arrowLabel = "↑ ↓ ← →"
        val arrowText = textMeasurer.measure(arrowLabel, style)
        val arrowWidth = arrowText.size.width + horizontalPadding * 2f
        val arrowHeight = arrowText.size.height + verticalPadding * 2f
        val bottomMargin = 12.dp.toPx()
        val arrowAnchor = MeasuredHintBadge(
            label = arrowLabel,
            desiredX = ((minX + maxX) / 2f - arrowWidth / 2f).coerceIn(minX, (maxX - arrowWidth).coerceAtLeast(minX)),
            y = (maxY - bottomMargin - arrowHeight).coerceAtLeast(minY),
            width = arrowWidth,
            height = arrowHeight
        )

        val measured = state.badges.values.map { badge ->
            val target = badge.bounds.translate(-origin.x, -origin.y)
            val text = textMeasurer.measure(badge.label, style)
            val badgeWidth = text.size.width + horizontalPadding * 2f
            val badgeHeight = text.size.height + verticalPadding * 2f
            val desiredX = target.center.x - badgeWidth / 2f
            val y = if (badge.centerOnTarget) {
                (target.center.y - badgeHeight / 2f)
                    .coerceIn(minY, (maxY - badgeHeight).coerceAtLeast(minY))
            } else {
                val below = target.bottom + gap
                (if (below + badgeHeight <= maxY) below else target.top - gap - badgeHeight)
                    .coerceIn(minY, (maxY - badgeHeight).coerceAtLeast(minY))
            }
            MeasuredHintBadge(badge.label, desiredX, y, badgeWidth, badgeHeight)
        }

        val liftedFromArrow = avoidPinnedHintAnchor(
            badges = measured,
            anchor = arrowAnchor,
            minY = minY,
            minGap = minBadgeGap
        )
        val placed = resolveHintBadgePositions(
            badges = liftedFromArrow,
            minX = minX,
            maxX = maxX,
            minGap = minBadgeGap
        )
        val cornerRadiusPx = dimensions.cornerRadiusMedium.toPx()
        placed.forEach { (m, x) ->
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.85f),
                topLeft = Offset(x, m.y),
                size = Size(m.width, m.height),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = m.label,
                style = style,
                topLeft = Offset(x + horizontalPadding, m.y + verticalPadding)
            )
        }
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.85f),
            topLeft = Offset(arrowAnchor.desiredX, arrowAnchor.y),
            size = Size(arrowAnchor.width, arrowAnchor.height),
            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
        )
        drawText(
            textMeasurer = textMeasurer,
            text = arrowAnchor.label,
            style = style,
            topLeft = Offset(arrowAnchor.desiredX + horizontalPadding, arrowAnchor.y + verticalPadding)
        )
    }
}
