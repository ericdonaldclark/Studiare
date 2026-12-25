package net.ericclark.studiare.components

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.android.gms.tasks.Task
import com.opencsv.CSVReaderBuilder
import com.opencsv.CSVWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.coroutines.resume
import net.ericclark.studiare.data.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.StringReader
import java.io.StringWriter
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig
import net.ericclark.studiare.screens.Dialogs.MapperDestination

/**
 * Pure JSON builder for a list of decks — no instance state, so it's also called directly by
 * [net.ericclark.studiare.components.ScheduledBackupManager], which has no [ImportExportManager]
 * instance to construct (that class is wired to the ViewModel's Firestore/sync callbacks).
 */
fun buildDecksJson(
    decksToExport: List<DeckWithCards>,
    tags: List<TagDefinition> = emptyList(),
    templateSets: List<TemplateSet> = emptyList()
): String {
    val jsonArray = JSONArray()
    // Sort so parents come before sets (parentDeckId == null is false, so false comes first)
    decksToExport.sortedBy { it.deck.parentDeckId != null }.forEach { deckWithCards ->
        val deck = deckWithCards.deck
        val deckObject = JSONObject()

        // Explicitly call put on deckObject using deck properties
        deckObject.put("name", deck.name)
        deckObject.put("id", deck.id)
        deckObject.put("parentDeckId", deck.parentDeckId)
        deckObject.put("createdAt", deck.createdAt)
        deckObject.put("updatedAt", deck.updatedAt)
        deckObject.put("averageQuizScore", deck.averageQuizScore)
        deckObject.put("normalizationType", deck.normalizationType.value)
        deckObject.put("sortType", deck.deckSortMode.value)
        deckObject.put("defaultPromptSide", deck.defaultPromptSide.name)
        deckObject.put("isPinned", deck.isPinned)
        deckObject.put("frontLanguage", deck.frontLanguage)
        deckObject.put("backLanguage", deck.backLanguage)
        // NEW FIELDS
        deckObject.put("description", deck.description)
        deckObject.put("dailyNewCardLimit", deck.dailyNewCardLimit)
        deckObject.put("dailyReviewLimit", deck.dailyReviewLimit)

        val linkageObject = JSONObject()
        linkageObject.put("syncCardAdditions", deck.linkageSettings.syncCardAdditions)
        linkageObject.put("syncCardDeletions", deck.linkageSettings.syncCardDeletions)
        linkageObject.put("linkCardData", deck.linkageSettings.linkCardData)
        linkageObject.put("linkFieldConfig", deck.linkageSettings.linkFieldConfig)
        linkageObject.put("linkMetadata", deck.linkageSettings.linkMetadata)
        linkageObject.put("linkScoring", deck.linkageSettings.linkScoring)
        linkageObject.put("linkNormalization", deck.linkageSettings.linkNormalization)
        deckObject.put("linkageSettings", linkageObject)

        val textCorrectionsObject = JSONObject()
        textCorrectionsObject.put("trimWhitespace", deck.textCorrections.trimWhitespace)
        textCorrectionsObject.put("collapseConsecutiveSpaces", deck.textCorrections.collapseConsecutiveSpaces)
        textCorrectionsObject.put("addSpaceAfterPunctuation", deck.textCorrections.addSpaceAfterPunctuation)
        textCorrectionsObject.put("removeSpaceBeforePunctuation", deck.textCorrections.removeSpaceBeforePunctuation)
        textCorrectionsObject.put("removeDuplicateConsecutiveWords", deck.textCorrections.removeDuplicateConsecutiveWords)
        deckObject.put("textCorrections", textCorrectionsObject)

        val gson = Gson()
        if (deck.frontNoteTemplates.isNotEmpty()) deckObject.put("frontNoteTemplates", JSONArray(gson.toJson(deck.frontNoteTemplates)))
        if (deck.backNoteTemplates.isNotEmpty()) deckObject.put("backNoteTemplates", JSONArray(gson.toJson(deck.backNoteTemplates)))

        val cardsArray = JSONArray()
        deckWithCards.cards.forEach { card ->
            val cardObject = JSONObject()
            cardObject.put("id", card.id)
            cardObject.put("front", card.front)
            card.frontRichText?.let { cardObject.put("frontRichText", it) }
            cardObject.put("back", card.back)
            card.backRichText?.let { cardObject.put("backRichText", it) }

            // Serialize NoteField Lists
            if (card.frontNotes.isNotEmpty()) cardObject.put("frontNotes", JSONArray(gson.toJson(card.frontNotes)))
            if (card.backNotes.isNotEmpty()) cardObject.put("backNotes", JSONArray(gson.toJson(card.backNotes)))
            cardObject.put("difficulty", card.difficulty)
            card.reviewedAt?.let { cardObject.put("reviewedAt", it) }
            cardObject.put("isKnown", card.isKnown)
            cardObject.put("tags", JSONArray(card.tags))
            // NEW FIELDS
            cardObject.put("createdAt", card.createdAt)
            cardObject.put("updatedAt", card.updatedAt)
            cardObject.put("isSuspended", card.isSuspended)
            cardObject.put("flag", card.flag)

            if (card.reviewLogs.isNotEmpty()) cardObject.put("reviewLogs", JSONArray(gson.toJson(card.reviewLogs)))
            card.absoluteDueDate?.let { cardObject.put("absoluteDueDate", it) }

            cardsArray.put(cardObject)
        }
        deckObject.put("cards", cardsArray)

        jsonArray.put(deckObject)
    }

    // Wrapped in a root object (rather than exporting `jsonArray` directly) so the tag registry
    // and reusable template sets — neither of which is deck-scoped — can ride along in the same
    // file. Older exports (and anything still reading `jsonString` as a bare array) stay readable:
    // import detects the root shape (`[` vs `{`) and treats a bare array as "decks only".
    val root = JSONObject()
    root.put("decks", jsonArray)
    if (tags.isNotEmpty()) {
        val tagsArray = JSONArray()
        tags.forEach { tag ->
            val tagObject = JSONObject()
            tagObject.put("id", tag.id)
            tagObject.put("name", tag.name)
            tagObject.put("color", tag.color)
            tagObject.put("createdAt", tag.createdAt)
            tagsArray.put(tagObject)
        }
        root.put("tags", tagsArray)
    }
    if (templateSets.isNotEmpty()) {
        val gson = Gson()
        val templateSetsArray = JSONArray()
        templateSets.forEach { templateSet ->
            val templateObject = JSONObject()
            templateObject.put("id", templateSet.id)
            templateObject.put("name", templateSet.name)
            templateObject.put("frontFields", JSONArray(gson.toJson(templateSet.frontFields)))
            templateObject.put("backFields", JSONArray(gson.toJson(templateSet.backFields)))
            templateObject.put("createdAt", templateSet.createdAt)
            templateSetsArray.put(templateObject)
        }
        root.put("templateSets", templateSetsArray)
    }
    return root.toString(2)
}

/** Pure CSV builder, promoted alongside [buildDecksJson] for the same reason — callable without an [ImportExportManager] instance. */
fun buildDecksCsv(
    decksToExport: List<DeckWithCards>,
    tags: List<TagDefinition> = emptyList(),
    templateSets: List<TemplateSet> = emptyList()
): String {
    val stringWriter = StringWriter()
    val csvWriter = CSVWriter(stringWriter)
    val gson = Gson()
    // Header
    csvWriter.writeNext(arrayOf(
        "deckId", "deckName", "parentDeckId", "isPinned",
        "cardId", "front", "back", "frontNotes", "backNotes",
        "difficulty", "reviewedAt", "isKnown", "frontLanguage", "backLanguage", "tags",
        "createdAt", "updatedAt", "defaultSortOrder", "isSuspended", "flag",
        "frontRichText", "backRichText", "linkageSettings" // Added to end for backwards compatibility
    ))
    decksToExport.forEach { deckWithCards ->
        deckWithCards.cards.forEach { card ->
            csvWriter.writeNext(arrayOf(
                deckWithCards.deck.id, deckWithCards.deck.name, deckWithCards.deck.parentDeckId ?: "", deckWithCards.deck.isPinned.toString(),
                card.id, card.front, card.back,
                if (card.frontNotes.isNotEmpty()) gson.toJson(card.frontNotes) else "",
                if (card.backNotes.isNotEmpty()) gson.toJson(card.backNotes) else "",
                card.difficulty.toString(), card.reviewedAt?.toString() ?: "", card.isKnown.toString(),
                deckWithCards.deck.frontLanguage, deckWithCards.deck.backLanguage,
                card.tags.joinToString(";"),
                card.createdAt.toString(), card.updatedAt.toString(), card.isSuspended.toString(), card.flag.toString(),
                card.frontRichText ?: "", card.backRichText ?: "",
                gson.toJson(deckWithCards.deck.linkageSettings)
            ))
        }
    }

    // Tags and template sets aren't deck/card-shaped, so they ride as their own sentinel-marked
    // sections after the main table rather than extra columns — CSVReader doesn't require a
    // uniform column count per row, so importDecksFromCsv can split on the "__TAGS__"/
    // "__TEMPLATE_SETS__" marker rows and parse each section with its own small header.
    if (tags.isNotEmpty()) {
        csvWriter.writeNext(arrayOf("__TAGS__"))
        csvWriter.writeNext(arrayOf("id", "name", "color", "createdAt"))
        tags.forEach { tag ->
            csvWriter.writeNext(arrayOf(tag.id, tag.name, tag.color, tag.createdAt.toString()))
        }
    }
    if (templateSets.isNotEmpty()) {
        csvWriter.writeNext(arrayOf("__TEMPLATE_SETS__"))
        csvWriter.writeNext(arrayOf("id", "name", "frontFields", "backFields", "createdAt"))
        templateSets.forEach { templateSet ->
            csvWriter.writeNext(arrayOf(
                templateSet.id, templateSet.name,
                gson.toJson(templateSet.frontFields), gson.toJson(templateSet.backFields),
                templateSet.createdAt.toString()
            ))
        }
    }

    return stringWriter.toString()
}

/**
 * Strips review-history/timestamp fields from decks/cards before export — promoted from
 * `FlashcardViewModel.stripMetadata` (same name there removed in favor of this one) so
 * [net.ericclark.studiare.components.ScheduledBackupManager] can apply it without a ViewModel.
 */
fun stripMetadataForExport(decks: List<DeckWithCards>): List<DeckWithCards> {
    return decks.map { dwc ->
        val strippedDeck = dwc.deck.copy(
            createdAt = 0L,
            updatedAt = 0L,
            averageQuizScore = null
        )
        val strippedCards = dwc.cards.map { card ->
            card.copy(
                createdAt = 0L,
                updatedAt = 0L,
                reviewedAt = null,
                reviewedCount = 0,
                gradedAttempts = emptyList(),
                incorrectAttempts = emptyList(),
                fsrsStability = null,
                fsrsDifficulty = null,
                fsrsElapsedDays = null,
                fsrsScheduledDays = null,
                fsrsState = FsrsState.NEW,
                fsrsLastReview = null,
                fsrsLapses = 0,
                isSuspended = false,
                flag = CardFlag.NONE,
                lastReviewDurationMs = 0L,
                reviewLogs = emptyList(),
                absoluteDueDate = null
            )
        }
        DeckWithCards(strippedDeck, strippedCards)
    }
}

/**
 * Handles all logic related to importing and exporting Decks and Cards.
 * Acts as a delegate for the FlashcardViewModel.
 */
