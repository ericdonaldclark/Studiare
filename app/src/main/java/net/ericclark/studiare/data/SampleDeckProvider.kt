package net.ericclark.studiare.data

import android.content.Context
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText

/**
 * Builds a hand-authored, fixed-id "tutorial deck" — each card's front names a specific app
 * feature and its back explains it, with the card itself configured to demonstrate that feature
 * (a flag, rich text, a pin, a difficulty rating, etc.) rather than being generic study content.
 * Fixed ids mean tapping "Import Sample Deck" (Settings → About → Help) more than once updates
 * the same rows in place instead of duplicating them.
 *
 * Deliberately doesn't demonstrate tags: a card's `tags` field only stores raw name strings, with
 * no `TagDefinition` row of its own (the separate, user-created `tags` table that gives a tag its
 * color) - so a tag assigned here would show in Simple Editor's list (which falls back to a
 * generic gray for an unregistered name) but silently vanish everywhere that resolves tags against
 * that table instead (the per-card tag editor, the Bulk Editor), since both filter out any name
 * with no matching definition. Demonstrating tags properly would mean this provider also inserting
 * real `TagDefinition` rows via `TagDao`, which isn't worth doing just for the sample deck.
 */
object SampleDeckProvider {

    internal const val ROOT_DECK_ID = "sample-deck-showcase"
    private const val SET_ID = "sample-deck-showcase-idioms-set"

    /** Returns the decks (root + nested set) and their cards, ready to insert via [DeckDao]/[CardDao]. */
    fun buildDecksWithCards(context: Context): List<DeckWithCards> {
        val now = System.currentTimeMillis()
        val rootCards = buildRootCards(context, now)
        val setCards = buildSetCards(context, now)

        val rootDeck = Deck(
            id = ROOT_DECK_ID,
            name = getText(context, R.string.sample_deck_name),
            parentDeckId = null,
            createdAt = now, updatedAt = now,
            normalizationType = NormalizationType.UPPERCASE_FIRST_LETTER,
            deckSortMode = DeckSortMode.A_TO_Z,
            defaultPromptSide = CardSide.FRONT,
            isPinned = true,
            cardIds = rootCards.map { it.id },
            frontLanguage = "en",
            backLanguage = "en",
            description = getText(context, R.string.sample_deck_description),
            isPendingSync = true, isDeleted = false
        )

        val idiomsSet = Deck(
            id = SET_ID,
            name = getText(context, R.string.sample_set_name),
            parentDeckId = ROOT_DECK_ID,
            createdAt = now, updatedAt = now,
            deckSortMode = DeckSortMode.DATE_ADDED_OLD_TO_NEW,
            cardIds = setCards.map { it.id },
            frontLanguage = "en",
            backLanguage = "en",
            description = getText(context, R.string.sample_set_description),
            linkageSettings = LinkageSettings(
                syncCardAdditions = true, syncCardDeletions = false,
                linkCardData = false,
                linkFieldConfig = true, linkMetadata = false, linkScoring = false,
                linkNormalization = false
            ),
            isPendingSync = true, isDeleted = false
        )

        return listOf(
            DeckWithCards(rootDeck, rootCards),
            DeckWithCards(idiomsSet, setCards)
        )
    }

    private fun buildRootCards(context: Context, now: Long) = listOf(
            sampleCard("sample-card-intro", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_intro_front),
                getText(context, R.string.sample_card_intro_back)),

