import SwiftUI
import SharedKMP

struct ContentView: View {
    var body: some View {
        #if DEBUG
        if GlassSandboxLaunch.isEnabled {
            // DEVELOPMENT-ONLY: native Liquid Glass spike (Option C Phase 1).
            // Debug launches opt in via -DinarlyGlassSandbox; release builds
            // compile the production branch below only.
            GlassSandboxScene()
        } else {
            productionContent
        }
        #else
        productionContent
        #endif
    }

    /// Shared Compose Multiplatform app (same UI code as Android) with the
    /// native Liquid Glass bar over it — the Option C shell, live.
    private var productionContent: some View {
        NativeChromeRoot()
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}
