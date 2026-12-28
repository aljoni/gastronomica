# Lipids VII · Spatial comparisons at the same central criterion

This offline inspector asks how similar a pair of synthetic specimens can look at the centre while their transport histories differ. It reuses the [warm specimen](../thermal/README.md) unchanged. All numbers are calculations under the stated operational assumptions. There are no new measurements or material fits.

## Reproduce

Use the Lipids VII directory, a POSIX shell, a JDK supporting Java 21 and Python 3.9+ with its standard library. Reuse an existing verified main output as the first argument if available. The second path must be new. Run the first command only if a new main suite is needed.

```sh
sh thermal/run.sh main
sh spatial/run.sh main spatial-results
```

Open `spatial-results/index.html` directly in a modern browser. It is self-contained, has no external requests or dependencies and can be moved on its own. The offline display uses original HTML and Canvas code plus numerical results from this research tree, under the repository licence. No external images, fonts, software bundles or third-party datasets are embedded. Preserve `receipt.json` alongside the file to check its identity.

## Inspect the data

* The initial display compares the first step reaching a central mean of at least 70 °C under each programme. A uses a 90 °C air step and B ramps to 90 °C over 75 min. **Different times** are shown, 4,456 and 6,836 s respectively. The central means were 70.00608 and 70.00656 °C. The cumulative lipid in the cups was about 0.29335 and 0.26863 g. The difference is conditional on a coarse spatial model and both heating schedule and elapsed time change.
* **Play** or the slider switches to equal simulated times. Rewind starts at 55 °C. Samples are ten minutes apart. At 12× the interval between frames is 50 real seconds. Choose 600× to advance one recorded interval per second. A separate threshold snapshot per run is accessible with **Compare at first 70 °C**. Playback never resamples the physics.
* Drag to rotate both orthographic views. The cut block includes index 0 through the chosen layer. The single-layer view retains only that layer. **Face section** looks down the positive selected axis towards the origin. Reference and current coordinates share the same camera scale. The geometry has one global horizontal area ratio J. Lateral coordinates scale by √J while vertical coordinates remain fixed. The display recentres for each section. There is no local mechanical displacement field.
* Select a visible face or enter material indices. Probe readouts persist when the cell is hidden. The face colour is constant per cell, on a shared linear scale across both designs and all saved states. Temperature uses the 55–90 °C domain. Exposure and origin shares use 0–100%. Other fields use zero to the largest recorded value. The table and its CSV export let investigators evaluate weak signals that colours cannot resolve.
* Each origin share divides marked constituent mass by total local mass of that constituent, including retained and mobile stocks. Initial enrichment defines one source mask. The origin tag is part of each inventory. Do not add it again. The scalar shared pressure, access rule, mixed donors, assumed evaporation and candidate geometry all have scientific limits. A tiny marked fraction can be a numerical mixing artefact. See the [independent tracer test](../transport/README.md). There is no molecular tracking, empirical validation or food safety use.

## Verification contract

[SpatialVII.java](SpatialVII.java) checks the complete input history against the sibling thermal SHA-256 reference and reconstructs both experiments with the original open-surface operator at 4 s, 12 × 8 × 8 cells. Every minute and first crossing must reproduce the matching history row byte for byte after reading the line, 182 rows per design. A changed source, numerical environment or input that changes those rows prevents qualification. Investigate differences before making any comparisons.

The single HTML contains 40 records in a Base64 packet of big-endian binary64 values, ordered by design then time. Each record begins with 15 numbers. They are time in seconds, air, plate and central temperatures in °C, J, total and tagged vapour in g, then total and tagged cup and well mass in g for water followed by lipid. The next 768 entries use index x + 12(y + 8z). Each has temperature in °C, pressure in Pa, exposure fraction and the retained, mobile and total marked masses in mg for water then lipid. No precision reduction is used. The CSV gives cell centres in mm and all nine cell fields for both selected snapshots.

[check.py](check.py) independently decodes the display. It checks the hashes, schedules, domains and initial source mask, and recomputes central temperatures and aggregate balances from 30,720 cell records. The maximum reconstruction differences were 1.43 × 10⁻¹⁴ °C and 4.50 × 10⁻¹⁵ kg or less. The original history constrains global quantities, so this check does not independently validate each spatial value. The reference packet SHA-256 is `4576b7f0aa3bdadac7867467ba9b6a2714edaba04831ed672b7afad35c7bb630`. Rerun the decoding audit with `python3 -IB spatial/check.py main spatial-results`.
