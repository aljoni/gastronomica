# Two origins · Why a narrow band disappears

**The original 127% error is reproducible. There are two separate problems.** Averaging can lose the initial position of a label inside a cell. Repeated advection can then put that label in places *no* subcell arrangement could have reached under ordered flow. Preserving order helps in this special case. When one layer stops while another continues, a single ordered stream can be **200% wrong** despite correct net flux and total mass.

[Protocol](Plan.md) · [6,105 numerical scores](tables/Pulse.csv) · [Prior confined passage](../../lipids-xvi/trace/README.md) · [Earlier film](../../lipids-xv/trace/README.md)

All inputs are synthetic and dimensionless. No physical diffusion, pressure, thermal coupling, measured concentration, crystal growth or food-specific parameter. This is a numerical test with prescribed kinematics. **Keep local origins marked uncertain.** No coupled transport method has been replaced.

## The original turn

The covered middle fifth of a periodic channel has depth 0.6 while the rest has depth 1. Origin A occupies just 0.3% of the total carrier. At 320 cells it initially spans the mass of 0.8832 full-depth cells. B and C share the complement. After a forward displacement of 47.4% of the circuit's mass, at 640 steps per ordinary leg, we obtain the following errors.

| Transport | Initial bins per cell | A absolute L1 as % of carrier | A relative L1 (%) | A peak (percentage points) | B / C relative L1 (%) |
|---|---:|---:|---:|---:|---:|
| XVI SWITCH | 1 | 0.380996 | 126.999 | 56.083 | 0.499 / 0.828 |
| ORDER | 1 | 0.115866 | 38.622 | 17.055 | 0.122 / 0.237 |
| ORDER | 4 | 0.046073 | 15.358 | 6.782 | 0.027 / 0.074 |
| ORDER | 16 | 0.002575 | 0.858 | 0.379 | 0.00151 / 0.00415 |
| ORDER | 64 | <10⁻¹⁰ | <10⁻¹⁰ | <10⁻¹⁰ | 0.000014 / 0.000014 |

All outputs refer to the **same** observation cells. Only the first two rows start from the same information. Finer rows require additional synthetic input integrals. At this turn the narrow interfaces happen to lie inside bins that each project wholly to one output cell at 64 bins. During the earlier covered passage, the 64-bin A error was 0.154%. Perfect scores at individual observation times cannot establish accuracy throughout a trajectory.

L1 counts both surplus and deficit. At equal totals, 126.999% means that **63.499% of A would have to change cells** to recover the reference cell masses. For SWITCH, 80.622% relative L1 already lies outside the intervals permitted by initial cell totals and ordered motion, irrespective of the true subcell position. The remaining error cannot be assigned uniquely to one cause.

## What was supplied and what was calculated

[PulseStudy.java](PulseStudy.java) supplies exact interval averages. Use material coordinate u = carrier mass to the left divided by total carrier. Initially A fills [0.207, 0.207 + w) with w = 0.003 or 0.117. Outside this pulse B has fraction 0.5 + 0.35 sin(6πu), C the remainder. Alignment trials shift A by the specified fraction of a full-depth cell. The separate smooth trial uses A = 0.25 everywhere and multiplies the sinusoidal B profile by 0.75 everywhere. Width zero flags that control only.

In units of a full-depth cell, total mass is M = 0.92 n. A covered cell has mass g. Each uncovered cell has mass (4.6 − g)/4. This compensation keeps the carrier inventory fixed during clearance changes. It represents a prescribed filled channel with moving boundaries. Let Sᵢ be cumulative mass through cell i. Signed transfer to the right across that cell's right face is

```text
Qᵢ = M Δd + Sᵢ(old) − Sᵢ(new)
mᵢ(new) = mᵢ(old) + Qᵢ₋₁ − Qᵢ
```

Here d is cumulative transport through the periodic seam divided by M. The governing hypothesis is one-dimensional, incompressible motion without overtaking. There is no shear through depth. The independent reference integrates the continuous initial profile between the two final cumulative coordinates divided by M, each shifted by −d, with periodic continuation. It uses analytic antiderivatives. Source bins instead integrate the sine by a midpoint identity. No step obtains its solution from the reference.

