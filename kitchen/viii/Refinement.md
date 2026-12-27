# Which failures survive a smaller step?

The Phase VII sealed calculation gave four failed bonds at a 10 µs step, five at 5 µs and six at 2.5 µs. Tracking the individual pairs resolves the source of that count change. The two late failures involve the **basal pieces of neighbouring rings**. The two early failures first reported at 0.40 ms occur higher in the specimen. Their timing alone misses the late sequence.

[Release protocol](SealStudy.java) · [Unchanged Phase VII solver](../../engine/core/src/main/java/org/gastronomica/AxialAssembly.java) · [Event recorder](FractureLog.java) · [All eleven step sizes](reference/order.csv) · [Thermal grid tests](reference/pairs.csv) · [Ledger checks](reference/audit.txt)

## A fixed launch, two formulations

Take the uninterrupted 1,200 s state on four rings, sixteen depth cells and four thermal updates per second. Hold that geometry, gas inventory and setting fixed across launches. Each branch starts from rest and runs for exactly 10 ms. The 15 kPa modulus scale, 1 kPa failure stress and full projected area stay fixed. Initial slit connectivity can change as the surfaces move. One branch uses the original isothermal, externally sealed Phase VII model. The other uses Phase VIII with finite wall heat and a vent route that can open on geometric exposure or flank failure.

