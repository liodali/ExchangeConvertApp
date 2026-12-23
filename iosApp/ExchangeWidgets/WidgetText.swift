import Foundation

// MARK: - Swift port of shared/.../domain/models/WidgetText.kt
//
// How the single-market widget writes its numbers — money the way people
// read it, not a raw exchange rate. Locale-stable on purpose (Western
// digits, "." and ","), like the rest of the app's numbers: the Android
// widget, the config sheet's preview and this extension all write the
// same strings.

private let pow10: [Int64] = [1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000]

/** "1234567" → "1,234,567". */
private func groupThousands(_ whole: Int64) -> String {
    if whole >= -999 && whole <= 999 { return String(whole) }
    let chars = Array(String(abs(whole)))
    var groups: [String] = []
    var index = chars.count % 3
    if index > 0 { groups.append(String(chars[0..<index])) }
    while index < chars.count {
        groups.append(String(chars[index..<min(index + 3, chars.count)]))
        index += 3
    }
    let text = groups.joined(separator: ",")
    return whole < 0 ? "-" + text : text
}

/// An amount without its currency: whole from 100 ("205", "1,083"), two
/// decimals from 1 ("41.07"), four from 0.01 ("0.0391"), six below.
func formatWidgetNumber(_ value: Double) -> String {
    if value.isNaN || value.isInfinite { return "—" }
    let magnitude = abs(value)
    let decimals: Int = {
        if magnitude >= 99.995 { return 0 }
        if magnitude >= 0.99995 { return 2 }
        if magnitude >= 0.009_999_5 { return 4 }
        return 6
    }()
    let factor = pow10[decimals]
    let scaled = Int64((magnitude * Double(factor)).rounded())
    let whole = scaled / factor
    var text = groupThousands(whole)
    if decimals > 0 {
        text += "." + String(repeating: "0", count: decimals - String(scaled % factor).count) + String(scaled % factor)
    }
    return value < 0 && scaled != 0 ? "-" + text : text
}

/// A money amount with its currency: "€41.07" when the currency has a sign
/// of its own, "41.07 TND" with its code when it does not (the ISO way).
func formatWidgetMoney(_ value: Double, code: String, symbol: String?) -> String {
    let number = formatWidgetNumber(value)
    return symbol.map { $0 + number } ?? "\(number) \(code)"
}

/// "1,000 CZK" — the base side of a conversion. A whole amount is written
/// whole ("1", not "1.00").
func formatWidgetAmount(_ value: Double, code: String) -> String {
    formatWidgetCount(value) + " " + code
}

/// A price with its currency — the widget's main number. From one unit up
/// it always keeps its cents ("€937.50", "€41.07"); under one unit it
/// shows four decimals ("€0.0411").
func formatWidgetPrice(_ value: Double, code: String, symbol: String?) -> String {
    let number: String
    if !value.isFinite {
        number = formatWidgetNumber(value)
    } else if abs(value) >= 0.99995 {
        let scaled = Int64((abs(value) * 100).rounded())
        let sign = value < 0 && scaled != 0 ? "-" : ""
        number = sign + groupThousands(scaled / 100) + "." + String(repeating: "0", count: 2 - String(scaled % 100).count) + String(scaled % 100)
    } else if abs(value) >= 0.009_999_5 {
        let scaled = Int64((abs(value) * 10_000).rounded())
        let sign = value < 0 && scaled != 0 ? "-" : ""
        number = sign + "0." + String(repeating: "0", count: 4 - String(scaled).count) + String(scaled)
    } else {
        number = formatWidgetNumber(value)
    }
    return symbol.map { $0 + number } ?? "\(number) \(code)"
}

/// "1" · "1,000" — a count or an amount: whole numbers are written whole.
func formatWidgetCount(_ value: Double) -> String {
    if value.isFinite && abs(value - value.rounded()) < 1e-9 {
        return groupThousands(Int64(value.rounded()))
    }
    return formatWidgetNumber(value)
}

/// The unit exchange rate with the design's precision ladder — two decimals
/// from 100, four from 1, five from 0.01, seven below.
func formatUnitRate(_ rate: Double) -> String {
    if rate.isNaN || rate.isInfinite { return "—" }
    let decimals: Int = {
        if rate >= 100.0 { return 2 }
        if rate >= 1.0 { return 4 }
        if rate >= 0.01 { return 5 }
        return 7
    }()
    let factor = pow10[decimals]
    let scaled = Int64((abs(rate) * Double(factor)).rounded())
    let text = groupThousands(scaled / factor) + "." + String(repeating: "0", count: decimals - String(scaled % factor).count) + String(scaled % factor)
    return rate < 0 && scaled != 0 ? "-" + text : text
}

/// "0.10" — a day change in percent, without its sign (the arrow carries it).
func formatWidgetPercent(_ value: Double) -> String {
    if value.isNaN || value.isInfinite { return "—" }
    let scaled = Int64((abs(value) * 100).rounded())
    return String(scaled / 100) + "." + String(repeating: "0", count: 2 - String(scaled % 100).count) + String(scaled % 100)
}

// MARK: - WidgetLabels (the strings one render writes)

