# Lipids XI · What holds oil in place?

**A liquid inventory alone cannot tell us how much oil escapes.** Three distinct questions are whether a connected skeleton exists, how readily oil passes through it, and what load and collecting boundary drive a flux. Evidence here constrains the first two in particular preparations. The piston calculation tests the third in a manufactured system. No conversion of melt to drips, automatic collapse, prediction for hot butter or inferred release coefficient for the volume solver follows.

## Reproduce the calculations

Use Python 3.9+ with its standard library, from this directory.

```sh
python3 -IB test_mechanics.py -v
python3 -IB expression.py
```

The tests compare generated results with [reference.json](reference.json), including the rejected domain, changes of resolution and the reference quadrature. Detailed [input and comparison instructions](#local-reanalysis) are below. No network access or reading of user files occurs in the automated checks. The only observations in the tests are synthetic fixtures. The published measurements were assessed separately with local inputs.

## Two distinct experimental limits

[Boode (1992), Ch. 4, methods, Fig. 4-3 and Table 4-1](https://doi.org/10.18174/201260) reports two different tests. Keep them separate.

**Oil passing through bulk fat.** A network formed from melted fat on filter paper. Fig. 4-3 reports the 4 °C storage protocol (72 h, moved to 20 °C 16 h before measurement). In pressure-driven permeametry the apparatus supplied oil and measured flux for at least an hour, checking for wall slip. The plotted permeability B is **inferred** through Darcy's law, in nm² (multiply by 10⁻¹⁸ for m²). Samples differ in composition through dilution with liquid fractions. The milk fat starting material was anhydrous. The two other preparations were triglyceride blends. This experiment probes passage through fat, with a reservoir. It does **not** measure how the same specimen changes permeability as it loses its own oil.

We saw the curves and the authors' approximate slope before defining the [split](ASSESSMENT.md). We fitted separately to the two lowest solid fractions s of each formulation and extrapolated to the four remaining marks, two milk-fat and one per blend. No tuning against assessment residuals. All fits use log10 B. Nominal results below are approximate, from point centroids, not raw replicates.

| Model | Signed log10 errors in increasing s within milk fat, then A and B | RMSE, decades | Worst factor | RMSE at perturbed reading corners |
|---|---|---:|---:|---:|
| Constant B | +1.178, +1.205, +0.811, +0.901 | 1.038 | 16.05 | 0.998–1.078 |
| B ∝ (1−s)³ / s² | +0.942, +0.857, +0.449, +0.541 | 0.727 | 8.75 | 0.668–0.788 |
| B ∝ sⁿ | +0.428, +0.116, +0.196, +0.371 | 0.305 | 2.68 | 0.158–0.456 |

Subtract the measured log value from the predicted value. The first two models fit a mean log offset. The third fits both slope and offset exactly on two points. Its local exponents were approximately −7.99, −4.46 and −5.31. Even this most flexible candidate overestimates all four nominal held marks. The porosity model treats solid fraction as an occupied volume proxy and the characteristic pore scale as fixed. Its poor performance matters for the mechanical sensitivity study below. The ranking survives this marker-location perturbation. It cannot resolve variation between batches, dilution, density conversion, axis distortion, viscosity uncertainty or the absence of replicate-level errors. It does not independently validate a constitutive law.

**Oil emerging from small globules.** Table 4-1 includes <10 µm emulsion globules, glass pipette tips of diameter 0.4–1 µm, and a distinct bulk yield assay. The milk-fat dilution in the aspiration experiment used liquid from blend A. Early pressure control and tip obstruction are material limitations. Treat reported pressure inequalities as censored and reported zeros cautiously. No use of aspirating pressure as a yield stress.

For a classifier “network present when s ≥ t”, even the best single threshold across the twelve reported rows misses **at least two** in sample. At s = 0.162 blend A had a network, yet blend B at 0.285 did not. Closing just this order inversion would require opposing shifts of at least 0.0615 each under equal symmetric error bounds. This is a sensitivity bound, not an uncertainty estimate. A distinct threshold in each formulation can separate the four within-group marks, hardly sufficient to identify three universal laws. The smaller-solid blend A point also required about 30 kPa for expression versus below 0.5 kPa in milk fat at s = 0.180. Reported bulk yield alone cannot recover this pressure if the high bulk values are only lower bounds. Geometry, oil supply and wall wetting all differ from the permeameter.

### Local reanalysis

The [source PDF](https://edepot.wur.nl/201260#page=82) remains with its publisher. No plots, data tables, verbatim datasets or document metadata are included. The following optional commands take your own CSV inputs on standard input.

```sh
python3 -IB assays.py permeability < marks.csv
python3 -IB assays.py network < globules.csv
python3 -IB assays.py loss < soybean.csv
```

* `marks.csv` header `material,x,y`. Rasterise PDF page 82 (printed p. 80) at 7.8 pixels per PDF point. Use the crop x = 1150 to 2460, y = 3040 to 4140 from top left. Within this crop, measure four open circles M, three squares A and three triangle centroids B of Fig. 4-3. Use symbol centres, ignoring fitted lines. Log axes use 10% and 40% at x ≈ 205 and 1113, 10⁵ and 10² nm² at y ≈ 66 and 952. Enter pixel positions in the crop. The script sorts each series and enumerates ±6 px corners on both axes per mark (±2 px on the smaller raster), respecting shared fitted parameters. These finite scenarios are not confidence intervals or rigorous bounds over all interior positions. Compare rankings and approximate values, not least significant digits.
* `globules.csv` header `material,s,network`. From Table 4-1, PDF page 85, use codes M, A, B, the printed fraction on a 0–1 scale and 1 for present, 0 for absent. Four rows per formulation. The script evaluates all distinct threshold decisions.
* The [first planned comparison](PLAN.md) remains **unresolved**. [Acevedo et al. (2017)](https://doi.org/10.1039/C6RA24829B) measured transfer from 22 × 3.2 mm discs to filter paper over 24 h at 20 °C, with blank correction and at least five discs. Figs 5B and 6B were unavailable as legible marks in this retrieval. Textual trends do not supply the nine means. For local analysis use `soybean.csv` header `wall_C,shear_s-1,loss_pct,nmr`, one row per pair (−10, 0, 20 °C) × (0, 30, 240 s⁻¹), 45/55 hardstock / soybean oil. Enter published mean loss in percent and the independent diffusion coefficient at 18 °C in a common unit such as m²/s. Leave NMR blank if unresolved and the conditional model is omitted. The example in Fig. 3 mentions 200 s⁻¹, so do not substitute it for the 240 s⁻¹ group. Signed errors are percentage points in ascending shear order. This is a different assay with a wicking sink, not pressure extrusion.

## Manufactured test · press, block, reopen

[Van den Akker, Hazelhoff Heeres and Kloek (2021)](https://doi.org/10.1002/aic.17307) model pressure filtration of edible-fat slurries with spatial consolidation and filtration resistance. Our one-degree-of-freedom analogue omits cake formation, distributed stress, multiple pore populations and solid escape. It is built for verification and identifiability, with no coefficients fitted to that work.

A confined saturated column of reference volume V = A L contains an incompressible skeleton and a connected incompressible liquid volume φ₀V. Transverse area A is fixed. A piston applies total normal load P above ambient pressure. A spring with drained modulus K carries stress K e at compressive strain e. In the hydraulic analogue the remaining pressure drives a stream through the effective specimen resistance and in series through the receiving resistance into an atmospheric collector. The inlet is the piston-side node, not an imposed oil supply. No gravity, second fluid, moving contact perimeter, heat-driven melting, unloading or assumed yield switch.

```text
L_now = L(1−e)       φ = (φ₀−e)/(1−e)
V_collected = V e   Q = V de/dt
P − K e = (Rs + Ro) Q                    open
Q = 0, specimen pressure = P − K e      blocked
R0 = μ L / (A k₀)
Rs = R0                                   fixed hydraulic resistance
or k/k₀ = (φ/φ₀)³ [(1−φ₀)/(1−φ)]²
   Rs = μ L_now / (A k) = R0 (1−e)² / (1−e/φ₀)³
```

The latter Kozeny–Carman sensitivity assumes a geometrically similar pore population. No fitted B or empirical power fit enters the solver. A liquid pool already connected to the outlet can stay entirely inside with zero pressure difference or a blocked outlet. Releasing the blockage then changes motion without any melting. This tests a supported mechanical mechanism under specified loading. It cannot establish the formation of a connected liquid pool in an initially disconnected network.

**Parameters** are manufactured test values in [expression.py](expression.py). A = 10⁻³ m², L = 10 mm, φ₀ = 0.4, K = 100 kPa, μ = 0.04 Pa s, k₀ = 10⁻¹² m², Ro = 10¹¹ Pa s/m³. This sets R0 = 4 Ro, constant-law time scale 50 s and 10% asymptotic compression under 10 kPa. Tests reject excursions above a declared 12% linear-model domain, negative driving pressure, depletion, invalid material parameters and steps that would overshoot equilibrium. The limit is a numerical test condition, never a transition threshold. Density 950/900 kg/m³ and reference specific enthalpy 20/90 kJ/kg for solid/liquid exercise unequal-density bookkeeping. They do not characterise any named food.

**Energy** is tracked in two ledgers. Isothermal material enthalpy at a common reference pressure remains in the specimen or collector. Pressure work is separate. For a midpoint step with d = Δe, Q = V d/Δt and effective resistance evaluated at e + d/2, piston work P V d equals change in K V e²/2 plus (Rs + Ro) Q² Δt. Report dissipation separately in bed and receiver as heat to an isothermal bath. No heating or phase change is inferred from it. The constant law has time scale τ = V(R0 + Ro)/K and exact increment (P/K − e)(1 − exp(−Δt/τ)). Independently integrate V(Rs + Ro)/(P − K e) in strain with composite Simpson quadrature and invert time by bisection. This reference reconstructs permeability from pore volume and current height.

| 10 kPa, open, 100 s | Reference strain | Absolute strain error, 4 steps | 64 steps | 256 steps | Collected at 256 steps |
|---|---:|---:|---:|---:|---:|
| Constant | 0.08646647 | 5.74 × 10⁻⁴ | 2.20 × 10⁻⁶ | 1.38 × 10⁻⁷ | 0.77820 g |
| Changing porosity | 0.07881613 | 4.92 × 10⁻⁴ | 1.89 × 10⁻⁶ | 1.18 × 10⁻⁷ | 0.70935 g |

Doubling steps asymptotically quarters error. Doubling quadrature panels from 2048 to 4096 changes reference strain by at most 4.1 × 10⁻¹⁴. The pressure programme holds 5 kPa open for 25 s, then 10 kPa blocked for 25 s, then 10 kPa open for 100 s, each at 0.5 s steps. The porosity case collects 0.17077 g, remains there through blockage and reaches 0.73496 g. The tests enforce separate volume, liquid, material enthalpy and work closure.

**Rejected simplification.** Dropping (1−e)² in Rs silently counted the wrong geometry. At 256 steps the signed strain error was −0.0025214, increasing in magnitude on refinement despite mechanical balance. The corrected geometry passes independent quadrature. A 512-panel first check also failed the 10⁻¹² reference stability criterion, so the calculation was refined without relaxing that criterion.

**What can measurements tell us?** In the constant case swapping the two resistances preserves the entire expelled volume history. At 100 s the pressure between them is instead 271 versus 1083 Pa. Independent blank outlet calibration or an intermediate pressure tap and simultaneous volume rate separate those hypotheses. Estimate drained stiffness from late displacement under distinct pressure plateaux only after checking saturation and reversible response. Measure expelled mass, phase composition and piston displacement independently to test the volume relation. Repeat by batch, temperature and thermal history. Reserve different batches and load programmes for prospective challenge.

## Boundary before coupling

[Buldo, Andersen and Wiking (2013)](https://doi.org/10.1007/s11483-013-9299-y) found contrasting consolidation after temperature cycling in butter, anhydrous milk fat and freeze-dried cream. [Pore imaging under shear crystallisation](https://doi.org/10.3390/molecules27030631) also motivates observing connectivity separately. An elastic confined piston cannot predict fracture, permanent strain, creep recovery, slip, adhesion, loss of lateral support or changing contact conductance. In particular a 10 mm head at the assumed liquid density gives only about 88 Pa using g = 9.81 m/s². Even that head requires a continuous column. Neither the manufactured press nor a pipette test justifies a numerical gravity-release threshold for a free specimen.

Before thermal coupling, measure oil connectivity, temperature and solid fraction along a specified history. Pair loading, creep and unloading with simultaneous displacement, footprint, normal force, separate collected oil and water, drainage resistance, wall temperatures and heat flux. Compare rough and smooth plates and record slip, separation and retained films. Hold out an entire preparation and pressure history. Changes in apparent heat transfer alone do not identify a change of area. The present model imposes fixed area and a constant-temperature bath, so it supplies no evolving contact law. No validation of whole-butter cooking or food-safety inference is claimed.
