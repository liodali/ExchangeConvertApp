// Showcase frame composer — turns raw app captures into App Store
// presentation frames (6.9-inch, 1320×2868) with the Option C brand:
// slate gradient, mint eyebrow, Manrope headline, rounded device shot
// that bleeds off the bottom edge.
//
// Usage:
//   swift script/showcase-compose.swift <shots-dir> <out-dir> [font-dir]
//
// Captions are keyed by the capture file prefix (01-…, 02-…): the frame
// order is the store order.

import AppKit
import CoreText

// MARK: brand

let canvasW: CGFloat = 1320
let canvasH: CGFloat = 2868
let margin: CGFloat = 100
let shotTop: CGFloat = 640
let cornerRadius: CGFloat = 76

let topColor = NSColor(srgbRed: 0x0C / 255, green: 0x13 / 255, blue: 0x16 / 255, alpha: 1)
let bottomColor = NSColor(srgbRed: 0x10 / 255, green: 0x1B / 255, blue: 0x1E / 255, alpha: 1)
let mintGlow = NSColor(srgbRed: 0x2A / 255, green: 0xA9 / 255, blue: 0x6A / 255, alpha: 0.10)
let accentMint = NSColor(srgbRed: 0x7E / 255, green: 0xD9 / 255, blue: 0xA8 / 255, alpha: 1)
let textWhite = NSColor(srgbRed: 0xF2 / 255, green: 0xF7 / 255, blue: 0xF4 / 255, alpha: 1)
let textMuted = NSColor(srgbRed: 0x8F / 255, green: 0xA6 / 255, blue: 0x9B / 255, alpha: 1)

// MARK: captions (prefix → eyebrow, headline, sub)

let captions: [String: (headline: String, sub: String)] = [
    "01": ("Markets at a glance", "Watchlist, gold and metals — live together."),
    "02": ("Every rate, one page", "Search 170+ currencies, 7-day change inline."),
    "03": ("Gold, karat by karat", "Live precious-metal rates per gram and troy ounce."),
    "04": ("Convert with confidence", "Currencies, gold and metals in one flow."),
    "05": ("Make it yours", "Palettes, languages, privacy — on-device."),
    "06": ("Alerts that watch for you", "On-device or server push — your rules."),
]

// MARK: args

let args = CommandLine.arguments
guard args.count >= 3 else {
    FileHandle.standardError.write("usage: showcase-compose <shots-dir> <out-dir> [font-dir]\n".data(using: .utf8)!)
    exit(2)
}
let shotsDir = URL(fileURLWithPath: args[1], isDirectory: true)
let outDir = URL(fileURLWithPath: args[2], isDirectory: true)
let fontDir = args.count > 3
    ? URL(fileURLWithPath: args[3], isDirectory: true)
    : shotsDir.deletingLastPathComponent().appendingPathComponent("fonts", isDirectory: true)

// MARK: fonts

func loadFonts() {
    let files = (try? FileManager.default.contentsOfDirectory(at: fontDir, includingPropertiesForKeys: nil)) ?? []
    for file in files where ["ttf", "otf"].contains(file.pathExtension.lowercased()) {
        CTFontManagerRegisterFontsForURL(file as CFURL, .process, nil)
    }
}

// registration MUST happen before the CTFonts below resolve
loadFonts()

let headlineFont = CTFontCreateWithName("Manrope-Bold" as CFString, 100, nil)
let subFont = CTFontCreateWithName("Inter-Regular" as CFString, 46, nil)
let eyebrowFont = CTFontCreateWithName("Inter-SemiBold" as CFString, 38, nil)

// caption baselines measured from the TOP of the canvas (design space)
let eyebrowBaselineY: CGFloat = 260
let headlineBaselineY: CGFloat = 430
let subBaselineY: CGFloat = 535

// MARK: text helpers

func drawLeft(_ text: String, font: CTFont, color: CGColor, y: CGFloat, tracking: CGFloat = 0, ctx: CGContext) {
    // pure CT attributes — NSFont/NSColor keys are silently dropped by CTLineDraw
    let attributes: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): font,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color,
        NSAttributedString.Key(kCTKernAttributeName as String): tracking,
    ]
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: attributes))
    ctx.textPosition = CGPoint(x: margin, y: y)
    CTLineDraw(line, ctx)
}

func widthOf(_ text: String, font: CTFont, tracking: CGFloat = 0) -> CGFloat {
    let attributes: [NSAttributedString.Key: Any] = [
        NSAttributedString.Key(kCTFontAttributeName as String): font,
        NSAttributedString.Key(kCTKernAttributeName as String): tracking,
    ]
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: attributes))
    return CTLineGetBoundsWithOptions(line, .useOpticalBounds).width
}

// MARK: rounded screenshot

