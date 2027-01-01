package net.ericclark.studiare.screens.Dialogs

import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.singleLineKeyboardField
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import net.ericclark.studiare.DialogSection
import net.ericclark.studiare.StudiareSwitch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

private data class GuideConceptCardContent(
    val icon: ImageVector? = null,
    val symbolCodepoint: Char? = null,
    val title: String,
    val bullets: List<String>
)

private data class GuideExploreTopic(
    val id: String,
    val title: String,
    val subtitle: String,
    val body: String,
    val mockup: @Composable () -> Unit
)

/**
 * Studiare Guide — opened from Quick Setup's "Tutorial" button or Universal Search (with
 * [startTopicId] pointing straight to an Explore More topic). Shares [StudiareGuideContent] with
 * the Help category in Settings.
 */
@Composable
fun TutorialDialog(
    onDismiss: () -> Unit,
    // Non-null only when opened by universal search's "jump to tutorial topic" — expands and
    // scrolls straight to that Explore More topic below the carousel.
    startTopicId: String? = null
) {
    val dimensions = LocalStudiareDimensions.current

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = false),
        // See AnimatedDialog's own scrimColor doc comment — this dialog in particular is the one
        // confirmed (via screenshot, in desktop-windowing mode) to render with no dim at all
        // otherwise.
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f)
    ) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Card capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = rememberDesktopSafeDialogTopPadding())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .dialogKeyboardNav(onDismiss = onDismiss)
            ) {
                StudiareGuideContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(dimensions.paddingLarge),
                    startTopicId = startTopicId,
                    scrollableBody = true,
                    headerEndContent = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = getText(R.string.close_capitalized))
                        }
                    },
                    footerContent = {
                        Spacer(Modifier.height(dimensions.spacingMedium))
                        HorizontalDivider()
                        Spacer(Modifier.height(dimensions.spacingSmall))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                                modifier = Modifier.withShortcut(Key.D, "D") { onDismiss() }
                            ) {
                                Text(getText(R.string.done))
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * Shared body of the Studiare Guide (header with search toggle, inline search field, 4-card core
 * concepts carousel, and 11 collapsible Explore More topics). Used both inside [TutorialDialog]
 * (with [scrollableBody] = true) and embedded directly in Settings → Help (with [scrollableBody]
 * = false so it scrolls naturally inside Settings' own scroll container).
 */
@Composable
fun StudiareGuideContent(
    modifier: Modifier = Modifier,
    startTopicId: String? = null,
    scrollableBody: Boolean = false,
    headerEndContent: (@Composable RowScope.() -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null
) {
    val dimensions = LocalStudiareDimensions.current
    val guideCards = listOf(
        GuideConceptCardContent(
            symbolCodepoint = net.ericclark.studiare.components.MaterialSymbols.NOTE_STACK,
            title = getText(R.string.guide_card_decks_sets_title),
            bullets = listOf(
                getText(R.string.guide_card_decks_sets_bullet_1),
                getText(R.string.guide_card_decks_sets_bullet_2),
                getText(R.string.guide_card_decks_sets_bullet_3)
            )
        ),
        GuideConceptCardContent(
            icon = Icons.Default.School,
            title = getText(R.string.guide_card_categories_modes_title),
            bullets = listOf(
                getText(R.string.guide_card_categories_modes_bullet_1),
                getText(R.string.guide_card_categories_modes_bullet_2),
                getText(R.string.guide_card_categories_modes_bullet_3)
            )
        ),
        GuideConceptCardContent(
            icon = Icons.Default.Grade,
            title = getText(R.string.guide_card_grading_title),
            bullets = listOf(
                getText(R.string.guide_card_grading_bullet_1),
                getText(R.string.guide_card_grading_bullet_2),
                getText(R.string.guide_card_grading_bullet_3)
            )
        ),
        GuideConceptCardContent(
            icon = Icons.Default.PushPin,
            title = getText(R.string.guide_card_organizing_title),
            bullets = listOf(
                getText(R.string.guide_card_organizing_bullet_1),
                getText(R.string.guide_card_organizing_bullet_2),
                getText(R.string.guide_card_organizing_bullet_3)
            )
        )
    )
    val initialConceptPage = startTopicId
        ?.takeIf { it.startsWith("concept:") }
        ?.removePrefix("concept:")
        ?.toIntOrNull()
        ?.coerceIn(0, guideCards.lastIndex)
        ?: 0
    val pagerState = rememberPagerState(initialPage = initialConceptPage, pageCount = { guideCards.size })
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val topicOffsets = remember { mutableStateMapOf<String, Int>() }
    val searchFocusRequester = remember { FocusRequester() }

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    var expandedTopics by remember(startTopicId) {
        mutableStateOf(setOfNotNull(startTopicId))
    }
    var collapsedDuringSearch by remember(trimmedQuery) {
        mutableStateOf(emptySet<String>())
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFocusRequester.requestFocus()
        }
    }
    LaunchedEffect(trimmedQuery, scrollableBody) {
        if (scrollableBody && trimmedQuery.isNotEmpty()) {
            scrollState.scrollTo(0)
        }
    }

    val exploreTopics = listOf(
        GuideExploreTopic(
            id = "templates",
            title = getText(R.string.tutorial_topic_templates_title),
            subtitle = getText(R.string.tutorial_topic_templates_subtitle),
            body = getText(R.string.tutorial_topic_templates_body),
            mockup = { TemplatesMockup() }
        ),
        GuideExploreTopic(
            id = "editors",
            title = getText(R.string.tutorial_topic_editors_title),
            subtitle = getText(R.string.tutorial_topic_editors_subtitle),
            body = getText(R.string.tutorial_topic_editors_body),
            mockup = { EditorSwitchMockup() }
        ),
        GuideExploreTopic(
            id = "sync",
            title = getText(R.string.tutorial_topic_sync_title),
            subtitle = getText(R.string.tutorial_topic_sync_subtitle),
            body = getText(R.string.tutorial_topic_sync_body),
            mockup = { SyncToggleMockup() }
        ),
        GuideExploreTopic(
            id = "customization",
            title = getText(R.string.tutorial_topic_customization_title),
            subtitle = getText(R.string.tutorial_topic_customization_subtitle),
            body = getText(R.string.tutorial_topic_customization_body),
            mockup = { ThemePickerMockup() }
        ),
        GuideExploreTopic(
            id = "categories",
            title = getText(R.string.tutorial_topic_categories_title),
            subtitle = getText(R.string.tutorial_topic_categories_subtitle),
            body = getText(R.string.tutorial_topic_categories_body),
            mockup = { AllCategoriesMockup() }
        ),
        GuideExploreTopic(
            id = "promptSide",
            title = getText(R.string.tutorial_topic_promptside_title),
            subtitle = getText(R.string.tutorial_topic_promptside_subtitle),
            body = getText(R.string.tutorial_topic_promptside_body),
            mockup = { PromptSideMockup() }
        ),
        GuideExploreTopic(
            id = "shortcuts",
            title = getText(R.string.tutorial_topic_shortcuts_title),
            subtitle = getText(R.string.tutorial_topic_shortcuts_subtitle),
            body = getText(R.string.tutorial_topic_shortcuts_body),
            mockup = { ShortcutBadgeMockup() }
        ),
        GuideExploreTopic(
            id = "ankiImport",
            title = getText(R.string.tutorial_topic_ankiimport_title),
            subtitle = getText(R.string.tutorial_topic_ankiimport_subtitle),
            body = getText(R.string.tutorial_topic_ankiimport_body),
            mockup = { AnkiImportMockup() }
        ),
        GuideExploreTopic(
            id = "tags",
            title = getText(R.string.tutorial_topic_tags_title),
            subtitle = getText(R.string.tutorial_topic_tags_subtitle),
            body = getText(R.string.tutorial_topic_tags_body),
            mockup = { TagsMockup() }
        ),
        GuideExploreTopic(
            id = "session",
            title = getText(R.string.tutorial_topic_session_title),
            subtitle = getText(R.string.tutorial_topic_session_subtitle),
            body = getText(R.string.tutorial_topic_session_body),
            mockup = { CreateSessionMockup() }
        ),
        GuideExploreTopic(
            id = "modeDefaults",
            title = getText(R.string.tutorial_topic_modedefaults_title),
            subtitle = getText(R.string.tutorial_topic_modedefaults_subtitle),
            body = getText(R.string.tutorial_topic_modedefaults_body),
            mockup = { ModeDefaultsMockup() }
        )
    )

    val matchingCards = if (isSearching) {
        guideCards.filter { card ->
            card.title.contains(trimmedQuery, ignoreCase = true) ||
                card.bullets.any { it.contains(trimmedQuery, ignoreCase = true) }
        }
    } else {
        guideCards
    }
    val matchingTopics = if (isSearching) {
        exploreTopics.filter { topic ->
            topic.title.contains(trimmedQuery, ignoreCase = true) ||
                topic.subtitle.contains(trimmedQuery, ignoreCase = true) ||
                topic.body.contains(trimmedQuery, ignoreCase = true)
        }
    } else {
        exploreTopics
    }

    LaunchedEffect(startTopicId, topicOffsets[startTopicId], scrollableBody) {
        if (!scrollableBody) return@LaunchedEffect
        val target = startTopicId?.let { topicOffsets[it] } ?: return@LaunchedEffect
        scrollState.animateScrollTo(target)
    }
    fun Modifier.trackTopicOffset(topicId: String) = this.onGloballyPositioned { coords ->
        topicOffsets[topicId] = coords.positionInParent().y.roundToInt()
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = getText(R.string.studiare_guide_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (isSearchOpen) {
                            isSearchOpen = false
                            searchQuery = ""
                        } else {
                            isSearchOpen = true
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = getText(R.string.guide_search_topics),
                        tint = if (isSearchOpen) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                headerEndContent?.invoke(this)
            }
        }

        AnimatedVisibility(
            visible = isSearchOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(Modifier.height(dimensions.spacingSmall))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .singleLineKeyboardField(RoundedCornerShape(dimensions.cornerRadiusMedium)),
                    singleLine = true,
                    placeholder = { Text(getText(R.string.guide_search_placeholder)) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (searchQuery.isNotEmpty()) {
                                    searchQuery = ""
                                } else {
                                    isSearchOpen = false
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = getText(R.string.guide_search_clear)
                            )
                        }
                    },
                    shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
                )
            }
        }

        Spacer(Modifier.height(dimensions.spacingMedium))

        val bodyModifier = if (scrollableBody) {
            Modifier
                .weight(1f)
                .verticalScroll(scrollState)
        } else {
            Modifier.fillMaxWidth()
        }

        Column(modifier = bodyModifier) {
            if (isSearching) {
                if (matchingCards.isEmpty() && matchingTopics.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = getText(R.string.guide_search_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    if (matchingCards.isNotEmpty()) {
                        Text(
                            text = getText(R.string.guide_search_concepts_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(dimensions.spacingSmall))
                        matchingCards.forEachIndexed { idx, card ->
                            GuideConceptCard(card = card)
                            if (idx < matchingCards.lastIndex) {
                                Spacer(Modifier.height(dimensions.spacingSmall))
                            }
                        }
                    }

                    if (matchingCards.isNotEmpty() && matchingTopics.isNotEmpty()) {
                        Spacer(Modifier.height(dimensions.spacingMedium))
                        HorizontalDivider()
                        Spacer(Modifier.height(dimensions.spacingMedium))
                    }

                    if (matchingTopics.isNotEmpty()) {
                        Text(
                            text = getText(R.string.guide_explore_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(dimensions.spacingSmall))
                        matchingTopics.forEachIndexed { idx, topic ->
                            val isExpanded = topic.id !in collapsedDuringSearch
                            DialogSection(
                                title = topic.title,
                                subtitle = topic.subtitle,
                                isExpanded = isExpanded,
                                onToggle = {
                                    collapsedDuringSearch = if (isExpanded) {
                                        collapsedDuringSearch + topic.id
                                    } else {
                                        collapsedDuringSearch - topic.id
                                    }
                                },
                                showDivider = idx < matchingTopics.lastIndex
                            ) {
                                Text(topic.body, style = MaterialTheme.typography.bodyMedium)
                                TopicMockupSpacer()
                                topic.mockup()
                            }
                        }
                    }
                }
            } else {
                // Top carousel: 4 high-level concept explainers with peek + arrow/dot navigation
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(end = 28.dp),
                    pageSpacing = 12.dp,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) { pageIndex ->
                    GuideConceptCard(card = guideCards[pageIndex])
                }

                Spacer(Modifier.height(dimensions.spacingSmall))

                // Carousel controls (prev/next arrows + clickable indicator dots)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                        enabled = pagerState.currentPage > 0
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = getText(R.string.guide_previous_slide)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        guideCards.indices.forEach { index ->
                            val selected = pagerState.currentPage == index
                            val indicatorWidth by animateDpAsState(
                                targetValue = if (selected) 22.dp else 8.dp,
                                label = "guideIndicatorWidth"
                            )
                            val indicatorColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                label = "guideIndicatorColor"
                            )
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(indicatorWidth)
                                    .clip(CircleShape)
                                    .background(indicatorColor)
                                    .clickable {
                                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(guideCards.lastIndex))
                            }
                        },
                        enabled = pagerState.currentPage < guideCards.lastIndex
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = getText(R.string.guide_next_slide)
                        )
                    }
                }

                Spacer(Modifier.height(dimensions.spacingMedium))
                HorizontalDivider()
                Spacer(Modifier.height(dimensions.spacingMedium))

                // Explore More reference topics (previously on the last page)
                Text(
                    text = getText(R.string.guide_explore_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = getText(R.string.guide_explore_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(dimensions.spacingSmall))

                exploreTopics.forEachIndexed { idx, topic ->
                    val isExpanded = topic.id in expandedTopics
                    DialogSection(
                        title = topic.title,
                        modifier = Modifier.trackTopicOffset(topic.id),
                        subtitle = topic.subtitle,
                        isExpanded = isExpanded,
                        onToggle = {
                            expandedTopics = if (isExpanded) {
                                expandedTopics - topic.id
                            } else {
                                expandedTopics + topic.id
                            }
                        },
                        showDivider = idx < exploreTopics.lastIndex
                    ) {
                        Text(topic.body, style = MaterialTheme.typography.bodyMedium)
                        TopicMockupSpacer()
                        topic.mockup()
                    }
                }
            }
        }

        footerContent?.invoke()
    }
}

