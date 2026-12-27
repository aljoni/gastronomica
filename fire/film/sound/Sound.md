# Hearing the experiment

The only sound sources are Lab’s filtered noise, procedural grains, room reflections and a few short handling sounds synthesised for the film. There is no score, recorded performance, sample library, microphone input or downloaded audio.

## Rebuild

On Apple Silicon macOS, use Apple command line developer tools, Python 3, FFmpeg with the EBU R128 filter, and FFprobe. No audio device is required. From the film directory after creating the recordings and timeline, run

```sh
bash sound/render.sh
```

This compiles `sound/FilmSound.swift` with the unmodified `labs/macos/Sources/FryingAudio.swift` in the same checkout. Set `LAB` to the absolute path of that Lab directory if building outside the tree. An optional argument specifies the directory containing the timeline and states. A successful build writes `sound/mix.wav` and `sound/qa.txt` under that directory. The script replaces those derived files only after checking the new mix.

## What drives the sound

The offline render follows the earlier cinematic pipeline’s 60 Hz control rate and Lab’s `FryingDSP`. Each frame selects an integer second from the experimental recordings. Both synthesisers advance continuously at 48 kHz, including across cuts. Each picture frame contributes exactly 800 stereo sample frames. A held observation sustains its texture. Speed ramps never change resonator pitch.

| Unquoted CSV | Columns consumed |
|---|---|
| `edit.csv` | Consecutive zero-based `frame`, `src` equal to `control`, `split` or `pair`, simulated `tick` in seconds, optional editorial `send` from 0 to 1 |
| `states/control.csv` and `states/split.csv` | Unique second `t`, matched `on` and `turned` flags and `panC`, contact temperature `contactC` in °C, contact mobile water fraction `mobile`, evaporation `evapGps` and drainage `dripGps` in g/s, molten lipid inventory `fatG` in g |

The contact temperature drives the rise in frying activity. The mobile fraction and positive rates modulate hiss and the density of small stochastic bursts. Molten fat weights the brighter grains. This uses the retained liquid lipid observation and does not assume the lipid has drained out. Off the pan, contact sizzling falls away with Lab’s smoothing and reflections. No separate boiling pan pool is inferred.

A held initial frame establishes the room. The first advancing on-pan frame cues placement. A changed supporting face cues a brief scuff and damped impact. Lifting produces a softer contact sound. These cues use recorded event flags and the local wetness control. They are editorial foley. The individual pops, resonator frequencies, timing envelope and stereo positions are not measured acoustic events. The view of two experiments uses two seeded textures with a left bias for the control and a right bias for the split specimen. It does not represent two steaks in one pan. In a single view, the selected recording is centred. Gain and perspective slew across edits. The acoustic perspective represents each specimen as a whole and cannot locate a particular cell by ear.

## Verification

The offline tool rejects missing seconds, duplicate ticks, non-finite controls, mismatched pan conditions or turns, invalid sends and timeline discontinuities. It checks that the stereo float intermediate contains exactly the expected samples. A stereo-linked soft knee reduces the influence of occasional spatters above 0.105 full scale. FFmpeg measures the complete programme and applies a single gain targeting −18.5 LUFS, constrained by a −2.2 dB true-peak ceiling before quantisation. The resulting signed 24-bit PCM is checked independently for format, sample count, loudness and true peak. The generated `qa.txt` records measurements, event frames, build tools and input/output digests. AAC in the delivery file is a separate lossy encode. None of these checks validates physical sound pressure, real-world cooking or food safety.
