# Verification record

Reproduction on an Apple M2 Max. This measures numerical consistency on one platform. No estimated physical error bar or calibrated kitchen behaviour.

| Check | Result |
|---|---|
| Java 21 regression and documentation | 536 Core and 64 CLI tests passed, no skipped tests. Both Javadoc tasks passed. Includes analytic isothermal holds, implicit heating, zero-input warming during crystallisation, packet balance, endpoint, depletion and refusal tests. |
| Lipids I history | 11/11 outputs matched [archived hashes](../lipids/reference.sha256), including hot-face rejection at step 3302. |
| Fractionation | Verified 12 joint intervals by independent inequality evaluation, plus coarse minimax search at 100,001 yields. The poultry mass-fraction and thermal closure tests both fail as described in [F2](fractionation/README.md). |
| Thermal | 45 imposed-temperature states and 20 bath runs × 241 records. Independent [Newton reference](phase/newton-reference.json) on the four main histories. Sweep discrepancies are recorded by observable in [reference.json](phase/reference.json). Last-column energy residual below 3.6 × 10⁻¹¹ J. |
| Adaptive | 85 cases including 393,216 fine-equivalent positions. [Summary](adaptive/summary.csv) · [audit](adaptive/reference.json). Three origins. Max mass error 9.67 × 10⁻¹³ mg or smaller, max energy error below 1.75 × 10⁻¹³ J. A local error can persist despite these balances. |
| Hydrogel | Ten tests passed. Fixed 3/2 specimen partition, full and reduced sampling. 15 alginate records and five eligible newly examined records from the same archive. Sixteen exclusions preserved. All four numerical artifacts reproduced byte for byte on replay from raw ZIP. |
| Offline readers | Local JavaScript with networking disabled. Tested links, numerical contrasts, play, pause, rewind, field changes, position selection, CSV export and 390 px width. Also 49 distinct pairs of mechanical laws and 200 condition combinations. No browser-supplied calculation substitutes for the prescribed experiments. |
| Recovery | Fresh checkout from an independent mirror reproduced the offline archive, both sizes of the thermal plate and the mechanical vector plate with byte agreement in this environment. |

## Commands and numerical scope

Use the [main command](README.md#reproduce), the three linked study guides and [optional source audit](fractionation/README.md#optional-source-recovery). From the repository root, run the following in a new test directory.

~~~sh
( cd engine && ./gradlew --no-daemon :core:test :cli:test :core:javadoc :cli:javadoc )
d=$(mktemp -d)
here="$PWD"
sh research/lipids/run.sh "$d/first"
(cd "$d/first" && shasum -a 256 -c "$here/research/lipids/reference.sha256")
~~~

Phase comparison tolerances are 10⁻⁹ absolute or relative on the summary, with tighter local checks in [audit.py](phase/audit.py). The independent inversion is checked against result rows, independent of the solver's reported residual. The nominal run draws 3 g. Changing that input to 2 g with 96 sub-bands per interval and 8 steps/s regenerated a separate reader starting with 15.222 g liquid after the draw versus 14.222 g in the reference. No original history was overwritten.

The first endpoint search could return a positive increment at an exact zero lower bound. A second counterexample debited a positive amount too small to alter a floating-point source. Both now have explicit controls. Midpoint refinement resolves only the assumed spectrum. It does not increase the number of experimental knots. In the transport study the straightforward limiter failed on roundoff, and independent redistribution of the phase channels could worsen local profile errors. See [rejected alternatives](adaptive/README.md). The mechanical follow-ups include [post-hoc decisions](mechanics/Posthoc.md).

Reference environment used a JDK 21 toolchain, Apple Clang 21 with floating-point contraction disabled, Python 3.9.6 for the primary readers and Python 3.14 with NumPy 2.6.0, SciPy 1.18.1 and Pillow 13 for extended checks. Measured costs in the respective [transport](adaptive/README.md) and [mechanical](mechanics/README.md) reports are run-specific. Builds with different libraries or fonts may change pixels, compressed bytes and final printed digits. Verify plotted data, inspect any changed model selection, and record all discrepancies. A successful numerical replay does not validate a physical mechanism.
