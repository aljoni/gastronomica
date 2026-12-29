# Verification, uncertainty and negative results

## Evidence ledger

| Claim | Support | Boundary |
|---|---|---|
| Warmer butter was easier to penetrate under the reported protocol | [Study, reserved products and calibration](contact/Evidence.md). The cold-to-warm factor beat the training-mean baseline in RMS on all four comparisons | Three held products from one study. The factor underestimates all six 30-minute observations and worsens the worst log error for 30-minute hardness. Time out of refrigeration is not core temperature. No yield or hot contact coefficient follows. |
| Solid content alone misses network behaviour | [Permeability and confinement](mechanics/README.md). Two low-solid points per formulation fitted. The empirical power law had 0.305 decade log RMSE on four higher-solid marks versus 1.038 for a constant and 0.727 for the porosity comparison | All four nominal estimates overshot. Exploratory extrapolation of marks in one figure. At least two mistakes among 12 separate small-globule outcomes with a common monotone threshold. Raw plots excluded. |
| Output alone can hide the mechanism | Swapping internal and apparatus resistance preserved expulsion and changed the outlet pressure fourfold in the confined control. In the contact test different area histories gave almost identical thermal histories | [Pressure experiment](mechanics/README.md) and [changing contact](contact/README.md) are separate hypothetical systems. Neither validates the valve. |
| Pressure, retention and phase identity can be tracked conservatively | [Single donor](volume/ports.json) and [four donors](coupled/reference.csv), including zero access, zero pressure, asymmetric supply and matched heat | One-way supply, fixed scaffold, no refreezing after admission. No direct experimental validation. |
| More resolution can alter attribution | [Dynamic column](column/COLUMN.md), [3D recording](adaptive/README.md) and [uniform driver](volume/bench.py) | Quantitative local distributions remain mesh and closure sensitive. Coarse records cannot be trusted as solver checkpoints. |

The original cross-processing oil-loss assessment [remains open](mechanics/PLAN.md). The captions and descriptions did not give nine recoverable figure means in this retrieval. No reconstructed diffusion values were used as measurements. The separate [bulk analysis](mechanics/ASSESSMENT.md) was defined before fitting, after seeing the data trend. Both early plans are retained. The texture comparison [split](contact/PLAN.md) preceded the numerical extraction. These are small assessments within studies. There is no independent coupled cooking validation.

## Numerical references

[Thirteen Core cases](../../engine/core/src/test/java/org/gastronomica/PoreVolumeTest.java) cover the thermal eigenmode, isoviscous gravitational drainage, stationary storage head, rotations, reversal work, energy, flux, cancellation, fork and rejection. In a two-layer column without storage stiffness, full upper and empty lower, isoviscous and laterally uniform, the upper filling obeys ds/dt = −R s² with R = kρg/(φdμ). At Rt = 2 its exact value is 1/3. Halving the step from 1/8 to 1/64 s reduced absolute error from about 0.015815 to 0.001915. This is first-order time behaviour.

An [independent NumPy implementation](oracle/README.md) reconstructs both 16³ and 32³ histories by divergence of face fluxes. It reads the Java records for comparison only. All 19 summaries, all 33 sampled instants and 1,216,512 cell triples agreed within the declared tolerances. Maximum origin and temperature disagreements were below 8.4 × 10⁻¹⁶ of pore capacity and 2.9 × 10⁻¹⁴ K. Agreement verifies implementation of the same equations.

### Spatial and time studies

Single fresh JVM per row, on Apple M2 Max with 32 GB, OpenJDK 21.0.13.1, no graphics. Times include startup and CSV output. Peak RSS is from wait4, not heap allocation. Runs overlap other work including rendering, so times describe this host session. [All 9 CSV and resource records](volume/reference/) use the Return forcing on branch B, one-second recording barriers, variable explicit steps at safety 0.8 except where varied. A record contains the 19 scalars. Optional full cell files add 24 n³ bytes each. The 128³ trial needs 48 MiB per field triple snapshot and used only summary recording. Heap budgets 256 MiB through 64³, 512 MiB at 128³.

| Cells per edge | Simulated s | Steps | Wall s | Peak MiB | z centroid mm at 1 s | z at 32 s mm | Heat J at 32 s | A to right mg at 32 s |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
|16|32|661|0.268|60.42|16.992|5.752|7.819|245.69|
|24|32|1498|1.029|61.97|17.020|5.588|9.076|232.14|
|32|32|2689|4.028|62.52|17.036|5.512|9.754|224.46|
|48|32|6132|42.954|72.34|17.052|5.442|10.446|216.07|
|64|32|11004|275.492|91.36|17.061|5.410|10.791|211.57|
|128|1|1237|248.422|281.42|17.076|—|—|—|

The 128³ run resolved 2,097,152 cells for **one second only**. At 1 s the right-side mass from A still changes from 97.57 to 93.88 mg between 64³ and 128³. At 32 s, 32³ versus 64³ differs by 0.103 mm in height, 1.037 J in basal heat and 12.89 mg of A in the right half. Spatial refinement also shortens stability-limited steps. Holding 16³ fixed and changing safety over 0.8, 0.4, 0.2, 0.1 gives 661, 1306, 2598, 5180 steps and final heights 5.7520, 5.7550, 5.7564, 5.7572 mm. Heat changes by only 0.0052 J across these steps. The one-grid time study cannot bound space error. No reference here is declared converged. Largest absolute recorded energy residual across the nine runs was below 1.64 × 10⁻¹³ J.

