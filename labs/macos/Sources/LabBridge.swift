import Foundation
import Darwin

/// A detached cell in the solver's permanent low-to-high material coordinate.
struct LabCell: Codable, Equatable, Sendable {
    let temperatureC, peakC, moisture, associatedG, mobileG, excessG, activity, pressurePa: Double
    let denatured, coagulated, browning, degradation, liquidFatG, massG, waterG: Double
    let proteinG, fatG, porosity: Double
    let centerMm, conductivityWPerMK, densityKgM3: Double
    let gel, mobility, stiffness, crust, decomposition, maillardG, caramelG: Double
    /// Mesh volume and independent bulk volume estimate have different meanings.
    let setFraction, gelatinised, bubbleG: Double?
    let volumeMm3, bulkVolumeMm3, aeration: Double?
}

struct LabRegion: Codable, Equatable, Sendable {
    let name: String
    let depthMm, initialDepthMm, initialFaceMm2, surfaceAC, surfaceBC, midC: Double
    let linkJ, localVaporGPS, localDripGPS: Double
    let completeDose: Bool
    let cells: [LabCell]
    let faceMm2: Double?
}

/// SI units, except temperature in °C. Separate from the steak totals.
struct PanMedium: Codable, Equatable, Sendable {
    let seconds,massKg,initialKg,initialTemperatureC,solidFatKg,liquidFatKg,fatKg,waterKg,solidsKg: Double
    let temperatureC,enthalpyJ,initialJ,areaM2,vaporKgPerS,evaporatedKg,vaporJ,panJ,airJ,toFoodJ:Double
    let dripKg,dripJ,browning,degradation,foam,residualKg,residualJ:Double
    let proteinKg,lactoseKg,maillardKg,filmLiquidFatKg,boilingKgPerS:Double
    let blockVolumeM3,filmVolumeM3,filmAreaM2,filmFatKg,coverage:Double
}

struct OvenView: Codable, Equatable, Sendable {
    let convection, vaporPa, hydration, proofSeconds, grams, ventedG: Double
}

/// Frozen reading after a successful processing action. Time is simulated seconds.
/// This type contains neither rendering state nor references to live solver objects.
struct LabSnapshot: Codable, Equatable, Sendable {
    let sample: String
    let seed: UInt32
    let thicknessMm, initialC, panC, ambientC, h, seconds: Double
    let onPan, turned, moving, rim: Bool
    let medium: PanMedium?
    let oven: OvenView?
    let vessel: PoolView?
    let foodSeconds: Double?
    let preset: String?
    let gridCells: Int?
    var empty: Bool { regions.isEmpty }
    let strip:StripView?
    var allRegions:[LabRegion] { strip?.stations.flatMap(\.regions) ?? regions }
    var currentDepthMm:Double {allRegions.map(\.depthMm).max() ?? thicknessMm}
    var volumeMl:Double {allRegions.reduce(0){$0+($1.faceMm2 ?? 0)*$1.depthMm/1000}}
    var initialMl:Double {allRegions.reduce(0){$0+$1.initialFaceMm2*$1.initialDepthMm/1000}}
    let regions: [LabRegion]
    let initialG, massG, evaporatedG, condensedG, dripG, evaporationGPS, dripGPS: Double
    let edgeJ, heatJ, vaporJ, dripJ, storedJ, residualJ, residualG, liquidFatG: Double
    let initialJ, conversionJ, gasJ: Double
}

private enum LabFailure: LocalizedError {
    case state(String)
    case rejected(String)
    case wire(String)

    var errorDescription: String? {
        switch self {
        case .state(let text), .rejected(let text): return text
        case .wire(let text): return "Simulation process — " + text
        }
    }
}

private struct LabAction: Codable {
    let tick: Int
    let command: String
}

/// Command syntax is validated before sending *any* bytes, including imported files.
/// Numerical bounds and state transitions belong to LabEngine.
private struct LabRequest {
    let text: String
    let ticks: Int
    let fresh: Bool

