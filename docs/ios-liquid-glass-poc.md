# Native iOS Liquid Glass — proof of concept (Option C, Phase 1)

**Status:** verified prototype. In an isolated DEBUG sandbox, the single
Compose content controller runs under a real native SwiftUI Liquid Glass bar;
the same acceptance suite passes on the iOS 26.5 simulator, on an iOS 18.5
simulator (the pre-26 material fallback) and on a physical iPhone 12 mini
running iOS 27.2.1. The production shell and its Compose bottom
bar are unchanged.

| Environment | Result |
| --- | --- |
| Simulator — iPhone 17 Pro, iOS 26.5 (Xcode 26.5) | **14 / 14 acceptance tests pass** |
| Simulator — iPhone 16 Pro, iOS 18.5 (pre-26 fallback) | **14 / 14 acceptance tests pass** |
| Physical device — iPhone 12 mini, iOS 27.2.1 | **14 / 14 acceptance tests pass** |

## Decision

**Adopt the SwiftUI overlay over the single Compose content controller.** No
second navigation stack, no per-tab controllers, no UIKit material host.

- One Compose `UIViewController` (full-bleed) underneath; the native bar is a
  sibling SwiftUI view in the bottom safe-area slot. Only the capsule is
  hit-testable — everything else in the overlay passes touches to Compose.
- The shared `NavController` stays the only navigation authority. A native tap
  is a *request* through a small bridge; the confirmed route is published back
  and the bar follows it. Selection is never optimistic.
- Sliding horizontally across the capsule switches destinations: each item
  band the finger crosses requests through that same bridge path, with a
  haptic tick per crossing and RTL-mirrored band math. The selection lens
  travels with the finger for the whole slide (no animation while tracking,
  so it never trails the touch) and springs onto the confirmed destination
  when the finger lifts. With a pointer — a trackpad on iPad, the mouse in
  the Simulator — the same lens follows the pointer as it hovers the capsule
  (easing toward it) and springs back onto the selected item when the pointer
  leaves; a touch never triggers it. A quick flick across
  one boundary is the degenerate case, and a claimed-but-unproductive touch
  is delivered as the tap it meant to be (finding 14).
- The capsule is the **only** glass layer. The selected lens is a translucent
  palette tint with a hairline drawn beneath the items — see finding 2.
- iOS 26+ renders `glassEffect`; iOS 15–25 render a `regularMaterial` capsule;
  Reduce Transparency renders the palette's opaque surface. The three
  renderers share one item view and one lens.

The alternative constructions were prototyped and compared rather than
assumed; the UIKit-host fallback was not needed because SwiftUI composition
passed the spike.

## What was built

| Piece | File | Role |
| --- | --- | --- |
| Bridge | `shared/src/iosMain/.../ui/navigation/NativeNavigationBridge.kt` | Lifecycle-safe Kotlin↔Swift bridge |
| Compose binding | `shared/src/iosMain/.../ui/navigation/NativeChromeBinding.kt` | Publishes policy + appearance; installs the selection handler |
| Wire type | `shared/src/commonMain/.../ui/navigation/NativeBarSnapshot.kt` | Platform-neutral snapshot + pure mapping |
| Labels | `shared/src/commonMain/.../ui/navigation/PrimaryDestinationLabels.kt` | Localised labels from shared Compose resources |
| Sandbox root | `shared/src/iosMain/.../ui/sandbox/GlassSandboxApp.kt` | Dev-only four-root host over the real screens |
| Sandbox entry | `shared/src/iosMain/.../MainViewController.kt` (`GlassSandboxViewController`) | The single Compose controller for the sandbox |
| Bar model | `iosApp/ExchangeConvertApp/NativeChrome/GlassChromeModel.swift` | Bridge owner, observer lifecycle, style policy |
| Bar | `iosApp/ExchangeConvertApp/NativeChrome/NativeTabBar.swift` | Renderer choice, item view, fallbacks, measurement, horizontal slide-to-switch |
| Glass | `iosApp/ExchangeConvertApp/NativeChrome/LiquidGlassTabBar.swift` | iOS 26 `glassEffect` capsule (compiler-gated) |
| Sandbox host | `iosApp/ExchangeConvertApp/NativeChrome/GlassSandbox.swift` | Launch flag, representable, root, diagnostics — whole file `#if DEBUG` |
| Switch | `iosApp/ExchangeConvertApp/ContentView.swift` | DEBUG-only fork; production branch unchanged |
| UI tests | `iosApp/ExchangeConvertAppUITests/GlassSandboxUITests.swift` | 14 acceptance tests + screenshots |
| Unit tests | `NativeBarSnapshotTest` (common), `NativeNavigationBridgeTest` (iOS) | Wire mapping; bridge lifecycle |

