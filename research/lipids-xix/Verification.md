# Numerical qualification and replay

These are tests of the implementation and declared models. No physical experiment was performed. The [protocol](Protocol.md) proposes how an independent laboratory could challenge the assumptions.

## From editable input to an observation

Run [run.sh](run.sh) from a full checkout. In the extracted source kit compile the laboratory directly. With a JDK 21 on your path, use new destinations on each invocation.

```sh
mkdir classes
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d classes source/*.java lab/*.java
lab=org.gastronomica.research
java -Xmx1g -cp classes "$lab.Hob" lab/Direct.hob Original
java -Xmx1g -cp classes "$lab.Hob" lab/Direct.hob Stop - 0 127
java -Xmx1g -cp classes "$lab.Hob" lab/Direct.hob Resume Stop/history.pan 127
cmp Original/history.pan Resume/history.pan
java -Xmx1g -cp classes "$lab.HobFilm" Original/history.pan lab/Surface.mshot 3840 200 New.png
java -Xmx1g -cp classes "$lab.HobLab"
```

For the packaged declarations see [Hob.java](lab/Hob.java). The first line of HOB1 gives family, floor rings, material resolution, coupling steps per second, pan and sample °C, oil mL, three mPa·s values at 35/50/65 °C, column contact in W/(m² K), column latent kJ/kg and access multiplier. Each subsequent line gives cumulative end seconds, absorbed watts, Centre or Ring and signed degrees. Only OIL accepts nonzero tilt. COLUMN uses layers, contact and latent terms. TILE and FLOOR use the body resolution and access factor. The other entries in those families are inactive. Under EMPTY the material parameters are placeholders. All use the same finite metal. Fractional temperature starts use the same enthalpy inversion on creation and restart.

To test a new history, copy [Direct.hob](lab/Direct.hob), change the final zero watts to 32 and run the copy with a new destination. Append `Original/history.pan 56` to branch at the in-app observation. A fork preserves the entire prefix. It cannot alter initial conditions, numerical resolution or past drives. The separate [history driver](History.java) performs the paired resolution study in extended mode. Unknown temperatures and excessive timesteps are refused. A rejected calculation is discarded. Do not continue a partially advanced trial object.

## Independent checks and findings

* [Thermal criteria](heat/Criteria.md), [142 reference rows](heat/Reference.csv) and [independent radial tests](heat/README.md) include exact projected modes, explicit integration, storage and a resolved wall challenge. Halving grid spacing gives approximately fourfold improvement in the tested moments. Time refinement gives roughly twofold improvement.
* [Structured thermal tests](structure/README.md) include a separate constant-property mixed-boundary analytical profile. Maximum absolute error falls from 0.13537 to 0.00213 K at 4 and 32 layers with corresponding step refinement. Java and a separate Python enthalpy implementation agree for a fixed floor. No such agreement establishes the actual phase curve. The prolonged residual trial reaches local cooling after about 150.5 s. A more striking matched-temperature example fails at finer resolution after 61 complete seconds.
* [Oil controls](oil/README.md) bound observed volume and mechanical ledger errors below 1.3×10⁻²⁰ m³ and 1.3×10⁻¹⁹ J in that suite. The pan-driven variant uses separate rejection limits of 10⁻¹⁴ m³ and 10⁻¹² J. The [interface comparison](interface/README.md) tests the omitted surface force separately.
* [Direct](Direct.md) includes an independent area operator, signed reciprocity and angle cancellation, separate metal, coupling, body and film sweeps and mass and origin balances. Time refinement and conserved totals do not establish local accuracy. The independent [coupling suite](Coupling.md) separates heater, film and load feedback. [verify.py](verify.py) reads whole-second observations, integrates the prescribed drive and checks signed energy, inventory and limits separately. Its 10⁻⁶ J ledger criterion applies to absolute residual, not model error.
* A fresh JVM resumes the 127 s state including cell enthalpies, compensation terms, deformation history, material inventories and time. A 30 s oil branch gives the fresh Reverse trajectory. A continuation at 31 s with a changed prior inclination is refused. Corrupt bytes, a cancelled run and a rejected edit leave the last completed record available. A zero-second restart from a 25.1 °C sample exposed rounding disagreement before canonical initialisation. That case now tests every whole-second branch before 5 s.
* [Component tests](lab/HobDeskTest.java) exercise rendering, spatial selection, history, wheel, mapped keys, edit, compare, save and reopen, corruption, cancellation and export. The software view omits film cells below its 10 µm visibility threshold. Those cells remain in the budget. A high ring index previously risked identifying a wall. A separate identifier range now covers the 10,000th ring. Comparisons suppress incompatible transition definitions. These tests do not establish keyboard, operating system or graphics compatibility across devices.
* The [reference hashes](results.sha256) cover 15 complete scientific journals and 15 tables. The file format contains canonical input, last tick, full state bytes at every second and SHA-256. Loading regenerates and compares the entire trajectory. A hash detects changes. Authentication needs a trusted reference. Playback observations, exported CSV and camera projects are not independent restart states. NaN for a centroid or index means inapplicable. A zero field outside its family is a placeholder. Compare bytes on the same runtime, inspect numeric deltas and event brackets on another platform. Fonts and colour management can change raster hashes.
* Extended mode includes the finer coupled comparison, the branch study and previous numerical workflows. XV still compiles the active Core and checks historical hashes. When rebuilding its original download only, the packager uses a [frozen sheet-only source](../lipids-xv/archive/IslandRig.java) with SHA-256 e5ea5d7abd43c22d07b941637e471834a4ab2a8dc6190a1e2b035f45b5a229fa, identical to the old kit. This prevents the added floor interface changing the historical download. The XVIII extended run also invokes XVII and the original butter checks.

## Cost

On one M2 Max with a 1 GiB Java heap ceiling and concurrent work, the Direct 360 s run at 64 rings, 4³ body, 30² film, 4 exchanges/s took 3.78 s including recording, excluding file writing. Its journal is 20,384,730 bytes. The 60 s Reverse 64² film at 10 exchanges/s took 0.197 s with 2,035,835 bytes. Column at 16 layers and 20 steps/s took 0.020 s over 180 s with 126,825 bytes. The full standard test path took about 179 s in a timed pass. Performance varies with storage, load and warm-up. A heap estimate refuses excessive recording plans. Shorten the horizon or use a larger heap within available capacity. Rendering and display speed have no role in integration. Larger body runs can become costly well before the metal solve does. Use convergence by observable, especially for first events and patch-scale measurements.
