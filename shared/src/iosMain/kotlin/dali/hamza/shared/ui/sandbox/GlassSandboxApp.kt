package dali.hamza.shared.ui.sandbox

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dali.hamza.shared.common.nowMillis
import dali.hamza.shared.data.CurrenciesCatalog
import dali.hamza.shared.data.storage.createSessionStorage
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.domain.repository.IRepository
import dali.hamza.shared.ui.MetalRouteHolder
import dali.hamza.shared.ui.Routes
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.LedgerChip
import dali.hamza.shared.ui.components.LedgerWindowMode
import dali.hamza.shared.ui.components.ledgerNavClearance
import dali.hamza.shared.ui.components.LocalNativeNavClearance
import dali.hamza.shared.ui.components.isExpanded
import dali.hamza.shared.ui.components.useRail
import dali.hamza.shared.ui.navigation.NativeChromeBinding
import dali.hamza.shared.ui.navigation.NativeNavigationBridge
import dali.hamza.shared.ui.navigation.NavigationChromeContext
import dali.hamza.shared.ui.navigation.PrimaryDestination
import dali.hamza.shared.ui.navigation.PrimaryNavigation
import dali.hamza.shared.ui.screens.AboutScreen
import dali.hamza.shared.ui.screens.AccountScreen
import dali.hamza.shared.ui.screens.ChatwootScreen
import dali.hamza.shared.ui.screens.ContactSupportScreen
import dali.hamza.shared.ui.screens.ConverterCurrencyScreen
import dali.hamza.shared.ui.screens.FaqScreen
import dali.hamza.shared.ui.screens.FeedbackScreen
import dali.hamza.shared.ui.screens.FullConverterScreen
import dali.hamza.shared.ui.screens.HistoryScreen
import dali.hamza.shared.ui.screens.HomeScreen
import dali.hamza.shared.ui.screens.LegalScreen
import dali.hamza.shared.ui.screens.MetalsScreen
import dali.hamza.shared.ui.screens.OnboardingScreen
import dali.hamza.shared.ui.screens.RateAlertsScreen
import dali.hamza.shared.ui.screens.SupportScreen
import dali.hamza.shared.ui.screens.WidgetsScreen
import dali.hamza.shared.ui.theme.ExchangeCurrencyAppTheme
import dali.hamza.shared.ui.theme.LedgerColorPalette
import dali.hamza.shared.ui.theme.LedgerColors
import dali.hamza.shared.ui.theme.LedgerThemeMode
import dali.hamza.shared.ui.viewmodel.AccountViewModel
import dali.hamza.shared.ui.viewmodel.HistoryViewModel
import dali.hamza.shared.ui.viewmodel.HomeViewModel
import dali.hamza.shared.ui.viewmodel.RateAlertsViewModel
import dali.hamza.shared.ui.viewmodel.SharedUiState
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.ui.viewmodel.WidgetsViewModel
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.legal_privacy
import echangecurrencyapp.shared.generated.resources.legal_terms
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

/**
 * DEVELOPMENT-ONLY host for the native iOS Liquid Glass spike (Option C,
 * Phase 1). Not wired into the production shell: `iosApp/ContentView.swift`
 * routes here only for debug launches carrying the sandbox flag.
 *
 * What it proves, end to end, against the real screens:
 * - ONE Compose content controller under a native SwiftUI bar — no per-tab
 *   controllers, no second navigation stack.
 * - The shared `NavController` stays authoritative: native taps arrive as
 *   requests through [NativeNavigationBridge] and the confirmed route is
 *   published back as a [dali.hamza.shared.ui.navigation.NativeBarSnapshot].
 * - Chrome visibility comes from the step-1 policy (`PrimaryNavigation.resolve`)
 *   with real host conditions: keyboard (Compose IME insets), modal sheets,
 *   pushed routes, plus sandbox-simulated biometric lock and onboarding.
 * - Content clearance follows the *measured* native bar height.
 *
 * Rates is a placeholder list (the real Rates screen is Phase 3); everything
 * else is the production screen inside the production theme.
 */
