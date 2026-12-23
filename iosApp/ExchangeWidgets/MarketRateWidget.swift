import WidgetKit
import SwiftUI
import AppIntents

// MARK: - Shared data (App Group, kotlinx-compatible Codable)

let appGroupID = "group.dali.hamza.ExchangeConvertApp"
let snapshotsKey = "widgets.snapshots.json"
let configsKey = "widgets.configs.json"
let seriesKey = "widgets.series.json"
let activeKey = "widgets.ios.active.json"
let marketsKey = "widgets.ios.markets.json"
let apiHostKey = "widgets.ios.apihost"
let sessionTokenKey = "widgets.ios.session_token"
/// Last-resort fetch host (the app exports its real one into the App Group).
let apiHostFallback = "https://exchange-api-staging.op.dev.kahuna.adetify.com"

/// Report what the system asked us to render — the app's "on your home
/// screen" list is detection-by-render (iOS has no widget enumeration).
/// The JSON array is written as a STRING: the Kotlin reader decodes
/// `stringForKey` and a Data value would read back as nil.
func reportActive(pair: String) {
    guard let defaults = appGroupDefaults() else { return }
    // tolerate a data-written value from older builds, then append
    let raw = defaults.string(forKey: activeKey)
        ?? (defaults.data(forKey: activeKey)).flatMap { String(data: $0, encoding: .utf8) }
    var list = (raw.flatMap { try? JSONDecoder().decode([String].self, from: Data($0.utf8)) }) ?? []
    if !list.contains(pair) {
        list.append(pair)
        defaults.set(jsonEncode(list), forKey: activeKey)
    }
}

private func jsonEncode(_ values: [String]) -> String {
    let encoder = JSONEncoder()
    return String(data: (try? encoder.encode(values)) ?? Data("[]".utf8), encoding: .utf8) ?? "[]"
}

/// Market-preference pairs exported by the app (grid widget source).
func readMarketPairs() -> [String] {
    guard let data = appGroupDefaults()?.data(forKey: marketsKey) else { return [] }
    return (try? JSONDecoder().decode([String].self, from: data)) ?? []
}

struct WidgetSnapshotDTO: Codable {
    let base: String
    let quote: String
    let rate: Double
    let prevClose: Double?
    let fetchedAt: Double
}

func appGroupDefaults() -> UserDefaults? {
    UserDefaults(suiteName: appGroupID)
}

func readSnapshots() -> [String: WidgetSnapshotDTO] {
    guard let data = appGroupDefaults()?.data(forKey: snapshotsKey) else { return [:] }
    let list = (try? JSONDecoder().decode([WidgetSnapshotDTO].self, from: data)) ?? []
    return Dictionary(uniqueKeysWithValues: list.map { ("\($0.base)/\($0.quote)", $0) })
}

func readSeries() -> [WidgetSeriesDTO] {
    guard let data = appGroupDefaults()?.data(forKey: seriesKey) else { return [] }
    return (try? JSONDecoder().decode([WidgetSeriesDTO].self, from: data)) ?? []
}

func readConfiguredPairs() -> [String] {
    guard let data = appGroupDefaults()?.data(forKey: configsKey) else { return [] }
    let list = (try? JSONDecoder().decode([WidgetConfigDTO].self, from: data)) ?? []
    return list.map { "\($0.base)/\($0.quote)" }
}

/// Direct fallback when no snapshot exists yet. The app exports its API
/// host + session token into the App Group, so this runs against the
/// production backend with the app's session; the staging host stays the
/// last resort (it answers without a token).
func fetchRate(base: String, quote: String) async -> Double? {
    let defaults = appGroupDefaults()
    let exportedHost = defaults?.string(forKey: apiHostKey)
    let token = defaults?.string(forKey: sessionTokenKey)
    if let exportedHost,
       let rate = await fetchRate(host: exportedHost, token: token, base: base, quote: quote) {
        return rate
    }
    return await fetchRate(host: apiHostFallback, token: nil, base: base, quote: quote)
}

