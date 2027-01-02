package net.ericclark.studiare.screens.UI_Components

import net.ericclark.studiare.StudiareSwitch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import net.ericclark.studiare.ui.theme.pressSquish
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.CountPicker
import net.ericclark.studiare.EditableStepperPill
import net.ericclark.studiare.DialogSection
import net.ericclark.studiare.R
import net.ericclark.studiare.ShortcutScreen
import net.ericclark.studiare.TooltipIconButton
import net.ericclark.studiare.TooltipFilledTonalIconButton
import net.ericclark.studiare.PresetChips
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.data.*
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.screens.Dialogs.CreateStudySessionDialog

/*
 * Mode options: every user-facing option a session mode can have, declared once here and rendered by
 * both the session creation screen (CreateStudySessionScreen) and Settings → Mode Defaults.
 *
 * To add an option:
 *  1. Add its field to ModeDefaultSettings (data/Values.kt) — that's where storage and JSON live.
 *  2. Add an object below (a SwitchModeOption subclass for a plain on/off, or a ModeOption subclass
 *     for anything else) with its label, the modes it applies to, its fallback, and its control.
 *  3. List it under its study modes in the `_modes:` key of mode-options.yaml. Both screens pick it up from there.
 */

/** What a control needs beyond its own value. */
class ModeOptionContext(
    /** Upper bound for a difficulty's count stepper (the session dialog passes what its filters leave). */
    val maxForDifficulty: (Int) -> Int,
    /** Total cards the current filters leave; only used for summaries in the session dialog. */
    val availableCardsCount: Int = 0,
    /** How many cards this session will actually use once difficulty weighting/the card-count
     *  picker are applied - [availableCardsCount] is the filtered *pool*, this is what's actually
     *  going in the session. Defaults to [availableCardsCount] for every context built before that
     *  distinction mattered (Settings → Mode Defaults, the in-session options editor). Used by
     *  [TimedSession] to suggest a duration from the session's real card count, not the pool size. */
    val sessionCardCount: Int = availableCardsCount,
    /**
     * The category being configured — some defaults differ by category (e.g. Typing's length hint),
     * and the `_modes` registry itself is keyed by (category, mode) pair. In a running session this
     * is derived from [StudyState.currentCategory] rather than stored directly.
     */
    val category: StudyCategory,
    /** The mode being configured — lets a shared option (e.g. "require confirm tap") resolve a
     *  per-(category, mode) default override without every option needing this, only the few that do. */
    val mode: SessionMode,
    /**
     * The active deck's own "Default Prompt Side" strategy, when a specific deck is in scope (session
     * creation, the live in-session options editor). Null in Settings → Mode Defaults, which has no
     * deck to resolve against — [PromptSide] uses this nullness to decide which of its two control
     * layouts to render.
     */
    val deckDefaultPromptSide: CardSide? = null
)

/**
 * Whether an option can be changed from a running session's settings button.
 * LIVE: takes effect immediately or on the next card. START_ONLY: the session builds what it needs at
 * start (answer choices, memory board, crossword grid, difficulty mix), so it isn't offered mid-session.
 */
enum class SessionEdit { LIVE, START_ONLY }

abstract class ModeOption(
    val labelRes: Int,
    /** In the session dialog, shown as its own collapsible section instead of inside Mode Settings. */
    val dialogSection: Boolean = false,
    val sessionEdit: SessionEdit = SessionEdit.LIVE
) {
    val id: String get() = this::class.java.simpleName

    /** Whether this option is listed for [mode] under [category] in the mode-options YAML (`_modes`). */
    fun appliesTo(category: StudyCategory, mode: SessionMode): Boolean = id in ModeOptionLayout.optionIdsFor(category, mode)

    /** Subtitle for the dialog section while collapsed. */
    @Composable
    open fun summary(values: ModeDefaultSettings, context: ModeOptionContext): String? = null

    /**
     * A static explainer for [dialogSection] options (Difficulty Weighting, Timed Session,
     * Continuous Session) - shown directly under the title in [DialogSection]'s own header
     * (tightly, in the same column as the title, exactly like [SwitchModeOption]'s title+description
     * pair) by [ModeOptionDialogSections], and explicitly by Settings → Mode Defaults, which renders
     * [Control] with no [DialogSection] wrapper at all. Not read anywhere [Control] renders its own
     * description already (every non-dialogSection option) - null for those.
     */
    open val explainerRes: Int? = null

    /**
     * Whether this option should be shown at all, given the other current option values — e.g. an
     * auto-advance delay stepper only makes sense while its paired auto-advance switch is on.
     * Defaults to always visible.
     */
    open fun isVisible(values: ModeDefaultSettings): Boolean = true

    /**
     * Non-null shows a Switch in this [dialogSection]'s header (see [DialogSection]'s own
     * `switchChecked`/`onSwitchChange`), so a section with its own on/off state (Difficulty
     * Weighting, Timed Session) can be turned on without expanding it first. Null (the default) for
     * every section without such a state - it just won't show a header switch.
     */
    open fun headerSwitchValue(values: ModeDefaultSettings): Boolean? = null

    /** Applies the header switch's new value; only ever called when [headerSwitchValue] is non-null. */
    open fun withHeaderSwitchValue(values: ModeDefaultSettings, context: ModeOptionContext, enabled: Boolean): ModeDefaultSettings = values

    /** The control itself. [values] are the current settings; [onChange] receives the full new set. */
    @Composable
    abstract fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit)

    /**
     * Copies this option's own stored value from [source] into [target], leaving every other field in
     * [target] untouched. Used by Settings → Mode Defaults' "apply to all categories"/"apply everywhere
     * this option appears" actions, which otherwise have no way to mutate a (category, mode) pair's
     * stored defaults they aren't currently viewing.
     */
    abstract fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings): ModeDefaultSettings
}

/** A plain on/off option: a label, a description, and a switch. */
abstract class SwitchModeOption(
    labelRes: Int,
    private val descriptionRes: Int,
    sessionEdit: SessionEdit = SessionEdit.LIVE
) : ModeOption(labelRes, sessionEdit = sessionEdit) {
    abstract fun valueIn(values: ModeDefaultSettings): Boolean
    abstract fun withValue(values: ModeDefaultSettings, value: Boolean): ModeDefaultSettings

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(descriptionRes), valueIn(values)) { onChange(withValue(values, it)) }
    }

    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings): ModeDefaultSettings =
        withValue(target, valueIn(source))
}

/** Flush-left on/off row (title, description, switch). No ListItem inset, so it lines up with the other controls. */
@Composable
private fun ModeSwitchRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = dimensions.paddingSmall)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StudiareSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Title directly above its description, no gap between them - same sizing/positioning as
 *  [ModeSwitchRow]'s own title+description pair, for every non-switch option's Control() that
 *  needs the same "name, then explainer" header before its own picker/stepper/slider. */
@Composable
private fun ModeOptionHeader(title: String, description: String) {
    Column {
        Text(title)
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * -/+ stepper with a tonal value indicator, shared by the stepper options. The value pill
 * ([EditableStepperPill], shared with [CountPicker] and Settings' backup-interval stepper) can
 * also be tapped to type a value directly — [onTextCommit] receives the raw typed text (digits
 * only, plus `.` when [allowDecimal]) and owns parsing/clamping, since callers range over both
 * `Int` and `Double` fields with very different step sizes.
 */
@Composable
private fun ValueStepper(
    valueText: String,
    canDecrease: Boolean, onDecrease: () -> Unit,
    canIncrease: Boolean, onIncrease: () -> Unit,
    decreaseDescription: String, increaseDescription: String,
    onTextCommit: (String) -> Unit,
    isValid: (String) -> Boolean = { it.toIntOrNull() != null },
    allowDecimal: Boolean = false
) {
    val dimensions = LocalStudiareDimensions.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        TooltipFilledTonalIconButton(description = decreaseDescription, onClick = onDecrease, enabled = canDecrease) {
            Icon(Icons.Default.Remove, decreaseDescription)
        }
        Spacer(Modifier.width(dimensions.spacingSmall))
        EditableStepperPill(
            valueText = valueText,
            onCommit = onTextCommit,
            isValid = isValid,
            allowDecimal = allowDecimal,
            fontSize = 20.sp,
            // Capped the same way CountPicker caps its own pill: left uncapped, an unweighted
            // Row child still gets the Row's full incoming max width, so the pill's inner
            // fillMaxWidth Box would greedily claim the whole row and crowd the +/- buttons to
            // its far edges instead of sitting snugly between them.
            modifier = Modifier.widthIn(max = 120.dp)
        )
        Spacer(Modifier.width(dimensions.spacingSmall))
        TooltipFilledTonalIconButton(description = increaseDescription, onClick = onIncrease, enabled = canIncrease) {
            Icon(Icons.Default.Add, increaseDescription)
        }
    }
}

object NumberOfAnswers : ModeOption(R.string.answers, sessionEdit = SessionEdit.START_ONLY) {
    fun valueIn(values: ModeDefaultSettings): Int = values.numberOfAnswers ?: ModeOptionDefaults.NUMBER_OF_ANSWERS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(numberOfAnswers = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val answers = valueIn(values)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
        ) {
            ModeOptionHeader(getText(labelRes), getText(R.string.answers_desc))
            ValueStepper(
                valueText = answers.toString(),
                canDecrease = answers > ModeOptionDefaults.NUMBER_OF_ANSWERS_MIN,
                onDecrease = { onChange(values.copy(numberOfAnswers = (answers - ModeOptionDefaults.NUMBER_OF_ANSWERS_STEP).coerceAtLeast(ModeOptionDefaults.NUMBER_OF_ANSWERS_MIN))) },
                canIncrease = answers < ModeOptionDefaults.NUMBER_OF_ANSWERS_MAX,
                onIncrease = { onChange(values.copy(numberOfAnswers = (answers + ModeOptionDefaults.NUMBER_OF_ANSWERS_STEP).coerceAtMost(ModeOptionDefaults.NUMBER_OF_ANSWERS_MAX))) },
                decreaseDescription = getText(R.string.less), increaseDescription = getText(R.string.more),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(numberOfAnswers = it.coerceIn(ModeOptionDefaults.NUMBER_OF_ANSWERS_MIN, ModeOptionDefaults.NUMBER_OF_ANSWERS_MAX))) } }
            )
        }
    }
}

/**
 * Green/red outlines on letters as they're typed. Typing's Practice shows them by default and Quiz doesn't;
 * Anagram shows them. Typing's Learn always shows them, so it isn't offered there.
 */
object ShowCorrectLetters : ModeOption(R.string.show_correct_letters) {
    fun valueIn(values: ModeDefaultSettings, category: StudyCategory?): Boolean =
        values.showCorrectLetters ?: (category != StudyCategory.QUIZ)
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(showCorrectLetters = source.showCorrectLetters)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(R.string.typing_show_correct_letters_desc), valueIn(values, context.category)) {
            onChange(values.copy(showCorrectLetters = it))
        }
    }
}

object MaxMemoryTiles : ModeOption(R.string.memory_tiles, sessionEdit = SessionEdit.START_ONLY) {
    fun valueIn(values: ModeDefaultSettings): Int = values.maxMemoryTiles ?: ModeOptionDefaults.MAX_MEMORY_TILES
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(maxMemoryTiles = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val tiles = valueIn(values)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
        ) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_tiles_desc))
            ValueStepper(
                valueText = "$tiles Tiles",
                canDecrease = tiles > ModeOptionDefaults.MAX_MEMORY_TILES_MIN,
                onDecrease = { onChange(values.copy(maxMemoryTiles = (tiles - ModeOptionDefaults.MAX_MEMORY_TILES_STEP).coerceAtLeast(ModeOptionDefaults.MAX_MEMORY_TILES_MIN))) },
                canIncrease = tiles < ModeOptionDefaults.MAX_MEMORY_TILES_MAX,
                onIncrease = { onChange(values.copy(maxMemoryTiles = (tiles + ModeOptionDefaults.MAX_MEMORY_TILES_STEP).coerceAtMost(ModeOptionDefaults.MAX_MEMORY_TILES_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(maxMemoryTiles = it.coerceIn(ModeOptionDefaults.MAX_MEMORY_TILES_MIN, ModeOptionDefaults.MAX_MEMORY_TILES_MAX))) } }
            )
        }
    }
}

