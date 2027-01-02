package net.ericclark.studiare

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.FirebaseApp
import net.ericclark.studiare.data.DESKTOP_MIN_WIDTH_DP
import net.ericclark.studiare.components.parseHexColor
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.ui.theme.CompactDimensions
import net.ericclark.studiare.ui.theme.ComfortableDimensions
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions
import net.ericclark.studiare.ui.theme.NormalDimensions
import net.ericclark.studiare.ui.theme.StudiareTheme
import net.ericclark.studiare.ui.theme.generateCustomScheme
import net.ericclark.studiare.components.AppLogger
import androidx.navigation.navArgument
import androidx.navigation.NavType
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.windowInsetsPadding
import net.ericclark.studiare.components.WindowSizeOverlay
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.key.isAltPressed
import net.ericclark.studiare.screens.UI_Components.DockDestination
import net.ericclark.studiare.screens.UI_Components.TileNavDirection
import net.ericclark.studiare.screens.UI_Components.clearKeyboardFocusOnPointerDown
import net.ericclark.studiare.screens.UI_Components.stepDockFocus
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.icons.filled.AcUnit
import net.ericclark.studiare.screens.Dialogs.FirstTimeSetupDialog
import net.ericclark.studiare.screens.Dialogs.TutorialDialog
import net.ericclark.studiare.screens.Screens.CollectionManagerScreen
import net.ericclark.studiare.screens.Screens.DeckEditorScreen
import net.ericclark.studiare.screens.Screens.DeckListScreen
import net.ericclark.studiare.screens.Screens.RecentsScreen
import net.ericclark.studiare.screens.Screens.SetManagerScreen
import net.ericclark.studiare.screens.Screens.SettingsScreen
import net.ericclark.studiare.screens.Screens.SimpleEditorScreen
import net.ericclark.studiare.screens.Screens.StudyModeSelectionScreen

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Defers a screen's genuinely expensive first composition until after the NavHost transition
 * into it visually settles, instead of it swallowing the transition whole — the same proven
 * pattern hand-copied across SimpleEditorScreen.kt/DeckEditorScreen.kt/RecentsScreen.kt/
 * StudyModeSelectionScreen.kt/CreateStudySessionScreen.kt/SettingsScreen.kt (twice), finally
 * factored out here now that the 15 study mode screens need it too. Wrap your expensive content
 * in `AnimatedVisibility(visible = rememberMainContentReady(), enter = fadeIn(), exit =
 * ExitTransition.None, modifier = Modifier.fillMaxSize())`. DEBUG-only: a release build's
 * baseline profile already covers first-composition cost; a debug build is always
 * JIT-interpreted regardless, so the swallowed-transition risk this exists for is still real
 * there.
 */
@Composable
fun rememberMainContentReady(): Boolean {
    val navAnimatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    var ready by remember { mutableStateOf(!BuildConfig.DEBUG || navAnimatedVisibilityScope == null) }
    LaunchedEffect(navAnimatedVisibilityScope) {
        if (!BuildConfig.DEBUG) return@LaunchedEffect
        val transition = navAnimatedVisibilityScope?.transition ?: return@LaunchedEffect
        snapshotFlow { transition.currentState }.first { it == androidx.compose.animation.EnterExitState.Visible }
        ready = true
    }
    return ready
}