Production-neutral change outside the new files: `ledgerNavClearance()` reads
an optional `LocalNativeNavClearance` override whose default is `null`, so
existing screens keep their current clearance unless a native host supplies a
measured one. `PrimaryNavigation.destination(route)` was factored out of
`resolve()`. `nav_convert` was added to the six shared string tables.

## The bridge contract

```text
Swift host (owns)                 Compose host (navigation authority)
  GlassChromeModel
    └─ NativeNavigationBridge ◄── attach { route -> navigate }   (DisposableEffect)
         listener = { snapshot } ── publish(snapshot)              (SideEffect, deduped)
         select(route)          ──► handler
         reportBarHeight(pt)    ──► measuredBarHeightDp (Compose state)
         dispose()              (host deinit; clears listener + handler)
```

| Rule | How it holds |
| --- | --- |
| No startup flash / lock bypass | The renderer has no snapshot until the shared policy reports one; the bar stays out of the hierarchy |
| No stale subscriptions | The handler is read through `rememberUpdatedState`; `onDispose` detaches |
| No redundant invalidations | Equal snapshots are not re-published |
| No recreation | Nothing in the bridge creates or retains a view controller; the representable has no model observation |
| One owner | SwiftUI `@StateObject` creates the bridge once and disposes it in `deinit` |
| No polling, no singleton | Plain method calls on the main thread; per-scene instance |

Wire snapshot: `routes`, `labels` (parallel, compact order), `selectedRoute`,
`visibility` (stable name), `isDark`, `paletteId`, `tintArgb`, `mutedArgb`,
`surfaceArgb`, `edgeArgb` (`0xAARRGGBB`). Routes and visibility travel as
strings, never ordinals.

## Acceptance checks — results

All rows are asserted by the UI tests (not just observed) unless noted, on
both targets with the same build and test file. The captures named in the last
column are in `design/glass-poc/` (simulator) and `design/glass-poc/device/`
(iPhone 12 mini) — local, git-ignored alongside the design previews.

