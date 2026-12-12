#if compiler(>=6.2)
import SwiftUI

/// iOS 26 native Liquid Glass capsule (SwiftUI `glassEffect`). Nothing in here
/// is drawn by hand: the material, its backdrop sampling of the Compose
/// content underneath and its touch reaction are all the system's.
///
/// Excluded entirely on toolchains without the iOS 26 SDK; `NativeTabBar`
/// then renders the material/opaque fallbacks only.
///
/// Spike finding: the capsule is the ONLY glass layer. A tinted glass lens
/// nested inside it rendered as a flat opaque pill, so the selection lens is
/// a translucent tint drawn beneath the items.
/// The lens while a pointer or a slide drives it.
struct LensTracking: Equatable {
    /// Leading edge of the lens inside the capsule.
    var x: CGFloat
    /// Hover eases toward the pointer; a slide tracks the finger directly.
    var animated: Bool
}

@available(iOS 26.0, *)
struct LiquidGlassTabBar: View {
    let tabs: [GlassTab]
    let selectedIndex: Int
    /// Where the lens is while a pointer hovers or a slide is in progress
    /// (native-feeling direct manipulation). `nil`: the lens rests on
    /// `selectedIndex`, and springs back onto it when tracking ends.
    var lensTracking: LensTracking? = nil
    let lensWidth: CGFloat
    let lensHeight: CGFloat
    let tint: Color
    let muted: Color
    let variant: GlassVariant
    let reduceMotion: Bool
    let onSelect: (String) -> Void

    var body: some View {
        Group {
            switch variant {
            case .nested: nested
            case .blend: blend
            }
        }
        .contentShape(Capsule())
        // swallow taps on the capsule's padding/gaps (chrome, not content)
        .onTapGesture { }
    }

    // MARK: design-faithful: one capsule + a sliding tinted lens

    private var nested: some View {
        GlassEffectContainer(spacing: 24) {
            ZStack(alignment: .leading) {
                // below the items: the lens must never cover what it selects.
                // During a slide it follows the finger with no animation (a
                // spring here would make it trail the touch); every other
                // move — a tab switch, the settle when the slide ends — is
                // the design's spring.
                let lensX = lensTracking?.x
                    ?? CGFloat(selectedIndex) * (lensWidth + GlassMetrics.lensSpacing)
                GlassSelectionLens(tint: tint)
                    .frame(width: lensWidth, height: lensHeight)
                    .offset(x: lensX)
                    .animation(reduceMotion ? nil : lensAnimation, value: lensX)
                HStack(spacing: GlassMetrics.lensSpacing) {
                    ForEach(tabs.indices, id: \.self) { index in
                        item(index)
                    }
                }
            }
            .padding(GlassMetrics.capsuleInset)
            .glassEffect(.regular.interactive(), in: Capsule())
        }
    }

    /// Hover eases the lens toward the pointer; a slide tracks it directly;
    /// everything else (a tab switch, settling back) is the design's spring.
    private var lensAnimation: Animation? {
        if let tracked = lensTracking {
            return tracked.animated ? .spring(response: 0.28, dampingFraction: 0.85) : nil
        }
        return .spring(response: 0.4, dampingFraction: 0.8)
    }

    // MARK: Apple-canonical: four fused glass lenses, the selected one tinted
    // (comparison aid — a tinted glass also renders opaque, so the tint is the
    // same translucent fill as in `nested`, drawn above the pill's glass)

    private var blend: some View {
        GlassEffectContainer(spacing: 24) {
            HStack(spacing: GlassMetrics.lensSpacing) {
                ForEach(tabs.indices, id: \.self) { index in
                    item(index)
                        .frame(width: lensWidth, height: lensHeight)
                        .background(
                            Group {
                                if index == selectedIndex {
                                    GlassSelectionLens(tint: tint)
                                }
                            }
                        )
                        .glassEffect(.regular.interactive(), in: Capsule())
                }
            }
        }
    }

    private func item(_ index: Int) -> some View {
        NativeTabItem(
            tab: tabs[index],
            isSelected: index == selectedIndex,
            tint: tint,
            muted: muted
        ) { onSelect(tabs[index].route) }
        .frame(width: lensWidth, height: lensHeight)
    }
}
#endif
