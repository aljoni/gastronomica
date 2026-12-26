# Inside Gastronomica Lab

[Run the application](../README.md#run-lab) · [Repeat the research](EVIDENCE.md) · [Field mapping](../labs/macos/docs/StripRendering.md)

These captures show the native interface and the local scientific reports. Each pair comes from a controlled history. The pictures are outputs of the model. They do not establish cooking quality or safety.

## A steak through the depth

| 0 s · initial 8 °C sample | 314 s · after turning at 260 s |
|---|---|
| ![Raw 28 mm cut on the prescribed-temperature pan](media/steak-raw.jpg) | ![The same cut after searing and turning](media/steak-seared.jpg) |

The prescribed surface is at 232 °C. Geometry moves as water is lost. Press **C** to inspect the interior without cutting the simulated material or creating another exposed boundary. The camera angle on the right matches the initial view.

| Temperature at 314 s | Moisture at 314 s |
|---|---|
| ![Thermal profile with the cell inspector visible](media/steak-temperature.jpg) | ![Moisture through the same cut](media/steak-moisture.jpg) |

![Natural appearance inside a seared cut](media/steak-section.jpg)

The interior illustrates how a through-depth solution can be mapped onto a three-dimensional surface. Marbling and fine lateral variations in colour are procedural. Only the separate two-zone steak trial includes a lateral heat link.

## Albumen and yolk

| 0 s · raw | 54 s · one-sided heating |
|---|---|
| ![Raw translucent white around the yolk](media/egg-raw.jpg) | ![Partial opacity after 54 seconds](media/egg-set.jpg) |

The pan stays at 184 °C. Thin and thick regions heat at different rates. Optical response follows local estimates of transformation and moisture. The [reaction audit](../engine/docs/reaction-audit.md) explains why the current yolk network forms too early in a rheometer comparison.

## The first turn

| Initially flat | Immediately after turning at 120 s |
|---|---|
| ![Initial strip geometry on a 170 degree plate](media/bacon-start.jpg) | ![Lifted ends after first inversion](media/bacon-lift.jpg) |

| Before the turn | After the turn |
|---|---|
| ![A close view of the tips before inversion](media/before-turn.jpg) | ![The same view after inversion with no time advanced](media/after-turn.jpg) |

![Four-second native film excerpt showing the first turn](media/first-turn.gif)

The [recorded history](../labs/macos/examples/bacon-coupled.json) uses 11 longitudinal stations, two lanes and 40 through-depth cells per lane. The two visible rashers project the same solution. Inversion is a change of boundary orientation followed by equilibrium. There is no simulated toss or hand motion.

![Station support and contact readings](media/support.jpg)

Blue indicates low support and orange indicates contact within the assumed clearance. Maximum underside lift rises from 1.45 to 7.62 mm. Integrated support also rises, from 51.9% to 56.9%, then falls to 50.5% one second later. The rotation constraint is active. Neither surface roughness nor an absolute pressure-to-conductance law has been measured for this sample.

| Temperature section | Material section |
|---|---|
| ![Longitudinal heat field at the first turn](media/bacon-temperature.jpg) | ![The same cut with the material field selected](media/bacon-material.jpg) |

## Where the liquid goes

| 74 s · prescribed pan, added butter | 400 s · finite plate and separate exudate receiver |
|---|---|
| ![Butter foaming around the steak](media/steak-butter.jpg) | ![Steak section with the liquid balance open](media/steak-pool.jpg) |

These are separate trials. Each adds 15 g of butter at 4 °C after 60 seconds. On the right, the plate temperature can fall below its target. Melting in the tissue, lipid discharged to the pan and added butter are separate observations. See [pool accounting](../engine/docs/pool.md) and [the finite recording](../labs/macos/examples/steak-plate.json). The liquid outline and acoustic response are approximations.

## Explore a research question

![Offline mechanics report with the first inversion selected](media/contact-report.png)

The [mechanics report](../labs/macos/research/mechanics/report.py) lets you scrub through every second, change the contact model and choose a station. It reads archived outputs. The graph magnifies height to reveal shallow gaps. To build an offline copy, run the following from the repository root on an Apple Silicon Mac with a display.

```sh
cd labs/macos
./build.sh
./tools/graphics.sh
python3 research/mechanics/report.py build/gallery build/Findings.html
open build/Findings.html
```

![Earlier comparative research interface with egg temperatures in the uppermost thick-white cell](media/profile-report.png)

Open [the earlier comparison](../labs/macos/research/results/index.html) locally in a browser. This archive covers Core 0.4 and 0.5. Switch between time, depth, numerical refinement and mechanism controls. Its curves are predictions.

## Capture provenance

The installed Lab 0.3.0 gallery automated selection, simulation and camera movement. Each PNG contains the app's own AppKit controls and a Metal resolve of the corresponding state. The matched initial steak frame comes from a clean build of this repository with an additional pause for capture. The native images are full-frame JPEG exports. The two report images are WebKit snapshots after exercising the real controls. The silent GIF is a 544 × 340, 6 fps excerpt beginning 10.5 seconds into the 44-second [native film](../labs/macos/docs/Movie.md).

To regenerate the documentation assets, run the gallery commands above, return to the repository root and invoke `./tools/media.sh`. Optional GIF reproduction needs FFmpeg and the film. Choose a fresh movie filename.

```sh
(cd labs/macos && LAB_STRIP=1 ./tools/movie.sh build/bacon.mp4)
./tools/media.sh labs/macos/build/gallery labs/macos/build/gallery labs/macos/build/bacon.mp4
```

Review the resulting diff. Rendering depends on OS, GPU, font metrics and encoder. Use checkpoints and numerical exports for exact comparisons.
