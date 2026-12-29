# Two ways to test a separation

## Measured feed, weak separation

[Myrofora Kyrimlidou, TU Berlin dissertation, 2026](https://doi.org/10.14279/depositonce-26902), chapter 5 with A. Veronesi and E. Flöter, pp. 79–98. This chapter is a submitted manuscript in the checked edition. Here we have a useful advance on the [reconstructed feeds in IX](../../lipids-ix/fractionation/README.md). GC assays were performed on the feed as well as the products (§§2.2.7, 3.1). The independently reported mean saturation is 0.303 percentage points (pp) above the prediction from blending input means in the stated proportions. This is within the 0.896 pp weighted box of the two input spreads alone.

We ask a deliberately weak question. Could any lossless two-stream split agree with all three nominal saturation values on a common mass basis? For feed F, olein O, stearin S and olein yield y, F = yO + (1−y)S. The minimum absolute miss over 0 ≤ y ≤ 1 is distance to the interval between O and S. One assay permits a feasibility test. Agreement cannot validate an unknown split.

* Static crystallisation followed by a decanter, Table 6. Fix 12 mm pool, 8.8 kg/h, 20 rpm differential, no baffle, both holding durations and all five accelerations reported at those settings. All ten rows bracket F. Implied yields span 33.5–65.8% **conditional on mass closure and common assay basis**. A one-point feed error can move the inference by as much as 6.80 yield points.
* Direct coupling of a scraped-surface heat exchanger to a decanter, Table 7. **None of five** bracket F. Even allowing any split, the closest miss is 1.45–2.08 pp. Allow a feed shift of one reported spread and two rounding half-steps (0.010 pp together). Four still miss, including all three after omitting the two interrupted discharges. At two spreads all five individually become feasible. One row reverses the expected order of product assays. Feed sensitivity of the unconstrained split is at least 62 yield points per feed point. Reporting that split as a measured yield would be indefensible.
* These are **individual** interval tests. Passing at two spreads allows a different feed for each run. The quoted spread is a sensitivity scale only. Paired feed and product uncertainty, steady state, response factors and actual flow ratios remain unresolved. Saturated fatty acid percentage is a compositional marker. Insoluble crystals, liquid retained in cake and dissolved hardstock are different quantities. The efficiency derived from the product assays is no independent check. Weak contrast also makes this a poor inverse problem even if the streams close exactly.

Next measure timed input, both outputs, startup, interruptions and final holdup gravimetrically. Pair absolute species recovery with a standard, an independent mobile-phase sample, and composition **before** any history reset. Reserve whole operating conditions and lots. A pressure or acceleration series only identifies selective withdrawal if mobile composition, changes in solids and uncollected mass are constrained separately.

[Aggregated audit](separation.json) · [Analysis](separation.py). © source owners. No source tables, PDF or extracted text included. For optional reproduction obtain the [published edition](https://api-depositonce.tu-berlin.de/server/api/core/bitstreams/46bcb87b-1fcd-4b7e-b146-e71e8b301b1f/content) under the repository terms. Use a separate folder. The parser checks the PDF hash. The text must be from that PDF with the tables in row order. Commands assume the current directory is this one.

~~~sh
# Optional text extraction on macOS
swift ../../lipids-ix/fractionation/extract.swift study.pdf > study.txt
python3 -IB separation.py study.pdf study.txt
~~~

## Can an isothermal crystal-growth curve have this shape?

[Zhang, Li, Xie, Liang, Su, Liu and Li (2013), Molecules 18](https://doi.org/10.3390/molecules18011036), Figs 5–6, Table 3, §§2.4 and 3. The [digitised data](palm.csv) adapt only filled-square centres on the 10 °C traces. Source and adaptation under [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). The authors did not produce these extractions or conclusions. PS means palm stearin and PO palm olein, sampled independently of the feed test above. The plotted markers refer to solid fat content by pulsed NMR in a nominally isothermal bath. Actual sample temperature traces are unavailable. The article gives 80 °C for 20 min in results and 70 °C for 20 min in the pNMR method. We cannot resolve this discrepancy or claim isothermal sample conditions at every point.

For independent initially liquid populations at fixed nonnegative rates, the total formed solid follows S = S₀ + Σ aᵢ(1−exp(−kᵢt)) with nonnegative amplitudes. Its equal-spacing second difference must be nonpositive, even with infinitely many fixed rates. From the plotted PS points at minutes 4, 12, 20 we instead find **+10.48 pp**. For PO at 6, 18, 30 min it is **+11.33 pp**. Shifting each ordinate adversarially by two pixels leaves at least +8.76 and +9.61 pp. Even an optimal concave approximation must miss one of the three points by at least 2.62 and 2.83 pp respectively (rounded). The windows were selected after seeing the traces. No inference on experimental significance. Thermal lag, changes in nucleation, different crystal populations or signal response could all matter. This test excludes only the stipulated shape when interpreted literally as a curve of the signal.

The published interpretation of X(t) = SFC(t)/SFC(∞) with X = 1−exp(−Ktⁿ) also presents a difficulty. At minute 2, even using SFC(∞) = 100%, n and K each raised by one tabulated spread, PS and PO marker estimates exceed the corresponding ceilings by 2.59 and 4.44 pp. A different origin, fitted interval or offset might matter. The formula and table as used here cannot explain the early rise. We retain this discrepancy despite high reported linearised correlations.

**Chronological test.** Condition both competing models on the second visible post-zero marker and predict S₀ + (A−S₀)(1−exp(−((t−t₀)/τ)ⁿ)). This bypasses initial cooling and the first burst. Compare constant hazard n=1 and an age-dependent hazard with free n. Fit only the following points through 60% of the time axis by least squares in percentage points. For each n=0.5 to 5 in steps of 0.025 and τ=10^(j/160) min for j=0…400, choose A by linear least squares constrained to [S₀,100]. These are computational search ranges. Both constant-rate fits hit the 100% limit. No sample or simulated inventory is adjusted.

| Fraction | Suffix excluded from fit | RMSE, n=1 (pp) | RMSE, free n (pp) | Free n | τ (min) | Final signed error, free n (pp) |
|---|---|---:|---:|---:|---:|---:|
| PS | 31–50 min, 20 points | 2.47 | 0.81 | 2.25 | 20.83 | −0.94 |
| PO | 50–80 min, 16 points | 3.54 | 0.82 | 2.675 | 30.73 | −1.43 |

The suffix is held out from parameter fitting. Plot shapes had already been inspected. This is exploratory within-series assessment, with autocorrelation and no independent lot. No exponent is transferred into milk fat. The extra shape parameter improves suffix error in both cases but undershoots the terminal markers. Exponents depend on origin and conditioning. These curves do not by themselves identify crystal morphology or heat of transition.

[Fit results](kinetics.json) · [Analysis](kinetics.py) · [Extraction](markers.py). Marker pitch on the printed axes is 1 min for PS, 2 min for PO despite nominal minute sampling. No missing markers filled in. Map the zero and 90% ticks across 421 pixels. Keep six decimal places for reproduction only. The extraction uses dark support across five columns and a five-row minimum run, keeping the lowest filled mark. Calibration and symbol reading uncertainty are distinct from instrument and batch error. Original figures need not be redistributed.

~~~sh
python3 -IB kinetics.py
# Optional re-extraction with Pillow, in a scratch directory
# Save g5.jpg and g6.jpg from the links below, then pass in figure order
python3 -IB markers.py g5.jpg g6.jpg > extracted.csv
cmp palm.csv extracted.csv
~~~

[Figure 5](https://pmc-oa-opendata.s3.amazonaws.com/PMC6269670.1/molecules-18-01036-g005.jpg) · [Figure 6](https://pmc-oa-opendata.s3.amazonaws.com/PMC6269670.1/molecules-18-01036-g006.jpg). SHA-256 pinned by the extraction script. The generation used Pillow 13. Input images stay outside Git.

## Open instrument traces and missing absolute recovery

A further, independent study provides actual triplicate calorimeter exports and solid-extract compositions. [De Witte et al. (2024), §§2.2–2.5 and Appendix A](https://doi.org/10.3390/cryst14020142) paired structural observations with static crystallisation. [Open files and metadata](https://doi.org/10.5281/zenodo.10370349) · [Derived diagnostic values](open_oil.json) · [Analysis](open_oil.py). Here PO in the source means **whole palm oil**, unlike the abbreviation for palm olein in the Zhang study.

**Independent challenge to a constant-hazard explanation.** Assume a settled sample temperature, independent positive populations all converting in one direction, constant enthalpy per conversion and constant rate per surviving amount. The calorimeter would then observe

    q(t) = a + bt ± Σ Aᵢ exp(−kᵢ t),  Aᵢ, kᵢ ≥ 0.

Even an unknown affine baseline and unknown common signal sign cannot give that function two different signs of curvature. The same holds after averaging in any fixed window inside a hold. Test C = q(t) − [q(t−w)+q(t+w)]/2. A uniform error e on the signal can change C by at most 2e.

* Align to nominal end of cooling from 70 °C at 1 or 20 K/min. Average each centre and five 0.05 min samples either side. Search integer-minute centres with all three window centres between 5 and 58 min inclusive. This deliberately avoids the main temperature ramp and the immediate discontinuity. It does not remove an arbitrary baseline or rule out instrument lag.
* At w=5 min, **12/12** traces have both positive and negative contrasts. At least **0.0955 mW/g** of uniform signal error is needed in even the least decisive trace to explain away the reversal. This is half the smaller observed opposing excursion. It is a deterministic bound, with no interpretation as statistical significance. Shifting the nominal clock by ±15 s keeps all 12, lower bound ≥0.090 mW/g. At w=10 min, **11/12** show reversal on the nominal clock. The third slow 25 °C trace loses that diagnostic. This sensitivity is retained.
* The experiment is separate from the pNMR study. Window choice followed inspection of the calorimetry. These data challenge a restricted response shape and permit alternatives including overlapping transformations, delayed nucleation, changing crystal structure and nonlinear baseline drift. They cannot by themselves distinguish those alternatives. No cross-material fit or absolute latent integral is claimed.

**Concentration is insufficient.** Treat each measured triacylglycerol group on an assumed additive common mass basis. If a residue of yield y has composition Rᵢ and original oil has Aᵢ, then y ≤ min Aᵢ/Rᵢ over positive Rᵢ. Tripalmitin (PPP) limits all four extractions. The corresponding maxima are 7.93% and 8.92% for fast and slow cooling to 20 °C, 7.68% and 8.65% at 25 °C. These are conditional maxima of the recovered de-oiled fraction. Solvent effects, response factors and missing streams can invalidate the premise. They cannot be read as SFC.

At 20 °C the fast extract has a higher PPP percentage. It contains more recovered PPP per initial gram **only if** fast-to-slow yield exceeds 0.88934. Two synthetic allocations respect every reported analyte bound. With 6% extract from each, the implied recoveries of initial PPP are 75.65% versus 67.28%. With 4% fast and 6% slow, they become 50.43% versus 67.28%. The observations are unchanged. The same reversal works at 25 °C. This identifies a missing gravimetric measurement rather than a kinetic mechanism. The article also warns about dissolution and retained oil.

To reproduce, download only [TAG_PO_extraction.csv](https://zenodo.org/records/10370349/files/TAG_PO_extraction.csv?download=1) and [DSC_PO_crystallization.csv](https://zenodo.org/records/10370349/files/DSC_PO_crystallization.csv?download=1) unchanged into a new folder. Run from this source directory.

~~~sh
python3 -IB open_oil.py /absolute/path/to/new-folder
~~~

The analysis checks both file digests. The derived metrics use [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), from F. De Witte et al. (2023), [Zenodo original data](https://doi.org/10.5281/zenodo.10370349). New diagnostics, orientation choices and sensitivity tests are our interpretation.
