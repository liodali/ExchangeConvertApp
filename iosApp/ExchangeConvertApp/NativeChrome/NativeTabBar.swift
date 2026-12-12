import SharedKMP
import SwiftUI
import UIKit

/// Geometry from `design/ui-design.fig`, page C
/// ("iOS — Liquid Glass material study" + "10 / iOS material rules & fallbacks").
/// 354 × 62 pt capsule, 84 × 50 pt lens, ≥ 44 pt targets, 10 pt above the
/// safe area. Sizes are a reference, not a constant: text scaling and the
/// available width can change them (the bar reports its real height back).
enum GlassMetrics {
    static let lensWidth: CGFloat = 84
    static let lensHeight: CGFloat = 50
    static let lensSpacing: CGFloat = 2
    static let capsuleInset: CGFloat = 6
    static let floatGap: CGFloat = 10
    static let sideMargin: CGFloat = 10
    static let minimumTarget: CGFloat = 44
    // Design reference sizes are 18 pt icons / 10 pt labels (Inter Regular).
    // The bar renders them with SEMANTIC text styles instead of fixed
    // point sizes, so Dynamic Type scales the text on the system's curves:
    // `.body` ≈ 17 pt for the symbol, `.caption2` ≈ 11 pt for the label.
}

/// One primary destination as delivered by the shared policy.
struct GlassTab: Identifiable {
    let route: String
    let label: String

    var id: String { route }

    /// Platform-native glyphs (the shared bar uses Material icons on Android).
    var systemImage: String {
        switch route {
        case "home": return "house"
        case "rates": return "chart.bar"
        case "converter": return "arrow.left.arrow.right"
        case "account": return "person"
        default: return "circle"
        }
    }
}

extension Color {
    /// `0xAARRGGBB` as delivered by the shared bridge (Compose `Color.toArgb()`).
    init(argb: Int64) {
        self.init(
            .sRGB,
            red: CGFloat((argb >> 16) & 0xFF) / 255,
            green: CGFloat((argb >> 8) & 0xFF) / 255,
            blue: CGFloat(argb & 0xFF) / 255,
            opacity: CGFloat((argb >> 24) & 0xFF) / 255
        )
    }
}

/// Native compact navigation for iOS. Rendered only while the shared policy
/// reports `VISIBLE`; when hidden it leaves the hierarchy entirely, so it is
/// neither hit-testable nor visible to assistive technology.
///
/// Selection is never optimistic: a tap requests a route and the bar follows
/// the next confirmed snapshot from the shared back stack.
///
/// The Dynamic Type cap lives HERE, outside the content: `@ScaledMetric`
/// lens sizes are read from the environment, so a clamp applied any deeper
/// would scale the text but let the capsule balloon at accessibility sizes.
struct NativeTabBar: View {
    @ObservedObject var model: GlassChromeModel
    /// Width offered by the host (capsule must fit inside minus its margins).
    let availableWidth: CGFloat

    var body: some View {
        NativeTabBarContent(model: model, availableWidth: availableWidth)
            // Labels grow with the user's text size, capped so the capsule
            // stays a navigation bar; VoiceOver reads full labels regardless.
            .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }
}

private struct NativeTabBarContent: View {
    @ObservedObject var model: GlassChromeModel
    /// Width offered by the host (capsule must fit inside minus its margins).
    let availableWidth: CGFloat

    @Environment(\.accessibilityReduceTransparency) private var systemReduceTransparency
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion
    @Environment(\.layoutDirection) private var layoutDirection
    @ScaledMetric(relativeTo: .caption2) private var scaledLensHeight: CGFloat = GlassMetrics.lensHeight
    @ScaledMetric(relativeTo: .caption2) private var scaledLensWidth: CGFloat = GlassMetrics.lensWidth
    /// The bar's own width, read by the slide gesture's band math.
    @State private var barWidth: CGFloat = 0
    /// Item band the current slide already requested; each band requests once.
    @State private var slideIndex: Int = -1
    /// Lens while a slide is in progress (see slideGesture).
    @State private var slideTracking: LensTracking?
    /// Lens while a pointer (trackpad, simulator mouse) hovers the capsule:
    /// the selection lens follows the pointer, as the native tab bar's does,
    /// and springs back onto the selected item when the pointer leaves.
    @State private var hoverTracking: LensTracking?
    /// Where the lens and the finger were when the slide began: the lens then
    /// travels by the finger's displacement, so it never jumps at the start.
    @State private var slideOriginLeft: CGFloat = 0
    @State private var slideOriginX: CGFloat = 0

