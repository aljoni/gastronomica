# Lipids III · What does shape retention measure?

A Halloumi-type cylinder can lose height, soften in a shear test and leave a lipid stain. Those three readings answer different questions. A fourth, the force needed to compress a **cooled** fried sample, need not even change in the same direction as the modulus of hot curd. This study tests candidate explanations against assay data. It adds no rule to Core or the kitchen.

Reproduce with `python3 -IB research/lipids-iii/halloumi.py` from the repository root. The JSON is **DERIVED** from reported measurements and fits. No new physical observations. No interaction with a display, heater or ingredient catalogue.

## H1 · Does the Cheddar constitutive form transfer?

[Zhao et al., Food Chemistry X 32, 103341 (2025), §§2.5–2.7, Tables 2 and 4, Figs. 4–7](https://doi.org/10.1016/j.fochx.2025.103341) · [open paper](https://pmc.ncbi.nlm.nih.gov/articles/PMC12719201/)

**Material and history.** Cow-milk Halloumi-type cheeses prepared under differing acidification conditions. The starting pH groups are experiment labels. They do not select a constitutive law. The pH 6.53 treatment used no starter. The 5.33 and 4.40 treatments also differed in starter dose, incubation temperature and time. Composition and calcium retention varied. Use the group comparisons for hypothesis testing only. Do not assume correspondence to any other commercial Halloumi.

**FITTED** · Parallel plates, reported PP25 probe and 2 mm gap, 25 °C, strain amplitude 0.001, cyclic frequency 0.1–100 Hz. [halloumi.py](halloumi.py) records the dimensionless storage and loss power-law exponents and reported SDs for all eight groups in Table 4 (three replicates). The paper describes cutting 10 × 10 × 3 mm pieces and trimming to the probe. How the full plate was covered is unclear. Obtain geometry, slip and torque records before reusing absolute moduli. A separate 1 Hz ramp from 25 to 90 °C at 5 K/min showed declining storage and loss moduli and a loss-tangent maximum around 66 °C. That observation gives no instantaneous collapse criterion.

The earlier [Cheddar benchmark](../lipids/Rendering-and-cheese.md) uses a fractional element for 55 °C creep. Ask whether this **one-element form**, even allowing newly fitted constants, can reproduce both Halloumi-type slopes. For harmonic strain, the spring-pot law gives G* = V(iω)^α, with V in Pa s^α and 0 < α < 1. Thus G′ and G″ have the same log-frequency slope α and tan δ = G″/G′ = tan(πα/2) is constant. See [Bonfanti et al., Soft Matter (2020), Fig. 6](https://doi.org/10.1039/D0SM00354A) and [the Cheddar study](https://doi.org/10.1016/j.jfoodeng.2024.112450). The prior Cheddar exponent of 0.73 serves only as a numerical equal-slope control.

**DERIVED test.** Assuming the reported fits G′ ∝ f^p and G″ ∝ f^q over the reported band, the ratio of high-frequency to low-frequency loss tangent is R = (100/0.1)^(q−p). Prefactors and the conversion between Hz and rad/s cancel. This statistic requires no absolute stress calibration. For normalised endpoints 1 and R the best constant under symmetric multiplicative error is √R, by equalising the endpoint factors. The resulting minimum worst factor is max(√R, 1/√R). This is a bound on matching the fitted loss tangent, independent of the modulus scale. It does not quantify errors on individual raw data.

| pH | R from fitted means | R sensitivity | Minimum worst factor |
|---|---:|---:|---:|
| 6.53 | 0.735 | 0.653–0.828 | 1.167 |
| 5.97 | 0.653 | 0.606–0.704 | 1.238 |
| 5.33 | 0.819 | 0.698–0.961 | 1.105 |
| 4.69 | 0.979 | 0.920–1.041 | 1.011 |
| 4.40 | 0.876 | 0.768–0.999 | 1.069 |

All eight central fits depart from a constant tangent. Only the 4.69 treatment includes R=1 when both exponents vary independently by one printed SD plus 0.0001 each to cover rounding of the mean and SD. The 4.40 case is borderline. These boxes have no confidence coverage or covariance model. Overlap is only a necessary condition, since phase level must also match. We cannot reject a model statistically from these summaries. Twenty-five frequencies per fit check the ratio and minimax bound. Reversed bands, invalid slopes and extrapolation are rejected.

A straight extension of the Cheddar element would discard the frequency dependence in these fits. Nor should one simply paste the two independent power laws into a time integrator. A candidate relaxation spectrum must jointly represent storage, loss and recovery with dissipative parameters over the required history. [Lipids II Mozzarella](../lipids-ii/Cheese.md) retains the separate 40/60 °C and large transfer-error results. No conversion of one cheese's coefficients into another's is attempted.

## H2 · Height, collection and mass closure

**MEASURED** · Same H1 publication and treatment groups, different tests. Nominal cylinders 12 mm in diameter and 10 mm high, heated on filter paper at 105 °C for one hour. Final height read after cooling to 25 °C. The pH 6.53, 5.33, 4.69 and 4.40 heights were 8.7, 5.5, 8.8 and 8.9 mm respectively. These correspond to 13%, 45%, 12% and 11% net height loss. Uncertainty on those specific readings is unavailable here. Neither the core temperature nor the history of height during heating is established by those endpoints.

**DERIVED geometry check.** For an ideal cylinder, at 5.5 mm height a fixed footprint would retain 55% of the initial volume. A fixed volume instead requires a 16.18 mm diameter. These hypothetical reconstructions agree exactly on height. Neither is a prediction. Record footprint, thickness profile, mass, density and water balance to separate spreading, shrinkage and pore changes.

**Two discrepancies preserved.**

* The reported largest oil-circle diameter at pH 5.48 is 95.3 mm. The stated paper diameter is 90 mm and four directional diameters were averaged. Under a literal single-disc reading this exceeds the substrate. Clarify the apparatus or reporting convention. The minimum 74.6 mm stain at pH 4.40 also has no mass calibration. Oil uptake by paper depends on time, wetting, pore size and viscosity. No stain was converted into released kilograms.
* Table 2 at pH 4.69 reports protein 21.66 ± 0.63, fat 26.20 ± 0.18 and moisture 53.24 ± 0.29 percent by mass (mean ± SD, three replicates). These means total 101.10% before other solids. The minimum under half-last-digit rounding alone is 101.085%. Independent analytical uncertainties or basis differences may contribute. Raw paired observations, measurement basis and closure uncertainties are needed. No renormalisation or negative constituent was introduced.

## H3 · Immersion frying and subsequent strength

[Erim Köse, Processes 14, 39 (2026), §§2.1–2.5, Fig. 3A and accompanying text](https://doi.org/10.3390/pr14010039). **MEASURED** · Separate cow-milk cheese prepared without starter, scalded in whey at 90 °C for 30 min, held in 14% salted whey for a day. Cubes of 20 mm edge in sunflower oil, triplicate frying experiments. After draining one minute, blotting and cooling, compression at 25 °C with a 25.4 mm probe, twice to 10 mm at 1 mm/s. The instrument's printed hardness unit is g. It is a load reading, neither mass loss nor a stress in Pa. No endpoint error bars are assumed from the printed precision.

| Bath °C | Unfried | After 8 min | Instrument units |
|---|---:|---:|---|
| 140 | 2597.471 | 4799.280 | g |
| 150 | 2597.471 | 5026.650 | g |
| 160 | 2597.471 | 5256.719 | g |

**Internal comparison.** Fit only the outer temperatures. Linear interpolation of the eight-minute reading gives 5028.00 g at 150 °C. Interpolating log[(H₈−H₀)/8] linearly in inverse absolute bath temperature with rates expressed in g/min gives 5022.62 g. Errors on the omitted middle mean are +1.35 and −4.03 g. These are illustrative endpoint interpolants, separate from the authors' time-series regression. The middle value was available during study design. No independent test batch, parameter precision or support for extrapolation is implied. A single cooled endpoint cannot establish a thermal activation law, hot yielding or crack initiation. Bath temperature cannot replace measured interior temperature.

## What a matched comparison must resolve

[Combined magnetic resonance and rheology during heating of Mozzarella and two Cheddars](https://doi.org/10.1016/j.jfoodeng.2014.10.026) identified temperature-dependent component mobility and structural changes. A larger mobile water population can coexist with retained liquid. Protein-network relaxation, fat melting, oil escape, water transport and mechanical failure require separate observations.

1. Use matched cuts within each lot and multiple lots of each cheese. Block by age, processing and orientation. Characterise protein, fat, water, salt, pH and calcium partition before heating. Verify compositional closure with uncertainty. Prescribe matched thermal **histories within specimens** and log both faces and interior. Record dimensions, mass and separated phases through heating and cooling.
2. On parallel samples collect frequency sweeps and constant-load recovery at several temperatures with independent slip checks. Fit a positive spectrum to a subset, then reserve another frequency band and a loading history. Test gravity slump at multiple thicknesses with measured normal and tangential loads before extending linear rheology to motion.
3. In a controlled laboratory immersion study independently distinguish bath oil entering the cheese from dairy oil leaving it using validated analyte markers, retained mass, bath sampling and a separate aqueous and evaporative balance. Measure crust and interior separately, both hot and cooled. Report film and deposit losses. No bath-to-cheese flux follows from a single final weight.
4. Measure load and local cross-section through extension at controlled velocities. Identify grip slip, necking, fracture and detached fat separately. Keep one lot and speed unseen through model selection. No evidence here supports simulated strings, collapse or fracture.
