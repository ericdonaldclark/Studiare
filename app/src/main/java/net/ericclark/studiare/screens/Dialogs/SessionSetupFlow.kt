package net.ericclark.studiare.screens.Dialogs

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.data.SessionMode
import net.ericclark.studiare.studymodes.WhisperFirstUsePromptContent
import net.ericclark.studiare.screens.UI_Components.HdLanguageSelectionDialogContent
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.findActivity
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * The still-relevant "first run" concerns for starting a session, shown one at a time, in the same
 * dialog, by [SessionSetupHost] - consolidates what used to be three independently-wired prompts
 * (HD voice, Whisper/speech recognition, and an Audio-only notification explainer) plus a new
 * Timed Session one, instead of each screen/dialog managing its own ad hoc dismiss-once state and
 * popping up as its own separate, visually disconnected dialog.
 */
enum class SessionSetupStep { MICROPHONE_PERMISSION, HD_VOICE, SPEECH_RECOGNITION, AUDIO_NOTIFICATIONS, TIMED_NOTIFICATIONS }

/** Drives [SessionSetupHost] through whichever [SessionSetupStep]s apply to one session start,
 *  one at a time - [request] with an empty list runs [onFinished] immediately (nothing pending). */
class SessionSetupState {
    var steps by mutableStateOf<List<SessionSetupStep>>(emptyList())
        private set
    var index by mutableStateOf(0)
        private set
    private var onFinished: (() -> Unit)? = null

    val current: SessionSetupStep? get() = steps.getOrNull(index)

    fun request(pending: List<SessionSetupStep>, onFinished: () -> Unit) {
        if (pending.isEmpty()) {
            onFinished()
            return
        }
        steps = pending
        index = 0
        this.onFinished = onFinished
    }

    /** Resolves the current step (addressed or skipped) and moves to the next pending one, or
     *  finishes the whole flow once the list is exhausted. */
    fun advance() {
        index++
        if (index >= steps.size) {
            val finish = onFinished
            steps = emptyList()
            index = 0
            onFinished = null
            finish?.invoke()
        }
    }

    /** Returns to the previous step without resolving the current one - only ever called while
     *  [index] > 0, since the first step has nothing before it to go back to. */
    fun goBack() {
        if (index > 0) index--
    }

    /** Abandons the whole flow without ever calling [onFinished] - the session never starts.
     *  Called both by [SessionSetupStep.MICROPHONE_PERMISSION]'s own Cancel button (that step
     *  can't be "skipped past" like the others, since the mode genuinely can't run without it)
     *  and by [SessionSetupHost]'s scrim-click/back dismissal on any step. */
    fun abort() {
        steps = emptyList()
        index = 0
        onFinished = null
    }
}

@Composable
fun rememberSessionSetupState(): SessionSetupState = remember { SessionSetupState() }

/** Whether `POST_NOTIFICATIONS` is already granted (or there's nothing to grant below API 33) -
 *  mirrors the exact condition the original Audio-only explainer used: nothing to explain once
 *  this is already true. */
