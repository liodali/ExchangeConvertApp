# agents.md — AI Agent Guide for ExchangeConvertApp

This document describes the project structure, conventions, and key patterns to help AI agents (and developers) navigate and modify this codebase efficiently.

---

## 1. Project Identity

| Property | Value |
|---|---|
| **Name** | ExchangeConvertApp — display name **Dinarly** (renamed from "Sovereign Ledger", Oct 2026; bundle IDs unchanged) |
| **Root package** | `dali.hamza.echangecurrencyapp` (note: `e` not `x` — legacy typo) |
| **Description** | Android + iOS (KMP) app that converts amounts between currencies using live exchange rates |
| **API** | [exchangerate.host](https://api.exchangerate.host/) |
| **Language** | Kotlin (Android/KMP) + Swift (iOS) |
| **Min SDK** | 26 (Android), 15.0 (iOS) |
| **Target/Compile SDK** | 36 |

---

## 2. Tech Stack

| Category | Technology | Version |
|---|---|---|
| **Language** | Kotlin | 2.4.21 |
| **UI (Android)** | Jetpack Compose + BOM | 2026.09.00 / Compose 1.12 |
| **UI (iOS)** | SwiftUI + Compose Multiplatform (hybrid) | Compose MP 1.12.2 |
| **DI** | Koin (multiplatform) | 4.2.2 |
| **Networking (legacy)** | Retrofit + Moshi + OkHttp | — |
| **Networking (KMP)** | Ktor Client | 3.6.0 |
| **Database (legacy Android)** | Room | — |
| **Database (KMP)** | SQLDelight | 2.4.1 |
| **Serialization** | Kotlinx Serialization + Moshi (legacy) | — |
| **Coroutines** | Kotlinx Coroutines | 1.11.0 |
| **Image Loading** | Coil 2 (Coil 3 pending ImageLoader wiring) | 2.7.0 |
| **Build** | Gradle KTS + Version Catalog (`libs.versions.toml`) | — |

---

## 3. Module Architecture

### 3.1 Current State (Mid-Migration)

The project is **actively migrating** from a pure-Android Clean Architecture setup to a **Kotlin Multiplatform (KMP)** architecture. Both old and new modules coexist.

```
┌──────────────────────────────────────────────────────────────┐
│  LEGACY ANDROID MODULES          KMP SHARED MODULE           │
│  ┌──────────┐ ┌──────────┐     ┌─────────────────────────┐   │
│  │   app    │ │  domain  │     │       shared            │   │
│  │ (UI/VM)  │ │(models/  │     │ ┌─────────────────────┐ │   │
│  │          │ │ ifaces)  │     │ │   commonMain        │ │   │
│  └────┬─────┘ └────┬─────┘     │ │  domain/models      │ │   │
│       │            │           │ │  domain/repository  │ │   │
│  ┌────▼─────┐ ┌────▼─────┐     │ │  data/network       │ │   │
│  │   core   │ │ database │     │ │  data/repository    │ │   │
│  │(repo/   │ │ (Room)   │     │ │  database/SQLDelight │ │   │
│  │network) │ │          │     │ │  ui/screens          │ │   │
│  └──────────┘ └──────────┘     │ ├─────────────────────┤ │   │
│                                │ │   androidMain       │ │   │
│                                │ │   iosMain           │ │   │
│                                │ └─────────────────────┘ │   │
│                                └─────────────────────────┘   │
│                                                              │
│  ┌──────────────────┐                                       │
│  │     iosApp       │  ← SwiftUI + Compose MP hybrid        │
│  │  (Swift/iOS)     │                                       │
│  └──────────────────┘                                       │
└──────────────────────────────────────────────────────────────┘
```

### 3.2 Module Descriptions

| Module | Type | Status | Purpose |
|---|---|---|---|
| **app** | Android Application | ACTIVE | UI layer: Compose screens, ViewModels, DI module, resources |
| **domain** | Android Library | DEPRECATING | Domain models + repository interfaces (moving to `shared`) |
| **core** | Android Library | DEPRECATING | Repository implementations, network layer, SessionManager (moving to `shared`) |
| **database** | Android Library | DEPRECATING | Room database, DAOs, entities (Android: Room, iOS: SQLDelight via `shared`) |
| **shared** | KMP Module | ACTIVE (new) | Shared business logic: domain, data, network, database (SQLDelight), Compose MP UI |
| **exchange-api** | Ktor backend (git submodule → `liodali/OpenExchangeRate`) | ACTIVE (separate deploy) | Rates aggregator: multi-provider rotation + Postgres cache + `/currencies`, `/latest`, `/historic`, flag icons, metrics |
| **iosApp** | iOS Application | ACTIVE (new) | SwiftUI shell hosting the shared Compose Multiplatform UI (Kotlin framework via local SwiftPM package) |

### 3.3 Dependency Graph

```
app → domain, core, database
shared (KMP) → commonMain shared across androidMain + iosMain
iosApp → SharedKMP (local SwiftPM package) → shared (Kotlin/Native framework)
```

**Key rule**: When adding shared business logic, put it in [`shared/src/commonMain/`](shared/src/commonMain/). Platform-specific implementations go in [`shared/src/androidMain/`](shared/src/androidMain/) or [`shared/src/iosMain/`](shared/src/iosMain/).

---

## 4. Key File Reference Map

### 4.1 Build System

| File | Purpose |
|---|---|
| [`build.gradle.kts`](build.gradle.kts) | Root build: plugin declarations, global `extra` properties (`compose_version`, `kotlin_version`) |
| [`settings.gradle.kts`](settings.gradle.kts) | Module includes + repository declarations |
| [`gradle.properties`](gradle.properties) | Gradle/Android build properties |
| [`version.xcconfig`](version.xcconfig) | Shared Android/iOS app version and build number; see [`docs/app-versioning.md`](docs/app-versioning.md) |
| [`app/build.gradle.kts`](app/build.gradle.kts) | App module: Compose, Retrofit, Room, Koin, Coil, Navigation |
| [`shared/build.gradle.kts`](shared/build.gradle.kts) | KMP module: Ktor, SQLDelight, Compose MP, Koin, iOS framework targets |
| [`domain/build.gradle.kts`](domain/build.gradle.kts) | Domain module (lightweight, no AndroidX deps) |
| [`core/build.gradle.kts`](core/build.gradle.kts) | Core module: Retrofit, Room, DataStore dependencies |

### 4.2 App Module Key Files

| File | Purpose |
|---|---|
| [`app/.../ExchangeApplication.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ExchangeApplication.kt) | Application class, Koin initialization |
| [`app/.../appfunctions/CurrencyAppFunctions.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/appfunctions/CurrencyAppFunctions.kt) | AppFunctions service (agent/MCP tools): convert, rates, history, alerts CRUD, `openAppScreen` PendingIntent deep-links — see [`plans/appfunctions.md`](plans/appfunctions.md) |
| [`app/.../appfunctions/CurrencyAppFunctionTypes.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/appfunctions/CurrencyAppFunctionTypes.kt) | `@AppFunctionSerializable` DTOs exposed to agents |
| [`app/.../ui/MainActivity.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/MainActivity.kt) | Single Activity, Compose host, navigation setup |
| [`app/.../di/AppModule.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/di/AppModule.kt) | Koin DI: OkHttp, Moshi, Room DB, SessionManager |
| [`app/.../di/CurrencyModule.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/di/CurrencyModule.kt) | Koin DI: ViewModels, repository bindings |
| [`app/.../viewmodel/MainViewModel.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/viewmodel/MainViewModel.kt) | Main ViewModel: currency selection, rate calculation, `StateFlow<UIState>` |
| [`app/.../viewmodel/CurrencyConvertViewModel.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/viewmodel/CurrencyConvertViewModel.kt) | Converter screen ViewModel |
| [`app/.../viewmodel/DialogCurrencyViewModel.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/viewmodel/DialogCurrencyViewModel.kt) | Currency picker dialog ViewModel |
| [`app/.../models/UIState.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/models/UIState.kt) | Sealed class: `UIState`, `LoadingUIState`, `DataUIState`, etc. |
| [`app/.../models/AmountInput.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/models/AmountInput.kt) | Amount input data class |
| [`app/.../common/DecimalFormatter.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/common/DecimalFormatter.kt) | Number formatting utilities |
| [`app/.../common/Extension.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/common/Extension.kt) | Kotlin extension functions |

### 4.3 App Compose UI Files

| File | Purpose |
|---|---|
| [`app/.../ui/compose/page/Home.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/Home.kt) | Home screen composable |
| [`app/.../ui/compose/page/Rates.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/Rates.kt) | Exchange rates list screen |
| [`app/.../ui/compose/page/converter_currency.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/converter_currency.kt) | Currency converter screen |
| [`app/.../ui/compose/page/CurrenciesSelection.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/CurrenciesSelection.kt) | Currency selection screen |
| [`app/.../ui/compose/page/historics_convertion.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/historics_convertion.kt) | History screen (stub) |
| [`app/.../ui/compose/page/settings.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/settings.kt) | Settings screen (stub) |
| [`app/.../ui/compose/component/ExchangesRateCompose.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/ExchangesRateCompose.kt) | Exchange rates list component |
| [`app/.../ui/compose/component/InputAmountFormCompose.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/InputAmountFormCompose.kt) | Amount input form |
| [`app/.../ui/compose/component/QuickExchangeSection.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/QuickExchangeSection.kt) | Quick exchange rates section |
| [`app/.../ui/compose/component/HistoryGraphSection.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/HistoryGraphSection.kt) | Historical rates graph |
| [`app/.../ui/compose/component/CurrencySelection.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/CurrencySelection.kt) | Currency selector component |
| [`app/.../ui/compose/component/HeaderHome.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/HeaderHome.kt) | Home screen header |
| [`app/.../ui/compose/component/NavigationBottom.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/NavigationBottom.kt) | Bottom navigation bar |
| [`app/.../ui/compose/component/RateCard.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/RateCard.kt) | Rate display card |
| [`app/.../ui/compose/component/LoadingCompose.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/LoadingCompose.kt) | Loading indicator |
| [`app/.../ui/compose/component/commons.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/commons.kt) | Shared composables/utilities |
| [`app/.../ui/compose/component/ExchangeRateItem.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/ExchangeRateItem.kt) | Single exchange rate row item |
| [`app/.../ui/compose/dialog/CurrenciesPicker.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/dialog/CurrenciesPicker.kt) | Currency picker bottom sheet dialog |
| [`app/.../ui/compose/theme/Color.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Color.kt) | Color definitions |
| [`app/.../ui/compose/theme/Theme.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Theme.kt) | Material3 theme |
| [`app/.../ui/compose/theme/Type.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Type.kt) | Typography |
| [`app/.../ui/compose/theme/Shape.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Shape.kt) | Shape definitions |

### 4.4 Shared (KMP) Module Key Files

| File | Purpose |
|---|---|
| [`shared/.../domain/models/Currency.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/models/Currency.kt) | Currency domain model |
| [`shared/.../domain/models/Response.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/models/Response.kt) | `MyResponse<T>` sealed class (Success/Error/NoResponse) |
| [`shared/.../domain/repository/IRepository.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/repository/IRepository.kt) | Repository interface |
| [`shared/.../data/network/CurrencyApi.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/network/CurrencyApi.kt) | Ktor-based API client (`/live`, `/convert`, `/historical` + access key) |
| [`shared/.../data/network/models/CurrencyDataAPI.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/network/models/CurrencyDataAPI.kt) | Network DTOs |
| [`shared/.../data/network/HttpClientFactory.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/network/HttpClientFactory.kt) | `expect` declaration for HTTP client factory |
| [`shared/.../data/network/RateAlertsApi.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/network/RateAlertsApi.kt) | Ktor client for server-push alerts: `POST /auth/session`, `/alerts` CRUD, `POST /alerts/devices` (Bearer) |
| [`shared/.../data/session/PushSessionManager.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/session/PushSessionManager.kt) | SessionManager for server-push alerts: installId mint/persist, anon-JWT cache (7d refresh margin), device registration (Phase 2) |
| [`shared/.../data/repository/CurrencyRepositoryImpl.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/repository/CurrencyRepositoryImpl.kt) | Repository implementation (API + SQLDelight cache) |
| [`shared/.../data/CurrenciesCatalog.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/CurrenciesCatalog.kt) | Static currency list (generated from `app/assets/currencies.json`) |
| [`shared/.../data/storage/ISessionStorage.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/storage/ISessionStorage.kt) | Session storage interface (currency + last update) |
| [`shared/.../database/DatabaseDriverFactory.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/database/DatabaseDriverFactory.kt) | `expect` for SQLDelight driver factory |
| [`shared/.../di/SharedKoin.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/di/SharedKoin.kt) | Shared Koin module + `initSharedKoin(serverURL, accessKey)` |
| [`shared/.../domain/models/RateAlert.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/models/RateAlert.kt) | Local rate-alert model + mode (1h/2h periodic, ±% threshold) + free-tier cap (guest = 2) |
| [`shared/.../data/alerts/RateAlertsEngine.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/alerts/RateAlertsEngine.kt) | The alert "job": fetch rates, compare vs previous stored rate, post local notifications |
| [`shared/.../platform/Notifications.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/platform/Notifications.kt) | `expect` local notifier (permission + posting) — see android/ios actuals |
| [`shared/.../platform/RateAlertScheduler.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/platform/RateAlertScheduler.kt) | `expect` background-job alignment (Android WorkManager / iOS Swift host) |
| [`shared/.../ui/screens/RateAlertsScreen.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/screens/RateAlertsScreen.kt) | Rate Alerts management screen (add/toggle/delete, cap UI) |
| [`shared/.../ui/components/AddRateAlertDialog.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/components/AddRateAlertDialog.kt) | Shared add-alert dialog (Rate Alerts screen + Home market-card bell) |
| [`shared/.../ui/viewmodel/RateAlertsViewModel.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/viewmodel/RateAlertsViewModel.kt) | Rate Alerts screen state |
| [`shared/.../domain/models/WidgetLayout.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/models/WidgetLayout.kt) | The single-market widget's layout rule — `plan()` decides the arrangement (Small stacked · Wide with the chart, or the quick amounts panel, beside the texts, or "flat" · Large under a header), which selected elements a cell can show, and every type size (pure, platform-neutral; the Glance widget and the config sheet's preview both run it). With `WidgetElement` / `WidgetChartRange` / `WidgetSeries` / `WidgetConfig.amount` in `WidgetSnapshot.kt` — see [`plans/widgets.md`](plans/widgets.md) |
| [`shared/.../domain/models/WidgetText.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/domain/models/WidgetText.kt) | How the market widget writes its numbers — money (`formatWidgetMoney`: "€41.07", "41.07 TND"), counts, the unit-rate ladder — and `WidgetLabels`: every string of one render, resolved once and shared by the widget, the preview and the layout rule |
| [`shared/.../ui/theme/WidgetTheme.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/theme/WidgetTheme.kt) | Widget color themes — Porcelain (the reference design, the default for new widgets), Graphite (what a config without a theme keeps), Mint, Ink |
| [`shared/.../ui/viewmodel/SharedViewModel.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/viewmodel/SharedViewModel.kt) | Shared ViewModel (`StateFlow<SharedUiState>`, no platform base class) |
| [`shared/.../ui/ExchangeCurrencyApp.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/ExchangeCurrencyApp.kt) | Shared app root (Scaffold + bottom navigation) |
| [`shared/.../ui/theme/`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/theme/) | Shared Material3 theme (single design source) |
| [`shared/.../composeResources/values/strings.xml`](shared/src/commonMain/composeResources/values/strings.xml) | **Shared UI string catalog (329 keys)** — CMP Resources; translated in `values-{de,ar,it,es,pt,pt-rPT}/` (pt = pt-BR base, pt-rPT = European overrides). `LedgerStrings.kt` was removed (Oct 2026): call sites use `stringResource(Res.string.*)` from `echangecurrencyapp.shared.generated.resources`; ViewModels emit typed events (`RateAlertsMessage`, `WidgetsEvent`) that screens resolve to text |
| [`shared/.../ui/screens/ConverterCurrencyScreen.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/screens/ConverterCurrencyScreen.kt) | Shared converter screen |
| [`shared/.../ui/screens/RatesScreen.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/screens/RatesScreen.kt) | Shared rates screen |
| [`shared/.../ui/components/`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/components/) | Shared components (bottom nav, currency picker sheet) |
| [`shared/.../database/currencies.sq`](shared/src/commonMain/sqldelight/dali/hamza/shared/database/currencies.sq) | SQLDelight schema |
| [`shared/.../database/rateAlerts.sq`](shared/src/commonMain/sqldelight/dali/hamza/shared/database/rateAlerts.sq) | SQLDelight `RateAlert` table + queries (migration `2.sqm`, schema v3) |
| [`shared/.../MainViewController.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/MainViewController.kt) | iOS entry: `MainViewController()` → `ComposeUIViewController` |
| [`shared/.../data/network/HttpClientFactory.android.kt`](shared/src/androidMain/kotlin/dali/hamza/shared/data/network/HttpClientFactory.android.kt) | Android `actual` — OkHttp engine |
| [`shared/.../data/network/HttpClientFactory.ios.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/data/network/HttpClientFactory.ios.kt) | iOS `actual` — Darwin engine |
| [`shared/.../database/DatabaseDriverFactory.android.kt`](shared/src/androidMain/kotlin/dali/hamza/shared/database/DatabaseDriverFactory.android.kt) | Android `actual` — AndroidSqliteDriver |
| [`shared/.../database/DatabaseDriverFactory.ios.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/database/DatabaseDriverFactory.ios.kt) | iOS `actual` — NativeSqliteDriver |
| [`shared/.../platform/Notifications.ios.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/platform/Notifications.ios.kt) | iOS `actual` notifier — UNUserNotificationCenter (props via KVC) |
| [`shared/.../platform/RateAlertsBridge.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/platform/RateAlertsBridge.kt) | Swift entry points: `runRateAlertsCheckNow`, `hasRateAlerts` |
| [`shared/.../platform/AppIntentsBridge.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/platform/AppIntentsBridge.kt) | App Intents bridge (iOS): suspend convert/rates/history/alerts with envelope DTOs — see [`plans/appintents-ios.md`](plans/appintents-ios.md) |
| [`shared/.../platform/PushRegistrationBridge.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/platform/PushRegistrationBridge.kt) | Swift entry point: `registerPushToken` — APNs token → shared `PushSessionManager` loop (Phase 3) |
| [`shared/.../ui/navigation/PrimaryNavigation.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/navigation/PrimaryNavigation.kt) | **Option C navigation contract**: four primary destinations, ownership, pure bottom-bar visibility policy (`resolve`) — consumed by the production shell (bar visibility, selection) and by the iOS native bar |
| [`shared/.../ui/screens/RatesScreen.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/screens/RatesScreen.kt) | Option C Rates root: comparison quotes for an explicit base (search, favourites filter, metals teaser, honest states) |
| [`shared/.../ui/viewmodel/RatesViewModel.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/viewmodel/RatesViewModel.kt) | Rates state, read-only by contract: explicit base, never writes the market base or the converter pair, never records |
| [`shared/.../ui/navigation/NativeBarSnapshot.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/navigation/NativeBarSnapshot.kt) | Platform-neutral wire snapshot (routes, labels, selection, visibility name, resolved appearance, packed colours) + pure mapping |
| [`shared/.../ui/navigation/NativeNavigationBridge.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/ui/navigation/NativeNavigationBridge.kt) | Lifecycle-safe Kotlin↔Swift bridge: `attach`/`detach` (Compose host), `listener` + `publish` (deduped), `select` (native tap = request), `reportBarHeight`, `dispose` (host) |
| [`shared/.../ui/navigation/NativeChromeBinding.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/ui/navigation/NativeChromeBinding.kt) | Drop-in Compose binding: publishes `PrimaryNavigationState` + resolved appearance + localised labels; installs the selection handler in a `DisposableEffect` |
| [`shared/.../ui/sandbox/GlassSandboxApp.kt`](shared/src/iosMain/kotlin/dali/hamza/shared/ui/sandbox/GlassSandboxApp.kt) | **DEV-ONLY** spike host: four-root Option C NavHost over the real screens, sandbox toggles (lock / onboarding / modal / push), under-glass touch probe. Entered via `GlassSandboxViewController` in `MainViewController.kt` behind `-DinarlyGlassSandbox` |

### 4.5 iOS App Key Files

| File | Purpose |
|---|---|
| [`iosApp/ExchangeConvertApp/ExchangeConvertAppApp.swift`](iosApp/ExchangeConvertApp/ExchangeConvertAppApp.swift) | iOS app entry point |
| [`iosApp/ExchangeConvertApp/ContentView.swift`](iosApp/ExchangeConvertApp/ContentView.swift) | Root view — hosts the shared Compose Multiplatform UI |
| [`iosApp/ExchangeConvertApp/ComposeViewControllerProvider.swift`](iosApp/ExchangeConvertApp/ComposeViewControllerProvider.swift) | `UIViewControllerRepresentable` wrapping shared `MainViewController()` |
| [`iosApp/ExchangeConvertApp/Secrets.swift.example`](iosApp/ExchangeConvertApp/Secrets.swift.example) | Committed template; copy to `Secrets.swift` (git-ignored) and add the exchangerate.host access key |
| [`iosApp/SharedKMP/Package.swift`](iosApp/SharedKMP/Package.swift) | Local Swift package exposing the Kotlin `shared` framework to the app |
| [`iosApp/SharedKMP/Sources/SharedKMP/SharedKMP.swift`](iosApp/SharedKMP/Sources/SharedKMP/SharedKMP.swift) | Re-exports `shared` (`@_exported import shared`) so app code imports `SharedKMP` |
| [`iosApp/ExchangeConvertApp/RateAlertsBackground.swift`](iosApp/ExchangeConvertApp/RateAlertsBackground.swift) | BGAppRefreshTask registration/scheduling for rate alerts + `AppDelegate` (Koin warm start) |
| [`iosApp/ExchangeConvertApp/AppIntents/`](iosApp/ExchangeConvertApp/AppIntents) | App Intents (Siri/Shortcuts/Apple Intelligence): convert, rate, history, alerts CRUD, open-screen deep links + `AppShortcutsProvider` |
| [`iosApp/ExchangeConvertApp/NativeChrome/`](iosApp/ExchangeConvertApp/NativeChrome) | Native iOS tab bar (Option C): `NativeTabBar` (renderer choice, 44 pt items, fallbacks, measured height, horizontal slide-to-switch), `LiquidGlassTabBar` (iOS 26 `glassEffect`, `#if compiler(>=6.2)`), `GlassChromeModel` (bridge owner + style policy), `GlassSandbox` (DEBUG-only sandbox root) |
| [`iosApp/ExchangeConvertAppUITests/`](iosApp/ExchangeConvertAppUITests) | `GlassSandboxUITests` — 14 XCUITest acceptance checks for the spike (touch routing incl. bar slide-to-switch, safe area, theme, suppression incl. lock touch/accessibility blocking, RTL, large text incl. label growth, rotation, accessibility audit, lifecycle incl. in-process host remount); DEBUG sandbox only; green on the iOS 26.5 simulator, an iOS 18.5 simulator (pre-26 fallback) and an iOS 27.2.1 iPhone 12 mini |

> **iOS integration (SwiftPM local package):** `iosApp` no longer uses CocoaPods.
> The Kotlin framework is produced by the `:shared:embedAndSignAppleFrameworkForXcode`
> Gradle task, wired as a **pre-action** in
> [`ExchangeConvertApp.xcscheme`](iosApp/ExchangeConvertApp.xcodeproj/xcshareddata/xcschemes/ExchangeConvertApp.xcscheme),
> and consumed by the local Swift package in [`iosApp/SharedKMP`](iosApp/SharedKMP).
> Open `ExchangeConvertApp.xcodeproj` (not the removed `.xcworkspace`) in Xcode.
> The app target links system SQLite (`OTHER_LDFLAGS = -lsqlite3`) because the SQLDelight
> `native-driver` needs `sqlite3_*` symbols at link time (previously supplied by the removed
> `SQLCipher` pod). Full details and gotchas: [`plans/ios-spm-migration.md`](plans/ios-spm-migration.md).

### 4.6 Legacy Modules (Being Deprecated)

| File | Purpose |
|---|---|
| [`domain/.../models/Currency.kt`](domain/src/main/java/dali/hamza/domain/models/Currency.kt) | Legacy currency model |
| [`domain/.../models/Response.kt`](domain/src/main/java/dali/hamza/domain/models/Response.kt) | Legacy `MyResponse<T>` |
| [`domain/.../repository/IRepository.kt`](domain/src/main/java/dali/hamza/domain/repository/IRepository.kt) | Legacy repository interface |
| [`core/.../repository/CurrencyRepository.kt`](core/src/main/java/dali/hamza/core/repository/CurrencyRepository.kt) | Legacy repository implementation |
| [`core/.../datasource/network/CurrencyApi.kt`](core/src/main/java/dali/hamza/core/datasource/network/CurrencyApi.kt) | Legacy Retrofit API interface |
| [`core/.../common/SessionManager.kt`](core/src/main/java/dali/hamza/core/common/SessionManager.kt) | DataStore preferences manager |
| [`database/.../AppDB.kt`](database/src/main/java/mohamedali/hamza/database/AppDB.kt) | Room database class |
| [`database/.../dao/RatesCurrencyDao.kt`](database/src/main/java/mohamedali/hamza/database/dao/RatesCurrencyDao.kt) | Room DAO for rates |
| [`database/.../entities/CurrencyEntity.kt`](database/src/main/java/mohamedali/hamza/database/entities/CurrencyEntity.kt) | Room entity |

---

## 5. Coding Conventions & Patterns

### 5.1 Dependency Injection (Koin)

Koin modules are defined as top-level `val` using `module { }` DSL in the `di` package.

```kotlin
// Pattern for declaring DI modules
val myModule = module {
    single { MyDependency() }
    single<IMyInterface> { MyImpl(get()) }
    viewModel { MyViewModel(get(), get()) }
}

// Nesting modules
val appModule = module {
    includes(coreModule, featureModule)
}
```

**Location**: [`app/.../di/`](app/src/main/java/dali/hamza/echangecurrencyapp/di/) for Android, use Koin KMP in [`shared/`](shared/src/commonMain/).

### 5.2 ViewModel Pattern

ViewModels extend `androidx.lifecycle.ViewModel` and use:
- `mutableStateOf` / `by mutableStateOf` for Compose state
- `MutableStateFlow` / `StateFlow` for reactive streams
- `viewModelScope.launch` for coroutines
- Constructor injection via Koin

```kotlin
class MyViewModel(
    private val repository: CurrencyRepository,
    private val sessionManager: ISessionManager,
) : ViewModel() {

    var uiState: UIState by mutableStateOf(NoDataUIState())
    private val _dataFlow = MutableStateFlow<MyData>(initialValue)
    val dataFlow: StateFlow<MyData> = _dataFlow

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            // fetch data, update state
        }
    }
}
```

### 5.3 UI State Sealed Class

[`UIState.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/models/UIState.kt) uses a sealed class hierarchy:

```kotlin
sealed class UIState
class LoadingUIState : UIState()
class NoDataUIState : UIState()
data class DataUIState<T>(val data: T) : UIState()
data class ErrorUIState(val message: String) : UIState()
```

Screen composables pattern-match on `UIState` to render loading/data/error states.

### 5.4 Compose Component Conventions

- **Pages** go in [`ui/compose/page/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/)
- **Reusable components** go in [`ui/compose/component/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/)
- **Dialogs** go in [`ui/compose/dialog/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/dialog/)
- **Theme** in [`ui/compose/theme/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/)
- Components receive ViewModel via `koinViewModel()` or `hiltViewModel()` (Koin used here)
- State hoisting: pass state down, events up via lambdas

### 5.5 Repository Pattern

```kotlin
// Interface in domain layer
interface IRepository {
    suspend fun getCurrencies(): MyResponse<List<Currency>>
    suspend fun getRates(currency: String, amount: Double): MyResponse<RatesData>
}

// Implementation in core/shared data layer
class CurrencyRepository(
    private val api: CurrencyApi,
    private val dao: RatesCurrencyDao,
) : IRepository { ... }
```

### 5.6 `expect`/`actual` Pattern (KMP)

Used in `shared` for platform-specific implementations:

```kotlin
// commonMain
expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

// androidMain
actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver = AndroidSqliteDriver(AppDatabase.Schema, context, "app.db")
}

// iosMain
actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver = NativeSqliteDriver(AppDatabase.Schema, "app.db")
}
```

### 5.7 Error Handling

The domain layer defines [`MyResponse<T>`](domain/src/main/java/dali/hamza/domain/models/Response.kt):

```kotlin
sealed class MyResponse<out T> {
    data class Success<T>(val data: T) : MyResponse<T>()
    data class Error(val message: String, val code: Int = -1) : MyResponse<Nothing>()
    class NoResponse<T> : MyResponse<T>()
}
```

`toUIState()` extension in [`UIState.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/models/UIState.kt) maps `MyResponse` → `UIState`.

