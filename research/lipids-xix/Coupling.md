# The same pan reading can hide a different history

[Reproduction driver](Coupling.java) · [Main controls](Coupling.csv) · [Higher resolution](CouplingHigh.csv) · [Film heat intervention](CouplingFilm.csv) · [Pan evidence](heat/README.md)

Use the supplied Hob experiments as defined in [Hob.java](lab/Hob.java). These are controlled numerical comparisons. Nothing was fitted to a physical cookware or ingredient experiment. Each reported trajectory is interrupted halfway, restored from its state bytes, checked for identical serialisation and continued. Solver clocks and ledger checks continue at their own resolutions. The CSV contains the midpoint and end, with cumulative maximum absolute balance defects sampled after each full second. Empty fields denote unavailable probes. Mask zero height outside the specimen controls and zero film outside the oil and tile controls. A tile onset of −1 means none observed.

## A matched test and an apparently better match that failed

At 180 s **both** trials below have received 4320 J. Their central pan cells read 38.726149447 °C. Each starts with an identical 12 °C column on 38 °C metal. They differ only in the timing of **absorbed** heat on the same annular footprint.

| Three successive 60 s powers in W | Transfer into column, J | Mean progress | Wall °C |
|---|---:|---:|---:|
| 24, 24, 24 | 360.805 | 0.41536 | 37.580 |
| 34, 9.471606772392988, 28.528393227607012 | 361.738 | 0.41700 | 37.394 |

The second history was constructed to match the first reading. Bisect only the middle power on [8, 11] W using the calculated central temperature, assigning the remainder to the last interval. The optimiser never uses sample energy or progress. At 128 rings, 64 column layers and 256 substeps/s the **unchanged** powers still put centre readings within 0.00023 K of each other. The difference in transfer is 0.934 J and in progress 0.00163. This delicate contrast is smaller than sensitivity to unknown contact properties. No claim of physical detectability. A single temperature cannot specify the metal field, heat losses and sample enthalpy simultaneously.

A more conspicuous trial (UnstableMatch) began with 12 W on a central disk, switched to an annulus and matched the endpoint by bisection over 40–42 W. At 16 layers it showed a progress difference of about 0.0081. Both 32 and 64 layers instead required an unsupported local cooling increment after 61 complete seconds. Retain this result as an example of a coarse grid hiding an applicability failure. Do not animate it as a qualified full comparison.

## Can the sample change the pan?

Column starts at 12 °C. Warmer starts at 18 °C. A 40 mm diameter, 5 mm fixed disk has 4.5 kg/m² loading, synthetic 200 W/(m² K) contact and a 105 kJ/kg trial phase budget. Use 16 layers, 64 rings and 20 steps/s. The specimen is one-dimensional and the response index is a hypothesis for enthalpy, not an assayed liquid mass fraction. Each explicit transfer uses the old pan patch mean and a sample half-cell in series. Exactly the same joules leave the metal. Heating-only operation refuses a negative net energy increment in **any** layer.

* Under the 24 W annular drive at 180 s the empty centre is 39.795 °C. Adding the cold sample brings it to 38.726 °C. Zero contact reproduces the empty value and the sample stays at 12 °C. The warmer start absorbs less heat, 334.74 instead of 360.81 J, but reaches higher progress, 0.45660 instead of 0.41536.
* Residual starts with a 38 °C pan, 12 °C specimen and **no supplied power**. At 120 s the sample has received 239.376 J and mean progress has reached 0.24816. The metal has given up 2348.58 J, including 2109.20 J of environmental loss. The original 180 s trial is refused. At 20, 40, 80 and 160 substeps per second the first forbidden increments start at 150.450, 150.475, 150.500 and 150.50625 s respectively. Those times describe rejection at fixed spatial resolution. They do not date actual crystallisation. The driver also rejects two substeps/s for this column, and a 400 W central input that leaves the trial window.
* Holding 64 rings and 256 steps/s, increasing 4→8→16→32→64 layers gives 351.47→358.58→360.79→361.23→361.36 J. Mean temperature is nonmonotone with grid size. First and last cells move with resolution. A comparison at the same depth requires averaging over common intervals. Holding 16 layers and 20 steps/s, 16→256 rings gives 360.693→360.813 J. Holding 64 rings and 16 layers, 10→160 steps/s gives 360.824→360.789 J.
* Independently prescribing contact at 100 or 400 W/(m² K) gives 275.96 and 416.57 J, progress 0.299 and 0.488. A separate ±10% latent budget sensitivity test gives 351.92 and 368.95 J, progress 0.440 and 0.394. These are perturbations, not probability bounds. Neither a zero contact experiment nor a fitted endpoint identifies a property distribution.
* A different test holds the metal at exactly 38 °C for 180 s, with initial sample 18 °C. Java and the separately implemented Python slab benchmark agree on 24.0481997203 °C mean, 0.451679604189 progress and 262630.226447 J/m². This checks implementation against the same physical assumptions. A prescribed bath cannot quantify reciprocal feedback.

