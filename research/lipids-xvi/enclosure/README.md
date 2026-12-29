# The corner that closed the ring

**When did the released film surround the specimen?** On the original 18² plate the first 1 µm ring appeared at 90 s. At 96² it appeared at 43.5 s. Repeating the calculation up to 288² moved it earlier again, to 33.5 s. The first release in this series was always at 29 s. A corner of the widening square receives material directly from two adjoining sides. Refinement makes its receiving area smaller. This changes how much material is needed to register a micrometre.

![Times of first 1 µm ring, with the native grid detector and two physically fixed area averages](Enclosure.svg)

[Study design](Plan.md) · [25 runs](Onsets.csv) · [Detector source](Enclosure.java) · [Exact front control](Compact.csv) · [Original XV model](../../lipids-xv/Model.md)

## What was detected?

These are **synthetic controls on the original square exclusion model**. No passage underneath, capillary law or independent physical validation. Use a level 60 mm square plate, 20 mm initial cube, all four sides active, thermal bath 55 °C until 240 s then 15 °C. The specimen and plate begin at 15 °C. Baseline 4³ body, 0.25 s coupling split, 1 Pa s liquid. Use all remaining settings from [Fronts](../../lipids-xv/Fronts.java). Sample every split without rendering or temporal interpolation. End times vary to keep the finer early-time tests practical. A value of −1 means the event has not been seen through the reported end time.

| Definition | Test and limitations |
|---|---|
| Geometrical ring | Starting at the centre, try to escape to the plate edge through sites below the total-depth threshold. A blocked site counts as dry. The original search allows diagonal escape. A second search restricts dry paths to shared faces and therefore allows a corner touch to close a ring. |
| Continuous liquid in the column reconstruction | Build a graph of face neighbours with overlapping mobile intervals above their respective frozen beds. Require at least 1 µm vertical overlap. A winding cycle surrounds the centre. Detect one by counting signed crossings of a ray to the east while walking each component. Two paths to the same node with differing counts prove a cycle. Positive open areas of neighbours imply positive shared aperture in this square geometry. Test the same graph without frozen beds against the eight-neighbour dry search every split. |
| Coverage at a specified resolution | Integrate total volume over 1 mm or 2 mm square pixels and divide by each pixel's open area, then run the original 1 µm search. Use exact rectangle overlaps minus the covered square, assuming uniform depth on each open portion. Check total recovered mass to 10⁻¹¹ relative. This ideal volume sensor can register an isolated patch inside a pixel. It does not resolve a subpixel break. |

Tests include a closed loop, one missing corner, a side gap and an intact loop with vertically separated liquid intervals. The liquid test asks whether the **represented geometry** connects, without solving for hydraulic conductance. Frozen-bed treatment here assumes a bottom layer. No test proves wetting at microscopic scale. For physical assessment, specify the sensor footprint, lateral registration, time sampling, film-thickness sensitivity and phase discrimination independently before scoring. Report the largest unresolved gap and the interval from last negative to first positive observation. The 1 and 10 µm values are inherited numerical comparisons, without an instrument calibration.

## Source accounting and sensitivity

Follow the north-east receiving cell until first enclosure. Check that its index is unchanged. In all 25 runs it crosses 1 µm at precisely the split when the eight-neighbour search first reports enclosure. The thinnest cell along the adjoining half of the east side already has at least 1.67 µm at this time. A separate ledger accumulates only the direct source inputs to this corner from the actual run. Its equivalent depth is

    h_input(t) = Σ [rate(k) × Δt] / (ρ × open area of k at t).

For pitch Δ and lateral growth d smaller than Δ, that corner has open area Δ² − d². At 18² and 96² the areas at onset are 11.103 and 0.38471 mm² respectively. At 900 kg/m³ a 1 µm mean layer therefore requires about 9.99 and 0.346 µg. On every run this ledger crosses at the same sampled time as the actual corner. At that instant its depth differs from the observed column by less than 0.001 µm. This measures **net** redistribution, including sweep, with actual pressure and thermal feedback. It cannot separate cancelling transfers or predict a different calculation with transport turned off. A ring alone provides no evidence of long-range travel around the specimen.

* The native 1 µm time still changes between 192, 240 and 288 columns (36.25, 34.75 and 33.50 s). At 10 µm those times are 51, 46.25 and 43.25 s. There is no established mesh-independent onset. The corner expression above cannot be extrapolated past a wall crossing.
* With the same 1 µm threshold and only four dry neighbours, the 18² and 96² events move to 45.75 and 36 s. Point contact is insufficient to establish a hydraulic path. Requiring a winding mobile layer instead of the total-depth loop leaves the first eight-neighbour times unchanged in this sweep. During cooling the 30² mobile path fails at 449.75 s. It still exists at 480 s on 96². Both retain a geometrical ring. The late mobile result is unresolved.
* Holding detector pitch fixed reduces timing drift. At 60 through 288 columns the 1 mm average reports 51.75 s for all seven baseline meshes. At 30 through 288 columns the 2 mm average drifts from 71 to 67.75 s. The figure suppresses only grids coarser than the respective detector. The table retains them. These are different observables. Stability at one footprint and sampling interval cannot select the physical one.
* Changing the split from 0.5 to 0.0625 s shifts the native event by 0.125 s at 30² and 0.1875 s at 96². This includes clock quantisation and changes to physical integration. Varying the body from 2³ to 6³ at 30² shifts the event from 67.50 to 72.25 s. Neither effect explains the original 46.5 s discrepancy.
* Changing viscosity from 0.5 to 2 Pa s does not change the first native 1 µm sample at either 30² or 96². At 30² the 10 µm event shifts from 118.25 to 119.5 s. At 96² the 2 mm average shifts from 70.75 to 71 s. Sensitivity to a wetting or precursor-film law remains untested.

