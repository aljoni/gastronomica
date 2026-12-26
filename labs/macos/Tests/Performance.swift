import Foundation
import MetalKit

private let renderWarmup = 20
private let renderCount = 120
private let tickStride = 5
private let flights = 3

private func clockNs() -> UInt64 { DispatchTime.now().uptimeNanoseconds }
private func elapsedMs(_ start: UInt64) -> Double { Double(clockNs() - start) / 1e6 }

private struct Timing: Encodable {
    let chronologicalMs: [Double]
    let medianMs, p95Ms: Double
    init(_ values: [Double]) throws {
        guard !values.isEmpty && values.allSatisfy({ $0 > 0 && $0.isFinite }) else {
            throw LabError("Missing or invalid Metal or host timing.")
        }
        let sorted = values.sorted()
        chronologicalMs = values
        medianMs = (sorted[(sorted.count - 1) / 2] + sorted[sorted.count / 2]) / 2
        p95Ms = sorted[Int(ceil(0.95 * Double(sorted.count))) - 1]
    }
}

private struct Exchange: Encodable {
    let sample: String
    let cellsPerColumn, regions: Int
    let step: Timing
}

private struct FrameRun: Encodable {
    let name, initial: String
    let width, height, samples: Int
    let firstSecond, lastSecond, wallMs: Double
    let gpu, hostEncode: Timing
    let allocatedMetalMiB: Double
    // Preserve the calculated rate in the JSON as well as its inputs.
    let throughputFPS: Double
}

private struct Results: Encodable {
    let format = "gastronomica-lab-performance/1"
    let device, os, shaderSHA256, coreSHA256, java, swift, runtime: String
    let memoryGiB = Double(ProcessInfo.processInfo.physicalMemory) / 1073741824
    let logicalCPUs = ProcessInfo.processInfo.processorCount
    let warmupFrames = renderWarmup, measuredFrames = renderCount
    let maximumPending = flights, framesPerLiveTick = tickStride
    let frames: [FrameRun]
    let exchanges: [Exchange]

    func markdown() -> String {
        func show(_ n: Double, _ digits: Int = 2) -> String {
            String(format: "%.*f", locale: Locale(identifier: "en_US_POSIX"), digits, n)
        }
        var rows = [
            "Measured on \(device), \(show(memoryGiB, 0)) GiB unified memory, \(logicalCPUs) logical CPUs.",
            "macOS \(os). \(swift). \(java), \(runtime).",
            "",
            "Shader SHA-256 `\(shaderSHA256)`.",
            "Core SHA-256 `\(coreSHA256)`.",
            "",
            "| Scene | Pixels | Samples | Food time (s) | GPU median (ms) | GPU p95 (ms) | Encode median (ms) | Throughput (frames/s) | Metal MiB |",
            "|---|---|---:|---:|---:|---:|---:|---:|---:|"
        ]
        for f in frames {
            let ticks = f.firstSecond == f.lastSecond ? "Paused" :
                "\(Int(f.firstSecond))–\(Int(f.lastSecond))"
            rows.append("| \(f.name) | \(f.width) × \(f.height) | \(f.samples) | \(ticks) | \(show(f.gpu.medianMs)) | \(show(f.gpu.p95Ms)) | \(show(f.hostEncode.medianMs, 3)) | \(show(f.throughputFPS, 1)) | \(show(f.allocatedMetalMiB, 1)) |")
        }
        rows += ["", "### Synchronous tick turnaround", "",
                 "| Food | Cells/column | Columns | Median (ms) | p95 (ms) |",
                 "|---|---:|---:|---:|---:|"]
        for e in exchanges {
            rows.append("| \(e.sample) | \(e.cellsPerColumn) | \(e.regions) | \(show(e.step.medianMs, 3)) | \(show(e.step.p95Ms, 3)) |")
        }
        return rows.joined(separator: "\n")
    }
}

private final class Durations {
    // Metal completion handlers can run concurrently. Store results by frame number.
    private let lock = NSLock()
    private var values: [Double]
    init(_ count: Int) { values = [Double](repeating: 0, count: count) }
    func record(_ ms: Double, at index: Int) {
        lock.lock()
        values[index] = ms
        lock.unlock()
    }
    func read() -> [Double] {
        lock.lock()
        defer { lock.unlock() }
        return values
    }
}

private struct Trial {
    let name, initial: String
    let beforeTurn: Int
    let afterTurn: Int?
    var wide: Bool = false
    var thermalSection: Bool = false
    var butter: Bool = false

    func prepare(_ b: LabBridge) throws -> Presentation {
        func advance(_ seconds: Int) throws {
            var n = seconds
            while n > 0 {
                let chunk = min(n, 60)
                try b.send("step \(chunk)")
                n -= chunk
            }
        }
        try b.send(initial)
        try advance(beforeTurn)
        if butter {try b.send("butter 15 4")}
        if let seconds = afterTurn {
            try b.send("turn")
            try advance(seconds)
        }
        var view = Presentation()
        if wide { view.orbit = .wide }
        if thermalSection {
            view.cut = true
            view.orbit = .section
            view.field = .temperature
        }
        return view
    }
}

