package dali.hamza.shared.ui.theme

import androidx.compose.ui.graphics.Color
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_THEME

/**
 * Color themes for the home-screen widgets — one row per pick in the
 * config sheet ("Theme"), stored in `WidgetConfig.theme` by [stored] name.
 * Unknown stored names fall back to [GRAPHITE], the classic dark look.
 */
data class WidgetTheme(
    val stored: String,
    val label: String,
    /** The card background. */
    val surface: Color,
    /** Inner panels (the quick amounts list). */
    val panel: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    /** The chart line and positive accents. */
    val accent: Color,
    /** Falling chart line and negative accents. */
    val negative: Color,
) {
    /** The soft fill under the chart line. */
    val chartFill: Color get() = accent.copy(alpha = 0.16f)

    companion object {
        /** The classic dark look every widget had before themes. */
        val GRAPHITE = WidgetTheme(
            stored = "graphite",
            label = "Graphite",
            surface = Color(0xFF2A2A2A),
            panel = Color(0xFF353534),
            textPrimary = Color(0xFFE5E2E1),
            textSecondary = Color(0xFFC5C6CD),
            textMuted = Color(0xFF8F9097),
            accent = Color(0xFF4EDEA3),
            negative = Color(0xFFFFB4AB),
        )

        /** Light lavender — the reference design's porcelain card. */
        val PORCELAIN = WidgetTheme(
            stored = "porcelain",
            label = "Porcelain",
            surface = Color(0xFFD7DDF6),
            panel = Color(0xFFC3CCF1),
            textPrimary = Color(0xFF1B2559),
            textSecondary = Color(0xFF44508F),
            textMuted = Color(0xFF7A83B5),
            accent = Color(0xFF2B399C),
            negative = Color(0xFFB3261E),
        )

        /** Light green. */
        val MINT = WidgetTheme(
            stored = "mint",
            label = "Mint",
            surface = Color(0xFFDEF1E7),
            panel = Color(0xFFC9E6D8),
            textPrimary = Color(0xFF0E3527),
            textSecondary = Color(0xFF41705C),
            textMuted = Color(0xFF79A08D),
            accent = Color(0xFF0B7A55),
            negative = Color(0xFFB3261E),
        )

        /** Deep navy dark. */
        val INK = WidgetTheme(
            stored = "ink",
            label = "Ink",
            surface = Color(0xFF121B2F),
            panel = Color(0xFF1C2A49),
            textPrimary = Color(0xFFE8EDFA),
            textSecondary = Color(0xFFB9C4E4),
            textMuted = Color(0xFF7D8BB4),
            accent = Color(0xFF7FB2FF),
            negative = Color(0xFFFF9E94),
        )

        val entries = listOf(GRAPHITE, PORCELAIN, MINT, INK)

        const val DEFAULT_NAME = DEFAULT_WIDGET_THEME

        fun fromStored(value: String?): WidgetTheme =
            entries.firstOrNull { it.stored == value } ?: GRAPHITE
    }
}