    init(_ text: String) throws {
        let invalid = LabFailure.state("Unrecognised experiment action.")
        guard text.utf8.count <= 256, text.utf8.allSatisfy({ (32...126).contains($0) }) else { throw invalid }
        let parts = text.split(separator: " ")
        guard let operation = parts.first else { throw invalid }
        func numbers(_ args: ArraySlice<Substring>) -> Bool {
            args.allSatisfy { Double($0)?.isFinite == true }
        }
        var interval = 0
        switch operation {
        case "oven", "climate":
            guard parts.count == 6, numbers(parts[1...]) else { throw invalid }
        case "bake":
            guard parts.count == 8, UInt32(parts[1]) != nil, Int(parts[4]) != nil, numbers(parts[2...]) else { throw invalid }
        case "insert","empty":
            guard parts.count == (operation == "empty" ? 9:6), ["egg","bacon","steak"].contains(String(parts[1])),
                UInt32(parts[2]) != nil, Int(parts[5]) != nil, numbers(parts[3...]) else { throw invalid }
        case "new":
            guard (parts.count == 9 || (parts.count == 10 && ["moving","fixed","rim","oneway","dry","coupled","finite"].contains(String(parts[9])))), ["egg", "bacon", "steak"].contains(String(parts[1])),
                  UInt32(parts[2]) != nil, Int(parts[5]) != nil, numbers(parts[3...8]) else { throw invalid }
        case "butter":
            guard parts.count == 3, numbers(parts[1...]) else { throw invalid }
        case "step":
            guard parts.count == 2, let n = Int(parts[1]), (1...60).contains(n) else { throw invalid }
            interval = n
        case "heat":
            guard parts.count == 4, numbers(parts[1...]) else { throw invalid }
        case "turn", "rest", "pan":
            guard parts.count == 1 else { throw invalid }
        default: throw invalid
        }
        self.text = text
        self.ticks = interval
        self.fresh = ["new","empty","oven"].contains(String(operation))
    }
}

private struct LabRecording: Codable {
    static let schema = "gastronomica-lab/4"
    static let engine = "gastronomica/0.10.0"
    var legacy:Bool {format=="gastronomica-lab/1" && solver=="gastronomica/0.4.0"}
    static let maxTicks = 20_000
    static let maxActions = 10_000
    static let maxBytes = 8 * 1024 * 1024

    let format, solver: String
    let tickSeconds, startTick: Int
    let startCheckpoint: String?
    let actions: [LabAction]
    let endTick: Int
    let checkpoint: String

    static func read(_ data: Data) throws -> LabRecording {
        let invalid = LabFailure.state("Invalid experiment format, version or tick sequence.")
        guard data.count <= maxBytes, let doc = try? JSONDecoder().decode(Self.self, from: data),
              ((doc.format == schema && ([engine, "gastronomica/0.9.0", "gastronomica/0.8.0", "gastronomica/0.7.0"].contains(doc.solver))) || (doc.format=="gastronomica-lab/3" && doc.solver=="gastronomica/0.6.0") || (doc.format=="gastronomica-lab/2" && doc.solver=="gastronomica/0.5.0") || doc.legacy), doc.tickSeconds == 1,
              (0...1_000_000_000_000).contains(doc.startTick),
              !doc.actions.isEmpty, doc.actions.count <= maxActions else { throw invalid }
        if let base = doc.startCheckpoint {
            try validateCheckpoint(base)
        } else if doc.startTick != 0 { throw invalid }
        var clock = doc.startTick
        for (i, action) in doc.actions.enumerated() {
            let request = try LabRequest(action.command)
            guard action.tick == clock, request.fresh == (i == 0 && doc.startCheckpoint == nil)
                else { throw invalid }
            clock += request.ticks
        }
        guard clock == doc.endTick, clock - doc.startTick <= maxTicks else { throw invalid }
        try validateCheckpoint(doc.checkpoint)
        return doc
    }

    static func validateCheckpoint(_ text: String) throws {
        guard (4...3_500_000).contains(text.utf8.count), Data(base64Encoded: text) != nil else {
            throw LabFailure.state("Malformed experiment checkpoint.")
        }
    }
}

/// One request in flight on the caller's serial queue. The child reads only its two
/// private pipes. Poll bounds both directions, including long checkpoint uploads.
private final class LabWorker {
    private struct Rejection: Decodable { let error: String }
    private struct Saved: Decodable { let checkpoint: String }

    private let process = Process()
    private let input = Pipe(), output = Pipe()
    private let decoder = JSONDecoder()
    private var chunk = [UInt8](repeating: 0, count: 65536)
    private var open = false

