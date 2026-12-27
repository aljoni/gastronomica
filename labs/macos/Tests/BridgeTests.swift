import Foundation

private struct Failure: LocalizedError {
    let errorDescription: String?
    init(_ message: String) { errorDescription = message }
}

private func require(_ condition: @autoclosure () throws -> Bool, _ reason: String) throws {
    guard try condition() else { throw Failure(reason) }
}

private func rejects<T>(_ body: () throws -> T) throws {
    do { _ = try body() }
    catch { return }
    throw Failure("Expected rejection")
}

private func modify(_ data: Data, _ edit: (inout [String: Any]) -> Void) throws -> Data {
    var doc = try JSONSerialization.jsonObject(with: data) as! [String: Any]
    edit(&doc)
    return try JSONSerialization.data(withJSONObject: doc)
}

private func rows(_ data: Data) -> [[Substring]] {
    String(decoding: data, as: UTF8.self).split(separator: "\n").map { $0.split(separator: ",", omittingEmptySubsequences: false) }
}

@main
struct BridgeTests {
    static func main() throws {
        guard CommandLine.arguments.count >= 3 else {
            throw Failure("Usage: BridgeTests /path/to/java /path/to/worker.jar:/path/to/gastronomica.jar [--bench]")
        }
        let executable = URL(fileURLWithPath: CommandLine.arguments[1])
        let bridge = try LabBridge(java: executable, classpath: CommandLine.arguments[2])
        defer { bridge.shutdown() }

        try rejects { try bridge.archive() }
        try rejects { try bridge.send("step 1") }
        // Exercise input and output larger than the pipe buffer. Worker stdout must contain no banners.
        let initial = try bridge.send("new egg 4294967295 15 8 96 185 22 250")
        try require(initial.seed == UInt32.max && initial.seconds == 0, "seed, tick conversion")
        try require(initial.regions.count == 3 && initial.regions.allSatisfy { $0.cells.count == 96 }, "mesh sizes")
        let heated = try bridge.send("step 10")
        try require(initial.regions[0].cells[0].temperatureC < heated.regions[0].cells[0].temperatureC,
                    "detached snapshot")
        let cells = heated.regions.flatMap(\.cells)
        let weight = cells.map(\.massG).reduce(0, +)
        try require(abs(weight - heated.massG) < 1e-9, "weighted columns")
        try require(cells.allSatisfy { abs($0.associatedG + $0.mobileG - $0.waterG) < 1e-10 }, "water partitions")
        let stored = heated.initialJ + heated.heatJ + heated.conversionJ - heated.vaporJ - heated.dripJ - heated.gasJ
        try require(abs(stored - heated.storedJ) < 1e-5 && abs(heated.residualJ) < 1e-5, "energy transfer")
        for r in heated.regions {
            guard let face = r.faceMm2 else { throw Failure("missing projected area") }
            let volume = r.cells.compactMap { $0.volumeMm3 }.reduce(0, +)
            try require(abs(volume - face * r.depthMm) < 1e-7, "spatial volume transfer")
            for c in r.cells {
                try require((c.bulkVolumeMm3 ?? 0) > 0 && (0...1).contains(c.aeration ?? -1),
                            "missing bulk volume or aeration")
            }
        }
        let earlier = try modify(bridge.snapshotJSON()) { doc in
            var regions = doc["regions"] as! [[String: Any]]
            regions[0].removeValue(forKey: "faceMm2")
            var cells = regions[0]["cells"] as! [[String: Any]]
            for key in ["aeration", "volumeMm3", "bulkVolumeMm3"] { cells[0].removeValue(forKey: key) }
            regions[0]["cells"] = cells
            doc["regions"] = regions
        }
        let old = try JSONDecoder().decode(LabSnapshot.self, from: earlier)
        let cell = old.regions[0].cells[0]
        try require(old.regions[0].faceMm2 == nil && cell.aeration == nil && cell.volumeMm3 == nil &&
                    cell.bulkVolumeMm3 == nil, "missing observations must remain unavailable")
        let egg = try bridge.archive()
        let header = try JSONSerialization.jsonObject(with: egg) as! [String: Any]
        try require(header["solver"] as? String == "gastronomica/0.10.0", "current solver label")
        for solver in ["gastronomica/0.7.0", "gastronomica/0.8.0", "gastronomica/0.9.0"] {
            let previous = try modify(egg) { $0["solver"] = solver }
            try require(try bridge.replay(previous) == heated, "format 4 compatibility with \(solver)")
        }
        try require(try bridge.restore(egg) == heated, "largest mesh resume")
        print("PASS large mesh, immutable snapshots and UInt32 seed")

        let commands = ["new steak 72 28 8 40 210 22 250", "step 60", "heat 195 24 350", "turn",
                        "step 50", "rest", "step 20", "pan", "step 1"]
        for command in commands { try bridge.send(command) }
        let reference = bridge.latest!
        let record = try bridge.archive()
        try require(reference.onPan && reference.turned && reference.seconds == 131, "action order")
        let beforeResume = try bridge.send("step 7")
        try require(try bridge.restore(record) == reference, "resume full profile")
        try require(try bridge.send("step 7") == beforeResume, "identical post-resume trajectory")
        print("PASS checkpoint resume and continued operation")

        var times: [Double] = []
        let replay = try bridge.replay(record) { times.append($0.seconds) }
        try require(times == [0, 60, 60, 60, 110, 110, 130, 130, 131], "exact action ticks")
        try require(replay == reference, "replay full profile")
        try require(try bridge.archive() == record, "byte-identical archive after replay")
        print("PASS exact clock audit, replay and serialized parity")

        let profile = rows(try bridge.profileCSV())
        let trace = rows(try bridge.historyCSV())
        try require(profile.count == 41 && profile.allSatisfy { $0.count == 53 }, "profile CSV shape")
        try require(trace.count == 10 && trace.allSatisfy { $0.count == 21 }, "trace CSV shape")
        try require(Double(profile[1][9])! > Double(profile[40][9])!, "turn reverses displayed coordinate")
        try require(Double(trace.last![10]) == reference.regions[0].cells.last!.temperatureC, "bottom after turn")
        try require(try JSONDecoder().decode(LabSnapshot.self, from: bridge.snapshotJSON()) == reference, "JSON round-trip")
        print("PASS full-cell CSV, bounded summary CSV and JSON")

        for command in ["turn\nquit", "load AAAA", "new apple 8 8 8 8 8 8 8", "save", "step 0", "step 61",
                        "step 1\r", "heat NaN 22 250", "heat 500 22 250", "new steak 1 18 5 999 125 24 5"] {
            try rejects { try bridge.send(command) }
        }
        try require(try bridge.archive() == record, "rejected action changed worker or log")
        print("PASS action validation, command framing and worker rejection")

        for broken in [Data(), try modify(record) { $0["format"] = "test" },
                       try modify(record) { $0["solver"] = "unknown" },
                       try modify(record) { $0["checkpoint"] = "AAAA" },
                       try modify(record) { $0["endTick"] = 120 },
                       try modify(record, { doc in
                           var events = doc["actions"] as! [[String: Any]]
                           events[2]["tick"] = 61
                           doc["actions"] = events
                       })] {
            try rejects { try bridge.restore(broken) }
        }
        let edited = try modify(record) { doc in
            var events = doc["actions"] as! [[String: Any]]
            events[2]["command"] = "heat 60 24 350"
            doc["actions"] = events
        }
        try rejects { try bridge.replay(edited) }
        try require(try bridge.archive() == record, "invalid archive mutated current run")
        print("PASS corrupt checkpoint, tick and experiment history rejection")

        let start = "new bacon 49 4 9 32 170 22 150"
        try bridge.send(start)
        let batched = try bridge.send("step 30")
        try bridge.send(start)
        for _ in 0..<30 { try bridge.send("step 1") }
        try require(bridge.latest == batched, "batching affected solver or rate estimates")
        print("PASS grouped and individual ticks agree")

        try bridge.send("new steak 1 28 22 8 22 22 0")
        for _ in 0..<4100 { try bridge.send("step 1") }
        let tail = rows(try bridge.historyCSV())
        try require(tail.count == 4097 && Double(tail[1][0]) == 5 && Double(tail.last![0]) == 4100, "history ring")
        for _ in 0..<266 { try bridge.send("step 60") }
        let longRun = try bridge.archive(), final = bridge.latest
        try require(bridge.replayStartSeconds == 20_000, "rolling base")
        try require(try bridge.replay(longRun) == final, "restart from rolling base")
        print("PASS bounded history and long-run replay")

        let oldRecord=try Data(contentsOf:URL(fileURLWithPath:"examples/turn-rest.json"))
        let historical=try bridge.restore(oldRecord)
        try require(!historical.moving && historical.seconds==488,"0.1 recording compatibility")
        for command in ["new egg 1845 9 12 96 260 22 250 moving","new steak 1845 28 8 40 232 22 410 rim"] {
            let start=try bridge.send(command)
            let end=try bridge.send("step 60")
            let document=try bridge.archive()
            try require(end.moving && end.volumeMl < start.volumeMl,"moving mesh")
            try require(try bridge.restore(document)==end,"version 2 restore")
            try require(try bridge.replay(document)==end,"version 2 replay")
        }
        try bridge.send("new steak 1 28 8 40 232 22 410 rim")
        try bridge.send("step 30")
        let block=try bridge.send("butter 15 4")
        try require(block.seconds==30 && block.medium?.temperatureC==4,"add block at current tick")
        try rejects { try bridge.send("butter 15 4") }
        let pool=try bridge.send("step 20")
        let wet=try bridge.archive()
        try require(pool.medium!.filmVolumeM3>0 && pool.medium!.toFoodJ != 0,"medium coupling")
        try require(try bridge.restore(wet)==pool,"resume with medium")
        try require(try bridge.replay(wet)==pool,"replay with medium")
        print("PASS butter at nonzero tick, wet restart and exact replay")
        print("PASS original 0.1 archive, moving and coupled experiment files")
        let baseline=try Data(contentsOf:URL(fileURLWithPath:"examples/bacon-legacy.json"))
        let oldBacon=try bridge.replay(baseline)
        try require(abs(oldBacon.massG-24.41538528)<1e-6,"0.2 historical checkpoint")
        for (name,n,mode) in [("bacon",96,"coupled"),("steak",40,"finite")] {
            try bridge.send("new \(name) 19383 \(name=="bacon" ? 4 : 28) 8 \(n) 170 22 310 \(mode)")
            if name=="steak" {try bridge.send("butter 15 4")}
            let prior=try bridge.send("step 60")
            let flip=try bridge.send("turn")
            try require(prior.massG==flip.massG && prior.strip?.stations.count==11,"strip state on turn")
            let current=try bridge.send("step 5")
            let frames=try bridge.archive()
            let profile=rows(try bridge.profileCSV())
            try require(profile.count==1+11*n*current.regions.count && profile.allSatisfy{$0.count==66},"strip profiles and units")
            try require(try bridge.restore(frames)==current,"strip checkpoint")
            try require(try bridge.replay(frames)==current,"strip replay")
        }
        print("PASS historical bacon, strip geometry, all stations, finite plate and wet checkpoints")
        let chamber=try bridge.send("oven 210 22 35 1200 12")
        try require(chamber.empty && chamber.oven != nil,"empty oven")
        let clock=try bridge.send("step 60")
        try require(try bridge.restore(bridge.archive())==clock, "empty restore")
        try rejects {try bridge.send("rest")}
        try rejects {try bridge.send("bake 2743 45 26 40 300 0.1 3600")}
        try rejects {try bridge.send("bake 2743 10 26 40 1500 0.65 3600")}
        let load=try bridge.send("bake 2743 45 26 40 300 0.65 3600")
        try require(load.seconds==60 && load.foodSeconds==0 && load.massG>299,"independent clocks")
        try rejects {try bridge.send("turn")}
        try rejects {try bridge.send("bake 2743 45 26 40 300 0.65 3600")}
        let warm=try bridge.send("step 60")
        let history=try bridge.archive()
        let grouped=try bridge.send("step 30")
        try require(try bridge.restore(history)==warm,"oven restore")
        for _ in 0..<30 {try bridge.send("step 1")}
        try require(bridge.latest==grouped && grouped.volumeMl>load.volumeMl,"dough batching and spring")
        try bridge.send("climate 230 21 28 1700 11")
        for _ in 0..<32 {try bridge.send("step 60")}
        let rack=try bridge.send("rest")
        let cool=try bridge.send("step 60")
        try require(cool.regions[0].cells.last!.temperatureC < rack.regions[0].cells.last!.temperatureC &&
                    cool.foodSeconds==2070 && cool.seconds==2130 && !cool.onPan,"rack heat transfer")
        try require(abs(cool.residualJ)<1e-5 && abs(cool.residualG)<1e-7,"baking balance")
        try require(rows(try bridge.profileCSV()).allSatisfy{$0.count==58},"dough profiles")
        try require(try bridge.replay(bridge.archive())==cool,"oven replay")
        try bridge.send("pan")
        try bridge.send("empty steak 38452 28 8 40 232 22 410")
        try rejects {try bridge.send("rest")}
        let hot=try bridge.send("step 60")
        try require(hot.empty && hot.vessel!.panC>22,"preheat finite plate")
        try bridge.send("butter 15 4")
        let film=try bridge.send("step 60")
        let loaded=try bridge.send("insert steak 38452 28 8 40")
        try require(loaded.medium?.massKg==film.medium?.massKg && loaded.medium?.enthalpyJ==film.medium?.enthalpyJ && loaded.medium!.coverage>0 && loaded.vessel==film.vessel && loaded.foodSeconds==0,"loaded hot pan")
        try bridge.send("step 30")
        try bridge.send("rest")
        let detached=try bridge.send("step 30")
        let timeline=rows(try bridge.historyCSV())
        try require(timeline.allSatisfy{$0.count==26} && timeline[1][21].isEmpty &&
                    Double(timeline[1][22])==22 && Double(timeline.last![21])==60,"separate timeline")
        try require(try bridge.replay(bridge.archive())==detached,"independent plate replay")
        print("PASS preheating, insertion, cooling, settings, spring, profiles and independent replay")
        if CommandLine.arguments.contains("--bench") {
            print("sample\tcellsPerColumn\tturnaroundMedianMs\tturnaroundP95Ms\treads")
            for (name, thickness) in [("steak", 28), ("bacon", 4), ("egg", 15)] {
                for n in [16, 40, 96] {
                    let create = "new \(name) 72 \(thickness) 8 \(n) 185 22 250"
                    var ms: [Double] = []
                    for round in 0...3 {
                        try bridge.send(create)
                        for _ in 0..<60 {
                            let t = DispatchTime.now().uptimeNanoseconds
                            try bridge.send("step 1")
                            let dt = DispatchTime.now().uptimeNanoseconds - t
                            if round > 0 { ms.append(Double(dt) / 1e6) }
                        }
                    }
                    ms.sort()
                    let median = (ms[89] + ms[90]) / 2
                    print("\(name)\t\(n)\t\(median)\t\(ms[170])\t\(ms.count)")
                }
            }
        }
        bridge.shutdown()
        try rejects { try bridge.send("step 1") }
        print("PASS stop and closed pipe rejection")
    }
}
