# Where does a drying strip lift?

**Experimental contraction study · frozen drying states and static mechanics**

**The amount of material lying exactly flat is a poor guide to thermal contact.** At three hours, changing the trial stiffness by two decades changes the fraction lying flat from 94.4% to 44.1% for the same 2 mm egg-white history. Yet every predicted opening in those three endpoint profiles is less than 2 µm high. Surface roughness, liquid bridging and the resolution of a contact measurement could dominate the distinction.

The [drying study](../drying/README.md) still supplies the transport and flat geometry. This extension asks what would happen **if** each recorded section could carry elastic loads and were released on a rigid plane. The answer is conditional on a frozen moisture profile and trial stiffness, with no feedback into drying. No observations establish parameter values here or demonstrate that a wet white can transmit the assumed forces. The solver remains separate from Studio, the Lab and historical replays. The calculation cannot assess food safety.

[Model and sources](Mechanics.md) · [Measurement design](Measurement.md) · [Core](../../engine/core/src/main/java/org/gastronomica/ReleaseStrip.java) · [Tests](../../engine/core/src/test/java/org/gastronomica/ReleaseStripTest.java) · [Driver](ContractionStudy.java) · [Audit](reference/audit.txt)

## Reproduce from the repository root

Use JDK 21 and Python 3.9 or later, with new output paths. The study needs no network access. Gradle needs its standard wrapper and dependencies.

~~~sh
python3 -IB kitchen/contraction/run.py ../contraction-results
python3 -IB kitchen/contraction/compare.py ../contraction-results
python3 -IB kitchen/contraction/inspect.py ../contraction-results ../Inspector.html
(cd engine && ./gradlew :core:test --tests org.gastronomica.ReleaseStripTest)
~~~

Open the local HTML file. Select a comparison, move the time slider or click a graph. The three menus allow any traces on the same sample clock. The underside chart mirrors the first nominal free strip and rescales height at each time. The motion between samples is unknown. The ledger exposes exact source fields from the selected trace. Red shading marks times where at least one selected strip exceeds a screening threshold. The combined screen is intentionally conservative. Passing the screen alone says nothing about material coherence or actual strength.

For the separate inherited comparison run `python3 -IB kitchen/drying/run.py ../inherited-drying` then `python3 -IB kitchen/drying/compare.py ../inherited-drying`. All 90 inherited runs remain available separately. Their 12 terminal Lab comparisons preserve the 53 °C and 184 °C controls.

## Comparison design

The [previous experimental loads](../drying/README.md) start at 12 °C. A prescribed pan at 53 °C for 10,800 s or 184 °C for 600 s acts through 250 W/(m² K) on the full current footprint. Top air and radiation are 25 °C with 10 W/(m² K) convection, emissivity 0.9, mass-transfer speed 0.008 m/s and ambient vapour pressure 1,200 Pa. The three egg zones and carrot control are independent columns. Initial depth and area are 2 mm and 45 cm² for thin white, 5 mm and 40 cm² for thick white or carrot, 15 mm and 12 cm² for yolk supported by 2 mm of white. No load passes between columns.

The 102 traces comprise 62 transport integrations and 40 alternate mechanical probes on the eight nominal free histories. Each exposure and zone has four 40-cell, one-second controls, plus five alternate probes. Thirty more transport runs test the three egg zones on 20, 40 and 80 cells at 1 and 0.5 s excluding the repeated nominal pair. Suffixes give cells and reciprocal timestep in Hz. Slow samples are 120 s apart and rapid samples 10 s apart. Unrecorded extrema may differ.

| Case | Change from free | Consequence |
|---|---|---|
| free | Volume resistance χ = 0.1, trial reference stiffness 20 kPa, reference span 100 mm | Zero in-plane resultant, no adhesive cost |
| pinned | External restraint against extension and rotation | Area stays fixed throughout drying |
| soft, resistant | χ = 0.01 or 1 | Rerun drying with changed volume response |
| weak, stiff | 2 or 200 kPa | Same geometry and inventories before release |
| short, long | Span 50 or 150 mm | Same section and weight per area |
| uniform | Remove relative stiffening and re-equilibrate footprint | Same layer volumes and history, modified geometry at observation only |

## Numerical findings