object GridDensity : ModeOption(R.string.grid_density, sessionEdit = SessionEdit.START_ONLY) {
    fun valueIn(values: ModeDefaultSettings): Int = values.gridDensity ?: ModeOptionDefaults.GRID_DENSITY
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(gridDensity = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val density = valueIn(values)
        val densityLabel = when (density) {
            1 -> getText(R.string.sparse); 2 -> getText(R.string.balanced); else -> getText(R.string.compact)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            ModeOptionHeader(getText(labelRes) + ": $densityLabel", getText(R.string.grid_density_desc))
            Slider(
                value = density.toFloat(),
                onValueChange = { onChange(values.copy(gridDensity = it.roundToInt())) },
                valueRange = 1f..3f,
                steps = 1,
                modifier = Modifier.keyboardFocusRing(RoundedCornerShape(LocalStudiareDimensions.current.cornerRadiusMedium))
            )
        }
    }
}

object ShowCorrectWords : SwitchModeOption(R.string.show_correct_words, R.string.show_correct_words_desc, sessionEdit = SessionEdit.START_ONLY) {
    override fun valueIn(values: ModeDefaultSettings) = values.showCorrectWords ?: ModeOptionDefaults.SHOW_CORRECT_WORDS
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(showCorrectWords = value)
}

object FreeformLayout : SwitchModeOption(R.string.vertical_layout, R.string.vertical_layout_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.freeformLayoutVertical ?: ModeOptionDefaults.FREEFORM_LAYOUT_VERTICAL
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(freeformLayoutVertical = value)
}

/**
 * Shown in every mode; its own section in the session dialog. A vertical dropdown of 4 strategies
 * (Auto by Deck / Auto by Card / Front / Back) when a deck is in scope, resolving an unset value to
 * that deck's own "Default Prompt Side"; a 5th "Deck Default" null-sentinel choice is offered instead
 * in Settings → Mode Defaults, which has no deck to resolve against.
 */
object PromptSide : ModeOption(R.string.prompt_side) {
    private val concreteOptions = listOf(CardSide.AUTO_BY_DECK, CardSide.AUTO_BY_CARD, CardSide.FRONT, CardSide.BACK)

    /** Falls back to a hardcoded default, for the few call sites with no [ModeOptionContext]/deck handy. */
    fun valueIn(values: ModeDefaultSettings): CardSide = values.quizPromptSide ?: CardSide.FRONT

    /** Falls back to the active deck's own "Default Prompt Side" when unset, not a hardcoded constant. */
    fun valueIn(values: ModeDefaultSettings, context: ModeOptionContext): CardSide =
        values.quizPromptSide ?: context.deckDefaultPromptSide ?: CardSide.AUTO_BY_DECK

    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(quizPromptSide = source.quizPromptSide)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
        ) {
            ModeOptionHeader(getText(labelRes), getText(R.string.prompt_side_desc))
            if (context.deckDefaultPromptSide != null) {
                ExpressiveDropdownMenuField(
                    options = concreteOptions,
                    selectedOption = valueIn(values, context),
                    optionLabel = { it.asString() },
                    onSelect = { onChange(values.copy(quizPromptSide = it)) }
                )
            } else {
                ExpressiveDropdownMenuField(
                    options = listOf(null) + concreteOptions,
                    selectedOption = values.quizPromptSide,
                    optionLabel = { it?.asString() ?: getText(R.string.prompt_side_deck_default) },
                    onSelect = { onChange(values.copy(quizPromptSide = it)) }
                )
            }
        }
    }
}

/**
 * Shown in every mode; its own section in the session dialog. A switch, then (when on) a 1-5 chip row
 * picking a difficulty and a count stepper for how many cards of that difficulty the session takes.
 * The session dialog caps each count at what its filters leave; Settings lets it go up to 100.
 */
object DifficultyWeighting : ModeOption(R.string.difficulty_weighting, dialogSection = true, sessionEdit = SessionEdit.START_ONLY) {
    fun isWeighted(values: ModeDefaultSettings): Boolean = values.difficultyWeighted ?: false

    private fun storedCounts(values: ModeDefaultSettings): List<Int> =
        values.difficultyCounts?.takeIf { it.size == 5 } ?: DEFAULT_DIFFICULTY_COUNTS

    /** The count for [difficulty], capped by [context]. */
    fun effectiveCountFor(values: ModeDefaultSettings, difficulty: Int, context: ModeOptionContext): Int =
        storedCounts(values)[difficulty - 1].coerceIn(0, context.maxForDifficulty(difficulty))

    /** Total cards the weighting takes (each difficulty's effective count, summed). */
    fun totalFor(values: ModeDefaultSettings, context: ModeOptionContext): Int =
        (1..5).sumOf { effectiveCountFor(values, it, context) }

    private fun withCount(values: ModeDefaultSettings, difficulty: Int, count: Int): ModeDefaultSettings {
        val counts = storedCounts(values).toMutableList()
        counts[difficulty - 1] = count
        return values.copy(difficultyCounts = counts)
    }

    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) =
        target.copy(difficultyWeighted = source.difficultyWeighted, difficultyCounts = source.difficultyCounts)

    @Composable
    override fun summary(values: ModeDefaultSettings, context: ModeOptionContext): String =
        if (isWeighted(values)) stringResource(R.string.count_of_total_format, totalFor(values, context), context.availableCardsCount)
        else getText(R.string.difficulty_weighting_off)

    // Lets the dialog section's own header show a Switch (see DialogSection/ModeOptionDialogSections)
    // so this can be turned on without expanding the section first - the switch used to live inside
    // Control() itself, only reachable once expanded.
    override fun headerSwitchValue(values: ModeDefaultSettings): Boolean = isWeighted(values)
    override fun withHeaderSwitchValue(values: ModeDefaultSettings, context: ModeOptionContext, enabled: Boolean): ModeDefaultSettings =
        values.copy(difficultyWeighted = enabled)
    override val explainerRes = R.string.difficulty_weighting_desc

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        var selectedDifficulty by rememberSaveable { mutableIntStateOf(1) }

        Column(modifier = Modifier.fillMaxWidth()) {
            // The on/off switch itself lives in the section header now - see headerSwitchValue above.
            // Everything below configures the weighting regardless of whether it's currently on, same
            // as Timed Session's duration picker. The static explainer itself is [explainerRes], shown
            // by the caller (DialogSection's header, or Settings → Mode Defaults directly).
            TypedChipGrid(
                items = DifficultySetting.entries,
                selected = DifficultySetting.fromInt(selectedDifficulty),
                labelFor = { it.value.toString() },
                onSelected = { selectedDifficulty = it.value },
                showCheckmarkWhenSelected = true,
                centered = true
            )
            val count = effectiveCountFor(values, selectedDifficulty, context)
            CountPicker(
                label = stringResource(R.string.difficulty_count, selectedDifficulty, count),
                value = count,
                max = context.maxForDifficulty(selectedDifficulty),
                onValueChange = { onChange(withCount(values, selectedDifficulty, it)) },
                showSlider = false,
                showPresets = false,
                min = 0,
                labelColor = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

/**
 * A time limit for the whole session - when it runs out, StudySessionManager force-completes the
 * session (see scheduleTimeoutCheck/StudyState.endedByTimeout). Start-only, like
 * [DifficultyWeighting]: the countdown is set up once when the session begins, not something a
 * running session's settings button offers to change mid-flight.
 */
object TimedSession : ModeOption(R.string.timed_session, dialogSection = true, sessionEdit = SessionEdit.START_ONLY) {
    // Seeds the duration stepper the first time the switch is turned on, so the user starts from a
    // plausible number instead of the flat YAML default (5 minutes) regardless of deck size.
    private const val SUGGESTED_SECONDS_PER_CARD = 10

    fun isEnabled(values: ModeDefaultSettings): Boolean = values.timedSessionEnabled ?: ModeOptionDefaults.TIMED_SESSION_ENABLED
    fun durationSeconds(values: ModeDefaultSettings): Int = values.timedSessionDurationSeconds ?: ModeOptionDefaults.TIMED_SESSION_DURATION_SECONDS

    // Suggests in [unit], clamped to that unit's own range - e.g. 1 card * 10s/card = 10s is below
    // Minutes' own 1-minute floor, so it suggests 1m.
    private fun suggestedSeconds(context: ModeOptionContext, unit: TimedSessionUnit): Int {
        val rawDisplay = (context.sessionCardCount * SUGGESTED_SECONDS_PER_CARD).toDouble() / unit.secondsPerUnit
        return unit.toSeconds(rawDisplay.coerceIn(unit.minValue, unit.maxValue))
    }

    // Lets the dialog section's own header show a Switch (see DialogSection/ModeOptionDialogSections)
    // so this can be turned on without expanding the section first - the switch used to live inside
    // Control() itself, only reachable once expanded. Uses Minutes as the suggestion unit here since
    // there's no remembered unit selection to read outside of Control()'s own composition.
    override fun headerSwitchValue(values: ModeDefaultSettings): Boolean = isEnabled(values)
    override fun withHeaderSwitchValue(values: ModeDefaultSettings, context: ModeOptionContext, enabled: Boolean): ModeDefaultSettings {
        val seconds = durationSeconds(values)
        val suggested = if (enabled && seconds == ModeOptionDefaults.TIMED_SESSION_DURATION_SECONDS) {
            suggestedSeconds(context, TimedSessionUnit.MINUTES)
        } else seconds
        return values.copy(timedSessionEnabled = enabled, timedSessionDurationSeconds = suggested)
    }

    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) =
        target.copy(
            timedSessionEnabled = source.timedSessionEnabled,
            timedSessionDurationSeconds = source.timedSessionDurationSeconds,
            timedSessionPauseOutsideSession = source.timedSessionPauseOutsideSession,
            timedSessionDisplayUpdateSecondsUnder60 = source.timedSessionDisplayUpdateSecondsUnder60,
            timedSessionDisplayUpdateSecondsOver60 = source.timedSessionDisplayUpdateSecondsOver60
        )

    @Composable
    override fun summary(values: ModeDefaultSettings, context: ModeOptionContext): String =
        if (isEnabled(values)) {
            val minutes = (durationSeconds(values) / 60).coerceAtLeast(1)
            pluralStringResource(R.plurals.timed_session_summary_minutes, minutes, minutes)
        } else getText(R.string.timed_session_off)

    override val explainerRes = R.string.timed_session_desc

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val dimensions = LocalStudiareDimensions.current
        val seconds = durationSeconds(values)
        var unit by rememberSaveable { mutableStateOf(TimedSessionUnit.MINUTES) }

        // The on/off switch itself lives in the section header now - see headerSwitchValue above.
        // Everything below configures the duration/pause/display-frequency settings regardless of
        // whether Timed Session is currently on. The static explainer itself is [explainerRes],
        // shown by the caller (DialogSection's header, or Settings → Mode Defaults directly).
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
            UnitValueEditor(
                units = TimedSessionUnit.entries,
                selectedUnit = unit,
                seconds = seconds,
                onUnitChange = { unit = it },
                onValueChange = { onChange(values.copy(timedSessionDurationSeconds = it)) }
            )
            // Pause Timer Outside Session and Display Frequency live under Timed Session itself,
            // not as their own top-level options - see their own isVisible overrides (always
            // false) and the explanation on each.
            TimedSessionPauseOutsideSession.Control(values, context, onChange)
            TimedSessionDisplayUpdateSecondsUnder60.Control(values, context, onChange)
        }
    }
}

