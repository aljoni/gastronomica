# Lipids XIII verification notebook

[Experiment guide](README.md) · [Model and units](Model.md) · [All study endpoints](endpoints.csv) · [Material evidence](evidence/README.md) · [Experimental design](evidence/Validation.md)

## What survived cooling?

The [A–F series](Histories.java) uses 4³ cells, a 16² collector, 15 °C initially and gravity throughout. The hot and cool support settings are 55 and 15 °C. These six runs are sealed. At **720 s** they have different temperatures. Height is highest top node above the guide. Footprint sums current basal faces. Means weight each initial volume equally. Values are rounded for reading.

| Input history | Height mm | Contact mm² | Mean °C | Mean p |
|---|---:|---:|---:|---:|
| A · cool throughout | 19.645 | 410.40 | 15.00 | 0 |
| B · hot throughout | 12.566 | 987.91 | 54.27 | 0.3745 |
| C · cool after 180 s | 18.242 | 497.86 | 19.49 | 0.1017 |
| D · as C, reheat at 420 s | 13.020 | 905.21 | 48.27 | 0.2521 |
| E · three cycles with 120 s per leg | 15.063 | 664.84 | 28.00 | 0.2757 |
| F · as C, 40 Pa from 60 to 120 s | 18.081 | 508.50 | 19.46 | 0.1149 |
| XII law · C with p locked at zero | 19.634 | 410.42 | 20.31 | 0 |

At **3000 s** all sealed C and XII cells are within 0.001 K of 15 °C. Both regain μ = 1600 Pa everywhere. The reversible control returns to the cold gravity-supported height 19.64465 mm. C reaches 18.24266 mm with 497.85 versus 410.40 mm² contact. Mean p remains 0.10166. The gravitationally loaded height difference is **not** an unloaded permanent strain. The model supports arrested reference evolution without mechanical annealing. Reverse yielding under sufficient opposite drive is allowed. The thermal law itself has no rate-dependent memory.

Repeat the AtRest input changing only n. The comparison survives refinement. Its magnitude is mesh dependent. A kinematically admissible guided calculation does not establish the accuracy of the support constraints.

| n per edge | Reversible height mm | Evolving height mm | Evolving contact mm² | Mean p |
|---:|---:|---:|---:|---:|
| 3 | 19.6391 | 18.4026 | 482.01 | 0.08620 |
| 4 | 19.6447 | 18.2427 | 497.85 | 0.10166 |
| 5 | 19.6479 | 18.1651 | 507.22 | 0.10958 |
| 6 | 19.6499 | 18.1286 | 513.44 | 0.11321 |

### Matching preparation conditions

In the [70-run mould study](mould/README.md) thermal preparation alone produced identical subsequent responses. With imposed hot compression, a gripping fixture could return a cylinder to matching dimensions at 15 °C with identical mass, phase and composition. B+ needed 0.0669 N tension to hold the match. Thus the boundary reaction is distinguishable. On release, B+ reached 19.1512 mm after 30 s against 20 mm for the unworked control. Common heating produced a 1.2042 K difference, reduced to about two millionths of a kelvin with reference-area thermal contact. That is a mechanistic counterfactual. A casually filled mould cannot supply arbitrary tension. No independent crystal-memory mechanism was found in the synthetic equilibrium model.

### Opening a drain

In Outflow B (5³, 420 s) 6.686363 g remain and 0.513637 g have entered the tray, 0.212672 g from the lower half and 0.300965 g from the upper half. Peak depth is 0.84505 mm. The mass centroid is 11.4133 mm from the left rim, well beyond the 4 mm inlet. The CSV column mean_travel_mm reports that **coordinate**, not parcel distance. An empty tray has undefined centroid. The support and collector are separate. The plumbing supplies the drop and fixes the inlet. No natural escape path has been identified.

At 4³, 720 s, replacing evolving thermal contact by constant initial area changes collection from 0.509843 to 0.469688 g. Halving and doubling the hypothetical mobility changes it to 0.337710 and 0.708518 g. Contact and conductance can confound a collected-mass fit. At 3000 s the standard drain still holds 0.509843 g in the tray with peak depth 0.553218 mm, very nearly the uniform depth. There is no return or freezing law there. Retention follows the closed vessel. Flatter geometry follows the calculation.

## Numerical resolution

Use the 300 s open experiment for separate refinements. The default transfer split is 0.25 s. The 4³ specimen then uses 24 body substeps per split. Each tray integration adapts to depth. Output timing is separate. Fixed one-second calls generate study rows every ten seconds.