private func fetchRate(host: String, token: String?, base: String, quote: String) async -> Double? {
    guard var comps = URLComponents(string: host + "/latest") else { return nil }
    comps.queryItems = [
        URLQueryItem(name: "base", value: base),
        URLQueryItem(name: "symbol", value: quote),
    ]
    guard let url = comps.url else { return nil }
    var request = URLRequest(url: url)
    if let token {
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
    }
    struct Response: Codable { let rates: [String: Double]? }
    guard let (data, httpResponse) = try? await URLSession.shared.data(for: request),
          (httpResponse as? HTTPURLResponse)?.statusCode == 200,
          let rates = (try? JSONDecoder().decode(Response.self, from: data))?.rates
    else { return nil }
    return rates[quote]
}

// MARK: - Configuration (AppIntents — pair, theme, amount, chart range)

/// A real enum (String raw values) — the AppIntents metadata processor
/// only accepts declared cases. Curated popular pairs (TND home market).
enum PairOption: String, AppEnum {
    case usdEur = "USD/EUR"
    case eurUsd = "EUR/USD"
    case usdTnd = "USD/TND"
    case eurTnd = "EUR/TND"
    case usdGbp = "USD/GBP"
    case gbpTnd = "GBP/TND"
    case usdJpy = "USD/JPY"
    case usdChf = "USD/CHF"
    case eurGbp = "EUR/GBP"
    case usdXau = "USD/XAU"
    case usdBtc = "USD/BTC"
    case eurSar = "EUR/SAR"

    static let typeDisplayRepresentation = TypeDisplayRepresentation(name: "Market")

    static let caseDisplayRepresentations: [PairOption: DisplayRepresentation] = [
        .usdEur: "USD/EUR", .eurUsd: "EUR/USD", .usdTnd: "USD/TND",
        .eurTnd: "EUR/TND", .usdGbp: "USD/GBP", .gbpTnd: "GBP/TND",
        .usdJpy: "USD/JPY", .usdChf: "USD/CHF", .eurGbp: "EUR/GBP",
        .usdXau: "USD/XAU", .usdBtc: "USD/BTC", .eurSar: "EUR/SAR",
    ]

    static let fallback = PairOption.usdEur

    var base: String { String(rawValue.prefix(3)) }
    var quote: String { String(rawValue.suffix(3)) }
}

/// The widget's theme — the app's own palettes (Graphite default).
enum ThemeOption: String, AppEnum, CaseIterable {
    case graphite = "graphite"
    case dinarly = "dinarly"
    case summer = "summer"
    case orchid = "orchid"
    case forest = "forest"
    case light = "light"

    static let typeDisplayRepresentation = TypeDisplayRepresentation(name: "Theme")

    static let caseDisplayRepresentations: [ThemeOption: DisplayRepresentation] = [
        .graphite: "Graphite", .dinarly: "Dinarly", .summer: "Summer",
        .orchid: "Orchid", .forest: "Forest", .light: "Light",
    ]

    var colors: WidgetThemeColors { WidgetThemeColors.fromStored(rawValue) }
}

/// How much of the base the big number converts (Kotlin `AMOUNT_PRESETS`).
enum AmountOption: Int, AppEnum, CaseIterable {
    case one = 1
    case ten = 10
    case hundred = 100
    case thousand = 1000
    case tenThousand = 10000

    static let typeDisplayRepresentation = TypeDisplayRepresentation(name: "Amount")

    static let caseDisplayRepresentations: [AmountOption: DisplayRepresentation] = [
        .one: "1", .ten: "10", .hundred: "100", .thousand: "1,000", .tenThousand: "10,000",
    ]

    var value: Double { Double(rawValue) }
}

/// The chart's window (Kotlin `WidgetChartRange`).
enum RangeOption: String, AppEnum, CaseIterable {
    case oneWeek = "ONE_WEEK"
    case oneMonth = "ONE_MONTH"
    case threeMonths = "THREE_MONTHS"
    case oneYear = "ONE_YEAR"

    static let typeDisplayRepresentation = TypeDisplayRepresentation(name: "Chart range")

    static let caseDisplayRepresentations: [RangeOption: DisplayRepresentation] = [
        .oneWeek: "1 week", .oneMonth: "1 month", .threeMonths: "3 months", .oneYear: "1 year",
    ]

    static let fallback = RangeOption.oneMonth
}

