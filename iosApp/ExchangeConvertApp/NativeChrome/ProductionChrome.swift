import SwiftUI
import SharedKMP

/// Production Option C host: the shared Compose app with the native Liquid
/// Glass bar over it. One bridge, created here once, shared by both sides —
/// Kotlin binds it (publishes state, installs the select handler) and the
/// SwiftUI overlay renders the bar from the published snapshots.
///
/// Mirrors the sandbox's root without any of its dev controls: no probe, no
/// diagnostics readout, no remount trigger, no simulated states.
struct NativeChromeRoot: View {
    @StateObject private var chrome = NativeChromeController()

    var body: some View {
        ZStack(alignment: .bottom) {
            ComposeViewControllerProvider(navigationBridge: chrome.bridge)
                .ignoresSafeArea()
            GeometryReader { geometry in
                NativeTabBar(model: chrome.model, availableWidth: geometry.size.width)
                    .padding(.bottom, GlassMetrics.floatGap)
                    .frame(
                        width: geometry.size.width,
                        height: geometry.size.height,
                        alignment: .bottom
                    )
            }
        }
        .onAppear { chrome.model.startObserving() }
        .onDisappear { chrome.model.stopObserving() }
    }
}

/// Owns the one bridge and the bar model for the app's lifetime. The Compose
/// side binds `bridge` exactly once per host composition; disposal is the
/// controller's job (never the binding's).
@MainActor
final class NativeChromeController: ObservableObject {
    let model = GlassChromeModel(style: .auto, variant: .nested)

    /// The model owns the one bridge (sandbox contract); both sides — the
    /// Compose content controller and the native bar — must bind THIS
    /// instance. A second bridge here would split the conversation: Kotlin
    /// publishes to one object while the bar listens on another, and the
    /// bar never renders.
    var bridge: NativeNavigationBridge { model.bridge }
}
