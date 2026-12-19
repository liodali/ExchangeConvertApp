package dali.hamza.shared.ui.theme

import androidx.compose.ui.graphics.Color
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_THEME

/**
 * Color themes for the home-screen widgets — one row per pick in the
 * config sheet ("Theme"), stored in `WidgetConfig.theme` by [stored] name.
 * A config that stores none (it predates themes) reads as [GRAPHITE], the
 * classic dark look; new widgets start from [PORCELAIN].
 */
data class WidgetTheme(
    val stored: String,
    val label: String,
    /** The card background. */
    val surface: Color,
    /** Inner panels (the quick amounts list). */
    val panel: Color,
    /** Buttons on the card (the refresh button's disc). */
    val control: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    /** The chart line and rising accents. */
    val accent: Color,
    /** Falling chart line and negative accents. */
    val negative: Color,
    /**
     * The fill under a rising chart line, top to bottom. Its alpha is the
     * fill's strength where it meets the line; it fades out underneath.
     */
    val chartFill: Color,
) {
    companion object {
        /** The classic dark look every widget had before themes. */
        val GRAPHITE = WidgetTheme(
            stored = "graphite",
            label = "Graphite",
            surface = Color(0xFF2A2A2A),
            panel = Color(0xFF353534),
            control = Color(0xFF3D3D3C),
            textPrimary = Color(0xFFE5E2E1),
            textSecondary = Color(0xFFC5C6CD),
            textMuted = Color(0xFF9899A0),
            accent = Color(0xFF4EDEA3),
            negative = Color(0xFFFFB4AB),
            chartFill = Color(0x594EDEA3),
        )

        /**
         * The reference design's card — light cornflower blue, navy ink
         * and a navy chart line. Every value was sampled from the design.
         */
        val PORCELAIN = WidgetTheme(
            stored = "porcelain",
            label = "Porcelain",
            surface = Color(0xFFC0D4FE),
            panel = Color(0xFFA7C5FD),
            control = Color(0xFFD3E1FF),
            textPrimary = Color(0xFF050F2E),
            textSecondary = Color(0xFF273860),
            textMuted = Color(0xFF44557F),
            accent = Color(0xFF142F78),
            negative = Color(0xFFB3261E),
            chartFill = Color(0x8C3D5BD9),
        )

        /** Light green. */
        val MINT = WidgetTheme(
            stored = "mint",
            label = "Mint",
            surface = Color(0xFFDEF1E7),
            panel = Color(0xFFC9E6D8),
            control = Color(0xFFECF8F1),
            textPrimary = Color(0xFF0E3527),
            textSecondary = Color(0xFF3D6A56),
            textMuted = Color(0xFF5F8874),
            accent = Color(0xFF0B7A55),
            negative = Color(0xFFB3261E),
            chartFill = Color(0x4D0B7A55),
        )

        /** Deep navy dark. */
        val INK = WidgetTheme(
            stored = "ink",
            label = "Ink",
            surface = Color(0xFF121B2F),
            panel = Color(0xFF1C2A49),
            control = Color(0xFF233459),
            textPrimary = Color(0xFFE8EDFA),
            textSecondary = Color(0xFFB9C4E4),
            textMuted = Color(0xFF8E9DC6),
            accent = Color(0xFF7FB2FF),
            negative = Color(0xFFFF9E94),
            chartFill = Color(0x664F86E0),
        )

        val entries = listOf(PORCELAIN, GRAPHITE, MINT, INK)

        const val DEFAULT_NAME = DEFAULT_WIDGET_THEME

        fun fromStored(value: String?): WidgetTheme =
            entries.firstOrNull { it.stored == value } ?: GRAPHITE
    }
}