@Composable
fun GlassSandboxApp(
    viewModel: SharedViewModel,
    bridge: NativeNavigationBridge,
) {
    // appearance: storage-backed like the production root, so Account →
    // Appearance changes the Compose theme AND (via the bridge) the native bar
    val sessionStore = remember { runCatching { createSessionStorage() }.getOrNull() }
    var themeMode by remember {
        mutableStateOf(LedgerThemeMode.fromStored(sessionStore?.getThemeMode()))
    }
    var colorPalette by remember {
        mutableStateOf(LedgerColorPalette.fromStored(sessionStore?.getColorPalette()))
    }
    var chartStyle by remember {
        mutableStateOf(LedgerChartStyle.fromStored(sessionStore?.getChartStyle()))
    }

    ExchangeCurrencyAppTheme(themeMode = themeMode, colorPalette = colorPalette) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route
        val sharedState by viewModel.state.collectAsState()

        val koin = remember { KoinPlatform.getKoin() }
        val repository = remember { koin.get<IRepository>() }
        val accountViewModel = remember {
            koin.get<AccountViewModel>() ?: AccountViewModel(createSessionStorage())
        }
        val historyViewModel = remember {
            HistoryViewModel(repository ?: error("initSharedKoin() must run first"))
        }
        val converterHistoryViewModel = remember { koin.get<HistoryViewModel>() ?: historyViewModel }
        val homeViewModel = remember {
            koin.get<HomeViewModel>() ?: HomeViewModel(repository ?: error("initSharedKoin() must run first"))
        }
        val rateAlertsViewModel = remember {
            koin.get<RateAlertsViewModel>() ?: error("initSharedKoin() must run first")
        }
        val widgetsViewModel = remember {
            WidgetsViewModel(
                repository = koin.get<WidgetsRepository>()
                    ?: error("initSharedKoin() must run first"),
                storage = koin.get() ?: error("initSharedKoin() must run first"),
                bridge = runCatching { koin.get<dali.hamza.shared.platform.WidgetsHostBridge>() }
                    .getOrNull()
                    ?: dali.hamza.shared.platform.createWidgetsHostBridge(),
            )
        }
        var marketPreferences by remember {
            mutableStateOf(sessionStore?.getMarketPreferences().orEmpty())
        }

        // ---- sandbox-simulated host conditions ------------------------------
        // Same keyboard dismissal as production: a focus sink + tap-to-hide,
        // so "focused amount entry" behaves like the real app.
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusSink = remember { FocusRequester() }
        var sinkHasFocus by remember { mutableStateOf(false) }
        val sinkModifier = Modifier
            .focusRequester(focusSink)
            .onFocusChanged { sinkHasFocus = it.isFocused }
            .focusTarget()
        val keyboardSink = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                runCatching { focusSink.requestFocus() }
                waitForUpOrCancellation()
                if (sinkHasFocus) keyboardController?.hide()
            }
        }

        var sandboxLock by remember { mutableStateOf(false) }
        var sandboxOnboarding by remember { mutableStateOf(false) }
        var sandboxModal by remember { mutableStateOf(false) }

        LedgerWindowMode { mode ->
            // host condition straight from Compose's IME insets (iOS reports
            // the UIKit keyboard there) — no native-side keyboard tracking
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val chromeContext = NavigationChromeContext(
                isOnboarded = !sandboxOnboarding,
                isLocked = sandboxLock,
                useRail = mode.useRail,
                isKeyboardVisible = imeVisible,
                isModalVisible = sandboxModal,
            )
            val navState = PrimaryNavigation.resolve(route, chromeContext)
            val isRootRoute = PrimaryDestination.entries.any { it.route == route }

            // shared policy → native renderer (attach/detach rides the
            // composition; selection requests come back through the lambda)
            NativeChromeBinding(
                bridge = bridge,
                state = navState,
                onSelect = { navController.selectRoot(it) },
            )

            // content clearance follows the measured native bar. Roots keep
            // the space while the bar is transiently hidden (keyboard, modal,
            // lock) so content does not jump; pushed routes release it.
            val measuredBar = bridge.measuredBarHeightDp
            val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding()
            val clearance = if (mode == LedgerWindowMode.COMPACT && isRootRoute) {
                navigationBarBottom + (measuredBar?.let { it.dp } ?: 62.dp) + 10.dp + 24.dp
            } else {
                0.dp
            }

            CompositionLocalProvider(LocalNativeNavClearance provides clearance) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LedgerColors.Canvas)
                        .then(sinkModifier),
                ) {
                    // Everything a full-screen overlay can cover. While it is
                    // covered it leaves accessibility entirely.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (sandboxLock || sandboxOnboarding) {
                                    Modifier.clearAndSetSemantics { }
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        Box(modifier = Modifier.fillMaxSize().then(keyboardSink)) {
                            SandboxNavHost(
                                navController = navController,
                                mode = mode,
                                viewModel = viewModel,
                                accountViewModel = accountViewModel,
                                historyViewModel = historyViewModel,
                                converterHistoryViewModel = converterHistoryViewModel,
                                homeViewModel = homeViewModel,
                                rateAlertsViewModel = rateAlertsViewModel,
                                widgetsViewModel = widgetsViewModel,
                                sharedState = sharedState,
                                marketPreferences = marketPreferences,
                                chartStyle = chartStyle,
                                onThemeModeChanged = { themeMode = it },
                                onColorPaletteChanged = { colorPalette = it },
                                onChartStyleChanged = { chartStyle = it },
                                onMarketPreferencesChanged = { marketPreferences = it },
                            )
                        }

                        // Spike probe: counts touches that reach CONTENT inside the
                        // capsule's footprint. Roots reserve this band as scroll
                        // clearance, so nothing real lives here.
                        var underGlassTaps by remember { mutableStateOf(0) }
                        if (mode == LedgerWindowMode.COMPACT && isRootRoute) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(78.dp)
                                    .pointerInput(Unit) { detectTapGestures { underGlassTaps++ } }
                                    .semantics {
                                        contentDescription = "Under-glass taps: $underGlassTaps"
                                    },
                            )
                        }

                        if (!sandboxLock && !sandboxOnboarding) {
                            SandboxControls(
                                barVisible = navState.isBottomBarVisible,
                                lock = sandboxLock,
                                onLockChange = { sandboxLock = it },
                                onboarding = sandboxOnboarding,
                                onOnboardingChange = { sandboxOnboarding = it },
                                modal = sandboxModal,
                                onModalChange = { sandboxModal = it },
                                onPushHistory = { navController.navigate(Routes.HISTORY) },
                                modifier = Modifier.align(Alignment.BottomEnd),
                            )
                        }
                    }

                    if (sandboxOnboarding) {
                        // production REPLACES the app with onboarding instead
                        // of overlaying it; the blocker keeps that true here
                        TouchBlocker()
                        // the real first-use screen; its own CTA ends the
                        // simulation (no market/base persistence in sandbox)
                        OnboardingScreen(
                            currencies = sharedState.currencies,
                            base = sharedState.marketBase.takeIf { it.isNotEmpty() },
                            initialName = accountViewModel.username,
                            onDone = { _, _, _ -> sandboxOnboarding = false },
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LedgerColors.Canvas),
                        )
                    }

                    if (sandboxLock) {
                        SandboxLockOverlay(onUnlock = { sandboxLock = false })
                    }
                }
            }
        }
    }
}

