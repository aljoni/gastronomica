# Cutting the two musical editions

Both scores use the complete local performances supplied for this project. The first 78 seconds of pictures in each original film retain their procedural sound at the matching source frames, with gain rides and short overlaps where the extended edit introduces a shot. New passages use the existing Lab synthesis driven by the same recordings as the new pictures. No simulated state or existing production file is changed.

## Listening guide

**Breaking Apart** uses Johann Sebastian Bach’s *Goldberg Variations*, BWV 988, Variation 8, played by Kimiko Ishizaka. The [Open Goldberg recording](https://commons.wikimedia.org/wiki/File:Goldberg_Variations_BWV_988_09_Variatio_8_a_2_Clav.flac) carries the [CC0 1.0 Universal dedication](https://creativecommons.org/publicdomain/zero/1.0/). The stereo FLAC is 24-bit at 96 kHz with 11,184,640 source frames.

Three seconds of kitchen air introduce the recording. The first clear attack comes around 3.45 s. The short breaths in the performance let individual bubbles through. The re-entry near 59.73 s falls at the transition from loss of pan support into the next view, and another near 87.97 s opens the trace. The last emphatic attack near 115.70 s sounds over the credits. Its resonance and the original recording floor pass into the kitchen fade. The entire recording occupies 3.000000 to 119.506667 s of the 120 s film.

**The Art of Scrambling** uses Frédéric Chopin’s Waltz in D-flat major, Op. 64, No. 1, *Minute Waltz*, played by Olga Gurevich. [The Musopen / Set Chopin Free recording](https://commons.wikimedia.org/wiki/File:Chopin_-_Waltz_No._6_in_D-flat_major,_Op._64,_No._1_%27Minute%27_%28Olga_Gurevich%29.flac) is identified as dedicated to the public domain worldwide. The stereo FLAC is 16-bit at 96 kHz with 10,314,767 source frames. The project’s source notes address the recording rights separately from those of the underlying work.

The file enters at 4.000 s, with the first soft note around 4.29 s. The quieter middle passage has extra room around the folding shot. The piano gathers speed again near 67.23 s during the later stroke, shortly before the macro view. The kitchen recedes through the final hesitation and the two concluding accents around 106.11 and 106.66 s. The file runs to 111.445479 s of the 112 s film. The odd input sample count leaves a half-sample rounding difference at 48 kHz, about 10 µs.

The recording credits apply to the performances. The cooking sounds, visualisations and software have separate provenance. The input files are not included in the code or verification records.

## Edit and mix

- Each original pre-credit frame has its original, zero-based position in the extended edit. `Audio.py` checks the complete ordered sequence of 4,680 indices, matching presentation source, simulation time, camera bearing and camera target, sound send and original kitchen WAV digest. At 60 fps each frame contributes 800 stereo sample frames. No positional rounding is needed.
- The procedural system is run once on the entire extended timeline using fresh temporary files. It generates sound for the new pictures and handles for adjoining transitions. The original and new sound pass reports provide the gain difference to align their relative levels. This correction is −0.3 dB for *Breaking Apart* and +0.3 dB for *The Art of Scrambling*. Each join blends the two time-aligned sources over 100 ms on the original side of the cut. Equal-power weights are normalised for positive cross-correlation. No part of a stroke is borrowed from an earlier or later time.
- The music is decoded once for the mix. FFmpeg SWR uses double precision and a Kaiser window with filter size 128 and beta 12 for 96 to 48 kHz conversion. The tempo, pitch, stereo image and phrase order are retained. A 65 ms cosine ease covers only the low-level edges of each file. There is no new reverberation, time stretching, looping, note reconstruction or substitute performance.
- Smooth gain changes in dB are linked across each pair of stereo channels. The first movement of the utensil is brought forward. Sustained frying is pulled back under quiet piano passages. Late steam and air trail off around the final resonance. A static programme trim targets −18.5 LUFS subject to a −2.2 dBTP ceiling. No compressor or limiter is applied to the combined programme. The original kitchen synthesiser retains its own spatter control.
- The final output uses triangular dither to stereo PCM24. All samples are checked again after writing, including the exact duration and a quantisation tolerance of 3 × 10⁻⁷ full scale.

## Measured mix

| Measurement | Breaking Apart | The Art of Scrambling |
|---|---:|---:|
| PCM sample frames at 48 kHz | 5,760,000 | 5,376,000 |
| Piano frames after conversion | 5,592,320 | 5,157,383 |
| Piano first sample, zero based | 144,000 | 192,000 |
| Final trim | −1.6 dB | −0.4 dB |
| Piano, integrated | −18.8 LUFS | −18.8 LUFS |
| Kitchen, integrated | −28.6 LUFS | −28.1 LUFS |
| Master, integrated | −18.5 LUFS | −18.5 LUFS |
| Master loudness range | 3.6 LU | 7.8 LU |
| Master true peak | −4.5 dBTP | −3.0 dBTP |

These are programme measurements, independent of speaker volume. Neither the perceived action nor its loudness validates the simulated food processes. A separate AAC preflight at 320 kb/s found zero sample lag in each active channel window, with minimum correlations of 0.9965 and 0.9951 respectively. A fresh generation of both extended edit maps and both full stereo mixes reproduced the timelines, WAV files and accompanying audio records byte for byte on this Mac. The final movie files require their own post-encode read-back. See [the original sound design and AV checks](../film/sound/Sound.md).

## Reproduction

Work from `stir` using the same Apple Silicon tools as the films, Python 3 with NumPy, FFmpeg and ffprobe. Start with the original study histories in `film/states`, edit CSVs, original WAV files and their matching QA reports in `film/sound`. The original sound documentation explains how to recreate those inputs. The musical mix is locked to the exact source WAV digests. It rejects drift, including materially different recordings or alternative exports.

Use `BACH` and `CHOPIN` for paths to the supplied local FLACs. Set `STUDIO` to a new working directory and `MIX` to a new directory for the two mixes. The source-verification step in `verify_flac.py` checks the original bytes and embedded lossless PCM digests. The mix step independently verifies the file SHA-256. No network access is used.

```sh
python3 score/cut.py "$STUDIO"
python3 score/Audio.py mince "$BACH" "$STUDIO" "$MIX"
python3 score/Audio.py egg "$CHOPIN" "$STUDIO" "$MIX"
```

Each run writes `<study>.wav`, `<study>-audio.json` with the edit map, recording checksums, exact fader points and final PCM digest, `<study>-cues.csv` with one-second RMS and peak measurements, and `<study>-insert-qa.txt` for the temporary full-timeline procedural pass. That last file describes a kitchen-only intermediate. Its digest refers to intermediate PCM before the original sound is conformed and the music is mixed.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. The virtual experiments cannot assess food safety or suitability for consumption.
