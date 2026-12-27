# Fire and Ice · musical edition

The two editions share one experiment and the first 6,720 picture frames. The [numerical study and original film](../../fire/README.md) need no external music. The comparison uses −18 °C on one side of an idealised specimen. It does not simulate liquid nitrogen exposure or validate cryogenic material properties. The [camera](../../fire/film/Camera.swift), [editorial clock](../../fire/film/timeline.py) and [procedural sound](../../fire/film/sound/finish.py) remain unchanged. Only the last 480 frames use [replacement credits](Titles.swift).

## Recording identity

Frédéric Chopin, *Prelude in E minor*, Op. 28, No. 4. Jeannette Fang, piano. Musopen, *The Complete Works of Frédéric Chopin*. The [collection](https://archive.org/details/musopen-chopin-complete-works-flac) lists a [CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/) recording dedication. The [catalogue](https://archive.org/metadata/musopen-chopin-complete-works-flac) and embedded title field conflict with the filename by saying No. 2. The original listening review and filename identified No. 4. That ambiguity remains documented here. Match the file by digest.

| Input | Expected value |
|---|---|
| Authorised local recording | `Preludes, Op. 28 - No. 4 'Suffocation'.flac`, 16-bit stereo, 44,100 Hz, 5,030,572 sample frames |
| Recording SHA-256 | `f7f22eec1620baa8df841b25e6d11aa36154f05c7a659f92cfb2724da58870e7` |
| Base film edit.csv SHA-256 | `244a3ba9f35a8e76779bdf1692a9fb03f05fa818801f222f6109fd0198a4c9e3` |
| Original procedural mix.wav SHA-256 | `2d75c23b8dbcf81a2f4620437e02aa73deb885f5435c57449a8b38d356a12d48` |

[mix.py](mix.py) checks both audio inputs and the FLAC stream digest. It places the entire performance at 5.5 s, preserving pitch, tempo and final decay. Stereo gain automation and a static trim precede 24-bit output. No recording is included or fetched. The base timeline and procedural stem digests were reproduced on M2 Max. A different toolchain can change PCM rounding. Investigate any mismatch before attempting to reconstruct the original edition.

## Rebuild and verify

First complete the original film workflow using a new directory. Keep its hidden `.native-shots` cache and the generated `fire/film/states`, `edit.csv` and `sound/mix.wav`. Reserve another 50 GB plus OS headroom for the second set of encodes. Use the same Apple Silicon, Swift, NumPy and FFmpeg prerequisites. Start Bash at the source root, use absolute paths and leave Python assertions enabled. The two output directories must be distinct.

```bash
set -euo pipefail
root="$PWD"
export LAB="$root/labs/macos"
ORIGINAL="/absolute/path/to/rebuilt-unscored-directory"
EDITION="/absolute/path/to/fresh-musical-directory"
FLAC="/absolute/path/to/Preludes, Op. 28 - No. 4 'Suffocation'.flac"
mkdir "$EDITION"
cp -R cinema/ice "$EDITION/tools"
cd "$EDITION/tools"
mkdir studio sound qc
cp "$root/fire/film"/{Camera.swift,Finish.metal,Reading.swift,build.sh,adapt.py,edit.csv} studio/
cp Titles.swift studio/
ln -s "$root/fire/film/states" studio/states
python3 -B mix.py "$FLAC" "$root/fire/film/sound/mix.wav"
bash studio/build.sh
bash credits.sh
bash produce.sh "$EDITION" "$ORIGINAL"
master="$EDITION/Fire-and-Ice-Musical-4K60-Master.mov"
delivery="$EDITION/Fire-and-Ice-Musical-4K60.mp4"
python3 -B packets.py "$ORIGINAL/Fire-and-Ice-4K60-Master.mov" credits.mov "$master"
python3 -B check_audio.py "$master" "$delivery"
ln -s ../mix.wav sound/mix.wav
python3 -B "$root/fire/film/verify.py" "$master" "$delivery"
xcrun swiftc -parse-as-library -target arm64-apple-macos14.0 -module-cache-path studio/cache \
  "$root/fire/film/Playback.swift" -o studio/cache/playback
studio/cache/playback "$master" qc/master
studio/cache/playback "$delivery" qc/delivery
```

[packets.py](packets.py) compares compressed ProRes picture packets with the two input reels. [check_audio.py](check_audio.py) independently tests stereo sample count, peaks and eight synchronisation windows. The original verifier now reads the musical mix through the local symlink. It checks exact 60 Hz timing and decodes all 7,200 pictures. Review the stills and audio as well. Matching a cinematic edit says nothing about food safety or real-world predictive accuracy.
