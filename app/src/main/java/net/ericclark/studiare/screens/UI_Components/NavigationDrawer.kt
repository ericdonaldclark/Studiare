package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.StudiareSwitch
import net.ericclark.studiare.TextWithOverflowTooltip
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.components.formatTimeAgo
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.Direction
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.StudyCategory
import net.ericclark.studiare.data.TreeSessionSortMode
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.data.displayCategory
import net.ericclark.studiare.onRightClick
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish

/** The icon associated with a study category — used both for [sessionModeIcon] (saved-session
 * tiles) and directly wherever a category itself needs representing, e.g. the create-session
 * screen's category-selection chips. */
fun categoryIcon(category: StudyCategory): ImageVector = when (category) {
    StudyCategory.GUIDED -> Icons.Default.SmartToy
    StudyCategory.GAMES -> Icons.Default.SportsEsports
    StudyCategory.LEARN -> Icons.Default.School
    StudyCategory.QUIZ -> Icons.Default.Quiz
    StudyCategory.PRACTICE -> Icons.AutoMirrored.Filled.MenuBook
}

/** Icon shown in place of a play button on a saved session tile, keyed off which tab it's from. */
fun sessionModeIcon(session: net.ericclark.studiare.data.ActiveSession): ImageVector = categoryIcon(session.displayCategory())

fun sessionModeDescription(session: net.ericclark.studiare.data.ActiveSession): String = when (session.displayCategory()) {
    StudyCategory.GUIDED -> "Guided"
    StudyCategory.GAMES -> "Game"
    StudyCategory.LEARN -> "Learn"
    StudyCategory.QUIZ -> "Quiz"
    StudyCategory.PRACTICE -> "Practice"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReversedActionButton(
    icon: ImageVector,
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val buttonShape = RoundedCornerShape(dimensions.cornerRadiusButton)
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) MaterialTheme.colorScheme.onPrimary else Color.Transparent

    ElevatedCard(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .pressSquish(interactionSource, pressedScale = 0.92f)
            .border(if (isFocused) 6.dp else 0.dp, borderColor, buttonShape),
        shape = buttonShape,
        // disabledElevation = 0.dp — a transparent container (see disabledContainerColor below)
        // would otherwise still cast a faint drop shadow at the default disabled elevation,
        // outlining a box-shaped artifact around the dimmed text/icon instead of disappearing.
        elevation = CardDefaults.elevatedCardElevation(disabledElevation = 0.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // Was primary/onPrimary both multiplied by the same 0.4 alpha, which blends both the
            // background AND the text/icon toward the same backdrop color at the same rate — as
            // the backdrop gets lighter (light mode) the two converge on each other instead of
            // staying apart, so "Resume/Restart Last Session" read as nearly blank.
            //
            // Material's own disabled-button convention (12%-alpha onSurface container) looked
            // right in dark mode but read as a stray gray pill behind the text in light mode,
            // since 12% black over a near-white backdrop is still visible enough to look like a
            // deliberate extra background rather than "disabled." Fully transparent instead — the
            // dimmed content color alone (38% onSurface) is what actually communicates "disabled"
            // here, consistent in both themes, and it still sits on the same card backdrop as the
            // enabled Edit/New Session buttons rather than a filled pill of its own.
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = text, modifier = Modifier.size(20.dp), tint = LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current)
        }
    }
}

/**
 * Compact metadata subtitle rendered beneath a deck/set title across all three Tree layouts
 * (Vertical, Horizontal, Panes) and the drilled-in Panes column header. Displays
 * `"N Sets · M Cards"` when [setCount] > 0, or just `"M Cards"` for leaf nodes (hiding `0 Sets`),
 * followed by a small inline pin icon when [isPinned] is true.
 */
