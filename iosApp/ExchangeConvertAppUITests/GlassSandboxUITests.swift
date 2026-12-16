import XCTest

/// Option C Phase 1 spike — acceptance checks for the native Liquid Glass bar
/// over the ONE Compose content controller (DEBUG sandbox only).
///
/// The diagnostics readout (`glass.diag`) is the oracle: it mirrors the
/// bridge's lifecycle counters and the last snapshot the shared policy
/// delivered, so assertions describe exactly what a reviewer sees on screen.
/// Compose controls are driven with raw coordinate touches at their reported
/// frames, which go through UIKit hit-testing — i.e. they prove real touch
/// delivery through the SwiftUI overlay, not accessibility activation.
///
/// Screenshots go to `GLASS_SHOT_DIR` when set and are always attached to
/// the result bundle (`TEST_RUNNER_GLASS_SHOT_DIR=… xcodebuild test …`).
final class GlassSandboxUITests: XCTestCase {

    private var app: XCUIApplication!
    private var shotDirectory: URL?

    /// Launch overrides per test (matched against the test-method name).
    private static let launchOverrides: [String: (arguments: [String], environment: [String: String])] = [
        "testLargeText": (
            ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"], [:]
        ),
        "testRightToLeft": (
            ["-AppleLanguages", "(ar)", "-AppleLocale", "ar",
             "-AppleTextDirection", "YES", "-NSForceRightToLeftWritingDirection", "YES"], [:]
        ),
        "testForcedMaterial": ([], ["GLASS_SANDBOX_STYLE": "material"]),
        "testForcedOpaque": ([], ["GLASS_SANDBOX_STYLE": "opaque"]),
        "testSimulatedReduceTransparency": ([], ["GLASS_SANDBOX_REDUCE_TRANSPARENCY": "1"]),
        "testSimulatedReduceMotion": ([], ["GLASS_SANDBOX_REDUCE_MOTION": "1"]),
        "testBlendVariant": ([], ["GLASS_SANDBOX_VARIANT": "blend"]),
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        var arguments = ["-DinarlyGlassSandbox", "-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        for (fragment, override) in Self.launchOverrides where name.contains(fragment) {
            arguments += override.arguments
            for (key, value) in override.environment {
                app.launchEnvironment[key] = value
            }
        }
        app.launchArguments = arguments
        if let path = ProcessInfo.processInfo.environment["GLASS_SHOT_DIR"] {
            shotDirectory = URL(fileURLWithPath: path, isDirectory: true)
        }
        app.launch()
        // Compose's first Debug frame can take several seconds
        waitFor("visibility", equals: "VISIBLE", timeout: 90)
    }

    override func tearDownWithError() throws {
        app?.terminate()
    }

    // MARK: oracles

    private var diag: XCUIElement { app.descendants(matching: .any)["glass.diag"].firstMatch }
    private var bar: XCUIElement { app.descendants(matching: .any)["nav.bar"].firstMatch }

    private func tab(_ route: String) -> XCUIElement { app.buttons["nav.\(route)"].firstMatch }