    private var visible: Bool { model.snapshot?.isVisible == true }
    private var reduceTransparency: Bool { systemReduceTransparency || model.reduceTransparency }
    private var reduceMotion: Bool { systemReduceMotion || model.reduceMotion }

    /// Grows with text size, never below the 44 pt target, never wider than
    /// four lenses inside the capsule on the current window.
    private var lensWidth: CGFloat {
        let intrinsic = availableWidth
            - 2 * GlassMetrics.sideMargin
            - 2 * GlassMetrics.capsuleInset
            - 3 * GlassMetrics.lensSpacing
        return max(GlassMetrics.minimumTarget, min(scaledLensWidth, intrinsic / 4))
    }

    private var lensHeight: CGFloat {
        max(GlassMetrics.minimumTarget, scaledLensHeight)
    }

    var body: some View {
        Group {
            if let snapshot = model.snapshot, snapshot.isVisible {
                bar(for: snapshot)
                    .padding(.horizontal, GlassMetrics.sideMargin)
                    .transition(
                        reduceMotion
                            ? AnyTransition.opacity
                            : AnyTransition.move(edge: .bottom).combined(with: .opacity)
                    )
            }
        }
        .animation(reduceMotion ? nil : .spring(response: 0.4, dampingFraction: 0.85), value: visible)
    }

    // MARK: renderers

    private func bar(for snapshot: NativeBarSnapshot) -> some View {
        let material = GlassChromePolicy.material(
            requested: model.style,
            reduceTransparency: reduceTransparency
        )
        let tabs = Self.tabs(for: snapshot)
        let tint = Color(argb: snapshot.tintArgb)
        let muted = Color(argb: snapshot.mutedArgb)
        return Group {
            switch material {
            case .liquidGlass:
                #if compiler(>=6.2)
                if #available(iOS 26.0, *) {
                    LiquidGlassTabBar(
                        tabs: tabs,
                        selectedIndex: Self.selectedIndex(tabs, snapshot: snapshot),
                        lensTracking: slideTracking ?? hoverTracking,
                        lensWidth: lensWidth,
                        lensHeight: lensHeight,
                        tint: tint,
                        muted: muted,
                        variant: model.variant,
                        reduceMotion: reduceMotion,
                        onSelect: { model.select($0) }
                    )
                } else {
                    fallbackBar(snapshot: snapshot, tabs: tabs, material: .material, tint: tint, muted: muted)
                }
                #else
                fallbackBar(snapshot: snapshot, tabs: tabs, material: .material, tint: tint, muted: muted)
                #endif
            case .material, .opaque:
                fallbackBar(snapshot: snapshot, tabs: tabs, material: material, tint: tint, muted: muted)
            }
        }
        // The bar follows the RESOLVED in-app appearance. Only this subtree is
        // overridden — never the window — so Compose's System mode keeps
        // following the device while the bar follows the app palette/mode.
        .environment(\.colorScheme, snapshot.isDark ? .dark : .light)
        // Reduce Motion: no liquid morphs or springs anywhere in the bar.
        .transaction { transaction in
            if reduceMotion { transaction.animation = nil }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("nav.bar")
        .accessibilityLabel("Primary navigation")
        // Horizontal slide across the capsule: crossing into an item's band
        // requests that destination — the same bridge path a tap takes, so
        // the lens still follows only the CONFIRMED snapshot. A quick flick
        // over one boundary is the degenerate case. Taps are unaffected: the
        // gesture needs 12 pt of travel and buttons win for taps.
        .gesture(slideGesture(tabs: tabs))
        .pointerHover { location in
            guard let location, barWidth > 0 else {
                hoverTracking = nil
                return
            }
            var x = location.x
            if layoutDirection == .rightToLeft { x = barWidth - x }
            hoverTracking = LensTracking(
                x: Self.lensLeadingEdge(pointerX: x, barWidth: barWidth, lensWidth: lensWidth),
                animated: true
            )
        }
        .background(measurement)
    }

