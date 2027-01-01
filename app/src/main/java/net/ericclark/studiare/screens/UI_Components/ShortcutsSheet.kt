package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.KeyboardShortcutsContent
import net.ericclark.studiare.LocalIsDesktopWidth
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.hintBadge
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * A side sheet that's nothing but [KeyboardShortcutsContent] - for a screen with keyboard
 * shortcuts to show but no sort/options of its own, so a tab row would have nothing to switch
 * between (unlike [SortShortcutsSheetHost], which always has at least a Sort tab alongside
 * Shortcuts). Same modal/docked mechanics as every other side sheet in this app (a *standard*
 * docked panel on desktop-sized width via [LocalIsDesktopWidth], a *modal* scrim-backed overlay
 * otherwise, the same close-X), just with no tab row at all since there's only ever the one thing
 * to show. [isOpen] is false when the sheet is closed, in which case [content] renders exactly as
 * it did before this wrapper existed.
 */
@Composable
fun ShortcutsSheetHost(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    isOpen: Boolean,
    onDismiss: () -> Unit,
    padding: PaddingValues,
    content: @Composable (PaddingValues) -> Unit
) {
    val isWideLayout = LocalIsDesktopWidth.current
    val sheetOnLeft = net.ericclark.studiare.LocalSideSheetOnLeft.current
    val outerFocusSuppressed = net.ericclark.studiare.LocalDockedSheetHasFocus.current
    val focusState = rememberDockedSideSheetFocusState(
        isWideLayout = isWideLayout,
        isOpen = isOpen,
        sheetOnLeft = sheetOnLeft
    )

    if (isWideLayout && isOpen) {
        Row(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (sheetOnLeft) {
                ShortcutsSheetPanel(
                    viewModel = viewModel,
                    screenId = screenId,
                    onDismiss = onDismiss,
                    autoFocusOnMount = focusState.autoFocusOnMount,
                    focusRequestTrigger = focusState.focusRequestTrigger,
                    onHasFocusChange = focusState.onPanelHasFocusChange,
                    focusHintLabel = focusState.focusSheetHintLabel,
                    showFocusHint = focusState.showFocusSheetHint
                )
                VerticalDivider()
            }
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
            if (!sheetOnLeft) {
                VerticalDivider()
                ShortcutsSheetPanel(
                    viewModel = viewModel,
                    screenId = screenId,
                    onDismiss = onDismiss,
                    autoFocusOnMount = focusState.autoFocusOnMount,
                    focusRequestTrigger = focusState.focusRequestTrigger,
                    onHasFocusChange = focusState.onPanelHasFocusChange,
                    focusHintLabel = focusState.focusSheetHintLabel,
                    showFocusHint = focusState.showFocusSheetHint
                )
            }
        }
    } else {
        CompositionLocalProvider(net.ericclark.studiare.LocalDockedSheetHasFocus provides (outerFocusSuppressed || isOpen)) {
            content(padding)
        }
        if (isOpen) {
            ShortcutsSheetModal(viewModel, screenId, onDismiss, sheetOnLeft)
        }
    }
}

/** Compact/medium width: an edge-anchored overlay with a scrim, dismissible by tapping outside it. */
@Composable
private fun ShortcutsSheetModal(viewModel: FlashcardViewModel, screenId: ShortcutScreen, onDismiss: () -> Unit, sheetOnLeft: Boolean) {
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
            ShortcutsSheetBody(
                viewModel = viewModel,
                screenId = screenId,
                onClose = onDismiss,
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
private fun ShortcutsSheetPanel(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    onDismiss: () -> Unit,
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
        ShortcutsSheetBody(
            viewModel = viewModel,
            screenId = screenId,
            onClose = onDismiss,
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

/** The header/content shared by both [ShortcutsSheetModal] and [ShortcutsSheetPanel]. */
@Composable
private fun ShortcutsSheetBody(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    onClose: () -> Unit,
    autoFocusOnMount: Boolean = true,
    showSheetHints: Boolean = true,
    focusRequestTrigger: Int = 0,
    onHasFocusChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    KeyboardFocusRingScope {
    Column(
        modifier = modifier.sideSheetKeyboardNav(
            tabCount = 1,
            selectedTabIndex = 0,
            onSelectTabIndex = {},
            onClose = onClose,
            autoFocusOnMount = autoFocusOnMount,
            focusRequestTrigger = focusRequestTrigger,
            onHasFocusChange = onHasFocusChange
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(getText(R.string.keyboard_shortcuts), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TooltipIconButton(
                description = getText(R.string.close_capitalized),
                onClick = onClose,
                modifier = if (showSheetHints) Modifier.withShortcut(Key.Escape, "Esc") { onClose() } else Modifier
            ) {
                Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
            }
        }
        Spacer(Modifier.height(dimensions.spacingMedium))
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            KeyboardShortcutsContent(viewModel = viewModel, currentScreen = screenId, listMaxHeight = 2000.dp)
        }
    }
    }
}
