// Fire and Ice. Offline continuation of Lab's stereo foley engine.
// Inputs are immutable simulation observations, never a second cooking model.
import Foundation

private let rate = 48_000, block = 800
private typealias Stereo = SIMD2<Float>
private typealias Row = [String:Substring]

private struct InputError: Error, CustomStringConvertible {
    let description: String
    init(_ text: String) { description = text }
}

private func read(_ path: String) throws -> [Row] {
    let lines = try String(contentsOfFile: path, encoding: .utf8).split(whereSeparator: \.isNewline)
    guard lines.count > 1 else { throw InputError("Expected data in \(path)") }
    let header = lines[0].split(separator: ",", omittingEmptySubsequences: false).map(String.init)
    guard Set(header).count == header.count else { throw InputError("Duplicate columns in \(path)") }
    return try lines.dropFirst().enumerated().map { i,line in
        let parts = line.split(separator: ",", omittingEmptySubsequences: false)
        guard parts.count == header.count else { throw InputError("Invalid row \(i+2) in \(path)") }
        return Dictionary(uniqueKeysWithValues: zip(header,parts))
    }
}

private func value(_ row: Row, _ name: String) throws -> Double {
    guard let number = row[name].flatMap({ Double($0) }), number.isFinite else {
        throw InputError("Missing/non-finite \(name) at \(row["t"] ?? row["frame"] ?? "?")")
    }
    return number
}

private func integer(_ row: Row, _ name: String) throws -> Int {
    guard let n = Int(exactly: try value(row,name)), n >= 0 else { throw InputError("Invalid \(name)") }
    return n
}

private struct Cue {
    let source: String, tick: Int, send: Float
    init(_ row: Row, _ expected: Int) throws {
        source = String(row["src"] ?? "")
        tick = try integer(row, "tick")
        send = row["send"] == nil ? 0.82 : Float(try value(row,"send"))
        guard try integer(row,"frame") == expected, (0...1).contains(send),
              ["control","split","pair"].contains(source) else {
            throw InputError("Invalid edit at frame \(expected)")
        }
    }
}

private struct Reading {
    let pan: Double, contact: Double, mobile: Double, evap: Double, drip: Double, fat: Double
    let on, turned: Bool

    init(_ row: Row) throws {
        pan = try value(row,"panC")
        contact = try value(row,"contactC")
        mobile = try value(row,"mobile")
        evap = try value(row,"evapGps")
        drip = try value(row,"dripGps")
        fat = try value(row,"fatG")
        let face = try integer(row,"turned"), heat = try integer(row,"on")
        guard face <= 1, heat <= 1, (0...1).contains(mobile), fat >= 0 else {
            throw InputError("Invalid state at tick \(row["t"] ?? "?")")
        }
        on = heat == 1
        turned = face == 1
    }

    static func table(_ path:String) throws -> [Int:Reading] {
        var states = [Int:Reading]()
        for row in try read(path) {
            let tick = try integer(row,"t")
            guard states[tick] == nil else { throw InputError("Duplicate tick \(tick) in \(path)") }
            states[tick] = try Reading(row)
        }
        return states
    }
}

// Keep both instances alive across shots. Editorial time compression changes
// the state selection, while the sample clock and modal frequencies stay fixed.
private final class Voice {
    let dsp = FryingDSP(sampleRate:Double(rate))
    let seed: UInt32
    var l = [Float](repeating:0,count:block), r = [Float](repeating:0,count:block)
    init(_ seed: UInt32) { self.seed = seed }
    func render(_ s: Reading, _ immersed: Bool) {
        dsp.update(FryingState(surfaceC:s.contact,moisture:s.mobile,evaporationGPS:max(0,s.evap),
            dripGPS:max(0,s.drip),moltenFatG:s.fat,speed:1,volume:1,
            onPan:s.on && immersed,running:true,seed:seed))
        dsp.render(left:&l,right:&r,frames:block)
    }
}

