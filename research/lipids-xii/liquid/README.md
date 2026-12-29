# A liquid with room to move

A level pool tipped through +8° surges toward the right wall. Reverse the applied gravity at 0.25 s, and its centre ends up 21.18 mm farther left at 0.50 s. Its markers spend a different time in the heated region and receive 436.70 J more. The experiment conserves marker mass and the applied heat. It also shows **how much of a visually plausible flow is numerical**. Changing the velocity transfer method alone can delay the front more than changing the viscosity fivefold.

The [solver](../../../engine/core/src/main/java/org/gastronomica/FreeLiquid.java) is independent of graphics. [Method comparison and acceptance criteria](Criteria.md) preceded the calculations. All parameters below are synthetic choices for verification. There is no empirical calibration or independent validation against any culinary liquid.

## Repeat

From the directory containing this file with JDK 21 and Python 3.9 or newer. Use fresh output paths.

```sh
sh test.sh ./free-liquid-quick
sh test.sh ./free-liquid-extended extended
```

The short test includes the hydrostat, thermostat, branches, interrupted advance, corrupted input, independent first projection, and exact checkpoint continuation in a fresh JVM. The extended run needs several minutes and uses separate JVMs capped at 768 MiB. It repeats the refinement and method sweeps, **expects three specific rejected trajectories**, repeats the alternative arithmetic experiment and compares [numerical transcripts](reference) at the printed precision excluding elapsed time. Investigate differences on a new runtime. A different classification of even one marker near a grid face can change the subsequent calculation.

### Parameters, geometry and scope

| Quantity | Input | Interpretation |
|---|---|---|
| Box | 120 × 60 × 90 mm | Rigid sides, bottom and lid. +z upwards. No through flow, tangential slip. |
| Level pool | depth 30 mm, 216 g | Initially at rest with its free surface aligned to grid faces. |
| Released column | 30 × 30 × 60 mm, 54 g | x = 0–30 mm, y = 15–45 mm, grounded. Holding barriers disappear at t = 0. No impulse or drag from gate removal. |
| Acceleration | 9.81 m/s² | g = 9.81 (sin θ, 0, −cos θ). Step changes reorient the force in a stationary box. This excludes vessel kinematics. |
| Density, specific heat | 1,000 kg/m³, 3,000 J/(kg K) | Constant and independent of temperature. |
| Kinematic viscosity | 10⁻⁴ m²/s | Explicit face diffusion. Sensitivity cases 0 and 5 × 10⁻⁴ m²/s. This approximates viscous smoothing. A full stress-free viscous interface is absent. |
| Temperature | 20 °C initially | An idealised volumetric thermostat acts on markers in x > 60 mm and z < 6 mm. It supplies heat from 60 °C at rate 5 s⁻¹. |
| Phase and gas | One liquid, ambient gauge 0 Pa | Even isolated voids are vented. No air inertia, trapped gas, vaporisation, surface tension, frictional contact line, roughness or wetting law. |
| Material identity | Two initial x halves | Each marker keeps one origin, one position and one temperature. Coexistence in a cell indexes numerical proximity. No molecular diffusion, molecular trajectories or separate species. |
| Resolution | n even cells per 30 mm | Δx = 0.03/n m, box 4n × 2n × 3n. Eight equal-mass markers per initially filled cell. At n=4 the column has 1,024 markers and the pool 4,096. |
| Filter | λ = 0.4 | Dimensionless numerical choice. Compare λ = 0, 0.8, 1.6, 4 and ∞. No fit or physical uncertainty interval. |

At column height H = 60 mm the gravity speed √(gH) is 0.767 m/s and the reference Reynolds number H√(gH)/ν is about 460. To illustrate the missing capillarity, borrowing only the separate synthetic scale σ = 0.030 N/m would give Bond number ρgH²/σ ≈ 1,177 here but 0.33 for a 1 mm layer. The latter is precisely where interpreting newly occupied dry floor as a measured spreading law would be untenable. See the [separate surface studies](../evidence).

