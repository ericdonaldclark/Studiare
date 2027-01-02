package net.ericclark.studiare.screens.Screens

import androidx.compose.animation.AnimatedVisibility
import net.ericclark.studiare.TooltipIconButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.CustomTopAppBar
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.autoFocusable
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.CollectionWithDecks
import net.ericclark.studiare.screens.UI_Components.CollectionFocusTarget
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.buildCollectionFocusItems
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepCollectionFocus
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.singleLineKeyboardField
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionManagerScreen(
    navController: NavController,
    viewModel: FlashcardViewModel
) {
    val dimensions = LocalStudiareDimensions.current
    val allCollections by viewModel.allCollectionsWithDecks.collectAsState()

    // We only want to show root decks (Decks that aren't sets) in the mapping checklist
    val allRootDecks by remember {
        derivedStateOf {
            viewModel.allDecks.value?.map { it.deck }?.filter { it.parentDeckId == null }?.sortedBy { it.name } ?: emptyList()
        }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var collectionToRename by remember { mutableStateOf<CollectionWithDecks?>(null) }
    var expandedCollectionId by remember { mutableStateOf<String?>(null) }
    var focusTarget by remember { mutableStateOf<CollectionFocusTarget?>(null) }
    val lazyListState = rememberLazyListState()
    val screenFocusRequester = remember { FocusRequester() }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val focusItems = remember(allCollections, expandedCollectionId, allRootDecks) {
        buildCollectionFocusItems(
            collectionIds = allCollections.map { it.collection.id },
            expandedCollectionId = expandedCollectionId,
            rootDeckIds = allRootDecks.map { it.id }
        )
    }

    LaunchedEffect(focusItems) {
        val current = focusTarget ?: return@LaunchedEffect
        if (current !in focusItems) {
            focusTarget = when (current) {
                is CollectionFocusTarget.DeckRow -> {
                    val parent = CollectionFocusTarget.Collection(current.collectionId)
                    if (parent in focusItems) parent else focusItems.firstOrNull()
                }
                is CollectionFocusTarget.Collection -> focusItems.firstOrNull()
            }
        }
    }

    LaunchedEffect(focusTarget, allCollections) {
        val targetCollectionId = when (val t = focusTarget) {
            is CollectionFocusTarget.Collection -> t.collectionId
            is CollectionFocusTarget.DeckRow -> t.collectionId
            null -> null
        } ?: return@LaunchedEffect
        val idx = allCollections.indexOfFirst { it.collection.id == targetCollectionId }
        if (idx >= 0) {
            val visible = lazyListState.layoutInfo.visibleItemsInfo.any { it.index == idx }
            if (!visible) {
                lazyListState.animateScrollToItem(idx)
            }
        }
    }

    val deleteCollectionWithUndo: (CollectionWithDecks) -> Unit = { collectionData ->
        viewModel.deleteCollection(collectionData.collection.id) { deleted ->
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = getText(context, R.string.collection_deleted),
                    actionLabel = getText(context, R.string.undo),
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restoreCollection(deleted)
                }
            }
        }
    }

    if (showCreateDialog || collectionToRename != null) {
        val isEditMode = collectionToRename != null
        var nameInput by remember { mutableStateOf(collectionToRename?.collection?.name ?: "") }
        val nameFocusRequester = remember { FocusRequester() }
        val dismissDialog = {
            showCreateDialog = false
            collectionToRename = null
        }
        val onSaveCollection: () -> Unit = save@{
            val finalName = nameInput.trim()

            if (finalName.equals("UNINITIALIZED", ignoreCase = true)) {
                android.widget.Toast.makeText(context, context.getString(R.string.collection_name_reserved_error), android.widget.Toast.LENGTH_SHORT).show()
                return@save // Stop here and keep the dialog open
            }

            if (finalName.isNotBlank()) {
                if (isEditMode) {
                    viewModel.updateCollection(collectionToRename!!.collection.id, finalName)
                } else {
                    viewModel.createCollection(finalName)
                }
            }
            dismissDialog()
        }

        LaunchedEffect(Unit) {
            runCatching { nameFocusRequester.requestFocus() }
        }

        AnimatedDialog(onDismissRequest = dismissDialog) {
            Surface(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier.dialogKeyboardNav(onDismiss = dismissDialog, autoFocusOnMount = false)
            ) {
                Column(modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 560.dp)) {
                    Text(if (isEditMode) "Rename Collection" else "New Collection", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(getText(R.string.collection_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSaveCollection() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester)
                            .singleLineKeyboardField(OutlinedTextFieldDefaults.shape)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter)
                                ) {
                                    onSaveCollection()
                                    true
                                } else false
                            }
                    )
                    Spacer(Modifier.height(dimensions.spacingLarge))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = dismissDialog,
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { dismissDialog() }
                        ) {
                            Text(getText(R.string.cancel))
                        }
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        Button(
                            onClick = onSaveCollection,
                            shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                            modifier = Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSaveCollection() }
                        ) { Text(getText(R.string.save)) }
                    }
                }
            }
        }
    }

    val digitKeys = remember {
        listOf(
            Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
            Key.Six, Key.Seven, Key.Eight, Key.Nine
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .autoFocusable(
                focusRequester = screenFocusRequester,
                initialDelayMs = 40,
                reclaimDelayMs = 60,
                enabled = !showCreateDialog && collectionToRename == null,
                reclaimKey = allCollections.size
            )
            .clearKeyboardFocusOnPointerDown { focusTarget = null }
            .onPreviewKeyEvent { event ->
                if (showCreateDialog || collectionToRename != null) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false

                val firstVisibleId = lazyListState.layoutInfo.visibleItemsInfo
                    .firstOrNull()?.index?.let { allCollections.getOrNull(it)?.collection?.id }

                when (event.key) {
                    Key.DirectionDown -> {
                        focusTarget = stepCollectionFocus(focusTarget, TileNavDirection.DOWN, focusItems, firstVisibleId)
                        focusTarget != null
                    }
                    Key.DirectionUp -> {
                        focusTarget = stepCollectionFocus(focusTarget, TileNavDirection.UP, focusItems, firstVisibleId)
                        focusTarget != null
                    }
                    Key.DirectionRight -> {
                        when (val t = focusTarget) {
                            is CollectionFocusTarget.Collection -> {
                                if (expandedCollectionId != t.collectionId) {
                                    expandedCollectionId = t.collectionId
                                } else if (allRootDecks.isNotEmpty()) {
                                    focusTarget = CollectionFocusTarget.DeckRow(t.collectionId, allRootDecks.first().id)
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    Key.DirectionLeft -> {
                        when (val t = focusTarget) {
                            is CollectionFocusTarget.DeckRow -> {
                                focusTarget = CollectionFocusTarget.Collection(t.collectionId)
                                true
                            }
                            is CollectionFocusTarget.Collection -> {
                                if (expandedCollectionId == t.collectionId) {
                                    expandedCollectionId = null
                                    true
                                } else false
                            }
                            null -> false
                        }
                    }
                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        when (val t = focusTarget) {
                            is CollectionFocusTarget.Collection -> {
                                expandedCollectionId = if (expandedCollectionId == t.collectionId) null else t.collectionId
                                true
                            }
                            is CollectionFocusTarget.DeckRow -> {
                                val col = allCollections.firstOrNull { it.collection.id == t.collectionId }
                                if (col != null) {
                                    val isAssigned = col.decks.any { it.id == t.deckId }
                                    viewModel.toggleDeckInCollection(t.collectionId, t.deckId, !isAssigned)
                                    true
                                } else false
                            }
                            null -> false
                        }
                    }
                    Key.E -> {
                        val colId = when (val t = focusTarget) {
                            is CollectionFocusTarget.Collection -> t.collectionId
                            is CollectionFocusTarget.DeckRow -> t.collectionId
                            null -> null
                        }
                        val col = colId?.let { id -> allCollections.firstOrNull { it.collection.id == id } }
                        if (col != null) {
                            collectionToRename = col
                            true
                        } else false
                    }
                    Key.D, Key.Delete -> {
                        val col = (focusTarget as? CollectionFocusTarget.Collection)?.let { t ->
                            allCollections.firstOrNull { it.collection.id == t.collectionId }
                        }
                        if (col != null) {
                            deleteCollectionWithUndo(col)
                            true
                        } else false
                    }
                    Key.Escape -> {
                        if (focusTarget != null) {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            focusTarget = null
                            true
                        } else false
                    }
                    else -> {
                        val digitIdx = digitKeys.indexOf(event.key)
                        if (digitIdx in allCollections.indices) {
                            val col = allCollections[digitIdx]
                            focusTarget = CollectionFocusTarget.Collection(col.collection.id)
                            expandedCollectionId = if (expandedCollectionId == col.collection.id) null else col.collection.id
                            true
                        } else false
                    }
                }
            }
    ) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            CustomTopAppBar(
                viewModel = viewModel,
                screenId = ShortcutScreen.COLLECTIONS,
                title = { Text(getText(R.string.manage_collections)) },
                navigationIcon = {
                    TooltipIconButton(description = getText(R.string.back), onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = getText(R.string.back))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                modifier = Modifier.withShortcut(Key.N, "N") { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(getText(R.string.new_collection)) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (allCollections.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    "No custom collections yet.\nTap the button below to create one.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(dimensions.paddingMedium),
                verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
            ) {
                itemsIndexed(allCollections, key = { _, c -> c.collection.id }) { index, collectionData ->
                    val isExpanded = expandedCollectionId == collectionData.collection.id
                    val isCollectionFocused = focusTarget == CollectionFocusTarget.Collection(collectionData.collection.id)
                    val toggleExpanded = { expandedCollectionId = if (isExpanded) null else collectionData.collection.id }
                    val cardShape = RoundedCornerShape(dimensions.cornerRadiusMedium)

                    val motionScheme = MaterialTheme.motionScheme
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = motionScheme.defaultEffectsSpec(),
                                fadeOutSpec = motionScheme.defaultEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec()
                            )
                            .then(
                                if (isCollectionFocused) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, cardShape)
                                } else Modifier
                            ),
                        shape = cardShape
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Header Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { toggleExpanded() }
                                    .let {
                                        if (index in 0..8) it.withShortcut(digitKeys[index], "${index + 1}") { toggleExpanded() } else it
                                    }
                                    .padding(dimensions.paddingMedium),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = collectionData.collection.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${collectionData.decks.size} Decks assigned",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                TooltipIconButton(
                                    description = getText(R.string.rename),
                                    onClick = { collectionToRename = collectionData },
                                    modifier = if (isCollectionFocused) {
                                        Modifier.withShortcut(Key.E, "E") { collectionToRename = collectionData }
                                    } else Modifier
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = getText(R.string.rename), tint = MaterialTheme.colorScheme.primary)
                                }
                                TooltipIconButton(
                                    description = getText(R.string.delete),
                                    onClick = { deleteCollectionWithUndo(collectionData) },
                                    modifier = if (isCollectionFocused) {
                                        Modifier.withShortcut(Key.D, "D") { deleteCollectionWithUndo(collectionData) }
                                    } else Modifier
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = getText(R.string.delete), tint = MaterialTheme.colorScheme.error)
                                }

                                val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
                                Icon(
                                    Icons.Default.ExpandMore,
                                    contentDescription = getText(R.string.expand),
                                    modifier = Modifier
                                        .rotate(rotation)
                                        .then(
                                            if (isCollectionFocused) {
                                                Modifier.withShortcut(Key.Spacebar, "Space") { toggleExpanded() }
                                            } else Modifier
                                        )
                                )
                            }

                            // Expandable Checklist of Decks
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = dimensions.paddingMedium, vertical = dimensions.paddingSmall)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(dimensions.spacingSmall))

                                    if (allRootDecks.isEmpty()) {
                                        Text(getText(R.string.havent_created_decks_yet), modifier = Modifier.padding(8.dp))
                                    } else {
                                        allRootDecks.forEach { deck ->
                                            val isAssigned = collectionData.decks.any { it.id == deck.id }
                                            val isDeckFocused = focusTarget == CollectionFocusTarget.DeckRow(collectionData.collection.id, deck.id)
                                            val rowShape = RoundedCornerShape(dimensions.cornerRadiusSmall)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(rowShape)
                                                    .then(
                                                        if (isDeckFocused) {
                                                            Modifier.border(3.dp, MaterialTheme.colorScheme.primary, rowShape)
                                                        } else Modifier
                                                    )
                                                    .clickable {
                                                        viewModel.toggleDeckInCollection(collectionData.collection.id, deck.id, !isAssigned)
                                                    }
                                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isAssigned,
                                                    onCheckedChange = null // Handled by Row click
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Text(deck.name, style = MaterialTheme.typography.bodyLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}