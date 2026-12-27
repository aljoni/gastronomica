// Offline stereo foley for the Gastronomica film. No music or simulation code.
// Compile against the pinned Lab sources. The renderer supplies footprintContact.
import Foundation

private let rate = 48_000
private let fps = 60
private let block = rate / fps
private let allowed = ["egg", "bacon", "steak", "dry", "bread", "silence"]
private typealias Pair = SIMD2<Float>

private struct Cue {
    let source: String
    let tick: Int
    let mix: Float
}

private func cues(_ file: String) throws -> [Cue] {
    let lines = try String(contentsOfFile: file, encoding: .utf8).split(whereSeparator: \.isNewline)
    guard let header = lines.first, header.split(separator: ",").prefix(4).elementsEqual(["frame","source","index","mix"])
    else { throw LabError("Expected frame,source,index,mix columns") }
    return try lines.dropFirst().enumerated().map { frame, line in
        let parts = line.split(separator: ",", omittingEmptySubsequences: false)
        guard parts.count >= 4, Int(parts[0]) == frame, allowed.contains(String(parts[1])),
              let tick = Int(parts[2]), tick >= 0,
              let mix = Float(parts[3]), mix.isFinite, (0...1).contains(mix)
        else { throw LabError("Invalid sound cue at frame \(frame)") }
        return Cue(source: String(parts[1]), tick: tick, mix: mix)
    }
}

// Same control observations as Lab's Studio.sound(). Acceleration takes place in
// the choice of the snapshot, never in the audio sample clock or resonator pitch.
private func packet(_ s: LabSnapshot) -> FryingState {
    let p = s.footprintContact
    var signal = FryingState(surfaceC: p.temperature, moisture: p.moisture,
        evaporationGPS: s.evaporationGPS, dripGPS: s.dripGPS, moltenFatG: s.liquidFatG,
        speed: 1, volume: 1, onPan: s.onPan && !s.empty, running: true, seed: s.seed)
    signal.mediumGPS = (s.medium?.vaporKgPerS ?? 0) * 1000 + (s.strip?.pool?.vaporGPS ?? 0)
    signal.mediumFoam = s.medium?.foam ?? 0
    signal.filmG = (s.medium?.filmFatKg ?? 0) * 1000 + (s.strip?.pool?.lipidG ?? 0)
    if s.oven != nil {
        signal.ovenC = s.onPan ? s.panC : s.ambientC
        signal.ovenVaporGPS = s.evaporationGPS
    }
    return signal
}

// Read one immutable scientific state at a time. Cache just the controls.
private func controls(_ file: URL, _ required: Set<Int>) throws -> [Int:FryingState] {
    let decoder = JSONDecoder()
    let data = try Data(contentsOf: file, options: .mappedIfSafe)
    var out = [Int:FryingState]()
    try data.withUnsafeBytes { (buffer: UnsafeRawBufferPointer) in
        let bytes = buffer.bindMemory(to: UInt8.self)
        var tick = 0
        var start = 0
        while start < bytes.count {
            let end = bytes[start...].firstIndex(of: 10) ?? bytes.count
            guard end > start else { throw LabError("Blank snapshot line in \(file.lastPathComponent)") }
            if required.contains(tick) {
                try autoreleasepool {
                    let obj = try decoder.decode(LabSnapshot.self, from: Data(bytes[start..<end]))
                    guard obj.seconds == Double(tick) else { throw LabError("Snapshot timeline mismatch at \(tick)") }
                    out[tick] = packet(obj)
                }
            }
            start = end + 1
            tick += 1
        }
    }
    guard out.count == required.count else { throw LabError("Requested snapshot absent in \(file.lastPathComponent)") }
    return out
}

private func soft(_ t: Float) -> Float {
    let z = min(1, max(0, t))
    return z * z * (3 - 2 * z)
}