/** Root switch: never stacks a duplicate root, preserves each root's state. */
private fun NavHostController.selectRoot(destination: PrimaryDestination) {
    navigate(destination.route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private val ROOT_ROUTES = PrimaryDestination.entries.map { it.route }.toSet()

private fun isRoot(route: String?): Boolean = route in ROOT_ROUTES

// ---- sandbox navigation graph ---------------------------------------------

@Composable
private fun SandboxNavHost(
    navController: NavHostController,
    mode: LedgerWindowMode,
    viewModel: SharedViewModel,
    accountViewModel: AccountViewModel,
    historyViewModel: HistoryViewModel,
    converterHistoryViewModel: HistoryViewModel,
    homeViewModel: HomeViewModel,
    rateAlertsViewModel: RateAlertsViewModel,
    widgetsViewModel: WidgetsViewModel,
    sharedState: SharedUiState,
    marketPreferences: List<String>,
    chartStyle: LedgerChartStyle,
    onThemeModeChanged: (LedgerThemeMode) -> Unit,
    onColorPaletteChanged: (LedgerColorPalette) -> Unit,
    onChartStyleChanged: (LedgerChartStyle) -> Unit,
    onMarketPreferencesChanged: (List<String>) -> Unit,
) {
    val pop: () -> Unit = { navController.popBackStack() }
    val push: (String) -> Unit = { navController.navigate(it) }
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = Modifier.fillMaxSize(),
    ) {
        root(Routes.HOME) {
            Canvas {
                HomeScreen(
                    viewModel = viewModel,
                    marketPreferences = marketPreferences,
                    chartStyle = chartStyle,
                    homeViewModel = homeViewModel,
                    onOpenConverter = { navController.selectRoot(PrimaryDestination.CONVERT) },
                    onConvertGold = { from, to, unit ->
                        dali.hamza.shared.data.CurrenciesCatalog.byCode(from)
                            ?.let(viewModel::selectFromCurrency)
                        dali.hamza.shared.data.CurrenciesCatalog.byCode(to)
                            ?.let(viewModel::selectToCurrency)
                        viewModel.selectFromUnit(unit)
                        viewModel.onAmountChange("1")
                        navController.selectRoot(PrimaryDestination.CONVERT)
                    },
                    onOpenHistory = { push(Routes.HISTORY) },
                    onOpenRateAlerts = { push(Routes.RATE_ALERTS) },
                    onOpenMetal = { metal ->
                        MetalRouteHolder.pendingMetalCode = metal.code
                        push(Routes.METALS)
                    },
                )
            }
        }
        root(Routes.RATES) {
            Canvas { SandboxRatesPlaceholder() }
        }
        root(Routes.CONVERTER) {
            Canvas {
                ConverterCurrencyScreen(
                    viewModel = viewModel,
                    historyViewModel = converterHistoryViewModel,
                    chartStyle = chartStyle,
                    // Option C root: the header arrow returns to Home until the
                    // Convert root drops its pushed-screen back affordance
                    onBack = { navController.selectRoot(PrimaryDestination.HOME) },
                    onOpenFullConverter = { push(Routes.FULL_CONVERTER) },
                    isExpanded = mode.isExpanded,
                )
            }
        }
        root(Routes.ACCOUNT) {
            Canvas {
                AccountScreen(
                    viewModel = accountViewModel,
                    onOpenSupport = { push(Routes.SUPPORT) },
                    showSupportEntry = mode == LedgerWindowMode.COMPACT,
                    currencies = sharedState.currencies,
                    baseCurrency = sharedState.marketBase.takeIf { it.isNotEmpty() },
                    onMarketPreferencesChanged = onMarketPreferencesChanged,
                    onBaseCurrencyChanged = viewModel::selectMarketBase,
                    onUsernameChanged = viewModel::onUsernameChanged,
                    onThemeModeChanged = onThemeModeChanged,
                    onColorPaletteChanged = onColorPaletteChanged,
                    onChartStyleChanged = onChartStyleChanged,
                    onOpenRateAlerts = { push(Routes.RATE_ALERTS) },
                    onOpenWidgets = { push(Routes.WIDGETS) },
                )
            }
        }
        // ---- pushed (bar hidden by policy) ----
        pushed(Routes.HISTORY) {
            Canvas {
                Box(Modifier.fillMaxSize()) {
                    HistoryScreen(
                        sharedViewModel = viewModel,
                        historyViewModel = historyViewModel,
                        chartStyle = chartStyle,
                        isExpanded = mode.isExpanded,
                    )
                    // History has no back affordance as a legacy top-level tab
                    SandboxBackChip(onBack = pop, modifier = Modifier.align(Alignment.BottomStart))
                }
            }
        }
        pushed(Routes.FULL_CONVERTER) {
            Canvas { FullConverterScreen(viewModel = viewModel, onBack = pop) }
        }
        pushed(Routes.RATE_ALERTS) {
            Canvas {
                RateAlertsScreen(
                    viewModel = rateAlertsViewModel,
                    currencies = sharedState.currencies,
                    defaultBase = sharedState.fromCurrency?.name,
                    onBack = pop,
                )
            }
        }
        pushed(Routes.METALS) {
            Canvas {
                MetalsScreen(
                    displayCurrency = sharedState.marketBase.ifEmpty { "USD" },
                    onConvertMetal = { metalCode, fiat ->
                        dali.hamza.shared.data.CurrenciesCatalog.byCode(metalCode)
                            ?.let(viewModel::selectFromCurrency)
                        dali.hamza.shared.data.CurrenciesCatalog.byCode(fiat)
                            ?.let(viewModel::selectToCurrency)
                        viewModel.selectFromUnit(
                            dali.hamza.shared.common.MetalPricing.GoldUnit.TROY_OUNCE,
                        )
                        viewModel.onAmountChange("1")
                        navController.selectRoot(PrimaryDestination.CONVERT)
                    },
                    onBack = pop,
                    initialMetal = MetalRouteHolder.consumePendingMetalCode(),
                )
            }
        }
        pushed(Routes.WIDGETS) {
            Canvas { WidgetsScreen(viewModel = widgetsViewModel, onBack = pop) }
        }
        pushed(Routes.FAQ) {
            Canvas { FaqScreen(onBack = pop, onOpenContact = { push(Routes.CONTACT) }) }
        }
        pushed(Routes.SUPPORT) {
            Canvas {
                SupportScreen(
                    onBack = pop,
                    onOpenFaq = { push(Routes.FAQ) },
                    onOpenContact = { push(Routes.CONTACT) },
                    onOpenFeedback = { push(Routes.CHAT) },
                    onOpenTerms = { push(Routes.TERMS) },
                    onOpenPrivacy = { push(Routes.PRIVACY) },
                    onOpenAbout = { push(Routes.ABOUT) },
                )
            }
        }
        pushed(Routes.TERMS) {
            Canvas {
                LegalScreen(
                    title = stringResource(Res.string.legal_terms),
                    url = dali.hamza.shared.platform.AppLinks.TERMS_URL,
                    onBack = pop,
                )
            }
        }
        pushed(Routes.PRIVACY) {
            Canvas {
                LegalScreen(
                    title = stringResource(Res.string.legal_privacy),
                    url = dali.hamza.shared.platform.AppLinks.PRIVACY_URL,
                    onBack = pop,
                )
            }
        }
        pushed(Routes.ABOUT) {
            Canvas {
                AboutScreen(
                    onOpenTerms = { push(Routes.TERMS) },
                    onOpenPrivacy = { push(Routes.PRIVACY) },
                    onBack = pop,
                )
            }
        }
        pushed(Routes.CHAT) {
            Canvas { ChatwootScreen(onBack = pop, userName = sharedState.username) }
        }
        pushed(Routes.CONTACT) {
            Canvas { ContactSupportScreen(onBack = pop) }
        }
        pushed(Routes.FEEDBACK) {
            Canvas { FeedbackScreen(onBack = pop) }
        }
    }
}

/** Opaque page canvas (same reason as the production `PageCanvas`). */
@Composable
private fun Canvas(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(LedgerColors.Canvas)) { content() }
}

