# Can condensation reverse the pressure load?

**The British Kitchen · Phase IX · One isolated moving chamber**

The answer depends on how the chamber is constrained. In the same closed, fixed-volume pocket that challenged [Phase VIII](../viii/README.md), a finite-rate trial changes gauge pressure from **−1.908 kPa to +4.026 kPa in one further millisecond**. The liquid formed is small. Latent warming more than offsets the loss of water molecules from the gas. With both faces free to move, changing the exit width can change the pressure sign again. These are conditional calculations. There are no new physical observations.

[Equations and assumptions](Model.md) · [Controls](reference/controls.csv) · [Refinement and sensitivity](reference/summary.csv) · [Measurement programme](measurement/README.md) · [Parent commit](https://github.com/aljoni/gastronomica/commit/ebe87b96f072318ee32cdb2e57ed747e29859af3)

## Reproduce

Use a JDK 21 with java and javac on PATH, Python 3.9 or later, and fresh output locations. Start at the root of the project. The study runs offline. Gradle may require dependencies on the first run.

~~~sh
python3 -IB kitchen/ix/run.py ../ix-results
python3 -IB kitchen/ix/compare.py ../ix-results
python3 -IB kitchen/ix/inspect.py ../ix-results ../ix.html
python3 -IB kitchen/ix/plates.py ../ix-results ../plate.svg
(cd engine && ./gradlew :core:test :cli:test)
~~~

Open the local HTML file for the inspector. The [study driver](ChamberStudy.java) projects the same initial state twice, from stored numbers and from the thermal solver. It checks both the removal projection and the isolated challenge against the inherited trajectory. The [benchmarks](ChamberBench.java) also save and restore in a second JVM. [Independent checks](audit.py) read the CSV output and import the previous isolated reference calculation. [Compare](compare.py) requires the exact [record inventory and hashes](reference/SHA256SUMS) including the full generated trace. Keep alternative runs separate.

## Which clock is running?

The parent control contains 40 g of batter under the 210 °C programme. Oven removal is at 1,200 s. The standard thermal mesh has four annuli, 16 cells each and four updates per second. A release begins from rest at that instant. The [VIII study](../viii/Refinement.md) split and moved all the pieces. The present study takes **one compartment**, pocket 6 between pieces 8 and 9. The two time origins below answer different questions.

1. **Isolated challenge.** Advance the original VIII coupled assembly through 100 steps of 10 µs. At 1 ms take a single snapshot with 0.243506 mg of dry air, 12.133218 mg of vapour, fluid at 73.7769 °C and 19.7840 cm³ of gas. Discard motion for this experiment. Clamp the volume, seal both paths and start a new phase-change clock. Initial liquid is zero. The isolated trial disables wall exchange. The first test exactly reproduces the parent snapshot, including the sub-atmospheric pressure.
2. **Independent release.** Return to oven removal, before any assembly motion. Use the initial 7.37860 mm gap, 8.92810 cm³ residual volume, 11.3163 cm² piston, lower mass 0.350809 g and upper mass 7.71903 g. The chamber starts at +44.286 kPa gauge, with 0.14412 mg of air and 14.11177 mg of vapour. Both fluid and wall begin at 110.719 °C. The split-cell heat capacity is 2.26346 J/K. The neighbouring chambers do not supply force or gas. The chosen ties are new hypotheses. Consequently the frozen moving control cannot be interpreted as a repeat of the complete VIII release.

The release calculations update heat, phase distribution, motion, damage and venting continuously over **10 ms**. The main step is 5 µs. No radial motion, fresh water supply from batter, evolving starch or protein setting, changing material modulus or feedback into the next thermal bake step is calculated. The pressure area is fixed within a trial. The two faces remain guided even after both ties fail. Their displacement says nothing directly about the highest point of the whole preparation.

## Fixed-volume challenge and thermal cycling

The frozen challenge (`unchanged`) stays at −1.908 kPa gauge. In `flash`, the isolated equilibrium limit, 0.202219 mg condenses, the temperature reaches 100.7204 °C and pressure reaches +4.049 kPa gauge. This agrees with the [earlier independent energy root](../viii/phase_probe.py) within 10⁻⁶ Pa. At k = 1 m/s (`isolated`) the pressure is still −0.664 kPa at 50 µs, +0.360 kPa at 100 µs and +4.026 kPa at 1 ms. The rate is hypothetical and the crossing time cannot be transferred to a real cavity.

The clamped `cold_hot` trial uses the same snapshot with h = 1,000 W/(m² K). Impose −350 W for 0.5 s then +350 W for 0.7 s on the finite wall in 0.1 ms steps. Net external heat is +70 J. This is a numerical energy challenge. The largest retained liquid among the recorded frames is 9.5892 mg at 612 ms. Cumulative condensation and re-evaporation are each 9.7755 mg and final liquid is zero. The cumulative quantity can exceed the peak because condensation and evaporation alternate. The [overcooling rejection](reference/rejection.txt) demonstrates the low-temperature boundary.

## What drives the moving faces?

Nominal inputs are the full pressure area, k = 1 m/s, h = 100 W/(m² K), 20 °C external dry air, no porous flow and a 20 mm total potential leak width. Two load paths use assumed sections 3% and 5% of projected area, lengths 10 and 15 mm, modulus 15 kPa and tensile limit 1 kPa. Each failure permits half the width to conduct when the gap exceeds its initial value. The spring, flow and phase calculations are defined in [Model.md](Model.md). The width times positive extension is an **effective** aperture. The fast challenge can produce an aperture larger than the projected face. This does not resolve a physical tear.

| Removal release | Gauge at 1 ms (kPa) | Base lift at 10 ms (mm) | Gap gain (mm) | Retained liquid (mg) | Kinetic energy (mJ) |
|---|---:|---:|---:|---:|---:|
| Frozen species | +0.512 | 31.389 | 7.544 | 0 | 63.23 |
| Finite rate | +2.822 | 29.185 | 11.294 | 0.4163 | 68.14 |
| Equilibrium | +3.656 | 30.758 | 10.604 | 0.4182 | 71.43 |
| Sealed after failure | +17.188 | 44.341 | 5.716 | 0.2580 | 109.14 |
| Fast, 120 mm width | −0.122 | 2.922 | 30.705 | 0.7041 | 44.93 |
| Quarter pressure area | +40.637 | 0.176 | 21.013 | 0.3225 | 19.50 |
| Strong ties, 30 kPa | +17.207 | 44.063 | 5.691 | 0.2571 | 107.67 |

The finite-rate arm receives 39.91 mJ of wall heat. It does 71.80 mJ of gauge work and 1.295 J of ambient displacement work. The floor supplies 0.03394 N s. The lid rises 40.478 mm, with 72.1% from basal translation. In the sealed arm 0.4448 mg condenses and 0.1867 mg subsequently evaporates. In the fast arm much of the movement shifts into the gap. Tiny final gauge pressures of a few pascals are sensitive to the idealisations of leakage and fluid volume. No upper stop or imposed collapse was used.

Other one-factor probes are in the [summary](reference/summary.csv). The 0.01 and 100 m/s phase coefficients approach different limits. Suppressing wall heat gives 0.4326 mg retained liquid. Raising h tenfold gives 0.2738 mg. A parallel pathway at 10⁻¹⁵ m² permeability changes final lift by about 0.004 mm. At 10⁻¹² m² that change reaches 3.84 mm. These are sensitivity brackets, with no calibration data.

## How much of the difference survives refinement?

The [dry piston and closed finite-wall tests](reference/bench.csv) compare the pressure at the calculated volume against the dry isentrope and the fluid temperature against exact two-capacity heat relaxation. Across six halvings of the step, the former discrepancy decreases from 20.81 to 0.321 Pa and the latter from 0.566 to 0.009 K. A pressure-volume relation alone does not check the timing of motion. See the [contact test](reference/impact.csv) and [two unsuccessful assumptions and a solver correction](Model.md#acceptance-and-failed-probes).

| Step (µs) | Nominal first / second failure (ms) | Base lift (mm) | Gap gain (mm) | Implicit loss (mJ) | 9.95 kPa first failure (ms) |
|---:|---:|---:|---:|---:|---|
| 40 | 0.48 / 0.56 | 27.603 | 11.496 | 3.434 | none |
| 10 | 0.46 / 0.57 | 28.943 | 11.325 | 0.899 | none |
| 5 | 0.46 / 0.57 | 29.185 | 11.294 | 0.453 | none |
| 2.5 | 0.46 / 0.57 | 29.307 | 11.277 | 0.228 | none |
| 1.25 | 0.46125 / 0.56875 | 29.369 | 11.268 | 0.114 | 1.82625 |
| 0.625 | 0.46125 / 0.569375 | 29.402 | 11.266 | 0.057 | 1.820 |
| 0.3125 | 0.46094 / 0.56906 | 29.416 | 11.261 | 0.029 | 1.8175 |

The [event log](reference/failures.csv) retains each threshold crossing. The ties share one extension. Their assumed lengths enforce a lower extension threshold for the first one, so agreement on their order is a weak test. At 9.90 kPa the first failure appears only at 5 µs and finer. At 10.00 kPa neither tie breaks. These three levels deliberately bracket a computed peak of approximately 9.93 kPa in the unbroken trial. They are numerical challenges chosen after examining the solver. They do not estimate strength. The multi-bond [VIII near ties](../viii/reference/order.csv) remain unresolved.

### Timing of the flow calculation

The [fast vent comparison](reference/timing.csv) uses a separate 600 mm² fixed port, no ties, no phase change and no heat. Compare the shared-pressure endpoint solve against fixed-volume discharge followed by a sealed stroke with the same initial velocities. When Δt = 10 µs the largest discharge-only pressure change is 11.213 kPa. The largest difference between pressure at flow evaluation and pressure applied to motion is 12.23 Pa. The simultaneous solve uses the same pressure at both evaluations, yet total pressure can change by 11.218 kPa in one step. At 1 ms the separated update gives 10.88 µm of base lift while the coupled update gives zero. At 0.15625 µs both give zero. Their kinetic energies then differ by 0.031 µJ. Refinement still matters even with a common endpoint pressure.

Columns `peak_substep_Pa` and `peak_load_flow_gap_Pa` are zero by construction in the coupled arm. `peak_step_Pa` records full-step pressure change and `peak_eos_error_Pa` the mechanical solve residual. The `split_Pa` in trace and `peak_split_Pa` in summary also mean absolute equation-of-state residual at the mechanical endpoint. The [earlier 14.94 kPa split finding](../viii/Refinement.md) used a different law and complete assembly. It is preserved separately.

### Sampling the thermal field

The [door experiment](reference/doors.csv) takes the basal opening of the annulus containing radius 22 mm at 500, 600 and 1,200 s. Seven meshes vary one of ring count, depth cells and thermal rate about 4 × 16 at 4 Hz. Each launch is a new isolated trial with the same assumed total slit width. A different ring area therefore changes the ratio of leakage to contained mass. The opening and even the represented material need not correspond across grids. Report both pre-release equivalent depth and local lid motion.

At 500 s the 20-second opening reduces local 10 ms lid rise by 0.041–0.283 mm across the seven meshes. Both signs occur at 600 s and again at removal. Uninterrupted local motion at removal ranges from slight contraction (−0.00032 mm) to +42.94 mm. The two-ring trial samples a different, weakly pressurised opening. No spatial error bound follows. This sampling experiment cannot close the [published expansion discrepancy](../viii/measurement/README.md) or demonstrate actual collapse.

## Evidence and decision

The [audit](reference/audit.txt) covers 69 runs, 3,417 detailed frames, 42 additional thermal launches and six fresh-process continuation pairs. Per-step checks in the 69 runs give absolute closure errors below 4.4 × 10⁻¹¹ J, 2.1 × 10⁻¹⁹ kg for water, 6.4 × 10⁻²⁰ kg for dry air and 1.1 × 10⁻¹⁴ N s for the solid momentum ledger. The field suffix `_ms` on velocity means m/s. The time column `ms` and failure times use milliseconds. A failure time of −1 means no crossing in the window. The trace is sampled every 50 µs, except the thermal cycle every 6 ms. Event times in the log refer to integration endpoints.

**Recommendation.** Keep the single chamber for discriminating physical tests. Measure the transient fluid and wall temperatures alongside gas flow and water inventories before inferring a rate from pressure. Next computationally isolate the interfacial temperature and active area, then test two communicating chambers with independently measured flow paths. Coupling a full deforming bake would also require a defensible evolving setting law, unambiguous load paths, radial work, validated wall contact and feedback from deformed geometry. No physical validation, food safety inference or release qualification is claimed.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
