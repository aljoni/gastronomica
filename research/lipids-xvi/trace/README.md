# Through a narrowing gap · Lipids XVI

**An origin map can be wrong even when every origin balances.** One five-cell rule matched the separate sharp and smooth specialists on the 320-column XV wave. In a three-origin test with a narrower covered reach, all three relative mass errors were below 0.8% at reversal. One cell still missed its local origin fraction by **21.95 percentage points**. A narrow pulse gave **127%** relative mass error. Keep local provenance labelled uncertain in inspections and exports.

[Plan before calculation](Plan.md) · [Wave](tables/Wave.csv) · [Uniform passage](tables/Passage.csv) · [Narrower gap](tables/Gap.csv) · [XV control and formulae](../../lipids-xv/trace/README.md)

These are synthetic, one-dimensional passive-label tests. No physical mixing, thermal kinetics or new pressure law. No change to the coupled application. The comparison tests numerical transport given a carrier motion. It cannot establish that a particular liquid will enter a gap or remain mobile.

## Common carrier, alternative labels

[WaveStudy](WaveStudy.java) uses the XV strip discretisation, dry-tail handling and analytical cell integrals. The 40 mm strip has a 0.1 mm upstream depth, density 900 kg/m³, viscosity 1 Pa s and downhill acceleration 0.9 m/s². Gravity has magnitude 9.81 m/s². The exact profile advances 3 mm from 20 mm in 1111.11 s. Use a sealed numerical strip and evaluate whole cells starting at least 15 mm downstream of the inlet, as in XV. The tip label starts in the leading 2 mm. The separate smooth label varies as a cosine of cumulative mass. See the [reference definition](../../lipids-xv/trace/README.md#a-known-moving-boundary) for exact primitives and the far-boundary approximation. A second initial front at 20.13 mm checks alignment, shifting the comparison window equally.

First-origin relative L1 in percent at 320 columns and 1,402 steps, using the same 0.67408% depth error throughout. Peak fraction errors use percentage points only where both depths reach 10 µm. The L1 includes dry cells and numerical tails.

| Reconstruction | Tip | Smooth | Tip peak | Smooth peak |
|---|---:|---:|---:|---:|
| Donor | 29.207 | 16.492 | 46.77 | 12.76 |
| Linear | 11.166 | 2.055 | 42.12 | 1.33 |
| Jump | 2.813 | 8.174 | 2.74 | 9.81 |
| Switch | 2.813 | 2.055 | 2.74 | 1.33 |

At 80, 160, 320 and 640 columns the switch gives 8.703, 5.292, 2.813 and 1.450% tip error. Smooth errors are 12.201, 5.075, 2.055 and 0.834%. Spatial refinement here includes the XV stability step. At 320 columns, independently increasing the step count from 2,048 to 4,096 to 8,192 **worsens** the tip score from 2.828 to 2.845 to 2.854%. The smooth score also worsens from 2.068 to 2.081 to 2.088%. Smaller steps alone do not remove the error. Shifting the initial front changes the default switch scores to 2.812 and 2.094%.

## How the switch works

[Mixture](Mixture.java) uses masses throughout. A positive signed face fraction moves material right, a negative fraction left. A donor must have total outward fraction at most one. Let the five mass fractions for one origin in flow order be l, a, b, c, r with b in the donor. A missing or dry immediate neighbour takes b. A missing or dry outer neighbour takes its adjacent inner value. For an outflow fraction f use the [unchanged XV integral](../../lipids-xv/trace/TraceSweep.java) over the outgoing interval of the reconstructed donor.

* DONOR transfers fraction fb of donor mass. LINEAR integrates a limited linear slope. JUMP integrates two constant states a and c with widths fixed by mean b. Both specialists revert to fb unless b lies strictly between a and c.
* SWITCH selects JUMP if |l−a| + |r−c| ≤ |c−a|/4, otherwise LINEAR. Flat shoulders favour a step. NARROW changes 1/4 to 1/16. These are exploratory numerical thresholds without material meaning. Neither uses the signal name, direction of the experiment, exact answer or clock.
* For several origins, independent scalar proposals may fail to sum to the carrier transfer. Let the source inventory vector be m, proposal p, their sums M, P, and requested transfer Q = fM. For P > Q send p Q/P. For P < Q send p + (m−p)(Q−P)/(M−P). Otherwise send p. Each component stays between zero and its available inventory. The sum is Q. Subtract and add each parcel once. This avoids singling out a balancing origin. It does not prove that every new fraction stays inside its local stencil range. If both ends of a donor flow out, retain the donor mixture on both exits.
* Check each accepted step for nonnegative finite masses and carrier closure. Reject excessive outflow. An individual proposal above its available inventory is accepted only within 128 ulps of donor mass, reduced to that inventory and counted in the output. At most 76 such events per reported run. No global rescaling. Dry tails on the wave retain XV's rule to ignore transfers smaller than the smallest normal double in kg.

## Independent translation through a covered reach

[PassageStudy](PassageStudy.java) implements a periodic synthetic circuit with a covered central fifth, x = 0.4…0.6 in units of circuit length. Constant density and width. Prescribe steady uniform mass flux on each moving leg. Exposed depth is one in units of reference depth. The cover is filled to the same depth in Passage and **0.6** in Gap. The latter is a second, exploratory test added after the uniform run. The average depths are 1 and 0.92 respectively. The velocity under the lower cover is 1/0.6 times the exposed speed. Abrupt changes are idealised cross-section junctions. Neither a velocity profile nor pressure at an entrance is resolved.

Let u(x) be the integral of depth from zero to x divided by its integral around the circuit. Coordinate u advances at the same speed for all parcels. A leg moves ±0.237 of the total carrier around the circuit. In n cells and sn steps per leg the amount per step in full-depth cell units is 0.237 times average depth divided by s. Divide this by upstream cell depth for the face Courant fraction. The CSV records the maximum moving fraction. All lengths, times and masses in this test are nondimensional. Each leg takes one time unit. There is no dimensional transport-rate claim.

A occupies u from 0.207 to 0.324, or only to 0.210 for the thin pulse. Outside A, B has fraction 0.5 + 0.35 sin(6πu) and C is its complement. These disjoint origins share a single numerical transfer. The reference integrates each translated interval analytically, including fractional cells. The first leg carries A entirely under the cover. During a prescribed stop all labels remain bit-identical through 16 zero-flux steps. Resume motion, leave the cover, turn, re-enter, then return to the starting position. This tests immobilisation and restart by intervention only. No phase or energy inference follows. ORDER translates the initial piecewise-constant fractions without repeated remapping on the uniform circuit. This comparator assumes preserved ordering everywhere. It uses initial cell means and known displacement. Its zero return error follows by construction, even when intermediate positions are wrong.

Relative L1 percentages at 320 cells, 640 steps per leg, broad pulse. Each triple reports A / B / C.

| Rule | Uniform at turn | Lower cover at turn |
|---|---:|---:|
| Donor | 48.102 / 12.267 / 17.019 | 46.775 / 12.577 / 17.245 |
| Linear | 9.463 / 0.940 / 2.011 | 9.050 / 0.911 / 1.967 |
| Jump | <0.001 / 2.478 / 2.862 | 0.112 / 2.571 / 2.969 |
| Switch | 0.550 / 0.674 / 0.807 | 0.470 / 0.680 / 0.794 |
| Narrow | 8.179 / 0.824 / 1.846 | 8.478 / 0.855 / 1.899 |

**A harder test than integrated gap mass.** In the lower cover on first passage, SWITCH misses only 0.00095% of A in aggregate but has 0.506% relative L1 error over the circuit and an 11.42-point peak. By return the A score is 4.024%, with a 33.71-point peak. Even in the uniform case, SWITCH returns B with 1.231% error against LINEAR's better 1.063%. The stricter switch NARROW often misses the jump. No method uniformly dominates.

**Resolution sensitivity.** Lower-cover SWITCH turn errors for A at 40, 80, 160, 320 and 640 cells with s = 2 are 7.881, 1.987, 6.038, 0.470 and 0.269%. The worst-cell A error rises from 6.95 to 8.95 points on the last refinement. At n = 320 and s = 1, 2, 4, 8 the L1 errors are 0.534, 0.470, 0.173 and 0.180%. No monotone convergence claim. For the thin pulse the corresponding time sweep stays above 126%. At s = 2, doubling the grid from 320 to 640 still leaves 54.24%. The analogous uniform score falls from 110.14 to 37.28%. Even ORDER on the uniform 320 grid gives 62.33% at the turn. Subcell position is lost on initial averaging. A relative L1 can approach 200% when a label is placed in the wrong cells because excess and deficit both count.

## Audit and reproduction

Each L1 is the sum of absolute cell mass differences divided by the total exact mass of that origin in the comparison domain. The gap and open columns split that numerator with a common denominator. Gap bias uses signed differences, calculated minus exact. Peak is an absolute fraction discrepancy. Excess mixing uses the difference in sums of m b(1−b), calculated minus exact, divided by total exact origin mass. Here m is local carrier and b local origin fraction. A positive difference indicates excess cell-scale intermingling. A negative one indicates excess segregation. In the lower cover at the broad turn, A excess mixing is 32.965% for DONOR and 0.377% for SWITCH. Numerical mixing is distinct from physical diffusion.

Across all three tables the largest per-origin relative drift is below 1.22 × 10⁻¹⁴. The largest sum of absolute local carrier discrepancies divided by total carrier is below 3.04 × 10⁻¹⁵. The largest single-exit flux discrepancy divided by donor mass is below 9.26 × 10⁻¹⁷. The ORDER comparison audits observations only. Additional checks exercise 2,000 four-origin random inventories per rule, exact unit transfers, competing exits, constant composition, zero flux, invalid numbers and excessive outflow.

From the repository root with a POSIX shell and JDK 21, choose a fresh result directory.

```sh
sh research/lipids-xvi/trace/test.sh fresh-label-run
```

The only earlier source dependency is XV's TraceSweep.java. If the trees are separate, pass the directory containing that file as a second argument. The script builds with warnings as errors, uses a 128 MiB maximum Java heap and compares three CSV files byte for byte. Compare the numerical fields directly if math libraries or decimal formatting differ. A clean run on Apple Silicon with OpenJDK 21.0.13.1 took 13.21 s including compilation and comparisons. Peak child resident size was 140,410,880 bytes via getrusage. The 2,640 data rows occupied 412 KiB on disk. Cost includes concurrent work and no graphics.

**Next qualification.** Test a partially immobilised layer with separately advected phase inventories and known exchange, then multidirectional transport with competing exits. Preserve very thin, reversed and smooth controls. The present one-dimensional success cannot qualify a local attribution map in the coupled solver. No third-party data or empirical inputs. Numerical study and documentation developed with AI assistance from OpenAI Codex.
