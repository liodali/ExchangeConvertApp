import Combine
import Foundation
import SharedKMP

/// Requested chrome style. `auto` follows the design's rule set; the others
/// force a renderer so the non-glass fallbacks can be exercised on any OS.
enum GlassChromeStyle: String {
    case auto
    case liquidGlass
    case material
    case opaque
}

/// The renderers the policy chooses between.
enum GlassChromeMaterial: String {
    /// iOS 26+ native SwiftUI Liquid Glass (`glassEffect`).
    case liquidGlass
    /// iOS 15–25: system material capsule.
    case material
    /// Reduce Transparency (and the forced style): opaque palette backing.
    case opaque
}

/// How the iOS 26 capsule is composed (comparison aid for the spike).
enum GlassVariant: String {
    /// Design-faithful: one glass capsule (354×62) with a tinted glass
    /// selection lens (84×50) sliding inside it.
    case nested
    /// Apple-canonical: four glass lenses fused by `GlassEffectContainer`;
    /// the selected lens carries the tint.
    case blend
}

enum GlassSDK {
    /// True when this toolchain ships the iOS 26 SwiftUI glass API
    /// (`#if compiler(>=6.2)`, i.e. Xcode 26+). An older toolchain — e.g. an
    /// Xcode Cloud image before 26 — still compiles the material/opaque
    /// renderers; availability guards alone do not make an old SDK compile.
    static let liquidGlass: Bool = {
        #if compiler(>=6.2)
        return true
        #else
        return false
        #endif
    }()

    /// Liquid Glass is renderable on this OS with this toolchain.
    static var liquidGlassAvailable: Bool {
        guard liquidGlass else { return false }
        #if compiler(>=6.2)
        if #available(iOS 26.0, *) { return true }
        #endif
        return false
    }
}

enum GlassChromePolicy {
    /// Design rules (page C, "10 / iOS material rules & fallbacks"):
    /// iOS 26+ → native Liquid Glass; older iOS → stable material; Reduce
    /// Transparency → opaque backing on every OS.
    static func material(
        requested: GlassChromeStyle,
        reduceTransparency: Bool,
        liquidGlassAvailable: Bool = GlassSDK.liquidGlassAvailable
    ) -> GlassChromeMaterial {
        switch requested {
        case .material:
            return .material
        case .opaque:
            return .opaque
        case .liquidGlass:
            // forced for review on glass-capable systems only
            return liquidGlassAvailable ? .liquidGlass : .material
        case .auto:
            if reduceTransparency { return .opaque }
            return liquidGlassAvailable ? .liquidGlass : .material
        }
    }
}

/// Owner of the one and only bridge instance for a hosting scope.
///
/// Lifecycle: created with the SwiftUI root (`@StateObject`), the same
/// `bridge` is handed to the Compose content controller and to the native
/// bar, the observer is registered on appear and removed on disappear, and
/// `deinit` disposes the bridge (dropping the observer and any handler the
/// Compose host installed). Nothing here can recreate the Compose controller.
final class GlassChromeModel: ObservableObject {

    let bridge = NativeNavigationBridge()
    let style: GlassChromeStyle
    let variant: GlassVariant
    /// Host generation: 0 for the first host, +1 for every in-process remount.
    let generation: Int
    /// Simulated accessibility settings for screenshot runs (OR'ed with the
    /// live system values; the diagnostics readout marks them "sim").
    let simReduceTransparency: Bool
    let simReduceMotion: Bool

    /// nil until the shared policy reports a known state — the bar stays
    /// hidden, so lock/onboarding can never flash a tab bar at launch.
    @Published private(set) var snapshot: NativeBarSnapshot?
    @Published private(set) var controllerCreations = 0
    @Published private(set) var observerRegistrations = 0
    @Published private(set) var isObserving = false
    @Published private(set) var barHeight: CGFloat = 0

    /// Process-wide count of Compose content controllers any host created
    /// (one per host; a remount legitimately adds one). Lives here, not in a
    /// host: the DEBUG sandbox host is not compiled into Release builds, and
    /// this component must build without it.
    private(set) static var totalControllerCreations = 0