class ImportExportManager(
    private var db: FirebaseFirestore?,
    private val preferenceManager: net.ericclark.studiare.PreferenceManager,
    private val viewModelScope: CoroutineScope,
    private val userIdProvider: () -> String?,
    private val getLocalDecks: () -> List<Deck>,
    private val getLocalCards: () -> List<Card>,
    private val getLocalTags: () -> List<TagDefinition>,
    private val getLocalTemplateSets: () -> List<TemplateSet>,
    private val onProcessingChanged: (Boolean) -> Unit,
    private val onOverwriteConfirmationChanged: (ImportSelectionData?) -> Unit,
    private val getOverwriteConfirmation: () -> ImportSelectionData?,
    private val safeWrite: suspend (Task<*>) -> Unit,
    private val saveDeckToFirestore: (Deck) -> Unit,
    private val saveCardToFirestore: (Card) -> Unit,
    private val saveTagsLocally: (List<TagDefinition>) -> Unit,
    private val saveTemplateSetsLocally: (List<TemplateSet>) -> Unit,
    private val onError: (String) -> Unit = {},
    private val onImportCompleted: () -> Unit = {},
    /** Called when an Anki import's media-conflict detection pass finds at least one file that
     * would collide with one already in its destination deck folder. [resolve] must eventually
     * be invoked with the single resolution to apply to every conflicting file in this import —
     * the import is paused on a background coroutine until it is — or null if the user cancelled
     * (or backed out of) the dialog, which aborts the whole import. */
    private val onMediaConflictDetected: (conflictCount: Int, resolve: (MediaStorageUtils.ConflictResolution?) -> Unit) -> Unit =
        { _, resolve -> resolve(MediaStorageUtils.ConflictResolution.RENAME) }
) {
    private val TAG = "ImportExportManager"

    fun updateDb(newDb: FirebaseFirestore?) {
        this.db = newDb
    }

    fun getDecksAsString(decksToExport: List<DeckWithCards>, format: String): String {
        viewModelScope.launch { preferenceManager.updateLastExportTimestamp() }
        val tags = getLocalTags()
        val templateSets = getLocalTemplateSets()
        return if (format == "CSV") buildDecksCsv(decksToExport, tags, templateSets) else buildDecksJson(decksToExport, tags, templateSets)
    }

    fun importDecksFromString(content: String, mimeType: String?) {
        viewModelScope.launch { preferenceManager.updateLastImportTimestamp() }
        onProcessingChanged(true) // Start loading immediately
        val trimmedContent = content.trim()
        Log.d(TAG, "Starting import, content length: ${trimmedContent.length}, type: $mimeType")

        if (trimmedContent.startsWith("[") || trimmedContent.startsWith("{")) {
            parseAndCheckForJsonOverwrite(trimmedContent)
        } else {
            importDecksFromCsv(trimmedContent)
        }
    }

    private fun parseJsonNotes(jsonArrayOpt: JSONArray?, stringOpt: String?): List<NoteField> {
        val gson = Gson()
        if (jsonArrayOpt != null) {
            val type = object : TypeToken<List<NoteField>>() {}.type
            return gson.fromJson(jsonArrayOpt.toString(), type) ?: emptyList()
        } else if (!stringOpt.isNullOrBlank()) {
            return listOf(NoteField(name = "Note", content = stringOpt, type = MediaType.PLAIN_TEXT))
        }
        return emptyList()
    }

    private fun parseAndCheckForJsonOverwrite(jsonString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            parseAndApplyJson(jsonString)
        }
    }

    /** The actual body of [parseAndCheckForJsonOverwrite], split out so [importFromStudiareArchive]
     * can suspend directly on it (within its own IO coroutine, after rewriting media paths back to
     * real `content://` URIs) instead of racing a fire-and-forget launch — [onProcessingChanged]'s
     * false/handoff bookkeeping below is unchanged either way. */
    private suspend fun parseAndApplyJson(jsonString: String) {
            var handedOffToDialog = false
            try {
                val allParsedCards = mutableMapOf<String, Card>()
                val parsedDecks = mutableListOf<ParsedDeck>()
                val parsedDeckIds = mutableListOf<String>()

                // A bare `[...]` is a legacy decks-only export; a `{...}` root wraps "decks"
                // alongside the orthogonal "tags"/"templateSets" sections (see buildDecksJson) —
                // neither is deck-scoped, so they're applied immediately rather than waiting on
                // the per-deck overwrite dialog below.
                val jsonArray: JSONArray
                if (jsonString.trim().startsWith("{")) {
                    val root = JSONObject(jsonString)
                    jsonArray = root.optJSONArray("decks") ?: JSONArray()

                    root.optJSONArray("tags")?.let { tagsArray ->
                        val parsedTags = (0 until tagsArray.length()).map { idx ->
                            val tagObject = tagsArray.getJSONObject(idx)
                            TagDefinition(
                                id = tagObject.optString("id", UUID.randomUUID().toString()),
                                name = tagObject.optString("name", ""),
                                color = tagObject.optString("color", "#0D47A1"),
                                createdAt = tagObject.optLong("createdAt", System.currentTimeMillis())
                            )
                        }
                        if (parsedTags.isNotEmpty()) saveTagsLocally(parsedTags)
                    }

                    root.optJSONArray("templateSets")?.let { templateSetsArray ->
                        val noteFieldListType = object : TypeToken<List<NoteField>>() {}.type
                        val parsedTemplateSets = (0 until templateSetsArray.length()).map { idx ->
                            val templateObject = templateSetsArray.getJSONObject(idx)
                            TemplateSet(
                                id = templateObject.optString("id", UUID.randomUUID().toString()),
                                name = templateObject.optString("name", ""),
                                frontFields = templateObject.optJSONArray("frontFields")?.let {
                                    Gson().fromJson<List<NoteField>>(it.toString(), noteFieldListType) ?: emptyList()
                                } ?: emptyList(),
                                backFields = templateObject.optJSONArray("backFields")?.let {
                                    Gson().fromJson<List<NoteField>>(it.toString(), noteFieldListType) ?: emptyList()
                                } ?: emptyList(),
                                createdAt = templateObject.optLong("createdAt", System.currentTimeMillis())
                            )
                        }
                        if (parsedTemplateSets.isNotEmpty()) saveTemplateSetsLocally(parsedTemplateSets)
                    }
                } else {
                    jsonArray = JSONArray(jsonString)
                }

                for (i in 0 until jsonArray.length()) {
                    yield()
                    val deckObject = jsonArray.getJSONObject(i)
                    val oldDeckId = deckObject.getString("id")
                    parsedDeckIds.add(oldDeckId)

                    val cardIdsForDeck = mutableListOf<String>()
                    if (deckObject.has("cardIds")) {
                        val ids = deckObject.getJSONArray("cardIds")
                        for(j in 0 until ids.length()) cardIdsForDeck.add(ids.getString(j))
                    } else if (deckObject.has("cards")) {
                        val cardsArray = deckObject.getJSONArray("cards")
                        for (j in 0 until cardsArray.length()) {
                            val co = cardsArray.getJSONObject(j)
                            val cid = co.optString("id", UUID.randomUUID().toString())
                            cardIdsForDeck.add(cid)

                            val tagsList = mutableListOf<String>()
                            val tagsArray = co.optJSONArray("tags")
                            if (tagsArray != null) {
                                for (k in 0 until tagsArray.length()) {
                                    tagsList.add(tagsArray.getString(k))
                                }
                            }

                            if (!allParsedCards.containsKey(cid)) {
                                val frontNotesArray = co.optJSONArray("frontNotes")
                                val frontNotesStr = if (frontNotesArray == null) co.optString("frontNotes", "") else null
                                val parsedFrontNotes = parseJsonNotes(frontNotesArray, frontNotesStr)

                                val backNotesArray = co.optJSONArray("backNotes")
                                val backNotesStr = if (backNotesArray == null) co.optString("backNotes", "") else null
                                val parsedBackNotes = parseJsonNotes(backNotesArray, backNotesStr)

                                val reviewLogsArray = co.optJSONArray("reviewLogs")
                                val parsedLogs = if (reviewLogsArray != null) {
                                    val type = object : TypeToken<List<ReviewLog>>() {}.type
                                    Gson().fromJson<List<ReviewLog>>(reviewLogsArray.toString(), type) ?: emptyList()
                                } else emptyList()

                                allParsedCards[cid] =
                                    Card(
                                        id = cid,
                                        front = co.optString("front", ""),
                                        frontRichText = co.optString("frontRichText", "").takeIf { it.isNotBlank() },
                                        back = co.optString("back", ""),
                                        backRichText = co.optString("backRichText", "").takeIf { it.isNotBlank() },
                                        frontNotes = parsedFrontNotes,
                                        backNotes = parsedBackNotes,
                                        difficulty = DifficultySetting.fromInt(co.optInt("difficulty", 1)),
                                        reviewedAt = co.optLong("reviewedAt", 0L).takeIf { it > 0 },
                                        isKnown = co.optBoolean("isKnown", false),
                                        tags = tagsList,
                                        // PARSE NEW FIELDS
                                        createdAt = co.optLong("createdAt", System.currentTimeMillis()),
                                        updatedAt = co.optLong("updatedAt", System.currentTimeMillis()),
                                        isSuspended = co.optBoolean("isSuspended", false),
                                        flag = CardFlag.fromInt(co.optInt("flag", 0)),
                                        reviewLogs = parsedLogs,
                                        absoluteDueDate = co.optLong("absoluteDueDate", 0L).takeIf { it > 0 }
                                    )
                            }
                        }
                    }

                    val frontTemplatesArray = deckObject.optJSONArray("frontNoteTemplates")
                    val parsedFrontTemplates = if (frontTemplatesArray != null) Gson().fromJson<List<NoteField>>(frontTemplatesArray.toString(), object : TypeToken<List<NoteField>>() {}.type) ?: emptyList() else emptyList()

                    val backTemplatesArray = deckObject.optJSONArray("backNoteTemplates")
                    val parsedBackTemplates = if (backTemplatesArray != null) Gson().fromJson<List<NoteField>>(backTemplatesArray.toString(), object : TypeToken<List<NoteField>>() {}.type) ?: emptyList() else emptyList()

                    // ADDED: Parsing languages with defaults
                    val deck = Deck(
                        id = oldDeckId,
                        name = deckObject.optString("name", "Unnamed Deck"),
                        parentDeckId = deckObject.optString("parentDeckId", "")
                            .takeIf { it.isNotEmpty() },
                        frontNoteTemplates = parsedFrontTemplates,
                        backNoteTemplates = parsedBackTemplates,
                        createdAt = deckObject.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = deckObject.optLong("updatedAt", System.currentTimeMillis()),
                        averageQuizScore = deckObject.optDouble("averageQuizScore", -1.0).toFloat()
                            .takeIf { it != -1.0f },
                        normalizationType = NormalizationType.fromInt(deckObject.optInt("normalizationType", 0)),
                        deckSortMode = DeckSortMode.fromInt(deckObject.optInt("sortType", 0)),
                        defaultPromptSide = deckObject.optString("defaultPromptSide", "AUTO_BY_DECK").toCardSide(),
                        isPinned = deckObject.optBoolean("isPinned", deckObject.optBoolean("isStarred", false)),
                        cardIds = cardIdsForDeck,
                        frontLanguage = deckObject.optString("frontLanguage", Locale.getDefault().language),
                        backLanguage = deckObject.optString("backLanguage", Locale.getDefault().language),
                        // PARSE NEW FIELDS
                        description = deckObject.optString("description", ""),
                        dailyNewCardLimit = deckObject.optInt("dailyNewCardLimit", 20),
                        dailyReviewLimit = deckObject.optInt("dailyReviewLimit", 200),
                        linkageSettings = deckObject.optJSONObject("linkageSettings")?.let { linkageObj ->
                            LinkageSettings(
                                syncCardAdditions = linkageObj.optBoolean("syncCardAdditions", true),
                                syncCardDeletions = linkageObj.optBoolean("syncCardDeletions", false),
                                linkCardData = linkageObj.optBoolean("linkCardData", true),
                                linkFieldConfig = linkageObj.optBoolean("linkFieldConfig", true),
                                linkMetadata = linkageObj.optBoolean("linkMetadata", true),
                                linkScoring = linkageObj.optBoolean("linkScoring", true),
                                linkNormalization = linkageObj.optBoolean("linkNormalization", true)
                            )
                        } ?: LinkageSettings(),
                        textCorrections = deckObject.optJSONObject("textCorrections")?.let { correctionsObj ->
                            TextCorrectionSettings(
                                trimWhitespace = correctionsObj.optBoolean("trimWhitespace", true),
                                collapseConsecutiveSpaces = correctionsObj.optBoolean("collapseConsecutiveSpaces", true),
                                addSpaceAfterPunctuation = correctionsObj.optBoolean("addSpaceAfterPunctuation", true),
                                removeSpaceBeforePunctuation = correctionsObj.optBoolean("removeSpaceBeforePunctuation", true),
                                removeDuplicateConsecutiveWords = correctionsObj.optBoolean("removeDuplicateConsecutiveWords", true)
                            )
                        } ?: TextCorrectionSettings()
                    )
                    parsedDecks.add(
                        ParsedDeck(
                            deck,
                            cardIdsForDeck,
                            oldDeckId
                        )
                    )
                }

                val existingDecksInDb = getLocalDecks().filter { it.id in parsedDeckIds }
                if (parsedDecks.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        onOverwriteConfirmationChanged(
                            ImportSelectionData(
                                parsedDecks,
                                existingDecksInDb.map { it.id }.toSet(),
                                allParsedCards
                            )
                        )
                        onProcessingChanged(false)
                        handedOffToDialog = true
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "JSON Parse failed", e)
                withContext(Dispatchers.Main) { onError(e.stackTraceToString()) }
            } finally {
                if (!handedOffToDialog) withContext(Dispatchers.Main) { onProcessingChanged(false) }
            }
    }

    fun cancelImport() {
        onOverwriteConfirmationChanged(null)
    }

    fun proceedWithImport(selectedIdsToImport: Set<String>, selectedIdsToOverwrite: Set<String>) {
        val confirmationData = getOverwriteConfirmation() ?: return
        onOverwriteConfirmationChanged(null)
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) { onProcessingChanged(true) } // Resume processing
            try {
                Log.d(TAG, "Processing overwrite import")
                val existingDecksMap = getLocalDecks().associateBy { it.id }
                val existingCardsMap = getLocalCards().associateBy { it.id }

                val chosenDecks = confirmationData.parsedDecks.filter { it.oldDeckId in selectedIdsToImport }

                // 1. Overwrites
                val overwrites = chosenDecks.filter { it.oldDeckId in selectedIdsToOverwrite }
                overwrites.forEach { parsed ->
                    yield()
                    val imported = parsed.deck
                    val existing = existingDecksMap[imported.id]!!
                    val mergedCardIds = (existing.cardIds + imported.cardIds).distinct()
                    val finalDeck = imported.copy(
                        createdAt = existing.createdAt,
                        updatedAt = max(existing.updatedAt, imported.updatedAt),
                        cardIds = mergedCardIds
                    )

                    saveDeckToFirestore(finalDeck)

                    parsed.cardIds.mapNotNull { confirmationData.allParsedCards[it] }.forEach { importedCard ->
                        val exCard = existingCardsMap[importedCard.id]
                        val finalCard = if(exCard != null) importedCard.copy(reviewedAt = max(exCard.reviewedAt ?: 0L, importedCard.reviewedAt ?: 0L).takeIf { it > 0L }) else importedCard
                        saveCardToFirestore(finalCard)
                    }
                }

                // 2 & 3. New Decks
                val others = chosenDecks.filter { it.oldDeckId !in selectedIdsToOverwrite }
                if (others.isNotEmpty()) {
                    val remapping = mutableMapOf<String, String>()
                    others.forEach { if(existingDecksMap.containsKey(it.oldDeckId)) remapping[it.oldDeckId] = UUID.randomUUID().toString() }
                    importParsedData(others, confirmationData.allParsedCards, remapping)
                }
                Log.d(TAG, "Overwrite import complete")
                if (chosenDecks.isNotEmpty()) {
                    withContext(Dispatchers.Main) { onImportCompleted() }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Overwrite import failed", e)
                withContext(Dispatchers.Main) { onError(e.message ?: "Import failed") }
            } finally {
                withContext(Dispatchers.Main) { onProcessingChanged(false) }
            }
        }
    }

    private suspend fun importParsedData(parsedDecks: List<ParsedDeck>, allParsedCards: Map<String, Card>, oldToNewIdMap: Map<String, String>) {
        val isRemapping = oldToNewIdMap.isNotEmpty()

        Log.d(TAG, "Importing parsed data. Decks: ${parsedDecks.size}, Cards: ${allParsedCards.size}")

        val cardIds = parsedDecks.flatMap { it.cardIds }.toSet()
        val cardIdRemap = if(isRemapping) cardIds.associateWith { UUID.randomUUID().toString() } else emptyMap()

        val cardsToSave = cardIds.mapNotNull { allParsedCards[it] }.map { card ->
            if(isRemapping) card.copy(id = cardIdRemap[card.id]!!) else card
        }

        // Save cards to Room via callback
        cardsToSave.forEach { saveCardToFirestore(it) }

        val finalizedDecks = parsedDecks.map { parsed ->
            val finalId = if(isRemapping) oldToNewIdMap[parsed.oldDeckId] ?: parsed.oldDeckId else parsed.oldDeckId
            val finalParent = if(isRemapping && parsed.deck.parentDeckId != null) oldToNewIdMap[parsed.deck.parentDeckId] ?: parsed.deck.parentDeckId else parsed.deck.parentDeckId
            val finalCardIds = if(isRemapping) parsed.cardIds.map { cardIdRemap[it]!! } else parsed.cardIds

            parsed.deck.copy(id = finalId, parentDeckId = finalParent, cardIds = finalCardIds)
        }

        val decksToSaveMap = finalizedDecks.associateBy { it.id }.toMutableMap()
        val existingDecksMap = getLocalDecks().associateBy { it.id }
        val extraParentsToUpdate = mutableMapOf<String, Deck>()

        finalizedDecks.forEach { deck ->
            if (deck.parentDeckId != null) {
                val parentId = deck.parentDeckId
                if (decksToSaveMap.containsKey(parentId)) {
                    val parent = decksToSaveMap[parentId]!!
                    val mergedIds = (parent.cardIds + deck.cardIds).distinct()
                    decksToSaveMap[parentId] = parent.copy(cardIds = mergedIds)
                }
                else if (existingDecksMap.containsKey(parentId)) {
                    val parent = extraParentsToUpdate[parentId] ?: existingDecksMap[parentId]!!
                    val mergedIds = (parent.cardIds + deck.cardIds).distinct()
                    extraParentsToUpdate[parentId] = parent.copy(cardIds = mergedIds)
                }
            }
        }

        // Save decks to Room via callback
        val allDecksToSave = decksToSaveMap.values + extraParentsToUpdate.values
        allDecksToSave.forEach { saveDeckToFirestore(it) }

        Log.d(TAG, "Import parsed data complete")
    }

    private fun parseCsvNotes(value: String): List<NoteField> {
        if (value.isBlank()) return emptyList()
        return try {
            if (value.trim().startsWith("[")) {
                Gson().fromJson(value, object : TypeToken<List<NoteField>>() {}.type) ?: emptyList()
            } else {
                listOf(NoteField(name = "Note", content = value, type = MediaType.PLAIN_TEXT))
            }
        } catch (e: Exception) {
            listOf(NoteField(name = "Note", content = value, type = MediaType.PLAIN_TEXT))
        }
    }

    private fun importDecksFromCsv(csvString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            var handedOffToDialog = false
            try {
                val reader = CSVReaderBuilder(StringReader(csvString)).withSkipLines(1).build()
                val allRecords = reader.readAll()
                if (allRecords.isEmpty()) return@launch

                // Tags/template sets ride as sentinel-marked sections after the main card table
                // (see buildDecksCsv) — split them off before the per-card loop below, which
                // indexes fixed column positions and would throw on these rows' shorter arrays.
                val tagsSentinelIdx = allRecords.indexOfFirst { it.size == 1 && it[0] == "__TAGS__" }
                val templateSetsSentinelIdx = allRecords.indexOfFirst { it.size == 1 && it[0] == "__TEMPLATE_SETS__" }
                val sentinelIndices = listOf(tagsSentinelIdx, templateSetsSentinelIdx).filter { it >= 0 }
                val records = if (sentinelIndices.isEmpty()) allRecords else allRecords.subList(0, sentinelIndices.min())

                if (tagsSentinelIdx >= 0) {
                    val sectionEnd = listOf(templateSetsSentinelIdx).filter { it > tagsSentinelIdx }.minOrNull() ?: allRecords.size
                    // +1 skips the sentinel row itself, +1 again skips that section's own header row.
                    val parsedTags = allRecords.subList(tagsSentinelIdx + 2, sectionEnd).mapNotNull { row ->
                        if (row.size < 4) return@mapNotNull null
                        TagDefinition(id = row[0], name = row[1], color = row[2], createdAt = row[3].toLongOrNull() ?: System.currentTimeMillis())
                    }
                    if (parsedTags.isNotEmpty()) saveTagsLocally(parsedTags)
                }
                if (templateSetsSentinelIdx >= 0) {
                    val noteFieldListType = object : TypeToken<List<NoteField>>() {}.type
                    val parsedTemplateSets = allRecords.subList(templateSetsSentinelIdx + 2, allRecords.size).mapNotNull { row ->
                        if (row.size < 5) return@mapNotNull null
                        TemplateSet(
                            id = row[0],
                            name = row[1],
                            frontFields = runCatching { Gson().fromJson<List<NoteField>>(row[2], noteFieldListType) }.getOrNull() ?: emptyList(),
                            backFields = runCatching { Gson().fromJson<List<NoteField>>(row[3], noteFieldListType) }.getOrNull() ?: emptyList(),
                            createdAt = row[4].toLongOrNull() ?: System.currentTimeMillis()
                        )
                    }
                    if (parsedTemplateSets.isNotEmpty()) saveTemplateSetsLocally(parsedTemplateSets)
                }

                val decksMap = mutableMapOf<String, Deck>()
                val cardsMap = mutableMapOf<String, Card>()
                records.forEach { row ->
                    yield()
                    val dId = row[0]; val dName = row[1]; val pId = row[2].takeIf { it.isNotBlank() }; val pinned = row[3].toBoolean()
                    val cId = row[4]; val front = row[5]; val back = row[6]
                    val diff = row[9].toIntOrNull() ?: 1; val isKnown = if(row.size > 11) row[11].toBoolean() else false

                    val frontLang = if(row.size > 12) row[12] else Locale.getDefault().language
                    val backLang = if(row.size > 13) row[13] else Locale.getDefault().language
                    val tags = if(row.size > 14) row[14].split(";").filter { it.isNotBlank() } else emptyList()

                    // Parse new fields if available
                    val createdAt = if(row.size > 15) row[15].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis()
                    val updatedAt = if(row.size > 16) row[16].toLongOrNull() ?: System.currentTimeMillis() else System.currentTimeMillis()
                    val defaultSortOrder = if(row.size > 17) row[17].toLongOrNull() ?: 0L else 0L
                    val isSuspended = if(row.size > 18) row[18].toBoolean() else false
                    val flag = if(row.size > 19) row[19].toIntOrNull() ?: 0 else 0

                    val linkageJson = if (row.size > 22) row[22].takeIf { it.isNotBlank() } else null
                    val linkageSettings = if (linkageJson != null) {
                        try {
                            Gson().fromJson(linkageJson, LinkageSettings::class.java) ?: LinkageSettings()
                        } catch (e: Exception) { LinkageSettings() }
                    } else LinkageSettings()

                    val deck = decksMap.getOrPut(dId) {
                        Deck(
                            id = UUID.randomUUID().toString(),
                            name = dName,
                            parentDeckId = pId,
                            isPinned = pinned,
                            cardIds = emptyList(),
                            frontLanguage = frontLang,
                            backLanguage = backLang,
                            linkageSettings = linkageSettings
                        )
                    }

                    val frontRich = if (row.size > 20) row[20].takeIf { it.isNotBlank() } else null
                    val backRich = if (row.size > 21) row[21].takeIf { it.isNotBlank() } else null

                    val card = cardsMap.getOrPut(cId) {
                        Card(
                            id = UUID.randomUUID().toString(),
                            front = front,
                            frontRichText = frontRich,
                            back = back,
                            backRichText = backRich,
                            frontNotes = parseCsvNotes(row[7]),
                            backNotes = parseCsvNotes(row[8]),
                            difficulty = DifficultySetting.fromInt(diff),
                            isKnown = isKnown,
                            tags = tags,
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                            isSuspended = isSuspended,
                            flag = CardFlag.fromInt(flag)
                        )
                    }
                    decksMap[dId] = deck.copy(cardIds = deck.cardIds + card.id)
                }

                // Translate each deck's parentDeckId from the CSV's own (file-local) deck id to
                // the fresh id generated for that sibling above — an external parent (not present
                // in this file) keeps whatever id it already carries, which is treated as a real
                // existing local deck id by the shared importParsedData merge below.
                val finalDecksToSave = decksMap.values.map { deck -> if (deck.parentDeckId != null && decksMap.containsKey(deck.parentDeckId)) deck.copy(parentDeckId = decksMap[deck.parentDeckId]?.id) else deck }
                val parsedDecks = finalDecksToSave.map { deck -> ParsedDeck(deck, deck.cardIds, deck.id) }

                withContext(Dispatchers.Main) {
                    onOverwriteConfirmationChanged(ImportSelectionData(parsedDecks, emptySet(), cardsMap))
                    handedOffToDialog = true
                }
            } catch (e: Exception) {
                Log.e(TAG, "CSV Import failed", e)
                withContext(Dispatchers.Main) { onError(e.stackTraceToString()) }
            } finally {
                if (!handedOffToDialog) withContext(Dispatchers.Main) { onProcessingChanged(false) }
            }
        }
    }

    suspend fun analyzeAnkiPackage(context: Context, sourceUri: Uri): List<Pair<String, List<Pair<String, net.ericclark.studiare.data.MediaType>>>> {
        return withContext(Dispatchers.IO) {
            var stagingDir: File? = null
            var ankiDb: SQLiteDatabase? = null
            val resultDecks = mutableListOf<Pair<String, List<Pair<String, net.ericclark.studiare.data.MediaType>>>>()

            try {
                stagingDir = File(context.cacheDir, "anki_analyze_${UUID.randomUUID()}")
                if (!stagingDir.exists()) stagingDir.mkdirs()

                // Extract Databases
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    java.util.zip.ZipInputStream(input).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (entry.name.startsWith("collection.anki2")) {
                                File(stagingDir, entry.name).outputStream().use { zis.copyTo(it) }
                            }
                            entry = zis.nextEntry
                        }
                    }
                }

                // Decompress Zstd
                val anki21bFile = File(stagingDir, "collection.anki21b")
                val anki21File = File(stagingDir, "collection.anki21")
                val anki2File = File(stagingDir, "collection.anki2")
                val finalDbFile = File(stagingDir, "collection.db")

                if (anki21bFile.exists()) {
                    try {
                        anki21bFile.inputStream().use { fileIn ->
                            com.github.luben.zstd.ZstdInputStream(fileIn).use { zstdIn ->
                                finalDbFile.outputStream().use { fileOut -> zstdIn.copyTo(fileOut) }
                            }
                        }
                    } catch (e: Exception) { Log.e(TAG, "Failed to decompress", e) }
                } else if (anki21File.exists()) { anki21File.renameTo(finalDbFile) }
                else if (anki2File.exists()) { anki2File.renameTo(finalDbFile) }

                if (finalDbFile.exists()) {
                    // --- NEW: Fix Anki's custom 'unicase' collation which crashes Android SQLite ---
                    try {
                        val fixDb = SQLiteDatabase.openDatabase(finalDbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
                        fixDb.execSQL("PRAGMA writable_schema = 1")
                        fixDb.execSQL("UPDATE sqlite_master SET sql = replace(sql, 'COLLATE unicase', '') WHERE sql LIKE '%COLLATE unicase%'")
                        fixDb.execSQL("PRAGMA writable_schema = 0")
                        fixDb.close()
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not fix unicase collation in analyze", e)
                    }

                    ankiDb = SQLiteDatabase.openDatabase(finalDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                    val ankiDeckNames = extractAnkiDecks(ankiDb)

                    // 1. Identify which models belong to which decks
                    val deckToModels = mutableMapOf<String, MutableSet<Long>>()
                    val activeModelIds = mutableSetOf<Long>()
                    try {
                        ankiDb.rawQuery("SELECT c.did, n.mid FROM cards c JOIN notes n ON c.nid = n.id GROUP BY c.did, n.mid", null).use { cursor ->
                            while (cursor.moveToNext()) {
                                val did = cursor.getString(0)
                                val mid = cursor.getLong(1)
                                deckToModels.getOrPut(did) { mutableSetOf() }.add(mid)
                                activeModelIds.add(mid)
                            }
                        }
                    } catch (e: Exception) {}

                    // 2. Extract fields for models
                    val modelFieldMap = mutableMapOf<Long, List<String>>()
                    val fieldTypes = mutableMapOf<String, net.ericclark.studiare.data.MediaType>()

                    val extractedModelMap = extractAnkiFields(ankiDb)
                    extractedModelMap.forEach { (modelId, names) ->
                        if (activeModelIds.isEmpty() || activeModelIds.contains(modelId)) {
                            names.forEach { fieldName ->
                                if (!fieldTypes.containsKey(fieldName)) {
                                    fieldTypes[fieldName] = net.ericclark.studiare.data.MediaType.PLAIN_TEXT
                                }
                            }
                        }
                    }
                    modelFieldMap.putAll(extractedModelMap)

                    // 3. Scan notes to detect MediaType
                    val activeNotesQuery = """
                        SELECT n.mid, n.flds 
                        FROM notes n 
                        JOIN cards c ON n.id = c.nid 
                        GROUP BY n.id
                    """
                    ankiDb.rawQuery(activeNotesQuery, null).use { notesCursor ->
                        while (notesCursor.moveToNext()) {
                            val mid = notesCursor.getLong(0)
                            val fldsArray = notesCursor.getString(1).split("\u001F")
                            val fieldNamesForModel = modelFieldMap.getOrPut(mid) {
                                val generatedNames = fldsArray.indices.map { "Field ${it + 1}" }
                                generatedNames.forEach { if (!fieldTypes.containsKey(it)) fieldTypes[it] = net.ericclark.studiare.data.MediaType.PLAIN_TEXT }
                                generatedNames
                            }
                            for (i in 0 until minOf(fldsArray.size, fieldNamesForModel.size)) {
                                val fieldName = fieldNamesForModel[i]
                                val content = fldsArray[i].trim()
                                if (content.isEmpty()) continue
                                val currentType = fieldTypes[fieldName] ?: net.ericclark.studiare.data.MediaType.PLAIN_TEXT
                                val detectedType = parseNoteFieldContent(content).first

                                if (detectedType != net.ericclark.studiare.data.MediaType.PLAIN_TEXT) {
                                    if (detectedType == net.ericclark.studiare.data.MediaType.AUDIO || detectedType == net.ericclark.studiare.data.MediaType.IMAGE || detectedType == net.ericclark.studiare.data.MediaType.VIDEO) {
                                        fieldTypes[fieldName] = detectedType
                                    } else if ((detectedType == net.ericclark.studiare.data.MediaType.HTML || detectedType == net.ericclark.studiare.data.MediaType.WEB_LINK) && currentType == net.ericclark.studiare.data.MediaType.PLAIN_TEXT) {
                                        fieldTypes[fieldName] = detectedType
                                    }
                                }
                            }
                        }
                    }

                    // 4. Build the final per-deck list
                    for ((did, mids) in deckToModels) {
                        // FIX: Pass the raw name exactly as Anki has it (e.g. "Italiano::Conjugation")
                        val deckName = ankiDeckNames[did] ?: "Unknown Deck"
                        if (deckName.equals("Default", ignoreCase = true) && deckToModels.size > 1) continue

                        val fieldsForDeck = mutableSetOf<String>()
                        for (mid in mids) fieldsForDeck.addAll(modelFieldMap[mid] ?: emptyList())

                        if (fieldsForDeck.isNotEmpty()) {
                            val fieldTypePairs = fieldsForDeck.map { Pair(it, fieldTypes[it] ?: net.ericclark.studiare.data.MediaType.PLAIN_TEXT) }
                            resultDecks.add(Pair(deckName, fieldTypePairs))
                        }
                    }
                }
            } catch (e: Exception) { Log.e(TAG, "Failed to analyze Anki package", e) }
            finally { ankiDb?.close(); stagingDir?.deleteRecursively() }

            resultDecks
        }
    }

    suspend fun importFromAnkiPackage(
        context: Context,
        ankiPackageUri: Uri,
        fieldMappings: List<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>?
    ) {
        viewModelScope.launch { preferenceManager.updateLastImportTimestamp() }
        onProcessingChanged(true)

        withContext(Dispatchers.IO) {
            var stagingDir: File? = null
            var ankiDb: SQLiteDatabase? = null
            try {
                Log.d(TAG, "Starting Anki import from URI: $ankiPackageUri")

                stagingDir = File(context.cacheDir, "anki_staging_${UUID.randomUUID()}")
                if (!stagingDir.exists()) stagingDir.mkdirs()

                context.contentResolver.openInputStream(ankiPackageUri)?.use { input ->
                    java.util.zip.ZipInputStream(input).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (entry.name.contains("..")) {
                                entry = zis.nextEntry
                                continue
                            }
                            val outFile = File(stagingDir, entry.name)
                            outFile.parentFile?.mkdirs()
                            if (!entry.isDirectory) {
                                outFile.outputStream().use { zis.copyTo(it) }
                            }
                            entry = zis.nextEntry
                        }
                    }
                }

                val anki21bFile = File(stagingDir, "collection.anki21b")
                val anki21File = File(stagingDir, "collection.anki21")
                val anki2File = File(stagingDir, "collection.anki2")
                val finalDbFile = File(stagingDir, "collection.db")

                if (anki21bFile.exists()) {
                    anki21bFile.inputStream().use { fileIn ->
                        com.github.luben.zstd.ZstdInputStream(fileIn).use { zstdIn ->
                            finalDbFile.outputStream().use { fileOut -> zstdIn.copyTo(fileOut) }
                        }
                    }
                } else if (anki21File.exists()) {
                    anki21File.renameTo(finalDbFile)
                } else if (anki2File.exists()) {
                    anki2File.renameTo(finalDbFile)
                }

                if (!finalDbFile.exists()) throw Exception("Invalid Anki package: collection database not found.")

                // --- NEW: Fix Anki's custom 'unicase' collation which crashes Android SQLite ---
                try {
                    val fixDb = SQLiteDatabase.openDatabase(finalDbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
                    fixDb.execSQL("PRAGMA writable_schema = 1")
                    fixDb.execSQL("UPDATE sqlite_master SET sql = replace(sql, 'COLLATE unicase', '') WHERE sql LIKE '%COLLATE unicase%'")
                    fixDb.execSQL("PRAGMA writable_schema = 0")
                    fixDb.close()
                } catch (e: Exception) {
                    Log.w(TAG, "Could not fix unicase collation in import", e)
                }

                ankiDb = SQLiteDatabase.openDatabase(finalDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)

                val mediaFile = File(stagingDir, "media")
                val mediaMap = mutableMapOf<String, String>()
                if (mediaFile.exists()) {
                    try {
                        val fileContent = mediaFile.readText().trim()
                        if (fileContent.startsWith("{")) {
                            val mediaJson = org.json.JSONObject(fileContent)
                            mediaJson.keys().forEach { key -> mediaMap[key] = mediaJson.getString(key) }
                        }
                    } catch (e: Exception) { Log.w(TAG, "Failed to parse Anki media file", e) }
                }

                parseAnkiDatabase(context, ankiDb, mediaMap, stagingDir, fieldMappings)

            } catch (e: Exception) {
                Log.e(TAG, "Anki Import failed", e)
                withContext(Dispatchers.Main) { onError(e.message ?: "Anki import failed") }
            } finally {
                ankiDb?.close()
                stagingDir?.deleteRecursively()
                withContext(Dispatchers.Main) { onProcessingChanged(false) }
            }
        }
    }

    // --- REFACTORED: Data Class for Tracking Configs ---
    data class DeckTarget(val config: net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig, val originalAnkiName: String)

    // --- REFACTORED: 1. Main Orchestrator ---
    private suspend fun parseAnkiDatabase(
        context: Context,
        ankiDb: SQLiteDatabase,
        mediaMap: Map<String, String>,
        stagingDir: File,
        fieldMappings: List<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>?
    ) {
        Log.d(TAG, "--- STARTING PARSE ANKI DATABASE ---")
        val ankiDeckNames = extractAnkiDecks(ankiDb)
        val modelFieldMap = extractAnkiFields(ankiDb)
        val folderUriString = preferenceManager.mediaFolderUriFlow.first()

        val query = """
            SELECT c.id AS cardId, c.did AS deckId, n.flds AS fields, n.tags AS tags, n.mid AS modelId
            FROM cards c
            JOIN notes n ON c.nid = n.id
            GROUP BY n.id
        """

        // Media-conflict detection pass: finds every filename this import would write that
        // already exists in its destination deck folder, without copying anything yet, so the
        // user can be asked once — resolution applies to every conflict found, not asked per
        // file (a package can reference hundreds of media files).
        val conflictingFilenames = mutableSetOf<String>()
        if (MediaStorageUtils.hasPersistedFolderAccess(context, folderUriString)) {
            val detectCursor = ankiDb.rawQuery(query, null)
            val detectCache = mutableMapOf<String, String>()
            while (detectCursor.moveToNext()) {
                yield()
                buildCardsFromAnkiRow(
                    context, detectCursor, ankiDeckNames, modelFieldMap, fieldMappings,
                    mediaMap, stagingDir, detectCache, folderUriString,
                    conflictResolution = null, conflictsFound = conflictingFilenames
                )
            }
            detectCursor.close()
        }
        val mediaConflictResolution = if (conflictingFilenames.isEmpty()) {
            MediaStorageUtils.ConflictResolution.RENAME
        } else {
            // Null means the user cancelled (or backed out of) the conflict dialog entirely —
            // nothing has been written yet (the detection pass above only reads), so bailing out
            // here is a clean, complete cancel of this import.
            awaitMediaConflictResolution(conflictingFilenames.size) ?: run {
                Log.d(TAG, "Anki import cancelled by user at media conflict dialog")
                return
            }
        }

        val cursor = ankiDb.rawQuery(query, null)
        val allParsedCards = mutableMapOf<String, Card>()
        val parsedDecksMap = mutableMapOf<DeckTarget, MutableList<String>>()
        val resolvedMediaCache = mutableMapOf<String, String>()

        // Track Anki's ID to map the revlogs
        val ankiCidToUuid = mutableMapOf<Long, String>()

        while (cursor.moveToNext()) {
            yield()
            val ankiCid = cursor.getLong(cursor.getColumnIndexOrThrow("cardId"))
            val cardsWithTargets = buildCardsFromAnkiRow(
                context, cursor, ankiDeckNames, modelFieldMap, fieldMappings,
                mediaMap, stagingDir, resolvedMediaCache, folderUriString,
                conflictResolution = mediaConflictResolution, conflictsFound = null
            )

            cardsWithTargets.forEach { (target, card) ->
                parsedDecksMap.getOrPut(target) { mutableListOf() }.add(card.id)
                allParsedCards[card.id] = card
                ankiCidToUuid[ankiCid] = card.id
            }
        }
        cursor.close()

        // --- Parse Anki's Review Logs ---
        try {
            val revlogCursor = ankiDb.rawQuery("SELECT id, cid, ease, ivl, lastIvl, factor, time, type FROM revlog", null)
            while (revlogCursor.moveToNext()) {
                val timestamp = revlogCursor.getLong(0)
                val cid = revlogCursor.getLong(1)
                val ease = revlogCursor.getInt(2)
                val ivl = revlogCursor.getLong(3)
                val lastIvl = revlogCursor.getLong(4)
                val factor = revlogCursor.getDouble(5) // Anki stores as 2500 for 2.5
                val timeMs = revlogCursor.getLong(6)
                val type = revlogCursor.getInt(7)

                val uuid = ankiCidToUuid[cid]
                if (uuid != null && allParsedCards.containsKey(uuid)) {
                    val card = allParsedCards[uuid]!!
                    val log = ReviewLog(
                        id = timestamp, ease = ease, interval = ivl, lastInterval = lastIvl,
                        factor = factor / 1000.0, durationMs = timeMs, type = type
                    )
                    allParsedCards[uuid] = card.copy(reviewLogs = card.reviewLogs + log)
                }
            }
            revlogCursor.close()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse revlog, table might not exist in this Anki version", e)
        }

        Log.d(TAG, "Extracted ${allParsedCards.size} cards. Handing off to hierarchy builder.")
        val parsedDecks = buildDeckHierarchy(ankiDeckNames, parsedDecksMap)

        val existingDecksInDb = getLocalDecks().filter { dbDeck -> parsedDecks.any { it.oldDeckId == dbDeck.id } }
        if (parsedDecks.isNotEmpty()) {
            withContext(Dispatchers.Main) {
                onOverwriteConfirmationChanged(
                    ImportSelectionData(parsedDecks, existingDecksInDb.map { it.id }.toSet(), allParsedCards)
                )
            }
        }
    }

    /** Suspends until [onMediaConflictDetected]'s dialog resolves — the single
     * [MediaStorageUtils.ConflictResolution] the user chose, applied to every one of
     * [conflictCount] conflicting files found by this import's detection pass, or null if they
     * cancelled the dialog instead. */
    private suspend fun awaitMediaConflictResolution(conflictCount: Int): MediaStorageUtils.ConflictResolution? =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            onMediaConflictDetected(conflictCount) { resolution ->
                if (cont.isActive) cont.resume(resolution)
            }
        }

    // --- REFACTORED: 2. Row Builder ---
    private suspend fun buildCardsFromAnkiRow(
        context: Context,
        cursor: android.database.Cursor,
        ankiDeckNames: Map<String, String>,
        modelFieldMap: Map<Long, List<String>>,
        fieldMappings: List<net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig>?,
        mediaMap: Map<String, String>,
        stagingDir: File,
        resolvedMediaCache: MutableMap<String, String>,
        folderUriString: String?,
        conflictResolution: MediaStorageUtils.ConflictResolution?,
        conflictsFound: MutableSet<String>?
    ): List<Pair<DeckTarget, Card>> {
        val deckId = cursor.getLong(cursor.getColumnIndexOrThrow("deckId")).toString()
        val fieldsRaw = cursor.getString(cursor.getColumnIndexOrThrow("fields"))
        val tagsRaw = cursor.getString(cursor.getColumnIndexOrThrow("tags"))
        val modelId = cursor.getLong(cursor.getColumnIndexOrThrow("modelId"))

        val originalAnkiName = ankiDeckNames[deckId] ?: "Unknown Deck"
        val rootAnkiName = originalAnkiName.split("::").first() // Add this extraction
        val fieldsArray = fieldsRaw.split("\u001F")
        val fieldNames = modelFieldMap[modelId] ?: fieldsArray.indices.map { "Field ${it + 1}" }

        // FIX: Look for exact match OR Root match
        val matchingConfigs = fieldMappings?.filter { config ->
            config.originalAnkiName == originalAnkiName || config.originalAnkiName == rootAnkiName
        }

        val configsToProcess = if (!matchingConfigs.isNullOrEmpty()) {
            matchingConfigs
        } else {
            listOf(net.ericclark.studiare.screens.Dialogs.AnkiMappingConfig(originalAnkiName = originalAnkiName, deckName = originalAnkiName.split("::").last().trim(), mapping = emptyMap()))
        }

        val results = mutableListOf<Pair<DeckTarget, Card>>()

        for (config in configsToProcess) {
            var frontHtml = ""
            var backHtml = ""
            val frontNotes = mutableListOf<net.ericclark.studiare.data.NoteField>()
            val backNotes = mutableListOf<net.ericclark.studiare.data.NoteField>()

            if (config.mapping.isEmpty()) {
                frontHtml = fieldsArray.getOrNull(0) ?: ""
                backHtml = fieldsArray.getOrNull(1) ?: ""
                if (fieldsArray.size > 2) {
                    val extraContent = fieldsArray.drop(2).joinToString("<br><br>")
                    if (extraContent.isNotBlank()) {
                        backNotes.add(net.ericclark.studiare.data.NoteField(name = "Extra Fields", content = extraContent, type = net.ericclark.studiare.data.MediaType.HTML))
                    }
                }
            } else {
                fun buildSide(dest: net.ericclark.studiare.screens.Dialogs.MapperDestination): String {
                    val builder = StringBuilder()
                    config.mapping[dest]?.forEach { item ->
                        if (item.isCustomText) {
                            builder.append(item.text).append("<br>")
                        } else {
                            val fieldIndex = fieldNames.indexOf(item.text)
                            if (fieldIndex != -1) builder.append(fieldsArray.getOrNull(fieldIndex) ?: "").append("<br>")
                        }
                    }
                    return builder.toString().removeSuffix("<br>")
                }

                frontHtml = buildSide(net.ericclark.studiare.screens.Dialogs.MapperDestination.FRONT)
                backHtml = buildSide(net.ericclark.studiare.screens.Dialogs.MapperDestination.BACK)

                config.mapping[net.ericclark.studiare.screens.Dialogs.MapperDestination.FRONT_NOTES]?.forEach { item ->
                    if (!item.isCustomText) {
                        val fieldIndex = fieldNames.indexOf(item.text)
                        if (fieldIndex != -1) {
                            val content = fieldsArray.getOrNull(fieldIndex) ?: ""
                            if (content.isNotBlank()) frontNotes.add(net.ericclark.studiare.data.NoteField(name = item.text, content = content, type = item.type))
                        }
                    }
                }

                config.mapping[net.ericclark.studiare.screens.Dialogs.MapperDestination.BACK_NOTES]?.forEach { item ->
                    if (!item.isCustomText) {
                        val fieldIndex = fieldNames.indexOf(item.text)
                        if (fieldIndex != -1) {
                            val content = fieldsArray.getOrNull(fieldIndex) ?: ""
                            if (content.isNotBlank()) backNotes.add(net.ericclark.studiare.data.NoteField(name = item.text, content = content, type = item.type))
                        }
                    }
                }
            }

            if (frontHtml.isBlank() && backHtml.isBlank() && frontNotes.isEmpty() && backNotes.isEmpty()) {
                continue
            }

            frontHtml = resolveAnkiMedia(context, frontHtml, mediaMap, stagingDir, resolvedMediaCache, config.deckName, folderUriString, conflictResolution, conflictsFound)
            backHtml = resolveAnkiMedia(context, backHtml, mediaMap, stagingDir, resolvedMediaCache, config.deckName, folderUriString, conflictResolution, conflictsFound)

            val resolvedFrontNotes = frontNotes.map { note ->
                val resolvedHtml = resolveAnkiMedia(context, note.content, mediaMap, stagingDir, resolvedMediaCache, config.deckName, folderUriString, conflictResolution, conflictsFound)
                val (parsedType, parsedContent) = parseNoteFieldContent(resolvedHtml)
                val finalType = if (config.mapping.isNotEmpty()) note.type else parsedType
                note.copy(content = parsedContent, type = finalType)
            }

            val resolvedBackNotes = backNotes.map { note ->
                val resolvedHtml = resolveAnkiMedia(context, note.content, mediaMap, stagingDir, resolvedMediaCache, config.deckName, folderUriString, conflictResolution, conflictsFound)
                val (parsedType, parsedContent) = parseNoteFieldContent(resolvedHtml)
                val finalType = if (config.mapping.isNotEmpty()) note.type else parsedType
                note.copy(content = parsedContent, type = finalType)
            }

            val tagsList = tagsRaw.trim().split(" ").filter { it.isNotBlank() }
            val newCardId = UUID.randomUUID().toString()

            val hasFrontTags = Regex("<[^>]*>").containsMatchIn(frontHtml)
            val hasBackTags = Regex("<[^>]*>").containsMatchIn(backHtml)

            val card = Card(
                id = newCardId,
                front = if (hasFrontTags) frontHtml.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim() else frontHtml.trim(),
                frontRichText = if (hasFrontTags && frontHtml.isNotBlank()) frontHtml else null,
                back = if (hasBackTags) backHtml.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").trim() else backHtml.trim(),
                backRichText = if (hasBackTags && backHtml.isNotBlank()) backHtml else null,
                frontNotes = resolvedFrontNotes,
                backNotes = resolvedBackNotes,
                difficulty = net.ericclark.studiare.data.DifficultySetting.ONE,
                isKnown = false,
                tags = tagsList,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                isSuspended = false,
                flag = net.ericclark.studiare.data.CardFlag.NONE
            )

            results.add(Pair(DeckTarget(config, originalAnkiName), card))
        }

        return results
    }

    // --- REFACTORED: 3. Hierarchy Builder ---
    private fun buildDeckHierarchy(
        ankiDeckNames: Map<String, String>,
        parsedDecksMap: Map<DeckTarget, List<String>>
    ): List<ParsedDeck> {
        Log.d(TAG, "--- BUILDING DECK HIERARCHY ---")
        val finalDecks = mutableMapOf<String, ParsedDeck>()

        val targetsByConfig = parsedDecksMap.keys.groupBy { it.config }

        for ((config, targets) in targetsByConfig) {
            val rootDeckName = config.deckName
            val rootDeckId = UUID.randomUUID().toString()
            val configKeyPrefix = config.hashCode().toString()

            targets.forEach { target ->
                val originalAnkiName = target.originalAnkiName
                val cardIds = parsedDecksMap[target] ?: emptyList()
                val parts = originalAnkiName.split("::")

                if (parts.size == 1) {
                    val path = "$configKeyPrefix::ROOT"
                    if (finalDecks.containsKey(path)) {
                        val existing = finalDecks[path]!!
                        val merged = (existing.cardIds + cardIds).distinct()
                        finalDecks[path] = existing.copy(deck = existing.deck.copy(cardIds = merged), cardIds = merged)
                    } else {
                        val newDeck = Deck(
                            id = rootDeckId,
                            name = rootDeckName,
                            parentDeckId = null,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            cardIds = cardIds
                        )
                        // FIX: Pass newDeck.id instead of originalAnkiName to prevent ID mismatches
                        finalDecks[path] = ParsedDeck(newDeck, cardIds, newDeck.id)
                    }
                } else {
                    val setName = parts.drop(1).joinToString("::")
                    val path = "$configKeyPrefix::SET::$setName"

                    if (!finalDecks.containsKey("$configKeyPrefix::ROOT")) {
                        val newDeck = Deck(
                            id = rootDeckId,
                            name = rootDeckName,
                            parentDeckId = null,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            cardIds = emptyList()
                        )
                        // FIX: Pass newDeck.id instead of originalAnkiName to prevent ID mismatches
                        finalDecks["$configKeyPrefix::ROOT"] = ParsedDeck(newDeck, emptyList(), newDeck.id)
                    }

                    if (finalDecks.containsKey(path)) {
                        val existing = finalDecks[path]!!
                        val merged = (existing.cardIds + cardIds).distinct()
                        finalDecks[path] = existing.copy(deck = existing.deck.copy(cardIds = merged), cardIds = merged)
                    } else {
                        val newDeck = Deck(
                            id = UUID.randomUUID().toString(),
                            name = setName,
                            parentDeckId = rootDeckId,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            cardIds = cardIds
                        )
                        // FIX: Pass newDeck.id instead of originalAnkiName to prevent ID mismatches
                        finalDecks[path] = ParsedDeck(newDeck, cardIds, newDeck.id)
                    }
                }
            }
        }

        return finalDecks.values.toList()
    }

    // File extensions Anki's own [sound:...] field syntax covers — it's used for both audio and
    // video alike (the Anki player itself dispatches by extension), unlike Studiare's own export
    // which always writes an explicit <audio>/<video> tag.
    private val audioFileExtensions = setOf("mp3", "wav", "ogg", "oga", "m4a", "flac", "aac", "opus", "wma")
    private val videoFileExtensions = setOf("mp4", "webm", "mov", "mkv", "avi", "m4v", "3gp")

    private fun mediaTypeForFilename(filename: String): net.ericclark.studiare.data.MediaType {
        val extension = filename.substringAfterLast('.', "").lowercase()
        return when (extension) {
            in videoFileExtensions -> net.ericclark.studiare.data.MediaType.VIDEO
            // Anki's [sound:...] tag always means audio or video, never anything else — an
            // unrecognized extension still defaults to audio (its more common use) rather than
            // falling through to plain text, which would otherwise show the bracket syntax itself.
            else -> net.ericclark.studiare.data.MediaType.AUDIO
        }
    }

    // --- REFACTORED: 4. Content Type Parser ---
    private fun parseNoteFieldContent(html: String): Pair<net.ericclark.studiare.data.MediaType, String> {
        val trimmed = html.trim()
        if (trimmed.isEmpty()) return net.ericclark.studiare.data.MediaType.PLAIN_TEXT to ""

        // Anki's native field syntax for audio/video — [sound:filename.ext] — never appears as an
        // <audio>/<video> tag until resolveAnkiMedia rewrites it, so a raw/unresolved field (e.g.
        // during analyzeAnkiPackage's auto-detection pass, which never calls resolveAnkiMedia) was
        // falling all the way through to PLAIN_TEXT without this check.
        val soundMatch = Regex("^\\[sound:([^\\]]+)\\]$").matchEntire(trimmed)
        if (soundMatch != null) {
            val filename = soundMatch.groupValues[1]
            return mediaTypeForFilename(filename) to filename
        }

        val audioMatch = Regex("^<audio[^>]+src=[\"']([^\"']+)[\"'][^>]*></audio>$", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (audioMatch != null) return net.ericclark.studiare.data.MediaType.AUDIO to audioMatch.groupValues[1]

        val imageMatch = Regex("^<img[^>]+src=[\"']([^\"']+)[\"'][^>]*>$", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (imageMatch != null) return net.ericclark.studiare.data.MediaType.IMAGE to imageMatch.groupValues[1]

        val videoMatch = Regex("^<video[^>]+src=[\"']([^\"']+)[\"'][^>]*></video>$", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (videoMatch != null) return net.ericclark.studiare.data.MediaType.VIDEO to videoMatch.groupValues[1]

        val hasHtmlTags = Regex("<[^>]*>").containsMatchIn(trimmed)
        if (!hasHtmlTags) {
            if (android.util.Patterns.WEB_URL.matcher(trimmed).matches()) {
                return net.ericclark.studiare.data.MediaType.WEB_LINK to trimmed
            }
            return net.ericclark.studiare.data.MediaType.PLAIN_TEXT to trimmed
        }

        return net.ericclark.studiare.data.MediaType.HTML to trimmed
    }

    private fun extractAnkiDecks(ankiDb: SQLiteDatabase): Map<String, String> {
        val decks = mutableMapOf<String, String>()

        try {
            ankiDb.rawQuery("SELECT id, name FROM decks", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawName = cursor.getString(1)
                    decks[cursor.getString(0)] = rawName.replace("\u001F", "::").replace("\u001E", "::")
                }
            }
            if (decks.isNotEmpty()) return decks
        } catch (e: Exception) { }

        try {
            ankiDb.rawQuery("SELECT decks FROM col LIMIT 1", null).use { cursor ->
                if (cursor.moveToFirst()) {
                    val jsonStr = cursor.getString(0).trim()
                    if (jsonStr.startsWith("{")) {
                        val decksObj = org.json.JSONObject(jsonStr)
                        for (key in decksObj.keys()) {
                            val deck = decksObj.getJSONObject(key)
                            val rawName = deck.optString("name", "Unknown Deck")
                            decks[key] = rawName.replace("\u001F", "::").replace("\u001E", "::")
                        }
                    }
                }
            }
        } catch (e: Exception) { Log.e(TAG, "Failed to parse legacy decks", e) }

        return decks
    }

    private fun resolveAnkiMedia(
        context: Context,
        rawHtml: String,
        mediaMap: Map<String, String>,
        stagingDir: File,
        resolvedCache: MutableMap<String, String>,
        deckName: String?,
        folderUriString: String?,
        // Null means "detect only": check each referenced file for a conflict (adding it to
        // [conflictsFound]) and copy nothing. Non-null means "really copy", applying this
        // resolution to every conflict this import's detection pass already found.
        conflictResolution: MediaStorageUtils.ConflictResolution?,
        conflictsFound: MutableSet<String>?
    ): String {
        var resolvedHtml = rawHtml

        fun getMediaKey(filename: String): String? {
            return mediaMap.entries.find { it.value == filename }?.key
        }

        fun copyMediaToLocal(filename: String): String? {
            if (resolvedCache.containsKey(filename)) return resolvedCache[filename]?.takeIf { it.isNotEmpty() }

            val key = getMediaKey(filename) ?: return null
            val sourceFile = File(stagingDir, key)
            if (!sourceFile.exists()) return null

            if (conflictResolution == null) {
                // Detect-only pass: record whether this file would collide; write nothing.
                if (conflictsFound != null &&
                    MediaStorageUtils.findExistingFile(context, folderUriString, deckName, filename) != null
                ) {
                    conflictsFound.add(filename)
                }
                resolvedCache[filename] = "" // mark visited so repeated refs aren't rechecked
                return null
            }

            // No app-private fallback: without a granted folder, this media note is left
            // unresolved (its raw [sound:...]/<img> tag stays as-is) rather than written somewhere
            // the user can't get to.
            val resolvedLocation = MediaStorageUtils.copyMediaToStorage(
                context = context,
                sourceUri = Uri.fromFile(sourceFile),
                fileName = filename,
                deckName = deckName,
                folderUriString = folderUriString,
                resolution = conflictResolution
            ) ?: return null

            resolvedCache[filename] = resolvedLocation
            return resolvedLocation
        }

        val soundRegex = Regex("\\[sound:(.*?)\\]")
        resolvedHtml = soundRegex.replace(resolvedHtml) { matchResult ->
            val filename = matchResult.groupValues[1]
            val localPath = copyMediaToLocal(filename)
            if (localPath == null) {
                matchResult.value
            } else if (mediaTypeForFilename(filename) == net.ericclark.studiare.data.MediaType.VIDEO) {
                "<video src=\"$localPath\" controls></video>"
            } else {
                "<audio src=\"$localPath\" controls></audio>"
            }
        }

        val imgRegex = Regex("<img[^>]+src=[\"'](.*?)[\"'][^>]*>")
        resolvedHtml = imgRegex.replace(resolvedHtml) { matchResult ->
            val filename = matchResult.groupValues[1]
            val localPath = copyMediaToLocal(filename)
            if (localPath != null) matchResult.value.replace(filename, localPath) else matchResult.value
        }

        return resolvedHtml
    }

    suspend fun exportToAnkiPackage(context: Context, decksToExport: List<DeckWithCards>, destinationUri: Uri) {
        viewModelScope.launch { preferenceManager.updateLastExportTimestamp() }
        onProcessingChanged(true)
        val success = buildAnkiPackage(context, decksToExport, destinationUri)
        withContext(Dispatchers.Main) {
            onProcessingChanged(false)
            if (!success) onError("Anki export failed")
        }
    }

    /** Studiare's own portable backup format: a `.zip`/`.tar.gz` bundling [buildDecksJson]'s
     * lossless JSON (as `manifest.json`) together with the actual media bytes it references —
     * unlike a plain JSON/CSV export, which only ever writes the device-local `content://` Uri a
     * media field happens to hold right now. See [buildStudiareArchive]. */
    suspend fun exportToStudiareArchive(context: Context, decksToExport: List<DeckWithCards>, destinationUri: Uri, isTarGz: Boolean) {
        viewModelScope.launch { preferenceManager.updateLastExportTimestamp() }
        onProcessingChanged(true)
        val tags = getLocalTags()
        val templateSets = getLocalTemplateSets()
        val success = buildStudiareArchive(context, decksToExport, tags, templateSets, destinationUri, isTarGz)
        withContext(Dispatchers.Main) {
            onProcessingChanged(false)
            if (!success) onError("Archive export failed")
        }
    }

    /** Mirror of [importFromAnkiPackage] for Studiare's own `.zip`/`.tar.gz` archive format:
     * extracts `manifest.json` plus everything staged under `media/`, resolves any filename conflicts against the device's
     * real media folder through the same [onMediaConflictDetected] hook Anki import uses (one
     * resolution applied to every conflict in the batch, null cancels the whole import), copies
     * each referenced file into the device folder, rewrites `manifest.json`'s `media/...` paths
     * back to the new `content://` Uris, and hands the result to the existing, unchanged
     * [parseAndApplyJson] — the archive format needs no deck/card-parsing logic of its own. */
    suspend fun importFromStudiareArchive(context: Context, archiveUri: Uri, isTarGz: Boolean) {
        viewModelScope.launch { preferenceManager.updateLastImportTimestamp() }
        onProcessingChanged(true)

        withContext(Dispatchers.IO) {
            var stagingDir: File? = null
            var handedOffToJsonImport = false
            try {
                Log.d(TAG, "Starting Studiare archive import from URI: $archiveUri")

                stagingDir = File(context.cacheDir, "studiare_import_${UUID.randomUUID()}")
                stagingDir.mkdirs()

                context.contentResolver.openInputStream(archiveUri)?.use { input ->
                    if (isTarGz) {
                        org.apache.commons.compress.archivers.tar.TarArchiveInputStream(java.util.zip.GZIPInputStream(input)).use { tis ->
                            var entry = tis.nextEntry
                            while (entry != null) {
                                if (!entry.name.contains("..")) {
                                    val outFile = File(stagingDir, entry.name)
                                    outFile.parentFile?.mkdirs()
                                    if (!entry.isDirectory) outFile.outputStream().use { tis.copyTo(it) }
                                }
                                entry = tis.nextEntry
                            }
                        }
                    } else {
                        ZipInputStream(input).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (!entry.name.contains("..")) {
                                    val outFile = File(stagingDir, entry.name)
                                    outFile.parentFile?.mkdirs()
                                    if (!entry.isDirectory) outFile.outputStream().use { zis.copyTo(it) }
                                }
                                entry = zis.nextEntry
                            }
                        }
                    }
                }

                val manifestFile = File(stagingDir, "manifest.json")
                if (!manifestFile.exists()) throw Exception("Invalid Studiare archive: manifest.json not found.")
                val manifestRoot = JSONObject(manifestFile.readText())
                val decksArray = manifestRoot.optJSONArray("decks") ?: JSONArray()
                val folderUriString = preferenceManager.mediaFolderUriFlow.first()

                // Every `decks[].cards[].frontNotes/backNotes[].content` and
                // `decks[].frontNoteTemplates/backNoteTemplates[].content` value that is a
                // `media/...` archive-relative path — resolved in place via org.json object
                // references, so rewriting one is just a `.put("content", ...)` on it later.
                val mediaNoteObjects = mutableListOf<JSONObject>()
                fun collectMediaNotes(notesArray: JSONArray?) {
                    if (notesArray == null) return
                    for (i in 0 until notesArray.length()) {
                        val noteObj = notesArray.getJSONObject(i)
                        if (noteObj.optString("content", "").startsWith("media/")) mediaNoteObjects.add(noteObj)
                    }
                }
                for (d in 0 until decksArray.length()) {
                    val deckObj = decksArray.getJSONObject(d)
                    collectMediaNotes(deckObj.optJSONArray("frontNoteTemplates"))
                    collectMediaNotes(deckObj.optJSONArray("backNoteTemplates"))
                    val cardsArray = deckObj.optJSONArray("cards")
                    if (cardsArray != null) {
                        for (c in 0 until cardsArray.length()) {
                            val cardObj = cardsArray.getJSONObject(c)
                            collectMediaNotes(cardObj.optJSONArray("frontNotes"))
                            collectMediaNotes(cardObj.optJSONArray("backNotes"))
                        }
                    }
                }

                // Detect pass: which referenced filenames already exist in their destination deck
                // folder — same shape as parseAnkiDatabase's own detect pass, so one shared dialog
                // (Skip/Overwrite/Rename, applied to every conflict) covers both import paths.
                val conflictingFilenames = mutableSetOf<String>()
                if (MediaStorageUtils.hasPersistedFolderAccess(context, folderUriString)) {
                    mediaNoteObjects.forEach { noteObj ->
                        val relPath = noteObj.optString("content", "")
                        val fileName = relPath.substringAfterLast('/')
                        // The archive's relative path is "media/<deck name>/<file>" — the deck
                        // name segment, not any note's own data, is what the real device folder
                        // is keyed on.
                        val deckName = relPath.removePrefix("media/").substringBeforeLast('/', "")
                        if (MediaStorageUtils.findExistingFile(context, folderUriString, deckName, fileName) != null) {
                            conflictingFilenames.add(relPath)
                        }
                    }
                }

                val resolution = if (conflictingFilenames.isEmpty()) {
                    MediaStorageUtils.ConflictResolution.RENAME
                } else {
                    awaitMediaConflictResolution(conflictingFilenames.size) ?: run {
                        Log.d(TAG, "Studiare archive import cancelled by user at media conflict dialog")
                        return@withContext
                    }
                }

                // Copy every staged media file into the device folder and rewrite its reference
                // from the archive-relative path to the new content:// Uri in place.
                val resolvedCache = mutableMapOf<String, String>()
                mediaNoteObjects.forEach { noteObj ->
                    val relPath = noteObj.optString("content", "")
                    val newUri = resolvedCache[relPath] ?: run {
                        val stagedFile = File(stagingDir, relPath)
                        val deckName = relPath.removePrefix("media/").substringBeforeLast('/', "")
                        val fileName = relPath.substringAfterLast('/')
                        val copied = if (stagedFile.exists()) {
                            MediaStorageUtils.copyMediaToStorage(context, Uri.fromFile(stagedFile), fileName, deckName, folderUriString, resolution)
                        } else null
                        copied?.let { resolvedCache[relPath] = it }
                        copied
                    }
                    // ConflictResolution.SKIP returns the existing file's content:// Uri, so only
                    // a missing staged entry or a genuine write failure leaves the raw path intact.
                    if (newUri != null) noteObj.put("content", newUri)
                }

                handedOffToJsonImport = true
                parseAndApplyJson(manifestRoot.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Studiare archive import failed", e)
                withContext(Dispatchers.Main) { onError(e.message ?: "Archive import failed") }
            } finally {
                stagingDir?.deleteRecursively()
                if (!handedOffToJsonImport) withContext(Dispatchers.Main) { onProcessingChanged(false) }
            }
        }
    }
}

