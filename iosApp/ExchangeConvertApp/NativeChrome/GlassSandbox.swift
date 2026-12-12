//
//  GlassSandbox.swift
//  DEVELOPMENT-ONLY — Option C Phase 1 spike. This whole file is excluded
//  from Release builds: production binaries contain neither the launch flag
//  nor the sandbox host.
//
#if DEBUG
import SharedKMP
import SwiftUI

/// DEVELOPMENT-ONLY — Option C Phase 1 spike (native iOS Liquid Glass over the
/// single Compose content controller). Debug launches opt in with the
/// `-DinarlyGlassSandbox` argument or `DINARLY_GLASS_SANDBOX=1`; release
/// builds never reach the sandbox (see `ContentView`). The production shell
/// and its Compose bottom bar are untouched.
enum GlassSandboxLaunch {
    private static let rememberedKey = "dinarly.glassSandbox"

    /// `-DinarlyGlassSandbox [YES|NO]`: YES (or no value) opens the sandbox
    /// and remembers that; NO closes it and forgets it. A launch WITHOUT the
    /// argument reuses the remembered choice, so once opened from Xcode or
    /// `devicectl … -- -DinarlyGlassSandbox` the sandbox can be reopened from
    /// the Home Screen icon. Release builds never contain this code.
    static var isEnabled: Bool {
        #if DEBUG
        let arguments = ProcessInfo.processInfo.arguments
        if let index = arguments.firstIndex(of: "-DinarlyGlassSandbox") {
            let on = index + 1 >= arguments.count || arguments[index + 1] != "NO"
            UserDefaults.standard.set(on, forKey: rememberedKey)
            return on
        }
        if ProcessInfo.processInfo.environment["DINARLY_GLASS_SANDBOX"] == "1" { return true }
        return UserDefaults.standard.bool(forKey: rememberedKey)
        #else
        return false
        #endif
    }

    private static func env(_ key: String) -> String? {
        ProcessInfo.processInfo.environment[key]
    }

    /// `GLASS_SANDBOX_STYLE` = auto | liquidGlass | material | opaque
    /// (`material`/`opaque` force a non-glass renderer on any OS so the
    /// fallbacks can be reviewed without an older device).
    static var style: GlassChromeStyle {
        GlassChromeStyle(rawValue: env("GLASS_SANDBOX_STYLE") ?? "") ?? .auto
    }

    /// `GLASS_SANDBOX_VARIANT` = nested | blend (how the iOS 26 capsule is composed).
    static var variant: GlassVariant {
        GlassVariant(rawValue: env("GLASS_SANDBOX_VARIANT") ?? "") ?? .nested
    }

    /// `GLASS_SANDBOX_REDUCE_TRANSPARENCY` / `GLASS_SANDBOX_REDUCE_MOTION` = 1
    /// simulate the accessibility setting for screenshot runs; the diagnostics
    /// readout marks them `simRT`/`simRM` so they are never mistaken for the
    /// real device setting.
    static var simReduceTransparency: Bool { env("GLASS_SANDBOX_REDUCE_TRANSPARENCY") == "1" }
    static var simReduceMotion: Bool { env("GLASS_SANDBOX_REDUCE_MOTION") == "1" }
}

/// The ONE Compose content controller, created once per hosting scope. It
/// receives the bridge owned by `GlassChromeModel`; SwiftUI re-evaluations of
/// the root call only `updateUIViewController`, never a second `make`.
struct GlassSandboxComposeHost: UIViewControllerRepresentable {
    let bridge: NativeNavigationBridge
    let onCreated: () -> Void