// Supplement Lab's continuous texture with a brief mechanical cue at recorded
// operations. No resonator is held continuously and none is a measured pan mode.
private struct Impact {
    var x:Float, y:Float = 0
    let c:Float, s:Float
    let pan:Stereo
    init(_ hz:Float,_ strength:Float,_ seconds:Float,_ location:Float) {
        let phase = 2 * Float.pi * hz / Float(rate)
        let damp = expf(-1 / (seconds * Float(rate)))
        c = cosf(phase)*damp
        s = sinf(phase)*damp
        x = strength
        pan = Stereo(1-location,1+location)
    }
    mutating func sample() -> Stereo {
        let old=x
        x = old*c-y*s
        y = old*s+y*c
        return y*pan
    }
}

private struct Handling {
    var modes = [Impact]()
    var remaining = 0
    var seed:UInt32 = 0xf18c_4927
    var low:Float = 0, high:Float = 0, body:Float = 0, knock:Float = 0
    var rush:Float = 0, pan:Float = 0
    mutating func event(_ kind:String,_ moisture:Double) {
        let wet = Float(sqrt(max(0,moisture)))
        pan = kind == "lift" ? 0.12 : -0.07
        modes.removeAll(keepingCapacity:true)
        // The low part is the contact itself. Damped higher modes imply steel.
        let pressure:Float = kind == "lift" ? 0.32 : (kind == "turn" ? 0.78 : 1)
        modes.append(Impact(86.1, 0.090*pressure,0.049,pan))
        modes.append(Impact(158.6,0.070*pressure,0.024,pan+0.04))
        if kind != "land" {
            modes.append(Impact(531.3,0.037,0.046,-0.18))
            modes.append(Impact(1407.9,0.024,0.031,0.18))
            modes.append(Impact(2420.6,0.008,0.025,-0.06))
        }
        rush = (0.12 + 0.24*wet) * pressure
        knock = kind == "turn" ? 0.085 : 0.045
        remaining = rate / 2
    }
    mutating func sample() -> Stereo {
        guard remaining > 0 else { return .zero }
        seed ^= seed << 13
        seed ^= seed >> 17
        seed ^= seed << 5
        let noise = Float(seed >> 8) * (2/16_777_216.0) - 1
        low += 0.012 * (noise-low)
        body += 0.094 * (noise-body)
        high += 0.65 * (noise-high)
        let rise = min(1,Float(rate/2 - remaining)/104)
        let scrape = ((body-low)*rush+(high-body)*knock)*rise
        rush *= 0.99978
        knock *= 0.99937
        remaining -= 1
        var sum = Stereo(1-pan,1+pan)*scrape
        for j in modes.indices { sum += modes[j].sample() }
        return sum
    }
}

private func ease(_ t: Float) -> Float {
    let x = min(1,max(t,0))
    return x*x*(3-2*x)
}

// The comparison uses two independent acoustic viewpoints. The left picture
// contributes more to the left channel, with crossfeed for speaker playback.
private struct Perspective {
    var low = Stereo.zero, air = Stereo.zero
    var solo:Float = 0, paired:Float = 0, gain:Float = 0
    mutating func apply(_ a:Stereo,_ b:Stereo,_ event:Stereo,_ cue:Cue,_ fade: Float) -> Stereo {
        let share:Float = cue.source == "control" ? 1 : (cue.source == "split" ? 0 : 0.5)
        let compare:Float = cue.source == "pair" ? 1 : 0
        solo += (share-solo)*0.00049
        paired += (compare-paired)*0.00049
        gain += (cue.send-gain)*0.00026
        let mixA = a * Stereo(1+0.35*paired,1-0.35*paired)*solo
        let mixB = b * Stereo(1-0.35*paired,1+0.35*paired)*(1-solo)
        let dry = (mixA+mixB) * (1+0.22*paired) + event
        low += (dry-low)*0.0045
        air += ((dry-low)-air)*(0.42+0.3*gain)
        let mid = 0.5*(air.x+air.y)
        let side = 0.5*(air.x-air.y)*(0.68+0.30*gain)
        let y = Stereo(mid+side,mid-side)*(gain*fade)
        // A static, stereo-linked soft knee keeps isolated high-energy spatters
        // from determining the loudness of the entire film.
        let peak = max(abs(y.x),abs(y.y))
        let level:Float = 0.105
        if peak <= level { return y }
        let limited = level + 0.072*tanhf((peak-level)/0.072)
        return y * (limited/peak)
    }
}

