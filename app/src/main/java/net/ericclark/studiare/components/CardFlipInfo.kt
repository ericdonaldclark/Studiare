package net.ericclark.studiare.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.ericclark.studiare.R
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.data.CardEditorState
import net.ericclark.studiare.data.CardFlag
import net.ericclark.studiare.data.asString
import net.ericclark.studiare.screens.UI_Components.InfoCardGroup
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared wrapper for both editors' per-card UI: a static top row (card-number chip, optional
 * front-face-only extras, and an Info/Flip toggle icon) above a content area that flips in place
 * between [frontContent] and [infoContent] — a 3D rotation on the content only (the top row never
 * rotates, so the toggle control stays legible mid-flip), resizing to whichever face is current.
 */
@Composable
fun FlippableCardShell(
    cardNumber: Int,
    totalCards: Int,
    showInfo: Boolean,
    onToggleInfo: () -> Unit,
    modifier: Modifier = Modifier,
    showToggleButton: Boolean = true,
    /** False for the Bulk Editor's trailing blank placeholder card — "N of M" doesn't mean anything until it's a real card. */
    showCardNumberChip: Boolean = true,
    contentTopSpacing: androidx.compose.ui.unit.Dp? = null,
    /** [CardTile]'s grid keeps the info/flip toggle compact (28dp); [CardEditor] matches it to its
     * other top-row buttons (delete, pin), which use IconButton's own default size. */
    toggleButtonModifier: Modifier = Modifier.size(28.dp),
    frontTopBarExtra: @Composable RowScope.() -> Unit = {},
    frontContent: @Composable BoxScope.() -> Unit,
    infoContent: @Composable BoxScope.() -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val animateFlip = net.ericclark.studiare.ui.theme.LocalCardFlipAnimated.current
    val rotation by animateFloatAsState(
        targetValue = if (showInfo) 180f else 0f,
        animationSpec = if (animateFlip) spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow) else androidx.compose.animation.core.snap(),
        label = "cardFlip"
    )

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showCardNumberChip) {
                SuggestionChip(
                    onClick = onToggleInfo,
                    label = { Text(stringResource(R.string.blank_of_blank, cardNumber, totalCards)) },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    border = null
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (!showInfo) {
                frontTopBarExtra()
            }
            if (showToggleButton) {
                TooltipIconButton(
                    description = if (showInfo) getText(R.string.flip_card) else getText(R.string.card_info),
                    onClick = onToggleInfo,
                    modifier = toggleButtonModifier
                ) {
                    Icon(
                        imageVector = if (showInfo) Icons.Default.Flip else Icons.Default.Info,
                        contentDescription = if (showInfo) getText(R.string.flip_card) else getText(R.string.card_info),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(contentTopSpacing ?: dimensions.spacingSmall))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
                .animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        ) {
            if (rotation < 90f) {
                frontContent()
            } else {
                Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                    infoContent()
                }
            }
        }
    }
}

/** One row in [CardMetadataContent]'s info groups — [tertiary] mirrors the difficulty-highlight
 * color [InfoCardGroup]'s `rowValueColor` otherwise has no per-entry data to key off of. */
private data class MetadataEntry(val label: String, val value: String, val tertiary: Boolean = false)

/**
 * The flip-card's info face: every metadata field we have on a card, read-only, grouped the same
 * way as Settings' About/Info pages ([InfoCardGroup] — a plain section label over a stack of
 * individually-rounded cards). Reused by both Simple Editor's [CardEditorState] (converted fresh
 * from the persisted `Card` for display) and Bulk Editor's live editing [CardEditorState].
 */
@Composable
fun CardMetadataContent(cardState: CardEditorState) {
    val dimensions = LocalStudiareDimensions.current
    val dateFormat = remember { SimpleDateFormat("MM/dd/yy 'at' h:mm a", Locale.getDefault()) }

    val mainEntries = buildList {
        add(MetadataEntry(getText(R.string.date_created), dateFormat.format(Date(cardState.createdAt.value))))
        add(MetadataEntry(getText(R.string.last_updated), dateFormat.format(Date(cardState.updatedAt.value))))
        add(MetadataEntry(getText(R.string.times_reviewed), "${cardState.reviewedCount.value}"))
        val correct = cardState.gradedAttempts.value.size - cardState.incorrectAttempts.value.size
        add(MetadataEntry(getText(R.string.correct), "$correct"))
        add(MetadataEntry(getText(R.string.incorrect), "${cardState.incorrectAttempts.value.size}"))
        cardState.absoluteDueDate.value?.let { add(MetadataEntry(getText(R.string.due_date), dateFormat.format(Date(it)))) }
        add(MetadataEntry(getText(R.string.difficulty), "${cardState.difficulty.value.value}", tertiary = true))
        add(MetadataEntry(getText(R.string.known_label), if (cardState.isKnown.value) getText(R.string.yes) else getText(R.string.no)))
        if (cardState.isSuspended.value) {
            add(MetadataEntry(getText(R.string.suspended), getText(R.string.yes)))
        }
        if (cardState.flag.value != CardFlag.NONE) {
            add(MetadataEntry(getText(R.string.card_flag_label), cardState.flag.value.asString()))
        }
        if (cardState.lastReviewDurationMs.value > 0) {
            val seconds = (cardState.lastReviewDurationMs.value / 1000).toInt()
            add(MetadataEntry(getText(R.string.review_duration_label), stringResource(R.string.review_duration_seconds_format, seconds)))
        }
    }

    val fsrsEntries = cardState.fsrsState.value?.let { state ->
        buildList {
            add(MetadataEntry(getText(R.string.fsrs_state_label), state.asString()))
            cardState.fsrsStability.value?.let { add(MetadataEntry(getText(R.string.fsrs_stability_label), "%.2f".format(it))) }
            cardState.fsrsDifficulty.value?.let { add(MetadataEntry(getText(R.string.fsrs_difficulty_label), "%.2f".format(it), tertiary = true)) }
            cardState.fsrsElapsedDays.value?.let { add(MetadataEntry(getText(R.string.fsrs_elapsed_days_label), "%.1f".format(it))) }
            cardState.fsrsScheduledDays.value?.let { add(MetadataEntry(getText(R.string.fsrs_scheduled_days_label), "%.1f".format(it))) }
            cardState.fsrsLastReview.value?.let { add(MetadataEntry(getText(R.string.fsrs_last_review_label), dateFormat.format(Date(it)))) }
            add(MetadataEntry(getText(R.string.fsrs_lapses_label), "${cardState.fsrsLapses.value}"))
        }
    }

    Column {
        Text(
            cardState.front.value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = dimensions.paddingMedium)
        )
        Spacer(Modifier.height(dimensions.spacingMedium))

        InfoCardGroup(
            title = getText(R.string.card_info_section_title),
            rows = mainEntries.map { it.label to it.value },
            rowValueColor = { index -> if (mainEntries[index].tertiary) MaterialTheme.colorScheme.tertiary else Color.Unspecified }
        )

        fsrsEntries?.let { entries ->
            Spacer(Modifier.height(dimensions.spacingLarge))
            InfoCardGroup(
                title = getText(R.string.fsrs_section_title),
                rows = entries.map { it.label to it.value },
                rowValueColor = { index -> if (entries[index].tertiary) MaterialTheme.colorScheme.tertiary else Color.Unspecified }
            )
        }
    }
}
