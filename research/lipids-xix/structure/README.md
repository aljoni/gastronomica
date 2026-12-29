# A layer on a warm surface

**How much of a structured fat's melting history can a pan experiment actually predict?**

Of the ten profiles examined here, refined coconut oil offers the most useful combination for an isolated heating test. The same study reports solid and liquid heat capacities and conductivities, integrated transition heat and bulk melting observations. The samples and protocols differ. These data support a controlled calculation with measured coefficients. They do **not** identify the fraction of the specimen that is liquid, can move, or will escape.

[Ten profiles, eight primary records and exclusions](register.json) · [Prescribed apparatus](slab.json) · [One-dimensional solver](slab.py) · [Checks and comparisons](compare.py) · [Calculated results](Reference.csv)

## Reproduce offline

Python 3.9+ with its standard library. Run in this directory.

```sh
sh test.sh
python3 -IB compare.py
python3 -IB slab.py slab.json --stride 1200
```

The last command reports 0, 60, 120 and 180 s. For an alternative trial copy the JSON, change contact_W_m2K to 100 and pass the new filename. The identity string can be anything. Editing it never selects an equation. Keep the original inputs and reference table unchanged. The comparison script uses this directory's reference configuration. Use a fresh directory for any modified study.

## What the coefficients mean

[Kahwaji & White (2019), sections 2 and 3.2](https://doi.org/10.3390/app9081627) studied retail refined coconut oil, R-CNO. Their representative solid and liquid coefficients are 1600 and 2200 J/(kg K) and 0.19 and 0.17 W/(m K). The DSC heating integral averaged over twenty scans supplies a test budget of 105 kJ/kg. A **different**, stirred 15 mL sample after ten cycles showed visible liquid near 21 °C, opaque liquid throughout around 24.7 °C and clarity at 27.2 °C. We use the first two temperatures as a *hypothetical* conversion interval. No local calorimetry or solid-fat-content measurement identifies that interval. A heating peak is also a different measurement from an onset, an endpoint or a temperature at which half the material has melted.

The first DSC scan included a broad feature extending below 0 °C. Transferring the average full heat into a narrow window above the initial temperature can overstate the remaining transition budget. The test starts with zero progress by assumption. Cooling, kinetics, polymorphs, crystal strength, mobility, contact-angle evolution and pressure support remain outside the calculation. The model applies a monotone heating screen within 0–45 °C, the common range chosen from calorimetry and conductivity methods. This screen alone cannot qualify every set of coefficients, initial state or heating rate.

[Eller et al. (2021), section 2.2](https://doi.org/10.3390/su131910731) obtained a peak close to R-CNO's, but their material includes one part sodium benzoate in three and they import conductivity from elsewhere. Their heat capacities were excluded. Earlier measurements on non-hydrogenated oil also remain separate. No study here supplies a measured same-lot density, phase law, thermal contact and flow law together.

## Independent slab calculation

An ideal holder maintains a 5 mm layer of 4.5 kg/m² on an isothermal 38 °C plate. The effective bulk density of 900 kg/m³ follows from the **prescribed** loading and geometry. The synthetic contact conductance is 200 W/(m² K). Start at 18 °C and insulate the top and sides. There is no free convection, contraction, leakage, kinetic or mechanical work. This fixture deliberately replaces the evolving pan with a thermostat. The energy drawn by the specimen has no feedback on that thermostat.

For lower and upper temperatures a and d, width w = d − a, define x = (T − a)/w inside the interval. Let b be the trial curvature in [−1, 1]. The following definitions apply within it.

```text
f = x + b (x² − x)
k = k_s + (k_l − k_s) f
H = w [c_s x + (c_l − c_s) ((1 − b) x²/2 + b x³/3)] + L f
```

Progress f is a fraction of the allocated **transition energy**, dimensionless. H is specific enthalpy in J/kg referenced to a. Extend with f = 0 and slope c_s below a, f = 1 and slope c_l above d, retaining continuity. The sensible part integrates the interpolated capacity. Multiplying the instantaneous capacity by temperature would add spurious energy. Latent energy is counted once. The default b = 0 gives a linear f. The quadratic inverse is rationalised. Curved alternatives use bisection. This is a closure study, with no inferred equilibrium liquid mass.

For cells of depth Δz, mass per area m, each half-cell contributes Δz/(2k) thermal resistance. Sum adjacent resistances in series or add the contact resistance at the plate. Evaluate fluxes from the old temperatures and advance each H by Δt times incoming minus outgoing heat flux divided by m. The update conserves energy across shared faces. Reject steps violating the explicit sufficient bound Δt ΣG ≤ m min(c_s, c_l) using upper face conductances. Also reject invalid loading, cooling, non-monotone histories and out-of-range temperatures. The report includes the old-state input power at each observation and a cumulative residual against the integrated supply. Cell zero is nearest the plate. Output temperatures are cell representatives, not interface temperatures.

### Independent checks

For zero transition heat and unchanged solid coefficients, the exact slab solution uses y from 0 at the insulated top to 1 at the plate and the initial temperature difference from the thermostat as unit.

```text
θ = Σ [4 sin(z)/(2z + sin(2z))] cos(zy) exp(−z² Fo)
z tan(z) = Bi,  Bi = contact × depth / k
Fo = k t / (mass_per_area × depth × c)
```

The checker finds each root on its positive tangent branch, keeps 16 terms at 60 s and integrates each cosine over the corresponding cell. The dimensionless time here exceeds 0.31, so even the first omitted exponential is below 10⁻³⁰⁰. Maximum absolute errors for 4, 8, 16 and 32 cells, quartering the step each doubling, are 0.13537, 0.03407, 0.00853 and 0.00213 K. This checks the heat operator. It cannot verify the physical phase closure. Additional tests check enthalpy inversion, sensible quadrature, equilibrium, isolation, bad inputs, coefficient provenance, label independence and energy differences below 10⁻⁶ J/m² at the sampled endpoints. Reference comparisons use 10⁻¹¹ relative or 10⁻⁹ absolute tolerance in printed units.

### What changes the result?

At 180 s, 16 layers and 50 ms, first and last centres reach 32.470 and 21.008 °C. Mean progress is 0.45168, total heat absorbed 262.63 kJ/m² and input flux 934.26 W/m². A matched 20 mm radius disk with identical one-dimensional boundary conditions would require about 330 J. This scaling omits lateral conduction and any pan temperature drop.

| Test at 180 s | Mean progress | Interpretation |
|---|---:|---|
| 4 / 8 / 16 / 32 / 64 layers at 3.125 ms | 0.44010 / 0.45190 / 0.45166 / 0.45239 / 0.45251 | Non-monotone. At 8 layers progress happens to look better than at 16 while absorbed energy is worse. |
| 100 / 50 / 25 / 12.5 ms, 16 layers | 0.45170 / 0.45168 / 0.45167 / 0.45167 | Time effects are small in this comparison. |
| Contact 100 / 400 W/(m² K) | 0.34290 / 0.52164 | Assumed factor of two either way dominates the numerical shifts. |
| Start at 12 / 20 °C | 0.41160 / 0.46676 | Both assume the entire latent budget remains. |
| Liquid k, lower / higher printed limit | 0.42427 / 0.47628 | One coefficient at a time. |
| Latent budget, lower / higher printed limit | 0.48109 / 0.42679 | All other settings fixed. |
| First / 200-cycle DSC budget | 0.40581 / 0.48109 | Tests the budget alone. No cycle kinetics inferred. |
| Front-loaded / back-loaded progression | 0.45911 / 0.43549 | b = −1 and +1. Shapes are assumed. |

The local interpretation is especially fragile. At 22.85 °C the same initial temperature, phase endpoints, latent heat and single-phase capacities permit **34.10, 60.54 or 86.97 kJ/kg** of incremental enthalpy for the three assumed shapes. A temperature measurement alone cannot resolve that ambiguity. Requiring optical clarity as an endpoint instead of using the opaque-liquid observation shifts the default mean to 0.43443. None of these parameter sweeps is a confidence interval.

## Additional measured constraints and failed transfers

The following tests operate on published summaries. They are exploratory comparisons, with no blind validation set. Where both spreads and endpoints are available the script varies each estimate independently by its printed spread and checks every corner. The resulting extrema apply to the chosen arithmetic box. They carry no probability.

* **Butter and clarified butter.** [Brożek et al. (2022), composition and Table 3](https://doi.org/10.31883/pjfns/155838) pair sweet-cream butter with the fat separated from it. For cycle II, suppose each reported joule per gram refers to original sample mass and clarification leaves an unchanged fat. Multiply the clarified high-melting event by the whole butter's fat fraction. The reported whole event exceeds that prediction by **2.13 J/g**, with +1.09 to +3.17 across one-SD corners. This tests a conditional dilution rule. Confirm reporting basis, partial peak integration and processing effects before assigning a physical cause. The clarified high-event onset shifts by −1.20 K between cycles. Ice obscures the earlier whole-butter events. Preserve the 82.525 ms historical safeguard.
* **Lard and cocoa butter.** [Azir et al. (2017), sections 2 and 3.3](https://doi.org/10.3390/foods6110098) report both pure heats and mixture results. Using the mass basis in methods, measured minus linearly mixed heat is −1.71 J/g at 1% lard and +2.905 J/g at 30%. The abstract describes volume fractions. To rescue exact linearity by changing units, invert the pure-heat line for the required mass fraction y and use ρ_lard/ρ_cocoa = y(1−v)/[v(1−y)] for volume fraction v. The two endpoints require **4.13 and 0.774**. A single conversion cannot fit both central values. Replicate uncertainty, peak assignment and history could contribute. This does not identify a nonideal mixing law.
* **Duck.** [Baechle et al. (2025), Table IV](https://doi.org/10.1063/5.0255813) permit a local smoothness check. Using readings at 5 and 25 °C to interpolate the omitted 15 °C gives a solid signal **5.85 percentage points too high**. Even the spread corners give 1.05–10.65 points too high. Extending the 5–15 °C decline to 25 °C predicts −6.4%. Reject the extension. Zero clipping would obscure the error. The mechanical samples in this paper are pâté, a different material.
* **Beef and chicken.** [Lessona et al. (2026), Table 5 and scattering comparison](https://doi.org/10.1002/mnfr.70485) give two chicken fractions whose highest heating peaks fall 0.8 K above and 14 K below the same beef comparator. No uncertainty on that 0.8 K difference is inferred. The static and sheared preparations also give different pathways to the β′ structure. This warrants recording both fraction and processing history, not whole-animal extrapolation. All chicken safeguards remain.
* **Ghee.** In [Changade et al. (2006), Table 2](https://arccarticles.s3.amazonaws.com/webArticle/articles/jdfhs252005.pdf), the cow-minus-buffalo difference in liquid portion changes from 30.7 percentage points in the control to 0.7 under the ripened cream method. The assay temperature is unresolved. Do not substitute this quantity for liquid fraction. Cow viscosity summaries conflict between abstract and body.
* **Goose and lard.** Returning to [Soós et al. (2014), Table 1 and section 2.3](https://doi.org/10.1556/AAlim.43.2014.4.12), the two fats differ by only 0.4 percentage point in palmitic acid but by 6.0 in stearic acid. The near-match in the first marker coexists with very different approximate times to plateau in a 5 °C bath, around 35 versus 10 min. This cannot isolate the effect of the second marker. The test includes cooling lag.

## Next physical comparison

Use one identified oil lot with split, identically conditioned aliquots. Record dimensions and mass separately. Measure calorimetry at multiple heating rates over the actual starting interval with a sensible baseline, plus independent solid-fat signal, conductivity, density, phase history and the real heater boundary. Check for stratification. Do not equate clearing, local phase, mobility and collector yield. Calibrate heat loss and contact using inert reference layers of different known thickness. Keep probe locations and volume averaging fixed while changing numerical resolution. Reserve a second layer thickness, a heat pulse and a new lot for assessment. Compare cumulative joules and independently measured temperatures before adding outlet flow or deformation. No physical trials were undertaken.

AI-assisted implementation and analysis. Published facts retain attribution in the source register. Code and original outputs follow this repository's licence.
