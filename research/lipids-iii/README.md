# Lipids III · From a source cell to the collecting plate

> For exact historical comparisons use the [pinned study runner](../README.md#reproduce-a-study). Run the chapter commands below in a full checkout of its corresponding public snapshot.

Computational checkpoint, supported-joint/2. Read the [predeclared questions](Continuity.md) and [measurement programme](Validation.md). This is research on a controlled apparatus. The collection values below are conditional predictions. No physical batch has been validated and none of these runs assesses food safety.

## What to try first

1. In the offline **Inspector**, select marbled and closed, seek to 180 min, then select the crystalline, mobile and delivered fields. Both cases have zero crystals left in the model. One still retains the **entire** 122.189 g lipid charge. Click cells in different cuts to see how much each contributed. The cut block and the flat section use the same computed values. There is no sub-cell anatomy.
2. In the **Outlet** comparison, step from 50 to 60 min. At quarter area the bottom-layer advantage changes sign. Compare the endpoints and the refinement cases. The unfiltered case would require overlapping paths if interpreted literally. The filter changes the resistance in series, leaving that problem inside the donor unresolved.
3. The two butter tabs are independent. Compare the two indistinguishable receiver histories against pore pressure. In the heating tab compare uniform with patchy contact. Do not splice those histories into a single process.

## Scientific map

| Question | Formulation, provenance and tests |
|---|---|
| Which beef measurements transfer? | [Bovine evidence](Beef.md) includes isolated fat, intact depot, marbling, contraction, time at temperature and the mass basis of recovered drippings. [Assay comparison](beef-assay.py) keeps wet mass and extractable lipid distinct. |
| Where did the oil come from? | [Spatial equations and rejected trials](Spatial.md), [independent origin replay](Origin.md), [Core](../../engine/core/src/main/java/org/gastronomica/DrainageGrid.java), [nominal inputs](Joint.java), [controls](Controls.java) and [filter study](FilterStudy.java). |
| What happens to the catch? | [One mixed withdrawal](Decant.md) with 768 origins, sensible heat ledger, reserve and a separate one-dimensional gravity current. |
| What would open a pathway in butter? | [Thermal history, transient pressure and patchy contact](Butter.md). Mechanical weakening inferred from reported oscillatory amplitudes does not determine liquid connectivity. |
| Does a simple Cheddar element transfer? | [Halloumi comparison](Cheese.md), including reported contradictions and why hot and cooled tests differ. The earlier Cheddar and Mozzarella results remain separate. |
| What can distinguish the hypotheses? | [Physical measurements](Validation.md) with an uncertainty target, hold-outs and observation schema. |

### Reference specimen and input register

A 120 × 80 × 80 mm stationary block at 10 °C on a support for 10,800 s. Nominal mesh 12 × 8 × 8, 10 mm spacing, z from bottom. 1 g per initial cell, 768 g total, 96 cells enriched. The eight central temperatures are averaged arithmetically for the centre observation. The whole specimen mean is weighted by current mass. The control series with a different resolution uses the central cell or cells of that grid. The chosen settings define reproducible numerical experiments. There is no known population distribution for these parameters.

| Input | Value and basis |
|---|---|
| Region fat / water, kg/kg | Background 0.0784 / 0.7023, deposit 0.724 / 0.199, seam 0.638 / 0.290 from B4–B5 in [Beef](Beef.md). The balance is fixed dry material. Dispersed layout is the set (x+3y+5z) mod 8 = 0 at 10 mm. The refined cases subdivide each cube. Neither the layout nor a common lot is measured. |
| Density and heat | Initial 1000 kg/m³ in every voxel. Oil 900 kg/m³. Conductivities 0.45, 0.23, 0.26 W/(m K) in the three regions respectively. Proxies, see B6–B8. Core [component estimates](../../engine/core/src/main/java/org/gastronomica/Component.java) 2010, 4180, 2030 J/(kg K) respectively for lipid, water, dry fraction. No heat of denaturation. |
| Conditional heating | B1–B3 shape and heat scale. Seven solid-fraction knots between 10 and 40 °C, completion trial at 50 or 45 °C, sensible-only extension to 100 °C. Allocate 58,790 J/kg original lipid in proportion to loss of the initial crystals. Only liquid exported. No fitted cooling curve. |
| External loading | 90 °C oven, 14 W/(m² K) effective on five faces. Base contact 60 W/(m² K) to a 90 °C initial lumped plate, 1200 J/K, oven coupling 3 W/K. Separate stirred cups exchange 8 W/(kg K) of their current contents with that plate. Design values exercise transient buffering. Zero plate capacity selects the prescribed control. The five faces have no evaporative or separate radiative term. |
| Access and release | Trial access 0.0002/s gives a 5000 s scale within this run. Trial water drain 0.00001/s only in bleed. No entrainment. Effective K 10⁻¹² m², μ 0.020 Pa s, accessible fraction 0.25, outlet plane 5 mm below the base, g 9.80665 m/s². Deliberate competition between residence and access. No measured tissue rate, pressure field or structural failure threshold. Filter aperture, viscosity limitations and alternatives in [Spatial](Spatial.md) and B8. |

### Three hours of conditional heating

| Fixture | Change from marbled | Centre °C | Collected oil g | Water out g |
|---|---|---:|---:|---:|
| marbled | Unrestricted outlet reference | 75.558 | 30.324 | 0 |
| closed | Access zero | 75.356 | 0 | 0 |
| cap | All enriched cells at top | 75.501 | 22.335 | 0 |
| base | All enriched cells at bottom | 74.409 | 51.277 | 0 |
| seam | Plane y=3, different composition | 76.034 | 27.916 | 0 |
| delayed | No access until 5400 s | 75.400 | 12.895 | 0 |
| prescribed | Constant 90 °C plate | 75.936 | 30.369 | 0 |
| bleed | Concurrent aqueous release | 76.818 | 30.343 | 50.270 |
| warm-up | Air 60 °C for first hour | 69.825 | 28.629 | 0 |
| early-end | 45 °C trial melting endpoint | 75.568 | 30.401 | 0 |

**Matching centre temperature changes the comparison.** At the first 2 s step reaching 65 °C, marbled has delivered 20.298 g at 8096 s and warm-up 24.748 g at 9736 s. At equal elapsed time of 3 h the ranking is opposite. The two centre readings at the crossings are 65.0081 and 65.0038 °C. The suffix -cross in the broader sweeps denotes a coarser 120 s observation. Only -first65 uses every 2 s step.

**Numerics and interpretation.** At fixed 2 s the 10, 5 and 3⅓ mm grids give 30.324, 30.566 and 30.612 g. At fixed 10 mm changing 8 to 0.5 s gives 30.343 to 30.319 g. The homogeneous sensible rectangular Robin reference has maximum sampled centre errors of 0.585, 0.220 and 0.108 K. Maximum sampled mean errors are 1.243, 0.346 and 0.154 K. These are different problems. Refinement reduces discrepancies but cannot establish a physical error bar. Halving and doubling permeability produces 17.692 and 47.480 g. The reverse viscosity changes give the same answers. With no additional observation this apparatus identifies their ratio at best. The alternate filtered ranking survives both timestep and grid checks. See controls.json and [the independent reconstruction](Origin.md).

### Limits on the next step

The calculation resolves six-face heat flow and local phase changes in three dimensions. Oil and water exit along ideal direct paths. No common pressure solution, migration between tissue cells, moving muscle, steam, suspended solids, oil-water interface, wetting or coupled evolving film returns heat to the specimen. The mixed liquids affect it indirectly through the finite plate. Surface motion is restricted to a different gravity current after a transfer. A fixed-grid cell losing mass with unchanged volume and conductivity is a model of a supported region. The next numerical problem is storage and shared flow through a support with measured thermal resistance. First test a sealed column, two discharging layers with a common resistance and a measured storage curve. Close the origin and energy ledgers before attempting a shrinking joint. Retain a separate freely moving butter and cheese programme. No inference from a colour or a declining crystalline fraction to failure is warranted.

## Reproduce in a fresh checkout

Use a JDK 21 installation with java, javac and jar on PATH, Python 3.9+ with the standard library and a POSIX shell. The reference host used arm64 macOS, Homebrew 21.0.13.1 and Python 3.9.6. Run from the repository root. Reserve separate new destinations. Write nothing into a historical reference directory.

~~~sh
study=research/lipids-iii
work=$(mktemp -d)
sh "$study/run.sh" "$work/data" --full
(cd "$work/data" && shasum -a 256 -c -) < "$study/reference.sha256"
python3 -IB "$study/inspect3.py" "$work/data" "$work/Inspector.html"
python3 -IB "$study/filter-view.py" "$work/data" "$work/Outlet.html"
printf '%s\n' "$work"
~~~

The offline HTML pages use a modern browser with local JavaScript and DecompressionStream support. They embed their inputs. Check exported files against the run directory. The full Core and CLI regression suites and Javadoc checks are separate. In a checkout with a populated Gradle cache run (cd engine && sh gradlew --offline --no-daemon test :core:javadoc). The macOS qualification redirected Gradle build and project caches to the external work area. No GUI is part of the numerical run. Byte agreement is a test on a declared toolchain. Report any differences before applying scientific tolerances. A different source inventory changes its provenance hash even if the numerical data agree.

### Record and replay contract

* **--full** runs all studies, independent checks and an independent Python replay of the 41,472,000 nominal voxel steps. Its 20 files occupy 23,837,633 logical bytes in the reference run. See [reference hashes](reference.sha256). The default omits independent.json and its extra recomputation. Both sample the nominal studies every 60 s for totals and 600 s for full fields. The interactive clocks seek within recorded samples. Curves connecting points are a reading aid. They have no authority over the solver.
* **--final** runs only the ten nominal trajectories and writes their terminal summaries, settings and record.json, 20,094 bytes in this run. Identical update steps. It does not store the history or run the additional sweeps. Recompute to recover intermediate states.
* cases.csv is the machine-readable reference plan. All further settings are versioned in the hashed study sources. histories.csv contains cumulative per-case accounts. fields.csv has x fastest, integer zero-based indices, a region and per-source cumulative oil and aqueous transfers and entry energies. Empty evaporative output is outside scope. A reported zero water flow in the closed fixture is an imposed boundary. Quantities in the CSV outputs are predictions with specified units. Study JSON files contain derived tests and literature comparisons. The notebook lists source and file digests, parent and versions. No imported observations. The local Git checkpoint identifies the exact sources. A colour and a projected face are illustrative encodings.
* Histories are neither restart files nor unsampled trajectories. Full **verification** does not mean recording every step. At 768 cells, 5401 time points and nine binary64 quantities per source, full fields for one run alone would need 298,653,696 bytes before clocks, metadata, checksums, compression or restart data. Each uniform doubling of axial resolution multiplies the cell count by eight and may demand a shorter explicit timestep.

### Next architecture

Keep a single writer per run with an immutable input specification, material law identifiers, boundary changes, an integer step clock and a deterministic observation policy. The current runner supports fixed horizons, discrete condition observations and sweeps. Build future job queues around that boundary. A condition must specify crossing direction, reduction, sampling, first completed step and maximum horizon. Separate physical stop conditions from display refresh and storage policy.

Before adding overnight restart, version a complete state image including geometry, step size, current step, intervention cursor, all donor and delivered masses and energies, pressure or strain history where relevant, receiver ownership, plate state, cumulative boundary work and losses and numerical settings. Persist independent checksummed chunks to new paths and commit their index only on verified completion. On interruption resume from the last compatible sealed chunk. Compare bitwise to uninterrupted results after random cuts, including at withdrawals and boundary changes. Reserve storage from grid, per-cell components, requested sampling, queue width and scratch budget before execution. Refuse insufficient storage without changing numerical fidelity. A future renderer can read indexed samples or request deterministic re-execution. Rendering, presentation timing, time-lapse and later comparisons must never feed back into physical time. No overnight queue, restart codec, lipid Arrangement track or retrospective film export is implemented here.
