# Producing Breath of the Wok

**110 seconds · 6,600 progressive frames · 3840 × 2160 · 60/1 fps**

The film uses the revised [recordings](../expected/inputs.sha256). The edit is shared by both editions. Frame 6060 begins a nine-second closing card, the only editorial difference in the picture. A continuous, original-speed musical performance enters at film second eight. All cooking and handling cues are synthesised from the revised data. No external music is required for the experiment or the original edition.

> **Known visual limitation.** Minor reflection flicker remains visible in the approved cut. Its precise cause is unresolved. The before and after measurements isolate a reduction in sampled pulses. They cannot identify the remaining cause. No reflected-light, colour or sound effect enters a physical update. [Retained diagnostics and independent endpoint inspection](diagnostics/README.md)

## Recreate the picture and sound

Use a fresh production root on a spacious disk. The clean [science run](../README.md) places `states` in that root. The native pipeline requires Apple Silicon, Metal, Xcode Command Line Tools, macOS fonts Baskerville and Avenir Next, Python with NumPy, FFmpeg with VideoToolbox and ffprobe. The production host had an M2 Max, Swift 6.4.4 and FFmpeg 9.0.2. Allow 120 GB for temporary video, checks and both editions. The commands below run from the source root. Set `ROOT` to the absolute study directory and set `TRACK` only to the matching local demo MP3. The tools refuse to replace completed movies. Start each reproduction in a new folder.

```sh
export ROOT=/tmp/wok-study
export PY="$(command -v python3)"
export STATES="$ROOT/states" CACHE="$ROOT/build/metal" EDIT="$ROOT/build/edit.csv"
mkdir -p "$ROOT/deliverables/Original" "$ROOT/deliverables/Musical" "$ROOT/verification"
python3 wok/film/edit.py "$ROOT/build"
bash wok/film/build.sh
"$PY" -B wok/film/SceneProbe.py
"$PY" -B wok/film/flicker.py "$ROOT" "$CACHE" "$ROOT/diagnostics"
python3 -B wok/film/sound/test_audio.py -v
dry="$ROOT/deliverables/Original/Breath-of-the-Wok.wav"
bash wok/film/sound/render.sh "$dry"
if test -n "$TRACK"; then
    "$PY" -B wok/film/mix.py "$dry" "$TRACK" "$ROOT/deliverables/Musical/Breath-of-the-Wok-Musical.wav"
fi
bash wok/film/picture.sh "$ROOT"
bash wok/film/assemble.sh "$ROOT"
bash wok/film/covers.sh "$ROOT"
```

[picture.sh](picture.sh) builds the shared body once and both end-card possibilities. [assemble.sh](assemble.sh) writes only editions with sound references. Inspect the diagnostic sequences before the full render. The diagnostic file uses 10 consecutive 48-frame segments at film framing followed by a separate exact repetition test. The comparison colours use an interpolated diagnostic ramp. Matrix and lens operations are in [SceneRender.swift](SceneRender.swift) and the [shared finish pass](../../stir/film/Finish.metal). See [scene registration](Scene.md) and the [cue generator](edit.py) for the camera, aperture, fade, source seconds, colour mode and audio send of every shot.

| Film seconds | What the picture samples |
|---|---|
| 0–17 | Empty shell and the two equal-power distributions, both followed to experiment second 60 |
| 17–31 | Oil from 86 s, loading at 90 s and gravity-driven settling |
| 31–50 | Blade sweep, imposed vessel motion, support loss and return |
| 50–69 | Piece temperatures, face changes, abrupt blade withdrawal at 190.25 s and moisture |
| 69–74 | A slow look at part of a three-hertz burst. At most 25 of 91 pieces are in flight in this excerpt |
| 74–86 | Rest and combined treatment at common experiment times. Contact is time on a shell footprint, which can be wetted |
| 86–101 | The two final extremes from the combined run, then the aroma limitation |
| 101–110 | Credits, experimental warning, AI acknowledgement and final fade |

[Titles.swift](Titles.swift) obtains values from the samples. The trace selects the minimum and maximum final mass-weighted piece temperatures automatically and samples each at 1 Hz since loading. The corrected run selects beef 52 at 10.6 °C and pepper 51 at 83.7 °C. The scale extends to 100 °C. The two exemplars are extremes selected after the run. [Source points](../expected/trace-evidence.csv) and [contact evidence](../expected/motion-evidence.csv) accompany the plots. Cue ticks are absolute simulation seconds except on the history graph, whose x-axis is explicitly time since loading. A turn count can change in a single integration interval. Do not infer a resolved angular trajectory. The end result is a numerical demonstration with no food safety use.

## Temporal repair

The first cut had strong, camera-dependent sparkle. Repeating the same frame returned identical bytes. The noise field was seeded but sampled without mipmaps and the high-frequency slope field was fed directly to a narrow reflected-light response. The bead lookup used a binary activation rule. Raster coverage sampling alone did not adequately sample those features.

The new path builds mip levels once, samples geometry at the covered sample positions, limits unresolved surface slopes by the projected texture footprint, broadens the GGX response according to screen-space normal variance and filters the projected studio window. Each bead retains its level-zero cell identity. Coverage and glint roll off with its projected size and the continuous wetting signal. These changes live in the wok renderer and [Footprint.metal](Footprint.metal). Both analytic lights and the studio reflections remain active. The camera, focus pass, exposure curve and 20-shot EDL are unchanged. There is no temporal accumulation, interpolated output frame, post-render deflicker or retiming.

