# Tin resolution in Studio 0.1.3 preview

This page records the inherited implementation. For the 0.1.5 spatial pan, optical mapping and further tin refinement see [Spatial cooking](SpatialCooking.md).

Choose the resolution **before filling a new tin**. The standard setting uses 12 axial cells and four 0.25 s tin steps per kitchen second. The finer setting uses 24 cells and eight 0.125 s steps. Both keep the same 1 Hz kitchen clock, 900 s tin lifetime, recipe limits, physical parameters and [prescribed exposure](Spatial.md). The five bulk stations retain their original integration. Playback speed, screen quality and the camera have no effect on either grid.

The finer setting is a sensitivity test. In one hot 30 g preparation the two settings differed by **19.07 K** in mean absolute temperature across the common depth. Neither setting has been established as accurate against measurements. To compare them, save the kitchen before filling, then branch from that save with the same inputs, exposure schedule and elapsed seconds. There is no interpolation or change of grid in a live tin.

## What changes in Core

[SpatialTin](src/org/gastronomica/studio/SpatialTin.java) passes the chosen count to the initial uniform projection in `CellularSlab` and the chosen local rate to `Kitchen.Deform`. Both use the same pore fraction, network, transport, vessel and forcing. The cells subsequently change thickness with their computed volumes. A given cell number on one grid need not occupy the same depth on the other. Each cell spans the entire bore. The solver includes axial transport, local pore balance, structure and finite metal heat capacity. It cannot resolve a radial profile, a fracture path, spillage or a free-moving surface.

The comparison uses the actual bounds of every pair of occupied layers. For each overlapping depth interval, multiply its length by the absolute difference of the cell values. Sum these products and divide by the shorter column height. This compares piecewise-constant fields at equal physical depth above the base. It excludes any excess height, which is reported separately. The first and last cells are volume elements of different thicknesses on the two grids. Their temperatures are cell readings, rather than extrapolations to the faces.

## Matched heating and cooling

Start the Bowl with 100 g water at 20 °C. After 7 s fill the tin with 10 g flour, 15 g water and 15 g egg at 20 °C. Apply 180 °C for 600 s and 20 °C for a further 300 s. The Bowl readings were identical across the two Studio runs at both observations. The intermediate 12-cell case at 8 Hz runs directly in Core for attribution only.

| Tin age (s) | Cells | Tin Hz | Height (mm) | First cell (°C) | Last cell (°C) | Metal (°C) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 600 | 12 | 4 | 13.7710 | 101.404 | 65.416 | 141.615 |
| 600 | 12 | 8 | 13.7607 | 101.407 | 65.558 | 141.578 |
| 600 | 24 | 8 | 13.7096 | 102.203 | 65.674 | 140.807 |
| 900 | 12 | 4 | 13.1689 | 52.914 | 41.373 | 39.762 |
| 900 | 12 | 8 | 13.1587 | 52.829 | 41.411 | 39.712 |
| 900 | 24 | 8 | 13.1622 | 52.132 | 41.521 | 39.901 |

At 600 s, changing only the time step on 12 cells gave a mean absolute temperature difference of 0.122 K. Changing only the cell count at 8 Hz gave 0.956 K. Comparing the two selectable settings directly gave 0.948 K, 360.59 Pa for pore pressure and 0.0237 for the dimensionless support index. After cooling, the respective differences between settings were 0.654 K, 0.095 Pa and 0.0186. These absolute differences need not add. They measure numerical sensitivity without identifying which answer is closer to a physical tin.

## Stress cases

[NumericCheck](test/NumericCheck.java) repeats the 14 compositions in [SpatialRange](test/SpatialRange.java) at 10 and 30 °C initial temperature and 20 and 200 °C exposure on both selectable grids. All 56 pairs completed 840 s, restarted from a checkpoint, ran another 60 s at 20 °C and restored again. At both endpoints each tin had ordered, finite layer bounds, finite temperatures, positive finite pressures and absolute balance residuals below 10⁻¹⁰ kg and 10⁻⁵ J. These checks do not establish convergence or guarantee every permitted history will run.

The largest height difference at 840 s was 5.757 mm in the first recipe below. The largest common-depth temperature difference was 19.072 K in the second. Both began at 30 °C with 200 °C exposure. The 8 Hz and 16 Hz diagnostic runs isolate individual changes. Studio offers only the two paired presets.

| Flour / water / egg (g) | Height at 12 cells, 4 Hz (mm) | 12 cells, 8 Hz | 24 cells, 8 Hz | 24 cells, 16 Hz |
| --- | ---: | ---: | ---: | ---: |
| 0 / 15 / 15 | 32.276 | 30.606 | 38.033 | 37.140 |
| 10 / 20 / 0 | 17.648 | 17.657 | 15.256 | 15.256 |

In the first case the column exceeds the 30 mm rim. The model keeps the full bore area above the rim and has no lateral loss. A numerical height above the rim cannot predict actual overflow. In the second case, mean absolute temperature differences between successive columns were 0.077 K, 19.121 K and 0.066 K. Changing spatial resolution had the largest effect here even at the same local time step. Two meshes cannot establish an asymptotic error estimate. Further tests should refine the spatial grid independently and compare pressure, water loss and structure against measured histories.

## Records and independent checks

[Session](src/org/gastronomica/studio/Session.java) retains GSA2 framing and GSR2 action rows. The version is `0.1.3-preview`. The record header specifies `Clock_Hz` as 1 and the `Tin` row gives the actual layers and local Hz. A kitchen with no tin records the 12/4 default. The four-argument `addTin` also selects 12/4. The six-argument overload accepts only 12/4 and 24/8. `tinLayers()` and `tinHz()` expose the committed pair. A failed fill leaves the choice uncommitted. Replay checks the exact header, action order, body, checksum and resulting Core fingerprint. Binary loads also compare the full Core image with independent replay.

Original 0.1.0-alpha, 0.1.1-preview and 0.1.2-preview files are import-only. Use Save As with a new name. With one original save and matching TSV from each release, both loaders reproduced the same embedded Core bytes after migration. Tests copied those older inputs to arbitrary filenames and confirmed both save and export refused to replace them. An older tin keeps its 12/4 grid. Current files cannot be opened by those clients.

With JDK 21 and the compiled Core, Studio and test classes on `CP`, run the following from a shell. Use a fresh output path. For the migration checks supply actual matching pairs in release order. Omit all six paths to run the other checks alone. The range sweep runs separately.

```sh
java -Xmx512m -cp "$CP" org.gastronomica.studio.NumericCheck "$OUT" \
  "$ALPHA_SAVE" "$ALPHA_TSV" "$STATION_SAVE" "$STATION_TSV" "$ROOM_SAVE" "$ROOM_TSV"
java -Xmx512m -cp "$CP" org.gastronomica.studio.NumericCheck --range
```

The first command also tests a refused fill, post-fill changes, a failed bulk phase transition during tin heating, the time limit, altered headers with valid checksums, identical continuation after load and export replay, and different grouping of the same elapsed seconds. The original `SessionCheck` and `SpatialCheck` remain applicable to the default mode.