/// How a toggleable element answers in the widget setup (chart, min/max).
enum ElementOption: String, AppEnum, CaseIterable {
    case show = "show"
    case hide = "hide"

    static let typeDisplayRepresentation = TypeDisplayRepresentation(name: "Visibility")

    static let caseDisplayRepresentations: [ElementOption: DisplayRepresentation] = [
        .show: "Show", .hide: "Hide",
    ]
}

struct MarketRateIntent: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "Market"
    static var description = IntentDescription("A small converter for one pair: the amount in the base currency with the chart of the range.")

    @Parameter(title: "Market")
    var pair: PairOption?

    @Parameter(title: "Theme", default: ThemeOption.graphite)
    var theme: ThemeOption?

    @Parameter(title: "Amount", default: .thousand)
    var amount: AmountOption?

    @Parameter(title: "Chart range", default: .oneMonth)
    var range: RangeOption?

    @Parameter(title: "Chart", default: ElementOption.show)
    var chart: ElementOption?

    @Parameter(title: "Min / Max", default: ElementOption.show)
    var highLow: ElementOption?

    init() {}
}

// MARK: - Refresh (the Large layout's disc — fetches and repaints itself)

/// The refresh disc's action: fetches the pair's latest rate directly and
/// repaints every market widget from the refreshed snapshot.
struct RefreshMarketIntent: AppIntent {
    static var title: LocalizedStringResource = "Refresh"
    static var description = IntentDescription("Fetch the latest rate.")

    @Parameter(title: "Base")
    var base: String?

    @Parameter(title: "Quote")
    var quote: String?

    init() {}

    init(base: String, quote: String) {
        self.base = base
        self.quote = quote
    }

    func perform() async throws -> some IntentResult {
        guard let base, let quote else { return .result() }
        if let rate = await fetchRate(base: base, quote: quote) {
            var snapshots = Array(readSnapshots().values)
            if let index = snapshots.firstIndex(where: { $0.base == base && $0.quote == quote }) {
                let previous = snapshots[index]
                snapshots[index] = WidgetSnapshotDTO(
                    base: base, quote: quote, rate: rate,
                    prevClose: previous.prevClose, fetchedAt: Date().timeIntervalSince1970 * 1000,
                )
            } else {
                snapshots.append(WidgetSnapshotDTO(
                    base: base, quote: quote, rate: rate,
                    prevClose: nil, fetchedAt: Date().timeIntervalSince1970 * 1000,
                ))
            }
            if let data = try? JSONEncoder().encode(snapshots) {
                appGroupDefaults()?.set(data, forKey: snapshotsKey)
            }
            WidgetCenter.shared.reloadTimelines(ofKind: "MarketRate")
        }
        return .result()
    }
}

// MARK: - Timeline

struct MarketEntry: TimelineEntry {
    let date: Date
    let base: String
    let quote: String
    let amount: Double
    let theme: WidgetThemeColors
    let rangeDays: Int
    let rangeName: String
    let snapshot: WidgetSnapshotDTO?
    let series: WidgetSeriesDTO?
    var family: WidgetFamily = .systemSmall
    var isPlaceholder = false
    var chartHidden = false
    var highLowHidden = false
}

