# Procedural cooking sound

Lab 0.3 also passes receiver evaporation rate and collected lipid to the existing synthesiser. Its timing, filtering and timbre remain illustrative. See [the strip adapter](StripRendering.md).

[The sound engine](../Sources/FryingAudio.swift) synthesises stereo sound from the current experiment. It uses no recordings, music or external libraries. The Java simulation owns the clock and all changes in the material. Audio is downstream of its observations and has no path back into the solver.

## Signals and assumptions

In 0.2, a second term responds to the medium’s vapour rate with a foam-dependent weight. A hot pool can still sizzle after the steak leaves. The film branch is silent at zero evaporation, even with melted lipid. The food branch is gated by contact. Background sound and the brief contact impulse are separate. No recording or validated acoustic model is used. The original audio measurements below describe 0.1. See [current tests](Verification.md).

The host posts a short `FryingState` packet to the macOS sound graph. Inputs are the temperature in °C and mobile water mass fraction of the pan-facing material, the sample's evaporation and drip rates in grams per **simulated** second, its current mass of liquid fat in grams, contact and transport flags, playback speed, gain and seed. The worker derives the two rates from the last one-second increment. They are sample totals. The location at which an individual bubble formed is unknown.

1. A smooth increase from 38 to 103 °C weights the wetness and loss signals. Water, evaporation, drip and liquid lipid use saturating square-root mappings with reference scales 0.55 wet fraction, 0.06 g/s, 0.025 g/s and 12 g. These are chosen for audible contrast. They have no experimental calibration. In particular, 38 °C is a control breakpoint, with no claim that a bubble nucleates there.
2. The resulting activity controls layered noise in several frequency bands. Two partially shared random fields give the steam hiss width. Irregular low-frequency modulation varies its intensity. Liquid fat increases brightness and the chance of sharp spatters. It cannot sustain strong sizzling alone when the surface dries. The simulation gives fat melted **inside** the food. Sound does not imply that any of that fat reached the pan.
3. A variable-rate stochastic pulse process generates small crackles, damped bubbles and occasional two-band pops. Sharp events briefly increase the probability of nearby bursts. Up to 32 voices can overlap. The lower bubble band uses a synthetic radius of about 1.1–3.5 mm and an inverse-radius frequency near 3,270 Hz for 1 mm. This is a scale analogy to air bubbles in water at atmospheric pressure. Gastronomica has no bubble radius measurement for frying.
4. Contact excites a short scuff and three damped modes. Removal gives a softer transient. The activity decays as the sample leaves the pan. Quiet filtered air, three short early reflections, stereo panning and a soft peak limiter complete the mix. These details are cosmetic. The sound does not model local room geometry, pan metallurgy or pressure propagation.
5. Controls approach their target with a 69 ms time constant. Gain traverses its full range in about 12 ms, including a mute on pause. Simulated time compression affects the density of events, with a cap above 12×. Frequencies stay in real time. The audio clock cannot speed up scientific processing.

The distinction between different kinds of cavity collapse and rupture follows the [AIP description of deep-frying experiments](https://publishing.aip.org/publications/latest-content/sizzling-sound-of-deep-frying-reveals-complex-physics/). The bubble oscillators take inspiration from [Zheng and James, *Harmonic Fluids*](https://research.cs.cornell.edu/HarmonicFluids/) and the [Minnaert relation](https://essay.utwente.nl/69555/1/beek_MA_ELAN.pdf#page=8). The engine has no resolved fluid field, calibrated sound pressure or acoustic validation. Never use its sound to establish food safety.

## Threading and reproducibility

Call `FryingAudio.start()`, `update(_:)` and `stop()` from one main-thread owner. Audio Unit availability is checked before creating the graph. The app may continue silently if this service fails. The [AVAudioSourceNode](https://developer.apple.com/documentation/avfaudio/avaudiosourcenode) generates 48 kHz non-interleaved stereo Float32 samples. Its callback owns the DSP and reads complete value packets. Two [CMSimpleQueue](https://developer.apple.com/documentation/coremedia/cmsimplequeue-api) instances circulate 32 preallocated packet slots in opposite directions. Each queue has one writer and one reader. A full mailbox schedules a main-thread retry of the latest state. The consumer reads at most 32 entries per block, keeping the newest. Fast successive input changes may therefore coalesce.

The [render path](https://developer.apple.com/documentation/avfaudio/building-a-signal-generator) uses preallocated oscillator and delay storage. It performs no explicit locks, file I/O, memory allocation, UI dispatch or calls to Java. The generator uses a local seeded xorshift sequence. With the same seed, sample rate, build and control packets at the same sample offsets the offline generator reproduces the same output across block sizes. Live hardware scheduling can shift the packet offsets. A scientific checkpoint excludes the sound graph, so restored audio need not match a past recording sample-for-sample.

## Verification

From the project directory on Apple Silicon, compile the [test program](../Tests/SoundTests.swift) independently with the system toolchain.

```sh
mkdir -p build
swiftc -O -swift-version 5 -target arm64-apple-macos14.0 \
    Sources/FryingAudio.swift Tests/SoundTests.swift -o build/sound-tests
build/sound-tests
build/sound-tests --wav build/control-sweep.wav
```

The optional WAV is a **synthetic control sweep** to audition the sound design. It has no status as a simulated experiment. Tests do not start speaker playback, use a microphone or change the system volume. The actual AVAudioEngine test uses manual offline rendering. It reports a skip where the OS cannot expose its audio components.

On the M2 Max with Swift 6.4.4, macOS 27.2 and optimisation enabled, all 17 checks passed, including an offline AVAudioEngine render, 20,000 concurrent packet transfers, pause and mute transitions, parameter sensitivity, stereo and peak bounds. Seven timed passes after one warmup rendered four seconds of 48 kHz stereo in 256-frame blocks under a high-activity 16× control setting. Median synthesis time was 4.40 ms (4.19–4.63 ms), about 0.11% of a single real-time budget. These are elapsed DSP timings. They exclude device latency, hardware conversion, UI, GPU, physics and operating-system scheduling overhead outside the measured loop. No speaker fidelity or latency measurement is claimed.
