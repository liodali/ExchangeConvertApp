import Foundation

// MARK: - Swift port of shared/.../domain/models/WidgetLayout.kt
//
// The Android widget and this extension draw from the SAME rule so the two
// platforms never drift. Kept line-for-line with the Kotlin source: when the
// rule changes there, port the change here.

/// Which of the widget's three layouts a cell gets — Small (the 2-column
/// card), Wide (4 columns, under three rows) or Large (4 columns and at
/// least three rows).
enum WidgetSizeClass: Int, CaseIterable {
    case small
    case wide
    case large
}

/// Predefined building blocks of the single-market widget. The order is
/// fixed — the declaration order, top to bottom.
enum WidgetElement: CaseIterable, Hashable {
    /// "EUR to USD" — the widget's identity, always shown.
    case pair
    /// The big number: amount of base converted into quote.
    case rate
    /// Day change against the previous close: "0.10% ↑".
    case dayChange
    /// The day of the last rate: "Dec 17". Rides the day change's line.
    case date
    /// The pair the other way round: "1 EUR = 24.3479 CZK".
    case inverseRate
    /// Sparkline of the daily series over the chart range.
    case chart
    /// Lowest and highest of the chart's range, in the widget's own amount.
    case periodHighLow
    /// Quick amounts panel: presets with each converted at the current rate.
    case quickAmounts

    var ordinal: Int { WidgetElement.allCases.firstIndex(of: self)! }
}

/// An amount without its currency — presets for the quick amounts panel.
let quickAmountPresets: [Double] = [100.0, 500.0, 5_000.0, 10_000.0]

/// Everything one render needs to measure its strings (Kotlin `WidgetLayoutLabels`).
struct WidgetLayoutLabels {
    var rate: String?
    var amount: String?
    var dayChange: String?
    var date: String?
    var inverse: String?
    var low: String?
    var high: String?
    var lowLabel: String?
    var highLabel: String?
}

/// What one render writes, measured — the outcome of `WidgetLayout.plan`.
struct WidgetLayoutPlan {
    let visible: [WidgetElement]
    let chartHeightDp: Int
    let chartWidthDp: Int
    let chartBesideTexts: Bool
    let panelBesideTexts: Bool
    let metaRow: Bool
    let inverseRateLines: Int
    let highLowRows: Bool
    let rateSp: Int
    let pairSp: Int
    let amountSp: Int
    let textSp: Int
    let dateSp: Int
    let smallSp: Int
    let valueSp: Int
    let panelLabelSp: Int
    let panelValueSp: Int
    let arrowDp: Int
    let metaHeightDp: Int
    let highLowHeightDp: Int
    let panelHeightDp: Int
    let compact: Bool
    let sizeClass: WidgetSizeClass

    var hasChart: Bool { chartHeightDp > 0 }
    /// A wide cell too short for the pair label drops it and grows the rate.
    var flat: Bool { !visible.contains(.pair) && sizeClass == .wide }
    /// The refresh button rides the header row of the Large layout.
    var showsRefresh: Bool { sizeClass == .large }
}

/// The layout rule of the single-market widget — a small converter: the
/// amount line under the big converted number, the day change as an arrow,
/// the chart with the range's low and high under it, quick amounts last.
enum WidgetLayout {

    /// Vertical padding the widget keeps above and below its content.
    static let paddingVerticalDp = 8
    /// Horizontal padding around the content.
    static let paddingHorizontalDp = 12
    /// Space above every appended element.
    static let gapDp = 4
    /// Between the texts and the chart or the panel standing beside them.
    static let columnGapDp = 8
    /// A cell is a Wide/Large candidate from this width up (a 4-column cell).
    static let wideMinWidthDp = 230
    /// …and a Large from this content height up (3 rows or more).
    static let largeMinContentHeightDp = 280
    /// Below this width the texts switch to the compact type.
    static let compactBelowWidthDp = 90
    /// A 2×2 cell as the old `cells × 74 − 2` formula gives it — the size
    /// assumed when none is reported.
    static let smallCellDp = 110

    static let chartMinDp = 22
    static let chartWideMinDp = 18
    static let chartLargeMinDp = 30
    static let chartSmallMaxDp = 56

    /// The chart's share of the content width when it stands beside the texts.
    static let chartBesideShare: Double = 0.4

    /// The refresh button: a round disc in the Large layout's header row.
    static let refreshButtonDp = 30
    static let refreshIconDp = 16

    /// The quick amounts panel beside the texts (wide).
    static let panelWidthDp = 96
    static let panelPaddingDp = 8
    static let panelCompactPaddingDp = 5
    static let panelGapDp = 5
    static let panelCompactGapDp = 3
    static let panelCornerDp = 14

