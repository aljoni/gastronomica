# Hearing material movement

**Gastronomica · Breaking Apart** and **The Art of Scrambling** use the same procedural audio system. There is no music, pre-recorded sound, metronome, microphone, network access or requirement for an audio device. All sonic parameters are presentation choices. They convey changing activity and motion without claiming measured sound levels or inferred utensil forces.

## Reproduce either soundtrack

From this branch’s `stir/film` directory on Apple Silicon macOS, use command line developer tools, Python 3 and FFmpeg with ffprobe and the EBU R128 meter. Run the experiment recorder and generate the picture timelines first. Each render reads the frame count from its edit. No hard-coded film duration is used.

```sh
python3 -B sound/test_audio.py -v
bash sound/render.sh mince
bash sound/render.sh egg
```

The optional second argument to `render.sh` is the path of an alternative film directory containing the edit and states. `LAB` may point to the same checkout’s `labs/macos` directory if the sound source files are moved. The process replaces only the selected study’s generated WAV and measurement report after verification. Copy prior renders to a different directory if keeping alternatives.

| Derived file under `sound/` | Contents |
|---|---|
| `mince.wav` or `egg.wav` | 48 kHz stereo 24-bit PCM, 800 sample frames per 60 Hz picture |
| `mince-qa.txt` or `egg-qa.txt` | Duration, moving blade frame counts, treatment energies, sample peak, EBU measurements, compiler, FFmpeg and SHA-256 digests |

## From measurements to sound

Each `edit-<study>.csv` row supplies `frame`, `src`, `tick` in simulated seconds, `yaw` in radians, camera target `x,z` in mm and an editorial send `send` in [0,1]. Each voice follows one recording in `states/<study>-{still,pulse,often}.csv`. The edit and camera sample the same 0.1 s records at each film frame. Continuous controls interpolate, and the discrete blade flag follows the preceding observation. The held comparison frames sustain the recorded kitchen texture. They do not create new tool motion.

1. **Cooking.** Lab’s unchanged `FryingDSP` produces filtered kitchen air, bursts of cooking noise, short stochastic grains and room reflections. At the once-per-frame control update, `contactC` is the lower-face temperature in °C, `moisture` is water mass per unit wet mass, `evapGps` and `dripGps` are g/s and `moltenG` is molten lipid mass in g. Only positive loss rates contribute. This uses bulk moisture as an audible wetness proxy. Retained molten lipid need not have escaped. Fragments share one sound perspective within each treatment. The continuous kitchen output is weighted by the square root of the contact-area ratio (`contactMm2` divided by its initial value), capped at unity and smoothed.
2. **Stirring.** A moving blade creates filtered friction and briefly excites three damped responses around 162, 498 and 1,487 Hz. Its leading-edge centre speed derives from differences in `bx,bz` (mm) across adjacent contact samples. Airborne returns are excluded using `blade` and clearance `by` in mm. The blade voice decays when the camera holds a state. A short look across three film frames on either side handles repeated rounded ticks. The scrape brightens with lower moisture, lower-face heat colours the rub, and `speedMmS` of the material weights its strength. The blade’s projected displacement along the camera-right vector gently pans each stroke. None of these settings determines any mechanical, thermal or chemical variable.
3. **Editing.** Seeding is fixed per treatment and common across foods. Three synthesisers run continuously on the presentation clock, including during cuts. Sounds do not change pitch with the experiment’s time compression. A solo shot uses the selected treatment. In paired views, the still trial favours the left and the frequent trial the right, with crossfeed. The curves also smooth cuts, gain and perspective. The comparison presents two independent experiments.
4. **Finishing.** A low-level stereo bed of softly filtered air covers cold holds. A stereo-linked soft knee at 0.105 full scale softens isolated spatters. The head and tail fade over about 0.67 and 1.5 s. A single static gain aims for −18.5 LUFS integrated subject to −2.2 dBTP before dither and quantisation. Separate loudness matching of each short means their absolute playback levels are unsuitable for comparing acoustic output between physical foods.

## Checks and limits

The five unit tests use isolated synthetic controls. They verify food-name independence, repeatable stereo output and fades, matching of blade movement to support, no-tool comparisons, the effects of contact area, temperature and available water, and rejection of malformed data. These fixtures are never mixed into the films. The renderer requires continuous observation times, matched plate temperature histories, the right study, non-negative inventories and finite inputs. It rejects mismatched sample counts and unexpected levels. The final WAV is independently probed for duration and format and re-metered for loudness and true peak. AAC delivery audio requires a separate post-encode check.

## Checking the mastered films

`check_av.py` uses NumPy and FFmpeg with VideoToolbox, plus ffprobe. `Seek.swift` uses Apple AVFoundation on macOS. Set `MOV` and `MP4` to a study’s archival master and delivery file. Run the following from `stir/film`. Repeat with `study=egg` and the second film’s paths. The native tool needs a fresh destination each run. A fresh evidence folder also protects earlier FFmpeg reports with the same filenames.

```sh
study=mince
folder="qc/$study"
mkdir -p "$folder" cache
python3 -B sound/check_av.py "sound/$study.wav" "$MOV" "$folder"
python3 -B sound/check_av.py "sound/$study.wav" "$MP4" "$folder"
xcrun swiftc -parse-as-library -O -module-cache-path cache sound/Seek.swift -o cache/seek
cache/seek "edit-$study.csv" "$folder/native" "$MOV" "$MP4"
```

The first check validates track formats, every picture PTS and duration at exact 60/1, complete decode, endpoint brightness, full-scale clipping, true peak at or below −1 dBTP and a quiet 50 ms at both audio ends. PCM in the MOV must equal the reference samples. Both channels are independently correlated against the WAV in one-second windows with reference levels of at least −55 dBFS and duration of at least 250 ms. Required zero-lag correlation is above 0.96 and absolute peak lag at most one sample. The JSON reports list every window, including those below the correlation gate. Murmur3 frame fingerprints identify consecutive repeated images for inspection. An intentional hold or near-black frame can repeat. File checksums use SHA-256.

AVFoundation separately tests exact UHD seeks at the first and last frames, near the fades, at shot boundaries, at shot midpoints and near the nominal centre of a scheduled stroke in the selected trial where available. It decodes all stereo sample buffers, checks source PTS continuity within one sample frame and writes one-second level summaries. These exact-time image samples support perceptual review. They do not measure display refresh performance. The native reader retains compatibility with the macOS 14-era AVAssetReader interface and may produce deprecation warnings on newer SDKs.

## Interpretation

A sampled trajectory can miss a brief stroke, particularly during highly accelerated cuts. Smoothing, grain rate, contact resonance, air and perspective are illustrative. The bed has no microphone model, acoustically resolved boundary pressure or measured individual bubble events. These checks establish software behaviour only. Gastronomica is an experimental model and cannot assess food safety or suitability for consumption.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.