| Change | Collected g | Diagnostic |
|---|---:|---|
| Specimen 4³ → 6³ → 8³ | 0.441352 → 0.446374 → 0.448774 | Height 18.029 → 17.933 → 17.877 mm. Contact 501.26 → 516.72 → 524.51 mm² |
| Body timestep multiplier 1 → 1/8 | 0.441352 → 0.441337 | Peak depth 1.04782 → 1.04781 mm |
| Split 1 → 1/16 s | 0.442140 → 0.441093 | Peak depth 1.03907 → 1.05169 mm. This also repartitions the body steps |
| Tray 8² → 64² | 0.440710 → 0.441520 | Centroid 8.608 → 8.563 mm |

The upper-origin amount moves from 0.248170 to 0.250702 g on 6³ → 8³ while the lower moves from 0.198204 to 0.198072 g. Coarse odd grids introduce an additional midplane mixing assumption. No continuum error guarantee follows from small global differences. In a separate [192² similarity test](film/README.md) the depth error is about 0.047%, yet a source label has 8.82% relative integrated absolute error and counting all positive cells overreads area by 9.64%. Apparent wetting, exact source trajectories and reconstructed contact angles are unsupported. The static cap contact benchmark remains separate.

## Checks and disagreements

* [XII regression](MemoryCheck.java) checks exact positions and temperatures every second for 600 s on 4³ with evolution disabled. Independent point tests cover opposite flow directions and arrest. The [NumPy reconstruction](oracle/README.md) of 6,480 steps at 3³ first failed two preset tolerances. It had used old temperatures for fluxes before accounting for plastic heat. With the documented split, maximum errors were 2.43×10⁻¹⁷ m, 6.04×10⁻¹⁴ K and 8.33×10⁻¹⁶ in p. Both calculations remain reproducible.
* [Transfer check](film/HandoffCheck.java) independently assembles head, origin mixing, heat and gravitational work for 40 transfers with a mid-run restore. Worst discrepancies were 6.89×10⁻²¹ kg, 1.47×10⁻¹⁴ J thermal, 1.83×10⁻²⁰ J mechanical and 1.43×10⁻¹⁴ K donor temperature or less.
* [Independent readback](oracle/decode.md) checked 3,194 side observations across seven pairs. Maximum absolute inventory discrepancy below 4.34×10⁻¹⁹ kg, thermal transfer below 1.97×10⁻¹² J and total energy residual below 2.40×10⁻¹¹ J. The rig rejects mass or per-origin errors reaching 10⁻¹² kg and total imbalance reaching 10⁻⁸ J. These checks do not test physical model accuracy.
* [Negative and continuation tests](lab/Checks.java) exercise complete extraction, no double withdrawal, cooling and reheating, damaged or truncated records, invalid interventions, interruption rollback, identical consecutive steps after restart, direct versus branched calculations and section volumes. A 10,800.1 s fractional clock exposed accumulated partition roundoff of 6.497×10⁻⁹ s. Preserve the actual clock in the checkpoint and replay the call partition. The timeline uses the nominal intervention schedule. An early table writer emitted literal separators. Only decoded, regenerated CSVs are referenced here.
* In [XI](../lipids-xi/Verification.md) a compressed 3D display reconstruction gave about 44.2% mean relative L1 face-flux error. A screenshot, camera, summary table or rounded mesh cannot restart these calculations. MEM-1 records retain both systems, displacement, enthalpy, phase, local p, removed inventory, clocks, origin and energy ledgers, parameters and integrity information. Derived stresses and forces are rebuilt. External drag has no momentum variable. No independent damage or contact-line history exists to restore. Exact restart assumes matching solver version and inputs. Hashes check corruption, not authorship.
* The historical Lipids I references (11 files), XII standalone suite, Core (558 tests) and CLI (64) passed locally. No release application changes are required. The original 82.525 ms butter evidence boundary and historical chicken restrictions stand. No culinary safety claim follows.

## Cost and remaining experiments

Apple M2 Max, OpenJDK 21, headless, single timings including JVM warm-up effects. The 300 s mesh series took 2.46 s at 4³, 18.69 s at 6³ and 79.55 s at 8³, with about 249 MiB peak process RSS across the sweep. The linked 6³ AtRest pair including journals took 210.48 s for 3000 s per arm, 411 MiB process peak and 3,066,465 bytes saved. Memory, Outflow and AtRest default files take approximately 1.72, 1.92 and 0.99 MB. Presentation rate is independent. Refine only after checking cost and each target observable. Independent arms and studies admit parallel execution. Any adaptive remap would need tests on p, local work and both tracers.

The next useful test is a [controlled release and recovery experiment](evidence/Validation.md) with independently measured contact, load, tissue or network response, apparatus storage and oil mass over time. Distinguish creep from irreversible change by changing recovery duration and test stress. Real butter additionally requires an emulsion, measured thermal histories, evolving permeability and contact-line physics. Experimental comparisons bound claims about mechanisms. They cannot calibrate this synthetic specimen by analogy.