/**
 * Container transform for a resumed/active study session: the session's tile (Study Hub's
 * StudyHubTiles.kt, Recents' own row) visually expands into this session's study mode screen,
 * instead of catalog #15/16's previous plain fade/slide. Reuses the exact infrastructure already
 * proven for `CommonFlashcard`'s own card-to-card morph (same `session_card_$sessionId` shared
 * key, same `SharedTransitionScope.ResizeMode.scaleToBounds()`) — applied one level up, to each
 * mode's outer Scaffold, instead of matching each mode's own internal content pixel-for-pixel
 * (which would mean redesigning 15 screens' first-frame content to mirror their own tile preview,
 * far beyond what a transition fix should cost). The tradeoff: the *container* (the screen's
 * background bounds) morphs smoothly from the tile's bounds; the content inside still just
 * fades/pops in normally. No-op (returns an unchanged Modifier) outside a NavHost transition, or
 * when there's no session to anchor to (sessionId empty — e.g. this screen was reached by
 * creating a brand new session rather than resuming one, so no tile exists to morph from).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sessionCardContainerTransform(sessionId: String): Modifier {
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalNavAnimatedVisibilityScope.current
    return if (sharedTransitionScope != null && animatedVisibilityScope != null && sessionId.isNotEmpty()) {
        with(sharedTransitionScope) {
            this@sessionCardContainerTransform.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "session_card_$sessionId"),
                animatedVisibilityScope = animatedVisibilityScope,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds()
            )
        }
    } else {
        this@sessionCardContainerTransform
    }
}
val LocalWindowWidthSizeClass = compositionLocalOf<WindowWidthSizeClass> { error("No Width Size provided") }
val LocalWindowHeightSizeClass = compositionLocalOf<WindowHeightSizeClass> { error("No Height Size provided") }
// The one shared "is this wide enough for the desktop multi-pane treatment" breakpoint —
// previously recomputed independently (and inconsistently) in MainActivity and DecksScreen.
// Deliberately a custom threshold (DESKTOP_MIN_WIDTH_DP, above WindowWidthSizeClass.Expanded's
// own 840dp) rather than reusing a stock size class, so it needs its own CompositionLocal.
val LocalIsDesktopWidth = compositionLocalOf<Boolean> { error("No desktop-width flag provided") }
// Top system-chrome inset captured from the Activity window itself (status bar + cutout + desktop
// caption bar, plus a 40dp desktop/freeform floor even when a desktop window is shrunk to Compact).
// Forwarded to Dialog/modal windows whose own WindowInsets.safeDrawing often drops captionBar to 0dp.
val LocalActivitySafeTopPadding = compositionLocalOf { 0.dp }
// Whether the app's side sheets (SessionSheetHost/SortShortcutsSheetHost/ShortcutsSheetHost/
// DeckEditorSheetHost) and their opening icon should sit on the screen's leading (left, in LTR)
// edge instead of the trailing (right) edge - a user setting, default false, under
// Settings > Customization. Defaults to false (rather than erroring) so a context that never
// provides it - e.g. a @Preview - just gets the default trailing placement.
val LocalSideSheetOnLeft = compositionLocalOf { false }
// Lets AnimatedDialog (CommonDialogs.kt) draw the debug WindowSizeOverlay inside its own Dialog
// window too — a Compose Dialog opens a separate Android Window that paints above the activity's,
// so the overlay's original single top-level placement in this file was invisible behind any
// open dialog. Defaults to false (rather than erroring like the locals above) so dialogs shown
// from a context that never provided it — e.g. a @Preview — don't crash.
val LocalShowSizeOverlay = compositionLocalOf { false }
// The user-granted shared-storage folder new card media is copied into (see
// MediaStorageUtils.copyMediaToStorage), or null if none has been granted yet. Read-only here;
// request a (re-)grant via LocalEnsureMediaFolder instead of writing this directly.
val LocalMediaFolderUri = compositionLocalOf<String?> { null }
// Ensures the media-folder grant exists before running [onReady]: if a folder is already granted
// and still accessible, calls [onReady] with its Uri string immediately; otherwise launches the
// one-time SAF folder picker first, persists whatever the user chooses, and calls [onReady]
// regardless of outcome — with the newly granted Uri string, or null if the user dismissed the
// picker without choosing one. There is no app-private fallback: a null means the caller must
// tell the user media can't be attached yet. Defaults to calling [onReady] with null (no picker)
// so a context that never provides it — e.g. a @Preview — doesn't crash.
val LocalEnsureMediaFolder = compositionLocalOf<(onReady: (String?) -> Unit) -> Unit> { { onReady -> onReady(null) } }
// The deck a card being edited right now belongs to (or its live-typed name, while still being
// created) — media newly attached to that card's notes is copied into a subfolder named after it
// (see MediaStorageUtils.copyMediaToStorage), rather than loose in the root of the user-granted
// folder. Null outside any card-editing context, or for a brand-new deck that has no name yet.
val LocalCurrentDeckName = compositionLocalOf<String?> { null }

// Define a High Contrast Black & White Color Scheme
internal val BlackAndWhiteColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color.White,
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFFCCCCCC),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFAAAAAA),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF999999),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF666666),
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color.Black,
    onSurfaceVariant = Color.White,
    // The surface-container ladder was previously left unset here, silently falling back to
    // stock Material's purple-tinted dark defaults in a theme whose whole point is black/white/
    // gray. Continues the grayscale ramp already used above for secondary/tertiary.
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF404040),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0D),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF333333),
    outline = Color.White,
    error = Color.White,
    onError = Color.Black
)

private fun startDestinationForTab(tab: net.ericclark.studiare.data.StartupTab): String = when (tab) {
    net.ericclark.studiare.data.StartupTab.PINNED -> "pinned"
    net.ericclark.studiare.data.StartupTab.RECENTS -> "recents"
    net.ericclark.studiare.data.StartupTab.HOME -> "deckList"
}

/**
 * The main and only activity in the application.
 * It sets up the Jetpack Compose content, including the theme and navigation.
 */
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Deferred (not called synchronously here) — see AndroidManifest.xml's removal of
        // FirebaseInitProvider: the default FirebaseApp no longer auto-initializes before this
        // Activity even exists, so this explicit call is now the only thing that does it.
        // Moved to a background thread rather than just posted on the main thread — measurement
        // showed the real jank isn't blocking the *first* frame (the splash screen's own window),
        // it's the splash-screen-to-real-content handoff frame some time later, which a plain
        // Handler.post() lands well before. FirebaseApp.initializeApp() is documented thread-safe,
        // so running it off the main thread entirely removes it from that frame's budget instead
        // of just reordering when on the main thread it runs.
        Thread {
            FirebaseApp.initializeApp(this)
            // Pass the debug flag to the logger
            AppLogger.init(BuildConfig.DEBUG)
        }.start()

        val viewModel = androidx.lifecycle.ViewModelProvider(
            this,
            FlashcardViewModelFactory(application)
        )[FlashcardViewModel::class.java]

        // Register once in onCreate (not inside setContent) so early recompositions don't
        // tear down and re-register SplashScreen's OnPreDrawListener.
        splashScreen.setKeepOnScreenCondition {
            val resolvedTab = viewModel.startupTabResolved
            !viewModel.hasStartedLoading || resolvedTab == null || viewModel.isLoading ||
                (startDestinationForTab(resolvedTab) == "deckList" && !viewModel.decksScreenContentReady)
        }

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val widthSizeClass = windowSizeClass.widthSizeClass
            val heightSizeClass = windowSizeClass.heightSizeClass
            val isDesktopWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= DESKTOP_MIN_WIDTH_DP &&
                heightSizeClass > WindowHeightSizeClass.Compact

            val themeMode by viewModel.themeMode.collectAsState()
            val useSystemTheme by viewModel.useSystemTheme.collectAsState()
            val customColors by viewModel.customThemeColors.collectAsState()

            val spacingMode by viewModel.spacingMode.collectAsState()
            val studiareDimensions = when (spacingMode) {
                SpacingMode.COMPACT -> CompactDimensions
                SpacingMode.NORMAL -> NormalDimensions
                else -> ComfortableDimensions
            }

            // Respect the OS-level "remove animations" setting, or the app's own opt-in toggle.
            val systemReducedMotion by net.ericclark.studiare.util.rememberSystemReducedMotion()
            val appReduceMotion by viewModel.reduceMotion.collectAsState()
            val reducedMotionActive = systemReducedMotion || appReduceMotion
            val disableCardFlip by viewModel.disableCardFlipAnimations.collectAsState()
            val sideSheetOnLeft by viewModel.sideSheetOnLeft.collectAsState()

            val content = @Composable {
                // Initialize our Shortcut Engine States
                var isHintMode by remember { mutableStateOf(false) }
                val shortcutRegistry = remember { ShortcutRegistry() }
                val ctrlShortcutRegistry = remember { ShortcutRegistry() }
                val hintOverlay = remember { HintOverlayState() }
                val focusRequester = remember { FocusRequester() }
                val shortcutRemaps by viewModel.shortcutRemaps.collectAsState()
                val altHintUseLeft by viewModel.altHintUseLeft.collectAsState()
                val altHintUseRight by viewModel.altHintUseRight.collectAsState()
                val altHintKeyConfig = remember(altHintUseLeft, altHintUseRight) {
                    AltHintKeyConfig(useLeftAlt = altHintUseLeft, useRightAlt = altHintUseRight)
                }
                LaunchedEffect(altHintKeyConfig) {
                    if (!altHintKeyConfig.useLeftAlt && !altHintKeyConfig.useRightAlt) {
                        isHintMode = false
                    }
                }
                val showSizeOverlay by viewModel.showSizeOverlay.collectAsState()
                val showFirstTimeSetup by viewModel.showFirstTimeSetup.collectAsState()
                val hasSeenFirstTimeSetup by viewModel.hasSeenFirstTimeSetup.collectAsState()
                val showTutorial by viewModel.showTutorial.collectAsState()
                // null means "not yet loaded from DataStore" — wait for the real value so a
                // returning user never sees first-launch dialogs flash open for a frame first.
                // Studiare Guide (TutorialDialog) is now opened explicitly from Quick Setup's
                // Tutorial button or Settings > Help rather than auto-opening after Get Started.
                LaunchedEffect(hasSeenFirstTimeSetup) {
                    if (hasSeenFirstTimeSetup == false && !viewModel.hasDismissedFirstTimeSetupThisLaunch) {
                        viewModel.requestShowFirstTimeSetup()
                    }
                }

                val mediaFolderUri by viewModel.mediaFolderUri.collectAsState()
                val activityContext = LocalContext.current
                // Holds whatever the caller wanted to do once the folder grant is settled, across
                // the gap between launching the system picker and its result coming back. Takes
                // the resolved Uri string directly (or null if declined) rather than having the
                // callback re-read mediaFolderUri itself — that StateFlow is fed by an async
                // DataStore write/read-back after a fresh grant, so it can still read stale/null
                // for a moment after takePersistableUriPermission already succeeded.
                var pendingAfterFolderPick by remember { mutableStateOf<((String?) -> Unit)?>(null) }
                var showMediaFolderExplainer by remember { mutableStateOf(false) }
                val mediaFolderPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
                ) { treeUri ->
                    val grantedUriString = treeUri?.toString()
                    if (treeUri != null) {
                        activityContext.contentResolver.takePersistableUriPermission(
                            treeUri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                        viewModel.setMediaFolderUri(grantedUriString)
                    }
                    pendingAfterFolderPick?.invoke(grantedUriString)
                    pendingAfterFolderPick = null
                }
                val ensureMediaFolder: (onReady: (String?) -> Unit) -> Unit = { onReady ->
                    if (net.ericclark.studiare.components.MediaStorageUtils.hasPersistedFolderAccess(activityContext, mediaFolderUri)) {
                        onReady(mediaFolderUri)
                    } else {
                        pendingAfterFolderPick = onReady
                        showMediaFolderExplainer = true
                    }
                }
                if (showMediaFolderExplainer) {
                    net.ericclark.studiare.MediaFolderExplainerDialog(
                        onConfirm = {
                            showMediaFolderExplainer = false
                            mediaFolderPickerLauncher.launch(null)
                        },
                        onDismiss = {
                            showMediaFolderExplainer = false
                            pendingAfterFolderPick?.invoke(null)
                            pendingAfterFolderPick = null
                        }
                    )
                }

                val activitySafeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
                val activityCaptionTop = WindowInsets.captionBar.asPaddingValues().calculateTopPadding()
                val isDesktopOrFreeform = isDesktopWidth ||
                    this@MainActivity.isInMultiWindowMode ||
                    packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PC)
                val activitySafeTopPadding = maxOf(
                    activitySafeTop,
                    activityCaptionTop,
                    if (isDesktopOrFreeform) 40.dp else 0.dp
                )

                CompositionLocalProvider(
                    LocalMediaFolderUri provides mediaFolderUri,
                    LocalEnsureMediaFolder provides ensureMediaFolder,
                    LocalStudiareDimensions provides studiareDimensions,
                    LocalWindowWidthSizeClass provides widthSizeClass,
                    LocalWindowHeightSizeClass provides heightSizeClass,
                    LocalIsDesktopWidth provides isDesktopWidth,
                    LocalActivitySafeTopPadding provides activitySafeTopPadding,
                    LocalSideSheetOnLeft provides sideSheetOnLeft,
                    LocalHintMode provides isHintMode,
                    LocalAltHintKeyConfig provides altHintKeyConfig,
                    LocalShortcutRegistry provides shortcutRegistry,
                    LocalCtrlShortcutRegistry provides ctrlShortcutRegistry,
                    LocalHintOverlay provides hintOverlay,
                    LocalShortcutRemaps provides shortcutRemaps,
                    LocalShowSizeOverlay provides showSizeOverlay,
                    net.ericclark.studiare.ui.theme.LocalReducedMotion provides reducedMotionActive,
                    net.ericclark.studiare.ui.theme.LocalCardFlipAnimated provides !disableCardFlip
                ) {
                    val handleAltKeyEvent: (androidx.compose.ui.input.key.KeyEvent, Boolean) -> Boolean = { event, consumeAltKey ->
                        if (altHintKeyConfig.matches(event.key)) {
                            if (event.type == KeyEventType.KeyDown) isHintMode = true
                            if (event.type == KeyEventType.KeyUp) isHintMode = false
                            consumeAltKey
                        } else if (ActiveCoachTipKeyBridge.dispatch(event, isHintMode)) {
                            true
                        } else if (event.type == KeyEventType.KeyDown && isHintMode) {
                            shortcutRegistry.trigger(event.key)
                        } else {
                            false
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .autoFocusable(focusRequester, initialDelayMs = 400, reclaimDelayMs = 400) // last-resort fallback below AppNavigation
                            .onFocusChanged { if (!it.hasFocus) isHintMode = false }
                            .onPreInterceptKeyBeforeSoftKeyboard { event -> handleAltKeyEvent(event, true) }
                            .onPreviewKeyEvent { event -> handleAltKeyEvent(event, true) },
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            AppNavigation(viewModel = viewModel)
                            ShortcutHintOverlay(state = hintOverlay, visible = isHintMode)
                            if (showSizeOverlay) {
                                WindowSizeOverlay(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.captionBar))
                            }
                            if (showFirstTimeSetup) {
                                FirstTimeSetupDialog(
                                    viewModel = viewModel,
                                    onDismiss = { viewModel.dismissFirstTimeSetup() },
                                    onOpenTutorial = {
                                        viewModel.dismissFirstTimeSetup()
                                        viewModel.requestShowTutorial()
                                    }
                                )
                            } else if (showTutorial) {
                                TutorialDialog(onDismiss = { viewModel.dismissTutorial() })
                            }
                        }
                    }
                }
            }

            val systemIsDark = isSystemInDarkTheme()
            // While "Use system theme" is on, the Light/Dark/B&W/Custom picker is disabled in
            // Settings and ignored here too — the app just follows the device's own light/dark
            // setting with the standard Material palette, same as a fresh install.
            val resolvedColorScheme = if (useSystemTheme) null else when (themeMode) {
                ThemeMode.BLACK_AND_WHITE -> BlackAndWhiteColorScheme
                ThemeMode.CUSTOM -> remember(customColors) {
                    val customBackground = parseHexColor(customColors.background)
                    generateCustomScheme(
                        primary = parseHexColor(customColors.primary),
                        secondary = parseHexColor(customColors.secondary),
                        tertiary = parseHexColor(customColors.tertiary),
                        background = customBackground,
                        // MaterialKolor only uses these RGB inputs as HCT hue/chroma seeds — a
                        // separate isDark flag actually picks the tonal (light-vs-dark) direction
                        // of the generated surfaces. That has to come from the background color the
                        // user actually chose, not the device's system dark-mode setting, or picking
                        // a black background here could still render as a light scheme.
                        isDark = customBackground.luminance() < 0.5f
                    )
                }
                else -> null
            }

            StudiareTheme(
                darkTheme = if (useSystemTheme) systemIsDark else themeMode == ThemeMode.DARK,
                customColorScheme = resolvedColorScheme,
                reducedMotion = reducedMotionActive,
                content = content
            )
        }
    }
}

