# Two studies, four edits

**Gastronomica · Mechanical transformation and stirring**

Conceived and directed by Alex Nicholson. Developed and produced with substantial assistance from ChatGPT and OpenAI Codex across research, software, verification, documentation and cinematic production.

Each film begins with the same three treatments in a single simulated food. The camera can leave one treatment and enter another. The time of day in the edit has no bearing on reaction rates. The food retains its own experiment clock throughout. The rows in the edit CSV identify the treatment, simulated time, view, camera, audio send and title for each presentation frame. The only new inputs for the musical editions are the two supplied performances and editorial decisions.

| Cut | Duration | Frames | Recorded timeline | New pictures | Music file starts |
|---|---:|---:|---:|---:|---:|
| Breaking Apart · kitchen | 86 s | 5,160 | 0–318 s | Original | None |
| The Art of Scrambling · kitchen | 86 s | 5,160 | 0–240 s | Original | None |
| Breaking Apart · Bach | 120 s | 7,200 | 0–318 s | 2,520 | 3 s |
| The Art of Scrambling · Chopin | 112 s | 6,720 | 0–240 s | 2,040 | 4 s |

All four cuts use 3840 × 2160 progressive frames at 60/1 fps. The original films were previewed at 960 × 540 with one in four frames sampled. Contact sheets were also rendered before the final pass. A low view that let the rim obscure the action was revised before production. Separate native probe images expose all nine field views. See [Art](../film/Art.md) for interpolation and [Findings](../Findings.md) for interpretation. Filament shape, curd detail, gloss, steam, sound and optical focus are procedural. The geometry follows recorded parcels. Modelled links are a coarse connectivity measure. Neither films nor numerical results are suitable for assessing food safety or suitability for consumption.

## Editorial choices and source integrity

The musical cuts keep every original pre-credit picture in order. Both replace the eight-second end card with an eleven-second card containing the composition, performer, project, recording status, existing limitations, safety disclaimer and AI credit. The edit adds an endpoint table to each film. Wider views reveal the blade and close-ups inspect the food before the final comparison. The [sound report](Audio.md) explains the retained kitchen track, timings, fader moves, performance attribution and stereo mastering. The [cover notes](posters/README.md) identify the exposures used for each thumbnail.

The join procedure matters. A first time-based FFmpeg concat trial produced 7,191 and 6,714 pictures despite correct nominal durations. Its packet timings had gaps at cuts. These exports failed the frame gate. The final method advances two independent readers, one packet per picture in the edit. Every ProRes frame is independently decodable. [weave.c](weave.c) validates source PTS, codec and keyframe flags, hashes each compressed picture, interleaves unmodified 24-bit PCM and checks final counts. [mux.py](mux.py) reads the assembled movie back with a separate FFmpeg process and compares every compressed packet SHA-256 with the table. No audio or video is decoded and encoded again to create this master. Only the newly rendered shots receive a first ProRes encode. The delivery copy is a single H.264 encode from that master. The two original films used parallel encoders from their native P210 feed.

## Reproduction on Apple Silicon

The numerical recordings are independent of these tools. Use the [study instructions](../README.md) to generate or unpack them. Work from `stir` in a fresh source folder, with the six studies in `film/states` (or a symlink to them). Tested on M2 Max using macOS, the Swift compiler, Clang, Core Text, Metal, AVFoundation, Python with NumPy, FFmpeg 9.0.2 and matching libav headers and libraries. Exact encodes and font rendering can depend on Apple frameworks. Use a fresh destination and allow ample working space. The video assets require well over 90 GB together. Keep the original music-free masters and WAVs available for exact comparisons. No music is fetched by these scripts.

Set `ROOTDIR` to an absolute, fresh working folder on a disk with sufficient space and `FLACS` to the folder containing the two authorised source files. Set `AV` to the installed FFmpeg prefix containing `include` and `lib`. Use Bash. Stop on failure and inspect any mismatch.

```bash
set -euo pipefail
export PY=$(command -v python3)
export LAB="$(cd ../labs/macos && pwd)"
work="$ROOTDIR/assembly"
dst="$ROOTDIR/originals"
mkdir -p "$dst" "$work"
python3 -B film/edit.py
bash film/build.sh
bash film/probe.sh
python3 -B film/sound/test_audio.py -v
for n in mince egg; do bash film/sound/render.sh "$n"; done
bash film/preview.sh "$ROOTDIR/previews"
```

