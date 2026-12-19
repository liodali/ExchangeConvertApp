package dali.hamza.shared.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A widget's theme by its stored name: new widgets start from the dark
 * look; a config that stores none — it predates themes — reads as it too.
 */
class WidgetThemeTest {

    @Test
    fun newWidgetsStartFromTheDarkLook() {
        assertEquals(WidgetTheme.GRAPHITE, WidgetTheme.fromStored(WidgetTheme.DEFAULT_NAME))
        assertEquals("graphite", WidgetTheme.DEFAULT_NAME)
        // the light one stays a pick away
        assertEquals(WidgetTheme.PORCELAIN, WidgetTheme.fromStored("porcelain"))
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
    fun thePorcelainValuesAreTheReferenceDesigns() {
        val theme = WidgetTheme.PORCELAIN
        fun argb(color: Color): Long = color.toArgb().toLong() and 0xFFFFFFFFL

        assertEquals(0xFFC0D4FE, argb(theme.surface))
        assertEquals(0xFFA7C5FD, argb(theme.panel))
        assertEquals(0xFF050F2E, argb(theme.textPrimary))
        assertEquals(0xFF142F78, argb(theme.accent))
        assertTrue(theme.chartFill.alpha < 1f, "the fill fades out under the line")
    }
}
