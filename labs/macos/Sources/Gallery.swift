import AppKit

/// The --gallery smoke test opens the real window. Export only our own view,
/// resolving Metal into a texture since CAMetalLayer is absent from cacheDisplay.
@MainActor
enum Gallery {
    static func run(_ m:Studio,_ host:NSView,_ folder:URL) async throws {
        try FileManager.default.createDirectory(at:folder,withIntermediateDirectories:true)
        func wait(_ ms:Int) async throws {try await Task.sleep(nanoseconds:UInt64(ms)*1_000_000)}
        func settle() async throws {
            for _ in 0..<3000 {
                if let error=m.error {throw LabError(error)}
                if m.settled {return}
                try await wait(4)
            }
            throw LabError("Gallery action timeout")
        }
        func save(_ title:String) async throws {
            try await settle()
            try await wait(180)
            guard let live=m.stage, live.frames>0 else {throw LabError("No presented viewport")}
            var v=m.view
            v.phase=Float(m.s.seconds)*0.1
            let b=live.bounds
            let scale=min(2,2400/b.width)
            m.capture=try m.renderer.image(Int(b.width*scale),Int(b.height*scale),m.s,v)
            try await wait(180)
            host.layoutSubtreeIfNeeded()
            guard let bitmap=host.bitmapImageRepForCachingDisplay(in:host.bounds) else {throw LabError("No bitmap")}
            host.cacheDisplay(in:host.bounds,to:bitmap)
            guard let cg=bitmap.cgImage else {throw LabError("No window pixels")}
            try writePNG(cg,folder.appendingPathComponent(title+".png"))
            print(title,m.s.seconds,live.drawableSize,live.frames)
            m.capture=nil
        }
        func advance(_ ticks:Int, strideBy:Int=4) async throws {
            for offset in stride(from:0,to:ticks,by:strideBy) {
                m.send("step \(min(ticks-offset,strideBy))")
                try await settle()
            }
        }
        func check(_ value:Bool,_ msg:String) throws {if !value {throw LabError(msg)}}
        try await wait(950)
        if ProcessInfo.processInfo.environment["LAB_BAKING"]=="1" {
            m.select("oven")
            try await settle()
            m.speed=1
            m.toggle()
            try await wait(1290)
            m.pause()
            try await settle()
            try check(m.s.empty && (1...3).contains(m.s.seconds),"Real-time empty oven")
            m.reset()
            try await settle()
            m.speed=32
            try await advance(60)
            try await save("01-preheated")
            m.send(m.config.insert)
            try await settle()
            try check(m.s.foodSeconds==0 && m.s.seconds==60,"Independent oven clock")
            try await save("02-dough")
            m.section()
            try await save("03-section-raw")
            m.section()
            try await advance(900,strideBy:10)
            try await save("04-spring")
            m.section()
            try await save("05-section-developing")
            m.inspect=true
            m.view.field = .temperature
            try await save("06-temperature")
            m.view.field = .moisture
            try await save("07-moisture")
            m.view.field = .material
            try await save("08-structure")
            m.view.field = .appearance
            m.inspect=false
            try await advance(1200,strideBy:10)
            try await save("09-section-baked")
            m.section()
            try await save("10-loaf")
            m.relocate()
            try await settle()
            try await advance(300,strideBy:10)
            try await save("11-cooling")
            func archive(_ name:String) async throws {
                let record=folder.appendingPathComponent(name+".json"), ref=m.s
                m.process(.save,path:record)
                try await settle()
                m.process(.profile,path:folder.appendingPathComponent(name+".csv"))
                try await settle()
                m.process(.trace,path:folder.appendingPathComponent(name+"-history.csv"))
                try await settle()
                m.process(.verify,path:record)
                try await settle()
                try check(m.s==ref,"Baking gallery replay mismatch")
                m.process(.resume,path:record)
                try await settle()
                try check(m.s==ref,"Baking gallery resume mismatch")
            }
            try await archive("bake-cool")
            m.select("empty")
            try await settle()
            try await advance(160)
            m.send("butter 15 4")
            try await settle()
            try await advance(18)
            try await save("12-butter")
            let plate=m.s.vessel, bath=m.s.medium
            m.send(m.config.insert)
            try await settle()
            try check(m.s.vessel==plate && m.s.medium?.enthalpyJ==bath?.enthalpyJ && m.s.medium?.massKg==bath?.massKg && bath != nil,"Loading lost the film")
            try await advance(50)
            try await save("13-loaded")
            m.relocate()
            try await settle()
            try await advance(40)
            try await save("14-board")
            try await archive("preheated-pan")
            print("PASS independent environments, playback, cooling, fourteen native views and two replays")
            return
        }
        try await save("01-launch")
        m.view.orbit = .wide
        try await save("02-station")
        m.view.orbit=Orbit(yaw:0.36,pitch:0.82,distance:268)
        try await save("03-raw")
        m.step()
        try await settle()
        try check(m.s.seconds==1,"Single step")
        try await advance(53)
        try await save("04-egg")
        m.select("bacon")
        try await settle()
        try await advance(160)
        m.send("turn")
        try await settle()
        m.view.orbit=Orbit(yaw:-0.18,pitch:0.87,distance:312)
        try await advance(18)
        try await save("05-bacon")
        m.select("steak")
        try await settle()
        m.view.orbit=Orbit(yaw:0.14,pitch:0.73,distance:288)
        try await save("06-raw-steak")
        m.speed=32
        try await advance(260)
        m.send("turn")
        try await settle()
        try await advance(54)
        m.view.orbit=Orbit(yaw:0.14,pitch:0.73,distance:288)
        try await save("06-sear")
        m.section()
        m.view.field = .temperature
        m.inspect=true
        m.view.highlight=true
        m.view.cell=6
        try await save("07-inspect")
        m.inspect=false
        m.view.highlight=false
        m.view.field = .moisture
        try await save("08-moisture")
        m.view.field = .appearance
        try await save("09-section")
        m.section()
        try await advance(86)
        m.relocate()
        try await settle()
        m.view.orbit=Orbit(yaw:-0.17,pitch:0.75,distance:289)
        try await advance(88)
        try await save("10-rest")
        let ref=m.s, record=folder.appendingPathComponent("turn-rest.json")
        m.process(.save,path:record)
        try await settle()
        m.reset()
        try await settle()
        try check(m.s.seconds==0,"Reset")
        m.process(.verify,path:record)
        try await settle()
        try check(m.s==ref,"Replay")
        m.process(.resume,path:record)
        try await settle()
        try check(m.s==ref,"Resume")
        m.config.pan=125;m.adjust()
        try await settle()
        try check(m.s.panC==125,"Pan adjustment")
        func export(_ key:String) async throws {
            let archive=folder.appendingPathComponent(key+".json")
            let reading=m.s
            m.process(.save,path:archive)
            try await settle()
            m.process(.profile,path:folder.appendingPathComponent(key+".csv"))
            try await settle()
            m.process(.verify,path:archive)
            try await settle()
            try check(m.s==reading,"Refinement replay disagrees")
        }
        for mode in ["fixed","moving"] {
            m.send("new egg 1845 15 12 40 260 22 250 "+mode)
            try await settle()
            m.view.orbit=Orbit(yaw:0.24,pitch:0.83,distance:252)
            try await advance(185,strideBy:15)
            try await save("11-"+mode+"-185")
            try await advance(3416,strideBy:60)
            try await save("12-"+mode+"-3601")
            m.contactView()
            m.view.orbit=Orbit(yaw:0,pitch:1.52,distance:256)
            try await save("12-"+mode+"-base")
            m.view.region=2
            m.section()
            m.view.orbit=Orbit(yaw:0.12,pitch:0.29,distance:194)
            try await save("13-"+mode+"-dome")
            m.inspect=true
            m.view.field = .temperature
            try await save("14-"+mode+"-thermal")
            try await export("egg-"+mode)
        }
        m.send("new steak 38452 28 8 40 232 22 410 rim")
        try await settle()
        try await advance(260,strideBy:10)
        m.send("turn")
        try await settle()
        try await advance(140,strideBy:10)
        m.section()
        m.view.region=1
        m.view.field = .material
        try await save("15-rim")
        m.relocate()
        try await settle()
        try await advance(468,strideBy:12)
        m.view.field = .temperature
        m.inspect=true
        try await save("16-rim-rest")
        try await export("steak-rim")
        m.select("steak")
        try await settle()
        try await advance(60,strideBy:5)
        m.send("butter 15 4")
        try await settle()
        try check(m.s.medium?.temperatureC==4,"Refrigerated start")
        m.view.orbit=Orbit(yaw:0.06,pitch:0.96,distance:326,offset:V2(-11,18))
        try await save("17-butter")
        try await advance(4,strideBy:1)
        try await save("18-melt")
        try await advance(10,strideBy:1)
        try await save("19-foam")
        m.inspect=true
        try await save("20-medium")
        m.inspect=false
        try await advance(186,strideBy:12)
        m.send("turn")
        try await settle()
        try await save("21-milk-solids")
        try await advance(140,strideBy:10)
        m.relocate()
        try await settle()
        try await advance(468,strideBy:12)
        try await export("steak-butter")
        for name in ["steak-dry","steak-cold"] {
            m.select("steak")
            try await settle()
            if name=="steak-cold" {
                m.send("butter 15 4")
                try await settle()
            }
            try await advance(260,strideBy:15)
            m.send("turn")
            try await settle()
            try await advance(140,strideBy:10)
            m.relocate()
            try await settle()
            try await advance(468,strideBy:15)
            try await export(name)
        }
        m.select("bacon")
        try await settle()
        try check(m.s.strip?.mode=="coupled","Default strip preset")
        m.view.orbit=Orbit(yaw:-0.07,pitch:0.425,distance:258,offset:V2(0,4))
        try await save("22-strip-initial")
        try await advance(60,strideBy:10)
        try await save("23-strip-60")
        try await advance(60,strideBy:10)
        m.view.orbit = .stripTip
        try await save("24-strip-before")
        let prior=m.s
        m.send("turn");try await settle()
        try check(m.s.massG==prior.massG && m.s.strip!.maxLiftMm>prior.strip!.maxLiftMm,"Re-equilibration")
        try await save("25-strip-after")
        m.view.orbit=Orbit(yaw:-0.07,pitch:0.425,distance:258,offset:V2(0,4))
        try await save("26-strip-turn")
        m.view.contactMap=true
        m.view.station=0
        m.inspect=true
        try await save("27-strip-support")
        m.view.contactMap=false
        m.section()
        m.view.orbit=Orbit(yaw:-0.05,pitch:0.40,distance:248,offset:V2(0,5))
        try await save("28-strip-section")
        m.view.field = .temperature
        try await save("29-strip-heat")
        m.view.field = .moisture
        try await save("30-strip-water")
        m.view.field = .material
        try await save("31-strip-material")
        m.view.field = .appearance
        m.inspect=false
        m.section()
        for turn in [240,360] {
            try await advance(120,strideBy:10)
            try await save("32-strip-\(turn)")
            m.send("turn");try await settle()
        }
        try await advance(120,strideBy:10)
        try await save("33-strip-480")
        try await export("bacon-coupled")
        let final=m.s
        m.process(.verify,path:folder.appendingPathComponent("bacon-coupled.json"))
        try await settle()
        try check(m.s==final,"Strip replay")
        for mode in ["oneway","dry","finite","moving","fixed"] {
            m.send("new bacon 19383 4 8 40 170 22 310 "+mode)
            try await settle()
            for t in 1...4 {
                try await advance(120,strideBy:30)
                if t<4 {m.send("turn");try await settle()}
            }
            try await export("bacon-"+mode)
        }
        m.send("new steak 38452 28 8 40 232 22 410 finite")
        try await settle()
        try await advance(60,strideBy:10)
        m.send("butter 15 4");try await settle()
        try await advance(8,strideBy:1)
        try await save("34-steak-plate")
        try await advance(192,strideBy:12)
        m.send("turn");try await settle()
        try await advance(140,strideBy:10)
        m.section()
        m.inspect=true
        try await save("35-steak-curved")
        m.relocate();try await settle()
        try await advance(468,strideBy:26)
        try await export("steak-plate")
        m.select("bacon")
        try await settle()
        m.speed=12
        m.toggle()
        try await wait(750)
        let stage=m.stage!
        let startSeconds=m.s.seconds, firstFrame=stage.frames
        let start=CACurrentMediaTime()
        stage.presentations.removeAll()
        stage.gpu.removeAll()
        try await wait(5000)
        m.pause()
        try await settle()
        let time=m.s.seconds
        let stop=CACurrentMediaTime(), count=stage.frames-firstFrame
        try await wait(200)
        try check(time>0 && m.s.seconds==time,"Pause or playback failed")
        let stamps=stage.presentations.sorted(),ms=stage.gpu.sorted()
        try check(ms.count>2,"Missing GPU timings")
        let rate=stamps.count<2 ? "unavailable":fmt(Double(stamps.count-1)/(stamps.last!-stamps.first!),2)
        let maxFPS=host.window?.screen?.maximumFramesPerSecond ?? 0
        let fps=Double(count)/(stop-start)
        let result="Live window (screen maximum \(maxFPS) Hz), coupled bacon 11 × 2 × 40 cells at 12×, 5 s observation covering \(Int(time-startSeconds)) ticks, requested \(stage.preferredFramesPerSecond) fps, Balanced \(stage.drawableSize), \(fmt(fps,2)) submissions/s, \(stamps.count) presentation timestamps, \(rate) fps, GPU median \(fmt(ms[ms.count/2],3)) ms, p95 \(fmt(ms[ms.count*95/100],3)) ms. Passed step, control edits, play, pause, reset, restore, replay and export."
        print(result)
        try result.write(to:folder.appendingPathComponent("live.txt"),atomically:true,encoding:.utf8)
    }
}