// Root ⇄ root switches are restrained fades; pushed routes keep the push/pop slide.
private fun NavGraphBuilder.root(
    route: String,
    content: @Composable androidx.compose.animation.AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable(
    route = route,
    enterTransition = { fadeIn(tween(180)) },
    exitTransition = {
        if (isRoot(targetState.destination.route)) {
            fadeOut(tween(120))
        } else {
            slideOutHorizontally(tween(350)) { -it / 3 } + fadeOut(tween(350))
        }
    },
    popEnterTransition = {
        if (isRoot(initialState.destination.route)) {
            fadeIn(tween(180))
        } else {
            slideInHorizontally(tween(350)) { -it / 3 } + fadeIn(tween(350))
        }
    },
    popExitTransition = { fadeOut(tween(120)) },
    content = content,
)

private fun NavGraphBuilder.pushed(
    route: String,
    content: @Composable androidx.compose.animation.AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable(
    route = route,
    enterTransition = { slideInHorizontally(tween(350)) { it } + fadeIn(tween(350)) },
    exitTransition = { slideOutHorizontally(tween(350)) { -it / 3 } + fadeOut(tween(350)) },
    popEnterTransition = { slideInHorizontally(tween(350)) { -it / 3 } + fadeIn(tween(350)) },
    popExitTransition = { slideOutHorizontally(tween(350)) { it } + fadeOut(tween(350)) },
    content = content,
)

// ---- sandbox-only widgets -------------------------------------------------

/** Dev switches for host conditions the policy reacts to. */
@Composable
private fun SandboxControls(
    barVisible: Boolean,
    lock: Boolean,
    onLockChange: (Boolean) -> Unit,
    onboarding: Boolean,
    onOnboardingChange: (Boolean) -> Unit,
    modal: Boolean,
    onModalChange: (Boolean) -> Unit,
    onPushHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var snapshotPath by remember { mutableStateOf<String?>(null) }
    Box(
        modifier = modifier
            .navigationBarsPadding()
            // sits just above the capsule's trailing end on purpose: the
            // adjacent Compose control must keep receiving its own touches
            .padding(end = 16.dp, bottom = if (barVisible) 82.dp else 16.dp),
    ) {
        LedgerChip(
            text = "Sandbox",
            tint = LedgerColors.Gold,
            modifier = Modifier
                .semantics { contentDescription = "Sandbox menu" }
                .clickable { menuOpen = true },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            SandboxMenuRow("Sandbox: lock", if (lock) "unlock" else "lock") {
                menuOpen = false
                onLockChange(!lock)
            }
            SandboxMenuRow("Sandbox: onboarding", if (onboarding) "hide" else "show") {
                menuOpen = false
                onOnboardingChange(!onboarding)
            }
            SandboxMenuRow("Sandbox: modal sheet", "show") {
                menuOpen = false
                onModalChange(true)
            }
            SandboxMenuRow("Sandbox: push History", "push") {
                menuOpen = false
                onPushHistory()
            }
            SandboxMenuRow("Sandbox: save screenshot", "save") {
                menuOpen = false
                snapshotPath = captureWindowSnapshot("glass-sandbox-${nowMillis()}.png")
            }
            if (snapshotPath != null) {
                Text(
                    text = snapshotPath.orEmpty().substringAfterLast('/'),
                    style = MaterialTheme.typography.labelSmall,
                    color = LedgerColors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }

    if (modal) {
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet(onDismissRequest = { onModalChange(false) }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Sandbox modal sheet",
                    style = MaterialTheme.typography.titleLarge,
                    color = LedgerColors.TextPrimary,
                )
                Text(
                    text = "Root capsule hides while modal work is on screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LedgerColors.TextSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                LedgerButton(
                    text = "Close sheet",
                    onClick = { onModalChange(false) },
                    modifier = Modifier.padding(top = 24.dp, bottom = 32.dp),
                )
            }
        }
    }
}

@Composable
private fun SandboxMenuRow(label: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LedgerColors.TextPrimary)
        Text(action, style = MaterialTheme.typography.labelMedium, color = LedgerColors.TextTertiary)
    }
}

/** Simulated biometric gate: opaque scrim, chrome hidden by policy. */
@Composable
private fun SandboxLockOverlay(onUnlock: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // A background-only Box does NOT block touches in Compose: the scrim
        // must own every pointer event so the covered app never sees one.
        TouchBlocker(color = LedgerColors.Scrim.copy(alpha = 0.94f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Locked (sandbox)",
                style = MaterialTheme.typography.headlineMedium,
                color = LedgerColors.TextPrimary,
            )
            Text(
                text = "Native chrome must be hidden and non-interactive here.",
                style = MaterialTheme.typography.bodyMedium,
                color = LedgerColors.TextTertiary,
                modifier = Modifier.padding(top = 8.dp),
            )
            LedgerButton(
                text = "Unlock (sandbox)",
                onClick = onUnlock,
                modifier = Modifier.padding(top = 32.dp),
            )
        }
    }
}

