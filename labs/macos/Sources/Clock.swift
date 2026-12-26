import Foundation

/// The scheduler spends wall time only on whole, one-second scientific ticks.
/// No frame callbacks participate. Discard long stalls (sleep, debugger).
struct TickClock {
    private(set) var running=false
    private var previous:Double=0
    private var budget:Double=0
    var speed=4.0

    mutating func play(_ time:Double) { previous=time; running=true }
    mutating func pause() { running=false; budget=0 }
    func single() -> Int { running ? 0:1 }
    mutating func poll(_ time:Double,ready:Bool) -> Int {
        guard running else {return 0}
        let elapsed=max(0,time-previous)
        previous=time
        budget=min(8,budget+speed*min(0.25,elapsed))
        guard ready else {return 0}
        let ticks=min(4,Int(budget+1e-9))
        budget=max(0,budget-Double(ticks))
        return ticks
    }
}

struct SampleSetup {
    var food="egg"
    var moving=true, rim=false
    var mechanics="none"
    var seed:UInt32=1845
    var depth=15.0, initial=12.0, cells=40.0
    var pan=184.0, air=22.0, h=250.0
    init(_ sample:String="egg") {
        food=sample
        if sample=="bacon" { seed=19383; depth=4; initial=8; pan=170; h=310; mechanics="coupled" }
        if sample=="steak" { seed=38452; depth=28; initial=8; pan=232; h=410 }
    }
    init(_ s:LabSnapshot) {
        moving=s.moving; rim=s.rim; mechanics=s.strip?.mode ?? "none"
        food=s.sample; seed=s.seed; depth=s.thicknessMm; initial=s.initialC
        cells=Double(s.regions[0].cells.count); pan=s.panC; air=s.ambientC; h=s.h
    }
    var create:String { "new \(food) \(seed) \(depth) \(initial) \(Int(cells)) \(pan) \(air) \(h) \(mode)" }
    var mode:String {
        if !moving {return "fixed"}
        if mechanics != "none" && food != "egg" {return mechanics}
        return rim && food=="steak" ? "rim":"moving"
    }
    var boundary:String { "heat \(pan) \(air) \(h)" }
}

struct Reading {
    let time:Double
    let turned:Bool
    let face:[[Double]]
    init(_ s:LabSnapshot) {
        time=s.seconds; turned=s.turned
        face=s.regions.map { r in
            let a=r.cells, n=a.count
            let mid=r.midC
            return [a[s.turned ? n-1:0].temperatureC,mid,a[s.turned ? 0:n-1].temperatureC]
        }
    }
}
