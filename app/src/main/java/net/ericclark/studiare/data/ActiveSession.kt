package net.ericclark.studiare.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "sessions")
data class ActiveSession(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val deckId: String = "",
    val mode: SessionMode = SessionMode.FLASHCARD,
    // The category button (Learn/Practice/Quiz/Games/Guided) actually tapped to start this session -
    // recorded directly rather than derived, since an ungraded Flashcard session is otherwise
    // indistinguishable between Learn and Practice (see ActiveSession.displayCategory/
    // StudyState.currentCategory, which both just return this now instead of guessing).
    val startedCategory: StudyCategory = StudyCategory.PRACTICE,
    val isWeighted: Boolean = false,
    val difficulties: List<Int> = emptyList(),
    val totalCards: Int = 0,
    val shuffledCardIds: List<String> = emptyList(),
    val quizPromptSide: CardSide = CardSide.FRONT,
    /** Cached once-per-session result of [computeAutoByDeckSide], used to resolve [quizPromptSide] when it's [CardSide.AUTO_BY_DECK]. */
    val resolvedAutoByDeckSide: CardSide = CardSide.FRONT,
    val currentCardIndex: Int = 0,
    val furthestCardIndex: Int = 0,
    val wrongSelections: List<String> = emptyList(),
    val correctAnswerFound: Boolean = false,
    val showQuestion: Boolean = true,
    val isFlipped: Boolean = false,
    val firstTryCorrectCount: Int = 0,
    val hasAttempted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAccessed: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val hiddenFromRecents: Boolean = false,
    val name: String? = null,
    val schedulingMode: SchedulingMode = SchedulingMode.NORMAL,
    val numberOfAnswers: Int = ModeOptionDefaults.NUMBER_OF_ANSWERS,
    val showCorrectLetters: Boolean = ModeOptionDefaults.SHOW_CORRECT_LETTERS,
    val limitAnswerPool: Boolean = true,
    val cardOrder: SortMode = SortMode.RANDOM,

    // --- NEW: GENERATIVE FILTERS AND CONFIGURATION ---
    val selectionMode: SelectionMode = SelectionMode.ANY,
    val selectedTags: List<String> = emptyList(),
    val excludeKnown: Boolean = false,
    val sortDirection: Direction = Direction.ASC,
    val sortSide: CardSide = CardSide.FRONT,
    val alphabetStart: String = "A",
    val alphabetEnd: String = "Z",
    val filterSide: CardSide = CardSide.FRONT,
    val cardOrderStart: Int = 1,
    val cardOrderEnd: Int = 1,
    val timeValue: Int = 7,
    val timeUnit: TimeUnit = TimeUnit.DAYS,
    val filterType: FilterType = FilterType.EXCLUDE,
    val reviewCountThreshold: Int = 0,
    val reviewCountDirection: Direction = Direction.ASC,
    val scoreThreshold: Int = 0,
    val scoreDirection: Direction = Direction.ASC,
    // Audio mode options (other modes ignore these)
    val audioPlaybackSpeed: Float = ModeOptionDefaults.AUDIO_PLAYBACK_SPEED,
    val audioReplayCount: Int = ModeOptionDefaults.AUDIO_REPLAY_COUNT,
    val audioAutoAdvance: Boolean = ModeOptionDefaults.AUDIO_AUTO_ADVANCE,
    val audioAnswerDelaySeconds: Double = ModeOptionDefaults.AUDIO_ANSWER_DELAY_SECONDS,
    val audioNextCardDelaySeconds: Double = ModeOptionDefaults.AUDIO_NEXT_CARD_DELAY_SECONDS,
    val gridDensity: Int = ModeOptionDefaults.GRID_DENSITY,
    val freeformShowBothSides: Boolean = ModeOptionDefaults.FREEFORM_SHOW_BOTH_SIDES,
    val freeformSwipeNavigation: Int = ModeOptionDefaults.FREEFORM_SWIPE_NAVIGATION,
    val typingIgnoreFormatting: Boolean = ModeOptionDefaults.TYPING_IGNORE_FORMATTING,
    val typingDisableAutocorrect: Boolean = ModeOptionDefaults.TYPING_DISABLE_AUTOCORRECT,
    val typingShowLengthHint: Boolean = ModeOptionDefaults.TYPING_SHOW_LENGTH_HINT,
    val typedListenUseMultipleChoice: Boolean = ModeOptionDefaults.TYPED_LISTEN_USE_MULTIPLE_CHOICE,
    val hearMatchAutoPlayAllOptions: Boolean = ModeOptionDefaults.HEAR_MATCH_AUTO_PLAY_ALL_OPTIONS,
    val hideDifficultySelection: Boolean = ModeOptionDefaults.HIDE_DIFFICULTY_SELECTION,
    val continuousSession: Boolean = ModeOptionDefaults.CONTINUOUS_SESSION,
    val flashcardAutoFlipSeconds: Int = ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS,
    val flashcardAutoFlip: Boolean = ModeOptionDefaults.FLASHCARD_AUTO_FLIP,
    val flashcardDoubleTapToFlip: Boolean = ModeOptionDefaults.FLASHCARD_DOUBLE_TAP_TO_FLIP,
    val flashcardRandomizeFirstSide: Boolean = ModeOptionDefaults.FLASHCARD_RANDOMIZE_FIRST_SIDE,
    // Mode options (one migration, MIGRATION_19_20). Defaults match today's behaviour.
    val requireConfirmTap: Boolean = ModeOptionDefaults.REQUIRE_CONFIRM_TAP,
    val autoAdvance: Boolean = ModeOptionDefaults.AUTO_ADVANCE,
    val autoAdvanceDelaySeconds: Double = ModeOptionDefaults.AUTO_ADVANCE_DELAY_SECONDS,
    val autoListen: Boolean = ModeOptionDefaults.AUTO_LISTEN,
    val listenStartSound: Boolean = ModeOptionDefaults.LISTEN_START_SOUND,
    val listenCorrectSound: Boolean = ModeOptionDefaults.LISTEN_CORRECT_SOUND,
    val listenIncorrectSound: Boolean = ModeOptionDefaults.LISTEN_INCORRECT_SOUND,
    val speakingFrontSpeed: Float = ModeOptionDefaults.SPEAKING_FRONT_SPEED,
    val speakingBackSpeed: Float = ModeOptionDefaults.SPEAKING_BACK_SPEED,
    val listResetPosition: Boolean = ModeOptionDefaults.LIST_RESET_POSITION,
    val listDimWrongGuesses: Boolean = ModeOptionDefaults.LIST_DIM_WRONG_GUESSES,
    val listRemoveGuessed: Boolean = ModeOptionDefaults.LIST_REMOVE_GUESSED,
    val matchingHighlightStyle: String = ModeOptionDefaults.MATCHING_HIGHLIGHT_STYLE,
    val matchingWrongDelayMs: Int = ModeOptionDefaults.MATCHING_WRONG_DELAY_MS,
    val matchingCorrectHighlightMs: Int = ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS,
    val matchingShowCorrectDialog: Boolean = ModeOptionDefaults.MATCHING_SHOW_CORRECT_DIALOG,
    val anagramFirstLetterHint: Boolean = ModeOptionDefaults.ANAGRAM_FIRST_LETTER_HINT,
    val anagramUppercase: Boolean = ModeOptionDefaults.ANAGRAM_UPPERCASE,
    val anagramColorVowels: Boolean = ModeOptionDefaults.ANAGRAM_COLOR_VOWELS,
    val crosswordHighlightWord: Boolean = ModeOptionDefaults.CROSSWORD_HIGHLIGHT_WORD,
    val crosswordAutoAdvanceCell: Boolean = ModeOptionDefaults.CROSSWORD_AUTO_ADVANCE_CELL,
    val crosswordCompactClues: Boolean = ModeOptionDefaults.CROSSWORD_COMPACT_CLUES,
    val hangmanMaxMistakes: Int = ModeOptionDefaults.HANGMAN_MAX_MISTAKES,
    val hangmanHideVisual: Boolean = ModeOptionDefaults.HANGMAN_HIDE_VISUAL,
    val memoryGrayMatched: Boolean = ModeOptionDefaults.MEMORY_GRAY_MATCHED,
    val memoryPeekSeconds: Int = ModeOptionDefaults.MEMORY_PEEK_SECONDS,
    val memoryGridColumnsPortrait: Int = ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT,
    val memoryGridColumnsLandscape: Int = ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE,
    val memoryWrongPairMs: Int = ModeOptionDefaults.MEMORY_WRONG_PAIR_MS,
    val memoryCorrectPairMs: Int = ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS,
    val memorySubmitAnswer: Boolean = ModeOptionDefaults.MEMORY_SUBMIT_ANSWER,
    val wordSearchHideFound: Boolean = ModeOptionDefaults.WORD_SEARCH_HIDE_FOUND,
    val wordSearchHighlightColor: Int = ModeOptionDefaults.WORD_SEARCH_HIGHLIGHT_COLOR,
    // -------------------------------------------------

    val mcOptions: Map<String, List<String>> = emptyMap(),
    val pickerOptions: List<String> = emptyList(),
    val matchingCardIdsOnScreen: List<String> = emptyList(),
    val matchedPairs: List<String> = emptyList(),
    val incorrectCardIds: List<String> = emptyList(),
    val isGraded: Boolean = false,
    val allowMultipleGuesses: Boolean = true,
    val attemptedCardIds: List<String> = emptyList(),
    // memory data
    val maxMemoryTiles: Int = ModeOptionDefaults.MAX_MEMORY_TILES,
    val memorySelectedId1: String? = null,
    val memorySelectedSide1: CardSide? = null,
    val memorySelectedId2: String? = null,
    val memorySelectedSide2: CardSide? = null,
    // Crossword data
    val crosswordWords: List<CrosswordWord> = emptyList(),
    val crosswordUserInputs: Map<String, String> = emptyMap(),
    val crosswordGridWidth: Int = 0,
    val crosswordGridHeight: Int = 0,
    val showCorrectWords: Boolean = ModeOptionDefaults.SHOW_CORRECT_WORDS,
    val freeformLayoutVertical: Boolean = ModeOptionDefaults.FREEFORM_LAYOUT_VERTICAL,
    // Word Search data
    val wordSearchWords: List<WordSearchWord> = emptyList(),
    val wordSearchGrid: List<String> = emptyList(), // Store as list of strings (rows)
    val wordSearchGridWidth: Int = 0,
    val wordSearchGridHeight: Int = 0,
    val wordSearchFoundWordIds: Set<String> = emptySet(),

    // --- SYNC METADATA ---
    val isPendingSync: Boolean = true,
    val isDeleted: Boolean = false,

    // --- Time Tracking (local only, like furthestCardIndex - not mirrored to FirestoreActiveSession) ---
    val accumulatedTimeSeconds: Long = 0,
    val sessionResumedAt: Long = System.currentTimeMillis(),

    // --- Timed Sessions (local only, same as Time Tracking above) ---
    val timedSessionEnabled: Boolean = false,
    val timedSessionDurationSeconds: Int = 0,
    val timedSessionPauseOutsideSession: Boolean = false,
    val timedSessionDisplayUpdateSecondsUnder60: Int = 0,
    val timedSessionDisplayUpdateSecondsOver60: Int = 0,
    val endedByTimeout: Boolean = false,
    // The countdown's own pause-capable clock - same shape as accumulatedTimeSeconds/sessionResumedAt
    // above, but kept separate since whether *this* clock pauses is itself the
    // timedSessionPauseOutsideSession setting, independent of Time Tracking's own (always-pausing)
    // clock. When that setting is off, timedSessionResumedAt is set once at session start and never
    // touched again, so elapsed time naturally keeps counting in real time even while backgrounded.
    val timedSessionAccumulatedSeconds: Long = 0,
    val timedSessionResumedAt: Long = System.currentTimeMillis(),
    // Set by StudySessionManager.restartSession when "pause outside session" is off, since
    // timedSessionResumedAt alone can't tell "freshly restarted, never reopened since" apart from
    // "a perfectly normal dormant session whose real-time countdown is supposed to keep ticking
    // while closed" - both would otherwise look identical (a resumedAt timestamp sitting in the
    // past). Consumed (and cleared) by StudySessionManager.resumeStudySession, which forces a
    // fresh timedSessionResumedAt anchor exactly once when this is true, regardless of the pause
    // setting, instead of counting however long the session sat dormant after being restarted.
    val timedSessionNeedsFreshStart: Boolean = false
)