fun notificationPermissionGranted(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** Whether `RECORD_AUDIO` is already granted - unlike every other permission this flow asks
 *  about, there's no "asked before" flag: a mic-requiring mode asks again on every session start
 *  until it's actually granted, since the mode genuinely can't run without it. */
fun microphonePermissionGranted(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * The pending step list for starting [mode] with [timedSessionEnabled] - a plain function (not
 * reactive state) so callers compute it fresh at the moment "Start Session" is actually pressed,
 * from values they already read via `collectAsState()`/[notificationPermissionGranted].
 */
fun pendingSessionSetupSteps(
    mode: SessionMode,
    timedSessionEnabled: Boolean,
    micPermissionGranted: Boolean,
    pendingVoiceLanguages: List<String>,
    hasPromptedWhisperModel: Boolean,
    whisperModelSize: String?,
    notificationPromptShown: Boolean,
    hasPromptedTimedSessionNotifications: Boolean,
    notificationPermissionGranted: Boolean
): List<SessionSetupStep> = listOfNotNull(
    // First and mandatory: there's no point offering a speech-recognition model (or anything
    // else) for a mic-based mode before the mic itself is actually usable.
    SessionSetupStep.MICROPHONE_PERMISSION.takeIf { modeNeedsMicrophone(mode) && !micPermissionGranted },
    SessionSetupStep.HD_VOICE.takeIf { mode.usesVoices() && pendingVoiceLanguages.isNotEmpty() },
    SessionSetupStep.SPEECH_RECOGNITION.takeIf { mode == SessionMode.SEE_SPEAK && !hasPromptedWhisperModel && whisperModelSize == null },
    SessionSetupStep.AUDIO_NOTIFICATIONS.takeIf { mode == SessionMode.AUDIO && !notificationPromptShown && !notificationPermissionGranted },
    SessionSetupStep.TIMED_NOTIFICATIONS.takeIf { timedSessionEnabled && !hasPromptedTimedSessionNotifications && !notificationPermissionGranted }
)

/** Whether [mode] needs `RECORD_AUDIO` to function at all - today, only Listen & Speak/Text-to-
 *  Speech's spoken-answer recognition (`classifySpokenAttempt` in `SpokenListenMode.kt`). */
internal fun modeNeedsMicrophone(mode: SessionMode): Boolean = mode == SessionMode.SEE_SPEAK

/**
 * One notification step's content: three stacked choices, not a plain accept/decline -
 * [onDecline] (never ask again for this feature), [onSkip] (ask again next time - doesn't touch
 * the saved preference or the "asked" flag at all), and [onAllow] (request `POST_NOTIFICATIONS`,
 * reporting whether it was actually granted). [settingsLocation] names where the toggle lives in
 * Settings, so declining/skipping doesn't feel like a dead end. No padding/dialog chrome of its
 * own - [SessionSetupHost]'s shared shell supplies both. [canGoBack]/[onBack] add a bottom-left
 * "Back" for every step after the first.
 */
@Composable
private fun SessionNotificationExplainerContent(
    title: String,
    description: String,
    settingsLocation: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onDecline: () -> Unit,
    onSkip: () -> Unit,
    onAllow: (granted: Boolean) -> Unit
) {
    val dimensions = LocalStudiareDimensions.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        onAllow(isGranted)
    }
    Column {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(dimensions.spacingMedium))
        Text(description, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            stringResource(R.string.notification_explainer_settings_location, settingsLocation),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(dimensions.spacingLarge))

        // Back (bottom-left, when there's a previous step) and the three choices (bottom-right,
        // stacked, all sharing the widest one's width via IntrinsicSize.Max) share the same row
        // so both sit at the same bottom corner-anchored baseline.
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            if (canGoBack) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.withShortcut(Key.B, "B") { onBack() }
                ) { Text(getText(R.string.back)) }
            }
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier.width(IntrinsicSize.Max),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .withShortcut(Key.D, "D", centerOnTarget = true) { onDecline() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.notification_explainer_decline)) }
                Spacer(Modifier.height(dimensions.spacingSmall))
                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .withShortcut(Key.S, "S", centerOnTarget = true) { onSkip() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.skip_for_now)) }
                Spacer(Modifier.height(dimensions.spacingSmall))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .withCtrlShortcut(
                            Key.Enter,
                            "Ctrl+↵",
                            aliasKeys = listOf(Key.NumPadEnter),
                            centerOnTarget = true
                        ) { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.notification_explainer_allow)) }
            }
        }
    }
}

/**
 * [SessionSetupStep.MICROPHONE_PERMISSION]'s content - unlike every other step, there's no "skip
 * for now"/"dismiss" option here, only Cancel (aborts starting the session entirely via
 * [onCancel]) and Grant (requests `RECORD_AUDIO`, reporting [onGranted] only once it's actually
 * granted - denying leaves this step showing, offering the app's settings page once Android stops
 * showing the system prompt itself). The body text says plainly that this one is mandatory, so it
 * doesn't read like the other steps' optional asks.
 */
@Composable
private fun MicrophonePermissionContent(onCancel: () -> Unit, onGranted: () -> Unit) {
    val dimensions = LocalStudiareDimensions.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var deniedForGood by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onGranted()
        } else {
            deniedForGood = activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column {
        Text(getText(R.string.microphone_setup_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(dimensions.spacingMedium))
        Text(getText(R.string.microphone_setup_body), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(dimensions.spacingSmall))
        Text(
            getText(R.string.microphone_setup_mandatory_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(dimensions.spacingLarge))

        val triggerGrantAction = {
            if (deniedForGood) {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.fromParts("package", context.packageName, null))
                )
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.withShortcut(Key.Escape, "Esc") { onCancel() }
            ) { Text(getText(R.string.cancel)) }
            Button(
                onClick = triggerGrantAction,
                modifier = Modifier.withCtrlShortcut(
                    Key.Enter,
                    "Ctrl+↵",
                    aliasKeys = listOf(Key.NumPadEnter)
                ) { triggerGrantAction() },
                shape = RoundedCornerShape(dimensions.cornerRadiusButton)
            ) { Text(getText(if (deniedForGood) R.string.open_microphone_settings else R.string.grant_permission)) }
        }
    }
}

/**
 * One shared dialog shell for whichever step [state] is currently on - each step's own content
 * (no dialog chrome of its own) swaps inside it, so the whole sequence reads as one multi-step
 * setup flow rather than a series of separate, visually disconnected dialogs. Each step is wired
 * to call [SessionSetupState.advance] on its own way out instead of finishing the flow directly -
 * the one integration point `CreateStudySessionDialog` needs regardless of how many steps apply.
 */