## Release from the insert

Use the inherited XV body and 30×30 receiving tile. The 60 mm square insert exchanges energy through the **area-equivalent** centred disk of the metal pan. The centre is not an isothermal setpoint. The insert starts at 15 °C, the main pan at 49 °C. Its heater link draws 0.6 W/K from the pan. The legacy insert's separate 0.02 W/K path to 15 °C remains. A central 32 W drive runs for 180 s, then switches off for 180 s. Four exterior sides become active at every tested body resolution. The prescribed accessibility and finite tile restrict the interpretation.

| Cells per body axis | First delivery step, s | Height at 360 s, mm | Film at 360 s, mL |
|---:|---:|---:|---:|
| 3 | 36.75 | 15.482 | 0.295517 |
| 4 | 33.00 | 15.362 | 0.280260 |
| 5 | 30.75 | 15.208 | 0.285328 |
| 6 | 29.25 | 15.292 | 0.284957 |
| 8 | 27.50 | 15.215 | 0.276480 |

**Onset has not converged.** The smallest resolved basal cells heat differently as the mesh changes. The first delivery step denotes positive transfer, with no optical threshold. At four cells, doubling time resolution from 4 to 8 exchanges/s shifts onset to 32.75 s and the final film by −0.000042 mL. Doubling pan rings alone changes final volume by less than 0.000003 mL. These small differences do not settle the body or tile error. The receiving grid is held fixed. There is no claim of free travel to the full rim or exact source tracks.

At four cells the film grows from 0.05847 to 0.28026 mL **after** power removal. The body ends at 6.94777 g, with 0.25223 g on the tile. The retained control ends at 7.2 g and 15.204 mm. Removing the insert entirely raises the terminal pan centre from 38.684 °C to 39.412 °C. Disabling release changes both the mass distribution and thermal history. It does not isolate which one matters.

The separate **ReplacedFilmHeat** intervention leaves release enabled. An ideal actuator restores the signed local heat removed from the insert by film exchange, debiting an independent external account. For four cells it supplies a net 2.9611 J, reduces pan-to-insert transfer from 696.622 to 694.131 J and raises mean final body temperature by 0.01665 K. This paired mean difference is positive at three and five cells as well. The change is small compared with body resolution effects. This auxiliary actuator is a headless identification control only. Never add its heat to ordinary trials or interpret it as passive energy creation.

## Initially liquid controls

These begin with 1.6 mL and use the local metal temperature as a one-way viscosity input. They do not exchange finite liquid sensible energy with the plate. After 60 s at 2.5° the centroid displacements are 32.33, 33.23 and 35.70 mm for the olive, canola and safflower viscosity substitutions. Reversing the incline at 30 s instead leaves the first profile at 8.69 mm. For this reversal alone doubling the oil grid gives 8.87 mm, doubling the exchange frequency 8.70 mm and doubling pan rings 8.69 mm. Level flow keeps the centroid centred. Neither symmetry nor the volume check identifies front position, wetting or local provenance.

## Reproduce

In the research folder containing this document, with JDK 21 and unused output names, run

```sh
set -eu
core=../../engine/core/src/main/java/org/gastronomica
dest=$(mktemp -d)
javac -encoding UTF-8 --release 21 -d "$dest" "$core"/Island*.java "$core"/Bridge.java "$core"/PanHeat.java "$core"/PanOil.java "$core"/PanSample.java "$core"/PanPatch.java lab/Hob.java Coupling.java
java -Xmx512m -cp "$dest" org.gastronomica.research.Coupling > "$dest/main.csv"
java -Xmx512m -cp "$dest" org.gastronomica.research.Coupling --replace > "$dest/replace.csv"
java -Xmx512m -cp "$dest" org.gastronomica.research.Coupling --high > "$dest/high.csv"
cmp Coupling.csv "$dest/main.csv"
cmp CouplingFilm.csv "$dest/replace.csv"
cmp CouplingHigh.csv "$dest/high.csv"
```

Standard error retains rejection diagnostics. On an Apple M2 Max the three runs took around 24.5, 12.9 and 109 s respectively. The 256 MiB heap trial correctly refused the 8-cell setup on its estimated journal budget. The reported version uses 512 MiB for all runs. Comparison by bytes is a same-runtime test. Verify per-observable differences before interpreting mismatches. Across the main controls the largest sampled energy residual was below 2.71e−10 J, mass error below 9e−19 kg and free-oil work defect below 6e−20 J. Zero mass and work diagnostics outside their test families are placeholders. No column mass moves. Published precision supports reconstruction and exceeds any demonstrated physical accuracy.
