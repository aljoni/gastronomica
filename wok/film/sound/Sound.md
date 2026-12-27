# Breath of the Wok · procedural stereo track

[FilmSound.swift](FilmSound.swift) renders Foley from simulation observations and the camera edit. The soundtrack contains **no music, external samples or recorded kitchen audio**. Its levels and timbre are illustrative. It cannot measure acoustic power, infer flame behaviour or establish that a taste or aroma developed.

## Reproduce the mix

Run on Apple Silicon macOS with the Apple command line tools, Python 3, FFmpeg and ffprobe on the path. Supply the directory containing the **corrected** 60 Hz trial CSVs produced by [Trial.java](../../Trial.java) after the [head-exchange limit](../../Motion.md#the-coating-can-change-the-trajectory) was applied. Use the qualified states folder. Set `STATES` to that absolute path first. The rejected pilot has the same filenames and cannot be detected by file shape alone. The following commands run from the repository root and use a fresh output directory.

```sh
cd wok/film
OUT="$(mktemp -d)"
python3 -B edit.py "$OUT"
python3 -B sound/test_audio.py -v
STATES="${STATES:?Set STATES to the corrected states directory}" EDIT="$OUT/edit.csv" bash sound/render.sh "$OUT/sound.wav"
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

## Binding a mix to the corrected footage

The 20-shot edit runs 110 seconds, or 6,600 pictures and 5,280,000 samples per channel. Confirm the following input hashes in `sound-qa.txt` for this cut. The report beside the new WAV is authoritative for its digest, gain, measured loudness, true peak and moving-frame counts. Compiler and dither versions can affect the WAV digest.

| Input | SHA-256 |
|---|---|
| edit.csv | `0110c0944330984ad97bd311cc7f082453f303b15bb52be256acc547c2c030aa` |
| still.csv | `aea7e1b5f7a6c0ee8bce39f9002eb2c3028da31e6a1a49cbc10fc814459eea9c` |
| toss.csv | `1d8b1d31b1240fa30c041c329620668964890efbc4dd4d948bd3d0dd08d99c6b` |
| centre.csv | `68ffdfb9c3b8bf22733e7beea52e6853f1bc585d4de6a6c3614a05fd0af2e018` |

The sound engine reads each frame's `tick` as **absolute simulation seconds**, including preheating. Use the exact same CSV for picture and sound. Even a small change to a source time can move a scrape or landing within a fixed-length shot. After any edit, regenerate the WAV from the corrected recordings and verify the new report and both movie streams. Equal running time alone does not establish sync. Keep any later musical mix and its own sound reference separate from this procedural master.

The existing [stream checker](../../../stir/film/sound/check_av.py) accepts the WAV, movie and evidence output path. The [Apple media checker](../../../stir/film/sound/Seek.swift) accepts the edit, a fresh output folder and the movies. Its shot-boundary, midpoint and fade seeks work for this timeline. Its optional extra sample for the earlier films' stroke labels is unused.
