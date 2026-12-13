package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.Color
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
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // Was primary/onPrimary both multiplied by the same 0.4 alpha, which blends both the
            // background AND the text/icon toward the same backdrop color at the same rate — as
            // the backdrop gets lighter (light mode) the two converge on each other instead of
            // staying apart, so "Resume/Restart Last Session" read as nearly blank. Material's own
            // disabled-button convention instead keeps the container a faint, mostly-transparent
            // onSurface tint and the content a stronger, legible one (12%/38%), so there's always
            // a real gap between them regardless of what's behind the card.
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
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