    func makeUIViewController(context: Context) -> UIViewController {
        onCreated()
        let controller = MainViewControllerKt.GlassSandboxViewController(
            serverURL: ExchangeSecrets.apiHost,
            navigationBridge: bridge
        )
        // Compose's first frame can take seconds in Debug builds — paint the
        // canvas colour from the first UIKit frame (same as production).
        controller.view.backgroundColor = UIColor(
            red: 0x0E / 255.0, green: 0x0E / 255.0, blue: 0x0E / 255.0, alpha: 1
        )
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
        // Navigation state lives inside the shared Compose host; the native
        // bar talks to it through the bridge, never by re-creating this.
    }
}

/// Sandbox root: Compose full-bleed underneath, native bar in the bottom
/// safe-area slot on top. Only the capsule is hit-testable; everything else
/// in this stack passes touches straight through to Compose.
/// Owns the host *identity*: bumping `generation` unmounts the whole
/// `GlassSandboxRoot` (model deinit → bridge disposed, Compose host detached)
/// and mounts a fresh one with a new bridge and a new Compose controller —
/// in-process, which is the only way to observe cleanup from a UI test.
struct GlassSandboxScene: View {
    @State private var generation = 0

    var body: some View {
        ZStack(alignment: .topTrailing) {
            GlassSandboxRoot(generation: generation)
                .id(generation)
            // Where the trigger sits matters: inside the safe area (XCUITest
            // cannot hit anything in the status-bar strip), clear of the bar's
            // row (on 375 pt phones a button there overlapped the capsule's end
            // cap and a test tap remounted the host mid-test), and above the
            // band the tests scroll content controls into.
            Button {
                generation += 1
            } label: {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundStyle(.secondary)
                    .frame(width: 24, height: 24)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityIdentifier("glass.remount")
            .accessibilityLabel("Remount native host")
            .padding(.top, 7)
            .padding(.trailing, 8)
        }
    }
}

struct GlassSandboxRoot: View {
    @StateObject private var model: GlassChromeModel

    init(generation: Int) {
        _model = StateObject(wrappedValue: GlassChromeModel(
            style: GlassSandboxLaunch.style,
            variant: GlassSandboxLaunch.variant,
            generation: generation,
            simReduceTransparency: GlassSandboxLaunch.simReduceTransparency,
            simReduceMotion: GlassSandboxLaunch.simReduceMotion
        ))
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            GlassSandboxComposeHost(
                bridge: model.bridge,
                onCreated: { model.noteControllerCreated() }
            )
            .ignoresSafeArea()

            GeometryReader { geometry in
                NativeTabBar(model: model, availableWidth: geometry.size.width)
                    .padding(.bottom, GlassMetrics.floatGap)
                    .frame(
                        width: geometry.size.width,
                        height: geometry.size.height,
                        alignment: .bottom
                    )
            }
        }
        .overlay(alignment: .top) {
            GlassDiagnostics(model: model)
        }
        .onAppear { model.startObserving() }
        .onDisappear { model.stopObserving() }
    }
}

/// Compact readout of the bridge's lifecycle and the delivered state — the
/// same string is the element's accessibility value, so the UI tests assert on
/// exactly what the reviewer sees.
struct GlassDiagnostics: View {
    @ObservedObject var model: GlassChromeModel
    @Environment(\.accessibilityReduceTransparency) private var systemReduceTransparency
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion

    /// Two lines on screen; the accessibility value stays a single string.
    private var visibleReadout: String {
        readout.replacingOccurrences(of: ";dark=", with: "\ndark=")
    }

    private var readout: String {
        model.diagnosticsValue(
            systemReduceTransparency: systemReduceTransparency,
            systemReduceMotion: systemReduceMotion
        )
    }

    var body: some View {
        Text(visibleReadout)
            .font(.system(size: 9, design: .monospaced))
            .multilineTextAlignment(.center)
            .lineLimit(2)
            .minimumScaleFactor(0.6)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(.ultraThinMaterial, in: Capsule())
            // a readout, not chrome: it must never take a touch from content
            .allowsHitTesting(false)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .accessibilityIdentifier("glass.diag")
            .accessibilityValue(readout)
    }
}
#endif
