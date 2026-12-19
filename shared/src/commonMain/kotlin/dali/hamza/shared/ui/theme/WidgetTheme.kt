package dali.hamza.shared.ui.theme

import androidx.compose.ui.graphics.Color
import dali.hamza.shared.domain.models.DEFAULT_WIDGET_THEME

/**
 * Color themes for the home-screen widgets — one row per pick in the
 * config sheet ("Theme"), stored in `WidgetConfig.theme` by [stored] name.
 *
 * The picks are the app's own appearance palettes (Account → Appearance):
 * Dinarly, Summer, Orchid and Forest in their dark form, plus a Light look.
 * Each is derived from the same [LedgerPalette] tokens the app draws with,
 * so a widget reads like the app in that palette. New widgets start from
 * [GRAPHITE], the classic dark look, and a config that stores none (it
 * predates themes) reads as it too.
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
        /** The classic dark look — the default. */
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

        /** The app's palettes, as widgets — same tokens the app draws with. */
        val DINARLY = fromPalette("dinarly", "Dinarly", SovereignDarkPalette)
        val SUMMER = fromPalette("summer", "Summer", SummerDarkPalette)
        val ORCHID = fromPalette("orchid", "Orchid", OrchidDarkPalette)
        val FOREST = fromPalette("forest", "Forest", ForestDarkPalette)

        /** The light look — Sovereign-light neutrals with the deep-green accent. */
        val LIGHT = fromPalette("light", "Light", SovereignLightPalette)

        val entries = listOf(GRAPHITE, DINARLY, SUMMER, ORCHID, FOREST, LIGHT)

        const val DEFAULT_NAME = DEFAULT_WIDGET_THEME

        /**
         * A widget's theme by its stored name. The retired bespoke names
         * (Porcelain / Mint / Ink) migrate to the nearest app palette so a
         * placed widget keeps a sensible look instead of resetting.
         */
        fun fromStored(value: String?): WidgetTheme = when (value) {
            null, "" -> GRAPHITE
            "porcelain" -> LIGHT
            "mint" -> FOREST
            "ink" -> DINARLY
            else -> entries.firstOrNull { it.stored == value } ?: GRAPHITE
        }

        /** One app palette as a widget theme: its card layers, text and accent. */
        private fun fromPalette(stored: String, label: String, p: LedgerPalette): WidgetTheme = WidgetTheme(
            stored = stored,
            label = label,
            surface = p.card,
            panel = p.cardAlt,
            control = p.cardHigh,
            textPrimary = p.textPrimary,
            textSecondary = p.textSecondary,
            textMuted = p.textMuted,
            accent = p.green,
            negative = p.error,
            chartFill = p.green.copy(alpha = 0.35f),
        )
    }
}
