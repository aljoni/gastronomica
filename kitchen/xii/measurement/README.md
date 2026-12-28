# Which observations could distinguish the two paths?

[Results](../README.md) · [Model](../Model.md) · [Sensor calculations](../reference/design.csv) · [Blank observations](observations.csv) · [Phase XI protocol](../../xi/measurement/README.md)

No physical observations have been supplied. The next useful test is whether liquid suspended above the material exists in sufficient quantity and on the relevant timescale. Its presence, size and temperature cannot be deduced uniquely from a pressure trace.

## Exact ambiguity versus experimental precision

Follow the distinction between [structural and practical identifiability](https://www.sciencedirect.com/science/article/pii/S245231002100007X). Let fi and fd be mass-active fractions, ki and kd exchange speeds, r₀ initial radius, κ effective conductivity, Ap effective fixed port area and Ci film heat capacity. Keep initial suspended mass and density fixed. The equations see only five combinations of these eight inputs when observing pressure, temperatures, reservoir masses and port inventories.

| Combination | Source |
|---|---|
| fi ki | Film transfer |
| fd kd / r₀ | Droplet transfer, since area scales as d^(2/3)/r₀ |
| κ / r₀² | Droplet heat exchange, since S/r scales as d^(1/3)/r₀² |
| Ap | Orifice area at fixed discharge coefficient |
| Ci | Heat capacity at the surface |

A log derivative with respect to either fraction equals the derivative with respect to its corresponding speed. The radius derivative equals minus the droplet speed derivative minus twice the conductivity derivative. Thus ideal dynamic records cannot separate all eight. Unknown discharge coefficient introduces another ambiguity. Unknown initial inventories and unobserved geometry could further degrade inference.

[SeedStudy](../SeedStudy.java) computes 147 clamped leak trials over three timesteps (5, 0.625, 0.15625 µs) and three central perturbations (1/64, 1/256, 1/1024). The 3 mm² port allows both condensation and intake to influence pressure. For each step size use one baseline and each of eight parameters independently scaled by 1 ± ε. Record 0.05, 0.1, 0.25, 0.5, 1, 2, 5 and 10 ms. Raw derivatives in derivatives.csv are differences divided by 2ε. These approximate derivatives with respect to log parameter.

[sensors.py](../sensors.py) divides each derivative by a prospective observation scale u and multiplies by 0.10. Assume equal independent errors after scaling as a design exercise. Scales are 250 Pa, 1 K and 0.05 mg. A unit parameter vector corresponds approximately to a 10% change along one direction. A one-sided Jacobi singular value decomposition gives dimensionless gains. Validate the implementation against two analytical matrices and the squared norm. Rank uses a relative threshold of 10⁻⁷. Gain above one is a useful scale comparison only. No statistical detection probability or confidence interval follows.

Impose the three exact derivative identities for interpretation, retain the raw derivatives and report discrepancies. In design.csv the first two defect fields give maximum absolute weighted differences from the product identities and radius identity. The raw_first_forbidden field is the first raw singular gain beyond the theoretical rank bound, or zero when all eight are allowed. A first implementation required bit-identical finite differences for the area and rate columns. Nonbinary products broke that check through floating-point evaluation order. These derivative differences are below 10⁻⁸ in scaled units throughout. Separate power-of-two tests still require exact equality of all dynamic states.

At 0.15625 µs and ε = 1/1024 the local results are as follows.

| Cumulative design | Readings | Rank | Gains above one | Detail |
|---|---:|---:|---:|---|
| Gauge at 1 ms | 1 | 1 | 1 | One pressure match leaves multiple explanations |
| Gauge at 5 and 10 ms only | 2 | 2 | 0 | Largest gain 0.433 |
| Eight gauge samples | 8 | 5 | 1 | Gains 2.742, 0.918, 0.108, 0.023, 0.008 |
| Add gas and interface temperatures | 24 | 5 | 3 | Third gain 1.503 |
| Add droplet temperature | 32 | 5 | 3 | Fourth 0.989 |
| Add film and cloud masses, intake air and escaped vapour | 64 | 5 | 4 | Fifth 0.990 |
| Add one independent 10% radius reading | 65 | 6 | 4 | Sixth 0.412 |
| Also calibrate both active fractions independently to 10% | 67 | 8 | 5 | Smallest 0.375 |

The fifth gain in the 64-reading design falls from 1.036 at 5 µs to 0.990 on the finest grid. It is borderline. The spurious sixth raw gain reaches 0.00535 at 5 µs and ε = 1/1024. Reducing ε alone does not consistently improve derivatives. The identities follow analytically even when differencing is noisy. Practical gains depend on assumed errors, sampling, launch state and noise covariance. Real channels share clocks and calibration uncertainties. Count only independent information and propagate the measured covariance before interpreting a future fit.

## Planned measurements

The stages below are prospective. Keep the [previous household and specialist split](../../xi/measurement/README.md). No closed pressure apparatus or hot internal instrumentation is proposed for a household kitchen. Follow the [HSE pressure-system guidance](https://www.hse.gov.uk/pressure-systems/user.htm) and an appropriate institutional review for any specialist pressure study.

1. **Open cookware observations.** On at least five independently mixed replicates per condition, record density by weighing a calibrated volume, the actual oven and cookware temperature histories using suitable equipment, mass before and after, and synchronised side and top views with a scale. Record the spread and instrument resolution. Aim for 0.1 g, 2 K and 0.5 mm for accessible boundaries. Keep visibility failures. Exterior rise alone cannot distinguish base motion from separation or reveal microsecond condensation.
2. **Separate dry calibration in a qualified laboratory.** Before any condensation tests use independent apparatus records of free volume, compliance, pressure sensor dynamics, thermal capacities and dry gas conductance in both directions including near-zero differential. Fit the effective orifice product on several pressure histories, check unused port settings, and propagate uncertainty. Determine whether any marked pressure sensitivity remains after accounting for dry flow and thermal drift.
3. **Tests of a single surface or a suspended population.** Establish optical resolution, time response, vapour background and scatter with calibration standards. Seek two independent estimates of suspended water from number and size distributions and from an inventory balance. For polydisperse samples measure second and third moments separately. Film wetting, thickness and effective transfer area require distinct evidence. An area image cannot determine the active fraction. If kinetic speed or active fraction cannot be determined independently, report only their product. Single-droplet methods in the [experimental literature](https://pmc.ncbi.nlm.nih.gov/articles/PMC10123666/) motivate instrument development. Accuracy for dense, hot mixture transients is unestablished.
4. **Paired observations.** Seek simultaneous temperature histories of gas, surface and suspended water, absolute and external pressure, liquid inventory at each location, air and vapour flux, any entrained liquid, and moving boundaries when relevant. Record at least five independent repeats for each arm, randomise order and flag occlusion. Align to a measured physical trigger. Target synchronisation within 5 µs and calibrated response adequate for the first 50 µs. Treat timing uncertainty as a separate term using local slopes. For a 20 K change over 50 µs even 5 µs uncertainty corresponds to about 2 K. Do not claim 1 K effective precision from thermometer specifications alone. A 10% radius error alone can imply roughly 30% mass error at fixed count. Check feasibility before drawing inferences.
5. **Hold out validation.** Keep calibration runs, complete unseen preparations and apparatus settings in separate groups. Freeze hashes, parameters, observation operator, uncertainty estimates and exclusion criteria before opening the held-out data. Use replicate spread, calibrated bias, temporal filtering, optical conversion and timing covariance. Compare signed residual histories and covariance-weighted errors for both thermal hypotheses without refitting. In the synthetic 3 mm² case, reserve 2 ms pressure and all three 1 ms temperatures when matching 1 ms pressure. A 0.98 kPa pressure contrast and 24.44 K droplet contrast are prospective targets only under this launch. If predicted differences are smaller than twice combined standard uncertainty, report insufficient discrimination. If both fail or neither is distinguishable, retain both outcomes and investigate the residuals.

Do not equate this artificial launch with an accessible kitchen observation. Synchronised detection of hot droplets may be infeasible at the stated scales. Non-detection requires a detection limit. The [blank sheet](observations.csv) uses a long form, one observation per row with a raw file identifier, calibration or held-out role, location, uncertainty, timing and quality flags. Record inaccessible channels as missing with a reason. Preserve original instrument files separately.
