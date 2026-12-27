// Mechanical Transformation and Stirring. Offline continuation of Lab's stereo foley engine.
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

private let treatments = ["still","pulse","often"]

private struct Cue {
    let source: String, tick: Double, send: Float
    let right: SIMD2<Double>
    let target: SIMD2<Double>
    init(_ row: Row, _ expected: Int) throws {
        source = String(row["src"] ?? "")
        tick = try value(row,"tick")
        send = Float(try value(row,"send"))
        let yaw = try value(row,"yaw")
        right = SIMD2(cos(yaw),-sin(yaw))
        target = SIMD2(try value(row,"x"), try value(row,"z"))
        guard try integer(row,"frame") == expected, (0...1).contains(send),
              treatments.contains(source) || source == "pair" else {
            throw InputError("Invalid edit at frame \(expected)")
        }
    }
    // Two acoustic viewpoints with crossfeed for the split screen.
    func weight(_ key: String) -> Stereo {
        if source == key {return Stereo(repeating:1)}
        if source == "pair" {
            if key == "still" {return Stereo(0.88,0.38)}
            if key == "often" {return Stereo(0.38,0.88)}
        }
        return .zero
    }
}

private struct Reading {
    let pan, contact, water, evap, drip, molten, area, speed: Double
    let bladeDown: Bool
    let centre: SIMD2<Double>
    init(_ row:Row, _ index:Int, _ egg:Bool) throws {
        pan = try value(row,"panC")
        contact = try value(row,"contactC")
        water = try value(row,"moisture")
        evap = try value(row,"evapGps")
        drip = try value(row,"dripGps")
        molten = try value(row,"moltenG")
        area = try value(row,"contactMm2")
        speed = try value(row,"speedMmS")
        let blade = try integer(row,"blade")
        let y = try value(row,"by")
        bladeDown = blade == 1 && y <= 1e-6
        centre = SIMD2(try value(row,"bx"),try value(row,"bz"))
        guard try abs(value(row,"t")-Double(index)*0.1)<1e-6,
              try integer(row,"egg") == (egg ? 1 : 0), blade <= 1,
              (0...1).contains(water), molten >= 0, area >= 0, speed >= 0 else {
            throw InputError("Invalid state at row \(index+2)")
        }
    }
}

private func norm(_ v:SIMD2<Double>) -> Double { hypot(v.x,v.y) }
private func blend(_ u:Double,_ v:Double,_ t:Double) -> Double { u+(v-u)*t }
private func unitRange(_ x:Double) -> Float { Float(max(0,min(1,x))) }
private func ease(_ x:Float) -> Float { let t=max(0,min(1,x)); return t*t*(3-2*t) }

// In-plane velocity while the blade is down comes from recorded positions.
// Airborne segments never contribute a turn-around jump or a pan scrape.
private struct Trace {
    let rows:[Reading]
    let glide:[Double]
    let referenceArea:Double
    init(_ path:String, _ egg:Bool) throws {
        let data=try read(path).enumerated().map {try Reading($1,$0,egg)}
        guard data.count>1, data[0].area>0 else {throw InputError("No initial contact in \(path)")}
        referenceArea=data[0].area
        rows=data
        glide=data.indices.map { i in
            guard data[i].bladeDown else {return 0}
            let a=i>0 && data[i-1].bladeDown ? i-1:i
            let b=i+1<data.count && data[i+1].bladeDown ? i+1:i
            return a==b ? 0:norm(data[b].centre-data[a].centre)/(Double(b-a)*0.1)
        }
    }
    func at(_ cue:Cue, _ seed:UInt32, _ moving:Bool) throws -> Control {
        let t=cue.tick*10
        guard t>=0 && t<=Double(rows.count-1)+1e-6 else {throw InputError("Outside recording at t=\(cue.tick)")}
        let i=min(Int(floor(t+1e-8)),rows.count-1), j=min(i+1,rows.count-1)
        let f=max(0,min(1,t-Double(i)))
        let p=rows[i], q=rows[j]
        func mix(_ k:KeyPath<Reading,Double>) -> Double { blend(p[keyPath:k],q[keyPath:k],f) }
        let fraction=unitRange(mix(\.area)/referenceArea)
        let s=FryingState(surfaceC:mix(\.contact),moisture:mix(\.water),
                          evaporationGPS:max(0,mix(\.evap)),dripGPS:max(0,mix(\.drip)),
                          moltenFatG:mix(\.molten),speed:1,volume:1,
                          onPan:fraction>0,running:true,seed:seed)
        let across = (p.centre + (q.centre-p.centre)*f - cue.target)*cue.right
        let pan = Float(max(-1,min(1,(across.x+across.y)/110)))
        let travel = moving && p.bladeDown ? blend(glide[i],glide[j],f):0
        return Control(fry:s,area:fraction,travel:travel,pan:pan,speed:mix(\.speed))
    }
}

