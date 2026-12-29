# Return passage · Lipids IX

**Does a perfect energy ledger mean we know whose liquid came back?** On this ring, prescribed motion reverses exactly. All heating stops at the turn. The analytical solution preserves every origin's liquid on the return. A cell-mean equilibrium calculation still loses **0.751306 mg** of liquid attributed to A at 512 cells. It preserves A's total mass and the system's energy. The largest recorded change in global liquid is only **0.0004434 mg**. Aggregate agreement can hide a provenance error.

This is a manufactured test of numerical transport. It extends the [Lipids VIII label test](../../lipids-viii/adaptive/README.md) with a spatial heat source, a nonlinear phase diagnostic, path reversal and separate solid and liquid labels. Parameters below deliberately exercise an exactly solvable crossing of both transition limits. No food property was measured or fitted. This model does not establish the behaviour of butter, emulsions or crystalline networks.

## Run and inspect

Use a POSIX environment, a C++17 compiler with the flags in [run.sh](run.sh), and Python 3.9+ standard library. From this directory supply a fresh path.

~~~sh
out="$PWD/return-results"
sh run.sh "$out"
~~~

Open `Conveyor.html` in a local browser with JavaScript enabled. The inspector needs no network. Try *Re-equilibrate · 512* and *Nested · 512* on **Liquid from A**. The lower plot shows the change from each series' own reversal state. Uncheck the box to see all 256 s. Select a bin or use the slider. Compare *Only A* and *Joint* on **Origin B**. The moving A sensor is a separate observation. Its true mass is always zero. Use **Export CSV** to save the selected field over the 65 snapshots of the analytical solution and both runs. The 4 s display holds are recorded samples, without interpolated states. They do not set the solver timestep.

The upper plot uses 64 fixed laboratory bins. Teal fill and an apricot step outline distinguish calculations. The dashed line is the integral reference. Coincident lines overlap. Blue-grey shading selects a bin, the short orange strip marks the active heater. The lower scale automatically adjusts to the displayed totals with minimum span 0.02 in the plotted units. It can expose small drifts. These are diagnostic plots with no reconstructed trajectories, magnified geometry or optical effects. Browser totals use ordinary double sums and can differ in the last digits from the compensated audit.

A successful run regenerates 85 case CSVs, `summary.csv`, `timing.csv`, the executable, a byte-repeated control, `audit.json` and the inspector. Require a zero script exit. A partial output folder is inconclusive. Inspect a different exposure or mesh with a fresh output filename.

~~~sh
"$out/Conveyor" joint linear 8192 320 32 0 240 nested > "$out/weaker.csv"
~~~

The [case names](summary.csv) encode these eight arguments in order. Changing them in a standalone run creates raw data only. The offline viewer is a fixed selection of reference cases.

| Input | Interpretation |
|---|---|
| `uniform one heat tags joint` | Choose one mesh policy |
| `pc linear` | Piecewise constant or limited linear reconstruction |
| N | Uniform cells or finest-equivalent cells. Positive multiple of 64, or 512 for adaptive |
| k | Steps per half-cycle, at least 3. Step duration 128/k s |
| r | Observations per half-cycle and grid reviews per half-cycle. Positive divisor of k |
| project | 1 for an extra coarsen-by-eight and restore at reversal on a uniform grid divisible by 512, otherwise 0 |
| D | Input enthalpy per unit normalised displacement inside the heater, 0–400 kJ/kg. Reference 384, controls 240 and 0 |
| `equilibrate carry nested` | Choose one return treatment. `direct` is an intentionally unguarded diagnostic described below |

## Analytical specification

Let material coordinate y lie in [0,1), with uniform mass density of 512 mg per unit coordinate. A occupies [11/64,21/64), B [33/64,39/64), C the complement. They are origins of the **same** material. Time τ is elapsed seconds divided by 128. Position is x = (y + 3 min(τ,2−τ)/8) mod 1 for 0 ≤ τ ≤ 2. Motion has no mechanical energy term in this passive transport test. There is no molecular diffusion, thermal conduction, loss, withdrawal, deformation or contact model.