/** Whether leaving the session (backgrounding the app) pauses the countdown. Off (default) lets it
 *  keep counting down in real time while you're away - see [StudySessionManager.pauseSessionClock]/
 *  [resumeSessionClock] for the actual pause/resume logic this flag gates.
 *
 *  Rendered inline inside [TimedSession]'s own Control() (right under the duration slider) instead
 *  of through the generic mode-options list, so [isVisible] is hard-false here - the generic
 *  renderers (ModeOptionsInline/ModeOptionDialogSections) must never show this on their own, or it
 *  would render twice. */
object TimedSessionPauseOutsideSession : SwitchModeOption(R.string.timed_session_pause_outside, R.string.timed_session_pause_outside_desc, sessionEdit = SessionEdit.START_ONLY) {
    override fun valueIn(values: ModeDefaultSettings) = values.timedSessionPauseOutsideSession ?: ModeOptionDefaults.TIMED_SESSION_PAUSE_OUTSIDE_SESSION
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(timedSessionPauseOutsideSession = value)
    override fun isVisible(values: ModeDefaultSettings) = false
}

/**
 * How often (in seconds) the in-session countdown display - not built yet, see the roadmap plan -
 * redraws while under a minute remains. A separate, independent cadence from
 * [TimedSessionDisplayUpdateSecondsOver60] - these are two distinct settings, not one value re-cast
 * into two scales, since a user may want the countdown to redraw rapidly only once it's actually
 * close to running out. The last 5 seconds are always expected to update every second regardless of
 * this setting, once that display exists, but that acceleration is pure behavior and has no
 * representation here.
 *
 * Rendered inline inside [TimedSession]'s own Control(), same as [TimedSessionPauseOutsideSession] -
 * [isVisible] is hard-false for the same reason. Its [Control] (and [TimedSessionDisplayUpdateSecondsOver60]'s,
 * which shares the same row/dialog) shows both cadences at once and a button that opens
 * [TimedSessionDisplayFrequencyDialog], since the combined range (1 second to 15 minutes) is too
 * wide for a single stepper or slider to cover usefully in one scale.
 */
object TimedSessionDisplayUpdateSecondsUnder60 : ModeOption(R.string.timed_session_display_frequency) {
    fun valueIn(values: ModeDefaultSettings): Int = values.timedSessionDisplayUpdateSecondsUnder60 ?: ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_UNDER60
    override fun isVisible(values: ModeDefaultSettings) = false
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(timedSessionDisplayUpdateSecondsUnder60 = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) =
        DisplayFrequencyRow(values, onChange)
}

/** The "over 1 minute remaining" counterpart to [TimedSessionDisplayUpdateSecondsUnder60] - see that
 *  object's doc for why these are two independent settings rather than one. [Control] renders the
 *  same shared row, so either object's Control() being called shows (and edits) both cadences. */
object TimedSessionDisplayUpdateSecondsOver60 : ModeOption(R.string.timed_session_display_frequency) {
    fun valueIn(values: ModeDefaultSettings): Int = values.timedSessionDisplayUpdateSecondsOver60 ?: ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_OVER60
    override fun isVisible(values: ModeDefaultSettings) = false
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(timedSessionDisplayUpdateSecondsOver60 = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) =
        DisplayFrequencyRow(values, onChange)
}

@Composable
private fun displayFrequencySummaryText(under60: Int, over60: Int): String {
    val underText = pluralStringResource(R.plurals.timed_session_display_frequency_summary_seconds, under60, under60)
    val overText = if (over60 % 60 == 0) {
        val minutes = over60 / 60
        pluralStringResource(R.plurals.timed_session_display_frequency_summary_minutes, minutes, minutes)
    } else {
        pluralStringResource(R.plurals.timed_session_display_frequency_summary_seconds, over60, over60)
    }
    return stringResource(R.string.timed_session_display_frequency_summary_format, underText, overText)
}

@Composable
private fun DisplayFrequencyRow(values: ModeDefaultSettings, onChange: (ModeDefaultSettings) -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val under60 = TimedSessionDisplayUpdateSecondsUnder60.valueIn(values)
    val over60 = TimedSessionDisplayUpdateSecondsOver60.valueIn(values)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(vertical = dimensions.paddingSmall)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(getText(R.string.timed_session_display_frequency), style = MaterialTheme.typography.bodyLarge)
            Text(getText(R.string.timed_session_display_frequency_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(displayFrequencySummaryText(under60, over60), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { showDialog = true }) { Text(getText(R.string.edit)) }
    }
    if (showDialog) {
        TimedSessionDisplayFrequencyDialog(
            under60Seconds = under60,
            over60Seconds = over60,
            onConfirm = { newUnder60, newOver60 ->
                onChange(values.copy(timedSessionDisplayUpdateSecondsUnder60 = newUnder60, timedSessionDisplayUpdateSecondsOver60 = newOver60))
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }
}

/** A unit a [UnitValueEditor] can express a seconds value in - e.g. Seconds/Minutes/Hours for the
 *  duration picker, or the narrower Seconds/Minutes pairs each [TimedSessionDisplayFrequencyDialog]
 *  section offers. Each unit carries its own slider range/step, since a shared scale across very
 *  different units (seconds vs. hours) makes fine adjustment impossible at one end or the other. */
private interface SteppedTimeUnit : StringResourceEnum {
    val secondsPerUnit: Int
    val minValue: Double
    val maxValue: Double
    val step: Double
    val decimalPlaces: Int
}

private fun SteppedTimeUnit.toDisplay(seconds: Int): Double = seconds.toDouble() / secondsPerUnit
private fun SteppedTimeUnit.toSeconds(displayValue: Double): Int = (displayValue * secondsPerUnit).roundToInt()

/** Seconds (1-180, step 1), Minutes (1-45, step .25) and Hours (1-18, step .1) each have their own
 *  slider scale - a 2-hour-max slider in 30s steps makes a 1-minute adjustment nearly impossible to
 *  land on, and an 18-hour-max one in 1s steps is equally useless at the other end. */
private enum class TimedSessionUnit(
    override val labelResId: Int,
    override val secondsPerUnit: Int,
    override val minValue: Double,
    override val maxValue: Double,
    override val step: Double,
    override val decimalPlaces: Int
) : SteppedTimeUnit {
    SECONDS(R.string.unit_seconds, 1, 1.0, 90.0, 1.0, 0),
    MINUTES(R.string.unit_minutes, 60, 1.0, 60.0, 0.25, 2),
    HOURS(R.string.unit_hours, 3600, 1.0, 6.0, 0.1, 1)
}

/** A plain (non-enum) [SteppedTimeUnit] - lets each section of [TimedSessionDisplayFrequencyDialog]
 *  declare its own per-unit range without touching [TimedSessionUnit]'s own duration-picker ranges. */
private data class TimeUnitSpec(
    override val labelResId: Int,
    override val secondsPerUnit: Int,
    override val minValue: Double,
    override val maxValue: Double,
    override val step: Double,
    override val decimalPlaces: Int
) : SteppedTimeUnit

/**
 * The slider+dropdown+textfield editor shared by [TimedSession]'s duration control and both
 * sections of [TimedSessionDisplayFrequencyDialog]: a tap-to-type value pill, a unit dropdown (only
 * shown when there's more than one [units] to choose from), and a continuous slider.
 */
@Composable
private fun <T : SteppedTimeUnit> UnitValueEditor(
    units: List<T>,
    selectedUnit: T,
    seconds: Int,
    onUnitChange: (T) -> Unit,
    onValueChange: (Int) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
            val displayValue = selectedUnit.toDisplay(seconds)
            val valueText = "%.${selectedUnit.decimalPlaces}f".format(displayValue)
            EditableStepperPill(
                valueText = valueText,
                onCommit = { text ->
                    text.toDoubleOrNull()?.let { typed ->
                        onValueChange(selectedUnit.toSeconds(typed.coerceIn(selectedUnit.minValue, selectedUnit.maxValue)))
                    }
                },
                isValid = { text -> text.toDoubleOrNull()?.let { it in selectedUnit.minValue..selectedUnit.maxValue } == true },
                allowDecimal = true,
                fontSize = 20.sp,
                modifier = Modifier.weight(1f)
            )
            if (units.size > 1) {
                ExpressiveDropdownMenuField(
                    options = units,
                    selectedOption = selectedUnit,
                    optionLabel = { it.asString() },
                    onSelect = { newUnit ->
                        // Re-express the current value in the new unit's own scale, clamped to its
                        // range, so the slider/pill never show a value their own unit couldn't
                        // actually produce.
                        val converted = newUnit.toSeconds(newUnit.toDisplay(seconds).coerceIn(newUnit.minValue, newUnit.maxValue))
                        onUnitChange(newUnit)
                        onValueChange(converted)
                    },
                    modifier = Modifier.widthIn(min = 120.dp).weight(1f),
                    monochromeAccent = true
                )
            } else {
                Text(selectedUnit.asString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        // Continuous, no tick marks - same as CountPicker's own slider (card count): the real
        // granularity comes from rounding in onValueChange, not from Slider's `steps` (which would
        // otherwise force the drag itself to snap to however many ticks it draws).
        Slider(
            value = selectedUnit.toDisplay(seconds).toFloat().coerceIn(selectedUnit.minValue.toFloat(), selectedUnit.maxValue.toFloat()),
            onValueChange = { raw ->
                val snappedSteps = (raw / selectedUnit.step.toFloat()).roundToInt()
                val snapped = (snappedSteps * selectedUnit.step).coerceIn(selectedUnit.minValue, selectedUnit.maxValue)
                onValueChange(selectedUnit.toSeconds(snapped))
            },
            valueRange = selectedUnit.minValue.toFloat()..selectedUnit.maxValue.toFloat(),
            steps = 0,
            modifier = Modifier.keyboardFocusRing(RoundedCornerShape(dimensions.cornerRadiusMedium))
        )
    }
}

/** The whole-number factors of 60 most likely to actually get picked - shown as [PresetChips]
 *  alongside the free-form slider/pill in both [TimedSessionDisplayFrequencyDialog]'s "Under 1
 *  Minute" section and [StopwatchDisplayFrequencyDialog], an easier way to land on one of those
 *  values than dragging the slider or typing it, not a restriction on what the slider/pill
 *  themselves allow. Trimmed from the full factor set (1, 2, 3, 4, 5, 6, 10, 12, 15, 20, 30, 60)
 *  down to the ones likely to actually get chosen - 3/4/6/12/20 left out as unlikely picks that
 *  would just crowd the row. */
private val secondsFactorsOf60 = listOf(1, 2, 5, 10, 15, 30, 60)

private val displayFrequencySecondsUnit = TimeUnitSpec(R.string.unit_seconds, 1, 1.0, 60.0, 1.0, 0)
private val displayFrequencyMinutesUnit = TimeUnitSpec(R.string.unit_minutes, 60, 1.0, 15.0, 0.25, 2)
private val displayFrequencyLongSecondsUnit = TimeUnitSpec(R.string.unit_seconds, 1, 60.0, 900.0, 1.0, 0)

/**
 * Opened from [DisplayFrequencyRow]. Two independent values, each with its own scale: under a
 * minute (seconds only, 1-60) and over a minute (minutes or seconds, up to 15 minutes/900 seconds) -
 * these aren't the same number re-expressed, they're two separate cadences the countdown display
 * will use depending on how much time is left. Save commits both at once; Cancel discards both.
 */
@Composable
private fun TimedSessionDisplayFrequencyDialog(
    under60Seconds: Int,
    over60Seconds: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var localUnder60 by rememberSaveable { mutableStateOf(under60Seconds) }
    var localOver60 by rememberSaveable { mutableStateOf(over60Seconds) }
    // TimeUnitSpec isn't Bundle-savable, so the over-60 section's unit choice is saved as a plain
    // Boolean and resolved back to a unit below.
    var over60UsesMinutes by rememberSaveable { mutableStateOf(over60Seconds % 60 == 0) }
    val over60Unit = if (over60UsesMinutes) displayFrequencyMinutesUnit else displayFrequencyLongSecondsUnit

    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.85f).dp)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                Text(getText(R.string.timed_session_display_frequency), style = MaterialTheme.typography.headlineSmall)
                Text(
                    getText(R.string.timed_session_display_frequency_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = dimensions.spacingSmall, bottom = dimensions.spacingMedium)
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                        Text(getText(R.string.timed_session_display_frequency_section_seconds), style = MaterialTheme.typography.titleSmall)
                        UnitValueEditor(
                            units = listOf(displayFrequencySecondsUnit),
                            selectedUnit = displayFrequencySecondsUnit,
                            seconds = localUnder60,
                            onUnitChange = {},
                            onValueChange = { localUnder60 = it }
                        )
                        PresetChips(current = localUnder60, max = 60, min = 1, presets = secondsFactorsOf60, wrapSplitAt = 4, onSelect = { localUnder60 = it })
                    }
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
                        Text(getText(R.string.timed_session_display_frequency_section_minutes), style = MaterialTheme.typography.titleSmall)
                        UnitValueEditor(
                            units = listOf(displayFrequencyMinutesUnit, displayFrequencyLongSecondsUnit),
                            selectedUnit = over60Unit,
                            seconds = localOver60,
                            onUnitChange = { over60UsesMinutes = it == displayFrequencyMinutesUnit },
                            onValueChange = { localOver60 = it }
                        )
                    }
                }
                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))

                    val saveInteractionSource = remember { MutableInteractionSource() }
                    val saveDisplayFreq = {
                        onConfirm(
                            localUnder60.coerceIn(ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_UNDER60_MIN, ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_UNDER60_MAX),
                            localOver60.coerceIn(ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_OVER60_MIN, ModeOptionDefaults.TIMED_SESSION_DISPLAY_UPDATE_SECONDS_OVER60_MAX)
                        )
                    }
                    Button(
                        onClick = saveDisplayFreq,
                        interactionSource = saveInteractionSource,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 56.dp)
                            .pressSquish(saveInteractionSource, 0.95f)
                            .withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { saveDisplayFreq() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.save)) }
                }
            }
        }
    }
}

