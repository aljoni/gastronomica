import AVFAudio
import Foundation

// No playback. Exercise the DSP, its control transport and AVAudioEngine's offline graph.
@main
struct SoundTests {
    typealias Cue = (Double, FryingState)
    static let rate = 48_000
    static var passed = 0

    static func require(_ condition: Bool, _ description: String) {
        guard condition else { fatalError("FAIL: \(description)") }
        passed += 1
        print("PASS  \(description)")
    }

    static func state(_ heat: Double = 101, wet: Double = 0.45, steam: Double = 0.045,
                      liquid: Double = 0.006, fat: Double = 7, speed: Double = 1,
                      gain: Double = 1, pan: Bool = true, run: Bool = true,
                      seed: UInt32 = 29) -> FryingState {
        FryingState(surfaceC: heat, moisture: wet, evaporationGPS: steam, dripGPS: liquid,
                    moltenFatG: fat, speed: speed, volume: gain, onPan: pan,
                    running: run, seed: seed)
    }

    struct Signal {
        let left, right: [Float]
        func rms(from: Double = 0, to: Double? = nil) -> Double {
            let start = Int(from * Double(rate))
            let end = to.map { Int($0 * Double(rate)) } ?? left.count
            var sum = 0.0
            for i in start..<end { sum += Double(left[i] * left[i] + right[i] * right[i]) }
            return sqrt(sum / Double(2 * (end - start)))
        }
    }

    static func render(_ cues: [Cue], block: Int = 512) -> Signal {
        let synth = FryingDSP(sampleRate: Double(rate))
        let samples = cues.map { Int(($0.0 * Double(rate)).rounded()) }
        var l = [Float](repeating: 0, count: samples.reduce(0, +))
        var r = l
        var offset = 0
        l.withUnsafeMutableBufferPointer { a in
            r.withUnsafeMutableBufferPointer { b in
                for (i, cue) in cues.enumerated() {
                    synth.update(cue.1)
                    let end = offset + samples[i]
                    while offset < end {
                        let n = min(end - offset, block)
                        synth.render(left: a.baseAddress! + offset, right: b.baseAddress! + offset, frames: n)
                        offset += n
                    }
                }
            }
        }
        return Signal(left: l, right: r)
    }