Review the original previews first. If identical source masters and PCM are available, point `dst` to those masters and use the original WAVs with their QA text under `film/sound`. Otherwise run the master pass. The mix checks known PCM hashes and will stop on a different input.

```bash
bash film/master.sh "$dst" "$ROOTDIR/logs" mince egg
python3 -B score/verify_flac.py "$FLACS" "$work"
export BACH="$FLACS/Goldberg_Variations_BWV_988_09_Variatio_8_a_2_Clav.flac"
export CHOPIN="$FLACS/Chopin_-_Waltz_No._6_in_D-flat_major,_Op._64,_No._1_'Minute'_(Olga_Gurevich).flac"
studio="$work/studio"
python3 -B score/cut.py "$studio"
python3 -B score/prepare.py "$studio"
bash "$studio/build.sh"
python3 -B score/Audio.py mince "$BACH" "$studio" "$work/mix"
python3 -B score/Audio.py egg "$CHOPIN" "$studio" "$work/mix"
clang -Wall -O3 -I"$AV/include" -L"$AV/lib" score/weave.c \
  -lavformat -lavcodec -lavutil -o "$studio/cache/weave"
xcrun swiftc -parse-as-library -O -module-cache-path "$studio/cache" \
  score/Player.swift -o "$studio/cache/play"
xcrun swiftc -parse-as-library -O -module-cache-path film/cache \
  film/sound/Seek.swift -o film/cache/seek
bash score/posters/render.sh "$ROOTDIR/posters"
```

Review the new title cards and camera placements using the matching shots CSV. For example, the renderer accepts a comma-separated list of zero-based frame numbers in the second argument. Its raw stream is P210 little-endian with limited-range Rec.709 samples.

```bash
for n in mince egg; do
  ids=$(awk -F, 'NR>1 && $7==-1 {printf "%s%d", (k++?",":""),int(($2+$3)/2)}' "$studio/shots-$n.csv")
  (cd "$studio" && SAMPLES=4 cache/film 1280 "$ids" 0 1 "$n") |
    ffmpeg -v error -n -f rawvideo -pix_fmt p210le -s 1280x720 \
      -color_range tv -colorspace bt709 -i - -vf 'scale=640:360,tile=2x3' \
      -frames:v 1 -q:v 2 "$ROOTDIR/$n-check.jpg"
done
```

After inspection, render the new shots, assemble losslessly, encode and verify. Supply a fresh output location per run. Production includes diagnosis scripts that will refuse to overwrite earlier verification folders.

```bash
for n in mince egg; do
  target="$ROOTDIR/$n"
  bash score/inserts.sh "$studio" "$target/.picture" "$n"
  for op in master verify delivery; do
    bash score/conform.sh "$n" "$dst" "$work" "$target" "$op"
  done
  for op in native decode-master decode-mp4 play-master play-mp4; do
    bash score/check.sh "$n" "$work" "$target" "$op"
  done
done
```

## Verification boundaries

- [check_av.py](../film/sound/check_av.py) compares each packet PTS and duration to the exact 60 Hz sequence. It requests full VideoToolbox decode and records every decoded frame digest. Repeats near fade-to-black are logged. It decodes both channels, compares PCM with the reference and measures peak, R128 loudness, one-second time offsets, edge levels and picture fades.
- [Seek.swift](../film/sound/Seek.swift) independently opens the movies in AVFoundation. It decodes audio to EOF, reads its timestamps and extracts exact UHD pictures at cuts, shot midpoints, a stroke and fades. The evidence JPEGs are reduced review copies. [Player.swift](Player.swift) follows the player clock and samples native UHD pixel buffers during normal-speed playback with output muted on the player. It does not assert a display refresh measurement.
- The deliverable reports include actual stream statistics, checksums, provenance and review limitations. Verify `SHA256SUMS` from inside the corresponding folder with `shasum -a 256 -c SHA256SUMS`. A matching file hash verifies bytes. It cannot establish the real-world accuracy of the material models.