    /// iOS 15–25 material capsule and the opaque (Reduce Transparency) backing.
    private func fallbackBar(
        snapshot: NativeBarSnapshot,
        tabs: [GlassTab],
        material: GlassChromeMaterial,
        tint: Color,
        muted: Color
    ) -> some View {
        let selectedIndex = Self.selectedIndex(tabs, snapshot: snapshot)
        return HStack(spacing: GlassMetrics.lensSpacing) {
            ForEach(tabs.indices, id: \.self) { index in
                NativeTabItem(
                    tab: tabs[index],
                    isSelected: index == selectedIndex,
                    tint: tint,
                    muted: muted
                ) { model.select(tabs[index].route) }
                .frame(width: lensWidth, height: lensHeight)
                .background(
                    Group {
                        if index == selectedIndex {
                            GlassSelectionLens(tint: tint)
                        }
                    }
                )
            }
        }
        .padding(GlassMetrics.capsuleInset)
        .background(
            material == .opaque
                ? AnyShapeStyle(Color(argb: snapshot.surfaceArgb))
                : AnyShapeStyle(.regularMaterial),
            in: Capsule()
        )
        // specular hairline in dark, dark hairline in light (design tokens)
        .overlay(Capsule().strokeBorder(Color(argb: snapshot.edgeArgb), lineWidth: 1))
        .contentShape(Capsule())
        // The capsule's padding and the 2 pt gaps are chrome, not content:
        // swallow taps there instead of leaking them to the list underneath.
        .onTapGesture { }
    }

    /// Reports the capsule's real height so shared content reserves exactly
    /// the clearance it needs (grows with large text).
    private var measurement: some View {
        GeometryReader { geometry in
            Color.clear
                .onAppear {
                    model.reportBarHeight(geometry.size.height)
                    barWidth = geometry.size.width
                }
                .onChange(of: geometry.size.height) { model.reportBarHeight($0) }
                .onChange(of: geometry.size.width) { barWidth = $0 }
        }
    }

    /// One slide = at most one request per item band, equal bands across the
    /// capsule (the ≤ ~7 pt disagreement with the true lens edges at the
    /// boundaries is far under a fingertip). Requests go through the bridge
    /// exactly like taps; nothing here is optimistic.
    ///
    /// The claim rule matters on real hardware: once a touch travels 12 pt,
    /// this gesture takes it and the button's tap cancels. So a touch that
    /// never left its starting band and barely moved is delivered here as the
    /// tap it meant to be — adding the slide must make taps strictly more
    /// reliable, never less (device run finding: a jittery tap was swallowed).
    private func slideGesture(tabs: [GlassTab]) -> some Gesture {
        DragGesture(minimumDistance: 12)
            .onChanged { drag in
                // vertical intent (scroll) is not ours
                guard barWidth > 0, abs(drag.translation.width) > abs(drag.translation.height) else { return }
                var x = drag.location.x
                if layoutDirection == .rightToLeft { x = barWidth - x }
                x = min(max(x, 0), barWidth - 0.01)
                // the lens travels with the finger for the whole slide
                if slideIndex == -1 {
                    slideOriginLeft = CGFloat(model.snapshot.map { Self.selectedIndex(tabs, snapshot: $0) } ?? 0)
                        * (lensWidth + GlassMetrics.lensSpacing)
                    var startX = drag.startLocation.x
                    if layoutDirection == .rightToLeft { startX = barWidth - startX }
                    slideOriginX = min(max(startX, 0), barWidth)
                }
                let maxLeft = max(0, barWidth - 2 * GlassMetrics.capsuleInset - lensWidth)
                slideTracking = LensTracking(
                    x: min(max(slideOriginLeft + (x - slideOriginX), 0), maxLeft),
                    animated: false
                )
                let index = Int(x / (barWidth / CGFloat(max(1, tabs.count))))
                guard (0..<tabs.count).contains(index), index != slideIndex else { return }
                slideIndex = index
                UISelectionFeedbackGenerator().selectionChanged()
                model.select(tabs[index].route)
            }
            .onEnded { drag in
                // release: the lens springs onto the confirmed selection
                defer {
                    slideIndex = -1
                    slideTracking = nil
                }
                guard slideIndex == -1, barWidth > 0 else { return }
                // claimed but never crossed a band: a sloppy TAP, not a slide
                let travel = hypot(drag.translation.width, drag.translation.height)
                guard travel < 24 else { return }
                var x = drag.startLocation.x
                if layoutDirection == .rightToLeft { x = barWidth - x }
                x = min(max(x, 0), barWidth - 0.01)
                let index = Int(x / (barWidth / CGFloat(max(1, tabs.count))))
                if (0..<tabs.count).contains(index) {
                    model.select(tabs[index].route)
                }
            }
    }

