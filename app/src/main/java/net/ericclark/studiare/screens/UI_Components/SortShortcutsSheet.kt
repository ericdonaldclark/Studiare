package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.KeyboardShortcutsContent
import net.ericclark.studiare.LocalIsDesktopWidth
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.MaterialSymbol
import net.ericclark.studiare.components.MaterialSymbols
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * Which tab of a Sort + Shortcuts side sheet is showing. Shared by every screen that has its own
 * sort controls plus keyboard shortcuts but no study session (Study Hub, Decks, Set Manager) -
 * each supplies its own [SortShortcutsSheetHost.sortContent]; the Shortcuts tab itself is always
 * the same [KeyboardShortcutsContent].
 */
enum class SortShortcutsSheetTab { SORT, SHORTCUTS }

/**
 * A screen's single entry point into its [SortShortcutsSheetHost] — one side-navigation icon
 * (same Material Symbol as a study session's own gear/side-nav button, [SessionOptionsAction])
 * standing in for what used to be two separate icons (a Sort button and a standalone
 * keyboard-shortcuts button): both tools live as tabs inside the one sheet this opens to the Sort
 * tab.
 */
@Composable
fun SortShortcutsSheetButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enableOptionsShortcut: Boolean = true
) {
    TooltipIconButton(
        description = getText(R.string.sort_shortcuts_sheet_title),
        onClick = onClick,
        modifier = modifier.let { m ->
            if (enableOptionsShortcut) {
                m.withCtrlShortcut(Key.O, "Ctrl+O", aliasKeys = listOf(Key.Backslash)) { onClick() }
            } else m
        }
    ) {
        MaterialSymbol(codepoint = MaterialSymbols.SIDE_NAVIGATION, contentDescription = getText(R.string.sort_shortcuts_sheet_title))
    }
}

/**
 * A Sort + Shortcuts side sheet — the same modal/docked mechanics as the study-session side sheet
 * ([SessionSheetHost]: a *standard* docked panel on desktop-sized width via [LocalIsDesktopWidth],
 * a *modal* scrim-backed overlay otherwise, the same close-X, tab row, and M3 Expressive lateral
 * tab transition) but hosting a screen's own Sort and Keyboard Shortcuts tools instead of a study
 * session's own tabs. [sheetTab] is `null` when the sheet is closed, in which case [content]
 * renders exactly as it did before this wrapper existed. [sortContent] is the
 * [SortShortcutsSheetTab.SORT] tab's body — built by the caller (e.g. [SessionSortContent],
 * [net.ericclark.studiare.screens.Dialogs.DeckSortContent]) since it carries that screen's own
 * sort state.
 */
@Composable
fun SortShortcutsSheetHost(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SortShortcutsSheetTab?,
    onTabChange: (SortShortcutsSheetTab) -> Unit,
    onDismiss: () -> Unit,
    padding: PaddingValues,
    sortContent: @Composable () -> Unit,
    // The sheet's headline - each caller's own screen name (e.g. "Decks", "Sets", "Study
    // Sessions", "Pinned") rather than one generic title shared across every screen this host
    // serves.
    title: String,
    content: @Composable (PaddingValues) -> Unit
) {
    val isWideLayout = LocalIsDesktopWidth.current
    val sheetOnLeft = net.ericclark.studiare.LocalSideSheetOnLeft.current
    val outerFocusSuppressed = net.ericclark.studiare.LocalDockedSheetHasFocus.current
    val focusState = rememberDockedSideSheetFocusState(
        isWideLayout = isWideLayout,
        isOpen = sheetTab != null,
        sheetOnLeft = sheetOnLeft
    )

    net.ericclark.studiare.RegisterGlobalShortcutsKey {
        if (sheetTab == SortShortcutsSheetTab.SHORTCUTS) {
            onDismiss()
        } else {
            onTabChange(SortShortcutsSheetTab.SHORTCUTS)
            if (isWideLayout) focusState.requestFocus()
        }
    }

    if (isWideLayout) {
        // AnimatedVisibility's exit transition keeps composing its content for the duration of the
        // animation, even after `sheetTab` itself has already gone back to null - so without this,
        // the panel would vanish instantly (before the shrink/fade finishes) instead of animating
        // out. Remembering the last non-null tab keeps something valid to render throughout.
        var lastSheetTab by remember { mutableStateOf(sheetTab ?: SortShortcutsSheetTab.entries.first()) }
        LaunchedEffect(sheetTab) { sheetTab?.let { lastSheetTab = it } }
        val motionScheme = MaterialTheme.motionScheme
        // Starts at false regardless of sheetTab's actual initial value so the enter transition
        // still plays on this screen's very first composition instead of the panel just
        // appearing fully-sized - a plain `visible = sheetTab != null` skips animating whenever
        // true is also the initial value, since AnimatedVisibility treats that as "was already
        // visible."
        val panelVisibleState = remember { MutableTransitionState(false) }
        panelVisibleState.targetState = sheetTab != null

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
                    SortShortcutsSheetPanel(
                        viewModel = viewModel,
                        screenId = screenId,
                        sheetTab = lastSheetTab,
                        onTabChange = onTabChange,
                        onDismiss = onDismiss,
                        sortContent = sortContent,
                        title = title,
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
            SortShortcutsSheetModal(viewModel, screenId, sheetTab, onTabChange, onDismiss, sortContent, title, sheetOnLeft)
        }
    }
}

