import UniformTypeIdentifiers
import SwiftUI

enum FilmStudy:String,CaseIterable {
    case cooking="Cooking", fire="Fire", mince="Mince", egg="Egg"
    var title:String {
        switch self {
        case .cooking: return "The Science of Cooking"
        case .fire: return "Fire and Ice"
        case .mince: return "Breaking Apart"
        case .egg: return "The Art of Scrambling"
        }
    }
}

enum DocumentJob:String {
    case resume="Open checkpoint", verify="Replay & verify", save="Save experiment"
    case profile="Cell profiles", trace="History", json="Snapshot"
    var loading:Bool { self == .resume || self == .verify }
}

/// All mutations exposed to the window occur on main. The Java process and log
/// have exactly one owner queue once the initial state is available.
final class Studio:ObservableObject {
    let renderer:KitchenRenderer
    weak var stage:Stage?
    private let worker:LabBridge
    private let resources:URL
    private var wok:Process?
    var hasWok:Bool { FileManager.default.fileExists(atPath:resources.appendingPathComponent("wok.jar").path) }
    private let lane=DispatchQueue(label:"org.gastronomica.experiment",qos:.userInitiated)
    let gallery:Bool
    private let audio=FryingAudio()
    private var clock=TickClock()
    private var pending=0
    private var timer:Timer?
    @Published var s:LabSnapshot
    @Published var config=SampleSetup()
    @Published var view=Presentation()
    @Published var inspect=false
    @Published var editing=false
    @Published var playing=false
    @Published var speed=4.0 {didSet { clock.speed=speed; sound() }}
    @Published var volume=0.48 {didSet { sound() }}
    @Published var status:String?
    @Published var error:String?
    @Published var busy=false
    @Published var capture:CGImage?
    private var feedback=0
    private(set) var trace=[Reading]()
    var active:LabRegion {
        if let strip=s.strip, strip.stations.indices.contains(view.station) {
            return strip.stations[view.station].regions[view.region]
        }
        return s.regions[view.region]
    }

