package dali.hamza.echangecurrencyapp.widgets

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dali.hamza.shared.data.widgets.WidgetSnapshotStore
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_ELEMENTS
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLayoutPlan
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the real single-market widget — RemoteViews and all — through an
 * AppWidgetHostView at launcher cell sizes, for both looks and for the
 * element combinations the config sheet can produce, and checks three
 * things about every one: what was drawn is what the plan said, nothing
 * sticks out of the widget, and Glance could compose it at all. This is
 * where Glance composition errors surface; no JVM test can see them.
 *
 * Binding a widget is a launcher's privilege (`BIND_APPWIDGET`), which the
 * shell holds: the test adopts the shell's permission for the one call.
 * It needs Android 10 or later; elsewhere every case is skipped, not failed.
 * The fixtures go in only after the app's own refresh worker has had its
 * run, so live rates never stand in for them. A PNG of each case is written
 * to the app's external files dir (`widget-shots/`) for looking at.
 */
@RunWith(AndroidJUnit4::class)
class MarketWidgetRenderTest {

    @get:Rule
    val compose: ComposeContentTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val shots = mutableListOf<Pair<String, Bitmap>>()

    private lateinit var host: AppWidgetHost

    /** Every widget this run bound — deleted at the end. */
    private val allocated = mutableListOf<Int>()

    /**
     * One instance per look stays bound for the whole run. Placing the first
     * instance of a look enables its provider, which starts the app's
     * refresh worker; every later instance then enables and starts nothing.
     */
    private val keptAlive = mutableSetOf<Boolean>()

    private val everything = WidgetElement.entries

    private val snapshot = WidgetSnapshot(
        base = "USD",
        quote = "EUR",
        rate = 1.0834,
        prevClose = 1.0801,
        fetchedAt = System.currentTimeMillis(),
    )

