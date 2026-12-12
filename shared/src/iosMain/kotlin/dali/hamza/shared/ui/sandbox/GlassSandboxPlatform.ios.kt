package dali.hamza.shared.ui.sandbox

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.writeToFile
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererContext
import platform.UIKit.UIImagePNGRepresentation

/**
 * Sandbox-only: renders the key window — Compose content AND the native glass
 * overlay, because `drawViewHierarchyInRect:afterScreenUpdates:` snapshots the
 * on-screen composition rather than the layer tree — into
 * `Documents/<fileName>`. Lets a physical-device run hand back screenshots
 * without Xcode's Devices window. Returns the absolute path, or null.
 */
@OptIn(ExperimentalForeignApi::class)
fun captureWindowSnapshot(fileName: String): String? {
    val window = UIApplication.sharedApplication.keyWindow ?: return null
    val bounds = window.bounds
    val renderer = UIGraphicsImageRenderer(bounds = bounds)
    val image = renderer.imageWithActions { _: UIGraphicsImageRendererContext? ->
        window.drawViewHierarchyInRect(bounds, afterScreenUpdates = true)
    }
    val data = UIImagePNGRepresentation(image) ?: return null
    val directories = NSSearchPathForDirectoriesInDomains(
        NSDocumentDirectory, NSUserDomainMask, true,
    )
    val documents = directories.firstOrNull() as? String ?: return null
    val path = "$documents/$fileName"
    return if (data.writeToFile(path, atomically = true)) path else null
}
