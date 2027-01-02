package net.ericclark.studiare.screens.Dialogs

import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalWindowHeightSizeClass
import net.ericclark.studiare.LocalWindowWidthSizeClass
import net.ericclark.studiare.R
import net.ericclark.studiare.StudiareSwitch
import net.ericclark.studiare.ThemeMode
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.TreeLayoutMode
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import net.ericclark.studiare.screens.Screens.DeckViewMode
import net.ericclark.studiare.screens.UI_Components.AltHintKeySettingsSection
import net.ericclark.studiare.screens.UI_Components.ConnectedButtonGroup
import net.ericclark.studiare.ui.theme.LocalReducedMotion
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.pressSquish

/**
 * First-time setup dialog presenting the highest-impact customization & Home layout choices
 * (Theme without Custom, Spacing, Home View Tiles vs Tree, and Tree Layout gated beneath Tree)
 * with live preview and pointers to both the Home side panel and App Settings.
 */
@Composable
fun FirstTimeSetupDialog(
    viewModel: FlashcardViewModel,
    onDismiss: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val windowWidthSizeClass = LocalWindowWidthSizeClass.current
    val windowHeightSizeClass = LocalWindowHeightSizeClass.current
    val reducedMotion = LocalReducedMotion.current
    val motionScheme = MaterialTheme.motionScheme

    val themeMode by viewModel.themeMode.collectAsState()
    val useSystemTheme by viewModel.useSystemTheme.collectAsState()
    val spacingMode by viewModel.spacingMode.collectAsState()
    val altHintUseLeft by viewModel.altHintUseLeft.collectAsState()
    val altHintUseRight by viewModel.altHintUseRight.collectAsState()
    val allDecks by viewModel.allDecks.observeAsState(emptyList())
    var sampleDeckRequested by remember { mutableStateOf(false) }
    val isSampleDeckImported = sampleDeckRequested || allDecks.any {
        it.deck.id == net.ericclark.studiare.data.SampleDeckProvider.ROOT_DECK_ID
    }
    val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
    val inAppTipsEnabled = seenInAppTipGroups?.let { seen ->
        !FlashcardViewModel.ALL_IN_APP_TIP_GROUPS.all { it in seen }
    } ?: true
    val currentViewModeInt by viewModel.deckViewMode.collectAsState()
    val currentViewMode = if (currentViewModeInt == 1) DeckViewMode.TREE else DeckViewMode.GRID
    val treeLayoutPrefState by viewModel.treeLayoutModeState.collectAsState()
    val storedTreeLayoutMode = (treeLayoutPrefState as? FlashcardViewModel.TreeLayoutPrefState.Loaded)?.mode
    val resolvedTreeLayoutMode = TreeLayoutMode.resolve(
        storedTreeLayoutMode,
        windowWidthSizeClass,
        windowHeightSizeClass
    )
    val canUseHorizontalTree = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val isWideDialog = windowWidthSizeClass >= WindowWidthSizeClass.Expanded
    val dividerColor = MaterialTheme.colorScheme.outlineVariant

    // Snapshot the values from before the user's first edit in this dialog. Keeping the snapshot
    // synced until the first tap guarantees cold-start DataStore loads settle before freezing it.
    var hasUserEdited by remember { mutableStateOf(false) }
    var initialUseSystemTheme by remember { mutableStateOf(useSystemTheme) }
    var initialThemeMode by remember { mutableIntStateOf(themeMode) }
    var initialSpacingMode by remember { mutableIntStateOf(spacingMode) }
    var initialShowInAppTips by remember { mutableStateOf(inAppTipsEnabled) }
    var initialDeckViewModeInt by remember { mutableIntStateOf(currentViewModeInt) }
    var initialTreeLayoutMode by remember { mutableStateOf(resolvedTreeLayoutMode) }
    var initialAltHintUseLeft by remember { mutableStateOf(altHintUseLeft) }
    var initialAltHintUseRight by remember { mutableStateOf(altHintUseRight) }
    LaunchedEffect(
        useSystemTheme,
        themeMode,
        spacingMode,
        inAppTipsEnabled,
        currentViewModeInt,
        resolvedTreeLayoutMode,
        altHintUseLeft,
        altHintUseRight,
        hasUserEdited
    ) {
        if (!hasUserEdited) {
            initialUseSystemTheme = useSystemTheme
            initialThemeMode = themeMode
            initialSpacingMode = spacingMode
            initialShowInAppTips = inAppTipsEnabled
            initialDeckViewModeInt = currentViewModeInt
            initialTreeLayoutMode = resolvedTreeLayoutMode
            initialAltHintUseLeft = altHintUseLeft
            initialAltHintUseRight = altHintUseRight
        }
    }
    val hasChanges = hasUserEdited && (
        useSystemTheme != initialUseSystemTheme ||
            themeMode != initialThemeMode ||
            spacingMode != initialSpacingMode ||
            inAppTipsEnabled != initialShowInAppTips ||
            currentViewModeInt != initialDeckViewModeInt ||
            resolvedTreeLayoutMode != initialTreeLayoutMode ||
            altHintUseLeft != initialAltHintUseLeft ||
            altHintUseRight != initialAltHintUseRight
        )

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ),
        scrimColor = Color.Black.copy(alpha = 0.5f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = rememberDesktopSafeDialogTopPadding())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .widthIn(min = 280.dp, max = if (isWideDialog) 900.dp else 560.dp)
                    .fillMaxWidth()
                    .dialogKeyboardNav(onDismiss = onDismiss)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dimensions.paddingLarge)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = getText(R.string.setup_welcome_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = getText(R.string.setup_welcome_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.skip))
                        }
                    }

                    Spacer(Modifier.height(dimensions.spacingMedium))

                    @Composable
                    fun ThemeSection() {
                        Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                            Text(
                                text = getText(R.string.theme),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = getText(R.string.use_system_theme),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                StudiareSwitch(
                                    checked = useSystemTheme,
                                    onCheckedChange = {
                                        hasUserEdited = true
                                        viewModel.setUseSystemTheme(it)
                                    }
                                )
                            }
                            val themeOptions = listOf(
                                getText(R.string.light_mode) to ThemeMode.LIGHT,
                                getText(R.string.dark_mode) to ThemeMode.DARK,
                                getText(R.string.bw_mode) to ThemeMode.BLACK_AND_WHITE
                            )
                            val displayedThemeMode = if (useSystemTheme) {
                                if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT
                            } else themeMode
                            ConnectedButtonGroup(
                                items = themeOptions.map { it.second },
                                selected = displayedThemeMode,
                                onSelected = { mode ->
                                    hasUserEdited = true
                                    viewModel.setThemeMode(mode)
                                },
                                labelFor = { mode -> themeOptions.first { it.second == mode }.first },
                                iconFor = { _, checked ->
                                    if (checked) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(ToggleButtonDefaults.IconSize)
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                equalWidth = false,
                                enabled = !useSystemTheme,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    @Composable
                    fun SpacingSection() {
                        Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = getText(R.string.spacing),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                val spacingDesc = when (spacingMode) {
                                    0 -> getText(R.string.tighter_layout)
                                    1 -> getText(R.string.standard_material_3)
                                    2 -> getText(R.string.expressive_airy)
                                    else -> ""
                                }
                                Text(
                                    text = spacingDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val spacingOptions = listOf(
                                getText(R.string.compact_mode) to 0,
                                getText(R.string.normal_mode) to 1,
                                getText(R.string.comfortable_mode) to 2
                            )
                            ConnectedButtonGroup(
                                items = spacingOptions.map { it.second },
                                selected = spacingMode,
                                onSelected = {
                                    hasUserEdited = true
                                    viewModel.setSpacingMode(it)
                                },
                                labelFor = { mode -> spacingOptions.first { it.second == mode }.first },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                equalWidth = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    @Composable
                    fun HomeLayoutSection() {
                        Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                            Text(
                                text = getText(R.string.home_view),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = getText(R.string.home_view_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SetupSchematicOptionCard(
                                    title = getText(R.string.tiles_view_label),
                                    subtitle = getText(R.string.setup_tiles_desc),
                                    selected = currentViewMode == DeckViewMode.GRID,
                                    onClick = {
                                        hasUserEdited = true
                                        viewModel.setDeckViewMode(0)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { primaryFill, primaryBorder, accentFill, _ ->
                                    TilesViewSchematic(primaryFill, primaryBorder, accentFill)
                                }
                                SetupSchematicOptionCard(
                                    title = getText(R.string.tree_view_label),
                                    subtitle = getText(R.string.setup_tree_desc),
                                    selected = currentViewMode == DeckViewMode.TREE,
                                    onClick = {
                                        hasUserEdited = true
                                        viewModel.setDeckViewMode(1)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { primaryFill, primaryBorder, accentFill, secondaryFill ->
                                    VerticalTreeSchematic(primaryFill, primaryBorder, accentFill, secondaryFill)
                                }
                            }

                            AnimatedVisibility(
                                visible = currentViewMode == DeckViewMode.TREE,
                                enter = if (reducedMotion) {
                                    EnterTransition.None
                                } else {
                                    expandVertically(animationSpec = motionScheme.defaultSpatialSpec()) +
                                        fadeIn(animationSpec = motionScheme.defaultEffectsSpec())
                                },
                                exit = if (reducedMotion) {
                                    ExitTransition.None
                                } else {
                                    shrinkVertically(animationSpec = motionScheme.defaultSpatialSpec()) +
                                        fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = dimensions.spacingSmall),
                                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                                ) {
                                    Text(
                                        text = getText(R.string.tree_layout),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val treeOptions = if (canUseHorizontalTree) {
                                        listOf(TreeLayoutMode.VERTICAL, TreeLayoutMode.HORIZONTAL, TreeLayoutMode.PANES)
                                    } else {
                                        listOf(TreeLayoutMode.VERTICAL, TreeLayoutMode.PANES)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        treeOptions.forEach { mode ->
                                            val label = when (mode) {
                                                TreeLayoutMode.VERTICAL -> getText(R.string.tree_layout_vertical)
                                                TreeLayoutMode.HORIZONTAL -> getText(R.string.tree_layout_horizontal)
                                                TreeLayoutMode.PANES -> getText(R.string.tree_layout_panes)
                                            }
                                            SetupSchematicOptionCard(
                                                title = label,
                                                subtitle = null,
                                                selected = resolvedTreeLayoutMode == mode,
                                                onClick = {
                                                    hasUserEdited = true
                                                    viewModel.setTreeLayoutMode(mode)
                                                },
                                                schematicHeight = 46.dp,
                                                modifier = Modifier.weight(1f)
                                            ) { primaryFill, primaryBorder, accentFill, secondaryFill ->
                                                when (mode) {
                                                    TreeLayoutMode.VERTICAL -> VerticalTreeSchematic(
                                                        primaryFill, primaryBorder, accentFill, secondaryFill
                                                    )
                                                    TreeLayoutMode.HORIZONTAL -> HorizontalTreeSchematic(
                                                        primaryFill, primaryBorder, accentFill, secondaryFill
                                                    )
                                                    TreeLayoutMode.PANES -> PanesTreeSchematic(
                                                        primaryFill, primaryBorder, accentFill, secondaryFill,
                                                        singlePane = windowWidthSizeClass == WindowWidthSizeClass.Compact
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    @Composable
                    fun InAppTipsSection() {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = getText(R.string.setup_in_app_tips),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = getText(R.string.setup_in_app_tips_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudiareSwitch(
                                checked = inAppTipsEnabled,
                                onCheckedChange = { enabled ->
                                    hasUserEdited = true
                                    if (enabled) viewModel.resetInAppTips() else viewModel.dismissAllInAppTips()
                                }
                            )
                        }
                    }

                    @Composable
                    fun KeyboardHintSection() {
                        AltHintKeySettingsSection(
                            useLeftAlt = altHintUseLeft,
                            useRightAlt = altHintUseRight,
                            onUseLeftAltChange = {
                                hasUserEdited = true
                                viewModel.setAltHintUseLeft(it)
                            },
                            onUseRightAltChange = {
                                hasUserEdited = true
                                viewModel.setAltHintUseRight(it)
                            },
                            compactDescription = true
                        )
                    }

                    @Composable
                    fun SampleDeckSection() {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                        ) {
                            Text(
                                text = getText(R.string.setup_sample_deck_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = getText(R.string.setup_sample_deck_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val sampleDeckInteractionSource = remember { MutableInteractionSource() }
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    sampleDeckRequested = true
                                    viewModel.importSampleDeck()
                                },
                                enabled = !isSampleDeckImported,
                                interactionSource = sampleDeckInteractionSource,
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressSquish(sampleDeckInteractionSource)
                            ) {
                                Icon(
                                    imageVector = if (isSampleDeckImported) Icons.Default.Check else Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    getText(
                                        if (isSampleDeckImported) R.string.setup_sample_deck_imported
                                        else R.string.import_sample_deck
                                    )
                                )
                            }
                        }
                    }

                    @Composable
                    fun ChangeLaterInfoCard() {
                        Surface(
                            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(dimensions.paddingMedium),
                                verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = getText(R.string.setup_change_later_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = getText(R.string.setup_change_later_side_panel),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = getText(R.string.setup_change_later_settings),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Body: two-column layout on Expanded widths (Appearance + info on the left,
                    // Home Layout on the right) so expanding Tree Layout never triggers scrolling;
                    // single-column vertical flow on Compact and Medium widths.
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                    ) {
                        if (isWideDialog) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        val x = size.width / 2f
                                        drawLine(
                                            color = dividerColor,
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    },
                                horizontalArrangement = Arrangement.spacedBy(dimensions.paddingLarge * 2),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                                ) {
                                    ThemeSection()
                                    HorizontalDivider()
                                    SpacingSection()
                                    HorizontalDivider()
                                    InAppTipsSection()
                                    ChangeLaterInfoCard()
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                                ) {
                                    HomeLayoutSection()
                                    HorizontalDivider()
                                    KeyboardHintSection()
                                    HorizontalDivider()
                                    SampleDeckSection()
                                }
                            }
                        } else {
                            ThemeSection()
                            HorizontalDivider()
                            SpacingSection()
                            HorizontalDivider()
                            HomeLayoutSection()
                            HorizontalDivider()
                            KeyboardHintSection()
                            HorizontalDivider()
                            InAppTipsSection()
                            HorizontalDivider()
                            SampleDeckSection()
                            ChangeLaterInfoCard()
                        }
                    }

                    Spacer(Modifier.height(dimensions.spacingMedium))
                    HorizontalDivider()
                    Spacer(Modifier.height(dimensions.spacingSmall))

                    // Footer buttons: Reset on the left, secondary Tutorial + primary Get Started on the right.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val resetSetup = {
                            viewModel.setUseSystemTheme(initialUseSystemTheme)
                            viewModel.setThemeMode(initialThemeMode)
                            viewModel.setSpacingMode(initialSpacingMode)
                            if (initialShowInAppTips) viewModel.resetInAppTips() else viewModel.dismissAllInAppTips()
                            viewModel.setDeckViewMode(initialDeckViewModeInt)
                            viewModel.setTreeLayoutMode(initialTreeLayoutMode)
                            viewModel.setAltHintUseLeft(initialAltHintUseLeft)
                            viewModel.setAltHintUseRight(initialAltHintUseRight)
                        }
                        TextButton(
                            onClick = resetSetup,
                            enabled = hasChanges,
                            modifier = if (hasChanges) Modifier.withShortcut(Key.R, "R") { resetSetup() } else Modifier
                        ) {
                            Text(getText(R.string.reset))
                        }
                        Spacer(Modifier.weight(1f))
                        FilledTonalButton(
                            onClick = onOpenTutorial,
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.withShortcut(Key.G, "G") { onOpenTutorial() }
                        ) {
                            Text(getText(R.string.setup_tutorial_button))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            modifier = Modifier.withCtrlShortcut(Key.Enter, "Ctrl+↵", aliasKeys = listOf(Key.NumPadEnter)) { onDismiss() }
                        ) {
                            Text(getText(R.string.setup_done))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupSchematicOptionCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    schematicHeight: Dp = 54.dp,
    schematic: @Composable (
        primaryFill: Color,
        primaryBorder: Color,
        accentFill: Color,
        secondaryFill: Color
    ) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "setupCardContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            isHovered -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "setupCardBorder"
    )
    val primaryFill = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)
    }
    val primaryBorder = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val accentFill = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val secondaryFill = if (selected) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(dimensions.cornerRadiusSmall),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .hoverable(interactionSource)
            .pressSquish(interactionSource)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(schematicHeight)
            ) {
                schematic(primaryFill, primaryBorder, accentFill, secondaryFill)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun TilesViewSchematic(
    primaryFill: Color,
    primaryBorder: Color,
    accentFill: Color
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = primaryFill,
        border = BorderStroke(1.dp, primaryBorder),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(accentFill, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalTreeSchematic(
    primaryFill: Color,
    primaryBorder: Color,
    accentFill: Color,
    secondaryFill: Color
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = primaryFill,
        border = BorderStroke(1.dp, primaryBorder),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Root bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .weight(1f)
                    .background(accentFill, RoundedCornerShape(2.dp))
            )
            // Indented children with subtle trunk
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.width(2.dp).fillMaxHeight().background(primaryBorder))
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .fillMaxHeight()
                        .background(secondaryFill, RoundedCornerShape(2.dp))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(12.dp))
                Box(Modifier.width(2.dp).fillMaxHeight().background(primaryBorder))
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .fillMaxHeight()
                        .background(secondaryFill, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun HorizontalTreeSchematic(
    primaryFill: Color,
    primaryBorder: Color,
    accentFill: Color,
    secondaryFill: Color
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = primaryFill,
        border = BorderStroke(1.dp, primaryBorder),
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Root node on the left
            Box(
                modifier = Modifier
                    .weight(0.32f)
                    .height(12.dp)
                    .background(accentFill, RoundedCornerShape(2.dp))
            )
            // Horizontal stem + vertical spine
            Box(Modifier.width(4.dp).height(2.dp).background(primaryBorder))
            Box(Modifier.width(2.dp).fillMaxHeight(0.75f).background(primaryBorder))
            Spacer(Modifier.width(3.dp))
            // Branching child nodes to the right
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(secondaryFill, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun PanesTreeSchematic(
    primaryFill: Color,
    primaryBorder: Color,
    accentFill: Color,
    secondaryFill: Color,
    singlePane: Boolean
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = primaryFill,
        border = BorderStroke(1.dp, primaryBorder),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Breadcrumb bar across top
            Row(
                modifier = Modifier.fillMaxWidth().height(5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(16.dp).fillMaxHeight().background(accentFill, RoundedCornerShape(1.5.dp)))
                Box(Modifier.width(12.dp).fillMaxHeight().background(secondaryFill, RoundedCornerShape(1.5.dp)))
            }
            // Columns underneath (1 pane on Compact, 3 columns on Medium/Expanded)
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val columnCount = if (singlePane) 1 else 3
                repeat(columnCount) { col ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(primaryBorder.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                            .padding(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(if (col == 0) accentFill else secondaryFill, RoundedCornerShape(1.5.dp))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(secondaryFill, RoundedCornerShape(1.5.dp))
                        )
                    }
                }
            }
        }
    }
}