/** Summary text for [StopwatchDisplayFrequencyDialog]'s own Settings row - shares
 *  [TimedSessionDisplayFrequencyDialog]'s plural strings since their phrasing ("Updates every N
 *  seconds/minutes") is generic enough to not need a stopwatch-specific duplicate. */
@Composable
fun stopwatchDisplayFrequencySummaryText(seconds: Int): String {
    return if (seconds >= 60 && seconds % 60 == 0) {
        val minutes = seconds / 60
        pluralStringResource(R.plurals.timed_session_display_frequency_summary_minutes, minutes, minutes)
    } else {
        pluralStringResource(R.plurals.timed_session_display_frequency_summary_seconds, seconds, seconds)
    }
}

/**
 * Opened from the live elapsed-time stopwatch's own overflow menu ([DetailedTimedSessionCard],
 * standard/docked side sheet only) and from its Settings row (Customization > Layout, also
 * docked-side-sheet-only, since the setting has no effect otherwise). Unlike
 * [TimedSessionDisplayFrequencyDialog], the stopwatch counts up indefinitely with no "close to
 * running out" phase to give a separate cadence to, so this is one value, not two - reuses the
 * same [UnitValueEditor] plus the countdown dialog's own Seconds (1-60) and Minutes (1-15, i.e.
 * up to 900 seconds) unit specs.
 */
@Composable
fun StopwatchDisplayFrequencyDialog(
    currentSeconds: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    var localSeconds by rememberSaveable { mutableStateOf(currentSeconds) }
    var usesMinutes by rememberSaveable { mutableStateOf(currentSeconds >= 60 && currentSeconds % 60 == 0) }
    val unit = if (usesMinutes) displayFrequencyMinutesUnit else displayFrequencySecondsUnit

    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusDialog),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                Text(getText(R.string.stopwatch_display_frequency), style = MaterialTheme.typography.headlineSmall)
                Text(
                    getText(R.string.stopwatch_display_frequency_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = dimensions.spacingSmall, bottom = dimensions.spacingMedium)
                )
                UnitValueEditor(
                    units = listOf(displayFrequencySecondsUnit, displayFrequencyMinutesUnit),
                    selectedUnit = unit,
                    seconds = localSeconds,
                    onUnitChange = { newUnit ->
                        usesMinutes = newUnit == displayFrequencyMinutesUnit
                    },
                    onValueChange = { localSeconds = it }
                )
                // All of these are ≤60 - picking one always means a whole-second frequency, so
                // force the unit back to Seconds even if Minutes was selected (a pick like 45
                // would otherwise show wrong/truncated under a minutes-scale unit).
                PresetChips(
                    current = if (usesMinutes) -1 else localSeconds,
                    max = 60,
                    min = 1,
                    presets = secondsFactorsOf60,
                    wrapSplitAt = 4,
                    onSelect = { localSeconds = it; usesMinutes = false }
                )
                Spacer(Modifier.height(dimensions.spacingMedium))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton),
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))

                    val saveInteractionSource = remember { MutableInteractionSource() }
                    Button(
                        onClick = { onConfirm(localSeconds.coerceIn(1, 900)) },
                        interactionSource = saveInteractionSource,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 56.dp)
                            .pressSquish(saveInteractionSource, 0.95f)
                            .withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onConfirm(localSeconds.coerceIn(1, 900)) },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.save)) }
                }
            }
        }
    }
}

object AudioPlaybackSpeed : ModeOption(R.string.audio_playback_speed) {
    fun valueIn(values: ModeDefaultSettings): Float = values.audioPlaybackSpeed ?: ModeOptionDefaults.AUDIO_PLAYBACK_SPEED
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(audioPlaybackSpeed = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SpeedStepper(
            labelRes, R.string.audio_playback_speed_desc, valueIn(values),
            min = ModeOptionDefaults.AUDIO_PLAYBACK_SPEED_MIN, max = ModeOptionDefaults.AUDIO_PLAYBACK_SPEED_MAX,
            step = ModeOptionDefaults.AUDIO_PLAYBACK_SPEED_STEP
        ) { onChange(values.copy(audioPlaybackSpeed = it)) }
    }
}

object AudioReplayCount : ModeOption(R.string.audio_replay_count) {
    fun valueIn(values: ModeDefaultSettings): Int = values.audioReplayCount ?: ModeOptionDefaults.AUDIO_REPLAY_COUNT
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(audioReplayCount = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val plays = valueIn(values)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
        ) {
            ModeOptionHeader(getText(labelRes), getText(R.string.audio_replay_count_desc))
            ValueStepper(
                valueText = plays.toString(),
                canDecrease = plays > ModeOptionDefaults.AUDIO_REPLAY_COUNT_MIN,
                onDecrease = { onChange(values.copy(audioReplayCount = (plays - ModeOptionDefaults.AUDIO_REPLAY_COUNT_STEP).coerceAtLeast(ModeOptionDefaults.AUDIO_REPLAY_COUNT_MIN))) },
                canIncrease = plays < ModeOptionDefaults.AUDIO_REPLAY_COUNT_MAX,
                onIncrease = { onChange(values.copy(audioReplayCount = (plays + ModeOptionDefaults.AUDIO_REPLAY_COUNT_STEP).coerceAtMost(ModeOptionDefaults.AUDIO_REPLAY_COUNT_MAX))) },
                decreaseDescription = getText(R.string.less), increaseDescription = getText(R.string.more),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(audioReplayCount = it.coerceIn(ModeOptionDefaults.AUDIO_REPLAY_COUNT_MIN, ModeOptionDefaults.AUDIO_REPLAY_COUNT_MAX))) } }
            )
        }
    }
}

/** Seconds stepper; the range and step come from the mode-options YAML via the caller. */
@Composable
private fun SecondsStepper(label: String, description: String, seconds: Double, min: Double, max: Double, step: Double, onChange: (Double) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
    ) {
        ModeOptionHeader(label, description)
        ValueStepper(
            valueText = stringResource(R.string.time_seconds_format, seconds),
            canDecrease = seconds > min, onDecrease = { onChange((seconds - step).coerceAtLeast(min)) },
            canIncrease = seconds < max, onIncrease = { onChange((seconds + step).coerceAtMost(max)) },
            decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
            onTextCommit = { text -> text.toDoubleOrNull()?.let { onChange(it.coerceIn(min, max)) } },
            isValid = { text -> text.toDoubleOrNull()?.let { it in min..max } == true },
            allowDecimal = true
        )
    }
}

object AudioAnswerDelay : ModeOption(R.string.answer_delay) {
    fun valueIn(values: ModeDefaultSettings): Double = values.audioAnswerDelaySeconds ?: ModeOptionDefaults.AUDIO_ANSWER_DELAY_SECONDS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(audioAnswerDelaySeconds = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SecondsStepper(
            getText(labelRes), getText(R.string.answer_delay_desc), valueIn(values),
            min = ModeOptionDefaults.AUDIO_ANSWER_DELAY_SECONDS_MIN, max = ModeOptionDefaults.AUDIO_ANSWER_DELAY_SECONDS_MAX,
            step = ModeOptionDefaults.AUDIO_ANSWER_DELAY_SECONDS_STEP
        ) { onChange(values.copy(audioAnswerDelaySeconds = it)) }
    }
}

object AudioNextCardDelay : ModeOption(R.string.next_card_delay) {
    fun valueIn(values: ModeDefaultSettings): Double = values.audioNextCardDelaySeconds ?: ModeOptionDefaults.AUDIO_NEXT_CARD_DELAY_SECONDS
    override fun isVisible(values: ModeDefaultSettings) = values.audioAutoAdvance ?: ModeOptionDefaults.AUDIO_AUTO_ADVANCE
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(audioNextCardDelaySeconds = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SecondsStepper(
            getText(labelRes), getText(R.string.next_card_delay_desc), valueIn(values),
            min = ModeOptionDefaults.AUDIO_NEXT_CARD_DELAY_SECONDS_MIN, max = ModeOptionDefaults.AUDIO_NEXT_CARD_DELAY_SECONDS_MAX,
            step = ModeOptionDefaults.AUDIO_NEXT_CARD_DELAY_SECONDS_STEP
        ) { onChange(values.copy(audioNextCardDelaySeconds = it)) }
    }
}

object FreeformShowBothSides : SwitchModeOption(R.string.freeform_show_both_sides, R.string.freeform_show_both_sides_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.freeformShowBothSides ?: ModeOptionDefaults.FREEFORM_SHOW_BOTH_SIDES
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(freeformShowBothSides = value)
}

object FreeformSwipeNavigation : ModeOption(R.string.freeform_swipe_navigation) {
    const val SWIPE = 0
    const val BUTTON = 1
    const val BOTH = 2

    fun valueIn(values: ModeDefaultSettings): Int = values.freeformSwipeNavigation ?: ModeOptionDefaults.FREEFORM_SWIPE_NAVIGATION
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(freeformSwipeNavigation = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val mode = valueIn(values)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)
        ) {
            ModeOptionHeader(getText(labelRes), getText(R.string.freeform_swipe_navigation_desc))
            ConnectedButtonGroup(
                items = listOf(SWIPE, BUTTON, BOTH),
                selected = mode,
                onSelected = { onChange(values.copy(freeformSwipeNavigation = it)) },
                labelFor = {
                    when (it) {
                        SWIPE -> getText(R.string.freeform_nav_swipe)
                        BUTTON -> getText(R.string.freeform_nav_button)
                        else -> getText(R.string.freeform_nav_both)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                equalWidth = false
            )
        }
    }
}

