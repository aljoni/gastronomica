# What does a separate flow test tell us?

A single flow coefficient comes close at the first load on a silk gel. At the largest load it gives **8.14 times** the consolidation diffusivity inferred from displacement. The constant-coefficient calculation even gets the direction of change wrong. In a second material, a relaxation fit predicts the second half of a hold reasonably well but fails to transfer to later cycles. Neither result identifies a unique internal mechanism.

## Reproduce locally

From the directory containing this file, Python 3.9+ and its standard library suffice.

```sh
python3 -IB compare.py
python3 -IB test_evidence.py -v
```

[Inputs and units](register.json) → [comparison code](compare.py) → JSON on standard output. The tests include independent quadratures, a closed-form limiting case, time-factor checks, invalid inputs and synthetic tests of the held-out split. They also check the stored cycle statistics. A separate, optional raw-data check appears below. No network or spreadsheet software is needed by these programs.

### Evidence classes

* **Measured** includes instrument readings, such as time and force. Literature summary values can themselves be model-dependent.
* **Empirically fitted** includes the silk constrained modulus and consolidation diffusivity, both inferred using displacement.
* **Derived** includes mobilities, normalized times, goodness of fit and differences between methods.
* **Hypothetical** includes a different fixture, stress profile or constitutive assumption. Numerical checks of such assumptions cannot establish physical validity.

## 1 · A separate observation on silk

