# The right depth can carry the wrong label

The original 320² inclined wave has **0.674% relative L1 error in depth** and **29.21% error for the material initially within 2 mm of the tip**. Reconstructing a linear variation of label fraction inside each donor reduces that error to **11.17%**. Reconstructing a single jump reduces it to **2.81%**. All three see the same flow. The jump rule performs worse than the linear rule on smooth mixtures. A label occupying less than a cell can defeat all three.

These are synthetic passive transport experiments for Lipids XV. They preserve the original XIV calculation and do not select a replacement for the coupled solver. The label indicates a fraction of local mass. It carries no information about vertical layering or individual molecular paths.

[Obstacle investigation](Diversion.md) · [Study design](Plan.md) · [Wave and reversal data](tables/Labels.csv) · [Two dimensions](tables/Oblique.csv) · [Freeze and thaw](tables/Phase.csv) · [Repeat the tests](#repeat-the-tests)

![The shared depth profile and signed errors in the amount of labelled material at 320 columns](tables/Profile.svg)

The shading spans the exact tip region after 3 mm of travel. Each step is a cell average. The lower panel shows calculated tip mass minus exact tip mass, divided by density and cell area. This equivalent depth puts the errors in length units. The donor calculation leaves too much labelled material behind the boundary at 21 mm. The common depth error at the moving edge near 23 mm survives the change of label method. [Profile values](tables/Profile.csv) · [Chart construction](TraceProfile.java)

## A known moving boundary

Repeat the [XIV travelling wave](../../lipids-xiv/film/WavePlan.md) in a 40 mm square. Here x measures distance **from the upstream wall**. The film starts at 30 °C with no frozen material. Density ρ = 900 kg/m³, viscosity μ = 1 Pa s, downhill acceleration a = 0.9 m/s², normal acceleration gₙ = √(9.81² − a²) m/s². The undisturbed depth H = 0.1 mm gives c = ρaH²/(3μ) = 2.7 µm/s. Define L = gₙH/a and distance z behind the exact front. For z > 0 solve

    w − tanh(w) = z/L
    h = H tanh(w)
    V(z) = HL [log cosh(w) − tanh²(w)/2].

Set h and V to zero ahead. V is the integral of h per unit transverse width. The [gravity flux](../../lipids-xiv/film/README.md) gives q/h = c throughout the wet part, so an initial fraction translates with the profile. Difference V across a cell to obtain its exact inventory. The tip primitive is V(min(z, 2 mm)). For a smooth alternative use V/2 + 0.35 sin(kV)/k with k = 2π/(H × 4 mm). This gives a fraction between 0.15 and 0.85.

Start at 20 mm and advance by 3 mm in 1111.11 s. The analytical solution supplies material upstream. The computation has sealed boundaries. Compare only cells wholly downstream of the initial front minus 5 mm. Moving the initial front to 30 mm changes the 320-column depth error to 0.648% and the two-state tip error by less than 0.00001 percentage point. Starting at 20.13 mm instead gives 2.812% tip error with the jump reconstruction. Neither variation tests every possible alignment.

[TracerCheck](TracerCheck.java) solves the y-independent, liquid-only problem on one strip. It computes the signed transfer fraction from each donor using the XIV secant mobility, downhill correction and timestep bound. Every label method uses that same array. We also run the unchanged [PanFilm](../../../engine/core/src/main/java/org/gastronomica/PanFilm.java) over the entire 80² and 320² squares. The 320² square took 1,402 steps. Tiling the strip donor solution and comparing with the full calculation gave absolute L1 discrepancies below 5 × 10⁻²⁰ kg for bulk and either origin. The 640 and 1,280 results use strips alone.

Each relative L1 is Σ|computed − exact| / Σ exact over the comparison cells, separately for the total and each label. The means and maxima of **fraction** error in [Labels.csv](tables/Labels.csv) use only cells where both layers reach 10 µm, weighting the mean by the lesser mass. The L1 scores include the dry side and numerical tails. Table entries below are percentages.

| Columns | Depth | Tip donor | Tip linear | Tip two-state | Complement two-state |
|---:|---:|---:|---:|---:|---:|
| 20 | 6.031 | 45.58 | 20.99 | 21.27 | 2.36 |
| 40 | 4.348 | 80.48 | 52.25 | 17.98 | 1.71 |
| 80 | 2.087 | 57.94 | 30.55 | 8.70 | 0.70 |
| 160 | 1.260 | 41.21 | 18.88 | 5.29 | 0.31 |
| 320 | 0.674 | 29.21 | 11.17 | 2.81 | 0.15 |
| 640 | 0.354 | 20.32 | 6.58 | 1.45 | 0.08 |
| 1,280 | 0.188 | 14.16 | 3.90 | 0.74 | 0.05 |

**Local errors can be large.** At 320 columns the mean absolute tip fraction errors are 6.15, 1.97 and 0.0435 percentage points. The respective worst cells miss by 46.77, 42.12 and 2.74 points. The worst donor cell still misses by 48.44 points at 1,280. The jump method at 20 columns has a larger tip error than the linear method. Coarse errors reflect alignment, the rounded comparison window and available neighbours.

**Separate time from space.** At 320 columns, 2,048, 4,096 and 8,192 equal steps yield donor errors of 29.29%, 29.39% and 29.43%. The jump results are 2.828%, 2.845% and 2.854%. Taking shorter steps alone slightly worsens agreement in this case. Zero in the wave table's `fixedStepsOrCFL` column means adaptive stepping. Positive entries are the prescribed count. The main spatial sweep also changes the stability-limited step.

## What crosses a face?

[TraceSweep](TraceSweep.java) uses a unit coordinate in cumulative **donor mass**. Let b be its label fraction, a the opposite neighbour's fraction and c the destination's fraction. A dry or missing neighbour takes b for reconstruction. The carrier sweeps an end interval of length f. Transfer the integral E over that interval times the donor mass. Subtract and add each parcel once. At a local extremum, or if either neighbour equals b, use the uniform rule.

* **DONOR** uses E = fb. This reproduces numerical mixing in the historical flow.
* **LINEAR** uses slope s with the sign of c − a and magnitude min(|c − a|/2, 2|b − a|, 2|c − b|). The integral is f[b + (1 − f)s/2]. The endpoint fractions remain inside the neighbour range.
* **TWO_STATE** partitions the donor into a region with fraction a followed by a region with fraction c. Give c a width (b − a)/(c − a) to recover the observed average b. Integrate the last f exactly. This assumes one jump in an ordered stencil. Applying that assumption to smooth variation can create artificial steps.
* **ORDER** retains all initial cell masses and their mean fractions. In the closed strip, integrate their overlaps with final cell masses in order from the right. This uses no exact final label position. It presumes a single file of continuously mobile material and no overtaking. It cannot represent supply, lateral bypass, freeze and release. It agrees with the two-state tip L1 to the precision shown at 320 columns. With the smooth fraction its L1 is 1.16%, compared with donor 16.49%, linear 2.06% and two-state 8.17%.

Opposite sweeps on a line are disjoint when their fractions sum to at most one. Each reconstruction lies in [0,1], integrates to b, and its complementary integral is f − E. This bounds both outgoing labels. We test 100,000 interval pairs per local rule. Parcel bounds allow 128 units in the last place of donor mass for floating-point roundoff, rejecting larger overdrafts. No subsequent global normalisation. Across the strip tests the largest relative label residual was 1.68 × 10⁻¹⁴. The largest L1 discrepancy between summed labels and independently advanced carrier divided by total mass was 3.24 × 10⁻¹⁵. ORDER receives an endpoint audit only.

## Velocity reversal and thin bands

Transport unit carrier masses on a periodic unit interval. Advance by 0.237 of the domain and return the same distance. At 320 cells take 640 steps per leg, a swept fraction of 0.1185. Integrate exact initial and translated fractions over each cell. The signals are 0.5 + 0.4 sin(6πx), a unit band from 0.207 to 0.324, a thin band from 0.207 to 0.210, and a constant 0.37. The **first label's relative L1 errors in percent** at the turn and after return are

| Signal | Donor | Linear | Two-state |
|---|---:|---:|---:|
| Sine | 5.58 / 10.54 | 0.104 / 0.095 | 2.75 / 2.68 |
| Band | 33.41 / 47.79 | 7.28 / 8.93 | below 10⁻¹¹ / below 10⁻¹¹ |
| Thin band | 181.93 / 186.22 | 165.16 / 155.82 | 91.60 / 58.27 |

A displaced label can incur up to 200% relative L1 because both excess and deficit count. The constant stays uniform within 10⁻¹¹ absolute fraction. For the 0.96-cell band, changing step fraction from 0.237 to 0.029625 leaves the two-state turn error near 92%. Doubling the grid to 640 at step fraction 0.1185 reduces it to 4.13%. These periodic rows identify the swept fraction in `fixedStepsOrCFL`. Compare at a common step fraction when inspecting grid effects.

**A hard information limit.** Put a band of width one eighth of a cell at either end of that cell. The recorded means are identical. After translating by half a cell the two exact labelled masses occupy disjoint cells. Their L1 distance is twice the label mass. The triangle inequality forces any single mean-based prediction to have at least 100% relative L1 in one case. A regression test checks this ambiguity for each rule. Refinement or additional subcell observations are necessary to resolve it.

## Can the method turn a corner?

Independent sharp sweeps can overdraw the donor. With 10% of one label and fractions of 0.2 exiting east and north into pure destinations, the two separate proposals can each carry the full 10%. [TraceSheet](TraceSheet.java) jointly limits the proposals before sending. For outgoing fractions fⱼ, proposals Eⱼ and donor fraction b, define F = Σfⱼ < 1 and D = Σ(Eⱼ − fⱼb). Choose the largest λ in [0,1] for which

    min(stencil) ≤ b − λD/(1−F) ≤ max(stencil).

Use the four face neighbours and centre as the stencil. Send fⱼb + λ(Eⱼ − fⱼb) and its complement. Every face is a convex blend. The inequality bounds the retained mixture. A destination can receive matter reconstructed using neighbours of its donors. This gives global bounds, without asserting a one-cell maximum principle. The explicit corner test splits the 10% equally over those two exits.

[ObliqueCheck](ObliqueCheck.java) uses a periodic square. Advance x and y together by 0.161, then reverse. Use the sine and broad band above on x+y or x−y modulo one. The former crosses the band, while in the latter the exact fraction at each location is stationary. Evaluate cell means by integrating over the triangular distribution of x±y within a square. At 160², 160 steps each way, the [turn / return L1 percentages](tables/Oblique.csv) are

| Signal and direction | Donor | Linear | Two-state |
|---|---:|---:|---:|
| Band, across | 47.58 / 66.43 | 3.50 / 2.92 | 1.38 / 0.21 |
| Band, along | 56.99 / 79.52 | 23.07 / 32.80 | 0.21 / 0.21 |
| Sine, across | 10.95 / 19.55 | 3.01 / 6.40 | 5.92 / 6.42 |
| Sine, along | 15.29 / 25.98 | 2.89 / 5.62 | 6.41 / 6.41 |

The leading error changes with alignment even for a known constant velocity. An accurate return can hide a poor intermediate state. The table also includes 40² and 80² and an independent step halving at 80². The limiter count accumulates donor updates with λ below 1 − 10⁻¹². These imposed translations isolate label transport from the fluid calculation.

## Freezing, remobilisation and initially dry cells

[PhaseTrace](PhaseTrace.java) runs [XIV's heated mound](../../lipids-xiv/film/Cycle.md) in the x direction. The radial paraboloid has 5 mm radius and 0.5 mm central depth. Its inner half-radius carries the first label. Sampling is common at 640² before aggregation. The plate starts at 30 °C under +0.8 m/s², cools at 10 °C from 16 s and reheats at 40 °C from 72 s. Reverse tilt at 64 s. All grids take 6,144 equal steps to 96 s. The thermal and hydraulic states come from unchanged PanFilm. We separately reconstruct face fractions and the immediate post-advection enthalpy, then move labels between phases in proportion to the donating phase at **both** equilibrium updates. The final liquid share is supplied by Core. The alternative labels have no feedback. The test refuses any call spanning multiple flow steps.

At 28 s, the 160² mound is 41.17% mobile. Both origin maps remain bit-identical from 64 to 72 s while completely frozen under reversal. At 96 s the mound is again liquid. Compare each 80² run with its own 160² fields summed onto that mesh. [Relative L1 percentages](tables/Phase.csv) are

| Rule | Inner / outer at 28 s | Inner / outer at 96 s | Inner vs Core at 96 s on 160² |
|---|---:|---:|---:|
| Donor | 6.93 / 6.04 | 8.18 / 6.73 | below 10⁻¹¹ |
| Linear | 4.75 / 4.62 | 5.77 / 5.42 | 10.44 |
| Two-state | 2.01 / 2.55 | 2.91 / 3.23 | 18.34 |

**These differences measure sensitivity.** The smaller intergrid discrepancy does not establish which solution is correct. A first-order time check at 40² compares 1/16 s and 1/32 s against 1/64 s. The two-state inner discrepancy at 96 s falls from 0.0539% to 0.0180%. Its 40² versus 160² discrepancy at the same step is 4.91%. In the CSV, NaN marks the reference itself or a test without a finer comparator. `firstVsCore_L1` always uses that same grid's original donor field.

A separate 40² trial freezes a uniform 0.1 mm first-label bed at 10 °C for 40 s then holds it at 20 °C for 96 s. Add a 0.2 mm second-label layer over x = 30…40 mm at 20 °C. Reset the reported elapsed time to this addition. During 32 s under +0.8 m/s² at 20 °C more than 0.1 mg of the second label enters x ≥ 40 mm. The first label remains in place within 10⁻¹⁵ kg L1. Reverse to −0.8 m/s² and heat at 40 °C for 32 s. The bed remobilises. Its centre moves from 40.000 mm to 39.796, 39.793 or 39.788 mm under the three rules. Across both studies, sampled origin closure and phase-mass mismatch stayed below 2.6 × 10⁻¹⁹ kg. This single equilibrium transition has no independently measured crystal kinetics.

## Repeat the tests

From the repository root with JDK 21 and a POSIX shell, choose a fresh output directory.

```sh
sh research/lipids-xv/trace/test.sh trace-run
```

[The script](test.sh) builds these sources with PanFilm, PanBody and PanRig, then checks seven CSVs and one SVG byte for byte. For a standalone copy, place these study files and the tables directory together. Run `sh test.sh fresh-output /path/to/core-sources` where the second path directly contains the three unchanged XIV Java files. Pass a fresh path each time. Floating-point implementations and text formatting can vary across systems. Inspect numeric residuals and fields on a mismatch. For the strip calculation alone after compilation use `java -Xmx256m -cp trace-run/classes org.gastronomica.research.TracerCheck strip`. This skips the two full-square checks and the chart.

**Cost.** A fresh compilation and complete check took 93.44 s on an Apple Silicon Mac with OpenJDK 21.0.13.1. Peak child resident memory reported by getrusage was 232,800,256 bytes. The 160² phase trial with three passive methods took 6.71 s. The coupled 96² arms took 7.65 and 8.94 s separately. These wall times include concurrent work. Calculations, output and checks use no graphics runtime or playback clock.

The [study plan](Plan.md) records prior exposure. Extra corner, narrow-band, section, capped-mobility and bed diagnostics and regression tolerances are exploratory. No physical measurements or third-party material enter these calculations. Numerical research and documentation developed with AI assistance from OpenAI Codex.
