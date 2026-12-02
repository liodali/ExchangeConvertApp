package dali.hamza.shared.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Sovereign Ledger appearance system — extracted from `ui-design.pen`
 * (Account → Appearance, see the "Rates — Light/Summer/Orchid" frames).
 *
 * Two independent axes:
 * - **Mode**: System / Light / Dark
 * - **Palette**: Sovereign / Summer / Orchid (dark palettes; Light mode
 *   uses the Sovereign light tokens — design frame "Rates — Light Mode ·
 *   Sovereign").
 *
 * [LedgerColors] keeps its static-looking API but every token is now a
 * getter over [LocalLedgerPalette], so existing call sites re-theme
 * without changes.
 */

/** Appearance mode selected in Account → Appearance. */
enum class LedgerThemeMode(val stored: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStored(value: String?): LedgerThemeMode =
            entries.firstOrNull { it.stored == value } ?: DARK
    }
}

/** Dark-mode color palette selected in Account → Appearance. */
enum class LedgerColorPalette(val stored: String, val label: String) {
    SOVEREIGN("sovereign", "Dinarly"),
    SUMMER("summer", "Summer"),
    ORCHID("orchid", "Orchid"),
    FOREST("forest", "Forest");

    companion object {
        fun fromStored(value: String?): LedgerColorPalette = when (value) {
            // pre-rename storage written by build 9
            "bloom" -> ORCHID
            else -> entries.firstOrNull { it.stored == value } ?: SOVEREIGN
        }
    }
}

/** One complete token set — a row in the design's theme variable table. */
data class LedgerPalette(
    // backgrounds (layered)
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceRaised: Color,
    val card: Color,
    val cardAlt: Color,
    val cardHigh: Color,
    // text
    val textPrimary: Color,
    val textOnColor: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textMuted: Color,
    val textMutedAlt: Color,
    // info surfaces
    val navyPanel: Color,
    val navyDeep: Color,
    val steel: Color,
    // accents
    val green: Color,      // semantic accent (positive / live / brand CTA)
    val gold: Color,       // sovereign/premium highlights
    val blue: Color,       // info accents
    val blueSoft: Color,
    // status
    val error: Color,
    val scrim: Color,
    // alpha helpers
    val greenGlow: Color,
    val greenSoft: Color,
    val goldGlow: Color,
    val blueGlow: Color,
    val surfaceBlur: Color,
    // hairlines / chart grid
    val gridLine: Color,
    val borderSoft: Color,
    val glossTop: Color,
    val glossBottom: Color,
    // liquid-glass chrome: specular edge highlight of the bottom nav
    val glassEdge: Color,
)

private fun darkPalette(
    background: Long,
    surfaceDeep: Long,
    elevated: Long,
    raised: Long,
    card: Long,
    cardAlt: Long,
    cardHigh: Long,
    text: Color,
    secondary: Color,
    muted: Color,
    border: Long,
    accent: Color,
    accentSoft: Color,
    info: Color,
    negative: Color,
    gold: Color = Color(0xFFE9C349),
): LedgerPalette = LedgerPalette(
    canvas = Color(background),
    surface = Color(surfaceDeep),
    surfaceElevated = Color(elevated),
    surfaceRaised = Color(raised),
    card = Color(card),
    cardAlt = Color(cardAlt),
    cardHigh = Color(cardHigh),
    textPrimary = text,
    textOnColor = Color.White,
    textSecondary = secondary,
    textTertiary = muted,
    textMuted = muted,
    textMutedAlt = secondary,
    navyPanel = Color(0xFF0D1C32),
    navyDeep = Color(0xFF0A192F),
    steel = Color(border),
    green = accent,
    gold = gold,
    blue = info,
    blueSoft = info.copy(alpha = 0.22f),
    error = negative,
    scrim = Color(0xFF020617),
    greenGlow = accent.copy(alpha = 0.12f),
    greenSoft = accentSoft,
    goldGlow = gold.copy(alpha = 0.12f),
    blueGlow = info.copy(alpha = 0.12f),
    surfaceBlur = Color(surfaceDeep).copy(alpha = 0.70f),
    gridLine = Color.White.copy(alpha = 0.10f),
    borderSoft = Color.White.copy(alpha = 0.08f),
    glossTop = Color.White.copy(alpha = 0.06f),
    glossBottom = Color.White.copy(alpha = 0.02f),
    glassEdge = Color.White.copy(alpha = 0.25f),
)

/**
 * Sovereign ("Dinarly") dark — Option C's slate/mint hierarchy
 * (`C — Focused · Complete flows`): slate canvas and surfaces, warm-white
 * text, a light-mint accent with a dark on-accent, slate hairlines.
 */
