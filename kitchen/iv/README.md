# The British Kitchen · Phase IV

## Can a gas pocket become a load-bearing hollow?

**The model can open and reclose internal gaps. It cannot yet predict the height, hollow structure or collapse of a Yorkshire pudding.** A reference preparation gains about 10 mL of gas by oven removal. Almost the same volume of condensed material disappears as moisture leaves. The depth increases only 0.097 mm at that instant. A door intervention changes the calculated result by less than the numerical uncertainty. Suppressing a gas escape path produces much larger structures under extreme pressures. Their appearance would be poor evidence for their physical reality.

[Equations and limitations](Model.md) · [Literature and measurements](Evidence.md) · [Whole-kitchen checkpointing](Checkpoint.md) · [Inputs](reference/inputs.csv) · [Results](reference/summary.csv) · [Step diagnostics](reference/steps.csv) · [Grid comparisons](reference/refinement.csv) · [Door differences](reference/door-grid.csv) · [External comparison](reference/analogue.csv)

### Reproduce from a new checkout

Use a full JDK 21 with java and javac on PATH and Python 3.9 or later. The calculations run offline after cloning. They require no renderer, additional Python packages or Gradle. Use a new result directory. Allow about 55 MiB for output and two JVMs with 400 MiB heap limits. The byte reference used Apple Silicon, Java 21.0.13.1 and Python 3.9.6. Inspect differences on other runtimes before drawing conclusions.

~~~sh
git clone --single-branch --branch research/british-kitchen-phase-iv https://github.com/aljoni/gastronomica.git
cd gastronomica
python3 -B kitchen/iv/run.py ../phase-iv
python3 -B kitchen/iv/compare.py ../phase-iv
~~~

Open **Inspector.html** in the result directory. Choose two preparations, play their recordings or step in time. Inspect depth and its components, pressure, temperature, liquid, vapour, stiffness, stress, contact and permanent damage. The vertical coordinate follows the computed material. Width is schematic. Each field section holds a recorded sample. The inspector draws no bubbles or invented surface contour. The 0.74 dispersed-gas warning is a geometric caution based on equal spheres. It does not establish a material failure criterion. Total gas includes any slit. The volume decomposition subtracts that slit from pore gas.

[run.py](run.py) builds only Core and the experimental clients. [compare.py](compare.py) requires the exact file inventory, [20 file digests](reference/SHA256SUMS), manifest and compact references. The manifest lists regenerated files including those too large to track here. The research branch carries source, small tables and the complete verification path. It leaves release packages unchanged.

| Output | Interpretation |
|---|---|
| inputs.csv, traces.csv, fields.csv | 32 arms. Full specimen every 5 s, 9,632 rows. Local material every 20 s, 39,520 rows. Initial state included. |
| summary.csv, analogue.csv | Sampled peak and endpoints, independent graph reading with its original uncertainty. |
| grid.csv, steps.csv | One-second series and solver-step diagnostics. Every accepted step contributes to the latter, including partial trajectories. A first-event time of −1 means absent. |
| refinement.csv, door-grid.csv | Distances in space and time and 36 signed contrasts. The 64-cell, 8 Hz comparator has its own error. |
| kitchen/ | Two independent processes, three concurrent specimens, branch intervention, five complete binary kitchen states, sampled histories and [audit](reference/kitchen/audit.txt). |
| audit.txt, Inspector.html | [Independent reconstruction checks](reference/audit.txt) and offline recorded-state viewer. |

### Experiment

[SeparationStudy](SeparationStudy.java) consumes the immutable [Phase III protocol](../iii/ExpansionStudy.java) and supplies the alternative mechanical and exchange laws. Mix 10 g flour, 14 g whole egg and 16 g milk for 60 s at effort 0.8, rest 540 s, start at 20 °C. Supply the gas inventory separately. The 64 mm bore and 30 mm rim are geometric idealisations. The tin has a finite 21 J/K capacity. The 210 °C target, 1800 s preheat and 10 s loading opening give a starting tin at 213.694 °C and air at 116.801 °C. The 20-second intervention opens the door at 480 s and closes it at 500 s. Move the occupied vessel to a 20 °C environment at 1200 s and continue to 1500 s. The unforced door control, exact repeat and intervention have the same history to the intervention boundary.

