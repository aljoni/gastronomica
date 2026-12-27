# The Art of Lasagne • Picture and recorded evidence

A 15-minute edit at exactly 60 frames per second. Seventy-two shots use 54,000
global frame numbers. Each frame can be computed independently. The scientific
experiment has no dependency on Swift, Metal, FFmpeg, sound or this edit.

Conceived and directed by Alex Nicholson. Developed with substantial AI
assistance from OpenAI Codex and ChatGPT.

## What to look for

The question is where the water goes. Each sauce has its own clock, as does
the pasta. Oven and rest share an elapsed clock beginning at assembly.
Clock labels show simulated minutes and seconds, including times beyond
99 minutes. The graph abscissae carry their own units. Graph line reveals
use presentation time. A graph can review an entire interval while a
particular state remains visible behind it.

| Film time | Sequence | Evidence |
|---|---|---|
| 00:00–00:43 | The materials | Still life, prescribed cuts, flour well and egg geometry |
| 00:43–03:38 | Ragù | Bulk and pan temperatures, plant softening, representative particle size, protein change, evaporation and final mass |
| 03:38–06:44 | Béchamel | Mobile fat, dispersion, additions of milk, hydrated and gelatinised fractions, relative viscosity index |
| 06:44–09:12 | Fresh pasta | Kneading, rest, deformation, stress divided by modulus, cutting into five pieces and trim |
| 09:12–10:24 | Transfer | Exploded and joined section, temperature differences, pasta water inventory |
| 10:24–12:58 | Oven | Local temperature, water and gelatinisation, surface losses, half-depth comparison with the cooler oven |
| 12:58–14:40 | Rest and findings | In-vessel diagnostic reveal, continued moisture transfer, paired sheet water histories, limitations |
| 14:40–15:00 | Credits | Separate 1,200-frame tails for the musical and music-free editions |

In the reference experiment the five sheets together hold 142.2 g of water at
assembly, 240.3 g at withdrawal from the 180 °C oven and 273.4 g after
resting. The 160 °C comparison ends at 287.0 g after the same rest. These totals come
from summing cell mass multiplied by local water mass fraction. They
depend on the interface mobility, resolution and other provisional assumptions.
The lowest sheet in the 180 °C run starts with 28.45 g, drops to
20.30 g by withdrawal and recovers to 27.39 g after resting. Net
uptake by the stack of sheets does not imply uptake in each sheet.
The transfer after withdrawal is a result for this model configuration.
The finished dish has no matched experimental validation. Do not use
the results for food safety or suitability for consumption.

## Scope of the visual evidence

* The steel saucepans have 240 mm and 180 mm inner diameters. A bulk
  observation supplies one temperature for each vessel and one for its
  contents. A reference density of 1 g/cm³ sets illustrative fill heights.
  Individual pieces, apparent movement, local shading and visible vapour
  are procedural. The representative size drives illustrative fragmentation
  within visual bounds. There are no simulated fluid trajectories or
  per-piece collision histories in these shots.
* The stir signal drives a slowed angular illustration for selected
  continuous intervals. The default maximum is 0.36 rad per screen
  second at full input. It affects the apparatus and the illustrated
  redistribution. The numerical stirring schedule is unchanged. The
  relative viscosity index has no calibration in Pa·s.
