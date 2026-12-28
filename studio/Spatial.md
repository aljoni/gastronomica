# One live tin in Studio 0.1.1 preview

The tin adds an optional sixth preparation alongside the five bulk stations.
It starts empty. A single Core `Kitchen` owns every preparation, its clock and
its balance. Selecting a view or turning the camera leaves the experiment
unchanged.

## A first comparison

Add 100 g of water at 20 °C to the Bowl. Advance 7 s. Admit a fresh tin with
10 g flour, 15 g water and 15 g egg at 20 °C. Set the tin exposure to 180 °C
and advance 600 s. Save this point. Change exposure to 20 °C for 300 s.
The Bowl has then evolved for 907 s and the tin for 900 s. Open the saved
point under a different filename to try another cooling boundary.

Reproduced model readings for this comparison are rounded to three decimals.

| Tin age (s) | Column height (mm) | Bottom layer (°C) | Top layer (°C) | Tin metal (°C) |
| ---: | ---: | ---: | ---: | ---: |
| 0 | 11.829 | 20.000 | 20.000 | 20.000 |
| 600 | 13.771 | 101.404 | 65.416 | 141.615 |
| 900 | 13.169 | 52.914 | 41.373 | 39.762 |

These are simulation results for one set of inputs. They cannot establish
food safety, readiness or suitability for consumption.

## Inputs and limits

* Choose 30–60 g total. Each of flour, water and homogeneous whole egg can be
  omitted or supplied at 1 g or more. Flour and egg together must contribute
  at least 10 g. The material and tin both start at the chosen 10–30 °C.
* The external air, radiative surroundings and rack start at 20 °C. Their
  shared prescribed temperature accepts whole degrees from 20 to 200 °C.
  Return to 20 °C for room exposure. The tin metal has finite heat capacity.
  Its temperature responds over time. The separate Oven station has no
  effect on this exposure.
* Admit one tin per session. It remains with its contents through heating and
  cooling. Existing bulk food stays in its station. Bulk moves, additions,
  splits, stirring and removal cannot target the tin.
* The 900 s limit starts at admission and includes all pauses in heating
  while simulated time advances. A paused clock consumes no time. The
  whole-kitchen limits of 86,400 s and 512 actions also apply. A step beyond
  either time limit is refused in full for every station. To continue beyond
  the tin study, reopen a branch saved before admission or start a new session.
* Any failed solver step restores the entire kitchen to the start of that
  request. An unsupported lipid transition in a bulk batch can therefore
  pause a tin experiment, too. No failure adds a command to the record.

## What drives the geometry

[SpatialTin.java](src/org/gastronomica/studio/SpatialTin.java) constructs a
fresh Core mixture in flour, water, egg order with no prior stirring or ageing.
A uniform `CellularSlab` projection enters once via `Kitchen.Deform`. Its
initial gas inventory and the metal's thermal energy are included in the
kitchen account. Changes to external conditions use `Kitchen.Expose`.
`Session.slab()` reads `Kitchen.body("Tin")` after the last committed tick.

There are 12 material layers from bottom to top and four 0.25 s substeps per
whole kitchen second. Each layer's `lowM` and `highM` come directly from the
current Core volume divided by the fixed bore area. Temperature, liquid water,
vapour, dry mass, gas volume, pressure and setting indices are available per
layer. The cylinder repeats each reading across its cross-section. No radial
gradient, free surface flow, splashing or lateral overflow is solved. The
model allows expansion above the rim. The height is never clipped in the
numerical reading. A viewing cut introduces no thermal boundary.

| Parameter | Preview value |
| --- | --- |
| Circular vessel | 32 mm inner radius, 30 mm rim, 21 J/K heat capacity |
| Base and side contacts | 100 and 25 W/(m² K) |
| Exposed metal | 0.008 m², emissivity 0.85 |
| Air exposure | 12 W/(m² K), emissivity 0.9, 0.012 m/s transfer, 1,200 Pa ambient vapour |
| Rack contact | 0.14 W/K |
| Initial pore gas fraction | 0.035 |
| Network | Native and set moduli 20 and 15,000 Pa, liquid viscosity 5 Pa s, slope 0.016/K, set viscosity 1,500 Pa s |
| Gas vents | Pressure relief 50/s, exchange 0.01/s |

The network and vessel coefficients follow the Core
[Kitchen body test](../engine/core/src/test/java/org/gastronomica/KitchenBodyTest.java)
with a circular bore. Transport and moisture use Core defaults. The same
effective network applies across this exploratory composition range. There
is no ingredient-specific calibration, resolved cavity fracture or physical
validation of the resulting geometry.

## File compatibility

Read the [alpha protocol](Protocol.md) for the original action grammar and
checkpoint framing. This preview imports GSA1 sessions and GSR1 records,
checks their original canonical bytes and continues the recovered kitchen.
It refuses to overwrite either alpha file type. Choose a new filename.

Preview saves use GSA2 with a GSR2 record, even for bulk-only experiments.
The new action rows are `tin` followed by flour g, water g, egg g and initial
°C, and `tinHeat` followed by exposure °C. Both carry the existing leading
kitchen second. The footer records admission time, target, tin age, metal
temperature, balance and per-layer readings. The complete Core image includes
the evolving slab. Replay checks the image fingerprint and canonical record.
Session loading additionally compares the binary image byte for byte before
restoring it. Alpha clients cannot read the preview format.

## Reproduction

With the preview test and application classes on `CP`, run from a JDK 21
shell. Use a dedicated output directory. The two alpha paths are optional
and must refer to a matching saved session and exported record.

```sh
java -Xmx512m -cp "$CP" org.gastronomica.studio.SpatialCheck "$OUT" "$ALPHA_SAVE" "$ALPHA_TSV"
java -Xmx512m -cp "$CP" org.gastronomica.studio.SpatialRange
```

[SpatialCheck](test/SpatialCheck.java) exercises the comparison above, clock
grouping, whole-kitchen and tin residuals, rejected operations, rollback,
restart, replay and optional alpha migration. It writes `tin.gstudio`,
`tin.tsv` and, when given alpha inputs, `migrated.gstudio`.
[SpatialRange](test/SpatialRange.java) exercises 14 compositions at two
starting temperatures and two exposure bounds for 840 s, then restores
and advances another 60 s at room exposure. All 56 cases completed and
restored. This finite test covers numerical operation at selected points.
It does not prove stability for every input or exposure history.