    /** A month that rises with two dips and ends on the snapshot's rate. */
    private val series = WidgetSeries(
        base = "USD",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = List(30) { index ->
            val t = index / 29.0
            WidgetSeriesPoint(
                day = "2026-11-" + (index + 1).toString().padStart(2, '0'),
                rate = 1.0420 + (snapshot.rate - 1.0420) * t + 0.0030 * sin(index * 0.9),
            )
        },
        fetchedAt = System.currentTimeMillis(),
    )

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
        saveShots()
    }

    @Test
    fun aCardKeepsItsOriginalLook() = render("card-original", wave = false, DEFAULT_WIDGET_ELEMENTS, 110, 110)

    @Test
    fun aRoomyCardShowsEverything() = render("card-all-150", wave = false, everything, 150, 150)

    @Test
    fun aSmallCardDropsTheLeastUsefulAdditions() = render("card-all-110", wave = false, everything, 110, 110)

    @Test
    fun aWideCardLaysItsChartOut() =
        render("card-chart-wide", wave = false, listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW), 250, 110)

    @Test
    fun theCompactTypeOnlyAddsTheChart() = render("card-all-compact", wave = false, everything, 80, 110)

    @Test
    fun aChartWithoutASeriesIsLeftOut() =
        render("card-chart-no-series", wave = false, listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), 150, 150, series = null)

    @Test
    fun aWaveKeepsItsOriginalLook() = render("wave-original", wave = true, DEFAULT_WIDGET_ELEMENTS, 110, 110)

    @Test
    fun aSmallWaveOnlyHasItsCircle() = render("wave-all-110", wave = true, everything, 110, 110)

    @Test
    fun aRoomyWaveShowsMore() = render("wave-all-150", wave = true, everything, 150, 150)

    // A Pixel launcher's 2×2 is two cells wide and two rows tall — about
    // 130 × 220 dp, the shape most 2×2 widgets really get.
    @Test
    fun aPixelSizedCellShowsEverythingOnTheCard() = render("card-all-pixel", wave = false, everything, 130, 220)

    @Test
    fun aPixelSizedCellShowsEverythingInTheWave() = render("wave-all-pixel", wave = true, everything, 130, 220)

    @Test
    fun aRunningWidgetFollowsTheStoreWithoutBeingAskedToRender() {
        val id = bind(wave = false, DEFAULT_WIDGET_ELEMENTS)
        val hostView = show(wave = false, id, 150, 150, "follows-store")
        val koin = KoinPlatform.getKoin()
        val repository = koin.get<WidgetsRepository>()
        val store = koin.get<WidgetSnapshotStore>()
        val config = repository.configs().single { it.id == id.toString() }

        // the user picks another pair in the sheet: the store changes, and no
        // one asks this running widget for a render
        store.saveSnapshots(listOf(snapshot.copy(quote = "GBP", rate = 0.8123, prevClose = 0.8100)))
        repository.saveConfig(config.copy(quote = "GBP"))

        val followed = awaitTexts(hostView) { it.take(2) == listOf("USD/GBP", "0.81230") }
        assertTrue(
            "a running composition must re-read the store when it is written — last it drew ${describe(hostView)}",
            followed,
        )
    }

    @Test
    fun theConfigSheetShowsTheElementsAndItsPreview() {
        val id = bind(wave = false, everything)
        val intent = Intent(context, MarketRateWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        ActivityScenario.launch<MarketRateWidgetConfigActivity>(intent).use { scenario ->
            SystemClock.sleep(1_500)
            shot("config-sheet")
            // the elements sit below the pair; bring them into view
            instrumentation.uiAutomation.executeShellCommand("input swipe 540 1900 540 900 400").close()
            SystemClock.sleep(900)
            shot("config-sheet-scrolled")
            scenario.onActivity { it.finish() }
        }
    }

    /** What the widget drew, and the plan it had to follow. */
    private class Drawn(val root: View, val plan: WidgetLayoutPlan)

    private fun Drawn.views(): List<View> = flatten(root)
    private fun Drawn.texts(): List<String> = views().filterIsInstance<TextView>().map { it.text.toString() }

    private fun render(
        name: String,
        wave: Boolean,
        elements: List<WidgetElement>,
        widthDp: Int,
        heightDp: Int,
        series: WidgetSeries? = this.series,
    ) {
        val id = bind(wave, elements, series)
        val config = KoinPlatform.getKoin().get<WidgetsRepository>().configs().single { it.id == id.toString() }
        val visual = if (wave) MarketRateVisual.WAVE else MarketRateVisual.CARD
        val plan = marketWidgetPlan(
            config = config,
            snapshot = snapshot,
            series = series,
            size = DpSize(widthDp.dp, heightDp.dp),
            fontScale = context.resources.configuration.fontScale,
            visual = visual,
        )

        val hostView = show(wave, id, widthDp, heightDp, name)

        val drawn = Drawn(hostView, plan)
        val texts = drawn.texts()
        val seen = "$name ${sizesOf(id)}"
        shot(name, hostView)

        assertEquals("$seen: the pair and the rate come first", listOf("USD/EUR", "1.0834"), texts.take(2))
        assertEquals("$seen: nothing may stick out of the widget\n${describe(hostView)}", "", overflow(hostView))
        // every render carries one full-size image for its background layer;
        // the wave's blob and the chart are one image each
        assertEquals(
            "$seen: images are the background layer, the wave's blob and the chart",
            1 + (if (wave) 1 else 0) + (if (plan.hasChart) 1 else 0),
            drawn.views().count { it is ImageView },
        )
        assertEquals("$seen: the chip follows the plan", WidgetElement.DAY_CHANGE in plan.visible, texts.any { it.endsWith("%") })
        assertEquals("$seen: the inverse rate follows the plan", WidgetElement.INVERSE_RATE in plan.visible, "1 EUR = 0.92302 USD" in texts)
        assertEquals("$seen: the high and low follow the plan", WidgetElement.PERIOD_HIGH_LOW in plan.visible, texts.any { it.startsWith("H ") })
    }

    /**
     * Put an already bound widget on screen in a cell of this size, ask for a
     * render, and wait until it drew its pair. The first render puts the
     * configured content up; the second makes sure a render that was still
     * in flight from before the fixtures went in has not replaced it.
     */
    private fun show(wave: Boolean, id: Int, widthDp: Int, heightDp: Int, name: String): AppWidgetHostView {
        val visual = if (wave) MarketRateVisual.WAVE else MarketRateVisual.CARD
        val manager = AppWidgetManager.getInstance(context)
        val info = manager.getAppWidgetInfo(id)
        lateinit var hostView: AppWidgetHostView
        compose.runOnUiThread {
            hostView = host.createView(context, id, info)
            hostView.setAppWidget(id, info)
            // A launcher's host view insets the widget by the framework's default
            // padding and reports the size of what is left; drop the padding so
            // the cell this test reports is the area the widget draws in.
            hostView.setPadding(0, 0, 0, 0)
        }
        compose.setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFEDE9E4)),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { hostView },
                    modifier = Modifier.size(widthDp.dp, heightDp.dp),
                )
            }
        }
        compose.waitForIdle()
        // say exactly what cell this is; the widget composes for it
        manager.updateAppWidgetOptions(id, cell(widthDp, heightDp))

        var configured = false
        repeat(RENDERS) {
            push(visual, id)
            configured = configured || awaitConfigured(hostView)
            SystemClock.sleep(800)
        }
        assertTrue("$name: the widget never showed its pair — last it drew ${describe(hostView)}", configured)
        return hostView
    }

    /** Bind one widget of the look and give it everything it needs. Skips where the host may not bind. */
    private fun bind(wave: Boolean, elements: List<WidgetElement>, series: WidgetSeries? = this.series): Int {
        val koin = KoinPlatform.getKoin()
        val repository = koin.get<WidgetsRepository>()
        val store = koin.get<WidgetSnapshotStore>()

        if (wave !in keptAlive) {
            allocateAndBind(wave)
            keptAlive += wave
            // placing the first instance started the app's refresh worker; let
            // its run land before the fixtures go in
            awaitQuiet(repository, store)
        }

        val id = allocateAndBind(wave)
        repository.saveConfig(
            WidgetConfig(
                id = id.toString(),
                type = if (wave) WidgetType.MARKET_WAVE else WidgetType.MARKET_CARD,
                base = "USD",
                quote = "EUR",
                elements = elements,
                chartRange = WidgetChartRange.ONE_MONTH,
            ),
        )
        store.saveSnapshots(listOf(snapshot))
        store.saveSeries(listOfNotNull(series))
        return id
    }

    private fun allocateAndBind(wave: Boolean): Int {
        val outcome = IntArray(2)
        compose.runOnUiThread {
            val id = host.allocateAppWidgetId()
            val receiver = if (wave) MarketRateWidgetReceiver::class.java else MarketRateCardWidgetReceiver::class.java
            val bound = bindIfEnabled(id, ComponentName(context, receiver))
            outcome[0] = id
            outcome[1] = if (bound) 1 else 0
        }
        val id = outcome[0]
        assumeTrue("this host was not allowed to bind the widget", outcome[1] == 1)
        allocated += id
        return id
    }

    /**
     * `AppWidgetManager.bindAppWidgetIdIfAllowed` under the shell's
     * `BIND_APPWIDGET`, which is what a launcher binds with. `false` where
     * that is not granted.
     */
    private fun bindIfEnabled(id: Int, provider: ComponentName): Boolean {
        assumeTrue("adopting the shell's permissions needs Android 10", Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
        return try {
            AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(id, provider)
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    /**
     * Wait for the refresh worker's run to land, so that it does not
     * overwrite the fixtures afterwards. An emptied store that fills up
     * again is that run; one that stays empty means the worker never ran or
     * could not fetch — over either way.
     */
    private fun awaitQuiet(repository: WidgetsRepository, store: WidgetSnapshotStore) {
        store.saveSnapshots(emptyList())
        val deadline = SystemClock.uptimeMillis() + 12_000
        while (repository.readSnapshotsForPairs().isEmpty() && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(250)
        }
        SystemClock.sleep(1_000)
    }

    /** Ask the widget for a fresh render with what the store holds now. */
    private fun push(visual: MarketRateVisual, id: Int) {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        runBlocking { widgetOf(visual).update(context, glanceId) }
    }

    /** Wait until the widget's texts satisfy [test]; `false` if they never do. */
    private fun awaitTexts(hostView: AppWidgetHostView, test: (List<String>) -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            val texts = runCatching { flatten(hostView).filterIsInstance<TextView>().map { it.text.toString() } }
            if (texts.getOrDefault(emptyList()).let(test)) return true
            SystemClock.sleep(200)
        }
        return false
    }

    /** Wait until the configured content is up; `false` if it never is. */
    private fun awaitConfigured(hostView: AppWidgetHostView): Boolean {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            val up = runCatching {
                // a TextView's text is a SpannableString — never equal to a String
                flatten(hostView).filterIsInstance<TextView>().any { it.text.toString() == "USD/EUR" }
            }
            if (up.getOrDefault(false)) return true
            SystemClock.sleep(200)
        }
        return false
    }

    /** What the widget is told its cell is — for the failure messages. */
    private fun sizesOf(id: Int): String {
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
        return "the widget plans for ${smallestWidgetSize(options)}; options " +
            "w ${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}..${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)} " +
            "h ${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)}..${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)}dp"
    }

    /** The cell as an Android 12+ host reports it: minimum and maximum in dp, and the exact size in dp too. */
    private fun cell(widthDp: Int, heightDp: Int): Bundle = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        putParcelableArrayList(
            AppWidgetManager.OPTION_APPWIDGET_SIZES,
            arrayListOf(android.util.SizeF(widthDp.toFloat(), heightDp.toFloat())),
        )
    }

    private fun widgetOf(visual: MarketRateVisual) = if (visual == MarketRateVisual.WAVE) MarketRateWidget() else MarketRateCardWidget()

    private fun flatten(view: View): List<View> {
        val out = mutableListOf<View>()
        collect(view, out)
        return out
    }

    private fun collect(view: View, out: MutableList<View>) {
        out += view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) collect(view.getChildAt(index), out)
        }
    }

    /** One line per view of the laid-out widget: class, text, size and place in dp. Read on the main thread. */
    private fun describe(hostView: AppWidgetHostView): String {
        lateinit var lines: List<String>
        compose.runOnUiThread {
            val density = context.resources.displayMetrics.density
            fun dp(px: Int): String = "%.1f".format(px / density)
            lines = mutableListOf()
            fun walk(view: View, depth: Int, left: Int, top: Int) {
                val l = left + view.left
                val t = top + view.top
                val text = (view as? TextView)?.text?.toString()?.let { " '$it'" }.orEmpty()
                lines += "${"  ".repeat(depth)}${view.javaClass.simpleName}$text ${dp(view.width)}x${dp(view.height)} " +
                    "@(${dp(l)},${dp(t)})..(${dp(l + view.width)},${dp(t + view.height)})"
                if (view is ViewGroup) {
                    for (index in 0 until view.childCount) walk(view.getChildAt(index), depth + 1, l, t)
                }
            }
            walk(hostView, 0, 0, 0)
        }
        return lines.joinToString("\n", prefix = "\n", postfix = "\n")
    }

    /** The views that reach outside the widget; empty when everything fits. Read on the main thread. */
    private fun overflow(hostView: AppWidgetHostView): String {
        lateinit var outside: List<String>
        compose.runOnUiThread {
            outside = mutableListOf()
            fun walk(view: View, left: Int, top: Int) {
                val l = left + view.left
                val t = top + view.top
                val r = l + view.width
                val b = t + view.height
                if (l < 0 || t < 0 || r > hostView.width || b > hostView.height) {
                    outside += "${view.javaClass.simpleName} reaches ($l,$t)..($r,$b) of ${hostView.width}x${hostView.height}px"
                }
                if (view is ViewGroup) {
                    for (index in 0 until view.childCount) walk(view.getChildAt(index), l, t)
                }
            }
            walk(hostView, 0, 0)
        }
        return outside.joinToString("; ")
    }

    /**
     * A widget, drawn from its own host view into a bitmap with a little air
     * around it — whatever else is on screen at the time.
     */
    private fun shot(name: String, of: AppWidgetHostView) {
        val air = (10 * context.resources.displayMetrics.density).roundToInt()
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            bitmap = Bitmap.createBitmap(of.width + 2 * air, of.height + 2 * air, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(WALLPAPER)
            canvas.save()
            canvas.translate(air.toFloat(), air.toFloat())
            of.draw(canvas)
            canvas.restore()
        }
        shots += name to bitmap
    }

    /** The whole screen, for the config sheet. */
    private fun shot(name: String) {
        instrumentation.uiAutomation.takeScreenshot()?.let { shots += name to it }
    }

    private fun saveShots() {
        if (shots.isEmpty()) return
        val dir = File(context.getExternalFilesDir(null), "widget-shots").apply { mkdirs() }
        shots.forEachIndexed { index, (name, bitmap) ->
            File(dir, "%02d-%s.png".format(index + 1, name)).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private companion object {
        /** Any id no launcher host uses. */
        const val HOST_ID = 0x4D15

        /** How often a case asks for a render before it is judged. */
        const val RENDERS = 2

        /** A light wallpaper behind the widget in the captures. */
        const val WALLPAPER = 0xFFEDE9E4.toInt()
    }
}
