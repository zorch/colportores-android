// Play Store artwork, drawn with the iOS icon's geometry (colportores-ios/scripts/icon.swift) so
// both stores show the same mark. Run from the repo root: swift store/make-assets.swift store
// The 512 icon itself is the iOS icon resized: sips -z 512 512 <ios>/AppIcon.appiconset/icon-1024.png
import AppKit

func rgb(_ hex: Int, _ alpha: CGFloat = 1) -> NSColor {
    NSColor(srgbRed: CGFloat((hex >> 16) & 0xFF)/255, green: CGFloat((hex >> 8) & 0xFF)/255, blue: CGFloat(hex & 0xFF)/255, alpha: alpha)
}

// MARK: - The mark, copied from icon.swift (1024 artboard, y up)

func page(mirrored: Bool) -> NSBezierPath {
    let f: (CGFloat) -> CGFloat = { mirrored ? 1024 - $0 : $0 }
    let p = NSBezierPath()
    p.move(to: .init(x: f(498), y: 648))
    p.curve(to: .init(x: f(178), y: 578), controlPoint1: .init(x: f(392), y: 690), controlPoint2: .init(x: f(286), y: 634))
    p.line(to: .init(x: f(178), y: 322))
    p.curve(to: .init(x: f(498), y: 392), controlPoint1: .init(x: f(286), y: 378), controlPoint2: .init(x: f(392), y: 434))
    p.close()
    return p
}

func pin() -> NSBezierPath {
    let cx: CGFloat = 512, cy: CGFloat = 742, r: CGFloat = 96
    let p = NSBezierPath()
    p.appendArc(withCenter: .init(x: cx, y: cy), radius: r, startAngle: 215, endAngle: 325, clockwise: true)
    p.line(to: .init(x: cx, y: cy - 186))
    p.close()
    return p
}

/// Book and pin as in the "pin" variant of the iOS icon, without its background.
func drawMark(_ ctx: CGContext) {
    ctx.saveGState()
    ctx.translateBy(x: 512, y: 512 + 42)
    ctx.scaleBy(x: 1.06, y: 1.06)
    ctx.translateBy(x: -512, y: -512)
    rgb(0xFFD166).setFill(); pin().fill()
    rgb(0x06452B, 0.85).setFill()
    NSBezierPath(ovalIn: .init(x: 512 - 38, y: 776 - 38, width: 76, height: 76)).fill()
    ctx.restoreGState()

    ctx.saveGState()
    ctx.translateBy(x: 512, y: 512 - 78)
    ctx.scaleBy(x: 1.18, y: 1.18)
    ctx.translateBy(x: -512, y: -512)
    ctx.setShadow(offset: .init(width: 0, height: -16), blur: 46, color: rgb(0x032A1B, 0.45).cgColor)
    NSColor.white.setFill(); page(mirrored: false).fill()
    ctx.setShadow(offset: .zero, blur: 0, color: nil)
    rgb(0xE6F2EA).setFill(); page(mirrored: true).fill()
    NSGradient(colors: [rgb(0x06452B, 0.34), rgb(0x06452B, 0)])!.draw(in: .init(x: 512, y: 392, width: 56, height: 256), angle: 0)
    ctx.restoreGState()
}

// MARK: - Feature graphic (1024 × 500)

func featureGraphic(tagline: String, to path: String) {
    let size = NSSize(width: 1024, height: 500)
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: Int(size.width), pixelsHigh: Int(size.height), bitsPerSample: 8,
                               samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
    let ctx = NSGraphicsContext.current!.cgContext

    NSGradient(colors: [rgb(0x1BB072), rgb(0x06452B)])!.draw(in: NSRect(origin: .zero, size: size), angle: -68)

    // The mark's visible content spans x 118…906 and y 210…900 of its artboard: center it at (215, 250).
    let scale: CGFloat = 0.40
    ctx.saveGState()
    ctx.translateBy(x: 215, y: 250)
    ctx.scaleBy(x: scale, y: scale)
    ctx.translateBy(x: -512, y: -555)
    drawMark(ctx)
    ctx.restoreGState()

    let left: CGFloat = 410, right: CGFloat = 1024 - 48
    let title = NSAttributedString(string: "FACTS", attributes: [
        .font: NSFont(name: "Futura-MediumItalic", size: 128) ?? .systemFont(ofSize: 128, weight: .semibold),
        .foregroundColor: NSColor.white,
    ])
    title.draw(at: .init(x: left, y: 232))

    // Largest size that fits, so a longer translation never runs off the edge.
    var fontSize: CGFloat = 42
    var line: NSAttributedString
    repeat {
        line = NSAttributedString(string: tagline, attributes: [
            .font: NSFont(name: "Futura-Medium", size: fontSize) ?? .systemFont(ofSize: fontSize),
            .foregroundColor: NSColor.white.withAlphaComponent(0.92),
        ])
        fontSize -= 1
    } while line.size().width > right - left
    line.draw(at: .init(x: left + 4, y: 170))

    NSGraphicsContext.current = nil
    let opaque = CGContext(data: nil, width: Int(size.width), height: Int(size.height), bitsPerComponent: 8, bytesPerRow: 0,
                           space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    opaque.draw(rep.cgImage!, in: CGRect(origin: .zero, size: size))
    try! NSBitmapImageRep(cgImage: opaque.makeImage()!).representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: path))
}

let dir = CommandLine.arguments[1]
featureGraphic(tagline: "Canvassing programs, in the field", to: "\(dir)/feature-graphic-en.png")
featureGraphic(tagline: "Programas de colportaje, en el campo", to: "\(dir)/feature-graphic-es.png")