| Check | Result | Evidence |
| --- | --- | --- |
| Glass renders over scrolling Compose content | **Pass.** Content is blurred inside the capsule and refracted at its curved edge; labels stay legible | `04-rates-scrolled-under-glass` |
| Touches reach the bar item or the content | **Pass.** A sandbox Compose strip behind the bar counts touches: tab taps and taps on the capsule's padding/caps leave it at 0; taps 6 pt beside and 6 pt above the capsule increment it. A horizontal slide across the capsule requests every band it crosses, ends on the confirmed route, and leaves the probe untouched — on glass and fallback renderers, in LTR and RTL | `16-touch-routing`, `19-slide-to-switch`, `testTouchesOnCapsule…` |
| Safe-area spacing, no clipping or double padding | **Pass.** Bar frame `{{24, 768}, {354, 62}}` on a 402×874 pt screen: bottom edge at 874 − 34 − 10. Pushed routes release the clearance | `testGlassRenders…`, `09-pushed-hidden` |
| Theme changes update Compose and native chrome | **Pass.** Account → Appearance drives both: Light · Summer renders a light capsule while the system is in dark mode; Orchid · Dark renders violet glass | `10`, `11`, `12` |
| Bar gone during keyboard entry | **Pass.** Focusing the real amount field reports `KEYBOARD`; the bar leaves the hierarchy | `05-keyboard-hidden` |
| Bar gone during modal work | **Pass.** `MODAL` | `06-modal-hidden` |
| Bar gone and non-interactive during biometric lock | **Pass.** `LOCKED`; no `nav.*` element exists; the covered app is gone from accessibility (its controls and the probe cannot be found) while the lock overlay stays accessible; touches on the former bar footprint, the sandbox chip and mid-screen change nothing and leave the touch probe at its pre-lock count | `07-lock-hidden` |
| Bar gone during onboarding; returns after | **Pass.** Real `OnboardingScreen`; `ONBOARDING` → `VISIBLE` after its CTA | `08-onboarding-hidden` |
| Pushed route hides the bar | **Pass.** `PUSHED_ROUTE`, restored on back | `09-pushed-hidden` |
| RTL | **Pass.** Arabic launch mirrors the order and the ⇄ glyph; labels are the shared Compose translations delivered through the bridge | `15-rtl-arabic` |
| Larger text | **Pass.** Capsule grows (62 → ~84 pt), targets stay ≥ 44 pt, the measured height reaches the bridge and Compose clearance follows. Labels grow too — line height 13 pt at the default size is pinned as a baseline and must exceed 18 pt at accessibility size, inside their lenses | `13-large-text`, `14-large-text-account` |
| VoiceOver | **Pass (structure).** Each item is a button labelled with its destination carrying the `selected` trait when active; the iOS accessibility audit reports no issue for `nav.*`. Spoken output itself was not automated | `testAccessibilityAuditForNativeChrome` |
| Reduce Motion | **Pass (mixed).** With the real system setting the readout shows `sysRM=1` and the bar renders; the appear/switch/hide path is asserted with the simulated flag. No morph or spring runs under it | `26-reduce-motion` |
| Reduce Transparency | **Pass (simulated).** `auto` switches to the opaque palette backing | `23-reduce-transparency-opaque` |
| Older iOS fallback | **Pass on iOS 18.5.** On a real pre-26 runtime `auto` renders the material capsule with the same 354 × 62 geometry and the whole suite holds; runtimes below 18.5 were not run | `ios185/` |
| Bridge cleans up observers; controller not recreated | **Pass.** State churn and a background→foreground cycle leave `ctrl=1;obs=1;listening=1;attached=1`, and every other test asserts the host was never remounted (`gen=0;ctrlTotal=1`). An in-process host remount then proves cleanup: the retired bridge has no listener, no handler and is disposed (`prevClean=1`); the new host is a fresh bridge with one controller (`ctrl=1;ctrlTotal=2`); a second remount does not accumulate (`prev=2;prevClean=1`), and foregrounding never remounts | `testBridgeLifecycleAndSingleController`, `18-remounted-host` |
| Rotation | **Pass (policy).** In landscape a phone is wider than the rail breakpoint: the shared policy reports `RAIL_LAYOUT`, the bar leaves, and portrait restores it at the same frame. The sandbox does not itself draw the tablet rail — the production shell's `LedgerNavRail` does | `17-landscape-rail`, `testRotation…` |

Unit level, both green: `:shared:testDebugUnitTest` **116 tests** (108 existing
+ 8 snapshot mapping) and `:shared:iosSimulatorArm64Test` **123 tests**
(those plus the 7 bridge lifecycle tests), 0 failures each.

## Findings

1. **Native glass does sample the Compose Metal layer.** Backdrop blur and
   edge refraction work with no extra work from the Kotlin side. This was the
   main risk of the spike and it is closed.
2. **Tinted glass is opaque.** A `glassEffect(.regular.tint(accent))` lens —
   nested in the capsule, or fused beside its siblings in a
   `GlassEffectContainer` — renders as a flat opaque pill that hides the item
   it selects. The capsule therefore carries the material alone and the lens
   is `Capsule().fill(tint.opacity(0.22))` plus a hairline.
3. **The in-app appearance can be forced on the bar without touching the
   window.** `.environment(\.colorScheme, …)` on the bar subtree is honoured by
   the glass material. `preferredColorScheme` was deliberately avoided: it
   would change the hosting window's trait collection and so change what
   Compose's System mode reads.
4. **SwiftUI gives buttons a small hit margin outside their frame.** A tap
   3 pt above an item still activates it. Harmless (it never reaches content),
   and worth knowing when laying out the capsule.
5. **Keyboard visibility needs no native tracking.** Compose's
   `WindowInsets.ime` is populated on iOS, so the shared policy sees the real
   UIKit keyboard.
6. **A Dynamic Type clamp must wrap the `@ScaledMetric` reads.** Applied one
   level deeper, it scaled the text but let the capsule balloon to ~160 pt at
   accessibility sizes. The bar now caps itself at `accessibility1` (~84 pt).
