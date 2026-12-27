# The Science of Cooking · production notebook

[Reproduce the five simulations](../README.md) on any supported Java 21 host. For pictures and cooking audio use an Apple Silicon Mac with a Metal GPU and installed command line developer tools. The original production used Swift 6.4.4 in Swift 5 mode, Python 3.9, NumPy 1.26.4, FFmpeg 9.0.2 with VideoToolbox ProRes HQ, H.264 and libx264 support, and FFprobe. Leave Python assertions enabled. Allow 100 GB on the output volume plus normal OS headroom for a full render. Use a new directory and a single Bash session starting in the repository root.

## Produce the edit, captions and kitchen track

```bash
set -euo pipefail
root="$PWD"
export LAB="$root/labs/macos"
export OUT="/absolute/path/to/fresh-cooking-render"
mkdir "$OUT"
cp -R cinema/cooking "$OUT/studio"
cd "$OUT/studio"
python3 -B "$root/cinema/reproduce.py" states --frames
(cd states && shasum -a 256 -c SHA256SUMS)
mkdir cache qc
python3 -B timeline.py
python3 -IB check_cues.py
bash build.sh
bash cover.sh "$OUT/thumbnail.png"
bash sound/make-bed.sh "$LAB" edit.csv states sound/bed.wav
shasum -a 256 edit.csv readouts.csv sound/bed.wav
```

The [shot list](shots.csv) summarises the cut. [timeline.py](timeline.py) specifies all 21 shots, camera keys and model clocks for each frame. Yaw and pitch use radians. Camera distance, target and focus offset use millimetres. Field codes 0 through 4 represent natural, temperature, moisture, material and support. Adding 10 selects a cutaway. [Camera.swift](Camera.swift) can dissolve between two views of the same observation. The pre-transfer loaf is still in the oven at tick 2160. The sound reads tick 2159 until the post-transfer picture begins on frame 10965. [check_cues.py](check_cues.py) runs the actual Swift reader and checks the formatted numerical captions against the recordings.

Reference SHA-256 values reproduced from the release sources on M2 Max, in command order

```text
b9ae80f1bd7fe2ceea51f19e6256de58823cfa313d8768fcdba456f8ffb4a3c8  edit.csv
63af4fa9e48ee38bbdee68403e24b42cfd136aa69d00e5d4ec4d064f0abd4a36  readouts.csv
321f1a2fec561a6eb58f1791b9b9cccbeb86c8e951130b41e6a207ed7ef57cbf  sound/bed.wav
```

A music-free picture check uses every fourth camera position at 15 fps. The historic end credits refer to the scored edition.

```bash
SAMPLES=2 cache/film 960 0 12288 4 | ffmpeg -n -loglevel error \
  -f rawvideo -pix_fmt p210le -s 960x540 -framerate 15 -i pipe:0 \
  -i sound/bed.wav -c:v libx264 -crf 16 -preset veryfast -pix_fmt yuv420p \
  -colorspace bt709 -color_primaries bt709 -color_trc bt709 \
  -c:a aac -b:a 256k "$OUT/review.mp4"
```

## Optional scored master

Erik Satie, *Gymnopédie No. 1*. The [production source record](https://commons.wikimedia.org/w/index.php?title=File:Gymnopedie_No._1..ogg&oldid=1287515461) credits Teknopazzo and identifies the corrected upload by Mitar under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). No separate pianist is identified. Supply your own authorised local copy. The tools fetch nothing. The expected file is 16-bit stereo Ogg FLAC, 4,515,830 sample frames at 22,050 Hz, SHA-256 `13e4e03797169392166b9f11d9bf9c421c022b48ad87d9b10bd441ce068502da`. The mix resamples the complete recording at natural speed, adds the procedural track, trims the sum by 1.5 dB and pads the sub-millisecond remainder to 9,830,400 stereo frames at 48 kHz.

```bash
MUSIC="/absolute/path/to/Gymnopedie_No._1..ogg"
bash sound/mix.sh "$MUSIC" sound/bed.wav sound/mix.wav
python3 -B sound/check_mix.py "$MUSIC" sound/bed.wav sound/mix.wav
caffeinate -i bash master.sh "$OUT"
caffeinate -i bash delivery.sh "$OUT"
master="$OUT/Gastronomica-Cinematic-4K60-Master.mov"
delivery="$OUT/Gastronomica-Cinematic-4K60.mp4"
python3 -B verify.py "$master" "$delivery"
xcrun swiftc -O -swift-version 5 -parse-as-library -module-cache-path cache Playback.swift -o cache/playback
cache/playback "$master" qc/master
cache/playback "$delivery" qc/delivery
```

The renderer builds a temporary Lab adapter for depth-aware photography. Native 3840 × 2160 frames at 60 Hz use 4× multisampling and 10-bit 4:2:2 output. The final join copies the ProRes HQ chapters and adds 24-bit PCM. The delivery is encoded once from the master. Verification checks packet times, all 12,288 decoded frames and audio alignment. Inspect the AVFoundation stills and listen to the final mix. Hardware codecs and system fonts can change the encoded bytes. Gloss, pores, steam and [cooking sounds](sound/FilmSound.swift) are procedural interpretations. They provide no evidence of scientific accuracy.