The reference has 16 layers, four damage zones and four steps per second. Compare 1%, 3.5% and 5% initial gas, a 10 °C start, a cooler oven, a 20 °C starting tin in the same hot climate, softer and stiffer setting, alternative wall and plane costs, permeability, diffusion and edge leakage. The wetter preparation exchanges 2 g flour for milk at fixed total mass. Its solids change too. Raising a separation or wall cost to 10⁶ J/m² is a limiting numerical control. The 30 g water and milk preparations are scale challenges. Exact quantities, assumptions and clocks are in the input table. No parameter was inferred from a target height.

### What happened

| Calculated observable | Uninterrupted | Door open for 20 s |
|---|---:|---:|
| Initial depth | 11.714 mm | 11.714 mm |
| Maximum depth at solver steps | 12.747 mm | 12.747 mm |
| Depth at 600 s | 12.511 mm | 12.525 mm |
| Depth at removal | 11.811 mm | 11.846 mm |
| Specimen mass at removal, including gas | 30.321 g | 30.373 g |
| Depth after rest | 10.180 mm | 10.196 mm |
| Maximum summed aperture at solver steps | 0.755 mm | 0.732 mm |
| Internally damaged bands by the end | 2 of 4 | 2 of 4 |
| Released wall bands by the end | 4 of 4 | 4 of 4 |

The first wall event occurs at 130.75 s and the first internal separation at 178.75 s. These are irreversible events. A gap can subsequently close. At removal, the reference gas volume change is +10.027 mL and the condensed volume change is −9.715 mL. The footprint is 32.170 cm². Gas volume includes the gap and must never be added to it a second time. Five-second sampling gives a peak of 12.745 mm at 470 s, already before the door event. The histories differ most transiently, by about 0.528 mm at 855 s on that grid. The largest difference is distinct from the end-of-bake difference.

