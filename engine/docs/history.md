# Research data and reproducibility

This repository contains Core 0.10.0 and a selection of original experiments. It starts with one public source snapshot. The complete earlier research working files, including copies of observations used during development, remain outside the public history.

## Reproduce numerical behaviour

From the `engine` directory with JDK 21, use the following POSIX commands.

```sh
./gradlew clean build :cli:installDist
mkdir -p build
./gradlew -q :core:moistureVerification > build/verification.tsv
sh tools/reactions/run.sh
for name in ramp sensitivity exposure; do
  cmp "tools/reactions/$name.tsv" "build/reactions/$name.tsv"
done
(cd tools/shrinkage && java -cp ../../core/build/libs/gastronomica-0.10.0.jar VerifyClosure.java)
(cd tools/beam && shasum -a 256 -c freeze.sha256)
cli/build/install/gastronomica/bin/gastronomica --json examples/long-proof.gastro
```

See [numerical checks](verification.md), [reaction diagnostics](reaction-audit.md), [laminate verification](strip-mechanics.md), [receiver balance](pool.md) and the [volume law](shrinkage-evaluation.md). The public reaction tables contain simulated values only. Compare `build/verification.tsv` with the [earlier refinement study](data/moisture/verification.tsv) as a historical reference. Decimal round-off may differ between JDK builds.

## What requires external sources

The public summaries link to the studies, describe scoring choices and retain the main outcomes, sensitivities and negative findings. They omit the digitised curves, transcribed observations, measurement-dependent fixtures, full study snapshots, per-observation residuals and charts based on those data. Earlier numerical scores describe their original model versions. A public build alone cannot regenerate them.

For an independent reassessment, obtain the cited sources directly under their terms. Keep extracts outside the checkout. Record the source edition, treatment, units, figure calibration, uncertainty, moisture basis and sampling location. Resolve all eligible conditions before scoring. Group observations by paper and unit. Report every eligible failure. Treat the previously examined studies as development evidence, including if the observations are digitised anew.

* [Proofing](retention.md) compares three-hour gas coefficients with equal weights per study. The five study-specific regression cases are absent from this distribution. The simulated example and material balance checks remain.
* [Spatial](spatial-validation.md) and [porous](moisture-results.md) comparisons separate analytical checks, model predictions and published observations.
* [Shrinkage](shrinkage-evaluation.md) and [directional contraction](strip-comparison.md) use published water or mass loss as an input. They do not establish predictive accuracy for temperature, yield or bending.
* [Yolk setting](material-state.md) compares simulated event times to a rheometric crossover. [Lipid release](pool.md) has substantial error under a reconstructed protocol.

The six [external tissue profiles](animal-inputs.md) include USDA FoodData Central data available under CC0. Catalogue model parameters, analytical results and numerical simulation outputs are distinct from measured reference data. Nothing in this repository establishes food safety.