---

## 6. Navigation

**Both platforms host the shared shell** — `MainActivity.setContent { ExchangeCurrencyApp(viewModel) }` on Android and `MainViewController()` on iOS — so navigation lives in `shared`; the legacy `app/.../ui/compose/page` screens are still in the tree but unused by the live app.

Option C shell in [`ExchangeCurrencyApp.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/ExchangeCurrencyApp.kt) (Dec 2026):

- **Roots:** Home · Rates · Convert · Account ([`Routes.topLevel`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/Routes.kt), kept identical to `PrimaryDestination.entries` by a test). History and every other route are pushed and carry a back arrow.
- **One authority:** the shared `NavController`. A root switch is `popUpTo(HOME, saveState) + launchSingleTop + restoreState` (no duplicate roots, per-root state and scroll kept) and fades; pushed routes keep the slide. Deep links keep their routes — a link to a root switches roots like a bar tap.
- **Chrome visibility** comes from [`PrimaryNavigation.resolve()`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/navigation/PrimaryNavigation.kt): the compact bar exists only on the four roots — never during onboarding, the biometric lock, keyboard entry or on pushed routes (the old Support exception is gone). The rail replaces it from 600 dp up.
- **Bars:** [`LedgerBottomNav.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/components/LedgerBottomNav.kt) (Compose, four items: iOS floating-capsule emulation / Android full-width) until the native iOS cutover; [`LedgerNavRail.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/ui/components/LedgerNavRail.kt) carries the roots plus History and Support, and its Rates opens Rates.
- **Clearance (iOS)** is owned by the shell through `LocalNativeNavClearance`: roots reserve the capsule (`capsuleClearance`), pushed pages and the rail shell only the gesture inset (`pageClearance`). Android's Scaffold pads mechanically.
- **Lock:** `LockScreen` is a real barrier — the scrim consumes every touch and the covered app leaves accessibility (`clearAndSetSemantics`).

---

## 7. Build & Run

### 7.1 Android
```bash
./gradlew :app:assembleDebug          # Build debug APK
./gradlew :app:installDebug           # Install on connected device
./gradlew :app:test                   # Run unit tests
./gradlew :app:connectedAndroidTest   # Run instrumented tests
```

### 7.2 iOS
```bash
# No pod install needed. The shared Kotlin framework is built automatically by the
# ExchangeConvertApp scheme pre-action (:shared:embedAndSignAppleFrameworkForXcode).
open iosApp/ExchangeConvertApp.xcodeproj

# Optional: build/prepare the framework manually
./gradlew :shared:embedAndSignAppleFrameworkForXcode   # used by Xcode (needs Xcode env vars)
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64  # plain simulator framework
```

### iOS release memory — required before every `ios-v*` tag

- The version file is **`version.xcconfig`** at the repository root (not `version.xconfig`). Before creating or pushing any `ios-v*` release tag, including staging tags, update `MARKETING_VERSION` and increment `CURRENT_PROJECT_VERSION` for the intended release. Do not create a tag first and bump the file afterward.
- Validate the exact proposed tag with `python3 script/app-version.py --tag '<tag>'`. For example, `ios-v0.15.1+75` or `ios-v0.15.1-stg+75` requires version `0.15.1`, build `75`. These are examples, not the next release values.
- Commit the version update with the release changes, then tag that commit. Never reuse an uploaded version/build pair; check current store uploads before choosing the next build number. Remember the file also controls Android's version code.
- Xcode Cloud is the active iOS release pipeline; do not re-enable GitHub iOS releases in parallel. **Cloud's built-in distribution currently assigns its own build number. Updating this file does not synchronize that counter.** Check Cloud's Next Build Number before release; exact project-controlled uploads require the custom archive/export/upload flow, which is not yet implemented or validated. Do not claim otherwise or rely on an unverified “disable automatic numbering” toggle.
- See [`docs/app-versioning.md`](docs/app-versioning.md) and [`docs/xcode-cloud.md`](docs/xcode-cloud.md) for release context; this rule supersedes conflicting Cloud-numbering guidance there.

### 7.3 Shared KMP Module
```bash
./gradlew :shared:build
./gradlew :shared:iosSimulatorArm64Test  # iOS simulator tests
```

### 7.4 Backend (`exchange-api` — git submodule, own repo: `liodali/OpenExchangeRate`)

```bash
cd exchange-api
./gradlew compileKotlin   # verify build (Gradle 9.8.1 wrapper, JDK 25, Kotlin 2.3.21)
./gradlew run             # local run (needs Postgres; see docker-compose.local.yml / db/)
docker compose -f docker-compose.local.yml up   # full local stack (+ observability)
```

Endpoints: `/currencies` (optional `?type=fiat|metal|crypto|all` — default fiat; and `?lang=<BCP-47>` — localizes display names via the JVM's built-in CLDR `Currency.getDisplayName`, unknown codes like BTC/XAU keep their stored name), `/latest` (base/symbol accept metals XAU/XAG, mixed with fiat), `/historic`, `/currency/{png,svg}` (flags), `/health`, `/metrics`. Server-push rate alerts (Phase 1, Oct 2026): `POST /auth/session` (anonymous session JWT from installId), authed `GET/POST/PATCH/DELETE /alerts[/{id}]` (tier caps guest 1/logged 3/base 10), `POST/DELETE /alerts/devices` (push token registration, one-token-one-session invariant), plus `AlertEvaluatorWorker` (5-min dry-run loop: rules parity with the KMP engine + rolling-2h digest budget) — see [`plans/server-push-alerts.md`](../plans/server-push-alerts.md). Provider rotation (Beacon, currency-api, exchangerates-api, exchange-rates.org scraper fallback) with Postgres caching. Metal quotes: **gold-api.com is the primary** (`GoldApiService` — one leg at a time, because it answers parallel bursts with HTTP 429) and the keyless exchange-rates.org precious-metals pages are the fallback (`getLatestMetal`); quotes are stored metal-as-base in the same hourly `currencyrates` cache, which counts as a hit only when it carries the USD anchor (every derived metal price pivots through it); `/latest?base=USD&symbol=XAU` derives the inverse on the fly. Future asset-class plans (crypto, stocks) live in [`exchange-api/.plan/`](exchange-api/.plan).

> The submodule holds its own git history. Local fixes there (Kotlin 2.3.21 bump, tolerant
> `key.properties`, Gradle 9.4.1 wrapper, `rateRepository` visibility) are **uncommitted** in the
> submodule — commit/push inside `exchange-api/` first, then bump the parent's gitlink.
>
> Deployment tooling lives in the submodule: staging on the OpenShip fork (`openship.json`,
> `Dockerfile.staging`, and `deploy/staging.sh`) and production on the VPS via Ansible (`deploy/ansible/`) —
> see [`exchange-api/deploy/README.md`](exchange-api/deploy/README.md).

---

## 8. Testing

### 8.1 Test Locations

| Type | Location |
|---|---|
| **Android Unit Tests** | `app/src/test/`, `core/src/test/`, `domain/src/test/` |
| **Android Instrumented Tests** | `app/src/androidTest/`, `core/src/androidTest/` |
| **KMP Common Tests** | `shared/src/commonTest/` (future) |
| **iOS Tests** | `shared/src/iosTest/` (Kotlin/Native unit tests) + `iosApp/ExchangeConvertAppUITests/` (XCUITest acceptance suite for the native glass sandbox) |

### 8.2 Key Test Files

| File | What it tests |
|---|---|
| [`MainViewModelUnitTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/MainViewModelUnitTest.kt) | MainViewModel with mocked dependencies |
| [`RateAlertsEngineTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/data/alerts/RateAlertsEngineTest.kt) | Rate-alert engine: baseline seeding, threshold fire + rebase, periodic interval, gates |
| [`PrimaryNavigationTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/ui/navigation/PrimaryNavigationTest.kt) + [`NativeBarSnapshotTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/ui/navigation/NativeBarSnapshotTest.kt) | Option C navigation policy (19) and wire-snapshot mapping (8) |
| [`WidgetLayoutTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/domain/models/WidgetLayoutTest.kt) + [`WidgetTextTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/domain/models/WidgetTextTest.kt) + [`WidgetThemeTest.kt`](shared/src/commonTest/kotlin/dali/hamza/shared/ui/theme/WidgetThemeTest.kt) + [`MarketWidgetPlanTest.kt`](app/src/test/java/dali/hamza/echangecurrencyapp/widgets/MarketWidgetPlanTest.kt) | The market widget's layout rule (24), its money and labels (9), its themes (5) and the Android glue — drawable elements, the date in the app's language, the picker-entry kinds (14) |
| [`WidgetPreviewLayoutsTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/widgets/WidgetPreviewLayoutsTest.kt) | Each provider's `previewImage` (a real render, `drawable-nodpi/widget_preview_*.png`) decodes at its entry's cell aspect; writes a copy each to `widget-shots/` (1) |
| [`WidgetPreviewImagesTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/widgets/WidgetPreviewImagesTest.kt) | Regenerates the six picker previews from the real widgets (binds each kind, draws at its nominal cell, tight corner-rounded PNG) into `widget-shots/preview-*.png` (6) |
| [`WidgetKindsTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/widgets/WidgetKindsTest.kt) | Each widget kind renders on its own instances only: the manifest pairing (receiver → its widget) and a refresh pass over a card, a Quick Convert and a grid placed side by side (2) |
| [`MarketWidgetRenderTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/widgets/MarketWidgetRenderTest.kt) | Draws the real market widget through an `AppWidgetHostView` at 80–400 dp cells — the reference design's six variants and what a launcher can make of a cell: drawn texts == plan, nothing sticks out, no line of text is cut off, Glance composes every combination, a running widget follows the store without a render request, and the config sheet at three sizes; a PNG per case (a screen capture, so rounded corners show) lands in the app's external `widget-shots/` |
| [`NativeNavigationBridgeTest.kt`](shared/src/iosTest/kotlin/dali/hamza/shared/ui/navigation/NativeNavigationBridgeTest.kt) | Bridge lifecycle on Kotlin/Native: attach/detach/dispose, dedupe, no delivery after dispose (7) |
| [`GlassSandboxUITests.swift`](iosApp/ExchangeConvertAppUITests/GlassSandboxUITests.swift) | iOS UI acceptance suite for the native glass bar (simulator 14/14; run with `TEST_RUNNER_GLASS_SHOT_DIR=…` for screenshots) |
| [`UIComposeInstrumentedTest.kt`](app/src/androidTest/java/dali/hamza/echangecurrencyapp/UIComposeInstrumentedTest.kt) | Compose UI tests |
| [`CurrencyRepoTesting.kt`](core/src/androidTest/java/dali/hamza/core/CurrencyRepoTesting.kt) | CurrencyRepository integration tests |
| [`SessionManagerTest.kt`](core/src/androidTest/java/dali/hamza/core/SessionManagerTest.kt) | DataStore session tests |
| [`CurrencyRequestUnitTest.kt`](core/src/test/java/dali/hamza/core/CurrencyRequestUnitTest.kt) | Network request unit tests |
| [`RateRequestUnitTest.kt`](core/src/test/java/dali/hamza/core/RateRequestUnitTest.kt) | Rate request unit tests |

### 8.3 Testing Conventions
- Use `MockWebServer` for network mocking
- Use `Mockito` for Kotlin mocking
- Compose tests use `ComposeTestRule` and `createComposeRule()`

---

## 9. KMP Migration Status & Rules

### 9.1 Migration Context

The project is in an **active, incomplete migration** from Android-only to KMP. See the plans:

- [`plans/kmp-migration-architecture.md`](plans/kmp-migration-architecture.md) — Architecture decisions
- [`plans/kmp-ui-unification-plan.md`](plans/kmp-ui-unification-plan.md) — UI unification strategy
- [`plans/redesign-migration-strategy.md`](plans/redesign-migration-strategy.md) — **Phase 7 redesign strategy** (Sovereign Ledger UI from `ui-design.pen`): design tokens, screen↔logic mapping, 8 phases with the business-logic freeze rules
- [`plans/widgets.md`](plans/widgets.md) — Home-screen widgets plan (market-rate + quick-convert): shared snapshot repository, Android Glance + iOS WidgetKit, Account → Widgets entry
- [`docs/option-c-navigation.md`](docs/option-c-navigation.md) + [`docs/ios-liquid-glass-poc.md`](docs/ios-liquid-glass-poc.md) — **Option C** (selected direction `C — Focused · Complete flows` in `design/ui-design.fig`): shared navigation contract checkpoint, and the native iOS Liquid Glass spike (results, bridge contract, hosting decision, open items). Local execution plan: `plans/option-c-implementation.md`

### 9.2 Migration Rules for AI Agents

1. **New shared code goes in `shared/src/commonMain/`**, NOT in `domain/` or `core/`.
2. **Platform-specific actuals** go in `shared/src/androidMain/` or `shared/src/iosMain/`.
3. **Do not delete legacy modules** (`domain`, `core`, `database`) yet — they're still referenced by `app`.
4. **When implementing a feature for both platforms**, implement in `shared` first, then wire up in `app` (Android) and `iosApp` (iOS).
5. **Database changes**: Update both the Room entities in [`database/`](database/) AND the SQLDelight `.sq` files in [`shared/.../database/`](shared/src/commonMain/sqldelight/dali/hamza/shared/database/).
6. **Networking**: Use Ktor (not Retrofit) for new code. Legacy Retrofit code in `core` will eventually be removed.

### 9.3 Package Naming

| Scope | Package |
|---|---|
| **Android (legacy)** | `dali.hamza.echangecurrencyapp.*` |
| **Core (legacy)** | `dali.hamza.core.*` |
| **Domain (legacy)** | `dali.hamza.domain.*` |
| **Database (legacy)** | `mohamedali.hamza.database.*` |
| **Shared KMP** | `dali.hamza.shared.*` |

---

## 10. Resources

| Resource | Location |
|---|---|
| **Strings** | [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) |
| **Colors** | [`app/src/main/res/values/colors.xml`](app/src/main/res/values/colors.xml) + [`Color.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Color.kt) |
| **Themes (XML)** | [`app/src/main/res/values/themes.xml`](app/src/main/res/values/themes.xml) |
| **Drawables** | [`app/src/main/res/drawable/`](app/src/main/res/drawable/) |
| **Currencies JSON** | [`app/src/main/assets/currencies.json`](app/src/main/assets/currencies.json) |
| **API Token** | Injected via `local.properties` → `R.string.token` |