@Composable
fun SessionSetupHost(state: SessionSetupState, viewModel: FlashcardViewModel) {
    val current = state.current ?: return
    val dimensions = LocalStudiareDimensions.current
    val context = LocalContext.current
    val stepNumber = state.index + 1
    val totalSteps = state.steps.size
    val isFirstStep = stepNumber <= 1
    val isLastStep = stepNumber >= totalSteps
    val maxDialogHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp

    // Back press always dismisses the underlying Dialog (see AnimatedDialog's own doc comment),
    // so there's no real way to block it outright. Leaving via scrim/back abandons the whole
    // session start rather than silently advancing/skipping into the next step (or, on the last
    // step, starting a session the user never actually confirmed) - no confirmation dialog, since
    // nothing is lost: any choice already made this run (e.g. a downloaded HD voice) is persisted
    // via its own preference regardless, and re-opening Create Study Session costs nothing.
    // usePlatformDefaultWidth = false matches every other full-width/LazyColumn-based dialog in
    // this app (see AnimatedDialog's own doc comment) - without it the platform's own default
    // width measurement fights this shell's widthIn(max = 560.dp), rendering everything far
    // narrower than intended.
    AnimatedDialog(
        onDismissRequest = { state.abort() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        dismissOnScrimClick = false
    ) {
        Card(
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(min = 280.dp, max = maxDialogHeight)
                .dialogKeyboardNav(onDismiss = { state.abort() }),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge)) {
                // Shared across every step so the sequence reads as one flow - only shown when
                // there's more than one step, so the common single-step case isn't cluttered with
                // a redundant "1 of 1."
                if (totalSteps > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            getText(R.string.session_setup_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            stringResource(R.string.session_setup_step_counter, stepNumber, totalSteps),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(dimensions.spacingSmall))
                    LinearProgressIndicator(
                        progress = { stepNumber.toFloat() / totalSteps },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(dimensions.spacingMedium))
                }

                when (current) {
                    SessionSetupStep.MICROPHONE_PERMISSION -> {
                        MicrophonePermissionContent(
                            onCancel = { state.abort() },
                            onGranted = { state.advance() }
                        )
                    }
                    SessionSetupStep.HD_VOICE -> {
                        val downloadedLanguages by viewModel.downloadedHdLanguages.collectAsState()
                        val voiceDownload by viewModel.voiceDownload.collectAsState()
                        // Fixed for this showing, so rows don't vanish as their downloads finish.
                        val pending = remember { viewModel.pendingVoiceLanguages() }
                        HdLanguageSelectionDialogContent(
                            languages = pending,
                            downloadedLanguages = downloadedLanguages,
                            languageSizes = remember(pending) { pending.associateWith { viewModel.getFormattedModelSize(it) } },
                            voiceDownload = voiceDownload,
                            onDownload = { viewModel.startHdLanguageDownload(context, it) }, // stays on this step to show progress
                            onCancelDownload = { viewModel.cancelVoiceDownload() },
                            canGoBack = !isFirstStep,
                            onBack = { state.goBack() },
                            isLastStep = isLastStep,
                            onProceed = { state.advance() },
                            onDismissForThese = { viewModel.dismissVoicePromptFor(pending); state.advance() },
                            onDismissForAll = { viewModel.dismissVoicePromptForAll(); state.advance() }
                        )
                    }
                    SessionSetupStep.SPEECH_RECOGNITION -> {
                        WhisperFirstUsePromptContent(
                            viewModel = viewModel,
                            canGoBack = !isFirstStep,
                            onBack = { state.goBack() },
                            isLastStep = isLastStep,
                            onSkip = { state.advance() },
                            onDismissPermanently = {
                                viewModel.setHasPromptedWhisperModel()
                                state.advance()
                            }
                        )
                    }
                    SessionSetupStep.AUDIO_NOTIFICATIONS -> {
                        SessionNotificationExplainerContent(
                            title = getText(R.string.notification_explainer_title),
                            description = getText(R.string.audio_notification_explainer_desc),
                            settingsLocation = getText(R.string.audio_voice_category),
                            canGoBack = !isFirstStep,
                            onBack = { state.goBack() },
                            // Decline: never ask again. Skip: leave the "asked" flag untouched, so
                            // the next session that qualifies asks again - unlike every other way
                            // out of this step, this one doesn't persist anything.
                            onDecline = { viewModel.markNotificationPromptShown(); state.advance() },
                            onSkip = { state.advance() },
                            onAllow = { granted ->
                                viewModel.markNotificationPromptShown()
                                if (granted) viewModel.setAudioSessionNotificationsEnabled(true)
                                state.advance()
                            }
                        )
                    }
                    SessionSetupStep.TIMED_NOTIFICATIONS -> {
                        SessionNotificationExplainerContent(
                            title = getText(R.string.notification_explainer_title),
                            description = getText(R.string.timed_notification_explainer_desc),
                            settingsLocation = getText(R.string.mode_defaults_title),
                            canGoBack = !isFirstStep,
                            onBack = { state.goBack() },
                            onDecline = { viewModel.markTimedSessionNotificationPromptShown(); state.advance() },
                            onSkip = { state.advance() },
                            onAllow = { granted ->
                                viewModel.markTimedSessionNotificationPromptShown()
                                if (granted) viewModel.setTimedSessionNotificationsEnabled(true)
                                state.advance()
                            }
                        )
                    }
                }
            }
        }
    }
}