/** Compact/medium width: an edge-anchored overlay with a scrim, dismissible by tapping outside it. */
@Composable
private fun SortShortcutsSheetModal(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SortShortcutsSheetTab,
    onTabChange: (SortShortcutsSheetTab) -> Unit,
    onDismiss: () -> Unit,
    sortContent: @Composable () -> Unit,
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
            val sheetTopPadding = net.ericclark.studiare.rememberDesktopSafeDialogTopPadding()
            SortShortcutsSheetBody(
                viewModel = viewModel,
                screenId = screenId,
                sheetTab = sheetTab,
                onTabChange = onTabChange,
                onClose = onDismiss,
                sortContent = sortContent,
                title = title,
                autoFocusOnMount = true,
                showSheetHints = true,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = sheetTopPadding)
                    .padding(dimensions.paddingLarge)
            )
        }
    }
}

/** Desktop-sized width: a persistent, docked panel (no scrim) meant to sit as the trailing item of a [Row]. */
@Composable
private fun SortShortcutsSheetPanel(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SortShortcutsSheetTab,
    onTabChange: (SortShortcutsSheetTab) -> Unit,
    onDismiss: () -> Unit,
    sortContent: @Composable () -> Unit,
    title: String,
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
        SortShortcutsSheetBody(
            viewModel = viewModel,
            screenId = screenId,
            sheetTab = sheetTab,
            onTabChange = onTabChange,
            onClose = onDismiss,
            sortContent = sortContent,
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

/** The header/tab row/tab body shared by both [SortShortcutsSheetModal] and [SortShortcutsSheetPanel]. */
@Composable
private fun SortShortcutsSheetBody(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    sheetTab: SortShortcutsSheetTab,
    onTabChange: (SortShortcutsSheetTab) -> Unit,
    onClose: () -> Unit,
    sortContent: @Composable () -> Unit,
    title: String,
    autoFocusOnMount: Boolean = true,
    showSheetHints: Boolean = true,
    focusRequestTrigger: Int = 0,
    onHasFocusChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    // Same check the study-session sheet and CustomTopAppBar use to gate a keyboard-shortcuts
    // affordance on - nothing useful to show in the Shortcuts tab without a physical keyboard.
    val hasHardwareKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY
    val visibleTabs = remember(hasHardwareKeyboard) {
        if (hasHardwareKeyboard) SortShortcutsSheetTab.entries.toList() else SortShortcutsSheetTab.entries.filter { it != SortShortcutsSheetTab.SHORTCUTS }
    }
    // Covers a keyboard detaching while this sheet happens to be open on the now-hidden tab
    // (Chromebook/tablet with a detachable keyboard) - falls back to Sort instead of leaving the
    // tab row's selection pointed at a tab that's no longer there.
    LaunchedEffect(hasHardwareKeyboard, sheetTab) {
        if (!hasHardwareKeyboard && sheetTab == SortShortcutsSheetTab.SHORTCUTS) onTabChange(SortShortcutsSheetTab.SORT)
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
            ScrollableTabRow(
                selectedTabIndex = visibleTabs.indexOf(sheetTab).coerceAtLeast(0),
                edgePadding = 0.dp
            ) {
                visibleTabs.forEachIndexed { tabIdx, tab ->
                    val (icon, label) = when (tab) {
                        SortShortcutsSheetTab.SORT -> Icons.Default.Sort to getText(R.string.sort_shortcuts_sheet_tab_sort)
                        SortShortcutsSheetTab.SHORTCUTS -> Icons.Default.Keyboard to getText(R.string.session_sheet_tab_keyboard)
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

        // Same M3 Expressive lateral tab transition as the study-session sheet - content slides in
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
            label = "sortShortcutsSheetTab"
        ) { tab ->
            when (tab) {
                SortShortcutsSheetTab.SORT -> sortContent()
                // listMaxHeight set large: the Sort tab supplies its own scroll internally, and
                // Shortcuts should match that rather than being capped by its standalone-dialog
                // default (which exists only because that dialog has no outer scroll to defer to).
                SortShortcutsSheetTab.SHORTCUTS -> KeyboardShortcutsContent(
                    viewModel = viewModel,
                    currentScreen = screenId,
                    listMaxHeight = 2000.dp
                )
            }
        }
    }
    }
}

/**
 * Standard section layout shared by side-sheet tabs across the app (matching Home Options → Layout):
 * bold `primary` `titleSmall` section name, muted `bodySmall` description (when provided), section
 * content spaced by `spacingSmall`, and an optional trailing `HorizontalDivider` with `spacingMedium`
 * clearance before the next section.
 */
@Composable
fun SideSheetSection(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
        if (showDivider) {
            Spacer(Modifier.height(dimensions.spacingMedium))
            HorizontalDivider()
            Spacer(Modifier.height(dimensions.spacingMedium))
        }
    }
}

/**
 * One tab of a [ModalOptionsSheet] - a dynamic alternative to [SortShortcutsSheetTab]'s fixed
 * SORT/SHORTCUTS pair, since the merged Decks sheet shows a variable number of sort tabs
 * (Home's own, plus whatever pane is open) plus one combined Shortcuts tab.
 */
data class SideSheetTabSpec(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val content: @Composable () -> Unit
)

/**
 * The merged "Options" side sheet for [net.ericclark.studiare.screens.Screens.DecksScreen] - unlike
 * [SortShortcutsSheetHost], this is always a modal scrim-backed overlay (never a desktop-width
 * docked panel), since it can hold more than one screen's worth of sort content at once and a
 * docked panel would otherwise squeeze whatever pane is open into a sliver. [tabs] is built by the
 * caller from whichever screens are currently relevant (Home's own sort, plus the active pane's,
 * plus one merged Shortcuts tab) - [title] is generic ("Options") rather than per-screen.
 */
@Composable
fun ModalOptionsSheet(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    tabs: List<SideSheetTabSpec>,
    title: String = getText(R.string.options),
    initialTabId: String? = null
) {
    if (!isOpen || tabs.isEmpty()) return
    var selectedTabId by remember {
        mutableStateOf(
            if (initialTabId != null && tabs.any { it.id == initialTabId }) initialTabId
            else tabs.first().id
        )
    }
    LaunchedEffect(isOpen, initialTabId) {
        if (isOpen && initialTabId != null && tabs.any { it.id == initialTabId }) {
            selectedTabId = initialTabId
        }
    }
    // The tab list changes shape as panes open/close (e.g. a "Sets Sort" tab appears/disappears) -
    // fall back to the first tab if the previously selected one is no longer present.
    LaunchedEffect(tabs) {
        if (tabs.none { it.id == selectedTabId }) selectedTabId = tabs.first().id
    }
    val sheetOnLeft = net.ericclark.studiare.LocalSideSheetOnLeft.current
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
            // This Dialog is its own platform window (usePlatformDefaultWidth = false, filling
            // the whole screen height here), so unlike the main Activity content it doesn't
            // automatically get inset-padded away from the status bar or desktop caption bar.
            // rememberDesktopSafeDialogTopPadding() combines the Activity's own top inset and
            // freeform/desktop fallback (staying active even when a desktop window is shrunk to
            // Compact width) with the Dialog window's own safeDrawing inset.
            val sheetTopPadding = net.ericclark.studiare.rememberDesktopSafeDialogTopPadding()
            val selectedTabIndex = tabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .sideSheetKeyboardNav(
                        tabCount = tabs.size,
                        selectedTabIndex = selectedTabIndex,
                        onSelectTabIndex = { idx -> tabs.getOrNull(idx)?.let { selectedTabId = it.id } },
                        onClose = onDismiss,
                        autoFocusOnMount = true
                    )
                    .padding(top = sheetTopPadding)
                    .padding(dimensions.paddingLarge)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TooltipIconButton(
                        description = getText(R.string.close_capitalized),
                        onClick = onDismiss,
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
                    }
                }
                Spacer(Modifier.height(dimensions.spacingMedium))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val tabMinWidth = with(LocalDensity.current) { (constraints.maxWidth / tabs.size).toDp() }
                    val tabKeyMap = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)
                    ScrollableTabRow(
                        selectedTabIndex = tabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0),
                        edgePadding = 0.dp
                    ) {
                        tabs.forEachIndexed { tabIdx, tab ->
                            Tab(
                                selected = tab.id == selectedTabId,
                                onClick = { selectedTabId = tab.id },
                                modifier = Modifier
                                    .widthIn(min = tabMinWidth)
                                    .let { m ->
                                        if (tabIdx in tabKeyMap.indices) m.withShortcut(tabKeyMap[tabIdx], "${tabIdx + 1}") { selectedTabId = tab.id } else m
                                    }
                            ) {
                                SideSheetTabLabel(tab.icon, tab.label)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(dimensions.spacingMedium))

                val motionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = selectedTabId,
                    modifier = Modifier.weight(1f, fill = false),
                    transitionSpec = {
                        val forward = tabs.indexOfFirst { it.id == targetState } > tabs.indexOfFirst { it.id == initialState }
                        (slideInHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) width else -width } +
                            fadeIn(animationSpec = motionScheme.defaultEffectsSpec()))
                            .togetherWith(
                                slideOutHorizontally(animationSpec = motionScheme.defaultSpatialSpec()) { width -> if (forward) -width else width } +
                                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                            )
                    },
                    label = "modalOptionsSheetTab"
                ) { tabId ->
                    tabs.firstOrNull { it.id == tabId }?.content?.invoke()
                }
            }
        }
    }
}