* **Intervention.** Across 8, 16, 32 and 64 cells at 2, 4 and 8 Hz the open-minus-closed depths span −0.060 to +0.034 mm at 600 s, −0.012 to +0.047 mm at removal and −0.005 to +0.020 mm after resting. Even the sign changes. The nominal pair retains 0.051 g more mass with the door opening at removal. No collapse instruction exists.
* **Structural resistance.** At 5 s sampling the softer and stiffer arms peak at 14.298 and 12.308 mm. A 2.5 J/m² separation cost prevents internal damage in this trial. With two, four and eight zones, peak summed apertures are 1.093, 0.740 and 1.089 mm. The number of independent sites is an unresolved material length choice.
* **Escape.** Holding the wall attached or disabling its edge route gives sampled peaks of 45.293 and 44.646 mm. Gauge pressures exceed 150 kPa. Film geometry, pressure resistance, overflow and high-void transport are unsupported in this regime. The higher-diffusion case reaches 98.57% *dispersed* gas locally. Reject these as evidence for a realistic hollow.
* **External comparison.** The [prior readings](../iii/Measurements.md) from [Shiratori and Matsumoto, Fig. 7](https://doi.org/10.11428/jhej1951.30.231) indicate approximately 10, 43 and 59 mm of apparent rise at 600 s. The 30 g water trials gain 0.808, 0.531 and 1.015 mm at 150, 200 and 240 °C. The hottest graph value is at 250 °C. The ±2 mm graph allowance excludes specimen variability. The apparatus, mixing and observables are unmatched. The substantial underprediction survives. The data were already known during development, with no parameter optimisation or independent validation here.

### Numerical conclusions

The independent [audit](audit.py) reconstructs geometry, gas laws, dispersed conductivity plus series gaps, thermal and mass ledgers, energy bounds and structural invariants. Maximum absolute discrepancies in the main runs are 2.23 × 10⁻¹⁶ kg or less and 1.48 × 10⁻⁷ J or less. Energy covers specimen, interfaces and tin. Chamber forcing is external. Each run saves and restores its column every 100 s, 512 exact round trips including both endpoints. Seven complete histories coincide at shared times with the uninterrupted [grid programme](ZoneGrid.java). The [checkpoint experiment](Checkpoint.md) verifies full state in fresh processes, including an open gap in a resting preparation, plus 128 comparisons with standalone results. Playback does not control the physical timestep.

**The coupled model fails a spatial convergence test in practice.** At 4 Hz, peak control depths increase from 12.689 to 12.747, 13.564 and 14.375 mm as the cell count doubles. Peak dispersed fractions increase from 0.52 to 0.94. In the 240 °C milk case they reach 0.994 at 64 cells. The largest differences between the nominal control and 64 cells at 8 Hz over shared seconds are 2.337 mm depth, 2.336 mL of gap volume and 10.364 K in the centre diagnostic. That diagnostic interpolates between moving cell midpoints and can sample across a slit. It cannot resolve separate temperatures of the gas and two faces.

At 16 cells and 4 Hz, immediately reconnecting liquid on reclosure gives **174 opening and 174 closing transitions**. Keeping the damaged liquid path closed gives 13 and 13. With that same rule at 8 Hz there are two openings and one closure. Counts use exact positive aperture crossings, including very small excursions. These oscillations are a numerical warning, not a sequence of observed physical ruptures. The alternative remains executable. Changing resolution affects site selection, near-plane liquid access and transport. A band-normalised set stiffness alone does not establish mesh independence.

[refinement.py](refinement.py) checks all 48 ordinary trajectories and eight transport challenges, including 76,419 one-second observations. Four constant-channel cases stop at incompatible pore states. The high-permeability free-diffusion alternative exceeds the 100-reference-volume void bound at 32 and 64 cells. The two coarser completions have extreme gas fractions. [Step evidence](reference/steps.csv) retains the last accepted time and reason. Failed updates must leave readings, geometry and ledgers unchanged. No failed endpoint is filled in. Successful mass and energy tests cannot certify this physics.

### Verification and decision

Run the inherited kitchen references in separate fresh directories. The Phase II command also regenerates all 338 Phase I digests. Phase II adds 52 files and Phase III adds 14. See the [earlier reproduction guide](../iii/README.md) for the historical films. Gradle needs cached tools and test dependencies or an initial networked build.

~~~sh
(cd engine && ./gradlew clean build :cli:installDist :core:moistureVerification)
python3 -B kitchen/ii/run.py ../phase-ii
python3 -B kitchen/ii/compare.py ../phase-ii
python3 -B kitchen/iii/run.py ../phase-iii
python3 -B kitchen/iii/compare.py ../phase-iii
~~~

The research suite contains 435 inherited Java cases and 17 additions. [Gas and mechanics tests](../../engine/core/src/test/java/org/gastronomica/CavityMechanicsTest.java) include an analytical diffusion limit. [Kitchen tests](../../engine/core/src/test/java/org/gastronomica/KitchenBodyTest.java) cover restart, branching, malformed histories and rollback. [Damaged inspector inputs](display/damage.py) must be rejected. The [checkpoint instructions](Checkpoint.md) include optional CLI continuation.

**Prioritise measurement and targeted mechanics together.** First acquire paired height, section, mass, temperature and wall-release observations under the [prospective protocol](Evidence.md). Controlled laboratory measurements are still needed for the onset and energy of separation, hot permeability, edge venting and rewetting. In parallel, isolate localisation with a separately resolved interface and two face states, compare graded resistance against the two liquid limits, and test a coupled gas/thermal solve against rigid and deforming benchmarks. Require mesh-stable intervention effects and held-out measurements before using these mechanisms to show a real cavity or a collapse. The recorded diagnostic views are appropriate now. Final cinematic production remains deferred.

Experimental research software. These results cannot assess food safety, suitability for consumption or sensory quality. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