private let trials = [
    Trial(name: "Station", initial: "new egg 1845 15 12 40 184 22 250 moving", beforeTurn: 0, afterTurn: nil, wide: true),
    Trial(name: "Egg", initial: "new egg 1845 15 12 40 184 22 250 moving", beforeTurn: 42, afterTurn: nil),
    Trial(name: "Bacon", initial: "new bacon 19383 4 8 40 204 22 310 moving", beforeTurn: 160, afterTurn: 4),
    Trial(name: "Steak", initial: "new steak 38452 28 8 40 232 22 410 moving", beforeTurn: 260, afterTurn: 36),
    Trial(name: "Butter", initial: "new steak 38452 28 8 40 232 22 410 moving", beforeTurn: 60, afterTurn: nil, butter: true),
    Trial(name: "Rim section", initial: "new steak 38452 28 8 40 232 22 410 rim", beforeTurn: 260, afterTurn: 36, thermalSection: true),
    Trial(name: "Thermal section", initial: "new steak 38452 28 8 40 232 22 410 moving", beforeTurn: 260, afterTurn: 36, thermalSection: true)
]

private func frameRun(_ trial: Trial, width: Int, quality: Int, renderer: KitchenRenderer,
                      bridge: LabBridge) throws -> FrameRun {
    let height = width * 3 / 4
    var view = try trial.prepare(bridge)
    view.quality = quality
    let targets = (0..<flights).map { _ in renderer.target(width, height) }
    var pending = [MTLCommandBuffer?](repeating: nil, count: flights)
    func retire(_ index: Int) throws {
        if let cmd = pending[index] {
            cmd.waitUntilCompleted()
            if let e = cmd.error { throw e }
            guard cmd.status == .completed else { throw LabError("Incomplete Metal command.") }
            pending[index] = nil
        }
    }
    func batch(_ count: Int, offset: Int) throws -> FrameRun {
        let durations = Durations(count)
        var encoding = [Double](repeating: 0, count: count)
        let first = bridge.latest!.seconds
        let start = clockNs()
        for frame in 0..<count {
            try autoreleasepool {
                let slot = frame % flights
                try retire(slot)
                // Timed live work includes real packet replacement with the running worker.
                if !trial.wide {
                    if frame % tickStride == 0 { try bridge.send("step 1") }
                    view.phase = Float(frame + offset) / 60
                }
                let reading = bridge.latest!
                let t = clockNs()
                pending[slot] = try renderer.encode(targets[slot], reading, view, callback: {
                    durations.record($0, at: frame)
                })
                encoding[frame] = elapsedMs(t)
            }
        }
        for slot in 0..<flights { try retire(slot) }
        let wall = elapsedMs(start)
        let last = bridge.latest!.seconds
        guard last - first == Double(trial.wide ? 0 : count / tickStride) else {
            throw LabError("Live tick count changed during measurement.")
        }
        return try FrameRun(name: trial.name, initial: trial.initial, width: width, height: height,
                            samples: KitchenRenderer.samples[quality], firstSecond: first, lastSecond: last,
                            wallMs: wall, gpu: Timing(durations.read()), hostEncode: Timing(encoding),
                            allocatedMetalMiB: Double(renderer.device.currentAllocatedSize) / 1048576,
                            throughputFPS: Double(count) * 1000 / wall)
    }
    _ = try batch(renderWarmup, offset: 0)
    return try batch(renderCount, offset: renderWarmup)
}

private func exchanges(_ worker: LabBridge) throws -> [Exchange] {
    var results = [Exchange]()
    for (food, thickness, mode) in [("steak",28,"fixed"),("steak",28,"moving"),("steak",28,"rim"),("bacon",4,"moving"),("egg",15,"fixed"),("egg",15,"moving")] {
        for cells in [16, 40, 96] {
            var readings = [Double]()
            for round in 0...3 {
                try worker.send("new \(food) 72 \(thickness) 8 \(cells) 185 22 250 \(mode)")
                for _ in 0..<60 {
                    let start = clockNs()
                    try worker.send("step 1")
                    let ms = elapsedMs(start)
                    if round > 0 { readings.append(ms) }
                }
                guard worker.latest?.seconds == 60 else { throw LabError("Incomplete tick run.") }
            }
            results.append(try Exchange(sample: food+" "+mode, cellsPerColumn: cells,
                                        regions: worker.latest!.regions.count, step: Timing(readings)))
        }
    }
    return results
}

@main
enum Performance {
    static func main() {
        do { try run() }
        catch {
            FileHandle.standardError.write(Data("Measurement failed. \(error.localizedDescription)\n".utf8))
            exit(1)
        }
    }

    private static func run() throws {
        let args = CommandLine.arguments
        guard args.count == 8 else { throw LabError("Use tools/measure.sh to pass the build details.") }
        guard let device = MTLCreateSystemDefaultDevice() else { throw LabError("Metal device unavailable.") }
        let root = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
        let bridge = try LabBridge(java: URL(fileURLWithPath: args[1]), classpath: args[2])
        defer { bridge.shutdown() }
        print("Measuring worker turnaround…")
        let times = try exchanges(bridge)
        let renderer = try KitchenRenderer(device, root.appendingPathComponent("Shaders/Kitchen.metal"))
        var frames = [FrameRun]()
        for (quality, width) in [1120, 1664, 2400].enumerated() {
            for trial in trials {
                let run = try autoreleasepool {
                    try frameRun(trial, width: width, quality: quality, renderer: renderer, bridge: bridge)
                }
                frames.append(run)
                print("\(trial.name) \(width) px  \(Int(run.throughputFPS.rounded())) frames/s")
            }
        }
        let results = Results(device: device.name, os: ProcessInfo.processInfo.operatingSystemVersionString,
                              shaderSHA256: args[3], coreSHA256: args[4], java: args[5], swift: args[6],
                              runtime: args[7], frames: frames, exchanges: times)
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys, .withoutEscapingSlashes]
        try encoder.encode(results).write(to: root.appendingPathComponent("build/performance.json"), options: .atomic)
        try (results.markdown() + "\n").write(to: root.appendingPathComponent("build/performance.md"),
                                               atomically: true, encoding: .utf8)
    }
}
