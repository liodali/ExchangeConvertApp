package dali.hamza.echangecurrencyapp.widgets

import android.content.ComponentName
import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetSizeClass
import kotlin.math.roundToInt

/**
 * The market widget as the launcher lists it: one entry per size, so the
 * picker shows what each looks like and a widget lands at the size chosen.
 * All three are drawn by [MarketRateCardWidget] — the cell decides the
 * arrangement — and share the config sheet.
 */
enum class WidgetSizeOption(
    /** The entry's cells on the launcher. */
    val columns: Int,
    val rows: Int,
    /** The cell the entry is designed and previewed for, in dp. */
    val nominal: DpSize,
) {
    /** 2×2: what an amount buys and the day change. */
    SMALL(2, 2, DpSize(130.dp, 150.dp)),

    /** 4×2: the chart — or the quick amounts — beside the texts. */
    MEDIUM(4, 2, DpSize(250.dp, 150.dp)),

    /** 4×4: everything stacked under a header. */
    LARGE(4, 4, DpSize(250.dp, 400.dp)),
    ;

    private val receiverClass: Class<out GlanceAppWidgetReceiver>
        get() = when (this) {
            SMALL -> MarketRateCardWidgetReceiver::class.java
            MEDIUM -> MarketMediumWidgetReceiver::class.java
            LARGE -> MarketLargeWidgetReceiver::class.java
        }

    /** The picker entry's provider. */
    fun provider(context: Context): ComponentName = ComponentName(context, receiverClass)

    /** The arrangement a cell of this size gets. */
    val sizeClass: WidgetSizeClass
        get() = WidgetLayout.sizeClassOf(
            widthDp = nominal.width.value.roundToInt(),
            contentHeightDp = nominal.height.value.roundToInt() - 2 * WidgetLayout.PADDING_VERTICAL_DP,
        )

    companion object {
        /** The size a provider paints — one of the market sizes, else null. */
        fun ofProvider(providerClassName: String?): WidgetSizeOption? =
            entries.firstOrNull { size -> providerClassName?.endsWith(size.receiverClass.simpleName.orEmpty()) == true }

        /** The entry whose arrangement a cell gets. */
        fun ofSizeClass(sizeClass: WidgetSizeClass): WidgetSizeOption = entries.first { it.sizeClass == sizeClass }
    }
}