    init(java: URL, classpath: String) throws {
        // Avoid implicit VM flags or agents from a developer's shell.
        var environment = ProcessInfo.processInfo.environment
        for key in ["_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"] {
            environment.removeValue(forKey: key)
        }
        process.environment = environment
        process.executableURL = java
        process.arguments = ["-Xms16m", "-Xmx256m", "-cp", classpath, "LabEngine"]
        process.standardInput = input
        process.standardOutput = output
        // Never interleave JVM warnings with the protocol stream.
        process.standardError = FileHandle.standardError
        try process.run()
        open = true
        let tx = input.fileHandleForWriting.fileDescriptor
        let rx = output.fileHandleForReading.fileDescriptor
        guard fcntl(tx, F_SETNOSIGPIPE, 1) != -1, fcntl(tx, F_SETFL, O_NONBLOCK) != -1,
              fcntl(rx, F_SETFL, O_NONBLOCK) != -1 else {
            stop(force: true)
            throw LabFailure.wire("could not configure local pipes.")
        }
    }

    deinit { stop() }

    func stop(force: Bool = false) {
        guard open else { return }
        open = false
        if !force && process.isRunning {
            _ = "quit\n".withCString { Darwin.write(input.fileHandleForWriting.fileDescriptor, $0, 5) }
        }
        try? input.fileHandleForWriting.close()
        try? output.fileHandleForReading.close()
        if force && process.isRunning { process.terminate() }
    }

    private func wait(_ fd: Int32, for mask: Int16, until end: UInt64) throws {
        var fdInfo = pollfd(fd: fd, events: mask, revents: 0)
        while true {
            let now = DispatchTime.now().uptimeNanoseconds
            if now >= end { throw LabFailure.wire("response timed out.") }
            let ready = poll(&fdInfo, 1, Int32((end - now) / 1_000_000 + 1))
            if ready == 0 || (ready < 0 && errno == EINTR) { continue }
            guard ready > 0, fdInfo.revents & mask != 0 else {
                throw LabFailure.wire("pipe closed. Check the bundled Java runtime and application files.")
            }
            return
        }
    }

    private func transact(_ line: String) throws -> Data {
        guard open, process.isRunning else { throw LabFailure.wire("worker is not running.") }
        let deadline = DispatchTime.now().uptimeNanoseconds + 12_000_000_000
        let tx = input.fileHandleForWriting.fileDescriptor
        let rx = output.fileHandleForReading.fileDescriptor
        let request = Data((line + "\n").utf8)
        try request.withUnsafeBytes { bytes in
            var offset = 0
            while offset < bytes.count {
                try wait(tx, for: Int16(POLLOUT), until: deadline)
                let n = Darwin.write(tx, bytes.baseAddress!.advanced(by: offset), bytes.count - offset)
                if n < 0 && (errno == EAGAIN || errno == EINTR) { continue }
                guard n > 0 else { throw LabFailure.wire("could not write command.") }
                offset += n
            }
        }
        var result = Data()
        while result.count < 5_242_880 {
            try wait(rx, for: Int16(POLLIN), until: deadline)
            let n = chunk.withUnsafeMutableBytes { Darwin.read(rx, $0.baseAddress, $0.count) }
            if n < 0 && (errno == EAGAIN || errno == EINTR) { continue }
            guard n > 0 else { throw LabFailure.wire("unexpected end of response.") }
            let done = chunk[n - 1] == 10
            result.append(contentsOf: chunk[..<(done ? n - 1 : n)])
            if done { return result }
        }
        throw LabFailure.wire("response exceeded the transfer limit.")
    }

    private func request<T: Decodable>(_ line: String, _ type: T.Type) throws -> T {
        let data: Data
        do { data = try transact(line) }
        catch {
            stop(force: true)
            throw error
        }
        if let result = try? decoder.decode(type, from: data) { return result }
        if let rejection = try? decoder.decode(Rejection.self, from: data) {
            throw LabFailure.rejected(rejection.error)
        }
        stop(force: true)
        throw LabFailure.wire("unrecognised response. Check that the engine matches the application.")
    }

