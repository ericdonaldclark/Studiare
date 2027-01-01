package net.ericclark.studiare.screens.UI_Components

/**
 * Keyboard focus target inside Study Hub ([net.ericclark.studiare.screens.Screens.StudyModeSelectionScreen]):
 * - [Preset] targets a [SessionPresetCard] in the Presets carousel.
 * - [Session] targets a [SessionTile] in any Session carousel or the flat Session grid.
 */
internal sealed class StudyHubFocusTarget {
    data class Preset(val presetId: String) : StudyHubFocusTarget()
    data class Session(val sessionId: String) : StudyHubFocusTarget()
}

/** Outcome of stepping focus inside Study Hub, including a left-edge handoff for 2-column split. */
internal sealed class StudyHubNavResult {
    data class MoveTo(val target: StudyHubFocusTarget) : StudyHubNavResult()
    data object BoundaryLeft : StudyHubNavResult()
    data object Stay : StudyHubNavResult()
}

/**
 * Pure 2D row-based navigation across Study Hub's visible tile rows (Presets carousel, Category /
 * Mode session carousels, or visual rows of the flat [SessionTileGrid]):
 * - `LEFT` / `RIGHT` move within the active row; `LEFT` at column 0 (or on an empty Study Hub)
 *   emits [StudyHubNavResult.BoundaryLeft] so 2-column split hands focus back to Column 1.
 * - `UP` / `DOWN` jump directly between visible tile rows, clamping to the target row's last item.
 */
internal fun stepStudyHubFocus(
    current: StudyHubFocusTarget?,
    direction: TileNavDirection,
    rows: List<List<StudyHubFocusTarget>>
): StudyHubNavResult {
    val nonEmptyRows = rows.filter { it.isNotEmpty() }
    if (nonEmptyRows.isEmpty()) {
        return if (direction == TileNavDirection.LEFT) StudyHubNavResult.BoundaryLeft else StudyHubNavResult.Stay
    }
    if (current == null) {
        return if (direction == TileNavDirection.LEFT) {
            StudyHubNavResult.BoundaryLeft
        } else {
            StudyHubNavResult.MoveTo(nonEmptyRows.first().first())
        }
    }

    var rowIdx = -1
    var colIdx = -1
    for (r in nonEmptyRows.indices) {
        val c = nonEmptyRows[r].indexOf(current)
        if (c >= 0) {
            rowIdx = r
            colIdx = c
            break
        }
    }
    if (rowIdx < 0) {
        return StudyHubNavResult.MoveTo(nonEmptyRows.first().first())
    }

    val row = nonEmptyRows[rowIdx]
    return when (direction) {
        TileNavDirection.RIGHT -> {
            if (colIdx < row.lastIndex) StudyHubNavResult.MoveTo(row[colIdx + 1])
            else StudyHubNavResult.Stay
        }
        TileNavDirection.LEFT -> {
            if (colIdx > 0) StudyHubNavResult.MoveTo(row[colIdx - 1])
            else StudyHubNavResult.BoundaryLeft
        }
        TileNavDirection.DOWN -> {
            if (rowIdx < nonEmptyRows.lastIndex) {
                val nextRow = nonEmptyRows[rowIdx + 1]
                StudyHubNavResult.MoveTo(nextRow[colIdx.coerceAtMost(nextRow.lastIndex)])
            } else {
                StudyHubNavResult.Stay
            }
        }
        TileNavDirection.UP -> {
            if (rowIdx > 0) {
                val prevRow = nonEmptyRows[rowIdx - 1]
                StudyHubNavResult.MoveTo(prevRow[colIdx.coerceAtMost(prevRow.lastIndex)])
            } else {
                StudyHubNavResult.Stay
            }
        }
    }
}