The original Lab moving law still loses 99.398% of thin-white starting water in three hours and leaves 1.635 mm. The free and pinned probes still finish near 2.388 mL and 2.387 mL, yet at **1.285 mm versus 0.530 mm**, respectively. The corresponding footprints are 18.58 and 45 cm². Their final masses differ by just 1.59 mg. The hypothetical pinned tensile resultant reaches 198 N/m at the endpoint, at a mismatch of 0.442 outside the approximation. This indicates a need to measure restraint. It supplies no evidence that cookware can sustain that load.

| Thin white, 53 °C at 10,800 s | Geometric flat fraction | Peak underside gap | Thickness |
|---|---:|---:|---:|
| 2 kPa | 94.41% | 0.0193 µm | 1.285 mm |
| 20 kPa | 82.32% | 0.193 µm | 1.285 mm |
| 200 kPa | 44.09% | 1.925 µm | 1.285 mm |

At 120 s the free case has a positive preferred curvature of 13.29 m⁻¹. The edge initiation drive is 0.001246 J/m². A hypothetical separation cost of 0, 0.001 or 0.01 J/m² gives tip openings of 61.37, 12.11 or 0 µm. Those costs test a threshold. They are unmeasured. Later, the sign changes and the free strip rests at the centre and tips with two small openings between them. Each observation starts again from flat. The sequence cannot show irreversible debonding or healing.

**Preserved failure.** The rapidly heated yolk region still thickens from 15 to 22.849 mm under the common-area assumption. Its endpoint free strip has a slope of 0.878 and strain mismatch of 0.293, and is far too thick for the approximation. The large calculated opening cannot explain or correct that earlier failure. The slow carrot and thick white also violate the assumptions, with endpoint slopes above 2. Over all probes, **6,442 of 7,752 records** cross one or more provisional geometry thresholds. This count includes repeated transport states under different mechanical assumptions.

## Verification and failed comparisons

* The [independent audit](audit.py) recomputes the material, moisture and reduced heat balances, volume decomposition, section energy release, support reactions and opening work. The maximum absolute mass and water errors are below 8.36 × 10⁻¹⁴ kg, the thermal residual below 7.15 × 10⁻⁹ J and the half-strip reaction residual below 3.56 × 10⁻¹⁵ N/m. All shared source fields at 46 overlapping endpoints match the parent exactly.
* The [first beam comparison](history/initial.csv) exposed a sign error in the arch branch. At −2 m⁻¹ its nodal disagreement was 1.846 mm on 256 intervals. The original expression used K − pR²/2 for the central curvature. Enforcing both tip closure and the free moment gives pR²/2 − K. The corrected branch also checks edge closure analytically before returning the exact tip value. The [original output hashes](history/initial.sha256) refer to the separate failed run. They must never be applied to the corrected results.
* The [corrected beam table](reference/bench.csv) compares seven curvatures at 8 through 256 intervals with the existing discrete strip solver. The −2 m⁻¹ error fell to 0.0000159 mm. At 256 intervals the worst case is +2 m⁻¹ at 0.00737 mm. Its discrete contact fraction is still 1/256 for a continuum line contact with zero flat length. A first test also incorrectly expected different enum names on either side of the positive edge span limit. Both have the same edge mode. The corrected test checks the disappearance of central flat length and continuity of lift.
* [Refinement](reference/refinement.csv) reports largest differences over matching samples against the 40-cell, 1 s calculation. At 53 °C the thin-white peak gap varies by up to 0.0900 mm, the flat fraction by 2.45 percentage points. At 184 °C the supported yolk peak gap varies by up to 4.303 mm and the contact branch changes at three samples on the coarse grid. All 61 samples for that geometry exceed at least one screen. Finer transport cannot fix an invalid section assumption. No full convergence claim follows.

## Output inventory

[SHA-256](reference/SHA256SUMS) covers seven files. The comparator also checks the inventory and all compact references. [summary.csv](reference/summary.csv) contains the final row of each trace. The generated trace.csv retains all samples. Fields carry units in their headers. Axial and reaction fields ending in Nm are N/m, bending rigidity is N·m and the holding moment is N per unit-width convention. Water fractions are wet basis, water_loss is net export divided by initial water. Internal liquid and vapour throughput are cumulative and never added to external loss. The coagulation field uses protein mass weighting.

The generated profiles.csv records 608 symmetric half-profiles at 33 positions each. The exact peak is calculated separately. The generated adhesion.csv contains 1,440 positive-curvature edge probes with cost, drive, opening length, lift, front energy release and energy decrease per width. Its screen follows the zero-cost reference. Negative-curvature adhesive release remains unsupported. The remaining outputs are the audit and two comparison tables above.
