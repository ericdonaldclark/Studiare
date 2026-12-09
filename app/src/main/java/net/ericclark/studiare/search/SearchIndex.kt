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

/** Case-insensitive substring match of [query] against every candidate's fields, in field order,
 * stopping at the first field that matches. Blank query returns no results (no "recent searches"
 * / browse-everything mode). */
fun searchCandidates(query: String, candidates: List<SearchCandidate>): List<SearchResult> {
    if (query.isBlank()) return emptyList()
    val results = mutableListOf<SearchResult>()
    for (candidate in candidates) {
        for (field in candidate.fields) {
            val index = field.value.indexOf(query, ignoreCase = true)
            if (index >= 0) {
                results += SearchResult(
                    type = candidate.type,
                    id = candidate.id,
                    name = candidate.name,
                    matchedField = field.label,
                    matchedText = field.value,
                    matchRange = index until (index + query.length),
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
    /** Non-null only for a row inside the "App Tools & Info" category's Debug/Info/About/Help
     * sub-pages. */
    val subCategoryId: String? = null,
    val subCategoryTitleResId: Int? = null,
    val debugOnly: Boolean = false,
    /** True only for a row that's itself conditionally hidden on a narrower window (e.g. the
     * stopwatch display-frequency row, which only does anything once the side sheet is docked) —
     * mirrors whatever live check gates that row's own visibility, same idea as [debugOnly] but
     * keyed off window width instead of build type. */
    val desktopWidthOnly: Boolean = false
)
