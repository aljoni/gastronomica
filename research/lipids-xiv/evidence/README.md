# Into the Pan · evidence register

**Which part of an experiment has actually been tested?** Cutting a cold specimen, imposing a sustained load, separating oil and tracking a film edge probe different mechanisms. The tests below expose practical limits on substituting one measurement for another. No score calibrates the synthetic pan, demonstrates whole-butter drainage or qualifies the historical **82.525 ms** boundary for extension. Hydraulic pressure, capillary suction and shear yield each need their own observations.

[Mechanical response, collection and cooling](Structure.md) · [Measurements to separate the mechanisms](Experiment.md) · [Original comparisons](PLAN.md) · [Release comparison](RELEASE-PLAN.md) · [Creep comparison](CREEP-PLAN.md)

The plans were written before extracting the corresponding new numerical points. They record previously known trends. This is retrospective analysis of published means and fitted parameters. Assessment values were withheld from fitting. Neither replication with fresh specimens nor independent physical validation has occurred. No physical coefficients for the synthetic pan were estimated here. Retain separate assumption labels in any experiment that uses nominally similar numbers.

## P1 · a heated film can expose a dry patch

[Fedorchenko and Hrubý (2021), §II, Eq. 1, Table I and Figs. 1–2](https://doi.org/10.1063/5.0035547) reported a dry region opening in an initially continuous sunflower oil film on a ceramic-reinforced nonstick frying pan heated from below. The reported rim speed at formation was **55 mm/s**. The calculation below checks their *propagation* estimate. It does not predict where or when a hole nucleates.

| Input at the onset | Value | Status |
|---|---:|---|
| Temperature | 120 °C | Reported setup, spatial profile unresolved here |
| Film thickness h | 1.5 mm | Nominal value |
| Density ρ | 857 kg/m³ | Property from the authors’ cited reference |
| Liquid surface tension γ | 26.6 mN/m | Likewise |
| Angle θ | 30° | Tabulated input, independence from rim observation unverified |

The supported-film estimate balances a force per rim length with momentum flux per length. Using SI units, V = √[γ(1−cos θ)/(ρh)] gives **52.652 mm/s**, −4.27% relative to observation. Rounding V to 53 first gives the paper's approximately 3.6% difference. The capillary length √[γ/(ρg)] is 1.78 mm at g = 9.80665 m/s². This is a *scale*, not a measured spreading distance. An angle of 31.37° would match the observed speed exactly if the remaining inputs and equation were exact. That inverse fit is circular as a test.

A hypothetical 25° to 35° changes V from 44.03 to 61.17 mm/s. Decreasing or increasing h by 10% at fixed angle gives 55.50 or 50.20 mm/s respectively. These perturbations describe sensitivity. No replicate uncertainty, moisture, dynamic angle or critical rupture criterion could be recovered here. One agreement on a pre-existing rim gives little leverage to identify the physics.

**Discriminator for the pan.** On a level support, uniform thickness and no initial motion, a gravity-only lubrication law q = −ρg h³ ∇h/(3μ) gives zero interior flux, even with spatially variable positive viscosity. Thermal gradients can instead introduce tangential stress ∇γ and a flux term h²∇γ/(2μ) in a no-slip, small-slope, inertia-free layer. The signs follow from integrating μu″ = ∇p with u(0) = 0 and μu′(h) = ∇γ. This derivation assumes a continuous film and neglects gas shear. It cannot by itself resolve dry contact, finite-inertia retraction or film rupture. The measured speed is not a benchmark for the first wetting of an initially dry support. A heated spot opening in an already wet sheet is a separate challenge. Test the zero-flux limit before considering a temperature-driven mechanism.

## P2 · holding viscosity fixed can dominate numerical error

[Sahasrabudhe et al., Tables 4 and 6](https://doi.org/10.1080/10942912.2017.1360905) studied commercial canola, corn, extra-virgin olive, peanut and soybean oils. For dynamic viscosity they used a temperature-controlled Brookfield spindle with five-minute holds and checked speed dependence. For tension they used pendant drops in air with two measurement systems. Each table reports means and SD with n ≥ 3. Use Table 6's room value at nominal 22 ± 1 °C and Table 4's room values at nominal 23 °C (±0 and ±1 in print). The methods and table headings differ slightly at room temperature. Dynamic viscosity follows the text and figure in mPa s, despite the anomalous dimension in the indexed table header. Use means from the tables, avoiding graph estimates and model curves. The assessment used the journal's indexed PDF tables. Recheck against the original typeset tables before any parameterisation. Two canola property values were previously discussed in Lipids XII.

For each oil and property use only the two endpoints for the fit. The upper endpoint is 180 °C for olive and 200 °C otherwise. Reserve the remaining 39 oil–temperature combinations (40 °C up in 20 °C steps, seven points for olive and eight per other oil). Weight observations equally. Here x = (T−T₀)/(T₁−T₀) and u = x(T₁+273.15)/(T+273.15) for Celsius readings. A linear estimate interpolates the property using x. The reciprocal-temperature estimate interpolates log₁₀ μ using u. The latter is an empirical two-endpoint approximation, not an independent kinetic measurement.

| Dynamic viscosity | Mean log₁₀ error | RMS log₁₀ error | RMS outer limits | Worst factor |
|---|---:|---:|---:|---:|
| Cold value throughout | +0.87069 | 0.93375 | 0.90284–0.96657 | 23.290 |
| Linear in T | +0.53333 | 0.55559 | 0.52281–0.59032 | 5.563 |
| Log linear in reciprocal K | +0.08812 | 0.09449 | 0.05846–0.13818 | 1.390 |

Errors are log₁₀(predicted/observed). Even the last rule biases high in all five oil averages. At fixed thickness, pressure gradient and density, a high viscosity biases a Newtonian gravity flux low by the reciprocal factor. This exercise does not quantify errors of the synthetic liquid. A crystalline network or water-in-oil emulsion is outside this test.

| Air–oil tension | Bias in mN/m | RMS in mN/m | RMS outer limits in mN/m |
|---|---:|---:|---:|
| KRÜSS cold fixed | +4.282 | 4.891 | 4.626–5.169 |
| KRÜSS linear | −0.253 | 0.364 | 0.185–0.654 |
| ramé-hart cold fixed | +6.000 | 6.745 | 6.618–6.873 |
| ramé-hart linear | +0.292 | 0.384 | 0.280–0.510 |
| ramé-hart minus KRÜSS, 49 pairs including endpoints | −1.449 | 1.947 | 1.770–2.136 |

The protocol-to-protocol discrepancy exceeds the interpolation errors. A close fit to one protocol cannot establish the accuracy of a capillary boundary condition. Treat these as paired nominal temperatures. Possible differences include actual temperature, drop generation, analysis and calibration. There is no ground-truth instrument here.

## P3 · what transfers between oil and atmosphere?

[Aydar et al. (2016), §2, Table 2](https://doi.org/10.1016/j.lwt.2015.08.022) measured apparent equilibrium angles on cleaned 26 × 7 mm PTFE pieces by sessile drop. Separate retail canola and extra-virgin olive oils, 22-gauge needle, one-minute stability check, n ≥ 4 drops per condition. Use common temperatures only. In air start at nominal 23 °C then 40–180 °C. Steam measurements begin at 110 °C without a matching canola-air reading, so begin at 120 °C, test 140 °C upwards in 20 °C steps. Use the tabulated means. No figure digitisation needed.

Compare a fixed target reading at the lowest common temperature, an estimate adding the measured change in canola-air angle to that reading, and direct use of the canola-air angle at the test temperature. Table entries show **bias / RMS** in degrees. All signed errors are prediction less measurement.

| Target | Reserved n | Fixed | Transfer change | Transfer angle |
|---|---:|---:|---:|---:|
| Olive in air | 8 | +20.175 / 22.555 | +4.450 / 4.948 | +0.850 / 2.324 |
| Canola in steam | 4 | +8.100 / 8.904 | −0.175 / 0.415 | −0.075 / 0.384 |
| Olive in steam | 3 | +7.867 / 8.521 | +1.367 / 1.678 | +3.267 / 3.409 |

For olive in air, adjusting by the initial offset **worsens** nominal RMS. The transferred change misses at 180 °C by +7.7°. For olive in steam the adjustment reduces nominal RMS. For canola in steam both direct and change RMS outer ranges include zero in the marginal one-SD calculation below. The smaller RMS here does not prove equality of atmospheres. The different temperature ranges also limit comparisons. A measured equilibrium angle gives neither the advancing and receding limits nor a moving-line friction, a pinning criterion, or an angle for solidifying milk fat on metal.

**Uncertainty convention for P2–3.** Independently perturb every reading by one printed SD. Monotonicity in each positive argument places each residual's extrema at corners. The RMS of the smallest and largest possible *absolute* errors by row gives conservative outer limits. Shared calibration readings can make joint attainment impossible. This is sensitivity to dispersion, not a confidence interval. Zero SD after rounding does not imply zero uncertainty. No correction for composition, thermal degradation, thermometer bias, repeated-sample dependence or covariance.

## Reproduce the comparisons

Use Python 3.9+ in this directory. Tested with Python 3.9.6, ImageMagick 7.1.2-35 and Ghostscript 10.08.0. The smoke tests and the rim calculation require no downloads. The measurements are local inputs, with no journal tables, figures or third-party datasets bundled.

```sh
python3 -IB check.py -v
python3 -IB film.py
python3 -IB contrasts.py units
python3 -IB compare.py < readings.csv > scores.json
python3 -IB contrasts.py creep < creep.csv
magick ao5c05563_0001.jpg -depth 8 rgb:- | python3 -IB contrasts.py jar
```

* For P2–3 give one UTF-8 CSV with header `series,T_C,mean,sd`. Transcribe *all* available table cells for `mu`, `kruss` and `rame` from Tables 6, 4 first instrument and 4 second instrument, and for `air` and `steam` from Table 2. Use series names such as `mu/peanut` and `air/canola`. Property oil suffixes are `canola,corn,olive,peanut,soy`, angles only `canola,olive`. Nominal temperature grids as above, plus canola angles at 200 °C and both steam angles at 110 °C. Omit unreported olive values at 200 °C. Require 177 rows, excluding the header. Output includes the individual signed errors and all per-oil scores.
* For the other two transcriptions and the stress check see [Structure](Structure.md). ImageMagick is optional for the jar comparison. The four-marker units check runs offline. Use the original figures for independent verification. A helper can check arithmetic and grid coverage but cannot detect a swapped table entry with valid units.

Prepared with AI assistance. Published studies retain their original rights. The derived scores, perturbations and proposed experiments here are new analyses. See source attributions and figure-specific licensing in [Structure](Structure.md).
