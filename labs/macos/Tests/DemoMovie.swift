// Offline movie producer. Only the camera path, edits and processing actions are scripted.
// The same worker, renderer, shader and sound source as the interactive application run here.
import AppKit
import CoreText
import MetalKit

private struct Shot {
    var action: String?
    var duration, speed: Int
    var title: String
    var from, to: Orbit
    var cut = false
    var thermal = false
    var contact = false
    var field: DisplayField

    init(_ action: String?, _ duration: Int, _ speed: Int, _ title: String,
         _ from: Orbit, _ to: Orbit, cut: Bool = false, thermal: Bool = false,
         contact: Bool = false, field: DisplayField = .appearance) {
        self.action = action
        self.duration = duration
        self.speed = speed
        self.title = title
        self.from = from
        self.to = to
        self.cut = cut
        self.field = thermal ? .temperature : field
        self.thermal = self.field == .temperature
        self.contact = contact
    }

    func camera(_ progress: Float) -> Orbit {
        // Ease the dolly in log distance so that the apparent scale changes smoothly.
        let t = smooth(0, 1, progress)
        func mix(_ a: Float, _ b: Float) -> Float { a + (b - a) * t }
        return Orbit(yaw: mix(from.yaw, to.yaw), pitch: mix(from.pitch, to.pitch),
                     distance: exp(mix(log(from.distance), log(to.distance))),
                     offset: from.offset + (to.offset - from.offset) * t)
    }
}

private let patView = Orbit(yaw:0.08,pitch:1.05,distance:350,offset:V2(-18,16))
private let nearView = Orbit(yaw:-0.32,pitch:0.92,distance:300,offset:V2(-22,21))
private let mediumShots = [
    Shot("new steak 38452 28 8 40 232 22 410 moving",3,20,"Steak · dry pan",
         Orbit(yaw:0.50,pitch:0.84,distance:475),patView),
    Shot("butter 15 4",7,1,"Add butter · 15 g",patView,nearView),
    Shot(nil,6,3,"Water loss",nearView,Orbit(yaw:-0.52,pitch:1.19,distance:332,offset:V2(-9,5))),
    Shot(nil,5,35,"Heat exchange",Orbit(yaw:-0.52,pitch:1.19,distance:332,offset:V2(-9,5)),Orbit()),
    Shot("turn",4,35,"Turn steak",Orbit(yaw:0.12,pitch:0.72,distance:314),Orbit(yaw:0.35,pitch:0.56,distance:280)),
    Shot("rest",6,78,"Carryover heat",Orbit.section,Orbit(yaw:-0.12,pitch:0.49,distance:266),cut:true,thermal:true)
]

