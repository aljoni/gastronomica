# Prospective isothermal yolk screen

Recorded locally on 2026-12-26 at 17:38 UTC before a targeted search for numerical gelation-time data. This is a transparent sequencing record and a record of the predictions available before searching. There is no independent timestamp authority or guarantee that other contributors have never seen a given result. Prior background reading included the 2023 Nature Communications egg-yolk X-ray study, heated egg-white dispersions, food gel and dry thermal analysis literature. Exclude these as prospective endpoint evidence.

## Selection

Seek direct published gelation times for unmodified, full egg yolk held isothermally at 60–90 °C. Use the first accessible data series with explicit numerical measurements and all its comparable temperatures, no outcome filtering. Prefer mechanical gel onset from the storage/loss modulus crossover. Exclude whole shell eggs, yolk fractions, added solutes, dilution, drying, temperature sweeps, time spent ramping the apparatus if separable and previously consulted studies. Record assay differences. A different endpoint or a paper with no explicit onset times can only support a descriptive external check. If only unlike endpoints are available, report the mismatch without pretending to validate.

## Locked calculation and comparison

Each run uses built-in yolk at the stated temperature, two equal insulated cells, no gradients, 1 s advances for 3600 s. The contact geometry is irrelevant under insulation. Use the first positive connected network fraction, compared with first crossing 0.5 coagulated protein and first crossing the inherited firmness index of 0.5, evaluated on the same history. Temperatures between integer nodes use linear interpolation on log time. Compare individual signed errors in seconds and mean absolute log10 time ratio on uncensored points common to all three models. Report direction and number of censored comparisons separately. Also report how many predicted times are within a factor of two of measured time, a screening criterion only. No fitting or re-ranking of sources by performance. Retain discrepancies, including if an old proxy outperforms the new one.

## SHA-256 at freeze

- Structure.java 485563fb1637807f4dd8f77ec0a2fcf6a31505aa3770b83e1f4376a44ffe9e8f
- MaterialState.java 47990b60c792ce6d9353fb754c8a3a3c5f47c64fc9888d1e921565939299ea02
- MaterialStateStudy.java 34602ec047a6d3095d570b5b4ec1d00d31df0844730ae02223596a60c5b4666f
- yolk.tsv 353f93d5ce8d0f8c8934d026536a7adcfce127f552c70273cb830403d30945bb
- dry.tsv a71f1fde68f4074bd7799b4b1877e57de7984cc51ef6193ff9bd586ebf06719c

Dry Table values are extrapolated sensitivity scenarios under a fixed rate law. They have no holdout status.