@Composable
private fun GuideConceptCard(card: GuideConceptCardContent) {
    val dimensions = LocalStudiareDimensions.current
    Surface(
        shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensions.paddingMedium),
            verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(dimensions.cornerRadiusSmall),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val symbolCodepoint = card.symbolCodepoint
                        val vectorIcon = card.icon
                        if (symbolCodepoint != null) {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = symbolCodepoint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 20.dp
                            )
                        } else if (vectorIcon != null) {
                            Icon(
                                imageVector = vectorIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                card.bullets.forEach { bullet ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/** Wraps the one element a mockup is teaching with an outline plus a small "Tap here" callout. */
@Composable
private fun MockupHighlight(shape: androidx.compose.ui.graphics.Shape, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape).padding(3.dp)) {
            content()
        }
        Spacer(Modifier.height(2.dp))
        Icon(
            Icons.Default.ArrowUpward,
            contentDescription = getText(R.string.tutorial_tap_here),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        )
    }
}

/** A pill-shaped item matching FloatingActionButtonMenuItem's look (DecksScreen.kt). */
@Composable
private fun MockupPill(icon: ImageVector, label: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, tonalElevation = 2.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

/** A row matching CategoryPickerContent's tonal buttons (StudyHubPickers.kt:46-226). */
@Composable
private fun MockupCategoryRow(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun TopicMockupSpacer() {
    Spacer(Modifier.height(LocalStudiareDimensions.current.spacingMedium))
}

/** Recreates Template Editor's "Start from Template" / "Save as Template" buttons
 * (DeckEditorDialogs.kt) — both OutlinedButtons, Save as Template highlighted since that's the
 * entry point (you need a saved template before Start from Template has anything to offer). */
@Composable
private fun TemplatesMockup() {
    val dimensions = LocalStudiareDimensions.current
    Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MockupOutlinedPill(Icons.Default.FileOpen, getText(R.string.start_from_template))
        MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusButton)) {
            MockupOutlinedPill(Icons.Default.Save, getText(R.string.save_as_template))
        }
    }
}

