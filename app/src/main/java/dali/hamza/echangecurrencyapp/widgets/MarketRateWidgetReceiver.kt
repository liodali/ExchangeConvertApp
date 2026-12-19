package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dali.hamza.shared.data.widgets.WidgetSnapshotStore
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.WidgetType
import org.koin.mp.KoinPlatform
import kotlin.math.roundToInt

/**
 * Shared receiver behaviour for both market-widget looks (wave + card):
 * keeps the refresh worker aligned with the widget set — first instance
 * enables the 30-min periodic fetch, last removal cancels it, deleted
 * instances drop their stored config.
 */
abstract class BaseMarketRateReceiver(
    override val glanceAppWidget: GlanceAppWidget,
) : GlanceAppWidgetReceiver() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.update(context, hasWidgets = true)
    }

    /**
     * Placed or resized. A single-market widget dragged into a larger size
     * class grows its untouched default selection to that class's defaults,
     * so a Small card resized to Medium / Large reads like them (chart, low /
     * high, quick amounts). A selection the user customised is left alone.
     */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        growDefaultElementsWithTheCell(context, appWidgetId, newOptions)
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val store = KoinPlatform.getKoin()?.let {
            runCatching { it.get<WidgetSnapshotStore>() }.getOrNull()
        } ?: return
        val removed = appWidgetIds.map { it.toString() }.toSet()
        store.saveConfigs(store.readConfigs().filterNot { it.id in removed })
        WidgetRefreshScheduler.update(context, hasWidgets = store.readConfigs().isNotEmpty())
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val hasWidgets = KoinPlatform.getKoin()
            ?.get<WidgetSnapshotStore>()?.readConfigs()?.isNotEmpty() == true
        WidgetRefreshScheduler.update(context, hasWidgets)
    }

    private fun growDefaultElementsWithTheCell(context: Context, appWidgetId: Int, options: Bundle) {
        val size = smallestWidgetSize(options)
        val now = WidgetLayout.sizeClassOf(
            widthDp = size.width.value.roundToInt(),
            contentHeightDp = size.height.value.roundToInt() - 2 * WidgetLayout.PADDING_VERTICAL_DP,
        )
        val before = ResizeMemory.last(context, appWidgetId)
        ResizeMemory.remember(context, appWidgetId, now)
        // placement reports the cell too — only a genuine resize into a larger
        // class grows the selection, and only while it is still that class's default
        if (before == null || now.ordinal <= before.ordinal) return
        val store = KoinPlatform.getKoin()?.let {
            runCatching { it.get<WidgetSnapshotStore>() }.getOrNull()
        } ?: return
        val configs = store.readConfigs()
        val config = configs.firstOrNull { it.id == appWidgetId.toString() } ?: return
        if (config.type != WidgetType.MARKET_CARD && config.type != WidgetType.MARKET_WAVE) return
        val previous = WidgetSizeClass.entries[before.ordinal]
        if (config.effectiveElements.toSet() != WidgetLayout.defaultElementsFor(previous).toSet()) return
        store.saveConfigs(
            configs.map {
                if (it.id == config.id) it.copy(elements = WidgetLayout.defaultElementsFor(now)) else it
            },
        )
    }
}

/** The size class a widget last reported, so placement is not mistaken for a resize. */
private object ResizeMemory {
    private const val PREFS = "widgets_resize"

    fun last(context: Context, appWidgetId: Int): WidgetSizeClass? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("size_$appWidgetId", -1)
            .takeIf { it >= 0 }
            ?.let { WidgetSizeClass.entries.getOrNull(it) }

    fun remember(context: Context, appWidgetId: Int, size: WidgetSizeClass) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("size_$appWidgetId", size.ordinal).apply()
    }
}

/** Wave-blob look (`RxvJn` sketch) — the widget shape is a circular wave. */

/** The market widget, Small (`prEnT` sketch): the 2×2 entry of the picker. */
class MarketRateCardWidgetReceiver : BaseMarketRateReceiver(MarketRateCardWidget())
/** The market widget, Medium: the 4×2 entry — the chart beside the texts. */
class MarketMediumWidgetReceiver : BaseMarketRateReceiver(MarketRateCardWidget())
/** The market widget, Large: the 4×4 entry — everything stacked under a header. */
class MarketLargeWidgetReceiver : BaseMarketRateReceiver(MarketRateCardWidget())

/** Markets grid (`p7ayhz` sketch) — follows Account market preferences. */
class MarketGridWidgetReceiver : BaseMarketRateReceiver(MarketGridWidget())

/** Quick convert (`GDiky` sketch) — amount presets over the cached rate. */
class QuickConvertWidgetReceiver : BaseMarketRateReceiver(QuickConvertWidget())

/** Gold spot per gram (plans/gold-section.md) — base always XAU. */
class GoldWidgetReceiver : BaseMarketRateReceiver(GoldWidget())
