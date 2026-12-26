import AppKit
import MetalKit

@main
struct RenderTests {
    static func main() throws {
        let args=CommandLine.arguments
        let root=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
        let b=try LabBridge(java:URL(fileURLWithPath:args[1]),classpath:args[2])
        defer {b.shutdown()}
        let dest=URL(fileURLWithPath:args[3])
        try FileManager.default.createDirectory(at:dest,withIntermediateDirectories:true)
        let renderer=try KitchenRenderer(MTLCreateSystemDefaultDevice()!,root.appendingPathComponent("Shaders/Kitchen.metal"))
        var v=Presentation()
        func pixels(_ s:LabSnapshot,_ p:Presentation) throws -> Data {
            let image=try renderer.image(360,270,s,p)
            return image.dataProvider!.data! as Data
        }
        func height(_ shape:ShapeFrame)->Float {
            let mesh=shape.mesh()
            precondition(mesh.indices.allSatisfy{ Int($0)<mesh.vertices.count })
            precondition(mesh.vertices.allSatisfy{$0.p.x.isFinite && $0.p.y.isFinite && $0.p.z.isFinite && $0.n.y.isFinite})
            return mesh.vertices.map{$0.p.y}.max()!
        }
        func save(_ name:String,_ width:Int=1050) throws {
            let s=b.latest!
            let layer=s.regions.first!.cells
            print(name,s.seconds,layer.first!.temperatureC,layer.last!.temperatureC,"brown",layer.first!.browning,layer.last!.browning)
            let im=try renderer.image(width,width*3/4,s,v)
            try writePNG(im,dest.appendingPathComponent(name+".png"))
        }
        func step(_ t:Int) throws {
            var remaining=t
            while remaining>0 {let a=min(remaining,60);_=try b.send("step "+String(a));remaining-=a}
        }
        _=try b.send("new egg 1845 15 12 40 184 22 250")
        let raw=b.latest!
        let first=ShapeFrame(raw,section:false)
        let rawPicture=try pixels(raw,v)
        var variant=first
        variant.patches[2].depthMm+=5
        precondition(height(variant)>height(first)+4)
        precondition(first.patches.allSatisfy {abs($0.edgesMm.last!-$0.depthMm)<1e-6})
        try save("raw")
        v.orbit = .wide
        try save("station")
        v.orbit = Orbit()
        try step(63)
        let cooked=b.latest!
        let cookedPicture=try pixels(cooked,v)
        precondition(ShapeFrame(cooked,section:false)==first)
        precondition(cookedPicture != rawPicture)
        try save("egg")
        try step(87)
        try save("fried")
        _=try b.send("new bacon 19383 4 8 40 204 22 310")
        let strip=ShapeFrame(b.latest!,section:false)
        precondition(strip != first && height(strip)>3)
        try save("strips")
        try step(160)
        _=try b.send("turn")
        try step(18)
        try save("bacon")
        _=try b.send("new steak 38452 28 8 40 232 22 410")
        let beef=ShapeFrame(b.latest!,section:false)
        var change=beef
        change.patches[0].depthMm+=9
        precondition(height(change)>height(beef)+8)
        change=beef
        change.patches[0].faceMm2*=1.44
        precondition(change.mesh().vertices[0].p.x != beef.mesh().vertices[0].p.x)
        precondition(beef != ShapeFrame(b.latest!,section:true))
        try save("beef")
        try step(260)
        _=try b.send("turn")
        try step(54)
        try save("sear")
        v.cut=true;v.orbit = .section
        try save("section")
        v.field = .temperature
        let hot=b.latest!
        let before=try pixels(hot,v)
        v.field = .moisture
        let moisture=try pixels(hot,v)
        precondition(moisture != before)
        v.field = .temperature
        _=try b.send("turn")
        let reverse=try pixels(b.latest!,v)
        precondition(reverse != before)
        _=try b.send("turn")
        let same=try pixels(b.latest!,v)
        precondition(same==before)
        try save("heat")
        _=try b.send("rest")
        v=Presentation()
        v.orbit.pitch=0.57
        try save("rest")
        let replay=try pixels(raw,Presentation())
        precondition(replay==rawPicture)
        let other=try b.send("new egg 28302 15 12 40 184 22 250")
        let second=try pixels(other,Presentation())
        precondition(second != rawPicture && other.regions==raw.regions)
        let cold=try b.send("new egg 1845 15 12 40 260 22 250 moving")
        try step(3601)
        let dry=b.latest!, stored=try b.archive()
        let motion=Warp(dry)
        precondition(motion.stretch.x < 1 && motion.stretch.w < 1)
        precondition(abs(Double(motion.stretch.x*motion.stretch.x)*9700-dry.regions.reduce(0){$0+($1.faceMm2 ?? 0)})<0.003)
        precondition(ShapeFrame(dry,section:false,reference:true)==ShapeFrame(cold,section:false,reference:true))
        precondition(ShapeFrame(dry,section:true) != ShapeFrame(cold,section:true))
        v.cut=true;v.field = .temperature;v.orbit = .section
        let profile=try pixels(dry,v)
        v.region=2;v.cell=12;v.highlight=true
        let highlight=try pixels(dry,v)
        precondition(highlight != profile)
        let after=try b.archive()
        precondition(after==stored)
        let restored=try b.replay(stored)
        let again=try pixels(restored,v)
        precondition(again==highlight)
        let next=try b.send("step 1")
        try b.restore(stored)
        let control=try b.send("step 1")
        precondition(control==next)
        print("PASS moving mesh, physical highlight and scientific independence of display")
        let steak=try b.send("new steak 17 28 8 40 232 22 410 moving")
        let pat=try b.send("butter 15 4")
        v=Presentation()
        let without=try pixels(steak,v), withBlock=try pixels(pat,v)
        precondition(without != withBlock && steak.regions==pat.regions)
        try step(16)
        let film=try pixels(b.latest!,v)
        precondition(withBlock != film && b.latest!.medium!.filmVolumeM3>0)
        print("PASS independent medium mesh and film")
        // A shape action updates all four graphics modes. The station buffer
        // contains every reported mechanical subnode and never feeds back into Core.
        let sheet=try b.send("new bacon 19383 4 8 40 170 22 310 coupled")
        let meshKey=ShapeFrame(sheet,section:false,reference:true)
        guard let prepared=sheet.strip else {throw LabError("Missing strip")}
        let ref=meshKey.mesh()
        let segments=prepared.points.count-1
        let knots=Set(ref.vertices.map { Int(($0.p.x*Float(segments)*1000).rounded()) })
        for i in 0...segments {precondition(knots.contains(i*1000))}
        precondition(ref.vertices.allSatisfy { v in
            (0...1).contains(v.p.y) && (0...1).contains(v.p.x) && abs(v.data.w)==1
        })
        try step(120)
        let beforeTurn=b.latest!
        v=Presentation()
        v.orbit = .stripTip
        let tipBefore=try pixels(beforeTurn,v)
        try save("strip-tip-before")
        let afterTurn=try b.send("turn")
        guard let survey=afterTurn.strip,let original=beforeTurn.strip else {throw LabError("Strip disappeared")}
        let rows=SweepRow.make(survey)
        let halfWidth=0.5*Float(survey.stations.map(\.widthMm).max()!)
        let offset=SweepRow.offset(survey)
        precondition(ref.vertices.allSatisfy { $0.data.w*$0.p.z*halfWidth+offset >= 2 })
        precondition(afterTurn.seconds==beforeTurn.seconds)
        precondition(survey.points != original.points)
        precondition(survey.stations.flatMap(\.regions).map(\.cells) == original.stations.flatMap(\.regions).map(\.cells))
        precondition(ShapeFrame(afterTurn,section:false,reference:true)==meshKey)
        precondition(rows.count==survey.points.count+survey.stations.count)
        for (i,p) in survey.points.enumerated() {
            precondition(rows[i].geometry.y>=0)
            precondition(abs(Double(rows[i].geometry.y)-p.liftMm)<1e-5)
            precondition(abs(Double(rows[i].geometry.x)+survey.spanMm/2-p.xMm)<1e-5)
        }
        let tipAfter=try pixels(afterTurn,v)
        precondition(tipAfter != tipBefore)
        try save("strip-tip-after")
        let stripArchive=try b.archive()
        v.orbit=Orbit(yaw:-0.07,pitch:0.425,distance:258,offset:V2(0,4))
        try save("strip-sweep")
        v.contactMap=true
        let contact=try pixels(afterTurn,v)
        try save("strip-contact")
        v.contactMap=false
        v.cut=true
        v.field = .temperature
        let section=try pixels(afterTurn,v)
        precondition(section != contact)
        try save("strip-section")
        v.field = .moisture
        let water=try pixels(afterTurn,v)
        precondition(section != water)
        try save("strip-moisture")
        v.field = .material
        let lanes=try pixels(afterTurn,v)
        precondition(water != lanes)
        try save("strip-material")
        let untouched=try b.archive()
        precondition(untouched==stripArchive)
        let afterInspection=try b.send("step 1")
        try b.restore(stripArchive)
        let resumed=try b.send("step 1")
        precondition(afterInspection==resumed)
        print("PASS strip knots and lift scale, inversion, longitudinal fields, graphics-independent continuation")
        _=try b.send("new steak 38452 28 8 24 232 22 410 coupled")
        try step(10)
        v=Presentation()
        let prior=try pixels(b.latest!,v)
        let butter=try b.send("butter 15 4")
        let charged=try pixels(butter,v)
        precondition(prior != charged)
        try step(40)
        let steakPool=b.latest!
        precondition(steakPool.strip?.stations.first?.regions.count==1 && steakPool.medium != nil)
        try save("strip-steak-film")
        print("PASS single-lane strip, independent added charge and exudate")

        // Empty stages must not keep the previous specimen, contact or field buffers.
        let newPan=try b.send("empty steak 38452 28 8 40 232 22 410")
        v=Presentation()
        let cleanPan=try pixels(newPan,v)
        precondition(newPan.empty && newPan.footprintContact.moisture==0)
        try step(160)
        let hotPan=try pixels(b.latest!,v)
        precondition(hotPan != cleanPan)
        let charge=try b.send("butter 15 4")
        let inPan=try pixels(charge,v)
        try step(30)
        let bath=try pixels(b.latest!,v)
        precondition(charge.empty && inPan != hotPan && inPan != bath)
        let inserted=try b.send("insert steak 38452 28 8 40")
        let onPlate=try pixels(inserted,v)
        precondition(onPlate != bath)
        print("PASS empty pan, preheat and independent medium before placement")

        let cavity=try b.send("oven 210 22 35 1200 12")
        v.orbit = .oven
        let preheated=try pixels(cavity,v)
        try step(60)
        let stillEmpty=try pixels(b.latest!,v)
        precondition(preheated==stillEmpty && cavity.empty)
        let dough=try b.send("bake 2743 45 26 40 300 0.65 3600")
        let inOven=try pixels(dough,v)
        precondition(inOven != preheated)
        v.orbit = .loaf
        let originalDough=try pixels(dough,v)
        let loaf=ShapeFrame(dough,section:false,reference:true)
        let wholeHeight=height(loaf)
        let frontHeight=height(ShapeFrame(dough,section:true,reference:true))
        precondition(abs(wholeHeight-frontHeight)<0.01 && abs(wholeHeight-Float(dough.currentDepthMm))<0.1)
        try step(2100)
        let baked=b.latest!
        let stretch=Warp(baked).stretch
        precondition(ShapeFrame(baked,section:false,reference:true)==loaf)
        precondition(stretch.y>1 && abs(stretch.y*Float(dough.currentDepthMm)-Float(baked.currentDepthMm))<0.001)
        let browned=try pixels(baked,v)
        precondition(originalDough != browned)
        try save("baked")
        let ovenHistory=try b.archive()
        v.orbit = .crumb
        v.cut=true
        var sections=Set<Data>()
        for channel in DisplayField.allCases {
            v.field=channel
            let reading=try pixels(baked,v)
            precondition(sections.insert(reading).inserted && reading != browned)
        }
        let currentArchive=try b.archive()
        precondition(ovenHistory==currentArchive)
        v.field = .appearance
        let crumb=try pixels(baked,v)
        try save("crumb")
        let outside=try b.send("rest")
        let onBoard=try pixels(outside,v)
        // The reconstructed surface values change with the environment.
        // No tick has elapsed, so the cell states must be unchanged.
        precondition(onBoard != crumb && baked.regions[0].cells==outside.regions[0].cells)
        let returned=try b.send("pan")
        let sameCrumb=try pixels(returned,v)
        precondition(crumb==sameCrumb)
        let repeatOven=try b.send("oven 210 22 35 1200 12")
        v=Presentation();v.orbit = .oven
        let againEmpty=try pixels(repeatOven,v)
        precondition(againEmpty==preheated)
        print("PASS chamber, loaf scale, four section fields, unchanged checkpoint and removal")
        print("Metal checks passed. Geometry, field changes, exposure, seed, cache invalidation and repeatability.")
    }
}
