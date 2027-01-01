package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.DeckWithCards

/**
 * Keyboard focus target shared across Vertical and Horizontal Tree layouts:
 * - [Node] focuses a deck or set card by its [deckId].
 * - [Session] focuses an inline saved session tile ([sessionId]) under [deckId].
 */
internal sealed class TreeFocusTarget {
    abstract val deckId: String

    data class Node(override val deckId: String) : TreeFocusTarget()
    data class Session(override val deckId: String, val sessionId: String) : TreeFocusTarget()
}

/** Result of a single arrow-key navigation step in Vertical or Horizontal Tree layouts. */
internal sealed class TreeStepResult {
    data class MoveTo(val target: TreeFocusTarget) : TreeStepResult()
    data class Expand(val deckId: String) : TreeStepResult()
    data class Collapse(val deckId: String) : TreeStepResult()
    data object Stay : TreeStepResult()
}

/**
 * Pure arrow-key navigation for [VerticalDeckTree] operating on its flattened [rows].
 * - `UP`/`DOWN` walk focusable rows (`NodeHeader` and `Sessions`, skipping `Actions`).
 * - `RIGHT` expands a collapsed node, or steps from an expanded node into its first session or
 *   first child set, or steps right across saved session tiles.
 * - `LEFT` steps left across saved session tiles (returning to the parent node at index 0),
 *   collapses an expanded node, or jumps from a collapsed child set up to its parent node.
 */
internal fun stepVerticalTreeFocus(
    current: TreeFocusTarget?,
    direction: TileNavDirection,
    rows: List<VerticalTreeRow>,
    sortedSessionsByDeck: Map<String, List<ActiveSession>>,
    expandedIds: Set<String>,
    parentById: Map<String, String?>,
    firstVisibleNodeId: String? = null
): TreeStepResult {
    val nodeRows = rows.filterIsInstance<VerticalTreeRow.NodeHeader>()
    if (nodeRows.isEmpty()) return TreeStepResult.Stay
    if (current == null) {
        val startId = firstVisibleNodeId?.takeIf { id -> nodeRows.any { it.deckWithCards.deck.id == id } }
            ?: nodeRows.first().deckWithCards.deck.id
        return TreeStepResult.MoveTo(TreeFocusTarget.Node(startId))
    }

    // Focusable rows in top-to-bottom visual order: NodeHeader and Sessions (Actions skipped).
    val focusableRows = rows.filter { it is VerticalTreeRow.NodeHeader || it is VerticalTreeRow.Sessions }

    fun indexOfCurrentRow(): Int = when (current) {
        is TreeFocusTarget.Node -> focusableRows.indexOfFirst {
            it is VerticalTreeRow.NodeHeader && it.deckWithCards.deck.id == current.deckId
        }
        is TreeFocusTarget.Session -> focusableRows.indexOfFirst {
            it is VerticalTreeRow.Sessions && it.deckWithCards.deck.id == current.deckId
        }
    }

    fun targetForRow(row: VerticalTreeRow): TreeFocusTarget? = when (row) {
        is VerticalTreeRow.NodeHeader -> TreeFocusTarget.Node(row.deckWithCards.deck.id)
        is VerticalTreeRow.Sessions -> {
            val deckId = row.deckWithCards.deck.id
            val firstSession = sortedSessionsByDeck[deckId]?.firstOrNull() ?: row.sessions.firstOrNull()
            firstSession?.let { TreeFocusTarget.Session(deckId, it.id) }
        }
        is VerticalTreeRow.Actions -> null
    }

    return when (direction) {
        TileNavDirection.DOWN -> {
            val curIdx = indexOfCurrentRow()
            if (curIdx < 0) {
                TreeStepResult.MoveTo(TreeFocusTarget.Node(nodeRows.first().deckWithCards.deck.id))
            } else if (curIdx < focusableRows.lastIndex) {
                targetForRow(focusableRows[curIdx + 1])?.let { TreeStepResult.MoveTo(it) } ?: TreeStepResult.Stay
            } else {
                TreeStepResult.Stay
            }
        }
        TileNavDirection.UP -> {
            val curIdx = indexOfCurrentRow()
            if (curIdx < 0) {
                TreeStepResult.MoveTo(TreeFocusTarget.Node(nodeRows.first().deckWithCards.deck.id))
            } else if (curIdx > 0) {
                targetForRow(focusableRows[curIdx - 1])?.let { TreeStepResult.MoveTo(it) } ?: TreeStepResult.Stay
            } else {
                TreeStepResult.Stay
            }
        }
        TileNavDirection.RIGHT -> when (current) {
            is TreeFocusTarget.Session -> {
                val list = sortedSessionsByDeck[current.deckId].orEmpty()
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx in 0 until list.lastIndex) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Session(current.deckId, list[idx + 1].id))
                } else {
                    TreeStepResult.Stay
                }
            }
            is TreeFocusTarget.Node -> {
                if (current.deckId !in expandedIds) {
                    TreeStepResult.Expand(current.deckId)
                } else {
                    val curIdx = indexOfCurrentRow()
                    val nextRow = focusableRows.getOrNull(curIdx + 1)
                    val isDirectChild = when (nextRow) {
                        is VerticalTreeRow.Sessions -> nextRow.deckWithCards.deck.id == current.deckId
                        is VerticalTreeRow.NodeHeader -> parentById[nextRow.deckWithCards.deck.id] == current.deckId
                        else -> false
                    }
                    if (isDirectChild && nextRow != null) {
                        targetForRow(nextRow)?.let { TreeStepResult.MoveTo(it) } ?: TreeStepResult.Stay
                    } else {
                        TreeStepResult.Stay
                    }
                }
            }
        }
        TileNavDirection.LEFT -> when (current) {
            is TreeFocusTarget.Session -> {
                val list = sortedSessionsByDeck[current.deckId].orEmpty()
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx > 0) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Session(current.deckId, list[idx - 1].id))
                } else {
                    TreeStepResult.MoveTo(TreeFocusTarget.Node(current.deckId))
                }
            }
            is TreeFocusTarget.Node -> {
                if (current.deckId in expandedIds) {
                    TreeStepResult.Collapse(current.deckId)
                } else {
                    val parentId = parentById[current.deckId]
                    if (parentId != null && nodeRows.any { it.deckWithCards.deck.id == parentId }) {
                        TreeStepResult.MoveTo(TreeFocusTarget.Node(parentId))
                    } else {
                        TreeStepResult.Stay
                    }
                }
            }
        }
    }
}

