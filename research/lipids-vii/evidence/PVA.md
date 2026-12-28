# Does a force relaxation curve transfer to the next cycle?

Three polymer gel specimens, three loading cycles each, one simple failure. **A decaying exponential beats a constant on every first-cycle tail and loses to it on all six later cycles.** This is a retrospective test of transferring a force curve. It cannot identify poroelasticity, irreversible change or the source of the cycle dependence.

## Source, rights and recovery

Rafael Schelkow, Davood Peyrow Hedayati, Livia Melina Doß and Robert Böhm (2026), [Stress Relaxation Test Dataset of Cylindrical PVA Gel Polymer Electrolyte (GPE) Samples, v1](https://doi.org/10.5281/zenodo.21333840), Zenodo, 13 July 2026. Dataset licence [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/). This independent analysis selects hold intervals, fits and scores response laws, and supplies only derived statistics. It carries no endorsement by the original authors.

Download [Stress_relaxation_data.xlsx](https://zenodo.org/records/21333840/files/Stress_relaxation_data.xlsx?download=1) unmodified from that record for the optional raw-data check. Keep the workbook outside the source tree. Use its actual location in the command.

```sh
python3 -IB pva.py path/to/Stress_relaxation_data.xlsx
```

Compare the printed results with [pva-derived.json](pva-derived.json). Floating-point comparisons should allow rounding at eight significant figures. [The reader](pva.py) checks the exact file digest before reading selected spreadsheet cells. It never launches a spreadsheet application, follows external links or runs embedded code. The original workbook is not redistributed.

| Check | Value |
|---|---|
| Bytes | 220025 |
| Zenodo MD5, matched during retrieval | `403b3254288b4ce8aa36cada05c0e1e4` |
| Independently calculated SHA-256 | `70cfe35e93ee1421fc5ae4c752f61d11fe83972ae36d2d4321d8e511feeb470f` |

## Experimental and numerical register

* **Recorded protocol.** Freeze–thaw poly(vinyl alcohol) gel polymer electrolyte cylinders. Zwick Roell Z010, 1 kN load cell designation, 0.5 N preload, 3 mm compression at 30 mm/min, nominal 30 s hold after a 6 s ramp. The workbook reports three specimen lengths from 14.34 to 16.54 mm, diameters from 11.20 to 11.37 mm. Nominal displacement/length ranges from 0.181 to 0.209. This is appreciable deformation.
* **Recorded channels.** Time in s, force in N, and a column named strain with units mm. The repository describes the last as crosshead displacement. No local strain calculation assumes the platen and sample share all movement. Crosshead deviation from 3 mm after the analysis start never exceeds 0.00010 mm in the saved readings. That precision does not establish calibrated displacement accuracy. Force uncertainty, specimen temperature, fluid pathways, unloading trace, inter-cycle rest, pressure and collected mass are not established here.
* **Preserved timing anomaly.** The initial nominal 36 s end check rejected the first specimen's first cycle. It ends at 36.024096 s. The final check verifies this measured endpoint and the eight other endpoints near 36 s. The original samples remain unchanged. No extrapolation to fill gaps, realignment to force peaks or adjustment of the clock.
* **Declared analysis choices.** Exclude the ramp and the first 0.1 s of nominal hold. For each specimen fit only the observed rows with 6.1 ≤ t ≤ 21 s of cycle 1. Score the later rows of that cycle and all rows at or after 6.1 s in cycles 2 and 3. Time weights use trapezoidal integration on each observed interval divided by its duration. No raw force reading from the test portion enters the primary fit. This is retrospective, without preregistration or independent batches.
* **Candidate laws.** Compare a constant training mean with F(t) = B + A exp[−(t−6.1)/τ]. Use nonnegative B and A and minimize the weighted force error at each of 65 log-spaced timescales from 0.25 through 64 s, eight intervals per octave. The grid is a numerical choice, without a physical prior on τ. Check unconstrained and both boundary solutions. Include preload in all force values. Neither B nor τ is an experimentally measured equilibrium or diffusivity.
* **Conditional test.** Separately multiply the fitted curve by the ratio of the observed to predicted force at the first retained sample of each later cycle. Score the entire retained interval, including that conditioning sample. This uses new information. It cannot be counted as an unseen-cycle forecast.

## Results

Entries are time-weighted force RMSE in N, **constant / one mode**. τ is in seconds. The final column shows conditional one-mode errors for cycles 2 and 3 respectively.

| Specimen | τ | Fit | Later first hold | Cycle 2 | Cycle 3 | Conditioned 2 / 3 |
|---|---:|---:|---:|---:|---:|---:|
| 1 | 6.17 | 0.097 / 0.008 | 0.188 / 0.058 | 0.188 / 0.219 | 0.238 / 0.283 | 0.040 / 0.022 |
| 2 | 7.34 | 0.086 / 0.005 | 0.165 / 0.033 | 0.148 / 0.183 | 0.257 / 0.307 | 0.018 / 0.024 |
| 3 | 7.34 | 0.053 / 0.004 | 0.115 / 0.035 | 0.134 / 0.162 | 0.184 / 0.216 | 0.019 / 0.011 |

The single mode overpredicts the three first-cycle endpoints by 0.057–0.096 N, then underpredicts later endpoints by 0.134–0.274 N. First-reading scale factors across the later cycles are 1.046–1.099. The higher initial levels are useful information. Possible contributions include contact, preconditioning, geometry, fluid redistribution and equipment response. The traces cannot discriminate them. Six later cycles from the same three specimens are correlated. No confidence interval, temperature law, food-material calibration or independent validation of the confined column follows from this test.

The next experiment should measure the specimen dimensions after each unload and throughout recovery, record complete force and platen histories and vary drainage length while monitoring actual mass exchange. A future history variable should improve prediction on separate specimens before use in the coupled model.
