# Reproduce The Art of Lasagne from the numerical recording

The [numerical experiment](../README.md) runs independently of the film. This optional workflow uses macOS to render the reference recording and revise the scientific caption at 08:46–09:01. Both editions use the revised caption. Keep the provisional and revised directories separate. All processing is local.

## Inputs and storage

Start with the [picture preflight](Picture.md#rebuilding-the-picture) for the camera construction, clocks and temporal checks. Use the 19 files in the [reference manifest](../reference.sha256) for the full edit. The editor checks their digests before writing its 72-shot timeline. The music-free edition requires no external recordings. To reproduce both editions, consult [the music record](Music.md) for the three source files, rights evidence and limitations, cue times, levels and credits.

In the reference production, 23 sets of paired encoded segments occupy about 155 GiB. Budget a further 150–170 GiB per complete ProRes movie, 8 GiB per MP4 and ample space for diagnostic outputs, sound, alternate credits and a separate corrected segment. Check available disk space before starting. Use a fresh writable directory on fast storage. The revised edit shares read-only inputs from the segmented production using relative symbolic links. The two trees must stay together. The final MOV and MP4 containers themselves are self-contained.

Use an Apple silicon Mac with Metal, Bash, Apple developer tools, FFmpeg with Apple VideoToolbox encoding, ffprobe and Python 3.10+ with NumPy. Start at the root of the complete source checkout, including the Lab, Stir and Wok sources. No codec, font, Swift runtime or third-party recording is redistributed here. Set `STATES` to the CLI recording and `FILM` to an existing empty production folder. Use absolute paths. Leave `MEDIA` unset for cooking sounds alone, or set it to the folder containing authorised local copies of all three recordings. Keep Python assertions enabled. Run all blocks in one Bash session.

~~~bash
set -euo pipefail
: "${STATES:?Set the absolute path of the reference run}"
: "${FILM:?Set the absolute path of the new production directory}"
unset MUSIC_CREDITS
D=lasagne/film
R="$FILM/render"
U="$FILM/Revised"
df -h "$FILM"
bash "$D/picture.sh" "$STATES" "$R" 22
export STATES EDIT="$R/build/edit.csv"
python3 -B "$D/audit.py"
python3 -B "$D/sound.py" "$STATES" "$R"
editions=(original)
if [[ -n ${MEDIA:-} ]]; then
    python3 -B "$D/mix.py" "$R" "$MEDIA"
    bash "$D/credit.sh" "$R"
    editions+=(musical)
else
    python3 -B "$D/mix.py" "$R"
fi
for v in "${editions[@]}"; do bash "$D/assemble.sh" "$R" "$v" mp4; done
~~~

The renderer produces both formats directly from native P210, 4× MSAA. The `picture.sh` segment runner can be restarted using the same arguments. It checks the locked edit, GPU client and completed segments. An unfinished staging folder is never a completed segment. Run synthesis and mixing once per production folder. Assembly copies compressed picture packets. MOV uses the 24-bit PCM stem. MP4 encodes stereo AAC at 320 kb/s.

## The shear disclosure

The provisional cut uses the historical curve and a generic caveat. [The frequency study](../Viscoelasticity.md) shows why a single response time fails. A separate edit at 08:46–09:01 states this explicitly. Its title and notes qualify the old graph. The curves, all 900 frame timestamps in the shot, camera, field data, sound and all other shots remain the same inputs. Frames 31,200–33,599 are re-rendered together to keep the original encoder boundaries. Compression may change within this 40-second segment outside the caption. All other picture packets within an edition and all its audio packets must match.

~~~bash
bash "$D/rolling-note.sh" "$R" "$U" "$STATES"
cat "$U/audit.txt"
# Inspect the revised caption in "$U/proof.png" before rendering segment 13.
bash "$D/render-note.sh" "$R" "$U"
for v in "${editions[@]}"; do bash "$D/assemble.sh" "$U" "$v" mp4; done
if [[ -n ${MEDIA:-} ]]; then
    python3 -B "$D/packet_audit.py" "$R" "$U" "$U/packet-digests"
    bash "$D/assemble.sh" "$U" musical mov
else
    python3 -B "$D/packet_audit.py" "$R" "$U" "$U/packet-digests" --original-only
    bash "$D/assemble.sh" "$U" original mov
fi
~~~

`rolling-note.sh` requires the original `edit.csv` digest `d38806ec4304c1445136e5dc2ce78bc1762ffbd01adc6ebac373942a1a3a78b6`. The reference revised edit has SHA-256 `e5cdc0e8a877e6d59e5874f5574f7aa2b650ac958db898a09df3dc92d5aa8942`. Different arithmetic, source or interpolation may require a fresh examination of the generated edit. The packet audit compares provisional and revised streams on the same system. With both editions it also checks agreement of their first 52,800 picture packets. Encoding can vary across machines. Check the assembled movies, including the first and last frames and the credits. A SHA-256 identity test cannot tell whether a chosen scientific caption is defensible.

## Technical checks

Use the existing AVFoundation seek and normal-speed playback clients and the full-stream audit. Choose new working directories for each check. For example, starting in the checkout root after the candidate assembly, with `U` defined as above, use

~~~bash
Q="$FILM/independent"
mkdir "$Q"
xcrun swiftc -parse-as-library -O stir/film/sound/Seek.swift -o "$Q/Seek"
xcrun swiftc -parse-as-library -O stir/score/Player.swift -o "$Q/Player"
for v in "${editions[@]}"; do
    M="$U/$v/The-Art-of-Lasagne-4K60.mp4"
    W="$U/$v/Kitchen.wav"
    if [[ $v == musical ]]; then
        M="$U/$v/The-Art-of-Lasagne-Musical-4K60.mp4"
        W="$U/$v/Scored.wav"
    fi
    "$Q/Seek" "$U/build/edit.csv" "$Q/native-$v" "$M"
    "$Q/Player" "$M" 900
    python3 -B stir/film/sound/check_av.py "$W" "$M" "$Q/decoded-$v"
    shasum -a 256 "$M"
done
~~~

The player is muted per instance. It samples rendered UHD buffers in real time. The separate decoder and audio audit check every frame and every sample. Native extraction checks the playable asset, both track durations, exact seeks, fade direction and full PCM. No listening-room or YouTube transcode verification follows from these outputs.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
