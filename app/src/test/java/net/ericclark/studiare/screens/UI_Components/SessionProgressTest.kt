package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.data.Card
import net.ericclark.studiare.data.CrosswordWord
import net.ericclark.studiare.data.Deck
import net.ericclark.studiare.data.DeckWithCards
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.data.StudyState
import net.ericclark.studiare.data.WordSearchWord
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionProgressTest {

    private fun sampleDeck(count: Int): DeckWithCards {
        val deck = Deck(id = "deck-1", name = "Test Deck")
        val cards = (1..count).map { i ->
            Card(id = "c$i", front = "Front $i", back = "Back $i")
        }
        return DeckWithCards(deck = deck, cards = cards)
    }

    @Test
    fun crossword_startsAtZeroAndUpdatesLiveWithCompletedWords() {
        val deck = sampleDeck(50)
        val words = (1..12).map { i ->
            CrosswordWord(id = "c$i", word = "WORD$i", clue = "Clue $i", startX = 0, startY = i, isAcross = true, number = i)
        }
        val initial = StudyState(
            sessionId = "s1",
            deckWithCards = deck,
            studyMode = SessionMode.CROSSWORD,
            isWeighted = false,
            shuffledCards = deck.cards,
            crosswordWords = words,
            completedWordIds = emptySet()
        )
        val initialProgress = computeSessionRingProgress(initial)
        assertEquals(12, initialProgress.totalCount)
        assertEquals(0, initialProgress.completedCount)
        assertEquals(12, initialProgress.remainingCount)

        val afterTwo = initial.copy(completedWordIds = setOf("c1", "c2"))
        val updatedProgress = computeSessionRingProgress(afterTwo)
        assertEquals(12, updatedProgress.totalCount)
        assertEquals(2, updatedProgress.completedCount)
        assertEquals(10, updatedProgress.remainingCount)
    }

    @Test
    fun wordSearch_startsAtZeroAndTracksFoundWords() {
        val deck = sampleDeck(20)
        val words = (1..8).map { i ->
            WordSearchWord(id = "c$i", word = "WORD$i", clue = "Clue $i", startX = 0, startY = i, endX = 4, endY = i)
        }
        val state = StudyState(
            sessionId = "s2",
            deckWithCards = deck,
            studyMode = SessionMode.WORD_SEARCH,
            isWeighted = false,
            shuffledCards = deck.cards,
            wordSearchWords = words,
            wordSearchFoundWordIds = setOf("c1", "c3", "c5")
        )
        val progress = computeSessionRingProgress(state)
        assertEquals(8, progress.totalCount)
        assertEquals(3, progress.completedCount)
        assertEquals(5, progress.remainingCount)
    }

    @Test
    fun memory_startsAtZeroAndTracksMatchedPairs() {
        val deck = sampleDeck(10)
        val state = StudyState(
            sessionId = "s3",
            deckWithCards = deck,
            studyMode = SessionMode.MEMORY,
            isWeighted = false,
            shuffledCards = deck.cards,
            successfullyMatchedPairs = listOf("c1", "c2", "c2")
        )
        val progress = computeSessionRingProgress(state)
        assertEquals(10, progress.totalCount)
        assertEquals(2, progress.completedCount)
        assertEquals(8, progress.remainingCount)
    }

    @Test
    fun matching_tracksPriorRoundsPlusCurrentRoundMatchesAndGradedCounts() {
        val deck = sampleDeck(10)
        val ungraded = StudyState(
            sessionId = "s4",
            deckWithCards = deck,
            studyMode = SessionMode.MATCHING,
            isWeighted = false,
            shuffledCards = deck.cards,
            currentCardIndex = 4,
            successfullyMatchedPairs = listOf("c5", "c6"),
            isGraded = false
        )
        val ungradedProgress = computeSessionRingProgress(ungraded)
        assertEquals(10, ungradedProgress.totalCount)
        assertEquals(6, ungradedProgress.completedCount)
        assertEquals(4, ungradedProgress.remainingCount)

        // Graded Matching mid-round with an incorrect guess before matching any pairs
        val gradedMidRound = ungraded.copy(
            currentCardIndex = 0,
            successfullyMatchedPairs = emptyList(),
            isGraded = true,
            firstTryCorrectCount = 0,
            incorrectCardIds = listOf("c1")
        )
        val gradedProgress = computeSessionRingProgress(gradedMidRound)
        assertEquals(10, gradedProgress.totalCount)
        assertEquals(0, gradedProgress.correctCount)
        assertEquals(1, gradedProgress.incorrectCount)
        assertEquals(0, gradedProgress.completedCount)
        assertEquals(9, gradedProgress.remainingCount)
    }

    @Test
    fun linearMode_preservesFurthestCardIndexBehavior() {
        val deck = sampleDeck(15)
        val state = StudyState(
            sessionId = "s5",
            deckWithCards = deck,
            studyMode = SessionMode.FLASHCARD,
            isWeighted = false,
            shuffledCards = deck.cards,
            furthestCardIndex = 3,
            isGraded = false
        )
        val progress = computeSessionRingProgress(state)
        assertEquals(15, progress.totalCount)
        assertEquals(4, progress.completedCount)
        assertEquals(11, progress.remainingCount)
    }
}