/**
 * Pure arrow-key navigation for [HorizontalDeckTree]:
 * - `UP`/`DOWN` move between sibling nodes at the same depth (or adjacent visible nodes if at the
 *   boundary of a branch, and from sessions down to the first child set).
 * - `RIGHT` expands a collapsed node, steps from an expanded node into its first session or first
 *   child set, or moves right across session tiles.
 * - `LEFT` steps left across session tiles (returning to the parent node at index 0), collapses an
 *   expanded node, or steps back to the parent node.
 */
internal fun stepHorizontalTreeFocus(
    current: TreeFocusTarget?,
    direction: TileNavDirection,
    rootDecks: List<DeckWithCards>,
    allDecks: List<DeckWithCards>,
    orderedSetIds: Map<String, List<String>>,
    sortedSessionsByDeck: Map<String, List<ActiveSession>>,
    expandedIds: Set<String>
): TreeStepResult {
    if (rootDecks.isEmpty()) return TreeStepResult.Stay
    if (current == null) {
        return TreeStepResult.MoveTo(TreeFocusTarget.Node(rootDecks.first().deck.id))
    }

    val childrenByParent = allDecks
        .filter { it.deck.parentDeckId != null }
        .groupBy { it.deck.parentDeckId!! }
    val parentById = allDecks.associate { it.deck.id to it.deck.parentDeckId }

    fun sortedChildrenOf(parentId: String?): List<DeckWithCards> {
        if (parentId == null) return rootDecks
        val children = childrenByParent[parentId].orEmpty()
        val order = orderedSetIds[parentId] ?: return children
        val rank = order.withIndex().associate { it.value to it.index }
        return children.sortedBy { rank[it.deck.id] ?: Int.MAX_VALUE }
    }

    return when (direction) {
        TileNavDirection.RIGHT -> when (current) {
            is TreeFocusTarget.Session -> {
                val list = sortedSessionsByDeck[current.deckId].orEmpty()
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx in 0 until list.lastIndex) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Session(current.deckId, list[idx + 1].id))
                } else {
                    TreeStepResult.Stay
                }
            }
            is TreeFocusTarget.Node -> {
                if (current.deckId !in expandedIds) {
                    TreeStepResult.Expand(current.deckId)
                } else {
                    val firstSession = sortedSessionsByDeck[current.deckId]?.firstOrNull()
                    val firstChild = sortedChildrenOf(current.deckId).firstOrNull()
                    when {
                        firstSession != null -> TreeStepResult.MoveTo(TreeFocusTarget.Session(current.deckId, firstSession.id))
                        firstChild != null -> TreeStepResult.MoveTo(TreeFocusTarget.Node(firstChild.deck.id))
                        else -> TreeStepResult.Stay
                    }
                }
            }
        }
        TileNavDirection.LEFT -> when (current) {
            is TreeFocusTarget.Session -> {
                val list = sortedSessionsByDeck[current.deckId].orEmpty()
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx > 0) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Session(current.deckId, list[idx - 1].id))
                } else {
                    TreeStepResult.MoveTo(TreeFocusTarget.Node(current.deckId))
                }
            }
            is TreeFocusTarget.Node -> {
                if (current.deckId in expandedIds) {
                    TreeStepResult.Collapse(current.deckId)
                } else {
                    val parentId = parentById[current.deckId]
                    if (parentId != null) TreeStepResult.MoveTo(TreeFocusTarget.Node(parentId))
                    else TreeStepResult.Stay
                }
            }
        }
        TileNavDirection.DOWN -> when (current) {
            is TreeFocusTarget.Session -> {
                val firstChild = sortedChildrenOf(current.deckId).firstOrNull()
                if (firstChild != null) TreeStepResult.MoveTo(TreeFocusTarget.Node(firstChild.deck.id))
                else TreeStepResult.Stay
            }
            is TreeFocusTarget.Node -> {
                val siblings = sortedChildrenOf(parentById[current.deckId])
                val idx = siblings.indexOfFirst { it.deck.id == current.deckId }
                if (idx in 0 until siblings.lastIndex) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Node(siblings[idx + 1].deck.id))
                } else {
                    TreeStepResult.Stay
                }
            }
        }
        TileNavDirection.UP -> when (current) {
            is TreeFocusTarget.Session -> TreeStepResult.MoveTo(TreeFocusTarget.Node(current.deckId))
            is TreeFocusTarget.Node -> {
                val parentId = parentById[current.deckId]
                val siblings = sortedChildrenOf(parentId)
                val idx = siblings.indexOfFirst { it.deck.id == current.deckId }
                if (idx > 0) {
                    TreeStepResult.MoveTo(TreeFocusTarget.Node(siblings[idx - 1].deck.id))
                } else if (parentId != null) {
                    val firstSession = sortedSessionsByDeck[parentId]?.firstOrNull()
                    if (firstSession != null) TreeStepResult.MoveTo(TreeFocusTarget.Session(parentId, firstSession.id))
                    else TreeStepResult.Stay
                } else {
                    TreeStepResult.Stay
                }
            }
        }
    }
}