[flicker.py](flicker.py) streams native P210 before compression. Every third pixel in each dimension in the middle 90% by 60% is sampled. A pulse is a local luma extremum more than 10% of the legal excursion from **both** adjacent pictures. The comparison below holds the original state files fixed, changing only the shader and sampling. Counts are per million sampled pixel triples, rounded. The same camera and 4× sample count were used for each pair.

| Segment | First frame | First renderer | Revised renderer |
|---|---:|---:|---:|
| Steel | 392 | 238 | 95 |
| Oil | 1050 | 3,828 | 450 |
| Loading | 1410 | 1,933 | 89 |
| Macro | 1704 | 3,425 | 1,817 |
| Sweep | 2000 | 14,174 | 7,526 |
| Tilt | 2250 | 24,302 | 20,561 |
| Landing | 2840 | 50,136 | 46,275 |
| Turning | 3410 | 5,535 | 3,305 |
| Burst | 4230 | 13,730 | 9,071 |
| Matched comparison | 4930 | 159 | 5 |

Pulse counts decreased in all ten samples. The fraction of bright pixels in the oil test stayed near 1.4% and the matched comparison retained 2.29% versus 2.34%. Pulses also count real moving edges. In particular, landings can remain visually busy. There is no claim of zero flicker. Each renderer reproduced six identical copies of frame 1744. A third pass used the corrected recordings before the full render. Only the two original-input passes isolate shading from changes in motion and oil.

## Music and licences

[MM3023, Incidental Tune](https://hkmusicminiatures.com/2025/03/22/mm3023/) is performed by **The Gong Strikes One** in *Hong Kong Music Miniatures (Demo Performances)*. Lee King Chi plays steel-stringed zheng, Tong Hoi Wun pipa, Kong Chan dizi and Nero Lee erhu. The [project's dedication and copyright guidelines](https://hkmusicminiatures.com/public-domain-dedication-statement-with-copyright-guidelines/) dedicate the composition under CC0 and give separate permission for commercial reuse and remixing of the demonstration track. The recording is credited under that permission. No music file is included in the source tree.

The supplied `3-25-3023.mp3` has local SHA-256 `2b3580b87345f7c094e6707a8ee8849a7b7ecbd653b35beb02e8edf326b8e01e`. Its download domain, catalogue and embedded album, disc 3, track 25 and numerical title agree. This is a local integrity fingerprint. No publisher checksum was available. Strict decode returned 4,746,240 stereo frames at 48 kHz, 98.880 s from a 320 kb/s MP3. Audio is neither time stretched nor pitch shifted. Use the complete recording, including its quiet onset and tail, from sample 384000 through 5130239. MM3023 stops at 106.88 s. The last 3.12 s carry the quiet procedural tail.

[The procedural mix](sound/Sound.md) measures −18.5 LUFS integrated and −4.0 dBTP. [mix.py](mix.py) sets music gain to −3.7 dB and eases down another 1.4 dB during handling. Effects drop by 3 dB under the music and recover 2.25 dB during that action. A common +0.2 dB trim precedes triangular dither to stereo 24-bit PCM. The result measures −16.8 LUFS and −2.9 dBTP. These WAV files are lossless mix exports. A PCM export cannot recover detail lost in the source MP3.

## Encoding and verification

Each native Metal picture goes to ProRes 422 HQ, 10-bit 4:2:2, and separately to H.264 High 5.2, 4:2:0, target 96 Mb/s, maximum request 135 Mb/s and GOP 120. The hardware encoder determines actual bitrate. The video timebase is 60,000. The tracks are BT.709, progressive and video range. Joining the common picture and the separate credit tails copies video packets. Audio is 48 kHz stereo 24-bit PCM on the masters and AAC at a requested 320 kb/s on the MP4s. The UHD sources do not depend on smaller viewing copies.

```sh
for name in Player Seek; do
    case "$name" in
      Player) src=stir/score/Player.swift ;;
      Seek) src=stir/film/sound/Seek.swift ;;
    esac
    xcrun swiftc -O -parse-as-library "$src" -o "$ROOT/build/$name"
done
for kind in Original Musical; do
    for check in mp4 master seek play-mp4 play-master; do
        bash wok/film/verify.sh "$ROOT" "$kind" "$check"
    done
done
"$PY" wok/film/InspectEnds.py "$ROOT"
# Additional strict diagnostic. The two approved H.264 tails fail the last-frame identity test.
python3 wok/film/Compare.py "$ROOT"
```

When reproducing only the original use `Original` alone and skip the two-edition comparison. Each native seek run needs a fresh evidence directory. The critical checks are full FFmpeg decode, all timestamps and durations, parent WAV agreement, activity-gated channel correlations, true peaks, end fades, AVFoundation audio decoding and exact frame seeks, normal speed AVPlayer playback with per-instance muting and sampled UHD buffers. Automated playback checks do not certify subjective quality on every display or speaker.

Conceived and directed by Alex Nicholson. Developed and produced with substantial AI assistance from ChatGPT and OpenAI Codex.