// Keep the incidental layer low. At lower sends, gently narrow and darken the
// perspective. Smooth gain changes between camera cuts to avoid abrupt changes.
private struct Perspective {
    var high = Pair.zero, low = Pair.zero
    var smoothed: Float = 0
    mutating func apply(_ x: Pair, _ send: Float, _ fade: Float) -> Pair {
        smoothed += (send - smoothed) * (1 - expf(-1 / (0.125 * Float(rate))))
        low += (x - low) * 0.007
        high += ((x - low) - high) * (0.42 + 0.34 * smoothed)
        let mid = 0.5 * (high.x + high.y)
        let side = 0.5 * (high.x - high.y) * (0.65 + 0.27 * smoothed)
        return Pair(mid + side, mid - side) * (smoothed * fade * 0.17)
    }
}

private func header(_ count: Int) -> Data {
    var bytes = Data()
    func label(_ s: String) { bytes.append(contentsOf: s.utf8) }
    func u32(_ n: Int) { withUnsafeBytes(of: UInt32(n).littleEndian) { bytes.append(contentsOf: $0) } }
    func u16(_ n: Int) { withUnsafeBytes(of: UInt16(n).littleEndian) { bytes.append(contentsOf: $0) } }
    let size = count * 8
    label("RIFF"); u32(50 + size); label("WAVEfmt "); u32(18)
    u16(3); u16(2); u32(rate); u32(rate * 8); u16(8); u16(32); u16(0)
    label("fact"); u32(4); u32(count)
    label("data"); u32(size)
    return bytes
}

@main
private struct FilmSound {
    static func main() throws {
        let args = CommandLine.arguments
        guard args.count == 4 else { throw LabError("Expected edit.csv states bed.wav") }
        let edit = try cues(args[1])
        guard !edit.isEmpty && edit.count < 600_000 else { throw LabError("Invalid frame count") }
        let states = URL(fileURLWithPath: args[2])
        var packets = [String:[Int:FryingState]]()
        for name in allowed where name != "silence" {
            let wanted = Set(edit.lazy.filter { $0.source == name }.map(\.tick))
            if wanted.isEmpty { continue }
            packets[name] = try controls(states.appendingPathComponent(name + ".jsonl"), wanted)
            print("\(name) · \(wanted.count) snapshot controls")
        }
        var result = header(edit.count * block)
        result.reserveCapacity(result.count + edit.count * block * 8)
        var left = [Float](repeating: 0, count: block), right = left
        var dst = [Pair](repeating: .zero, count: block)
        var peak: Float = 0
        var first = 0
        while first < edit.count {
            let source = edit[first].source
            var end = first + 1
            while end < edit.count && edit[end].source == source { end += 1 }
            let synth = FryingDSP(sampleRate: Double(rate))
            var filter = Perspective()
            var energy = 0.0
            for f in first..<end {
                let cue = edit[f]
                if source == "silence" {
                    result.append(Data(count: block * 8))
                    continue
                }
                guard let signal = packets[source]?[cue.tick] else { throw LabError("Missing packet \(f)") }
                synth.update(signal)
                synth.render(left: &left, right: &right, frames: block)
                for i in 0..<block {
                    let a = (f - first) * block + i
                    let b = (end - f) * block - 1 - i
                    let fade = soft(Float(min(a,b)) / Float(0.55 * Double(rate)))
                    let y = filter.apply(Pair(left[i], right[i]), cue.mix, fade)
                    guard y.x.isFinite && y.y.isFinite else { throw LabError("Non-finite sample") }
                    dst[i] = y
                    energy += Double(y.x * y.x + y.y * y.y)
                    peak = max(peak, abs(y.x), abs(y.y))
                }
                dst.withUnsafeBytes { result.append(contentsOf: $0) }
            }
            let power = max(1e-15, energy / Double((end-first) * block * 2))
            print("\(source) frames \(first)..<\(end)", String(format: "%.2f dBFS RMS", 10*log10(power)))
            first = end
        }
        guard peak <= 1, result.count == 58 + 8 * block * edit.count else { throw LabError("Range or duration failed") }
        try result.write(to: URL(fileURLWithPath: args[3]), options: .atomic)
        print("\(edit.count) frames, \(edit.count * block) samples per channel, 48000 Hz, stereo.", String(format: "Peak %.2f dBFS",20*log10(max(Double(peak), 1e-12))))
    }
}