7. **Liquid Glass lensing shows high-contrast edges under the bar.** A card
   edge passing beneath the capsule bends visibly at its rim. This is the
   system material's behaviour (the system tab bar does the same); Phase 3
   content design should keep strong edges out of the rest clearance, and it
   is worth a look on device.
8. **XCUITest ↔ Compose facts** that shaped the harness: `contentDescription`
   and text arrive as `label` (never `identifier`); text fields are
   `TextView`s; nodes scrolled fully out of view lose their label; `isHittable`
   is `false` for Compose nodes under the SwiftUI overlay (bookkeeping only —
   raw coordinate touches reach them). Full-speed swipes travel a variable
   200–650 pt, so the tests scroll with slow drags.
9. **A background-only Compose `Box` is not a touch barrier.** The first lock
   scrim drew a colour and nothing else: touches fell through to the covered
   app and its controls stayed in the accessibility tree. A scrim needs a
   pointer-consuming modifier, and covered content needs
   `clearAndSetSemantics {}` while it is covered. **The production
   `LockScreen` (`ExchangeCurrencyApp.kt`) has the same background-only
   pattern** over still-interactive, merely blurred content, so the real
   biometric lock very likely lets touches through as well. It was not
   changed here (the spike stays out of production) — it needs its own fix
   and check.
10. **Dynamic Type needs an explicit contract on both axes.** The lens sizes
    are `@ScaledMetric` and the item text uses semantic styles (`.body`,
    `.caption2`), and the test asserts label growth, not only capsule growth.
    A fixed-size label plus a generous `minimumScaleFactor` would have let the
    capsule grow while the text stood still or shrank.
11. **A DEBUG control inside the area under test can forge a pass.** The
    remount trigger first sat on the leading edge of the bar's row. On the
    375 pt phone that overlaps the capsule's end cap, so a "tap on the
    capsule" in the touch-routing test hit the trigger, rebuilt the host, and
    the later "nothing leaked into content" assertions passed against a fresh
    probe. The test was green; the claim was unproven. The trigger now lives
    in the top-trailing corner, outside every region the tests touch, and
    every test but the lifecycle one asserts `gen=0;ctrlTotal=1`. (The status
    bar strip is not an option: XCUITest cannot hit anything there.)
12. **Only a Release build proves the Release path.** The first local Release
    archive failed: the bar model referenced a type that exists only in the
    DEBUG sandbox host (`GlassSandboxComposeHost.totalCreations`), a reference
    added late for the remount check. Debug builds and all 28 test passes were
    blind to it. The counter now lives in the model, so the bar component has
    no dependency on DEBUG-only code. The Kotlin/Native release link itself
    took 8 min 20 s for the device with the machine idle; the hour it seemed to
    need earlier was the simulator variant under heavy load.
13. **Build quirks:** `xcodebuild` for the simulator needs `ARCHS=arm64`
   (the CLI passes `arm64 x86_64` to the pre-action and the `iosX64` target is
   gone); Xcode 26's SDK has no `XCUIApplication.tap(at:)` — use
   `coordinate(withNormalizedOffset:).tap()`. The sandbox host file is
   `#if DEBUG`, so Release binaries carry only the bar component and the
   compiler-gated glass code.
14. **A gesture beside buttons must decide what happens to claimed touches.**
   The first device run after adding `DragGesture(minimumDistance: 12)` to the
   bar failed once: a synthesized tap carried ≥ 12 pt of jitter (normal on
   hardware), the drag claimed it, the button's tap cancelled, and the route
   never changed — simulator taps are too clean to reproduce this. The
   gesture now delivers a claimed touch that never left its starting band
   and traveled < 24 pt as the tap it meant to be, so the slide makes bar
   taps strictly more reliable, never less. All three targets green since.

## Limits of this verification

- **No performance numbers.** Frame rate, GPU cost and scroll hitches with
  glass over Compose were not measured on either target; the plan's
  before/after comparison belongs to Phase 7.
- **On the device, lock and onboarding were simulated too.** The real Face ID
  flow and the real Reduce Transparency setting were not exercised there.
- **Older iOS is validated down to 18.5 only.** The full suite passes on an
  iOS 18.5 simulator with `auto` rendering the material capsule. iOS 15–18.4
  were not run; the fallback code path is the same.