    func read(_ line: String, tick: Int) throws -> LabSnapshot {
        let s = try request(line, LabSnapshot.self)
        let expected = ["egg": 3, "bacon": 2, "steak": s.rim ? 2:1, "oven":0, "empty":0, "dough":1][s.sample]
        let n = s.regions.first?.cells.count ?? 0
        guard expected == s.regions.count, s.seconds == Double(tick), (s.empty ? s.massG == 0 : s.massG > 0 && (8...96).contains(n)),
              s.regions.allSatisfy({ $0.cells.count == n && $0.depthMm > 0 }) else {
            stop(force: true)
            throw LabFailure.wire("unexpected tick or spatial layout.")
        }
        if let strip=s.strip {
            let count=strip.stations.count
            guard (1...64).contains(count),strip.nodes.count==count+1,
                  strip.points.count==4*count+1, strip.stations.allSatisfy({
                    $0.regions.count==expected && $0.regions.allSatisfy{$0.cells.count==n} &&
                    $0.widthMm>0 && $0.thicknessMm>0 && (0...1).contains($0.contact)
                  }) else {
                stop(force:true)
                throw LabFailure.wire("invalid strip geometry.")
            }
        }
        return s
    }

    func save(legacy:Bool=false) throws -> String {
        let text = try request(legacy ? "save1":"save", Saved.self).checkpoint
        try LabRecording.validateCheckpoint(text)
        return text
    }
}

/// Retain summary fields, never full meshes, for the rolling CSV trace.
private struct LabPoint {
    private struct Region {
        let name: String
        let low, middle, high: Double
    }
    let tick: Double
    let command: String
    private let regions: [Region]
    let sample: String
    let seed: UInt32
    let panC, ambientC, h, massG, evaporatedG, condensedG, dripG, heatJ: Double
    let evaporationGPS, dripGPS, liquidFatG: Double
    let onPan, turned: Bool
    private let environment: String

    init(_ s: LabSnapshot, _ command: String) {
        self.command = command
        if s.oven != nil || s.vessel != nil {
            let values:[Double?] = [s.empty ? nil:s.foodSeconds,s.vessel?.panC,
                s.medium.map{$0.massKg*1000},s.oven?.convection,s.oven?.vaporPa]
            environment = "," + values.map{$0.map{String($0)} ?? ""}.joined(separator:",")
        } else { environment="" }
        tick = s.seconds
        sample = s.sample
        seed = s.seed
        onPan = s.onPan
        turned = s.turned
        panC = s.panC
        ambientC = s.ambientC
        h = s.h
        massG = s.massG
        evaporatedG = s.evaporatedG
        condensedG = s.condensedG
        dripG = s.dripG
        heatJ = s.heatJ
        evaporationGPS = s.evaporationGPS
        dripGPS = s.dripGPS
        liquidFatG = s.liquidFatG
        regions = s.regions.map { r in
            let cells = r.cells
            let middle = r.midC
            return Region(name: r.name, low: cells[0].temperatureC, middle: middle, high: cells.last!.temperatureC)
        }
    }

    static let header = "s,action,sample,seed,on_pan,turned,pan_C,ambient_C,contact_W_m2K,region,bottom_C,centre_C,top_C,total_mass_g,evaporated_g,condensed_g,drip_g,heat_J,evaporation_g_s,drip_g_s,liquid_fat_g\n"

    func export(to csv: inout String) {
        let prefix = "\(tick),\(command),\(sample),\(seed),\(onPan),\(turned),\(panC),\(ambientC),\(h),"
        let suffix = ",\(massG),\(evaporatedG),\(condensedG),\(dripG),\(heatJ),\(evaporationGPS),\(dripGPS),\(liquidFatG)\(environment)\n"
        if regions.isEmpty { csv += prefix + "empty,,," + suffix }
        for r in regions {
            csv += prefix + "\(r.name),\(turned ? r.high : r.low),\(r.middle),\(turned ? r.low : r.high)" + suffix
        }
    }
}

/// All calls belong on the same non-UI serial queue. Snapshots can then safely
/// be published to the main thread, Metal and the sound-control layer.
final class LabBridge {
    private let java: URL
    private let classpath: String
    private var worker: LabWorker
    private var startCheckpoint: String?
    private var actions: [LabAction] = []
    private var trace: [LabPoint] = []
    private var head = 0
    private static let traceCapacity = 4096
    private(set) var latest: LabSnapshot?
    private(set) var replayStartSeconds: Double = 0

    init(java: URL, classpath: String) throws {
        self.java = java
        self.classpath = classpath
        worker = try LabWorker(java: java, classpath: classpath)
    }