A stationary heater covers [1/2,5/8] on the outbound passage. Its specific power is 3D/(8 × 128) kW/kg in that interval, 1.125 at the reference dose. Write s = 3 min(τ,1)/8. No material wrapping around the ring crosses the heater after wrapping. The enthalpy in kJ/kg follows directly from exposed distance.

~~~text
H(y,τ) = 6 + D max(0, min(y+s,5/8) − max(y,1/2))
f(H) = 0 for H ≤ 14,  (H−14)/32 for 14 < H < 46,  1 for H ≥ 46
T = 10 + (H − 20 f)/2   in °C
~~~

These are assumed verification coefficients. Sensible heat capacity is 2 kJ/(kg K), the enthalpy reference is 10 °C, latent heat is 20 kJ/kg and the liquid mass fraction f increases linearly with enthalpy between 17 and 23 °C. The remainder of the 32 kJ/kg transition interval is sensible heat. Initial temperature is 13 °C. Reference peak enthalpy is 54 kJ/kg. Instant equilibrium applies to a material point during heating. Adiabatic rigid return leaves the point's state unchanged. No kinetics or recrystallisation are inferred.

[audit.py](audit.py) partitions material space at tag, heater overlap, phase and moving observation edges. Rational midpoint integration on each affine piece gives the analytical bin integrals. Final inventories are 80, 48 and 384 mg. Of 192 mg liquid, A contributes 839/12 mg, B 24 mg and C 1177/12 mg. Initial energy 3.072 J plus supplied energy 9.216 J gives 12.288 J. Mean temperature is 18.25 °C.

## Numerical formulation

[Conveyor.cpp](Conveyor.cpp) represents each unit circumference by 8kN integer ticks. The displacement per step is ±3N ticks. Each new cell integrates overlapping shifted donors, even for displacements spanning many cells. The source gain is integrated over the receiving interval using the exact piecewise linear overlap of the swept step with the heater. The chosen minimum k ensures displacement does not exceed heater width. An independent Python reconstruction uses two cyclic shifts on a uniform constant grid and a truncated-square primitive for heat.

For the linear scheme, use the centred difference times h/(h₋ + 2h + h₊) as the edge increment, with h the local width. Limit increments against both neighbour extrema. A shared reduction factor for all provenance channels preserves their partition. Enthalpy has its own limiter. Integrate each reconstructed linear segment by its midpoint over the integer overlap.

* **Equilibrate** uses H and three provenance fractions throughout. It reapplies f to cell averages and partitions liquid in proportion to the cell's tags. This incorrectly treats numerical averaging as local physical equilibration in a no-mixing test.
* **Carry** at reversal, before regridding, separates every origin q into q(1−f) and qf. It transports six phase labels and sensible enthalpy H−20f. All six slopes share one limiting factor. Total enthalpy is recovered by adding 20 times the summed liquid fraction. This protects the turn inventory but cannot undo errors already accrued.
* **Nested** first limits each parent origin's slope s using a common factor across parents. For q > 0, allocate s/q times each daughter's inventory as its initial increment. Transfer an opposite pair of increments between those slopes using the limited gradient of the within-origin liquid proportion times q−|s|. Bound its magnitude by the smaller remaining nonnegative edge margin. A missing neighbour origin uses the local proportion. Zero parent mass permits zero slopes only. This preserves parent reconstruction to roundoff and protects nonnegativity. It does not impose a separate monotonicity theorem on every daughter. For `pc` all slopes vanish.

A failed nested variant matters here. In exact arithmetic a common factor equal to bound divided by slope is safe. In binary64 multiplying back can exceed a parent inventory. Reproduce the rejected variant with `uniform linear 512 320 32 0 384 direct`. It returned status 2 with *invalid family slope* on the reference build. The guarded version moves the **proposed common factor** one floating spacing toward zero when an edge would otherwise go negative, then checks all slopes and transfers. A remaining failure is refused. No inventory is clipped, renormalised or silently reassigned. Guard counts depend on rounding and are recorded separately.

