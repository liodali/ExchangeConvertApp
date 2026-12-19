package dali.hamza.echangecurrencyapp.widgets

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dali.hamza.shared.data.widgets.WidgetSnapshotStore
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_ELEMENTS
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.mp.KoinPlatform

/**
 * A widget kind must never be drawn onto another kind's instance. It once
 * was — a Quick Convert widget turned into the markets grid after an app
 * update — because the refresh pass asked Glance which instances belong to
 * a widget class, and Glance answers that from a persisted map of receiver
 * → widget class *name* that an update can leave pointing at the wrong
 * class. The pass now pairs each receiver with its own widget from the
 * manifest ([WidgetKinds]); this pins that.
 *
 * Binding a widget is the launcher's privilege; the test adopts the shell's
 * `BIND_APPWIDGET` for the one call (Android 10+, else skipped).
 */
@RunWith(AndroidJUnit4::class)
class WidgetKindsTest {

    @get:Rule
    val compose: ComposeContentTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val allocated = mutableListOf<Int>()
    private lateinit var host: AppWidgetHost

    @Before
    fun startListening() {
        compose.runOnUiThread {
            host = AppWidgetHost(context, HOST_ID)
            host.startListening()
        }
    }

    @After
    fun stopListening() {
        compose.runOnUiThread {
            if (::host.isInitialized) {
                allocated.forEach { host.deleteAppWidgetId(it) }
                host.stopListening()
            }
        }
    }

    @Test
    fun instancesArePairedWithTheirReceiversOwnWidget() {
        val quick = bind(QuickConvertWidgetReceiver::class.java)
        val grid = bind(MarketGridWidgetReceiver::class.java)
        val card = bind(MarketRateCardWidgetReceiver::class.java)

        val kinds = WidgetKinds.instances(context)

        assertTrue(kinds.any { (widget, ids) -> widget is QuickConvertWidget && quick in ids })
        assertTrue(kinds.any { (widget, ids) -> widget is MarketGridWidget && grid in ids })
        assertTrue(kinds.any { (widget, ids) -> widget is MarketRateCardWidget && card in ids })
        assertFalse("a Quick Convert instance is never the grid's", kinds.any { (widget, ids) -> widget is MarketGridWidget && quick in ids })
    }

    @Test
    fun theRefreshPassRendersEachInstanceWithItsOwnWidget() {
        val koin = KoinPlatform.getKoin()
        val repository = koin.get<WidgetsRepository>()
        val store = koin.get<WidgetSnapshotStore>()

        val card = bind(MarketRateCardWidgetReceiver::class.java)
        val quick = bind(QuickConvertWidgetReceiver::class.java)
        val grid = bind(MarketGridWidgetReceiver::class.java)
        repository.saveConfig(
            WidgetConfig(id = card.toString(), base = "USD", quote = "EUR", elements = DEFAULT_WIDGET_ELEMENTS),
        )
        repository.saveConfig(
            WidgetConfig(id = quick.toString(), type = WidgetType.QUICK_CONVERT, base = "USD", quote = "EUR"),
        )
        store.saveSnapshots(
            listOf(WidgetSnapshot(base = "USD", quote = "EUR", rate = 1.0834, prevClose = 1.0801, fetchedAt = System.currentTimeMillis())),
        )

        val views = show(card to (130 to 204), quick to (250 to 110), grid to (250 to 110))
        val cardView = views.getValue(card)
        val quickView = views.getValue(quick)
        val gridView = views.getValue(grid)
        // one pass, retried like a launcher's own re-render would — the app's
        // refresh worker may be mid-pass over the same instances
        repeat(RENDERS) {
            runBlocking { WidgetKinds.renderAll(context) }
            SystemClock.sleep(800)
        }

        assertTrue("the market card shows its pair — last it drew ${texts(cardView)}\n${describe(cardView)}", await(cardView) { "USD to EUR" in it })
        assertTrue(
            "quick convert must stay quick convert — last it drew ${texts(quickView)}",
            await(quickView) { "AMOUNT" in it && "MARKETS" !in it },
        )
        assertTrue(
            "the grid must stay the grid — last it drew ${texts(gridView)}",
            await(gridView) { "AMOUNT" !in it && it.any { t -> t == "MARKETS" || "Market Preferences" in t } },
        )
    }