    func shutdown() { worker.stop() }

    private func current() throws -> LabSnapshot {
        guard let latest else { throw LabFailure.state("Create a sample first.") }
        return latest
    }

    private func record(_ snapshot: LabSnapshot, _ command: String) {
        latest = snapshot
        let point = LabPoint(snapshot, command)
        if trace.count < Self.traceCapacity {
            trace.append(point)
        } else {
            trace[head] = point
            head = (head + 1) % Self.traceCapacity
        }
    }

    /// An unsuccessful action never enters the log or advances the local clock.
    @discardableResult
    func send(_ command: String) throws -> LabSnapshot {
        let request = try LabRequest(command)
        let tick = request.fresh ? 0 : Int(try current().seconds)
        let next = tick + request.ticks
        let roll = !request.fresh && (actions.count >= LabRecording.maxActions ||
            next - Int(replayStartSeconds) > LabRecording.maxTicks)
        let base = roll ? try worker.save() : nil
        let result = try worker.read(command, tick: next)
        if request.fresh || roll {
            startCheckpoint = base
            replayStartSeconds = Double(tick)
            actions.removeAll(keepingCapacity: true)
            if request.fresh {
                trace.removeAll(keepingCapacity: true)
                head = 0
            }
        }
        actions.append(LabAction(tick: tick, command: command))
        record(result, command)
        return result
    }