Adaptive grids use 64 stationary blocks. Each block and its two neighbours give the range of each selected field. The score is the largest monitored range, with H divided by 48 kJ/kg. Fields are A (`one`), H (`heat`), all origins (`tags`) or all four (`joint`). Scores above 0.01, 0.0001 and 0.0000001 use fine-cell pitches 1, 2 and 4 respectively, otherwise 8. These thresholds are numerical choices. Each review reprojects at zero displacement using the same overlap operator. Initial layout selection is charged to remap visits but excluded from subsequent split and merge counts. The starting mesh is full before adaptation. This saves active updates while retaining a full-grid setup cost.


## Findings and negative results

Errors are sums of absolute discrepancies over 64 fixed bin integrals at 256 s, except mean temperature error, the average absolute bin discrepancy in K. They resolve errors only at that observation scale. The moving sensor integrates cell means over y in [0.33,0.38), just beyond the end of A at 0.328125. It detects leakage from averaging and finite sampling. A zero reading cannot prove exact local transport.

At k = 320 and N = 512, the re-equilibrated liquid from A drops from 69.798035 mg at reversal to 69.046729 mg. The analytical value for both is 69.916667 mg. Carry and Nested preserve the starting error of this return leg. **A better total need not be a better profile.** Re-equilibrate's final total-liquid profile error is 0.003743 mg, versus 2.889 mg for Carry and 0.6556 mg for Nested. Even A's own liquid profile error is slightly smaller with re-equilibration than with Nested at this resolution (9.791 versus 9.958 mg). At N = 1,024 the total-liquid errors are 0.001303, 0.6649 and 0.03565 mg respectively. Neither global nor local error alone is a satisfactory acceptance criterion.

Projection alone matters. At the reversal at N = 512, the optional coarsening and restoration changes the re-equilibrated liquid by a cumulative 0.65442 mg summed over absolute bin changes, versus below 2 × 10⁻¹⁴ mg with either carried scheme. This statistic measures gross redistribution at bin scale during zero-motion remaps. It does not count within-bin blurring or gains cancelled by losses in the same bin.

### What to refine

Linear reconstruction, k = 320, r = 32. The uniform control rounds up the joint policy's mean active cell count to the next permitted multiple of 64.

| Policy | Active updates | A error mg | B error mg | Liquid error mg | Enthalpy error J |
|---|---:|---:|---:|---:|---:|
| Uniform 1,920 · Carry | 1,228,800 | 0.9997 | 2.453 | 0.2219 | 0.004541 |
| A only 4,096 · Carry | 564,960 | 1.030 | 12.07 | 2.821 | 0.05674 |
| Heat only 4,096 · Carry | 1,054,480 | 6.804 | 1.836 | 0.01699 | 0.0006728 |
| Tags 4,096 · Carry | 796,320 | 0.9604 | 1.212 | 2.014 | 0.04140 |
| Joint 4,096 · Carry | 1,197,280 | 0.4459 | 1.115 | 0.04693 | 0.001113 |
| Joint 4,096 · Nested | 1,197,280 | 0.4413 | 0.4413 | 0.001932 | 0.0002096 |

Joint selection substantially improves several diagnostics relative to the uniform work control but costs extra mesh visits. The Carry pair took 64.8 ms joint and 52.6 ms uniform in a single recorded run. Equal updates do not mean equal cost. The joint mesh made 189 block refinements and 169 coarsenings with 241,600 remap visits. Reducing reviews to r = 4 degraded A and B errors to 2.7965 and 3.5232 mg despite similar update count. Joint still omits direct phase indicators. A counterexample at N = 2,048 has A error increasing from 2.226 mg to 2.470 mg when switching from Carry to Nested on adaptive grids. Limiter choice can also affect subsequent refinement.

### Space, time and cost

For uniform Nested with k = 320, the liquid errors at N = 512, 1,024, 2,048, 4,096, 8,192 and 16,384 are 0.6556, 0.03565, 0.01010, 0.001932, 0.0006322 and 0.0001212 mg. Changing k independently tells another story. At fixed uniform N = 1,024 with piecewise constants, A errors at k = 128, 256, 384 and 512 are 0, 9.0226, 0 and 11.0513 mg. For integer shifts the origins align exactly but averaging still leaves 0.001302 mg liquid error. A shorter timestep can give worse results.

