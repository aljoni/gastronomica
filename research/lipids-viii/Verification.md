# Verification ledger · Lipids VIII

These observations describe one Apple M2 Max host with 32 GiB RAM. The primary run and independent Git recovery used separate directories and processes on this host. Recovery is a reproducibility check, not replication by an independent laboratory. Hardware, compiler and browser coverage is limited.

## Evidence and negative results

| Question | Controls and result | Remaining uncertainty |
|---|---|---|
| Can a measured force history reveal irreversible deformation? | [15 alginate specimens](porous/README.md), 45 cycles, 6 whole specimens withheld. A single relaxing mode won all group training comparisons. A slider won all three held-out group stress scores. Both missed the direction of the second-cycle area change on 15 of 15. | Removing a training specimen can reverse the winner. Gaps, preload, rate, ageing and fixture effects matter. Loop area is not a permeability or a direct measure of permanent damage. |
| Can a collector distinguish apparatus and specimen? | [360 blank and 2,304 plug records](receiver/README.md), two independent solvers, analytic limits, held-out reversals and valve challenge. Two blank curves coincide to 1.8 × 10⁻¹⁵ µL despite a 1.182 kPa pressure difference. A 5% unrecognised compliance change fits perfectly and biases R by −16.95%. | Synthetic rig only. Measure chamber pressure or calibrate the valve, check a third condition, resolve signed flows and stored liquid separately. |
| Does selective removal preserve phase identity? | [18 fixed-array trials](phase/README.md), three fresh-process continuations including two altered futures, 9,036 endpoint probes, selective and proportional withdrawals, ten temperature cycles. Energy residual below 10⁻¹¹ J across the recorded array suite. Six assembled 20 g one-cell controls. | Calorimetry and phase assay differ. A transition-energy allocation is required. Matching an outlet mass or a final temperature does not validate that allocation. |
| Can refinement conserve origin? | [61 pulse cases](adaptive/README.md), three labels and independent spectral and nonuniform comparisons. Maximum drift 1.14 × 10⁻¹² mg or less. Near-zero negative tails and cumulative drift rejected several superficially reasonable methods. | Resolution depends on the observable. This is diffusion in a prescribed liquid coordinate. It is not a larger rerun of the VII solid mechanics model. |
| Can results be recovered? | Clean restoration from a separate Git mirror. Full reproduction including raw-data comparison, ZIP and full-resolution plate matched the originals on the test host. Reproduced all 183 VII references from a separate parent checkout. | Numerical tolerances and case checks are the portable contract. Fonts, renderer, ZIP libraries, fitting routines and floating-point environments may change bytes. |

## Execution

* Apple Silicon, JDK 21, Gradle 9.5.0, Clang C++17, Python 3.9 standard library for the main numerical harness. Raw mechanical refit with Python 3.14, NumPy 2.6.0 and SciPy 1.18.1. Plate uses Pillow 13.0.0. No GPU required. See each study for units, parameter provenance, numerical tolerances, assumptions and failure logs.
* From `engine` on a **complete checkout**, run `./gradlew --no-daemon :core:test :cli:test :core:javadoc :cli:javadoc`. Offline verification used an existing dependency cache. 529 Core and 64 CLI tests, zero failures, errors or skips. A first engine-only export omitted the historical CLI study sources outside that folder and failed compilation. Recovered the complete source tree. No test omitted. From the root on the parent revision run `sh research/lipids-vii/reproduce.sh NEW_DIRECTORY` for the historical check.
* [Rebuild](README.md#reproduce) from a clean directory. 7 mechanical unit tests and all fit and sensitivity references passed, including native cadence and different force tare. The raw archive digest is pinned. No software installation, experimental observations or saved histories were used from a private kitchen.
* Verified independent Python calorimetric inversion on 23,424 cell records. The worker compared against Java over four branches, each 48 new frames × 3,072 cells × five quantities. Maximum temperature difference below 1.5 × 10⁻¹⁴ °C. Domain, corruption, incompatible intervention, thermal stability and apparatus refusals retained. See [phase checks](phase/check.py), [endpoint tests](phase/Difference.java), [browser calculation](phase/check-fork.cjs) and [receiver audit](receiver/audit.py).
* Offline Chromium 159.0.8154.6 tested the extracted package. Four pages opened from Start. The tests included three planes and six fields, two actual worker recalculations, restoring the recording, 122 CSV rows, 180 specimen/cycle/model combinations, missing samples, signed reversal, tracer labels, controls and narrow widths. The [logic test](receiver/check-viewer.cjs) independently exercised 1,152 interface samples. These are research tools with limited desktop coverage.
* Display review caught spurious small differences between round-tripped and full precision channels. Both histories now use the same display quantisation with explicit difference bounds. The numerical export identifies its precision. A break in the affected chart prevents an instantaneous withdrawal looking like a gradual loss before the scheduled draw.

## Cost and scale

Three fresh Java processes per resolution. Each simulates 600 s at 0.25 s per step with 45% withdrawal, split energy, 10 °C initial state, 34/11/34 °C baths and 140 W/(m² K) strong contact. Includes startup, binary fields, ledgers and three full checkpoints. Java heap capped at 224 MiB. Timings are measured with concurrent workloads and should not be read as guaranteed interactive performance.

| Cells | Updates | Elapsed s | Median s | Peak RSS | Recording |
|---:|---:|---|---:|---:|---:|
| 3,072 | 7,372,800 | .60, .51, .51 | .51 | 209.1 MiB | ~7.6 MiB at 10 s intervals |
| 82,944 | 199,065,600 | 5.15, 5.07, 4.95 | 5.07 | 219.1 MiB | ~30 MiB at 120 s intervals |

The changing recording interval prevents a direct throughput scaling claim. The adaptive 131,072 fine-equivalent pulse with 4,096 steps per half took 8.67 s and 34,848,768 bytes peak RSS in a separate repeat. [Adaptive timing](adaptive/README.md#resource-receipt) includes the first measurements. Numerical computation and playback are separate. The main full research rebuild including compilation and mechanical refit took 108.3 s, the clean mirror rebuild 107.2 s. Allow ~171 MiB output plus the independent raw file, source, tools and caches. Confirm available space first, especially for custom runs.

## Interpretation

Separate empirical comparisons, synthetic parameter recovery, mathematical verification, numerical refinement and held-out specimen scoring. None establishes independent physical validation for a fat in a pan. The [proposed next experiment](Next-alpha.md) addresses that gap. AI-assisted development and analysis. [Attributions and data terms](Credits.txt).
