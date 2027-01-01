package net.ericclark.studiare.screens.UI_Components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.CrosswordWord
import net.ericclark.studiare.data.Deck
import net.ericclark.studiare.data.DeckSortField
import net.ericclark.studiare.data.DeckSortMode
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.Direction
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.StudyCategory
import net.ericclark.studiare.data.TreeLayoutMode
import net.ericclark.studiare.data.TreeSessionSortMode
import net.ericclark.studiare.data.WordSearchWord
import net.ericclark.studiare.data.deckSortModeOf
import net.ericclark.studiare.data.toFieldAndDirection
import net.ericclark.studiare.screens.Screens.filterDecksInRootCollection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeSessionSortTest {

    private fun session(
        id: String,
        name: String? = null,
        mode: SessionMode = SessionMode.FLASHCARD,
        category: StudyCategory = StudyCategory.LEARN,
        createdAt: Long = 0L,
        lastAccessed: Long = 0L,
        currentCardIndex: Int = 0,
        totalCards: Int = 10,
        isPinned: Boolean = false
    ) = ActiveSession(
        id = id,
        deckId = "deck-1",
        mode = mode,
        startedCategory = category,
        name = name,
        createdAt = createdAt,
        lastAccessed = lastAccessed,
        currentCardIndex = currentCardIndex,
        totalCards = totalCards,
        isPinned = isPinned
    )

    @Test
    fun sortByLastAccessed_respectsDirectionAndPinnedFirst() {
        val s1 = session(id = "s1", lastAccessed = 100L, isPinned = false)
        val s2 = session(id = "s2", lastAccessed = 300L, isPinned = false)
        val s3 = session(id = "s3", lastAccessed = 200L, isPinned = true)

        assertEquals(
            listOf("s3", "s2", "s1"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.LAST_ACCESSED, Direction.DESC, showPinnedFirst = true).map { it.id }
        )
        assertEquals(
            listOf("s2", "s3", "s1"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.LAST_ACCESSED, Direction.DESC, showPinnedFirst = false).map { it.id }
        )
        assertEquals(
            listOf("s3", "s1", "s2"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.LAST_ACCESSED, Direction.ASC, showPinnedFirst = true).map { it.id }
        )
    }

    @Test
    fun sortByDateCreatedAndProgress_ordersAccurately() {
        val s1 = session(id = "s1", createdAt = 10L, currentCardIndex = 9, totalCards = 10)
        val s2 = session(id = "s2", createdAt = 30L, currentCardIndex = 2, totalCards = 10)
        val s3 = session(id = "s3", createdAt = 20L, currentCardIndex = 5, totalCards = 10)

        assertEquals(
            listOf("s2", "s3", "s1"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.DATE_CREATED, Direction.DESC, showPinnedFirst = false).map { it.id }
        )
        assertEquals(
            listOf("s1", "s3", "s2"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.PROGRESS, Direction.DESC, showPinnedFirst = false).map { it.id }
        )
        assertEquals(
            listOf("s2", "s3", "s1"),
            sortTreeSessions(listOf(s1, s2, s3), TreeSessionSortMode.PROGRESS, Direction.ASC, showPinnedFirst = false).map { it.id }
        )
    }

    @Test
    fun sortByNameAndMode_usesCustomNameFallbackAndCategoryModeOrder() {
        val s1 = session(id = "s1", name = "Verbs Review", mode = SessionMode.FLASHCARD, category = StudyCategory.PRACTICE)
        val s2 = session(id = "s2", name = null, mode = SessionMode.CROSSWORD, category = StudyCategory.GAMES)
        val s3 = session(id = "s3", name = "Alpha Drill", mode = SessionMode.MULTIPLE_CHOICE, category = StudyCategory.QUIZ)

        val modeLabels = mapOf(
            SessionMode.FLASHCARD to "Flashcard",
            SessionMode.CROSSWORD to "Crossword",
            SessionMode.MULTIPLE_CHOICE to "Multiple Choice"
        )
        val categoryLabels = mapOf(
            StudyCategory.GAMES to "Games",
            StudyCategory.PRACTICE to "Practice",
            StudyCategory.QUIZ to "Quiz"
        )

        assertEquals(
            listOf("s3", "s2", "s1"),
            sortTreeSessions(
                listOf(s1, s2, s3),
                TreeSessionSortMode.NAME,
                Direction.ASC,
                showPinnedFirst = false,
                modeLabelFor = { modeLabels.getValue(it) },
                categoryLabelFor = { categoryLabels.getValue(it) }
            ).map { it.id }
        )
        assertEquals(
            listOf("s2", "s1", "s3"),
            sortTreeSessions(
                listOf(s1, s2, s3),
                TreeSessionSortMode.MODE,
                Direction.ASC,
                showPinnedFirst = false,
                modeLabelFor = { modeLabels.getValue(it) },
                categoryLabelFor = { categoryLabels.getValue(it) }
            ).map { it.id }
        )
    }

    @Test
    fun deckSortMode_roundTripsAllFieldsAndDirections() {
        DeckSortMode.entries.forEach { mode ->
            val (field, direction) = mode.toFieldAndDirection()
            assertEquals(mode, deckSortModeOf(field, direction))
        }
        assertEquals(DeckSortField.ALPHABETICAL to Direction.ASC, DeckSortMode.A_TO_Z.toFieldAndDirection())
        assertEquals(DeckSortField.DATE_ADDED to Direction.DESC, DeckSortMode.DATE_ADDED_NEW_TO_OLD.toFieldAndDirection())
        assertEquals(DeckSortField.DATE_MODIFIED to Direction.ASC, DeckSortMode.DATE_MODIFIED_OLD_TO_NEW.toFieldAndDirection())
        assertEquals(DeckSortField.DIFFICULTY to Direction.DESC, DeckSortMode.FIVE_TO_ONE.toFieldAndDirection())
    }

    @Test
    fun sessionProgressFraction_handlesAllPuzzleAndCardModes() {
        // Memory: distinct matchedPairs across batches (currentCardIndex stays 0)
        val memory = ActiveSession(
            id = "mem",
            deckId = "deck-1",
            mode = SessionMode.MEMORY,
            totalCards = 10,
            currentCardIndex = 0,
            matchedPairs = listOf("c1", "c2", "c3", "c3")
        )
        assertEquals(0.3f, sessionProgressFraction(memory), 0.0001f)

        // Matching: completed previous rounds (currentCardIndex=5) + active round matches (2)
        val matchingMidRound2 = ActiveSession(
            id = "match-mid",
            deckId = "deck-1",
            mode = SessionMode.MATCHING,
            totalCards = 10,
            currentCardIndex = 5,
            matchedPairs = listOf("c6", "c7")
        )
        assertEquals(7, matchingMatchedPairCount(matchingMidRound2))
        assertEquals(0.7f, sessionProgressFraction(matchingMidRound2), 0.0001f)

        // Matching at start of round 2 (matchedPairs cleared, currentCardIndex=5)
        val matchingStartRound2 = ActiveSession(
            id = "match-start-r2",
            deckId = "deck-1",
            mode = SessionMode.MATCHING,
            totalCards = 10,
            currentCardIndex = 5,
            matchedPairs = emptyList()
        )
        assertEquals(5, matchingMatchedPairCount(matchingStartRound2))
        assertEquals(0.5f, sessionProgressFraction(matchingStartRound2), 0.0001f)

        // Crossword: 1 of 2 words fully filled
        val crossword = ActiveSession(
            id = "cw",
            deckId = "deck-1",
            mode = SessionMode.CROSSWORD,
            totalCards = 2,
            crosswordWords = listOf(
                CrosswordWord(id = "w1", word = "CAT", clue = "feline", startX = 0, startY = 0, isAcross = true, number = 1),
                CrosswordWord(id = "w2", word = "DOG", clue = "canine", startX = 0, startY = 2, isAcross = true, number = 2)
            ),
            crosswordUserInputs = mapOf("0,0" to "C", "1,0" to "A", "2,0" to "T", "0,2" to "D")
        )
        assertEquals(0.5f, sessionProgressFraction(crossword), 0.0001f)

        // Word Search: 1 of 4 words found
        val wordSearch = ActiveSession(
            id = "ws",
            deckId = "deck-1",
            mode = SessionMode.WORD_SEARCH,
            totalCards = 4,
            wordSearchWords = listOf(
                WordSearchWord("w1", "ONE", "1", 0, 0, 2, 0),
                WordSearchWord("w2", "TWO", "2", 0, 1, 2, 1),
                WordSearchWord("w3", "SIX", "6", 0, 2, 2, 2),
                WordSearchWord("w4", "TEN", "10", 0, 3, 2, 3)
            ),
            wordSearchFoundWordIds = setOf("w1")
        )
        assertEquals(0.25f, sessionProgressFraction(wordSearch), 0.0001f)

        // Standard card mode
        val flashcard = session(id = "fc", mode = SessionMode.FLASHCARD, currentCardIndex = 4, totalCards = 10)
        assertEquals(0.4f, sessionProgressFraction(flashcard), 0.0001f)
    }

    @Test
    fun filterDecksInRootCollection_keepsDeepDescendantsAndExcludesOtherCollections() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val all = listOf(
            node("d1"),
            node("s1", "d1"),
            node("s1_sub", "s1"),
            node("s1_sub_sub", "s1_sub"),
            node("d2"),
            node("s2", "d2"),
            node("s2_sub", "s2")
        )

        val scoped = filterDecksInRootCollection(all, setOf("d1")).map { it.deck.id }
        assertEquals(listOf("d1", "s1", "s1_sub", "s1_sub_sub"), scoped)
        assertEquals(emptyList<String>(), filterDecksInRootCollection(all, emptySet()).map { it.deck.id })
    }

    @Test
    fun computeVisibleTreeSessionDeckIds_excludesCollapsedAncestorsAndHiddenIntermediatePanes() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val collectionDecks = listOf(
            node("d1"),
            node("s1", "d1"),
            node("s1_sub", "s1"),
            node("s1_leaf", "s1_sub")
        )

        // Vertical/Horizontal: collapsing d1 hides s1 and s1_sub even if still in expandedNodeIds
        assertEquals(
            setOf("d1", "s1"),
            computeVisibleTreeSessionDeckIds(
                layoutMode = TreeLayoutMode.VERTICAL,
                collectionScopedDecks = collectionDecks,
                expandedNodeIds = setOf("d1", "s1", "s1_leaf"),
                selectedPath = emptyList(),
                maxVisiblePanes = 1
            )
        )
        assertEquals(
            emptySet<String>(),
            computeVisibleTreeSessionDeckIds(
                layoutMode = TreeLayoutMode.HORIZONTAL,
                collectionScopedDecks = collectionDecks,
                expandedNodeIds = setOf("s1", "s1_sub"),
                selectedPath = emptyList(),
                maxVisiblePanes = 3
            )
        )

        // Panes Compact (maxVisiblePanes = 1): only deepest path node is visible
        assertEquals(
            setOf("s1_sub"),
            computeVisibleTreeSessionDeckIds(
                layoutMode = TreeLayoutMode.PANES,
                collectionScopedDecks = collectionDecks,
                expandedNodeIds = emptySet(),
                selectedPath = listOf("d1", "s1", "s1_sub"),
                maxVisiblePanes = 1
            )
        )

        // Panes Expanded (maxVisiblePanes = 3) at depth 4: Level 0 (root) + levels 2 & 3 visible,
        // so level 1 ("d1") is hidden and excluded from visible session deck IDs
        assertEquals(
            setOf("s1", "s1_sub"),
            computeVisibleTreeSessionDeckIds(
                layoutMode = TreeLayoutMode.PANES,
                collectionScopedDecks = collectionDecks,
                expandedNodeIds = emptySet(),
                selectedPath = listOf("d1", "s1", "s1_sub"),
                maxVisiblePanes = 3
            )
        )

        // Panes with path belonging to another collection -> empty
        assertEquals(
            emptySet<String>(),
            computeVisibleTreeSessionDeckIds(
                layoutMode = TreeLayoutMode.PANES,
                collectionScopedDecks = collectionDecks,
                expandedNodeIds = emptySet(),
                selectedPath = listOf("other_root", "other_set"),
                maxVisiblePanes = 3
            )
        )
    }

    @Test
    fun computeWideTreePaneWidths_accountsForVerticalDividersWithoutClipping() {
        // Expanded 3-pane width (900dp): 3 columns + 2 dividers must fit exactly in 900dp
        val full3 = computeWideTreePaneWidths(maxWidth = 900.dp, visibleCount = 3, maxVisiblePanes = 3)
        assertEquals(900f, full3.viewportWidth.value, 0.01f)
        assertEquals(900f, full3.columnWidth.value * 3f + 2f, 0.01f)

        // Expanded 2 visible panes (of 3 max): 2 columns + 1 divider, reserving space for a 3rd pane
        val twoOfThree = computeWideTreePaneWidths(maxWidth = 900.dp, visibleCount = 2, maxVisiblePanes = 3)
        assertEquals(twoOfThree.columnWidth.value * 2f + 1f, twoOfThree.viewportWidth.value, 0.01f)
        assertEquals(full3.columnWidth.value, twoOfThree.columnWidth.value, 0.01f)

        // Medium 2-pane width (700dp): 2 columns + 1 divider must fit exactly in 700dp
        val full2 = computeWideTreePaneWidths(maxWidth = 700.dp, visibleCount = 2, maxVisiblePanes = 2)
        assertEquals(700f, full2.viewportWidth.value, 0.01f)
        assertEquals(349.5f, full2.columnWidth.value, 0.01f)
    }

    @Test
    fun derivePanesPathFromExpanded_prefersMostRecentlyExpandedVisibleBranch() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val roots = listOf(node("d1"), node("d2"))
        val all = roots + listOf(
            node("s1", "d1"),
            node("s2", "d1"),
            node("s2_sub", "s2"),
            node("d2_s1", "d2")
        )
        val ordered = mapOf("d1" to listOf("s2", "s1"))

        // Expanding d1 -> s2 -> d2 -> d2_s1 opens d2 -> d2_s1 (most recent)
        assertEquals(
            listOf("d2", "d2_s1"),
            derivePanesPathFromExpanded(
                rootDecks = roots,
                allDecks = all,
                orderedSetIds = ordered,
                expandedIds = setOf("d1", "s2", "d2", "d2_s1"),
                expandedOrder = listOf("d1", "s2", "d2", "d2_s1")
            )
        )

        // Expanding s1 after d2 switches back to d1 -> s1
        assertEquals(
            listOf("d1", "s1"),
            derivePanesPathFromExpanded(
                rootDecks = roots,
                allDecks = all,
                orderedSetIds = ordered,
                expandedIds = setOf("d1", "s1", "s2", "d2"),
                expandedOrder = listOf("d1", "s2", "d2", "s1")
            )
        )

        // Most recent entry hidden under a collapsed parent is skipped in favor of next visible
        assertEquals(
            listOf("d2"),
            derivePanesPathFromExpanded(
                rootDecks = roots,
                allDecks = all,
                orderedSetIds = ordered,
                expandedIds = setOf("s2", "s2_sub", "d2"),
                expandedOrder = listOf("d2", "s2", "s2_sub")
            )
        )

        // Fallback when expandedOrder is empty uses display order
        assertEquals(
            listOf("d1", "s2", "s2_sub"),
            derivePanesPathFromExpanded(
                rootDecks = roots,
                allDecks = all,
                orderedSetIds = ordered,
                expandedIds = setOf("d1", "s1", "s2", "s2_sub")
            )
        )

        // No visible root expanded -> empty path
        assertEquals(
            emptyList<String>(),
            derivePanesPathFromExpanded(
                rootDecks = roots,
                allDecks = all,
                orderedSetIds = ordered,
                expandedIds = setOf("s2", "s2_sub"),
                expandedOrder = listOf("s2", "s2_sub")
            )
        )
    }

    @Test
    fun flattenVerticalTreeRows_emitsOrderedRowsWithExactTrunkContinuationFlags() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val roots = listOf(node("d1"), node("d2"))
        val all = roots + listOf(
            node("s1", "d1"),
            node("s2", "d1")
        )
        val ordered = mapOf("d1" to listOf("s2", "s1"))
        val sessions = listOf(
            ActiveSession(id = "sess-d1", deckId = "d1", mode = SessionMode.FLASHCARD, totalCards = 5)
        )

        val rows = flattenVerticalTreeRows(
            rootDecks = roots,
            allDecks = all,
            allSessions = sessions,
            orderedSetIds = ordered,
            expandedIds = setOf("d1", "s2", "s1")
        )

        assertEquals(
            listOf(
                "node-d1",
                "actions-d1",
                "sessions-d1",
                "node-s2",
                "actions-s2",
                "node-s1",
                "actions-s1",
                "node-d2"
            ),
            rows.map { it.key }
        )

        // s2 is NOT last under d1 -> s2's child (actions-s2) continues d1's trunk (ancestorHasMore=[true])
        val actionsS2 = rows.first { it.key == "actions-s2" }
        assertEquals(2, actionsS2.depth)
        assertEquals(listOf(true), actionsS2.ancestorHasMore)
        assertEquals(true, actionsS2.isLastInParent)

        // s1 IS last under d1 -> s1's child (actions-s1) does NOT continue d1's trunk (ancestorHasMore=[false])
        val nodeS1 = rows.first { it.key == "node-s1" }
        assertEquals(true, nodeS1.isLastInParent)
        val actionsS1 = rows.first { it.key == "actions-s1" }
        assertEquals(2, actionsS1.depth)
        assertEquals(listOf(false), actionsS1.ancestorHasMore)
        assertEquals(true, actionsS1.isLastInParent)
    }

    @Test
    fun stepGridTileFocus_navigatesDecksSubSetsAndPaneBoundaries() {
        val setCounts = listOf(3, 0, 2, 1) // 2x2 grid

        // Lazy start lands on firstVisibleDeckIndex
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(1, null)),
            stepGridTileFocus(null, TileNavDirection.DOWN, 4, setCounts, columns = 2, displaySetsUnderDecks = true, firstVisibleDeckIndex = 1)
        )

        // Down from Deck 0 (3 sets) steps into Set 0; Right moves to Set 1; Up returns to Deck 0
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(0, 0)),
            stepGridTileFocus(TileFocusTarget(0, null), TileNavDirection.DOWN, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(0, 1)),
            stepGridTileFocus(TileFocusTarget(0, 0), TileNavDirection.RIGHT, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(0, null)),
            stepGridTileFocus(TileFocusTarget(0, 1), TileNavDirection.UP, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )

        // Down from Deck 0's set row jumps to Deck 2 (next grid row)
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(2, null)),
            stepGridTileFocus(TileFocusTarget(0, 1), TileNavDirection.DOWN, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )

        // Down from Deck 1 (0 sets) skips directly to Deck 3
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(3, null)),
            stepGridTileFocus(TileFocusTarget(1, null), TileNavDirection.DOWN, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )

        // Pane boundaries for 2-column split handoff
        assertEquals(
            TileNavResult.BoundaryLeft,
            stepGridTileFocus(TileFocusTarget(0, null), TileNavDirection.LEFT, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )
        assertEquals(
            TileNavResult.BoundaryRight,
            stepGridTileFocus(TileFocusTarget(1, null), TileNavDirection.RIGHT, 4, setCounts, columns = 2, displaySetsUnderDecks = true)
        )
    }

    @Test
    fun stepFlowTileFocus_stepsSequentiallyHorizontallyAndGeometricallyVertically() {
        val setCounts = listOf(2, 1) // Row 0: D0, S0.0, S0.1; Row 1: D1, S1.0
        val bounds = mapOf(
            TileFocusTarget(0, null) to Rect(0f, 0f, 300f, 200f),
            TileFocusTarget(0, 0) to Rect(320f, 50f, 480f, 200f),
            TileFocusTarget(0, 1) to Rect(500f, 50f, 660f, 200f),
            TileFocusTarget(1, null) to Rect(0f, 220f, 300f, 420f),
            TileFocusTarget(1, 0) to Rect(320f, 270f, 480f, 420f)
        )

        // Right from Deck 0 moves to Set 0.0 beside it
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(0, 0)),
            stepFlowTileFocus(TileFocusTarget(0, null), TileNavDirection.RIGHT, 2, setCounts, true, bounds)
        )
        // Down from Set 0.0 lands directly on Set 1.0 visually below it
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(1, 0)),
            stepFlowTileFocus(TileFocusTarget(0, 0), TileNavDirection.DOWN, 2, setCounts, true, bounds)
        )
        // Up from Deck 1 lands directly on Deck 0 visually above it
        assertEquals(
            TileNavResult.MoveTo(TileFocusTarget(0, null)),
            stepFlowTileFocus(TileFocusTarget(1, null), TileNavDirection.UP, 2, setCounts, true, bounds)
        )
        // Left from first tile hits BoundaryLeft
        assertEquals(
            TileNavResult.BoundaryLeft,
            stepFlowTileFocus(TileFocusTarget(0, null), TileNavDirection.LEFT, 2, setCounts, true, bounds)
        )
    }

    @Test
    fun stepVerticalTreeFocus_navigatesNodesSessionsExpandAndCollapse() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val roots = listOf(node("d1"), node("d2"))
        val all = roots + listOf(node("s1", "d1"), node("s2", "d1"))
        val sessions = listOf(
            session(id = "sess1", mode = SessionMode.FLASHCARD).copy(deckId = "d1"),
            session(id = "sess2", mode = SessionMode.MEMORY).copy(deckId = "d1")
        )
        val sortedByDeck = mapOf("d1" to sessions)
        val parentById = all.associate { it.deck.id to it.deck.parentDeckId }
        val expanded = setOf("d1")
        val rows = flattenVerticalTreeRows(roots, all, sessions, emptyMap(), expanded)

        // Lazy start lands on firstVisibleNodeId
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("d2")),
            stepVerticalTreeFocus(null, TileNavDirection.DOWN, rows, sortedByDeck, expanded, parentById, firstVisibleNodeId = "d2")
        )

        // Down from expanded d1 skips Actions row and lands on first session
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Session("d1", "sess1")),
            stepVerticalTreeFocus(TreeFocusTarget.Node("d1"), TileNavDirection.DOWN, rows, sortedByDeck, expanded, parentById)
        )

        // Right from sess1 advances to sess2; Left from sess1 returns to d1
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Session("d1", "sess2")),
            stepVerticalTreeFocus(TreeFocusTarget.Session("d1", "sess1"), TileNavDirection.RIGHT, rows, sortedByDeck, expanded, parentById)
        )
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("d1")),
            stepVerticalTreeFocus(TreeFocusTarget.Session("d1", "sess1"), TileNavDirection.LEFT, rows, sortedByDeck, expanded, parentById)
        )

        // Right on collapsed s1 expands; Left on collapsed s1 jumps to parent d1; Left on expanded d1 collapses
        assertEquals(
            TreeStepResult.Expand("s1"),
            stepVerticalTreeFocus(TreeFocusTarget.Node("s1"), TileNavDirection.RIGHT, rows, sortedByDeck, expanded, parentById)
        )
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("d1")),
            stepVerticalTreeFocus(TreeFocusTarget.Node("s1"), TileNavDirection.LEFT, rows, sortedByDeck, expanded, parentById)
        )
        assertEquals(
            TreeStepResult.Collapse("d1"),
            stepVerticalTreeFocus(TreeFocusTarget.Node("d1"), TileNavDirection.LEFT, rows, sortedByDeck, expanded, parentById)
        )
    }

    @Test
    fun stepHorizontalTreeFocus_navigatesSiblingsSessionsAndHierarchy() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val roots = listOf(node("d1"), node("d2"))
        val all = roots + listOf(node("s1", "d1"), node("s2", "d1"))
        val sessions = listOf(
            session(id = "sess1", mode = SessionMode.FLASHCARD).copy(deckId = "d1"),
            session(id = "sess2", mode = SessionMode.MEMORY).copy(deckId = "d1")
        )
        val sortedByDeck = mapOf("d1" to sessions)
        val expanded = setOf("d1")

        // Right from expanded d1 steps into first session; Down from session steps to first child set
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Session("d1", "sess1")),
            stepHorizontalTreeFocus(TreeFocusTarget.Node("d1"), TileNavDirection.RIGHT, roots, all, emptyMap(), sortedByDeck, expanded)
        )
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("s1")),
            stepHorizontalTreeFocus(TreeFocusTarget.Session("d1", "sess1"), TileNavDirection.DOWN, roots, all, emptyMap(), sortedByDeck, expanded)
        )

        // Down from s1 moves to sibling s2; Up from s1 jumps up to parent's first session
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("s2")),
            stepHorizontalTreeFocus(TreeFocusTarget.Node("s1"), TileNavDirection.DOWN, roots, all, emptyMap(), sortedByDeck, expanded)
        )
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Session("d1", "sess1")),
            stepHorizontalTreeFocus(TreeFocusTarget.Node("s1"), TileNavDirection.UP, roots, all, emptyMap(), sortedByDeck, expanded)
        )

        // Left from collapsed s1 returns to parent d1; Right on collapsed d2 expands d2
        assertEquals(
            TreeStepResult.MoveTo(TreeFocusTarget.Node("d1")),
            stepHorizontalTreeFocus(TreeFocusTarget.Node("s1"), TileNavDirection.LEFT, roots, all, emptyMap(), sortedByDeck, expanded)
        )
        assertEquals(
            TreeStepResult.Expand("d2"),
            stepHorizontalTreeFocus(TreeFocusTarget.Node("d2"), TileNavDirection.RIGHT, roots, all, emptyMap(), sortedByDeck, expanded)
        )
    }

    @Test
    fun stepPanesTreeFocus_navigatesWideAndCompactPanes() {
        fun node(id: String, parentId: String? = null) = DeckWithCards(
            deck = Deck(id = id, name = id, parentDeckId = parentId),
            cards = emptyList()
        )
        val roots = listOf(node("d1"), node("d2"))
        val children = mapOf<String?, List<DeckWithCards>>(
            null to roots,
            "d1" to listOf(node("s1", "d1"), node("s2", "d1")),
            "s1" to emptyList()
        )
        val sessions = mapOf(
            "d1" to listOf(
                session(id = "sess1", mode = SessionMode.FLASHCARD).copy(deckId = "d1"),
                session(id = "sess2", mode = SessionMode.MEMORY).copy(deckId = "d1")
            )
        )

        // Right on closed child d2 requests OpenChild
        assertEquals(
            PanesStepResult.OpenChild(fromLevel = 0, childDeckId = "d2"),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Child(0, "d2"),
                direction = TileNavDirection.RIGHT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )

        // Right on already-open d1 in Wide Panes moves straight to first child s1 in level 1
        assertEquals(
            PanesStepResult.MoveTo(PanesFocusTarget.Child(1, "s1")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Child(0, "d1"),
                direction = TileNavDirection.RIGHT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )

        // Up from s1 steps to session sess1; Right advances to sess2; Left returns to Header
        assertEquals(
            PanesStepResult.MoveTo(PanesFocusTarget.Session(1, "d1", "sess1")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Child(1, "s1"),
                direction = TileNavDirection.UP,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )
        assertEquals(
            PanesStepResult.MoveTo(PanesFocusTarget.Session(1, "d1", "sess2")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Session(1, "d1", "sess1"),
                direction = TileNavDirection.RIGHT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )
        assertEquals(
            PanesStepResult.MoveTo(PanesFocusTarget.Header(1, "d1")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Session(1, "d1", "sess1"),
                direction = TileNavDirection.LEFT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )

        // Left from level 1 child in Wide Panes moves focus to parent child without popping
        assertEquals(
            PanesStepResult.MoveTo(PanesFocusTarget.Child(0, "d1")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Child(1, "s1"),
                direction = TileNavDirection.LEFT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(0, 1),
                maxVisiblePanes = 2,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )

        // Left from level 1 child in Compact Panes pops one pane and focuses parent child
        assertEquals(
            PanesStepResult.PopAndFocus(PanesFocusTarget.Child(0, "d1")),
            stepPanesTreeFocus(
                current = PanesFocusTarget.Child(1, "s1"),
                direction = TileNavDirection.LEFT,
                selectedPath = listOf("d1"),
                visibleLevels = listOf(1),
                maxVisiblePanes = 1,
                childrenOf = { children[it].orEmpty() },
                sortedSessionsOf = { sessions[it].orEmpty() }
            )
        )
    }

    @Test
    fun resolveHintBadgePositions_separatesOverlappingBadgesOnSameRow() {
        val mBadge = net.ericclark.studiare.MeasuredHintBadge("M", desiredX = 500f, y = 200f, width = 50f, height = 40f)
        val spaceBadge = net.ericclark.studiare.MeasuredHintBadge("Space", desiredX = 530f, y = 200f, width = 100f, height = 40f)
        val separateRowBadge = net.ericclark.studiare.MeasuredHintBadge("E", desiredX = 500f, y = 300f, width = 50f, height = 40f)

        val placed = net.ericclark.studiare.resolveHintBadgePositions(
            badges = listOf(mBadge, spaceBadge, separateRowBadge),
            minX = 0f,
            maxX = 1000f,
            minGap = 6f
        ).toMap()

        val mX = placed.getValue(mBadge)
        val spaceX = placed.getValue(spaceBadge)
        val eX = placed.getValue(separateRowBadge)

        assertTrue("Expected M and Space badges separated by at least 6px", spaceX >= mX + mBadge.width + 6f - 0.5f)
        assertEquals(500f, eX, 0.01f)
    }

    @Test
    fun tileGridKeyDispatcher_ignoresStaleOwnerUnregisterAfterNewOwnerRegisters() {
        val dispatcher = TileGridKeyDispatcher()
        val oldOwner = Any()
        val newOwner = Any()
        var activatedBy = ""

        dispatcher.register(oldOwner, onKeyEvent = { false }, onActivateFocus = { activatedBy = "old" }, onClearFocus = {})
        dispatcher.register(newOwner, onKeyEvent = { true }, onActivateFocus = { activatedBy = "new" }, onClearFocus = {})

        // Exiting composable disposes after new composable already registered -> must NOT wipe new owner
        dispatcher.unregister(oldOwner)
        dispatcher.activateFocus()
        assertEquals("new", activatedBy)

        // Active owner unregister clears dispatcher
        activatedBy = ""
        dispatcher.unregister(newOwner)
        dispatcher.activateFocus()
        assertEquals("", activatedBy)
    }

    @Test
    fun stepStudyHubFocus_navigatesPresetsSessionsGridRowsAndLeftBoundary() {
        val p1 = StudyHubFocusTarget.Preset("p1")
        val p2 = StudyHubFocusTarget.Preset("p2")
        val s1 = StudyHubFocusTarget.Session("s1")
        val s2 = StudyHubFocusTarget.Session("s2")
        val s3 = StudyHubFocusTarget.Session("s3")
        val rows = listOf(listOf(p1, p2), listOf(s1, s2, s3), listOf(StudyHubFocusTarget.Session("s4")))

        // Initial Down lands on first tile; initial Left yields BoundaryLeft for 2-column handoff
        assertEquals(StudyHubNavResult.MoveTo(p1), stepStudyHubFocus(null, TileNavDirection.DOWN, rows))
        assertEquals(StudyHubNavResult.BoundaryLeft, stepStudyHubFocus(null, TileNavDirection.LEFT, rows))

        // Right across presets, Down into sessions keeping column, Down into shorter row clamping to col 0
        assertEquals(StudyHubNavResult.MoveTo(p2), stepStudyHubFocus(p1, TileNavDirection.RIGHT, rows))
        assertEquals(StudyHubNavResult.MoveTo(s2), stepStudyHubFocus(p2, TileNavDirection.DOWN, rows))
        assertEquals(StudyHubNavResult.MoveTo(StudyHubFocusTarget.Session("s4")), stepStudyHubFocus(s3, TileNavDirection.DOWN, rows))

        // Left at col 0 returns BoundaryLeft; Empty hub still yields BoundaryLeft on Left
        assertEquals(StudyHubNavResult.BoundaryLeft, stepStudyHubFocus(s1, TileNavDirection.LEFT, rows))
        assertEquals(StudyHubNavResult.BoundaryLeft, stepStudyHubFocus(null, TileNavDirection.LEFT, emptyList()))
    }

    @Test
    fun stepDockFocus_stepsVerticallyOnWideRailAndHorizontallyOnCompactBar() {
        val wide = listOf(
            DockDestination.HOME,
            DockDestination.PINNED,
            DockDestination.RECENTS,
            DockDestination.SEARCH,
            DockDestination.SETTINGS
        )
        val compact = listOf(
            DockDestination.HOME,
            DockDestination.PINNED,
            DockDestination.RECENTS,
            DockDestination.SETTINGS
        )

        assertEquals(DockDestination.PINNED, stepDockFocus(DockDestination.HOME, TileNavDirection.DOWN, wide, isWideRail = true))
        assertEquals(DockDestination.HOME, stepDockFocus(DockDestination.HOME, TileNavDirection.UP, wide, isWideRail = true))
        assertEquals(DockDestination.RECENTS, stepDockFocus(DockDestination.PINNED, TileNavDirection.RIGHT, compact, isWideRail = false))
        assertEquals(DockDestination.HOME, stepDockFocus(DockDestination.PINNED, TileNavDirection.LEFT, compact, isWideRail = false))
    }

    @Test
    fun stepPinnedFocus_and_stepVerticalListIndex_navigateRowsAndClampBounds() {
        val p1 = PinnedFocusTarget.Preset("p1")
        val p2 = PinnedFocusTarget.Preset("p2")
        val d1 = PinnedFocusTarget.Deck("d1")
        val c1 = PinnedFocusTarget.Card("c1")
        val rows = listOf(listOf(p1, p2), listOf(d1), listOf(c1))

        assertEquals(p1, stepPinnedFocus(null, TileNavDirection.DOWN, rows))
        assertEquals(p2, stepPinnedFocus(p1, TileNavDirection.RIGHT, rows))
        assertEquals(d1, stepPinnedFocus(p2, TileNavDirection.DOWN, rows))
        assertEquals(c1, stepPinnedFocus(d1, TileNavDirection.DOWN, rows))
        assertEquals(p1, stepPinnedFocus(d1, TileNavDirection.UP, rows))

        assertEquals(2, stepVerticalListIndex(null, TileNavDirection.DOWN, itemCount = 5, firstVisibleIndex = 2))
        assertEquals(3, stepVerticalListIndex(2, TileNavDirection.DOWN, itemCount = 5))
        assertEquals(4, stepVerticalListIndex(4, TileNavDirection.DOWN, itemCount = 5))
        assertEquals(0, stepVerticalListIndex(0, TileNavDirection.UP, itemCount = 5))
        assertEquals(null, stepVerticalListIndex(null, TileNavDirection.DOWN, itemCount = 0))
    }

    @Test
    fun stepCyclicTabIndex_and_shortcutRegistryStack_preserveUnderlyingHandlers() {
        assertEquals(1, stepCyclicTabIndex(0, +1, 3))
        assertEquals(2, stepCyclicTabIndex(0, -1, 3))
        assertEquals(0, stepCyclicTabIndex(2, +1, 3))
        assertEquals(null, stepCyclicTabIndex(0, +1, 1))

        val registry = net.ericclark.studiare.ShortcutRegistry()
        var lastFired = ""
        val baseAction = { lastFired = "base" }
        val overlayAction = { lastFired = "overlay" }
        registry.register(androidx.compose.ui.input.key.Key.P, baseAction)
        registry.register(androidx.compose.ui.input.key.Key.P, overlayAction)

        assertTrue(registry.trigger(androidx.compose.ui.input.key.Key.P))
        assertEquals("overlay", lastFired)

        // Removing overlay restores base action automatically
        registry.unregister(androidx.compose.ui.input.key.Key.P, overlayAction)
        assertTrue(registry.trigger(androidx.compose.ui.input.key.Key.P))
        assertEquals("base", lastFired)

        registry.unregister(androidx.compose.ui.input.key.Key.P, baseAction)
        assertEquals(false, registry.trigger(androidx.compose.ui.input.key.Key.P))
    }

    @Test
    fun stepCollectionFocus_and_stepCompletionFocus_navigateExpectedTargets() {
        val items = buildCollectionFocusItems(
            collectionIds = listOf("c1", "c2"),
            expandedCollectionId = "c1",
            rootDeckIds = listOf("d1", "d2")
        )
        assertEquals(
            listOf(
                CollectionFocusTarget.Collection("c1"),
                CollectionFocusTarget.DeckRow("c1", "d1"),
                CollectionFocusTarget.DeckRow("c1", "d2"),
                CollectionFocusTarget.Collection("c2")
            ),
            items
        )
        assertEquals(
            CollectionFocusTarget.DeckRow("c1", "d1"),
            stepCollectionFocus(CollectionFocusTarget.Collection("c1"), TileNavDirection.DOWN, items)
        )
        assertEquals(
            CollectionFocusTarget.Collection("c2"),
            stepCollectionFocus(CollectionFocusTarget.DeckRow("c1", "d2"), TileNavDirection.DOWN, items)
        )
        assertEquals(
            CollectionFocusTarget.Collection("c1"),
            stepCollectionFocus(CollectionFocusTarget.DeckRow("c1", "d1"), TileNavDirection.UP, items)
        )

        // Study Completion 2-column grid navigation with Review Missed visible
        assertEquals(
            CompletionFocusButton.REVIEW_MISSED,
            stepCompletionFocus(null, TileNavDirection.DOWN, showMissedCardsButton = true, twoColumn = true)
        )
        assertEquals(
            CompletionFocusButton.NEW_SESSION,
            stepCompletionFocus(CompletionFocusButton.REVIEW_MISSED, TileNavDirection.DOWN, showMissedCardsButton = true, twoColumn = true)
        )
        assertEquals(
            CompletionFocusButton.RESTART,
            stepCompletionFocus(CompletionFocusButton.NEW_SESSION, TileNavDirection.RIGHT, showMissedCardsButton = true, twoColumn = true)
        )
        assertEquals(
            CompletionFocusButton.BACK_HOME,
            stepCompletionFocus(CompletionFocusButton.RESTART, TileNavDirection.DOWN, showMissedCardsButton = true, twoColumn = true)
        )
        assertEquals(
            CompletionFocusButton.BACK_SESSIONS,
            stepCompletionFocus(CompletionFocusButton.BACK_HOME, TileNavDirection.LEFT, showMissedCardsButton = true, twoColumn = true)
        )
    }

    @Test
    fun stepConfirmationFocus_and_stepPickChooseFocus_supportLogical2DNavigation() {
        // Destructive ConfirmationDialog: ANY first arrow lands on safe default (CANCEL)
        assertEquals(
            ConfirmationFocusTarget.CANCEL,
            stepConfirmationFocus(null, TileNavDirection.DOWN, hasBackupData = true, isDestructive = true)
        )
        assertEquals(
            ConfirmationFocusTarget.CANCEL,
            stepConfirmationFocus(null, TileNavDirection.UP, hasBackupData = true, isDestructive = true)
        )
        // Right/Left move strictly between CANCEL and CONFIRM; Up reaches BACKUP_DATA
        assertEquals(
            ConfirmationFocusTarget.CONFIRM,
            stepConfirmationFocus(ConfirmationFocusTarget.CANCEL, TileNavDirection.RIGHT, hasBackupData = true, isDestructive = true)
        )
        assertEquals(
            ConfirmationFocusTarget.CANCEL,
            stepConfirmationFocus(ConfirmationFocusTarget.CONFIRM, TileNavDirection.LEFT, hasBackupData = true, isDestructive = true)
        )
        assertEquals(
            ConfirmationFocusTarget.BACKUP_DATA,
            stepConfirmationFocus(ConfirmationFocusTarget.CANCEL, TileNavDirection.UP, hasBackupData = true, isDestructive = true)
        )
        assertEquals(
            ConfirmationFocusTarget.CANCEL,
            stepConfirmationFocus(ConfirmationFocusTarget.BACKUP_DATA, TileNavDirection.DOWN, hasBackupData = true, isDestructive = true)
        )
        // Non-destructive without Backup Data defaults to CONFIRM and Up stays put
        assertEquals(
            ConfirmationFocusTarget.CONFIRM,
            stepConfirmationFocus(null, TileNavDirection.DOWN, hasBackupData = false, isDestructive = false)
        )
        assertEquals(
            ConfirmationFocusTarget.CONFIRM,
            stepConfirmationFocus(ConfirmationFocusTarget.CONFIRM, TileNavDirection.UP, hasBackupData = false, isDestructive = false)
        )

        // Pick & Choose Wide: Available (left) <-> Selected (right)
        assertEquals(
            PickChooseFocus(PickChoosePane.AVAILABLE, 0),
            stepPickChooseFocus(null, TileNavDirection.DOWN, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseFocus(PickChoosePane.AVAILABLE, 1),
            stepPickChooseFocus(PickChooseFocus(PickChoosePane.AVAILABLE, 0), TileNavDirection.DOWN, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseFocus(PickChoosePane.SELECTED, 1),
            stepPickChooseFocus(PickChooseFocus(PickChoosePane.AVAILABLE, 3), TileNavDirection.RIGHT, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseFocus(PickChoosePane.AVAILABLE, 1),
            stepPickChooseFocus(PickChooseFocus(PickChoosePane.SELECTED, 1), TileNavDirection.LEFT, availableCount = 4, selectedCount = 2, isWide = true)
        )

        // Pick & Choose Compact: Selected (top) -> Available (bottom) via Down/Up
        assertEquals(
            PickChooseFocus(PickChoosePane.SELECTED, 0),
            stepPickChooseFocus(null, TileNavDirection.DOWN, availableCount = 3, selectedCount = 2, isWide = false)
        )
        assertEquals(
            PickChooseFocus(PickChoosePane.AVAILABLE, 0),
            stepPickChooseFocus(PickChooseFocus(PickChoosePane.SELECTED, 1), TileNavDirection.DOWN, availableCount = 3, selectedCount = 2, isWide = false)
        )
        assertEquals(
            PickChooseFocus(PickChoosePane.SELECTED, 1),
            stepPickChooseFocus(PickChooseFocus(PickChoosePane.AVAILABLE, 0), TileNavDirection.UP, availableCount = 3, selectedCount = 2, isWide = false)
        )

        // Pick & Choose full 3-tier nav: Name <-> Toolbar (Sort chips + Filter) <-> Card lists
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(1)),
            stepPickChooseNav(null, TileNavDirection.DOWN, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(2)),
            stepPickChooseNav(PickChooseFocusTarget.SortChip(1), TileNavDirection.RIGHT, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.FilterButton),
            stepPickChooseNav(PickChooseFocusTarget.SortChip(2), TileNavDirection.RIGHT, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0)),
            stepPickChooseNav(PickChooseFocusTarget.FilterButton, TileNavDirection.DOWN, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.FilterButton),
            stepPickChooseNav(PickChooseFocusTarget.CardItem(PickChoosePane.SELECTED, 0), TileNavDirection.UP, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.MoveTo(PickChooseFocusTarget.SortChip(1)),
            stepPickChooseNav(PickChooseFocusTarget.CardItem(PickChoosePane.AVAILABLE, 0), TileNavDirection.UP, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
        assertEquals(
            PickChooseNavResult.FocusNameField,
            stepPickChooseNav(PickChooseFocusTarget.SortChip(1), TileNavDirection.UP, sortChipCount = 3, activeSortIndex = 1, availableCount = 4, selectedCount = 2, isWide = true)
        )
    }

    @Test
    fun altHintKeyConfig_and_avoidPinnedHintAnchor_behaveAsConfigured() {
        val defaultCfg = net.ericclark.studiare.AltHintKeyConfig()
        assertTrue(defaultCfg.matches(androidx.compose.ui.input.key.Key.AltLeft))
        assertEquals(false, defaultCfg.matches(androidx.compose.ui.input.key.Key.AltRight))

        val bothCfg = net.ericclark.studiare.AltHintKeyConfig(useLeftAlt = true, useRightAlt = true)
        assertTrue(bothCfg.matches(androidx.compose.ui.input.key.Key.AltLeft))
        assertTrue(bothCfg.matches(androidx.compose.ui.input.key.Key.AltRight))

        val noneCfg = net.ericclark.studiare.AltHintKeyConfig(useLeftAlt = false, useRightAlt = false)
        assertEquals(false, noneCfg.matches(androidx.compose.ui.input.key.Key.AltLeft))
        assertEquals(false, noneCfg.matches(androidx.compose.ui.input.key.Key.AltRight))

        // Bottom-center arrow pill lifts overlapping centered badges above it while leaving side badges alone
        val arrowAnchor = net.ericclark.studiare.MeasuredHintBadge("↑ ↓ ← →", desiredX = 420f, y = 920f, width = 160f, height = 44f)
        val collidingCenter = net.ericclark.studiare.MeasuredHintBadge("↵", desiredX = 480f, y = 918f, width = 48f, height = 44f)
        val sideBadge = net.ericclark.studiare.MeasuredHintBadge("N", desiredX = 880f, y = 920f, width = 48f, height = 44f)

        val adjusted = net.ericclark.studiare.avoidPinnedHintAnchor(
            badges = listOf(collidingCenter, sideBadge),
            anchor = arrowAnchor,
            minY = 0f,
            minGap = 6f
        )
        assertTrue(
            "Expected colliding bottom-center badge to lift above arrow pill",
            adjusted[0].y + adjusted[0].height <= arrowAnchor.y - 6f + 0.5f
        )
        assertEquals(920f, adjusted[1].y, 0.01f)
    }

    @Test
    fun stepSimpleGridIndex_and_stepUnsavedChangesFocus_navigateAccurately() {
        // 5 cards in a 3-column grid: row 0 = [0, 1, 2], row 1 = [3, 4]
        assertEquals(0, stepSimpleGridIndex(null, TileNavDirection.DOWN, itemCount = 5, columns = 3))
        assertEquals(1, stepSimpleGridIndex(0, TileNavDirection.RIGHT, itemCount = 5, columns = 3))
        assertEquals(2, stepSimpleGridIndex(1, TileNavDirection.RIGHT, itemCount = 5, columns = 3))
        // Right at end of row stays at end of row
        assertEquals(2, stepSimpleGridIndex(2, TileNavDirection.RIGHT, itemCount = 5, columns = 3))
        // Down from col 2 on row 0 clamps to last card (index 4) on partial row 1
        assertEquals(4, stepSimpleGridIndex(2, TileNavDirection.DOWN, itemCount = 5, columns = 3))
        // Up from index 4 moves to col 1 row 0 (index 1)
        assertEquals(1, stepSimpleGridIndex(4, TileNavDirection.UP, itemCount = 5, columns = 3))
        // Left at col 0 stays at col 0
        assertEquals(3, stepSimpleGridIndex(3, TileNavDirection.LEFT, itemCount = 5, columns = 3))
        assertEquals(null, stepSimpleGridIndex(null, TileNavDirection.DOWN, itemCount = 0, columns = 3))

        // UnsavedChangesDialog safe default is SAVE, Left -> DISCARD, Right -> SAVE
        assertEquals(UnsavedChangesFocus.SAVE, stepUnsavedChangesFocus(null, TileNavDirection.DOWN))
        assertEquals(UnsavedChangesFocus.DISCARD, stepUnsavedChangesFocus(UnsavedChangesFocus.SAVE, TileNavDirection.LEFT))
        assertEquals(UnsavedChangesFocus.SAVE, stepUnsavedChangesFocus(UnsavedChangesFocus.DISCARD, TileNavDirection.RIGHT))

        // EditorModeTitleDropdown 2D switcher navigation
        assertEquals(
            EditorSwitcherFocus.SIMPLE_MODE,
            stepEditorSwitcherFocus(null, TileNavDirection.DOWN, isBulkEditor = false, alwaysOpenBulkEditor = false)
        )
        assertEquals(
            EditorSwitcherFocus.BULK_MODE,
            stepEditorSwitcherFocus(null, TileNavDirection.DOWN, isBulkEditor = true, alwaysOpenBulkEditor = false)
        )
        assertEquals(
            EditorSwitcherFocus.BULK_MODE,
            stepEditorSwitcherFocus(EditorSwitcherFocus.SIMPLE_MODE, TileNavDirection.DOWN, isBulkEditor = false, alwaysOpenBulkEditor = false)
        )
        assertEquals(
            EditorSwitcherFocus.DEFAULT_BULK,
            stepEditorSwitcherFocus(EditorSwitcherFocus.BULK_MODE, TileNavDirection.DOWN, isBulkEditor = false, alwaysOpenBulkEditor = true)
        )
        assertEquals(
            EditorSwitcherFocus.DEFAULT_SIMPLE,
            stepEditorSwitcherFocus(EditorSwitcherFocus.DEFAULT_BULK, TileNavDirection.LEFT, isBulkEditor = false, alwaysOpenBulkEditor = true)
        )
        assertEquals(
            EditorSwitcherFocus.DEFAULT_BULK,
            stepEditorSwitcherFocus(EditorSwitcherFocus.DEFAULT_SIMPLE, TileNavDirection.RIGHT, isBulkEditor = false, alwaysOpenBulkEditor = true)
        )
        assertEquals(
            EditorSwitcherFocus.BULK_MODE,
            stepEditorSwitcherFocus(EditorSwitcherFocus.DEFAULT_SIMPLE, TileNavDirection.UP, isBulkEditor = false, alwaysOpenBulkEditor = true)
        )
    }
}