    static func controls() {
        let profile = [(0.5, state(14)), (0.3, state()), (0.5, state(speed: 16)),
                       (0.4, state(pan: false)), (0.2, state(seed: 123)), (0.1, state(run: false))]
        let a = render(profile)
        let b = render(profile, block: 137)
        require(a.left == b.left && a.right == b.right, "seeded output independent of render block size")
        let pause = render([(0.4, state()), (0.2, state(run: false)), (0.3, state())])
        require(pause.rms(from: 0.43, to: 0.6) == 0 && pause.rms(from: 0.65) > 0.01,
                "pause fades to digital silence, resume restarts activity")
        let muted = render([(0.1, state()), (0.2, state(10, gain: 0, pan: false)),
                            (0.2, state(10, gain: 0)), (0.3, state(10))])
        require(muted.rms(from: 0.2, to: 0.5) == 0 && muted.rms(from: 0.5) < 0.002,
                "unmuting does not replay contact or hot-surface sounds")
        let invalid = state(.nan, wet: -.infinity, steam: .nan, liquid: .infinity, fat: -20,
                            speed: 100, gain: .infinity, seed: 0)
        let stress = render([(1, state(280, wet: 1, steam: 2, liquid: 1, fat: 400, speed: 64, gain: 10)),
                             (0.5, invalid), (0.5, state(speed: 0))])
        require(stress.left.allSatisfy { abs($0) <= 1 } && stress.right.allSatisfy { abs($0) <= 1 }
                    && stress.rms(from: 1.1) == 0, "finite peak-limited output and invalid gain or speed mutes")
        var oven=state(pan:false)
        oven.ovenC=210
        var loaded=oven
        loaded.ovenVaporGPS=0.03
        let empty=render([(1,oven)])
        let heat=render([(1,loaded)])
        require(empty.rms(from:0.4)>0.002 && heat.left != empty.left && heat.rms(from:0.4)<0.1,
                "oven air and vapour respond without pan contact")
        let cold = render([(1, state(10))])
        require(cold.rms(to: 0.1) > 3 * cold.rms(from: 0.6), "finite landing sound on cold material")
        let lift = render([(1, state(10)), (1, state(10, pan: false))])
        require(lift.rms(from: 1, to: 1.1) > 3 * lift.rms(from: 1.7), "lifting triggers a scuff that decays")

        func energy(_ input: FryingState) -> Double { render([(2.5, input)]).rms(from: 0.5) }
        let hot = render([(2.5, state())])
        let reference = hot.rms(from: 0.5)
        let dry = energy(state(180, wet: 0, steam: 0, liquid: 0))
        var pool=state(180, wet: 0, steam: 0, liquid: 0, pan:false)
        pool.mediumGPS=0.13;pool.mediumFoam=0.9;pool.filmG=12
        require(energy(pool)>dry*5,"hot pool keeps boiling with steak resting")
        pool.mediumGPS=0
        require(energy(pool)<reference*0.1,"zero vapour ends film crackle even with melted fat")
        let soft = energy(state(64))
        let full = energy(state(101, wet: 0.7, steam: 0.08, liquid: 0.02, fat: 14))
        print(String(format: "RMS at full volume   dry %.5f   warm %.5f   active %.5f   intense %.5f",
                     dry, soft, reference, full))
        require(dry < soft * 0.2 && soft < 0.55 * reference && full > reference,
                "cold or depleted surfaces are quieter than actively frying food")
        require(energy(state(pan: false)) < 0.1 * reference, "resting leaves only room tone")
        require(energy(state(steam: 0)) < reference && energy(state(liquid: 0)) < reference,
                "evaporation and exudate influence intensity independently")
        require(energy(state(fat: 0)) < reference, "liquid lipid changes the audible balance")
        require(energy(state(speed: 12)) > energy(state(speed: 0.5)), "faster time increases burst density")
        require(abs(energy(state(gain: 0.25)) / reference - 0.25) < 1e-6, "volume acts on final mix")
        require(hot.left != hot.right && render([(2.5, state(seed: 30))]).left != hot.left,
                "stereo decorrelation and distinct seeds")
        let width = rate / 100
        var peakBlocks = 0
        for i in stride(from: rate / 2, to: hot.left.count - width, by: width) {
            if hot.left[i..<(i + width)].contains(where: { abs($0) > 5 * Float(reference) }) { peakBlocks += 1 }
        }
        require(peakBlocks > 0 && peakBlocks < 150, "intermittent high-crest transients")
    }

    static func transfer() throws {
        let queue = try FryingMailbox()
        for i in 1...100 { _ = queue.post(state(seed: UInt32(i))) }
        let stale = queue.consumeLatest()
        let ok = stale != nil && stale!.seed < 100 && queue.post(state(seed: 101))
        require(ok && queue.consumeLatest()?.seed == 101 && queue.consumeLatest() == nil,
                "bounded packet pool recycles after overload")

        let producer = DispatchGroup()
        let limit: UInt32 = 20_000
        DispatchQueue.global().async(group: producer) {
            for n in 1...limit {
                let message = state(Double(n), wet: Double(n) * 2, seed: n)
                while !queue.post(message) { Thread.sleep(forTimeInterval: 0.00001) }
            }
        }
        let deadline = ProcessInfo.processInfo.systemUptime + 10
        var previous: UInt32 = 0
        while previous < limit && ProcessInfo.processInfo.systemUptime < deadline {
            guard let packet = queue.consumeLatest() else { continue }
            guard packet.seed > previous && packet.surfaceC == Double(packet.seed) &&
                    packet.moisture == 2 * Double(packet.seed) else { fatalError("Torn or reordered reading") }
            previous = packet.seed
        }
        require(previous == limit && producer.wait(timeout: .now() + 1) == .success,
                "concurrent command stream delivers whole packets in order")
    }

