package net.ericclark.studiare

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.data.*
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import net.ericclark.studiare.components.getText
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.MutableTransitionState
import net.ericclark.studiare.ui.theme.pressSquish
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import coil.compose.AsyncImage
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import net.ericclark.studiare.components.WindowSizeOverlay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.font.FontStyle
import net.ericclark.studiare.screens.UI_Components.ConfirmationFocusTarget
import net.ericclark.studiare.screens.UI_Components.KeyboardFocusRingScope
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.directionalFormKeyboardNav
import net.ericclark.studiare.screens.UI_Components.stepConfirmationFocus
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.RichText

/**
 * Shared "which page is active" logic for the dot indicators below any `LazyRow`-based carousel
 * (session tiles, presets, sets, decks, ...): the active indicator is the first item that's fully
 * visible in the viewport (i.e. the left-most fully-on-screen card), not whichever item happens to
 * be nearest the viewport's center. Falls back to the left-most visible item (even if only
 * partially visible) on the rare frame where nothing is fully visible, e.g. mid-fling or an item
 * wider than the viewport itself.
 */
@Composable
fun rememberCarouselIndicatorIndex(listState: LazyListState): State<Int> = remember {
    derivedStateOf {
        val layoutInfo = listState.layoutInfo
        val visibleItemsInfo = layoutInfo.visibleItemsInfo
        if (visibleItemsInfo.isEmpty()) {
            0
        } else {
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            visibleItemsInfo.firstOrNull { it.offset >= viewportStart && it.offset + it.size <= viewportEnd }?.index
                ?: visibleItemsInfo.first().index
        }
    }
}

/**
 * The row of dots below a `LazyRow`-based carousel (session tiles, presets, the session side
 * sheet's stat cards, ...), driven by [rememberCarouselIndicatorIndex]. Extracted here once a
 * third carousel needed the exact same row - callers still guard `itemCount > 1` themselves
 * before showing it, since a single-item carousel has nothing to indicate.
 */
@Composable
fun CarouselDotsIndicator(itemCount: Int, listState: LazyListState, modifier: Modifier = Modifier) {
    val currentIndex by rememberCarouselIndicatorIndex(listState)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(itemCount) { index ->
            val isSelected = index == currentIndex
            val width by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (isSelected) 24.dp else 8.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "dotWidth"
            )
            val color by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                label = "dotColor"
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Shared "Select Collection" dialog. Used both by the compact-mode collection
 * name/dropdown in the top app bar and by the wide-screen NavigationRail's
 * collections button, so both entry points open the exact same UI.
 */
@Composable
fun CollectionPickerDialog(
    selectedCollectionId: String?,
    allCollections: List<CollectionWithDecks>,
    onSelectCollection: (String?) -> Unit,
    onEditCollections: () -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog), // M3 Expressive Dialog Shape
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(max = 500.dp)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = getText(R.string.select_collection),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    item {
                        SelectableDialogItem(
                            text = getText(R.string.decks_all),
                            isSelected = selectedCollectionId == null,
                            onClick = { onSelectCollection(null) }
                        )
                    }
                    items(allCollections, key = { it.collection.id }) { collectionData ->
                        SelectableDialogItem(
                            text = collectionData.collection.name,
                            isSelected = selectedCollectionId == collectionData.collection.id,
                            onClick = { onSelectCollection(collectionData.collection.id) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) {
                        Text(getText(R.string.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onEditCollections,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.M, "M") { onEditCollections() }
                    ) {
                        Text(getText(R.string.manage_collections))
                    }
                }
            }
        }
    }
}


@Composable
fun SelectableDialogItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val interactionSource = remember { MutableInteractionSource() }

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        label = "containerColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "contentColor"
    )
    val fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressSquish(interactionSource, 0.97f)
            .clip(RoundedCornerShape(dimensions.cornerRadiusLarge))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(vertical = 16.dp, horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = fontWeight),
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Icon(Icons.Default.Check, contentDescription = getText(R.string.selected), tint = contentColor)
        }
    }
}