    init(_ renderer:KitchenRenderer,resources:URL,gallery:Bool) throws {
        self.gallery=gallery
        self.resources=resources
        self.renderer=renderer
        worker=try LabBridge(java:resources.appendingPathComponent("runtime/bin/java"),
                             classpath:["engine.jar","gastronomica-0.9.0.jar"].map{resources.appendingPathComponent($0).path}.joined(separator:":"))
        s=try worker.send(SampleSetup().create)
        view.region=1
        view.cell=19
        trace=[Reading(s)]
        let pulse=Timer(timeInterval:1/40.0,repeats:true) { [weak self] _ in self?.poll() }
        timer=pulse
        RunLoop.main.add(pulse,forMode:.common)
    }
    // Separate solver and UI. Do not send wok commands to the pan/oven worker.
    func openWok(smoke:Bool=false) {
        guard hasWok else {return}
        if let wok,wok.isRunning {
            NSRunningApplication(processIdentifier:wok.processIdentifier)?.activate(options:[])
            return
        }
        let research=Process()
        var environment=ProcessInfo.processInfo.environment
        for key in ["_JAVA_OPTIONS","JAVA_TOOL_OPTIONS","JDK_JAVA_OPTIONS","CLASSPATH"] {
            environment.removeValue(forKey:key)
        }
        research.environment=environment
        research.executableURL=resources.appendingPathComponent("runtime/bin/java")
        let jars=["wok.jar","gastronomica-0.9.0.jar"].map{resources.appendingPathComponent($0).path}
        research.arguments=["-Xmx256m","-Xdock:name=Gastronomica Lab · Wok",
                            "-cp",jars.joined(separator:":"),"org.gastronomica.WokLab"]
        if smoke { research.arguments?.append("--window-check") }
        research.terminationHandler={ [weak self] child in
            if smoke {
                DispatchQueue.main.async {
                    if child.terminationReason != .exit || child.terminationStatus != 0 {exit(1)}
                    NSApp.terminate(nil)
                }
                return
            }
            guard child.terminationStatus != 0,child.terminationReason == .exit else {return}
            DispatchQueue.main.async { [weak self] in self?.error="The live wok session closed unexpectedly." }
        }
        do {
            try research.run()
            wok=research
        } catch {
            if smoke { fputs("Could not launch the wok test window.\n",stderr);exit(1) }
            self.error=error.localizedDescription
        }
    }
    func openStudy(_ study:FilmStudy) {
        guard let url=Bundle.main.url(forResource:study.rawValue,withExtension:"html",subdirectory:"studies"),
              NSWorkspace.shared.open(url) else {
            error="Could not open this study. Open studies/\(study.rawValue).html in the application resources with a web browser."
            return
        }
    }
    func close() {
        if let wok,wok.isRunning { wok.terminate() }
        timer?.invalidate()
        audio.stop()
        // Never wait on a long replay from the main thread. Process exit also closes the pipes.
        lane.async { [worker] in worker.shutdown() }
    }
    func note(_ text:String) {
        feedback+=1
        let n=feedback
        status=text
        DispatchQueue.main.asyncAfter(deadline:.now()+3) { [weak self] in
            if self?.feedback==n { self?.status=nil }
        }
    }
    private func poll() {
        let ticks=clock.poll(ProcessInfo.processInfo.systemUptime,ready:pending==0)
        if ticks>0 { send("step \(ticks)") }
    }
    func toggle() {
        guard !busy else {return}
        if playing { pause();return }
        playing=true
        clock.play(ProcessInfo.processInfo.systemUptime)
        if !gallery {
            do {try audio.start()} catch {note("Sound unavailable · "+error.localizedDescription)}
        }
        sound()
    }
    func pause() { playing=false;clock.pause();sound() }
    func step() { if clock.single()==1 {send("step 1")} }
    func contactView() {
        view.cut=false
        view.contact.toggle()
        view.orbit=view.contact ? .overhead:Orbit()
    }
    var homeView:Orbit { s.oven == nil ? Orbit() : (s.empty ? .oven : (view.cut ? .crumb:.loaf)) }
    func section() {
        guard !s.empty else {return}
        view.contact=false
        view.cut.toggle()
        view.orbit=s.oven == nil ? (view.cut ? .section:Orbit()):homeView
    }
    func relocate() {
        guard !s.empty else {return}
        send(s.onPan ? "rest":"pan")
    }
    func select(_ sample:String) { config=SampleSetup(sample);fresh() }
    func reset() {config=SampleSetup(s);fresh()}
    func fresh() {
        pause()
        send(config.create)
    }
    private var queuedHeat:DispatchWorkItem?
    private func flushHeat() {
        if queuedHeat != nil {adjust()}
    }
    func requestHeat() {
        queuedHeat?.cancel()
        guard config.boundary != SampleSetup(s).boundary else {return}
        let item=DispatchWorkItem { [weak self] in self?.adjust() }
        queuedHeat=item
        DispatchQueue.main.asyncAfter(deadline:.now()+0.075,execute:item)
    }
    func adjust() {
        queuedHeat?.cancel()
        queuedHeat=nil
        let command=config.boundary
        if command != SampleSetup(s).boundary {send(command)}
    }
    private func sound() {
        let p=s.footprintContact
        var sound=FryingState(surfaceC:p.temperature,moisture:p.moisture,evaporationGPS:s.evaporationGPS,
                   dripGPS:s.dripGPS,moltenFatG:s.liquidFatG,speed:speed,volume:volume,
                   onPan:s.onPan && !s.empty,running:playing,seed:s.seed)
        sound.mediumGPS=(s.medium?.vaporKgPerS ?? 0)*1000 + (s.strip?.pool?.vaporGPS ?? 0)
        sound.mediumFoam=s.medium?.foam ?? 0
        sound.filmG=(s.medium?.filmFatKg ?? 0)*1000 + (s.strip?.pool?.lipidG ?? 0)
        if s.oven != nil { sound.ovenC=s.onPan ? s.panC : s.ambientC; sound.ovenVaporGPS=s.evaporationGPS }
        audio.update(sound)
    }
    private func accept(_ state:LabSnapshot,reset:Bool,history:[Reading]=[]) {
        let reset=reset || state.sample != s.sample
        if reset {
            trace=history.filter{$0.face.count==state.regions.count}
            config=SampleSetup(state)
            view.region=state.sample=="egg" ? 1:0
            view.cell=((state.regions.first?.cells.count ?? 1)-1)/2
            view.highlight=false
            view.contact=false
            view.station = -1
            view.contactMap=false
            view.cut=false
            status=nil
            view.phase=0
            view.field = .appearance
            view.orbit=state.oven != nil ? (state.empty ? .oven:.loaf):Orbit()
            editing=false; inspect=false
        }
        if !reset && view.orbit.station && state.onPan != s.onPan {
            view.orbit.offset.x=state.onPan ? 118:-233
        }
        if let last=trace.last,last.time==state.seconds && last.turned==state.turned {trace.removeLast()}
        trace.append(Reading(state))
        if trace.count>600 { trace.removeFirst(trace.count-600) }
        s=state
        sound()
    }
    func send(_ text:String) {
        guard !busy else {return}
        let reset=["new ","empty ","oven "].contains{ text.hasPrefix($0) }
        if reset { queuedHeat?.cancel();queuedHeat=nil }
        else if !text.hasPrefix("heat ") && !text.hasPrefix("climate ") {flushHeat()}
        if reset { busy=true }
        pending+=1
        lane.async {
            let result=Result{try self.worker.send(text)}
            DispatchQueue.main.async {
                self.pending-=1
                if reset {self.busy=false}
                switch result {
                case .success(let state): self.accept(state,reset:reset)
                case .failure(let e):
                    self.pause()
                    if !text.hasPrefix("bake ") { self.config=SampleSetup(self.s) }
                    self.error=e.localizedDescription
                }
            }
        }
    }