/**
 * Composable function that defines the app's navigation graph using Jetpack Navigation Compose.
 * It sets up all the possible screens and the routes to navigate between them.
 * @param viewModel The shared ViewModel instance passed to each screen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavigation(
    viewModel: FlashcardViewModel
) {
    val navController = rememberNavController()
    val decks by viewModel.allDecks.observeAsState(initial = emptyList())

    val contentFocusRequester = remember { FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isWideScreen = LocalIsDesktopWidth.current

    val navigateTo = { route: String ->
        navController.navigate(route) {
            popUpTo("deckList") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Recents and Settings from the dock are pushed on top of wherever you were, so Home can return
    // you there. Switching between the two replaces the one already open instead of stacking them.
    val dockRoutes = setOf("recents", "settings", "pinned")
    // Wrapped in attemptLeaveStudySession (a no-op gate unless the current screen is a running
    // Timed Session without Pause Outside Session on): the wide/desktop layout's NavigationRail —
    // unlike the compact bottom bar, which hides itself entirely on every study-mode route — stays
    // on screen the whole time, so this dock/rail tap is a real way to leave a study screen that
    // the system back gesture/arrow gating in StudySessionScreenLifecycle doesn't cover on its own.
    val openDockRoute = { route: String ->
        viewModel.attemptLeaveStudySession {
            val replacing = currentRoute?.takeIf { it in dockRoutes }
            navController.navigate(route) {
                if (replacing != null) popUpTo(replacing) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Drilling into sets/study happens as panes inside the deckList route (or along Panes mode's
    // treeSelectedPath), so "home" means the deckList route at root with no drilled-in pane.
    val paneStack by viewModel.paneStack.collectAsState()
    val deckViewMode by viewModel.deckViewMode.collectAsState()
    val treeLayoutModeState by viewModel.treeLayoutModeState.collectAsState()
    val currentWindowWidthSizeClass = LocalWindowWidthSizeClass.current
    val currentWindowHeightSizeClass = LocalWindowHeightSizeClass.current
    val activeTreeLayout = (treeLayoutModeState as? FlashcardViewModel.TreeLayoutPrefState.Loaded)?.let { loaded ->
        net.ericclark.studiare.data.TreeLayoutMode.resolve(
            stored = loaded.mode,
            widthSizeClass = currentWindowWidthSizeClass,
            heightSizeClass = currentWindowHeightSizeClass
        )
    }
    val isPanesTreeDrilledIn = deckViewMode == 1 &&
        activeTreeLayout == net.ericclark.studiare.data.TreeLayoutMode.PANES &&
        viewModel.treeSelectedPath.isNotEmpty()
    val isAtHome = (currentRoute == "deckList" || currentRoute == null) &&
        paneStack.size <= 1 &&
        !isPanesTreeDrilledIn

    // The home screen's root is the bottom of every back stack (deckList is the NavHost's own
    // start destination, so there's nothing left for the system/gesture back action to pop) —
    // left alone, Android's default behavior there is to finish the Activity immediately. Gated
    // on isAtHome specifically (not just currentRoute == "deckList") so a drilled-into pane still
    // backs out a pane at a time first, the same as it always has.
    var showExitConfirmation by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = isAtHome) {
        showExitConfirmation = true
    }
    if (showExitConfirmation) {
        val activity = LocalContext.current as? android.app.Activity
        ConfirmationDialog(
            title = getText(R.string.exit_app_title),
            text = getText(R.string.exit_app_confirmation_desc),
            confirmButtonText = getText(R.string.exit),
            dismissButtonText = getText(R.string.cancel),
            icon = null,
            onConfirm = {
                showExitConfirmation = false
                activity?.finish()
            },
            onDismiss = { showExitConfirmation = false }
        )
    }
    // Home's icon stays filled for the whole deckList route, root or drilled into a pane — only
    // the pill (selected = isAtHome) turns off once a pane is pushed. Driving both the root and
    // in-path cases off this single animated value (rather than switching between a hardcoded 1f
    // at the root and a separately-animated value once in a pane) keeps the fill continuous across
    // that transition instead of snapping back to outline for a frame before re-animating up.
    val isInHomeSection = currentRoute == "deckList" || currentRoute == null
    val homeIconFill by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isInHomeSection) 1f else 0f,
        label = "homeIconFill"
    )

    // Pinned and Recents have no internal drill-down state of their own (unlike Home/Settings),
    // so their icon just animates between outline and filled in step with their selected state.
    val pinnedIconFill by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (currentRoute == "pinned") 1f else 0f,
        label = "pinnedIconFill"
    )
    val recentsIconFill by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (currentRoute == "recents") 1f else 0f,
        label = "recentsIconFill"
    )

    // Settings mirrors Home: its own open-category/subcategory state lives on the ViewModel
    // (not rememberSaveable inside SettingsScreen) so it survives leaving via another dock tab
    // and coming back, instead of resetting to the category list every time. "Root" is the
    // category list on narrow screens, or no app-tools subcategory drilled into on wide screens
    // (which never shows a bare "nothing open" state at the top level the way narrow's list does).
    val isWideSettingsLayout = LocalWindowWidthSizeClass.current >= WindowWidthSizeClass.Expanded
    val settingsOpenCategoryId by viewModel.settingsOpenCategoryId.collectAsState()
    val settingsOpenAppToolsSubCategoryId by viewModel.settingsOpenAppToolsSubCategoryId.collectAsState()
    val isSettingsAtRoot = settingsOpenAppToolsSubCategoryId == null &&
        (isWideSettingsLayout || settingsOpenCategoryId == null)
    val isAtSettingsRoot = currentRoute == "settings" && isSettingsAtRoot
    val isInSettingsSection = currentRoute == "settings"
    val settingsIconFill by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isInSettingsSection) 1f else 0f,
        label = "settingsIconFill"
    )
    // Pressing Settings again while already there and drilled in collapses back to its root,
    // the same way Home's own button returns you to the deckList pane root.
    val openSettings = {
        if (currentRoute == "settings") {
            if (!isSettingsAtRoot) viewModel.resetSettingsToRoot()
        } else {
            openDockRoute("settings")
        }
    }
    // See openDockRoute's comment above for why this is gated the same way.
    val goHome = {
        viewModel.attemptLeaveStudySession {
            if (currentRoute in dockRoutes) {
                // First press from another dock tab (Settings/Pinned/Recents) returns to Home
                // preserving any open Tiles pane or Tree path/expansion; tapping Home again from
                // Home collapses back to the top-level deck list.
                if (!navController.popBackStack()) {
                    navController.navigate("deckList") { popUpTo(currentRoute!!) { inclusive = true } }
                }
            } else {
                // Already on Home or a study route: collapse any Tree path/expansion back to root
                // and pop any stacked Tiles panes back to deckList.
                viewModel.collapseTreeToTopLevel()
                if (!isAtHome) {
                    viewModel.popToPane("deckList")
                    if (currentRoute != "deckList" && currentRoute != null) {
                        // deckList is always already on the back stack beneath whatever full-screen
                        // study route we're on (those are pushed with a plain navigate(), never
                        // popUpTo/launchSingleTop), so popping back to it is correct and, unlike
                        // navigate(route) { popUpTo(route) { saveState = true }; restoreState = true },
                        // reliably works here — that combo was a no-op when the target route was
                        // already further down the same back stack instead of the current top.
                        if (!navController.popBackStack("deckList", inclusive = false)) {
                            navigateTo("deckList")
                        }
                    }
                }
            }
        }
    }

    val goHomeKey = resolveShortcutKey(LocalShortcutRemaps.current, "global.go_home", Key.H)
    var showUniversalSearch by remember { mutableStateOf(false) }
    var showExportDialogFromSearch by remember { mutableStateOf(false) }
    var showShortcutsDialogFromSearch by remember { mutableStateOf(false) }
    var tutorialTopicToShow by remember { mutableStateOf<String?>(null) }
    var focusedDockDestination by remember { mutableStateOf<DockDestination?>(null) }
    val showCompactBottomBar = currentRoute in listOf("deckList", "recents", "settings", "pinned", null) ||
        currentRoute?.startsWith("setManager/") == true ||
        currentRoute?.startsWith("studyModeSelection/") == true
    val dockVisible = isWideScreen || showCompactBottomBar
    val dockDestinations = remember(isWideScreen) {
        if (isWideScreen) {
            listOf(
                DockDestination.HOME,
                DockDestination.PINNED,
                DockDestination.RECENTS,
                DockDestination.SEARCH,
                DockDestination.SETTINGS
            )
        } else {
            listOf(
                DockDestination.HOME,
                DockDestination.PINNED,
                DockDestination.RECENTS,
                DockDestination.SETTINGS
            )
        }
    }
    LaunchedEffect(dockVisible) {
        if (!dockVisible) focusedDockDestination = null
    }

    fun currentActiveDockDestination(): DockDestination = when {
        showUniversalSearch -> DockDestination.SEARCH
        currentRoute == "pinned" -> DockDestination.PINNED
        currentRoute == "recents" -> DockDestination.RECENTS
        currentRoute == "settings" -> DockDestination.SETTINGS
        else -> DockDestination.HOME
    }

    fun activateDockDestination(dest: DockDestination) {
        focusedDockDestination = null
        when (dest) {
            DockDestination.HOME -> goHome()
            DockDestination.PINNED -> openDockRoute("pinned")
            DockDestination.RECENTS -> openDockRoute("recents")
            DockDestination.SEARCH -> showUniversalSearch = true
            DockDestination.SETTINGS -> openSettings()
        }
    }

    if (showUniversalSearch) {
        val searchCandidates = net.ericclark.studiare.screens.UI_Components.rememberSearchCandidates(viewModel) +
            net.ericclark.studiare.screens.UI_Components.rememberCommandSearchCandidates(viewModel) +
            net.ericclark.studiare.screens.UI_Components.rememberStaticSearchCandidates()
        val recentSearches by viewModel.recentSearches.collectAsState()
        val recentSearchItems by viewModel.recentSearchItems.collectAsState()
        val systemIsDark = isSystemInDarkTheme()
        net.ericclark.studiare.screens.UI_Components.UniversalSearchOverlay(
            candidates = searchCandidates,
            recentItems = recentSearchItems,
            onClearRecentItems = { viewModel.clearRecentSearchItems() },
            onItemSelected = { result -> viewModel.addRecentSearchItem(result.type, result.id) },
            recentSearches = recentSearches,
            onClearRecentSearches = { viewModel.clearRecentSearches() },
            onSearchCommitted = { query -> viewModel.addRecentSearch(query) },
            onNavigate = { result ->
                net.ericclark.studiare.screens.UI_Components.navigateToSearchResult(
                    result = result,
                    viewModel = viewModel,
                    navController = navController,
                    allDecks = decks.map { it.deck },
                    onOpenTutorialTopic = { topicId -> tutorialTopicToShow = topicId },
                    allDecksWithCards = decks,
                    onOpenExportDecks = { showExportDialogFromSearch = true },
                    onOpenKeyboardShortcuts = { showShortcutsDialogFromSearch = true },
                    onGoHome = goHome,
                    onOpenPinned = { openDockRoute("pinned") },
                    onOpenRecents = { openDockRoute("recents") },
                    onOpenSettings = openSettings,
                    systemIsDark = systemIsDark
                )
            },
            onQuickAction = { result, actionId ->
                net.ericclark.studiare.screens.UI_Components.executeSearchQuickAction(
                    result = result,
                    actionId = actionId,
                    viewModel = viewModel,
                    navController = navController,
                    allDecksWithCards = decks
                )
            },
            onDismiss = { showUniversalSearch = false }
        )
    }

    net.ericclark.studiare.screens.Dialogs.ExportDecksLauncher(
        show = showExportDialogFromSearch,
        onDismiss = { showExportDialogFromSearch = false },
        viewModel = viewModel
    )

    if (showShortcutsDialogFromSearch) {
        KeyboardShortcutsDialog(
            onDismiss = { showShortcutsDialogFromSearch = false },
            viewModel = viewModel,
            currentScreen = ShortcutScreen.OTHER
        )
    }

    tutorialTopicToShow?.let { topicId ->
        TutorialDialog(onDismiss = { tutorialTopicToShow = null }, startTopicId = topicId)
    }

    val ctrlShortcutRegistry = LocalCtrlShortcutRegistry.current
    val appNavFocusRequester = remember { FocusRequester() }
    LaunchedEffect(focusedDockDestination) {
        if (focusedDockDestination != null) {
            runCatching { appNavFocusRequester.requestFocus() }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .autoFocusable(
                focusRequester = appNavFocusRequester,
                initialDelayMs = 180,
                reclaimDelayMs = 120,
                enabled = true,
                reclaimKey = listOf(currentRoute, focusedDockDestination)
            )
            .clearKeyboardFocusOnPointerDown { focusedDockDestination = null }
            .onPreviewKeyEvent { event ->
                val isModifierPressed = event.isCtrlPressed || event.isMetaPressed
                val isRepeat = (event.nativeKeyEvent as android.view.KeyEvent).repeatCount > 0

                if (event.type == KeyEventType.KeyDown && !isRepeat) {
                    if (!isModifierPressed && !event.isAltPressed && event.key == Key.F6) {
                        if (DialogTracker.openCount.intValue == 0 && ActivePaneFocusBridge.toggleFocus()) {
                            return@onPreviewKeyEvent true
                        }
                    }
                    if (isModifierPressed && !event.isAltPressed) {
                        when (event.key) {
                            goHomeKey, Key.One, Key.NumPad1 -> { activateDockDestination(DockDestination.HOME); return@onPreviewKeyEvent true }
                            Key.Two, Key.NumPad2 -> { activateDockDestination(DockDestination.PINNED); return@onPreviewKeyEvent true }
                            Key.Three, Key.NumPad3 -> { activateDockDestination(DockDestination.RECENTS); return@onPreviewKeyEvent true }
                            Key.Four, Key.NumPad4, Key.Comma -> { activateDockDestination(DockDestination.SETTINGS); return@onPreviewKeyEvent true }
                            Key.F -> {
                                if (DialogTracker.openCount.intValue == 0) {
                                    focusedDockDestination = null
                                    showUniversalSearch = true
                                    return@onPreviewKeyEvent true
                                }
                            }
                            Key.D -> {
                                if (dockVisible && DialogTracker.openCount.intValue == 0) {
                                    if (focusedDockDestination != null) {
                                        focusedDockDestination = null
                                    } else {
                                        focusedDockDestination = currentActiveDockDestination()
                                        runCatching { appNavFocusRequester.requestFocus() }
                                    }
                                    return@onPreviewKeyEvent true
                                }
                            }
                            Key.A -> {
                                if (DialogTracker.openCount.intValue == 0 && ActiveSelectionShortcutBridge.triggerSelectAll()) {
                                    return@onPreviewKeyEvent true
                                }
                            }
                            // Leave Ctrl + Left/Right for bubble-phase onKeyEvent so focused
                            // TextFields keep standard word-by-word cursor movement first.
                            Key.DirectionLeft, Key.DirectionRight -> Unit
                            else -> {
                                if (DialogTracker.openCount.intValue == 0 &&
                                    ctrlShortcutRegistry?.trigger(event.key) == true
                                ) {
                                    return@onPreviewKeyEvent true
                                }
                            }
                        }
                    }

                    val activeDock = focusedDockDestination
                    if (activeDock != null && !isModifierPressed && !event.isAltPressed) {
                        when (event.key) {
                            Key.Escape -> {
                                focusedDockDestination = null
                                EscapeKeyGuard.suppressNextKeyUp = true
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionRight -> {
                                if (!isWideScreen) {
                                    focusedDockDestination = stepDockFocus(activeDock, TileNavDirection.RIGHT, dockDestinations, isWideRail = false)
                                }
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionLeft -> {
                                if (!isWideScreen) {
                                    focusedDockDestination = stepDockFocus(activeDock, TileNavDirection.LEFT, dockDestinations, isWideRail = false)
                                }
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionUp -> {
                                if (isWideScreen) {
                                    focusedDockDestination = stepDockFocus(activeDock, TileNavDirection.UP, dockDestinations, isWideRail = true)
                                }
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionDown -> {
                                if (isWideScreen) {
                                    focusedDockDestination = stepDockFocus(activeDock, TileNavDirection.DOWN, dockDestinations, isWideRail = true)
                                }
                                return@onPreviewKeyEvent true
                            }
                            Key.Tab -> {
                                return@onPreviewKeyEvent true
                            }
                            Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                activateDockDestination(activeDock)
                                return@onPreviewKeyEvent true
                            }
                            else -> Unit
                        }
                    }
                } else if (event.type == KeyEventType.KeyUp) {
                    if (event.key == Key.Escape) {
                        if (EscapeKeyGuard.consumeSuppression()) return@onPreviewKeyEvent true
                        // Panes live inside the deck list route, so close the deepest one first.
                        if ((currentRoute == "deckList" || currentRoute == null) && paneStack.size > 1) {
                            viewModel.popPane()
                            return@onPreviewKeyEvent true
                        }
                        // In Tree Panes mode at the root deckList pane, step back one level along
                        // the breadcrumb path before letting Escape fall through.
                        val resolvedTreeLayout = (viewModel.treeLayoutModeState.value as? FlashcardViewModel.TreeLayoutPrefState.Loaded)?.let { loaded ->
                            net.ericclark.studiare.data.TreeLayoutMode.resolve(
                                stored = loaded.mode,
                                widthSizeClass = currentWindowWidthSizeClass,
                                heightSizeClass = currentWindowHeightSizeClass
                            )
                        }
                        if ((currentRoute == "deckList" || currentRoute == null) &&
                            paneStack.size == 1 &&
                            viewModel.deckViewMode.value == 1 &&
                            resolvedTreeLayout == net.ericclark.studiare.data.TreeLayoutMode.PANES &&
                            viewModel.treeSelectedPath.isNotEmpty()
                        ) {
                            viewModel.treeSelectedPath.removeAt(viewModel.treeSelectedPath.lastIndex)
                            return@onPreviewKeyEvent true
                        }
                        // Gated the same way the back arrow/dock taps are (see openDockRoute's
                        // comment) - Escape is another way to leave a study-mode screen entirely,
                        // not just pop a pane within deckList. Still falls through un-consumed when
                        // there's nothing to pop (navigateUp() returns false), same as before - and
                        // is always consumed while the confirmation dialog itself is up.
                        var escapeNavigatedUp = false
                        viewModel.attemptLeaveStudySession { escapeNavigatedUp = navController.navigateUp() }
                        if (escapeNavigatedUp || viewModel.showLeaveTimedSessionDialog) return@onPreviewKeyEvent true
                    }
                }
                false
            }
            .onKeyEvent { event ->
                val isRepeat = (event.nativeKeyEvent as android.view.KeyEvent).repeatCount > 0
                if (event.type == KeyEventType.KeyDown && !isRepeat &&
                    (event.isCtrlPressed || event.isMetaPressed) && !event.isAltPressed &&
                    DialogTracker.openCount.intValue == 0 &&
                    (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                ) {
                    return@onKeyEvent ctrlShortcutRegistry?.trigger(event.key) == true
                }
                false
            }
    ) {
        val dockFocusColor = MaterialTheme.colorScheme.primary
        val dockFocusShape = RoundedCornerShape(12.dp)
        fun dockFocusBorder(dest: DockDestination): Modifier =
            if (focusedDockDestination == dest) Modifier.border(3.dp, dockFocusColor, dockFocusShape) else Modifier

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier
                        .width(90.dp)
                        .focusProperties {
                            canFocus = false
                            onEnter = { cancelFocusChange() }
                        }
                        .focusGroup(),
                    // No header button anymore (the Collections picker moved out of the rail
                    // entirely — it's still reachable from the Decks screen's own app bar). Items
                    // still shouldn't start flush at the very top of the window though, so this
                    // spacer holds them down to just below where the app bar ends (CenterAlignedTopAppBar's
                    // default/standard height, TopAppBarSmallTokens.ContainerHeight) instead of
                    // either the old header's position or the rail's bare top edge.
                    header = {
                        Box(
                            modifier = Modifier
                                .height(64.dp)
                                .width(90.dp)
                                .hintBadge("Ctrl+D", centerOnTarget = true)
                        )
                    }
                ) {
                    NavigationRailItem(
                        modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.HOME)).hintBadge("Ctrl+1", centerOnTarget = true),
                        selected = isAtHome,
                        onClick = { goHome() },
                        icon = {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.HOME,
                                contentDescription = getText(R.string.home),
                                fill = homeIconFill
                            )
                        },
                        label = { Text(getText(R.string.home)) }
                    )
                    NavigationRailItem(
                        modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.PINNED)).hintBadge("Ctrl+2", centerOnTarget = true),
                        selected = currentRoute == "pinned",
                        onClick = { openDockRoute("pinned") },
                        icon = {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.PUSH_PIN,
                                contentDescription = getText(R.string.pinned),
                                fill = pinnedIconFill
                            )
                        },
                        label = { Text(getText(R.string.pinned)) }
                    )
                    NavigationRailItem(
                        modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.RECENTS)).hintBadge("Ctrl+3", centerOnTarget = true),
                        selected = currentRoute == "recents",
                        onClick = { openDockRoute("recents") },
                        icon = {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.SCHEDULE,
                                contentDescription = getText(R.string.recents),
                                fill = recentsIconFill
                            )
                        },
                        label = { Text(getText(R.string.recents)) }
                    )
                    NavigationRailItem(
                        modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.SEARCH)).hintBadge("Ctrl+F", centerOnTarget = true),
                        selected = showUniversalSearch,
                        onClick = { showUniversalSearch = true },
                        icon = { Icon(Icons.Default.Search, contentDescription = getText(R.string.universal_search)) },
                        label = { Text(getText(R.string.universal_search)) }
                    )
                    // Pushes Settings down to the bottom of the rail, separated from the
                    // destination items above it.
                    Spacer(Modifier.weight(1f))
                    NavigationRailItem(
                        modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.SETTINGS)).hintBadge("Ctrl+4", centerOnTarget = true),
                        selected = isAtSettingsRoot,
                        onClick = { openSettings() },
                        icon = {
                            net.ericclark.studiare.components.MaterialSymbol(
                                codepoint = net.ericclark.studiare.components.MaterialSymbols.SETTINGS,
                                contentDescription = getText(R.string.settings),
                                fill = settingsIconFill
                            )
                        },
                        label = { Text(getText(R.string.settings)) }
                    )
                }

                // Main Content Area
                Box(modifier = Modifier.weight(1f).fillMaxHeight()
                    .focusGroup()
                    .autoFocusable(
                        contentFocusRequester,
                        initialDelayMs = 140,
                        reclaimDelayMs = 140,
                        enabled = focusedDockDestination == null,
                        reclaimKey = listOf(currentRoute, focusedDockDestination)
                    )
                ) {
                    CompositionLocalProvider(LocalDockedSheetHasFocus provides (focusedDockDestination != null)) {
                        StudiareNavGraph(navController, viewModel, decks)
                    }
                }
            }
        } else {
            // Compact Screen
            Box(modifier = Modifier.fillMaxSize()) {
                val showBottomBar = showCompactBottomBar

                val motionScheme = MaterialTheme.motionScheme

                // The flush bar is 80dp tall (NavigationBarTokens.TallContainerHeight) plus
                // whatever system gesture inset it pads itself by — content needs to clear both.
                // We use animateDpAsState so the padding smoothly adjusts as the nav bar enters/exits.
                val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val bottomPadding by androidx.compose.animation.core.animateDpAsState(
                    targetValue = if (showBottomBar) 80.dp + navBottomInset else 0.dp,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    label = "navBarPadding"
                )

                // The spatial spring backing bottomPadding is bouncy (non-critically-damped), so it
                // legitimately overshoots past its 0.dp target while settling — both padding() and
                // PaddingValues() throw on a negative value, which crashed every screen transition
                // that hides the bottom bar (e.g. tapping "Create Deck"). Clamp the sampled value
                // once; the overshoot is invisible at this magnitude, only its raw sign was the problem.
                val safeBottomPadding = bottomPadding.coerceAtLeast(0.dp)

                Box(modifier = Modifier.fillMaxSize()
                    // 1. Push the graph up to save the FAB
                    .padding(bottom = safeBottomPadding)
                    // 2. Consume the insets so the inner Scaffolds don't double-pad the lists!
                    .consumeWindowInsets(PaddingValues(bottom = safeBottomPadding))
                    .focusGroup()
                    .autoFocusable(
                        contentFocusRequester,
                        initialDelayMs = 140,
                        reclaimDelayMs = 140,
                        enabled = focusedDockDestination == null,
                        reclaimKey = listOf(currentRoute, focusedDockDestination)
                    )
                ) {
                    CompositionLocalProvider(LocalDockedSheetHasFocus provides (focusedDockDestination != null)) {
                        StudiareNavGraph(navController, viewModel, decks)
                    }
                }

                // Bottom Navigation
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBottomBar,
                    enter = androidx.compose.animation.slideInVertically(
                        // Start slightly further down to ensure it drops in smoothly from off-screen
                        initialOffsetY = { it + 50 },
                        animationSpec = motionScheme.defaultSpatialSpec()
                    ),
                    exit = androidx.compose.animation.slideOutVertically(
                        // Slide fully off the screen
                        targetOffsetY = { it + 50 },
                        animationSpec = motionScheme.defaultSpatialSpec()
                    ),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    // Flush, full-bleed bar — no margin, no rounded clip, no shadow. Those all
                    // read as a hard "permanent separator" (a drawn edge/box around the bar)
                    // instead of the plain color-tone difference the user asked for. The bar's
                    // own default windowInsets (unset here) already pads its content away from
                    // the system gesture area while letting containerColor fill behind it, so it
                    // sits flush against the true bottom of the screen with square corners.
                    NavigationBar(
                        modifier = Modifier
                            .focusProperties {
                                canFocus = false
                                onEnter = { cancelFocusChange() }
                            }
                            .focusGroup(),
                        // A full tier above the screen canvas (surfaceContainerLowest) is enough
                        // contrast on its own with no shape/elevation effects needed.
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        NavigationBarItem(
                            modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.HOME)).hintBadge("Ctrl+1"),
                            selected = isAtHome,
                            onClick = { goHome() },
                            icon = {
                                net.ericclark.studiare.components.MaterialSymbol(
                                    codepoint = net.ericclark.studiare.components.MaterialSymbols.HOME,
                                    contentDescription = getText(R.string.home),
                                    fill = homeIconFill
                                )
                            },
                            label = { Text(getText(R.string.home)) }
                        )
                        NavigationBarItem(
                            modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.PINNED)).hintBadge("Ctrl+2"),
                            selected = currentRoute == "pinned",
                            onClick = { openDockRoute("pinned") },
                            icon = {
                                net.ericclark.studiare.components.MaterialSymbol(
                                    codepoint = net.ericclark.studiare.components.MaterialSymbols.PUSH_PIN,
                                    contentDescription = getText(R.string.pinned),
                                    fill = pinnedIconFill
                                )
                            },
                            label = { Text(getText(R.string.pinned)) }
                        )
                        NavigationBarItem(
                            modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.RECENTS)).hintBadge("Ctrl+3"),
                            selected = currentRoute == "recents",
                            onClick = { openDockRoute("recents") },
                            icon = {
                                net.ericclark.studiare.components.MaterialSymbol(
                                    codepoint = net.ericclark.studiare.components.MaterialSymbols.SCHEDULE,
                                    contentDescription = getText(R.string.recents),
                                    fill = recentsIconFill
                                )
                            },
                            label = { Text(getText(R.string.recents)) }
                        )
                        NavigationBarItem(
                            modifier = Modifier.focusProperties { canFocus = false }.then(dockFocusBorder(DockDestination.SETTINGS)).hintBadge("Ctrl+4"),
                            selected = isAtSettingsRoot,
                            onClick = { openSettings() },
                            icon = {
                                net.ericclark.studiare.components.MaterialSymbol(
                                    codepoint = net.ericclark.studiare.components.MaterialSymbols.SETTINGS,
                                    contentDescription = getText(R.string.settings),
                                    fill = settingsIconFill
                                )
                            },
                            label = { Text(getText(R.string.settings)) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pauses/resumes Time Tracking's clock (see [FlashcardViewModel.pauseSessionClock]/
 * [FlashcardViewModel.resumeSessionClock]) with each study-mode route's own composition lifecycle,
 * so navigating away from the active session within the app - not just backgrounding the whole app
 * (the separate ProcessLifecycleOwner hook in FlashcardViewModel's init{}) - excludes that time from
 * what counts as time spent studying. Both functions are idempotent (safe even if the two triggers
 * ever fire back to back), so this needs no extra guarding here. Called once at the top of every
 * study-mode route below.
 */
