package dali.hamza.shared.domain.models

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The stored shape of the dynamic widget: a config written before the
 * widget became configurable must decode to the look it always had.
 */
class WidgetConfigSerializationTest {

    /** The store's Json on both platforms. */
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Test
    fun aConfigStoredBeforeTheWidgetWasConfigurableKeepsItsLook() {
        val config = json.decodeFromString<WidgetConfig>(
            """{"id":"7","type":"MARKET_WAVE","base":"USD","quote":"EUR"}""",
        )

        assertEquals(DEFAULT_WIDGET_ELEMENTS, config.elements)
        assertEquals(WidgetChartRange.ONE_MONTH, config.chartRange)
        assertFalse(config.wantsSeries)
        // no theme and no amount stored: the dark look and the unit rate it always had
        assertNull(config.theme)
        assertNull(config.amount)
        assertEquals(1.0, config.baseAmount)
    }

    @Test
    fun amountAndThemeRoundTrip() {
        val config = WidgetConfig(
            id = "7",
            base = "CZK",
            quote = "EUR",
            elements = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.DAY_CHANGE, WidgetElement.DATE),
            amount = 2500.0,
            theme = "porcelain",
        )

        val decoded = json.decodeFromString<WidgetConfig>(json.encodeToString(WidgetConfig.serializer(), config))

        assertEquals(config, decoded)
        assertEquals(2500.0, decoded.baseAmount)
    }

    @Test
    fun elementsAndRangeRoundTrip() {
        val config = WidgetConfig(
            id = "7",
            type = WidgetType.MARKET_CARD,
            base = "USD",
            quote = "JPY",
            elements = listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART, WidgetElement.PERIOD_HIGH_LOW),
            chartRange = WidgetChartRange.ONE_YEAR,
        )

        val decoded = json.decodeFromString<WidgetConfig>(json.encodeToString(WidgetConfig.serializer(), config))

        assertEquals(config, decoded)
        assertTrue(decoded.wantsSeries)
    }

    @Test
    fun theSelectionIsReadInOrderWithThePairKept() {
        val config = WidgetConfig(
            id = "7",
            base = "USD",
            quote = "EUR",
            elements = listOf(WidgetElement.CHART, WidgetElement.RATE, WidgetElement.CHART),
        )

        assertEquals(listOf(WidgetElement.PAIR, WidgetElement.RATE, WidgetElement.CHART), config.effectiveElements)
        assertEquals(
            listOf(WidgetElement.PAIR),
            config.copy(elements = emptyList()).effectiveElements,
            "a widget must say what it is showing",
        )
    }

    @Test
    fun aSeriesRoundTripsAndReadsItsExtremes() {
        val series = WidgetSeries(
            base = "USD",
            quote = "EUR",
            range = WidgetChartRange.THREE_MONTHS,
            points = listOf(WidgetSeriesPoint("2026-12-01", 1.08), WidgetSeriesPoint("2026-12-02", 1.10), WidgetSeriesPoint("2026-12-03", 1.09)),
            fetchedAt = 1_767_225_600_000L,
        )

        val decoded = json.decodeFromString<WidgetSeries>(json.encodeToString(WidgetSeries.serializer(), series))

        assertEquals(series, decoded)
        assertEquals(1.10, decoded.high)
        assertEquals(1.08, decoded.low)
        assertTrue(decoded.isRising, "the line ends above where it started")
        assertFalse(
            decoded.copy(points = decoded.points + WidgetSeriesPoint("2026-12-04", 1.04)).isRising,
            "a line that ends below its first point is falling, whatever it did in between",
        )
    }
}
