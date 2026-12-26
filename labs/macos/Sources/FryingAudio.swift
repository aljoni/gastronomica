import Foundation
import AVFAudio
import CoreMedia
import AudioToolbox

/// One *presentation* control packet. Rates are g per simulated second, water and gain are 0…1.
struct FryingState: Sendable {
    let surfaceC, moisture, evaporationGPS, dripGPS, moltenFatG, speed, volume: Double
    let onPan, running: Bool
    let seed: UInt32
    var ovenC:Double?
    var ovenVaporGPS=0.0
    var mediumGPS=0.0, mediumFoam=0.0, filmG=0.0
}

// MARK: - Single-owner synthesis. No calls to the science worker from here.

private func unit(_ x: Float) -> Float { min(1, max(0, x)) }
private func bounded(_ x: Double, _ high: Double = 1) -> Float {
    x.isFinite ? Float(min(high, max(0, x))) : 0
}

private struct FryRandom {
    var bits: UInt32 = 1
    mutating func draw() -> Float {
        bits ^= bits << 13
        bits ^= bits >> 17
        bits ^= bits << 5
        return Float(bits >> 8) * (1.0 / 16_777_216)
    }
    mutating func noise() -> Float { 2 * draw() - 1 }
}

// One damped cavity mode plus a much shorter broadband rupture. Complex rotation
// lets us update a grain's resonator without audio-rate trigonometry.
private struct FryGrain {
    var x: Float = 0
    var y: Float = 0
    var c: Float = 0
    var s: Float = 0
    var burst: Float = 0
    var decay: Float = 0
    var l: Float = 0
    var r: Float = 0
    var remaining = 0

    init() {}

    init(rate: Float, hz: Float, seconds: Float, amplitude: Float, roughness: Float, pan: Float) {
        let step = 2 * Float.pi * min(0.39, hz / rate)
        let damping = expf(-1 / (seconds * rate))
        c = cosf(step) * damping
        s = sinf(step) * damping
        x = amplitude
        burst = amplitude * roughness
        decay = expf(-2.2 / (seconds * rate))
        l = sqrtf(0.5 * (1 - pan))
        r = sqrtf(0.5 * (1 + pan))
        remaining = Int(6 * seconds * rate)
    }

    mutating func emit(_ noise: Float) -> Float {
        let result = y + burst * noise
        let previous = x
        x = c * previous - s * y
        y = s * previous + c * y
        burst *= decay
        remaining -= 1
        return result
    }
}

private struct FryFilter {
    var bass: Float = 0
    var body: Float = 0
    var edge: Float = 0
    var air: Float = 0
    var room: Float = 0

    mutating func sample(_ noise: Float, _ a: SIMD4<Float>, _ brightness: Float,
                         _ activity: Float, _ scrape: Float) -> Float {
        // Overlapping bands, with steadily less high end for soft bubbling.
        bass += a.x * (noise - bass)
        body += a.y * (noise - body)
        edge += a.z * (noise - edge)
        air += a.w * (noise - air)
        room += 0.009 * (bass - room)
        let fizz = (edge - body) + brightness * (air - edge)
        return activity * (0.65 * (body - bass) + fizz) +
               (body - bass) * scrape + 0.012 * room
    }
}

/// One DSP instance per stream, rendered on a single thread. Also usable offline.
final class FryingDSP {
    private let rate: Float
    private let band: SIMD4<Float>
    private let gainStep, smooth, gustSpeed, scrapeDecay, clusterDecay: Float
    private let grains = UnsafeMutableBufferPointer<FryGrain>.allocate(capacity: 32)
    private let room: UnsafeMutableBufferPointer<SIMD2<Float>>
    private let tap1, tap2, tap3: Int
    private var count = 0
    private var write = 0
    private var random = FryRandom()
    private var low = FryFilter(), high = FryFilter()
    private var currentSeed: UInt32?
    private var inContact = false
    private var pendingSeed: FryingState?
    private var clearAfterMute = false
    private var gain: Float = 0
    private var targetGain: Float = 0
    // x activity, y bubble weighting, z hot lipid weighting, w event-rate scaling
    private var level = SIMD4<Float>.zero
    private var target = SIMD4<Float>.zero
    private var fan:Float=0, fanTarget:Float=0
    private var gust: Float = 0
    private var untilBurst: Float = 0
    private var cluster: Float = 0
    private var scrape: Float = 0
    private var scrapeAttack: Float = 0