@Composable
private fun StudySessionScreenLifecycle(viewModel: FlashcardViewModel, navController: androidx.navigation.NavController) {
    DisposableEffect(Unit) {
        viewModel.resumeSessionClock()
        onDispose { viewModel.pauseSessionClock() }
    }

    // There's no legitimate reason to leave a running Timed Session for the rest of the app (unlike
    // backgrounding the whole app, which has its own separate real-world reasons) when Pause Outside
    // Session is off - the hardware/gesture back action is gated here, in the one place shared by
    // every study-mode route, rather than per-screen. Each screen's own in-app-bar back arrow routes
    // through the same net.ericclark.studiare.FlashcardViewModel.attemptLeaveStudySession call.
    androidx.activity.compose.BackHandler {
        viewModel.attemptLeaveStudySession { navController.popBackStack() }
    }

    if (viewModel.showLeaveTimedSessionDialog) {
        net.ericclark.studiare.components.TimedSessionLeaveConfirmationDialog(viewModel)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun StudiareNavGraph(
    navController: androidx.navigation.NavHostController,
    viewModel: FlashcardViewModel,
    decks: List<net.ericclark.studiare.data.DeckWithCards>
) {
    // Null until the real DataStore-persisted startup-tab value has loaded (see
    // FlashcardViewModel.startupTabResolved's own doc comment) — composing the graph before then
    // with a guessed default would permanently lock NavHost onto the wrong startDestination, since
    // changing the param after NavHost's first composition has no effect. The splash screen (see
    // MainActivity.onCreate's setKeepOnScreenCondition) stays up for this exact window, so skipping
    // composition here is never user-visible.
    val startupTabResolved = viewModel.startupTabResolved ?: return
    val startDestination = remember(startupTabResolved) { startDestinationForTab(startupTabResolved) }

    SharedTransitionLayout(
        modifier = Modifier.fillMaxSize()
    ) {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this
        ) {
            // Transition lambdas below aren't @Composable, so reducedMotion must be read here and
            // captured, not read inside the lambdas.
            //
            // NOT motionScheme here, unlike every other animated thing in this app: M3's own
            // Transitions doc says explicitly "M3 transitions use the legacy easing and duration
            // system" — the physics-based MotionScheme is for component-level motion (buttons,
            // dialogs, etc.), not page transitions. Confirmed the hard way: the spring specs
            // this used before settle in ~70-150ms (do the math on MotionScheme.expressive()'s
            // real spring tokens — critically-damped effects springs settle in well under
            // 100ms), which a frame-by-frame screen-recording comparison showed was genuinely
            // imperceptible in practice, not just "fast" — swapping to an exaggerated 2-second
            // tween confirmed the transition mechanism itself was working fine the whole time,
            // just too quick to read as motion at the spring's real settle time. Plain
            // tween+easing (M3's actual prescribed approach for this pattern) gives a duration
            // that's reliably visible instead of guessing at spring tokens tuned for other things.
            val reducedMotion = net.ericclark.studiare.ui.theme.LocalReducedMotion.current
            // "Top level" (M3's "Top level" pattern: quick fade, no persistent elements, since
            // these destinations aren't related to each other) = Decks/Recents/Settings, the
            // three peer destinations reachable from the bottom dock — vs "Forward and backward"
            // (M3's "fade as screens slide" pattern) for genuine hierarchy navigation within one
            // of those three (deck -> editor, deck -> set manager, deck -> study hub -> a study
            // mode screen, etc.).
            //
            // Classified by GROUP, not exact route, so a top-level switch is still recognized no
            // matter how deep you've drilled into the Decks hierarchy first — e.g. Study Hub ->
            // Recents, or a Settings category -> Home, are both top-level switches even though
            // neither endpoint is literally "deckList"/"recents"/"settings".
            val topLevelGroups = setOf("recents", "settings", "pinned")
            fun groupOf(route: String?) = if (route in topLevelGroups) route else "decks"
            fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.isTopLevelSwitch() =
                groupOf(initialState.destination.route) != groupOf(targetState.destination.route)
            // Bulk Editor <-> Simple Editor is a lateral replace (navigate() with
            // popUpTo(inclusive = true)), not a genuine push/pop — neither screen is "above" or
            // "below" the other, they're two views of the same editing task swapping places. M3's
            // fade+slide hierarchy pattern (something new layering in front of something old)
            // doesn't fit; this is just a lateral slide, no fade, so neither screen ever looks
            // like it's stacking on or dissolving into the other. Returns +1 for the Bulk->Simple
            // direction, -1 for Simple->Bulk, null for every other transition.
            fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.bulkSimpleReplaceDirection(): Int? {
                val from = initialState.destination.route
                val to = targetState.destination.route
                return when {
                    from?.startsWith("deckEditor") == true && to?.startsWith("simpleEditor") == true -> 1
                    from?.startsWith("simpleEditor") == true && to?.startsWith("deckEditor") == true -> -1
                    else -> null
                }
            }
            val enterEasing = androidx.compose.animation.core.FastOutSlowInEasing
            val exitEasing = androidx.compose.animation.core.FastOutLinearInEasing
            // Every fade in this NavHost (top-level and the fade component of forward/backward
            // alike) uses the same 300ms enter / 200ms exit timing — exit shorter than enter per
            // M3's "clean fades" guidance (fade the outgoing content out quickly rather than let
            // it cross-fade with the incoming content at equal, full duration).
            val fadeEnterSpec = androidx.compose.animation.core.tween<Float>(300, easing = enterEasing)
            val fadeExitSpec = androidx.compose.animation.core.tween<Float>(200, easing = exitEasing)
            // Top-level switches only (see isTopLevelSwitch() below): AnimatedContent's enter and
            // exit normally start at the same instant and run concurrently — confirmed via an
            // exaggerated 3-second test that this NavHost's fade mechanism itself was never broken
            // or swallowed, it was genuinely cross-fading, just too fast at 300ms to clearly read
            // as "both screens fading at once." M3's own "clean fades" guidance is explicit here:
            // fully fade the outgoing screen out before fading the new one in, not an overlapping
            // cross-fade — so the enter fade is delayed by the exit's own duration (200ms) to make
            // it genuinely sequential. Hierarchy nav's slide+fade keeps the default concurrent
            // timing — overlap while sliding is the normal, expected look for that pattern.
            val topLevelFadeEnterSpec = androidx.compose.animation.core.tween<Float>(300, delayMillis = 200, easing = enterEasing)
            val slideEnterSpec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(300, easing = enterEasing)
            val slideExitSpec = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(200, easing = exitEasing)
            val maxSlideOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                net.ericclark.studiare.ui.theme.MaxHorizontalSlideOffset.roundToPx()
            }
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    val replaceDir = bulkSimpleReplaceDirection()
                    if (reducedMotion) {
                        // Subtle fade, not None — M3's reduced-motion guidance (see Motion.kt's
                        // ReducedMotionScheme doc comment for the full reasoning).
                        androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(100))
                    } else if (replaceDir != null) {
                        // Lateral replace (see bulkSimpleReplaceDirection) — slide only, no fade.
                        androidx.compose.animation.slideInHorizontally(animationSpec = slideEnterSpec) { fullWidth ->
                            replaceDir * net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                        }
                    } else if (isTopLevelSwitch()) {
                        androidx.compose.animation.fadeIn(animationSpec = topLevelFadeEnterSpec)
                    } else {
                        // Forward and backward (M3: "Android uses a fade as screens slide" —
                        // confirmed against Google's own GM3 transition-pattern reference video).
                        // Enters from the right.
                        androidx.compose.animation.fadeIn(animationSpec = fadeEnterSpec) +
                            androidx.compose.animation.slideInHorizontally(animationSpec = slideEnterSpec) { fullWidth ->
                                net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                            }
                    }
                },
                exitTransition = {
                    // Exit uses a shorter duration, enter uses the full one — M3 warns against a
                    // full-duration cross fade ("fully fade out before fading in... if a cross
                    // fade needs to occur, keep it quick"); this asymmetry clears the outgoing
                    // screen quickly so the overlap window shrinks instead of the two screens
                    // cross-fading at full, equal duration.
                    val replaceDir = bulkSimpleReplaceDirection()
                    if (reducedMotion) {
                        androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(100))
                    } else if (replaceDir != null) {
                        // Opposite sign from the entering screen's offset — both screens still
                        // move the *same* visual direction together (entering screen's offset
                        // decreasing toward 0 from the right == exiting screen's offset
                        // decreasing toward the left), exactly like the mirrored + / -
                        // convention the hierarchy-nav branch below already uses. Neither fades,
                        // so it reads as a pure sideways replace, not a stack.
                        androidx.compose.animation.slideOutHorizontally(animationSpec = slideExitSpec) { fullWidth ->
                            -replaceDir * net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                        }
                    } else if (isTopLevelSwitch()) {
                        androidx.compose.animation.fadeOut(animationSpec = fadeExitSpec)
                    } else {
                        // Outgoing screen slides further left while fading, mirroring the entrance.
                        androidx.compose.animation.fadeOut(animationSpec = fadeExitSpec) +
                            androidx.compose.animation.slideOutHorizontally(animationSpec = slideExitSpec) { fullWidth ->
                                -net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                            }
                    }
                },
                popEnterTransition = {
                    if (reducedMotion) {
                        androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(100))
                    } else if (isTopLevelSwitch()) {
                        androidx.compose.animation.fadeIn(animationSpec = topLevelFadeEnterSpec)
                    } else {
                        // Reverse of the forward entrance: enters from the left.
                        androidx.compose.animation.fadeIn(animationSpec = fadeEnterSpec) +
                            androidx.compose.animation.slideInHorizontally(animationSpec = slideEnterSpec) { fullWidth ->
                                -net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                            }
                    }
                },
                popExitTransition = {
                    if (reducedMotion) {
                        androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(100))
                    } else if (isTopLevelSwitch()) {
                        androidx.compose.animation.fadeOut(animationSpec = fadeExitSpec)
                    } else {
                        // Reverse of the forward exit: slides out further right while fading.
                        androidx.compose.animation.fadeOut(animationSpec = fadeExitSpec) +
                            androidx.compose.animation.slideOutHorizontally(animationSpec = slideExitSpec) { fullWidth ->
                                net.ericclark.studiare.ui.theme.cappedSlideOffsetPx(fullWidth, maxSlideOffsetPx)
                            }
                    }
                }
            ) {

                composable("deckList") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckGroups by viewModel.groupedAndSortedDecks.collectAsState()
                        net.ericclark.studiare.screens.Screens.DeckListScreen(
                            navController = navController,
                            deckGroups = deckGroups,
                            viewModel = viewModel
                        )
                    }
                }
                composable(
                    route = "deckEditor?deckId={deckId}&cameFromMerge={cameFromMerge}",
                    arguments = listOf(
                        navArgument("cameFromMerge") { type = NavType.BoolType; defaultValue = false }
                    )
                ) { backStackEntry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckId = backStackEntry.arguments?.getString("deckId")
                        val deck = decks.find { it.deck.id == deckId }
                        val cameFromMerge = backStackEntry.arguments?.getBoolean("cameFromMerge") ?: false
                        net.ericclark.studiare.screens.Screens.DeckEditorScreen(
                            navController = navController,
                            deckWithCards = deck,
                            viewModel = viewModel,
                            cameFromMerge = cameFromMerge
                        )
                    }
                }
                composable("simpleEditor?deckId={deckId}") { backStackEntry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckId = backStackEntry.arguments?.getString("deckId")
                        val deck = decks.find { it.deck.id == deckId }
                        net.ericclark.studiare.screens.Screens.SimpleEditorScreen(
                            navController = navController,
                            deckWithCards = deck,
                            viewModel = viewModel
                        )
                    }
                }
                composable("setManager/{deckId}") { backStackEntry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckId = backStackEntry.arguments?.getString("deckId")

                        // FIX: Remove the parentDeckId == null restriction so any deck/set can act as the parent
                        val parentDeck = decks.find { it.deck.id == deckId }

                        if (parentDeck != null) {
                            // FIX: Filter the raw decks list directly to find children, allowing infinite nesting
                            // rather than relying on the top-level-only groupedAndSortedDecks flow.
                            val sets = decks
                                .filter { it.deck.parentDeckId == deckId }
                                .map { net.ericclark.studiare.data.DeckSummary(
                                    deck = it.deck,
                                    totalCards = it.cards.size
                                )}

                            net.ericclark.studiare.screens.Screens.SetManagerScreen(
                                navController = navController,
                                parentDeck = parentDeck,
                                sets = sets,
                                viewModel = viewModel
                            )
                        }
                    }
                }
                composable(
                    route = "studyModeSelection/{deckId}?autoOpen={autoOpen}",
                    arguments = listOf(
                        navArgument("deckId") { type = NavType.StringType },
                        navArgument("autoOpen") {
                            type = NavType.StringType; nullable = true; defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckId = backStackEntry.arguments?.getString("deckId")!!
                        val autoOpen = backStackEntry.arguments?.getString("autoOpen")
                        val deck = decks.find { it.deck.id == deckId }
                        if (deck != null) {
                            StudyModeSelectionScreen(
                                navController = navController,
                                deck = deck,
                                viewModel = viewModel,
                                autoOpen = autoOpen
                            )
                        }
                    }
                }
                composable("studyModeSelection/{deckId}") { backStackEntry ->
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        val deckId = backStackEntry.arguments?.getString("deckId")!!
                        val deck = decks.find { it.deck.id == deckId }
                        if (deck != null) {
                            StudyModeSelectionScreen(
                                navController = navController,
                                deck = deck,
                                viewModel = viewModel
                            )
                        }
                    }
                }
                composable("flashcardStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.FlashcardScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("flashcardQuizStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.FlashcardQuizScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("mcStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.MultipleChoiceScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("typingScoredStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.TypingScoredScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("matchingStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.MatchingScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("typingStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.TypingScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("settings") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        net.ericclark.studiare.screens.Screens.SettingsScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("audioStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.AudioStudyScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("typedListenStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.TypedListenScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("spokenListenStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.SpokenListenScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("hearMatchStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.HearMatchScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("anagramStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.AnagramScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("hangmanStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.HangmanScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("memoryStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.MemoryScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("crosswordStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.CrosswordScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("wordSearchStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.WordSearchMode(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("freeformStudy") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        StudySessionScreenLifecycle(viewModel, navController)
                        net.ericclark.studiare.studymodes.FreeformScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("collectionManager") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        net.ericclark.studiare.screens.Screens.CollectionManagerScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("recents") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        net.ericclark.studiare.screens.Screens.RecentsScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("pinned") {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                        net.ericclark.studiare.screens.Screens.PinnedScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
                composable("uiPlayground") {
                    net.ericclark.studiare.screens.Screens.UiPlaygroundScreen(
                        navController = navController,
                        viewModel = viewModel
                    )
                }
            }

            // A plain overlay (a Dialog opens its own Android Window regardless of where it's
            // declared in the Compose tree, so this doesn't need its own Box/z-order handling),
            // not a NavHost destination - whatever's actually on screen underneath stays composed
            // and visibly dimmed behind it, instead of the dialog depending on how long the
            // previous destination's own content happens to stay composed during a nav transition.
            viewModel.pendingCreateSession?.let { pending ->
                net.ericclark.studiare.screens.Dialogs.CreateStudySessionDialog(
                    navController = navController,
                    deck = pending.deck,
                    viewModel = viewModel,
                    initialCategory = pending.category,
                    presetId = pending.presetId,
                    restoredSettings = pending.restoredSettings
                )
            }
        }
    }
}