* **SWITCH** passes Qᵢ divided by the upstream carrier to the [unchanged XVI reconstruction](../../lipids-xvi/trace/Mixture.java). The earlier local bound on roundoff corrections remains in force. At most 209 counted proposal corrections in one trajectory. A cell with competing exits retains the donor proportions on each exit.
* **ORDER** in [Ordered.java](Ordered.java) stores one cut per face into an immutable circular sequence of initial parcel fractions. Move each cut by −Qᵢ. Viewed through adjacent cuts, the remaining sequence is exactly the material currently in that cell. Account for integer carrier ticks at each step, reject overspending and verify every new cell width and the full circuit. One full-depth cell contains 10⁶ n times the step factor in ticks, chosen for integral transfers in these protocols. No rounding to ticks during evolution. Each observation integrates piecewise constant initial fractions over parcel overlaps. No projection feeds the next step. Restart would require the original bins, current cuts, capacities, units and intervention state. The CSV cannot restart this experiment.
* **Unresolved position.** A source bin of width V contains origin mass a. An overlap w with a receiving cell can contain from max(0, a − (V − w)) to min(a, w). The bounds follow by filling either the complement or the overlap first. Sum limits over intersected bins. These are marginal bounds conditional on the ordering hypothesis. They are neither statistical intervals nor simultaneous assignments to every label. ORDER uses aw/V. The independent exact result must lie within the limits. SWITCH is scored against the limits for one bin per cell.

A simple ambiguity check uses one A tick among four in the first cell. Translate right by two ticks. A at the left end stays in the original cell. A at the right end moves to the next. Both starts have identical means. No deterministic estimate based only on those means can distinguish them. Equal division gives 100% relative L1 for both.

## Challenges and failures

* **Resolution.** With 1,280 steps per ordinary leg held fixed, 80, 160, 320, 640 and 1,280 cells yield SWITCH A errors of 127.285, 125.683, 127.268, 54.239 and 0.009% at the turn. At 320 cells with 320, 640, 1,280 and 2,560 steps per leg, errors remain 127.094, 126.999, 127.268 and 127.138%. Reducing the timestep cannot restore missing spatial information. At 1,280 cells and 2,560 steps the turn score reaches roundoff, yet A misses 2.959% on re-entry, with a local B discrepancy of 11.41 points. The corresponding A return error changes from 0.075 to 2.429% when shifting the initial band by 7/16 cell.
* **Alignment.** The planned sixteenths share factors with the source bin counts. Adding twenty-fifths gives 40 distinct offsets including zero. At 320 cells and step factor 2, SWITCH A turn errors range from 53.785 to 127.056%. ORDER with one bin gives 0.228–51.463%, with 16 bins up to 2.156%. During the first confined passage the 16-bin maximum is 2.751%. Convergence depends on the observation and placement.
* **Broader band and smooth control.** At the original 320-cell turn, SWITCH beats one-bin ORDER on broad A, 0.470 against 0.620%. ORDER improves both other labels, B from 0.680 to 0.120% and C from 0.794 to 0.188%. On the independent smooth trial, SWITCH B errors fall from 0.685 to 0.185 to 0.047% at 160, 320 and 640 cells at step factor 2.
* **Stop and reversal.** Displacements d are 0.237, hold for 16 zero-flux steps, 0.474, 0.237, 0. Both rules preserve the held state. Separate laps extend the turn by three full circuits, then retrace them before re-entry. SWITCH A error rises from 126.999 to 130.223% after three extra laps and reaches 131.078% after undoing those laps. Final error is 117.456%. ORDER returns exactly in carrier coordinates by construction. Its intermediate errors persist.
* **Changing clearance.** The (d, g) sequence is (0, 0.6), (0.291, 0.15), hold, (0.291, 0.075), (0.291, 0.15), (0.474, 0.6), (0.291, 0.15), (0, 0.6). Linear changes per leg. The squeeze displaces liquid in both directions while the seam flux is zero. With an odd grid of 325 cells the centre cell exports from both ends in 1,300 squeeze steps. The first 160-cell trial at step factor 2 demanded more than a donor possessed. The test requires this refusal. At 2,560 steps per leg the squeeze SWITCH A errors for 160, 320 and 640 cells are 169.156, 140.383 and 80.825%. At 320 cells, factor 4, one-bin bounds can span 100 points. For ORDER with 16 bins the peak A discrepancy doubles from 5.569 to 11.138 points when g halves even though relative L1 stays at 1.892%. The same absolute mass error matters more in a thinner layer.