    init(sampleRate: Double) {
        precondition((16_000...192_000).contains(sampleRate))
        let r = Float(sampleRate)
        rate = r
        func pole(_ hz: Float) -> Float { 1 - expf(-2 * Float.pi * hz / r) }
        band = SIMD4(pole(170), pole(930), pole(3900), pole(11500))
        gainStep = 1 / (0.012 * r)
        smooth = 1 - expf(-1 / (0.069 * r))
        gustSpeed = pole(17)
        scrapeDecay = expf(-1 / (0.054 * r))
        clusterDecay = expf(-1 / (0.023 * r))
        tap1 = Int(0.0087 * r)
        tap2 = Int(0.0173 * r)
        tap3 = Int(0.0319 * r)
        room = .allocate(capacity: tap3 + 1)
        room.initialize(repeating: .zero)
        grains.initialize(repeating: FryGrain())
    }

    deinit {
        grains.deinitialize()
        grains.deallocate()
        room.deinitialize()
        room.deallocate()
    }

    private func clearTails() {
        fan=0
        level = .zero
        low = FryFilter()
        high = FryFilter()
        room.update(repeating: .zero)
        count = 0
        scrape = 0
        cluster = 0
        gust = 0
        untilBurst = rate * 0.008
    }

    func update(_ state: FryingState) {
        if currentSeed != state.seed && gain > 0 {
            // Fade out the previous sample before reseeding.
            pendingSeed = state
            targetGain = 0
            return
        }
        pendingSeed = nil
        if currentSeed != state.seed {
            currentSeed = state.seed
            random.bits = state.seed == 0 ? 0xBA7C_01D5 : state.seed
            for _ in 0..<5 { _ = random.draw() }
            clearTails()
            inContact = false
        }
        let temp = bounded(state.surfaceC, 280)
        let wet = sqrtf(bounded(state.moisture / 0.55))
        let steam = sqrtf(bounded(state.evaporationGPS / 0.06))
        let release = sqrtf(bounded(state.dripGPS / 0.025))
        let fat = sqrtf(bounded(state.moltenFatG / 12))
        let t = unit((temp - 38) / 65)
        let heat = t * t * (3 - 2 * t)
        let hotOil = fat * heat
        let local = 0.44 * wet + 0.49 * steam * (0.22 + 0.78 * wet) + 0.30 * release
        let activity = unit(heat * local * (0.90 + 0.26 * hotOil))
        let velocity = bounded(state.speed, 32)
        let moving = state.running && velocity > 0
        let volume = bounded(state.volume)
        clearAfterMute = volume == 0
        targetGain = moving ? volume : 0
        // The speed control changes event density, never the oscillator frequencies.
        let tempo = 0.55 + 0.45 * sqrtf(min(12, velocity))
        // A pool can still be boiling with the steak on the board.
        let boil=sqrtf(bounded(state.mediumGPS / 0.12))
        let fizz=boil*(0.42+0.23*bounded(state.mediumFoam))
        target = SIMD4(unit((state.onPan ? activity : 0)+fizz),
                       max(state.onPan ? wet:0,boil),
                       max(state.onPan ? hotOil:0,boil*bounded(state.filmG/12)),tempo)

        // Filtered enclosure air plus a sparse layer of vapour grains. No pan impact in an oven.
        if let oven=state.ovenC {
            fanTarget=0.17*sqrtf(bounded((oven-20)/200))
            let rate=sqrtf(bounded(state.ovenVaporGPS/0.035))
            target=SIMD4(0.095*rate,0.15,0,tempo*0.12)
            inContact=false
            return
        }
        fanTarget=0
        if moving && state.onPan != inContact {
            if volume > 0 { contact(landing: state.onPan) }
            inContact = state.onPan
        }
    }

    private func add(_ hz: Float, _ seconds: Float, _ amplitude: Float,
                     _ roughness: Float, _ pan: Float) {
        if count == grains.count { return }
        grains[count] = FryGrain(rate: rate, hz: hz, seconds: seconds, amplitude: amplitude,
                                 roughness: roughness, pan: pan)
        count += 1
    }

    private func contact(landing: Bool) {
        // A damp impact and pan response when set down, a softer scuff on lifting.
        let g: Float = landing ? 0.90 : 0.20
        let p = random.noise() * 0.28
        let shift = 1 + 0.08 * random.noise()
        add(126 * shift, 0.028, 0.17 * g, 0.09, p)
        add(412 * shift, 0.020, 0.070 * g, 0.18, p)
        add(1731 * shift, 0.035, 0.019 * g, 0.37, p)
        scrapeAttack = 0
        scrape = landing ? 0.17 : 0.080
        cluster = landing ? 1.0 : 0.15
    }