struct MarketRateProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> MarketEntry {
        MarketEntry(
            date: Date(), base: "USD", quote: "EUR", amount: 1000,
            theme: ThemeOption.graphite.colors, rangeDays: 30, rangeName: RangeOption.fallback.rawValue,
            snapshot: nil, series: nil, isPlaceholder: true,
        )
    }

    /// Snapshot + series for the configured pair: the App Group's cached
    /// store first, one direct fetch when nothing is cached yet.
    private func resolve(configuration: MarketRateIntent, family: WidgetFamily, date: Date = Date()) async -> MarketEntry {
        let option = configuration.pair ?? PairOption.fallback
        let range = configuration.range ?? RangeOption.fallback
        var snapshot = readSnapshots()["\(option.base)/\(option.quote)"]
        if snapshot == nil, let rate = await fetchRate(base: option.base, quote: option.quote) {
            snapshot = WidgetSnapshotDTO(
                base: option.base, quote: option.quote,
                rate: rate, prevClose: nil, fetchedAt: Date().timeIntervalSince1970 * 1000,
            )
        }
        let allSeries = readSeries()
        let series = allSeries.first { $0.base == option.base && $0.quote == option.quote && $0.range == range.rawValue }
            ?? allSeries.first { $0.base == option.base && $0.quote == option.quote }
        return MarketEntry(
            date: date,
            base: option.base, quote: option.quote,
            amount: (configuration.amount ?? .thousand).value,
            theme: (configuration.theme ?? .graphite).colors,
            rangeDays: 30, rangeName: range.rawValue,
            snapshot: snapshot, series: series, family: family,
            chartHidden: (configuration.chart ?? .show) == .hide,
            highLowHidden: (configuration.highLow ?? .show) == .hide,
        )
    }

    func entry(for configuration: MarketRateIntent) async -> MarketEntry {
        await resolve(configuration: configuration, family: .systemSmall)
    }

    func snapshot(for configuration: MarketRateIntent, in context: Context) async -> MarketEntry {
        await resolve(configuration: configuration, family: context.family)
    }

    func timeline(for configuration: MarketRateIntent, in context: Context) async -> Timeline<MarketEntry> {
        let option = configuration.pair ?? PairOption.fallback
        reportActive(pair: option.rawValue)
        // one entry per reload — the hourly reload re-fetches, and the app's
        // own refreshes push fresher snapshots into the App Group store
        let entry = await resolve(configuration: configuration, family: context.family, date: Date())
        return Timeline(
            entries: [entry],
            policy: .after(Calendar.current.date(byAdding: .hour, value: 1, to: Date())!),
        )
    }
}

// MARK: - The converter's words (localized like the Android widget)

/// "to" / "Low" / "High" in the phone's language — the same words the
/// Android widget writes (app strings, mirrored here).
func converterWords() -> (connector: String, low: String, high: String) {
    let code = Locale.current.language.languageCode?.identifier ?? "en"
    switch code {
    case "de": return ("in", "Tief", "Hoch")
    case "ar": return ("إلى", "الأدنى", "الأعلى")
    case "it": return ("in", "Min", "Max")
    case "es": return ("a", "Mín", "Máx")
    case "pt": return ("para", "Mín", "Máx")
    default: return ("to", "Low", "High")
    }
}

// MARK: - Views (the reference design: a small converter with the chart)

struct MarketRateEntryView: View {
    let entry: MarketEntry

    // iOS tinted/accented widget modes swap our surface for a system tint —
    // fixed theme colors would turn invisible. Use semantic colors there
    // and only paint the chosen theme in full-color mode.
    @Environment(\.widgetRenderingMode) private var renderingMode

    var body: some View {
        let colors = ResolvedColors(theme: entry.theme, renderingMode: renderingMode)
        Group {
            // no cached snapshot and no fallback rate: show an honest
            // placeholder instead of inventing a price
            if entry.isPlaceholder || entry.snapshot == nil {
                PlaceholderView(colors: colors)
            } else {
                MarketCardBody(entry: entry, snapshot: entry.snapshot!, colors: colors)
            }
        }
        .widgetURL(URL(string: "sovereign://history?base=\(entry.base)&quote=\(entry.quote)"))
    }
}

/// The theme's colors — or the system's semantic ones in tinted/accented mode.
struct ResolvedColors {
    let textPrimary: Color
    let textSecondary: Color
    let textMuted: Color
    let accent: Color
    let negative: Color
    let surface: Color
    let panel: Color
    let control: Color
    let chartLine: Color
    let chartFill: Color

    init(theme: WidgetThemeColors, renderingMode: WidgetRenderingMode) {
        if renderingMode == .fullColor {
            textPrimary = theme.textPrimary
            textSecondary = theme.textSecondary
            textMuted = theme.textMuted
            accent = theme.accent
            negative = theme.negative
            surface = theme.surface
            panel = theme.panel
            control = theme.control
            chartLine = theme.accent
            chartFill = theme.chartFill
        } else {
            textPrimary = .primary
            textSecondary = .secondary
            textMuted = .secondary.opacity(0.7)
            accent = .primary
            negative = .primary
            surface = .clear
            panel = .clear
            control = .clear
            chartLine = .primary
            chartFill = .primary.opacity(0.12)
        }
    }
}

