# The third cylinder

**A gel's relaxation on the first two cylinders was a poor guide to the third.** A new model linking viscous deformation and irreversible stiffness loss also missed the combination of changes seen in earlier gels. We have a way to reject proposed descriptions. None is ready to predict a food material’s mechanical response.

Open **relaxation.html** in the offline package or generate it below. Begin on S3, switch to cycle 2 and compare **Two relaxation times** with **Constant stress**. Then select **Ramp + hold** to remove the advantage of supplying the initial hold stress. The lower table examines a different set of gels under reversals.

![The third cylinder. Two-time fit on two cylinders and a missed prediction on the third.](comparison.svg)

The plate shows an exploratory, conditional test made after seeing the primary results. The first hold's stress as a percentage of its first half-second mean fell by 16.07% in S1, 15.81% in S2 and only 9.85% in S3 by the final bin. Mint and blue show S1 and S2. Gold shows S3. The dashed line shows the fitted shape. Dots mark measured half-second averages, joined linearly. Shading indicates the difference, without a statistical interval. The right chart plots absolute-scale prediction error for S3. Both predictors receive each hold's first measured average. The vector plate uses no physical texture, magnification of deformation or inferred motion.

## Evidence and rights

[Plan before opening PVA force sheets](PLAN.md) · [PVA results](pva.json) · [Conditional follow-up](hold.json) · [Faber reanalysis](faber.json).