private struct Control {
    let fry:FryingState
    let area:Float, travel:Double, pan:Float, speed:Double
}

// Low friction rumble, short contact resonances and a softer granular scuff.
// Parameters concern presentation on this particular soundtrack only.
private struct Mode {
    var x:Float=0, y:Float=0
    let c:Float, s:Float
    init(_ hz:Float,_ decay:Float) {
        let theta = 2*Float.pi*hz/Float(rate), damping=expf(-1/(Float(rate)*decay))
        c=cosf(theta)*damping
        s=sinf(theta)*damping
    }
    mutating func step(_ excitation:Float) -> Float {
        let start=x+excitation
        x=c*start-s*y
        y=s*start+c*y
        return y
    }
}

private struct Scrub {
    var seed:UInt32
    var bass=Mode(162,0.031), body=Mode(498,0.022), edge=Mode(1487,0.012)
    var air:Float=0, low:Float=0, high:Float=0, gust:Float=0
    var drive:Float=0, target:Float=0, pan:Float=0, side:Float=0, splash:Float=0
    var hit:Float=0, rush:Float=0, wet:Float=0, glide:Float=0, warmth:Float=0
    private mutating func noise() -> Float {
        seed ^= seed << 13
        seed ^= seed >> 17
        seed ^= seed << 5
        return Float(seed >> 8) * (2/16_777_216.0) - 1
    }
    mutating func set(_ c:Control) {
        let next=sqrtf(unitRange(c.travel/170))
        if next>0.04 && glide<=0.04 {
            // Only excite a click as a moving blade meets the support.
            hit += next*(0.036+0.006*noise())
            rush += 0.076*next
        }
        glide=next
        warmth=unitRange((c.fry.surfaceC-30)/60)
        target=next*(0.51+0.49*warmth)
        side=c.pan*0.45
        splash=sqrtf(unitRange(c.speed/16))
        wet=unitRange(c.fry.moisture/0.8)
    }
    mutating func sample()->Stereo {
        drive += 0.0007*(target-drive)
        pan += 0.0006*(side-pan)
        let n=noise()
        low += 0.014*(n-low)
        high += (0.061+0.045*warmth)*(n-high)
        air += 0.38*(n-air)
        gust += 0.003*(n-gust)
        let grit = drive*(0.44+0.56*splash)*max(0.25,1+8*gust)
        let skitter = (air-high)*(0.048-0.026*wet)
        let rub = (high-low)*(0.133+0.075*wet)
        let tick = hit + 0.00135*grit*n
        hit = 0
        let resonance = bass.step(tick)+0.68*body.step(tick)+0.34*edge.step(tick)
        let signal = resonance + (rub+skitter)*grit + (air-low)*rush
        rush *= 0.998
        return signal*Stereo(1-pan,1+pan)
    }
}

// Each treatment has independent continuous DSP state. Weight changes slew
// across cuts so jumps in simulated time never restart the sample clock.
private final class Voice {
    let key:String
    let dsp=FryingDSP(sampleRate:Double(rate))
    let seed:UInt32, trace:Trace
    var l=[Float](repeating:0,count:block), r=[Float](repeating:0,count:block)
    var scrub:Scrub
    var gain=Stereo.zero, target=Stereo.zero
    var area:Float=1, targetArea:Float=1
    var blade=0
    var fryEnergy:Double=0, bladeEnergy:Double=0
    init(_ key:String,_ trace:Trace,_ seed:UInt32) {
        self.key=key
        self.trace=trace
        self.seed=seed
        scrub=Scrub(seed:seed ^ 0x5b96_3973)
    }
    func prepare(_ cue:Cue, _ moving:Bool) throws {
        let control=try trace.at(cue,seed,moving)
        dsp.update(control.fry)
        dsp.render(left:&l,right:&r,frames:block)
        scrub.set(control)
        targetArea=sqrtf(control.area)
        target=cue.weight(key)
        if control.travel>0 && target != .zero {blade+=1}
    }
    func sample(_ j:Int)->Stereo {
        gain += (target-gain)*0.00055
        let tool=scrub.sample()*gain*1.35
        area += (targetArea-area)*0.00075
        let fry=Stereo(l[j],r[j])*gain*area
        fryEnergy+=Double(fry.x*fry.x+fry.y*fry.y)
        bladeEnergy+=Double(tool.x*tool.x+tool.y*tool.y)
        return fry+tool
    }
}

