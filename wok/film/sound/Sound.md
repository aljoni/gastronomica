# Breath of the Wok · procedural stereo track

[FilmSound.swift](FilmSound.swift) renders Foley from simulation observations and the camera edit. The soundtrack contains **no music, external samples or recorded kitchen audio**. Its levels and timbre are illustrative. It cannot measure acoustic power, infer flame behaviour or establish that a taste or aroma developed.

## Reproduce the mix

Run on Apple Silicon macOS with the Apple command line tools, Python 3, FFmpeg and ffprobe on the path. Supply the directory containing the 60 Hz trial CSVs produced by [Trial.java](../../Trial.java). Set `STATES` to that absolute path first. The following commands run from the repository root and use a fresh output directory.

```sh
cd wok/film
OUT="$(mktemp -d)"
python3 -B edit.py "$OUT"
python3 -B sound/test_audio.py -v
STATES="$STATES" EDIT="$OUT/edit.csv" bash sound/render.sh "$OUT/sound.wav"
cat "$OUT/sound-qa.txt"
```

Each row of [the cut list](../edit.py) selects a source or a pair separated by a vertical bar, a simulation time in seconds, a camera view and an editorial gain. This edit uses `still.csv`, `toss.csv` and `centre.csv`. There are 800 stereo sample frames for every picture at exactly 60 fps. Time compression or expansion determines which observations are sampled. The audio oscillators and filters continue at 48 kHz. Changes in gain, source weights and perspective are smoothed. Two-panel shots favour the corresponding left and right channels with crossfeed. A held observation sustains the frying texture while vessel and tool motion subside.

## From observations to sound

- [Lab's FryingDSP](../../../labs/macos/Sources/FryingAudio.swift) receives the area-weighted mean steel temperature as a heat cue, water mass divided by total parcel mass, the aggregate evaporation rate and oil inventory. The steel average is a proxy for the much less uniform contact temperatures. Gain scales with the square root of the fraction of pieces in direct contact. Sampled fields interpolate between adjacent observations except across loading.
- During a sweep, recorded blade-centre motion while the tip is down drives filtered friction noise and damped metal resonances. Tool position relative to the camera target and yaw adjusts stereo placement. Movement across the withdrawal interval never counts as a scrape. A cut into a moving pass can excite the attack.
- Filtered air follows absorbed power. Translation and pitch differences drive vessel handling. Changes in the oil's mass-weighted radius control a softer wash. Increasing contact during movement contributes a short recovery accent. These global proxies do not locate every droplet or distinguish a blade release from an airborne re-entry. No force waveform is available. A low bed of diffuse room air continues through cuts.
- All noise uses repeatable seeds. Resonance frequencies, relative levels, spatial spread, a linked soft knee and fades are production choices. The picture and sound renderers never feed back into the solver.

## Checks

[Five synthetic control tests](test_audio.py) verify byte-repeatability of the generated floating samples, stereo distinction, tool attack and suppression, held observations, heat and moisture response, contact weighting, source routing, oil and vessel response, and rejection of malformed records. [The finishing pass](finish.py) verifies exact sample counts, measures the full output with FFmpeg's EBU R128 meter, applies a single gain targeting −18.5 LUFS with a −2.2 dBTP cap, then dithers to 24-bit PCM and checks the result again. A new WAV and its matching QA text are written together. The report includes the tool versions and input hashes.

Two independent runs with Apple Swift 6.4.4 and FFmpeg 9.0.2 regenerated identical edit, PCM and QA files when using identical basenames. A different compiler, platform or dither implementation may change the hash.

| Reference | Result |
|---|---|
| 20 shots over 110 seconds | 6,600 picture frames, 5,280,000 samples per channel |
| Moving blade / moving vessel | 646 / 1,166 picture frames in the selected edit |
| Stereo mix | −18.5 LUFS integrated, 8.2 LU range, −4.6 dBTP |
| Edit SHA-256 | `0110c0944330984ad97bd311cc7f082453f303b15bb52be256acc547c2c030aa` |
| PCM WAV SHA-256 | `243258f56523a5cb8585720a0f14028e5850c7127a9e842f5da858548ad19627` |

A separate 320 kbit/s AAC audio-only trial decoded to the same sample count. Across 219 active one-second channel windows the maximum lag was zero samples and minimum correlation 0.98745. This checks the candidate soundtrack. Finished movies require their own verification. The existing [stream checker](../../../stir/film/sound/check_av.py) accepts the WAV, movie and evidence output path. The [Apple media checker](../../../stir/film/sound/Seek.swift) accepts the edit, a fresh output folder and the movies. Its shot-boundary, midpoint and fade seeks work for this timeline. Its optional extra sample for the earlier films' stroke labels is unused.
