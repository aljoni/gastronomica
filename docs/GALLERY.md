# Inside Gastronomica Lab

## The Art of Lasagne in Lab 0.8.0

The [research panel](../labs/lasagne/README.md) follows both oven conditions. Vertical position is height above the base. Select one material cell and the lower plot follows that cell even when the height changes. The colour scale shows mass fraction. The thickness of a colour band alone cannot give the water mass.

![The 180 °C study after rest, showing a local water probe and the paired 160 °C trace](media/lasagne-moisture.png)

This application-only view comes from the extracted Apple Silicon package running the [reference recording](../lasagne/reference.sha256). It is a scientific display of the column. [Film rendering](../lasagne/film/Picture.md) uses a separate Mac pipeline.

## The live wok in Lab 0.7.0

These three application-only captures come from the extracted packages. The workbench projects a short control sequence, independent of the [longer film protocols](WOK.md). Choose a parcel and compare its thermochemical history across a change in support. The contact field counts pieces. The elevation view projects off-axis pieces onto a central profile.

| Windows · contact | Apple Silicon · elevation | Linux · oil depth |
|---|---|---|
| ![Windows parcel probe](media/wok-contact.png) | ![Mac elevation view](media/wok-elevation.png) | ![Linux oil field](media/wok-oil.png) |

## Earlier investigations

See [Lab 0.6.0 offline film studies](../labs/studies/README.md) for four interactive comparisons and the [release evidence](DYNAMIC.md) for their source records. The captures below retain their original versions.

[Run the application](../README.md#run-lab) · [Repeat the research](EVIDENCE.md) · [Field mapping](../labs/macos/docs/StripRendering.md)

These captures show the native interface and the local scientific reports. Each pair comes from a controlled history. The pictures are outputs of the model. They do not establish cooking quality or safety.

## Cross-platform Lab

The 0.5.0 Windows client ran on a GeForce GTX 670. The Linux x86-64 client ran in a virtual X11 display with Mesa llvmpipe. The window captures below combine the application controls with the actual framebuffer. The upper row shows a fresh egg. The lower row shows the same baked specimen after cooling, selected at cell 20 of 40. Use the [qualification report](CROSS-PLATFORM.md) for the measurements and limitations.

| Windows 11 · OpenGL | Debian 13 · software OpenGL |
|---|---|
| ![Windows egg workbench at tick zero](media/win-egg.jpg) | ![Linux egg workbench at tick zero](media/linux-egg.jpg) |
| ![Windows oven replay in temperature section mode](media/win-probe.jpg) | ![Linux oven replay in temperature section mode](media/linux-probe.jpg) |

### One turn across three renderers

The coupled strip turns at 120 simulated seconds. Orange denotes supported regions. The two visible strips repeat one solution. Each backend generates these views from the same commands. The [comparison protocol](../labs/desktop/Rendering.md) uses the original lossless images. These gallery files are JPEG copies for browsing.

| M2 Max · Metal | GTX 670 · OpenGL | llvmpipe · OpenGL |
|---|---|---|
| ![Reference support after turning](media/metal-support.jpg) | ![Windows support after turning](media/win-support.jpg) | ![Linux support after turning](media/linux-support.jpg) |

[Watch the published film](https://youtu.be/MLorS1j9eEc). The film illustrates the art direction. The verification frames come from the running software.

## Baking and cooling

Lab 0.4.0 · Apple Silicon · [Replay the 41 minute session](../labs/macos/examples/bake-cool.json). The oven clock leads the specimen by 60 s. The 300 g preparation includes a separate hour of proof before the loading event. Images use the installed native client, without painted overlays.

| Empty at 210 °C | At insertion |
|---|---|
| ![Prescribed chamber and dough settings](media/baking-preheated.jpg) | ![Proofed dough on the baking stone](media/baking-dough.jpg) |
| **15 min of baking** | **35 min of baking** |
| ![Expanded dough before extensive colour change](media/baking-spring.jpg) | ![Browning and surface drying after 35 minutes](media/baking-loaf.jpg) |

| At insertion | After 15 min | After 35 min |
|---|---|---|
| ![Initial section](media/baking-section-raw.jpg) | ![Early setting at the base](media/baking-section-developing.jpg) | ![Set interior and dry exterior](media/baking-section-baked.jpg) |

The same simulated depth field is projected through a rounded silhouette. Pores and score marks are procedural. The section introduces no new heat or moisture boundary.

| Temperature at 15 min | Water fraction at 15 min |
|---|---|
| ![Cell temperatures](media/baking-temperature.jpg) | ![Water field](media/baking-moisture.jpg) |
| **Local setting and crust** | **Five minutes after removal** |
| ![Blue unset regions, cream set regions and amber crust](media/baking-structure.jpg) | ![Cooling in air, shown on the board](media/baking-cooling.jpg) |

### Adding a specimen to a running pan

| Butter alone, elapsed 178 s | Same plate and medium, steak added 50 s earlier |
|---|---|
| ![Butter heating before placement](media/baking-butter.jpg) | ![Inserted steak with live plate and liquid readouts](media/baking-loaded.jpg) |

[Replay the plate experiment](../labs/macos/examples/preheated-pan.json). For new captures, build Lab, then run `LAB_BAKING=1 ./run.sh --gallery "$PWD/build/baking"` from `labs/macos`. The automated session opens a real window and writes 14 PNGs, both recordings, their final profiles and action histories. [Film workflow](../labs/macos/docs/Movie.md) · [Model and limitations](BAKING.md).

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