The uniform constant update is a weighted average of two integer shifts. With fractional displacement p = frac(3N/(8k)), the unwrapped shift kernel has variance 2k p(1−p)/N² in normalised position after the cycle. This is numerical diffusion. The exact travel and heater integrals leave no separate time-quadrature error here. Refining k changes how often a reconstruction loses subcell information and how well displacement aligns. A smooth temporal convergence order should not be inferred.

At k = 640, the joint Carry study at N = 65,536, 262,144 and 393,216 gives A error 0.03515, 0.008782 and 0.005854 mg respectively. At the largest size B error is 0.005853 mg and total-liquid profile error is 9.043 × 10⁻⁸ mg. A-liquid profile error remains 0.003841 mg. This is a 1D manufactured thermal benchmark with 64 observation bins, distinct from the Lipids VIII pulse or a coupled 3D experiment.

## Verification and operational record

* 85 cases with exact case names, mesh counts and update counts checked against the bundled reference. Absolute numeric tolerances are 10⁻⁹ mg for fields ending `_mg` and 10⁻¹⁰ for the other floating reference values. The implementation checks stricter conservation budgets at every step. The rounding guard counter is diagnostic only. Unexpected differences should be investigated before changing the fixture.
* Maximum observed mass residual per origin 9.6634 × 10⁻¹³ mg, partition discrepancy 2.3981 × 10⁻¹⁴ and heat residual 1.7463 × 10⁻¹³ J. The largest carried phase drift was 9.0950 × 10⁻¹³ mg. Re-equilibrate has no carried phase ledger. Its `phase_drift_mg` is inapplicable and stored as zero. Use `worst_phase_change_mg` for the largest observed liquid change across origins after the turn, or `worst_total_liquid_change_mg` for global change.
* Independent constant reconstruction at N = 512, k = 320 agrees within 7.106 × 10⁻¹⁴ in native field units across all observations for Carry and Re-equilibrate. All eight malformed inputs were rejected. A separate process reproduced the joint 4,096 Carry CSV byte for byte. A fresh rebuild also reproduced the reference summary and generated HTML byte for byte locally. Cross-compiler bit identity is untested.
* On Apple M2 Max, Apple Clang 21 and Python 3.9.6, one full rebuild took 25.0 s and used 36 MiB of outputs. The largest single trial used 92,160 to 189,696 active cells during motion, 1,280 steps of 0.2 s, 225,930,240 active updates and 22,802,688 remap visits. It took 6.444 s including output and reached a child peak RSS of 123,535,360 bytes. These are single observations without a throughput guarantee. Before larger runs budget roughly 512N bytes for two growing cell vectors on this build, extra memory for process runtime, and space for 64 bins per recorded frame. Driver checks for over 128 MiB free for the reference suite. Custom runs require their own capacity checks.
* Offline Chromium review covered pause, restart, seeking, field and method changes, bin inspection, narrow layout width and export of 12,480 data rows plus header. The inspector uses full-precision generated doubles with display rounding. The static Python audit supplies the numerical comparison.

### Raw records

`frame` gives step, active cell count, moving A sensor in mg and 64 pitches. Each `bin` row gives step, zero-based fixed bin, A/B/C inventories in mg, enthalpy in J, total liquid in mg, liquids from A/B/C in mg and mean temperature in °C. `peak` records the nine global values before turn remapping. `end` follows `END` in [audit.py](audit.py). Maxima of moving sensor and bin-based phase changes are over recorded frames. Integration safeguards run more frequently. Finite inventories, nonnegative reconstructed samples, unit partition, heat and mass checks are mandatory. Avoid unsafe floating-point optimisations.

Next, assess a refinement indicator for joint origin–phase error and an independent local transfer benchmark with finite physical thermal exchange. This passive test alone supplies no validated source law, external drainage mechanism, blended-fat equilibrium rule or basis for a Studio cooking prediction.
