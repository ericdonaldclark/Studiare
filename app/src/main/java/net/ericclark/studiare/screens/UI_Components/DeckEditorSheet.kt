package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.DialogTracker
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.KeyboardShortcutsContent
import net.ericclark.studiare.LocalIsDesktopWidth
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.rememberMainContentReady
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/** Which tab of the Simple/Bulk Editor's side sheet is showing — Statistics first (the default tab
 *  opened by the sheet button), then Sort, Settings, and (hardware-keyboard-gated, same as every
 *  other side sheet) Shortcuts. */
enum class DeckEditorSheetTab { STATISTICS, SORT, SETTINGS, SHORTCUTS }

/**
 * The Simple Editor's single entry point into its [DeckEditorSheetHost] — one side-navigation
 * icon (same Material Symbol as every other side sheet's entry button in this app) standing in
 * for what used to be three separate floating-toolbar/app-bar affordances (Deck Statistics, Deck
 * Settings, and the standalone keyboard-shortcuts button): all four (Sort included) live as tabs
 * inside the one sheet this opens to the Statistics tab.
 */
@Composable
fun DeckEditorSheetButton(onClick: () -> Unit) {
    TooltipIconButton(
        description = getText(R.string.deck_settings),
        onClick = onClick,
        modifier = Modifier.withCtrlShortcut(Key.O, "Ctrl+O", aliasKeys = listOf(Key.Backslash)) { onClick() }
    ) {
        MaterialSymbol(codepoint = MaterialSymbols.SIDE_NAVIGATION, contentDescription = getText(R.string.deck_settings))
    }
}

/**
 * Centered two-line app-bar title for the Simple and Bulk Editors: displays the deck title above
 * an interactive `"Simple Editor ▾"` / `"Bulk Editor ▾"` mode subtitle. Tapping opens a dropdown
 * to switch editors immediately (with a short description of each) plus a bottom `Default editor`
 * [ConnectedButtonGroup] synced to [alwaysOpenBulkEditor].
 *
 * When [canSwitchMode] is `false` (e.g., creating a brand-new unsaved deck in Bulk Editor),
 * renders the plain single-line title with no dropdown.
 */
