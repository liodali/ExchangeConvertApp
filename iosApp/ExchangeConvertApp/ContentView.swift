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

    /// Shared Compose Multiplatform app (same UI code as Android).
    private var productionContent: some View {
        ComposeViewControllerProvider()
            .ignoresSafeArea()
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}