object TypingIgnoreFormatting : SwitchModeOption(R.string.typing_ignore_formatting, R.string.typing_ignore_formatting_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.typingIgnoreFormatting ?: ModeOptionDefaults.TYPING_IGNORE_FORMATTING
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(typingIgnoreFormatting = value)
}

object TypingDisableAutocorrect : SwitchModeOption(R.string.typing_disable_autocorrect, R.string.typing_disable_autocorrect_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.typingDisableAutocorrect ?: ModeOptionDefaults.TYPING_DISABLE_AUTOCORRECT
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(typingDisableAutocorrect = value)
}

/** Scored typing only: Learn always shows a box for every letter. Practice shows the length by default, Quiz doesn't. */
object TypingShowLengthHint : ModeOption(R.string.typing_show_length_hint) {
    fun valueIn(values: ModeDefaultSettings, context: ModeOptionContext): Boolean =
        values.typingShowLengthHint ?: (context.category != StudyCategory.QUIZ)
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(typingShowLengthHint = source.typingShowLengthHint)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(R.string.typing_show_length_hint_desc), valueIn(values, context)) {
            onChange(values.copy(typingShowLengthHint = it))
        }
    }
}

object TypedListenMultipleChoice : SwitchModeOption(R.string.use_multiple_choice, R.string.use_multiple_choice_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.typedListenUseMultipleChoice ?: ModeOptionDefaults.TYPED_LISTEN_USE_MULTIPLE_CHOICE
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(typedListenUseMultipleChoice = value)
}

object HearMatchAutoPlayAll : SwitchModeOption(R.string.hear_match_auto_play_all, R.string.hear_match_auto_play_all_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.hearMatchAutoPlayAllOptions ?: ModeOptionDefaults.HEAR_MATCH_AUTO_PLAY_ALL_OPTIONS
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(hearMatchAutoPlayAllOptions = value)
}

object HideDifficultySelection : SwitchModeOption(R.string.hide_difficulty_selection, R.string.hide_difficulty_selection_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.hideDifficultySelection ?: ModeOptionDefaults.HIDE_DIFFICULTY_SELECTION
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(hideDifficultySelection = value)
}

/**
 * Never shows the completion screen - reshuffles the same pool and keeps going instead. Its own
 * section (not inside the flat Mode Settings list) rather than a plain [SwitchModeOption], since
 * it's a standalone toggle unrelated to the mode's other settings - same [dialogSection] mechanism
 * [TimedSession]/[DifficultyWeighting] use for their own sections, just with nothing further to
 * configure once it's on, so [summary] is left at its default `null` (no subtitle -> no collapse
 * chevron; see [DialogSection]'s own `isCollapsible`), and the section is always shown expanded.
 */
object ContinuousSession : ModeOption(R.string.continuous_session, dialogSection = true) {
    fun isEnabled(values: ModeDefaultSettings): Boolean = values.continuousSession ?: ModeOptionDefaults.CONTINUOUS_SESSION

    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) =
        target.copy(continuousSession = source.continuousSession)

    override fun headerSwitchValue(values: ModeDefaultSettings): Boolean = isEnabled(values)
    override fun withHeaderSwitchValue(values: ModeDefaultSettings, context: ModeOptionContext, enabled: Boolean): ModeDefaultSettings =
        values.copy(continuousSession = enabled)
    override val explainerRes = R.string.continuous_session_desc

    // Nothing to configure once it's on - the static explainer itself is [explainerRes], shown by
    // the caller (DialogSection's header, or Settings → Mode Defaults directly).
    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {}
}

/** Flashcard: flip the card by itself after this many seconds on the first side (0 = off). */
object FlashcardAutoFlip : ModeOption(R.string.flashcard_auto_flip) {
    fun valueIn(values: ModeDefaultSettings): Boolean = values.flashcardAutoFlip ?: ModeOptionDefaults.FLASHCARD_AUTO_FLIP
    private fun secondsIn(values: ModeDefaultSettings): Int = values.flashcardAutoFlipSeconds ?: ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) =
        target.copy(flashcardAutoFlip = valueIn(source), flashcardAutoFlipSeconds = secondsIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val dimensions = LocalStudiareDimensions.current
        val enabled = valueIn(values)
        val seconds = secondsIn(values)
        val min = ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS_MIN
        val max = ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS_MAX
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onChange(values.copy(flashcardAutoFlip = !enabled)) }
                    .padding(vertical = dimensions.paddingSmall)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(getText(labelRes), style = MaterialTheme.typography.bodyLarge)
                    Text(getText(R.string.flashcard_auto_flip_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StudiareSwitch(
                    checked = enabled,
                    onCheckedChange = { on -> onChange(values.copy(flashcardAutoFlip = on)) }
                )
            }
            if (enabled) {
                ValueStepper(
                    valueText = "${seconds}s",
                    canDecrease = seconds > min, onDecrease = { onChange(values.copy(flashcardAutoFlipSeconds = (seconds - ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS_STEP).coerceAtLeast(min))) },
                    canIncrease = seconds < max, onIncrease = { onChange(values.copy(flashcardAutoFlipSeconds = (seconds + ModeOptionDefaults.FLASHCARD_AUTO_FLIP_SECONDS_STEP).coerceAtMost(max))) },
                    decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                    onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(flashcardAutoFlipSeconds = it.coerceIn(min, max))) } }
                )
            }
        }
    }
}

object FlashcardDoubleTap : SwitchModeOption(R.string.flashcard_double_tap, R.string.flashcard_double_tap_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.flashcardDoubleTapToFlip ?: ModeOptionDefaults.FLASHCARD_DOUBLE_TAP_TO_FLIP
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(flashcardDoubleTapToFlip = value)
}

object FlashcardRandomizeSide : SwitchModeOption(R.string.flashcard_randomize_side, R.string.flashcard_randomize_side_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.flashcardRandomizeFirstSide ?: ModeOptionDefaults.FLASHCARD_RANDOMIZE_FIRST_SIDE
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(flashcardRandomizeFirstSide = value)
}

object AnagramFirstLetterHint : SwitchModeOption(R.string.anagram_first_letter_hint, R.string.anagram_first_letter_hint_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.anagramFirstLetterHint ?: ModeOptionDefaults.ANAGRAM_FIRST_LETTER_HINT
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(anagramFirstLetterHint = value)
}

object AnagramUppercase : SwitchModeOption(R.string.anagram_uppercase, R.string.anagram_uppercase_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.anagramUppercase ?: ModeOptionDefaults.ANAGRAM_UPPERCASE
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(anagramUppercase = value)
}

object AnagramColorVowels : SwitchModeOption(R.string.anagram_color_vowels, R.string.anagram_color_vowels_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.anagramColorVowels ?: ModeOptionDefaults.ANAGRAM_COLOR_VOWELS
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(anagramColorVowels = value)
}

object HangmanMaxMistakes : ModeOption(R.string.hangman_max_mistakes, sessionEdit = SessionEdit.START_ONLY) {
    fun valueIn(values: ModeDefaultSettings): Int = values.hangmanMaxMistakes ?: ModeOptionDefaults.HANGMAN_MAX_MISTAKES
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(hangmanMaxMistakes = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val guesses = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.hangman_max_mistakes_desc))
            ValueStepper(
                valueText = guesses.toString(),
                canDecrease = guesses > ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MIN,
                onDecrease = { onChange(values.copy(hangmanMaxMistakes = (guesses - ModeOptionDefaults.HANGMAN_MAX_MISTAKES_STEP).coerceAtLeast(ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MIN))) },
                canIncrease = guesses < ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MAX,
                onIncrease = { onChange(values.copy(hangmanMaxMistakes = (guesses + ModeOptionDefaults.HANGMAN_MAX_MISTAKES_STEP).coerceAtMost(ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MAX))) },
                decreaseDescription = getText(R.string.less), increaseDescription = getText(R.string.more),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(hangmanMaxMistakes = it.coerceIn(ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MIN, ModeOptionDefaults.HANGMAN_MAX_MISTAKES_MAX))) } }
            )
        }
    }
}

object HangmanHideVisual : SwitchModeOption(R.string.hangman_hide_visual, R.string.hangman_hide_visual_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.hangmanHideVisual ?: ModeOptionDefaults.HANGMAN_HIDE_VISUAL
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(hangmanHideVisual = value)
}

object MemoryGrayMatched : SwitchModeOption(R.string.memory_gray_matched, R.string.memory_gray_matched_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.memoryGrayMatched ?: ModeOptionDefaults.MEMORY_GRAY_MATCHED
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(memoryGrayMatched = value)
}

object MemoryPeek : ModeOption(R.string.memory_peek, sessionEdit = SessionEdit.START_ONLY) {
    fun valueIn(values: ModeDefaultSettings): Int = values.memoryPeekSeconds ?: ModeOptionDefaults.MEMORY_PEEK_SECONDS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(memoryPeekSeconds = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val seconds = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_peek_desc))
            ValueStepper(
                valueText = if (seconds == 0) getText(R.string.flashcard_auto_flip_off) else "${seconds}s",
                canDecrease = seconds > ModeOptionDefaults.MEMORY_PEEK_SECONDS_MIN,
                onDecrease = { onChange(values.copy(memoryPeekSeconds = (seconds - ModeOptionDefaults.MEMORY_PEEK_SECONDS_STEP).coerceAtLeast(ModeOptionDefaults.MEMORY_PEEK_SECONDS_MIN))) },
                canIncrease = seconds < ModeOptionDefaults.MEMORY_PEEK_SECONDS_MAX,
                onIncrease = { onChange(values.copy(memoryPeekSeconds = (seconds + ModeOptionDefaults.MEMORY_PEEK_SECONDS_STEP).coerceAtMost(ModeOptionDefaults.MEMORY_PEEK_SECONDS_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(memoryPeekSeconds = it.coerceIn(ModeOptionDefaults.MEMORY_PEEK_SECONDS_MIN, ModeOptionDefaults.MEMORY_PEEK_SECONDS_MAX))) } }
            )
        }
    }
}

object MemoryGridColumnsPortrait : ModeOption(R.string.memory_grid_columns_portrait) {
    fun valueIn(values: ModeDefaultSettings): Int = values.memoryGridColumnsPortrait ?: ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(memoryGridColumnsPortrait = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val columns = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_grid_columns_portrait_desc))
            ValueStepper(
                valueText = "$columns",
                canDecrease = columns > ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MIN,
                onDecrease = { onChange(values.copy(memoryGridColumnsPortrait = (columns - ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_STEP).coerceAtLeast(ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MIN))) },
                canIncrease = columns < ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MAX,
                onIncrease = { onChange(values.copy(memoryGridColumnsPortrait = (columns + ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_STEP).coerceAtMost(ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(memoryGridColumnsPortrait = it.coerceIn(ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MIN, ModeOptionDefaults.MEMORY_GRID_COLUMNS_PORTRAIT_MAX))) } }
            )
        }
    }
}

object MemoryGridColumnsLandscape : ModeOption(R.string.memory_grid_columns_landscape) {
    fun valueIn(values: ModeDefaultSettings): Int = values.memoryGridColumnsLandscape ?: ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(memoryGridColumnsLandscape = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val columns = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_grid_columns_landscape_desc))
            ValueStepper(
                valueText = "$columns",
                canDecrease = columns > ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MIN,
                onDecrease = { onChange(values.copy(memoryGridColumnsLandscape = (columns - ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_STEP).coerceAtLeast(ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MIN))) },
                canIncrease = columns < ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MAX,
                onIncrease = { onChange(values.copy(memoryGridColumnsLandscape = (columns + ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_STEP).coerceAtMost(ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(memoryGridColumnsLandscape = it.coerceIn(ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MIN, ModeOptionDefaults.MEMORY_GRID_COLUMNS_LANDSCAPE_MAX))) } }
            )
        }
    }
}

