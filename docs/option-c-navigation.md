# Option C — navigation foundation checkpoint

## Status

The shared navigation **contract is wired into the production shell**
(Dec 2026): the live app on both platforms has the four roots
Home / Rates / Convert / Account, History is pushed, bar visibility comes
from `PrimaryNavigation.resolve()`, and the core screens follow the Option C
design (`agents.md` §6 and §14 have the detail). The native iOS Liquid Glass
bar is still DEBUG-sandbox-only — production iOS renders the Compose
four-item capsule until that cutover.

The spike's results, the bridge contract and the hosting decision are in
[`ios-liquid-glass-poc.md`](ios-liquid-glass-poc.md). It passes 14 / 14 on the iOS 26.5 simulator, on an iOS 18.5 simulator (the
pre-26 material fallback) and on an iPhone 12 mini with iOS 27.2.1. Still
open from it: runtimes below 18.5, the real Face ID / Reduce Transparency
settings and performance measurement.
Core screen styling landed with the shell; favourites migration and alert
policy changes remain separate work.

## Files

- `shared/src/commonMain/kotlin/dali/hamza/shared/ui/Routes.kt`: route IDs extracted from `ExchangeCurrencyApp.kt` without changing their package, object name or existing values. `rates` is registered as a root (`RatesScreen`).
- `shared/src/commonMain/kotlin/dali/hamza/shared/ui/navigation/PrimaryNavigation.kt`: platform-independent Option C destination, ownership and bottom-bar visibility policy.
- `shared/src/commonTest/kotlin/dali/hamza/shared/ui/navigation/PrimaryNavigationTest.kt`: 19 policy tests, including all 32 combinations of host visibility flags on each root and pushed route.
- `shared/src/commonTest/kotlin/dali/hamza/shared/ui/navigation/RoutesCompatibilityTest.kt`: 3 compatibility guards for route IDs, route ownership coverage and the cutover (`Routes.topLevel` is exactly the Option C four).

## Primary destinations

| Order | Destination | Stable route ID | Option C presentation |
| --- | --- | --- | --- |
| 1 | Home | `home` | Root |
| 2 | Rates | `rates` | Root; `RatesScreen` |
| 3 | Convert | `converter` | Root; existing route retained |
| 4 | Account | `account` | Root |

Persist/bridge route strings, not enum ordinals. The shared back stack will remain authoritative; neither native iOS selection nor Android button state should create an independent navigation history.

## Pushed-route ownership

| Routes | Default owner for entry without an origin |
| --- | --- |
| `history` | Home |
| `full-converter` | Convert |
| `metals` | Rates |
| `rate-alerts`, `widgets` | Account |
| `support`, `faq`, `contact`, `feedback`, `chat` | Account |
| `terms`, `privacy`, `about` | Account |

A pushed entry can retain its actual parent destination through `owningDestination`. For example, History from Account belongs to Account, whereas a cold History entry defaults to Home. This value must come from the entry's parent graph/origin, **not a mutable global last-tapped tab**. A root always owns itself regardless of a supplied old owner.

All pushed routes hide the compact bottom bar under Option C, including Support (the legacy Support-bar exception was removed at the cutover).

## Visibility policy

`PrimaryNavigation.resolve()` is a pure function: it does not navigate, record a calculation, change preferences, fetch rates or schedule notifications.

Visibility reasons are evaluated in this priority order:

1. Biometric lock → hidden.
2. Onboarding not complete/known → hidden.
3. No current destination → hidden/initializing, with no guessed selected tab.
4. Unrecognised destination → hidden, with no guessed selected tab.
5. Rail layout → no competing bottom bar.
6. Modal work → hidden.
7. Keyboard visible → hidden.
8. Pushed route → hidden.
9. Otherwise, a known root → visible.

Default host context keeps chrome hidden until onboarding completion is explicitly supplied. When chrome is hidden, the future renderers must also remove it from hit testing and accessibility; this policy alone does not enforce native view interaction.

The resolver accepts a registered destination ID, not a raw deep-link URL. Platform URL/intent parsing and current pair/amount-prefill behaviour have not been changed.

## Validation

Before changes, `:shared:testDebugUnitTest` passed. After this checkpoint:

| Command | Result |
| --- | --- |
| `./gradlew :shared:testDebugUnitTest --console=plain` | **116 tests, 0 failures/errors/skips** |
| `./gradlew :shared:iosSimulatorArm64Test --console=plain` | **123 tests, 0 failures/errors/skips** |

Each target includes the 22 navigation tests from the foundation step, the 8 snapshot-mapping tests, and (iOS only) the 7 bridge lifecycle tests, plus the existing conversion, market-preference, history, metal-pricing, alert, widget and network/session tests.

The SwiftUI side is covered separately by the new `ExchangeConvertAppUITests` target (XCUITest, DEBUG sandbox only): 14 / 14 pass on the iOS 26.5 simulator, asserting touch routing, safe-area geometry, theme propagation, suppression, RTL, large text, rotation (rail hand-off), an accessibility audit and bridge lifecycle. The same suite passes on an iPhone 12 mini (iOS 27.2.1).

No dependency/build-setting, preference-storage, repository, conversion, notification or alert-cap changes were required. Existing project deprecation/compiler warnings are outside this checkpoint.

## Remaining integration gates

- Done at the cutover: the real Rates root, the four-destination compact bar and rail mapping (rail Rates opens Rates, a Convert entry was added), and centralised iOS bottom clearance (`LocalNativeNavClearance` from the shell). Deep links to a root switch roots like a bar tap.
- Still open: parent ownership from the real back stack (`owningDestination` is not tracked yet — pushed entries use their default owner), Android device validation of the new shell (gesture / three-button insets, TalkBack, large font), and the native iOS bar cutover into production.
- Baseline screenshots and full-size Android Option C design companions remain pending; the broader Phase 0 checklist is not claimed complete.
- Prove native glass over the single Compose host: **done on the iOS 26.5 simulator** (see [`ios-liquid-glass-poc.md`](ios-liquid-glass-poc.md)) — safe-area ownership, touch routing, theme changes, keyboard, modal, lock/onboarding suppression and accessibility fallbacks. Done on the simulator, on an iPhone 12 mini (iOS 27.2.1) and on an iOS 18.5 simulator (the pre-26 material fallback). Still open: runtimes below 18.5, the real Face ID / Reduce Transparency settings, and performance measurement.
- Add the real Rates route and switch both compact renderers to four destinations together. Deliberately update the legacy-shell compatibility guard at that cutover.
- Integrate parent ownership with the real graph and test actual back-stack restoration, duplicate-root prevention and cold/warm platform deep links. Pure policy tests do not prove these integration behaviours.
- Adapt the tablet rail and centralise measured bottom clearance without double-padding content.

The fuller local execution plan is `plans/option-c-implementation.md` (Git-ignored by the repository's existing `plans/` rule).