    private func pop() {
        let u = random.draw(), v = random.draw(), a = random.draw()
        let pan = 0.82 * random.noise()
        let amp = (0.29 + 0.71 * a * a) * sqrtf(level.x)
        let oil = level.z
        if u < 0.006 + 0.027 * oil {
            // An irregular spat, followed by a short cluster of smaller bursts.
            add(950 + 2100 * v, 0.005, 0.34 * amp, 1.45, pan)
            add(4900 + 4600 * v, 0.0015, 0.23 * amp, 1.3, pan)
            cluster = min(1.5, cluster + 0.65)
        } else if u < 0.08 + 0.23 * level.y {
            // Air-in-water size/frequency analogy. Radius is cosmetic, in mm.
            let radius = 1.10 + 2.4 * v * v
            add(3270 / radius, 0.0016 + 0.0007 * radius, 0.095 * amp, 1.35, pan)
        } else {
            let f = 2400 + 6100 * v
            add(f, 0.0009 + 0.0022 * a, (0.08 + 0.05 * oil) * amp, 1.8, pan)
        }
    }

    private func echo(_ offset: Int) -> SIMD2<Float> {
        room[write >= offset ? write - offset : write + room.count - offset]
    }

    func render(left: UnsafeMutablePointer<Float>, right: UnsafeMutablePointer<Float>, frames: Int) {
        var i = 0
        while i < frames {
            if gain == 0, let next = pendingSeed { update(next) }
            if targetGain == 0 && gain == 0 {
                // Pausing freezes voices, while explicit mute discards stale tails.
                if clearAfterMute {
                    clearTails()
                    clearAfterMute = false
                }
                left.advanced(by: i).update(repeating: 0, count: frames - i)
                right.advanced(by: i).update(repeating: 0, count: frames - i)
                break
            }
            gain += min(gainStep, max(-gainStep, targetGain - gain))
            level += (target - level) * smooth
            scrape = scrape > 0.000001 ? scrape * scrapeDecay : 0
            cluster = cluster > 0.000001 ? cluster * clusterDecay : 0
            let common = random.noise()
            gust += gustSpeed * (common - gust)
            let motion = max(0.28, 1 + 6.2 * gust + cluster)
            let activity = level.x * motion
            untilBurst -= 185 * activity * level.w
            if untilBurst <= 0 {
                pop()
                untilBurst = -logf(max(0.000001, 1 - random.draw())) * rate
            }

            let fizz = 0.45 + 0.48 * level.z
            let volume = 0.143 * activity
            scrapeAttack = min(1, scrapeAttack + 260 / rate)
            let scuff = scrape * scrapeAttack
            var l = low.sample(0.72 * common + 0.69 * random.noise(), band, fizz, volume, scuff)
            var r = high.sample(0.72 * common + 0.69 * random.noise(), band, fizz, volume, scuff)
            fan += smooth*(fanTarget-fan)
            l += fan*(low.bass-low.room*0.35)
            r += fan*(high.bass-high.room*0.35)
            var j = 0
            while j < count {
                let grain = grains[j].emit(random.noise())
                l += grains[j].l * grain
                r += grains[j].r * grain
                if grains[j].remaining <= 0 {
                    count -= 1
                    grains[j] = grains[count]
                } else {
                    j += 1
                }
            }

            let dry = SIMD2<Float>(l, r)
            let early = echo(tap1)
            let tail = echo(tap3)
            let mix = dry + 0.13 * SIMD2(early.y, early.x) - 0.081 * echo(tap2) + 0.051 * tail
            room[write] = dry
            write = write + 1 == room.count ? 0 : write + 1
            left[i] = gain * mix.x / sqrtf(1 + mix.x * mix.x)
            right[i] = gain * mix.y / sqrtf(1 + mix.y * mix.y)
            i += 1
        }
    }
}

// MARK: - Platform transport

// Both queues are single-producer/single-consumer. A slab slot belongs exclusively
// to one queue, the main writer or the audio reader. No pool recycling via ARC.
final class FryingMailbox: @unchecked Sendable {
    private let available: CMSimpleQueue
    private let ready: CMSimpleQueue
    private let slots: UnsafeMutablePointer<FryingState>
    private static let capacity = 32

    init() throws {
        func queue() throws -> CMSimpleQueue {
            var q: CMSimpleQueue?
            let status = CMSimpleQueueCreate(allocator: nil, capacity: Int32(Self.capacity), queueOut: &q)
            guard status == noErr, let q else { throw NSError(domain: NSOSStatusErrorDomain, code: Int(status)) }
            return q
        }
        available = try queue()
        ready = try queue()
        slots = .allocate(capacity: Self.capacity)
        let blank = FryingState(surfaceC: 0, moisture: 0, evaporationGPS: 0, dripGPS: 0,
                                moltenFatG: 0, speed: 0, volume: 0, onPan: false, running: false, seed: 0)
        slots.initialize(repeating: blank, count: Self.capacity)
        for i in 0..<Self.capacity { CMSimpleQueueEnqueue(available, element: slots + i) }
    }

