# Why did the coat model miss the second lot?

**The fitted barrier still underestimates every 24 °C sample across the entire tested range of sizes and temperature factors.** At 55 °C, the range of predictions at each sampling time overlaps the corresponding graph reading. Every individual parameter pair still misses at least five of the six approximate reading intervals. Choosing a different pair for each measurement would give a misleading impression of agreement.

Keep all [Phase I alternatives](../../Haricot.md). We cannot identify a portable intrinsic coat permeability from these weights. The integrated kitchen should continue to record the exact transport law used, without assigning a tenderness score to a sauce history.

## Reproduce the comparison

Run from the source root with Python 3.9+, JDK 21 and a classpath containing the compiled Core. Use the top-level Phase II runner, or provide the earlier results directory and a new output directory.

~~~sh
python3 -B kitchen/ii/seed/run.py NEW_OUTPUT CORE_CLASSPATH PHASE_I_RESULTS
~~~

[The driver](run.py) checks the four SHA-256 values of the archived inputs before running [the Core experiment](SeedChallenge.java). It uses the 234-row calibration grid, prior challenge observations, prior predictions and UK reference curve. These are reproducible from the source root with `python3 -B kitchen/run.py NEW_PHASE_I_RESULTS --only seed`. The new output contains the self-contained **inspect.html**, audit.txt and seven CSVs. No network data are loaded during calculation.

## Calibration is separate from transfer