/** Keyboard focus target inside Panes ([DeckHierarchyColumns]). */
internal sealed class PanesFocusTarget {
    /** 0-based logical column level (`0` = root list, `d >= 1` = `selectedPath[d - 1]`). */
    abstract val level: Int

    /** The drilled-in column's own header card (`level >= 1`). */
    data class Header(override val level: Int, val deckId: String) : PanesFocusTarget()

    /** An inline saved session tile under the drilled-in column header (`level >= 1`). */
    data class Session(override val level: Int, val ownerDeckId: String, val sessionId: String) : PanesFocusTarget()

    /** A child deck/set row inside column [level]'s list. */
    data class Child(override val level: Int, val deckId: String) : PanesFocusTarget()
}

/** Result of a single arrow-key step in Panes mode. */
internal sealed class PanesStepResult {
    data class MoveTo(val target: PanesFocusTarget) : PanesStepResult()
    /** Open [childDeckId] at [fromLevel] (setting `selectedPath[fromLevel] = childDeckId`) and move focus into `fromLevel + 1`. */
    data class OpenChild(val fromLevel: Int, val childDeckId: String) : PanesStepResult()
    /** Pop the deepest pane on `selectedPath` and focus [parentTarget] afterward (used on Compact or scrolled-off levels). */
    data class PopAndFocus(val parentTarget: PanesFocusTarget) : PanesStepResult()
    data object Stay : PanesStepResult()
}

/**
 * Pure arrow-key navigation for Panes ([DeckHierarchyColumns]):
 * - `UP`/`DOWN` move within the active column (Header ↔ Sessions strip ↔ Child rows).
 * - `RIGHT` opens a focused child row into the next pane (or steps right across session tiles).
 * - `LEFT` steps left across session tiles, or moves focus back to the parent column (without
 *   closing it when visible in Wide Panes, or popping one pane back on Compact).
 */
