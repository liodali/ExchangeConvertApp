package dali.hamza.shared.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dali.hamza.shared.data.favourites.FavouritePair
import dali.hamza.shared.data.favourites.FavouritesRepository
import dali.hamza.shared.data.favourites.onboardingComplete
import dali.hamza.shared.data.storage.createSessionStorage
import dali.hamza.shared.domain.repository.IRepository
import dali.hamza.shared.platform.BiometricAuthenticator
import dali.hamza.shared.platform.createBiometricAuthenticator
import dali.hamza.shared.platform.isIos
import dali.hamza.shared.ui.components.LedgerBottomNav
import dali.hamza.shared.ui.components.LedgerButton
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.components.LedgerLogoMark
import dali.hamza.shared.ui.components.LedgerDestination
import dali.hamza.shared.ui.components.LedgerNavRail
import dali.hamza.shared.ui.components.LedgerRailDestination
import dali.hamza.shared.ui.components.LedgerWindowMode
import dali.hamza.shared.ui.components.isExpanded
import dali.hamza.shared.ui.components.LocalNativeNavClearance
import dali.hamza.shared.ui.components.capsuleClearance
import dali.hamza.shared.ui.components.pageClearance
import dali.hamza.shared.ui.navigation.NavigationChromeContext
import dali.hamza.shared.ui.navigation.PrimaryDestination
import dali.hamza.shared.ui.navigation.PrimaryNavigation
import dali.hamza.shared.ui.screens.AccountScreen
import dali.hamza.shared.ui.screens.AboutScreen
import dali.hamza.shared.ui.screens.ChatwootScreen
import dali.hamza.shared.ui.screens.LegalScreen
import dali.hamza.shared.ui.screens.ContactSupportScreen
import dali.hamza.shared.ui.screens.FaqScreen
import dali.hamza.shared.ui.screens.FeedbackScreen
import dali.hamza.shared.ui.screens.FullConverterScreen
import dali.hamza.shared.ui.screens.HistoryScreen
import dali.hamza.shared.ui.screens.MetalsScreen
import dali.hamza.shared.ui.screens.RateAlertsScreen
import dali.hamza.shared.ui.screens.WidgetsScreen
import dali.hamza.shared.ui.screens.SupportScreen
import dali.hamza.shared.ui.screens.ConverterCurrencyScreen
import dali.hamza.shared.ui.screens.HomeScreen
import dali.hamza.shared.ui.screens.OnboardingScreen
import dali.hamza.shared.ui.screens.RatesScreen
import dali.hamza.shared.ui.viewmodel.GoldViewModel
import dali.hamza.shared.ui.viewmodel.HomeViewModel
import dali.hamza.shared.ui.viewmodel.RateAlertsViewModel
import dali.hamza.shared.ui.viewmodel.RatesViewModel
import dali.hamza.shared.ui.theme.ExchangeCurrencyAppTheme
import dali.hamza.shared.ui.theme.LedgerAppearance
import dali.hamza.shared.ui.theme.LedgerColorPalette
import dali.hamza.shared.ui.theme.LedgerThemeMode
import dali.hamza.shared.ui.theme.LedgerColors
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.legal_privacy
import echangecurrencyapp.shared.generated.resources.legal_terms
import echangecurrencyapp.shared.generated.resources.lock_locked
import echangecurrencyapp.shared.generated.resources.lock_not_setup
import echangecurrencyapp.shared.generated.resources.lock_try_again
import echangecurrencyapp.shared.generated.resources.lock_unlock
import echangecurrencyapp.shared.generated.resources.lock_verify
import org.jetbrains.compose.resources.stringResource
import dali.hamza.shared.ui.theme.LocalLedgerAppearance
import dali.hamza.shared.ui.viewmodel.AccountViewModel
import dali.hamza.shared.ui.viewmodel.HistoryViewModel
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import org.koin.mp.KoinPlatform