func drawShot(_ image: NSImage, ctx: CGContext) {
    let width = canvasW - margin * 2
    let height = width * image.size.height / image.size.width
    let rect = CGRect(x: margin, y: canvasH - shotTop - height, width: width, height: height)
    let rounded = CGPath(roundedRect: rect, cornerWidth: cornerRadius, cornerHeight: cornerRadius, transform: nil)

    // drop shadow plate (drawn behind the clipped image)
    ctx.saveGState()
    ctx.setShadow(offset: CGSize(width: 0, height: -28), blur: 90,
                  color: NSColor.black.withAlphaComponent(0.5).cgColor)
    ctx.addPath(rounded)
    ctx.setFillColor(topColor.cgColor)
    ctx.fillPath()
    ctx.restoreGState()

    ctx.saveGState()
    ctx.addPath(rounded)
    ctx.clip()
    // NSImage.draw renders into NSGraphicsContext.current — bridge it to the
    // CG context (bottom-left origin, so no flip needed around the rect)
    let bridge = NSGraphicsContext(cgContext: ctx, flipped: false)
    let saved = NSGraphicsContext.current
    NSGraphicsContext.current = bridge
    image.draw(in: rect, from: .zero, operation: .sourceOver, fraction: 1)
    NSGraphicsContext.current = saved
    ctx.restoreGState()

    // hairline glass edge
    ctx.saveGState()
    ctx.addPath(rounded)
    ctx.setStrokeColor(NSColor.white.withAlphaComponent(0.12).cgColor)
    ctx.setLineWidth(3)
    ctx.strokePath()
    ctx.restoreGState()
}

// MARK: frame

func compose(prefix: String, shotPath: URL, outPath: URL) {
    guard let caption = captions[prefix] else {
        FileHandle.standardError.write("no caption for \(prefix)\n".data(using: .utf8)!)
        return
    }
    guard let image = NSImage(contentsOf: shotPath) else {
        FileHandle.standardError.write("cannot read \(shotPath)\n".data(using: .utf8)!)
        return
    }

    let space = CGColorSpace(name: CGColorSpace.sRGB)!
    let ctx = CGContext(
        data: nil, width: Int(canvasW), height: Int(canvasH), bitsPerComponent: 8, bytesPerRow: 0,
        space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    )!

    // canvas gradient
    let gradient = CGGradient(colorsSpace: space,
                              colors: [topColor.cgColor, bottomColor.cgColor] as CFArray,
                              locations: [0, 1])!
    ctx.drawLinearGradient(gradient, start: CGPoint(x: canvasW / 2, y: canvasH),
                           end: CGPoint(x: canvasW / 2, y: 0), options: [])

    // soft mint glow, upper left
    let glow = CGGradient(colorsSpace: space,
                          colors: [mintGlow.cgColor, NSColor.clear.cgColor] as CFArray,
                          locations: [0, 1])!
    ctx.drawRadialGradient(glow, startCenter: CGPoint(x: 320, y: 560), startRadius: 0,
                           endCenter: CGPoint(x: 320, y: 560), endRadius: 1000, options: [])

    // eyebrow: wordmark + mint rule (CG space is bottom-up — design Y flips)
    let eyebrowTracking: CGFloat = 14
    let eyebrowY = canvasH - eyebrowBaselineY
    drawLeft("DINARLY", font: eyebrowFont, color: accentMint.cgColor, y: eyebrowY,
             tracking: eyebrowTracking, ctx: ctx)
    let wordmarkWidth = widthOf("DINARLY", font: eyebrowFont, tracking: eyebrowTracking)
    ctx.saveGState()
    ctx.setStrokeColor(accentMint.withAlphaComponent(0.55).cgColor)
    ctx.setLineWidth(2.5)
    ctx.move(to: CGPoint(x: margin + wordmarkWidth + 26, y: eyebrowY + 14))
    ctx.addLine(to: CGPoint(x: margin + wordmarkWidth + 130, y: eyebrowY + 14))
    ctx.strokePath()
    ctx.restoreGState()

    // headline + sub
    drawLeft(caption.headline, font: headlineFont, color: textWhite.cgColor,
             y: canvasH - headlineBaselineY, ctx: ctx)
    drawLeft(caption.sub, font: subFont, color: textMuted.cgColor,
             y: canvasH - subBaselineY, ctx: ctx)

    // device shot, bleeding off the bottom
    drawShot(image, ctx: ctx)

    guard let cg = ctx.makeImage() else { fatalError("no image") }
    let dest = CGImageDestinationCreateWithURL(outPath as CFURL, "public.png" as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, cg, nil)
    CGImageDestinationFinalize(dest)
    print("✓ \(outPath.lastPathComponent)")
}

// MARK: main

try? FileManager.default.createDirectory(at: outDir, withIntermediateDirectories: true)
let files = (try? FileManager.default.contentsOfDirectory(at: shotsDir, includingPropertiesForKeys: nil))?
    .filter { $0.pathExtension.lowercased() == "png" }
    .sorted { $0.lastPathComponent < $1.lastPathComponent } ?? []

for file in files {
    let prefix = String(file.deletingPathExtension().lastPathComponent.prefix(2))
    compose(prefix: prefix, shotPath: file, outPath: outDir.appendingPathComponent("\(prefix)-showcase.png"))
}
print("done: \(files.count) frames")