object MemoryWrongPair : ModeOption(R.string.memory_wrong_pair) {
    fun valueIn(values: ModeDefaultSettings): Int = values.memoryWrongPairMs ?: ModeOptionDefaults.MEMORY_WRONG_PAIR_MS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(memoryWrongPairMs = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val ms = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_wrong_pair_desc))
            ValueStepper(
                valueText = if (ms == 0) getText(R.string.flashcard_auto_flip_off) else "${ms} ms",
                canDecrease = ms > ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MIN,
                onDecrease = { onChange(values.copy(memoryWrongPairMs = (ms - ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_STEP).coerceAtLeast(ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MIN))) },
                canIncrease = ms < ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MAX,
                onIncrease = { onChange(values.copy(memoryWrongPairMs = (ms + ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_STEP).coerceAtMost(ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(memoryWrongPairMs = it.coerceIn(ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MIN, ModeOptionDefaults.MEMORY_WRONG_PAIR_MS_MAX))) } }
            )
        }
    }
}

// Plumbing only: field and default exist, but no auto-close-correct behavior is wired into
// MemoryMode.kt yet (see the roadmap plan for the remaining game-logic work).
object MemoryCorrectPair : ModeOption(R.string.memory_correct_pair) {
    fun valueIn(values: ModeDefaultSettings): Int = values.memoryCorrectPairMs ?: ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(memoryCorrectPairMs = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val ms = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.memory_correct_pair_desc))
            ValueStepper(
                valueText = if (ms == 0) getText(R.string.flashcard_auto_flip_off) else "${ms} ms",
                canDecrease = ms > ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MIN,
                onDecrease = { onChange(values.copy(memoryCorrectPairMs = (ms - ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_STEP).coerceAtLeast(ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MIN))) },
                canIncrease = ms < ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MAX,
                onIncrease = { onChange(values.copy(memoryCorrectPairMs = (ms + ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_STEP).coerceAtMost(ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(memoryCorrectPairMs = it.coerceIn(ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MIN, ModeOptionDefaults.MEMORY_CORRECT_PAIR_MS_MAX))) } }
            )
        }
    }
}

// Plumbing only: field and default exist, but no submit-to-confirm behavior is wired into
// MemoryMode.kt yet (see the roadmap plan for the remaining game-logic work).
object MemorySubmitAnswer : SwitchModeOption(R.string.memory_submit_answer, R.string.memory_submit_answer_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.memorySubmitAnswer ?: ModeOptionDefaults.MEMORY_SUBMIT_ANSWER
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(memorySubmitAnswer = value)
}

/** Colours offered for found-word lines in Word Search. The first is the default green. */
val WORD_SEARCH_HIGHLIGHT_COLORS: List<Int> = ModeOptionDefaults.WORD_SEARCH_HIGHLIGHT_COLORS

object WordSearchHideFound : SwitchModeOption(R.string.word_search_hide_found, R.string.word_search_hide_found_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.wordSearchHideFound ?: ModeOptionDefaults.WORD_SEARCH_HIDE_FOUND
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(wordSearchHideFound = value)
}

object WordSearchHighlightColor : ModeOption(R.string.word_search_highlight_color) {
    fun valueIn(values: ModeDefaultSettings): Int = values.wordSearchHighlightColor ?: ModeOptionDefaults.WORD_SEARCH_HIGHLIGHT_COLOR
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(wordSearchHighlightColor = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val dimensions = LocalStudiareDimensions.current
        val selected = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.word_search_highlight_color_desc))
            Row(horizontalArrangement = Arrangement.spacedBy(dimensions.spacingMedium)) {
                WORD_SEARCH_HIGHLIGHT_COLORS.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(color))
                            .border(
                                androidx.compose.foundation.BorderStroke(if (color == selected) 3.dp else 1.dp, if (color == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant),
                                androidx.compose.foundation.shape.CircleShape
                            )
                            .clickable { onChange(values.copy(wordSearchHighlightColor = color)) }
                    )
                }
            }
        }
    }
}

/**
 * Shared by List, Multiple Choice, and Matching — the only option whose default genuinely varies by
 * (category, mode) today, which is why this isn't a plain [SwitchModeOption]: it needs
 * [ModeOptionContext.mode] to resolve that default, not just [values]. Used to be three separate,
 * identical classes (one per mode) before being merged into one, the same way [PromptSide] and
 * [DifficultyWeighting] are already shared across every mode that lists them.
 */
object RequireConfirmTap : ModeOption(R.string.require_confirm_tap) {
    fun valueIn(values: ModeDefaultSettings, context: ModeOptionContext) =
        values.requireConfirmTap ?: ModeOptionDefaults.requireConfirmTapFor(context.category, context.mode)
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(requireConfirmTap = source.requireConfirmTap)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(R.string.require_confirm_tap_desc), valueIn(values, context)) {
            onChange(values.copy(requireConfirmTap = it))
        }
    }
}

object ListResetPosition : SwitchModeOption(R.string.list_reset_position, R.string.list_reset_position_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listResetPosition ?: ModeOptionDefaults.LIST_RESET_POSITION
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listResetPosition = value)
}

object ListDimWrong : SwitchModeOption(R.string.list_dim_wrong, R.string.list_dim_wrong_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listDimWrongGuesses ?: ModeOptionDefaults.LIST_DIM_WRONG_GUESSES
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listDimWrongGuesses = value)
}

object AutoAdvance : SwitchModeOption(R.string.auto_advance, R.string.auto_advance_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.autoAdvance ?: ModeOptionDefaults.AUTO_ADVANCE
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(autoAdvance = value)
}

object AutoAdvanceDelay : ModeOption(R.string.auto_advance_delay) {
    fun valueIn(values: ModeDefaultSettings): Double = values.autoAdvanceDelaySeconds ?: ModeOptionDefaults.AUTO_ADVANCE_DELAY_SECONDS
    override fun isVisible(values: ModeDefaultSettings) = values.autoAdvance ?: ModeOptionDefaults.AUTO_ADVANCE
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(autoAdvanceDelaySeconds = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SecondsStepper(
            getText(labelRes), getText(R.string.auto_advance_delay_desc), valueIn(values),
            min = ModeOptionDefaults.AUTO_ADVANCE_DELAY_SECONDS_MIN, max = ModeOptionDefaults.AUTO_ADVANCE_DELAY_SECONDS_MAX,
            step = ModeOptionDefaults.AUTO_ADVANCE_DELAY_SECONDS_STEP
        ) { onChange(values.copy(autoAdvanceDelaySeconds = it)) }
    }
}

object MatchingWrongDelay : ModeOption(R.string.matching_wrong_delay) {
    fun valueIn(values: ModeDefaultSettings): Int = values.matchingWrongDelayMs ?: ModeOptionDefaults.MATCHING_WRONG_DELAY_MS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(matchingWrongDelayMs = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val ms = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.matching_wrong_delay_desc))
            ValueStepper(
                valueText = "${ms} ms",
                canDecrease = ms > ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MIN,
                onDecrease = { onChange(values.copy(matchingWrongDelayMs = (ms - ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_STEP).coerceAtLeast(ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MIN))) },
                canIncrease = ms < ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MAX,
                onIncrease = { onChange(values.copy(matchingWrongDelayMs = (ms + ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_STEP).coerceAtMost(ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(matchingWrongDelayMs = it.coerceIn(ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MIN, ModeOptionDefaults.MATCHING_WRONG_DELAY_MS_MAX))) } }
            )
        }
    }
}

/** Matching: how long a correct match stays highlighted before it fades out (0 = fades straight away). */
object MatchingCorrectHighlight : ModeOption(R.string.matching_correct_highlight) {
    fun valueIn(values: ModeDefaultSettings): Int = values.matchingCorrectHighlightMs ?: ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(matchingCorrectHighlightMs = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        val ms = valueIn(values)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.matching_correct_highlight_desc))
            ValueStepper(
                valueText = "${ms} ms",
                canDecrease = ms > ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MIN,
                onDecrease = { onChange(values.copy(matchingCorrectHighlightMs = (ms - ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_STEP).coerceAtLeast(ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MIN))) },
                canIncrease = ms < ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MAX,
                onIncrease = { onChange(values.copy(matchingCorrectHighlightMs = (ms + ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_STEP).coerceAtMost(ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MAX))) },
                decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
                onTextCommit = { text -> text.toIntOrNull()?.let { onChange(values.copy(matchingCorrectHighlightMs = it.coerceIn(ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MIN, ModeOptionDefaults.MATCHING_CORRECT_HIGHLIGHT_MS_MAX))) } }
            )
        }
    }
}

object MatchingHighlight : ModeOption(R.string.matching_highlight) {
    fun valueIn(values: ModeDefaultSettings): String = values.matchingHighlightStyle ?: ModeOptionDefaults.MATCHING_HIGHLIGHT_STYLE
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(matchingHighlightStyle = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
            ModeOptionHeader(getText(labelRes), getText(R.string.matching_highlight_desc))
            ConnectedButtonGroup(
                items = listOf("FILL", "BORDER"),
                selected = valueIn(values),
                labelFor = { if (it == "FILL") getText(R.string.highlight_fill) else getText(R.string.highlight_border) },
                onSelected = { onChange(values.copy(matchingHighlightStyle = it)) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Shared by Multiple Choice and List ([MatchingAllowMultipleGuesses] is worded differently since
 * Matching reveals a pair, not an answer, and would collide with the pre-existing
 * [MatchingShowCorrect] dialog feature). Shares [RequireConfirmTap]'s reason for needing
 * [ModeOptionContext.mode]: its default ([ModeDefaultSettings.allowMultipleGuesses],
 * [StudyState.allowMultipleGuesses]) varies by (category, mode).
 */
// Renamed from ShowCorrectOnMiss — the switch now directly reflects allowMultipleGuesses (on = may
// keep guessing) instead of its inverse (on = show correct answer immediately), matching the name.
object AllowMultipleGuesses : ModeOption(R.string.allow_multiple_guesses) {
    fun valueIn(values: ModeDefaultSettings, context: ModeOptionContext) =
        values.allowMultipleGuesses ?: ModeOptionDefaults.allowMultipleGuessesFor(context.category, context.mode)
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(allowMultipleGuesses = source.allowMultipleGuesses)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(R.string.allow_multiple_guesses_desc), valueIn(values, context)) {
            onChange(values.copy(allowMultipleGuesses = it))
        }
    }
}

/**
 * Renamed from MatchingShowCorrectOnMiss — Matching's flavor of [AllowMultipleGuesses] (shares its
 * field), worded around revealing a *pair* rather than an answer, and distinct from
 * [MatchingShowCorrect] just below: that one pops up a dialog on every wrong match regardless of
 * this setting; this one decides whether a wrong match ends that pair's attempt (revealing it on
 * the board, via [StudyState.matchingRevealPair]) or lets the user keep trying it.
 */
object MatchingAllowMultipleGuesses : ModeOption(R.string.matching_allow_multiple_guesses) {
    fun valueIn(values: ModeDefaultSettings, context: ModeOptionContext) =
        values.allowMultipleGuesses ?: ModeOptionDefaults.allowMultipleGuessesFor(context.category, context.mode)
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(allowMultipleGuesses = source.allowMultipleGuesses)

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        ModeSwitchRow(getText(labelRes), getText(R.string.matching_allow_multiple_guesses_desc), valueIn(values, context)) {
            onChange(values.copy(allowMultipleGuesses = it))
        }
    }
}

object MatchingShowCorrect : SwitchModeOption(R.string.matching_show_correct, R.string.matching_show_correct_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.matchingShowCorrectDialog ?: ModeOptionDefaults.MATCHING_SHOW_CORRECT_DIALOG
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(matchingShowCorrectDialog = value)
}

object ListRemoveGuessed : SwitchModeOption(R.string.list_remove_guessed, R.string.list_remove_guessed_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listRemoveGuessed ?: ModeOptionDefaults.LIST_REMOVE_GUESSED
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listRemoveGuessed = value)
}