private let stripWide=Orbit(yaw:-0.07,pitch:0.425,distance:258,offset:V2(0,4))
private let stripNear=Orbit(yaw:-0.04,pitch:0.154,distance:90,offset:V2(-38,21))
private let stripOver=Orbit(yaw:-0.01,pitch:1.25,distance:274)
private let stripEnd=Orbit(yaw:-0.12,pitch:0.95,distance:242)
private let stripShots = [
    Shot("new bacon 19383 4 8 40 170 22 310 coupled",4,15,"Streaky bacon",
         Orbit(yaw:0.28,pitch:1.03,distance:370),stripOver),
    Shot(nil,5,10,"Heating face A",stripOver,stripWide),
    Shot(nil,2,5,"Left tip",stripNear,.stripTip),
    Shot(nil,1,0,"Before turning",.stripTip,.stripTip),
    Shot("turn",3,1,"First turn",.stripTip,stripNear),
    Shot(nil,2,1,"After inversion",stripWide,Orbit(yaw:0.11,pitch:0.49,distance:240)),
    Shot(nil,3,1,"Tip section",.stripTip,stripNear,cut:true,thermal:true),
    Shot(nil,4,13,"Pan contact",Orbit(yaw:0.11,pitch:0.49,distance:240),stripOver,contact:true),
    Shot(nil,4,15,"Temperature",stripWide,Orbit(yaw:0.08,pitch:0.39,distance:226),cut:true,thermal:true),
    Shot("turn",3,10,"Second turn",stripNear,.stripTip,cut:true),
    Shot(nil,5,18,"Released lipid",Orbit(yaw:-0.02,pitch:1.33,distance:142),stripEnd),
    Shot("turn",6,20,"Third turn",Orbit(yaw:-0.17,pitch:0.5,distance:259),stripEnd),
    Shot(nil,2,0,"Eight minutes",stripEnd,stripEnd)
]
// One continuous oven and specimen history, including the transfer to room air.
// Only the inspection camera and diagnostic channels change between actions.
private let approach = Orbit(yaw:0.09,pitch:0.34,distance:385)
private let closeCrumb = Orbit(yaw:-0.07,pitch:0.15,distance:198,offset:V2(0,-2))
private let loafSide = Orbit(yaw:0.34,pitch:0.57,distance:255)
private let bakingShots = [
    Shot("oven 210 22 35 1200 12",3,20,"Empty oven",.oven,approach),
    Shot("bake 2743 45 26 40 300 0.65 3600",7,60,"Proofed dough",approach,.loaf),
    Shot(nil,5,60,"Temperature",.crumb,closeCrumb,cut:true,field:.temperature),
    Shot(nil,4,60,"Moisture",closeCrumb,.crumb,cut:true,field:.moisture),
    Shot(nil,5,60,"Surface colour",.loaf,loafSide),
    Shot(nil,4,60,"Structure",.crumb,closeCrumb,cut:true,field:.material),
    Shot(nil,5,60,"Crumb",closeCrumb,.crumb,cut:true),
    Shot(nil,5,60,"Crust",loafSide,.loaf),
    Shot("rest",3,40,"Cooling",.loaf,Orbit(yaw:-0.40,pitch:0.79,distance:299)),
    Shot(nil,3,60,"Cooling",.crumb,closeCrumb,cut:true,field:.temperature),
    Shot(nil,2,0,"Cooled 5 min",closeCrumb,closeCrumb,cut:true)
]
private let isBaking=ProcessInfo.processInfo.environment["LAB_BAKING"]=="1"
private let isStrip = !isBaking && ProcessInfo.processInfo.environment["LAB_STRIP"]=="1"
private let shots = isBaking ? bakingShots : isStrip ? stripShots : ProcessInfo.processInfo.environment["LAB_MEDIUM"]=="1" ? mediumShots : [
    Shot("new egg 1845 15 12 40 184 22 250", 8, 10, "Fried egg",
         Orbit(yaw: -0.35, pitch: 1.08, distance: 430), Orbit(yaw: 0.37, pitch: 0.82, distance: 221, offset: V2(0, 9))),
    Shot("new bacon 19383 4 8 40 204 22 310", 4, 36, "Bacon",
         Orbit(yaw: -0.38, pitch: 0.94, distance: 307), Orbit(yaw: 0.09, pitch: 1.24, distance: 245, offset: V2(0, 9))),
    Shot("turn", 2, 12, "Bacon turned",
         Orbit(yaw: -0.49, pitch: 0.78, distance: 222), Orbit(yaw: -0.17, pitch: 0.86, distance: 201, offset: V2(0, 7))),
    Shot("new steak 38452 28 8 40 230 22 400", 5, 52, "Steak  ·  28 mm",
         Orbit(yaw: 0.65, pitch: 0.78, distance: 365), Orbit(yaw: 0.03, pitch: 1.06, distance: 262, offset: V2(0, 12))),
    Shot("turn", 3, 20, "Steak turned",
         Orbit(yaw: -0.52, pitch: 0.87, distance: 242), Orbit(yaw: -0.11, pitch: 0.63, distance: 211, offset: V2(0, 9))),
    Shot(nil, 2, 20, "Cross-section",
         Orbit(yaw: -0.21, pitch: 0.41, distance: 223, offset: V2(0, -8)), Orbit(yaw: 0.00, pitch: 0.34, distance: 192, offset: V2(0, -8)), cut: true),
    Shot(nil, 2, 20, "Temperature",
         Orbit(yaw: 0.00, pitch: 0.34, distance: 192, offset: V2(0, -8)), Orbit(yaw: 0.21, pitch: 0.39, distance: 204, offset: V2(0, -8)), cut: true, thermal: true),
    Shot("rest", 4, 60, "Resting steak",
         Orbit(yaw: 0.51, pitch: 0.66, distance: 237, offset: V2(0, 7)), Orbit(yaw: -0.08, pitch: 1.07, distance: 436))
]

