package dali.hamza.shared.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A widget's theme by its stored name: new widgets start from the dark
 * look; a config that stores none — it predates themes — reads as it too.
 * The picks are the app's own palettes, drawn from the same tokens.
 */
class WidgetThemeTest {

    @Test
    fun newWidgetsStartFromTheDarkLook() {
        assertEquals(WidgetTheme.GRAPHITE, WidgetTheme.fromStored(WidgetTheme.DEFAULT_NAME))
        assertEquals("graphite", WidgetTheme.DEFAULT_NAME)
        // the light one stays a pick away
        assertEquals(WidgetTheme.LIGHT, WidgetTheme.fromStored("light"))
    }

    @Test
    fun aMissingOrUnknownThemeIsTheClassicDarkLook() {
        assertEquals(WidgetTheme.GRAPHITE, WidgetTheme.fromStored(null))
        assertEquals(WidgetTheme.GRAPHITE, WidgetTheme.fromStored(""))
        assertEquals(WidgetTheme.GRAPHITE, WidgetTheme.fromStored("sepia"))
    }

    @Test
    fun everyThemeIsFoundByItsStoredName() {
        WidgetTheme.entries.forEach { theme ->
            assertEquals(theme, WidgetTheme.fromStored(theme.stored))
        }
    }

    @Test
    fun theRetiredBespokeNamesMigrateToAnAppPalette() {
        assertEquals(WidgetTheme.LIGHT, WidgetTheme.fromStored("porcelain"))
        assertEquals(WidgetTheme.FOREST, WidgetTheme.fromStored("mint"))
        assertEquals(WidgetTheme.DINARLY, WidgetTheme.fromStored("ink"))
    }

    @Test
    fun thePaletteThemesAreTheAppsOwnTokens() {
        fun argb(color: Color): Long = color.toArgb().toLong() and 0xFFFFFFFFL
        val dinarly = WidgetTheme.DINARLY
        assertEquals(argb(SovereignDarkPalette.card), argb(dinarly.surface))
        assertEquals(argb(SovereignDarkPalette.cardAlt), argb(dinarly.panel))
        assertEquals(argb(SovereignDarkPalette.textPrimary), argb(dinarly.textPrimary))
        assertEquals(argb(SovereignDarkPalette.green), argb(dinarly.accent))
        assertEquals(argb(SovereignDarkPalette.error), argb(dinarly.negative))
        assertTrue(dinarly.chartFill.alpha < 1f, "the fill fades out under the line")
        // the light look is the Sovereign-light card with the deep-green accent
        assertEquals(argb(SovereignLightPalette.card), argb(WidgetTheme.LIGHT.surface))
        assertEquals(argb(SovereignLightPalette.green), argb(WidgetTheme.LIGHT.accent))
    }
}