* Rafael Schelkow, Davood Peyrow Hedayati, Livia Melina Doß and Robert Böhm (2026), [PVA gel electrolyte relaxation, Zenodo v1](https://doi.org/10.5281/zenodo.21333840), [associated article](https://doi.org/10.3390/ma19173610). Three freeze–thaw polyvinyl alcohol gel cylinders, 20 °C, nominal 0.5 N preload, 3 mm compression at 30 mm/min, 30 s hold. Nominal initial lengths and diameters in mm are (14.89, 11.37), (14.34, 11.20), (16.54, 11.30). The article reports a 5 s recovery between cycles, 500 Hz acquisition, specimen variability and stiffening. The workbook contains 4,954 samples in nine separate ramps and holds, some with formula-based times, at roughly 24–25 ms and 98–100 ms spacing. No unloading samples here. The paper's cycle-averaged stiffnesses and fitted Prony terms were never used. The split was fixed before reading sample values. The article's reported stiffening was visible in a literature search before fitting. This is a prospective local split with one withheld specimen, no blinded external validation.
* Jessica Faber, Markus Lorke, Shanice Heidenreich, Anja Bosserhoff, Aldo Boccaccini and Silvia Budday (2026), [hydrogel axial tests](https://doi.org/10.5281/zenodo.18171138), [article](https://doi.org/10.1016/j.bioadv.2026.214983). Reuse of [IX eligibility, time weights and sign conventions](../../lipids-ix/mechanics/README.md). Three cycles of nominal ±15% at 40 µm/s. Twenty cylinders eligible in four groups of five. Sixteen other traces fail the original encoder limit. Every Faber comparison here is exploratory.
* [Zhao et al.](https://doi.org/10.1063/1.3343265) distinguished size-sensitive water transport and crosslink-mediated relaxation in alginate. [Webber et al.](https://doi.org/10.1021/ma062924y) studied large-strain conditioning in double-network gels. Neither establishes the law or scales tested here. Crosslink redistribution, drainage, interfacial slip and permanent set remain competing explanations. No measured force, area or time uncertainty supplied to either fit.
* Derived numerical data and graphics from the two deposits retain [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Gastronomica selected, referenced, resampled, fitted and compared the axial data. Source workbooks, original ZIPs, article text and graphics are omitted. AI-assisted research and software. No endorsement implied.

## Mechanical hypothesis

Use positive engineering compression e. For PVA, subtract the initial displacement and force of **each** record. Divide by the reported original length and area respectively. Force is in N and area in m². These increments ignore unknown initial strain and preload energy. The column labelled strain in mm is crosshead displacement. A fractional error in diameter is approximately doubled in nominal stress. An unmeasured difference of specimen geometry, stiffness, conditioning or fixture response can affect the transfer test. S3 is longer and reaches about 18.1% nominal compression against 20.1% and 20.9%. No inference about irreversibility across unrecorded gaps is possible.

Use a scalar strain coordinate x equal to e or −log(1−e). Nominal stress in Pa is conjugate stress times dx/de, i.e. 1 or 1/(1−e) times the sum of the following terms. The logarithmic choice tests compressive curvature. It does not resolve transverse strain. Use only engineering strain for Faber.

1. A permanent spring contributes K₀ x with potential K₀ x²/2. Faber uses separate nonnegative slopes on either side of zero.
2. An optional arm has elastic strain q, viscous travel p and strength g. Initially q=p=0. Its equations are dq/dt = dx/dt − q/τ, dp/dt = |q|/τ and g = exp(−p/λ). A constant arm takes g = 1. The conjugate arm stress is Kgq. The weakening option reduces effective spring stiffness and viscosity proportionally, keeping relaxation time fixed. It never regains strength. This is a testable hypothesis. Travel is not a measured damage fraction.
3. Potential Kgq²/2 implies loss rate Kg q²(1 + |q|/(2λ))/τ ≥ 0 in W/m³. Take 1/λ = 0 on constant arms. Relaxation can continue during a truly fixed gap. Work and loss are per reference volume in J/m³, without thermal or hydraulic closure. A signed loop with a closing chord includes any change in stored energy.
4. For linear segments in x, write z = Δt/τ, v = Δx/z. The exact update is q₁ = q₀ exp(−z) + v(1−exp(−z)). The signed integral of q over z equals q₀(1−exp(−z)) + v(z−1+exp(−z)). Split at log(1−q₀/v) if q changes sign and sum absolute integrals to update p. Taking an absolute value only after summing can erase real travel. Integrate work and loss independently with 12-point Gauss–Legendre quadrature on each subsegment. Reject excessive z (>8) or decay per audited step (Δp/λ >2). A work mismatch aborts the calculation.

Fit four alternatives per coordinate, a spring alone, one ordinary arm, up to two ordinary arms, and one arm with or without weakening. The latter two include the one-arm case. Search τ = 2^(n/2) seconds for integers −6 through 16 and λ = 0.03 × 2ⁿ strain for n = 0…7, inherited from VIII and IX. Fit nonnegative K values in Pa by time-weighted least squares with equal weight per training cylinder. Use QR reduction and check optimum stress errors against unreduced predictions. Grid settings are candidate choices. Profiles of trial scores within 1% of minimum calibration RMSE are sensitivity checks, not confidence intervals. Redundant inactive arms can yield several equivalent grid trials.

## First test on a separate deposit

Fit first cycles of PVA S1 and S2. Predict first cycle S3 from its displacement history and preload reference. Early and late changes compare mean nominal stresses over [6,6.5], [11,11.5] and [31,31.5] seconds, pairwise in sequence. Use piecewise linear integration of both data and predicted stresses. A second calculation starts windows 0.2 s later. Typical displacement is nearly constant after the transition. The largest recorded displacement span from 6.1 s onwards is 0.000153 mm rounded up. Use the recorded deviations in the primary tests. The viewer displays the full traces interpolated every 0.25 s for inspection. Scores use the original workbook cadence.

| Model | Fit RMSE, Pa | S3 RMSE, Pa | Early change, Pa | Late change, Pa |
|---|---:|---:|---:|---:|
| Measured | — | — | −1,226 | −1,423 |
| Engineering spring | 2,288 | 4,068 | 0 | 0 |
| Engineering one or two | 2,170 | 4,063 | −385 | −1,468 |
| Engineering weakening | 2,163 | 3,982 | −403 | −1,393 |
| Log spring | 2,302 | 4,908 | 0 | 0 |
| Log one | 2,086 | 4,882 | −665 | −1,826 |
| Log two | 2,086 | 4,882 | −665 | −1,827 |
| Log weakening | 2,062 | 4,718 | −654 | −1,780 |

The best calibration performs worse on S3 than a direct engineering spring. Engineering weakening gets the late drop close while missing two thirds of the early loss. All eight weakening scales and no weakening fall inside its 1% envelope. Its selected 256 s is the longest candidate and exceeds the 36 s record. Fitting to S1 or S2 separately gives S3 errors of 2,493 or 5,574 Pa. Neither a rate constant nor a weakening mechanism is secure.

**Conditional follow-up, post hoc.** Is an incorrect starting level the whole problem? Split each hold into 60 half-second averages by piecewise linear integration using workbook times. Supply the first mean to each predictor. Fit the remaining relative means of S1.1 and S2.1 to 1 + Σ aⱼ[exp(−0.5i/τⱼ)−1], bin i = 1…59. Fractional amplitudes are nonnegative with sum at most 1. Compare one or two ordinary decay times with no decline and with the pointwise mean of the two training shapes. The two-time fit (1.414 and 16 s) gives about 44 and 46 Pa RMSE on its training holds. On S3.1 its 1,419 Pa error is close to the empirical shape's 1,419 and the one-time fit's 1,423. On S3.2 and S3.3, constant stress wins over both decay laws despite actual declines. Even supplying the measured level leaves a shape discrepancy. These scores answer a different question from the full-trace test.

## Return to the Lipids IX challenge

Each group uses cycle 1 of three cylinders, two other cylinders withheld, time-weighted histories with continuous arm states and no retare. Cadence is every 24th row plus cycle and gap endpoints, then all rows. Follow IX gap rules including exclusion of both held 0.6% third loops. Loop change compares signed chord areas of cycles 2 and 1. Near-holds use the first and last 0.25 s means within a contiguous ≥1 s window within 0.0002 strain of each extremum. Other widths and tension diagnostics remain in the results. Recompute all IX compression-pause controls from the archived coefficients and compare to IX references.

| Six held alginates, reduced cadence | Stress RMSE, Pa | Loop change MAE, J/m³ | Compression change MAE, Pa |
|---|---:|---:|---:|
| Ordinary Maxwell | 269.44 | 42.10 | 67.93 |
| Two ordinary arms | 260.92 | 41.01 | 66.41 |
| Weakening Maxwell | 232.72 | 61.12 | 87.99 |
| IX weakening slider | 220.34 | 26.99 | 107.41 |
| IX weakening + Maxwell | 233.95 | 18.03 | 82.54 |

RMSE pools equal cycle mean squares. MAEs pool six loop changes or 18 repeated compression windows. **In every alginate group at both cadences**, the new law is worse on loop change than the weakening slider and worse near compression pauses than ordinary Maxwell. It predicts mean loop changes of −86.2, −68.4 and −135.2 J/m³ against −18.8, −40.9 and −46.7 measured at 1.2%, 0.6% and 0.3%. Fitting the weakest concentration while omitting one calibration unit moves the relaxation time between 5.66 and 45.25 s and the held stress error between 123 and 287 Pa. On OHA-GEL the fitted weakening option reverts to ordinary Maxwell. The additional memory has failed the simultaneous test. All force diagnostics within a specimen are correlated. Neither source supplies independently measured pressure, flow and local strain.

**Next discriminator.** Hold out complete batches and dimensions. Cross radius with matched strain rates and a longer true hold. Measure optical strain, compliance on a reference standard, fluid exchange, pore pressure and zero-load set. Compare matched cycle counts with variable dwell and recovery intervals. Strength loss persisting after both stress and pore pressure relax would challenge a purely transient arm. Vary fibre orientation and local contact separately where present. Future mechanics records should preserve reference location, contact traction and motion, dissipated work, elapsed recovery and irreversible state through regripping or separation. No grip, fracture, culinary law, poromechanical identification or safety claim follows here.

## Reproduction and verification

Run here inside the research checkout. Python 3.14, NumPy 2.6.0 and SciPy 1.18.1 were used. The two generators use only Python’s standard library and checked-in references. Tests need no external data. Full comparisons need the original deposits. Each input is digest checked before parsing. Use new output files.

```sh
out=$(mktemp -d)
python3 -B -m unittest -v test_relaxation
python3 -B gallery.py "$out/relaxation.html"
python3 -B plate.py "$out/comparison.svg"
cmp "$out/comparison.svg" comparison.svg
curl -fL 'https://zenodo.org/records/21333840/files/Stress_relaxation_data.xlsx?download=1' -o "$out/pva.xlsx"
curl -fL 'https://zenodo.org/records/18171138/files/data_OHA-GEL_ADA-GEL_Alg.zip?download=1' -o "$out/raw.zip"
python3 -B pva.py "$out/pva.xlsx" "$out/pva.json"
python3 -B hold.py "$out/pva.xlsx" "$out/hold.json"
python3 -B faber.py "$out/raw.zip" "$out/faber.json"
node check.cjs "$out/relaxation.html"   # optional Playwright + Chromium
```

Workbook SHA-256 `70cfe35e93ee1421fc5ae4c752f61d11fe83972ae36d2d4321d8e511feeb470f`. ZIP SHA-256 `640cd0b3745083fe3a3e38f018d1ca448dc479bb6ff8397e1ae5026148b26621`. Results include full fitted coefficients and sensitivity summaries. Change a synthetic path in the tests to investigate a different intervention. Leave the measured inputs immutable. Reference comparison uses 10⁻⁸ absolute and relative tolerances on floating results. Exact zero coefficients are removed from active sets. Investigate any changed optimum on a different numerical library, especially for near-tied fits.

Ten archive-free tests passed including independent DOP853 integration, path subdivision, synthetic recovery, time averaging, invalid state rejection and withheld output checks. Work imbalance stayed below 8 × 10⁻¹¹ J/m³ across 72 PVA and 160 Faber new-law evaluations. Three fresh analysis outputs matched byte for byte locally. Example runs used 1.19 s and 89 MiB maximum resident size for PVA ramp fits, 22.00 s and 608 MiB for both Faber cadences. Headless offline checks exercised 108 PVA and 32 Faber selections, unavailable diagnostics, keyboard input, CSV export and mobile width. These are computational tests. The measured discrepancies remain.
