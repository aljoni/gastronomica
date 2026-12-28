# Rebuild the exhibition

Use a clean clone and a fresh local directory. No installed Gastronomica or display is required. The release assets are optional comparison fixtures. The [methods](METHODS.md) identify each solver, protocol, unit, view and interpretation limit. The scripts do not read your Studio projects.

## Environment

The tested path uses an Apple Silicon Mac, POSIX shell and Bash, JDK **21** on PATH, a C++17 compiler with POSIX threads, Python **3.14** with pip, Blender **5.3.1** (build 6dba84d904e6) for six images, and FFmpeg **9.0.2** with ffprobe, prores_ks and libx265 for the optional short. No other platform has been qualified here. Ensure both `java` and `javac` select 21. Use a volume with executable files and hard links. A short absolute work path without spaces is safest for the older Java build scripts. Use your shell's normal unprivileged account. Plan approximately 4 GiB free for a stills run plus dependencies, and a further 4 GiB if making the film. Run jobs serially on a memory-limited host.

~~~sh
git clone --single-branch --no-tags -b visualisation/beneath-the-surface-i https://github.com/aljoni/gastronomica.git
cd gastronomica/visualisation/volume-i
out="$HOME/beneath-study"
mkdir "$out"
python3.14 -m venv "$out/env"
export PYTHON="$out/env/bin/python"
"$PYTHON" -m pip install -r requirements.txt
(cd fonts && shasum -a 256 -c SHA256SUMS)
export DEVICE=CPU
# For the reference Mac, instead select DEVICE=METAL and point BLENDER to the executable.
# export DEVICE=METAL
# export BLENDER=/Applications/Blender.app/Contents/MacOS/Blender
~~~

Blender runs with factory settings, a fixed seed, a private temporary configuration and an explicit device. The default CPU path is for portability. Backend, compiler, denoiser and colour management differences can affect pixels. Run the heavy renders serially. Camera poses, emissive values, lenses, wall widths, lights and roughness are in [studio.py](studio.py). Font files, revisions and licences are [local](fonts/README.md). The CLI jobs below are independent restart boundaries. Use a new output root for a new experiment. Retain any partial run for diagnosis, then rerun affected jobs under fresh names. A view file cannot restart the solver.

## Start small

~~~sh
sh run.sh contact "$out"
"$PYTHON" edition.py "$out/raw" contact control
~~~

This produces native 6K and true-scale images, the numerical sweep and annotated PNGs. It reads a frozen summary table. [Recreate that table from source](contact/README.md) in a separate checkout if desired. No Java, C++ or Blender is needed to regenerate the drawings from the table.

## All stills from the numerical cases

From this folder, after the contact job above, use the same environment.

~~~sh
set -e
for job in columns butter-data fine fields audit tracer histories; do
    sh run.sh "$job" "$out"
done
for job in heat graph column surface half butter plates; do
    sh run.sh "$job" "$out"
done
~~~

The fine thermal reference is compiled and run separately before the extractor. [Field records](fields/README.md) include history checks, signed neighbour transfers and alternative-case recovery. [Tracer](tracer/README.md) checks each resolution and can resume completed grids. [Plate 03](histories/README.md) compiles the relief renderer in a temporary directory. `audit` generates the level-set geometry. `plates` assembles the annotations and copies the sanitised files to `prints` without recompressing a single PNG scanline. Keep `raw` private because Blender can store local camera, date and file information. The original numerical outputs include all assumptions needed to interpret the pictures. Export only the allowlisted files.

### Repeat with a different input

Compare `surface` and `half`. [Fields.java](fields/Fields.java) instantiates the step protocol with the `open` and `lessRate` transfer settings. The latter halves the vapour coefficient before the first update. Both start from fresh initial states and are solved through lift and hold. The extraction job runs both. One command per subject draws them using the same `top` function. Compare the two JSON files `step_9000.json` and `half_9000.json`, field 10 in their binary records and the two PNGs. This is a change to an input, with no recolouring trick. The new half-rate case has its own regression hashes. For changes outside those cases fork the experiment, retain the originals and derive new labels and reference values. Do not reapply the hard-coded edition text or relax the verification assertions to accommodate a different run.

## Silent film

~~~sh
sh run.sh orbit "$out"
sh run.sh master "$out"
sh run.sh movie "$out"
~~~

The [camera study](contact/film/README.md) streams 16-bit RGB into a private 10-bit ProRes intermediate. [film.py](film.py) adds the scale key, four timed titles and fades, then produces the downloadable HEVC Main 10 MP4. The camera interpolates poses at 24 fps across one frozen state. There is no additional solver sample between frames. The raw orbit lacks the disclosure layer. Show the finished version. Both masters and the encode have no audio. Each job checks the stream and decodes every frame. To recover an interrupted encode rerun just that job into a new destination. Both command-line entry points accept explicit filenames.

## Compare

The released [checksums](https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/SHA256SUMS) apply to the downloaded files as distributed. Verify with `shasum -a 256 -c SHA256SUMS` inside the unpacked asset directory. See [qualification](CHECKS.md) for the separate numerical and image comparisons. The SHA-256 of a download is not a universal target for a new GPU render.

## Terms and scope

The underlying library and new, independent research utilities retain the repository's [Apache 2.0 terms](../../LICENSE) and [notice](../../NOTICE). The stand-alone Blender API driver **studio.py only** uses [GPL-3.0-or-later](COPYING-Blender.txt). It reads exported data files. No Blender code is linked into the solver. [Libre Baskerville and Manrope](fonts/README.md) are supplied unmodified under their own OFL 1.1 terms. Blender, FFmpeg, compilers and Python packages are external tools, not bundled here. No third-party soundtrack, footage, models or textures are included. Please retain scientific context and credit Gastronomica when showing the work.