val SovereignDarkPalette = darkPalette(
    background = 0xFF121A1D,
    surfaceDeep = 0xFF172024,
    elevated = 0xFF212D31,
    raised = 0xFF263338,
    card = 0xFF1C272B,
    cardAlt = 0xFF263338,
    cardHigh = 0xFF2B393E,
    text = Color(0xFFF1F4EF),
    secondary = Color(0xFFCBD5D3),
    muted = Color(0xFFA2B2B5),
    border = 0xFF35454A,
    accent = Color(0xFFB8F0D0),
    accentSoft = Color(0xFF2A4038),
    // The slate hierarchy has no "info blue": the legacy blue role (filled
    // CTAs, icon and link tints) resolves to the accent, so a filled button
    // is the design's mint CTA carrying the dark on-accent text.
    info = Color(0xFFB8F0D0),
    negative = Color(0xFFF1A396),
    gold = Color(0xFFE3CA92),
).copy(
    // on-accent text, and the deep panels that used to be navy
    navyPanel = Color(0xFF121A1D),
    navyDeep = Color(0xFF0C1518),
)

/** Summer — warm dark (design `theme-summer-*` variables). */
val SummerDarkPalette = darkPalette(
    background = 0xFF17140F,
    surfaceDeep = 0xFF1B1813,
    elevated = 0xFF211D16,
    raised = 0xFF26211A,
    card = 0xFF2B261C,
    cardAlt = 0xFF332C20,
    cardHigh = 0xFF382F22,
    text = Color(0xFFF7ECD5),
    secondary = Color(0xFFD4BE98),
    muted = Color(0xFFA29170),
    border = 0xFF4A3A25,
    accent = Color(0xFFF5BA59),
    accentSoft = Color(0x33F5BA59),
    info = Color(0xFF8BD3C7),
    negative = Color(0xFFFF8C78),
)

/** Orchid — violet dark (design `theme-bloom-*` variables). */
val OrchidDarkPalette = darkPalette(
    background = 0xFF1A1420,
    surfaceDeep = 0xFF1F1826,
    elevated = 0xFF251B2B,
    raised = 0xFF2A1F31,
    card = 0xFF302337,
    cardAlt = 0xFF3B2C42,
    cardHigh = 0xFF423049,
    text = Color(0xFFF7EBF5),
    secondary = Color(0xFFD8C0D8),
    muted = Color(0xFFAD91AE),
    border = 0xFF503956,
    accent = Color(0xFFF2A9D0),
    accentSoft = Color(0x33F2A9D0),
    info = Color(0xFFB9A6E6),
    negative = Color(0xFFFF9D98),
)

/** Forest — mossy dark (design `theme-forest-*` variables). */
val ForestDarkPalette = darkPalette(
    background = 0xFF111A16,
    surfaceDeep = 0xFF15201A,
    elevated = 0xFF19241E,
    raised = 0xFF1E2B24,
    card = 0xFF22312A,
    cardAlt = 0xFF2A3B32,
    cardHigh = 0xFF2F4238,
    text = Color(0xFFE3EFE7),
    secondary = Color(0xFFB5C7B9),
    muted = Color(0xFF8AA092),
    border = 0xFF365143,
    accent = Color(0xFFA7D77E),
    accentSoft = Color(0x33A7D77E),
    info = Color(0xFF8BD3C7),
    negative = Color(0xFFF0A59A),
)

/** Light · Sovereign (design `theme-light-*` variables, frame tW9BY). */
val SovereignLightPalette = LedgerPalette(
    canvas = Color(0xFFF5F7F2),
    surface = Color(0xFFFAFBF8),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFEEF1EC),
    cardHigh = Color(0xFFEEF1EC),
    textPrimary = Color(0xFF18231D),
    textOnColor = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF4F5D54),
    textTertiary = Color(0xFF68746D),
    textMuted = Color(0xFF68746D),
    textMutedAlt = Color(0xFF4F5D54),
    navyPanel = Color(0xFFEEF2FA),
    navyDeep = Color(0xFFE3EAF6),
    steel = Color(0xFFDDE5DD),
    green = Color(0xFF167A55),
    gold = Color(0xFF8A6A12),
    // no info-blue in the Sovereign light hierarchy either (see dark): the
    // filled CTA is the deep-green accent with light text
    blue = Color(0xFF167A55),
    blueSoft = Color(0xFFDDF2E5),
    error = Color(0xFFB74740),
    scrim = Color(0xFF0F172A),
    greenGlow = Color(0xFFDDF2E5),
    greenSoft = Color(0x33167A55),
    goldGlow = Color(0x128A6A12),
    blueGlow = Color(0x12167A55),
    surfaceBlur = Color(0xFFFAFBF8).copy(alpha = 0.70f),
    gridLine = Color(0xFF18231D).copy(alpha = 0.10f),
    borderSoft = Color(0xFF18231D).copy(alpha = 0.10f),
    glossTop = Color(0xFF18231D).copy(alpha = 0.04f),
    glossBottom = Color(0xFF18231D).copy(alpha = 0.015f),
    // light chrome: a white specular line would vanish on light glass —
    // use the dark hairline family (borderSoft) so the capsule reads
    glassEdge = Color(0xFF18231D).copy(alpha = 0.14f),
)

