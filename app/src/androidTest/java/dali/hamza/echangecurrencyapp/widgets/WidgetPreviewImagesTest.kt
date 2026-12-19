package dali.hamza.echangecurrencyapp.widgets

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dali.hamza.shared.data.widgets.WidgetSnapshotStore
import dali.hamza.shared.data.widgets.WidgetsRepository
import dali.hamza.shared.domain.models.WidgetChartRange
import dali.hamza.shared.domain.models.WidgetConfig
import dali.hamza.shared.domain.models.WidgetLayout
import dali.hamza.shared.domain.models.WidgetSeries
import dali.hamza.shared.domain.models.WidgetSeriesPoint
import dali.hamza.shared.domain.models.WidgetSnapshot
import dali.hamza.shared.domain.models.WidgetType
import kotlinx.coroutines.runBlocking
import org.junit.After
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
 * Regenerates the launcher picker previews from the REAL widgets — binds
 * each kind, gives it representative data, draws it at its nominal cell and
 * writes a tight, corner-rounded PNG (`widget-shots/preview-<kind>.png`).
 * Those PNGs become the providers' `previewImage`, so the widget list shows
 * exactly what placing the widget gives. Run, pull the PNGs into
 * `res/drawable-nodpi/`, and the previews stay honest.
 */
@RunWith(AndroidJUnit4::class)
class WidgetPreviewImagesTest {

    @get:Rule
    val compose: ComposeContentTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var host: AppWidgetHost
    private val allocated = mutableListOf<Int>()
    private var keptAlive = false