    /// Between the low and the high columns.
    static let highLowGapDp = 24
    /// Between the amount, the day change and the date on one line.
    static let metaGapDp = 10
    /// Between a day change and its arrow.
    static let chipArrowGapDp = 3

    /// The drawn arrow beside a day change: a square of this many em at the text's size.
    private static let chipArrowEm: Double = 0.6

    // Type sizes in sp.
    static let pairSp = 12
    static let smallPairSp = 11
    static let compactPairSp = 9
    static let textSp = 13
    static let smallTextSp = 11
    static let compactTextSp = 9
    static let labelSp = 10
    static let smallLabelSp = 9
    static let compactLabelSp = 8
    static let valueSp = 13
    static let smallValueSp = 10
    static let compactValueSp = 9
    static let panelLabelSp = 13
    static let panelValueSp = 13
    static let panelCompactLabelSp = 10
    static let panelCompactValueSp = 11
    static let flatRateSp = 34

    /// The rate's type sizes, largest first; it takes the first that fits on one line.
    static let smallRateLadder: [Int] = [22, 17, 13]
    static let compactRateLadder: [Int] = [17, 13]
    static let wideRateLadder: [Int] = [26, 20, 15]

    /// A rendered line of text is this many times its size.
    private static let lineFactor: Double = 1.35

    /// Ascending priority when a cell runs out of space: the first one here
    /// is dropped first.
    private static let dropOrder: [WidgetElement] = [
        .periodHighLow, .quickAmounts, .inverseRate, .date, .dayChange, .chart,
    ]

    // The widest labels a widget can have — measured when the real values are not known yet.
    private static let widestRateLabel = "1,234.56 XXX"
    private static let widestAmountLabel = "10,000,000 XXX"
    private static let widestChipLabel = "100.00%"
    private static let widestDateLabel = "Dec 31"
    private static let widestInverseLabel = "1 XXX = 0.0000000 XXX"
    private static let widestValueLabel = "1,234.56 XXX"
    private static let widestLowHighLabel = "High"

    /// Which of the widget's three layouts a cell gets. A 4-column cell
    /// (250 dp) and up is wide; it becomes Large when it is also at least
    /// three rows tall.
    static func sizeClassOf(widthDp: Int, contentHeightDp: Int) -> WidgetSizeClass {
        if widthDp >= wideMinWidthDp && contentHeightDp >= largeMinContentHeightDp { return .large }
        if widthDp >= wideMinWidthDp { return .wide }
        return .small
    }

    /// What a market widget shows when nobody chose: the bigger the cell,
    /// the more it carries. The pair label and the converted amount are
    /// always in.
    static func defaultElementsFor(_ sizeClass: WidgetSizeClass) -> [WidgetElement] {
        switch sizeClass {
        case .small:
            return [.pair, .rate, .dayChange]
        case .wide:
            return [.pair, .rate, .dayChange, .chart, .periodHighLow]
        case .large:
            return [.pair, .rate, .dayChange, .date, .inverseRate, .chart, .periodHighLow, .quickAmounts]
        }
    }

    /// Height of a text line of [sp] at [fontScale].
    static func lineDp(_ sp: Int, fontScale: Double) -> Int {
        Int(ceil(lineFactor * Double(sp) * max(fontScale, 1.0) + 1))
    }

    /// Height of the quick amounts panel: four rows, their gaps and its padding.
    static func panelHeightDp(rowSp: Int, paddingDp: Int, gapDp: Int, fontScale: Double) -> Int {
        2 * paddingDp + 4 * lineDp(rowSp, fontScale: fontScale) + 3 * gapDp
    }

