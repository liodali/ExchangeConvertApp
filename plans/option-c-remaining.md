# Option C — what remains after `0.20.0` (stg+86/87)

Status checkpoint for the `C — Focused · Complete flows` redesign
(`design/ui-design.fig`, page "C — Focused · Complete flows"). Companion to
[`option-c-implementation.md`](option-c-implementation.md) (phases, decisions,
truthfulness rules) and [`../docs/option-c-navigation.md`](../docs/option-c-navigation.md).

## Landed through this checkpoint

- **Phase 0–2**: navigation contract + tests, native Liquid Glass spike, four
  roots (Home / Rates / Convert / Account) with History pushed, bar visibility
  policy, lock barrier (`fdab3b6`).
- **Phase 3**: slate/mint tokens, Home recompose, focused Convert, Account
  regroup, watchlist header/rows (`fd189ea`, `32fabb6`, `f6537c7`, `ad46639`,
  `0edb4e3`, `6041c5d`).
- **Native bar production cutover** + the two-bridge fix
  (`883c323`) — Kotlin publishes into `model.bridge`; verified on simulator.
- **Phase 4 — favourites** (`2f09ac1`): explicit-pair `FavouritesRepository`
  (versioned JSON record, idempotent migration from `market_preferences`,
  `onboarding_complete` flag), reactive sync Home/Rates/Account, Rates star
  toggles the explicit pair, Account unbounded manager, widgets prefer
  favourites.
- **Phase 5 (option 3)** (`018d0b1`): alerts restyle with honest per-engine
  counters (On device x/y · Push x/y — no unified "3 of 3"), alert-row
  layout, delete-confirmation sheet + `DESTRUCTIVE` button, permission card,
  add-sheet field cards, empty state; 17 strings × 7 locales. The unified
  quota concept was consciously dropped — see the decision below.
- **Fixes** (`ac50cfd`, `24a7ae3`, `85911b9`): Gold section no longer refetches
  on root switches (ViewModels hoisted to shell level); Rates loading shows
  row-shaped skeletons; submodule at the fiat-provider backend; Sentry pin.
- **Case 01.6 — crypto preview** (`a8930d4`): in-page Crypto segment with the
  designed structure and NO mock prices (truthfulness rule).

## Remaining — Phase 6 (surfaces)

| Design cases | Work | Notes |
| --- | --- | --- |
| `02.1` EUR/USD, `02.2` Gold | Pair-detail fidelity pass on the existing History route | Add the designed ranges **1W/1M/3M/1Y/ALL** (fiat only; no 1D intraday). Metal detail gated on backend history depth (see backend constraints) |
| `02.4` metal converter, `02.5` choose currency, `02.6` enter amount | MetalsScreen + converter picker/keypad against the C frames | Purity/units must reuse `MetalPricing` |
| `03.2` saved calculations, `04.6` empty, `08.6` detail | Conversion-history restyle + per-row actions | `transactions` table exists; delete/repeat semantics are additive repository work. Must not create a second save path |
| `05.3` language, `05.4` widgets, `05.5` privacy & security, `05.6` clear saved calculations | Account sub-pages C-fidelity pass | Screens exist (Ledger-styled); appearance (`05.2`) is done |
| `06.1`–`06.6`, `07.1` | Support/FAQ/contact/feedback/about/privacy/terms restyle | Screens exist; no mock submissions, keep real links/Chatwoot |
| `07.2`–`07.6` | Honest states: Home loading/offline, metals unavailable, no-search-results | Rates has partial coverage; Home + metals need the same treatment |
| Widgets cleanup | `WidgetsViewModel` suggested pairs + legacy Android widget config still read `market_preferences` | Switch to favourites; legacy key stays written until widgets restyle |

## Remaining — Phase 7 (hardening)

- `08.1` live-support styling, `08.2` edit-display-name sheet.
- `08.4` large text, `08.5` RTL passes; a11y audit; tablet/rail checks.
- Inter **Bold** resource (properly licensed; headings currently
  SemiBold).
- Startup background fill on both hosts (no black/white flash before the
  first Compose frame; iOS host paints slate, Android pre-Compose window to verify).
- Android device matrix (Play staging + physical devices), glass performance
  measurement, Xcode Cloud SDK check for the glass path.
- Baseline screenshots / design companions for regression comparison.

## Backend-constrained (cannot be built truthfully yet)

| Want | Blocker | Honest behaviour until then |
| --- | --- | --- |
| 1D intraday curve + high/low (`03.1`) | No intraday endpoint | Daily ranges only |
| Long metal history (1M–1Y–ALL) | Yahoo futures reference depth unverified | Gate ranges per asset class after a depth probe |
| Crypto quotes (`01.6`) | No crypto latest/history endpoints | Hidden entirely per product decision (the honest "preview" segment shipped, then was removed — reintroduce only with real rates) |
| True realtime / LIVE tier | Freshest data is periodic (Beacon hourly, OXR backup, daily overnight) | Chips keep the last-refresh framing |
| Unified "3 of 3" alert quota (`03.5`) | Guest push cap = 1; needs tier change + cross-source accounting + offline-unknown handling | Honest per-engine counters (option 3, shipped) |
| Paid (SOVEREIGN) alert cadences | `serverIntervalsForTier` paid = TBD; tier+auth work pending | Sheet offers guest/logged cadences only |

## Release notes for this round

- Android staging `app-v0.20.0-stg+86` shipped the favourites + alerts round
  via CI (the +85 upload predates it; its GitHub-release 403 is fixed by
  `permissions: contents: write` in `android-release.yml`).
- Play's preflight only accepts the next build 1–3 above Play's highest —
  keep `version.xcconfig` in that window and validate with
  `python3 script/app-version.py --tag '<tag>'` before tagging.
- iOS staging parity (`ios-v0.20.0-stg+NN`) pending: the current iOS tag
  predates favourites, alerts restyle and the bar fix.
- Branch `feat/option-c-redesign` → `main` PR when the UI round lands.
