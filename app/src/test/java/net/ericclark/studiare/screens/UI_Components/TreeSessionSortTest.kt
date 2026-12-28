package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.CrosswordWord
import net.ericclark.studiare.data.Deck
import net.ericclark.studiare.data.DeckSortField
import net.ericclark.studiare.data.DeckSortMode
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.Direction
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.StudyCategory
import net.ericclark.studiare.data.TreeSessionSortMode
import net.ericclark.studiare.data.WordSearchWord
import net.ericclark.studiare.data.deckSortModeOf
import net.ericclark.studiare.data.toFieldAndDirection
import net.ericclark.studiare.screens.Screens.filterDecksInRootCollection
import org.junit.Assert.assertEquals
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
}
