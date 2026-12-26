package net.ericclark.studiare.search

/**
 * Universal search (Decks screen) — a plain, UI-agnostic model and matcher. The UI layer
 * ([net.ericclark.studiare.screens.UI_Components.UniversalSearch]) is responsible for building
 * the [SearchCandidate] list (it needs to call `getText`/`stringResource`, which this file can't),
 * this file only matches a query against it.
 */
enum class SearchResultType { DECK, SET, CARD, TAG, TEMPLATE, SETTING, TUTORIAL }

/** One field of a [SearchCandidate] that the query can match against — e.g. a card's "Back" text
 * or a deck's "Description". Checked in list order; the first field that matches wins, so one
 * candidate never produces more than one [SearchResult]. */
data class SearchField(val label: String, val value: String)

/** A single searchable item, already resolved to plain strings (localized, where relevant) by
 * whichever part of the app knows how to build it. */
data class SearchCandidate(
    val type: SearchResultType,
    val id: String,
    val name: String,
    val fields: List<SearchField>,
    /** How a user would get here by hand, e.g. ["Home", "Japanese Vocab", "Set 2"] — shown under
     * the result so it also doubles as "this is where tapping it will take you". */
    val navigationPath: List<String>
)

data class SearchResult(
    val type: SearchResultType,
    val id: String,
    val name: String,
    val matchedField: String,
    val matchedText: String,
    val matchRange: IntRange,
    val navigationPath: List<String>
)

/**
 * Case- and diacritic-insensitive substring match of [query] against [text], returning the exact
 * character [IntRange] inside the original [text] (or `null` if not found). Lets users type
 * unaccented queries like "mexico" or "espanol" to match "México" / "Español" across both card
 * content and localized Settings/Help strings.
 */
internal fun findAccentInsensitiveMatch(text: String, query: String): IntRange? {
    if (query.isBlank() || text.isEmpty()) return null
    val (foldedQuery, _) = foldForSearch(query)
    if (foldedQuery.isEmpty()) {
        val idx = text.indexOf(query, ignoreCase = true)
        return if (idx >= 0) idx until (idx + query.length) else null
    }
    val (foldedText, origIndices) = foldForSearch(text)
    val matchStart = foldedText.indexOf(foldedQuery)
    if (matchStart < 0) return null
    val matchEnd = matchStart + foldedQuery.length - 1
    if (matchEnd >= origIndices.size) return null
    val origStart = origIndices[matchStart]
    var origEnd = origIndices[matchEnd]
    while (origEnd + 1 < text.length && Character.getType(text[origEnd + 1]) == Character.NON_SPACING_MARK.toInt()) {
        origEnd++
    }
    return origStart..origEnd
}

private fun foldForSearch(input: String): Pair<String, IntArray> {
    val out = StringBuilder(input.length)
    var origIndices = IntArray(input.length)
    var outLen = 0
    for (i in input.indices) {
        val decomposed = java.text.Normalizer.normalize(input[i].toString(), java.text.Normalizer.Form.NFD)
        for (ch in decomposed) {
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            val lowered = ch.lowercaseChar()
            if (outLen >= origIndices.size) {
                origIndices = origIndices.copyOf(origIndices.size * 2)
            }
            out.append(lowered)
            origIndices[outLen++] = i
        }
    }
    return out.toString() to origIndices.copyOf(outLen)
}

/** Case- and diacritic-insensitive substring match of [query] against every candidate's fields, in
 * field order, stopping at the first field that matches. Blank query returns no results (no
 * "recent searches" / browse-everything mode). */
fun searchCandidates(query: String, candidates: List<SearchCandidate>): List<SearchResult> {
    if (query.isBlank()) return emptyList()
    val results = mutableListOf<SearchResult>()
    for (candidate in candidates) {
        for (field in candidate.fields) {
            val matchRange = findAccentInsensitiveMatch(field.value, query)
            if (matchRange != null) {
                results += SearchResult(
                    type = candidate.type,
                    id = candidate.id,
                    name = candidate.name,
                    matchedField = field.label,
                    matchedText = field.value,
                    matchRange = matchRange,
                    navigationPath = candidate.navigationPath
                )
                break
            }
        }
    }
    return results
}

/** One individually-searchable Settings row — a hand-maintained registry since there's no
 * existing structured list of every setting's label; each category's content composable is an
 * opaque lambda. Add an entry here when you add a new setting row elsewhere in Settings. */
