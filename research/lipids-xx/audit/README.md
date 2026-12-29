# Could the original cells hold their contents?

**Read-only Lipids XX audit of four sealed XIX journals.** The old calculation conserves mass under its own permissive volumetric law. Interpreting its shape as dense, incompressible material at 900 kg/m³ creates a contradiction even if every active constituent could leave. The discrepancy is strongly localised.

## Reproduce

Use Python 3.9 or newer with the standard library. Run **sh run.sh ./full-check full** from the parent study folder. This builds the original Direct.pan, Closed.pan, Early.pan and Continue.pan and runs this audit automatically. To repeat just this stage from this folder choose a new output path.

```sh
python3 -IB packing.py ../full-check/sweep ./recheck
```

Compare against [the compact summary](reference/summary.csv), [whole-second history](reference/history.csv) and [selected material layers](reference/layers.csv). The [receipt](receipt.txt) includes input and output hashes, a damaged-file rejection, a second Python runtime on the same machine and a separate comparison to the historical Balance.csv. Only the binaries are inputs to packing.py. Reading a saved history verifies an interpretation of that trajectory. It cannot establish the physical properties of real food or validate an altered mechanical solution.

Byte identities are pinned to the recorded XIX journal checksums. The journal format follows Hob.State and Hob.Record, IslandRig, IslandBody and IslandFilm at [the published XIX baseline](https://github.com/aljoni/gastronomica/commit/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a). The earlier release/Independent.py documents the HOB1 offsets. The new parser independently evaluates shape from the displacement field, checks nested digests, and reads the phase, withdrawal and energy fields. No Core, graphics or rendered depths enter the tests. AI-assisted arithmetic and review.

## Necessary volume bound

Each reference element is a 5 mm cube. Its initial volume V₀ is 0.125 mL, mass 112.5 mg and active mass 22.5 mg. The other 90 mg remains in this element. Let f denote progress through the original active spectrum and w the fraction of that initial active mass removed. Internally liquid mass in mg is 22.5(f − w), with 0 ≤ w ≤ f ≤ 1. Internally unconverted mass is 22.5(1 − f). Both count towards required space.

For this benchmark, horizontal dilation λ is uniform. At each of four vertical edges J = λ² × current edge length / (5 mm). The determinant is bilinear across a cell, so its mean is the arithmetic average of those four values, and its minimum occurs at a corner. Multiplying the mean J by V₀ gives the integrated cell volume. The stronger corner test assumes locally uniform **reference** inventories sharing this deformation within each element. XIX enforces capacity only on the cell mean.

Consider a hypothetical fixed matrix density ρₘ in kg/m³ and both active phases at 900 kg/m³, all with additive volumes. Keep recorded masses and geometry fixed, with no transport of the matrix. Then

    J ≥ 720/ρₘ + 0.2(1 − w)
    φ₀ = 0.8 − 720/ρₘ
    d = 1 − 0.2w − J
    φ₀ ≥ d

Here φ₀ is the fraction of the original volume available as spare capacity under this interpretation. It need not describe a measured gas phase. With ρₘ = 900, φ₀ vanishes. A positive d measures a required volume excess, a negative d the reverse. For one common intrinsic density, the strongest sampled limit is ρₘ ≥ 720/(0.8 − max d). The historical numerical bound uses 2400 in the density slot, allowing 50% initial spare volume. The audit confirms the original element check. It supplies no evidence for any particular intrinsic density.

| History | Worst global d | Worst element d | Element peak time | Minimum matrix density from elements, kg/m³ | First failure even with matrix alone at 900, s |
|---|---:|---:|---:|---:|---:|
| Direct | 12.658% | 35.543% | 141 s | 1619.54 | 122 |
| Closed | 14.777% | 35.673% | 142 s | 1624.28 | 122 |
| Early | 6.954% | 34.560% | 259 s | 1584.52 | 211 |
| Continue | 12.912% | 35.543% | 141 s | 1619.54 | 122 |

These are extrema of 361 whole-second observations per history. The global d averages equal reference volumes before taking the maximum in time. The local test takes the maximum over elements and time. Timing of the true peak between samples remains open. The Direct and Continue thermal controls coincide through the 180 s switch. Early switches at 64 s. Closed removes access to external discharge. The Direct versus Continue volume ranking depends on the receiving grid in XIX.

**Worked check.** At 141 s a central basal Direct element has f = 1, w = 0 and J = 0.6445713. Its envelope is 0.0805714 mL. At 900 kg/m³ the matrix alone needs 0.1000000 mL. Even the impossible best case of deleting **every** active constituent from this element leaves 0.0194286 mL excess. With the recorded active inventory the excess is 0.0444286 mL. In contrast, the top layer has mean J = 1.00811. Increasing release alone cannot reconcile the fixed geometry and a dense immobile matrix. A mechanically re-solved experiment could of course adopt another geometry.

At 360 s Direct has 44 overfull elements, with 0.726938 mL excess. The 0.222010 mL of spare room elsewhere reduces the apparent global deficit to 0.504928 mL. Sixteen elements would still fail the matrix-only test. For a dense 900 kg/m³ body with the recorded mass and footprint the required **mean** height is 1000 × (6.897345 g / 0.9 g/mL) / (613.288 mm²) = 12.4961 mm. Even the recorded **peak** of 11.7427 mm lies below that mean. This is a kinematic requirement. A constitutive model must still determine the actual deformation, pressure, mode of compliance, transfer and work.

## Checks and columns

* The global and element volume identity must agree within 10⁻¹² mL. Cell counts and first failures use d > 10⁻¹², purely for reporting. Excess and spare sums keep the signed diagnostic components with no tolerance substitution. First failures for the matrix-only test require 0.8 − J > 10⁻¹². The hypothetical deletion in this bound never changes a stored mass.
* Mass and each lower/upper origin are compared with actual film inventories to 10⁻¹⁰ g. The film receives parcel enthalpy once and further heat from the metal. Both the film enthalpy identity and the body plus film debit against the pan require residuals below 10⁻⁸ J. These checks concern transfer bookkeeping only. The body thermal column already contains its latent component at 75 J per gram of retained active liquid.
* Layer 0 touches the pan. Layer 3 is uppermost. Layer rows cover selected seconds and the first failures and peaks in the summary. Cell IDs increase fastest with x, then y, then height. Symmetry-related ties can differ by a last bit. The first maximiser does not identify a preferred physical direction.
* Frozen scalar regressions use 10⁻⁹ absolute tolerance against rounded references in the displayed units and exact reference seconds. An initial Early fixture was transcribed as 0.345603360 and failed this check. Reading the displacement field again confirmed the first independent result 0.345603358654575. The corrected nine-decimal fixture is 0.345603359. Tolerance and journal data were unchanged.