/**
 * The minimum top offset a dialog's own content needs to reserve before centering/sizing itself,
 * so a centered [Card] capped at a fraction of the full window height (e.g. `fillMaxHeight(0.9f)`)
 * can't have its top edge poke up under the window's own chrome in Android's desktop-windowing/
 * freeform mode. A percentage-of-full-height cap alone isn't enough: the small leftover margin at
 * the very top from a 90%/95%-tall card isn't guaranteed to be at least as tall as that chrome, and
 * `WindowInsets.captionBar`/`safeDrawing` can still read as 0dp in some desktop/emulator
 * environments even with [AnimatedDialog]'s own `decorFitsSystemWindows(false)` fix applied, so
 * this also guarantees a minimum offset on desktop width rather than trusting the inset alone.
 * Wrap the dialog's content in `Box(Modifier.fillMaxSize().padding(top = thisValue),
 * contentAlignment = Alignment.Center) { /* the Card */ }` so the Card's own height fraction is
 * computed against space that already excludes the chrome.
 */
@Composable
fun rememberDesktopSafeDialogTopPadding(): androidx.compose.ui.unit.Dp {
    val hostSafeTop = net.ericclark.studiare.LocalActivitySafeTopPadding.current
    val dialogSafeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    return maxOf(hostSafeTop, dialogSafeTop)
}

/**
 * A drop-in replacement for [Dialog] that scales+fades its content in and out using the
 * current [MaterialTheme.motionScheme], instead of the platform's instant show/hide.
 * [onDismissRequest] is only invoked once the exit animation finishes, so callers can
 * safely remove the dialog from composition (e.g. `showDialog = false`) in response to it.
 */
@Composable
fun AnimatedDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    // True for every dialog except confirmation/warning ones (ConfirmationDialog below passes
    // false, as do the handful of hand-rolled yes/no dialogs that don't go through it) and the
    // rare "must pick one of these options" dialog that already disables every other dismiss path
    // too. Needed because DialogProperties.dismissOnClickOutside (the platform's own version of
    // this) can't do the job here: the Box below already fills the whole Dialog window itself (see
    // its own comment for why), so there's no "outside the content" region left at the Android
    // Window level for the platform to detect a click outside on - every tap, even on the dimmed
    // scrim, is technically a tap inside this window's one and only content view.
    dismissOnScrimClick: Boolean = true,
    // Edge-anchored presentations (the study-session side sheet's modal variant,
    // SessionSheetModal) pass Alignment.CenterEnd + a slide transition instead of these centered-
    // dialog defaults; every other caller is unaffected since both default to the original
    // centered scale+fade.
    contentAlignment: Alignment = Alignment.Center,
    enter: EnterTransition = fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
    exit: ExitTransition = fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
    // Null (the default) draws no scrim of our own, relying entirely on the platform Dialog
    // window's own dim-behind — which is what every existing caller already looks right with, so
    // changing the default here would darken every dialog in the app a second time. Only
    // TutorialDialog passes a real color for now: in Android's desktop-windowing mode the
    // platform's dim-behind doesn't render at all (confirmed via screenshot — the rest of the app
    // stays fully visible and undimmed behind the tutorial card), so that dialog draws its own.
    scrimColor: Color? = null,
    content: @Composable () -> Unit
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = true

    // Lets screens (see Modifier.autoFocusable) know not to reclaim keyboard focus for
    // themselves while a dialog is on top of them.
    DisposableEffect(Unit) {
        DialogTracker.openCount.intValue++
        onDispose { DialogTracker.openCount.intValue-- }
    }

    LaunchedEffect(visibleState) {
        snapshotFlow { visibleState.isIdle && !visibleState.targetState }
            .collect { shouldDismiss -> if (shouldDismiss) onDismissRequest() }
    }

    Dialog(
        onDismissRequest = { visibleState.targetState = false },
        properties = properties
    ) {
        val view = LocalView.current
        val dialogWindow = remember(view) {
            var current: Any? = view
            while (current != null) {
                if (current is DialogWindowProvider) {
                    return@remember current.window
                }
                current = (current as? android.view.View)?.parent
            }
            null
        }
        SideEffect {
            dialogWindow?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
            }
        }

        // Each Dialog owns its own Android Window above MainActivity, so host a dialog-scoped
        // Alt-hint overlay and ShortcutRegistry here — holding an enabled Alt key inside any modal
        // side sheet or dialog shows that dialog's live shortcut badges and dispatches Alt+<key>
        // cleanly (intercepted pre-IME so on-screen keyboards like Gboard don't open their emoji
        // picker when Alt is pressed inside a text field).
        val altHintKeyConfig = LocalAltHintKeyConfig.current
        var isDialogHintMode by remember { mutableStateOf(false) }
        val dialogShortcutRegistry = remember { ShortcutRegistry() }
        val dialogCtrlShortcutRegistry = remember { ShortcutRegistry() }
        val dialogHintOverlay = remember { HintOverlayState() }

        LaunchedEffect(altHintKeyConfig) {
            if (!altHintKeyConfig.useLeftAlt && !altHintKeyConfig.useRightAlt) {
                isDialogHintMode = false
            }
        }

        val handleDialogKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { event ->
            val isRepeat = (event.nativeKeyEvent as android.view.KeyEvent).repeatCount > 0
            if (altHintKeyConfig.matches(event.key)) {
                if (event.type == KeyEventType.KeyDown) isDialogHintMode = true
                if (event.type == KeyEventType.KeyUp) isDialogHintMode = false
                true
            } else if (event.type == KeyEventType.KeyDown && !isRepeat && isDialogHintMode) {
                dialogShortcutRegistry.trigger(event.key)
            } else if (event.type == KeyEventType.KeyDown && !isRepeat &&
                (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed
            ) {
                dialogCtrlShortcutRegistry.trigger(event.key)
            } else {
                false
            }
        }

        CompositionLocalProvider(
            LocalHintMode provides isDialogHintMode,
            LocalShortcutRegistry provides dialogShortcutRegistry,
            LocalCtrlShortcutRegistry provides dialogCtrlShortcutRegistry,
            LocalHintOverlay provides dialogHintOverlay
        ) {
        KeyboardFocusRingScope(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = (if (scrimColor != null) Modifier.fillMaxSize().background(scrimColor) else Modifier.fillMaxSize())
                .onFocusChanged { if (!it.hasFocus) isDialogHintMode = false }
                .onPreInterceptKeyBeforeSoftKeyboard(handleDialogKeyEvent)
                .onPreviewKeyEvent(handleDialogKeyEvent)
                .then(
                    if (dismissOnScrimClick) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { visibleState.targetState = false } // same path back/outside-click already use
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = contentAlignment
        ) {
            AnimatedVisibility(
                visibleState = visibleState,
                // wrapContentSize(): with `usePlatformDefaultWidth = false` (used by most dialogs
                // here for edge-to-edge width on phones), Android measures the Dialog window's
                // root content with an EXACTLY/tight width spec (MATCH_PARENT), not a loose/AT_MOST
                // one — confirmed via ViewRootImpl.getRootMeasureSpec. A tight incoming constraint
                // breaks every dialog's own `Modifier.widthIn(max = 560.dp)`-style cap: `widthIn`
                // "enforces incoming" by coercing its own target range to stay WITHIN whatever the
                // parent already dictated, so when the parent is tight at, say, 852dp, the 560dp
                // cap gets clamped back UP to 852dp instead of shrinking it — the cap becomes a
                // total no-op on any screen wider than its own max. (Window HEIGHT uses
                // WRAP_CONTENT/AT_MOST, i.e. a genuinely loose constraint, which is why each
                // dialog's `heightIn(max = ...)` cap already worked correctly on its own.)
                // wrapContentSize() loosens the constraint this AnimatedVisibility hands down to
                // `content()` back to a real 0..852 range, so every dialog's own existing
                // widthIn/heightIn chain resolves the way it was written to, and this Box's
                // contentAlignment then centers the correctly-capped result — without editing the
                // ~40 individual dialog call sites that rely on this pattern. Dialogs that
                // deliberately want more than the 560dp cap (the Anki field-mapping dialog's
                // drag-and-drop canvas, ManualSetCreatorDialog) size themselves via
                // fillMaxSize()/fillMaxWidth(fraction) instead of widthIn, both of which compute
                // from the incoming constraint's max regardless of looseness — unaffected by this.
                modifier = Modifier.wrapContentSize(),
                // NOT expandVertically/shrinkVertically: unlike scale, those actually animate the
                // AnimatedVisibility container's real layout height frame-by-frame, not just a visual
                // transform. Several dialogs under this shared wrapper size their own content as a
                // fraction of whatever height they're given (CreateStudySessionDialog's
                // Modifier.fillMaxHeight(0.98f) plus its own documented "infinite-height probe" for
                // its weighted panels is one) — fighting that against a container whose height is
                // itself mid-animation caused a genuine measure/animate feedback loop (confirmed via
                // screen recording: the dialog's content visibly flickered open/closed in a cycle
                // instead of settling). A plain fade has no layout-size component at all, so it can't
                // conflict with any dialog's internal sizing logic — still not scale, just not
                // spatial either, which M3 doesn't require.
                enter = enter,
                // Exit uses the fast spec (see MainActivity's NavHost transitions for why) so the
                // dialog clears quickly instead of cross-fading at full duration against new content.
                exit = exit
            ) {
                // A tap anywhere in the Box above (the dimmed scrim) is a valid dismiss, but a tap
                // that lands on the dialog's own real content is not - without something here to
                // consume it first, it would otherwise bubble out to that Box's own clickable
                // (dispatched there regardless, since this content sits inside that Box's bounds)
                // and dismiss the dialog from a tap on its own blank padding, not just outside it.
                if (dismissOnScrimClick) {
                    Box(
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {}
                    ) {
                        content()
                    }
                } else {
                    content()
                }
            }
            ShortcutHintOverlay(state = dialogHintOverlay, visible = isDialogHintMode)
            if (LocalShowSizeOverlay.current) {
                WindowSizeOverlay(Modifier.align(Alignment.TopEnd))
            }
        }
        }
        }
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmButtonText: String? = null,
    dismissButtonText: String? = null, // ADD THIS PARAMETER
    // Hero image: every short confirmation dialog gets one by default (M3 basic-dialog pattern —
    // an icon above the title is what licenses the title/text centering below). Callers that want
    // no icon can pass icon = null explicitly.
    icon: @Composable (() -> Unit)? = {
        Icon(
            imageVector = Icons.Filled.Emergency,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(32.dp)
        )
    },
    // Opt-in — only destructive confirmations (delete/clear/wipe, where losing the dialog's data
    // might sting) pass this; it's not shown app-wide on every confirmation. Dismisses this
    // dialog first (the caller's own onDismiss), then hands off to the export flow, same as
    // tapping Cancel would — the confirmed action never happens.
    onBackupData: (() -> Unit)? = null,
    confirmButtonColors: ButtonColors? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val buttonShape = RoundedCornerShape(dimensions.cornerRadiusButton)
    val isDestructive = onBackupData != null || confirmButtonColors != null
    val hasBackupData = onBackupData != null
    // Safe default: destructive confirmations activate Cancel when Enter is pressed without arrow
    // navigation; non-destructive confirmations activate Confirm. Any arrow key reveals the 3.dp
    // primary outline starting on the safe default button.
    var focusedTarget by remember { mutableStateOf<ConfirmationFocusTarget?>(null) }
    val dialogFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { dialogFocusRequester.requestFocus() } }
    val onBackupClick: (() -> Unit)? = onBackupData?.let { backup -> { onDismiss(); backup() } }

    // A confirmation/warning dialog needs an explicit button tap, not an easy-to-trigger-by-accident
    // scrim click, since its two choices usually aren't equally safe to land on by accident.
    AnimatedDialog(onDismissRequest = onDismiss, dismissOnScrimClick = false) {
        Surface(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .focusRequester(dialogFocusRequester)
                .focusable()
                .clearKeyboardFocusOnPointerDown { focusedTarget = null }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            onDismiss()
                            true
                        }
                        Key.DirectionLeft -> {
                            focusedTarget = stepConfirmationFocus(focusedTarget, TileNavDirection.LEFT, hasBackupData, isDestructive)
                            true
                        }
                        Key.DirectionRight -> {
                            focusedTarget = stepConfirmationFocus(focusedTarget, TileNavDirection.RIGHT, hasBackupData, isDestructive)
                            true
                        }
                        Key.DirectionUp -> {
                            focusedTarget = stepConfirmationFocus(focusedTarget, TileNavDirection.UP, hasBackupData, isDestructive)
                            true
                        }
                        Key.DirectionDown -> {
                            focusedTarget = stepConfirmationFocus(focusedTarget, TileNavDirection.DOWN, hasBackupData, isDestructive)
                            true
                        }
                        Key.Tab -> {
                            val order = buildList {
                                if (hasBackupData) add(ConfirmationFocusTarget.BACKUP_DATA)
                                add(ConfirmationFocusTarget.CANCEL)
                                add(ConfirmationFocusTarget.CONFIRM)
                            }
                            val curIdx = focusedTarget?.let { order.indexOf(it) } ?: -1
                            focusedTarget = order[(curIdx + 1) % order.size]
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            val target = focusedTarget ?: if (isDestructive) ConfirmationFocusTarget.CANCEL else ConfirmationFocusTarget.CONFIRM
                            when (target) {
                                ConfirmationFocusTarget.BACKUP_DATA -> onBackupClick?.invoke()
                                ConfirmationFocusTarget.CANCEL -> onDismiss()
                                ConfirmationFocusTarget.CONFIRM -> onConfirm()
                            }
                            true
                        }
                        else -> false
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .widthIn(min = 280.dp, max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (icon != null) {
                    Box(modifier = Modifier.padding(bottom = dimensions.spacingSmall)) { icon() }
                }
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(dimensions.spacingSmall))
                Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (onBackupClick != null) {
                    Spacer(modifier = Modifier.height(dimensions.spacingLarge))
                    FilledTonalButton(
                        onClick = onBackupClick,
                        shape = buttonShape,
                        modifier = Modifier
                            .then(
                                if (focusedTarget == ConfirmationFocusTarget.BACKUP_DATA) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, buttonShape)
                                } else Modifier
                            )
                            .withShortcut(Key.B, "B") { onBackupClick() }
                    ) {
                        Text(getText(R.string.backup_data))
                        Spacer(modifier = Modifier.width(dimensions.spacingSmall))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        shape = buttonShape,
                        modifier = Modifier
                            .then(
                                if (focusedTarget == ConfirmationFocusTarget.CANCEL) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, buttonShape)
                                } else Modifier
                            )
                            .withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) {
                        Text(dismissButtonText ?: getText(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(dimensions.spacingSmall))
                    Button(
                        onClick = onConfirm,
                        shape = buttonShape,
                        colors = confirmButtonColors ?: ButtonDefaults.buttonColors(),
                        modifier = Modifier
                            .then(
                                if (focusedTarget == ConfirmationFocusTarget.CONFIRM) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, buttonShape)
                                } else Modifier
                            )
                            .withCtrlShortcut(Key.Enter, "Ctrl+↵", aliasKeys = listOf(Key.NumPadEnter)) { onConfirm() }
                    ) {
                        Text(confirmButtonText ?: getText(R.string.confirm))
                    }
                }
            }
        }
    }
}

/**
 * Shown once, right before the system SAF folder picker, anywhere [net.ericclark.studiare.LocalEnsureMediaFolder]
 * is about to launch it — Settings' own "Choose Folder" button included — so the user knows why
 * they're being asked to pick a folder before the (otherwise unexplained) system picker appears.
 */
@Composable
fun MediaFolderExplainerDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmationDialog(
        title = getText(R.string.media_folder_explainer_title),
        text = getText(R.string.media_folder_explainer_text),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmButtonText = getText(R.string.media_folder_explainer_confirm),
        icon = {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
    )
}

/**
 * Shown when the file about to be attached would collide with one already in the deck's media
 * subfolder — lets the user choose [net.ericclark.studiare.components.MediaStorageUtils.ConflictResolution]
 * rather than silently picking one.
 */
@Composable
fun MediaFileConflictDialog(
    fileName: String,
    onSkip: () -> Unit,
    onOverwrite: () -> Unit,
    onRename: () -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(onDismissRequest = onDismiss, dismissOnScrimClick = false) {
        Surface(
            modifier = Modifier.dialogKeyboardNav(onDismiss = onDismiss),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .widthIn(min = 280.dp, max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp).padding(bottom = dimensions.spacingSmall)
                )
                Text(
                    getText(R.string.media_file_conflict_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(dimensions.spacingSmall))
                Text(
                    getText(R.string.media_file_conflict_text).format(fileName),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(dimensions.spacingLarge))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    Button(
                        onClick = onRename,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.R, "R") { onRename() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_rename)) }
                    OutlinedButton(
                        onClick = onOverwrite,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.O, "O") { onOverwrite() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_overwrite)) }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.S, "S") { onSkip() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_skip)) }
                }
            }
        }
    }
}

/**
 * Shown once per Anki import when its media-conflict detection pass finds at least one file that
 * would collide with one already in its destination deck folder — unlike [MediaFileConflictDialog]
 * (one file attached by hand), this applies the chosen resolution to every conflicting file in
 * the import, since a package can reference hundreds of media files and asking per file would
 * mean hundreds of dialogs.
 */
@Composable
fun AnkiMediaConflictDialog(
    conflictCount: Int,
    onSkip: () -> Unit,
    onOverwrite: () -> Unit,
    onRename: () -> Unit,
    /** Also fired by backing out any other way (scrim click, system back) — there's no safe
     * resolution to assume for a whole import's worth of conflicts, so backing out stops the
     * import entirely rather than silently picking one. */
    onCancel: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(onDismissRequest = onCancel, dismissOnScrimClick = false) {
        Surface(
            modifier = Modifier.dialogKeyboardNav(onDismiss = onCancel),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .widthIn(min = 280.dp, max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp).padding(bottom = dimensions.spacingSmall)
                )
                Text(
                    getText(R.string.anki_media_conflict_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(dimensions.spacingSmall))
                Text(
                    pluralStringResource(R.plurals.anki_media_conflict_text, conflictCount, conflictCount),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(dimensions.spacingSmall))
                Text(
                    getText(R.string.anki_media_conflict_applies_to_all),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(dimensions.spacingLarge))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                    Button(
                        onClick = onRename,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.R, "R") { onRename() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_rename)) }
                    OutlinedButton(
                        onClick = onOverwrite,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.O, "O") { onOverwrite() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_overwrite)) }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.K, "K") { onSkip() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.media_file_conflict_keep_existing)) }
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth().withShortcut(Key.Escape, "Esc") { onCancel() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.cancel_import)) }
                }
            }
        }
    }
}

/**
 * Full-screen, scrollable view of one side of a study card — its main text plus every note field
 * (text and media), all rendered at full size with full formatting (not the small inline
 * thumbnails [MediaThumbnail] shows on the card itself). Opened by a long-press anywhere on the
 * card in [CommonFlashcard], replacing the old per-thumbnail "view just this one media note"
 * interaction.
 */
@Composable
fun FullScreenCardViewerDialog(
    text: String,
    isRichText: Boolean,
    notes: List<NoteField>,
    tags: List<TagDefinition>,
    containerColor: Color,
    contentColor: Color,
    onDismiss: () -> Unit,
    backText: String? = null,
    isBackRichText: Boolean = false,
    backNotes: List<NoteField> = emptyList()
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val isCompactWidth = windowWidthSizeClass == WindowWidthSizeClass.Compact
    val hasBackSide = backText != null || backNotes.isNotEmpty()
    var showingBack by remember(text, backText) { mutableStateOf(false) }
    var isExpandedFullScreen by remember(text, backText) { mutableStateOf(false) }
    val useFullScreen = isCompactWidth || isExpandedFullScreen
    val topSafePadding = rememberDesktopSafeDialogTopPadding()

    // Use the exact same vertical 3D flip animation (rotationX + MediumBouncy/Low spring +
    // LocalCardFlipAnimated) that study-session flashcards use in CommonFlashcard.
    val rotationX = remember(text, backText) { androidx.compose.animation.core.Animatable(0f) }
    val animateFlip = net.ericclark.studiare.ui.theme.LocalCardFlipAnimated.current
    LaunchedEffect(showingBack) {
        val target = if (showingBack) 180f else 0f
        if (animateFlip) {
            rotationX.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        } else {
            rotationX.snapTo(target)
        }
    }
    val isXFlipped = ((kotlin.math.abs(rotationX.value) + 90f) / 180f).toInt() % 2 != 0
    val visualShowingBack = hasBackSide && isXFlipped
    val activeText = if (visualShowingBack) backText.orEmpty() else text
    val activeIsRichText = if (visualShowingBack) isBackRichText else isRichText
    val activeNotes = if (visualShowingBack) backNotes else notes

    // Size the modal card consistently across Front and Back so flipping never causes the card
    // frame to jump size mid-rotation.
    val allNotes = remember(notes, backNotes) { notes + backNotes }
    val longestTextLength = remember(text, backText) { maxOf(text.length, backText?.length ?: 0) }
    val isLargeCard = remember(allNotes, longestTextLength) {
        val hasVisualMedia = allNotes.any { it.type == MediaType.IMAGE || it.type == MediaType.VIDEO }
        val hasRichNotes = allNotes.size >= 3 || allNotes.any { it.content.length > 140 }
        hasVisualMedia || hasRichNotes || longestTextLength > 160
    }

    val scrollState = rememberScrollState()
    val viewerCoroutineScope = rememberCoroutineScope()
    LaunchedEffect(visualShowingBack) {
        scrollState.scrollTo(0)
    }

    DisposableEffect(Unit) {
        DialogTracker.openCount.intValue++
        onDispose { DialogTracker.openCount.intValue-- }
    }

    // Bypasses AnimatedDialog (the card itself provides its own 3D flip & scrim), so it needs its
    // own copy of the "debug overlay shares this dialog's window" fix and dialog-scoped Alt hints.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = !useFullScreen
        )
    ) {
        val view = LocalView.current
        val dialogWindow = remember(view) {
            var current: Any? = view
            while (current != null) {
                if (current is DialogWindowProvider) {
                    return@remember current.window
                }
                current = (current as? android.view.View)?.parent
            }
            null
        }
        SideEffect {
            dialogWindow?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
            }
        }

        val altHintKeyConfig = LocalAltHintKeyConfig.current
        var isViewerHintMode by remember { mutableStateOf(false) }
        val viewerShortcutRegistry = remember { ShortcutRegistry() }
        val viewerHintOverlay = remember { HintOverlayState() }

        LaunchedEffect(altHintKeyConfig) {
            if (!altHintKeyConfig.useLeftAlt && !altHintKeyConfig.useRightAlt) {
                isViewerHintMode = false
            }
        }

        val handleViewerAltKey: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { event ->
            if (altHintKeyConfig.matches(event.key)) {
                if (event.type == KeyEventType.KeyDown) isViewerHintMode = true
                if (event.type == KeyEventType.KeyUp) isViewerHintMode = false
                true
            } else if (event.type == KeyEventType.KeyDown && isViewerHintMode) {
                viewerShortcutRegistry.trigger(event.key)
            } else {
                false
            }
        }

        CompositionLocalProvider(
            LocalHintMode provides isViewerHintMode,
            LocalShortcutRegistry provides viewerShortcutRegistry,
            LocalHintOverlay provides viewerHintOverlay
        ) {
        KeyboardFocusRingScope(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { if (!it.hasFocus) isViewerHintMode = false }
                .onPreInterceptKeyBeforeSoftKeyboard(handleViewerAltKey)
                .onKeyEvent { event ->
                    // Bare Space flips Front/Back when no header button consumed it (e.g., before
                    // arrow-navigating into the header row); focused buttons handle Enter/Space themselves.
                    if (event.type == KeyEventType.KeyDown &&
                        !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed &&
                        event.key == Key.Spacebar && hasBackSide
                    ) {
                        showingBack = !showingBack
                        true
                    } else false
                }
                .directionalFormKeyboardNav(
                    autoFocusOnMount = true,
                    onPreviewKey = { event ->
                        if (handleViewerAltKey(event)) return@directionalFormKeyboardNav true
                        if (event.type != KeyEventType.KeyDown) return@directionalFormKeyboardNav false
                        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@directionalFormKeyboardNav false
                        when (event.key) {
                            Key.Escape -> {
                                EscapeKeyGuard.suppressNextKeyUp = true
                                onDismiss()
                                true
                            }
                            Key.F -> {
                                if (!isCompactWidth) {
                                    isExpandedFullScreen = !isExpandedFullScreen
                                    true
                                } else false
                            }
                            Key.PageDown -> {
                                viewerCoroutineScope.launch { scrollState.animateScrollBy(360f) }
                                true
                            }
                            Key.PageUp -> {
                                viewerCoroutineScope.launch { scrollState.animateScrollBy(-360f) }
                                true
                            }
                            else -> false
                        }
                    },
                    onUnhandledArrow = { key ->
                        when (key) {
                            Key.DirectionDown -> {
                                viewerCoroutineScope.launch { scrollState.animateScrollBy(180f) }
                                true
                            }
                            Key.DirectionUp -> {
                                viewerCoroutineScope.launch { scrollState.animateScrollBy(-180f) }
                                true
                            }
                            else -> false
                        }
                    }
                )
        ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(if (useFullScreen) containerColor else Color.Black.copy(alpha = 0.55f))
                .then(
                    if (!useFullScreen) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { onDismiss() }
                        }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (!useFullScreen) {
                        Modifier
                            .padding(top = topSafePadding)
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val viewportHeight = maxHeight
            val minCardHeight = if (isLargeCard) 420.dp else 320.dp
            val maxCardHeight = (viewportHeight * if (isLargeCard) 0.90f else 0.78f)
                .coerceAtLeast(minCardHeight)
            val maxCardWidth = if (isLargeCard) 960.dp else 560.dp
            val minBodyHeight = (minCardHeight - 76.dp).coerceAtLeast(180.dp)
            val maxBodyHeight = (maxCardHeight - 76.dp).coerceAtLeast(minBodyHeight)

            val cardModifier = if (useFullScreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .widthIn(min = 320.dp, max = maxCardWidth)
                    .fillMaxWidth()
                    .heightIn(min = minCardHeight, max = maxCardHeight)
                    .pointerInput(Unit) {
                        detectTapGestures {}
                    }
            }

            Surface(
                modifier = cardModifier
                    .graphicsLayer {
                        this.rotationX = rotationX.value
                        cameraDistance = 12f * density
                    },
                shape = if (useFullScreen) RoundedCornerShape(0.dp) else RoundedCornerShape(dimensions.cornerRadiusDialog),
                color = containerColor,
                contentColor = contentColor,
                shadowElevation = if (useFullScreen) 0.dp else 12.dp,
                border = if (useFullScreen) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (useFullScreen) Modifier.fillMaxSize() else Modifier)
                        .graphicsLayer {
                            // Counteract the vertical flip past 90° so text and controls stay upright.
                            if (isXFlipped) this.rotationX = 180f
                        }
                ) {
                    // Header row: centered Front/Back flip toggle + top-end Expand (on wide screens) and Close buttons.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = if (useFullScreen) topSafePadding + 12.dp else 14.dp,
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 6.dp
                            )
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        if (hasBackSide) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .withShortcut(Key.Spacebar, "Space") { showingBack = !showingBack }
                            ) {
                                net.ericclark.studiare.screens.UI_Components.ConnectedButtonGroup(
                                    items = listOf(false, true),
                                    selected = showingBack,
                                    onSelected = { showingBack = it },
                                    labelFor = { isBack -> getText(if (isBack) R.string.back else R.string.front) },
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    modifier = Modifier.width(IntrinsicSize.Min)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isCompactWidth) {
                                val toggleDesc = getText(
                                    if (isExpandedFullScreen) R.string.exit_full_screen else R.string.view_full_screen
                                )
                                TooltipIconButton(
                                    description = toggleDesc,
                                    onClick = { isExpandedFullScreen = !isExpandedFullScreen },
                                    modifier = Modifier.withShortcut(Key.F, "F") { isExpandedFullScreen = !isExpandedFullScreen }
                                ) {
                                    Icon(
                                        imageVector = if (isExpandedFullScreen) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                        contentDescription = toggleDesc,
                                        tint = contentColor
                                    )
                                }
                            }
                            TooltipIconButton(
                                description = getText(R.string.close_capitalized),
                                onClick = onDismiss,
                                modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = getText(R.string.close_capitalized),
                                    tint = contentColor
                                )
                            }
                        }
                    }

                    // Centered single-column body: vertically centers short cards and scrolls
                    // smoothly from the top when content exceeds the available card height.
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (useFullScreen) {
                                    Modifier.weight(1f)
                                } else {
                                    Modifier.heightIn(min = minBodyHeight, max = maxBodyHeight)
                                }
                            )
                    ) {
                        val contentMinHeight = if (useFullScreen) maxHeight else minBodyHeight
                        val textNotes = activeNotes.filter {
                            it.type == MediaType.PLAIN_TEXT || it.type == MediaType.RICH_TEXT || it.type == MediaType.HTML || it.type == MediaType.WEB_LINK
                        }
                        val mediaNotes = activeNotes.filter {
                            it.type == MediaType.IMAGE || it.type == MediaType.VIDEO || it.type == MediaType.AUDIO
                        }
                        val mainTextStyle = if (textNotes.isEmpty() && mediaNotes.isEmpty() && activeText.length <= 40) {
                            MaterialTheme.typography.displaySmall
                        } else {
                            MaterialTheme.typography.headlineLarge
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .heightIn(min = contentMinHeight)
                                .padding(
                                    top = 12.dp,
                                    bottom = if (useFullScreen) 48.dp else 28.dp,
                                    start = 24.dp,
                                    end = 24.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (activeIsRichText) {
                                val state = rememberRichTextState()
                                LaunchedEffect(activeText) { state.setHtml(activeText) }
                                RichText(state = state, style = mainTextStyle, textAlign = TextAlign.Center, color = contentColor)
                            } else {
                                Text(text = activeText, style = mainTextStyle, textAlign = TextAlign.Center, color = contentColor)
                            }

                            if (textNotes.isNotEmpty() || mediaNotes.isNotEmpty()) Spacer(Modifier.height(28.dp))

                            textNotes.forEach { note ->
                                when (note.type) {
                                    MediaType.PLAIN_TEXT -> {
                                        Text(
                                            text = "${note.name}\n${note.content}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontStyle = FontStyle.Italic,
                                            textAlign = TextAlign.Center,
                                            color = contentColor.copy(alpha = 0.85f)
                                        )
                                    }
                                    MediaType.RICH_TEXT, MediaType.HTML -> {
                                        val state = rememberRichTextState()
                                        LaunchedEffect(note.content) { state.setHtml(note.content) }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(note.name, style = MaterialTheme.typography.labelMedium, color = contentColor.copy(alpha = 0.6f))
                                            RichText(state = state, style = MaterialTheme.typography.titleLarge, color = contentColor.copy(alpha = 0.85f))
                                        }
                                    }
                                    MediaType.WEB_LINK -> {
                                        Text(
                                            text = "${note.name}\n${note.content}",
                                            style = MaterialTheme.typography.titleLarge,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                                        )
                                    }
                                    else -> {}
                                }
                                Spacer(Modifier.height(20.dp))
                            }

                            mediaNotes.forEach { note ->
                                Text(note.name, style = MaterialTheme.typography.labelMedium, color = contentColor.copy(alpha = 0.6f))
                                Spacer(Modifier.height(8.dp))
                                when (note.type) {
                                    MediaType.IMAGE -> {
                                        var imageLoadFailed by remember(note.id, note.content) { mutableStateOf(false) }
                                        if (imageLoadFailed) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.BrokenImage,
                                                    contentDescription = null,
                                                    tint = contentColor.copy(alpha = 0.6f)
                                                )
                                                Text(
                                                    text = getText(R.string.media_unavailable),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = contentColor.copy(alpha = 0.7f)
                                                )
                                            }
                                        } else {
                                            AsyncImage(
                                                model = note.content,
                                                contentDescription = note.name,
                                                onError = { imageLoadFailed = true },
                                                onSuccess = { imageLoadFailed = false },
                                                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                                                contentScale = ContentScale.Fit
                                            )
                                        }
                                    }
                                    MediaType.VIDEO -> {
                                        var videoLoadFailed by remember(note.id, note.content) { mutableStateOf(false) }
                                        if (videoLoadFailed) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = contentColor.copy(alpha = 0.6f)
                                                )
                                                Text(
                                                    text = getText(R.string.media_unavailable),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = contentColor.copy(alpha = 0.7f)
                                                )
                                            }
                                        } else {
                                            androidx.compose.ui.viewinterop.AndroidView(
                                                factory = { context ->
                                                    android.widget.VideoView(context).apply {
                                                        setOnErrorListener { _, _, _ ->
                                                            videoLoadFailed = true
                                                            true
                                                        }
                                                        // Uri.parse (not setVideoPath) so a shared-folder `content://`
                                                        // Uri resolves through the app's own granted permission, not
                                                        // just a plain internal-storage file path.
                                                        setVideoURI(android.net.Uri.parse(note.content))
                                                        val mediaController = android.widget.MediaController(context)
                                                        mediaController.setAnchorView(this)
                                                        setMediaController(mediaController)
                                                        start()
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().height(240.dp)
                                            )
                                        }
                                    }
                                    MediaType.AUDIO -> {
                                        var isPlaying by remember(note.id, note.content) { mutableStateOf(false) }
                                        var isPrepared by remember(note.id, note.content) { mutableStateOf(false) }
                                        var audioLoadFailed by remember(note.id, note.content) { mutableStateOf(false) }
                                        val mediaPlayer = remember(note.id, note.content) { android.media.MediaPlayer() }
                                        val audioContext = LocalContext.current
                                        DisposableEffect(note.id, note.content) {
                                            mediaPlayer.setOnCompletionListener {
                                                isPlaying = false
                                            }
                                            mediaPlayer.setOnErrorListener { _, _, _ ->
                                                isPlaying = false
                                                isPrepared = false
                                                audioLoadFailed = true
                                                true
                                            }
                                            try {
                                                if (note.content.isBlank()) {
                                                    audioLoadFailed = true
                                                } else {
                                                    // setDataSource(Context, Uri) (not the String overload) so a
                                                    // shared-folder `content://` Uri resolves via ContentResolver
                                                    // under this app's own granted permission.
                                                    mediaPlayer.setDataSource(audioContext, android.net.Uri.parse(note.content))
                                                    mediaPlayer.prepare()
                                                    isPrepared = true
                                                    audioLoadFailed = false
                                                }
                                            } catch (e: Exception) {
                                                net.ericclark.studiare.components.AppLogger.e(
                                                    "FullScreenCardViewer",
                                                    "Failed to load audio note: ${note.content}",
                                                    e
                                                )
                                                isPrepared = false
                                                audioLoadFailed = true
                                            }
                                            onDispose {
                                                runCatching {
                                                    if (mediaPlayer.isPlaying) mediaPlayer.stop()
                                                }
                                                runCatching { mediaPlayer.release() }
                                            }
                                        }
                                        if (audioLoadFailed) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = contentColor.copy(alpha = 0.6f)
                                                )
                                                Text(
                                                    text = getText(R.string.media_unavailable),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = contentColor.copy(alpha = 0.7f)
                                                )
                                            }
                                        } else {
                                            TooltipIconButton(
                                                description = getText(R.string.play_pause),
                                                enabled = isPrepared,
                                                onClick = {
                                                    if (!isPrepared) return@TooltipIconButton
                                                    try {
                                                        if (mediaPlayer.isPlaying) {
                                                            mediaPlayer.pause()
                                                            isPlaying = false
                                                        } else {
                                                            mediaPlayer.start()
                                                            isPlaying = true
                                                        }
                                                    } catch (e: IllegalStateException) {
                                                        net.ericclark.studiare.components.AppLogger.e(
                                                            "FullScreenCardViewer",
                                                            "Audio playback failed",
                                                            e
                                                        )
                                                        isPlaying = false
                                                        isPrepared = false
                                                        audioLoadFailed = true
                                                    }
                                                },
                                                modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = getText(R.string.play_pause),
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(36.dp)
                                                )
                                            }
                                        }
                                    }
                                    else -> {}
                                }
                                Spacer(Modifier.height(20.dp))
                            }

                            if (tags.isNotEmpty()) {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = parseHexColor(tag.color),
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = tag.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (LocalShowSizeOverlay.current) {
                WindowSizeOverlay(Modifier.align(Alignment.TopStart))
            }
        }
        ShortcutHintOverlay(state = viewerHintOverlay, visible = isViewerHintMode)
        }
        }
        }
    }
}