## Separate check on numerical spreading

[CompactFilm.java](CompactFilm.java) isolates lateral spreading without release, deformation, phase change or tilt. On a fully open isothermal strip the XV secant flux reduces to a difference of fourth powers. For the depth h the continuum equation is

    ∂ₜ h = D ∂ₓₓ(h⁴),   D = ρg/(12μ).
    T = 3R²/(40 D H³),   a = 1 + elapsed/T
    h(x,t) = H a^(−1/5) [1 − ((x−X)/(R a^(1/5)))²]₊^(1/3).

This is a rescaled [one-dimensional Barenblatt profile, equation 42](https://doi.org/10.1007/s10915-024-02642-x). Substitution gives flux (x−X)h/(5Ta) within the support and zero at its boundary. The height and half-width scale inversely, conserving area. The exact front has infinite slope, a mathematical test outside any validated contact-line description.

Use ρ = 900 kg/m³, g = 9.81 m/s², μ = 1 Pa s from the synthetic XV film. Choose H = 0.25 mm, R = 2.5 mm, X = 10 mm from the left edge to keep the wave clear of boundaries through age 24T. Compare the first 1 µm mean over a 1 mm strip starting 4.125 mm right of X. This offset deliberately cuts cells on coarse meshes. Integrate the analytical profile by Simpson quadrature after substituting normalised radius 1 − p³. Doubling 256 panels changes both crossing estimates by less than 10⁻⁷ s. Compute the exact gauge time by bisection and repeat after projecting the exact wave to cell averages. The first crossing is unique here because the front advances and all contributing points lie on the rising flank throughout the test.

The strip update exchanges equal and opposite depths Δt D (hᵢ⁴ − hⱼ⁴)/Δ² on each face. Compare the extended strip against full XV plates at 30², 60² and 120² with film and plate at 30 °C. Require identical sampled gauge times, relative final depth discrepancy below 10⁻¹⁰, relative mass error below 10⁻¹¹ and a positive timestep satisfying the film bound. Higher counts use the strip alone. Halve the timestep separately at every resolution. The table shows the larger step.

| Columns | Exact wave after cell projection, s | Computed, s | Final depth relative L1 |
|---:|---:|---:|---:|
| 30 | 418.129 | 214.067 | 2.648% |
| 60 | 407.075 | 305.810 | 1.159% |
| 120 | 409.643 | 384.174 | 0.431% |
| 240 | 418.129 | 418.897 | 0.155% |
| 480 | 479.249 | 480.457 | 0.0557% |
| 960 | 479.249 | 480.437 | 0.0241% |
| 1,920 | 479.249 | 479.200 | 0.0123% |

The continuous crossing is **479.249 s**. At 30 columns the projection alone advances it by 61.12 s. The calculation advances it by another 204.06 s including a 10.19 s sampling interval. This detects premature numerical spreading even after isolating the sensor effect. At 240 the solver is within 0.77 s of its projected reference yet over a minute early against the continuous one. At 480 the detector edges align with the mesh and the timing error reverses sign. At 1,920 the discrepancy is about −0.05 s even on halving the step. The decreasing final depth error does not yield a monotone time error. This test diagnoses a source-free front and supplies no correction factor for the coupled island.

## Reproduction

From the repository root with JDK 21, Python 3 and a fresh output path run

```sh
sh research/lipids-xvi/enclosure/test.sh ../enclosure-repeat
python3 -IB research/lipids-xvi/enclosure/plot.py > ../enclosure-repeat/Enclosure.svg
```

[check.py](check.py) compares the two generated tables and verifies first supply and both original ring times against all thirteen zero-gradient [XV records](../../lipids-xv/Fronts.csv). Event times from the binary-fraction coupling schedule must match exactly. Compare the plot against [Enclosure.svg](Enclosure.svg). Its line segments link distinct experiments. No state is interpolated.

On an M2 Max with JDK 21 and 256 MiB maximum Java heap the enclosure suite took 82.36 s, peak resident 336,969,728 bytes. The separate strip and reference suite took 6.42 s, peak resident 84,606,976 bytes. These are individual elapsed measurements with concurrent work. No outside datasets were imported. Code and report were prepared with AI assistance.
