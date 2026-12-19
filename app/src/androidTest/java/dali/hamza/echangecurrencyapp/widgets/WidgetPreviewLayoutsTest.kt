package dali.hamza.echangecurrencyapp.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dali.hamza.echangecurrencyapp.R
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.roundToInt

/**
 * Inflates the market widget's three picker previews — what the launcher's
 * widget list shows — at their nominal cells and writes a PNG of each to
 * the app's external files dir (`widget-shots/`), so they can be looked at
 * before a release. The previews are plain layouts: a software draw is the
 * truth for them.
 */
@RunWith(AndroidJUnit4::class)
class WidgetPreviewLayoutsTest {

    @Test
    fun thePickerPreviewsInflate() {
        val context: Context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val dir = File(context.getExternalFilesDir(null), "widget-shots").apply { mkdirs() }
        val inflater = LayoutInflater.from(context)

        listOf(
            Triple("picker-small", R.layout.market_widget_small_preview, WidgetSizeOption.SMALL),
            Triple("picker-medium", R.layout.market_widget_medium_preview, WidgetSizeOption.MEDIUM),
            Triple("picker-large", R.layout.market_widget_large_preview, WidgetSizeOption.LARGE),
            Triple("picker-loading", R.layout.market_rate_card_loading, WidgetSizeOption.SMALL),
        ).forEach { (name, layout, size) ->
            val width = (size.nominal.width.value * density).roundToInt()
            val height = (size.nominal.height.value * density).roundToInt()
            val view = inflater.inflate(layout, null, false)
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, width, height)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(dir, "preview-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            checkView(view)
        }
    }

    /** Nothing in a preview may reach outside it. */
    private fun checkView(view: View) {
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                val child = view.getChildAt(index)
                check(child.right <= view.width && child.bottom <= view.height) {
                    "${child.javaClass.simpleName} reaches (${child.left},${child.top})..(${child.right},${child.bottom}) of ${view.width} x ${view.height}"
                }
                checkView(child)
            }
        }
    }
}