---

## 11. Common Tasks for AI Agents

### 11.1 Adding a New Screen (Android)

1. Create a new Composable in [`ui/compose/page/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/page/)
2. Create a ViewModel in [`viewmodel/`](app/src/main/java/dali/hamza/echangecurrencyapp/viewmodel/)
3. Register ViewModel in [`CurrencyModule.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/di/CurrencyModule.kt)
4. Add navigation route/destination in [`MainActivity.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/MainActivity.kt)
5. If needed, add bottom nav item in [`NavigationBottom.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/NavigationBottom.kt)

### 11.2 Adding a New API Endpoint

1. **Ktor (new)**: Add to [`shared/.../CurrencyApi.kt`](shared/src/commonMain/kotlin/dali/hamza/shared/data/network/CurrencyApi.kt)
2. **Retrofit (legacy)**: Add to [`core/.../CurrencyApi.kt`](core/src/main/java/dali/hamza/core/datasource/network/CurrencyApi.kt)
3. Create DTO in the corresponding `models/` package
4. Add repository method in both [`CurrencyRepository`](core/src/main/java/dali/hamza/core/repository/CurrencyRepository.kt) (legacy) and [`CurrencyRepositoryImpl`](shared/src/commonMain/kotlin/dali/hamza/shared/data/repository/CurrencyRepositoryImpl.kt) (KMP)