@Composable
internal fun TreeNodeMetaSubtitle(
    cardCount: Int,
    setCount: Int,
    isPinned: Boolean,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    val cardsLabel = pluralStringResource(R.plurals.cards_count, cardCount, cardCount)
    val metaText = if (setCount > 0) {
        val setsLabel = pluralStringResource(R.plurals.sets_count, setCount, setCount)
        stringResource(R.string.tree_sets_and_cards_format, setsLabel, cardsLabel)
    } else {
        cardsLabel
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isPinned) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = getText(R.string.pinned_label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Compact 2-line saved-session tile shared by all three Tree layouts (Vertical, Horizontal, Panes).
 *
 * - Renamed sessions display their custom [ActiveSession.name] on line 1 and `Mode · time` on line 2.
 * - Unnamed sessions display `Mode` on line 1 and `Category · time` on line 2 so every tile in the
 *   horizontal row maintains a uniform height.
 * - Includes an inline pin icon when pinned, a compliant 48dp × 48dp `⋮` overflow button (in
 *   addition to right-click) for touch accessibility, and [sessionProgressFraction] so grid/puzzle
 *   modes reflect real progress.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun TreeSessionTile(
    session: ActiveSession,
    deckName: String,
    viewModel: FlashcardViewModel,
    selection: SelectionController,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onResume: () -> Unit,
    onShowDetails: () -> Unit,
    onRestartRequest: () -> Unit,
    onDeleteRequest: () -> Unit,
    onRenameRequest: (() -> Unit)? = null,
    onPinRequest: (() -> Unit)? = null,
    isKeyboardFocused: Boolean = false,
    coachTipController: CoachTipController? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dimensions = LocalStudiareDimensions.current
    val tileShape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val showFocusRing = isKeyboardFocused || isFocused
    val borderColor = if (showFocusRing) MaterialTheme.colorScheme.primary else Color.Transparent
    val sessionKey = "session-${session.id}"
    val isSelected = selection.isSelected(sessionKey)
    val pinTint by animateColorAsState(
        targetValue = if (session.isPinned) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sessionPinTint"
    )
    var showRenameDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    fun triggerRename() {
        if (onRenameRequest != null) onRenameRequest()
        else showRenameDialog = true
    }

    fun triggerPinToggle() {
        if (onPinRequest != null) {
            onPinRequest()
        } else {
            when {
                session.isPinned -> viewModel.unpinSession(session)
                !session.name.isNullOrBlank() -> viewModel.pinSession(session, session.name)
                else -> showPinDialog = true
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            title = getText(R.string.rename_session_title),
            currentName = session.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName -> showRenameDialog = false; viewModel.renameSession(session, newName) }
        )
    }
    if (showPinDialog) {
        PinNamingDialog(
            defaultName = defaultSessionPinName(context, session.mode, deckName),
            onDismiss = { showPinDialog = false },
            onConfirm = { name -> showPinDialog = false; viewModel.pinSession(session, name) }
        )
    }

    val hasCustomName = !session.name.isNullOrBlank()
    val titleText = if (hasCustomName) session.name!! else session.mode.asString()
    val subtitlePrefix = if (hasCustomName) session.mode.asString() else session.displayCategory().asString()
    val subtitleText = stringResource(
        R.string.tree_sets_and_cards_format,
        subtitlePrefix,
        formatTimeAgo(session.lastAccessed)
    )
    val sessionProgress = sessionProgressFraction(session).coerceIn(0f, 1f)

    Box(modifier = modifier) {
        SelectableTileOverlay(
            selected = isSelected,
            shape = tileShape,
            showBadge = false
        ) {
            ElevatedCard(
                modifier = Modifier
                    .widthIn(min = 160.dp, max = 276.dp)
                    .pressSquish(interactionSource, pressedScale = 0.98f)
                    .let { m ->
                        if (isKeyboardFocused) {
                            m.withShortcut(Key.Enter, "↵") { onResume() }
                                .withShortcut(Key.E, "E", showBadge = false) { triggerRename() }
                                .withShortcut(Key.P, "P", showBadge = false) { triggerPinToggle() }
                                .withShortcut(Key.D, "D", showBadge = false) { onDeleteRequest() }
                                .withShortcut(Key.R, "R", showBadge = false) { onRestartRequest() }
                                .withShortcut(Key.C, "C", showBadge = false) { viewModel.copySession(session) }
                                .withShortcut(Key.I, "I", showBadge = false) { onShowDetails() }
                        } else m
                    }
                    .border(if (isKeyboardFocused) 3.dp else if (isFocused) 2.dp else 0.dp, borderColor, tileShape)
                    .clip(tileShape)
                    .onRightClick { onMenuExpandedChange(true) }
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            if (selection.inSelectionMode) selection.toggle(sessionKey)
                            else onResume()
                        },
                        onLongClick = { selection.enterWith(sessionKey) }
                    ),
                shape = tileShape,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Crossfade(targetState = isSelected, label = "sessionTileSelectIcon") { selectedNow ->
                                if (selectedNow) {
                                    SelectionCheckBadge()
                                } else {
                                    Icon(
                                        sessionModeIcon(session),
                                        contentDescription = sessionModeDescription(session),
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextWithOverflowTooltip(
                                    text = titleText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (session.isPinned) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = getText(R.string.pinned_label),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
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
                        Box {
                            CoachTooltipAnchor(
                                stepId = "study_hub_session_menu",
                                controller = coachTipController,
                                positioning = TooltipAnchorPosition.Below,
                                highlightShape = CircleShape,
                                highlightContainerAlpha = 0.4f
                            ) {
                                TooltipIconButton(
                                    description = getText(R.string.options_more),
                                    onClick = { onMenuExpandedChange(true) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .let { m -> if (isKeyboardFocused) m.withShortcut(Key.M, "M") { onMenuExpandedChange(true) } else m }
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = getText(R.string.options_more),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { onMenuExpandedChange(false) },
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp
                            ) {
                                Surface(
                                    shape = MenuDefaults.shape,
                                    color = MenuDefaults.containerColor,
                                    tonalElevation = MenuDefaults.TonalElevation,
                                    shadowElevation = MenuDefaults.ShadowElevation
                                ) {
                                    Column {
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.details)) },
                                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                            onClick = { onMenuExpandedChange(false); onShowDetails() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.copy)) },
                                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                            onClick = { onMenuExpandedChange(false); viewModel.copySession(session) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.restart)) },
                                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                            onClick = { onMenuExpandedChange(false); onRestartRequest() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.rename)) },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = { onMenuExpandedChange(false); triggerRename() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (session.isPinned) getText(R.string.unpin) else getText(R.string.pin)) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.PushPin,
                                                    contentDescription = null,
                                                    tint = pinTint
                                                )
                                            },
                                            onClick = {
                                                onMenuExpandedChange(false)
                                                triggerPinToggle()
                                            }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = MenuDefaults.shape,
                                    color = MenuDefaults.containerColor,
                                    tonalElevation = MenuDefaults.TonalElevation,
                                    shadowElevation = MenuDefaults.ShadowElevation
                                ) {
                                    Column {
                                        DropdownMenuItem(
                                            text = { Text(getText(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = { onMenuExpandedChange(false); onDeleteRequest() }
                                        )
                                    }
                                }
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
                                .fillMaxWidth(sessionProgress)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pure comparator for Tree view's inline mini session tiles (independent of Study Hub's sorting).
 * Supports [TreeSessionSortMode.LAST_ACCESSED], [TreeSessionSortMode.DATE_CREATED],
 * [TreeSessionSortMode.PROGRESS], [TreeSessionSortMode.NAME] (custom name, falling back to mode
 * label), and [TreeSessionSortMode.MODE] (category then mode), reversed when [direction] is
 * [Direction.DESC], with pinned sessions optionally floated to the front via stable sort.
 */
internal fun sortTreeSessions(
    sessions: List<ActiveSession>,
    mode: TreeSessionSortMode,
    direction: Direction,
    showPinnedFirst: Boolean,
    modeLabelFor: (SessionMode) -> String = { it.name },
    categoryLabelFor: (StudyCategory) -> String = { it.name }
): List<ActiveSession> {
    val baseComparator: Comparator<ActiveSession> = when (mode) {
        TreeSessionSortMode.LAST_ACCESSED -> compareBy<ActiveSession> { it.lastAccessed }.thenBy { it.createdAt }
        TreeSessionSortMode.DATE_CREATED -> compareBy<ActiveSession> { it.createdAt }.thenBy { it.lastAccessed }
        TreeSessionSortMode.PROGRESS -> compareBy<ActiveSession> { sessionProgressFraction(it) }.thenBy { it.lastAccessed }
        TreeSessionSortMode.NAME -> compareBy<ActiveSession, String>(String.CASE_INSENSITIVE_ORDER) {
            it.name?.takeIf { n -> n.isNotBlank() } ?: modeLabelFor(it.mode)
        }.thenBy { it.lastAccessed }
        TreeSessionSortMode.MODE -> compareBy<ActiveSession, String>(String.CASE_INSENSITIVE_ORDER) {
            categoryLabelFor(it.displayCategory())
        }.thenBy(String.CASE_INSENSITIVE_ORDER) {
            modeLabelFor(it.mode)
        }.thenBy { it.lastAccessed }
    }
    val ordered = sessions.sortedWith(baseComparator)
    val directed = if (direction == Direction.DESC) ordered.reversed() else ordered
    return if (showPinnedFirst) directed.sortedByDescending { it.isPinned } else directed
}

@Composable
internal fun rememberSortedTreeSessions(
    sessions: List<ActiveSession>,
    viewModel: FlashcardViewModel
): List<ActiveSession> {
    val context = LocalContext.current
    val sortMode by viewModel.treeSessionSortMode.collectAsState()
    val sortDirection by viewModel.treeSessionSortDirection.collectAsState()
    val showPinnedFirst by viewModel.treeShowPinnedSessionsFirst.collectAsState()
    return remember(sessions, sortMode, sortDirection, showPinnedFirst, context) {
        sortTreeSessions(
            sessions = sessions,
            mode = sortMode,
            direction = sortDirection,
            showPinnedFirst = showPinnedFirst,
            modeLabelFor = { it.asString(context) },
            categoryLabelFor = { it.asString(context) }
        )
    }
}

/**
 * Tree-view-only section appended inside the Home Options sheet's Home Sort tab for ordering the
 * inline mini session tiles (independent of Study Hub's sort settings).
 */
@Composable
fun TreeSessionSortSection(
    sortMode: TreeSessionSortMode,
    onSortModeChange: (TreeSessionSortMode) -> Unit,
    sortDirection: Direction,
    onSortDirectionChange: (Direction) -> Unit,
    showPinnedFirst: Boolean,
    onShowPinnedFirstChange: (Boolean) -> Unit
) {
    SideSheetSection(
        title = getText(R.string.sort_tree_sessions_header),
        description = getText(R.string.sort_tree_sessions_desc),
        showDivider = false
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Text(getText(R.string.show_pinned_first), modifier = Modifier.weight(1f))
            StudiareSwitch(checked = showPinnedFirst, onCheckedChange = onShowPinnedFirstChange)
        }
        TypedChipGrid(
            items = TreeSessionSortMode.entries,
            selected = sortMode,
            labelFor = { it.asString() },
            onSelected = onSortModeChange,
            showCheckmarkWhenSelected = true
        )
        ConnectedButtonGroup(
            items = listOf(Direction.ASC, Direction.DESC),
            selected = sortDirection,
            onSelected = onSortDirectionChange,
            labelFor = { if (it == Direction.ASC) getText(R.string.ascending) else getText(R.string.descending) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
