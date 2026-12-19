package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dali.hamza.shared.platform.WidgetExtras
import dali.hamza.shared.platform.WidgetKind
import dali.hamza.shared.platform.WidgetsHostBridge

/**
 * Android [WidgetsHostBridge]: pin via `requestPinAppWidget` (pair travels
 * as launch extras → the config activity prefills), reconfigure relaunches
 * the config activity directly, refresh rides the WorkManager pipeline.
 *
 * Providers cannot unplace widgets — "forget" (ViewModel) only clears the
 * stored config; the instance falls back to its "Pick a market" state.
 */
class WidgetsHostBridgeAndroid(
    private val context: Context,
) : WidgetsHostBridge {

    private val appWidgetManager: AppWidgetManager get() = AppWidgetManager.getInstance(context)

    override val canPin: Boolean
        get() = appWidgetManager.isRequestPinAppWidgetSupported

    override val canManage: Boolean = true

    override fun requestPin(kind: WidgetKind, base: String, quote: String) {
        if (!canPin) return
        val provider = ComponentName(
            context,
            when (kind) {
                // the Small entry; the other sizes go through [requestPin] below
                WidgetKind.MARKET_CARD -> MarketRateCardWidgetReceiver::class.java
                // wave widgets were retired — re-pinning falls back to the card
                WidgetKind.MARKET_WAVE -> MarketRateCardWidgetReceiver::class.java
                WidgetKind.MARKET_GRID -> MarketGridWidgetReceiver::class.java
                WidgetKind.QUICK_CONVERT -> QuickConvertWidgetReceiver::class.java
                WidgetKind.GOLD -> GoldWidgetReceiver::class.java
            },
        )
        appWidgetManager.requestPinAppWidget(provider, prefills(base, quote), null)
    }

    private fun prefills(base: String, quote: String): Bundle = Bundle().apply {
        putString(WidgetExtras.PREFILL_BASE, base)
        putString(WidgetExtras.PREFILL_QUOTE, quote)
    }

    /**
     * Ask the launcher to add a market widget of [size] — the entry the
     * in-app designer settled on. `false` when the launcher can't pin.
     */
    fun requestPin(size: WidgetSizeOption, base: String, quote: String): Boolean {
        if (!canPin) return false
        appWidgetManager.requestPinAppWidget(size.provider(context), prefills(base, quote), null)
        return true
    }

    /** The designer: the market widget's own sheet, before anything is placed. */
    override fun designMarketWidget(base: String, quote: String): Boolean {
        context.startActivity(
            Intent(context, MarketRateWidgetConfigActivity::class.java)
                .putExtra(MarketRateWidgetConfigActivity.EXTRA_DESIGN, true)
                .putExtras(prefills(base, quote))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    override fun reconfigure(id: String) {
        val appWidgetId = id.toIntOrNull() ?: return
        val intent = Intent(context, MarketRateWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override fun refreshAll() {
        WidgetRefreshScheduler.refreshNow(context)
        WidgetRefreshScheduler.update(context, hasWidgets = true)
    }

    override fun applyRefreshPolicy(realtime: Boolean) {
        WidgetRefreshScheduler.update(context, hasWidgets = true, realtime = realtime)
        if (realtime) WidgetRefreshScheduler.refreshNow(context)
    }
}