The [16³ contrasts](volume/uncertainty.csv) are deliberate scale changes. Halving versus doubling k changes the predicted height from 9.90 to 3.76 mm and heat from 3.64 to 11.96 J. Changing K from 60 to 240 Pa gives 5.30 to 6.73 mm. Varying permeability can dominate discretisation changes. None of these ranges is a measured probability distribution.

### Release checks

At 16³, 32 updates/s and 90 Pa the 260 mg synthetic source finishes with 73.409 mg crystalline and 25.524 mg held liquid. The cube receives 161.067 mg, of which 56.760 mg sits below its midpoint. Closed supply leaves 176.428 mg liquid in the donor with no delivery. At 45 Pa, delivery is 119.345 mg. A zero access rate also stops release. Turning off basal heating removes about 0.0195 J of heat with negligible mass change in this short test. Supply is one way. Spatial refinement at 32 updates/s from 8³ to 32³ changes delivery from 161.445 to 160.688 mg while the lower half changes from 62.381 to 53.243 mg. The initial height of admission depends on pitch.

At 16³, 1, 8, 32 and 128 updates/s delivered 168.987, 161.887, 161.067 and 160.819 mg. These controls refine the operator splitting and can force shorter transport steps. Maximum absolute whole-second residuals over accepted cases in [ports.json](volume/ports.json) were below 5.5 × 10⁻²⁰ kg and 1.23 × 10⁻¹³ J. Instantaneous inlet, bath and internal dissipation are distinct terms in the combined ledger.

At 16³ and equal total conductance, a 1:3:5:7 heater pattern delivered 143.324 mg compared with 161.067 mg for uniform contact. Replaying the exact heat increments equally across four wells delivered 142.347 mg and missed the relocation of 13.148 mg of origin A to the opposite half. The sign of the small delivery bias changed with lateral thermal links or a change in supply pressure. See [four wells](coupled/README.md) for all 31 cases, including matched-energy controls and numerical sensitivities. Equal heater conductance does not guarantee equal heat.

### Adaptivity and failure record

* **Evolving one-dimensional grid.** At the same indicator threshold the label-aware rule used 83 splits and 25 merges. Peak minority profile discrepancy against the mixed uniform 512-layer reference fell from 96.88% to 34.65%. Uniform 128 gave 33.65%. This demonstrates a cost trade-off, not dominance. Even the mixed reference differs from ordered attribution. Mechanical energy changes due to remapping are separately booked. This is isothermal.
* **3D recording only.** Dynamic 218–5405 leaves per snapshot used 8,028,972 logical bytes versus 25,952,256 raw for the 32³ history. The reconstructed face-flux relative L1 diagnostic averaged about 44.2%. Halving tolerances still leaves about 27%. At 4096 leaves the joint indicator improves origin A over uniform grouping but worsens B. Keep full-state checkpoints or recompute. No 3D solver speedup is inferred.
* **Clock failure.** At 2²⁹ s, integrating 0.625 ulp while advancing one ulp gave upper filling 0.76189 instead of approximately 0.66667 even with a tiny energy residual. Integrate the actual representable interval within the step bound. Refuse sub-ulp steps. The earlier energy-only check would have missed this. The full resolution suite was repeated after correction.
* **Rounding.** Encoding the maximum qualified temperature then dividing could yield 60.00000000000001 °C in a test. Decode the exactly encoded endpoint. Reject true energy excess. In a 36-port test 36 separately rounded full-draw shares summed to 1.0000000000000002. Sum pressure gaps before division, then distribute the allowed draw. No inventory clipping.
* **Genuine refusal.** A 24³ receiver at 9 Pa with access 1/s at a 1 s coupling interval passes through 5 s in the single-source experiment, then would overrun supply pressure. Reject that update. At 32 intervals/s the protocol completes. The distinct four-well test has its own refusal. Neither refusal is a physical failure time.

## Reproduction record

The research branch passed 558 Core and 64 CLI tests with no skips, plus Javadocs. Repeating the initial Lipids I study reproduced all its reference checksums. The original 512-cell 25 µs-step boundary is 82.525 ms, followed by refusal at 82.550 ms. [The historical report](../lipids/README.md) explains the slope and half-space comparison. A separate packaged application is outside this branch.

The [renderer checks](volume/VolumeViewCheck.java) compare 750 sectional picks and 1,024 independent chord measurements. Both [verified projects](volume/) reopen through fresh calculation and identical SHA-256 results on this JDK. Use the supplied numerical checks to investigate any difference on another platform. Never replace a historical digest to bypass a discrepancy. The 18 s offline test contained 1,080 frames at 3840 × 2160, 60 fps, no audio. Every timestamp was checked, and mean absolute decoded channel errors at five sampled frames were below 1.53 digital levels on 0–255 against native rasters. A local renderer may differ with fonts and platform arithmetic. Verify units, labels, branch, camera and grid seams visually. For a same-host rerender compare PNG bytes first and use mean channel error below 2 and 99th percentile below 16 for encoded samples. Do not apply a pixel tolerance to scientific data.