    static func graph() throws {
        let engine = AVAudioEngine()
        let source = try FryingSource()
        let node = source.node()
        engine.attach(node)
        engine.connect(node, to: engine.mainMixerNode, format: source.format)
        try engine.enableManualRenderingMode(.offline, format: source.format, maximumFrameCount: 256)
        guard let out = AVAudioPCMBuffer(pcmFormat: source.format, frameCapacity: 256)
        else { fatalError("Offline buffer") }
        try engine.start()
        defer { engine.stop() }
        _ = source.mailbox.post(state())
        var level: Float = 0, silent: Float = 0
        for i in 0..<100 {
            if i == 70 { _ = source.mailbox.post(state(run: false)) }
            let result = try engine.renderOffline(256, to: out)
            guard result == .success && out.frameLength == 256 else { fatalError("Offline source failed") }
            for frame in 0..<256 {
                let x = abs(out.floatChannelData![0][frame]) + abs(out.floatChannelData![1][frame])
                if i < 70 { level += x }
                if i > 90 { silent += x }
            }
        }
        require(level > 10 && silent == 0, "AVAudioSourceNode renders stereo and pauses in offline AVAudioEngine")
    }

    static func benchmark() {
        let frames = 256, loops = 750
        let synth = FryingDSP(sampleRate: Double(rate))
        synth.update(state(110, wet: 0.68, steam: 0.12, liquid: 0.03, fat: 20, speed: 16))
        let left = UnsafeMutablePointer<Float>.allocate(capacity: frames)
        let right = UnsafeMutablePointer<Float>.allocate(capacity: frames)
        defer { left.deallocate(); right.deallocate() }
        var times: [Double] = []
        var checksum: Float = 0
        for iteration in 0...7 {
            let start = DispatchTime.now().uptimeNanoseconds
            for _ in 0..<loops {
                synth.render(left: left, right: right, frames: frames)
                checksum += left[100] - right[100]
            }
            let ms = Double(DispatchTime.now().uptimeNanoseconds - start) * 1e-6
            if iteration > 0 { times.append(ms) }
        }
        times.sort()
        let duration = Double(frames * loops) / Double(rate)
        print(String(format: "DSP %.0f s stereo at %d Hz   median %.3f ms (%.3f to %.3f), %.3f%% of one realtime budget, checksum %.4f",
                     duration, rate, times[3], times[0], times[6], times[3] / (duration * 10), checksum))
    }

    static func audition(_ path: String) throws {
        // Synthetic controls chosen to exercise the effects, not an experiment from the solver.
        let x = render([(0.4, state(20, pan: false)), (0.6, state(32)), (1.2, state(62)),
                        (1.5, state(89)), (2.4, state(103, wet: 0.61, steam: 0.06, liquid: 0.016, fat: 12)),
                        (1.4, state(129, wet: 0.1, steam: 0.018)), (1.1, state(pan: false)),
                        (0.25, state(run: false))])
        let format = AVAudioFormat(standardFormatWithSampleRate: Double(rate), channels: 2)!
        let out = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(x.left.count))!
        out.frameLength = out.frameCapacity
        x.left.withUnsafeBufferPointer { out.floatChannelData![0].update(from: $0.baseAddress!, count: $0.count) }
        x.right.withUnsafeBufferPointer { out.floatChannelData![1].update(from: $0.baseAddress!, count: $0.count) }
        let url = URL(fileURLWithPath: path)
        let output = AVAudioFormat(commonFormat: .pcmFormatInt16, sampleRate: Double(rate),
                                   channels: 2, interleaved: true)!
        let file = try AVAudioFile(forWriting: url, settings: output.settings)
        try file.write(from: out)
    }

    static func main() throws {
        controls()
        try transfer()
        if FryingSource.graphAvailable {
            try graph()
        } else {
            print("SKIP  offline engine graph requires macOS Audio Units")
        }
        benchmark()
        if CommandLine.arguments.count == 3 && CommandLine.arguments[1] == "--wav" {
            try audition(CommandLine.arguments[2])
        }
        print("\(passed) sound checks passed")
    }
}
