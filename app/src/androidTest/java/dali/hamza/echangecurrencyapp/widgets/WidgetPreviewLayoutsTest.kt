package dali.hamza.echangecurrencyapp.widgets

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dali.hamza.echangecurrencyapp.R
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The launcher picker previews are real renders of the widgets (see
 * [WidgetPreviewImagesTest], which regenerates them). This checks each
 * provider's `previewImage` decodes at its entry's nominal cell — so the
 * widget list shows the widget at the size it will be placed — and writes a
 * copy to `widget-shots/` for looking at before a release.
 */
@RunWith(AndroidJUnit4::class)
class WidgetPreviewLayoutsTest {

    @Test
    fun thePickerPreviewsAreRealRendersAtTheirCells() {
        val context: Context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.getExternalFilesDir(null), "widget-shots").apply { mkdirs() }

        listOf(
            Triple("picker-small", R.drawable.widget_preview_market_small, WidgetSizeOption.SMALL),
            Triple("picker-medium", R.drawable.widget_preview_market_medium, WidgetSizeOption.MEDIUM),
            Triple("picker-large", R.drawable.widget_preview_market_large, WidgetSizeOption.LARGE),
            Triple("picker-grid", R.drawable.widget_preview_grid, WidgetSizeOption.MEDIUM),
            Triple("picker-quick", R.drawable.widget_preview_quick, WidgetSizeOption.MEDIUM),
            Triple("picker-gold", R.drawable.widget_preview_gold, WidgetSizeOption.SMALL),
        ).forEach { (name, drawable, size) ->
            val bitmap = BitmapFactory.decodeResource(context.resources, drawable)
            checkNotNull(bitmap) { "$name: the preview drawable does not decode" }
            // the preview is a fixed bitmap: its shape must match the entry's cell
            val want = size.nominal.width.value / size.nominal.height.value
            val got = bitmap.width.toFloat() / bitmap.height
            check(kotlin.math.abs(got - want) < 0.02f) {
                "$name: preview is ${bitmap.width}x${bitmap.height} (aspect $got), expected the cell's $want"
            }
            File(dir, "preview-$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