private struct PlaceholderView: View {
    let colors: ResolvedColors

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("…")
                .font(.system(size: 24, weight: .bold))
                .foregroundStyle(colors.textPrimary)
            Text("Add from app")
                .font(.system(size: 9))
                .foregroundStyle(colors.textMuted)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
    }
}

/// One render: the plan decides the arrangement, the views draw it —
/// mirroring the Android `MarketRateWidget` layouts branch for branch.
private struct MarketCardBody: View {
    let entry: MarketEntry
    let snapshot: WidgetSnapshotDTO
    let colors: ResolvedColors

    var body: some View {
        GeometryReader { proxy in
            let widthDp = Int(proxy.size.width)
            let heightDp = Int(proxy.size.height)
            let contentHeight = heightDp - 2 * WidgetLayout.paddingVerticalDp
            let sizeClass = WidgetLayout.sizeClassOf(widthDp: widthDp, contentHeightDp: contentHeight)
            let labels = makeLabels(snapshot: snapshot)
            let config = WidgetConfigDTO(
                base: entry.base, quote: entry.quote,
                amount: entry.amount, unitName: nil, themeName: nil,
            )
            let drawable = drawableElements(config: config, sizeClass: sizeClass, labels: labels)
            let plan = WidgetLayout.plan(
                elements: drawable,
                widthDp: widthDp,
                contentHeightDp: contentHeight,
                labels: widgetLayoutLabels(labels),
                fontScale: 1.0,
            )
            body(for: plan, widthDp: widthDp, heightDp: heightDp, labels: labels)
                .padding(.horizontal, CGFloat(WidgetLayout.paddingHorizontalDp))
                .padding(.vertical, CGFloat(WidgetLayout.paddingVerticalDp))
        }
    }

    // ---- resolution ---------------------------------------------------------

    private func makeLabels(snapshot: WidgetSnapshotDTO) -> WidgetLabels {
        let series = seriesFor(rangeName: entry.rangeName)
        return WidgetLabels(
            config: WidgetConfigDTO(
                base: entry.base, quote: entry.quote,
                amount: entry.amount, unitName: nil, themeName: nil,
            ),
            snapshot: snapshot,
            series: series,
            quoteSymbol: currencySymbol(code: entry.quote, localeIdentifier: Locale.current.identifier),
        )
    }

    private func seriesFor(rangeName: String) -> WidgetSeriesDTO? {
        let all = readSeries()
        return all.first { $0.base == entry.base && $0.quote == entry.quote && $0.range == rangeName }
            ?? all.first { $0.base == entry.base && $0.quote == entry.quote }
    }

    /// The elements that have their data right now (Kotlin `marketWidgetPlan`'s
    /// data filter) minus the ones the user hid: the chart and the low/high
    /// need a series, the day change a previous close, the inverse a rate
    /// above zero.
    private func drawableElements(config: WidgetConfigDTO, sizeClass: WidgetSizeClass, labels: WidgetLabels) -> [WidgetElement] {
        let series = seriesFor(rangeName: entry.rangeName)
        let hasSeries = (series?.points.count ?? 0) >= 2
        return config.effectiveElements(sizeClass).filter { element in
            if element == .chart { return hasSeries && !entry.chartHidden }
            if element == .periodHighLow { return hasSeries && !entry.highLowHidden }
            switch element {
            case .dayChange: return labels.dayDeltaPercent != nil
            case .inverseRate: return snapshot.rate > 0
            default: return true
            }
        }
    }

    private func widgetLayoutLabels(_ labels: WidgetLabels) -> WidgetLayoutLabels {
        let words = converterWords()
        let date = DateUtils.dayLabel(isoDay: labels.lastDay, epochMillis: 0, locale: .current)
        return WidgetLayoutLabels(
            rate: labels.rate,
            amount: labels.amount,
            dayChange: labels.dayDeltaPercent.map { formatWidgetPercent($0) },
            date: date,
            inverse: labels.inverse,
            low: labels.low,
            high: labels.high,
            lowLabel: words.low,
            highLabel: words.high,
        )
    }