    /// Decide what fits. A faithful port of the Kotlin `plan`.
    static func plan(
        elements inputElements: [WidgetElement],
        widthDp: Int,
        contentHeightDp: Int,
        labels: WidgetLayoutLabels = WidgetLayoutLabels(),
        fontScale: Double = 1.0,
    ) -> WidgetLayoutPlan {
        let scale = max(fontScale, 1.0)
        let sizeClass = sizeClassOf(widthDp: widthDp, contentHeightDp: contentHeightDp)
        let compact = widthDp < compactBelowWidthDp
        let contentWidth = max(widthDp - 2 * paddingHorizontalDp, 1)

        func line(_ sp: Int) -> Int { lineDp(sp, fontScale: scale) }
        func width(_ text: String, _ sp: Int) -> Int { estimateTextWidthDp(text, sp, scale) }

        // ---- the arrangement ------------------------------------------------
        let chartWanted = inputElements.contains(.chart)
        let chartBeside = sizeClass == .wide && chartWanted
        let panelBeside = sizeClass == .wide && !chartWanted && inputElements.contains(.quickAmounts)
        let chartWidth = chartBeside ? Int((Double(contentWidth) * chartBesideShare).rounded()) : contentWidth
        let textsWidth = max({
            if chartBeside { return contentWidth - columnGapDp - chartWidth }
            if panelBeside { return contentWidth - columnGapDp - panelWidthDp }
            return contentWidth
        }(), 1)

        // ---- type sizes -----------------------------------------------------
        let pairSize = compact ? compactPairSp : (sizeClass == .small ? smallPairSp : pairSp)
        let textSize = compact ? compactTextSp : (sizeClass == .small ? smallTextSp : textSp)
        let dateSize = compact ? textSize : textSize - 1
        let smallSize = compact ? compactLabelSp : (sizeClass == .small ? smallLabelSp : labelSp)
        let valueSize = compact ? compactValueSp : (sizeClass == .small ? smallValueSp : valueSp)
        let panelLabelSize = panelBeside ? panelCompactLabelSp : panelLabelSp
        let panelValueSize = panelBeside ? panelCompactValueSp : panelValueSp

        let amountText = labels.amount ?? widestAmountLabel
        var amountSize = textSize
        if width(amountText, amountSize) > textsWidth { amountSize -= 2 }

        let chipText = labels.dayChange ?? widestChipLabel
        let dateText = labels.date ?? widestDateLabel
        func arrowDp() -> Int { Int(ceil(chipArrowEm * Double(textSize) * scale)) }
        func chipWidth() -> Int { width(chipText, textSize) + chipArrowGapDp + arrowDp() }

        // ---- what sits under the amount --------------------------------------
        let chipWanted = inputElements.contains(.dayChange)
        let amountAndChipFit = !chipWanted || width(amountText, amountSize) + metaGapDp + chipWidth() <= textsWidth
        var metaRow = sizeClass != .small && !chartBeside && amountAndChipFit
        let ownLine = sizeClass == .small ? gapDp : 0
        func metaHeight(_ list: [WidgetElement], oneLine: Bool? = nil) -> Int {
            let amount = line(amountSize)
            let shares = oneLine ?? metaRow
            if !shares {
                return amount + (list.contains(.dayChange) ? ownLine + line(textSize) : 0)
            }
            if !list.contains(.dayChange) && !list.contains(.date) { return amount }
            return max(amount, line(textSize))
        }

        let rateText = labels.rate ?? widestRateLabel
        let ladder = compact ? compactRateLadder : (sizeClass == .small ? smallRateLadder : wideRateLadder)
        func fittingRate(_ sizes: [Int]) -> Int {
            sizes.first(where: { width(rateText, $0) <= textsWidth }) ?? sizes.last!
        }

        // a wide cell too short for the pair label above the rate drops the
        // label and gives the rate the big type when that fits
        var flat = false
        var rateSize = fittingRate(ladder)
        if sizeClass == .wide && contentHeightDp < line(pairSize) + line(rateSize) + metaHeight(inputElements) {
            flat = true
            // a flat cell beside a chart has one line under the rate, not two
            if chartBeside && amountAndChipFit { metaRow = true }
            if line(flatRateSp) + metaHeight(inputElements) <= contentHeightDp
                && width(rateText, flatRateSp) <= textsWidth {
                rateSize = flatRateSp
            }
        }

        func dateSharesTheMetaRow() -> Bool {
            var used = width(amountText, amountSize)
            if inputElements.contains(.dayChange) { used += metaGapDp + chipWidth() }
            return used + metaGapDp + width(dateText, dateSize) <= textsWidth
        }

        // ---- what may be drawn at all ---------------------------------------
        var kept = Array(Set(inputElements)).sorted { $0.ordinal < $1.ordinal }.filter { element -> Bool in
            if element == .pair && flat { return false }
            // the compact type adds nothing but the chart to the pair and the converted amount
            if compact && element != .pair && element != .rate && element != .chart { return false }
            // the panel needs a wide cell, and cannot stand beside a chart
            if element == .quickAmounts && (sizeClass == .small || chartBeside) { return false }
            if element == .date && metaRow && !dateSharesTheMetaRow() { return false }
            return true
        }

        // ---- low / high -----------------------------------------------------
        let lowText = labels.low ?? widestValueLabel
        let highText = labels.high ?? widestValueLabel
        let lowLabel = labels.lowLabel ?? widestLowHighLabel
        let highLabel = labels.highLabel ?? widestLowHighLabel
        let labelWidth = max(width(lowLabel, smallSize), width(highLabel, smallSize))
        let columnWidth = max(
            max(labelWidth, width(lowText, valueSize)),
            max(labelWidth, width(highText, valueSize))
        )
        let highLowWidth = chartBeside ? chartWidth : contentWidth
        let highLowRows = 2 * columnWidth + highLowGapDp > highLowWidth
        let highLowHeight = highLowRows ? 2 * line(valueSize) : line(smallSize) + line(valueSize)

        let inverseText = labels.inverse ?? widestInverseLabel
        let inverseLines = textsWidth >= width(inverseText, smallSize) ? 1 : 2

        // ---- the heights ----------------------------------------------------
        func cost(_ element: WidgetElement, _ list: [WidgetElement]) -> Int {
            switch element {
            // the refresh button is the taller of the header row
            case .pair: return sizeClass == .large ? refreshButtonDp : line(pairSize)
            // the amount line — and, stacked, the day change's own line under it — ride with the rate
            case .rate: return line(rateSize) + metaHeight(list)
            case .dayChange: return 0
            case .date: return metaRow ? 0 : gapDp + line(dateSize)
            case .inverseRate: return gapDp + line(smallSize) * inverseLines
            // the chart's height is the variable; the low / high and the panel are counted below
            default: return 0
            }
        }
        func texts(_ list: [WidgetElement]) -> Int { list.reduce(0) { $0 + cost($1, list) } }
        func underChart(_ list: [WidgetElement]) -> Int {
            list.contains(.periodHighLow) ? gapDp + highLowHeight : 0
        }

        let chartMin: Int
        switch sizeClass {
        case .large: chartMin = chartLargeMinDp
        case .wide: chartMin = chartWideMinDp
        case .small: chartMin = chartMinDp
        }
        let panelHeight = panelHeightDp(
            rowSp: panelValueSize,
            paddingDp: panelBeside ? panelCompactPaddingDp : panelPaddingDp,
            gapDp: panelBeside ? panelCompactGapDp : panelGapDp,
            fontScale: scale,
        )
        // the height the whole selection needs at its minimum
        func needed(_ list: [WidgetElement]) -> Int {
            let chart = list.contains(.chart)
            let panel = list.contains(.quickAmounts)
            if chartBeside {
                return max(texts(list), (chart ? gapDp + chartMin : 0) + underChart(list))
            }
            if panelBeside {
                return max(texts(list), panelHeight) + underChart(list)
            }
            return texts(list) + underChart(list)
                + (panel ? gapDp + panelHeight : 0)
                + (chart ? gapDp + chartMin : 0)
        }
        while needed(kept) > contentHeightDp {
            guard let victim = dropOrder.first(where: { kept.contains($0) }) else { break }
            kept.removeAll { $0 == victim }
        }

        // ---- the chart takes what is left ----------------------------------
        let chartHeight: Int
        if kept.contains(.chart) {
            // beside the texts the chart tops its own column; stacked, it takes what is left under the rest
            let rest = chartBeside
                ? contentHeightDp - underChart(kept)
                : contentHeightDp - (needed(kept) - (gapDp + chartMin)) - gapDp
            let height = max(rest, chartMin)
            chartHeight = sizeClass == .small ? min(height, chartSmallMaxDp) : height
        } else {
            chartHeight = 0
        }

        return WidgetLayoutPlan(
            visible: kept,
            chartHeightDp: chartHeight,
            chartWidthDp: chartWidth,
            chartBesideTexts: chartBeside,
            panelBesideTexts: panelBeside && kept.contains(.quickAmounts),
            metaRow: metaRow,
            inverseRateLines: inverseLines,
            highLowRows: highLowRows,
            rateSp: rateSize,
            pairSp: pairSize,
            amountSp: amountSize,
            textSp: textSize,
            dateSp: dateSize,
            smallSp: smallSize,
            valueSp: valueSize,
            panelLabelSp: panelLabelSize,
            panelValueSp: panelValueSize,
            arrowDp: arrowDp(),
            metaHeightDp: metaHeight(kept),
            highLowHeightDp: highLowHeight,
            panelHeightDp: panelHeight,
            compact: compact,
            sizeClass: sizeClass,
        )
    }

    /**
     * Width of one line of sans-serif text, in whole dp. Each kind of
     * character is billed at the wider of Roboto's regular and bold
     * advances, rounded up (a digit 0.60 em, the percent sign 0.75, a
     * space 0.24) — measured on a rendered widget — and the total is
     * rounded up again, so a line that is planned as fitting really fits.
     */
    static func estimateTextWidthDp(_ text: String, _ sp: Int, _ fontScale: Double) -> Int {
        var em = 0.0
        for c in text {
            em += {
                if c.isNumber || c == "=" || c == "+" { return 0.60 }
                if c == "." || c == "," { return 0.27 }
                if c == " " { return 0.24 }
                if c == "/" { return 0.38 }
                if c == "%" { return 0.75 }
                if c.isUppercase { return 0.68 }
                return 0.66
            }()
        }
        return Int(ceil(em * Double(sp) * fontScale))
    }
}