[Kluge et al., 2010](https://doi.org/10.1016/j.jmbbm.2009.12.001) · [Open manuscript and table locations](https://pmc.ncbi.nlm.nih.gov/articles/PMC2953276/). The analysis uses the 8% w/v sonicated silk fibroin gel. The two methods differ materially.

* **Confined consolidation.** The 35.5 mm bore prevents lateral strain. Both faces drain through filters and stones in phosphate-buffered saline. At 22 ± 1 °C the authors seated the gel under a tare for 12 h and stepped the dead load at 24 h intervals. An axial displacement transducer captured creep. The authors inferred the end of primary consolidation graphically. They observed continued slow deformation afterwards. There was no internal pressure trace.
* **Flow.** The authors used a separate set of virgin plugs with a nominal saline head of 2 m. They inferred hydraulic mobility from gravimetric flow over one hour with a sample height measured under 1 N preload. The mean of three tests was **1.84 × 10⁻¹² m⁴/(N s)**. Table 4 supplies no SD for that mean. The height during flow and the effective compressive preload during flow are not independently known here.

The fitted constrained modulus (E) in Pa and consolidation diffusivity (c_v) in m²/s give an **inferred** mobility (k=c_v/E), which already contains the viscosity factor. Dividing a second time by viscosity would change the units. The following counterfactual uses the same independently obtained head-test value at every load. The modulus still comes from the creep study. These are within-study cross-method comparisons, with no independent held-out set of silk load histories.

| Effective stress interval (kPa) | Fitted diffusivity ± SD (mm²/min), n=3 | Reconstructed k (10⁻¹² m⁴/N s) | Using head k (mm²/min) | Ratio to fitted diffusivity |
|---|---:|---:|---:|---:|
| 2.9–7.6 | 9.40 ± 3.54 | 1.639 | 10.55 | 1.12 |
| 7.6–15.1 | 5.15 ± 1.95 | 0.539 | 17.59 | 3.42 |
| 15.1–25.2 | 3.38 ± 0.08 | 0.226 | 27.52 | 8.14 |

The reconstructed mobilities are within 0.11% of the published values from rounded inputs. Only the first head-based estimate lies inside one descriptive SD. This comparison is descriptive because uncertainty in the head result, the modulus and repeated-step covariance is missing. The fitted diffusivity is itself a primary-consolidation estimate. Changing stiffness, drainage hardware, assumptions about the end of consolidation and time dependence of the solid can affect the inference.

**Drainage convention.** For a linearized saturated column between two ideal drains, the maximum travel distance H is half the height. For one sealed face and one ideal drain H is the entire height. The series for the normalized mean displacement at T = cᵥt/H² is

```text
U(T) = 1 − (8/π²) Σ exp(−m²π²T/4)/m²,  m = 1, 3, 5, …
```

Bisection gives T₅₀ = 0.196731 and T₉₀ = 0.848085. At the last load the fitted diffusivity implies t₉₀/H² = 15.05 s/mm². The constant head mobility gives 1.85 s/mm². These are normalized primary times. No unreported thickness or exact dissipation time has been inferred. A finite receiver changes this boundary condition. The separate Lipids VII column experiment uses different apparatus, timing and loading. Its simulated trace cannot be compared directly with these tables.

### Reconstructing the published nonlinear fits

With positive compressive effective stress s and confined current/reference height J, use the study's Eqs 9–11.

```text
s(J) = α/β · [J^(−β−1) − J^(−1)]
E = −ds/dJ
k(J) = k₀ · [(φ₀ + J − 1)/φ₀]^n
```

The numerical domain is 1 − φ₀ < J ≤ 1. For a saturated material with incompressible constituents and constant area, water volume per reference volume is φ₀ + J − 1. That does not show that all water is equally accessible. Differentiation uses the pressure law in Eq 9, consistent with Table 2. A cross-reference in the results points to Eq 11, the mobility law.

At the printed interval mid-stresses the computed moduli differ from Table 2 by −2.20%, −0.83% and +2.22%. The corresponding diffusivities are 9.62, 5.32 and 3.04 mm²/min. Retain the mismatch. The rounded printed law and midpoint convention cannot exactly reconstruct the step estimates. The final value even falls outside the final descriptive SD. Reusing those same data to fit k(J) provides no validation. The local logarithmic sensitivity d ln k/dJ increases from 21.8 to 24.5 per unit J across these midpoints. A 0.01 absolute stretch error would therefore contribute about 22–25% relative mobility error to first order. This is a sensitivity example, with no assertion of a measured 0.01 error.

### Can specimen compression affect the flow test itself?

A separate **hypothetical** steady calculation interrogates this ambiguity. Assume a uniform cross-section, no wall shear, a static skeleton, constant total compressive stress, no extra interface pressure loss and a pressure drop Δp = 19.6 kPa. Effective stress then rises by Δp from inlet to outlet. Let q be superficial liquid speed. With x current distance and X reference distance, q = k ds/dx and dx = J dX give

```text
q Lcurrent   / Δp = ∫ k(s) ds / Δp
q Lreference / Δp = ∫ k(s) / J(s) ds / Δp
```

Each integral runs from the assumed inlet stress to that stress plus Δp. The same flow gives different apparent coefficients depending on the height convention. A preloaded test height can differ from both lengths.

| Assumed inlet effective stress (kPa) | Operating/reference length | Operating-height k | Relaxed-height k |
|---:|---:|---:|---:|
| 0 | 0.937 | 1.569 | 1.673 |
| 2.9 | 0.895 | 0.762 | 0.852 |
| 5.6 | 0.870 | 0.471 | 0.541 |

Mobilities use 10⁻¹² m⁴/(N s). The zero-preload case extends below the first measured step using the unloaded fit intercept. The other two inlet stresses delimit profiles contained within the reported stress intervals. All three relaxed-height estimates fall below the head-test mean. The closest requires the extrapolation. Do not tune the unknown support to erase this disagreement. The test cannot separate end restraint, material changes and holder losses. [Xu, Yue and Feng](https://doi.org/10.1039/D4SM00678J) give a theoretical reason to scrutinize the fluid–gel interface. It is not an extra measured coefficient for this specimen.

Composite Simpson integration over stress with 64, 128 and 256 intervals gives successive changes decreasing by roughly 16. Independent integration in J using −ds/dJ differs by at most 2.1 × 10⁻⁸ relative at 256 intervals. For constant k the current-length integral must recover k, and an analytic integral of E/J checks the reference-length result. Those tests verify the calculation, leaving the physical assumptions open.

## 2 · A second way to constrain a material

[Kashani and Cho, 2024](https://pubs.rsc.org/en/content/articlehtml/2024/sm/d3sm01472j) report water flow through polyacrylamide and a separate indentation experiment. Intrinsic permeability is in m². They infer bulk modulus K from indentation with assumed Poisson ratio 1/3, then derive D = κK/μ. Their central numbers imply μ = 0.935 mPa s. Assuming uncorrelated input spreads and fixed viscosity gives a first-order D spread of 1.20 × 10⁻¹¹ m²/s. Reconstructing a derived diffusivity this way is a unit check only. At that Poisson ratio the isotropic constrained modulus is 1.5K. Substitution would give a different diffusion problem.

The results and recipe target refer to 1 mol% MBA, while the methods also describe choosing 2 mol%. Resolve the discrepancy with the authors before using a matched recipe. No coefficients are pooled with silk. Article licence [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). The calculations here are new.

## 3 · Held-out force histories

[Optional raw-data analysis and receipt](PVA.md) · [Derived statistics](pva-derived.json). A freeze–thaw polymer gel offers real repeated loading records for a second question. Does fitting part of one cycle suffice to transfer to later cycles? A single exponential improves on a constant in all three same-hold tests but loses in all six later cycles. This is evidence against unqualified transfer of those fits. Without flow or local pressure data it cannot determine why the response changed.

## 4 · A discriminating physical programme

1. Use matched specimens from multiple independently prepared lots. Record composition, dimensions, dry solids, saturated mass, history, temperature and fluid viscosity. Quantify accessible pore volume with exchange or uptake measurements, including uncertainty and trapped gas. A composition-derived fluid fraction alone is inadequate.
2. Calibrate displacement against an independent platen separation measurement. Characterize wall friction, free flow through the empty fixture, filter/stone pressure drop, reservoir storage, leakage and sensor dead volume independently. Repeat with a known extra resistance.
3. Measure drained loading and unloading curves under lateral confinement. Record height over long holds and residual strain after recovery. At each equilibrated compression impose small reversible head perturbations and measure pressure on both sample faces, flow in both directions and operating height. Test linearity around that state before interpreting a slope as k. Reserve a separate loading protocol and entire lots for evaluation.
4. In the held-out tests record applied force, displacement, sealed-face pore pressure, cumulative outflow, reservoir pressure and separately weighed collected liquid on the same clock. Compare changes in mobile inventory with reservoir storage plus collection, with a blank correcting for leakage and evaporation. Include a temperature channel. Specify sensor calibration, drift, timing uncertainty and rejection criteria before seeing the held-out responses.
5. Vary thickness and drainage configuration independently. Ideal hydraulic relaxation scales with squared drainage distance. A persistent relaxation time insensitive to drainage distance would motivate a competing solid-history hypothesis. Compare peak pressure, recovery, displacement and whole time histories, accounting for repeated observations within a specimen. Neither displacement nor catch alone can separate these mechanisms.

There is precedent for this separation of channels. [Soltz and Ateshian, 1998](https://pubmed.ncbi.nlm.nih.gov/9840758/) instrumented confined bovine cartilage and measured fluid load support during relaxation and creep. [Their 2000 study](https://pubmed.ncbi.nlm.nih.gov/10710186/) fitted displacement at the lowest frequency and compared a distinct pressure channel across frequencies in 18 specimens. A pressure sensor and reservoir calibration are complementary observations. These tissue coefficients do not enter the gel calculations.

For a food-material counterexample, [Cornet et al.](https://doi.org/10.1016/j.ifset.2020.102528) studied confined 40 mm specimens at successive 300 s loads. Water flux was inferred from changing height. Transfer to structured soy–gluten analogues underestimated flux by up to two orders of magnitude and reversed its load trend. Direct collection would test the volume-to-water assumption. Do not treat a transfer from an isotropic gel to a roast as calibrated.

### Distribution boundary

The register contains selected numerical facts with attribution. No paper, figure, extracted curve, workbook or proprietary software is bundled. Public access to a manuscript does not establish blanket redistribution rights. The optional PVA comparison documents its own attribution and changes. The research code needs no Studio assets or private dependencies.
