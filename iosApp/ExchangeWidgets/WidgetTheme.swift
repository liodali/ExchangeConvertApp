import Foundation
import SwiftUI

// MARK: - Swift port of shared/.../ui/theme/WidgetTheme.kt
//
// The widget themes are the app's own palettes: Dinarly (Sovereign dark),
// Summer, Orchid, Forest (dark) and Light (Sovereign light), with Graphite
// as the default. Values mirror the resolved Kotlin tokens.

struct WidgetThemeColors {
    let stored: String
    let label: String
    /// The card background.
    let surface: Color
    /// Inner panels (the quick amounts list).
    let panel: Color
    /// Buttons on the card (the refresh button's disc).
    let control: Color
    let textPrimary: Color
    let textSecondary: Color
    let textMuted: Color
    /// The chart line and rising accents.
    let accent: Color
    /// Falling chart line and negative accents.
    let negative: Color
    /// The fill under a rising chart line where it meets it (fades down).
    let chartFill: Color

    private init(stored: String, label: String,
                 surface: UInt32, panel: UInt32, control: UInt32,
                 textPrimary: UInt32, textSecondary: UInt32, textMuted: UInt32,
                 accent: UInt32, negative: UInt32, fillAlpha: Double) {
        self.stored = stored
        self.label = label
        self.surface = Color(hex: surface)
        self.panel = Color(hex: panel)
        self.control = Color(hex: control)
        self.textPrimary = Color(hex: textPrimary)
        self.textSecondary = Color(hex: textSecondary)
        self.textMuted = Color(hex: textMuted)
        self.accent = Color(hex: accent)
        self.negative = Color(hex: negative)
        self.chartFill = Color(hex: accent, alpha: fillAlpha)
    }

    /// The classic dark look — the default.
    static let graphite = WidgetThemeColors(
        stored: "graphite", label: "Graphite",
        surface: 0xFF2A2A2A, panel: 0xFF353534, control: 0xFF3D3D3C,
        textPrimary: 0xFFE5E2E1, textSecondary: 0xFFC5C6CD, textMuted: 0xFF9899A0,
        accent: 0xFF4EDEA3, negative: 0xFFFFB4AB, fillAlpha: 0.35,
    )

    /// The app's Sovereign dark palette as a widget.
    static let dinarly = WidgetThemeColors(
        stored: "dinarly", label: "Dinarly",
        surface: 0xFF1C272B, panel: 0xFF263338, control: 0xFF2B393E,
        textPrimary: 0xFFF1F4EF, textSecondary: 0xFFCBD5D3, textMuted: 0xFFA2B2B5,
        accent: 0xFFB8F0D0, negative: 0xFFF1A396, fillAlpha: 0.35,
    )

    /// The app's Summer dark palette as a widget.
    static let summer = WidgetThemeColors(
        stored: "summer", label: "Summer",
        surface: 0xFF2B261C, panel: 0xFF332C20, control: 0xFF382F22,
        textPrimary: 0xFFF7ECD5, textSecondary: 0xFFD4BE98, textMuted: 0xFFA29170,
        accent: 0xFFF5BA59, negative: 0xFFFF8C78, fillAlpha: 0.35,
    )

    /// The app's Orchid dark palette as a widget.
    static let orchid = WidgetThemeColors(
        stored: "orchid", label: "Orchid",
        surface: 0xFF302337, panel: 0xFF3B2C42, control: 0xFF423049,
        textPrimary: 0xFFF7EBF5, textSecondary: 0xFFD8C0D8, textMuted: 0xFFAD91AE,
        accent: 0xFFF2A9D0, negative: 0xFFFF9D98, fillAlpha: 0.35,
    )

    /// The app's Forest dark palette as a widget.
    static let forest = WidgetThemeColors(
        stored: "forest", label: "Forest",
        surface: 0xFF22312A, panel: 0xFF2A3B32, control: 0xFF2F4238,
        textPrimary: 0xFFE3EFE7, textSecondary: 0xFFB5C7B9, textMuted: 0xFF8AA092,
        accent: 0xFFA7D77E, negative: 0xFFF0A59A, fillAlpha: 0.35,
    )

    /// The light look — Sovereign-light neutrals, deep-green accent.
    static let light = WidgetThemeColors(
        stored: "light", label: "Light",
        surface: 0xFFFFFFFF, panel: 0xFFEEF1EC, control: 0xFFEEF1EC,
        textPrimary: 0xFF18231D, textSecondary: 0xFF4F5D54, textMuted: 0xFF68746D,
        accent: 0xFF167A55, negative: 0xFFB74740, fillAlpha: 0.35,
    )

    static let entries = [graphite, dinarly, summer, orchid, forest, light]

    static func fromStored(_ value: String?) -> WidgetThemeColors {
        guard let value else { return graphite }
        switch value {
        case "porcelain": return light // retired bespoke theme migrates to Light
        case "mint": return forest
        case "ink": return dinarly
        default: return entries.first { $0.stored == value } ?? graphite
        }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha,
        )
    }
}

/// The quote currency's sign ("€") in the current locale, or nil when the
/// currency has no sign of its own (the code is written instead).
func currencySymbol(code: String, localeIdentifier: String) -> String? {
    let locale = NSLocale(localeIdentifier: localeIdentifier)
    let symbol = locale.displayName(forKey: .currencySymbol, value: code) as? String
    guard let symbol, !symbol.isEmpty, symbol != code else { return nil }
    return symbol
}
