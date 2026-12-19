package dali.hamza.echangecurrencyapp.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dali.hamza.shared.data.widgets.WidgetsRepository
import io.github.aakira.napier.Napier
import org.koin.mp.KoinPlatform
import java.util.concurrent.TimeUnit

/**
 * Keeps the WorkManager refresh aligned with the configured widget set —
 * the same shape as the rate-alerts scheduler (`RateAlertSchedulerAndroid`).
 *
 * [update] starts/stops the unique 30-min periodic fetch; [refreshNow]
 * enqueues one immediate fetch (config change, app start with stale data).
 */
object WidgetRefreshScheduler {
    private const val PERIODIC_WORK = "market-widget-refresh-periodic"
    private const val NOW_WORK = "market-widget-refresh-now"

    /** Battery-friendly default; realtime policy uses the WorkManager floor. */
    private const val INTERVAL_MINUTES = 30L
    private const val INTERVAL_REALTIME_MINUTES = 15L

    fun update(context: Context, hasWidgets: Boolean, realtime: Boolean = false) {
        val workManager = WorkManager.getInstance(context)
        if (!hasWidgets) {
            workManager.cancelUniqueWork(PERIODIC_WORK)
            workManager.cancelUniqueWork(NOW_WORK)
            return
        }
        val interval = if (realtime) INTERVAL_REALTIME_MINUTES else INTERVAL_MINUTES
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            // UPDATE: a policy change (30↔15) must replace the old schedule
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<MarketRateWidgetUpdateWorker>(interval, TimeUnit.MINUTES).build(),
        )
    }

    fun refreshNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<MarketRateWidgetUpdateWorker>().build(),
        )
    }
}

/**
 * Every widget kind, by its receiver. The manifest is the source of truth
 * for which instances belong to which widget — `getGlanceIds(WidgetClass)`
 * is not: Glance resolves it from a persisted "receiver → widget class
 * name" map, and in release builds those names are R8's.
 */
internal object WidgetKinds {

    private const val TAG = "WidgetKinds"

    private val receivers: List<Class<out GlanceAppWidgetReceiver>> = listOf(
        MarketRateCardWidgetReceiver::class.java,
        MarketMediumWidgetReceiver::class.java,
        MarketLargeWidgetReceiver::class.java,
        MarketGridWidgetReceiver::class.java,
        QuickConvertWidgetReceiver::class.java,
        GoldWidgetReceiver::class.java,
    )

    /** Each kind with the ids of its placed instances. */
    fun instances(context: Context): List<Pair<GlanceAppWidget, IntArray>> {
        val manager = AppWidgetManager.getInstance(context)
        return receivers.map { receiver ->
            // the receiver's own widget, as the manifest pairs them
            val widget = receiver.getDeclaredConstructor().newInstance().glanceAppWidget
            widget to manager.getAppWidgetIds(ComponentName(context, receiver))
        }
    }

    /** Whether any widget is placed. */
    fun hasInstances(context: Context): Boolean = instances(context).any { it.second.isNotEmpty() }

    /** Re-render every placed instance with its own widget; one failing instance never stops the rest. */
    suspend fun renderAll(context: Context) {
        val glanceManager = GlanceAppWidgetManager(context)
        instances(context).forEach { (widget, ids) ->
            ids.forEach { id ->
                runCatching { widget.update(context, glanceManager.getGlanceIdBy(id)) }.onFailure { error ->
                    Napier.w(tag = TAG, throwable = error) {
                        "render of ${widget.javaClass.simpleName} on instance $id failed"
                    }
                }
            }
        }
    }
}

/**
 * One pass: shared [WidgetsRepository.refreshSnapshots] (one live-rates call
 * per distinct base), then re-render every placed widget instance with its
 * own widget ([WidgetKinds]).
 */
class MarketRateWidgetUpdateWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val koin = KoinPlatform.getKoin() ?: return Result.failure()
        val repository = runCatching { koin.get<WidgetsRepository>() }.getOrNull()
            ?: return Result.failure()
        return runCatching {
            repository.refreshSnapshots()
            WidgetKinds.renderAll(applicationContext)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