/// The presets' DTO counterpart (Kotlin `WidgetConfig` — extra JSON keys
/// are ignored, a null amount decodes to nil).
struct WidgetConfigDTO: Codable {
    var base: String
    var quote: String
    /// The stored amount; nil when absent (Kotlin `baseAmount` → 1).
    var amount: Double?
    var unitName: String?
    var themeName: String?

    /// The widget's elements — the per-size defaults (the AppIntent picks
    /// the pair, theme, amount and range; the elements grow with the size).
    func effectiveElements(_ sizeClass: WidgetSizeClass) -> [WidgetElement] {
        WidgetLayout.defaultElementsFor(sizeClass)
    }

    var baseAmount: Double {
        guard let amount, amount.isFinite, amount > 0 else { return 1.0 }
        return amount
    }
}

/// One daily point of a chart series (Kotlin `WidgetSeriesPoint`).
struct WidgetSeriesPointDTO: Codable {
    let day: String
    let rate: Double
}

/// A chart series for one pair and range (Kotlin `WidgetSeries`).
struct WidgetSeriesDTO: Codable {
    let base: String
    let quote: String
    let range: String
    let points: [WidgetSeriesPointDTO]
    let fetchedAt: Double

    var high: Double? { points.map { $0.rate }.max() }
    var low: Double? { points.map { $0.rate }.min() }
    /// The line rises over the range (last point not below the first).
    var isRising: Bool { points.count < 2 || (points.last?.rate ?? 0) >= (points.first?.rate ?? 0) }
}

/// Everything the single-market widget writes for one pair, resolved once
/// per render — so what is measured is what is drawn (Kotlin `WidgetLabels`).
struct WidgetLabels {
    /// "1,000 CZK" — what the big number converts.
    let amount: String
    /// "€41.07" — amount of the base, in the quote, cents and all.
    let rate: String
    /// Day change in percent; nil without a previous close.
    let dayDeltaPercent: Double?
    /// Two points make a line: one point is not a series.
    let hasSeries: Bool
    /// ISO day of the rate shown (series' last day, else the fetch day).
    let lastDay: String?
    /// "1 EUR = 24.3479 CZK" — nil for a rate that cannot be inverted.
    let inverse: String?
    /// The range's low and high, in the widget's own amount.
    let low: String?
    let high: String?
    /// The quick amounts panel's rows (preset, value in the quote).
    let quickRows: [(preset: String, value: String)]

    init(config: WidgetConfigDTO, snapshot: WidgetSnapshotDTO, series: WidgetSeriesDTO?, quoteSymbol: String?) {
        amount = formatWidgetAmount(config.baseAmount, code: config.base)
        rate = formatWidgetPrice(config.baseAmount * snapshot.rate, code: config.quote, symbol: quoteSymbol)
        dayDeltaPercent = {
            guard let prevClose = snapshot.prevClose, prevClose > 0 else { return nil }
            return (snapshot.rate - prevClose) / prevClose * 100.0
        }()
        hasSeries = (series?.points.count ?? 0) >= 2
        lastDay = {
            if let day = series?.points.last?.day, !day.isEmpty { return day }
            return snapshot.fetchedAt > 0 ? DateUtils.isoDate(epochMillis: snapshot.fetchedAt) : nil
        }()
        inverse = snapshot.rate > 0
            ? "1 \(config.quote) = \(formatUnitRate(1.0 / snapshot.rate)) \(config.base)"
            : nil
        low = series?.low.map { formatWidgetPrice(config.baseAmount * $0, code: config.quote, symbol: quoteSymbol) }
        high = series?.high.map { formatWidgetPrice(config.baseAmount * $0, code: config.quote, symbol: quoteSymbol) }
        quickRows = quickAmountPresets.map { preset in
            (formatWidgetNumber(preset), formatWidgetMoney(preset * snapshot.rate, code: config.quote, symbol: quoteSymbol))
        }
    }
}

enum DateUtils {
    /// "Dec 17" — the day of an ISO date or of an epoch-millis timestamp,
    /// pinned to UTC wherever the phone is.
    static func dayLabel(isoDay: String?, epochMillis: Double, locale: Locale) -> String? {
        let day: String?
        if let isoDay, !isoDay.isEmpty {
            day = isoDay
        } else if epochMillis > 0 {
            day = isoDate(epochMillis: epochMillis)
        } else {
            day = nil
        }
        guard let day else { return nil }
        let parts = day.split(separator: "-")
        guard parts.count == 3,
              let year = Int(parts[0]), let month = Int(parts[1]), let dayOfMonth = Int(parts[2])
        else { return nil }
        var components = DateComponents()
        components.year = year
        components.month = month
        components.day = dayOfMonth
        components.hour = 12 // the ISO day is a civil date: read it at noon UTC
        components.timeZone = TimeZone(identifier: "UTC")
        guard let date = Calendar(identifier: .gregorian).date(from: components) else { return nil }
        let format = DateFormatter()
        format.locale = locale
        format.timeZone = TimeZone(identifier: "UTC")
        format.dateFormat = "MMM d"
        return format.string(from: date)
    }

    static func isoDate(epochMillis: Double) -> String? {
        let date = Date(timeIntervalSince1970: epochMillis / 1000.0)
        let format = DateFormatter()
        format.timeZone = TimeZone(identifier: "UTC")
        format.dateFormat = "yyyy-MM-dd"
        return format.string(from: date)
    }
}