* Pre-rolling dough shape, flour dust and utensil geometry are illustrative.
  The packed ribbon follows the imposed thickness and width, calculated
  length and recorded logarithmic strain. Roller travel depicts the
  prescribed pass. At 08:46–09:01 the [revised caption](Production.md#the-shear-disclosure)
  flags a failed comparison against small-strain shear. The model
  cannot determine roller force or the thickness of a released sheet.
  Separated pieces have small illustrative gaps for inspection. Trim
  remains outside the baking dish.
* Assembly consumes the prepared material states from the experiment. The
  explanation holds the solution at time zero while opening and closing
  gaps between the 21 layers. No simulation time passes in this view.
* The 300 × 200 mm stack uses the actual varying lower and upper extent
  of each of 62 numerical cells. Its one-dimensional profile is extruded
  across the dish. The vessel has a 1 mm base. The front rail and stack
  recede for a diagnostic section. There is no knife, crack propagation,
  slumping or predicted edge behaviour. The front has shallow cosmetic
  relief normal to the slice. Depth coordinates of interfaces stay fixed
  to the recording. Optical seams in natural colour extend at most 0.25 mm
  each way. Fine inclusions, shreds, highlights and surface relief are
  illustrative. Mobile cheese fat is a phase estimate. Flow and pull of
  the cheese are unresolved. The cheese formulation has zero reducing
  sugar and this edit requires zero predicted top-cell browning.
* Quantitative colour bypasses the natural material palette and surface
  relief. Read exact values at the labelled probes. Light attenuation,
  vignette and the caption gradient make visual colour approximate.
  The section uses one value per cell. The assembly temperature range
  is 0–120 °C. To distinguish the hot bands, oven and resting temperature
  views label the saturated endpoints at ≤60 and ≥110 °C. The two bulk
  temperatures use 0–180 °C. Water and gel scales use 0–100%. Only
  starch-bearing cells carry a meaningful gelatinisation value.
  The half-depth probe follows the cell containing half the changing
  physical height, so its cell identity can change.

## Rebuilding the picture

The native build requires Apple silicon, Metal, a macOS 14+ deployment
target and Apple developer command line tools. Python 3.10+ creates
the edit and checks the observations. NumPy is needed only by the
temporal test. FFmpeg and ffprobe need P210 support, with VideoToolbox
for encoding. Existing system fonts are rendered by Core Text.
No third-party image assets or recordings are bundled here.

From the checkout root, set `STATES` to the absolute path of the
reference run and `REVIEW` to a new, writable directory outside Git.
Use a separate directory for every review. Keep the generated figures
apart from the numerical records. This preflight builds the provisional
edit. Follow [the production steps](Production.md), including the
caption revision, to reproduce the film.

```bash
export STATES="/path/to/reference"
export REVIEW="/path/to/new-picture-review"
export CACHE="$REVIEW/metal"
export EDIT="$REVIEW/edit.csv"
cd lasagne/film
python3 -B edit.py "$REVIEW"
bash build.sh
python3 -B audit.py
python3 -B flicker.py "$REVIEW/temporal"
bash proof.sh "$REVIEW/proof"
```

Use the reference configuration. Changed inputs require editorial review.
The script guards prescribed settings and checks the direction of the
water comparisons before making the corresponding claims. The scientific
CLI remains usable for other parameters.

The edit uses UTF-8 CSV and `cells.f32`, a little-endian array with
twelve binary32 values per record. `edit.csv` gives the start index
and record count for each frame. Fields are lower and upper bounds in mm,
layer index, palette index, temperature in °C, water fraction, fat fraction,
mobile fat fraction, gel fraction, hydration index, denaturation index and
browning index. `shots.csv` lists frame intervals with exclusive upper
bounds and source clocks. Graph CSV files use scaled units as labelled.
The frame captions use the same sampled records. `inputs.sha256` binds
the sources. `audit.py` reads the sources independently, checks plotted
values and live readouts to displayed precision, checks packed fields
to binary32 rounding precision and tests sheet volume throughout rolling.

The interpolation uses consecutive observations at one second for
preparations and ten seconds in the layered stack. Additions and cuts
are discrete. Values are held at stage transitions when the next
record would anticipate a changed material or stage. Rolling passes
maintain a continuous shape through changes in rate. Their interpolation
uses recorded log strain and preserves packed volume. This fixes an
early edit in which holding the shape before each pause could create a
visible jump at roller release. No changes to the solver or recorded
states were required.

For arbitrary uncompressed output, use `"$CACHE/film" 3840 49560 50280 1`
with stdout piped to a raw P210 consumer. The last three arguments are
first frame, exclusive end and stride. A comma-separated frame list may
replace the start, followed by `0 1`. Rendering the full movie without
compression to a file would require 1,791,590,400,000 bytes. Stream directly
to encoders. The production runner checks each completed segment and uses
a separate end title segment. An optional `MUSIC_CREDITS` path supplies
exactly four approved lines only for the alternate credit card. Leave
it unset for the music-free edition.

For the alternate title card, first generate the standard picture and
its sealed build. After segment 00 is available, run the following from
this directory with the same absolute render directory given to
`picture.sh`.

```bash
bash credit.sh "/path/to/production/render"
```

This reads the locked build with alternate credit text for frames
52,800–53,999 only. The two silent video files in `scored-tail` replace
segment 22 only in the alternative assembly list. The script compares
codec metadata to the first segment, decodes both streams, checks each
presentation timestamp and exports the credit card at +10 seconds from
the H.264 encode. Its checksum file covers the encoded clips, the exact
UTF-8 text, the technical report and two still proofs. No recorded
music is fetched, included or processed by this video-only script.
Review the four approved lines against the separate rights manifest
before any change of recordings.

## Spatial and temporal checks

The renderer shares the native Lab projection, geometry, lighting,
shadow and surface functions. `share.py` extracts the required blocks
at build time and reuses the prior cinematic focus and 10-bit output
conversion. The camera uses a 3–3200 mm frustum with vertical focal
scale 3.06. Its position and focus are explicit for each frame. A
3072² light-space map, 4× multisampling, fixed material seeds,
mipmapped detail, projected-footprint attenuation of subpixel normals
and broadened reflection lobes address temporal sampling during camera
movement. No temporal denoising, interframe smoothing or interpolated
video frames are used.

The preflight test reads uncompressed native 3840 × 2160 P210 before
encoding. It checks all samples for studio range and alignment, takes
22 runs of 48 consecutive frames and renders six additional instances
of each of three frames. The three sets must have exactly matching
SHA-256 hashes within each set. The silent 1,056-frame preview is
decoded completely and presentation timestamps checked at 60 Hz.
Numerical or pixel identity across different GPU and OS versions is
not assumed.

The pulse diagnostic samples every third pixel on both axes in the
middle 90% of width and 60% of height. For each interior time sample
it counts extrema above or below **both** neighbouring frames by more
than 10% or 4% of the legal luma excursion. Results are reported in
parts per million. This fixed screen test also responds to moving edges.
It cannot establish the presence or absence of a perceptual flicker
defect by itself. Review the short sequences alongside the measurements.

| Shot | >10% pulses per million, initial drive | >10% pulses per million, selected drive |
|---|---:|---:|
| Vegetables | 2,597 | 499 |
| Press and stir | 9,821 | 2,339 |
| Roux | 5,797 | 79 |
| Gelatinisation | 129 | 220 |
| Closing the exploded stack | 2,858 | 2,858 |
| Cheese surface | 0 | 0 |
| Diagnostic reveal | 19 | 19 |

The initial 1 rad/s presentation moved pieces across many pixels per
frame. Slowing that illustrative drive helped the busiest sampled
stirring shots. Some paths changed framing and did not improve.
There is residual temporal variation, with the largest selected counts
on the joining layers and pressed mixture. The selected roller-release
samples give about 12 and 9 high-amplitude extrema per million.
Keep the original measurements with the research record.