    /// A Compose control by its accessibility label (Compose maps
    /// `contentDescription`/text to `label`, never to `identifier`).
    private func compose(_ label: String) -> XCUIElement {
        let exact = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label))
        let prefixed = app.descendants(matching: .any).matching(
            NSPredicate(format: "label BEGINSWITH %@ OR label CONTAINS %@", label, label)
        )
        let first = exact.firstMatch
        return first.exists ? first : prefixed.firstMatch
    }

    /// `key=value` pairs of the diagnostics readout.
    private func field(_ key: String) -> String? {
        guard diag.exists else { return nil }
        let raw = (diag.value as? String) ?? diag.label
        return raw.split(separator: ";").compactMap { part -> String? in
            let pair = part.split(separator: "=", maxSplits: 1).map(String.init)
            return pair.count == 2 && pair[0] == key ? pair[1] : nil
        }.first
    }

    /// Auto follows the design rule on whichever OS hosts the run: iOS 26+ →
    /// native Liquid Glass, iOS 15–25 → the material capsule. The runner
    /// shares the app's OS, so the suite asserts the policy rather than one
    /// hard-coded renderer.
    private var expectedAutoMaterial: String {
        if #available(iOS 26.0, *) { return "liquidGlass" }
        return "material"
    }

    private func waitFor(
        _ key: String, equals expected: String, timeout: TimeInterval = 10,
        file: StaticString = #filePath, line: UInt = #line
    ) {
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            if field(key) == expected { return }
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.1))
        }
        let readout = diag.exists ? "readout: \((diag.value as? String) ?? diag.label)" : "no diagnostics element"
        XCTFail("\(key) did not become '\(expected)' within \(timeout)s (now '\(field(key) ?? "nil")'); \(readout)",
                file: file, line: line)
    }

    private func waitBar(_ present: Bool, timeout: TimeInterval = 10, file: StaticString = #filePath, line: UInt = #line) {
        if present {
            XCTAssertTrue(bar.waitForExistence(timeout: timeout), "nav.bar should be present", file: file, line: line)
        } else {
            let gone = NSPredicate(format: "exists == false")
            let expectation = XCTNSPredicateExpectation(predicate: gone, object: bar)
            XCTAssertEqual(XCTWaiter().wait(for: [expectation], timeout: timeout), .completed,
                           "nav.bar should be absent (hidden chrome must leave the hierarchy)", file: file, line: line)
        }
    }

    private func waitCompose(_ label: String, timeout: TimeInterval = 8,
                             file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        let target = compose(label)
        XCTAssertTrue(target.waitForExistence(timeout: timeout), "Compose control '\(label)' not found",
                      file: file, line: line)
        return target
    }

    private func shoot(_ name: String) {
        let screenshot = XCUIScreen.main.screenshot()
        // Always attach: on a physical device the runner cannot write to the
        // host path, but attachments export from the result bundle.
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        guard let directory = shotDirectory else { return }
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        try? screenshot.pngRepresentation.write(to: directory.appendingPathComponent("\(name).png"))
    }

    // MARK: touches

    private func tapNormalized(_ vector: CGVector, file: StaticString = #filePath, line: UInt = #line) {
        // the SDK has no `XCUIApplication.tap(at:)`
        app.coordinate(withNormalizedOffset: vector).tap()
    }

    /// Raw touch at an element's centre — real hit-testing through the overlay.
    private func touch(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        let frame = element.frame
        let screen = app.frame
        XCTAssertGreaterThan(frame.height, 0, "element '\(element)' has no frame", file: file, line: line)
        tapNormalized(
            CGVector(dx: (frame.midX - screen.minX) / screen.width, dy: (frame.midY - screen.minY) / screen.height),
            file: file, line: line
        )
    }

    /// Root ⇄ root through the native bar. The confirmed route must come back
    /// through the shared policy, and re-tapping the same tab must not stack.
    private func select(_ route: String, file: StaticString = #filePath, line: UInt = #line) {
        tab(route).tap()
        waitFor("selected", equals: route, file: file, line: line)
        XCTAssertTrue(tab(route).isSelected, "\(route) must report the selected trait", file: file, line: line)
        tab(route).tap()
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.5))
        XCTAssertEqual(field("selected"), route, file: file, line: line)
    }

    private var sandboxMenu: XCUIElement { compose("Sandbox menu") }

    /// Opens the Compose sandbox menu (a raw touch right above the capsule).
    @discardableResult
    private func openSandboxMenu(file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        touch(waitCompose("Sandbox menu"), file: file, line: line)
        let row = waitCompose("Sandbox: lock", file: file, line: line)
        return row
    }

    private func sandbox(_ row: String, file: StaticString = #filePath, line: UInt = #line) {
        openSandboxMenu(file: file, line: line)
        touch(waitCompose(row), file: file, line: line)
    }

    /// No tab is present in any form — visual, hit-test or accessibility.
    private func tabHomeGone(file: StaticString = #filePath, line: UInt = #line) {
        for route in ["home", "rates", "converter", "account"] {
            XCTAssertFalse(tab(route).exists, "nav.\(route) must not exist while chrome is hidden", file: file, line: line)
        }
    }

    private func focusAmountField() {
        // Compose's BasicTextField is exposed as a TextView
        touch(waitCompose("0.00"))
    }

    /// Dismiss the keyboard like the real app: tap non-input content (focus sink).
    private func dismissKeyboard() {
        tapNormalized(CGVector(dx: 0.5, dy: 0.14))
    }

    /// Frame of an element once it stopped moving: a Compose fling keeps
    /// scrolling after `swipeUp()` returns, and a stale frame would send the
    /// touch to empty space.
    private func settledFrame(_ element: XCUIElement) -> CGRect {
        var last = element.exists ? element.frame : .zero
        for _ in 0..<12 {
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.25))
            let next = element.exists ? element.frame : last
            if abs(next.minY - last.minY) < 0.5 && next.height == last.height { return next }
            last = next
        }
        return last
    }

    /// Moves Compose content with a slow press-and-drag (no inertia). A full
    /// `swipeUp()` travels a variable distance — 200–650 pt in a run — and
    /// overshoots the target band.
    private func dragContent(by dy: CGFloat) {
        let screen = app.frame
        let amount = max(-380, min(380, dy))
        let startX = screen.width / 2
        let startY = amount >= 0 ? screen.midY + 190 : screen.midY - 190
        app.coordinate(withNormalizedOffset: .zero)
            .withOffset(CGVector(dx: startX, dy: startY - screen.minY))
            .press(
                forDuration: 0.1,
                thenDragTo: app.coordinate(withNormalizedOffset: .zero)
                    .withOffset(CGVector(dx: startX, dy: startY - amount - screen.minY)),
                withVelocity: .slow,
                thenHoldForDuration: 0.3
            )
    }

    /// Compose drops the label of nodes scrolled fully out of view: reveal
    /// (page-long screens) by scrolling until the label appears.
    private func reveal(_ label: String, file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        let target = compose(label)
        if target.waitForExistence(timeout: 2) { return target }
        for _ in 0..<8 {
            dragContent(by: 380)
            _ = settledFrame(target)
            if target.exists { return target }
        }
        XCTFail("Compose control '\(label)' not found even after scrolling", file: file, line: line)
        return target
    }

    /// Scrolls a Compose control into the clear band (below the header and
    /// readout, above the capsule when it is shown), then returns it.
    @discardableResult
    private func scrollToCompose(_ label: String, file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        var target = reveal(label, file: file, line: line)
        for _ in 0..<8 {
            let frame = settledFrame(target)
            let bandBottom = bar.exists ? bar.frame.minY - 8 : app.frame.maxY - 40
            if frame.minY > 150 && frame.maxY < bandBottom { return target }
            dragContent(by: frame.midY - (150 + bandBottom) / 2)
            target = compose(label)
        }
        XCTFail("Compose control '\(label)' could not be scrolled into view", file: file, line: line)
        return target
    }

    /// Taps a real Compose control (Account → Appearance), scrolling to it.
    private func tapCompose(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        touch(scrollToCompose(label, file: file, line: line), file: file, line: line)
    }

    /// Palette choices are 2×2 preview cards, and "Dinarly" also names the page
    /// title: pick the labelled preview NEAREST the Summer preview instead of
    /// assuming one row.
    private func tapPalette(_ name: String, file: StaticString = #filePath, line: UInt = #line) {
        let summer = scrollToCompose("Summer", file: file, line: line)
        let anchor = settledFrame(summer)
        func distance(_ element: XCUIElement) -> CGFloat {
            let frame = element.frame
            return hypot(frame.midX - anchor.midX, frame.midY - anchor.midY)
        }
        let candidates = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", name))
            .allElementsBoundByIndex
        let preview = candidates.min { distance($0) < distance($1) }
        XCTAssertTrue(preview.map { distance($0) < 320 } ?? false,
                      "no '\(name)' palette preview near the Summer preview", file: file, line: line)
        touch(preview!, file: file, line: line)
    }

    /// The host was never remounted: exactly one Compose controller for this
    /// process, and still the first host generation. Guards every test that
    /// must observe one continuous host (a DEBUG trigger exists — a stray tap
    /// on it once produced a vacuous pass).
    private func assertHostUntouched(file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(field("gen"), "0", "unexpected host remount", file: file, line: line)
        XCTAssertEqual(field("ctrlTotal"), "1", "unexpected extra Compose controller", file: file, line: line)
        XCTAssertEqual(field("ctrl"), "1", file: file, line: line)
    }

    /// The visible label of a tab (the button's text child).
    private func tabLabel(_ route: String) -> XCUIElement { tab(route).staticTexts.firstMatch }

    /// Line height of the tab labels at the default text size, pinned by
    /// `testGlassRenders…` (`.caption2`).
    private static let defaultLabelLineHeight: CGFloat = 13

    /// Labels grow with the text size and stay inside their lens.
    private func assertLabels(file: StaticString = #filePath, line: UInt = #line) {
        for route in ["home", "rates", "converter", "account"] {
            let label = tabLabel(route)
            XCTAssertTrue(label.waitForExistence(timeout: 5), "no visible label on nav.\(route)", file: file, line: line)
            let text = label.frame
            let lens = tab(route).frame
            XCTAssertGreaterThan(text.height, Self.defaultLabelLineHeight * 1.4,
                                 "\(route) label did not grow with the text size (\(text.height) pt)", file: file, line: line)
            XCTAssertLessThanOrEqual(text.maxX, lens.maxX + 0.5, "\(route) label overflows its lens", file: file, line: line)
            XCTAssertGreaterThanOrEqual(text.minX, lens.minX - 0.5, "\(route) label overflows its lens", file: file, line: line)
        }
    }

    /// Touches that reached Compose content inside the capsule's footprint.
    private func underGlassTaps() -> Int {
        guard let label = compose("Under-glass taps").label.components(separatedBy: ": ").last,
              let count = Int(label.trimmingCharacters(in: .whitespaces)) else { return -1 }
        return count
    }

    // MARK: glass over Compose content + touch routing

    func testGlassRendersOverScrollingComposeAndRoutesTouches() {
        XCTAssertEqual(field("material"), expectedAutoMaterial, "auto must pick the design's renderer for this OS")
        assertTargets()
        XCTAssertTrue(tab("home").isSelected)
        XCTAssertEqual(field("selected"), "home")
        // baseline for the large-text growth check (`.caption2` line height)
        for route in ["home", "rates", "converter", "account"] {
            XCTAssertEqual(tabLabel(route).frame.height, Self.defaultLabelLineHeight, accuracy: 1.5,
                            "\(route) label baseline drifted; update defaultLabelLineHeight")
        }
        // design reference geometry: 354 × 62, 10 pt above the 34 pt safe area
        XCTAssertEqual(bar.frame.width, 354, accuracy: 1)
        XCTAssertEqual(bar.frame.height, 62, accuracy: 1)
        XCTAssertEqual(bar.frame.maxY, app.frame.maxY - 44, accuracy: 1)
        XCTAssertEqual(field("barH"), "62", "measured height must reach the bridge")

        shoot("01-home-glass")
        app.swipeUp()
        shoot("02-home-scrolled-under-glass")

        select("rates")
        shoot("03-rates-probe-top")
        // scroll the probe card under the capsule: digits/swatches must blur, not bleed through the labels
        app.swipeUp()
        shoot("04-rates-scrolled-under-glass")
        app.swipeDown()

        // pass-through beside the capsule: the Compose sandbox chip sits just
        // above the capsule's trailing end and must still take its own taps
        openSandboxMenu()
        dismissKeyboard() // any tap on content closes the menu
        select("account")
        select("converter")
        select("home")
    }

    private func assertTargets(file: StaticString = #filePath, line: UInt = #line) {
        for route in ["home", "rates", "converter", "account"] {
            XCTAssertTrue(tab(route).exists, "missing native tab \(route)", file: file, line: line)
            XCTAssertGreaterThanOrEqual(tab(route).frame.height, 44, "\(route) target below 44 pt", file: file, line: line)
            XCTAssertGreaterThanOrEqual(tab(route).frame.width, 44, "\(route) target below 44 pt", file: file, line: line)
        }
    }

    /// Touches on the capsule stay on the chrome; touches beside it reach
    /// the Compose content underneath. Measured with a sandbox-only Compose
    /// strip behind the bar that counts the touches it receives.
    func testTouchesOnCapsuleStayOnChromeAndBesideItReachContent() {
        select("rates")
        XCTAssertEqual(underGlassTaps(), 0)
        let frame = bar.frame
        // a tab: the item acts, nothing leaks
        tab("account").tap()
        waitFor("selected", equals: "account")
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.6))
        XCTAssertEqual(underGlassTaps(), 0)

        // points on the capsule away from item centres: end caps + padding
        let home = tab("home").frame
        let account = tab("account").frame
        let capsulePoints = [
            CGPoint(x: frame.minX + 5, y: frame.midY),
            CGPoint(x: frame.maxX - 5, y: frame.midY),
            CGPoint(x: home.midX, y: frame.minY + 1),
            CGPoint(x: account.midX, y: frame.maxY - 1),
        ]
        assertHostUntouched()
        for point in capsulePoints {
            tapNormalized(normalized(point))
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.6))
            assertHostUntouched()
            XCTAssertEqual(underGlassTaps(), 0, "a tap on the capsule at \(point) leaked into content")
        }

        // Observation, not a requirement: SwiftUI may extend a button's hit
        // area slightly beyond its frame, so a tap just outside an item can
        // still activate it. Either way it must not reach content.
        let rates = tab("rates").frame
        tab("account").tap()
        waitFor("selected", equals: "account")
        tapNormalized(normalized(CGPoint(x: rates.midX, y: rates.minY - 3)))
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.8))
        let activated = field("selected") == "rates"
        print("OBSERVATION: a tap 3 pt above the Rates item \(activated ? "activated it (SwiftUI extends button hit area)" : "did not activate it")")
        XCTAssertEqual(underGlassTaps(), 0)
        assertHostUntouched()

        // beside the capsule, same row → content (trailing side; the DEBUG
        // remount button occupies the leading edge)
        tapNormalized(normalized(CGPoint(x: app.frame.maxX - 6, y: frame.midY)))
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.8))
        XCTAssertEqual(underGlassTaps(), 1, "a tap beside the capsule did not reach content")
        // just above the capsule's top edge → content
        tapNormalized(normalized(CGPoint(x: frame.midX, y: frame.minY - 6)))
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.8))
        XCTAssertEqual(underGlassTaps(), 2, "a tap above the capsule did not reach content")
        shoot("16-touch-routing")

        // horizontal slide across the capsule: crossing an item's band
        // requests that destination through the same bridge path as a tap —
        // the readout must confirm the route, and nothing may leak to content
        let slideStart = tab("account").frame
        let slideEnd = tab("home").frame
        let screen = app.frame
        app.coordinate(withNormalizedOffset: .zero)
            .withOffset(CGVector(dx: slideStart.midX - screen.minX, dy: slideStart.midY - screen.minY))
            .press(
                forDuration: 0.15,
                thenDragTo: app.coordinate(withNormalizedOffset: .zero)
                    .withOffset(CGVector(dx: slideEnd.midX - screen.minX, dy: slideEnd.midY - screen.minY)),
                withVelocity: .slow,
                thenHoldForDuration: 0.3
            )
        waitFor("selected", equals: "home")
        XCTAssertTrue(tab("home").isSelected, "the slide's last crossing must select the destination")
        XCTAssertEqual(underGlassTaps(), 2, "the slide leaked into content")
        assertHostUntouched()
        shoot("19-slide-to-switch")
    }

    private func normalized(_ point: CGPoint) -> CGVector {
        let frame = app.frame
        return CGVector(dx: (point.x - frame.minX) / frame.width, dy: (point.y - frame.minY) / frame.height)
    }

    // MARK: chrome suppression

    func testBarHidesForKeyboardModalLockOnboardingAndPushedRoutes() {
        select("converter")
        focusAmountField()
        waitFor("visibility", equals: "KEYBOARD")
        waitBar(false)
        shoot("05-keyboard-hidden")
        dismissKeyboard()
        waitFor("visibility", equals: "VISIBLE")
        waitBar(true)

        sandbox("Sandbox: modal sheet")
        waitFor("visibility", equals: "MODAL")
        waitBar(false)
        shoot("06-modal-hidden")
        touch(waitCompose("Close sheet"))
        waitFor("visibility", equals: "VISIBLE")

        // biometric lock (simulated): the bar is gone from the hierarchy, the
        // covered app is gone from accessibility, and touches on it — the
        // former bar footprint (probe strip), the sandbox chip, mid-screen —
        // reach nothing but the scrim.
        let barFrame = bar.frame
        // former centre of the first tab: inside the old capsule, clear of
        // the DEBUG remount button on the leading edge (narrow phones)
        let homeFrame = tab("home").frame
        let chipFrame = waitCompose("Sandbox menu").frame
        let probeBeforeLock = underGlassTaps()
        sandbox("Sandbox: lock")
        waitFor("visibility", equals: "LOCKED")
        waitBar(false)
        shoot("07-lock-hidden")
        tabHomeGone()
        XCTAssertFalse(compose("Sandbox menu").exists, "covered content is still exposed to accessibility")
        XCTAssertFalse(compose("Under-glass taps").exists, "covered content is still exposed to accessibility")
        XCTAssertTrue(compose("Unlock (sandbox)").waitForExistence(timeout: 5), "the lock overlay itself must stay accessible")
        let screen = app.frame
        let lockedTaps = [
            CGPoint(x: barFrame.midX, y: barFrame.midY),
            CGPoint(x: homeFrame.midX, y: homeFrame.midY),
            CGPoint(x: chipFrame.midX, y: chipFrame.midY),
            CGPoint(x: screen.midX, y: screen.minY + screen.height * 0.45),
        ]
        for point in lockedTaps {
            tapNormalized(normalized(point))
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.4))
            XCTAssertEqual(field("visibility"), "LOCKED", "a locked touch at \(point) did something")
            assertHostUntouched()
            XCTAssertFalse(compose("Sandbox menu").exists)
        }
        touch(waitCompose("Unlock (sandbox)"))
        waitFor("visibility", equals: "VISIBLE")
        XCTAssertEqual(field("selected"), "converter")
        XCTAssertEqual(underGlassTaps(), probeBeforeLock, "a locked touch reached the content probe")

        // onboarding (the real first-use screen). Hidden chrome is absent
        // from the hierarchy, so the region is plain content again — its
        // real controls take touches there, and completing onboarding brings
        // the bar back.
        sandbox("Sandbox: onboarding")
        waitFor("visibility", equals: "ONBOARDING")
        waitBar(false)
        shoot("08-onboarding-hidden")
        tabHomeGone()
        tapCompose("Continue")
        waitFor("visibility", equals: "VISIBLE")
        waitBar(true)

        // pushed route: no competing root capsule; back restores it
        sandbox("Sandbox: push History")
        waitFor("visibility", equals: "PUSHED_ROUTE")
        waitBar(false)
        shoot("09-pushed-hidden")
        touch(waitCompose("Sandbox back"))
        waitFor("visibility", equals: "VISIBLE")
        waitBar(true)
    }

    // MARK: theme

    func testAppearanceChangesReachBothComposeAndNativeBar() {
        select("account")
        // the real Account → Appearance controls (Compose) drive shared state
        tapCompose("Light")
        waitFor("dark", equals: "0")
        shoot("10-account-light-glass")
        tapPalette("Summer")
        waitFor("palette", equals: "summer")
        select("home")
        shoot("11-home-summer-light-glass")
        select("account")
        tapCompose("Dark")
        waitFor("dark", equals: "1")
        tapPalette("Orchid")
        waitFor("palette", equals: "orchid")
        select("rates")
        shoot("12-rates-orchid-dark-glass")
        // restore defaults for the next run
        select("account")
        tapPalette("Dinarly")
        waitFor("palette", equals: "sovereign")
    }

    // MARK: accessibility

    func testLargeTextKeepsTargetsAndFitsTheBar() {
        XCTAssertTrue(bar.exists)
        let frame = bar.frame
        let screen = app.frame
        XCTAssertGreaterThanOrEqual(frame.minX, screen.minX)
        XCTAssertLessThanOrEqual(frame.maxX, screen.maxX)
        XCTAssertLessThanOrEqual(frame.maxY, screen.maxY - 20, "bar must clear the home indicator")
        XCTAssertGreaterThan(frame.height, 62, "capsule should grow with large text")
        XCTAssertEqual(field("barH"), String(Int(frame.height.rounded())), "measured height must reach the bridge")
        assertTargets()
        assertLabels()
        shoot("13-large-text")
        select("account")
        shoot("14-large-text-account")
    }

    func testRightToLeftMirrorsDestinations() {
        waitFor("selected", equals: "home")
        XCTAssertLessThan(tab("account").frame.minX, tab("home").frame.minX, "RTL must mirror the order")
        XCTAssertTrue(tab("home").isSelected)
        shoot("15-rtl-arabic")
        tab("account").tap()
        waitFor("selected", equals: "account")
        // slide back across the mirrored bar (home sits at the trailing edge
        // in RTL): the band math must mirror, or this selects the wrong item
        let slideStart = tab("account").frame
        let slideEnd = tab("home").frame
        app.coordinate(withNormalizedOffset: .zero)
            .withOffset(CGVector(dx: slideStart.midX - app.frame.minX, dy: slideStart.midY - app.frame.minY))
            .press(
                forDuration: 0.15,
                thenDragTo: app.coordinate(withNormalizedOffset: .zero)
                    .withOffset(CGVector(dx: slideEnd.midX - app.frame.minX, dy: slideEnd.midY - app.frame.minY)),
                withVelocity: .slow,
                thenHoldForDuration: 0.3
            )
        waitFor("selected", equals: "home")
        XCTAssertTrue(tab("home").isSelected, "RTL band math must mirror")
    }

    /// A phone in landscape is wider than the rail breakpoint: the shared
    /// policy reports `RAIL_LAYOUT`, the bottom bar must not compete with the
    /// rail, and rotating back restores it in the same place.
    func testRotationHandsChromeToTheRailAndBack() {
        let portrait = bar.frame
        XCUIDevice.shared.orientation = .landscapeLeft
        waitFor("visibility", equals: "RAIL_LAYOUT")
        waitBar(false)
        tabHomeGone()
        shoot("17-landscape-rail")
        XCUIDevice.shared.orientation = .portrait
        waitFor("visibility", equals: "VISIBLE")
        waitBar(true)
        assertTargets()
        // the return to portrait animates: compare against the settled frame
        let restored = settledFrame(bar)
        XCTAssertEqual(restored.minY, portrait.minY, accuracy: 1)
        XCTAssertEqual(restored.width, portrait.width, accuracy: 1)
        XCTAssertEqual(field("barH"), "62")
        select("rates")
    }

    func testAccessibilityAuditForNativeChrome() throws {
        guard #available(iOS 17.0, *) else { throw XCTSkip("audit API needs iOS 17") }
        select("rates")
        var chromeIssues: [String] = []
        try app.performAccessibilityAudit(for: .all) { issue in
            // only the product chrome (`nav.*`) is under test: Compose content
            // owns its own audit and `glass.diag` is a debug readout
            let identifier = issue.element?.identifier ?? ""
            guard identifier.hasPrefix("nav.") else { return true }
            chromeIssues.append("\(issue.auditType): \(issue.compactDescription) — \(issue.detailedDescription) [\(identifier)]")
            return true
        }
        XCTAssertTrue(chromeIssues.isEmpty, "native chrome accessibility issues:\n" + chromeIssues.joined(separator: "\n"))
    }

    // MARK: fallback renderers

    func testForcedMaterialFallbackRenders() {
        XCTAssertEqual(field("material"), "material")
        shoot("20-home-material")
        select("rates")
        app.swipeUp()
        shoot("21-rates-material")
        select("home")
    }

    func testForcedOpaqueFallbackRenders() {
        XCTAssertEqual(field("material"), "opaque")
        shoot("22-home-opaque")
    }

    func testSimulatedReduceTransparencyUsesOpaqueBacking() {
        XCTAssertEqual(field("material"), "opaque", "auto must drop transparency for Reduce Transparency")
        XCTAssertEqual(field("simRT"), "1")
        shoot("23-reduce-transparency-opaque")
    }

    /// Reduce Motion keeps the material and only removes movement: the bar
    /// must still appear, switch and hide/show (transitions snap).
    func testSimulatedReduceMotionKeepsBarFunctional() {
        XCTAssertEqual(field("simRM"), "1")
        XCTAssertEqual(field("material"), expectedAutoMaterial)
        assertTargets()
        select("rates")
        select("converter")
        focusAmountField()
        waitFor("visibility", equals: "KEYBOARD")
        dismissKeyboard()
        waitFor("visibility", equals: "VISIBLE")
        shoot("26-reduce-motion")
    }

    func testBlendVariantRenders() {
        XCTAssertEqual(field("variant"), "blend")
        assertTargets()
        shoot("24-home-blend")
        select("rates")
        app.swipeUp()
        shoot("25-rates-blend")
    }

    // MARK: lifecycle

    func testBridgeLifecycleAndSingleController() {
        XCTAssertEqual(field("ctrl"), "1", "exactly one Compose content controller")
        XCTAssertEqual(field("obs"), "1", "observer registered once with the host")
        XCTAssertEqual(field("listening"), "1")
        XCTAssertEqual(field("attached"), "1")

        // state churn: tabs, hide/show, modal
        select("rates")
        select("converter")
        focusAmountField()
        waitFor("visibility", equals: "KEYBOARD")
        dismissKeyboard()
        waitFor("visibility", equals: "VISIBLE")
        sandbox("Sandbox: modal sheet")
        touch(waitCompose("Close sheet"))
        waitFor("visibility", equals: "VISIBLE")
        select("home")

        assertHostUntouched()

        // in-process host unmount/remount: the OLD host must be torn down
        // cleanly — listener cleared, Compose handler detached, bridge
        // disposed — and the new one must be a fresh, single, working host.
        let remount = app.buttons["glass.remount"].firstMatch
        XCTAssertTrue(remount.waitForExistence(timeout: 5), "remount trigger missing")
        remount.tap()
        waitFor("gen", equals: "1")
        waitFor("visibility", equals: "VISIBLE", timeout: 90)
        waitFor("prev", equals: "1")
        waitFor("prevClean", equals: "1", timeout: 20)
        XCTAssertEqual(field("ctrl"), "1", "the new host created exactly one controller")
        XCTAssertEqual(field("ctrlTotal"), "2", "one more controller for the whole remount")
        XCTAssertEqual(field("obs"), "1")
        XCTAssertEqual(field("listening"), "1")
        XCTAssertEqual(field("attached"), "1")
        select("rates")
        // a second remount must not accumulate anything
        app.buttons["glass.remount"].firstMatch.tap()
        waitFor("gen", equals: "2")
        waitFor("visibility", equals: "VISIBLE", timeout: 90)
        waitFor("prev", equals: "2")
        waitFor("prevClean", equals: "1", timeout: 20)
        XCTAssertEqual(field("ctrlTotal"), "3")
        XCTAssertEqual(field("ctrl"), "1")
        XCTAssertEqual(field("obs"), "1")
        shoot("18-remounted-host")
        select("home")

        // background/foreground must neither re-create the controller nor re-register the observer
        XCUIDevice.shared.press(.home)
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 2))
        app.activate()
        XCTAssertTrue(app.descendants(matching: .any)["glass.diag"].firstMatch.waitForExistence(timeout: 15))
        waitFor("visibility", equals: "VISIBLE")
        XCTAssertEqual(field("gen"), "2", "foregrounding must not remount the host")
        XCTAssertEqual(field("ctrlTotal"), "3")
        XCTAssertEqual(field("ctrl"), "1")
        XCTAssertEqual(field("obs"), "1")
        XCTAssertEqual(field("listening"), "1")
        XCTAssertEqual(field("attached"), "1")
        select("account")
    }
}