@main private struct FilmSound {
    static func main() {
        do { try process() }
        catch {
            FileHandle.standardError.write(Data("Cannot build film sound: \(error)\n".utf8))
            exit(1)
        }
    }

    private static func process() throws {
        let a = CommandLine.arguments
        guard a.count == 4 else { throw InputError("Usage: synth edit.csv states intermediate.f32") }
        let edit = try read(a[1]).enumerated().map { try Cue($1,$0) }
        let control = try Reading.table(a[2]+"/control.csv")
        let split = try Reading.table(a[2]+"/split.csv")
        guard !edit.isEmpty, edit.count < 600_000 else { throw InputError("Invalid edit length") }
        let left = Voice(0x1201_6146), right = Voice(0x7329_0d80)
        let intro = edit.firstIndex(where: { $0.tick > 0 }) ?? edit.count
        let output = URL(fileURLWithPath:a[3])
        guard FileManager.default.createFile(atPath:output.path, contents:nil) else {
            throw InputError("Cannot create sound intermediate")
        }
        let file = try FileHandle(forWritingTo:output)
        var previous:Reading?, perspective=Perspective(), movement=Handling()
        var buffer = [Stereo](repeating:.zero,count:block)
        var lastTick = 0, contact = false
        var peak:Float = 0
        var energy = [String:Double](), counts = [String:Int]()
        for (i,c) in edit.enumerated() {
            guard let u = control[c.tick], let v = split[c.tick],
                  u.turned == v.turned, u.on == v.on, u.pan == v.pan else {
                throw InputError("Missing state or unmatched boundary at frame \(i), t=\(c.tick)")
            }
            let start = i >= intro
            let now = start && u.on
            let forward = c.tick >= lastTick
            let turn = forward && contact && now && previous?.turned != u.turned
            if forward && (contact != now || turn) {
                let kind = turn ? "turn" : (now ? "land":"lift")
                movement.event(kind,(u.mobile+v.mobile)*0.5)
                print("Frame \(i)  t=\(c.tick) s  \(kind)")
            }
            left.render(u,start)
            right.render(v,start)
            var sum = 0.0
            for j in 0..<block {
                let head = i*block+j, tail = edit.count*block-1-head
                let fade = ease(min(Float(head)/32_000,Float(tail)/72_000))
                let p = perspective.apply(Stereo(left.l[j],left.r[j]),Stereo(right.l[j],right.r[j]),
                    movement.sample(),c,fade)
                guard p.x.isFinite, p.y.isFinite else { throw InputError("Non-finite audio") }
                buffer[j]=p
                peak=max(peak,abs(p.x),abs(p.y))
                sum += Double(p.x*p.x+p.y*p.y)
            }
            let stage = start ? (now ? "pan":"rest") : "intro"
            energy[stage,default:0] += sum
            counts[stage,default:0] += 2*block
            try buffer.withUnsafeBytes { try file.write(contentsOf:$0) }
            previous = u
            contact = now
            lastTick = c.tick
        }
        try file.close()
        for stage in energy.keys.sorted() {
            let db = 10*log10(max(1e-15,energy[stage]!/Double(counts[stage]!)))
            print(String(format:"%@ dry level %.2f dBFS RMS",stage,db))
        }
        print("Rendered \(edit.count) frames, \(edit.count*block) samples per channel. Pre-trim peak \(peak)")
    }
}