private func centre(_ r: LabRegion) -> Double { r.midC }

private struct Overlay {
    let canvas: CGContext
    let amber = NSColor(srgbRed: 1, green: 0.69, blue: 0.32, alpha: 1)
    let light = NSColor(srgbRed: 1, green: 0.985, blue: 0.95, alpha: 1)
    let muted = NSColor(srgbRed: 0.77, green: 0.75, blue: 0.71, alpha: 1)

    func panel(_ rect: CGRect, radius: CGFloat) {
        let path = CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil)
        canvas.saveGState()
        canvas.setShadow(offset: CGSize(width: 0, height: -3), blur: 14, color: NSColor.black.withAlphaComponent(0.30).cgColor)
        canvas.setFillColor(NSColor(srgbRed: 0.075, green: 0.070, blue: 0.065, alpha: 0.92).cgColor)
        canvas.addPath(path)
        canvas.fillPath()
        canvas.restoreGState()
        canvas.setStrokeColor(light.withAlphaComponent(0.16).cgColor)
        canvas.setLineWidth(1)
        canvas.addPath(path)
        canvas.strokePath()
    }

    func text(_ value: String, _ x: CGFloat, _ y: CGFloat, _ size: CGFloat, _ ink: NSColor,
              number: Bool = false, tracking: CGFloat = 0) {
        let font: NSFont = number ? .monospacedDigitSystemFont(ofSize: size, weight: .medium)
                                  : .systemFont(ofSize: size, weight: .semibold)
        let string = NSAttributedString(string: value, attributes: [.font: font, .foregroundColor: ink, .kern: tracking])
        canvas.textMatrix = .identity
        canvas.textPosition = CGPoint(x: x, y: y)
        CTLineDraw(CTLineCreateWithAttributedString(string), canvas)
    }

    func key() {
        panel(CGRect(x: 927, y: 692, width: 313, height: 73), radius: 18)
        let scale = [0x1a2b73, 0x08bfbd, 0xfcc733, 0xc91714]
        let colours = scale.map { n in
            NSColor(srgbRed: CGFloat(n >> 16) / 255, green: CGFloat((n >> 8) & 255) / 255,
                    blue: CGFloat(n & 255) / 255, alpha: 1).cgColor
        }
        let gradient = CGGradient(colorsSpace: CGColorSpace(name: CGColorSpace.sRGB)!,
            colors: colours as CFArray, locations: [0, 0.27, 0.52, 0.94])!
        canvas.saveGState()
        let track = CGRect(x: 949, y: 739, width: 269, height: 10)
        canvas.addPath(CGPath(roundedRect: track, cornerWidth: 5, cornerHeight: 5, transform: nil))
        canvas.clip()
        canvas.drawLinearGradient(gradient, start: CGPoint(x: track.minX, y: 744),
            end: CGPoint(x: track.maxX, y: 744), options: .drawsAfterEndLocation)
        canvas.restoreGState()
        text("0", 950, 707, 18, light, number: true)
        text("110", 1066, 707, 18, light, number: true)
        text("220 °C", 1159, 707, 18, light, number: true)
    }

    func mechanics(_ strip:StripView, _ shot:Shot) {
        panel(CGRect(x:40,y:648,width:443,height:53),radius:16)
        text("170 °C    /    40 cells per column    /    11 stations",61,668,17,light)
        if shot.action?.hasPrefix("new ")==true || (shot.speed==0 && shot.title=="Eight minutes") {
            panel(CGRect(x:40,y:568,width:443,height:70),radius:16)
            text("Core computes lift and contact.",61,611,17,light)
            text("Surface detail and steam are illustrative.",61,585,17,muted)
        }
        if shot.thermal { key(); return }
        if shot.contact {
            panel(CGRect(x:866,y:688,width:374,height:77),radius:18)
            text("Gap",887,705,17,light)
            text("100% supported",1080,705,17,light)
            let lo=NSColor(srgbRed:0.047,green:0.38,blue:0.495,alpha:1)
            let hi=NSColor(srgbRed:1,green:0.53,blue:0.19,alpha:1)
            let gradient=CGGradient(colorsSpace:CGColorSpace(name:CGColorSpace.sRGB)!,
                colors:[lo.cgColor,hi.cgColor] as CFArray,locations:[0,1])!
            canvas.saveGState()
            canvas.clip(to:CGRect(x:887,y:736,width:332,height:12))
            canvas.drawLinearGradient(gradient,start:CGPoint(x:887,y:742),end:CGPoint(x:1219,y:742),options:[])
            canvas.restoreGState()
            return
        }
        // This plot uses independent axes. All dimensions in the 3D view retain
        // their solver scale. Every mechanical point is plotted including the ends.
        panel(CGRect(x:888,y:638,width:352,height:127),radius:18)
        let upper=max(10,ceil(strip.maxLiftMm))
        text("UNDERSIDE LIFT",911,735,14,amber,tracking:0.72)
        text(String(format:"0–%.0f mm",upper),1129,735,15,light,number:true)
        canvas.saveGState()
        canvas.setLineWidth(1)
        canvas.setStrokeColor(light.withAlphaComponent(0.22).cgColor)
        for y:CGFloat in [662,689,716] {
            canvas.strokeLineSegments(between:[CGPoint(x:911,y:y),CGPoint(x:1217,y:y)])
        }
        canvas.setStrokeColor(amber.cgColor)
        canvas.setLineWidth(2.5)
        canvas.setLineJoin(.round)
        for (i,knot) in strip.points.enumerated() {
            let p=CGPoint(x:911+306*knot.xMm/strip.spanMm,y:662+54*knot.liftMm/upper)
            if i==0 {canvas.move(to:p)} else {canvas.addLine(to:p)}
        }
        canvas.strokePath()
        canvas.restoreGState()
    }

    func baking(_ s:LabSnapshot, _ oven:OvenView, _ shot:Shot) {
        if shot.thermal { key(); return }
        panel(CGRect(x:837,y:686,width:403,height:79),radius:18)
        if shot.field == .material {
            text("LOCAL STRUCTURE INDICES",859,735,14,amber,tracking:0.7)
            let swatches:[(String,CGFloat,CGFloat,CGFloat)] = [
                ("Unset",0.42,0.72,0.91), ("Set",0.99,0.915,0.71), ("Crust",0.84,0.34,0.065)]
            for (i,swatch) in swatches.enumerated() {
                let x=CGFloat(861+i*126)
                canvas.setFillColor(NSColor(srgbRed:swatch.1,green:swatch.2,blue:swatch.3,alpha:1).cgColor)
                canvas.fillEllipse(in:CGRect(x:x,y:703,width:15,height:15))
                text(swatch.0,x+24,704,17,light)
            }
        } else if shot.field == .moisture {
            text("WATER BY MASS",859,735,14,amber,tracking:0.7)
            let scale = [0x30150c, 0xf2c275, 0x1cb3c9, 0x05307d].map { n in
                NSColor(srgbRed:CGFloat(n >> 16)/255,green:CGFloat((n >> 8) & 255)/255,
                        blue:CGFloat(n & 255)/255,alpha:1).cgColor
            }
            let gradient=CGGradient(colorsSpace:CGColorSpace(name:CGColorSpace.sRGB)!,
                                    colors:scale as CFArray,locations:[0,0.42,0.76,1])!
            canvas.saveGState()
            canvas.clip(to:CGRect(x:911,y:706,width:240,height:11))
            canvas.drawLinearGradient(gradient,start:CGPoint(x:911,y:712),end:CGPoint(x:1151,y:712),options:[])
            canvas.restoreGState()
            text("0%",859,704,17,light)
            text("100%",1166,704,17,light)
        } else if s.empty {
            text("PRESCRIBED OVEN",859,735,14,amber,tracking:0.7)
            text("Air, walls and stone held at setpoint",859,704,18,light)
        } else if shot.cut {
            text("ONE-DIMENSIONAL SECTION",859,735,14,amber,tracking:0.7)
            text("Pore detail illustrates local aeration",859,704,18,light)
        } else if shot.action?.hasPrefix("bake ") == true {
            text("INITIAL WHEAT DOUGH",859,735,14,amber,tracking:0.7)
            text(String(format:"%.0f%% hydration   ·   %.0f min proof   ·   %.0f °C",
                 100*oven.hydration,oven.proofSeconds/60,s.initialC),859,704,18,light)
        } else if let r=s.regions.first,let top=r.cells.last {
            text("TOP CELL",859,735,14,amber,tracking:0.7)
            text(String(format:"%.1f °C    ·    %.1f%% water by mass",top.temperatureC,100*top.moisture),
                 859,704,18,light,number:true)
        }
    }

    func draw(_ s: LabSnapshot, _ shot: Shot, _ restC: Double) {
        panel(CGRect(x: 40, y: 711, width: 443, height: 54), radius: 18)
        canvas.setStrokeColor(amber.cgColor)
        canvas.setLineWidth(2.8)
        canvas.setLineCap(.round)
        canvas.strokeEllipse(in: CGRect(x: 61, y: 726, width: 22, height: 22))
        canvas.strokeLineSegments(between: [CGPoint(x: 80, y: 745), CGPoint(x: 87, y: 752)])
        canvas.setFillColor(amber.cgColor)
        canvas.fillEllipse(in: CGRect(x: 67.5, y: 732.5, width: 9, height: 9))
        text("Gastronomica Lab", 102, 731, 21, light)
        text("EXPERIMENTAL MODEL", 302, 733, 13, muted, tracking: 0.8)
        if let oven=s.oven {baking(s,oven,shot)}
        else if let strip=s.strip {mechanics(strip,shot)}
        else if shot.thermal {key()}
        panel(CGRect(x: 40, y: 34, width: 1200, height: 96), radius: 22)
        canvas.setFillColor(light.withAlphaComponent(0.20).cgColor)
        for x in [339, 1006] {
            canvas.fill(CGRect(x: x, y: 54, width: 1, height: 56))
        }
        let index = s.sample == "egg" ? "01" : (s.sample == "bacon" ? "02" : "03")
        let stage = shot.cut ? "INSPECTION" : (s.onPan ? "CONTACT HEAT" : "CARRYOVER")
        let title:String
        if s.oven != nil {
            title=s.onPan ? String(format:"OVEN   /   %.0f °C",s.panC) : String(format:"BOARD   /   %.0f °C",s.ambientC)
        } else {
            title=s.strip==nil ? index + "   /   " + stage : (shot.cut ? "SOLVER SECTION" : "COUPLED MECHANICS")
        }
        text(title, 70, 95, 14, amber, tracking: 1.3)
        text(shot.title, 70, 57, 29, light)
        func metric(_ i: Int, _ key: String, _ value: String) {
            let x = CGFloat(381 + 215 * i)
            text(key, x, 95, 14, muted, tracking: 1.1)
            text(value, x, 57, 28, light, number: true)
        }
        func temp(_ value: Double) -> String { String(format: "%.1f °C", value) }
        if let oven=s.oven, s.empty {
            metric(0,"AIR",temp(s.panC))
            metric(1,"TRAY",temp(s.panC))
            metric(2,"WATER VAPOUR",String(format:"%.0f Pa",oven.vaporPa))
        } else if let first=s.regions.first {
            if s.oven != nil {
                metric(0,"LOAF HEIGHT",String(format:"%.1f mm",first.depthMm))
                metric(1,"CENTRE",temp(first.midC))
                metric(2,"MASS",String(format:"%.1f g",s.massG))
            } else if let strip=s.strip {
                metric(0,"MAX LIFT",String(format:"%.2f mm",strip.maxLiftMm))
                metric(1,"SUPPORTED AREA",String(format:"%.1f %%",100*strip.contact))
                metric(2,"LIPID IN PAN",String(format:"%.2f g",strip.pool?.lipidG ?? 0))
            } else if s.sample == "egg" {
                metric(0, "PAN SETPOINT", temp(s.panC))
                metric(1, "THIN WHITE", temp(centre(first)))
                metric(2, "YOLK COLUMN", temp(centre(s.regions[2])))
            } else if s.sample == "bacon" {
                metric(0, "PAN SETPOINT", temp(s.panC))
                metric(1, "LEAN CENTRE", temp(centre(first)))
                metric(2, "LIQUID FAT", String(format: "%.1f g", s.liquidFatG))
            } else if let b=s.medium,s.onPan,!s.turned {
                metric(0, "MEDIUM",temp(b.temperatureC))
                metric(1, "SOLID FAT",String(format:"%.2f g",1000*b.solidFatKg))
                if b.seconds<25 {
                    metric(2, "WATER IN PAN",String(format:"%.2f g",1000*b.waterKg))
                } else {
                    metric(2, "TO STEAK",String(format:"%+.2f kJ",b.toFoodJ/1000))
                }
            } else if s.onPan {
                metric(0, shot.cut ? "TOP CELL" : "PAN SETPOINT", temp(shot.cut ? (s.turned ? first.cells.first! : first.cells.last!).temperatureC : s.panC))
                metric(1, "CENTRE", temp(centre(first)))
                metric(2, "BASE CELL", temp(s.footprintContact.temperature))
            } else {
                metric(0, "ROOM", temp(s.ambientC))
                metric(1, "CENTRE", temp(centre(first)))
                metric(2, "CENTRE CHANGE", String(format: "%+.1f °C", centre(first) - restC))
            }
        }
        let clock=s.oven == nil ? "SIM TIME" : (s.empty ? "OVEN":"FOOD")
        let tick = Int(s.oven != nil && !s.empty ? (s.foodSeconds ?? s.seconds):s.seconds)
        text(shot.speed==0 ? "PAUSED" : "\(clock)  ·  \(shot.speed)×", 1047, 95, 14, amber, tracking: 1.1)
        text(String(format: "%02d:%02d", tick / 60, tick % 60), 1047, 57, 28, light, number: true)
        canvas.flush()
    }
}

