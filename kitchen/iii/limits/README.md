# Which measurements could separate the transport mechanisms?

**Melting** would be easier to diagnose by recording *when half the ice remains*, alongside its disappearance. Even after matching both the disappearance time and the final temperature, three heat-transfer assumptions give half-melt times from 46 to 121 s. **Hydration** needs independent geometry and spatially resolved water measurements on the same population. Two idealised specimens can share an average uptake delay while their centre delays differ by more than two hours.

These are analytical comparisons for designing measurements. Neither assigns a new material coefficient to Core. The original [thermal contact](../../ii/phase/README.md) and [independent seed comparison](../../ii/seed/README.md) remain the historical references.

From the repository root with Python 3.9+, use a fresh destination.

~~~sh
python3 -B kitchen/iii/limits/run.py ../transport-check
~~~

[The check](run.py) verifies the two published input digests, then writes ice.csv, seed.csv, inverse.csv and mesh.csv. Its only inputs outside this folder are the Phase II [timing](../../ii/reference/phase/timing.csv) and [challenge scores](../../ii/reference/seed/scores.csv). No network or model fitting is needed to reproduce it.

## Ice · one heat budget, several time courses

Take the previous insulated pair with M = 0.200 kg of liquid at U = 70.00466753 °C after preheat and I = 0.040 kg of ice at V = −12 °C. Use c = 4180 J/(kg K) for water, d = 2060 J/(kg K) for ice and L = 333600 J/kg for fusion. The net heat relative to ice and liquid at 0 °C before paying for fusion is cMU + dIV. It could melt q = (cMU + dIV)/L kg, greater than I. Final liquid temperature is L(q − I)/[c(M + I)] = **44.0501 °C**, independent of the conductance history for these three cases.

During uniform warm-up the total conductance is G₀. At fusion onset, let f be the fraction of original ice mass melted. Maintain the Phase II sharp 0 °C interface and transfer all meltwater to the liquid. Its temperature is T = L(q − If)/[c(M + If)]. The model then gives L I df/dt = G₀ (1 − f)ᵅ T. The exponent varies the geometry or film assumption.

| Model during fusion | α | Disappearance at G₀ = 1 W/K | G₀ matching 256.77 s | Half melted at matched disappearance |
|---|---:|---:|---:|---:|
| Constant total conductance | 0 | 256.77 s | 1.000 W/K | 121.45 s |
| Radial conduction limit | 1/3 | 395.58 s | 1.541 W/K | 86.90 s |
| Constant film coefficient, shrinking sphere | 2/3 | 830.67 s | 3.235 W/K | 45.85 s |

For a self-similar sphere, radius scales as remaining mass to the power 1/3. At constant film coefficient, conductance scales as area. In the radial conduction limit, integrating heat flow through stationary liquid from radius r to infinity gives resistance 1/(4πkr) for liquid conductivity k. Hence G scales with r. This last comparison borrows only that exponent. A finite well-mixed bath with changing bulk temperature does not literally extend to infinity. The three exponents bracket hypotheses in this calculation. They are no physical bounds on the actual flow. The right two columns deliberately rescale G₀ to match one **computed** endpoint across models. This confounding test uses no measured input to fit a rate.