object CrosswordHighlightWord : SwitchModeOption(R.string.crossword_highlight_word, R.string.crossword_highlight_word_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.crosswordHighlightWord ?: ModeOptionDefaults.CROSSWORD_HIGHLIGHT_WORD
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(crosswordHighlightWord = value)
}

object CrosswordAutoAdvanceCell : SwitchModeOption(R.string.crossword_auto_advance, R.string.crossword_auto_advance_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.crosswordAutoAdvanceCell ?: ModeOptionDefaults.CROSSWORD_AUTO_ADVANCE_CELL
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(crosswordAutoAdvanceCell = value)
}

object CrosswordCompactClues : SwitchModeOption(R.string.crossword_compact_clues, R.string.crossword_compact_clues_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.crosswordCompactClues ?: ModeOptionDefaults.CROSSWORD_COMPACT_CLUES
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(crosswordCompactClues = value)
}

object SpeakingFrontSpeed : ModeOption(R.string.speaking_front_speed) {
    fun valueIn(values: ModeDefaultSettings): Float = values.speakingFrontSpeed ?: ModeOptionDefaults.SPEAKING_FRONT_SPEED
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(speakingFrontSpeed = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SpeedStepper(
            labelRes, R.string.speaking_front_speed_desc, valueIn(values),
            min = ModeOptionDefaults.SPEAKING_FRONT_SPEED_MIN, max = ModeOptionDefaults.SPEAKING_FRONT_SPEED_MAX,
            step = ModeOptionDefaults.SPEAKING_FRONT_SPEED_STEP
        ) { onChange(values.copy(speakingFrontSpeed = it)) }
    }
}

object SpeakingBackSpeed : ModeOption(R.string.speaking_back_speed) {
    fun valueIn(values: ModeDefaultSettings): Float = values.speakingBackSpeed ?: ModeOptionDefaults.SPEAKING_BACK_SPEED
    override fun copyValue(source: ModeDefaultSettings, target: ModeDefaultSettings) = target.copy(speakingBackSpeed = valueIn(source))

    @Composable
    override fun Control(values: ModeDefaultSettings, context: ModeOptionContext, onChange: (ModeDefaultSettings) -> Unit) {
        SpeedStepper(
            labelRes, R.string.speaking_back_speed_desc, valueIn(values),
            min = ModeOptionDefaults.SPEAKING_BACK_SPEED_MIN, max = ModeOptionDefaults.SPEAKING_BACK_SPEED_MAX,
            step = ModeOptionDefaults.SPEAKING_BACK_SPEED_STEP
        ) { onChange(values.copy(speakingBackSpeed = it)) }
    }
}

object AutoListen : SwitchModeOption(R.string.auto_listen, R.string.auto_listen_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.autoListen ?: ModeOptionDefaults.AUTO_LISTEN
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(autoListen = value)
}

object ListenStartSound : SwitchModeOption(R.string.listen_start_sound, R.string.listen_start_sound_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listenStartSound ?: ModeOptionDefaults.LISTEN_START_SOUND
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listenStartSound = value)
}

object ListenCorrectSound : SwitchModeOption(R.string.listen_correct_sound, R.string.listen_correct_sound_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listenCorrectSound ?: ModeOptionDefaults.LISTEN_CORRECT_SOUND
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listenCorrectSound = value)
}

object ListenIncorrectSound : SwitchModeOption(R.string.listen_incorrect_sound, R.string.listen_incorrect_sound_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.listenIncorrectSound ?: ModeOptionDefaults.LISTEN_INCORRECT_SOUND
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(listenIncorrectSound = value)
}

/** Playback speed label, e.g. "1×" or "0.75×". */
private fun speedLabel(speed: Float): String = (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×"

/** Speed stepper for the audio and speaking speed options; the range and step come from the mode-options YAML via the caller. */
@Composable
private fun SpeedStepper(labelRes: Int, descriptionRes: Int, speed: Float, min: Float, max: Float, step: Float, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalStudiareDimensions.current.spacingSmall)) {
        ModeOptionHeader(getText(labelRes), getText(descriptionRes))
        ValueStepper(
            valueText = speedLabel(speed),
            canDecrease = speed > min, onDecrease = { onChange((speed - step).coerceAtLeast(min)) },
            canIncrease = speed < max, onIncrease = { onChange((speed + step).coerceAtMost(max)) },
            decreaseDescription = getText(R.string.decrease), increaseDescription = getText(R.string.increase),
            onTextCommit = { text -> text.toFloatOrNull()?.let { onChange(it.coerceIn(min, max)) } },
            isValid = { text -> text.toFloatOrNull()?.let { it in min..max } == true },
            allowDecimal = true
        )
    }
}

object AudioAutoAdvance : SwitchModeOption(R.string.audio_auto_advance, R.string.audio_auto_advance_desc) {
    override fun valueIn(values: ModeDefaultSettings) = values.audioAutoAdvance ?: ModeOptionDefaults.AUDIO_AUTO_ADVANCE
    override fun withValue(values: ModeDefaultSettings, value: Boolean) = values.copy(audioAutoAdvance = value)
}

/** Every mode option, in display order: inline options first, then the ones with their own section. */
internal val allModeOptions: List<ModeOption> = listOf(
    NumberOfAnswers,
    ShowCorrectLetters,
    MaxMemoryTiles,
    GridDensity,
    FreeformLayout,
    FreeformShowBothSides,
    FreeformSwipeNavigation,
    TypingIgnoreFormatting,
    TypingDisableAutocorrect,
    TypingShowLengthHint,
    TypedListenMultipleChoice,
    HearMatchAutoPlayAll,
    HideDifficultySelection,
    ContinuousSession,
    AnagramFirstLetterHint,
    AnagramUppercase,
    AnagramColorVowels,
    HangmanMaxMistakes,
    HangmanHideVisual,
    RequireConfirmTap,
    AllowMultipleGuesses,
    ListResetPosition,
    ListDimWrong,
    AutoAdvance,
    SpeakingFrontSpeed,
    SpeakingBackSpeed,
    AutoListen,
    ListenStartSound,
    ListenCorrectSound,
    ListenIncorrectSound,
    AutoAdvanceDelay,
    MatchingWrongDelay,
    MatchingCorrectHighlight,
    MatchingHighlight,
    MatchingAllowMultipleGuesses,
    MatchingShowCorrect,
    ListRemoveGuessed,
    CrosswordHighlightWord,
    CrosswordAutoAdvanceCell,
    CrosswordCompactClues,
    ShowCorrectWords,
    MemoryGrayMatched,
    MemoryPeek,
    MemoryGridColumnsPortrait,
    MemoryGridColumnsLandscape,
    MemoryWrongPair,
    MemoryCorrectPair,
    MemorySubmitAnswer,
    WordSearchHideFound,
    WordSearchHighlightColor,
    FlashcardAutoFlip,
    FlashcardDoubleTap,
    FlashcardRandomizeSide,
    AudioPlaybackSpeed,
    AudioReplayCount,
    AudioAnswerDelay,
    AudioNextCardDelay,
    AudioAutoAdvance,
    PromptSide,
    DifficultyWeighting,
    TimedSession,
    TimedSessionPauseOutsideSession,
    TimedSessionDisplayUpdateSecondsUnder60,
    TimedSessionDisplayUpdateSecondsOver60
)

/**
 * The options a study mode shows under [category], in display order. Which options each (category, mode)
 * pair lists, and their order, come from the `_modes:` key of mode-options.yaml.
 */
fun modeOptionsFor(category: StudyCategory, mode: SessionMode): List<ModeOption> {
    val byId = allModeOptions.associateBy { it.id }
    return ModeOptionLayout.optionIdsFor(category, mode).mapNotNull { byId[it] }
}

/**
 * [mode]'s other `StudyCategory` variants that also have [option] — the target set for Settings →
 * Mode Defaults' per-option "apply to all categories" action.
 */
fun otherCategoriesWithOption(option: ModeOption, category: StudyCategory, mode: SessionMode): List<Pair<StudyCategory, SessionMode>> =
    StudyCategory.entries.filter { it != category && mode in modesForCategory(it) && option.appliesTo(it, mode) }.map { it to mode }

/**
 * [mode]'s other `StudyCategory` variants, regardless of which options they list — the target set
 * for Settings → Mode Defaults' mode-level "apply to all categories" button (the whole settings
 * bundle, not one option).
 */
fun otherCategoriesWithMode(category: StudyCategory, mode: SessionMode): List<Pair<StudyCategory, SessionMode>> =
    StudyCategory.entries.filter { it != category && mode in modesForCategory(it) }.map { it to mode }

/**
 * Every `(category, mode)` pair other than the one currently open that has [option] at all — the
 * target set for Settings → Mode Defaults' "apply everywhere this option appears" action.
 */
fun everyOtherPairWithOption(option: ModeOption, category: StudyCategory, mode: SessionMode): List<Pair<StudyCategory, SessionMode>> =
    StudyCategory.entries.flatMap { c -> modesForCategory(c).map { c to it } }
        .filter { it != (category to mode) && option.appliesTo(it.first, it.second) }

/**
 * Shows [message] with an Undo action; tapping it restores every pair in [snapshot] via
 * [FlashcardViewModel.restoreModeDefaults]. Shared by Settings → Mode Defaults' per-option/per-mode
 * apply actions and the "Save as Category/Mode Default" buttons in the session dialogs.
 */
fun confirmModeDefaultsChange(
    scope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    undoLabel: String,
    message: String,
    snapshot: List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>>,
    viewModel: FlashcardViewModel
) {
    scope.launch {
        val result = snackbarHostState.showSnackbar(message = message, actionLabel = undoLabel)
        if (result == SnackbarResult.ActionPerformed) viewModel.restoreModeDefaults(snapshot)
    }
}

/** [confirmModeDefaultsChange] with the standard "applied to N categories" message. */
fun confirmModeDefaultsApply(
    scope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    undoLabel: String,
    androidContext: android.content.Context,
    targets: List<Pair<StudyCategory, SessionMode>>,
    snapshot: List<Pair<Pair<StudyCategory, SessionMode>, ModeDefaultSettings>>,
    viewModel: FlashcardViewModel
) {
    confirmModeDefaultsChange(scope, snackbarHostState, undoLabel, androidContext.getString(R.string.mode_default_applied_format, targets.size), snapshot, viewModel)
}

/**
 * "Save as Category Default" / "Save as Mode Default" — pushes [currentValues] (a session's own
 * in-progress option draft) back into the stored Settings → Mode Defaults for just [category]+[mode],
 * or for every category sharing [mode], via [FlashcardViewModel.applyAllOptionsToCategories]. Shared by
 * the Create Study Session dialog and the live in-session Session Options editor.
 */