    func document(_ job:DocumentJob) {
        guard !busy else {return}
        flushHeat()
        pause()
        let path:URL
        if job.loading {
            let panel=NSOpenPanel()
            panel.prompt=job.rawValue
            panel.allowedContentTypes=[.json]
            guard panel.runModal() == .OK,let url=panel.url else {return}
            path=url
        } else {
            let panel=NSSavePanel()
            let csv=job == .profile || job == .trace
            panel.nameFieldStringValue="\(s.sample)-\(Int(s.seconds))s-\(job.rawValue)."+(csv ? "csv":"json")
            panel.allowedContentTypes=csv ? [.commaSeparatedText]:[.json]
            guard panel.runModal() == .OK,let url=panel.url else {return}
            path=url
        }
        process(job,path:path)
    }
    func process(_ job:DocumentJob,path:URL) {
        busy=true
        status=job.rawValue+"…"
        lane.async {
            do {
                var points=[Reading]()
                var state:LabSnapshot?
                let bridge=self.worker
                switch job {
                case .resume,.verify:
                    let h=try FileHandle(forReadingFrom:path)
                    defer { try? h.close() }
                    guard let data=try h.read(upToCount:8*1024*1024+1) else {throw LabError("Empty experiment.")}
                    if job == .resume {state=try bridge.restore(data)}
                    else {state=try bridge.replay(data) {points.append(Reading($0))}}
                case .json: try bridge.snapshotJSON().write(to:path,options:.atomic)
                case .profile: try bridge.profileCSV().write(to:path,options:.atomic)
                case .trace: try bridge.historyCSV().write(to:path,options:.atomic)
                case .save: try bridge.archive().write(to:path,options:.atomic)
                }
                let result=state,history=points
                DispatchQueue.main.async {
                    if let result {self.accept(result,reset:true,history:history)}
                    self.busy=false
                    self.note(job == .verify ? "Replay verified · checkpoints match":path.lastPathComponent)
                }
            } catch {
                DispatchQueue.main.async { self.status=nil;self.busy=false;self.error=error.localizedDescription }
            }
        }
    }
    var settled:Bool {pending==0 && !busy}
}