**Independent timing check.** Divide elapsed fusion time by cI/G₀ and substitute remaining mass fraction z = 1 − f. Integrate [(M + q)/(q − I + Iz) − 1] z⁻ᵅ from 1 − f to 1. For this case I/(q − I) < 1, so a geometric series in −Iz/(q − I) integrates term by term. The full duration includes the [warm-up interval](../../ii/phase/README.md#derivation-and-reproducible-inputs). Calculations using 32 and 64 terms agree to within 10⁻⁹ s at 1 W/K. Separate Simpson quadrature in radius with 2048 intervals agrees within 10⁻⁸ s for all three exponents at each recorded melt milestone. The constant-conductance control also agrees with the analytical logarithm. Both historical times agree with the earlier independent radius quadrature within its printed precision. Models with α ≥ 1 would have a divergent completion integral under these assumptions.

**Discriminating observation.** In this ideal pair 20 g remaining ice corresponds to 55.31 °C liquid. Measure remaining ice independently through calibrated multi-view volume or buoyancy-corrected weight. Record temperature at multiple liquid positions, initial ice temperature gradients, heat leaks, vessel capacity, imposed flow and fragmentation. Compare t₅₀/t₁₀₀ from immersion, which cancels G₀ here. Also report t₉₀ because the last remnant can be hard to detect. [Vanier and Tien](https://doi.org/10.1002/aic.690160116) used apparent weight and [Iguchi et al.](https://www.jstage.jst.go.jp/article/isijinternational1989/29/8/29_8_658/_pdf) used video and local changes of radius in jet flow. Their geometries and flows differ from the finite pair. Phase II's single-sphere initial Biot estimate is already 0.547 at 1 W/K. Treat the uniform warm-up and the higher conductance matches with particular caution. Neither these timings nor the earlier heat-only butter partition supports a direct multiphase addition to sauce.

## Seeds · an observable beyond mass

The [Phase II grid](../../ii/reference/seed/scores.csv) still shows a serious transfer failure. For the shell selected on the 16 °C UK equation, nominal mean absolute errors on the separate Ohio data are 32.80 and 23.25 g per 100 g initial dry solids at 24 and 55 °C. All 15 size and activation combinations at 24 °C miss all six reading bands. At 55 °C each misses at least five. These are retrospective challenges with approximate readings. No new coefficient uses those points.

### What a second spatial observation can and cannot identify

For a tractable diagnostic of the [radial model](../../../engine/core/src/main/java/org/gastronomica/Immersion.java), suppress swelling in transport distances, leaching and gradients of temperature. Take constant surface water activity, a uniform starting concentration and equal storage factors in both regions. Let u be local moisture deficit divided by initial deficit. Its value starts at one, tends to zero and is zero on the wetted exterior for positive time. Inside a fixed sphere of radius R impose continuity of u and flux at the coat boundary aR. Diffusivity D is Dᵢ inside and Dₛ in the shell.

The integral τ(r) = ∫₀^∞ u(r,t) dt is the area under the local deficit curve in seconds. It measures mean uptake delay. Integrating the radial diffusion equation gives (r²Dτ′)′ = −r², hence τ′ = −r/(3D) by centre symmetry. Integrating to the exterior, and then averaging over volume, gives

~~~text
τcentre = R²/6  [a²/Dᵢ + (1 − a²)/Dₛ]
τmean   = R²/15 [a⁵/Dᵢ + (1 − a⁵)/Dₛ]
~~~

With known R and a, the two linear equations in inverse diffusivities have determinant a² − a⁵ after scaling. This vanishes at a = 0 or 1. Thin coats make resolution of the shell term sensitive to thickness. Unknown external film resistance adds a further delay to both observations. The inverse calculation here assumes that resistance negligible.

* **Equal mean only.** In seed.csv the artificial two-region control borrows the previous 16 °C fitted diffusivities and nominal radius 3.38608 mm and coat 59 µm. Its delay at the centre is 8069 s. A uniform D chosen solely to match the 6268 s mean gives 15670 s at the centre. Matching one integral does not imply equal full uptake curves.
* **Equal mean and centre.** Halving R and shell thickness and dividing both diffusivities by four preserves both delays exactly. Measure length independently even if imaging reveals centre progress. Do not substitute a bulk bed density for individual seed volume.
* **Conditioning.** inverse.csv perturbs each synthetic delay by −5%, zero or +5%, and varies assumed coat thickness over 57.2, 59 and 60.8 µm. The two outside values are optical means for two other navy lines in [Lischynski and Bett, Table 2](https://usurj.journals.usask.ca/article/download/884/592#page=6). The resulting Dᵢ spans 0.692–1.806 times its original value and Dₛ spans 0.848–1.203. These are design stresses. They carry no probability or confidence level.
* **Numerical check.** Integrate shell mass balance over the full transient. Cumulative outward deficit through each face equals its enclosed initial deficit. Applying half-cell resistances to those face fluxes gives an independent finite-volume estimate. An initial test incorrectly demanded monotonic improvement of the centre point with refinement. The trapezoidal sum integrates the piecewise linear r/(3D) exactly on this aligned grid. It now has a 10⁻¹² relative equality check. For convergence we compare the first cell with its exact volume average τcentre − Δr²/(10Dᵢ), and the whole specimen with τmean. In mesh.csv the latter relative error falls from 0.00428 for 8+2 cells to 0.00000419 for 256+64 cells. These checks apply to the fixed limit only.

### Independent measurements

[Agbo et al.](https://digitalcommons.usu.edu/foodmicrostructure/vol6/iss1/12/) observed differences in micropyle openness, coat pores and hydration between a navy cultivar and related bean strains. [Kikuchi et al., Fig. 3](https://doi.org/10.1093/aob/mcl145) followed water entering a kidney bean at the lens. [Bassinello et al., pp. 69–70](https://www.alice.cnptia.embrapa.br/alice/bitstream/doc/211215/1/BIC200304.pdf) found limited differentiation among individual blocked entry sites in two other cultivars. Different anatomical paths can defeat the same radial approximation. None supplies the missing paired time series on the two study lots.

For a future test, measure counts, individual volumes, axis lengths, coat thickness distribution and starting dry solids on matched samples. Acquire calibrated moisture profiles through the centre and around the hilum alongside blotted gain corrected for leaching. [Mikac et al.](https://pubmed.ncbi.nlm.nih.gov/25499029/) demonstrate why different water mobilities require complementary imaging. Independently verify equilibrium and quantify the unobserved integral tail. Check for directional fronts and varying dimensions before using the spherical inversion. Test stirring variation to reveal external resistance. Reserve another lot in advance to challenge the results. Structural setting, pectin and compression force require distinct measurements. A passive acid marker in the covered bath cannot establish pH, tenderness or the effect of tomato on softening.

Experimental research only. No food safety or suitability assessment. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