data class SettingsSearchEntry(
    val labelResId: Int,
    val categoryId: String,
    val categoryTitleResId: Int,
    /** Non-null only for a row inside the "App Tools & Info" category's Debug/Info/About
     * sub-pages. */
    val subCategoryId: String? = null,
    val subCategoryTitleResId: Int? = null,
    val debugOnly: Boolean = false,
    /** True only for a row that's itself conditionally hidden on a narrower window (e.g. the
     * stopwatch display-frequency row, which only does anything once the side sheet is docked) —
     * mirrors whatever live check gates that row's own visibility, same idea as [debugOnly] but
     * keyed off window width instead of build type. */
    val desktopWidthOnly: Boolean = false,
    /** String resource IDs for this setting's selectable values/options (e.g. Tiles/Tree,
     * Under Decks/Beside Decks, Light/Dark). Using `R.string.*` IDs keeps search automatically
     * localized whenever new language translations are added. */
    val optionResIds: List<Int> = emptyList(),
    /** Optional description/explainer string resource ID for this setting. */
    val descriptionResId: Int? = null,
    /** Optional NavHost route to navigate straight to instead of opening/highlighting a row in
     * Settings (used for top-level tools launched from Settings, like `uiPlayground`). */
    val directRoute: String? = null
)

/** Persistent key identifying a previously clicked search item by its [type] and [id].
 * Resolved live against the current [SearchCandidate] list at display time so renamed items
 * stay fresh, deleted items drop out automatically, and localized titles update with locale. */
data class RecentSearchItemKey(val type: SearchResultType, val id: String) {
    fun encode(): String = "${type.name}$FIELD_SEP$id"

    companion object {
        private const val FIELD_SEP = '\u001E'
        private const val LIST_SEP = '\u001F'

        fun decode(encoded: String): RecentSearchItemKey? {
            val sepIdx = encoded.indexOf(FIELD_SEP)
            if (sepIdx <= 0 || sepIdx >= encoded.lastIndex) return null
            val typeName = encoded.substring(0, sepIdx)
            val id = encoded.substring(sepIdx + 1)
            if (id.isBlank()) return null
            val type = SearchResultType.entries.firstOrNull { it.name == typeName } ?: return null
            return RecentSearchItemKey(type, id)
        }

        fun decodeList(stored: String?): List<RecentSearchItemKey> =
            stored?.split(LIST_SEP)?.mapNotNull(::decode) ?: emptyList()

        fun encodeList(items: List<RecentSearchItemKey>): String =
            items.joinToString(LIST_SEP.toString()) { it.encode() }
    }
}

/** Prepends [query] (trimmed, case-insensitively deduped) and caps the list at [limit]. */
fun prependRecentSearchQuery(existing: List<String>, query: String, limit: Int): List<String> {
    if (limit <= 0) return emptyList()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return existing.take(limit)
    return (listOf(trimmed) + existing.filterNot { it.equals(trimmed, ignoreCase = true) }).take(limit)
}

/** Prepends [item] (deduped by type+id) and caps the list at [limit]. */
fun prependRecentSearchItem(
    existing: List<RecentSearchItemKey>,
    item: RecentSearchItemKey,
    limit: Int
): List<RecentSearchItemKey> {
    if (limit <= 0) return emptyList()
    return (listOf(item) + existing.filterNot { it == item }).take(limit)
}

/** Resolves stored recent-item keys against live [candidates], preserving recency order and
 * silently omitting any deleted or currently unavailable entries. */
fun resolveRecentSearchItems(
    keys: List<RecentSearchItemKey>,
    candidates: List<SearchCandidate>
): List<SearchCandidate> {
    if (keys.isEmpty() || candidates.isEmpty()) return emptyList()
    val byKey = candidates.associateBy { RecentSearchItemKey(it.type, it.id) }
    return keys.mapNotNull { byKey[it] }
}

/** Converts a live [SearchCandidate] into a [SearchResult] for direct 1-tap navigation from the
 * recent-items list (no highlight range). */
fun SearchCandidate.toDirectSearchResult(): SearchResult = SearchResult(
    type = type,
    id = id,
    name = name,
    matchedField = "",
    matchedText = name,
    matchRange = 0..0,
    navigationPath = navigationPath
)