@Composable
fun SaveAsDefaultButtons(
    category: StudyCategory,
    mode: SessionMode,
    currentValues: ModeDefaultSettings,
    viewModel: FlashcardViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val dimensions = LocalStudiareDimensions.current
    val scope = rememberCoroutineScope()
    val androidContext = LocalContext.current
    val undoLabel = getText(R.string.undo)
    val modeCategoryTargets = remember(category, mode) { otherCategoriesWithMode(category, mode) }

    // Keeps the two buttons' labels visually balanced: when the narrower "Category" button's
    // text wraps to two lines, "Mode" (one word shorter, so it'd otherwise fit on one line) gets
    // its own forced break before "Default" too, instead of sitting shorter and off-center.
    var categoryLabelWrapped by remember { mutableStateOf(false) }
    val modeDefaultText = getText(R.string.save_as_mode_default)
    val modeDefaultDisplayText = if (categoryLabelWrapped) {
        modeDefaultText.substringBeforeLast(" ") + "\n" + modeDefaultText.substringAfterLast(" ")
    } else {
        modeDefaultText
    }

    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
        FilledTonalButton(
            onClick = {
                val snapshot = viewModel.applyAllOptionsToCategories(currentValues, listOf(category to mode))
                confirmModeDefaultsChange(scope, snackbarHostState, undoLabel, androidContext.getString(R.string.saved_as_category_default_message), snapshot, viewModel)
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(
                text = getText(R.string.save_as_category_default),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                onTextLayout = { categoryLabelWrapped = it.lineCount > 1 }
            )
        }

        FilledTonalButton(
            onClick = {
                val targets = listOf(category to mode) + modeCategoryTargets
                val snapshot = viewModel.applyAllOptionsToCategories(currentValues, targets)
                confirmModeDefaultsChange(scope, snackbarHostState, undoLabel, androidContext.getString(R.string.saved_as_mode_default_format, targets.size), snapshot, viewModel)
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(dimensions.cornerRadiusButton)
        ) {
            Text(
                text = modeDefaultDisplayText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Saves a [ModeDefaultSettings] through rememberSaveable (session dialog state survives rotation). */
val ModeDefaultSettingsSaver = androidx.compose.runtime.saveable.Saver<ModeDefaultSettings, String>(
    save = { it.toJson().toString() },
    restore = { ModeDefaultSettings.fromJson(org.json.JSONObject(it)) }
)

/** The options that render inside the dialog's Mode Settings section for [mode] under [category]. */
@Composable
fun ModeOptionsInline(
    category: StudyCategory,
    mode: SessionMode,
    values: ModeDefaultSettings,
    context: ModeOptionContext,
    onChange: (ModeDefaultSettings) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedContent(
        targetState = category to mode,
        transitionSpec = {
            fadeIn(animationSpec = tween(220, delayMillis = 90)) togetherWith
                fadeOut(animationSpec = tween(90)) using SizeTransform(clip = false)
        },
        label = "modeSettingsAnim"
    ) { (targetCategory, targetMode) ->
        Column(verticalArrangement = Arrangement.spacedBy(dimensions.spacingSmall)) {
            modeOptionsFor(targetCategory, targetMode).filter { !it.dialogSection && it.isVisible(values) }.forEach { option ->
                option.Control(values, context, onChange)
            }
        }
    }
}

/** The options that render as their own dialog sections for [mode] under [category] - the Session
 *  Options tab's content (Difficulty Weighting / Timed Session / Continuous Session). Always fully
 *  expanded now (CreateStudySessionScreen's tabbed layout has no collapsible sections anywhere) -
 *  each still has its own on/off switch in the header via [ModeOption.headerSwitchValue]. */
@Composable
fun ModeOptionDialogSections(
    category: StudyCategory,
    mode: SessionMode,
    values: ModeDefaultSettings,
    context: ModeOptionContext,
    onChange: (ModeDefaultSettings) -> Unit
) {
    // Guided (FSRS) picks its own cards, so difficulty weighting isn't listed under GUIDED_* at all.
    val options = modeOptionsFor(category, mode).filter { it.dialogSection && it.isVisible(values) }
    options.forEachIndexed { index, option ->
        // Switched off (e.g. Difficulty Weighting/Timed Session unchecked): the section's own
        // Control() still configures a value that won't currently be used, so dim it and block
        // input instead of leaving it fully interactive - unlike Settings → Mode Defaults, which
        // intentionally lets every option be pre-configured regardless of its own on/off state
        // (see DifficultyWeighting/TimedSession's own Control() comments).
        val disabled = option.headerSwitchValue(values) == false
        DialogSection(
            title = getText(option.labelRes),
            // Shown tight under the title (see DialogSection's own non-collapsible subtitle
            // handling) - same sizing/positioning as every other option's title+description pair.
            subtitle = option.explainerRes?.let { getText(it) },
            // The last section's own trailing divider would double up with the tab's own divider
            // pinned above its footer in the session dialog.
            showDivider = index != options.lastIndex,
            switchChecked = option.headerSwitchValue(values),
            onSwitchChange = { onChange(option.withHeaderSwitchValue(values, context, it)) }
        ) {
            Box(modifier = if (disabled) Modifier.alpha(0.38f) else Modifier) {
                option.Control(values, context, onChange)
                if (disabled) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                    )
                }
            }
        }
    }
}

/** Screens whose top bar gets the in-session settings button while a session is running. */
val sessionOptionScreens: Set<ShortcutScreen> = setOf(
    ShortcutScreen.FLASHCARD, ShortcutScreen.TYPING_SCORED, ShortcutScreen.LIST_QUIZ, ShortcutScreen.MULTIPLE_CHOICE,
    ShortcutScreen.MATCHING, ShortcutScreen.MEMORY, ShortcutScreen.TYPING, ShortcutScreen.ANAGRAM,
    ShortcutScreen.HANGMAN, ShortcutScreen.CROSSWORD, ShortcutScreen.WORD_SEARCH, ShortcutScreen.FREEFORM,
    ShortcutScreen.AUDIO, ShortcutScreen.LISTEN_TYPE, ShortcutScreen.SEE_SPEAK, ShortcutScreen.HEAR_MATCH
)

/**
 * Top-bar settings button for a running session. Opens [SessionOptionsDialog] for the session's
 * mode, unless [onOpenSessionSheet] is given (the screen hosts the study-session side sheet via
 * SessionSheetHost) — then it opens that sheet's Progress tab instead, which is the sheet's own
 * entry point and already contains the Mode Options tab this button used to open directly.
 */
@Composable
fun SessionOptionsAction(
    viewModel: FlashcardViewModel,
    screenId: ShortcutScreen,
    onOpenSessionSheet: ((SessionSheetTab) -> Unit)? = null
) {
    val state = viewModel.studyState
    if (state == null || screenId !in sessionOptionScreens) return
    var showDialog by remember { mutableStateOf(false) }
    val seenInAppTipGroups by viewModel.seenInAppTipGroups.collectAsState()
    val showSessionSheetTip = onOpenSessionSheet != null &&
        seenInAppTipGroups != null &&
        "study_session_sheet" !in (seenInAppTipGroups ?: emptySet())
    val sessionSheetTipSteps = listOf(
        CoachTipStep(
            id = "study_session_sheet",
            title = getText(R.string.tip_session_sheet_title),
            body = getText(R.string.tip_session_sheet_body)
        )
    )
    val sessionSheetTipController = if (showSessionSheetTip) {
        CoachTipController(
            steps = sessionSheetTipSteps,
            activeStepIndex = 0,
            onPrevious = {},
            onNext = { viewModel.markInAppTipGroupSeen("study_session_sheet") },
            onDismissAll = { viewModel.dismissAllInAppTips() },
            onDismissOutside = { viewModel.markInAppTipGroupSeen("study_session_sheet") }
        )
    } else null

    val onClick = { if (onOpenSessionSheet != null) onOpenSessionSheet(SessionSheetTab.PROGRESS) else showDialog = true }
    CoachTooltipAnchor(
        stepId = "study_session_sheet",
        controller = sessionSheetTipController,
        positioning = androidx.compose.material3.TooltipAnchorPosition.Below,
        highlightShape = androidx.compose.foundation.shape.CircleShape,
        highlightContainerAlpha = 0.4f
    ) {
        TooltipIconButton(
            description = getText(R.string.session_options),
            onClick = onClick,
            modifier = Modifier.withCtrlShortcut(
                Key.O,
                "Ctrl+O",
                aliasKeys = listOf(Key.Backslash),
                id = "session.options"
            ) { onClick() }
        ) {
            net.ericclark.studiare.components.MaterialSymbol(
                codepoint = net.ericclark.studiare.components.MaterialSymbols.SIDE_NAVIGATION,
                contentDescription = getText(R.string.session_options)
            )
        }
    }
    if (showDialog) {
        SessionOptionsDialog(
            category = state.currentCategory(),
            mode = state.studyMode,
            values = state.sessionOptions(),
            deckDefaultPromptSide = state.deckWithCards.deck.defaultPromptSide,
            viewModel = viewModel,
            onChange = { viewModel.updateSessionOptions(it) },
            onDismiss = { showDialog = false }
        )
    }
}



/** The mode's options that can change in a running session. Start-only options are left out. */
@Composable
fun SessionOptionsContent(
    category: StudyCategory,
    mode: SessionMode,
    values: ModeDefaultSettings,
    deckDefaultPromptSide: CardSide,
    viewModel: FlashcardViewModel,
    snackbarHostState: SnackbarHostState,
    onChange: (ModeDefaultSettings) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val context = ModeOptionContext(maxForDifficulty = { 0 }, category = category, mode = mode, deckDefaultPromptSide = deckDefaultPromptSide)
    val expandedIds = remember { mutableStateListOf<String>() }
    val options = modeOptionsFor(category, mode).filter { it.sessionEdit == SessionEdit.LIVE && it.isVisible(values) }

    Column(modifier = Modifier.fillMaxWidth()) {
        val inlineOptions = options.filter { !it.dialogSection }
        val collapsibleOptions = options.filter { it.dialogSection }
        if (inlineOptions.isNotEmpty() || collapsibleOptions.isNotEmpty()) {
            SideSheetSection(
                title = getText(R.string.session_options_section_title),
                description = getText(R.string.session_options_section_desc),
                showDivider = true
            ) {
                inlineOptions.forEach { option ->
                    option.Control(values, context, onChange)
                }
                collapsibleOptions.forEach { option ->
                    val expanded = option.id in expandedIds
                    DialogSection(
                        title = getText(option.labelRes),
                        subtitle = option.summary(values, context).orEmpty(),
                        isExpanded = expanded,
                        onToggle = { if (expanded) expandedIds.remove(option.id) else expandedIds.add(option.id) },
                        titleColor = MaterialTheme.colorScheme.primary,
                        titleFontWeight = FontWeight.Bold
                    ) {
                        option.Control(values, context, onChange)
                    }
                }
            }
        }
        SideSheetSection(
            title = getText(R.string.session_save_defaults_section_title),
            description = getText(R.string.session_save_defaults_section_desc),
            showDivider = false
        ) {
            SaveAsDefaultButtons(category, mode, values, viewModel, snackbarHostState)
        }
    }
}

@Composable
fun SessionOptionsDialog(
    category: StudyCategory,
    mode: SessionMode,
    values: ModeDefaultSettings,
    deckDefaultPromptSide: CardSide,
    viewModel: FlashcardViewModel,
    onChange: (ModeDefaultSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val snackbarHostState = remember { SnackbarHostState() }
    AnimatedDialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        // See rememberDesktopSafeDialogTopPadding's doc comment: a centered Card capped at a
        // fraction of the full window height can otherwise poke up under the desktop chrome.
        Box(
            modifier = Modifier.fillMaxSize().padding(top = rememberDesktopSafeDialogTopPadding()),
            contentAlignment = Alignment.Center
        ) {
        Card(
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .fillMaxHeight(0.9f)
                .dialogKeyboardNav(onDismiss = onDismiss),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box {
                // Title and Done stay fixed; only the options scroll, so Done is always visible
                Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                    Text(getText(R.string.session_options), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(dimensions.spacingMedium))
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    ) {
                        SessionOptionsContent(category, mode, values, deckDefaultPromptSide, viewModel, snackbarHostState, onChange)
                    }
                    Spacer(Modifier.height(dimensions.spacingLarge))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .withShortcut(Key.Escape, "Esc") { onDismiss() },
                        shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                    ) { Text(getText(R.string.done)) }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = dimensions.paddingMedium)
                )
            }
        }
        }
    }
}

