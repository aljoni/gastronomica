# What does a pause between passes do?

**A spectrum explains much of the frequency dependence in small shear. Whether dough actually springs back after rolling remains open.** The old law relaxes almost completely in an eight-second pause. A spectrum that tracks the measured shear response can retain considerable memory. The published measurements do not justify converting that result into roller load or released thickness.

The [original single-mode experiment](Sheets.md), including its failed frequency comparison, remains reproducible in `core-v0.10.0`. Its [reference manifest](reference.sha256) fixes the identities of the 19 experiment files. The small-shear study uses a separate directory. It leaves the eight commanded gaps, cuts, checkpoints, temperature and moisture fields unchanged. Neither calculation predicts a safe preparation.

## Evidence and tests

See the [literature review](Rheology-literature.md), [data reconstruction, credit and limitations](Frequency-data.md) and [coefficients and scoring program](spectrum.py). Table 1 and the adapted Fig. 1b marker readings come from **one** experiment by [Berk, Öncü Glaue and Ünlütürk (2026)](https://hrcak.srce.hr/en/clanak/501829), © authors, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changes include digitisation, unit conversion and independent analysis. Retain their credit with derived readings and figures. We found no individual replicate exports.

At 25 °C and 0.02% strain, the fitted storage and loss moduli in Pa are 36,000 ω^0.277 and 17,000 ω^0.18, for numerical angular frequency ω in rad/s. The published fitted ratio increases from 1.69 to 2.65. The 21 plotted pairs read approximately 1.37 to 2.34. A single Maxwell element predicts G′/G″ = ωτ. Changing τ can shift the crossover but cannot change the slope. At the original 1.5 s half-life, the ratio runs from 0.216 to 21.64.

Three tests separate what is measured, what is fitted and what is withheld.

1. Fit both printed curves jointly at 81 log-spaced nodes from 0.1 to 10 rad/s. Also omit each of five contiguous bands and refit the remainder. This checks interpolation and extrapolation of the summaries only. There are no extra specimens.
2. Freeze those full-band coefficients. Evaluate against **all 21 marker pairs**. Moving each marker vertically by up to three pixels tests reading sensitivity. These are same-study checks, with some markers partly obscured.
3. Start afresh with the **markers only**. Withhold 4, 4, 4, 4 and 5 consecutive frequencies in turn, withholding G′ and G″ together. Use the remaining 16 or 17 pairs for each refit. Predict each of the 42 components once and pool by component. The blocks cover both ends. They share the same specimen preparation and correlation structure. Model selection used these results, so a fresh physical experiment is still needed.

## Comparison

Errors are percentages, computed as 100 × sqrt(mean((prediction/reference − 1)²)) over both moduli, equal weight per log frequency and modulus. The ratio is checked separately. A modulus scale fitted for the single mode permits this comparison. It cancels from the original failed ratio test and never sets a roller force.

| Model | Table fit | Table bands omitted | Figure, weights frozen | Figure, bands omitted |
|---|---:|---:|---:|---:|
| Single, original time | 47.46 | 49.52 | 48.03 | 50.08 |
| Single, time and scale fitted | 47.45 | 59.90 | 48.08 | 60.62 |
| Standard linear solid, fitted time plus spring | 29.95 | 41.11 | 32.88 | 45.95 |
| Critical gel, fractional element | 8.43 | 10.47 | 10.21 | 12.62 |
| Three times, 0.1–10 s | 10.42 | 11.97 | 9.34 | 10.94 |
| Four times, 0.01–10 s plus spring | 3.05 | 9.51 | 4.39 | 8.83 |
| Five times, 0.01–100 s | 2.99 | 9.38 | 4.63 | 8.40 |
| Nine times, 0.01–100 s | 1.69 | 6.71 | 3.87 | 4.74 |

The **nine-time grid** has the lowest pooled error in this set. Eight weights are positive for the printed summaries. This grid predicts elastic dominance for all 21 marker pairs. The original time gives 14 of 21. With fixed weights, the nine-time storage, loss and ratio errors are 4.37%, 3.30% and 5.89% respectively. Varying just the marker centres gives a combined error envelope of 2.68–5.28%, versus 47.33–48.76% for one mode. These are reading scenarios, not confidence intervals. With marker-only refits the nine-time error rises from 1.08–1.93% in the interior blocks to 5.80% at the low end and 7.80% at the high end. Its worst omitted component is off by 19.33%. The five-time and nine-time fixed-weight errors overlap under digitisation uncertainty.

## Why a distribution of relaxation times?

[Wheat dough studies](https://doi.org/10.1007/s00397-007-0248-x) motivate a discrete spectrum in the linear regime. A [critical gel](https://web.mit.edu/nnf/publications/GHM97.pdf) offers a simpler alternative. A single fractional element has G* = K(iω)^α, so its loss tangent is constant. It cannot follow both observed slopes exactly. A positive [Prony series](https://www.jstage.jst.go.jp/article/zairyosystem/25/0/25_65/_article/-char/en) stores one elastic shear per time and allows a simple passivity test. The grid is a numerical basis. There is no claim of eight distinct physical processes.

For an equilibrium spring G∞ and positive times τᵢ with non-negative strengths Gᵢ, set uᵢ = ωτᵢ. The primary discrete fits have G∞ = 0. The two solid controls include a permanent spring.

    G′(ω) = G∞ + Σ Gᵢ uᵢ²/(1 + uᵢ²)
    G″(ω) =       Σ Gᵢ uᵢ /(1 + uᵢ²)
    G(t)  = G∞ + Σ Gᵢ exp(−t/τᵢ)

The [Core law](../engine/core/src/main/java/org/gastronomica/forming/ShearSpectrum.java) evolves elastic engineering shear xᵢ with dxᵢ/dt = dγ/dt − xᵢ/τᵢ. For a constant rate over Δt, set r = Δt/τᵢ, b = (1 − exp(−r))/r. Then xᵢ advances to exp(−r)xᵢ + b Δγ. A permanent spring uses r = 0 and b = 1. Stable series handle short intervals. Each branch contributes stress Gᵢxᵢ in Pa, recoverable energy Gᵢxᵢ²/2 and dissipation rate Gᵢxᵢ²/τᵢ in W/m³. Work and dissipated energy per volume are integrated separately. This isolated isothermal test sends no heat into the oven calculation.

For fixed log-spaced times, normalise columns, enumerate active sets, solve the positive least-squares conditions and check feasibility and first-order optimality. The two free-time controls search 0.001–1,000 s logarithmically. The fractional order search spans 0.001–0.999. [Independent SVD verification](verify_fit.py) instead uses complex moduli, unscaled columns and direct least squares for every nonempty subset. For 12 five- and nine-time fits the largest relative difference among 84 omitted components was 1.43 × 10⁻¹⁴. Analytical Core versus Python response differed by at most 4.45 × 10⁻¹⁶ fractionally.

## What could still be wrong?

* **Ill-conditioned inference.** Active design condition numbers were about 140 and 1,930 for the two grids. The nine-time marker refits used six or seven active terms. Moving the fastest time from 10 to 1 ms changes the fitted instantaneous modulus from 163 to 610 kPa while the in-band error remains about 1.69%. Moving the two outer times of the five-time grid changes the relaxation modulus after 300 s from 0.60 Pa to 5.96 kPa at similar errors. Neither the instantaneous stiffness nor long-time recovery is identified. An equilibrium modulus cannot be inferred reliably.
* **Input and sampling uncertainty.** Fitting 41, 81 or 161 nodes gives 1.688–1.690% nine-time error on the same 81-node grid. Perturbing one printed coefficient at a time by its quoted spread shifts the frozen five-time error up to 15.04%. Unknown covariance and sample history prevent statistical uncertainty claims.
* **Cross-formulation failure.** At 1.08 Hz (6.786 rad/s), the frozen nine-time fit predicts 61.13 and 24.10 kPa. [Alamprese et al., Table 3, C-27](https://oup.silverchair-cdn.com/article-minimal/7866234) give 188 ± 2 and 72 ± 4 kPa for a different raw sheet. The prediction misses by −67.5% and −66.5%. Its ratio is within 3%, which shows how a ratio alone can conceal a large error. We did not rescale. This is a test of transfer to another material and procedure, not a matched replication.
* **Nonlinearity.** The reported whole-egg crossover at 40.9% strain and intracycle stiffening are impossible for this amplitude-independent law. Creep scale, sample hydration and retardation versus relaxation times are discussed in [the data note](Frequency-data.md). The published 27.1 J machine work includes a load path we cannot reconstruct. Stress-free recovery, slip and irreversible damage need independent data.

## Time-domain check and film decision

[Visco.java](Visco.java) forms periodic polygonal sine waves. It closes each branch's cycle from a zero-state response and the decay over one period. Fourier projections and cycle work are evaluated independently of the analytical moduli. Across 81 frequencies and three spectra the worst fractional modulus difference fell from 0.00428 to 0.000268 to 0.00001675 as the cycle went from 128 to 512 to 2,048 intervals. Across 729 cycles the largest work residual was 1.13 × 10⁻¹⁶ J/m³. The high-resolution cycle work agrees with π G″ γ₀² to within 1.57 × 10⁻⁶ fractionally. The check also covers 27 holds.

For a second test, preserve **only the timing and relative shape** of the recording's eight reductions, rescaling the entire history to 0.02% total simple shear. The one-mode memory reproduces the normalised recording to within 10⁻¹³. After the last four-second ramp, the following fraction of each model's own end-of-ramp stress remains under imposed hold.

| Hold | Single | Five times | Nine times |
|---|---:|---:|---:|
| 8 seconds | 2.48% | 71.73% | 62.58% |
| 18 seconds | 0.0244% | 58.62% | 43.80% |

This is a history-sensitivity illustration. A finite schedule also includes frequencies outside the fitted band. Actual rolling in this protocol is about 0.299 logarithmic compression per pass, at 17.22 °C after resting. The study measured a different formulation immediately after kneading. Shear, planar extension and squeeze have different boundary conditions.

**Reading the film.** At 08:46–09:01 both editions show the single-mode diagnostic. Its decay is specific to that assumption. Geometry, mass and heat do not depend on it. The [revised caption](film/Production.md#the-shear-disclosure) identifies the failure on screen and preserves the original curve. A quantitative rolling study would need measurements on the same formulation across frequencies, temperatures and strain amplitudes, with multi-pass roll force, exit thickness, recovered dimensions and release-time data reserved for independent tests.

## Reproduction

Start at the checkout root with the JDK 21 build and original study described in [README](README.md). Use fresh output directories. The Python reference evaluation needs Python 3.9+ and no packages. The optional independent SVD audit used NumPy 1.26.4.

~~~sh
python3 -B lasagne/rheology.py > failed-comparison.csv
python3 -B lasagne/spectrum.py sweep
java -cp engine/core/build/libs/gastronomica-0.10.0.jar lasagne/Visco.java sweep runs/reference/pasta.csv shear
python3 -B lasagne/check_shear.py sweep shear
python3 -B lasagne/visco_plot.py sweep Shear.svg
python3 -B lasagne/shear_view.py sweep shear Frequency.html
# Optional, requires NumPy
python3 -B lasagne/verify_fit.py sweep
~~~

When sharing the generated CSVs, keep [Frequency-data.md](Frequency-data.md) with them. It identifies the source, authors, licence and changes to the data. The SVG and HTML include the attribution within each file.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