### 11.3 Adding a Database Table

1. **Room (legacy Android)**: Create entity in [`database/.../entities/`](database/src/main/java/mohamedali/hamza/database/entities/), DAO method in [`database/.../dao/`](database/src/main/java/mohamedali/hamza/database/dao/), update [`AppDB.kt`](database/src/main/java/mohamedali/hamza/database/AppDB.kt)
2. **SQLDelight (KMP)**: Add table to [`currencies.sq`](shared/src/commonMain/sqldelight/dali/hamza/shared/database/currencies.sq)

### 11.4 Adding a Compose Component

1. Create file in [`ui/compose/component/`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/component/)
2. Use `@Composable` annotation
3. Follow parameter convention: state in, lambdas out
4. Use Material3 components and project theme colors from [`Color.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/compose/theme/Color.kt)

---

## 12. Naming Conventions

| Element | Convention | Example |
|---|---|---|
| **Files** | PascalCase for classes, snake_case for non-class files | `MainViewModel.kt`, `input_form_compose.kt` |
| **Composables** | PascalCase | `fun HomeScreen(...)` |
| **ViewModels** | `*ViewModel` suffix | `MainViewModel`, `DialogCurrencyViewModel` |
| **Interfaces** | `I` prefix | `IRepository`, `ISessionManager` |
| **DI Modules** | `camelCase` + `Module` suffix | `appModule`, `coreModule` |
| **Resources** | snake_case | `ic_exchange.xml`, `currencies.json` |
| **Sealed Classes** | PascalCase, descriptive | `UIState`, `MyResponse<T>` |

---

## 13. Key Architectural Rules

1. **Domain layer has zero Android dependencies** — pure Kotlin.
2. **Data flows unidirectionally**: UI observes ViewModel → ViewModel calls Repository → Repository calls API/DB.
3. **StateFlow over LiveData** for reactive streams in ViewModels.
4. **Single Activity** architecture — [`MainActivity.kt`](app/src/main/java/dali/hamza/echangecurrencyapp/ui/MainActivity.kt) is the only Activity.
5. **No wildcard imports** in Kotlin files.
6. **API keys/tokens** go in `local.properties`, never committed.

---

## 14. Current Technical Debt / Known Issues

- Typo in root package name: `echangecurrencyapp` (missing `x`)
- Hybrid network layer (both Retrofit and Ktor coexist)
- Hybrid database (Room + SQLDelight coexist)
- The legacy `app/.../ui/compose/page` screens (incl. the `settings.kt`, `historics_convertion.kt` stubs) are unused by the live app — both hosts run the shared shell (§6)
- The KMP migration is incomplete — `domain`, `core`, and `database` modules still referenced but targeted for deprecation
- Android hosts the shared shell (`MainActivity` → `ExchangeCurrencyApp`); the legacy `app/.../ui/compose` screens and the app-local Retrofit stack remain in the tree until the KMP cleanup, and the legacy `strings.xml` server (`api.openexchangerate.com`) is a dead host
- Android `actual`s of the shared storage/driver need a `Context` (`createSessionStorage(context)`, `createDatabaseDriver(context)`) until the shared module is initialized from `ExchangeApplication`
- Rate alerts (local notifications) shipped Oct 2026: free tier capped at 2 alerts, WorkManager job on Android / BGAppRefresh + foreground checks on iOS — see [`plans/rate-alerts.md`](plans/rate-alerts.md) for the design and KMP gotchas
- Server-push rate alerts: Phase 1 backend shipped on `exchange-api` (anon session issuer + authed `/alerts` CRUD + `/alerts/devices` + budgeted evaluator). Phase 2 client wiring (Oct 2026): `PushSessionManager` runs the launch loop (installId → `POST /auth/session` → cached JWT → `POST /alerts/devices` with the FCM token, re-fed on `onNewToken` via `app/push/PushRegistration.kt`). Add-alert dialog has a **delivery toggle** — "On device" (local engine, all modes, default) or "Push" (`AlertSource.SERVER`, tier-gated cadence via `RateAlert.serverIntervalsForTier`: guest 2h-only / login 1h+2h / paid TBD with the tier+auth work); the Rate Alerts screen renders two sections with per-list counters, and an unreachable push service falls back to saving the alert on device (`PUSH_FALLBACK_NOTE`) instead of dead-ending. Phase 3 (Oct 2026): iOS push — `ApnsDispatcher` (pushy, ES256, per-device topic from the registered bundleId) behind `AlertDispatchers` per-platform routing on `exchange-api`; iOS registers via `shared/.../platform/PushRegistrationBridge.kt` + AppDelegate (`aps-environment` entitlement; sandbox ⇄ production tokens never mix — staging runs `APNS_HOST=DEVELOPMENT`): see [`plans/server-push-alerts.md`](plans/server-push-alerts.md). Anonymous-session lifecycle (Nov 2026): backend comments corrected to **one-push-token-one-session** (not device uniqueness), `web/privacy.html` documents the anonymous install-id + cache-reset/new-identity behavior, and the session/alerts/device contract is pinned by tests — `AlertsApiDbTest` (testcontainers Postgres: 12-thread same-token `UNIQUE(token)` race, token-steal, CRUD/cap/duplicate, pause/resume), `AuthSessionRouteTest` (`/auth/session` 200/400/429 + `401` self-healing trigger), `RequireApiTokenGateTest` (hard-gate `404` for missing/invalid Bearer); note the global `TESTCONTAINERS_RYUK_DISABLED=true` override was replaced (Dec 2026, `plans/testing-ci.md` in the submodule) by an explicit local opt-in: run backend container tests with `./gradlew integrationTest -PlocalPodman` on the Podman socket; CI uses normal Ryuk cleanup and fails when Docker is missing — see [`plans/anonymous-session-lifecycle.md`](plans/anonymous-session-lifecycle.md)
- Anonymous-session lifecycle, app side (Nov 2026): `PushSessionManager` minting is single-flight (`Mutex`) with a 60s in-memory failure backoff and a `refreshSession()` force path that keeps the same `installId`/JWT `sub`; `withSession()` runs every server-alert/device call with one 401 → re-mint → retry-once recovery. `CurrencyApi` resolves the Bearer ON DEMAND (`SharedKoin` lazy provider) instead of reading only the cache, and heals `401` plus hard-gate `404` once (legacy `historical` never treats 404 as auth). Android warms the session in `ExchangeApplication` outside the Firebase branch; iOS warms it via `warmAnonymousSession()` after `doInitSharedKoin`, both independent of FCM/APNs. `RateAlertsApi` now checks HTTP status before body parsing (a 401 previously hid behind a deserialization error; device registration ignored non-2xx entirely). Tests: `PushSessionManagerLifecycleTest`, `CurrencyApiSessionTest`, `RateAlertsApiStatusTest` (Ktor MockEngine)
- Shared UI uses only its 54 vendored Material vector icons in `shared/ui/icons/` (Apache-2.0, exact paths/RTL flags from Compose Material icons 1.7.3); `compose.materialIconsExtended` was removed from the shared dependency graph to reduce Kotlin/Native compiler input. Add/verify icons with `script/vendor-shared-icons.py` (pinned sources, see `shared/ui/icons/README.md`); legacy Android icon dependencies remain unchanged; the Ledger component library + bundled Manrope/Inter fonts live in `shared/ui/components/` + `shared/ui/theme/`
- Home-screen widgets (Oct 2026): market widget + Quick Convert on Android — shared `WidgetsRepository`/`WidgetSnapshotStore` in `shared/data/widgets/`; iOS WidgetKit extension pending — see [`plans/widgets.md`](plans/widgets.md)
- **Market widget rebuilt to the reference design (Dec 19 2026, Android — on the Play internal testing track and as release APKs: `app-v0.20.0-stg+92`/`+93` the light-default cut, `+94` the dark default with the widget-kind fix; look `c8e5708`):** the single-market widget is a small converter now, not a raw-rate card. The big number is what `WidgetConfig.amount` of the base buys — "€41.07" for "1,000 CZK" — written as **money** (`shared/.../domain/models/WidgetText.kt`, pure Kotlin: the currency's sign through the `currencySymbol(code, languageTag)` expect/actual, else "41.07 TND"; whole from 100, two decimals from 1, four under). Amount presets 1 · 10 · 100 · 1,000 · 10,000 or a custom value (≤ 10 million); **a config that stores no amount converts 1**, the unit rate it always showed. Elements: converted amount · day change "0.10% ↑" (no sign, the arrow carries it) · **date** ("Dec 17", new `WidgetElement.DATE`) · inverse rate · chart (navy line, fading fill, a halo dot) · low/high in words and in the widget's own amount ("Low €40.85") · quick amounts 100 / 500 / 5,000 / 10,000. Three arrangements from one pure rule (`WidgetLayout.plan`, which also resolves every type size): **Small** stacks and the chart takes what is left; **Wide** puts the chart — or, without one, the quick amounts panel — *beside* the texts, and a cell too short for the pair label drops it and grows the rate to 34 sp (the design's "wide-flat"); **Large** stacks everything under a header with a round refresh disc (a bitmap, not a glyph). Themes: `WidgetTheme` gained `control` and a per-theme `chartFill`; the original light card (Porcelain, `#C0D4FE`) was retired in build 96 in favour of the app palettes. **New widgets start from the dark look (Graphite)** — the user asked for dark by default and a theme that can be changed at any time: the sheet's Theme row re-themes a placed widget live (the app palettes + Light, build 96); a config that stores no theme reads as Graphite (`theme: String? = null`). The pair reads "CZK to EUR" and Low / High / the date come in the app's language — the widget resolves its strings for `currentLanguageTag()` itself (`widgetStrings`), because the per-app override sits below the system configuration on Android 12 and younger. The config sheet, before add: Amount · Elements · Chart range · **Preview size** (as placed · 2×2 · 2×3 · 4×1 · 4×2 · 4×3 · 4×4) · the preview at that cell's real size (a branch-for-branch Compose mirror of the Glance layouts over the same plan, labels and renderers) · "Not shown at this size" / "Waiting for its data" · theme swatches. Corners use the platform's own dimen (`cornerRadius(android.R.dimen.system_app_widget_background_radius)`, the inner one for the panel) so the card meets the launcher's mask; rounding is an outline clip that only hardware rendering shows — capture the screen, not `view.draw`. **Bite found on the way:** the first real render cut the day change's arrow to a sliver in a dense 4×2 — `%` was billed as a plain letter and the texts column had 114 dp. Widths are now billed from measured Roboto advances (`estimateTextWidthDp`: digit 0.60 em, `%` 0.75), the rule stacks the chip instead of sharing a line it does not fit, so the arrow — the last wrap-content child, the one a tight width cuts — stays whole. Tests: `WidgetTextTest`, `WidgetLayoutTest`, `WidgetThemeTest` (shared), `MarketWidgetPlanTest` (app JVM), and the render suite `MarketWidgetRenderTest` (the design's six variants + what a launcher can make of the cell + the sheet at three sizes: drawn == plan, nothing sticks out, **no line of text is cut off**). Verified before the tag on the exact release tree: shared 205 + app 14 JVM tests, both iOS targets compiling, and the render suite 16/16 on the emulator; the six design variants as the launcher draws them sit in `design/widget-renders/` (git-ignored; `SIDE-BY-SIDE.png` puts them next to the design). Open: the sheet's own chrome is English-only; a new app language reaches widgets on their next refresh (≤ 30 min); iOS still shows the October look. Details and gotchas: [`plans/widgets.md`](plans/widgets.md)
- **Market widget by size + the in-app designer (Dec 19 2026, build 95):** the user could not reach size or theme when adding a widget — Account → Widgets → Add only asked for a market and pinned it (the launcher then placed it with defaults), and the launcher's own list had a single resizable entry. Now the market widget is **three picker entries** — Market · Small (2×2), Medium (4×2), Large (4×4), `resizeMode=none`, each with its own static dark preview (`market_widget_*_preview.xml` + the `widget_preview_*` drawables) and description — all drawn by `MarketRateCardWidget`; `WidgetSizeOption` maps size → receiver / nominal cell / arrangement, and `WidgetKinds` lists all six receivers. **Account → Widgets → Add → "Market" opens the designer** (`WidgetsHostBridge.designMarketWidget` → the config sheet with `EXTRA_DESIGN`, nothing placed): **Size and Theme first** (the size picks the entry the launcher is asked to pin; a picker entry's sheet shows its own size fixed and the others disabled), live preview, then amount / elements / range, then "Add to home screen". The design travels with the pin: `WidgetSnapshotStore.savePendingConfig` / `takePendingConfig` (a `WidgetConfig`, 10‑min TTL; expect + Android file + iOS UserDefaults actuals) — the widget's self‑configuration adopts it on launchers that skip the sheet, and the sheet prefills from it when the launcher does open it (both stashes are consumed there). A widget placed with no design takes `WidgetLayout.defaultElementsFor(sizeClass)`: small = pair + amount + day change, medium adds chart + low/high, large everything. Also in 95: **prices keep their cents** — `formatWidgetPrice` (≥ 1: two decimals, "€937.50"; under one unit four, "€0.0411"; whole‑from‑100 `formatWidgetMoney` only for the narrow quick panel), and the day change's **arrows are drawn** (`widget_arrow_up/down` + `ColorFilter.tint`, sized by `plan.arrowDp`) — the `↑` glyph depends on the phone's font. Tests: `WidgetPreviewLayoutsTest` (inflates the previews), the render suite's `theConfigSheetShowsSizeAndThemeFirstForEveryEntry` + `theDesignerOffersTheSizesAndTheThemeBeforeAnythingIsPlaced`, `WidgetLayoutTest.defaultsGrowWithTheCell`.
- **Widget themes = the app palettes, resizable, honest previews (Dec 19 2026, build 96):** the user disliked Porcelain and asked to "use themes we have", to resize a placed widget, to fill the Small cell, and to fix the picker previews. **Themes:** `WidgetTheme` now derives its picks from the app's own `LedgerPalette` tokens — Dinarly (Sovereign dark), Summer, Orchid, Forest, plus Light (Sovereign light); Graphite stays the default. Porcelain / Mint / Ink are retired; `fromStored` migrates them (porcelain→Light, mint→Forest, ink→Dinarly) so placed widgets keep a sensible look. The sheet's Theme row is a wrapping `FlowRow` of the six. **Resizable:** the three market providers are `resizeMode="horizontal|vertical"`; `SizeMode.Exact` already re-plans on the new cell, and `BaseMarketRateReceiver.onAppWidgetOptionsChanged` grows an *untouched* default element selection to the larger size class's defaults (`growDefaultElementsWithTheCell`) so a Small dragged to Medium / Large reads like them — a customised selection is left alone. **Gotcha:** `onAppWidgetOptionsChanged` fires on *placement* too (and `AppWidgetManager.updateAppWidgetOptions` delivers it), so growth is gated on a genuine resize: `ResizeMemory` (SharedPreferences) remembers the last reported size class per instance and only grows when the new class is larger than the remembered one and the selection still equals the remembered class's defaults. Never call the receiver's `onAppWidgetOptionsChanged` directly in a test — Glance's `goAsync` has no `PendingResult` outside a broadcast and NPEs; drive it with `updateAppWidgetOptions`. A placed widget's sheet previews its **actual** launcher cell and highlights its current size (resize happens on the home screen, not in the sheet); a host that reports no options yet falls back to the entry's nominal size. **Small fills its cell:** without a chart the Small column is `verticalAlignment = CenterVertically` (was top-aligned, leaving a dead strip at the bottom); the Compose preview mirrors it. **Previews are real renders:** `WidgetPreviewImagesTest` binds each of the six kinds, draws it at its nominal cell and writes a tight, corner-rounded PNG; those live in `res/drawable-nodpi/widget_preview_*.png` and are the providers' `previewImage` (the old `previewLayout` XML previews are deleted). `WidgetPreviewLayoutsTest` now checks each `previewImage` decodes at its cell's aspect. Regenerate with the images test, pull `widget-shots/preview-*.png`, copy into `drawable-nodpi/`. Tests added: `resizingAnUntouchedSmallWidgetToLargeGrowsItsElements`, `resizingKeepsASelectionTheUserCustomised`.
- **Convert: calculations, sorted + searchable picker (Dec 20 2026, build 97):** the user asked the converter to accept sums ("100 + 200 + 50"), complained the currency picker was unsorted (CZK at the end) and its search broken. **Amount:** `shared/.../common/AmountExpression.kt` (pure recursive-descent over `+ - * / ( )`, decimals with `.` or `,`; anything else → null so Convert stays disabled) is now what `SharedViewModel.convert` / `recomputeNow` run on; the amount fields use `KeyboardType.Text` (Decimal has no `+`). **Build 98 follow-up:** the user found the "= <sum>" hint an unneeded extra line and the typed spaces around operators unwanted — the hint is removed and `onAmountChange` strips whitespace so a calculation reads compact ("100+200+50"); the sum still drives the conversion. **Picker order:** `currencies.sq selectCurrencies` gained `ORDER BY name` — `INSERT OR REPLACE` re-inserts renamed rows last, so after a name sync the un-ordered select shuffled the list (CZK last); `CurrencyPickerFilter.sorted` also sorts in the sheet so any list source is alphabetical. **Picker search/UX:** the sheet's inline filter moved to pure `CurrencyPickerFilter` (`filter/sortable/matches`, commonTest-pinned): matches code OR display name, case-insensitive and folded for spaces/dots/accents ("u s d", "ëuro"); a search icon + Clear action and a translated no-match state (`rates_no_match_*`) replace the silent empty list. Verified on the emulator: post-sync list ends at ZWL (not CZK), "czk"/"euro" both hit, and "100+200" shows "= 300.00" and converts 300. Tests: `AmountExpressionTest`, `CurrencyPickerFilterTest`.
- **0.21.0 production (Dec 21 2026, no staging round):** cut straight to prod on both platforms — `app-v0.21.0+99` (Android: release variant on the production backend, versionCode 99, Play highest became 99; APK `Dinarly-0.21.0-build-99.apk` on the GitHub release, no `-staging` in name or versionName) and `ios-v0.21.0+108` (iOS TestFlight build 108 via the `ios-testflight` GitHub workflow — which is what ships iOS; ASC held up to 106 before it). Scope: the widget overhaul (Android) + the Convert round (shared). Note: `ios-v0.20.0-stg+107` was tagged and then cancelled before shipping — ASC may still hold 107, so iOS builds continue from 108 (Android from 100) until the next store check. Reminder: the iOS home-screen widget still shows the October look; the widget rebuilds are Android-only.
- **0.21.0 production (Dec 21 2026, cut straight to prod, no staging):** `app-v0.21.0+99` (Android: release variant on the production backend — versionName plain `0.21.0`, app label plain `Dinarly`, versionCode 99; Play highest became 99; APK `Dinarly-0.21.0-build-99.apk` on the GitHub release) and `ios-v0.21.0+108` (iOS TestFlight build 108 via the `ios-testflight` GitHub workflow — the active iOS pipeline; ASC held up to 106 before it). Scope: the widget overhaul (Android) + the Convert round (shared, so on iOS too). Note: `ios-v0.20.0-stg+107` was tagged and then cancelled before shipping — ASC may still hold 107, so iOS continues from 108 and Android from 100 until the next store check. The file flips to the Android sequence (100+) at the next Android tag, then iOS needs 109+. Reminder: the iOS home-screen widget still shows the October look; the widget rebuilds are Android-only.
- **0.21.0 production (Dec 21 2026, no staging round):** cut straight to prod on both platforms — `app-v0.21.0+99` (Android: release variant on the production backend, versionCode 99; Play highest became 99; APK `Dinarly-0.21.0-build-99.apk` on the GitHub release, no `-staging` in name or versionName) and `ios-v0.21.0+108` (iOS TestFlight build 108 via the `ios-testflight` GitHub workflow, upload confirmed `"uploaded":true`; ASC held up to 106 before it). Scope: the widget overhaul (Android) + the Convert round (shared). Note: `ios-v0.20.0-stg+107` was tagged and then cancelled before shipping — ASC may still hold 107, so iOS builds continue from 108 (Android from 100) until the next store check. Reminder: the iOS home-screen widget still shows the October look; the widget rebuilds are Android-only.
- **Version policy (user, Dec 23 2026):** fix releases keep the CURRENT marketing version — **0.21.4 until the user provides the next version** — and only increment the build number: Android = Play's highest +1..3 (`script/check-play-version.py`), iOS = above ASC's highest (so tags read `app-v0.21.4+102`, `ios-v0.21.4+113`, …). This overrides the "bump MARKETING_VERSION per tag" rule in the iOS release memory above; only bump the marketing version when the user names one. Release notes for the consoles live per release in `docs/release-notes/<version>.md` (7 languages; Play blocks ≤500 bytes — verified there).
- **0.21.1 production (Dec 22 2026, straight to prod on both platforms):** the Convert screen now remembers its last From/To pair, typed amount (including calculations) and metal unit across an app restart — persisted per platform (`SharedPreferences` / `NSUserDefaults`; new `ISessionStorage` converter methods with defaults, implemented in both storages) and restored at `SharedViewModel.load()` before the defaults run. Unknown codes and self-pairs fall back to USD/EUR; a metal From takes its stored unit or the per-metal default; clearing the amount forgets the stored one. `SharedViewModel` gained an optional `storage` constructor param (tests constructing it with only a repository are unchanged; Koin passes `get()`). Verified: JVM 224/0 (new `SharedViewModelRestoreTest`) and on-device (GBP→USD with `100+200` survived a force-stop + relaunch). Shipped as `app-v0.21.1+100` (Play highest 100) and `ios-v0.21.1+109` (TestFlight upload confirmed). Next sequences: Android 101+, iOS 110+. Follow-up build **ios-v0.21.4+113** (same version, per the version policy): the TestFlight feedback ("1 TND", no chart) had a deeper root cause — the placed-pair detection mismatch (extension writes the list as DATA, Kotlin reader used `stringForKey` → nil) meant the app never fetched the placed pairs' rate or series; fixed both ways, the app exports market pairs + API context (host + session token) before fetching so the extension's fallback fetch runs against production with the app's session (staging `/latest` 404s tokenless since the Dec 17 gate), and the Swift app refreshes widget data on cold start + foreground (`RateAlertsBackground.refreshWidgets` → the `refreshWidgetData` bridge) with a WidgetKit reload over the fresh store.
- **0.21.2 production (Dec 22 2026, straight to prod on both platforms):** the Convert amount field gets a **+ − × ÷ operator row** and the numeric keypad is back — the `KeyboardType.Text` workaround (needed because no numeric keyboard offers `+`) is reverted to `Decimal`, and taps insert operators through `SharedViewModel.appendOperator` (replaces a trailing operator instead of stacking, leading minus only, after `(` only a minus; the row is the shared `AmountOperatorRow`). Verified: JVM 229/0 (`SharedViewModelAppendOperatorTest`) and on-device (numeric pad renders; chip taps append; the expression evaluates). Shipped as `app-v0.21.2+101` (Play highest 101) and `ios-v0.21.2+110` (TestFlight upload confirmed). Next sequences: Android 102+, iOS 111+. Release gotcha: the first `app-v0.21.2+101` push pointed at the feature commit *without* the version bump — a chained command kept going after `app-version.py` validation failed (`;` separators) — CI failed validation, the tag was deleted remotely and moved to the bumped commit; validate the tag first and tag in a separate step.
- **iOS market widget rebuilt (Dec 23 2026, ios-v0.21.3+111):** the WidgetKit extension's market widget now matches the Android 0.21.x reference — a small converter with the converted amount headline, day-change arrow (drawn, not a glyph), sparkline with halo dot, range low/high, quick-amounts panel, inverse rate and date. **The shared layout rule is ported to Swift line-for-line** (`iosApp/ExchangeWidgets/WidgetLayout.swift` — the Kotlin `WidgetLayout.kt` stays the source of truth; change both together), with `WidgetText.swift` (formatting + labels + `DateUtils.dayLabel`), `WidgetTheme.swift` (the six app-palette themes incl. the porcelain/mint/ink migrations) and `SparklineView.swift` (the Android renderer's geometry as SwiftUI views: 1.75 stroke, halo ≤9dp/≤20% share, core 45%, gradient fill fading down, flat series centered). **Deliberately pure Swift — no Kotlin framework in the extension** (a separate process with a tiny refresh budget; the App Group store already carries the data). The widget setup (AppIntent) now picks pair + **theme + amount preset + chart range**; three resizable families (`systemSmall/Medium/Large` — default elements grow with the size, `WidgetLayout.defaultElementsFor`); the Large size carries an **interactive refresh disc** (`RefreshMarketIntent` fetches the pair's latest rate, writes the App Group snapshot and reloads the timeline). Data: the App Group store's `widgets.snapshots/series/configs.json` (the series key existed but the old widget never read it) + the direct `/latest` fallback. The Grid and Quick Convert widgets keep the October look (follow-up). No new entitlements — the App Group was already set up. Verified: the extension builds for the simulator (`xcodebuild -target ExchangeWidgets`); visual check on TestFlight.
- **iOS widget data-path fix (Dec 23 2026, ios-v0.21.4+112):** first TestFlight feedback on the rebuild — the pair showed "1 TND" instead of ~3.32 and there was no chart. Two data-side causes: (1) when neither the App Group store nor the direct fetch answered, the widget drew a **fake sample (rate = 1)** instead of a placeholder — removed, it now shows an honest "…" / "Add from app"; (2) nothing on iOS ever exported **series** (the Android worker does it; `refreshSeriesFor` had no callers) and the widget pair was only covered if it happened to sit in the default grid. Now `WidgetsRepository.refreshSnapshots()` fetches the **placed pairs** too (`placedPairsProvider` → `createWidgetsHostBridge().activeWidgetPairs()` — detection-by-render; Android's default returns empty, so no behaviour change there), through the new `wantedWidgetPairs` helper (dedup + gold follow), with series for placed pairs at ONE_MONTH; `IosWidgetsHostBridge.refreshAll` actually fetches now (launches `refreshSnapshots` before relaying the WidgetKit reload) and exports the API host + session token into the App Group so the extension's fallback fetch runs against the production backend with the app's session (the staging host stays the tokenless last resort); the Swift app refreshes widget data on cold start and foreground (`RateAlertsBackground.refreshWidgets` → the new Swift-callable `refreshWidgetData` bridge) and reloads the timelines over the fresh store; the widget setup gains **Chart** and **Min/Max** show/hide. Verified: JVM 231/0 (`wantedWidgetPairs` dedup + gold-follow tests) and the full iOS app build for the simulator (`ARCHS=arm64 CODE_SIGNING_ALLOWED=NO`).
- **Android release assets (Dec 19 2026):** a tag's GitHub release carries an **installable APK** — `Dinarly-<version>[-staging]-build-<n>.apk`, built in the same Gradle invocation as the AAB (`bundleStaging assembleStaging`) — and no longer the AAB: an AAB is a store container Android cannot install, so the public release asset had been a dead download from a phone. The Play internal-testing upload is unchanged. The APK is signed with the upload key: over a Play-delivered install it may be rejected (uninstall first). Details: [`docs/play-release.md`](docs/play-release.md)
- **Widget kinds got mixed up after an app update (Dec 19 2026 — found on build 93, fixed in 94):** a Quick Convert widget turned into the markets grid once the app was opened. Cause, two layers: Glance answers `getGlanceIds(WidgetClass)` from a **persisted "receiver → widget class name" map** (its `appManagerDataStore`, rebuilt only when the set of receivers changes), and in release builds those names are **R8's** — different after an update — so a stale entry can point one widget at another widget's instances; the refresh pass that runs on app start then drew the grid onto the Quick Convert instance, and the running Glance session kept it. Fix: `-keepnames class * extends androidx.glance.appwidget.GlanceAppWidget` (the names are persisted state) and our own refresh no longer asks Glance — `WidgetKinds` pairs each manifest receiver with its own widget (`receiver.getDeclaredConstructor().newInstance().glanceAppWidget`) and uses `AppWidgetManager.getAppWidgetIds(receiver)`; pinned by `WidgetKindsTest`. Never call `getGlanceIds(widget.javaClass)` for routing. Installing the fixed build repairs a device: the update restarts the process (the stuck session goes) and each receiver's `onUpdate` rewrites its entry with the now-stable name.
- AppFunctions (Oct 2026): the app exposes 8 on-device MCP tools (convert, currencies, rates, history, alerts CRUD, `openAppScreen` → PendingIntent deep-link) via `androidx.appfunctions:1.0.0-alpha13`; KSP generates `CurrencyAppFunctionService` + schema assets, agents reach the shared repository through Koin. Android 16+ only; Gemini integration is EAP/private preview — see [`plans/appfunctions.md`](plans/appfunctions.md)
- App Intents, iOS side (Oct 2026): 6 Siri/Shortcuts intents (convert, rate, history, alerts CRUD, `OpenAppScreenIntent` deep-link) + `CurrencyEntity` query over the shared catalog + `AppShortcutsProvider`, all `@available(iOS 16.0,*)` (target still 15.0), backed by the shared `AppIntentsBridge` (envelope DTOs, no thrown exceptions across the bridge) — see [`plans/appintents-ios.md`](plans/appintents-ios.md). NOTE: Compose 1.12.2 dropped iosX64 → the `iosX64()` target was removed from `shared/build.gradle.kts` (Apple Silicon simulators only)
- App localization (Oct 2026): **de, ar (RTL), it, es, pt-BR, pt-PT** via Compose Multiplatform Resources (`shared/.../composeResources/values-*/strings.xml`, ~330 keys; currency names stay English by design). Android: widget labels in `app/src/main/res/values-*/strings.xml` + `locales_config.xml` per-app language (Android 13+). iOS: `Localizable.xcstrings` string catalogs in both targets (App Intents + widget labels; interpolated result dialogs still English — extract via Xcode catalog editor when needed). Gotchas: enum-embedded labels became `@Composable label()` extensions, `stringResource` inside `LaunchedEffect` coroutines must use the suspend `getString`, and selection state that held display strings (feedback category, contact topic) moved to indexes. Account → Language row opens the **system per-app language panel** (`platform/Language.kt` expect/actual: `ACTION_APP_LOCALE_SETTINGS` on Android 13+, app Settings pane on iOS). Currency display names localize via the backend: `SharedViewModel.load()` fire-and-forget calls `IRepository.syncCurrencyNames(currentLanguageTag())` → `GET /currencies?type=all&lang=…` → upserts names into SQLDelight (supported-set only, never grows the catalog) → reloads. **NoClassDefFoundError (jdom2 `SAXEngine` in JetifyTransform, `universalchardet` in mergeDebugResources) = stale daemon/worker processes, NOT the JDK** — after toolchain bumps (Gradle/Kotlin/AGP), long-lived WorkerDaemons serve transforms with outdated classpaths; `./gradlew --stop` (kills daemons + workers) is the fix. Verified: full `assembleDebug` passes on a fresh Temurin-25 daemon with the criteria file removed; the daemon criteria (`gradle/gradle-daemon-jvm.properties`, Java 21) only constrain NEW daemons
- Native iOS Liquid Glass spike (Nov 2026, Option C Phase 1): a **real** SwiftUI `glassEffect` capsule runs over the single Compose content controller in a DEBUG sandbox (`-DinarlyGlassSandbox`; `ContentView` forks only under `#if DEBUG`, the sandbox host file is `#if DEBUG` too). Decision: SwiftUI overlay on the one controller; shared `NavController` stays authoritative via `NativeNavigationBridge` (native taps are requests). Findings that will bite Phase 2: the capsule must be the only glass layer (a tinted glass lens renders opaque — use a translucent tint fill); force the in-app `colorScheme` on the bar subtree, never `preferredColorScheme` (it would change what Compose's System mode reads); a Dynamic Type clamp must wrap `@ScaledMetric`; Compose `WindowInsets.ime` is populated on iOS so keyboard suppression needs no native tracking; CLI simulator builds need `ARCHS=arm64`. Also 14/14 on a physical iPhone 12 mini (iOS 27.2.1) and 14/14 on an iOS 18.5 simulator (the pre-26 material fallback; the suite asserts the renderer policy per OS) — device UI automation needs Settings → Privacy & Security → Developer Settings → **Enable UI Automation** on, or the runner dies with "Timed out while enabling automation mode". A local Release `xcodebuild archive` builds and the archived app runs on the phone (the first attempt failed because the bar model referenced the DEBUG-only sandbox host — keep `NativeChrome` free of `GlassSandbox*` references; only a Release build notices). The sandbox opt-in is remembered after one `-DinarlyGlassSandbox` launch (`… NO` clears it). Open: runtimes below 18.5, performance measurement, Xcode Cloud's own SDK image; the real Reduce Transparency setting cannot be enabled headlessly on a simulator. `ledgerNavClearance()` accepts a `LocalNativeNavClearance` override (default `null` = unchanged). **Fixed in the shell cutover:** the production `LockScreen` used to be a background-only `Box` (no touch barrier, nothing hidden from accessibility); it now consumes every touch and the covered app leaves accessibility while locked. Full details of the spike: [`docs/ios-liquid-glass-poc.md`](docs/ios-liquid-glass-poc.md)
- Option C core screens (Dec 2026, plan Phases 2–3 on `feat/option-c-redesign`): the shared shell was cut over to the four roots (§6) and Home / Rates / Convert / Account follow the `C — Focused · Complete flows` design. **Frozen throughout:** conversion arithmetic and the single record-on-Convert trigger (`SharedViewModel.convert`), preference keys, the legacy 3-market cap and alert limits. Home is discovery only (headline → spotlight → watchlist rows → Gold → other-metals strip → converter shortcut → recent activity; the inline Quick Exchange card is gone, and its Execute used to record); Rates is a new read-only screen (`RatesViewModel`, explicit base, never writes storage; a row opens the pair's history); Convert is the focused calculator (the rates grid moved to Rates, the 30-day chart to History, the focused `full-converter` route stays); Account is regrouped (markets & alerts · appearance · device · privacy & security) with pill selectors and 2×2 palette previews painted in each palette's real tokens, and History is reachable from Home, Rates rows and Account. The `sovereign` ("Dinarly") palette now carries Option C's slate/mint tokens — IDs stable, other palettes untouched, the legacy info-blue resolves to the mint accent in that palette. Follow-ups: the native iOS bar cutover into production (the sandbox already runs these screens under it), an Inter Bold resource for Inter-led headings, Phase 4 favourites, Phase 5 alert policy, Phase 6 remaining surfaces, and the Android device matrix for the new shell.
- **Kotlin/Native Release link pitfall (Dec 2026):** a *nested* `FlowRow` with weighted children — the palette grid inside the Account card, which already sits in a `FlowRow` — made `:shared:linkReleaseFrameworkIosArm64` take **2 h 15 m instead of 8 m 30 s** for identical IR and binary size and with no GC pressure (52 s of pauses in 2.5 h): an optimizer pathology, not code growth. Bisected by timing the link on detached worktrees; the fix is a plain `Column`/`Row` 2×2 grid in `AccountScreen.kt` (8 m 37 s on the final code). If a Release link suddenly takes hours: Release has no native caches here, so every run is a full, honestly comparable compile — time the link on a worktree of the last known-good commit, then bisect commits; fast/slow results cost 9 min / 2.5 h, so test the most suspicious half first. A Mac sleeping mid-build leaves the Gradle client waiting forever with idle daemons — kill it and rerun.
- **Gold "unavailable" incident (Dec 3 2026):** gold vanished on staging while silver and platinum still answered. `GET /latest?base=XAU&symbol=USD` returned an empty rate map: gold-api.com rate-limited the backend's nine-way parallel burst (23 of 27 calls were 429 in a replay), the lost legs were dropped silently, and the hourly metal cache treated the remaining rows as complete — without the USD anchor every derived gold price was gone for the rest of the hour. The app behaved correctly ("Gold price unavailable right now", never an invented price). Fix in the `exchange-api` submodule (sequential paced fetch with the USD anchor first, 429 retry, anchor-aware cache; 13 new tests), **released to staging as `v0.5.48-stg`** (CI builds the image and pins the staging service) and verified end to end: gold→USD 3755.90 with the derived MAD/TND prices back, and the Gold section rendering karat prices in the app on the iPhone. The fix reaches `main` through `liodali/OpenExchangeRate#5` (`main` is branch-protected). **Staging deploy pitfall found on the way:** `deploy/staging.sh` applies the repo's `openship.json`, which still pinned `0.5.38-stg` while CI had moved staging to `0.5.47-stg` — running it manually rolled staging back seven versions. The file now tracks the released image; after a CI release, never run the script unless `openship.json` matches the image CI pinned. This parent's gitlink points at the release commit; the local submodule checkout still carries the same fix as a local commit plus unrelated uncommitted provider-metrics work, so sync it with a stash before pulling. Recipe for this class of issue: mint a session (`POST /auth/session`), query `/latest` per metal, then `openship --context kahuna service logs api -p proj_xEjSrXHMwXz9nZAK --tail 4000 | grep 'batch insert: XAU ->'` to see which legs each hourly batch actually stored.

- **Backend fiat provider policy (Dec 6 2026):** `exchange-api` separates hourly latest (Beacon → optional Open Exchange Rates → daily references/fallbacks) from daily/history (Frankfurter v2 first; `FRANKFURTER_API_VERSION=v1` retains rollback with separate caches). Beacon's **5,000/month** allowance covers at most **372 shared latest calls/month** in the **08:00–20:00 Europe/Berlin** window; overnight uses daily `/historical` snapshots. OXR adds 1,000/month hourly backup calls and checks real account usage (existing `openexchangerateskey` or `OPENEXCHANGERATES_APP_ID` secret; the adapter decodes the Base64 App ID stored in OpenBao). ExchangeRate-API's 1,500/month free data is daily, cached to its next publication. Actual paid attempts stop at 90% of configured limits, with additional usable latest reserves protected from historical filling (Beacon 500 / OXR 400). Stale cached hourly rates cannot hide a working hourly backup. Org scraping/relay is absent from production dispatch (metals latest: gold-api.com; history: existing Yahoo futures reference feed, then currencyapi). Persist `PROVIDER_STATE_DIR` on a volume for the single API process; independent replicas/hosts sharing keys need shared accounting. History keeps the PostgreSQL date cache and background fiat warming cannot spend keyed quota. Configuration, provider evidence and reversible v2 rollout: [`exchange-api/deploy/README.md`](exchange-api/deploy/README.md). **Initial staging cutover was `v0.5.49-stg`** (backend `e2d5dc7`, CI run `47675002265`, OpenShip deployment `dep_CYba8QAWGf72fiTQ`): authenticated latest EUR→USD/TND/MAD/DZD, shared-base crosses, amount scaling, 7-day EUR→TND history, gold/silver quotes, decoded App ID and the named provider-state volume were verified. Keep the manifests aligned with the latest staging release before manual deploys; see the memory update below for the current pin.


- **Staging backend memory (Dec 12 2026):** deployed `v0.5.51-stg` (`55b50a4`, CI `48968450075`, OpenShip `dep_9issMM1Tud7vmyl2`) after memory reached ~924 MB in its 1 GiB / one-vCPU container. Serial GC had committed ~685 MiB of heap with ~189 MiB used. Staging now uses `-Xms64m -Xmx384m -XX:+UseG1GC -XX:G1PeriodicGCInterval=60000 -XX:+G1PeriodicGCInvokesConcurrent`. Frankfurter range requests filter to required quotes/base pivot, parse rows without a full JSON DOM, and retain at most 20,000 rate values / eight ranges with expiry. A 30-day USD/TND source payload dropped 359,813 → 3,776 bytes. The load test also exposed shared `SimpleDateFormat` corruption; thread-local formatters preserved all 8,000 parallel roundtrips (previously 2,166 failed). Full tests passed under a 384 MiB heap (133 passed / 10 skipped). Live latest, scaling, metals, concurrent 30-day and 365-day history checks passed with full coverage. At ~145 seconds after deployment, OpenShip reported ~231 MB (~75% below baseline), process RSS ~241 MiB, heap 29.5 MiB used / 64 MiB committed / 384 MiB max, with a periodic G1 collection observed. This is a short post-warmup measurement; continue watching the day-scale trend. The current staging pin is recorded in the history update below. Details/rollback: [`exchange-api/deploy/README.md`](exchange-api/deploy/README.md).

---

*Last updated: 2026-12-19. Update this file when significant architectural changes are made.*

- **Bounded history pipeline (Dec 12 2026):** current staging release `v0.5.54-stg` (backend `7088927`, CI `48974057317`, OpenShip `dep__XDa9Qdzl6sda6yl`). `/historic` assembles cached rows in one pass, projects only time/rate through typed Ktorm column access (projected columns have aliases), preserves exact daily buckets and fetches only missing windows of at most 366 days. Provider fallbacks fill only contiguous uncovered dates: a five-year TND source had two holes, previously causing whole-year daily-keyed refills. Identical in-progress pair/range requests share work; two distinct loads run concurrently, at most 32 distinct active/queued keys. Deadlines are 25 seconds per pair / 30 seconds for multi-symbol assembly; overload returns 503 + Retry-After, timeout 504. Validate 1–2,000 days and at most 20,000 date/symbol points before DB access (400); five-year ALL stays supported. No schema or persisted-format migration. Full checks under a 384 MiB heap: 146 passed / 11 skipped (Docker/config-dependent tests). Live five-year EUR/TND returned all 1,826 dates in 4.862 seconds while filling missing data, then 0.161 seconds cached; eight concurrent repeats took 0.155–0.361 seconds with complete coverage. Latest crosses/scaling, 30/365-day fiat, gold/silver latest, gold/EUR historical market dates and oversized-request rejection passed. Post-workload cgroup peak was ~284 MiB, RSS ~274 MiB, heap 39 MiB used / 93 MiB committed at 86 seconds uptime; this is a short test, not a long-term leak assessment. The staging API manifests pin `0.5.54-stg`; JVM profile and provider-state volume remain in place. Rollback by redeploying a previous compatible image; retain the provider-state volume.

- **Shared hourly rates cache (Dec 17 2026):** ONE policy now covers Home, Rates, History and the manual refresh. `RatesSnapshotStore` (`shared/data/rates/`) keeps a snapshot PER BASE in SQLDelight (`CurrencyRate.expiresAt`, migration `3.sqm` v3→v4; pre-migration rows carry 0 = expired, so each stored base refreshes exactly once), shares one in-flight fetch per base (the fetch runs in the store's own scope: a screen switching bases mid-load stops waiting, it never cancels the fetch others are waiting for), and never gives a stale snapshot a new hour — `CurrencyApi.getLiveRatesSnapshot` reads the backend's `X-Rates-Max-Age` (remaining source freshness) and the expiry is `min(tier interval, source freshness)`. A failed refresh serves the expired snapshot flagged `ExchangeRate.stale` instead of blanking the screen. `refreshExchangeRates()` bypasses nothing any more: a manual refresh is the same lookup, and `deleteAllRates()` is gone. Rates publishes prices as soon as they arrive and merges day changes afterwards (a superseded load's deltas are dropped by a per-load generation). Still on `CurrencyApi` directly and unchanged: pair quotes (`getLiveRateForPair`, metals), widgets, the alert engine; iOS App Intents now reads other bases through the shared cache too. Tests: `RatesSnapshotStoreTest` (13), `CurrencyApiFreshnessTest`, `RatesViewModelTest`; 157 JVM + 164 iOS-simulator tests green. `:shared:testDebugUnitTest` did not even compile on the JVM before this — the `FavouritesRepositoryTest` fake's properties generated the same signatures as their `getX()` overrides (5 clashes Kotlin/Native never sees).
- **Rates freshness, flag health and provider credentials in `exchange-api` (Dec 17 2026; RELEASED as `v0.5.58`):** pure-fiat `/latest` carries `X-Rates-Max-Age` (seconds) = exactly the Valkey latest-entry TTL (`min(cap, absolute source expiry − now)`; a hit reports what is LEFT and never renews it; degraded → 5 min). **Production GrowthBook rejected the committed SDK key** (`deploy/ansible/group_vars/all/main.yml` → `400 Invalid API Key`, `x-unrecoverable: 1`), so every flag — `require-api-token` included, whose gate was therefore OFF (`/latest` answered tokenless) — ran on its env default, and the SDK does not retry after a failed start. **Resolved the same day:** the valid key was OpenBao's `GROWTHBOOK_SDK_KEY` (now also in `main.yml`; `deploy/verify-flags.sh` → `200`). With it the production environment says `REQUIRE_API_TOKEN=true` and both Valkey flags `true`. **The token gate is ON in production since Dec 17 21:44 UTC** — flipped remotely, applied by the SDK's poll with no restart (tokenless data calls → 404; current app builds mint anonymous sessions, pre-0.14 builds do not). The canonical `require-api-token` flag is defined in neither environment (WARN at start); only the legacy alias exists. `FeatureFlags` now logs an unavailable remote as an ERROR and warns per undefined flag; `deploy/verify-flags.sh` checks key + flags from the controller (exit 1 rejected, 3 undefined). Frankfurter `latest` honours the upstream's own `Cache-Control` (`max-age − Age`; v2 counts down to UTC midnight; cap 24 h; no header → the old 1 h) instead of polling a daily reference hourly. The exchange role now delivers `openexchangerateskey` → `OPENEXCHANGERATES_APP_ID` and `exchangeRateKEYAPI` from OpenBao into `db/.env` (both were in OpenBao; nothing forwarded them). **The prod Valkey env fallbacks are `true` (decision, Dec 17):** `app.env.j2` renders `VALKEY_HISTORY_CACHE_ENABLED=true` and `VALKEY_LATEST_CACHE_ENABLED=true`, so serving no longer depends on GrowthBook answering; an explicit remote `false` overrides once GrowthBook is reachable and `VALKEY_CACHE_DISABLED=true` is the emergency switch. Staging/local manifests keep `false`. NOTE `deploy/ansible/` is git-ignored (local-only tooling): these role edits live on the controller machine, not in a commit.
- **Backend release `v0.5.58` (Dec 17 2026):** PR `liodali/OpenExchangeRate#13` (squash → `main` `873cde9`; `main` is a ruleset: PR required, no approval, linear history, signed commits — so merge by squash/rebase, never a merge commit), CI unit + integration green, `v0.5.58-stg` released to staging by the `-stg` tag job and verified (header present, never renewed on a hit, absent for asset/metal answers, flag provenance in the log), then the plain tag built the image and triggered Jenkins (run `50172767610`): prod on `0.5.58` since 22:29 UTC, health-gated swap, `0.5.57` kept stopped as `exchangerate-old`. Verified live: `/latest` carries `X-Rates-Max-Age` (1814 s at 22:40 UTC), startup log says `GrowthBook connected — remote flags are authoritative` followed by one line per flag, Valkey hit/miss counters moving, tokenless `/latest` → 404, API 314 MB. `PROD_AUTO_DEPLOY` is unset, so `deploy_production` only skips — the Jenkins trigger lives in `build.yml`. **Known issues noticed on the way:** (1) `SlidingWindowLimiter` keys one hit list per client and `GuestRateLimit` reused it for both the ordinary and the tighter historic limit — any 8 data calls in a minute made the next `/historic` a 429 — **FIXED in `v0.5.59`**; (2) Jenkins attaches the `valkey` network after `podman run`, so a new container logs a few cache errors (connect/bump/get/set) in its first seconds before the breaker cooldown and retry queue heal it (`--network valkey` on the run would avoid it); (3) the flag image dirs are empty in the image and `/currency/{png,svg}` 404s — dormant, nothing in the apps or web uses it; (4) the staging telemetry exporter cannot reach `log.dev.adetify.com` (`SEVERE: Failed to export spans` noise).
- **Backend release `v0.5.59` (Dec 18 2026):** PR `liodali/OpenExchangeRate#14` (squash → `main` `169fa3e`) gives each rate-limit category its own key on the per-IP and the per-session tier (`ip:<ip>[:historic]`, `s:<sub>[:historic]`): ordinary calls never spend the historic allowance and vice versa, each still held to its own limit. Pinned by `GuestRateLimitWindowsTest` (4 cases, all red on the old keying). Same path as 0.5.58: `v0.5.59-stg` verified on staging with a live session test (40 ordinary calls then `/historic` 200; 31st historic 429), then the plain tag through Jenkins — prod on `0.5.59` since 08:32 UTC, `0.5.58` kept as `exchangerate-old`, and the same session test passed in production.
- **Metals skeleton (Dec 18 2026, app — committed, not yet released):** `MetalsScreen`'s loading state was a 2×2 grid of 120dp tiles (an earlier design; ~384dp against ~695dp of real content, and with no `ShimmerHost` it never animated). `MetalsSkeleton` is now a twin of `MetalsContent` — four full-width cards (badge/name/chip row, the per-metal purity row in the same tinted cells, spot line), ratio card, CTA; heights derived from the typography line boxes — and the page scrolls (it never did, although the content is ~700dp). Verified by build + tests on JVM and iOS-simulator, not visually.