    // ---- the layouts --------------------------------------------------------

    @ViewBuilder
    private func body(for plan: WidgetLayoutPlan, widthDp: Int, heightDp: Int, labels: WidgetLabels) -> some View {
        switch plan.sizeClass {
        case .small:
            SmallBody(entry: entry, colors: colors, plan: plan, labels: labels)
        case .wide:
            WideBody(entry: entry, colors: colors, plan: plan, widthDp: widthDp, labels: labels)
        case .large:
            LargeBody(entry: entry, colors: colors, plan: plan, labels: labels)
        }
    }
}

// ---- the shared pieces ------------------------------------------------------

/// The pair label, the big converted number and what belongs under it.
private struct TextsColumn: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String)

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if plan.visible.contains(.pair) {
                Text("\(entry.base) \(words.connector) \(entry.quote)")
                    .font(.system(size: CGFloat(plan.pairSp), weight: .regular))
                    .foregroundStyle(colors.textSecondary)
                    .lineLimit(1)
            }
            RateText(colors: colors, plan: plan, labels: labels)
            if plan.metaRow {
                MetaLine(entry: entry, colors: colors, plan: plan, labels: labels)
            } else {
                StackedMeta(entry: entry, colors: colors, plan: plan, labels: labels)
            }
            InverseText(colors: colors, plan: plan, labels: labels)
        }
    }
}

/// The chart with the low and the high under it — or, without a chart, the
/// low and the high alone.
private struct UnderTheTexts: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String)

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if plan.hasChart {
                Spacer().frame(height: CGFloat(WidgetLayout.gapDp))
                SparklineView(
                    values: entry.series?.points.map { $0.rate } ?? [],
                    lineColor: (entry.series?.isRising ?? true) ? colors.chartLine : colors.negative,
                    fillColor: (entry.series?.isRising ?? true) ? colors.chartFill : colors.negative.opacity(0.35),
                )
                .frame(width: CGFloat(plan.chartWidthDp), height: CGFloat(plan.chartHeightDp))
            }
            LowHighBlock(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
        }
    }
}

/// Large: the pair label with the refresh disc at the end of its row.
private struct HeaderRow: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let words: (connector: String, low: String, high: String)

    var body: some View {
        HStack(spacing: 0) {
            Text("\(entry.base) \(words.connector) \(entry.quote)")
                .font(.system(size: CGFloat(plan.pairSp), weight: .regular))
                .foregroundStyle(colors.textSecondary)
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
            if plan.showsRefresh {
                Button(intent: RefreshMarketIntent(base: entry.base, quote: entry.quote)) {
                    ZStack {
                        Circle().fill(colors.control)
                        Image(systemName: "arrow.clockwise")
                            .font(.system(size: CGFloat(WidgetLayout.refreshIconDp - 4), weight: .semibold))
                            .foregroundStyle(colors.textPrimary)
                    }
                    .frame(width: CGFloat(WidgetLayout.refreshButtonDp), height: CGFloat(WidgetLayout.refreshButtonDp))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

private struct RateText: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        Text(labels.rate)
            .font(.system(size: CGFloat(plan.rateSp), weight: .bold))
            .foregroundStyle(colors.textPrimary)
            .lineLimit(1)
    }
}

private struct AmountText: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        Text(labels.amount)
            .font(.system(size: CGFloat(plan.amountSp), weight: .regular))
            .foregroundStyle(colors.textSecondary)
            .lineLimit(1)
    }
}

/// "0.10% ↑" — the change without its sign; the arrow carries it. The arrow
/// is drawn, not typed: the glyph is missing from some phones' fonts.
private struct DayChangeText: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        if let delta = labels.dayDeltaPercent {
            HStack(spacing: CGFloat(WidgetLayout.chipArrowGapDp)) {
                Text(formatWidgetPercent(delta) + "%")
                    .font(.system(size: CGFloat(plan.textSp), weight: .bold))
                    .foregroundStyle(delta >= 0 ? colors.accent : colors.negative)
                DayChangeArrow(
                    rising: delta >= 0,
                    side: CGFloat(plan.arrowDp),
                    color: delta >= 0 ? colors.accent : colors.negative,
                )
            }
        }
    }
}