    deinit {
        slots.deinitialize(count: Self.capacity)
        slots.deallocate()
    }

    func post(_ state: FryingState) -> Bool {
        guard let slot = CMSimpleQueueDequeue(available) else { return false }
        UnsafeMutableRawPointer(mutating: slot).assumingMemoryBound(to: FryingState.self).pointee = state
        CMSimpleQueueEnqueue(ready, element: slot)
        return true
    }

    func consumeLatest() -> FryingState? {
        var packet: FryingState?
        for _ in 0..<Self.capacity {
            guard let slot = CMSimpleQueueDequeue(ready) else { break }
            packet = slot.assumingMemoryBound(to: FryingState.self).pointee
            CMSimpleQueueEnqueue(available, element: slot)
        }
        return packet
    }
}

// The source closure owns the DSP exclusively. The app only posts value packets.
final class FryingSource: @unchecked Sendable {
    // AVAudioEngine can raise an Objective-C exception at node creation when
    // the OS has no audio components (for example, a headless test sandbox).
    static var graphAvailable: Bool {
        func available(_ type: OSType, _ subtype: OSType) -> Bool {
            var d = AudioComponentDescription(componentType: type, componentSubType: subtype,
                componentManufacturer: kAudioUnitManufacturer_Apple, componentFlags: 0, componentFlagsMask: 0)
            return AudioComponentFindNext(nil, &d) != nil
        }
        return available(kAudioUnitType_FormatConverter, kAudioUnitSubType_AUConverter)
            && available(kAudioUnitType_Mixer, kAudioUnitSubType_MultiChannelMixer)
            && available(kAudioUnitType_Output, kAudioUnitSubType_HALOutput)
    }

    let mailbox: FryingMailbox
    let format: AVAudioFormat
    private let dsp: FryingDSP

    init() throws {
        guard let format = AVAudioFormat(standardFormatWithSampleRate: 48_000, channels: 2)
        else { throw NSError(domain: NSOSStatusErrorDomain, code: Int(kAudio_ParamError)) }
        self.format = format
        mailbox = try FryingMailbox()
        dsp = FryingDSP(sampleRate: format.sampleRate)
    }

    func node() -> AVAudioSourceNode {
        AVAudioSourceNode(format: format) { @Sendable [self] _, _, count, output in
            let buffers = UnsafeMutableAudioBufferListPointer(output)
            guard buffers.count == 2,
                  let l = buffers[0].mData?.assumingMemoryBound(to: Float.self),
                  let r = buffers[1].mData?.assumingMemoryBound(to: Float.self)
            else { return kAudio_ParamError }
            if let packet = mailbox.consumeLatest() { dsp.update(packet) }
            dsp.render(left: l, right: r, frames: Int(count))
            return noErr
        }
    }
}

/// Use a single main-thread owner. Playback is optional and independent of the worker.
final class FryingAudio {
    private var engine: AVAudioEngine?
    private var source: FryingSource?
    private var last: FryingState?
    private var retryScheduled = false

    func start() throws {
        if engine?.isRunning == true { return }
        stop()
        guard FryingSource.graphAvailable else {
            throw NSError(domain: "Gastronomica.Audio", code: 2,
                          userInfo: [NSLocalizedDescriptionKey: "System audio components unavailable."])
        }
        let graph = AVAudioEngine()
        let output = graph.outputNode.outputFormat(forBus: 0)
        guard output.sampleRate > 0 && output.channelCount > 0 else {
            throw NSError(domain: "Gastronomica.Audio", code: 1,
                          userInfo: [NSLocalizedDescriptionKey: "No audio output is available."])
        }
        let source = try FryingSource()
        let node = source.node()
        graph.attach(node)
        graph.connect(node, to: graph.mainMixerNode, format: source.format)
        if let last { _ = source.mailbox.post(last) }
        graph.prepare()
        try graph.start()
        engine = graph
        self.source = source
    }

    func update(_ state: FryingState) {
        last = state
        guard let source, !source.mailbox.post(state), !retryScheduled else { return }
        // Handle a suspended consumer without ever blocking its render thread.
        retryScheduled = true
        DispatchQueue.main.asyncAfter(deadline: .now() + .milliseconds(40)) { [weak self] in
            guard let self else { return }
            self.retryScheduled = false
            if self.engine?.isRunning == true, let state = self.last { self.update(state) }
        }
    }

    func stop() {
        engine?.stop()
        engine = nil
        source = nil
    }

    deinit { stop() }
}
