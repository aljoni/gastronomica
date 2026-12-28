# Lipids IV · What got out, and where did it come from?

> For exact historical comparisons use the [pinned study runner](../README.md#reproduce-a-study). Run the chapter commands below in a full checkout of its corresponding public snapshot.

**Computational benchmark.** A temporary obstruction redirects oil into the other collector, delays discharge and changes the inferred source map. Even a perfectly weighed catch need not measure how much liquid first became available to move. The strongest next experiment is to vary collection resistance using a *known* liquid input before trying to infer a tissue law from drippings.

Start with the [evidence register](Evidence.md). The [network equations](Network.md), [receiving film](Pan.md), [butter and cheese studies](Dairy.md), [physical discrimination plan](Validation.md) and [architecture audit](Boundaries.md) describe the scope and experimental assumptions. The parent is [Lipids III](../lipids-iii/README.md) at 5b3edc4ca79daa7e5f648310a05761e13d6ffeff. New Core components have no graphics dependency. All existing numerical components, projects and Kitchen safeguards retain their previous semantics.

## What changed in the three hours?

A 768 g beef-inspired test block begins uniformly hot at 55 °C with 122.1888 g of liquid lipid. Fixed water and dry matter, geometry and preloaded pressure storage are assumptions. Only retained and mobile oil can exchange mass. Pressure-driven oil transfers carry sensible heat. Both supported arrays see 90 °C air and identical initial plates. In one run only, West outlet conductance falls to 2% from 60 to 120 min. Here and below figures are conditional model outputs. No matched roasting observations have been supplied.

| Diagnostic | Open throughout | West restricted for hour two |
|---|---:|---:|
| West well storage at 120 min, g | 1.3150 | 2.6552 |
| West gauge pressure at 120 min, Pa | 197.25 | 398.27 |
| West delivery over minutes 120–130, g | 1.1735 | 2.3710 |
| Net West → East well transfer by 180 min, g | 0.00014 | 2.25009 |
| Retained in original sites at 180 min, g | 25.9806 | 26.2732 |
| Mobile inside block, g | 62.3044 | 63.5212 |
| Stored in both wells, g | 2.6237 | 2.6865 |
| West / East delivered, g | 15.6406 / 15.6396 | 11.8003 / 17.9076 |
| Both delivered, g | **31.2801** | **29.7079** |

Removing the obstruction produces a temporary increase in discharge. It does not restore equal catches over the observation window. The three-store analytical test gives reverse flow to a low-pressure branch. The hot-block trials show some internal upward flow but zero well-to-specimen return. Sealing both exits gives zero collection even with substantial redistribution. Disabling lateral paths and the well connection in the restricted case gives 29.1474 g. Disabling only the well connection gives 29.3362 g. The independent-path III solver, with the new hot start and permeability scale, gives 51.7419 g for the dispersed layout. That comparison changes several constitutive assumptions at once. Neither agreement nor improvement relative to a measured yield follows.

### Identifiability and sensitivity

* Moving the same enriched layer from top to bottom changes collection from 18.8543 to 51.6231 g. Reducing the outlet conductance eightfold gives 9.0601 and 28.6437 g. A different seam composition gives 28.4910 g at nominal settings. Halving the dispersed sample height also halves its starting mass. Its 26.3046 g cannot be compared as a pure thickness effect.
* At nominal dispersed geometry, outlet conductance from ⅛ to 4× changes delivery from 16.3864 to 36.3871 g. Increasing well capacity from 2 to 32 g changes it from 33.1036 to 24.2346 g. Doubling permeability and halving viscosity give identical recorded tables at 47.2226 g. Only their ratio enters the specimen conductances. Substituting the upper water-permeability scale for minced burgers gives 0.000229 g. This deliberate out-of-domain test illustrates a parameter risk.
* With constant mobility coefficients, changing contact from 15 to 240 W/(m² K) or delaying heating cannot change collection. This null result is built into those equations. With a trial temperature-dependent viscosity the contact contrast gives 27.4575 vs 28.8164 g. Reducing air temperature for hour one gives 25.7002 vs 28.4051 g at standard contact. Independent viscosity, area and temperature observations are needed. None of these ranges is a confidence interval.

### Resolution and attribution

The selected 10 mm source has centre (55,35,25) mm and index 233. Of its initial 724 mg, direct tracing at the standard settings accounts for 234.387 mg delivered West, 52.376 mg East, 272.848 mg mobile or stored and 164.389 mg still retained. A receiving-well query uses a reverse accumulation of the realised mixing fractions. It agrees with the direct tracer on this mesh. This is an accounting check and cannot establish a microscopic path.

| Pitch mm | Step s | Total g | Selected source → East mg | Upward across middle plane g |
|---:|---:|---:|---:|---:|
| 10 | 4 | 31.280121 | 52.376 | 0.03811 |
| 10 | 2 | 31.268822 | 52.331 | 0.03791 |
| 10 | 1 | 31.263174 | 52.308 | 0.03781 |
| 5 | 1 | 30.557901 | 61.639 | 0.08275 |
| 10/3 | 1 | 30.210897 | 64.456 | 0.09934 |

Subdivide the same physical source and sum its descendants. Temporal differences shrink. Spatial differences remain consequential even when the gross collection looks stable. The restriction effect persists at 5 mm and 1 s (−1.4242 g vs −1.5718 g at 10 mm). Upward flow through a fixed plane is small and poorly resolved. Summing over *all* faces would count the same oil repeatedly as the grid changes. Do not interpret small individual contributions as settled. Full donor mixing within each site contributes numerical dispersion.

Across the 42 controls, ten-minute audit maxima for absolute oil, enriched mass, thermal and mechanical residuals were 2.89×10⁻¹⁴ kg, 5.31×10⁻¹⁵ kg, 1.95×10⁻⁷ J and 7.60×10⁻¹³ J or less. [Independent Python calculation](independent.py) checked the nominal dispersed case through 2700 updates, 139008 local records, 181 totals and 720 inlet receipts. Maximum local absolute differences were below 5.41×10⁻¹³ K, 1.71×10⁻¹² Pa and 5.87×10⁻¹⁶ mg/s. See independent.json for all errors. Numerical agreement and analytical checks qualify the stated discretisation only.

## Reproduce from a clean checkout

Run from the repository root. Use JDK 21 and Python 3 with the standard library. Exact byte references were recorded on Apple Silicon with Homebrew OpenJDK 21.0.13.1, Python 3.9.6 and the local compression library. Use new paths. The study takes about 28 MiB excluding scratch and classes. Preserve failed runs. Check free space before larger sweeps.

~~~sh
B=research/lipids-iv
work=$(mktemp -d)
sh "$B/run.sh" "$work/study"
(cd "$work/study" && shasum -a 256 -c -) < "$B/reference.sha256"
python3 -IB "$B/inspect-iv.py" "$work/study" "$work/Inspector.html"
python3 -IB "$B/pan-view.py" "$work/study" "$work/Receiver.html"
sh "$B/compile.sh" "$work/classes"
python3 -IB "$B/queue-check.py" "$work/check" "$work/classes"
java -cp "$work/classes" QueueIV "$work/part" minute 5392 - marbled blocked
java -cp "$work/classes" QueueIV "$work/end" terminal 10800 "$work/part" marbled blocked
~~~

On macOS run sh "$B/perf.sh" "$work/classes" "$work/perf" for three fresh terminal-only processes per resolution and a separate high-recording run. Run the existing Gradle test and :core:javadoc tasks in engine for library regression. Other platforms and runtime versions require new verification.

QueueIV accepts unique identifiers from [the registered jobs](SweepIV.java). A clock is an absolute integer second on the job's step grid. Use terminal for the final row or minute for aligned samples plus the requested endpoints. Each completed job also saves an exact binary continuation with a checksum and an input and class fingerprint. Resume only from a completed checkpoint with its matching build. Use trusted records, keep the prior directory, disregard incomplete files and choose a fresh destination. Checkpointing is explicit at requested boundaries. A killed process can lose work since its last completed save. A terminal image has no earlier minute history or per-edge tape. It cannot be scrubbed backwards without recomputing. The four full histories for graphical inspection come from TraceIV.

The [manifest](reference.sha256) covers the complete set of 20 output files including record.json with model versions, input hashes and file roles. Parameters and maps are defined in the hashed drivers. Values in CSV tables are predicted or prescribed test inputs, with derived ledgers and errors. No measured observations are imported. Keep exact comparisons distinct from a later numerical tolerance study.
