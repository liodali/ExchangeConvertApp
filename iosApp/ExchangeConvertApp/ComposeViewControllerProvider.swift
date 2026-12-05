import SwiftUI
import SharedKMP

/// Hosts the shared Compose Multiplatform UI (see shared/src/iosMain/.../MainViewController.kt).
///
/// The Kotlin framework `shared` is built by the ExchangeConvertApp scheme
/// pre-action (`:shared:embedAndSignAppleFrameworkForXcode`) and re-exported
/// through the local Swift package `SharedKMP`.
struct ComposeViewControllerProvider: UIViewControllerRepresentable {
    /// When provided, the shared shell binds it and hides its own Compose
    /// compact bar — the SwiftUI overlay in this file's caller draws the bar.
    var navigationBridge: NativeNavigationBridge? = nil

    func makeUIViewController(context: Context) -> UIViewController {
        let controller = MainViewControllerKt.MainViewController(
            serverURL: ExchangeSecrets.apiHost,
            navigationBridge: navigationBridge,
        )
        // Compose's first frame can take several seconds in Debug builds —
        // paint the Sovereign canvas (Option C slate #121A1D) from the very
        // first UIKit frame so the window never flashes the old black or white
        // while Compose warms up.
        controller.view.backgroundColor = UIColor(
            red: 0x12 / 255.0, green: 0x1A / 255.0, blue: 0x1D / 255.0, alpha: 1
        )
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
        // Static composition; state lives inside the shared ViewModel.
    }
}
