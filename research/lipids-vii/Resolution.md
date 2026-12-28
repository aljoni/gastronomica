# Resolution is part of the experiment

Can the numerical transport of a label be trusted simply because the total expelled liquid has stopped changing? **No.** Both the discretisation and the assumed mixing law matter. These tests refine the saturated [confined column](Column.md), independently from the prescribed [moving pulse](transport/README.md), the [nonuniform grids](refine/README.md) and the [three-dimensional warm problem](thermal/README.md).

## Compare first, then refine

In the column, only the first 160 s of compression are used for this test. Initially 37.64 µL of clear liquid separates the labelled band from the piston. Even the finest mixed stress solve expels only about 36.3344 µL. Source order therefore precludes any tagged arrival when dispersion is absent. The table shows the mixed-cell **tag** exported through the piston, using the independently conserved face rates. Absolute values in µL, with no physical detection threshold.

| Layers | 1/16 s | 1/32 s | 1/64 s |
|---:|---:|---:|---:|
| 640 | 1.12654 | 1.14124 | 1.14855 |
| 1,280 | 0.64110 | 0.66121 | 0.67116 |
| 2,560 | 0.31346 | 0.33978 | 0.35272 |
| 5,120 | 0.10792 | 0.13852 | 0.15374 |
| 10,240 | donor step refused | 0.03245 | 0.04612 |
| 20,480 | — | — | 0.00545 |

Use [the full record](scale-reference.csv) for actual recorded values, including failures. Dashes denote unattempted cases. The final column uses fraction-first arithmetic. At 640 layers even an additional temporal control at 1/8 s gives 1.09675 µL, **less** than the fine-step values. Stepping faster at fixed spatial resolution does not undo donor averaging. At 20,480 layers the 0.00545 µL tag estimate includes 0.0000480 µL that reached the bath by 160 s. These are calculated numerical artefacts for this exact ordered-flow control. They are not evidence for bypass channels.

## What broke, and why the alternative works

* **Standard.** Reconstruct each pressure from the nearly common applied load minus local elastic stress. Subtract neighbouring pressures, then take the difference of fluxes. Small absolute roundoff can dominate when the half-resistances and local target volumes shrink together. At 1/16 s the volume iteration refused 2,560, 5,120 and 10,240 layers. At 640 layers 1/32 and 1/64 s produced an inadmissible tensile trial. A rejected trial is not evidence of physical tension.
* **Mixed.** Retain the same backward-Euler constitutive and storage equations. At the start of each step form interior pressure differences directly from neighbouring effective stresses. Solve the tridiagonal pressure correction with the stress mismatch also on the right hand side. If current auxiliary stress is s, constitutive stress σ(e), tangent K, set Δe = [s−σ(e)−Δp]/K, increment s by −Δp, and increment each flux by its conductance times the pressure correction difference. Use the same damping fraction for all increments. This avoids redifferentiating two nearly equal absolute pressures at every iteration. The residual target remains 2 × 10⁻¹³ of each layer's reference volume with the same iteration cap. Also reject if the stress closure exceeds 32 or the Darcy pressure jump mismatch exceeds 128 floating-point units in the last place, at the corresponding pressure scale floored at 1 Pa. This is an alternative numerical treatment of the same equations. The original solver is still available.
* **A separate tracer limit.** At 10,240 layers and 1/16 s mixed stresses passed far enough to expose a donor step requesting more liquid than was available. The code refused. At 1/32 s it completed. At 20,480 layers and 1/64 s the historical arithmetic order failed at 21.09375 s. In an instrumented repeat the zero-based cell 19,604 reached about −8.56 × 10⁻³¹⁶ m³ of tag despite positive capacity. A tiny tag multiplied by the transferred volume underflowed into poorly resolved subnormal arithmetic before division by carrier volume. Calculate the bounded dimensionless transfer fraction **first**, then multiply by the donor tag. The same sign, availability, constituent-capacity and balance checks pass. No label is clipped and no weak arrival is interpreted as real. Even this order cannot resolve arbitrarily small fractions.
* **Spatial allocation.** A static mesh aimed at the known tracer improves one observation and worsens another at equal work. The independent [47-case study](refine/README.md) also tests the time integrator separately. A future adaptive scheme needs multiple observables, remap-error controls, explicit provenance conservation and a replayable refinement history. There is no moving adaptation in this checkpoint.

## Headless scaling and recovery

Use JDK 21, Python 3.9+ standard library and a fresh output root. The following commands run in this directory.

~~~sh
python3 -IB scale.py batch --method fraction --grid 640:.125 1280:.0625 10240:.03125 --plan
python3 -IB scale.py batch --method fraction --grid 640:.125 1280:.0625 10240:.03125
sh scaling.sh all-resolutions
~~~

Grid entries are layer count and step in seconds. This pulse test requires multiples of 20 to align the initial band, and binary reciprocal steps up to 1 s for exact event times. The callable Core accepts other step sizes. `standard`, `mixed` and `fraction` select only the numerical methods discussed above. The last uses mixed stresses and fraction-first provenance. No ingredient identity enters these choices. The configuration is recorded in `plan.json` along with a source digest and Java heap budget. Keep the matching commit. Repeating a command on the same root checks prior numerical receipts and skips completed cases. The per-case digest covers the plan and result, excluding operating measurements. Use a single writer. Interruptions within a job require restarting that job. The 5 s base checkpoints apply to the regular Branch Lab fixture.

For the six jobs at 1/64 s from 640 to 20,480 layers the plan totals 412,876,800 layer steps. A 16 MiB allowance plus 1 KiB per layer budgets 36 MiB at the largest grid before launching Java. The default configurable heap is 128 MiB. Native JVM memory, compiler, startup and filesystem costs are extra. The queue stores a few kilobytes of receipts rather than full fields or video. It checks space and volume identity between jobs, with a minimum scratch allowance of 4 MiB plus 8 KiB per result. This allowance covers the small streamed job outputs only. It cannot replace operating-system headroom or a volume supervisor. A full 20,480-layer field of five doubles per layer at every one of 10,241 instants would already cost about 7.81 GiB before text or metadata. Distinguish selective recording from resolution reduction.

On one Apple M2 Max with OpenJDK 21.0.13.1, the fraction-first 20,480-layer case took 106.16 s for 160 s simulated (~1.51×) including JVM startup, with 154,025,984 bytes peak process RSS. The 10,240-layer mixed calculation took 27.36 s at 1/32 s and 52.13 s at 1/64 s. These measurements include no graphical playback and are indicative single runs with concurrent workloads. They are not hardware requirements or general speed guarantees. Changing settings or hardware requires renewed numerical comparisons.