    // MARK: helpers

    private static func tabs(for snapshot: NativeBarSnapshot) -> [GlassTab] {
        snapshot.routes.enumerated().map { index, route in
            GlassTab(
                route: route,
                label: index < snapshot.labels.count ? snapshot.labels[index] : route
            )
        }
    }

    private static func selectedIndex(_ tabs: [GlassTab], snapshot: NativeBarSnapshot) -> Int {
        tabs.firstIndex { $0.route == snapshot.selectedRoute } ?? 0
    }

    /// Lens leading edge that centres the lens on a point of the capsule
    /// (given in leading-based coordinates), kept inside the capsule.
    private static func lensLeadingEdge(pointerX: CGFloat, barWidth: CGFloat, lensWidth: CGFloat) -> CGFloat {
        let maxLeft = max(0, barWidth - 2 * GlassMetrics.capsuleInset - lensWidth)
        return min(max(pointerX - GlassMetrics.capsuleInset - lensWidth / 2, 0), maxLeft)
    }
}

private extension View {
    /// Continuous pointer hover (trackpad, simulator mouse). Needs iOS 16;
    /// a no-op on iOS 15, and a touch never fires it.
    @ViewBuilder
    func pointerHover(_ handler: @escaping (CGPoint?) -> Void) -> some View {
        if #available(iOS 16.0, *) {
            onContinuousHover { phase in
                switch phase {
                case .active(let location): handler(location)
                case .ended: handler(nil)
                @unknown default: handler(nil)
                }
            }
        } else {
            self
        }
    }
}

/// Selected lens of a destination: a faint palette tint with a hairline —
/// shape as well as colour, so selection survives colour-blindness. A plain
/// translucent fill on purpose: it sits on the one glass layer (the capsule).
/// A *second*, nested tinted glass rendered as an opaque pill that hid the
/// item underneath (spike finding).
struct GlassSelectionLens: View {
    let tint: Color

    var body: some View {
        Capsule()
            .fill(tint.opacity(0.22))
            .overlay(Capsule().strokeBorder(tint.opacity(0.55), lineWidth: 1))
    }
}

/// One destination: icon over label, ≥ 44 pt, selected by shape + colour,
/// exposed to VoiceOver as a selected/unselected tab button.
struct NativeTabItem: View {
    let tab: GlassTab
    let isSelected: Bool
    let tint: Color
    let muted: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 2) {
                Image(systemName: tab.systemImage)
                    .font(.system(.body).weight(.medium))
                    .flipsForRightToLeftLayoutDirection(true)
                Text(tab.label)
                    .font(.system(.caption2))
                    .lineLimit(1)
                    // only a last resort for long translations; never enough
                    // to cancel the growth the user asked for
                    .minimumScaleFactor(0.85)
            }
            .foregroundStyle(isSelected ? tint : muted)
            // The whole lens is the button: its hit area and accessibility
            // frame fill the frame the parent proposes (≥ 44 pt), not just
            // the icon + label.
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(tab.label))
        .accessibilityAddTraits(isSelected ? [.isSelected] : [])
        .accessibilityIdentifier("nav.\(tab.route)")
        .simultaneousGesture(TapGesture().onEnded {
            UISelectionFeedbackGenerator().selectionChanged()
        })
    }
}
