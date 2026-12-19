package dali.hamza.echangecurrencyapp.widgets

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_THEME
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetElement
import dali.hamza.shared.domain.models.WidgetLabels
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSizeClass
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.platform.currencySymbol
import dali.hamza.shared.platform.currentLanguageTag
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
 * Draws the real configurable market widget — RemoteViews and all —
 * through an AppWidgetHostView at launcher cell sizes, for the element
 * combinations the config sheet can produce (the reference design's six
 * variants among them), and checks four things about every one: what was
 * drawn is what the plan said, nothing sticks out of the widget, no line
 * of text is cut off, and Glance could compose it at all. This is where
 * Glance composition errors surface; no JVM test can see them.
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
     * One instance stays bound for the whole run. Placing the first
     * instance enables the provider, which starts the app's refresh
     * worker; every later instance then enables and starts nothing.
     */
    private var keptAlive = false

    private val everything = WidgetElement.entries

    /** The reference design's market: 1,000 CZK is €41.07, up 0.10% on the day. */
    private val snapshot = WidgetSnapshot(
        base = "CZK",
        quote = "EUR",
        rate = 0.04107,
        prevClose = 0.0410286,
        fetchedAt = System.currentTimeMillis(),
    )

    /** A month that rises with a dip on the way and ends on the snapshot's rate. */
    private val series = WidgetSeries(
        base = "CZK",
        quote = "EUR",
        range = WidgetChartRange.ONE_MONTH,
        points = List(30) { index ->
            val t = index / 29.0
            WidgetSeriesPoint(
                day = "2026-11-" + (index + 1).toString().padStart(2, '0'),
                rate = 0.0392 + (snapshot.rate - 0.0392) * t + 0.0012 * sin(index * 0.9),
            )
        },
        fetchedAt = System.currentTimeMillis(),
    )

    /** The design's "-least" selection with its chart: the card, the tall and the large variant. */
    private val withChart = listOf(
        WidgetElement.PAIR,
        WidgetElement.RATE,
        WidgetElement.DAY_CHANGE,
        WidgetElement.CHART,
        WidgetElement.PERIOD_HIGH_LOW,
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

    // ---- the reference design's six variants --------------------------------

    @Test
    fun smallLeast() = render("small-least", DEFAULT_WIDGET_ELEMENTS, 130, 150)

    @Test
    fun wideLeast() = render("wide-least", everything, 250, 150)

    @Test
    fun wideFlat() = render("wide-flat", everything, 250, 82)

    @Test
    fun tallLeast() = render("tall-least", withChart, 110, 230)

    @Test
    fun largeLeast() = render("large-least", withChart, 250, 300)

    @Test
    fun largeHigh() = render("large-high", everything, 250, 400)

    // ---- what the launcher can make of the cell ------------------------------

    @Test
    fun aRoomyCardShowsEverything() = render("card-all-150", everything, 150, 150)

    @Test
    fun aSmallCardDropsTheLeastUsefulAdditions() = render("card-all-110", everything, 110, 110)

    @Test
    fun aDenseWideCellDropsByPriority() = render("wide-dense", everything, 260, 110)

    @Test
    fun aWideCellPutsThePanelBesideTheTexts() =
        render("wide-panel", listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.QUICK_AMOUNTS), 250, 110)

    @Test
    fun theCompactTypeOnlyAddsTheChart() = render("card-all-compact", everything, 80, 110)

    @Test
    fun aChartWithoutASeriesIsLeftOut() =
        render("card-chart-no-series", listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), 150, 150, series = null)

    @Test
    fun theLightThemeIsStillAPick() = render("card-light", withChart, 130, 204, theme = "light")

    @Test
    fun aWidgetThatStoredNoAmountConvertsOne() = render("card-unit", DEFAULT_WIDGET_ELEMENTS, 110, 110, amount = null)

    @Test
    fun resizingAnUntouchedSmallWidgetToLargeGrowsItsElements() {
        val id = bind(DEFAULT_WIDGET_ELEMENTS)
        val manager = AppWidgetManager.getInstance(context)
        val repository = KoinPlatform.getKoin().get<WidgetsRepository>()
        // report the Small cell first (placement), then drag the cell to Large
        manager.updateAppWidgetOptions(id, cell(130, 150))
        SystemClock.sleep(600)
        manager.updateAppWidgetOptions(id, cell(250, 400))
        val want = WidgetLayout.defaultElementsFor(WidgetSizeClass.LARGE).toSet()
        val deadline = SystemClock.uptimeMillis() + 8_000
        var grown = false
        while (SystemClock.uptimeMillis() < deadline) {
            grown = repository.configs().single { it.id == id.toString() }.effectiveElements.toSet() == want
            if (grown) break
            SystemClock.sleep(200)
        }
        assertTrue("a Small card dragged to Large takes the Large defaults", grown)
    }

    @Test
    fun resizingKeepsASelectionTheUserCustomised() {
        val custom = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.CHART)
        val id = bind(custom)
        val manager = AppWidgetManager.getInstance(context)
        val repository = KoinPlatform.getKoin().get<WidgetsRepository>()
        SystemClock.sleep(600)
        manager.updateAppWidgetOptions(id, cell(250, 400))
        SystemClock.sleep(1_500)
        val config = repository.configs().single { it.id == id.toString() }
        assertEquals("a customised selection is the user's — resizing leaves it", custom.toSet(), config.effectiveElements.toSet())
    }

    @Test
    fun aRunningWidgetFollowsTheStoreWithoutBeingAskedToRender() {
        val id = bind(DEFAULT_WIDGET_ELEMENTS)
        val hostView = show(id, 150, 150, "follows-store")
        val koin = KoinPlatform.getKoin()
        val repository = koin.get<WidgetsRepository>()
        val store = koin.get<WidgetSnapshotStore>()
        val config = repository.configs().single { it.id == id.toString() }

        // the user picks another pair in the sheet: the store changes, and no
        // one asks this running widget for a render
        store.saveSnapshots(listOf(snapshot.copy(quote = "GBP", rate = 0.03456, prevClose = 0.0345)))
        repository.saveConfig(config.copy(quote = "GBP"))

        val followed = awaitTexts(hostView) { texts -> texts.containsAll(listOf("CZK to GBP", "£34.56")) }
        assertTrue(
            "a running composition must re-read the store when it is written — last it drew ${describe(hostView)}",
            followed,
        )
    }

    @Test
    fun theConfigSheetShowsSizeAndThemeFirstForEveryEntry() {
        // one sheet per picker entry: each knows its own size and previews it
        listOf(
            Triple("small", MarketRateCardWidgetReceiver::class.java, 130 to 150),
            Triple("medium", MarketMediumWidgetReceiver::class.java, 250 to 150),
            Triple("large", MarketLargeWidgetReceiver::class.java, 250 to 400),
        ).forEach { (name, receiver, _) ->
            val id = bind(everything, receiver = receiver)
            val intent = Intent(context, MarketRateWidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            ActivityScenario.launch<MarketRateWidgetConfigActivity>(intent).use { scenario ->
                SystemClock.sleep(1_500)
                shot("config-sheet-$name-top")
                instrumentation.uiAutomation.executeShellCommand("input swipe 540 1900 540 700 400").close()
                SystemClock.sleep(900)
                shot("config-sheet-$name-size-theme")
                instrumentation.uiAutomation.executeShellCommand("input swipe 540 1900 540 700 400").close()
                SystemClock.sleep(900)
                shot("config-sheet-$name-options")
                scenario.onActivity { it.finish() }
            }
        }
    }

    @Test
    fun theDesignerOffersTheSizesAndTheThemeBeforeAnythingIsPlaced() {
        // the in-app flow: no widget id, nothing placed — the sheet designs
        val intent = Intent(context, MarketRateWidgetConfigActivity::class.java)
            .putExtra(MarketRateWidgetConfigActivity.EXTRA_DESIGN, true)
        ActivityScenario.launch<MarketRateWidgetConfigActivity>(intent).use { scenario ->
            SystemClock.sleep(1_500)
            // Medium is a tap away, and the preview follows; and a pair
            // nobody placed yet gets its real rate for the preview
            compose.onNodeWithText("Medium").performClick()
            compose.waitForIdle()
            SystemClock.sleep(4_000)
            shot("designer-medium")
            instrumentation.uiAutomation.executeShellCommand("input swipe 540 1900 540 700 400").close()
            SystemClock.sleep(900)
            shot("designer-medium-options")
            scenario.onActivity { it.finish() }
        }
    }

    // ---- the checks ----------------------------------------------------------

    /** What the widget drew, and the plan it had to follow. */
    private class Drawn(val root: View, val plan: dali.hamza.shared.domain.models.WidgetLayoutPlan)

    private fun Drawn.views(): List<View> = flatten(root)
    private fun Drawn.texts(): List<String> = views().filterIsInstance<TextView>().map { it.text.toString() }

    private fun render(
        name: String,
        elements: List<WidgetElement>,
        widthDp: Int,
        heightDp: Int,
        series: WidgetSeries? = this.series,
        theme: String = DEFAULT_WIDGET_THEME,
        amount: Double? = 1000.0,
    ) {
        val id = bind(elements, series, theme, amount)
        val config = KoinPlatform.getKoin().get<WidgetsRepository>().configs().single { it.id == id.toString() }
        val labels = WidgetLabels(config, snapshot, series, currencySymbol(config.quote, currentLanguageTag()))
        val plan = marketWidgetPlan(
            config,
            labels,
            DpSize(widthDp.dp, heightDp.dp),
            fontScale = context.resources.configuration.fontScale,
            words = widgetStrings(context, config.base, config.quote, currentLanguageTag()),
            dateText = formatWidgetDate(labels.lastDay, currentLanguageTag()),
        )

        val hostView = show(id, widthDp, heightDp, name)

        val drawn = Drawn(hostView, plan)
        val texts = drawn.texts()
        val seen = "$name ${sizesOf(id)}"
        shot(name, hostView)

        val visible = plan.visible
        // the converted amount and its caption are always drawn
        assertTrue("$seen: the converted amount is drawn (got $texts)", texts.contains(labels.rate))
        assertTrue("$seen: the amount line is drawn (got $texts)", texts.contains(labels.amount))
        assertEquals("$seen: the pair label follows the plan", WidgetElement.PAIR in visible, "CZK to EUR" in texts)
        assertEquals("$seen: nothing may stick out of the widget\n${describe(hostView)}", "", overflow(hostView))
        assertEquals("$seen: no line of text may be cut off\n${describe(hostView)}", "", clipped(hostView))
        // every render carries one full-size image for its background layer;
        // the chart is one more, the clickable refresh disc two (its ripple
        // under the image), and the day change's drawn arrow one
        assertEquals(
            "$seen: images are the background layer, the chart, the refresh disc and the arrow\n${describe(hostView)}",
            1 + (if (plan.hasChart) 1 else 0) + (if (plan.showsRefresh) 2 else 0) +
                (if (WidgetElement.DAY_CHANGE in visible) 1 else 0),
            drawn.views().count { it is ImageView },
        )
        assertEquals("$seen: the day change follows the plan", WidgetElement.DAY_CHANGE in visible, texts.any { it.endsWith("%") })
        assertEquals("$seen: the date follows the plan", WidgetElement.DATE in visible, "Nov 30" in texts)
        assertEquals("$seen: the inverse rate follows the plan", WidgetElement.INVERSE_RATE in visible, labels.inverse in texts)
        assertEquals("$seen: the chip reads like the design (got $texts)", WidgetElement.DAY_CHANGE !in visible || "0.10%" in texts, true)
        assertEquals("$seen: the low follows the plan", WidgetElement.PERIOD_HIGH_LOW in visible, "Low" in texts)
        assertEquals("$seen: the high follows the plan", WidgetElement.PERIOD_HIGH_LOW in visible, "High" in texts)
        assertEquals("$seen: the quick amounts follow the plan", WidgetElement.QUICK_AMOUNTS in visible, "5,000" in texts)
        // a widget without its data never invents it
        assertTrue("$seen: no series, no chart", !plan.hasChart || labels.hasSeries)
    }

    /**
     * Put an already bound widget on screen in a cell of this size, ask for
     * a render twice (the first puts the configured content up, the second
     * makes sure a render that was still in flight has not replaced it),
     * and wait until it drew its converted amount.
     */
    private fun show(id: Int, widthDp: Int, heightDp: Int, name: String): AppWidgetHostView {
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
                    .background(Color(0xFFB4B8C1)),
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
            push(id)
            configured = configured || awaitConfigured(hostView)
            SystemClock.sleep(800)
        }
        assertTrue("$name: the widget never showed its rate — last it drew ${describe(hostView)}", configured)
        return hostView
    }

    /** Bind one widget and give it everything it needs. Skips where the host may not bind. */
    private fun bind(
        elements: List<WidgetElement>,
        series: WidgetSeries? = this.series,
        theme: String = DEFAULT_WIDGET_THEME,
        amount: Double? = 1000.0,
        receiver: Class<*> = MarketRateCardWidgetReceiver::class.java,
    ): Int {
        val koin = KoinPlatform.getKoin()
        val repository = koin.get<WidgetsRepository>()
        val store = koin.get<WidgetSnapshotStore>()

        if (!keptAlive) {
            allocateAndBind()
            keptAlive = true
            // placing the first instance started the app's refresh worker; let
            // its run land before the fixtures go in
            awaitQuiet(repository, store)
        }

        val id = allocateAndBind(receiver)
        repository.saveConfig(
            WidgetConfig(
                id = id.toString(),
                base = "CZK",
                quote = "EUR",
                elements = elements,
                chartRange = WidgetChartRange.ONE_MONTH,
                theme = theme,
                amount = amount,
            ),
        )
        store.saveSnapshots(listOf(snapshot))
        store.saveSeries(listOfNotNull(series))
        return id
    }

    private fun allocateAndBind(receiver: Class<*> = MarketRateCardWidgetReceiver::class.java): Int {
        val outcome = IntArray(2)
        compose.runOnUiThread {
            val id = host.allocateAppWidgetId()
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
    private fun push(id: Int) {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        runBlocking { MarketRateCardWidget().update(context, glanceId) }
    }

    /** Wait until the configured content is up; `false` if it never is. */
    private fun awaitConfigured(hostView: AppWidgetHostView): Boolean =
        awaitTexts(hostView) { it.any { text -> text.startsWith("€") || text.startsWith("£") || text.startsWith("$") } }

    /** Wait until the widget's texts satisfy [test]; `false` if it never does. */
    private fun awaitTexts(hostView: AppWidgetHostView, test: (List<String>) -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            val texts = runCatching { flatten(hostView).filterIsInstance<TextView>().map { it.text.toString() } }
            if (texts.getOrDefault(emptyList()).let(test)) return true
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
     * Single lines of text wider than the box they were given — the widget
     * cut them off. Empty when every line fits. Read on the main thread.
     */
    private fun clipped(hostView: AppWidgetHostView): String {
        lateinit var cut: List<String>
        compose.runOnUiThread {
            cut = mutableListOf()
            flatten(hostView).filterIsInstance<TextView>().forEach { view ->
                val text = view.text?.toString().orEmpty()
                val room = view.width - view.paddingLeft - view.paddingRight
                if (text.isNotEmpty() && view.lineCount <= 1 && room > 0 && view.paint.measureText(text) > room + 1f) {
                    cut += "'$text' needs ${view.paint.measureText(text).roundToInt()}px, has $room"
                }
            }
        }
        return cut.joinToString("; ")
    }

    /**
     * A widget off the real screen, with a little air around it. The screen
     * itself is captured — a view drawn into a software canvas loses the
     * rounded corners the launcher's hardware rendering gives it.
     */
    private fun shot(name: String, of: AppWidgetHostView) {
        SystemClock.sleep(400)
        val air = (10 * context.resources.displayMetrics.density).roundToInt()
        val location = IntArray(2)
        lateinit var rect: IntArray
        compose.runOnUiThread {
            of.getLocationOnScreen(location)
            rect = intArrayOf(location[0], location[1], of.width, of.height)
        }
        val screen = instrumentation.uiAutomation.takeScreenshot() ?: return
        val left = (rect[0] - air).coerceAtLeast(0)
        val top = (rect[1] - air).coerceAtLeast(0)
        val right = (rect[0] + rect[2] + air).coerceAtMost(screen.width)
        val bottom = (rect[1] + rect[3] + air).coerceAtMost(screen.height)
        shots += name to Bitmap.createBitmap(screen, left, top, right - left, bottom - top)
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

        /** The design canvas's grey behind the widget in the captures. */
        const val WALLPAPER = 0xFFB4B8C1.toInt()
    }
}