The [legacy driver](LegacyProbe.java) calls the original dynamics. The audit matches seven fields for each of the five published sealed steps, the exposed and fully vented controls, and the isolated insulated limit, at the precision in [VII's event table](../vii/reference/events.csv). It separately compares the pre-release heights of all 82 thermal states with the [original door pairs](../vii/reference/pairs.csv).

A bond fails when its end-of-step shear demand first exceeds its limit. The record retains the previous demand, signed slip, peak demand while active, time of that peak and stored spring energy at failure. A survivor has an end record at 10 ms and a separate peak. This prevents a post-break force of zero from hiding the preceding overload. No ordering is assigned within one step. In the [order table](reference/order.csv), `+` means a tie and `>` means a later resolved event. Times are sampled endpoints. A smaller step can change the loading history itself.

| Release step (µs) | VII sealed failures | VII last break (ms) | VIII coupled failures | VIII last break (ms) | VIII mean top (mm) |
|---:|---:|---:|---:|---:|---:|
| 40 | 4 | 2.040 | 9 | 2.200 | 44.080 |
| 10 | 4 | 2.050 | 9 | 2.100 | 44.777 |
| 5 | 5 | 5.430 | 9 | 2.085 | 44.902 |
| 2.5 | 6 | 6.788 | 9 | 2.080 | 45.002 |
| 0.625 | 6 | 6.747 | 9 | 2.076 | 45.037 |
| 0.15625 | 6 | 6.739 | 9 | 2.075 | 45.046 |
| 0.078125 | 6 | 6.738 | 9 | 2.075 | 45.048 |
| 0.0390625 | 6 | 6.737 | 9 | 2.075 | 45.050 |

**Why two late failures appear in VII.** At 10 µs the maximum shear demand of bond 4, between pieces 4 and 8, reaches 946.29 Pa. At 5 µs it reaches 1,001.26 Pa at 5.430 ms and breaks. Bond 0, between pieces 0 and 4, survives that run with a 968.26 Pa peak. At 2.5 µs it reaches 1,002.70 Pa at 6.7875 ms and breaks. The five finest runs agree on the ordered IDs 10, 11, 9, 8, 4, 0. At the finest step the two late times are 5.3681 and 6.7373 ms. The published 10 µs state remains a useful control with a different load path.

The backward Euler loss in VII falls from 6.041 mJ at 10 µs to 0.0386 mJ at the finest step. Its pressure work quadrature difference falls from 5.966 to 0.0380 mJ. These changes accompany larger resolved slips and the different late history. Refinement simultaneously changes damping, the phase of threshold crossings, contact resolution and the order in which gas exchange acts on moving boundaries. This test cannot isolate a single cause of that change.

**Why a stable count can mislead in VIII.** Nine bonds break at every tested step. At 10 µs bonds 5, 6 and 7 are tied at 1.29 ms. At 0.625 µs the order is 7, 5, 6. It becomes 7, 6, 5 on the three finest runs. The full order on those runs is 10, 11, 7, 6, 5, 8, 9, 4, 0. The last two refinements differ by 0.00154 mm in mean top and 0.0000161 J in kinetic energy. The apparent split between failures 8 and 9 at the finest step spans only three steps. Treat these results as observed stability on this launch. There is no demonstrated asymptotic rate or error bound at a discontinuous threshold.

## What changes the loading?

The cleanest comparison uses two Phase VIII branches at 10 µs. Only permission to leak through a failed flank changes. Both first break bonds 10 and 11, joining piece 9 to pieces 12 and 13, at 0.40 ms. Leakage is evaluated before motion, so the first update able to use those breaks ends at 0.41 ms. At that time two chambers meet the flank criterion, but only one has an opening exceeding the threshold.

Pocket 6 between pieces 8 and 9 illustrates the consequence. It begins at +44.286 kPa relative to ambient. At 1 ms its direct geometric exposure is still zero in both arms.

| Observable at 1 ms | Exposure alone | Exposure and failed flank |
|---|---:|---:|
| Vent fraction used by the last gas step | 0 | 0.98955 |
| Pocket 6 gauge pressure (kPa) | +16.054 | −1.908 |
| Pocket 6 gas temperature (°C) | 89.40 | 73.78 |
| Highest positive gauge pressure across all pockets (kPa) | 20.05 | 19.82 |
| Total gauge work (J) | 0.16735 | 0.11534 |
| Total outward gas mass (mg) | 0 | 2.213 |

The highest pressure alone hides a reversal of load in this particular pocket. The geometric arm first loses gas at 1.32 ms. By then the coupled case has seven failed bonds and the geometric case two. An earlier vent redistributes forces and can increase the number of broken bonds even while lowering the total work. This is a conditional consequence of the proposed path rule. Real cracks and pressure-bearing area have yet to be measured.

At 10 ms the coupled gas has lost 2.484 mg outward and admitted 1.949 mg of dry air. Incoming and outgoing enthalpy use the same energy reference. Net flow contributes −6.47234 J. Finite walls supply +0.14602 J, ambient displacement costs 0.84596 J, endpoint gauge work takes 0.12804 J, and quadrature accounts for 0.001395 J. The gas energy change is −7.30171 J. The mechanical load supplies 0.11926 J of kinetic energy plus gravitational and elastic increments, irreversible break losses, contact losses and implicit dissipation. The gas has no independent axial momentum equation. At this endpoint its estimated momentum scale and cumulative transported mass times speed are respectively 0.161% and 0.023% of net solid impulse. These ratios are diagnostics, with no claim to bound a real directed jet.

## The thermal grid still matters

Each [door pair](reference/pairs.csv) compares A, uninterrupted heating, with B, a door opening from 480 to 500 s. The seven grids change one dimension at a time around 4 rings × 16 cells at 4 Hz. The two extra settings for each dimension are 2 and 8 rings, 8 and 32 cells, and 2 and 8 Hz. A launch at one age never continues into another. Keep the release step at 10 µs here.

* At 500 s the released mean top in B is lower on all seven grids, by 0.205 to 0.542 mm. By 600 s both signs occur.
* At removal the A means span 30.466 to 55.850 mm. B minus A ranges from −0.446 to +0.181 mm. With only the thermal frequency changed, the difference is −0.0103, +0.00984 and +0.0111 mm at 2, 4 and 8 Hz. The direction is unresolved.
* The removal launches themselves differ. At 2, 4 and 8 rings, A has 4, 10 and 17 slits and 4, 12 and 24 candidate bonds. This changes the topology and initial gas inventory as well as spatial resolution. Bond IDs compare only within one common launch.
* At 1,500 s neither arm fails any bond on any grid. The 32-cell cases in both arms exceed the 512-sweep trial limit on substep 97. The driver checks the unchanged input after the failed advance and retries at the same tolerance with a 4,096-sweep allowance. The study peak is 1,075 sweeps. [Recorded limits](reference/limits.csv).

There is no spatially converged prediction of bake expansion, retention or collapse. The separate [radial benchmark](reference/radial.csv) tests pressure work on a dimensionless deforming cylinder. It cannot establish radial confinement in the specimen.

## Reading the raw output

The [audit](audit.py) reconstructs the last transport geometry from each recorded endpoint and its backward Euler velocity. It rebuilds flank status from the already broken pairs, checks exposure and gate fractions, derives pressures from the species inventory, and compares the solved state with the independently integrated momentum and energy budgets. The largest fixed-volume pressure change in one transport stage is 14.941 kPa in the fast vent challenge. This is a splitting diagnostic. The largest difference between applied and recorded pressure at the mechanical endpoint is 1.43 × 10⁻⁷ Pa or less. A small accounting error does not imply accurate operator timing.

| Generated record | Scope |
|---|---|
| `runs.csv`, `vii.csv` | 10 ms endpoints and first events. Event time −1 denotes no occurrence within the run. Empty minimum temperature means no slit gas. |
| `trace.csv` | Initial state and 1,000 release steps for each of 17 Phase VIII removal variants. Gauge maxima count only positive excess pressure. |
| `fractures.csv` | Active peak, preceding stress and signed slip for each pair on every detailed removal branch, including refinements. |
| `geometry.csv` | Piece bounds before translation, radial limits, mass, displacement, velocity and floor force at 0, 1, 5 and 10 ms. The three VII controls have final frames only. |
| `pockets.csv`, `bridges.csv` | Absolute pressure, gas and wall temperatures, effective leak fraction, contact and bond loads at those four times. At launch all transport flags are initial zeroes. |
| `bench.csv`, `radial.csv` | [Closed-form checks](CouplingBench.java) in SI and Celsius and the separate dimensionless [turning-point checks](RadialBench.java). |

The CSV unit `v_ms` means metres per second. The release clock `ms` means milliseconds, and thermal age `s` means seconds. Gate values are dimensionless conductance multipliers. The damage flag describes a failed flank even when leakage through that route is disabled. `core_path` tracks intact connections from the heaviest central piece to its original basal piece. A connected base can lift away from the tin.