## When even ordered transport fails

[OrderChecks.java](OrderChecks.java) separates two lanes with no exchange. In 256 cells, each with four ticks, both lanes start with A in cells 0 and 1 and B elsewhere. Three ticks per cell move +64, +64, −64, −64 cells. The remaining tick moves +64, pauses, then moves −64, −64. All individual transfers are at most one cell per step.

Resolving both lanes puts six A ticks in cells 0–1 and two in cells 192–193. A single lane using the **same total carrier flux at every face and step** puts all eight in cells 240–241. The L1 error is 16/1,024 of carrier or 200% of A. This discrepancy is a missing velocity distinction even with exact parcel tracking. Collapsing the two true lanes to depth averages gives a 37.5% intermingling index for A with zero molecular diffusion.

Thus apparent mixing may reflect physical separation hidden by averaging, numerical diffusion or a missing velocity field. Measure depth-resolved motion, retention and exchange independently. Keep separate origin, constituent and mobility histories. A shared inventory cannot establish miscibility, equilibration or a physical diffusion coefficient.

## Reproduction and audit

Use a POSIX shell, JDK 21 and a new output directory from the repository root.

```sh
sh research/lipids-xvii/trace/test.sh fresh-origin-run
```

If historical trees are separate, pass their common research directory as a second argument. The script uses XV's TraceSweep.java and XVI's Mixture.java, builds with warnings as errors, runs the negative controls and compares the regenerated table byte for byte. The source uses StrictMath for the sine and cosine. A preliminary Math run changed roundoff event counts by up to 43 with less than 6 × 10⁻¹⁴ absolute difference in the printed fraction errors. Keep arithmetic and JDK versions in a reproduction record.

Each ordinary moving leg uses n × factor steps. Each extra full circuit uses four times that count. offset400 gives the offset numerator in 1/400 cell. All scores are fractions in the CSV. Absolute L1 sums absolute cell mass errors in units of total carrier. Relative L1 divides that sum by the origin's true inventory instead. Peak is the largest absolute mass discrepancy divided by the local prescribed carrier. Excess mixing is the calculated minus exact sum of m f(1−f), divided by total origin mass, for cell carrier m and cell origin fraction f. Negative values mean excess segregation. The outsideBoundsRelative column is the summed distance of estimated masses from their permitted intervals, divided by origin inventory. Maximum Courant is the largest single outgoing fraction so far.

Independent random tests compare 2,000 transfers of five labels against explicit sequences of individual ticks and verify the local bounds. Global origin drift stays below 4.90 × 10⁻¹⁴ and summed absolute local carrier discrepancy below 6.54 × 10⁻¹⁵ relative. These audits cover each step for SWITCH and each projection for ORDER. In between, ORDER checks the exact carrier partition and keeps the label sequence unchanged. Each check enforces 10⁻¹⁰ or tighter. No global rescaling or negative-mass correction. The two-layer example prescribes a pause. It establishes no law of immobilisation, thermal phase transition or recovery.

The clean rerun on Apple Silicon under OpenJDK 21.0.13.1 took 12.35 s including compilation and byte comparison. Peak child resident size via getrusage was 155,140,096 bytes with a 128 MiB maximum Java execution heap. The reference CSV occupies 950,142 bytes. Times include concurrent activity.

No third-party data. Original study, code and documentation developed with AI assistance from OpenAI Codex.