- **Reduce Transparency was toggled by a launch-time simulation**, since the
  preference cannot be switched on a simulator headlessly: a `defaults write`
  of `com.apple.Accessibility ReduceTransparencyEnabled` — even across a
  simulator restart — never reaches `accessibilityReduceTransparency`, and
  `simctl ui` exposes only appearance and Increase Contrast. Reduce Motion
  was verified with the real setting.
- **Lock and onboarding were simulated with sandbox switches** through the
  real policy (and the real onboarding screen), not the real Face ID flow.
- **VoiceOver speech was not exercised** — labels, traits and the audit were.
- **Release was verified by a local archive, not by Xcode Cloud.**
  `xcodebuild archive` (Release, `generic/platform=iOS`) succeeds and the
  archived app installs, launches and keeps running on the iPhone. What Xcode
  Cloud adds on top — its own SDK image and signing — is still unconfirmed.
- **Xcode Cloud's SDK version is unknown.** The glass code is excluded by
  `#if compiler(>=6.2)`, so an older image builds the fallbacks; confirm the
  image before Phase 2 relies on glass in production.

## Physical device

**Verified: 14 / 14 on an iPhone 12 mini (iOS 27.2.1), Xcode 26.5.** The
device runs an OS newer than the Xcode that built it; app launch, signing and
— once enabled — UI automation all worked.

What the device run adds over the simulator:

- Real Liquid Glass over Compose on the A14's GPU, with live data: `01`, `04`,
  `11`, `12` in `design/glass-poc/device/`.
- The narrow layout: 375 × 812 pt, a 354 pt capsule leaves 10.5 pt margins;
  the frame assertions (354 × 62, bottom at 812 − 34 − 10) hold.
- The real keyboard, real rotation and the real accessibility audit on
  iOS 27.2.1.

Not established by it: frame rate or GPU cost while content scrolls under
the glass (nothing was measured); the real Face ID lock and the real Reduce
Transparency setting (both simulated here too).

Two things it took to get there:

- The phone must be unlocked for `xcodebuild test`, and **Settings → Privacy &
  Security → Developer Settings → Enable UI Automation** must be on. Without
  it the runner launches and fails after a minute with *"Timed out while
  enabling automation mode"*.
- The first device run exposed a vacuous pass (finding 12), fixed before the
  final run.

To repeat it:

```bash
cd iosApp
# the same 14 acceptance tests on the device (screenshots land in the result bundle)
xcodebuild test-without-building -project ExchangeConvertApp.xcodeproj \
  -scheme ExchangeConvertApp -destination 'id=F40632EA-185C-59B3-9360-6619A3F947A8' \
  ARCHS=arm64 -only-testing:ExchangeConvertAppUITests -resultBundlePath /tmp/glass-device.xcresult
xcrun xcresulttool export attachments --path /tmp/glass-device.xcresult --output-path /tmp/glass-device-shots

# or just open the sandbox once
xcrun devicectl device process launch --device F40632EA-185C-59B3-9360-6619A3F947A8 \
  dali.hamza.ExchangeConvertApp -- -DinarlyGlassSandbox
```

Seen on the device, for the record: the rim lensing of card edges under the
capsule is as visible as on the simulator and is worth a design pass in
Phase 3; nothing else about the material differed.

The installed build is the development sandbox of the same bundle ID; a
TestFlight or App Store install replaces it again.

## Pre-iOS-26 runtime (fallback validation)

**Verified: 14 / 14 on an iPhone 16 Pro simulator, iOS 18.5 (22F77).** The
runtime downloads from Xcode 26.5's catalog (`xcodebuild -downloadPlatform iOS
-buildVersion 18.5`). The iPhone 16 Pro shares the 402 × 874 pt screen of the
iPhone 17 Pro, so the OS is the only variable. On it, `auto` resolves to the
material capsule — the suite asserts the design's per-OS policy
(`expectedAutoMaterial`) instead of a hard-coded renderer — and every check
passes with the same geometry: the fallback bar is the same 354 × 62 capsule
(shared metrics), so safe-area, large-text growth, measured height and
rotation restore all hold. Captures: `design/glass-poc/ios185/`.

Not established by it: runtimes below 18.5 (the deployment floor is iOS 15;
the fallback code path is identical) and the real Reduce Transparency setting,
which no simulator accepts headlessly (see Limits).

To repeat it:

```bash
xcodebuild -downloadPlatform iOS -buildVersion 18.5
UDID=$(xcrun simctl create "iPhone 16 Pro iOS185" \
  com.apple.CoreSimulator.SimDeviceType.iPhone-16-Pro \
  com.apple.CoreSimulator.SimRuntime.iOS-18-5)
