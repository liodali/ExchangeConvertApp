package dali.hamza.shared

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import dali.hamza.shared.di.initSharedKoin
import dali.hamza.shared.ui.ExchangeCurrencyApp
import dali.hamza.shared.ui.IOSNativeChromeConnection
import dali.hamza.shared.ui.navigation.NativeNavigationBridge
import dali.hamza.shared.ui.sandbox.GlassSandboxApp
import dali.hamza.shared.ui.viewmodel.SharedViewModel
import platform.Foundation.NSLog
import platform.UIKit.UIViewController

/**
 * Entry point for the shared Compose Multiplatform UI on iOS.
 *
 * The Kotlin framework is consumed by iosApp through the local Swift package
 * `SharedKMP`; SwiftUI hosts this controller (see
 * iosApp/ExchangeConvertApp/ComposeViewControllerProvider.swift).
 */
fun MainViewController(
    serverURL: String,
    /** When provided, the native Liquid Glass bar replaces the Compose bar. */
    navigationBridge: NativeNavigationBridge? = null,
): UIViewController {
    val koin = initSharedKoin(serverURL = serverURL)
    return ComposeUIViewController {
        val viewModel = remember { koin.get<SharedViewModel>() }
        ExchangeCurrencyApp(
            viewModel = viewModel,
            nativeChrome = navigationBridge?.let { IOSNativeChromeConnection(it) },
        )
    }
}

/**
 * DEVELOPMENT-ONLY (Option C Phase 1 spike): the single Compose content
 * controller that lives beneath the native SwiftUI Liquid Glass bar.
 *
 * The host creates ONE [NativeNavigationBridge], passes the same instance
 * here and to the native bar, and owns its disposal — this controller never
 * recreates itself and keeps no platform chrome of its own. Reuses the
 * production Koin container and screens; the production shell is untouched.
 */
fun GlassSandboxViewController(
    serverURL: String,
    navigationBridge: NativeNavigationBridge,
): UIViewController {
    val koin = initSharedKoin(serverURL = serverURL)
    // Creation counter for the lifecycle check ("bridge cleans up observers
    // and does not recreate the Compose controller"): exactly one line per
    // process in the unified log during a session.
    NSLog("[GlassSandbox] Compose content controller created")
    return ComposeUIViewController {
        val viewModel = remember { koin.get<SharedViewModel>() }
        GlassSandboxApp(viewModel = viewModel, bridge = navigationBridge)
    }
}