/**
 * The pure core of Anki package export, extracted from [ImportExportManager.exportToAnkiPackage]
 * so [net.ericclark.studiare.components.ScheduledBackupManager] can build a `.apkg`/`.colpkg`
 * backup without needing a full [ImportExportManager] instance (which is wired to the ViewModel's
 * Firestore/sync callbacks) — same reasoning as [buildDecksJson]/[buildDecksCsv]. Returns whether
 * the export succeeded; failures are logged, not thrown, matching the original method's behavior.
 */
suspend fun buildAnkiPackage(context: Context, decksToExport: List<DeckWithCards>, destinationUri: Uri): Boolean {
    val ankiExportTag = "ImportExportManager"
    return withContext(Dispatchers.IO) {
            var stagingDir: File? = null
            var ankiDb: SQLiteDatabase? = null
            try {
                Log.d(ankiExportTag, "Starting Anki export to URI: $destinationUri")

                stagingDir = File(context.cacheDir, "anki_export_${UUID.randomUUID()}")
                if (!stagingDir.exists()) stagingDir.mkdirs()

                val sanitizedDecks = decksToExport.map { deckWithCards ->
                    val sanitizedCards = deckWithCards.cards.map { card ->
                        var fieldCounter = 1
                        val usedNames = mutableSetOf<String>()

                        fun sanitizeNotes(notes: List<NoteField>): List<NoteField> {
                            return notes.map { note ->
                                var finalName = note.name.trim()
                                if (finalName.isBlank()) finalName = "Field $fieldCounter"
                                while (usedNames.contains(finalName) || finalName == "Front" || finalName == "Back") {
                                    fieldCounter++
                                    finalName = if (note.name.trim().isBlank()) "Field $fieldCounter" else "${note.name.trim()} $fieldCounter"
                                }
                                usedNames.add(finalName)
                                note.copy(name = finalName)
                            }
                        }

                        card.copy(
                            frontNotes = sanitizeNotes(card.frontNotes),
                            backNotes = sanitizeNotes(card.backNotes)
                        )
                    }
                    deckWithCards.copy(cards = sanitizedCards)
                }

                val mediaMap = mutableMapOf<String, String>()
                var mediaCounter = 0

                fun processHtmlForExport(html: String?): String {
                    if (html.isNullOrBlank()) return ""
                    var processed = html

                    val srcRegex = Regex("src=[\"'](.*?)[\"']")
                    processed = srcRegex.replace(processed!!) { matchResult ->
                        val src = matchResult.groupValues[1]
                        if (src.startsWith("http")) return@replace matchResult.value

                        val numericKey = mediaCounter.toString()
                        val ext = src.substringAfterLast('.', "jpg").substringBefore('?')
                        val ankiFilename = "media_$numericKey.$ext"

                        var copySuccess = false
                        try {
                            val inputStream = if (src.startsWith("/")) {
                                File(src).inputStream()
                            } else {
                                context.contentResolver.openInputStream(Uri.parse(src))
                            }
                            if (inputStream != null) {
                                inputStream.use { input ->
                                    File(stagingDir, numericKey).outputStream().use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                copySuccess = true
                            }
                        } catch(e: Exception) { Log.e(ankiExportTag, "Failed to copy media for export: $src", e) }

                        // Only register the media to Anki if the file was successfully staged
                        if (copySuccess) {
                            mediaMap[numericKey] = ankiFilename
                            mediaCounter++
                            "src=\"$ankiFilename\""
                        } else {
                            matchResult.value // Leave the broken URI, Anki will handle it gracefully without crashing
                        }
                    }

                    processed = processed.replace(Regex("<audio[^>]*src=[\"'](.*?)[\"'][^>]*>.*?</audio>", RegexOption.IGNORE_CASE)) { "[sound:${it.groupValues[1]}]" }
                    processed = processed.replace(Regex("<video[^>]*src=[\"'](.*?)[\"'][^>]*>.*?</video>", RegexOption.IGNORE_CASE)) { "[sound:${it.groupValues[1]}]" }
                    return processed
                }

                fun formatNoteContent(note: NoteField): String {
                    return when (note.type) {
                        MediaType.IMAGE -> "<img src=\"${note.content}\">"
                        MediaType.AUDIO -> "<audio src=\"${note.content}\"></audio>"
                        MediaType.VIDEO -> "<video src=\"${note.content}\"></video>"
                        else -> note.content.replace("\n", "<br>")
                    }
                }

                val dbFile = File(stagingDir, "collection.anki21")
                ankiDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)

                ankiDb.execSQL("CREATE TABLE col (id integer primary key, crt integer not null, mod integer not null, scm integer not null, ver integer not null, dty integer not null, usn integer not null, ls integer not null, conf text not null, models text not null, decks text not null, dconf text not null, tags text not null);")
                ankiDb.execSQL("CREATE TABLE notes (id integer primary key, guid text not null, mid integer not null, mod integer not null, usn integer not null, tags text not null, flds text not null, sfld integer not null, csum integer not null, flags integer not null, data text not null);")
                ankiDb.execSQL("CREATE TABLE cards (id integer primary key, nid integer not null, did integer not null, ord integer not null, mod integer not null, usn integer not null, type integer not null, queue integer not null, due integer not null, ivl integer not null, factor integer not null, reps integer not null, lapses integer not null, \"left\" integer not null, odue integer not null, odid integer not null, flags integer not null, data text not null);")
                ankiDb.execSQL("CREATE TABLE graves (usn integer not null, oid integer not null, type integer not null);")
                ankiDb.execSQL("CREATE TABLE revlog (id integer primary key, cid integer not null, usn integer not null, ease integer not null, ivl integer not null, lastIvl integer not null, factor integer not null, time integer not null, type integer not null);")

                val currentTime = System.currentTimeMillis() / 1000
                val defaultModelId = 1342697561419L

                val uniqueFrontNotes = mutableSetOf<String>()
                val uniqueBackNotes = mutableSetOf<String>()

                sanitizedDecks.forEach { deckWithCards ->
                    deckWithCards.cards.forEach { card ->
                        card.frontNotes.forEach { uniqueFrontNotes.add(it.name) }
                        card.backNotes.forEach { uniqueBackNotes.add(it.name) }
                    }
                }

                uniqueFrontNotes.remove("Front")
                uniqueFrontNotes.remove("Back")
                uniqueBackNotes.remove("Front")
                uniqueBackNotes.remove("Back")

                val finalFrontFields = uniqueFrontNotes.toList()
                val finalBackFields = uniqueBackNotes.map { name ->
                    if (uniqueFrontNotes.contains(name)) "$name (Back)" else name
                }

                val fldsJsonArray = JSONArray()
                fun addFieldJson(name: String, ord: Int) {
                    val fObj = JSONObject()
                    fObj.put("name", name)
                    fObj.put("ord", ord)
                    fObj.put("sticky", false)
                    fObj.put("rtl", false)
                    fObj.put("font", "Arial")
                    fObj.put("size", 20)
                    fldsJsonArray.put(fObj)
                }

                var ordCounter = 0
                addFieldJson("Front", ordCounter++)
                addFieldJson("Back", ordCounter++)

                val qfmtBuilder = StringBuilder("{{Front}}")
                finalFrontFields.forEach { name ->
                    addFieldJson(name, ordCounter++)
                    qfmtBuilder.append("\n{{#$name}}<br><br><b>$name:</b><br>{{$name}}{{/$name}}")
                }

                val afmtBuilder = StringBuilder("{{FrontSide}}\n\n<hr id=answer>\n\n{{Back}}")
                finalBackFields.forEach { name ->
                    addFieldJson(name, ordCounter++)
                    afmtBuilder.append("\n{{#$name}}<br><br><b>$name:</b><br>{{$name}}{{/$name}}")
                }

                val tmplObj = JSONObject()
                tmplObj.put("name", "Card 1")
                tmplObj.put("ord", 0)
                tmplObj.put("qfmt", qfmtBuilder.toString())
                tmplObj.put("afmt", afmtBuilder.toString())
                tmplObj.put("bqfmt", "")
                tmplObj.put("bafmt", "")
                tmplObj.put("did", JSONObject.NULL)

                val modelObj = JSONObject()
                modelObj.put("id", defaultModelId)
                modelObj.put("name", "Studiare Custom")
                modelObj.put("type", 0)
                modelObj.put("mod", currentTime)
                modelObj.put("usn", -1)
                modelObj.put("sortf", 0)
                modelObj.put("did", JSONObject.NULL)
                modelObj.put("tmpls", JSONArray().put(tmplObj))
                modelObj.put("flds", fldsJsonArray)
                modelObj.put("css", ".card { font-family: arial; font-size: 20px; text-align: center; color: black; background-color: white; }")
                modelObj.put("req", JSONArray().put(JSONArray().put(0).put("all").put(JSONArray().put(0))))
                modelObj.put("tags", JSONArray())

                val modelsJson = JSONObject().put(defaultModelId.toString(), modelObj).toString()

                val decksJsonObj = JSONObject()
                decksJsonObj.put("1", JSONObject("""{"id": 1, "mod": $currentTime, "name": "Default", "usn": -1, "lrnToday": [0, 0], "revToday": [0, 0], "newToday": [0, 0], "timeToday": [0, 0], "collapsed": false, "browserCollapsed": false, "desc": "", "dyn": 0, "conf": 1}"""))

                var currentAnkiDeckId = 1L
                val deckIdMap = mutableMapOf<String, Long>()

                // Look up map to walk up the parent tree
                val deckMapForExport = sanitizedDecks.associateBy { it.deck.id }
                fun getFullAnkiName(deck: Deck): String {
                    var current = deck
                    val names = mutableListOf(current.name)
                    while (current.parentDeckId != null && deckMapForExport.containsKey(current.parentDeckId)) {
                        current = deckMapForExport[current.parentDeckId]!!.deck
                        names.add(current.name)
                    }
                    return names.reversed().joinToString("::")
                }

                sanitizedDecks.forEach { deckWithCards ->
                    currentAnkiDeckId++
                    val did = currentAnkiDeckId
                    deckIdMap[deckWithCards.deck.id] = did

                    val fullAnkiName = getFullAnkiName(deckWithCards.deck)
                    val safeName = fullAnkiName.replace("\"", "\\\"")

                    decksJsonObj.put(did.toString(), JSONObject("""{"id": $did, "mod": $currentTime, "name": "$safeName", "usn": -1, "lrnToday": [0, 0], "revToday": [0, 0], "newToday": [0, 0], "timeToday": [0, 0], "collapsed": false, "browserCollapsed": false, "desc": "", "dyn": 0, "conf": 1}"""))
                }

                val dconfJson = """{"1": {"id": 1, "mod": 0, "name": "Default", "usn": 0, "maxTaken": 60, "autoplay": true, "timer": 0, "replayq": true, "new": {"delays": [1, 10], "ints": [1, 4, 7], "initialFactor": 2500, "bury": true, "order": 1, "perDay": 20}, "rev": {"perDay": 200, "ease4": 1.3, "ivlFct": 1.0, "maxIvl": 36500, "bury": true, "minSpace": 1}, "lapse": {"delays": [10], "mult": 0.0, "minInt": 1, "leechFails": 8, "leechAction": 0}, "dyn": false}}"""

                ankiDb.execSQL("INSERT INTO col (id, crt, mod, scm, ver, dty, usn, ls, conf, models, decks, dconf, tags) VALUES (1, $currentTime, $currentTime, $currentTime, 11, 0, 0, 0, '{}', ?, ?, ?, '{}')", arrayOf(modelsJson, decksJsonObj.toString(), dconfJson))

                var noteIdCounter = System.currentTimeMillis()

                sanitizedDecks.forEach { deckWithCards ->
                    val did = deckIdMap[deckWithCards.deck.id] ?: 1L
                    deckWithCards.cards.forEach { card ->

                        val frontHtml = processHtmlForExport(card.frontRichText ?: card.front)
                        val backHtml = processHtmlForExport(card.backRichText ?: card.back)

                        val fieldValues = mutableListOf<String>()
                        fieldValues.add(frontHtml)
                        fieldValues.add(backHtml)

                        val cardFrontNotesMap = card.frontNotes.associateBy { it.name }
                        finalFrontFields.forEach { fieldName ->
                            val note = cardFrontNotesMap[fieldName]
                            if (note != null) {
                                val contentHtml = processHtmlForExport(formatNoteContent(note))
                                fieldValues.add(contentHtml)
                            } else {
                                fieldValues.add("")
                            }
                        }

                        val cardBackNotesMap = card.backNotes.associateBy {
                            if (uniqueFrontNotes.contains(it.name)) "${it.name} (Back)" else it.name
                        }
                        finalBackFields.forEach { fieldName ->
                            val note = cardBackNotesMap[fieldName]
                            if (note != null) {
                                val contentHtml = processHtmlForExport(formatNoteContent(note))
                                fieldValues.add(contentHtml)
                            } else {
                                fieldValues.add("")
                            }
                        }

                        val flds = fieldValues.joinToString("\u001F")
                        val tags = card.tags.joinToString(" ")
                        val noteId = noteIdCounter++
                        val cardId = noteIdCounter++
                        val guid = UUID.randomUUID().toString().substring(0, 10)

                        ankiDb.execSQL("INSERT INTO notes (id, guid, mid, mod, usn, tags, flds, sfld, csum, flags, data) VALUES (?, ?, ?, ?, -1, ?, ?, ?, 0, 0, '')",
                            arrayOf(noteId, guid, defaultModelId, currentTime, tags, flds, frontHtml))

                        ankiDb.execSQL("INSERT INTO cards (id, nid, did, ord, mod, usn, type, queue, due, ivl, factor, reps, lapses, \"left\", odue, odid, flags, data) VALUES (?, ?, ?, 0, ?, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, '')",
                            arrayOf(cardId, noteId, did, currentTime))

                        // Inject Studiare History into Anki ---
                        card.reviewLogs.forEach { log ->
                            ankiDb.execSQL("INSERT INTO revlog (id, cid, usn, ease, ivl, lastIvl, factor, time, type) VALUES (?, ?, -1, ?, ?, ?, ?, ?, ?)",
                                arrayOf(log.id, cardId, log.ease, log.interval, log.lastInterval, (log.factor * 1000).toInt(), log.durationMs, log.type))
                        }
                    }
                }
                ankiDb.close()

                val mediaJsonObj = JSONObject()
                mediaMap.forEach { (numericKey, filename) -> mediaJsonObj.put(numericKey, filename) }
                File(stagingDir, "media").writeText(mediaJsonObj.toString())

                context.contentResolver.openOutputStream(destinationUri)?.use { outStream ->
                    java.util.zip.ZipOutputStream(outStream).use { zos ->
                        stagingDir.listFiles()?.forEach { file ->
                            zos.putNextEntry(java.util.zip.ZipEntry(file.name))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }

                Log.d(ankiExportTag, "Anki export completed successfully.")
                true
            } catch (e: Exception) {
                Log.e(ankiExportTag, "Anki Export failed", e)
                false
            } finally {
                ankiDb?.close()
                stagingDir?.deleteRecursively()
            }
    }
}

private fun extractAnkiFields(ankiDb: SQLiteDatabase): Map<Long, List<String>> {
        val modelFieldMap = mutableMapOf<Long, MutableList<String>>()

        try {
            ankiDb.rawQuery("SELECT ntid, name FROM fields ORDER BY ntid, ord", null).use { cursor ->
                while (cursor.moveToNext()) {
                    modelFieldMap.getOrPut(cursor.getLong(0)) { mutableListOf() }.add(cursor.getString(1))
                }
            }
            if (modelFieldMap.isNotEmpty()) return modelFieldMap
        } catch (e: Exception) { }

        try {
            ankiDb.rawQuery("SELECT models FROM col LIMIT 1", null).use { cursor ->
                if (cursor.moveToFirst()) {
                    val jsonStr = cursor.getString(0).trim()
                    if (jsonStr.startsWith("{")) {
                        val modelsObj = org.json.JSONObject(jsonStr)
                        modelsObj.keys().forEach { modelId ->
                            val flds = modelsObj.getJSONObject(modelId).getJSONArray("flds")
                            for (i in 0 until flds.length()) {
                                modelFieldMap.getOrPut(modelId.toLong()) { mutableListOf() }.add(flds.getJSONObject(i).getString("name"))
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) { }

        return modelFieldMap
    }

/** What a picked `.zip` turns out to be once peeked — both Anki packages and Studiare's own
 * archive format are zip files, so extension/mimeType alone can't tell them apart (a renamed
 * file especially). Resolved by [detectZipArchiveKind] scanning entry names only, no
 * decompression, before [net.ericclark.studiare.screens.Screens.DecksScreen]'s import routing
 * commits to a branch. */
enum class ImportArchiveKind { ANKI, STUDIARE_ARCHIVE, UNKNOWN }

/** Peeks [uri]'s zip entries (names only) to tell an Anki package apart from a Studiare
 * `.zip` archive — an Anki package always has a `collection.anki21`/`collection.anki21b`/
 * `collection.anki2` entry; a Studiare archive always has `manifest.json`. `.tar.gz` needs no
 * such check: nothing else in the app uses that extension, so callers can route on it directly. */
suspend fun detectZipArchiveKind(context: Context, uri: Uri): ImportArchiveKind = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "collection.anki21", "collection.anki21b", "collection.anki2" -> return@withContext ImportArchiveKind.ANKI
                        "manifest.json" -> return@withContext ImportArchiveKind.STUDIARE_ARCHIVE
                    }
                    entry = zis.nextEntry
                }
            }
        }
        ImportArchiveKind.UNKNOWN
    } catch (e: Exception) {
        Log.e("ImportExportManager", "Failed to peek zip archive", e)
        ImportArchiveKind.UNKNOWN
    }
}

/**
 * The pure core of Studiare's own `.zip`/`.tar.gz` backup export, mirroring [buildAnkiPackage]'s
 * shape (staging-dir build, zip/tar.gz the result, log-don't-throw, return success) so
 * [net.ericclark.studiare.components.ScheduledBackupManager] can call it without a full
 * [ImportExportManager] instance. Unlike a plain JSON export, every media field's `content://`
 * Uri is resolved and its bytes copied alongside `manifest.json` (itself just [buildDecksJson]'s
 * usual output, with those same fields rewritten to the archive-relative path the bytes land at)
 * — so the resulting file is a complete, portable backup, not just a reference to this device's
 * SAF-granted folder.
 */
suspend fun buildStudiareArchive(
    context: Context,
    decksToExport: List<DeckWithCards>,
    tags: List<TagDefinition>,
    templateSets: List<TemplateSet>,
    destinationUri: Uri,
    isTarGz: Boolean
): Boolean = withContext(Dispatchers.IO) {
    val tag = "ImportExportManager"
    var stagingDir: File? = null
    try {
        stagingDir = File(context.cacheDir, "studiare_archive_${UUID.randomUUID()}")
        stagingDir.mkdirs()
        val mediaDir = File(stagingDir, "media")

        // content:// Uri -> archive-relative path ("media/<deck>/<file>"), built once per
        // distinct Uri so a field reused across cards is only staged (and only zipped) once.
        val mediaPathMap = mutableMapOf<String, String>()
        val usedNamesPerFolder = mutableMapOf<String, MutableSet<String>>()

        fun uniqueLocalName(folder: File, fileName: String): String {
            val used = usedNamesPerFolder.getOrPut(folder.absolutePath) { mutableSetOf() }
            if (fileName !in used && !File(folder, fileName).exists()) {
                used.add(fileName)
                return fileName
            }
            val dot = fileName.lastIndexOf('.')
            val base = if (dot > 0) fileName.substring(0, dot) else fileName
            val ext = if (dot > 0) fileName.substring(dot) else ""
            var n = 2
            var candidate: String
            do {
                candidate = "$base ($n)$ext"
                n++
            } while (candidate in used || File(folder, candidate).exists())
            used.add(candidate)
            return candidate
        }

        fun stageMedia(deckName: String?, content: String) {
            if (mediaPathMap.containsKey(content) || !MediaStorageUtils.isManagedMediaContent(content)) return
            val uri = runCatching { Uri.parse(content) }.getOrNull() ?: return
            val displayName = MediaStorageUtils.displayName(context, content)
            val sanitizedDeck = deckName?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.trim()?.takeIf { it.isNotBlank() } ?: "Untitled Deck"
            val deckFolder = File(mediaDir, sanitizedDeck)
            deckFolder.mkdirs()
            val uniqueName = uniqueLocalName(deckFolder, displayName)
            val destFile = File(deckFolder, uniqueName)
            val copied = try {
                context.contentResolver.openInputStream(uri)?.use { input -> destFile.outputStream().use { input.copyTo(it) } }
                true
            } catch (e: Exception) {
                Log.e(tag, "Failed to stage media for archive export: $content", e)
                false
            }
            if (copied) mediaPathMap[content] = "media/$sanitizedDeck/$uniqueName"
        }

        decksToExport.forEach { dwc ->
            dwc.cards.forEach { card ->
                card.frontNotes.forEach { stageMedia(dwc.deck.name, it.content) }
                card.backNotes.forEach { stageMedia(dwc.deck.name, it.content) }
            }
            dwc.deck.frontNoteTemplates.forEach { stageMedia(dwc.deck.name, it.content) }
            dwc.deck.backNoteTemplates.forEach { stageMedia(dwc.deck.name, it.content) }
        }

        fun rewriteNotes(notes: List<NoteField>) = notes.map { n -> mediaPathMap[n.content]?.let { n.copy(content = it) } ?: n }
        val rewrittenDecks = decksToExport.map { dwc ->
            dwc.copy(
                deck = dwc.deck.copy(
                    frontNoteTemplates = rewriteNotes(dwc.deck.frontNoteTemplates),
                    backNoteTemplates = rewriteNotes(dwc.deck.backNoteTemplates)
                ),
                cards = dwc.cards.map { card -> card.copy(frontNotes = rewriteNotes(card.frontNotes), backNotes = rewriteNotes(card.backNotes)) }
            )
        }

        File(stagingDir, "manifest.json").writeText(buildDecksJson(rewrittenDecks, tags, templateSets))

        context.contentResolver.openOutputStream(destinationUri)?.use { outStream ->
            if (isTarGz) {
                org.apache.commons.compress.archivers.tar.TarArchiveOutputStream(java.util.zip.GZIPOutputStream(outStream)).use { tos ->
                    stagingDir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val entry = org.apache.commons.compress.archivers.tar.TarArchiveEntry(file, file.relativeTo(stagingDir).path)
                        tos.putArchiveEntry(entry)
                        file.inputStream().use { it.copyTo(tos) }
                        tos.closeArchiveEntry()
                    }
                }
            } else {
                java.util.zip.ZipOutputStream(outStream).use { zos ->
                    stagingDir.walkTopDown().filter { it.isFile }.forEach { file ->
                        zos.putNextEntry(java.util.zip.ZipEntry(file.relativeTo(stagingDir).path))
                        file.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        }

        Log.d(tag, "Studiare archive export completed successfully.")
        true
    } catch (e: Exception) {
        Log.e(tag, "Studiare archive export failed", e)
        false
    } finally {
        stagingDir?.deleteRecursively()
    }
    }