@main
struct DemoMovie {
    static func main() throws {
        let a = CommandLine.arguments
        let width = Int(a[4])!, height = Int(a[5])!, fps = Int(a[6])!
        let totalFrames = shots.reduce(0) { $0 + $1.duration * fps }
        precondition(48_000 % fps == 0 && width * 5 == height * 8)
        guard let device = MTLCreateSystemDefaultDevice() else { throw LabError("A Metal device is required.") }
        let bridge = try LabBridge(java: URL(fileURLWithPath: a[1]), classpath: a[2])
        defer { bridge.shutdown() }
        let renderer = try KitchenRenderer(device, URL(fileURLWithPath: "Shaders/Kitchen.metal"))
        let target = renderer.target(width, height)
        let flags = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.noneSkipFirst.rawValue
        guard let c = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8,
            bytesPerRow: width * 4, space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: flags)
            else { throw LabError("Unable to allocate the output bitmap.") }
        c.scaleBy(x: CGFloat(width) / 1280, y: CGFloat(height) / 800)
        let overlay = Overlay(canvas: c)
        let pixels = Data(bytesNoCopy: c.data!, count: width * height * 4, deallocator: .none)
        let dsp = FryingDSP(sampleRate: 48_000)
        let n = 48_000 / fps
        var left = [Float](repeating: 0, count: n), right = left
        var pcm = [SIMD2<Float>](repeating: .zero, count: n * totalFrames)
        var frame = 0
        var phase:Float=0
        for shot in shots {
            if let command = shot.action { _ = try bridge.send(command) }
            let first = bridge.latest!
            let start = Int(first.seconds)
            let reference = first.regions.first?.midC ?? first.ambientC
            let count = shot.duration * fps
            if isStrip && shot.action=="turn" {
                precondition([120,240,360].contains(start))
            }
            let phaseAtStart=phase
            for i in 0..<count {
                try autoreleasepool {
                    // The worker only accepts integer seconds. Show the most recent complete tick.
                    let s = bridge.latest!
                    var view = Presentation()
                    view.orbit = shot.camera(Float(i) / Float(count - 1))
                    if shot.speed>0 {
                        phase=phaseAtStart+Float(i+1)/Float(fps)
                    }
                    view.phase = isStrip || isBaking ? phase:Float(frame)/Float(fps)
                    view.contactMap=shot.contact
                    view.quality = width >= 1280 ? 2 : 0
                    view.cut = shot.cut
                    view.field = shot.field
                    let cmd = try renderer.encode(target, s, view)
                    let face = s.footprintContact
                    var mix=FryingState(surfaceC: face.temperature, moisture: face.moisture,
                        evaporationGPS: s.evaporationGPS, dripGPS: s.dripGPS, moltenFatG: s.liquidFatG,
                        speed: Double(shot.speed), volume: 0.78, onPan: s.onPan, running: shot.speed>0, seed: s.seed)
                    mix.mediumGPS=(s.medium?.vaporKgPerS ?? 0)*1000+(s.strip?.pool?.vaporGPS ?? 0)
                    mix.mediumFoam=s.medium?.foam ?? 0
                    mix.filmG=(s.medium?.filmLiquidFatKg ?? 0)*1000+(s.strip?.pool?.lipidG ?? 0)
                    if s.oven != nil {
                        mix.ovenC=s.onPan ? s.panC:s.ambientC
                        mix.ovenVaporGPS=s.evaporationGPS
                    }
                    dsp.update(mix)
                    dsp.render(left: &left, right: &right, frames: n)
                    for j in 0..<n {
                        let k = frame * n + j
                        let fade = smooth(0, 15_000, Float(min(k, pcm.count - 1 - k)))
                        pcm[k] = SIMD2(left[j], right[j]) * fade
                    }
                    let delta = start + ((i + 1) * shot.speed / fps) - Int(s.seconds)
                    if delta > 0 { _ = try bridge.send("step \(delta)") }
                    cmd.waitUntilCompleted()
                    if let error = cmd.error { throw error }
                    target.getBytes(c.data!, bytesPerRow: width * 4, from: MTLRegionMake2D(0, 0, width, height), mipmapLevel: 0)
                    overlay.draw(s, shot, reference)
                    try FileHandle.standardOutput.write(contentsOf: pixels)
                    frame += 1
                }
            }
            let end = bridge.latest!
            guard end.seconds == Double(start + shot.duration * shot.speed) else { throw LabError("Worker clock drift.") }
            let probe=end.regions.first.map{String(format:"%.2f °C at first mid-plane",centre($0))} ?? "empty"
            let log = String(format: "%@   %.0f s   %@   %d/%d frames\n",
                             shot.title, end.seconds, probe, frame, totalFrames)
            try FileHandle.standardError.write(contentsOf: Data(log.utf8))
            if let strip=end.strip {
                let detail=String(format:"  Max lift %.3f mm   supported %.1f%%   pan lipid %.3f g\n",
                                  strip.maxLiftMm,strip.contact*100,strip.pool?.lipidG ?? 0)
                try FileHandle.standardError.write(contentsOf:Data(detail.utf8))
            }
        }
        if isStrip {precondition(bridge.latest?.seconds==480 && frame==44*fps)}
        if isBaking {
            precondition(bridge.latest?.seconds==2460 && abs((bridge.latest?.foodSeconds ?? 0)-2400)<1e-6 && frame==46*fps)
            // The enclosure is intentionally quieter than pan impacts. Apply a
            // single offline gain of up to +10 dB, leaving headroom for AAC.
            let peak=pcm.reduce(Float(0)){max($0,abs($1.x),abs($1.y))}
            guard peak.isFinite && peak>0 else {throw LabError("No valid oven audio.")}
            let gain=min(Float(3.16227766),0.82/peak)
            for i in pcm.indices { pcm[i] *= gain }
        }
        try pcm.withUnsafeBytes { try Data($0).write(to: URL(fileURLWithPath: a[3])) }
    }
}