    private val marketSnapshot = WidgetSnapshot("CZK", "EUR", 0.04107, 0.0410286, System.currentTimeMillis())
    private val marketSeries = WidgetSeries(
        base = "CZK", quote = "EUR", range = WidgetChartRange.ONE_MONTH,
        points = List(30) { i ->
            val t = i / 29.0
            WidgetSeriesPoint("2026-11-" + (i + 1).toString().padStart(2, '0'), 0.0392 + (0.04107 - 0.0392) * t + 0.0012 * sin(i * 0.9))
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
    }

    // one test per kind: the compose rule sets content once per test
    @Test
    fun previewMarketSmall() = market("small", WidgetSizeOption.SMALL, WidgetLayout.defaultElementsFor(WidgetSizeOption.SMALL.sizeClass))

    @Test
    fun previewMarketMedium() = market("medium", WidgetSizeOption.MEDIUM, WidgetLayout.defaultElementsFor(WidgetSizeOption.MEDIUM.sizeClass))

    @Test
    fun previewMarketLarge() = market("large", WidgetSizeOption.LARGE, WidgetLayout.defaultElementsFor(WidgetSizeOption.LARGE.sizeClass))

    @Test
    fun previewGrid() = grid()

    @Test
    fun previewQuick() = quick()

    @Test
    fun previewGold() = gold()

    private fun market(name: String, size: WidgetSizeOption, elements: List<dali.hamza.shared.domain.models.WidgetElement>) {
        val id = bind(MarketRateCardWidgetReceiver::class.java)
        val repo = KoinPlatform.getKoin().get<WidgetsRepository>()
        val store = KoinPlatform.getKoin().get<WidgetSnapshotStore>()
        repo.saveConfig(
            WidgetConfig(
                id = id.toString(), type = WidgetType.MARKET_CARD, base = "CZK", quote = "EUR",
                elements = elements, chartRange = WidgetChartRange.ONE_MONTH, amount = 1000.0,
            ),
        )
        store.saveSnapshots(listOf(marketSnapshot))
        store.saveSeries(listOf(marketSeries))
        val view = show(id, size.nominal.width.value.toInt(), size.nominal.height.value.toInt(), MarketRateCardWidget()) { it.any { t -> t.startsWith("€") } }
        tightShot("preview-market-$name", view)
    }

    private fun grid() {
        val id = bind(MarketGridWidgetReceiver::class.java)
        val repo = KoinPlatform.getKoin().get<WidgetsRepository>()
        val store = KoinPlatform.getKoin().get<WidgetSnapshotStore>()
        repo.saveConfig(
            WidgetConfig(
                id = id.toString(), type = WidgetType.MARKET_GRID, base = "USD", quote = "EUR",
                pairs = listOf("USD/EUR", "USD/GBP", "USD/XAU"),
            ),
        )
        store.saveSnapshots(
            listOf(
                WidgetSnapshot("USD", "EUR", 0.9214, 0.9198, System.currentTimeMillis()),
                WidgetSnapshot("USD", "GBP", 0.7812, 0.7825, System.currentTimeMillis()),
                WidgetSnapshot("USD", "XAU", 0.00026, 0.000258, System.currentTimeMillis()),
            ),
        )
        val view = show(id, 250, 150, MarketGridWidget()) { it.contains("MARKETS") }
        tightShot("preview-grid", view)
    }

    private fun quick() {
        val id = bind(QuickConvertWidgetReceiver::class.java)
        val repo = KoinPlatform.getKoin().get<WidgetsRepository>()
        val store = KoinPlatform.getKoin().get<WidgetSnapshotStore>()
        repo.saveConfig(WidgetConfig(id = id.toString(), type = WidgetType.QUICK_CONVERT, base = "EUR", quote = "USD"))
        store.saveSnapshots(listOf(WidgetSnapshot("EUR", "USD", 1.0842, 1.0801, System.currentTimeMillis())))
        val view = show(id, 250, 150, QuickConvertWidget()) { it.contains("CONVERTED") }
        tightShot("preview-quick", view)
    }

    private fun gold() {
        val id = bind(GoldWidgetReceiver::class.java)
        val repo = KoinPlatform.getKoin().get<WidgetsRepository>()
        val store = KoinPlatform.getKoin().get<WidgetSnapshotStore>()
        repo.saveConfig(
            WidgetConfig(id = id.toString(), type = WidgetType.GOLD, base = "XAU", quote = "USD", unit = "TROY_OUNCE"),
        )
        store.saveSnapshots(listOf(WidgetSnapshot("XAU", "USD", 3876.40, 3861.20, System.currentTimeMillis())))
        val view = show(id, 130, 150, GoldWidget()) { it.any { t -> t.contains("XAU") } }
        tightShot("preview-gold", view)
    }

    // ---- machinery (same contract as MarketWidgetRenderTest) ----------------

    private fun bind(receiver: Class<*>): Int {
        if (!keptAlive) {
            allocateAndBind(MarketRateCardWidgetReceiver::class.java)
            keptAlive = true
            val repo = KoinPlatform.getKoin().get<WidgetsRepository>()
            val store = KoinPlatform.getKoin().get<WidgetSnapshotStore>()
            store.saveSnapshots(emptyList())
            val deadline = SystemClock.uptimeMillis() + 12_000
            while (repo.readSnapshotsForPairs().isEmpty() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(250)
            SystemClock.sleep(1_000)
        }
        return allocateAndBind(receiver)
    }

    private fun allocateAndBind(receiver: Class<*>): Int {
        val outcome = IntArray(2)
        compose.runOnUiThread {
            val id = host.allocateAppWidgetId()
            outcome[0] = id
            outcome[1] = if (bindIfEnabled(id, ComponentName(context, receiver))) 1 else 0
        }
        assumeTrue("this host was not allowed to bind the widget", outcome[1] == 1)
        allocated += outcome[0]
        return outcome[0]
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

    private fun show(id: Int, widthDp: Int, heightDp: Int, widget: GlanceAppWidget, ready: (List<String>) -> Boolean): AppWidgetHostView {
        val manager = AppWidgetManager.getInstance(context)
        val info = manager.getAppWidgetInfo(id)
        lateinit var hostView: AppWidgetHostView
        compose.runOnUiThread {
            hostView = host.createView(context, id, info)
            hostView.setAppWidget(id, info)
            hostView.setPadding(0, 0, 0, 0)
        }
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFFB4B8C1)), contentAlignment = Alignment.Center) {
                AndroidView(factory = { hostView }, modifier = Modifier.size(widthDp.dp, heightDp.dp))
            }
        }
        compose.waitForIdle()
        manager.updateAppWidgetOptions(id, cell(widthDp, heightDp))
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        var ok = false
        repeat(3) {
            runBlocking { widget.update(context, glanceId) }
            ok = ok || awaitTexts(hostView, ready)
            SystemClock.sleep(700)
        }
        assumeTrue("the widget never drew its content", ok)
        return hostView
    }

    private fun awaitTexts(hostView: AppWidgetHostView, test: (List<String>) -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            val texts = runCatching {
                flatten(hostView).filterIsInstance<TextView>().map { it.text.toString() }
            }.getOrDefault(emptyList())
            if (test(texts)) return true
            SystemClock.sleep(200)
        }
        return false
    }

    private fun cell(w: Int, h: Int): Bundle = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
        putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(android.util.SizeF(w.toFloat(), h.toFloat())))
    }

    private fun flatten(view: View): List<View> {
        val out = mutableListOf<View>()
        fun collect(v: View) {
            out += v
            if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i))
        }
        collect(view)
        return out
    }

    /** A tight crop of the widget with the platform's corner radius, transparent outside. */
    private fun tightShot(name: String, of: AppWidgetHostView) {
        SystemClock.sleep(400)
        val loc = IntArray(2)
        compose.runOnUiThread { of.getLocationOnScreen(loc) }
        val screen = instrumentation.uiAutomation.takeScreenshot() ?: return
        val w = of.width
        val h = of.height
        val crop = Bitmap.createBitmap(screen, loc[0], loc[1], w, h)
        val radius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)
        } else {
            24 * context.resources.displayMetrics.density
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(crop, 0f, 0f, null)
        val dir = File(context.getExternalFilesDir(null), "widget-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val HOST_ID = 0x4D16
    }
}
