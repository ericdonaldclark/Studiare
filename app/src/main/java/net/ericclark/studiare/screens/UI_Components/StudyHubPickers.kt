package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.*
import net.ericclark.studiare.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import net.ericclark.studiare.components.AudioServiceManager
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.*
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.lazy.itemsIndexed
import net.ericclark.studiare.screens.*
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.emptyStateBadgeShape
import net.ericclark.studiare.components.getText
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.screens.Screens.StudyModeSelectionScreen

/**
 * The "pick a category" content: a title/subtitle followed by one button per [StudyCategory] plus
 * Guided (FSRS), each with a short description underneath. Shared by the Study Hub's empty state
 * (title="No Active Sessions" + a subtitle) and the full-page dialog the FAB opens once sessions
 * already exist (title="Pick a Category", no subtitle) — see [StudyModeSelectionScreen].
 */
@Composable
fun CategoryPickerContent(
    title: String,
    subtitle: String?,
    onCategorySelected: (StudyCategory) -> Unit,
    onGuidedSelected: () -> Unit,
    enableNumberShortcuts: Boolean = true,
    focusedCategoryIndex: Int? = null,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val effectiveFocusedIndex = if (LocalDockedSheetHasFocus.current) null else focusedCategoryIndex
    val buttonShape = RoundedCornerShape(dimensions.cornerRadiusButton)
    val primaryFocusBorderColor = MaterialTheme.colorScheme.primary
    val filledFocusBorderColor = MaterialTheme.colorScheme.surfaceContainerLowest
    fun categoryFocusModifier(index: Int, isFilledPrimary: Boolean = false): Modifier =
        if (effectiveFocusedIndex == index) {
            if (isFilledPrimary) {
                Modifier
                    .border(3.dp, primaryFocusBorderColor, buttonShape)
                    .padding(3.dp)
                    .border(2.dp, filledFocusBorderColor, buttonShape)
            } else {
                Modifier.border(3.dp, primaryFocusBorderColor, buttonShape)
            }
        } else Modifier
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val buttonColumnWidth = (maxWidth * (2f / 3f)).coerceAtLeast(280.dp).coerceAtMost(maxWidth)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Only the Study Hub's actual empty state (title + subtitle) gets a badge — the
            // "Pick a Category" dialog shares this composable but has no subtitle, and isn't
            // an empty state.

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (subtitle != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(32.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(buttonColumnWidth)
            ) {
            FilledTonalButton(
                onClick = { onCategorySelected(StudyCategory.LEARN) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(categoryFocusModifier(0))
                    .let { m -> if (enableNumberShortcuts) m.withShortcut(Key.One, "1") { onCategorySelected(StudyCategory.LEARN) } else m },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Text(
                        text = getText(R.string.category_learn),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = getText(R.string.category_learn_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            FilledTonalButton(
                onClick = { onCategorySelected(StudyCategory.PRACTICE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(categoryFocusModifier(1))
                    .let { m -> if (enableNumberShortcuts) m.withShortcut(Key.Two, "2") { onCategorySelected(StudyCategory.PRACTICE) } else m },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Text(
                        text = getText(R.string.category_practice),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = getText(R.string.category_practice_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            FilledTonalButton(
                onClick = { onCategorySelected(StudyCategory.QUIZ) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(categoryFocusModifier(2))
                    .let { m -> if (enableNumberShortcuts) m.withShortcut(Key.Three, "3") { onCategorySelected(StudyCategory.QUIZ) } else m },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Quiz,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Text(
                        text = getText(R.string.category_quiz),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = getText(R.string.category_quiz_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            FilledTonalButton(
                onClick = { onCategorySelected(StudyCategory.GAMES) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(categoryFocusModifier(3))
                    .let { m -> if (enableNumberShortcuts) m.withShortcut(Key.Four, "4") { onCategorySelected(StudyCategory.GAMES) } else m },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.SportsEsports,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Text(
                        text = getText(R.string.category_game),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = getText(R.string.category_game_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onGuidedSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(categoryFocusModifier(4, isFilledPrimary = true))
                    .let { m -> if (enableNumberShortcuts) m.withShortcut(Key.Five, "5") { onGuidedSelected() } else m },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    Text(
                        text = getText(R.string.spaced_repetition_label),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = getText(R.string.category_smart_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            }
        }
    }
}

/**
 * The HD-voice language picker's content only - no [AnimatedDialog]/[Card]/padding chrome of its
 * own, so it can be embedded inside `SessionSetupFlow.kt`'s shared dialog shell alongside the
 * other setup steps (its only caller today). [onClose] is gone: the shared host owns the
 * surrounding dialog's back/scrim dismiss, not this content. [isLastStep] decides whether the
 * primary button reads "Start session" (nothing left to address) or "Next" (more steps follow) -
 * either way it calls [onProceed], which only actually starts the session on the last step.
 */
@Composable
fun HdLanguageSelectionDialogContent(
    languages: List<String>,
    downloadedLanguages: Set<String>,
    languageSizes: Map<String, String>,
    voiceDownload: AudioServiceManager.VoiceDownloadProgress?,
    onDownload: (List<String>) -> Unit,
    onCancelDownload: () -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    isLastStep: Boolean,
    onProceed: () -> Unit,
    onDismissForThese: () -> Unit,
    onDismissForAll: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    // New (not yet downloaded) languages start selected
    val selectedLanguages = remember {
        mutableStateListOf<String>().apply {
            addAll(languages.filter {
                !downloadedLanguages.contains(
                    it
                )
            })
        }
    }
    val busy = voiceDownload != null

    Column {
        Text(
            getText(R.string.download_hd_languages_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            getText(R.string.download_hd_languages_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(dimensions.spacingMedium))

        LazyColumn(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .clip(RoundedCornerShape(dimensions.cornerRadiusMedium))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            itemsIndexed(languages) { index, code ->
                val isDownloaded = downloadedLanguages.contains(code)
                val isDownloadingThis = voiceDownload?.language == code
                val name = try {
                    Locale(code).displayLanguage.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(
                            Locale.getDefault()
                        ) else it.toString()
                    }
                } catch (e: Exception) {
                    code
                }
                VoiceLanguageRow(
                    languageName = name,
                    sizeText = languageSizes[code] ?: "?",
                    isDownloaded = isDownloaded,
                    isDownloading = isDownloadingThis,
                    isQueued = voiceDownload?.queued?.contains(code) == true,
                    progress = if (isDownloadingThis) voiceDownload?.fraction ?: 0f else 0f,
                    onDownload = { onDownload(listOf(code)) },
                    onCancel = onCancelDownload,
                    leading = if (!isDownloaded) {
                        {
                            Checkbox(
                                checked = selectedLanguages.contains(code),
                                enabled = !busy,
                                onCheckedChange = { checked ->
                                    if (checked) selectedLanguages.add(code) else selectedLanguages.remove(
                                        code
                                    )
                                }
                            )
                        }
                    } else null
                )
                if (index < languages.size - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }

        Spacer(Modifier.height(dimensions.spacingMedium))

        // While a download runs, Cancel stops it at once and keeps nothing; otherwise download what's selected
        if (busy) {
            OutlinedButton(
                onClick = onCancelDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .withShortcut(Key.C, "C", centerOnTarget = true) { onCancelDownload() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) { Text(getText(R.string.cancel_downloads)) }
        } else {
            val canDownload = selectedLanguages.isNotEmpty()
            Button(
                onClick = { onDownload(selectedLanguages.toList()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .let {
                        if (canDownload) it.withShortcut(Key.W, "W", centerOnTarget = true) { onDownload(selectedLanguages.toList()) }
                        else it
                    },
                enabled = canDownload,
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) { Text(getText(R.string.download_selected)) }
        }
        Spacer(Modifier.height(dimensions.spacingSmall))
        OutlinedButton(
            onClick = onDismissForThese,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .withShortcut(Key.D, "D", centerOnTarget = true) { onDismissForThese() },
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(getText(R.string.dismiss_these_languages)) }
        Spacer(Modifier.height(dimensions.spacingSmall))
        OutlinedButton(
            onClick = onDismissForAll,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .withShortcut(Key.A, "A", centerOnTarget = true) { onDismissForAll() },
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) { Text(getText(R.string.dismiss_all_languages)) }

        Spacer(Modifier.height(dimensions.spacingMedium))
        Text(
            getText(R.string.voice_settings_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(dimensions.spacingMedium))

        // Back (only once there's a previous step) stays bottom-left; "Start session"
        // only reads that way on the actual last step, otherwise this just moves on to
        // the next pending one. A download in progress keeps going either way.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (canGoBack) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.withShortcut(Key.B, "B") { onBack() }
                ) { Text(getText(R.string.back)) }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            Button(
                onClick = onProceed,
                modifier = Modifier.withCtrlShortcut(
                    Key.Enter,
                    "Ctrl+↵",
                    aliasKeys = listOf(Key.NumPadEnter)
                ) { onProceed() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) {
                // Clarifies that proceeding without downloading or dismissing isn't a permanent
                // choice - unlike the two Dismiss buttons above, this one asks again next time.
                Text("${getText(if (isLastStep) R.string.start_session else R.string.next)} (${getText(R.string.skip_for_now)})")
            }
        }


    }
}