    private func encoded<T: Encodable>(_ value: T) throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys, .withoutEscapingSlashes]
        return try encoder.encode(value)
    }

    /// A portable JSON document containing both the resume point and the replay programme.
    func archive() throws -> Data {
        let now = try current()
        let doc = LabRecording(format: LabRecording.schema, solver: LabRecording.engine,
                               tickSeconds: 1, startTick: Int(replayStartSeconds),
                               startCheckpoint: startCheckpoint, actions: actions,
                               endTick: Int(now.seconds), checkpoint: try worker.save())
        return try encoded(doc)
    }

    private func loadCheckpoint(_ data: String, at tick: Int) throws {
        let result = try worker.read("load " + data, tick: tick)
        startCheckpoint = data
        replayStartSeconds = Double(tick)
        record(result, "checkpoint")
    }

    private func adopt(_ replacement: LabBridge) throws -> LabSnapshot {
        let result = try replacement.current()
        worker.stop()
        worker = replacement.worker
        latest = result
        actions = replacement.actions
        startCheckpoint = replacement.startCheckpoint
        replayStartSeconds = replacement.replayStartSeconds
        trace = replacement.trace
        head = replacement.head
        return result
    }

    /// Restores the end checkpoint in isolation. Only replay verifies historical agreement.
    @discardableResult
    func restore(_ data: Data) throws -> LabSnapshot {
        let document = try LabRecording.read(data)
        if document.legacy {return try replay(data)} // Recover diagnostic history from retained actions.
        let replacement = try LabBridge(java: java, classpath: classpath)
        try replacement.loadCheckpoint(document.checkpoint, at: document.endTick)
        replacement.startCheckpoint = document.startCheckpoint
        replacement.replayStartSeconds = Double(document.startTick)
        replacement.actions = document.actions
        return try adopt(replacement)
    }

    /// Run the recorded inputs through a fresh JVM. Progress is provisional until
    /// the final checkpoint matches byte for byte. Do not re-enter the bridge.
    @discardableResult
    func replay(_ data: Data, progress: ((LabSnapshot) -> Void)? = nil) throws -> LabSnapshot {
        let doc = try LabRecording.read(data)
        let replacement = try LabBridge(java: java, classpath: classpath)
        if let base = doc.startCheckpoint {
            try replacement.loadCheckpoint(base, at: doc.startTick)
            progress?(try replacement.current())
        }
        let stride = max(1, (doc.actions.count + 599) / 600)
        for (i, event) in doc.actions.enumerated() {
            let s = try replacement.send(event.command)
            let adjacentTurn=event.command=="turn" || (i+1 < doc.actions.count && doc.actions[i+1].command=="turn")
            if i % stride == 0 || i == doc.actions.count - 1 || adjacentTurn { progress?(s) }
        }
        guard try replacement.worker.save(legacy:doc.legacy) == doc.checkpoint else {
            throw LabFailure.state("Replay disagrees with the saved checkpoint. The original experiment was retained.")
        }
        return try adopt(replacement)
    }

    func snapshotJSON() throws -> Data { try encoded(current()) }

    /// The region names in the wire format are constant worker-defined labels.
    func profileCSV() throws -> Data {
        let s = try current()
        var csv = "s,sample,seed,on_pan,turned,region,cell_low_to_high,depth_mm,from_low_mm,from_bottom_mm,temperature_C,peak_C,moisture_fraction,associated_g,mobile_g,excess_g,activity,pore_water_Pa,denatured_fraction,coagulated_fraction,browning_index,degradation_index,liquid_fat_g,mass_g,water_g,protein_g,fat_g,porosity,face_mm2,cell_volume_mm3,bulk_volume_mm3,aeration,moving_01,initial_depth_mm,initial_face_mm2,surface_A_C,surface_B_C,mid_C,conductivity_W_mK,density_kg_m3,gel,mobility,stiffness,crust,protein_exposure,maillard_g,caramel_g,column_vapor_g_s,column_drip_g_s,complete_dose_01,rim_01,column_link_J,total_edge_J\n"
        if s.strip != nil {
            csv.removeLast()
            csv += ",station,x_mm,arc_mm,gap_mm,lift_mm,strain,curvature_per_m,contact,wet,flux_W_m2,pool_water_g,pool_lipid_g,plate_C\n"
        }
        if s.oven != nil {
            csv.removeLast()
            csv += ",specimen_s,gelatinised,set_fraction,bubble_CO2_g,vented_CO2_g\n"
        }
        for (row,r) in s.allRegions.enumerated() {
            let prefix = "\(s.seconds),\(s.sample),\(s.seed),\(s.onPan),\(s.turned),\(r.name),"
            for (i, c) in r.cells.enumerated() {
                let depth = c.centerMm
                let values = [r.depthMm, depth, s.turned ? r.depthMm - depth : depth, c.temperatureC,
                              c.peakC, c.moisture, c.associatedG, c.mobileG, c.excessG, c.activity, c.pressurePa,
                              c.denatured, c.coagulated, c.browning, c.degradation, c.liquidFatG, c.massG,
                              c.waterG, c.proteinG, c.fatG, c.porosity]
                let geometry:[Double?] = [r.faceMm2, c.volumeMm3, c.bulkVolumeMm3, c.aeration,
                    s.moving ? 1:0,r.initialDepthMm,r.initialFaceMm2,r.surfaceAC,r.surfaceBC,r.midC,
                    c.conductivityWPerMK,c.densityKgM3,c.gel,c.mobility,c.stiffness,c.crust,c.decomposition,
                    c.maillardG,c.caramelG,r.localVaporGPS,r.localDripGPS,r.completeDose ? 1:0,s.rim ? 1:0,r.linkJ,s.edgeJ]
                csv += prefix + "\(i)," + values.map { String($0) }.joined(separator: ",") + ","
                csv += geometry.map { $0.map { String($0) } ?? "" }.joined(separator: ",")
                if let oven=s.oven {
                    let values=[s.foodSeconds,c.gelatinised,c.setFraction,c.bubbleG,oven.ventedG]
                    csv += "," + values.map{$0.map{String($0)} ?? ""}.joined(separator:",")
                }
                if let strip=s.strip {
                    let q=strip.stations[row/s.regions.count]
                    let values=[q.xMm,q.lengthMm,q.gapMm,q.liftMm,q.strain,q.curvaturePerM,q.contact,q.wet,q.fluxWm2]
                    csv += ",\(q.id)," + values.map{String($0)}.joined(separator:",")
                    if let p=strip.pool {csv += ",\(p.waterG),\(p.lipidG),\(p.panC)"}
                    else {csv += ",,,\(s.panC)"}
                }
                csv += "\n"
            }
        }
        return Data(csv.utf8)
    }

    func historyCSV() throws -> Data {
        let s = try current()
        var csv = LabPoint.header
        if s.vessel != nil || s.oven != nil {
            csv.removeLast()
            csv += ",specimen_s,actual_plate_C,medium_g,oven_air_W_m2K,oven_vapour_Pa\n"
        }
        for i in trace.indices { trace[(i + head) % trace.count].export(to: &csv) }
        return Data(csv.utf8)
    }
}