/**
 * Consumes every pointer event on its area. A plain `background` Box is not a
 * hit target in Compose — touches fall through to whatever is beneath.
 */
@Composable
private fun TouchBlocker(color: Color = Color.Transparent, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color)
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
    )
}

/** Round back affordance for pushed screens without their own (History). */
@Composable
private fun SandboxBackChip(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(16.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(LedgerColors.SurfaceRaised)
            .border(1.dp, LedgerColors.Steel, CircleShape)
            .clickable(onClick = onBack)
            .semantics { contentDescription = "Sandbox back" },
        contentAlignment = Alignment.Center,
    ) {
        Text("‹", style = MaterialTheme.typography.titleLarge, color = LedgerColors.Blue)
    }
}

/**
 * Rates placeholder: the real Rates screen is Phase 3. This list exists to
 * scroll varied, high-contrast content under the native glass — no quotes.
 */
@Composable
private fun SandboxRatesPlaceholder() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp),
    ) {
        item(key = "probe") { GlassProbeHeader() }
        items(CurrenciesCatalog.currencies, key = { it.name }) { currency ->
            SandboxCurrencyRow(currency)
        }
        item(key = "clearance") {
            Spacer(Modifier.height(ledgerNavClearance()))
        }
    }
}

@Composable
private fun GlassProbeHeader() {
    val swatches = listOf(
        Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFFFFCC00), Color(0xFF34C759),
        Color(0xFF5AC8FA), Color(0xFF007AFF), Color(0xFFAF52DE), Color(0xFFFF2D55),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 72.dp, bottom = 16.dp),
    ) {
        Text(
            text = "Rates",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = LedgerColors.TextPrimary,
        )
        LedgerChip(
            text = "sandbox placeholder · no quotes",
            tint = LedgerColors.Gold,
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LedgerColors.Card),
        ) {
            Text(
                text = "GLASS PROBE — scroll this card under the capsule",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                swatches.forEach { swatch ->
                    Box(Modifier.size(28.dp).clip(CircleShape).background(swatch))
                }
            }
            Text(
                text = "0123456789",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                text = "1 EUR = 1.0853 USD",
                style = MaterialTheme.typography.headlineSmall,
                color = LedgerColors.Green,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun SandboxCurrencyRow(currency: Currency) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LedgerColors.BlueGlow),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = currency.name.take(1),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = LedgerColors.Blue,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = currency.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = LedgerColors.TextPrimary,
            )
            Text(
                text = currency.fullCountryName,
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.TextTertiary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "—",
            style = MaterialTheme.typography.titleMedium,
            color = LedgerColors.TextTertiary,
        )
    }
}