/// Store-capture driver — launches the PRODUCTION app (no sandbox) and walks
/// the Option C screens, saving full-screen PNGs to `GLASS_SHOT_DIR` for the
/// App Store showcase composition. A camera, not an assertion suite:
/// navigation via the native bar's accessibility buttons and Compose labels,
/// one settled screenshot per state.
final class ShowcaseCaptureUITests: XCTestCase {

    private var app: XCUIApplication!
    private var shotDirectory: URL?

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        if let path = ProcessInfo.processInfo.environment["GLASS_SHOT_DIR"] {
            shotDirectory = URL(fileURLWithPath: path, isDirectory: true)
        }
        app.launch()
        // Fresh installs land on onboarding with defaults pre-selected
        // (EUR/GBP/MAD) — one Continue completes it; existing installs
        // skip straight to Home.
        if label("Choose your markets").waitForExistence(timeout: 8) {
            waitText("Continue", timeout: 60).tap()
        }
        // Compose's first Debug frame takes several seconds; Home is settled
        // once its headline section exists. Home restores scroll position,
        // so return to the top before the first capture.
        waitText("Market Overview", timeout: 90)
        app.swipeDown(velocity: .fast)
        app.swipeDown(velocity: .fast)
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 1.5))
    }

    override func tearDownWithError() throws {
        app?.terminate()
    }

    // MARK: camera

    private func shoot(_ name: String) {
        // let transitions/animation settle AND the framebuffer present: on a
        // long-lived simulator the presented frame can lag the composition
        // by seconds (the delta probe proved semantics-vs-pixels drift)
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 5))
        let screenshot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        guard let directory = shotDirectory else { return }
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        try? screenshot.pngRepresentation.write(to: directory.appendingPathComponent("\(name).png"))
    }

    // MARK: navigation

    private func tab(_ route: String) -> XCUIElement { app.buttons["nav.\(route)"].firstMatch }

    /// A Compose control by label (exact match wins, contains as fallback).
    private func label(_ text: String) -> XCUIElement {
        let exact = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", text))
        let loose = app.descendants(matching: .any).matching(
            NSPredicate(format: "label CONTAINS %@", text)
        )
        return exact.firstMatch.exists ? exact.firstMatch : loose.firstMatch
    }

    @discardableResult
    private func waitText(_ text: String, timeout: TimeInterval = 12) -> XCUIElement {
        let target = label(text)
        XCTAssertTrue(target.waitForExistence(timeout: timeout), "'\(text)' never appeared")
        return target
    }

    private func tap(_ element: XCUIElement) {
        let frame = element.frame
        let screen = app.frame
        app.coordinate(withNormalizedOffset: CGVector(
            dx: (frame.midX - screen.minX) / screen.width,
            dy: (frame.midY - screen.minY) / screen.height
        )).tap()
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 1.2))
    }

    private func goto(_ route: String) {
        // phone: bottom bar items carry `nav.<route>` identifiers; iPad's
        // rail items expose their localized label as contentDescription
        let byId = app.buttons["nav.\(route)"]
        if byId.waitForExistence(timeout: 3), byId.isHittable {
            byId.tap()
        } else {
            let names = ["home": "Home", "rates": "Rates",
                         "converter": "Convert", "account": "Account"]
            tap(waitText(names[route] ?? route, timeout: 10))
        }
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 1.5))
    }

    // MARK: the walk

    func testCaptureShowcaseScreens() throws {
        print("MILESTONE shot=01-home")
        try shoot("01-home")

        goto("rates")
        waitText("Search name or currency code", timeout: 20)
        // 7-day deltas trail the quotes by one fetch — wait until a change
        // value actually renders (any '+…%'/'−…%' line) instead of a blind
        // sleep, so no row shows the loading placeholder in the shot
        let anyDelta = app.staticTexts.matching(
            NSPredicate(format: "label CONTAINS '%'")
        ).firstMatch
        XCTAssertTrue(anyDelta.waitForExistence(timeout: 30), "day changes never rendered")
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 2))
        print("MILESTONE shot=02-rates")
        try shoot("02-rates")

        // metals: the gold karat grid + the silver/platinum strip
        // (design cases 01.5 / 02.2 — live precious-metal rates)
        tap(waitText("Precious metals", timeout: 10))
        waitText("24K", timeout: 20)
        RunLoop.current.run(until: Date(timeIntervalSinceNow: 2))
        print("MILESTONE shot=03-metals")
        try shoot("03-metals")
        // back to the Rates root — the bar returns for the next tab hop
        tap(waitText("Back", timeout: 10))

        goto("converter")
        Thread.sleep(forTimeInterval: 2)
        // a real typed amount reads better in a showcase than 0.00 → 0.00
        let amountField = app.textFields.firstMatch
        if amountField.waitForExistence(timeout: 8) {
            amountField.tap()
            amountField.typeText("100")
            Thread.sleep(forTimeInterval: 2.5)
        }
        print("MILESTONE shot=04-convert")
        try shoot("04-convert")

        goto("account")
        Thread.sleep(forTimeInterval: 2)
        print("MILESTONE shot=05-account")
        try shoot("05-account")

        // pushed: Rate Alerts (per-engine quota card + alert rows) — the
        // deep link is deterministic; a label tap on the Account card can
        // match elements above the row. A reinstall resets the custom-scheme
        // trust, so approve the springboard confirmation if it reappears.
        XCUIDevice.shared.system.open(URL(string: "sovereign://alerts")!)
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        if springboard.buttons["Open"].waitForExistence(timeout: 5) {
            springboard.buttons["Open"].tap()
        }
        waitText("SAVED ALERTS", timeout: 25)
        print("MILESTONE shot=06-alerts")
        try shoot("06-alerts")
        // leave the app on the pushed route — the native bar is hidden on
        // pushed pages, so there is no tab to tap home with; tearDown
        // terminates the app
    }
}