* The calibration target is the **equation** in [Ghafoor et al., Table 1 and Eqs. 5–10](https://doi.org/10.1016/j.ultsonch.2013.05.016) at 16 °C in water, control only. Phase I evaluated 32 points at 15 min intervals through 8 h. These are repeated evaluations of a single published fit, with an illustrative extended tail. The dry-basis equilibrium used for normalisation, 1.1437 kg/kg, comes from their Fick fit. We have no common raw series demonstrating that each fit used the same equilibrium.
* The ambiguity is large at 60 min. The published Weibull parameterisation gives 0.214 of normalised gain and the first-order expression, with rate 7.70 × 10⁻⁵ s⁻¹, gives 0.242. The complete sphere series at the reported effective diffusivity and transport radius gives 0.625. Neither the better fit to the Weibull expression nor a converged numerical sphere identifies a physical entry path. See calibration.csv and [the original reconstruction](../../seed-evidence.md).
* [Ramaswamy, Fig. 6.2](https://etd.ohiolink.edu/acprod/odb_etd/ws/send_file/send?accession=osu1190122901&disposition=inline#page=136) supplies a separate navy bean lot. The original [graph reading protocol](../../seed-evidence.md#a-second-lot-at-two-bath-temperatures) gives six approximate net blotted weight gains per temperature, with about ±2 g per 100 g initial dry solids reading uncertainty. That band describes the reading process only. It omits biological scatter and protocol uncertainty. No Ohio point was used to choose either fitted coefficient. Both datasets were already known to the researchers so this is a retrospective challenge.
* We repeat the two fitted laws and two controls on a common grid. The effective D₁₆ is 1.72165 × 10⁻¹⁰ m²/s, rescaled to preserve the UK transport time. The fixed and expanding controls use this value directly. The uniform fit multiplies it by 0.707107. The coat fit multiplies the interior by 4 with a 59 µm coat and coat/interior D ratio 0.017783. The fitted coefficients come exclusively from the earlier 16 °C search. The coupled solver continues to exchange native soluble tracer and water with the finite liquid.

| Law | 16 °C RMS, normalised | 24 °C MAE | 55 °C MAE |
|---|---:|---:|---:|
| Fixed transport distances | 0.26740 | 4.59 | 5.04 |
| Expanding distances | 0.14377 | 16.23 | 13.14 |
| Uniform fit, expanding | 0.08780 | 23.63 | 19.46 |
| Coat fit, expanding | 0.02022 | 32.80 | 23.25 |

The right two columns give mean absolute errors in grams per 100 g initial dry solids at the nominal settings. The fixed-distance result here differs slightly from the Phase I 24-cell comparison because all four cases now use the same 48-cell, isothermal protocol. Temperature and species balances are checked at each recorded point. The prior fitted runs agree within 10⁻⁹ g per 100 g at the common observation times. The fixed model uses the reported coefficient without re-estimation against the UK Weibull curve. Its smaller Ohio error cannot erase its poor UK comparison.

## How much can size and activation explain?

A 20 g as-received sample starts at X = 0.136 kg water per kg dry matter, in 40 g of plain water. We integrate for 180 min. Both seed and bath start at the test temperature. There is no external heat flow. Each law uses five alternative counts (50, 87, 93, 100, 200) and three activation energies (18.41, 25.00, 50.18 kJ/mol), varied independently at both temperatures. The narrower count bracket converts 20 g using the unrelated UK mean ± reported mass spread (0.215 ± 0.014 g, rounded counts). The extreme counts are numerical stresses. Actual Ohio dimensions remain unknown. [Activation bounds from other varieties](https://www.scielo.org.mx/scielo.php?lng=en&pid=S2007-78582016000100052&script=sci_abstract) apply to apparent hydration rates. The central value is the original engineering assumption. No probabilities are assigned.

At 24 °C after 30 min the coat fit gives 18.63 nominal and 14.27–30.14 across the entire grid, compared with approximately 57 from the graph. Even the lower reading of 55 exceeds the largest prediction by **24.86 g per 100 g dry**, or **4.38 g for this sample**. Changing the denominator to starting wet mass reduces each prediction. In a mass-only correction even adding back all the possible exported tracer could add at most 1 g per 100 g dry. Neither bookkeeping change can explain the deficit. This does not bound unmodelled changes in uptake caused by leaching, surface water or a different seed preparation.

The 152 runs in trials.csv include 120 factorial conditions, four calibration checks, 12 similarity controls and 16 separate spatial or temporal refinements. We store 15 min samples including time zero. Reference resolution is 48 interior cells with eight extra coat cells where applicable and a 5 s step. With nominal count and activation, doubling the grid alone or changing the step to 1 s alone shifts gain by at most 0.067 and 0.095 g per 100 g respectively at the sampled Ohio times. These are sensitivity checks at the nominal settings. They do not bound the continuum solution over all possible parameters.

The inspector reads the embedded values corresponding to envelopes.csv. That table records signed changes on refinement and both count envelopes. Scores for each fixed parameter pair, including alternative wet-mass denominators and counts outside the reading band, are in scores.csv. The smallest unavoidable pointwise gaps within the **sampled grid** are in disagreement.csv. A zero gap means that the interval between the smallest and largest predictions reaches a reading interval. It does not show that any one calculation matched.

## An exact ambiguity in the experimental design

The radial, isothermal model has a similarity transformation. Replace each sphere by eight spheres of half the original radius while holding total dry mass fixed. Halve the coat thickness where present and divide both diffusivities by four. Total area doubles. Diffusivity divided by path length halves. Each corresponding shell keeps its mass and volume across the population, so all mass conductances, liquid contents and swelling ratios are preserved. A temperature gradient or a separately measured boundary resistance could break the equivalence.

Across all four models and all three temperatures, the sampled mean, centre and exterior X, volume ratio and leached fraction matched to machine precision (similarity.csv). This is a mathematical control. It deliberately changes the particle count and diffusivity together, outside the factorial sweep. Bulk mass alone cannot determine both length and diffusivity. Independent radius, count, coat dimensions and local ingress measurements are needed. [Mikac et al.](https://doi.org/10.1016/j.mri.2014.12.001) motivate testing localised entry before assuming a homogeneous shell. [Siguemoto et al.](https://doi.org/10.1016/j.jfoodeng.2023.111723) provide a reason to distinguish water held by starch from the protein and fibre fraction during cooking. Their material and geometry cannot supply missing measurements for these two lots.

## Separate tests of swelling and softening

We tested the proposed use of swelling as a direct surrogate for softening against an independent red kidney bean study. [Nguyen et al., Eq. 4 and Table 1](https://lirias.kuleuven.be/retrieve/d8ab399e-ac10-4b6e-85bd-4eeac5c5f762#page=34) soaked fresh and aged samples in demineralised water for 16 h at 25 °C, then cooked them in fresh water at 95 °C. Their peak force test compressed one cotyledon to 75% strain after cooling. Whole-bean displacement provided a separate volume endpoint.

For each measured attribute C with its **own** initial and residual values, the fraction of the fitted change completed is (C(t) − C₀)/(C∞ − C₀) = 1 − exp(−kt). The following are calculations from their reported fits. They are neither raw observations nor predictions for the integrated bath.

| Red kidney sample | k force, min⁻¹ | k volume, min⁻¹ | Progress of softening at 30 min | Progress of swelling at 30 min |
|---|---:|---:|---:|---:|
| Fresh | 0.037 ± 0.002 | 0.015 ± 0.002 | 0.670 | 0.362 |
| Aged | 0.020 ± 0.001 | 0.027 ± 0.007 | 0.451 | 0.555 |

At 30 min the fresh sample has a 0.308 difference in normalised progress. Moving the rates in opposite directions by one reported standard error gives 0.251 to 0.367. The aged sample instead spans −0.205 to 0.016. These corners in texture.csv are sensitivity examples with unknown covariance. They are not confidence intervals. The fresh curves already contradict a single interchangeable fraction for these two observables. A decline in force and an increase in volume could still share some physical causes.

[The microscopy](https://doi.org/10.1016/j.foodres.2024.114098) distinguishes starch granule swelling, cellular expansion and later separation of cells as the wall and middle lamella change. The reported association between hardness and intercellular space has p = 0.07. It cannot identify a unique wall mechanism. No transfer of these mechanical rates to intact navy beans in tomato is justified. Keep acid-equivalent transport, buffered pH, calcium chemistry, starch conversion and compression separate. The [prior ion and pH controls](../../texture-evidence.md) remain important. Measure those quantities on matched lots with recorded storage history, repeat across soaking regimes, and reserve another lot before fitting a predictive model.

Research software. These simulations cannot assess food safety or suitability for consumption. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