/** Darken a dark-palette accent for use as text/icon color on light
 *  surfaces (keeps the hue, adds contrast). */
private fun darkenForLight(c: Color): Color =
    Color(c.red * 0.70f, c.green * 0.70f, c.blue * 0.70f, c.alpha)

/**
 * Light variant of a dark palette: Sovereign-light neutrals (backgrounds,
 * text — tuned for legibility) carrying the palette's accent identity.
 */
private fun lightVariant(base: LedgerPalette): LedgerPalette =
    SovereignLightPalette.copy(
        green = darkenForLight(base.green),
        gold = darkenForLight(base.gold),
        blue = darkenForLight(base.blue),
        blueSoft = base.blueSoft,
        greenGlow = base.greenGlow,
        greenSoft = base.greenSoft,
        goldGlow = base.goldGlow,
        blueGlow = base.blueGlow,
    )

/** Light · Summer (Sovereign-light neutrals + Summer accents). */
val SummerLightPalette = lightVariant(SummerDarkPalette)

/** Light · Orchid (Sovereign-light neutrals + Orchid accents). */
val OrchidLightPalette = lightVariant(OrchidDarkPalette)

/** Light · Forest (Sovereign-light neutrals + Forest accents). */
val ForestLightPalette = lightVariant(ForestDarkPalette)

/** Palette for the current [mode]. Light keeps Sovereign-light neutrals
 *  (legibility) but takes each palette's accents, darkened for contrast. */
fun resolvePalette(mode: LedgerThemeMode, palette: LedgerColorPalette, systemDark: Boolean): LedgerPalette {
    val dark = when (mode) {
        LedgerThemeMode.DARK -> true
        LedgerThemeMode.LIGHT -> false
        LedgerThemeMode.SYSTEM -> systemDark
    }
    return if (dark) {
        when (palette) {
            LedgerColorPalette.SOVEREIGN -> SovereignDarkPalette
            LedgerColorPalette.SUMMER -> SummerDarkPalette
            LedgerColorPalette.ORCHID -> OrchidDarkPalette
            LedgerColorPalette.FOREST -> ForestDarkPalette
        }
    } else {
        when (palette) {
            LedgerColorPalette.SOVEREIGN -> SovereignLightPalette
            LedgerColorPalette.SUMMER -> SummerLightPalette
            LedgerColorPalette.ORCHID -> OrchidLightPalette
            LedgerColorPalette.FOREST -> ForestLightPalette
        }
    }
}

/** Provided by [ExchangeCurrencyAppTheme]; defaults to Sovereign dark. */
val LocalLedgerPalette = staticCompositionLocalOf { SovereignDarkPalette }

/**
 * Semantic token accessors (design roles, `ui-design.pen` of record).
 * Every token reads the active [LedgerPalette] — screens never change.
 * Getters mirror `MaterialTheme.colorScheme` (@Composable + read-only).
 */
object LedgerColors {

    // ---- Backgrounds (layered) ----
    val Canvas: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.canvas
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.surface
    val SurfaceElevated: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.surfaceElevated
    val SurfaceRaised: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.surfaceRaised

    // ---- Card / surface fills ----
    val Card: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.card
    val CardAlt: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.cardAlt
    val CardHigh: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.cardHigh

    // ---- Text ----
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textPrimary
    val TextOnColor: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textOnColor
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textSecondary
    val TextTertiary: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textTertiary

    // ---- Muted labels / dividers-adjacent ----
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textMuted
    val TextMutedAlt: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.textMutedAlt

    // ---- Deep navy info surfaces ----
    val NavyPanel: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.navyPanel
    val NavyDeep: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.navyDeep
    val Steel: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.steel

    // ---- Accents ----
    val Green: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.green
    val Gold: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.gold
    val Blue: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.blue
    val BlueSoft: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.blueSoft

    // ---- Status ----
    val Error: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.error

    // ---- Overlays ----
    val Scrim: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.scrim

    // ---- Alpha helpers (glows / glass tints used by the design) ----
    val GreenGlow: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.greenGlow
    val GreenSoft: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.greenSoft
    val GoldGlow: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.goldGlow
    val BlueGlow: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.blueGlow
    val SurfaceBlur: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.surfaceBlur

    // ---- Hairlines / chart ----
    val GridLine: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.gridLine
    val BorderSoft: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.borderSoft
    val GlossTop: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.glossTop
    val GlossBottom: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.glossBottom
    val GlassEdge: Color
        @Composable @ReadOnlyComposable get() = LocalLedgerPalette.current.glassEdge
}