This belongs to the dry-bed column family investigated by [Martin and Moyce](https://doi.org/10.1098/rsta.1952.0006). Their 3D collapse is axisymmetric. Our rectangular, wall-adjacent release has a different shape, apparatus and fluid. We use their study to frame the benchmark and compare here to direct numerical and analytical references. No digitised front position or validation against that experiment is implied.

## Equations and numerical accounting

1. Each moving marker represents Δx³/8. A pressure cell is active if it contains at least one marker. Empty neighbours have zero gauge pressure at the common face. Walls enforce zero normal velocity. Face dual-volume weights w are 1 between liquid cells and ½ at free faces. All three velocity components live at staggered faces. This is a discontinuous occupancy estimate. It allows changes of connectivity on the grid without resolving bubbles, breakup or material interfaces below that scale.
2. Scatter marker velocities to face means using trilinear weights W. Include wall-normal zeros in the support. Omit unavailable gas and exterior samples, normalise the remaining weights on each component and use the same stencil for gathering. Each active face must have nonzero support. Viscosity updates face velocity by Δt ν / (w Δx²) times Σ min(w,w′)(u′−u) over available neighbouring faces of the same component, with a wall-normal contribution −wu adjacent to a fixed normal wall. This symmetric graph step dissipates weighted kinetic energy. Add g Δt to active faces.
3. Impose discrete incompressibility. For pressure impulse q = Δt p/(ρ Δx), each open face receives (q_left−q_right)/w, using zero on the dry side. Each wet row has diagonal Σ 1/w and −1 per wet neighbour. The right side is the sum of incoming minus outgoing predictor speeds. Conjugate gradients start at zero, target a residual norm ≤ Δx × 10⁻⁸ s⁻¹ and independently require peak absolute divergence < 10⁻⁶ s⁻¹. Reject missing boundaries and failed projections. Negative gauge pressure is possible. There is no cavitation model.
4. At each marker use the projected interpolated velocity U for explicit position advance. Carry momentum with v′ = U + exp(−λ√(g·0.03 m) Δt/Δx)(v−U₀), where g denotes the acceleration magnitude and U₀ is the interpolated scatter field before grid forces. The endpoints are FLIP and PIC. A particle's carried velocity can thus differ from its positional transport velocity. Pressure readout is the incoming cell-centre pressure on the last substep. The first still has the vertical pre-release hydrostat.
5. Use Δt ≤ min(0.20 Δx/√(gH), 0.12 Δx²/ν), subdivide each requested interval uniformly under that cap, halve and retry if peak projected component travel reaches 0.24 Δx. Count iterations even on retried projections. Reject escaped markers and underflow. Checkpointed output times and call boundaries matter to the integration. Rendering rate never enters the calculation.
6. Over each incoming marker's dwell interval in the heater use ΔT = (60−T)(1−exp(−5Δt)). Sum m cₚ ΔT independently of the terminal sensible inventory. There is no inter-marker conduction, viscous heat feedback, physical contact calibration or temperature-dependent rheology. The sharp heater footprint makes residence sensitive to resolution.
7. The mechanical ledger uses particle kinetic energy K and potential U = −Σ m g·x. An instantaneous change of gravity contributes external work −Σ m Δg·x. Track grid kinetic energy G = ρ Δx³ Σ w u²/2 after scatter, diffusion, gravity and projection (G₀…G₃). The ledger identity per substep at fixed orientation is

   Δ(K+U) = −(G₀−G₁) − (G₂−G₃) + [(G₀−K_old)+(K_new−G₃)] + [(G₂−G₁)+ΔU].

   These are respectively grid viscosity, removed projection energy, transfer discrepancy and gravity discretisation discrepancy. The last two terms can have either sign. Rest still has a gravity predictor cancelled by projection. The algebraic balance can be tight even when mechanical energy is poorly approximated. This method does **not** conserve coupled mechanical and thermal energy, nor does it guarantee exact momentum or angular momentum through transfers. Viscous and projection terms are diagnostics, not extra heating.

### Full restart contract

The marker-projection/1 record holds size, geometry, transport controls, integration counters, clock, gravity angle, cumulative energy and error diagnostics, ordered positions, carried velocities, temperatures and last pressures, with a SHA-256 integrity check. Origin is a fixed function of marker index in this version. All face and conjugate-gradient scratch arrays are rebuilt on every substep. No mutable field from an earlier projection seeds the next solve. An interrupted advance invalidates the working state, leaving the previous completed record available. A surface image, CSV or subset of the marker arrays cannot resume this calculation. A checksum alone cannot authenticate a record's origin.

## Findings and failed tests

**Exact level check.** For a horizontal layer, p = ρg(depth − z_cell). At n = 4 over 0.50 s, the peak pressure discrepancy was 5.45 × 10⁻⁹ Pa, peak speed 2.01 × 10⁻¹² m/s, every active cell retained eight markers, and the thermal solution agreed with the stationary analytical heater within 2.46 × 10⁻¹¹ J. At all 60 reported [sweep](reference/sweep.csv) samples, peak projection divergence was below 3.26 × 10⁻⁹ s⁻¹, absolute thermal imbalance below 1.14 × 10⁻¹¹ J, both origin counts were unchanged and no marker escaped. Those checks do not bound the error in the shape of the surface.

**Independent first acceleration.** [The Python reconstruction](independent.py) forms the incidence constraints from the column geometry, solves the 128-pressure system by dense elimination and reconstructs the first 1 ms for 1,024 markers. The maximum discrepancy was 1.42 × 10⁻⁸ Pa, 2.28 × 10⁻¹² m/s and 2.28 × 10⁻¹⁵ m. This tests the discrete equations at release. It does not independently validate the subsequent wall impact.

**One change.** 50 recorded intervals for the pool, 36 for the column. Both pairs shared identical pre-decision bytes and reproduced the changed ending from the saved decision in a fresh JVM.

| n = 4 | Decision | Final x, fixed / changed (mm) | Applied heat, fixed / changed (J) |
|---|---|---|---|
| Tilt, 0.50 s | +8° to −8° at 0.25 s | 64.496 / 43.316 | 2670.61 / 3107.30 |
| Release, 0.18 s | 0° to −8° at 0.06 s | 56.288 / 51.116 | 476.72 / 434.25 |

The changed tilt had −3.246 mJ total mechanical change after external work. The grid viscosity loss was only 0.256 mJ. Transfer alone contributed −2.610 mJ. At an earlier sampled time this path gained 11.53 µJ above the starting level after work. A closed total-energy or a monotone decay claim would fail. Reversing gravity means imposing an external field change, separate from the change between the two trajectories.

**Inclined rest fails as a local benchmark.** The static plane z = depth + (x−L/2) tan θ has centroid L/2 + L² tan θ/(12 depth) = 65.622 mm at +8°. [At n = 4](reference/balance-4.csv) and [n = 8](reference/balance-8.csv), the 2 s centroids are 66.188 and 65.931 mm. Respective peak speeds at that instant are still 0.055 and 0.078 m/s. Transients, discontinuous face classification and unresolved interface stresses preclude an equilibrium or contact-angle claim. The aligned hydrostat is the easier case.

**Spatial sweep with the same 0.25 ms substeps.** The front is the furthest marker centre at 100 ms. Marked ratio divides the volume of all active pressure cells by conserved material volume. It intentionally makes the error of filling every marked cell visible. A marker is a quadrature sample, and its represented volume does not define a resolved spherical droplet.

| n | Column front (mm) | Marked ratio at 100 ms | Column centroid z at 180 ms (mm) | Reversed pool x at 500 ms (mm) | Reversed heat (J) |
|---|---|---|---|---|---|
| 4 | 70.33 | 1.250 | 4.74 | 44.56 | 3086 |
| 6 | 74.43 | 1.167 | 5.16 | 43.03 | 2789 |
| 8 | 75.86 | 1.117 | 6.41 | 42.21 | 2925 |
| 12 | 77.41 | 1.095 | 8.96 | 41.62 | 3023 |
| 16 | 78.28 | 1.064 | Rejected | — | — |

The n = 16 row at 100 ms precedes the [failed late comparison](reference/rejected-0.4-20.csv). A single additional support marker can change the active pressure region. For example, at default n = 4 the released column at 180 ms occupies 174 pressure cells compared with 128 initially, with up to 13 markers in a cell. Filling the active mask as a solid would overstate the volume by 35.94%. The mechanical surface and heater exposure remain resolution-sensitive.

**Temporal sweep at n = 6.** Substeps of 1, 0.5 and 0.25 ms give 74.16, 74.23 and 74.43 mm for the release front at 100 ms. Later heat inputs at 180 ms are 458.88, 478.34 and 491.60 J. The pool's final reversed x is 42.16, 42.63 and 43.03 mm. Neither the heater exposure nor post-impact depth has a convincing asymptotic error bound.

**Velocity transfer can dominate viscosity.** At n = 4, 100 ms, the release front ranges from 51.88 mm with PIC to 74.01 mm with FLIP. The default hybrid gives 70.82 mm. The latter moves to 68.77 mm when viscosity is increased fivefold. The FLIP case also triggered extra travel-limited substeps. Do not infer a measured viscosity from these coarse trajectories.

### Late reflection failure and an arithmetic countertest

The n = 16 grid is 64 × 32 × 48 with 65,536 released markers. The mean-y symmetry check requires |y_mean−30 mm| < 1 nm. Keeping the initial pressure domain and physical parameters fixed, the late impact proved sensitive to the substep and to floating-point evaluation order.

| Substeps per 5 ms | Mean y offset at 180 ms | Largest reflected-pair separation | Pairs in different reflected cells | Result |
|---|---|---|---|---|
| [20](reference/mirror-20.csv) | −17.65 nm | 54.84 µm | 23 | Reject |
| [24](reference/mirror-24.csv) | −0.0091 nm | 0.0098 µm | 0 | Passed centre check |
| [32](reference/mirror-32.csv) | +142.02 nm | 174.14 µm | 75 | Reject |

The [faster filter](reference/rejected-0.8-20.csv) λ = 0.8 also failed at 20 substeps. λ = 1.6 and 4 passed that check while moving the final z centroid to 7.75 and 5.34 mm. Extra damping would change the scientific result. The [32-substep failure](reference/rejected-0.4-32.csv) remains visible alongside the 24-substep pass. The rejected CSVs contain the prefix only, in the same column order as the sweep.

[Diagnostic source transformation](balanced/variant.py) builds a **separate** solver in a fresh destination. It stores y relative to the middle plane, indexes the two sides in local coordinates, groups opposite-neighbour operations per axis and accumulates two marker tiles independently before combining their actual contributions. There is no enforcement of equal positions, equal velocities or mirrored occupancy. The changed internal coordinates get their own checkpoint identifier. Do not feed these records to the baseline application.

```sh
sh balanced/run.sh ./balanced-variant
```

At both [20](reference/balanced/mirror-20.csv) and [32](reference/balanced/mirror-32.csv) substeps this removed all observed reflected pair discrepancies at the 36 outputs. In the [asymmetric challenge](balanced/Offset.java) the two ±5 mm shifted columns had distinct centres y = 25.442 and 34.558 mm at 60 ms. These controls identify sensitivity to arithmetic order. They cannot establish physical stability against a real perturbation or prove the correctness of thin sheets and wall jets. The original candidate and its rejected results are preserved.

## Performance and recovery

Representative Apple M2 Max, JDK 21, headless single release to 180 ms. Each whole-process timing uses the system timer, one arm, a fresh JVM with a 768 MiB heap cap and the two diagnostic outputs of `LiquidCheck series`. Peak RSS includes the JVM. No rendering or continuous recording. The sweep's elapsed seconds measure in-process calculation including the diagnostic work up to the sample.

| n | Substeps | Markers | Wall s | Max RSS bytes | One restart bytes |
|---|---|---|---|---|---|
| 4 | 108 | 1,024 | 0.26 | 65,650,688 | 65,697 |
| 8 | 223 | 8,192 | 0.76 | 96,108,544 | 524,449 |
| 16 | 864 | 65,536 | 21.54 | 273,498,112 | 4,194,465 |

To profile, run `java -Xmx768m -cp ./free-liquid-quick/classes org.gastronomica.research.LiquidCheck series . 16 true false .0001 .4 24` under the local system timer. For n = 4 or 8 change the first number and set the last to zero for the automatic cap. For pool reversal use `false true`. A complete restart takes 161 + 64 × marker count bytes before lossless compression. The 110,592-marker n=12 reversed pool, 2,000 substeps, took 73.43 s in the reported in-process sweep. Its terminal record is 7,078,049 bytes.

The next priority is a volume-aware pressure boundary and a less dissipative transfer with monitored support and non-symmetric perturbations. Compare the hydraulic front, wall impulse, local thermal exposure and cumulative energy against a geometry-matched reference before drawing conclusions about a real liquid. Neither the code nor the measurements imply a wetting law, gravity release from fat tissue, predictive oil motion in cookware or food-safety qualification.
