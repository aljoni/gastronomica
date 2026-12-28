# Lipids V · How much deformation survives unloading?

**Finding.** All six full-fat model Mozzarella creep fits leave too much strain after unloading. The problem persists even if every delayed spring eventually recovers. In a separate butter assay, five tabulated rates of aqueous droplet coalescence cannot be ordered by temperature within their reported intervals. Both results limit what can be inferred from a heating curve.

[DairyEvidence.csv](DairyEvidence.csv) contains the inputs to [dairy.py](dairy.py), with units and source locations. Run `python3 -IB dairy.py /absolute/output_directory` from this folder with an existing output directory. The sole output is `dairy.json`, **derived** from printed summaries. No experiments were conducted here. All calculations are isothermal comparisons or consistency checks. They change no kitchen behaviour.

## 1 · A recovery test for a loading model

[Sharma et al., LWT (2017), §§2.2, 2.5, Table 1 and Figs. 6–8](https://doi.org/10.1016/j.lwt.2017.05.003) · [open thesis, ch. 6, Table 6.1 and Figs. 6.7–6.8](https://mro.massey.ac.nz/server/api/core/bitstreams/466b21ea-904c-435e-a33e-eb7cccd894a7/content#page=156)

**M20.** Full-fat model cheeses prepared at 70 °C with varying shear work. Target mass fractions were 23% fat, 21% protein, 53% moisture and 1.4% salt. Work per mass refers to manufacturing. For the 20 °C test, the authors used serrated 20 mm plates, about 2 mm of cheese and 1 N to set the gap. The protocol applied 25 Pa shear stress for 1,001 s and zero for 3,000 s. Table 1 reports two measurements on the same sample. It provides a peak strain and a recovery percentage alongside the loading fit. The raw paired observations and parameter covariance are unavailable here. The recovery portion tests a different loading history on the same material. It supplies no independent validation across batches.

For a spring, two Kelvin–Voigt elements and a viscous dashpot in series, let σ be the applied stress, t the load duration and r the elapsed time after unloading. The spring compliance is J₀, each delayed compliance is Jᵢ in Pa⁻¹ with retardation time τᵢ in s, and η₀ is the terminal viscosity in Pa s. With zero initial strain and stationary linear response,

    Aᵢ(t) = Jᵢ [1 − exp(−t/τᵢ)]
    J(t)  = J₀ + Σ Aᵢ(t) + t/η₀
    γpeak = σ J(t)
    γleft = σ [Σ Aᵢ(t) exp(−r/τᵢ) + t/η₀]
    recovery (%) = 100 (1 − γleft / γpeak)

The spring unloads instantly. Each delayed strain relaxes. The dashpot retains σt/η₀. The script evaluates the residual directly and independently by superposition, σ[J(t+r)−J(r)], with J(0) taken just after a step. It checks passivity, zero-delay recoil, a lone Maxwell element and invalid durations and parameters. There is no time grid. The comparison uses the published Jᵢ and τᵢ. The two extra reported branch viscosities provide a check since Jᵢηᵢ/τᵢ should equal one for an individual Kelvin–Voigt element. For the fast branch at 3.3 kJ/kg the printed ratio is 0.751. The other eleven ratios span 0.988–1.018. Parameter averaging or a reporting discrepancy could contribute. No value was repaired.

| Work kJ/kg | Printed peak strain | Calculated peak strain | Printed recovery % | Calculated recovery % | Error, percentage points | Minimum floor ratio |
|---:|---:|---:|---:|---:|---:|---:|
| 3.3 | 0.0097 | 0.009490 | 56.9 | 41.27 | −15.63 | 1.323 |
| 4.3 | 0.0079 | 0.007814 | 59.9 | 46.18 | −13.72 | 1.317 |
| 8.8 | 0.0089 | 0.009121 | 64.9 | 50.74 | −14.16 | 1.427 |
| 26.3 | 0.0076 | 0.008107 | 64.7 | 48.38 | −16.32 | 1.546 |
| 58.2 | 0.0066 | 0.006923 | 60.1 | 54.76 | −5.34 | 1.178 |
| 73.7 | 0.0051 | 0.004954 | 84.9 | 58.25 | −26.65 | 2.650 |

Peak errors range from −2.87% to +6.67%. At 8.8 kJ/kg, independent half-last-digit variations of all six loading parameters give 50.64–50.84% recovery across 64 corners. This tests sensitivity to printing precision only. The authors also report that the loading fit departs from later recovery data.

### Why a different delayed spring cannot fix this

Let x be peak strain and u the unrecovered fraction at the end of observation. Any positive spectrum of delayed elements with **the same terminal dashpot** requires η₀xu ≥ σt. The last column divides σt by the product η₀xu with each denominator factor set at its most favourable half-last-digit bound. For example, at 58.2 kJ/kg the ratio is

    25 × 1001 / [7.995 × 10⁶ × 0.00665 × (1 − 0.6005)] = 1.1782.

Every ratio exceeds one. This argument also works for arithmetic means of matched positive observations with identical weights and protocol. If each replicate satisfies the inequality, then the geometric mean of the products is at least σt. That geometric mean equals the product of the three geometric means, each bounded above by its arithmetic mean. The product of arithmetic means must therefore also reach σt. No equality between mean residual and product of means was assumed.

This is a conditional inconsistency of the tabulated model and summaries. A pooled fit to averaged curves, unequal weighting, uncorrected drift or error in the inferred viscosity could invalidate the replicate interpretation. A candidate explanation is that the slope measured at 420–975 s still contains recoverable deformation. Retain the measured strain and fit loading and recovery together over multiple pulse lengths before assigning permanent flow. A residual at any one finite time gives only an upper bound on permanence under a positive stationary model.

### Temperature changes the shape of the fitted response

**M70.** The 8.8 kJ/kg treatment also has a 70 °C curve at **0.05 Pa**. Use the coefficients printed in Fig. 8, J₀ = 0.00013 Pa⁻¹, J₁ = 0.03713 Pa⁻¹, τ₁ = 10.46 s and η₀ = 491.35 Pa s. This fit has one delayed element. The figure and the rounded equation have different precision. Its stress differs from the general 25 Pa methods description. The 20 °C loading and recovery schedule is not assigned to it.

| Load duration s | J at 20 °C, Pa⁻¹ | J at 70 °C, Pa⁻¹ | Hot/cool | Maximum hot recovery % |
|---:|---:|---:|---:|---:|
| 1 | 0.00005201 | 0.005551 | 106.7 | 63.33 |
| 10 | 0.00008877 | 0.04334 | 488.2 | 53.04 |
| 30 | 0.00010704 | 0.09621 | 898.8 | 36.54 |
| 60 | 0.00012684 | 0.15925 | 1255.6 | 23.32 |

These are evaluations of two fits. The ratios rule out one vertical scale factor over the chosen times. The comparison assumes linearity at each study stress and cannot separate stress, thermal history, slip or concentration effects. It establishes no interpolation between temperatures.

For a **hypothetical** pulse of length t, eventual recovery is bounded by 100[1−t/(η₀J(t))]. This decreases with duration because J(t)/t decreases. The paper mentions 48% recovery at 70 °C. Taking 48% literally, bisection gives a longest compatible pulse of **15.22 s** for this fit. A 60 s pulse would leave at least 76.68% of peak strain. The duration and unloading record corresponding to the reported 48% need confirmation. The computed ceiling is a query for the original protocol, not a measured time.

## 2 · Softening, flow and failure have separate observables

* **Mozzarella.** In [Zhu, ch. 5, §§5.2–5.3](https://mro.massey.ac.nz/server/api/core/bitstreams/014a9be4-ff3f-4cc7-bef1-67062b5fe838/content#page=87) a different 25 Pa test used 180 s loading and 500 s recovery. Residual compliance at 30 °C fell below that at 20 °C. Surface fat and slip frustrated the 50 °C measurement. Track residual manufacturing strain and motion at both walls before interpreting a strain rate as bulk flow. The [earlier reduced-fat study](../lipids-ii/Cheese.md) also retains its failed transfers at 40 and 60 °C.
* **Extension.** In [Sharma et al., Table 1 and Fig. 3](https://doi.org/10.3168/jds.2017-13126), elongated model cheeses tested at 21 °C and 2 mm/s showed strong directional dependence. At 3.3 kJ/kg, longitudinal and transverse fracture stresses averaged 121.02 and 40.24 kPa, with Hencky strains 0.75 and 0.37. At 58.2 kJ/kg the stress and strain anisotropy disappeared. At 73.7 kJ/kg even rolling at 65 °C was problematic. The high M20 recovery at this work input gives no guarantee of a coherent hot sheet.
* **Hot lift.** [Fife et al., Table 2 and Fig. 6](https://doi.org/10.3168/jds.S0022-0302%2802%2974444-5) report stretch lengths of 30 ± 0, 29 ± 1, 17 ± 11 and 4 ± 1 cm at 60, 70, 80 and 90 °C in LMPS-1 (means ± SEM, n=2). The probe travel ended at 30 cm and the load criterion was 5 g on the instrument. Very thin intact strands can fall below this threshold. Record travel-limited observations as censored and confirm fracture, pull-out or detachment by imaging.
* **Cheddar.** [Song, Figs. 1–3](https://jake-song.com/files/publications/cheese.pdf) reports a modulus crossover around 55 °C on heating at 1 K/min and renewed stiffening around 75 °C. Even a 55 °C hold changed the moduli. For the [earlier 10 Pa creep benchmark](../lipids/Rendering-and-cheese.md), Fig. 2 marks measurements before about 0.8 s as unresolved. A separate [25 °C block study](https://www.journalofdairyscience.org/article/S0022-0302%2807%2971757-5/fulltext) used 400 Pa for 600 s and 1,200 s unloading. Recovery decreased from 49.2% to 34.8% between one and twelve months of ageing. Those endpoints cannot validate the hot fit.
* **Halloumi-type curd.** [Zhao et al., Figs. 4 and 7](https://doi.org/10.1016/j.fochx.2025.103341) observed decreasing moduli on a 25–90 °C ramp and a loss-tangent peak near 66 °C. Flow varied non-monotonically with acidification. Final heights after cooling, oil stains and small-amplitude phase angles have [different limitations](../lipids-iii/Cheese.md). The [earlier spectrum comparison](../lipids-iv/Dairy.md) leaves long-time flow unresolved. No absolute yield or rupture stress follows from those slopes.

## 3 · Butter droplets and contact

**B.** [Rousseau, Ghosh and Park, Methods, Figs. 1–4 and Table 1](https://ift.onlinelibrary.wiley.com/doi/full/10.1111/j.1750-3841.2008.00978.x) studied retail salted butter with 80% fat and 16% moisture. Refrigerated cores were held at 28–34 °C, with triplicate analyses and observations up to 96 h. Pulsed-field-gradient NMR measures restricted diffusion within aqueous droplets. Microscopy showed a sparser crystal network with heating. At 32.5 °C the signal no longer resolved droplets after 48 h. Sedimentation and extensive coalescence can both compromise interpretation. The [earlier evidence](../lipids-ii/Structure.md) records the associated solid-fat observations. A proposed threshold near 2.5% solid fat belongs to this storage assay.

**Internal area.** At 28 °C after 1 h, the fitted number- and volume-weighted geometric mean diameters were 5.10 ± 0.09 and 6.69 ± 0.47 µm. For spherical droplets with a single lognormal number distribution and log-diameter variance v, the number moments are Mₙ = d₀₀ⁿ exp(n²v/2). Volume weighting shifts mean log diameter by 3v. Using the central summaries,

    v = ln(d₃₃/d₀₀)/3 = 0.09046
    internal area / dispersed water volume = 6 M₂/M₃
                                          = 6 exp(−2.5v)/d₀₀
                                          ≈ 9.38 × 10⁵ m²/m³.

Treating every droplet as d₃₃ would undershoot by 4.42%. Numerical midpoint quadrature in standard normal coordinates with spacing 0.01 gives relative errors of 6.35 × 10⁻⁴, 1.38 × 10⁻⁷ and 5.65 × 10⁻¹³ at truncations of ±4, ±6 and ±8 standard deviations. These errors check arithmetic only. The calculation gives an equivalent internal interface for a specified distribution. It cannot measure wetting of a plate, external oil volume, number of connected paths or energy of coalescence.

**Kinetic consistency.** Table 1 gives five butter rate fits in µm⁻¹ h⁻¹. Its text describes increasing rates with temperature. At 32 and 32.5 °C the tabulated centres are 5.30 and 1.07 in units of 10⁻³ µm⁻¹ h⁻¹, with respective 95% intervals [3.82, 6.78] and [0.909, 1.22]. No butter fit is printed at 31 °C. Keep the printed exponents.

To admit a nondecreasing sequence, widen each interval [Lᵢ,Uᵢ] to [Lᵢ/F,FUᵢ]. For every earlier i and later j, Lᵢ/F ≤ FUⱼ is necessary. It is sufficient because the running maximum of adjusted lower endpoints fits inside each adjusted interval. The minimum F is the larger of 1 and max √(Lᵢ/Uⱼ) over i < j. The script verifies feasibility at F and failure just below it. **F = 2.226** for centres alone and **1.770** even using the intervals. This deterministic comparison has no joint confidence interpretation. Request the raw diameter histories, missing-signal treatment and regression units before fitting a warming law. No power of ten was silently changed.

**Contact under motion.** [Panchal et al., §3.3.3 and Fig. 3](https://www.mdpi.com/2304-8158/10/5/1140) used a three-ball fixture on 2 mm discs at 2 N axial force, 15 mm/s sliding speed and 5–35 °C at 5 K/min. Day-one peak friction coefficients were 0.44 ± 0.03 in control butter and 0.30 ± 0.05 with Tween 80. Friction declined after the peak. This supports tracking lubrication separately from network stiffness. It supplies no thermal conductance for a stationary pat.

For matched experiments record crystal connectivity, solid fraction, droplet distributions, expelled water and oil, footprint, gap and local heat flux together. Change load and surface finish independently. With multiple contact paths, average the local products of area, conductance and temperature difference. Compare opposing-face temperatures and heat flux against an independently calibrated support. Use a separate cooled specimen to test recovery and reserve a different batch and support for validation. For cheese, pair this with several creep durations, opposite cut orientations, local strain, neck area and force through failure. Record moisture, pH, calcium partition, ageing and manufacturing work. A matched material history is essential to distinguish transient softening from permanent deformation.

**Boundary unchanged.** The [original butter challenge](../lipids-ii/README.md) has a 10 mm slab initially at 30 °C, a 90 °C plate and assumed contact of 200 W/(m² K). The reconstructed face reaches its 35 °C evidence limit at about **83 ms**. The 512-cell run accepts 82.525 ms and rejects 82.550 ms. None of the storage, sliding or cheese evidence extends this limit or turns it into a physical failure event.