private struct DateText: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        Text(labels.lastDay.flatMap { DateUtils.dayLabel(isoDay: $0, epochMillis: 0, locale: .current) } ?? "")
            .font(.system(size: CGFloat(plan.dateSp), weight: .regular))
            .foregroundStyle(colors.textMuted)
    }
}

private struct InverseText: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        if plan.visible.contains(.inverseRate) {
            Text(labels.inverse ?? "")
                .font(.system(size: CGFloat(plan.smallSp), weight: .regular))
                .foregroundStyle(colors.textSecondary)
                .lineLimit(plan.inverseRateLines)
                .padding(.top, CGFloat(WidgetLayout.gapDp))
        }
    }
}

/// One line: the amount, the day change, the date.
private struct MetaLine: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        HStack(spacing: CGFloat(WidgetLayout.metaGapDp)) {
            AmountText(colors: colors, plan: plan, labels: labels)
            if plan.visible.contains(.dayChange) {
                Spacer().frame(width: CGFloat(WidgetLayout.metaGapDp))
                DayChangeText(colors: colors, plan: plan, labels: labels)
            }
            if plan.visible.contains(.date) {
                Spacer().frame(width: CGFloat(WidgetLayout.metaGapDp))
                DateText(colors: colors, plan: plan, labels: labels)
            }
        }
    }
}

/// Stacked: the amount, then the day change and the date on their own lines.
private struct StackedMeta: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            AmountText(colors: colors, plan: plan, labels: labels)
            // on the small card the lines under the amount get air above them
            let gap = plan.sizeClass == .small ? WidgetLayout.gapDp : 0
            if plan.visible.contains(.dayChange) {
                Spacer().frame(height: CGFloat(gap))
                DayChangeText(colors: colors, plan: plan, labels: labels)
            }
            if plan.visible.contains(.date) {
                Spacer().frame(height: CGFloat(WidgetLayout.gapDp))
                DateText(colors: colors, plan: plan, labels: labels)
            }
        }
    }
}

/// The range's low and high. Two label-over-value columns when they fit
/// side by side; on a narrow widget "Low …… €40.85" rows instead.
private struct LowHighBlock: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String)

    var body: some View {
        if plan.visible.contains(.periodHighLow), let low = labels.low, let high = labels.high {
            VStack(alignment: .leading, spacing: 0) {
                Spacer().frame(height: CGFloat(WidgetLayout.gapDp))
                if plan.highLowRows {
                    LowHighRow(label: words.low, value: low, colors: colors, plan: plan)
                    LowHighRow(label: words.high, value: high, colors: colors, plan: plan)
                } else {
                    HStack(spacing: CGFloat(WidgetLayout.highLowGapDp)) {
                        VStack(alignment: .leading, spacing: 0) {
                            LowHighLabel(words.low, colors: colors, plan: plan)
                            LowHighValue(low, colors: colors, plan: plan)
                        }
                        VStack(alignment: .leading, spacing: 0) {
                            LowHighLabel(words.high, colors: colors, plan: plan)
                            LowHighValue(high, colors: colors, plan: plan)
                        }
                    }
                }
            }
        }
    }
}

private struct LowHighRow: View {
    let label: String
    let value: String
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan

    var body: some View {
        HStack(spacing: 0) {
            Text(label)
                .font(.system(size: CGFloat(plan.smallSp), weight: .regular))
                .foregroundStyle(colors.textMuted)
                .frame(maxWidth: .infinity, alignment: .leading)
            Text(value)
                .font(.system(size: CGFloat(plan.valueSp), weight: .bold))
                .foregroundStyle(colors.textPrimary)
                .lineLimit(1)
        }
    }
}

private struct LowHighLabel: View {
    let label: String
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan

    init(_ label: String, colors: ResolvedColors, plan: WidgetLayoutPlan) {
        self.label = label
        self.colors = colors
        self.plan = plan
    }

    var body: some View {
        Text(label)
            .font(.system(size: CGFloat(plan.smallSp), weight: .regular))
            .foregroundStyle(colors.textMuted)
    }
}

private struct LowHighValue: View {
    let value: String
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan

    init(_ value: String, colors: ResolvedColors, plan: WidgetLayoutPlan) {
        self.value = value
        self.colors = colors
        self.plan = plan
    }

    var body: some View {
        Text(value)
            .font(.system(size: CGFloat(plan.valueSp), weight: .bold))
            .foregroundStyle(colors.textPrimary)
            .lineLimit(1)
    }
}

/// The quick amounts panel: four presets with each converted at the current rate.
private struct QuickAmountsPanel: View {
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels

    var body: some View {
        VStack(alignment: .leading, spacing: CGFloat(WidgetLayout.panelGapDp)) {
            ForEach(labels.quickRows, id: \.preset) { row in
                HStack(spacing: 0) {
                    Text(row.preset)
                        .font(.system(size: CGFloat(plan.panelLabelSp), weight: .regular))
                        .foregroundStyle(colors.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(row.value)
                        .font(.system(size: CGFloat(plan.panelValueSp), weight: .bold))
                        .foregroundStyle(colors.textPrimary)
                        .lineLimit(1)
                }
            }
        }
        .padding(.horizontal, CGFloat(WidgetLayout.panelPaddingDp))
        .padding(.vertical, CGFloat(WidgetLayout.panelPaddingDp))
        .background(colors.panel)
        .clipShape(RoundedRectangle(cornerRadius: CGFloat(WidgetLayout.panelCornerDp)))
    }
}

// ---- the three layouts ------------------------------------------------------

/// Small: everything stacks and the chart takes what is left; without a
/// chart the block sits in the middle of the cell.
private struct SmallBody: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String) = converterWords()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TextsColumn(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
            UnderTheTexts(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: plan.hasChart ? .top : .center)
    }
}

/// Wide: the chart in a column right of the texts; without a chart, the
/// quick amounts panel is what stands beside them; a cell too short for
/// the pair label shows the big number and one line under it.
private struct WideBody: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let widthDp: Int
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String) = converterWords()

    var body: some View {
        Group {
            if plan.chartBesideTexts {
                HStack(alignment: .top, spacing: 0) {
                    TextsColumn(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Spacer().frame(width: CGFloat(WidgetLayout.columnGapDp))
                    VStack(alignment: .leading, spacing: 0) {
                        UnderTheTexts(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                    }
                    .frame(width: CGFloat(plan.chartWidthDp))
                }
            } else if plan.panelBesideTexts {
                VStack(alignment: .leading, spacing: 0) {
                    HStack(alignment: .top, spacing: 0) {
                        TextsColumn(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Spacer().frame(width: CGFloat(WidgetLayout.columnGapDp))
                        QuickAmountsPanel(colors: colors, plan: plan, labels: labels)
                            .frame(width: CGFloat(WidgetLayout.panelWidthDp))
                    }
                    LowHighBlock(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                }
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    TextsColumn(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                    LowHighBlock(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }
}

/// Large: everything stacks under a header with the refresh disc.
private struct LargeBody: View {
    let entry: MarketEntry
    let colors: ResolvedColors
    let plan: WidgetLayoutPlan
    let labels: WidgetLabels
    let words: (connector: String, low: String, high: String) = converterWords()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HeaderRow(entry: entry, colors: colors, plan: plan, words: words)
            RateText(colors: colors, plan: plan, labels: labels)
            MetaLine(entry: entry, colors: colors, plan: plan, labels: labels)
            InverseText(colors: colors, plan: plan, labels: labels)
            UnderTheTexts(entry: entry, colors: colors, plan: plan, labels: labels, words: words)
            if plan.visible.contains(.quickAmounts) {
                Spacer().frame(height: CGFloat(WidgetLayout.gapDp))
                QuickAmountsPanel(colors: colors, plan: plan, labels: labels)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }
}

// MARK: - Widget

struct MarketRateWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "MarketRate", intent: MarketRateIntent.self, provider: MarketRateProvider()) { entry in
            MarketRateEntryView(entry: entry)
                .containerBackground(for: .widget) {
                    // tinted/accented modes supply their own background
                    entry.theme.surface
                }
        }
        .configurationDisplayName("Market converter")
        .description("A small converter for one pair: the amount with the chart of the range.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}