    /** Bind one widget of a kind. Skips where the host may not bind. */
    private fun bind(receiver: Class<*>): Int {
        val outcome = IntArray(2)
        compose.runOnUiThread {
            val id = host.allocateAppWidgetId()
            outcome[0] = id
            outcome[1] = if (bindIfEnabled(id, ComponentName(context, receiver))) 1 else 0
        }
        val id = outcome[0]
        assumeTrue("this host was not allowed to bind the widget", outcome[1] == 1)
        allocated += id
        return id
    }

    private fun bindIfEnabled(id: Int, provider: ComponentName): Boolean {
        assumeTrue("adopting the shell's permissions needs Android 10", Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
        return try {
            AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(id, provider)
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    /** Put bound widgets on screen, each in a cell of its size. */
    private fun show(vararg widgets: Pair<Int, Pair<Int, Int>>): Map<Int, AppWidgetHostView> {
        val manager = AppWidgetManager.getInstance(context)
        lateinit var views: Map<Int, AppWidgetHostView>
        compose.runOnUiThread {
            views = widgets.associate { (id, _) ->
                val info = manager.getAppWidgetInfo(id)
                host.createView(context, id, info).also { view ->
                    view.setAppWidget(id, info)
                    view.setPadding(0, 0, 0, 0)
                }.let { id to it }
            }
        }
        compose.setContent {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                widgets.forEach { (id, size) ->
                    AndroidView(
                        factory = { views.getValue(id) },
                        modifier = Modifier.size(size.first.dp, size.second.dp),
                    )
                }
            }
        }
        compose.waitForIdle()
        widgets.forEach { (id, size) ->
            manager.updateAppWidgetOptions(
                id,
                Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, size.first)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, size.first)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, size.second)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, size.second)
                },
            )
        }
        return views
    }

    /** One line per view of a laid-out widget: class, text, size in dp. Read on the main thread. */
    private fun describe(view: View): String {
        lateinit var lines: List<String>
        compose.runOnUiThread {
            val density = context.resources.displayMetrics.density
            lines = mutableListOf()
            fun walk(v: View, depth: Int) {
                val text = (v as? TextView)?.text?.toString()?.let { " '$it'" }.orEmpty()
                lines += "${"  ".repeat(depth)}${v.javaClass.simpleName}$text ${(v.width / density).toInt()}x${(v.height / density).toInt()}dp"
                if (v is ViewGroup) for (index in 0 until v.childCount) walk(v.getChildAt(index), depth + 1)
            }
            walk(view, 0)
        }
        return lines.joinToString("\n")
    }

    private fun texts(view: View): List<String> {
        val out = mutableListOf<String>()
        fun collect(v: View) {
            if (v is TextView) v.text?.let { out += it.toString() }
            if (v is ViewGroup) for (index in 0 until v.childCount) collect(v.getChildAt(index))
        }
        collect(view)
        return out
    }

    /** Wait until the widget's texts satisfy [test]; `false` if it never does. */
    private fun await(view: AppWidgetHostView, test: (List<String>) -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            val drawn = runCatching {
                lateinit var t: List<String>
                compose.runOnUiThread { t = texts(view) }
                t
            }.getOrDefault(emptyList())
            if (test(drawn)) return true
            SystemClock.sleep(200)
        }
        return false
    }

    private companion object {
        /** Any id no launcher host uses. */
        const val HOST_ID = 0x4D16

        /** How often the pass runs before the instances are judged. */
        const val RENDERS = 3
    }
}
