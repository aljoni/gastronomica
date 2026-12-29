# Lipids IX · What survives a cycle?

**Two samples can absorb the same heat on warming and give back different amounts on cooling.** A numerical experiment asks when the composition of a withdrawn liquid could be detected that way. Two additional studies challenge how we assign a liquid to its source and how we recognise irreversible mechanical change.

[![Calculated return curves](plates/Return.jpg)](plates/Return.png)

**[Download the three offline instruments](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-ix/research/lipids-ix/downloads/Lipids-IX.zip)** · [SHA-256](downloads/SHA256SUMS) · [4K thermal plate](plates/Return.png) · [Measured and fitted mechanics](mechanics/comparison.svg) · [Evidence and cold-start limits](Evidence.md)

Extract the ZIP and open **Start.html** in a current browser. The readers work without a server. Play or pause the two time-based studies, inspect the fitted observations in the third and export CSV. All display existing results. Changing the physical calculation requires running the corresponding study.

## Findings

| Question | Result | Status |
|---|---|---|
| [Does an apparent feed balance test conservation?](fractionation/README.md) | In the milk-fat study, both feed assays are reconstructed from products. In the independent poultry-fat paper, even the most favourable common yield leaves a maximum error of at least 1.51 percentage points across the seven apparent fatty-acid balances. | Published observations and arithmetic checks. No calibrated selectivity. |
| [Which liquid was withdrawn?](phase/README.md) | With two selective 3 g draws, the difference in cooling heat is 222.98 J in a reversible control, 89.40 J at assumed finite rates and zero with fixed inventories on cooling. | Conditional model with source-specific heat scales. No measured cooling rate constant. |
| [Can correct energy hide a wrong origin?](adaptive/README.md) | On the insulated return, cell re-equilibration changes liquid assigned to A by 0.7513 mg in magnitude while global liquid changes by at most 0.000444 mg. Separately carrying phase inventories and reconstructing them within each origin improves local accuracy. | Manufactured reversible motion, 85 trials. No evidence of physical diffusion or molecular trajectories. |
| [Does smaller hysteresis identify damage?](mechanics/README.md) | An exploratory weakening arm predicts the direction of second-loop change for 15/15 alginate cylinders. It misses stress loss in the compression pauses. The simpler Maxwell model performs better on that observable. | Fits and held specimens, with additional new companion observations from the same deposit. No independent mechanism validation. |

[![A smaller loop, a missed pause](mechanics/comparison.svg)](mechanics/README.md)

## Reproduce

Start with a clean clone. The main run uses JDK 21, a C++17 compiler, a POSIX shell and Python 3.9+ standard library. No desktop or downloaded dataset is needed. Provide a fresh output directory with at least 150 MiB available. The run rebuilds the thermal and transport calculations, checks the independent Newton implementation, regenerates the mechanical reader and plate from published summaries and assembles the offline package. It leaves the original references untouched.

~~~sh
git clone --single-branch --branch research/lipids-ix https://github.com/aljoni/gastronomica.git
cd gastronomica/research/lipids-ix
out="$PWD/experiment"
sh run.sh "$out"
(cd downloads && shasum -a 256 -c SHA256SUMS)
cmp "$out/Lipids-IX.zip" downloads/Lipids-IX.zip
~~~

`cmp` is a same-environment test. Encoder versions, compilers and formatting can affect bytes. Compare the extracted files, [thermal metrics](phase/reference.json), [transport metrics](adaptive/summary.csv) and [verification details](Verification.md) before interpreting differences. The downloadable package has internal checksums. Rebuilding a generated package with changed parameters is a new experiment.

* [Change thermal resolution or draw and regenerate a reader](phase/README.md#reproduce). This includes the optional 4K Python renderer and its colour specification.
* [Set the transport grid, reconstruction and refinement controls](adaptive/README.md#run-and-inspect). Separate sensors expose visible and weak errors.
* [Reanalyse the original hydrogel archive and rerun the splits](mechanics/README.md#reproduce) with NumPy and SciPy. The source digests are pinned.
* [Check both fractionation publications against original sources](fractionation/README.md#optional-source-recovery) under the respective source terms.
* Optional offline UI checks use Node.js, Playwright and Chromium. Extract the ZIP, then run `node browser.cjs /absolute/path/to/extracted-folder` and `node mechanics/check-viewer.cjs /absolute/path/to/extracted-folder/conditioning.html`.

## Boundaries

A reusable [Core cell](../../engine/core/src/main/java/org/gastronomica/PhaseCell.java) accepts physical quantities and explicit hypotheses, independent of recipe names. No released Studio behaviour changes here. No predictive hot-pan butter, spontaneous liquid release, blended-fat chemistry or physical validation. No food safety guidance. AI-assisted analysis, software and diagrams. [Credits, source licences and changes](Credits.txt) · [Original investigation design](Notebook.md) · [Lipids VIII](../lipids-viii/README.md).