// A faint, diffuse air bed covers long holds before the pan becomes audible.
// The same seed and filter are used for both studies. There is no tonal oscillator.
private struct Air {
    var seed:UInt32=0x4e11_3fe5
    var low=Stereo.zero, high=Stereo.zero
    mutating func sample() -> Stereo {
        seed ^= seed << 13
        seed ^= seed >> 17
        seed ^= seed << 5
        let n=Stereo(Float(seed & 65535), Float(seed >> 16))*(1/32768)-1
        low += 0.009*(n-low)
        high += 0.062*(n-high)
        let common=0.006*(low.x+low.y)
        return 0.016*low+0.004*(high-low)+common
    }
}

private struct Finish {
    var room=Air()
    var low=Stereo.zero, air=Stereo.zero
    var gain:Float=0
    mutating func apply(_ dry:Stereo, _ send:Float, _ fade:Float) -> Stereo {
        gain += (send-gain)*0.00026
        let field=dry+room.sample()
        low += (field-low)*0.0045
        air += ((field-low)-air)*(0.42+0.3*gain)
        let mid=0.5*(air.x+air.y)
        let side=0.5*(air.x-air.y)*(0.68+0.30*gain)
        let y=Stereo(mid+side,mid-side)*(gain*fade)
        // Preserve stereo position through occasional high-energy spatters.
        let peak=max(abs(y.x),abs(y.y)), knee:Float=0.105
        if peak<=knee {return y}
        let limited=knee+0.072*tanhf((peak-knee)/0.072)
        return y*(limited/peak)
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
        let a=CommandLine.arguments
        guard a.count==5, ["egg","mince"].contains(a[1]) else {
            throw InputError("Usage: synth {egg|mince} edit.csv states intermediate.f32")
        }
        let edit=try read(a[2]).enumerated().map {try Cue($1,$0)}
        let seeds:[UInt32]=[0x1201_6146,0x7329_0d80,0x248f_1132]
        let voices=try treatments.enumerated().map { i,key -> Voice in
            let trace=try Trace(a[3]+"/"+a[1]+"-"+key+".csv",a[1]=="egg")
            return Voice(key,trace,seeds[i])
        }
        let reference=voices[0].trace.rows
        guard voices.allSatisfy({ v in v.trace.rows.count==reference.count &&
            zip(v.trace.rows,reference).allSatisfy({$0.pan==$1.pan}) }),
            !edit.isEmpty, edit.count<600_000 else {throw InputError("Incompatible timelines")}
        let output=URL(fileURLWithPath:a[4])
        guard !FileManager.default.fileExists(atPath:output.path),
              FileManager.default.createFile(atPath:output.path,contents:nil) else {
            throw InputError("Expected new output path")
        }
        let file=try FileHandle(forWritingTo:output)
        var buffer=[Stereo](repeating:.zero,count:block), finish=Finish()
        var peak:Float=0
        for (i,cue) in edit.enumerated() {
            let window=max(0,i-3)...min(i+3,edit.count-1)
            let moving=edit[window.upperBound].tick > edit[window.lowerBound].tick
            for voice in voices {try voice.prepare(cue,moving)}
            for j in 0..<block {
                let head=i*block+j, tail=edit.count*block-1-head
                let fade=ease(min(Float(head)/32_000,Float(tail)/72_000))
                let dry=voices[0].sample(j)+voices[1].sample(j)+voices[2].sample(j)
                let sample=finish.apply(dry,cue.send,fade)
                guard sample.x.isFinite, sample.y.isFinite else {throw InputError("Non-finite audio")}
                buffer[j]=sample
                peak=max(peak,abs(sample.x),abs(sample.y))
            }
            try buffer.withUnsafeBytes {try file.write(contentsOf:$0)}
        }
        try file.close()
        for voice in voices {
            print(String(format:"%@  moving blade frames %d, summed squared values before send (kitchen %.5f, tool %.5f)",
                         voice.key,voice.blade,voice.fryEnergy,voice.bladeEnergy))
        }
        print("Rendered \(edit.count) frames, \(edit.count*block) samples per channel. Pre-trim peak \(peak)")
    }
}
