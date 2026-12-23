import SwiftUI

// MARK: - Swift port of the Android SparklineRenderer (as views, not bitmaps)

/// The daily series as one line with a soft fill under it and a dot on the
/// last rate — the dot wears a faint halo, as in the reference design.
/// Geometry mirrors the Android `SparklineRenderer` stroke for stroke.
struct SparklineView: View {
    let values: [Double]
    let lineColor: Color
    let fillColor: Color

    private let stroke: CGFloat = 1.75
    private let haloMax: CGFloat = 9
    private let haloShare: CGFloat = 0.2
    private let coreShare: CGFloat = 0.45
    private let haloAlpha: Double = 0x38 / 255.0

    private struct Geometry {
        let path: Path
        let fill: Path
        let last: CGPoint
        let halo: CGFloat
        let core: CGFloat
    }

    private func geometry(size: CGSize) -> Geometry? {
        guard values.count >= 2 else { return nil }
        let width = max(size.width, 2)
        let height = max(size.height, 2)
        // the dot on the last rate is a core in a halo; a short chart gets a smaller one
        let halo = min(haloMax, min(width, height) * haloShare)
        let core = halo * coreShare
        // keep the halo (and the stroke) inside the box
        let inset = halo + stroke / 2
        let low = values.min() ?? 0
        let high = values.max() ?? 1
        let span = high - low
        let stepX = (width - 2 * inset) / Double(max(values.count - 1, 1))
        func x(_ index: Int) -> CGFloat { inset + CGFloat(Double(index) * stepX) }
        func y(_ value: Double) -> CGFloat {
            // a flat series sits in the middle; the line hugs the top and
            // bottom edges of the box otherwise
            if span <= 0 { return height / 2 }
            return inset + CGFloat((height - 2 * inset) * (1 - (value - low) / span))
        }
        var path = Path()
        path.move(to: CGPoint(x: x(0), y: y(values[0])))
        for (index, value) in values.enumerated() where index > 0 {
            path.addLine(to: CGPoint(x: x(index), y: y(value)))
        }
        var fill = path
        fill.addLine(to: CGPoint(x: width, y: height))
        fill.addLine(to: CGPoint(x: 0, y: height))
        fill.closeSubpath()
        return Geometry(
            path: path,
            fill: fill,
            last: CGPoint(x: x(values.count - 1), y: y(values[values.count - 1])),
            halo: halo,
            core: core,
        )
    }

    var body: some View {
        GeometryReader { proxy in
            if let geometry = geometry(size: proxy.size) {
                ZStack {
                    // the fill fades to nothing at the bottom
                    geometry.fill.fill(LinearGradient(
                        colors: [fillColor, fillColor.opacity(0)],
                        startPoint: .top, endPoint: .bottom,
                    ))
                    geometry.path
                        .stroke(lineColor, style: StrokeStyle(lineWidth: stroke, lineCap: .round, lineJoin: .round))
                    Circle()
                        .fill(lineColor.opacity(haloAlpha))
                        .frame(width: geometry.halo * 2, height: geometry.halo * 2)
                        .position(geometry.last)
                    Circle()
                        .fill(lineColor)
                        .frame(width: geometry.core * 2, height: geometry.core * 2)
                        .position(geometry.last)
                }
            }
        }
    }
}

/// The drawn arrow beside a day change — an image, not a glyph, so the
/// arrow never disappears when a phone's font lacks the character.
struct DayChangeArrow: View {
    let rising: Bool
    let side: CGFloat
    let color: Color

    var body: some View {
        Image(systemName: rising ? "arrow.up" : "arrow.down")
            .font(.system(size: side * 0.9, weight: .bold))
            .foregroundStyle(color)
            .frame(width: side, height: side)
    }
}
