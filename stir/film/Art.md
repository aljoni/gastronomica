# The moving kitchen

The offline renderer is an isolated extension of Gastronomica Lab's native Apple Silicon pipeline. [adapt.py](adapt.py) reads the original Lab camera conventions, cast-iron skillet, countertop, lighting, shadow pass, noise, reflections, vapour and liquid film code. It generates stripped-down Swift and Metal files in a local cache. The existing app, scene and scientific worker remain independently usable. The visual layer has no solver callbacks.

## From measurements to a frame

[Reading.swift](Reading.swift) opens a run's aggregate CSV and memory maps its little-endian float32 records. Each persistent parcel owns six four-vectors. The file order is time, original parcel number, then 24 scalars. The coordinate pair is x and z in millimetres, y is height above the pan. At camera yaw zero, the eye looks towards negative z.

| Floats | Observation |
|---|---|
| 0–3 | Centre x, centre z, radius of a disk with the recorded face area, column thickness in mm |
| 4–7 | Underside lift in mm, heading in radians, upward face temperature in °C, upward water mass fraction |
| 8–11 | Upward denatured and coagulated fractions, browning index, degradation |
| 12–15 | Upward fat mass fraction, share of that fat molten, whole-parcel mass-weighted temperature in °C, protein-weighted coagulated share through depth |
| 16–19 | Connected component representative ID, number of members, speed in mm/s, path length in mm |
| 20–23 | Downward temperature in °C and browning index, support bit, parcel mass in g |

The rendering clock samples the recorded states every 0.1 simulated seconds. It linearly interpolates nearby observations at fixed material ID. Heading uses the shorter arc. Component labels, membership counts and support hold the earlier sample until the next measurement. The tool uses the same resampled clock as the food. Reproduction of the **numerical** trajectory uses the separate, finer tool CSV. Intermediate pictures are a presentation interpolation. A face change interpolates its recorded appearance across the sample interval. No rotation about an invented overturn axis is implied.

### Surfaces

* **Mince.** [Pieces.swift](Pieces.swift) creates a seeded, irregular bulk with three or four curved strand patches per material parcel. One topology is cached for each parcel count. The Metal vertex stage moves the entire group by its recorded pose, scales x and z by area-equivalent radius and y by thickness, and raises it through the recorded gap. The macro strand shape and the texture coordinates remain tied to the same ID. Sub-parcel shapes overlap and protrude. Their individual volumes do not enter the budget. The change from red to opaque lean material responds to the model's protein indices. The shader responds separately to fat content, lipid melting, moisture, browning and degradation. Differences in cooked hue cannot be interpreted as measured Maillard extent. Pale flecks are illustrative.
* **Egg.** A 16 × 16 tile index identifies nearby parcels. Two [Metal kernels](Parcels.metal) reconstruct a visible height sheet on a 513 × 513 grid spanning 228 mm. The liquid footprint uses a broad compact smoothing kernel. Its support narrows as the depth-averaged **coagulated protein share** rises. A parcel-indexed wrinkle pattern rotates with each parcel and adds relief in proportion to that share. Heights use normalised local weights, including measured thickness and lift. An occupancy taper rounds the meniscus and lets gaps appear. The strongest contributor at a grid point provides the local surface channels. Mean coagulation controls relief independently of the visible face values. A curd-looking lobe can cover several network components or only part of one. Use the component data for connectivity. The sheet cannot resolve air under folds, stacked material or the detailed underside. Narrow openings can join across the finite kernel support. The projected relief is an illustration, not an estimate of curd dimensions.
* **Utensil.** A 64 mm leading edge and 38 mm ramp orient to the measured direction. Its top rises from 1.5 to 8 mm above the clearance. The back tapers, and the grip and ferrule are purely visual. The blade passes under lifted parcels. A column at the edge of the tool can visibly intersect its bevel during approach or release because the numerical model samples projected centres. To keep idle views unobstructed the tool stops casting a shadow above 35 mm and fades as clearance increases from 35 to 85 mm. This only affects presentation during non-contact motion.
* **Pan film and vapour.** Equivalent pool radius is the square root of measured pool area divided by π under the radical. The pool is centred with a seeded, slightly irregular edge. Colour uses the pool water share and a depth estimate from collected water and lipid at 1 and 0.91 g/ml. The central position, droplets and edge detail are artistic choices. The data cannot resolve the position of individual drips. Steam sprites originate near measured parcel centres. Their combined amplitude depends on the recorded total evaporation flux. No local vapour flow, bubble trajectories, optics, scattering or surface tension are resolved. Small glints, bubbles, fine egg surface grain and textures use procedural pan-space detail. They do not track individual fluid elements.

The [optical mapping](Coating.metal) uses Lab's physically inspired lighting with roughness, specular response, microstructure and shading choices specific to the material. None of these constants feeds back into the simulation. No downloaded textures, previous film frames or elapsed-time cooking presets are used.

## Scientific display modes

The continuous palette runs from indigo through teal at half-scale to amber at full scale. Values outside a range saturate. Weak shading preserves shape. Inspection uses the **uppermost recorded cell** for surface fields. The smooth egg mesh interpolates continuous surface channels between vertices. Categorical channels select one material contributor per triangle. Geometry is illustrative in all modes. Consult the recordings to extract numbers.

| Mode | Colour variable | Scale |
|---|---|---|
| 0 | Natural appearance | Qualitative |
| 1 | Temperature | 0–180 °C |
| 2 | Moisture | 0–100% wet basis |
| 3 | Protein denaturation | 0–100% |
| 4 | Cumulative parcel travel | 0–300 mm |
| 5 | Fat fraction | 0–35% wet basis |
| 6 | Protein coagulation | 0–100% |
| 7 | Current connected component | Categorical hues keyed by the minimum current member ID |
| 8 | Lower-face geometric contact | Violet lifted, amber in contact |

Component membership can change while a parcel keeps its ID. Similar colours do not establish membership. The projected area of the shaded pixels does not measure thermal contact. Use the simulation's area ledger.

## Native check

From this directory after generating all six recordings, run the following on an Apple Silicon Mac with Swift and Metal available.

```sh
bash probe.sh
```

The check reads all six runs and tests initial state equality, mid-sample geometry and held discrete properties, repeatable reads and treatment differences. At the same view and time, it renders each mode twice and compares raw image buffers. It uses 141 simulated seconds for mince and 189 for egg, except the support view at the first sweep's midpoint of 5 seconds. It saves 18 ungraded frame previews in `cache/probes`. [NativeProbe.txt](NativeProbe.txt) records the M2 Max result, image and input hashes. PNG metadata, compiler and driver can affect checksums across systems. The direct comparison checks repeatability on one run, not equality across machines. Shader output is independent of publication or validation of the food model.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. Experimental research only. Do not assess food safety or suitability for consumption from these images.