@Composable
fun EditorModeTitleDropdown(
    title: String,
    isBulkEditor: Boolean,
    alwaysOpenBulkEditor: Boolean,
    onSelectBulkEditor: (Boolean) -> Unit,
    onSetAlwaysOpenBulkEditor: (Boolean) -> Unit,
    canSwitchMode: Boolean = true,
    /** Increment from a screen-level key handler (e.g. bare `B`) to open the switcher menu. */
    externalOpenCount: Int = 0,
    modifier: Modifier = Modifier
) {
    if (!canSwitchMode) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val dimensions = LocalStudiareDimensions.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var lastExternalOpenCount by remember { mutableIntStateOf(externalOpenCount) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    var focusedTarget by remember { mutableStateOf<EditorSwitcherFocus?>(null) }
    val menuFocusRequester = remember { FocusRequester() }
    val menuWidth = 280.dp
    val centeredOffsetX = with(density) { (anchorWidthPx.toDp() - menuWidth) / 2 }
    val focusRingColor = MaterialTheme.colorScheme.primary
    val itemFocusShape = RoundedCornerShape(dimensions.cornerRadiusSmall)

    LaunchedEffect(externalOpenCount) {
        if (externalOpenCount != lastExternalOpenCount) {
            lastExternalOpenCount = externalOpenCount
            expanded = !expanded
        }
    }

    DisposableEffect(expanded) {
        if (expanded) {
            DialogTracker.openCount.intValue++
            onDispose { DialogTracker.openCount.intValue-- }
        } else {
            onDispose {}
        }
    }

    LaunchedEffect(expanded) {
        focusedTarget = null
        if (expanded) {
            runCatching { menuFocusRequester.requestFocus() }
            delay(40)
            if (expanded) runCatching { menuFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier.withShortcut(Key.V, "V") { expanded = !expanded },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .onSizeChanged { anchorWidthPx = it.width }
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isBulkEditor) getText(R.string.bulk_editor) else getText(R.string.simple_editor),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = getText(R.string.switch_editor_mode),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(x = centeredOffsetX, y = 4.dp),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            modifier = Modifier
                .width(menuWidth)
                .clearKeyboardFocusOnPointerDown { focusedTarget = null }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            expanded = false
                            true
                        }
                        Key.DirectionDown -> {
                            focusedTarget = stepEditorSwitcherFocus(focusedTarget, TileNavDirection.DOWN, isBulkEditor, alwaysOpenBulkEditor)
                            true
                        }
                        Key.DirectionUp -> {
                            focusedTarget = stepEditorSwitcherFocus(focusedTarget, TileNavDirection.UP, isBulkEditor, alwaysOpenBulkEditor)
                            true
                        }
                        Key.DirectionLeft -> {
                            focusedTarget = stepEditorSwitcherFocus(focusedTarget, TileNavDirection.LEFT, isBulkEditor, alwaysOpenBulkEditor)
                            true
                        }
                        Key.DirectionRight -> {
                            focusedTarget = stepEditorSwitcherFocus(focusedTarget, TileNavDirection.RIGHT, isBulkEditor, alwaysOpenBulkEditor)
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            when (focusedTarget) {
                                EditorSwitcherFocus.SIMPLE_MODE -> {
                                    expanded = false
                                    if (isBulkEditor) onSelectBulkEditor(false)
                                    true
                                }
                                EditorSwitcherFocus.BULK_MODE -> {
                                    expanded = false
                                    if (!isBulkEditor) onSelectBulkEditor(true)
                                    true
                                }
                                EditorSwitcherFocus.DEFAULT_SIMPLE -> {
                                    onSetAlwaysOpenBulkEditor(false)
                                    true
                                }
                                EditorSwitcherFocus.DEFAULT_BULK -> {
                                    onSetAlwaysOpenBulkEditor(true)
                                    true
                                }
                                null -> false
                            }
                        }
                        else -> false
                    }
                }
                .focusRequester(menuFocusRequester)
                .focusable()
        ) {
            DropdownMenuItem(
                modifier = if (focusedTarget == EditorSwitcherFocus.SIMPLE_MODE) {
                    Modifier
                        .padding(horizontal = 4.dp)
                        .border(3.dp, focusRingColor, itemFocusShape)
                } else Modifier.padding(horizontal = 4.dp),
                leadingIcon = {
                    if (!isBulkEditor) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Spacer(Modifier.size(24.dp))
                    }
                },
                text = {
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = getText(R.string.simple_editor),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (!isBulkEditor) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (!isBulkEditor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = getText(R.string.simple_editor_mode_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                onClick = {
                    expanded = false
                    if (isBulkEditor) onSelectBulkEditor(false)
                }
            )
            DropdownMenuItem(
                modifier = if (focusedTarget == EditorSwitcherFocus.BULK_MODE) {
                    Modifier
                        .padding(horizontal = 4.dp)
                        .border(3.dp, focusRingColor, itemFocusShape)
                } else Modifier.padding(horizontal = 4.dp),
                leadingIcon = {
                    if (isBulkEditor) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Spacer(Modifier.size(24.dp))
                    }
                },
                text = {
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = getText(R.string.bulk_editor),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isBulkEditor) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isBulkEditor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = getText(R.string.bulk_editor_mode_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                onClick = {
                    expanded = false
                    if (!isBulkEditor) onSelectBulkEditor(true)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = getText(R.string.default_editor_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ConnectedButtonGroup(
                    items = listOf(false, true),
                    selected = alwaysOpenBulkEditor,
                    onSelected = onSetAlwaysOpenBulkEditor,
                    labelFor = { if (it) getText(R.string.editor_short_bulk) else getText(R.string.editor_short_simple) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    externalFocusedItem = when (focusedTarget) {
                        EditorSwitcherFocus.DEFAULT_SIMPLE -> false
                        EditorSwitcherFocus.DEFAULT_BULK -> true
                        else -> null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * The Simple/Bulk Editor's side sheet — the same modal/docked mechanics as every other side sheet
 * in this app (a *standard* docked panel above some width threshold, a *modal* scrim-backed
 * overlay otherwise, the same close-X, tab row, and M3 Expressive lateral tab transition) but
 * hosting Deck Statistics/Deck Settings/Keyboard Shortcuts instead of a study session's or Study
 * Hub's own tabs. [sheetTab] is `null` when the sheet is closed, in which case [content] renders
 * exactly as it did before this wrapper existed. [statisticsContent]/[settingsContent] are built
 * by the caller since they carry the editor's own deck state.
 *
 * [isWideLayout] decides the docked-vs-modal breakpoint and defaults to [LocalIsDesktopWidth] (the
 * Simple Editor's own threshold). The Bulk Editor passes its own, looser `windowWidthSizeClass !=
 * Compact` instead — the same breakpoint its pre-sheet wide-screen layout already showed Deck
 * Statistics inline at, so that content stays visible under the same circumstances it did before.
 */
@Composable
fun DeckEditorSheetHost(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: DeckEditorSheetTab?,
    onTabChange: (DeckEditorSheetTab) -> Unit,
    onDismiss: () -> Unit,
    padding: PaddingValues,
    statisticsContent: @Composable () -> Unit,
    sortContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    isWideLayout: Boolean = LocalIsDesktopWidth.current,
    persistOpenState: Boolean = true,
    // The sheet's headline - "Simple Editor"/"Bulk Editor", each caller's own screen name,
    // rather than one generic title shared by both.
    title: String,
    onSheetHasFocusChange: ((Boolean) -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    val sheetOnLeft = net.ericclark.studiare.LocalSideSheetOnLeft.current
    val outerFocusSuppressed = net.ericclark.studiare.LocalDockedSheetHasFocus.current
    val focusState = rememberDockedSideSheetFocusState(
        isWideLayout = isWideLayout,
        isOpen = sheetTab != null,
        sheetOnLeft = sheetOnLeft
    )
    LaunchedEffect(focusState.panelHasFocus, isWideLayout, sheetTab) {
        onSheetHasFocusChange?.invoke(if (isWideLayout) focusState.panelHasFocus else sheetTab != null)
    }

    net.ericclark.studiare.RegisterGlobalShortcutsKey {
        if (sheetTab == DeckEditorSheetTab.SHORTCUTS) {
            onDismiss()
        } else {
            onTabChange(DeckEditorSheetTab.SHORTCUTS)
            if (isWideLayout) focusState.requestFocus()
        }
    }
    // Persist docked open/closed toggles across both Simple Editor and Bulk Editor; modal overlays
    // on narrower widths stay ephemeral and never overwrite the docked preference.
    var previousSheetOpen by remember { mutableStateOf(sheetTab != null) }
    var previousIsWide by remember { mutableStateOf(isWideLayout) }
    LaunchedEffect(sheetTab, isWideLayout) {
        val isOpen = sheetTab != null
        if (persistOpenState && isWideLayout && previousIsWide && isOpen != previousSheetOpen) {
            viewModel.setEditorSideSheetOpen(isOpen)
        }
        previousSheetOpen = isOpen
        previousIsWide = isWideLayout
    }
    if (isWideLayout) {
        // AnimatedVisibility's exit transition keeps composing its content for the duration of the
        // animation, even after `sheetTab` itself has already gone back to null - so without this,
        // the panel would vanish instantly (before the shrink/fade finishes) instead of animating
        // out. Remembering the last non-null tab keeps something valid to render throughout.
        var lastSheetTab by remember { mutableStateOf(sheetTab ?: DeckEditorSheetTab.entries.first()) }
        LaunchedEffect(sheetTab) { sheetTab?.let { lastSheetTab = it } }
        val motionScheme = MaterialTheme.motionScheme
        // Seed from sheetTab != null so a docked sheet that opens by default (e.g. Bulk Editor)
        // enters with the screen instead of animating sideways and resizing the editor mid-NavHost
        // transition; manual open/close toggles afterward still animate normally.
        val panelVisibleState = remember { MutableTransitionState(sheetTab != null) }
        panelVisibleState.targetState = sheetTab != null
        val mainContentReady = rememberMainContentReady()

        val panel: @Composable () -> Unit = {
            AnimatedVisibility(
                visibleState = panelVisibleState,
                enter = expandHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    expandFrom = if (sheetOnLeft) Alignment.Start else Alignment.End
                ) + fadeIn(animationSpec = motionScheme.defaultEffectsSpec()),
                exit = shrinkHorizontally(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    shrinkTowards = if (sheetOnLeft) Alignment.Start else Alignment.End
                ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec())
            ) {
                Row {
                    if (!sheetOnLeft) VerticalDivider()
                    DeckEditorSheetPanel(
                        viewModel = viewModel,
                        screenId = screenId,
                        sheetTab = lastSheetTab,
                        onTabChange = onTabChange,
                        onDismiss = onDismiss,
                        statisticsContent = statisticsContent,
                        sortContent = sortContent,
                        settingsContent = settingsContent,
                        title = title,
                        mainContentReady = mainContentReady,
                        autoFocusOnMount = focusState.autoFocusOnMount,
                        focusRequestTrigger = focusState.focusRequestTrigger,
                        onHasFocusChange = focusState.onPanelHasFocusChange,
                        focusHintLabel = focusState.focusSheetHintLabel,
                        showFocusHint = focusState.showFocusSheetHint
                    )
                    if (sheetOnLeft) VerticalDivider()
                }
            }
        }
        Row(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (sheetOnLeft) panel()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .hintBadge(
                        label = focusState.focusMainHintLabel,
                        showBadge = focusState.showFocusMainHint,
                        centerOnTarget = true
                    )
            ) {
                CompositionLocalProvider(net.ericclark.studiare.LocalDockedSheetHasFocus provides (outerFocusSuppressed || focusState.panelHasFocus)) {
                    content(PaddingValues(0.dp))
                }
            }
            if (!sheetOnLeft) panel()
        }
    } else {
        CompositionLocalProvider(net.ericclark.studiare.LocalDockedSheetHasFocus provides (outerFocusSuppressed || sheetTab != null)) {
            content(padding)
        }
        if (sheetTab != null) {
            DeckEditorSheetModal(viewModel, screenId, sheetTab, onTabChange, onDismiss, statisticsContent, sortContent, settingsContent, title, sheetOnLeft)
        }
    }
}

/** Compact/medium width: an edge-anchored overlay with a scrim, dismissible by tapping outside it. */
@Composable
private fun DeckEditorSheetModal(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: DeckEditorSheetTab,
    onTabChange: (DeckEditorSheetTab) -> Unit,
    onDismiss: () -> Unit,
    statisticsContent: @Composable () -> Unit,
    sortContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    title: String,
    sheetOnLeft: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        contentAlignment = if (sheetOnLeft) Alignment.CenterStart else Alignment.CenterEnd,
        enter = slideInHorizontally(initialOffsetX = { if (sheetOnLeft) -it else it }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { if (sheetOnLeft) -it else it }) + fadeOut()
    ) {
        Surface(
            modifier = Modifier.fillMaxHeight().widthIn(max = 400.dp),
            shape = if (sheetOnLeft) {
                RoundedCornerShape(topEnd = dimensions.cornerRadiusLarge, bottomEnd = dimensions.cornerRadiusLarge)
            } else {
                RoundedCornerShape(topStart = dimensions.cornerRadiusLarge, bottomStart = dimensions.cornerRadiusLarge)
            },
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            DeckEditorSheetBody(
                viewModel = viewModel,
                screenId = screenId,
                sheetTab = sheetTab,
                onTabChange = onTabChange,
                onClose = onDismiss,
                statisticsContent = statisticsContent,
                sortContent = sortContent,
                settingsContent = settingsContent,
                title = title,
                autoFocusOnMount = true,
                showSheetHints = true,
                // Same fix as ModalOptionsSheet/SessionSheetModal/UniversalSearch: AnimatedDialog's
                // own decorFitsSystemWindows(false) fix makes the real inset available, but some
                // desktop/emulator environments still report captionBar as 0dp even then, so this
                // also guarantees a minimum top offset rather than trusting the inset alone.
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = net.ericclark.studiare.rememberDesktopSafeDialogTopPadding())
                    .padding(dimensions.paddingLarge)
            )
        }
    }
}

/** Desktop-sized width: a persistent, docked panel (no scrim) meant to sit as the trailing item of a [Row]. */
@Composable
private fun DeckEditorSheetPanel(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: DeckEditorSheetTab,
    onTabChange: (DeckEditorSheetTab) -> Unit,
    onDismiss: () -> Unit,
    statisticsContent: @Composable () -> Unit,
    sortContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    title: String,
    mainContentReady: Boolean,
    autoFocusOnMount: Boolean,
    focusRequestTrigger: Int,
    onHasFocusChange: (Boolean) -> Unit,
    focusHintLabel: String,
    showFocusHint: Boolean
) {
    val dimensions = LocalStudiareDimensions.current
    var bodyHasFocus by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(380.dp)
            .hintBadge(label = focusHintLabel, showBadge = showFocusHint, centerOnTarget = true),
        color = MaterialTheme.colorScheme.surface
    ) {
        // Keeps the 380.dp docked Surface bounds stable from frame 1 while deferring the heavy
        // body composition until the NavHost transition settles in debug builds.
        AnimatedVisibility(
            visible = mainContentReady,
            enter = fadeIn(),
            exit = ExitTransition.None,
            modifier = Modifier.fillMaxSize()
        ) {
            DeckEditorSheetBody(
                viewModel = viewModel,
                screenId = screenId,
                sheetTab = sheetTab,
                onTabChange = onTabChange,
                onClose = onDismiss,
                statisticsContent = statisticsContent,
                sortContent = sortContent,
                settingsContent = settingsContent,
                title = title,
                autoFocusOnMount = autoFocusOnMount,
                showSheetHints = bodyHasFocus,
                focusRequestTrigger = focusRequestTrigger,
                onHasFocusChange = { focused ->
                    bodyHasFocus = focused
                    onHasFocusChange(focused)
                },
                modifier = Modifier.fillMaxSize().padding(dimensions.paddingLarge)
            )
        }
    }
}

/** The header/tab row/tab body shared by both [DeckEditorSheetModal] and [DeckEditorSheetPanel]. */
@Composable
private fun DeckEditorSheetBody(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: DeckEditorSheetTab,
    onTabChange: (DeckEditorSheetTab) -> Unit,
    onClose: () -> Unit,
    statisticsContent: @Composable () -> Unit,
    sortContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    title: String,
    autoFocusOnMount: Boolean,
    showSheetHints: Boolean,
    focusRequestTrigger: Int = 0,
    onHasFocusChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    // Same check every other side sheet in this app uses to gate a keyboard-shortcuts tab on -
    // nothing useful to show there without a physical keyboard.
    val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY
    val visibleTabs = remember(hasHardwareKeyboard) {
        if (hasHardwareKeyboard) DeckEditorSheetTab.entries.toList() else DeckEditorSheetTab.entries.filter { it != DeckEditorSheetTab.SHORTCUTS }
    }
    // Covers a keyboard detaching while this sheet happens to be open on the now-hidden tab
    // (Chromebook/tablet with a detachable keyboard) - falls back to Statistics instead of leaving
    // the tab row's selection pointed at a tab that's no longer there.
    LaunchedEffect(hasHardwareKeyboard, sheetTab) {
        if (!hasHardwareKeyboard && sheetTab == DeckEditorSheetTab.SHORTCUTS) onTabChange(DeckEditorSheetTab.STATISTICS)
    }

    val selectedTabIndex = visibleTabs.indexOf(sheetTab).coerceAtLeast(0)
    KeyboardFocusRingScope {
    Column(
        modifier = modifier.sideSheetKeyboardNav(
            tabCount = visibleTabs.size,
            selectedTabIndex = selectedTabIndex,
            onSelectTabIndex = { idx -> visibleTabs.getOrNull(idx)?.let(onTabChange) },
            onClose = onClose,
            autoFocusOnMount = autoFocusOnMount,
            focusRequestTrigger = focusRequestTrigger,
            onHasFocusChange = onHasFocusChange
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TooltipIconButton(
                description = getText(R.string.close_capitalized),
                onClick = onClose,
                modifier = if (showSheetHints) Modifier.withShortcut(Key.Escape, "Esc") { onClose() } else Modifier
            ) {
                Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        // ScrollableTabRow so a tab's content never wraps to a second line, but each tab is given
        // an explicit minimum width of (container width / tab count) so with few/short tabs they
        // still stretch to fill the row evenly instead of bunching up at the start; it only
        // actually scrolls once a tab's content needs more room than that even split provides.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tabMinWidth = with(LocalDensity.current) { (constraints.maxWidth / visibleTabs.size).toDp() }
            val tabKeyMap = listOf(Key.One, Key.Two, Key.Three, Key.Four)
            val orderedTabs = buildList {
                add(DeckEditorSheetTab.STATISTICS)
                add(DeckEditorSheetTab.SORT)
                add(DeckEditorSheetTab.SETTINGS)
                if (hasHardwareKeyboard) add(DeckEditorSheetTab.SHORTCUTS)
            }
            ScrollableTabRow(
                selectedTabIndex = orderedTabs.indexOf(sheetTab).coerceAtLeast(0),
                edgePadding = 0.dp
            ) {
                orderedTabs.forEachIndexed { tabIdx, tab ->
                    val (icon, label) = when (tab) {
                        DeckEditorSheetTab.SORT -> Icons.Default.Sort to getText(R.string.sort)
                        DeckEditorSheetTab.SETTINGS -> Icons.Default.Settings to getText(R.string.deck_settings)
                        DeckEditorSheetTab.STATISTICS -> Icons.Default.Info to getText(R.string.deck_statistics)
                        DeckEditorSheetTab.SHORTCUTS -> Icons.Default.Keyboard to getText(R.string.session_sheet_tab_keyboard)
                    }
                    Tab(
                        selected = sheetTab == tab,
                        onClick = { onTabChange(tab) },
                        modifier = Modifier
                            .widthIn(min = tabMinWidth)
                            .let { m ->
                                if (showSheetHints && tabIdx in tabKeyMap.indices) {
                                    m.withShortcut(tabKeyMap[tabIdx], "${tabIdx + 1}") { onTabChange(tab) }
                                } else m
                            }
                    ) {
                        SideSheetTabLabel(icon, label)
                    }
                }
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))

        // Same M3 Expressive lateral tab transition as every other side sheet - content slides in
        // the direction of travel, combined with a fade; this app's MotionScheme override
        // (ui/theme/Motion.kt) collapses both specs to a snap under reduced motion.
        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = sheetTab,
            modifier = Modifier.weight(1f, fill = false),
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) width else -width } +
                    fadeIn(animationSpec = motionScheme.defaultEffectsSpec()))
                    .togetherWith(
                        slideOutHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) -width else width } +
                            fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                    )
            },
            label = "deckEditorSheetTab"
        ) { tab ->
            when (tab) {
                // DeckStats manages its own internal layout (no outer scroll needed here).
                DeckEditorSheetTab.STATISTICS -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    statisticsContent()
                }
                // DeckCardOrderContent/DeckSettingsContent are both self-contained (their own
                // outer Column/scroll), so they're rendered directly rather than wrapped in
                // another scroll container.
                DeckEditorSheetTab.SORT -> sortContent()
                DeckEditorSheetTab.SETTINGS -> settingsContent()
                // listMaxHeight set large: Settings supplies its own scroll internally, and
                // Shortcuts should match that rather than being capped by its standalone-dialog
                // default (which exists only because that dialog has no outer scroll to defer to).
                DeckEditorSheetTab.SHORTCUTS -> KeyboardShortcutsContent(
                    viewModel = viewModel,
                    currentScreen = screenId,
                    listMaxHeight = 2000.dp
                )
            }
        }
    }
    }
}
