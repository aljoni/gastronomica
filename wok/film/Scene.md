# From numerical observations to Metal frames

The renderer reads recordings. It never advances the solver. Each editorial frame selects a physical time, a recording (or two aligned recordings), a camera and a view. The recording clock is distinct from the film clock. Motion can be inspected in slow motion without rescaling any trajectories or measurements.

## Inspect the renderer

From this directory on an Apple Silicon Mac with Metal, Swift command line tools, Python 3 and NumPy, set `STATES` to the absolute directory containing the recorded pairs of CSV and binary files for `still`, `stir` and `toss`. Run

```sh
export CACHE="$PWD/cache"
NO_TITLES=1 bash build.sh
python3 SceneProbe.py
```

[SceneProbe.py](SceneProbe.py) joins selected recording times to the parcel rows and checks finite values, the sum of parcel masses, the contact and flight counts, valid class labels and nonnegative oil depth. It renders 16 views twice at 960 × 540 with 4× MSAA. It requires distinct views, identical repeated output within the run, 10-bit studio-range luma and chroma and six zero padding bits per sample. [These sample digests](SceneProbe.txt) come from one M2 Max run. Differences across GPU, driver or compiler versions are possible. These tests establish internal consistency only.

To restore production titles, rebuild with `bash build.sh`. Set `EDIT` to the absolute path of the CSV produced by [edit.py](edit.py) and include **all** runs named by the edit. The executable accepts width, start frame, exclusive end and stride. A comma-separated list of indices in place of the start selects those exact frames. For example, with FFmpeg installed, the following command makes a small proof of three frames.

```sh
set -o pipefail
"$CACHE/film" 1280 180,2358,3750 0 1 |
  ffmpeg -f rawvideo -pix_fmt p210le -s 1280x720 -framerate 60 -i pipe:0 \
    -vf 'scale=in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24' \
    -fps_mode passthrough "$CACHE/proof-%02d.png"
```

The full-resolution input to the encoding stage is `SAMPLES=4 "$CACHE/film" 3840 0 6600 1` for the 6,600-frame cut. Pipe stdout directly into an encoder. Each native frame is 3840 × 2160 P210 little-endian, 10-bit 4:2:2 with BT.709 coefficients. No container, time stamps or audio are embedded. Use exactly 60 frames/s and preserve frame order. Swift diagnostics use stderr.

## Spatial and temporal correspondence

[SceneReading.swift](SceneReading.swift) joins each run's uniform 60 Hz CSV clock and the matching memory-mapped little-endian Float32 file. Each time sample contains `count` consecutive 20-float records followed by a two-float record for every steel cell.

| Offsets | Parcel fields in order |
|---|---|
| 0–3 | Bowl-local x, z, y in mm and heading in radians from +x towards +z |
| 4–7 | Radius, half-depth in mm, appearance group and steel contact flag |
| 8–11 | Upper, lower and mean temperature in °C, wet-basis moisture fraction |
| 12–15 | Upper and lower browning indices, protein transformation and mass in g |
| 16–19 | Speed, distance travelled, gap and state (1 carried, 2 airborne, 0 otherwise) |

The same row index represents the same parcel. Continuous states interpolate linearly in physical seconds, headings take the short arc, and class labels and contact flags hold until the new sample. The loading event inserts the complete parcel set. A tool appears and disappears at recorded activation boundaries, with no model of travel outside the bowl. Acceleration in the edit can make these discrete changes especially visible. A split view uses both runs at the same instant and camera, with a centre crop for each half.

The steel field carries temperature in °C and oil depth in mm on radial rings from centre to rim, with azimuth varying fastest. The shader bilinearly interpolates between cell centres, wrapping in azimuth and clamping radially. The bowl surface is `y = height × (x² + z²) / radius²`, with upward normals from the two partial derivatives. A rotation around +z and translation by `tx,ty` place the vessel, tool and parcels together in world space. The camera aims at `x,y,z` from distance `d`. Zero yaw looks towards −z and pitch is camera elevation above horizontal. At the aim point, vertical coverage is `2d / 3.06`.

## What each view measures

| Mode | Mapping |
|---|---|
| 0 | Natural appearance, an illustration |
| 1 | Steel temperature, 0 to 300 °C |
| 2 | Mean temperature of each parcel, 0 to 180 °C |
| 3 | Contact in gold, airborne in violet, carried in mint, remaining unsupported or stacked states in grey |
| 4 | Whole-parcel moisture fraction, 0 to 1 |
| 5 | Oil depth, 0 to 1 mm, with deeper films at the upper colour limit |
| 6 | Upper-face browning index, 0 to 1 |

Diagnostic views retain some directional shading for shape. Use the recordings for quantitative readings. The rendered colours cannot resolve a temperature gradient inside a parcel.

## Presentation choices and limits

[SceneLab.py](SceneLab.py) extracts geometry, lens, GPU storage, lighting and mist helpers from the existing [macOS Lab](../../labs/macos) and imports the field palette and finishing pass from the [mechanical films](../../stir/film). [SceneRender.swift](SceneRender.swift) renders the bowl and material meshes with a shadow map and an additive field for local darkening and reflected colour. [Scene.swift](Scene.swift) applies focus, visualisation transitions, cards and exposure before writing the native stream.

* [SceneShapes.swift](SceneShapes.swift) samples the inner parabolic surface in 128 radial intervals and 320 angular sectors. A rolled edge, handles, rivets, burner surround and cloth are set dressing. The visible shell thickness is illustrative.
* Each parcel centre, radius, half-depth and heading come from the recording. A repeatable seed (428761) varies cut shapes within each group. The surface coordinates stay attached to these meshes. Their orientation follows the tangent beneath each centre, even in flight. There is no reconstructed three-dimensional spin. A turnover changes the recorded face histories. The visible shape may extend beyond or fall inside the numerical footprint. Overlap and light gaps are possible. Only the numerical model determines contact and mass.
* The blade follows its recorded leading edge, width, length, direction and lift. At distance `b` behind the edge its top follows the bowl plus `lift + 0.30b`. The bevel and attached shaft are illustrative. They can intersect a parcel in close-up. The shaft has no collision model.
* [Scene.metal](Scene.metal) uses wetness, protein transformation, temperature and upper/lower browning to vary colour and highlights by material group. Fibres, plant layers, scratches, highlights and tiny droplets are procedural. The wet steel responds to the interpolated oil field without resolving a free surface or meniscus.
* Vapour sprites originate near recorded centres. Their visual strength scales with aggregate water loss rate as `clamp(5 × evap[g/s], 0, 1)`. Their drift uses presentation time. This is an optical cue, with no resolved plume, aerosol chemistry, combustion or prediction of aroma.

Conceived and directed by Alex Nicholson. Developed with substantial assistance from ChatGPT and OpenAI Codex. Experimental research software. The visualisation cannot establish real-world cooking accuracy, food safety or suitability for consumption.