@Composable
private fun MockupOutlinedPill(icon: ImageVector, label: String) {
    val dimensions = LocalStudiareDimensions.current
    Surface(
        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Recreates the two-line editor title + mode dropdown shown in each editor's top bar
 * ([net.ericclark.studiare.screens.UI_Components.EditorModeTitleDropdown]). */
@Composable
private fun EditorSwitchMockup() {
    val dimensions = LocalStudiareDimensions.current
    MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
        Surface(shape = RoundedCornerShape(dimensions.cornerRadiusMedium), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    getText(R.string.setup_sample_deck_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        getText(R.string.simple_editor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/** A generic "sync your data" toggle row — Settings > Backup & Sync holds several switches like
 * this (AuthAndSyncManager's syncDecksAndCards and friends). */
@Composable
private fun SyncToggleMockup() {
    val dimensions = LocalStudiareDimensions.current
    var checked by remember { mutableStateOf(true) }
    MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
        Surface(shape = RoundedCornerShape(dimensions.cornerRadiusMedium), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(getText(R.string.sync_decks_cards), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                StudiareSwitch(checked = checked, onCheckedChange = { checked = it })
            }
        }
    }
}

/** Recreates Settings > Customization's theme picker (SettingsScreen.kt) — a simplified 2-way
 * version of the real connected button group (M3 Expressive's replacement for SegmentedButton; the
 * real one also has 4th "Custom" and 3rd "B&W" options). Full-round outer corners, small inner
 * corners where the pills meet, selected item filled with a leading checkmark — same shape language
 * as ConnectedButtonGroup (SettingsComponents.kt). */
@Composable
private fun ThemePickerMockup() {
    val dimensions = LocalStudiareDimensions.current
    val options = listOf(getText(R.string.light_mode), getText(R.string.dark_mode))
    val innerCorner = 4.dp
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, label ->
            val selected = index == 1
            val shape = when (index) {
                0 -> RoundedCornerShape(topStart = dimensions.cornerRadiusButton, bottomStart = dimensions.cornerRadiusButton, topEnd = innerCorner, bottomEnd = innerCorner)
                else -> RoundedCornerShape(topStart = innerCorner, bottomStart = innerCorner, topEnd = dimensions.cornerRadiusButton, bottomEnd = dimensions.cornerRadiusButton)
            }
            val content: @Composable () -> Unit = {
                Surface(
                    shape = shape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (selected) MockupHighlight(shape = shape, content = content) else content()
        }
    }
}

/** All 5 study categories, unhighlighted — this topic explains what each one means rather than
 * pointing at a single one to tap, unlike the "Start Studying" core page's CategoryPickerMockup. */
@Composable
private fun AllCategoriesMockup() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(max = 280.dp)) {
        MockupCategoryRow(Icons.Default.School, getText(R.string.category_learn))
        MockupCategoryRow(Icons.Default.MenuBook, getText(R.string.category_practice))
        MockupCategoryRow(Icons.Default.Quiz, getText(R.string.category_quiz))
        MockupCategoryRow(Icons.Default.SportsEsports, getText(R.string.category_game))
        MockupCategoryRow(Icons.Default.SmartToy, getText(R.string.category_smart))
    }
}

/** Recreates Deck Options' dropdown (ExpressiveDropdownMenuField, DeckEditorSettings.kt)
 * showing the Default Prompt Side field collapsed. */
@Composable
private fun PromptSideMockup() {
    val dimensions = LocalStudiareDimensions.current
    val shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
    MockupHighlight(shape = shape) {
        Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Text(getText(R.string.prompt_side_auto_by_deck), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Recreates a ShortcutHintOverlay badge (CommonShortcuts.kt:381+) — a dark rounded badge with a
 * bold white key letter, shown when holding Alt. */
@Composable
private fun ShortcutBadgeMockup() {
    val dimensions = LocalStudiareDimensions.current
    MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
        Surface(shape = RoundedCornerShape(dimensions.cornerRadiusMedium), color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.85f)) {
            Text(
                "N",
                color = androidx.compose.ui.graphics.Color.White,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/** Reuses the same Import pill built for AddDeckFabMenuMockup — identical control either way. */
@Composable
private fun AnkiImportMockup() {
    MockupHighlight(shape = CircleShape) {
        MockupPill(Icons.Default.Download, getText(R.string.decks_import))
    }
}

/** Recreates TagChip (components/Tags.kt:417+) — colored squircle, bold adaptive text color. */
@Composable
private fun TagsMockup() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val dimensions = LocalStudiareDimensions.current
        listOf(
            "Verb" to MaterialTheme.colorScheme.tertiaryContainer,
            "Hard" to MaterialTheme.colorScheme.errorContainer,
            "Review" to MaterialTheme.colorScheme.secondaryContainer
        ).forEach { (label, color) ->
            Surface(shape = RoundedCornerShape(dimensions.cornerRadiusMedium), color = color) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/** Recreates the Create Study Session screen's Category section (CreateStudySessionScreen.kt:
 * CategorySelectionSection) — same DialogSection + TypedChipGrid pairing the real screen uses,
 * reduced to a couple of real FilterChips. */
@Composable
private fun CreateSessionMockup() {
    val dimensions = LocalStudiareDimensions.current
    MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.FilterChip(
                selected = true,
                onClick = {},
                label = { Text(getText(R.string.category_learn)) },
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
            androidx.compose.material3.FilterChip(
                selected = false,
                onClick = {},
                label = { Text(getText(R.string.category_quiz)) },
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium)
            )
        }
    }
}

/** Recreates a Mode Defaults settings row (Settings → Mode Defaults) with its per-option ⋮ "apply
 * to other modes" menu button. */
@Composable
private fun ModeDefaultsMockup() {
    val dimensions = LocalStudiareDimensions.current
    MockupHighlight(shape = RoundedCornerShape(dimensions.cornerRadiusMedium)) {
        Surface(shape = RoundedCornerShape(dimensions.cornerRadiusMedium), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Text(getText(R.string.difficulty_weighting), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Default.MoreVert, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
