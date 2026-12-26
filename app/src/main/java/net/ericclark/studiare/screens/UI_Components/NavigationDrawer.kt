package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.Color
import net.ericclark.studiare.R
import net.ericclark.studiare.data.ActiveSession
import net.ericclark.studiare.data.StudyCategory
import net.ericclark.studiare.data.displayCategory

/** The icon associated with a study category — used both for [sessionModeIcon] (saved-session
 * tiles) and directly wherever a category itself needs representing, e.g. the create-session
 * screen's category-selection chips. */
fun categoryIcon(category: StudyCategory): ImageVector = when (category) {
    StudyCategory.GUIDED -> Icons.Default.SmartToy
    StudyCategory.GAMES -> Icons.Default.SportsEsports
    StudyCategory.LEARN -> Icons.Default.School
    StudyCategory.QUIZ -> Icons.Default.Quiz
    StudyCategory.PRACTICE -> Icons.AutoMirrored.Filled.MenuBook
}

/** Icon shown in place of a play button on a saved session tile, keyed off which tab it's from. */
fun sessionModeIcon(session: net.ericclark.studiare.data.ActiveSession): ImageVector = categoryIcon(session.displayCategory())

fun sessionModeDescription(session: net.ericclark.studiare.data.ActiveSession): String = when (session.displayCategory()) {
    StudyCategory.GUIDED -> "Guided"
    StudyCategory.GAMES -> "Game"
    StudyCategory.LEARN -> "Learn"
    StudyCategory.QUIZ -> "Quiz"
    StudyCategory.PRACTICE -> "Practice"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReversedActionButton(icon: ImageVector, text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) MaterialTheme.colorScheme.onPrimary else Color.Transparent

    ElevatedCard(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = Modifier.border(if (isFocused) 6.dp else 0.dp, borderColor, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        // disabledElevation = 0.dp — a transparent container (see disabledContainerColor below)
        // would otherwise still cast a faint drop shadow at the default disabled elevation,
        // outlining a box-shaped artifact around the dimmed text/icon instead of disappearing.
        elevation = CardDefaults.elevatedCardElevation(disabledElevation = 0.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // Was primary/onPrimary both multiplied by the same 0.4 alpha, which blends both the
            // background AND the text/icon toward the same backdrop color at the same rate — as
            // the backdrop gets lighter (light mode) the two converge on each other instead of
            // staying apart, so "Resume/Restart Last Session" read as nearly blank.
            //
            // Material's own disabled-button convention (12%-alpha onSurface container) looked
            // right in dark mode but read as a stray gray pill behind the text in light mode,
            // since 12% black over a near-white backdrop is still visible enough to look like a
            // deliberate extra background rather than "disabled." Fully transparent instead — the
            // dimmed content color alone (38% onSurface) is what actually communicates "disabled"
            // here, consistent in both themes, and it still sits on the same card backdrop as the
            // enabled Edit/New Session buttons rather than a filled pill of its own.
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = text, modifier = Modifier.size(20.dp), tint = LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current)
        }
    }
}

/**
 * Compact metadata subtitle rendered beneath a deck/set title across all three Tree layouts
 * (Vertical, Horizontal, Panes) and the drilled-in Panes column header. Displays
 * `"N Sets · M Cards"` when [setCount] > 0, or just `"M Cards"` for leaf nodes (hiding `0 Sets`),
 * followed by a small inline pin icon when [isPinned] is true.
 */
@Composable
internal fun TreeNodeMetaSubtitle(
    cardCount: Int,
    setCount: Int,
    isPinned: Boolean,
    modifier: Modifier = Modifier
) {
    val cardsLabel = pluralStringResource(R.plurals.cards_count, cardCount, cardCount)
    val metaText = if (setCount > 0) {
        val setsLabel = pluralStringResource(R.plurals.sets_count, setCount, setCount)
        stringResource(R.string.tree_sets_and_cards_format, setsLabel, cardsLabel)
    } else {
        cardsLabel
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isPinned) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