/** Maps any route onto the rail's destinations (tablet shell). */
private fun railForRoute(route: String?): LedgerRailDestination = when (route) {
    Routes.RATES, Routes.METALS -> LedgerRailDestination.RATES
    Routes.CONVERTER, Routes.FULL_CONVERTER -> LedgerRailDestination.CONVERT
    Routes.HISTORY -> LedgerRailDestination.HISTORY
    Routes.ACCOUNT -> LedgerRailDestination.ACCOUNT
    Routes.SUPPORT, Routes.FAQ, Routes.CONTACT, Routes.FEEDBACK, Routes.CHAT,
    Routes.TERMS, Routes.PRIVACY, Routes.ABOUT,
    -> LedgerRailDestination.SUPPORT
    else -> LedgerRailDestination.OVERVIEW
}

/** Two-letter avatar initials for the rail (design "HM"). */
private fun railInitials(username: String): String =
    username.split(' ', limit = 3)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .take(2)
        .joinToString("")
        .ifEmpty { "DN" }

/**
 * Root of the shared Compose Multiplatform app.
 * Hosted by:
 * - Android: MainActivity (planned, see plans/kmp-ui-unification-plan.md Phase 3/4)
 * - iOS:     MainViewController() → SwiftUI wrapper
 */
@Composable
fun ExchangeCurrencyApp(
    viewModel: SharedViewModel,
    modifier: Modifier = Modifier,
    /**
     * Platform-native chrome host (iOS Liquid Glass bar). When provided the
     * shell binds it, hides its own Compose compact bar and reserves the
     * host's measured clearance on roots. Null (Android): Compose bar stays.
     */
    nativeChrome: NativeChromeConnection? = null,
) {
    // appearance (Account → Appearance): storage-backed so the choice
    // survives restarts; SYSTEM follows the platform setting
    val sessionStore = remember { runCatching { createSessionStorage() }.getOrNull() }
    var themeMode by remember {
        mutableStateOf(LedgerThemeMode.fromStored(sessionStore?.getThemeMode()))
    }
    var colorPalette by remember {
        mutableStateOf(LedgerColorPalette.fromStored(sessionStore?.getColorPalette()))
    }
    // chart rendering style (Account → Appearance): which graphs draw with
    var chartStyle by remember {
        mutableStateOf(LedgerChartStyle.fromStored(sessionStore?.getChartStyle()))
    }
    ExchangeCurrencyAppTheme(themeMode = themeMode, colorPalette = colorPalette) {
        val keyboardController = LocalSoftwareKeyboardController.current
        // system-bar contrast follows the resolved theme (light mode → dark icons)
        val appearance = LocalLedgerAppearance.current
        LaunchedEffect(appearance.dark) {
            dali.hamza.shared.platform.applySystemBarIcons(appearance.dark)
        }
        // Focus sink: an invisible, non-input focus target. Tapping anywhere
        // moves focus HERE instead of "clearing" it — Compose's root focus
        // restoration would otherwise re-focus the amount field and reopen
        // the keyboard.
        val focusSink = remember { FocusRequester() }
        var sinkHasFocus by remember { mutableStateOf(false) }
        val sinkModifier = Modifier
            .focusRequester(focusSink)
            .onFocusChanged { sinkHasFocus = it.isFocused }
            .focusTarget()
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        // Root switch (Option C): never stacks a duplicate root, and every
        // root keeps its own state and scroll position across switches.
        val selectRoot: (PrimaryDestination) -> Unit = { destination ->
            navController.navigate(destination.route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        // one-shot → reactive: deep links work on cold start AND when the
        // app is already composed (iOS onOpenURL on a warm app)
        var historyPairOverride by remember { mutableStateOf<Pair<String, String>?>(null) }
        val deepLink = DeepLinkNav.pending
        LaunchedEffect(deepLink) {
            deepLink?.let { link ->
                when (link.route) {
                    "history" -> link.base?.let { b ->
                        link.quote?.let { q -> historyPairOverride = b to q }
                    }
                    // converter links prefill pair + amount, then convert
                    "full-converter", "converter" -> {
                        link.base?.let { code ->
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(code)
                                ?.let(viewModel::selectFromCurrency)
                        }
                        link.quote?.let { code ->
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(code)
                                ?.let(viewModel::selectToCurrency)
                        }
                        link.amount?.let { value ->
                            viewModel.onAmountChange(value)
                            viewModel.convert()
                        }
                    }
                }
                if (link.route != "home") {
                    runCatching { navController.navigateDeepLink(link.route) }
                }
                DeepLinkNav.clear()
            }
        }
        // Hosts always start Koin before composing — resolve the cluster VMs
        // from the shared container (same instance both platforms use).
        val accountViewModel = remember {
            KoinPlatform.getKoin()?.get<AccountViewModel>()
                ?: AccountViewModel(dali.hamza.shared.data.storage.createSessionStorage())
        }
        val historyViewModel = remember {
            HistoryViewModel(
                KoinPlatform.getKoin()?.get<IRepository>()
                    ?: error("initSharedKoin() must run before ExchangeCurrencyApp()")
            )
        }
        val ratesViewModel = remember {
            KoinPlatform.getKoin()?.get<RatesViewModel>()
                ?: RatesViewModel(
                    KoinPlatform.getKoin()?.get<IRepository>()
                        ?: error("initSharedKoin() must run before ExchangeCurrencyApp()")
                )
        }
        // Home's card + Gold state must survive root switches: a remember
        // INSIDE root(HOME) dies with the destination, and Koin holds
        // factories — so a fresh GoldViewModel refetched (and visibly
        // repainted) the Gold section on every return to Home. Hoisted
        // here, next to the other screen ViewModels, HomeViewModel's
        // already-loaded cache and GoldViewModel's freshness check skip
        // the refetch instead of flashing a spinner.
        val homeViewModel = remember {
            KoinPlatform.getKoin()?.get<HomeViewModel>()
                ?: HomeViewModel(
                    KoinPlatform.getKoin()?.get<IRepository>()
                        ?: error("initSharedKoin() must run first")
                )
        }
        val goldViewModel = remember { KoinPlatform.getKoin()?.get<GoldViewModel>() }

        // ---- biometric app lock (guest & sovereign; off by default) --------
        val authenticator = remember { dali.hamza.shared.platform.createBiometricAuthenticator() }
        var lockEnabled by remember { mutableStateOf(sessionStore?.getBiometricUnlock() == true) }
        var unlocked by remember { mutableStateOf(false) }
        var authCancelled by remember { mutableStateOf(false) }
        val locked = lockEnabled && !unlocked

        // ---- market-overview onboarding (first launch) ---------------------
        // explicit completion flag (Phase 4): an intentionally emptied
        // favourites list must not reopen onboarding; the legacy non-empty
        // slot list keeps upgrading installs out of it
        var onboarded by remember {
            mutableStateOf(sessionStore?.let { onboardingComplete(it) } ?: false)
        }
        // favourites (Phase 4): ONE reactive source behind Home, Rates and
        // Account — the repository owns the state, the shell only observes
        // (the old one-shot slot read went stale after in-place edits)
        val favouritesRepository = remember {
            KoinPlatform.getKoin()?.get<FavouritesRepository>()
                ?: sessionStore?.let { FavouritesRepository(it) }
        }
        val favouritePairs =
            favouritesRepository?.favourites?.collectAsState()?.value ?: emptyList()
        val sharedState by viewModel.state.collectAsState()

        // Canvas for BOTH branches: the onboarding branch has no app
        // container (Scaffold/Box below), so without this the raw light
        // window background bleeds through behind onboarding.
        Box(
            modifier = Modifier.fillMaxSize().background(LedgerColors.Canvas)
                // Protect the whole shell, including the rail, from landscape
                // cutouts and side navigation bars. Keep the canvas full bleed.
                .then(if (isIos()) Modifier else Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )),
        ) {
            // Everything the biometric lock can cover. While it is covered it
            // leaves accessibility entirely — the lock is the only thing
            // assistive technology sees.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (locked) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
        if (!onboarded) {
            OnboardingScreen(
                currencies = sharedState.currencies,
                base = sharedState.marketBase.takeIf { it.isNotEmpty() },
                initialName = accountViewModel.username,
                onDone = { baseCode, codes, name ->
                    // Persist the display name picked during onboarding (same
                    // path as Account → edit name; blank keeps the default).
                    if (name.isNotBlank()) {
                        accountViewModel.rename(name)
                        viewModel.onUsernameChanged(name)
                    }
                    // favourites (Phase 4): the selection becomes explicit
                    // pairs in the base's direction; the completion flag
                    // keeps a later emptied list from reopening onboarding.
                    favouritesRepository?.replaceAll(
                        codes.filter { it != baseCode }.map { FavouritePair(baseCode, it) },
                    )
                    sessionStore?.setOnboardingComplete(true)
                    // legacy slot list stays written for rollback — widgets
                    // and pre-Phase-4 builds read the key; favourites never
                    // touch it
                    accountViewModel.replaceMarketPreferences(codes)
                    // apply the chosen base: persists it and refetches all
                    // rates quoted against the new base
                    viewModel.selectMarketBase(baseCode)
                    onboarded = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    // the theme canvas is painted by the app container, which
                    // is NOT composed while onboarding shows — without this
                    // the raw (light) window background bleeds through
                    .background(LedgerColors.Canvas)
                    .blur(if (locked) 20.dp else 0.dp),
            )
        } else {
        // Platform split: iOS hosts the floating liquid-glass capsule over
        // full-bleed content (screens add ledgerNavClearance()). Android
        // keeps the classic Scaffold bottomBar slot — content stops at the
        // bar's top edge, exactly as before the glass redesign.
        val keyboardSink = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                runCatching { focusSink.requestFocus() }
                waitForUpOrCancellation()
                if (sinkHasFocus) {
                    keyboardController?.hide()
                }
            }
        }
        val appNavHost: @Composable (Modifier, LedgerWindowMode) -> Unit = { navModifier, mode ->
            // Root ⇄ root switches are restrained fades; pushed routes keep the
            // iOS-style push/pop slide (`root` / `pushed` below). Each
            // destination paints its own canvas backdrop (see PageCanvas), so a
            // page always carries its background with it — the disposed page's
            // background can never drop out mid-slide (the original iOS bug).
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = navModifier,
            ) {
                root(Routes.HOME) {
                    PageCanvas {
                    HomeScreen(
                        viewModel = viewModel,
                        // Home keeps its code-list contract: the featured
                        // subset = favourite quotes against the MARKET base,
                        // in order, capped at the dashboard's three cards
                        // (the full watchlist lives in Account and Rates).
                        // Empty favourites still fall back to the top rates.
                        marketPreferences = favouritePairs
                            .filter { it.base == sharedState.marketBase.ifEmpty { "USD" } }
                            .map { it.quote }
                            .take(3),
                        chartStyle = chartStyle,
                        homeViewModel = homeViewModel,
                        goldViewModel = goldViewModel,
                        onOpenConverter = { selectRoot(PrimaryDestination.CONVERT) },
                        // Gold section CTA: prefill XAU → display fiat with
                        // 1 of the unit picked on the card — the converter
                        // receives the same unit on its amount chip, so the
                        // result equals the cell the user was looking at.
                        // Prefill only: NO convert() — that would record a
                        // ledger entry the user never executed.
                        onConvertGold = { from, to, unit ->
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(from)
                                ?.let(viewModel::selectFromCurrency)
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(to)
                                ?.let(viewModel::selectToCurrency)
                            viewModel.selectFromUnit(unit)
                            viewModel.onAmountChange("1")
                            selectRoot(PrimaryDestination.CONVERT)
                        },
                        // History is a pushed route under Option C; opened
                        // directly it shows the app pair again
                        onOpenHistory = {
                            historyPairOverride = null
                            navController.navigate(Routes.HISTORY)
                        },
                        // a watchlist row opens that market's price history
                        onOpenPair = { base, quote ->
                            historyPairOverride = base to quote
                            navController.navigate(Routes.HISTORY)
                        },
                        onOpenRateAlerts = { navController.navigate(Routes.RATE_ALERTS) },
                        onOpenMetal = { metal ->
                            // process-local handoff — nav SavedState.getString
                            // is Android-only and unresolved on iOS
                            MetalRouteHolder.pendingMetalCode = metal.code
                            navController.navigate(Routes.METALS)
                        },
                    )
                    }
                }
                pushed(Routes.HISTORY) {
                    PageCanvas {
                    HistoryScreen(
                        sharedViewModel = viewModel,
                        historyViewModel = historyViewModel,
                        chartStyle = chartStyle,
                        pairOverride = historyPairOverride,
                        isExpanded = mode.isExpanded,
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                root(Routes.ACCOUNT) {
                    PageCanvas {
                    AccountScreen(
                        viewModel = accountViewModel,
                        showSupportEntry = mode == LedgerWindowMode.COMPACT,
                        currencies = sharedState.currencies,
                        baseCurrency = sharedState.marketBase.takeIf { it.isNotEmpty() },
                        onBaseCurrencyChanged = viewModel::selectMarketBase,
                        onUsernameChanged = viewModel::onUsernameChanged,
                        onThemeModeChanged = { themeMode = it },
                        onColorPaletteChanged = { colorPalette = it },
                        onChartStyleChanged = { chartStyle = it },
                        onOpenSupport = {
                            navController.navigate(Routes.SUPPORT) {
                                if (mode != LedgerWindowMode.COMPACT) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                        onOpenRateAlerts = { navController.navigate(Routes.RATE_ALERTS) },
                        onOpenWidgets = { navController.navigate(Routes.WIDGETS) },
                        // History is reachable from Account too (the app pair)
                        onOpenHistory = {
                            historyPairOverride = null
                            navController.navigate(Routes.HISTORY)
                        },
                    )
                    }
                }
                root(Routes.RATES) {
                    PageCanvas {
                    RatesScreen(
                        viewModel = ratesViewModel,
                        currencies = sharedState.currencies,
                        // favourites as explicit pairs — the row star toggles
                        // THE PAIR (this screen's explicit base, never Home's
                        // market base); the write lands in the repository
                        favourites = favouritePairs,
                        username = sharedState.username,
                        initialBase = sharedState.marketBase.takeIf { it.isNotEmpty() },
                        onToggleFavourite = { pair, add ->
                            if (add) {
                                favouritesRepository?.add(pair)
                            } else {
                                favouritesRepository?.remove(pair)
                            }
                        },
                        // A row opens that pair's price history. Browsing never
                        // records a conversion and never touches the converter pair.
                        onOpenPair = { base, quote ->
                            historyPairOverride = base to quote
                            navController.navigate(Routes.HISTORY)
                        },
                        onOpenMetals = { navController.navigate(Routes.METALS) },
                    )
                    }
                }
                root(Routes.CONVERTER) {
                    PageCanvas {
                    ConverterCurrencyScreen(
                        viewModel = viewModel,
                        // a root: the bar navigates, system back still leaves it
                        onBack = null,
                        onOpenFullConverter = { navController.navigate(Routes.FULL_CONVERTER) },
                        username = sharedState.username,
                    )
                    }
                }
                pushed(Routes.FULL_CONVERTER) {
                    PageCanvas {
                    FullConverterScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.RATE_ALERTS) {
                    PageCanvas {
                    RateAlertsScreen(
                        viewModel = remember {
                            KoinPlatform.getKoin()?.get<RateAlertsViewModel>()
                                ?: error("initSharedKoin() must run before ExchangeCurrencyApp()")
                        },
                        currencies = sharedState.currencies,
                        defaultBase = sharedState.fromCurrency?.name,
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.METALS) {
                    PageCanvas {
                    MetalsScreen(
                        // display fiat = the stored market base, same rule as
                        // the Gold section (labels its own USD fallback)
                        displayCurrency = sharedState.marketBase.ifEmpty { "USD" },
                        // CTA prefill mirrors onConvertGold: 1 troy oz of the
                        // selected metal → display fiat. Prefill only — no
                        // convert(), which would record a ledger entry the
                        // user never executed.
                        onConvertMetal = { metalCode, fiat ->
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(metalCode)
                                ?.let(viewModel::selectFromCurrency)
                            dali.hamza.shared.data.CurrenciesCatalog.byCode(fiat)
                                ?.let(viewModel::selectToCurrency)
                            viewModel.selectFromUnit(dali.hamza.shared.common.MetalPricing.GoldUnit.TROY_OUNCE)
                            viewModel.onAmountChange("1")
                            selectRoot(PrimaryDestination.CONVERT)
                        },
                        onBack = { navController.popBackStack() },
                        initialMetal = MetalRouteHolder.consumePendingMetalCode(),
                    )
                    }
                }
                pushed(Routes.WIDGETS) {
                    PageCanvas {
                    WidgetsScreen(
                        viewModel = remember {
                            dali.hamza.shared.ui.viewmodel.WidgetsViewModel(
                                repository = KoinPlatform.getKoin()?.get()
                                    ?: error("initSharedKoin() must run before ExchangeCurrencyApp()"),
                                storage = KoinPlatform.getKoin()?.get(),
                                // no platform bridge registered — use the
                                // platform factory (iOS reloads WidgetKit
                                // timelines; Android registers via Koin)
                                bridge = runCatching {
                                    KoinPlatform.getKoin()?.get<dali.hamza.shared.platform.WidgetsHostBridge>()
                                }.getOrNull()
                                    ?: dali.hamza.shared.platform.createWidgetsHostBridge(),
                            )
                        },
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.FAQ) {
                    PageCanvas {
                    FaqScreen(
                        onBack = { navController.popBackStack() },
                        onOpenContact = { navController.navigate(Routes.CONTACT) },
                    )
                    }
                }
                pushed(Routes.SUPPORT) {
                    PageCanvas {
                    SupportScreen(
                        onBack = if (mode == LedgerWindowMode.COMPACT) {
                            { navController.popBackStack() }
                        } else {
                            null
                        },
                        onOpenFaq = { navController.navigate(Routes.FAQ) },
                        onOpenContact = { navController.navigate(Routes.CONTACT) },
                        // feedback lives in the Chatwoot inbox — the form
                        // screen stays reachable via CONTACT's flow if needed
                        onOpenFeedback = { navController.navigate(Routes.CHAT) },
                        onOpenTerms = { navController.navigate(Routes.TERMS) },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    )
                    }
                }
                pushed(Routes.TERMS) {
                    PageCanvas {
                    LegalScreen(
                        title = stringResource(Res.string.legal_terms),
                        url = dali.hamza.shared.platform.AppLinks.TERMS_URL,
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.PRIVACY) {
                    PageCanvas {
                    LegalScreen(
                        title = stringResource(Res.string.legal_privacy),
                        url = dali.hamza.shared.platform.AppLinks.PRIVACY_URL,
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.ABOUT) {
                    PageCanvas {
                    AboutScreen(
                        onOpenTerms = { navController.navigate(Routes.TERMS) },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                        onBack = { navController.popBackStack() },
                    )
                    }
                }
                pushed(Routes.CHAT) {
                    PageCanvas {
                    ChatwootScreen(
                        onBack = { navController.popBackStack() },
                        userName = sharedState.username,
                    )
                    }
                }
                pushed(Routes.CONTACT) {
                    PageCanvas {
                    ContactSupportScreen(onBack = { navController.popBackStack() })
                    }
                }
                pushed(Routes.FEEDBACK) {
                    PageCanvas {
                    FeedbackScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }

        // ---- adaptive shell (plans/tablet-ui.md) ---------------------------
        // COMPACT (phones, folded duos): the four-root bottom bar. MEDIUM/
        // EXPANDED (tablets, iPad, unfolded): the rail — the same roots plus
        // History and Support, one tap away on wide screens.
        val navigateRail: (LedgerRailDestination) -> Unit = { destination ->
            when (destination) {
                LedgerRailDestination.OVERVIEW -> selectRoot(PrimaryDestination.HOME)
                LedgerRailDestination.RATES -> selectRoot(PrimaryDestination.RATES)
                LedgerRailDestination.CONVERT -> selectRoot(PrimaryDestination.CONVERT)
                LedgerRailDestination.HISTORY -> {
                    // History = the app pair again (widget deep-link
                    // override only rides the pushed nav)
                    historyPairOverride = null
                    navController.navigate(Routes.HISTORY) { launchSingleTop = true }
                }
                LedgerRailDestination.ACCOUNT -> selectRoot(PrimaryDestination.ACCOUNT)
                LedgerRailDestination.SUPPORT ->
                    navController.navigate(Routes.SUPPORT) { launchSingleTop = true }
            }
        }

        val navigateCompact: (LedgerDestination) -> Unit = { destination ->
            PrimaryDestination.entries.firstOrNull { it.route == destination.route }
                ?.let(selectRoot)
        }

        // platform split, parameterized by window mode so both the bottom
        // bar path and the rail path share it
        val appShell: @Composable (LedgerWindowMode) -> Unit = { mode ->
            // Option C chrome policy — the shared contract decides. The compact
            // bar exists only on the four roots: never during onboarding, the
            // biometric lock or keyboard entry, never on pushed routes; wider
            // windows use the rail instead.
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val navState = PrimaryNavigation.resolve(
                route = currentRoute,
                context = NavigationChromeContext(
                    isOnboarded = onboarded,
                    isLocked = locked,
                    useRail = mode != LedgerWindowMode.COMPACT,
                    isKeyboardVisible = imeVisible,
                ),
            )
            // a native chrome host replaces the Compose compact bar entirely
            val showCompactNavigation =
                nativeChrome == null &&
                mode == LedgerWindowMode.COMPACT && navState.isBottomBarVisible
            val selected = PrimaryNavigation.destination(currentRoute)
                ?.let { primary -> LedgerDestination.entries.firstOrNull { it.route == primary.route } }
            val isRootRoute = selected?.route == currentRoute
            // bind the native bar to the shell: publish the resolved state,
            // native taps come back through selectRoot (never optimistic)
            nativeChrome?.ChromeBinding(
                state = navState,
                onSelect = { destination ->
                    PrimaryDestination.entries.firstOrNull { it.route == destination.route }
                        ?.let { selectRoot(it) }
                },
            )
        if (isIos()) {
            // iOS owns its content clearance in ONE place: roots keep room for
            // the floating capsule (also while it is transiently hidden, so
            // content does not jump); pushed pages and the rail shell only
            // clear the gesture inset. Android's Scaffold pads mechanically.
            val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding()
            val navClearance = when {
                // the native bar reports its height; reserve exactly that
                nativeChrome != null -> nativeChrome.rootClearance()
                mode == LedgerWindowMode.COMPACT && isRootRoute -> capsuleClearance(navigationBarBottom)
                else -> pageClearance(navigationBarBottom)
            }
            CompositionLocalProvider(LocalNativeNavClearance provides navClearance) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    // Canvas = the app background (what the removed
                    // Scaffold's containerColor used to paint)
                    .background(LedgerColors.Canvas)
                    .then(sinkModifier)
                    .blur(if (locked) 20.dp else 0.dp),
            ) {
                appNavHost(Modifier.fillMaxSize().then(keyboardSink), mode)

                // floating liquid-glass nav — on top of the scrolling content
                // (compact roots only; tablets use the design rail)
                if (showCompactNavigation) {
                    LedgerBottomNav(
                        currentDestination = selected ?: LedgerDestination.HOME,
                        onSelectDestination = navigateCompact,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
            }
        } else {
            Scaffold(
                // Headers own the top inset. Scaffold protects detail screens
                // without a bottom bar and uses the bar height when present.
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                modifier = modifier
                    .fillMaxSize()
                    .background(LedgerColors.Canvas)
                    .then(sinkModifier)
                    .blur(if (locked) 20.dp else 0.dp),
                bottomBar = {
                    if (showCompactNavigation) {
                        LedgerBottomNav(
                            currentDestination = selected ?: LedgerDestination.HOME,
                            onSelectDestination = navigateCompact,
                        )
                    }
                }
            ) { innerPadding ->
                appNavHost(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                        .then(keyboardSink),
                    mode,
                )
            }
        }
        }

        // ---- adaptive nav: bottom bar (compact) vs design rail (tablet) ----
        LedgerWindowMode { mode ->
            if (mode == LedgerWindowMode.COMPACT) {
                appShell(mode)
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    LedgerNavRail(
                        selected = railForRoute(currentRoute),
                        onSelect = navigateRail,
                        initials = railInitials(sharedState.username),
                        onSettings = {
                            navController.navigate(Routes.ACCOUNT) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        appShell(mode)
                    }
                }
            }
        }
        }
            }

            if (locked) {
                LockScreen(
                    canPrompt = authenticator.isAvailable(),
                    cancelled = authCancelled,
                    onPrompt = {
                        authenticator.authenticate { ok ->
                            if (ok) {
                                unlocked = true
                                authCancelled = false
                            } else {
                                authCancelled = true
                            }
                        }
                    },
                )
            }
        }
    }
}

private val ROOT_ROUTES: Set<String> = PrimaryDestination.entries.map { it.route }.toSet()

private fun isRoot(route: String?): Boolean = route in ROOT_ROUTES

// Root ⇄ root switches are restrained fades; pushed routes keep the iOS-style
// push/pop slide (the `isRoot` checks read the transition's target/initial entry).
private fun NavGraphBuilder.root(
    route: String,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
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
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable(
    route = route,
    enterTransition = { slideInHorizontally(tween(350)) { it } + fadeIn(tween(350)) },
    exitTransition = { slideOutHorizontally(tween(350)) { -it / 3 } + fadeOut(tween(350)) },
    popEnterTransition = { slideInHorizontally(tween(350)) { -it / 3 } + fadeIn(tween(350)) },
    popExitTransition = { slideOutHorizontally(tween(350)) { it } + fadeOut(tween(350)) },
    content = content,
)

/**
 * Deep links keep their existing routes. A link to a ROOT switches roots —
 * no duplicate stacking, state restored — exactly like a bar tap; anything
 * else pushes on top of where the user is, as before.
 */
private fun NavHostController.navigateDeepLink(route: String) {
    if (isRoot(route)) {
        navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    } else {
        navigate(route)
    }
}



/**
 * Biometric gate — the app renders behind (Home/splash) but is blurred
 * and scrimmed until the user authenticates. Cancelling the system prompt
 * shows a must-authenticate message; only a successful check unlocks.
 */
@Composable
private fun LockScreen(
    canPrompt: Boolean,
    cancelled: Boolean,
    onPrompt: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (canPrompt) onPrompt()
    }
    Box(modifier = Modifier.fillMaxSize()) {
        // A real barrier, not just a dimmed backdrop: every pointer event
        // that reaches the scrim is consumed, so nothing underneath reacts to
        // touches meant for the lock. The unlock controls are siblings drawn
        // above it and stay fully interactive; the covered app itself left
        // accessibility at the shell level (see `clearAndSetSemantics` above).
        TouchBlocker(color = LedgerColors.Scrim.copy(alpha = 0.94f))
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LedgerLogoMark(size = 72.dp)
            Text(
                modifier = Modifier.padding(top = 24.dp),
                text = "Dinarly",
                style = MaterialTheme.typography.headlineMedium,
                color = LedgerColors.TextPrimary,
            )
            Text(
                modifier = Modifier.padding(top = 8.dp),
                text = if (cancelled) {
                    stringResource(Res.string.lock_verify)
                } else {
                    stringResource(Res.string.lock_locked)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (cancelled) LedgerColors.Gold else LedgerColors.TextTertiary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            LedgerButton(
                modifier = Modifier.padding(top = 32.dp),
                text = when {
                    cancelled -> stringResource(Res.string.lock_try_again)
                    canPrompt -> stringResource(Res.string.lock_unlock)
                    else -> stringResource(Res.string.lock_not_setup)
                },
                onClick = onPrompt,
            )
        }
    }
}

/** Full-size scrim that swallows every touch reaching it. */
@Composable
private fun TouchBlocker(color: Color) {
    Box(
        modifier = Modifier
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

/**
 * Opaque page backdrop for every NavHost destination: each page paints its
 * own canvas so a sliding page always CARRIES its background with it.
 * The app container's canvas stays fixed behind the NavHost and cannot
 * follow a page mid-transition — without this, the disposed page's
 * background visibly dropped out during the native slide (the iOS bug).
 */
@Composable
private fun PageCanvas(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(LedgerColors.Canvas)) {
        content()
    }
}

/**
 * Process-local handoff for the Metals route preselection (Home strip row
 * -> Metals screen). Nav `SavedState.getString` is Android-only and does
 * not resolve on iOS, so the code travels through here instead. Cleared on
 * read — stale selections must not leak into later visits.
 */
object MetalRouteHolder {
    var pendingMetalCode: String? = null

    fun consumePendingMetalCode(): String? =
        pendingMetalCode.also { pendingMetalCode = null }
}