            sampleCard("sample-card-tags", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_tags_front),
                getText(context, R.string.sample_card_tags_back)),

            sampleCard("sample-card-flags", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_flags_front),
                getText(context, R.string.sample_card_flags_back),
                flag = CardFlag.BLUE),

            sampleCard("sample-card-richtext", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_richtext_front),
                getText(context, R.string.sample_card_richtext_back),
                frontRichText = getText(context, R.string.sample_card_richtext_front_html)),

            sampleCard("sample-card-notefield", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_notefield_front),
                getText(context, R.string.sample_card_notefield_back),
                frontNotes = listOf(NoteField(
                    name = getText(context, R.string.sample_card_notefield_name),
                    content = getText(context, R.string.sample_card_notefield_content),
                    type = MediaType.HTML
                ))),

            sampleCard("sample-card-pinned", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_pinned_front),
                getText(context, R.string.sample_card_pinned_back),
                isPinned = true),

            sampleCard("sample-card-known", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_known_front),
                getText(context, R.string.sample_card_known_back),
                isKnown = true),

            sampleCard("sample-card-difficulty", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_difficulty_front),
                getText(context, R.string.sample_card_difficulty_back),
                difficulty = DifficultySetting.FOUR),

            sampleCard("sample-card-language", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_language_front),
                getText(context, R.string.sample_card_language_back)),

            sampleCard("sample-card-sort", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_sort_front),
                getText(context, R.string.sample_card_sort_back)),

            sampleCard("sample-card-sets", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_sets_front),
                getText(context, R.string.sample_card_sets_back)),

            sampleCard("sample-card-presets", ROOT_DECK_ID, now,
                getText(context, R.string.sample_card_presets_front),
                getText(context, R.string.sample_card_presets_back))
    )

    private fun buildSetCards(context: Context, now: Long) = listOf(
            sampleCard("sample-card-linkage", SET_ID, now,
                getText(context, R.string.sample_card_linkage_front),
                getText(context, R.string.sample_card_linkage_back)),

            sampleCard("sample-card-idiom-example", SET_ID, now,
                getText(context, R.string.sample_card_idiom_front),
                getText(context, R.string.sample_card_idiom_back))
    )

    /** A few saved [SessionPreset]s pointed at the showcase deck, covering different modes/scheduling.
     * [numCards] is capped to the deck's actual card count (never a hardcoded guess) so a preset
     * can never resolve to zero cards and trip the "no cards due" empty-session guard. */
    fun buildSessionPresets(context: Context): List<SessionPreset> {
        val now = System.currentTimeMillis()
        val rootCardCount = buildRootCards(context, now).size
        return listOf(
            SessionPreset(
                id = "sample-preset-flashcard", deckId = ROOT_DECK_ID,
                name = getText(context, R.string.sample_preset_flashcard_name),
                sessionMode = SessionMode.FLASHCARD,
                isWeighted = true, numCards = 10,
                selectionMode = SelectionMode.ANY, sortMode = SortMode.RANDOM,
                schedulingMode = SchedulingMode.NORMAL,
                createdAt = now, updatedAt = now, isPendingSync = true
            ),
            SessionPreset(
                id = "sample-preset-fsrs", deckId = ROOT_DECK_ID,
                name = getText(context, R.string.sample_preset_fsrs_name),
                sessionMode = SessionMode.FLASHCARD,
                isGraded = true, numCards = rootCardCount,
                selectionMode = SelectionMode.ANY, sortMode = SortMode.CARD_ORDER,
                schedulingMode = SchedulingMode.FSRS,
                createdAt = now, updatedAt = now, isPendingSync = true
            ),
            SessionPreset(
                id = "sample-preset-matching", deckId = ROOT_DECK_ID,
                name = getText(context, R.string.sample_preset_matching_name),
                sessionMode = SessionMode.MATCHING,
                numCards = 6,
                selectionMode = SelectionMode.ANY, sortMode = SortMode.RANDOM,
                schedulingMode = SchedulingMode.NORMAL,
                createdAt = now, updatedAt = now, isPendingSync = true
            )
        )
    }

    private fun sampleCard(
        id: String, ownerDeckId: String, now: Long, front: String, back: String,
        tags: List<String> = emptyList(), difficulty: DifficultySetting = DifficultySetting.ONE,
        flag: CardFlag = CardFlag.NONE, isPinned: Boolean = false, isKnown: Boolean = false,
        frontRichText: String? = null, frontNotes: List<NoteField> = emptyList()
    ) = Card(
        id = id, ownerDeckId = ownerDeckId,
        front = front, back = back, frontRichText = frontRichText,
        frontNotes = frontNotes,
        difficulty = difficulty, isKnown = isKnown, tags = tags,
        createdAt = now, updatedAt = now,
        flag = flag, isPinned = isPinned,
        isPendingSync = true, isDeleted = false
    )
}