/**
 * A centered loading indicator held back for [delayMillis], so fast loads never flash it.
 *
 * [isLoading] is the real, live loading state — not just whether this composable is currently
 * mounted. A caller wrapping this in its own exit transition (a fade-out, an `AnimatedContent`
 * shrink, etc.) keeps it composed for the length of that transition, well after the real data
 * has already arrived; keying the delay on [isLoading] instead of `Unit` means the pending
 * delay is cancelled and the spinner hides immediately once [isLoading] goes false, regardless
 * of whatever animation the caller still has it wrapped in.
 *
 * The delay's completion is also re-checked against the latest [isLoading] via
 * [rememberUpdatedState] rather than trusting the value captured when the delay started:
 * confirmed on-device, real data can arrive in the same instant the delay elapses, and Compose
 * cancelling the stale coroutine (because its key changed) isn't guaranteed to win that race —
 * without the re-check, the spinner could still flip to visible for one stale write before the
 * next recomposition corrects it, which is what "shows right as/after loading finishes" turned
 * out to be: not a delay tuning issue, a delay-vs-real-data ordering race, so changing
 * [delayMillis] alone can never fix it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DelayedLoadingIndicator(isLoading: Boolean, modifier: Modifier = Modifier, delayMillis: Long = 400) {
    var showSpinner by remember { mutableStateOf(false) }
    val currentIsLoading = rememberUpdatedState(isLoading)
    LaunchedEffect(isLoading) {
        if (isLoading) {
            kotlinx.coroutines.delay(delayMillis)
            if (currentIsLoading.value) showSpinner = true
        } else {
            showSpinner = false
        }
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showSpinner) LoadingIndicator()
    }
}
