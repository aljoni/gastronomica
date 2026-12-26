// Procedural, asset-free artwork. Draw every icon resolution in the same 1024 pt space.
import Foundation
import CoreGraphics
import ImageIO

let rgb = CGColorSpace(name: CGColorSpace.sRGB)!
func colour(_ hex: Int, _ alpha: CGFloat = 1) -> CGColor {
    let components = [16, 8, 0].map { CGFloat((hex >> $0) & 255) / 255 } + [alpha]
    return CGColor(colorSpace: rgb, components: components)!
}

func draw(_ size: Int) -> CGImage {
    let c = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: size * 4,
                      space: rgb, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    let k = CGFloat(size) / 1024
    c.translateBy(x: 0, y: CGFloat(size))
    c.scaleBy(x: k, y: -k)

    func shade(_ path: CGPath, _ shades: [Int], from start: CGPoint, to end: CGPoint,
               radius: CGFloat? = nil) {
        let gradient = CGGradient(colorsSpace: rgb, colors: shades.map { colour($0) } as CFArray, locations: nil)!
        c.saveGState()
        c.addPath(path)
        c.clip()
        let options: CGGradientDrawingOptions = [.drawsBeforeStartLocation, .drawsAfterEndLocation]
        if let radius {
            c.drawRadialGradient(gradient, startCenter: start, startRadius: 0,
                                 endCenter: end, endRadius: radius, options: options)
        } else {
            c.drawLinearGradient(gradient, start: start, end: end, options: options)
        }
        c.restoreGState()
    }
    func fill(_ path: CGPath, _ ink: CGColor, shadow: CGFloat = 0) {
        c.saveGState()
        if shadow > 0 {
            c.setShadow(offset: CGSize(width: 0, height: -k * shadow * 0.55),
                        blur: k * shadow, color: colour(0, 0.6))
        }
        c.addPath(path)
        c.setFillColor(ink)
        c.fillPath()
        c.restoreGState()
    }
    func disc(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) -> CGPath {
        CGPath(ellipseIn: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r), transform: nil)
    }

    let tile = CGMutablePath()
    let half: CGFloat = 415
    for i in 0..<384 {
        let theta = CGFloat(i) * .pi / 192
        func edge(_ v: CGFloat) -> CGFloat { 512 + copysign(half * pow(abs(v), 0.42), v) }
        let p = CGPoint(x: edge(cos(theta)), y: edge(sin(theta)))
        if i == 0 { tile.move(to: p) } else { tile.addLine(to: p) }
    }
    tile.closeSubpath()
    fill(tile, colour(0x080909), shadow: 21)
    shade(tile, [0x424448, 0x25262A, 0x101114], from: CGPoint(x: 370, y: 95), to: CGPoint(x: 625, y: 922))
    c.addPath(tile)
    c.setStrokeColor(colour(0xFFFFFF, 0.13))
    c.setLineWidth(3)
    c.strokePath()

    let stem = CGMutablePath()
    stem.move(to: CGPoint(x: 634, y: 382))
    stem.addLine(to: CGPoint(x: 796, y: 220))
    let handle = stem.copy(strokingWithWidth: 113, lineCap: .round, lineJoin: .round, miterLimit: 1)
    let rim = disc(466, 550, 309)
    let amber = [0xFFE69A, 0xFFB62F, 0xFF8124, 0xDC4F1B]
    fill(handle, colour(0xAD4620), shadow: 28)
    shade(handle, amber, from: CGPoint(x: 746, y: 193), to: CGPoint(x: 826, y: 285))
    if size >= 32 { fill(disc(794, 221, 19), colour(0x232220)) }
    fill(rim, colour(0xAA542A), shadow: 35)
    shade(rim, amber, from: CGPoint(x: 297, y: 276), to: CGPoint(x: 550, y: 848))
    let iron = disc(466, 550, size <= 32 ? 263 : 278)
    shade(iron, [0x4B4850, 0x29272A, 0x111115], from: CGPoint(x: 459, y: 659),
          to: CGPoint(x: 466, y: 550), radius: 279)

    let white = CGMutablePath()
    white.move(to: CGPoint(x: 399, y: 342))
    func curve(_ x1: CGFloat, _ y1: CGFloat, _ x2: CGFloat, _ y2: CGFloat, _ x: CGFloat, _ y: CGFloat) {
        white.addCurve(to: CGPoint(x: x, y: y), control1: CGPoint(x: x1, y: y1), control2: CGPoint(x: x2, y: y2))
    }
    curve(480, 311, 487, 388, 569, 396)
    curve(657, 404, 707, 463, 680, 534)
    curve(651, 611, 692, 669, 586, 726)
    curve(506, 769, 480, 700, 403, 729)
    curve(319, 759, 221, 666, 252, 579)
    curve(269, 529, 319, 531, 326, 457)
    curve(331, 396, 346, 362, 399, 342)
    white.closeSubpath()
    fill(white, colour(0xF1DEC0), shadow: 20)
    shade(white, [0xFFFFFD, 0xFFF8EA, 0xF6DDC2], from: CGPoint(x: 386, y: 373),
          to: CGPoint(x: 510, y: 751))
    let yolk = disc(475, 543, 113)
    fill(yolk, colour(0xF18C22), shadow: 11)
    shade(yolk, [0xFFEB65, 0xFFC11C, 0xFF9705, 0xF67211], from: CGPoint(x: 432, y: 485),
          to: CGPoint(x: 475, y: 543), radius: 114)
    if size >= 64 {
        c.saveGState()
        c.translateBy(x: 425, y: 484)
        c.rotate(by: -0.68)
        fill(CGPath(ellipseIn: CGRect(x: -26, y: -10, width: 52, height: 20), transform: nil),
             colour(0xFFFFE1, 0.88))
        c.restoreGState()
        fill(disc(397, 522, 8), colour(0xFFFFEF, 0.68))
    }
    return c.makeImage()!
}

let folder = URL(fileURLWithPath: CommandLine.arguments[1])
for points in [16, 32, 128, 256, 512] {
    for scale in [1, 2] {
        let suffix = scale == 2 ? "@2x" : ""
        let url = folder.appendingPathComponent("icon_\(points)x\(points)\(suffix).png")
        let out = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)!
        CGImageDestinationAddImage(out, draw(points * scale), nil)
        precondition(CGImageDestinationFinalize(out), "Could not write \(url.path)")
    }
}
