# Does a residual strain prove permanent deformation?

[Pre-extraction protocol](WORKING-PLAN.md) · [Viscosity contrast](compare.py) · [Delay test](delay.py) · [Home](README.md)

**No.** A specimen can look permanently changed during a finite wait even with entirely recoverable internal modes. But a known amount of delayed compliance also places an upper bound on that explanation. Keep the load, waiting time and subsequent force response alongside the apparent geometry.

## Empirical comparison

[M. Harnett (1989), The rheology of butter](https://mro.massey.ac.nz/items/40bbe0b1-edc3-4e96-bae1-23cdedce1187), [§§4.6, 6A, Table 6.1](https://mro.massey.ac.nz/server/api/core/bitstreams/0b2f365d-3f64-452a-91b1-bde71b715af6/content#page=194), measured parallel-plate creep at 10 °C in two Fritz butters. Our earlier work saw the thesis abstract. Here we used the repository's indexed table transcription, with signs and trend checked against the author's discussion. We could not cross-check the original scan visually. Verify the transcription before any calibration. Six load durations across two samples do not give six independent lots.

A generalised Kelvin fit to creep gives a terminal viscosity η. A separate apparent value ηᵣ comes from applied stress × load duration divided by the remaining strain after recovery. These depend on the protocol, differ in construction and need not coincide. Testing equality gives log₁₀(η/ηᵣ) of +0.860, +0.501 and +0.314 for MAN after 8, 15 and 25 hours. For TUI after 5, 8 and 19 hours the errors are +0.653, +0.434 and +0.331. **RMSE 0.550 decades, worst factor 7.25, median ratio ηᵣ/η 0.342.** Ratios rise with loading duration in both groups. Do not use the median as a permanent fraction or as the viscosity of the expelled oil.

## Can finite waiting explain the discrepancy?

The following diagnostic was developed **after** seeing the contrast. Assume a linear material with a spring, positive delayed compliances Jᵢ and retardation times τᵢ, and terminal flow with viscosity η. Under constant shear stress σ for time L then zero stress for R, superposing the two step responses gives

```text
strain remaining / σ = L/η + Σ Jᵢ (1 − exp(−L/τᵢ)) exp(−R/τᵢ)
Jd = Σ Jᵢ
required fraction of delayed compliance = L(1/ηᵣ − 1/η)/Jd
```

Use seconds, Pa s and Pa⁻¹. The instantaneous response cancels after unloading. For q = R/L and x = exp(−L/τ), a delayed mode leaves the fraction (1−x)x^q. At R > 0 its maximum occurs at x = q/(1+q). A weighted average with positive weights cannot exceed that maximum. For R = 0 the supremum is one. For R = L the maximum is 1/4. A negative required fraction or one above the bound conflicts with **that linear account and those fitted parameters**. Compatibility does not establish a mechanism. The diagnostic allows optimally chosen retardation times, even if their values would contradict the original time traces.

* In the table's order, required fractions are about 1.129, 0.570, 0.517, 0.921, 0.684 and 1.533. At nominal values two exceed even the zero-wait bound. Neither stays above it for every combination of ±1 reported standard error in the two apparent viscosities and Jd.
* A **hypothetical** common 7 h wait, motivated by the typical load cycle in Chapter 4, would leave all six nominal estimates above the bound, three at every such corner. Chapter 6A does not establish that common wait for these varying durations. Do not interpret this as six experimental rejections.
* These corners ignore parameter covariance, duration uncertainty, finite recording windows, compliance of the apparatus, slip and transcription error. They are a sensitivity test. Failure can reflect a poor creep fit or timing mismatch. The test does not establish plasticity. For a new experiment, record the unloading transient and wait explicitly, image residual displacement without load, then reload at several rates. Check complete force and shape histories and an independent set of lots.

## Repeat locally

Use the Table 6.1 column order above and the printed central values. For `recovery.csv` use header `duration_h,creep,unload` with η and ηᵣ as printed in units of 10¹⁰ Pa s. For `delay.csv` use `duration_h,creep,se_creep,unload,se_unload,Jd,se_Jd`, adding the parenthesised standard errors and **retarded** compliance J_Rcreep in 10⁻⁸ Pa⁻¹. Exclude the instantaneous term. A factor of 36 converts L in hours and these printed scales to the dimensionless fraction.

```sh
python3 -IB compare.py recovery < recovery.csv
python3 -IB delay.py 0 < delay.csv
python3 -IB delay.py 7 < delay.csv
```

**Open question.** The planned Table 7.5 test of reworked and original samples remains unresolved. The available text ended before the table and the university download did not complete. [The optional reader](rework.py) follows the frozen split. Provide one response per file in the same units, with header `id,original,worked` and complete positive pairs in original order. Run `python3 -IB rework.py < pairs.csv`. No thesis table, figure or restricted inputs are included. No score is reported for this missing comparison.