internal fun stepPanesTreeFocus(
    current: PanesFocusTarget?,
    direction: TileNavDirection,
    selectedPath: List<String>,
    visibleLevels: List<Int>,
    maxVisiblePanes: Int,
    childrenOf: (String?) -> List<DeckWithCards>,
    sortedSessionsOf: (String) -> List<ActiveSession>
): PanesStepResult {
    val rootChildren = childrenOf(null)
    if (rootChildren.isEmpty()) return PanesStepResult.Stay

    fun ownerDeckIdFor(level: Int): String? = if (level == 0) null else selectedPath.getOrNull(level - 1)

    fun verticalItemsFor(level: Int): List<PanesFocusTarget> {
        val ownerId = ownerDeckIdFor(level)
        val children = childrenOf(ownerId)
        return buildList {
            if (ownerId != null) {
                add(PanesFocusTarget.Header(level, ownerId))
                val firstSession = sortedSessionsOf(ownerId).firstOrNull()
                if (firstSession != null) {
                    add(PanesFocusTarget.Session(level, ownerId, firstSession.id))
                }
            }
            children.forEach { add(PanesFocusTarget.Child(level, it.deck.id)) }
        }
    }

    if (current == null) {
        val startLevel = visibleLevels.lastOrNull() ?: 0
        val startItems = verticalItemsFor(startLevel)
        val firstChild = startItems.firstOrNull { it is PanesFocusTarget.Child } ?: startItems.firstOrNull()
        return if (firstChild != null) PanesStepResult.MoveTo(firstChild) else PanesStepResult.Stay
    }

    val activeLevel = current.level
    val items = verticalItemsFor(activeLevel)
    if (items.isEmpty()) return PanesStepResult.Stay

    fun indexInColumn(): Int = when (current) {
        is PanesFocusTarget.Header -> items.indexOfFirst { it is PanesFocusTarget.Header }
        is PanesFocusTarget.Session -> items.indexOfFirst { it is PanesFocusTarget.Session }
        is PanesFocusTarget.Child -> items.indexOfFirst { it is PanesFocusTarget.Child && it.deckId == current.deckId }
    }

    return when (direction) {
        TileNavDirection.DOWN -> {
            val idx = indexInColumn()
            if (idx in 0 until items.lastIndex) PanesStepResult.MoveTo(items[idx + 1])
            else PanesStepResult.Stay
        }
        TileNavDirection.UP -> {
            val idx = indexInColumn()
            if (idx > 0) PanesStepResult.MoveTo(items[idx - 1])
            else PanesStepResult.Stay
        }
        TileNavDirection.RIGHT -> when (current) {
            is PanesFocusTarget.Session -> {
                val list = sortedSessionsOf(current.ownerDeckId)
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx in 0 until list.lastIndex) {
                    PanesStepResult.MoveTo(PanesFocusTarget.Session(activeLevel, current.ownerDeckId, list[idx + 1].id))
                } else {
                    PanesStepResult.Stay
                }
            }
            is PanesFocusTarget.Child -> {
                // If this child is ALREADY open as the next visible pane, move focus straight into it;
                // otherwise open it as the next pane and move focus into it.
                val nextLevel = activeLevel + 1
                if (selectedPath.getOrNull(activeLevel) == current.deckId && nextLevel in visibleLevels) {
                    val nextItems = verticalItemsFor(nextLevel)
                    val target = nextItems.firstOrNull { it is PanesFocusTarget.Child } ?: nextItems.firstOrNull()
                    if (target != null) PanesStepResult.MoveTo(target) else PanesStepResult.Stay
                } else {
                    PanesStepResult.OpenChild(fromLevel = activeLevel, childDeckId = current.deckId)
                }
            }
            is PanesFocusTarget.Header -> {
                val nextLevel = activeLevel + 1
                if (nextLevel in visibleLevels) {
                    val nextItems = verticalItemsFor(nextLevel)
                    val target = nextItems.firstOrNull { it is PanesFocusTarget.Child } ?: nextItems.firstOrNull()
                    if (target != null) PanesStepResult.MoveTo(target) else PanesStepResult.Stay
                } else {
                    PanesStepResult.Stay
                }
            }
        }
        TileNavDirection.LEFT -> when (current) {
            is PanesFocusTarget.Session -> {
                val list = sortedSessionsOf(current.ownerDeckId)
                val idx = list.indexOfFirst { it.id == current.sessionId }
                if (idx > 0) {
                    PanesStepResult.MoveTo(PanesFocusTarget.Session(activeLevel, current.ownerDeckId, list[idx - 1].id))
                } else {
                    PanesStepResult.MoveTo(PanesFocusTarget.Header(activeLevel, current.ownerDeckId))
                }
            }
            is PanesFocusTarget.Header, is PanesFocusTarget.Child -> {
                if (activeLevel == 0) {
                    PanesStepResult.Stay
                } else {
                    val parentLevel = activeLevel - 1
                    val parentSelectedId = selectedPath.getOrNull(parentLevel)
                    if (maxVisiblePanes > 1 && parentLevel in visibleLevels && parentSelectedId != null) {
                        PanesStepResult.MoveTo(PanesFocusTarget.Child(parentLevel, parentSelectedId))
                    } else if (parentSelectedId != null) {
                        PanesStepResult.PopAndFocus(PanesFocusTarget.Child(parentLevel, parentSelectedId))
                    } else {
                        PanesStepResult.Stay
                    }
                }
            }
        }
    }
}
