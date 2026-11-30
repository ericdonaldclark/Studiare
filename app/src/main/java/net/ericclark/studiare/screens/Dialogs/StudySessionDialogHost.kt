package net.ericclark.studiare.screens.Dialogs

import net.ericclark.studiare.*
import net.ericclark.studiare.data.*

/** Route that shows the study screen for [mode]. */
fun studyRouteFor(mode: SessionMode): String = when (mode) {
    SessionMode.FLASHCARD -> "flashcardStudy"
    SessionMode.FREEFORM -> "freeformStudy"
    SessionMode.LIST -> "flashcardQuizStudy"
    SessionMode.MULTIPLE_CHOICE -> "mcStudy"
    SessionMode.MATCHING -> "matchingStudy"
    SessionMode.TYPING -> "typingStudy"
    SessionMode.TYPING_SCORED -> "typingScoredStudy"
    SessionMode.AUDIO -> "audioStudy"
    SessionMode.MEMORY -> "memoryStudy"
    SessionMode.HANGMAN -> "hangmanStudy"
    SessionMode.ANAGRAM -> "anagramStudy"
    SessionMode.CROSSWORD -> "crosswordStudy"
    SessionMode.WORD_SEARCH -> "wordSearchStudy"
    SessionMode.LISTEN_TYPE -> "typedListenStudy"
    SessionMode.SEE_SPEAK -> "spokenListenStudy"
    SessionMode.HEAR_MATCH -> "hearMatchStudy"
}

/**
 * What [CreateStudySessionDialog] (`CreateStudySessionDialog.kt`) needs to show itself for a given
 * deck/category - set on [FlashcardViewModel.pendingCreateSession] instead of navigating to a
 * route, so the screen the user was already on stays composed (and visibly dimmed) behind the
 * dialog, same as every other dialog in the app. [presetId] is non-null when arriving via a
 * [SessionPreset]'s settings-cog button, pre-populating the dialog from that preset. [restoredSettings]
 * is a different, much lighter-weight channel: non-null only when arriving via the Study
 * Completion screen's "New Session" button, it does NOT pre-populate anything - the dialog opens
 * exactly as if its caller had just tapped Study Hub's own "+ Create Session" (same
 * `lastStudyCategory`, no preset). It only makes the just-finished session's settings available to
 * the dialog's restored-settings banner, which offers to apply them on request instead of
 * silently.
 */
data class PendingCreateSession(
    val deck: DeckWithCards,
    val category: StudyCategory,
    val presetId: String? = null,
    val restoredSettings: SessionPreset? = null
)

/** Whether a session in [this] mode reads cards aloud with the per-language voices (the first-run prompt applies). */
internal fun SessionMode.usesVoices(): Boolean =
    this == SessionMode.AUDIO || this == SessionMode.LISTEN_TYPE || this == SessionMode.SEE_SPEAK || this == SessionMode.HEAR_MATCH

/**
 * The languages the voice prompt would still ask about: the deck languages that are neither downloaded nor
 * dismissed. Nothing is pending once the prompt was dismissed for all languages.
 */
internal fun pendingVoiceLanguagesFor(
    deckLanguages: List<String>,
    downloaded: Set<String>,
    dismissed: Set<String>,
    allDismissed: Boolean
): List<String> {
    if (allDismissed) return emptyList()
    return deckLanguages.filter { it !in downloaded && it !in dismissed }
}