cd iosApp
TEST_RUNNER_GLASS_SHOT_DIR=/tmp/glass-185 xcodebuild test \
  -project ExchangeConvertApp.xcodeproj -scheme ExchangeConvertApp \
  -destination "id=$UDID" ARCHS=arm64 -only-testing:ExchangeConvertAppUITests
```

## How to run

```bash
cd iosApp
# CLI simulator builds need ARCHS=arm64 (see finding 9)
xcodebuild build-for-testing -project ExchangeConvertApp.xcodeproj \
  -scheme ExchangeConvertApp -destination 'platform=iOS Simulator,name=iPhone 17 Pro' ARCHS=arm64

# opt in (debug builds only): launch argument or DINARLY_GLASS_SANDBOX=1
xcrun simctl launch booted dali.hamza.ExchangeConvertApp -DinarlyGlassSandbox
# The choice is remembered: after one opt-in, tapping the app icon reopens the
# sandbox; `-DinarlyGlassSandbox NO` hands the icon back to the production UI.
# On a phone:  xcrun devicectl device process launch --device <id> \
#                dali.hamza.ExchangeConvertApp -- -DinarlyGlassSandbox YES

# acceptance suite + screenshots
TEST_RUNNER_GLASS_SHOT_DIR=/tmp/glass-shots xcodebuild test-without-building \
  -project ExchangeConvertApp.xcodeproj -scheme ExchangeConvertApp \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' ARCHS=arm64 \
  -only-testing:ExchangeConvertAppUITests
```

In Xcode: run the `ExchangeConvertApp` scheme with `-DinarlyGlassSandbox`
added under Run → Arguments. Review variables:

| Variable | Values | Purpose |
| --- | --- | --- |
| `GLASS_SANDBOX_STYLE` | `auto` (default) · `material` · `opaque` · `liquidGlass` | Force a renderer |
| `GLASS_SANDBOX_VARIANT` | `nested` (default) · `blend` | Capsule construction |
| `GLASS_SANDBOX_REDUCE_TRANSPARENCY` / `_REDUCE_MOTION` | `1` | Simulate the setting (marked `sim*` in the readout) |

The top readout is `key=value` pairs: `gen` (host generation), `ctrl` /
`ctrlTotal` (controllers of this host / of the process), `prev` / `prevClean`
(retired bridges of unmounted hosts, and whether each ended with no listener,
no handler and disposed), `obs`/`listening`/`attached` (observer and Compose
handler), `material`, `dark`, `palette`, `selected`, `visibility`, `barH`,
and `sys*`/`sim*` accessibility flags.

The ⟳ button in the top-trailing corner (`glass.remount`) unmounts and
remounts the whole native host in-process — the DEBUG trigger behind the
lifecycle check.

A Release archive, the same action Xcode Cloud performs:

```bash
xcodebuild archive -project ExchangeConvertApp.xcodeproj -scheme ExchangeConvertApp \
  -configuration Release -destination 'generic/platform=iOS' ARCHS=arm64 \
  -archivePath /tmp/Dinarly-Release.xcarchive -allowProvisioningUpdates
xcrun devicectl device install app --device <id> /tmp/Dinarly-Release.xcarchive/Products/Applications/ExchangeConvertApp.app
```

## What Phase 2 should take from this

- Keep the bar component free of DEBUG-only references — `GlassSandbox*` is
  excluded from Release, and only a Release archive notices a slip (finding 12).
- Call `NativeChromeBinding(bridge, state, onSelect)` once from the
  production root and provide `LocalNativeNavClearance` from the measured
  height — the sandbox shows the exact shape.
- Wire real modal presence into `NavigationChromeContext.isModalVisible`
  (screens own their sheets today).
- Make the Convert root's back affordance optional; as a root it currently
  shows the pushed-screen arrow.
- Decide the Dynamic Type cap with design (`accessibility1` was chosen here).
- Fix the production `LockScreen` touch-through (finding 9) and add the same
  covered-content semantics treatment; it predates this spike.
- Remove the sandbox (`GlassSandbox*`, the flag and the probe strip) once the
  production path replaces it; keep the UI tests by pointing them at the
  production shell.