    /// DEBUG: bridges of torn-down hosts, kept alive on purpose so a remount
    /// can be checked — the old bridge must end with no listener, no handler
    /// and `isDisposed`.
    private(set) static var retiredBridges: [NativeNavigationBridge] = []

    /// True when every retired bridge ended clean.
    static var retiredBridgesClean: Bool {
        retiredBridges.allSatisfy { $0.isDisposed && !$0.isAttached && $0.listener == nil }
    }

    init(
        style: GlassChromeStyle = .auto,
        variant: GlassVariant = .nested,
        generation: Int = 0,
        simReduceTransparency: Bool = false,
        simReduceMotion: Bool = false
    ) {
        self.style = style
        self.variant = variant
        self.generation = generation
        self.simReduceTransparency = simReduceTransparency
        self.simReduceMotion = simReduceMotion
    }

    // MARK: observer (host lifecycle)

    func startObserving() {
        guard !isObserving else { return }
        isObserving = true
        observerRegistrations += 1
        // weak: the bridge (owned here) must not keep the model alive
        bridge.listener = { [weak self] snapshot in
            self?.receive(snapshot)
        }
        // anything the shared host published before this observer existed
        if let current = bridge.snapshot {
            receive(current)
        }
    }

    func stopObserving() {
        guard isObserving else { return }
        bridge.listener = nil
        isObserving = false
    }

    /// Kotlin calls this on the main thread; hop defensively anyway.
    private func receive(_ snapshot: NativeBarSnapshot) {
        if Thread.isMainThread {
            self.snapshot = snapshot
        } else {
            DispatchQueue.main.async { self.snapshot = snapshot }
        }
    }

    // MARK: renderer → shared navigation

    /// A native tap is only a request; the shared back stack confirms it.
    func select(_ route: String) {
        bridge.select(route: route)
    }

    func reportBarHeight(_ height: CGFloat) {
        guard height > 0, abs(height - barHeight) > 0.5 else { return }
        barHeight = height
        bridge.reportBarHeight(heightDp: Double(height))
    }

    func noteControllerCreated() {
        controllerCreations += 1
        Self.totalControllerCreations += 1
    }

    var reduceTransparency: Bool { simReduceTransparency }
    var reduceMotion: Bool { simReduceMotion }

    /// Compact machine-readable state for the diagnostics readout / UI tests.
    /// `sys*` are the live accessibility settings SwiftUI reports; `sim*` the
    /// launch-time overrides; `material` is what actually renders for them.
    func diagnosticsValue(
        systemReduceTransparency: Bool = false,
        systemReduceMotion: Bool = false
    ) -> String {
        let snapshot = snapshot
        let reduceTransparency = systemReduceTransparency || simReduceTransparency
        let material = GlassChromePolicy.material(
            requested: style,
            reduceTransparency: reduceTransparency
        )
        return [
            "gen=\(generation)",
            "ctrl=\(controllerCreations)",
            "ctrlTotal=\(Self.totalControllerCreations)",
            "prev=\(Self.retiredBridges.count)",
            "prevClean=\(Self.retiredBridgesClean ? 1 : 0)",
            "obs=\(observerRegistrations)",
            "listening=\(isObserving ? 1 : 0)",
            "attached=\(bridge.isAttached ? 1 : 0)",
            "material=\(material.rawValue)",
            "style=\(style.rawValue)",
            "variant=\(variant.rawValue)",
            "dark=\(snapshot?.isDark == true ? 1 : 0)",
            "palette=\(snapshot?.paletteId ?? "-")",
            "selected=\(snapshot?.selectedRoute ?? "-")",
            "visibility=\(snapshot?.visibility ?? "-")",
            "barH=\(Int(barHeight.rounded()))",
            "sysRT=\(systemReduceTransparency ? 1 : 0)",
            "sysRM=\(systemReduceMotion ? 1 : 0)",
            "simRT=\(simReduceTransparency ? 1 : 0)",
            "simRM=\(simReduceMotion ? 1 : 0)",
            "sdk=\(GlassSDK.liquidGlass ? 1 : 0)",
        ].joined(separator: ";")
    }

    deinit {
        bridge.dispose()
        Self.retiredBridges.append(bridge)
    }
}
