# Lipids XX · What makes a fat melt?

> **Correction · 30 December 2026** — The inspector now distinguishes heat transfer from energy carried by expelled liquid. The pan discussion distinguishes the liquid layer from the video. Calculations and conclusions are unchanged. [Original wording](https://github.com/aljoni/gastronomica/blob/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx/README.md) · [GS-2026-002](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-002)

Experimental library research. [Open the offline inspector](#inspect-the-recorded-calculations) · [Illustrated guide](Guide.md) · [Equations](Model.md) · [Evidence and parameters](Evidence.md) · [Acceptance protocol](Criteria.md) · [Verification](Verification.md) · [Reproduce](Reproduce.md)

**A change in shape does not measure melting. A change in liquid content does not measure escape.** The sealed pan experiment passed its own conservation and capacity tests. It fails a different question. Could a dense, immobile 900 kg/m³ matrix and its contents occupy every recorded cell? Even removing every active constituent would leave too little space in some cells. A new experiment separates two contributions that a silhouette merges, phase-specific volume change and actual withdrawal. A third experiment shows why even perfect mass and heat measurements at two endpoints may be unable to tell which material left.

This work provides a constraint and a way to test it. It does not establish predictive melting or drainage of culinary fats. It changes no existing model, release, video or Studio behaviour.

## Why volume comes first

The physical questions have a sequence. Energy supplied at a heater can warm metal, escape to the environment or cross a contact. Thermal and compositional history can change the molecular phases and crystal network. A network can lose resistance while some crystals persist. The liquid that exists may be disconnected, locally mobile or retained behind an interfacial barrier. A pressure difference and a connected path can drive flow. Escape also depends on the receiver. Wetting and external redistribution are further questions.

Real mixtures can cross a range of phase equilibria, with thermal history affecting which structures appear. [The evidence review](Evidence.md) explains why a DSC end point, an NMR solid content, a probe force and a collected mass cannot be interchanged. A pressure model needs an account of how much room is available locally. A force law or a larger release coefficient added to an incompatible volume description could hide the error. We chose to test this prerequisite first.

The investigation used the [sealed XIX formulation](../lipids-xix/README.md), [release analysis](../lipids-xix/release/README.md), [oil limits](../lipids-xix/oil/README.md), [XVIII contact work](../lipids-xviii/README.md) and previous conservative phase accounting. A flooded bearing, a free liquid layer and an outlet through a deforming solid have distinct boundary conditions. We kept the original operators separate. The only new Core component is [DenseColumn](../../engine/core/src/main/java/org/gastronomica/DenseColumn.java). The selection experiment reuses PhaseCell. All controls, studies and instruments here are headless or read-only.

## 1 · Reconcile the six-minute pan result

![Contact and storage challenge](figures/Packing.svg)

The initial 20 mm cube occupies 8.000 mL and contains 7.200 g. At 360 s Direct has a **peak** height of 11.74266 mm, **mean** height 11.67279 mm, footprint 613.288 mm², envelope 7.158789 mL and mass 6.897345 g. Bulk density is 963.48 kg/m³. Height fell 41.29%, area grew 53.32% and mass fell 4.20%. The initial 5.760 g matrix remains. All 1.440 g of convertible population has transitioned or left. Of that, 1.137345 g remains liquid inside, 0.302655 g is outside. At 900 kg/m³ the outside amount occupies 0.336283 mL. No missing liquid is required by the original accounts.

Of the 0.841211 mL reduction in body envelope, 0.336283 mL equals external volume and 0.504928 mL is a change in apparent spare space under the frozen capacity rule. No measured gas volume, internal pressure or vent history explains that second term. Closed ends at 11.43059 mm peak height, 623.329 mm², 7.125024 mL, all 7.200 g inside and no external liquid layer. Under this mechanical law the specimen can even be shorter when nothing leaves.

In Direct, the heater stops at 180 s. The external liquid layer (labelled “Film” in the figure) then contains 0.099916 mL. Its subsequent increase is 70.288% of the final total. Stored metal energy still crosses the contact. In the Early branch shown in the video *Into the Frying Pan*, the heater stops at **64 s**. That branch ends with 0.323290 mL outside the specimen. The separate Continue test keeps 32 W for 360 s and ends at 0.336119 mL. Of 5760 additional joules absorbed in Continue, only about 51.59 extra joules cross to the body and external liquid layer. The metal and surroundings take most of the difference. The remaining material and accessibility determine release once the transition saturates.

### The stronger test

For each cell compare current volume with the sum of intrinsic constituent volumes. At 141 s the central basal cell has 0.08057 mL available. At the test density its matrix alone needs 0.10000 mL, and its matrix plus retained liquid need 0.12500 mL. At 360 s the positive shortfalls total 0.726938 mL across 44 of 64 cells. A spare 0.222010 mL elsewhere masks part of that shortfall in a bulk calculation. Moving liquid between cells cannot fix the lower bound imposed by a stationary matrix. The [vertex audit](audit/README.md) includes individual histories and the conditional corner test.

| Body grid | Worst local deficit, % of initial cell | Worst net deficit, % of cube | First failure even without active mass, s | Local peak, s | External liquid at 360 s, mL |
|---|---:|---:|---:|---:|---:|
| 3³ | 34.278 | 12.098 | 140.00 | 161.25 | 0.354145 |
| 4³ | 35.543 | 12.658 | 121.50 | 141.25 | 0.336283 |
| 5³ | 36.236 | 11.880 | 110.75 | 129.00 | 0.341697 |
| 6³ | 36.660 | 12.129 | 103.75 | 120.75 | 0.339967 |
| 8³ | 37.159 | 11.953 | 95.25 | 110.75 | 0.320548 |
| 10³ | 37.431 | 11.824 | 90.00 | 104.75 | 0.310960 |

Direct, 64 annuli, 30² receiving grid, four coupling intervals per second. The original internal substep also follows the grid. Extrema are sampled separately at exchange boundaries. See [12 runs](reference/grid.csv), [1,000-cell extension](reference/fine.csv) and [density bounds](reference/bounds.csv). The qualitative rejection survived all configurations including Closed, Early and Continue. At 10³ a uniform intrinsic matrix would need at least 1691 kg/m³ with the recorded active inventory at 900, or 1151 kg/m³ even after removing every active constituent locally. These counterfactual constraints do not estimate real material density.

The two finest successive changes in the Direct local peak magnitude were 0.499 and 0.273 percentage point. They pass the predeclared absolute change screen. Peak time continues to move earlier. The finest external liquid volume is 7.53% below the 4³ value. A near-stable final height does not imply convergence of efflux. At fixed 4³, changing coupling from 4 to 8 to 16 Hz gives 0.336283, 0.336140, 0.336130 mL. This one axis of refinement cannot repair the grid sensitivity.

## 2 · Test how the receiving surface can confound release

The re-executed XIX [liquid-layer grid sweep](../lipids-xix/release/Sensitivity.csv) gives Continue minus Direct differences of −1.343, −0.164, +0.227, +0.009, −0.319 and +0.031 µL at 24, 30, 36, 42, 48 and 60 cells per side. **No physical ranking follows.** A footprint edge crossing a receiving cell changes the available area. The common one-step capacity limit also lets the lowest active donor constrain the entire step.

In an isolated 0.004 mm² receiver, adding a low donor with one trillionth of the upper mass changes the frozen 0.25 s delivery from 13.032794 to 5.400000 µg. Continuous-time delivery tends to 11.023741 µg in both cases. An endpoint solve stays continuous but can miss the low donor entirely on a coarse step. Two common-cap series missed the specified convergence test. See the [136 comparisons, event solution and failed tests](receiver/README.md). The small-area fixture isolates a numerical cause of sensitivity. It omits moving-wall feedback. It cannot assign the full reversal to that cause or qualify a substitute pan solver.

## 3 · A dense thermal control

![Phase and withdrawal histories](figures/Column.svg)

The dense column keeps area fixed and lets thickness follow the current masses and specified densities. No deformation resistance or pore pressure is inferred. Each layer sees its own ideal side takeoff. A bath is deliberately changed from 49 to 12 to 49 °C at 180 and 540 s. This cold boundary actively removes heat. XIX remains the finite pan and passive shutoff control.

| Time, s | Mean °C | Height, mm | Convertible solid, g | Retained liquid, g | Collected, g | Net bath heat, J | Exported enthalpy, J |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 0 | 15.000 | 20.000 | 1.440 | 0 | 0 | 0 | 0 |
| 38 | 19.298 | 20.015 | 1.325 | 0.109 | 0.0065 | 39.569 | 0.538 |
| 180 | 26.503 | 19.539 | 0.529 | 0.670 | 0.240 | 150.510 | 20.626 |
| 360 | 21.407 | 18.825 | 1.001 | 0.014 | 0.425 | 80.878 | 36.332 |
| 540 | 16.317 | 18.819 | 1.015 | 0 | 0.425 | 45.324 | 36.361 |
| 720 | 28.747 | 18.480 | 0.269 | 0.561 | 0.610 | 184.794 | 52.540 |

Standard, 32 layers × 64 steps/s. Means weight original material equally. Totals may differ in the last displayed digit. Initially volume increases by phase conversion slightly faster than it decreases by extraction. At 38 s the bottom is already at 25.20 °C and the top at 16.63 °C even though the mean is below onset. The first height maximum is small and model-specific. At 180 s conversion contributes +0.28104 mm, takeoff −0.74216 mm. At 540 s there is no internal liquid, but the withdrawn amount remains outside. After reheating, 132.254 J is stored in the residue, relative to 15 °C. Cumulative carried energy plus that stored amount closes the bath ledger.

Holding matrix and crystal density at 900 kg/m³ and sealing the outlets, the 720 s height is 20.32665, 20.00000 or 19.73092 mm as liquid density changes from 810 to 900 to 990 kg/m³. More than a gram is liquid in each case. With equal densities the height stays fixed throughout the closed trial. Opening the same material gives 18.30339 mm and 0.61078 g collected. Bath and geometry are coupled through the changing layer resistances, so temperatures can also change. These density settings test signs. They are unmeasured.

| Perturbation from standard | Collected by 720 s, g | Mean °C |
|---|---:|---:|
| Standard | 0.60954 | 28.747 |
| Quarter / fourfold removal rate | 0.24019 / 1.06042 | 28.037 / 30.059 |
| Half contact coefficient | 0.31555 | 24.766 |
| Initial 8 °C | 0.47027 | 27.852 |
| Half depth, half original mass | 0.50002 | 41.605 |
| Cool at 64 s / 180 s without reheating | 0.04830 / 0.42501 | 12.706 / 13.941 |
| Remain on the hot bath | 1.28389 | 46.775 |

The dominant variation with the imposed rate warns against reading metered loss as predictive. A 19 °C hot boundary gives no transition in the 20–30 °C band. An all-inert column never releases. With 100% convertible mass a closed cell can be entirely liquid. The metered stack requires some residual support. All [31 runs and observation times](reference/endpoints.csv) are retained.

## 4 · What does a collected mass fail to tell us?

![Selection and cooling](figures/Selection.svg)

Take 0.360 g from 0.720 g of liquid at 25 °C. The remaining mass, temperature, initial post-draw enthalpy, liquid inventory and volume are identical under three selective extraction rules. Cooling the residue to 22.5 °C rejects **44.1, 30.6 or 17.1 J** if the lowest thresholds, a constant share of every molten band, or the highest molten thresholds left first. Cooling directly to 20 °C rejects **61.2 J in every case**. The [band tests](reference/selection.csv) agree at 4, 40 and 400 bands because the test boundaries align. This is an exact discrete counterexample to identifiability from endpoints. It is no evidence for the real order of withdrawal. A scalar history would discard distinctions needed by other policies.

## Confidence and next decision

| Status | What survives |
|---|---|
| Mathematical | Local additive-volume inequality, monotone energy inversion, fixed-pressure debit identity and non-unique selection from endpoint observables under the stated hypotheses. |
| Numerically verified | Restored XIX controls, dense-column balances and convergence screens, matched branch continuations and isolated receiver references. |
| Experimentally supported elsewhere | Density changes with crystal history, distinct probe and phase measurements, thermal paths and collection-method dependence. See the [register](Evidence.md) for material, uncertainty and method. |
| Physically motivated | Local compatibility, changing thermal resistance, receiver backwater and testing partial cooling as a discriminator. |
| Synthetic | Matrix law, constant constituent volumes, ideal threshold distribution, takeoff rate, pressure-response coefficient, shared thermal properties and equilibrium return. |
| Open | Intrinsic density and void inventory of a specific specimen, stress and local pressure, network connectivity, permeability, interfacial retention, co-transport of water, cooling kinetics, separation and loss of cohesion. |

**Original recommendation for XXI.** Measure volume and outflow together in a characterised, confined structured-fat specimen. Begin with one dry, documented batch. Measure intrinsic density versus temperature and conditioning, bulk volume and air independently. Use matched sealed and draining cells with controlled load, calibrated compliance, known collection dead volume and a blank for evaporation and apparatus drift. Synchronise height, cross-section, force, pressure if accessible, core and wall temperature, collector mass and effluent composition. Sample residue and effluent separately for composition, solid content and calorimetry. Include partial cooling, complete cooling and rate controls on matched aliquots. Select temperatures from preliminary scans of that batch. A measured latent heat per constituent is needed to infer selection from heat.

Predeclare measurement uncertainty and replicate across independent preparations. Use some batches for calibration, keep whole batches and one load schedule blind. Compare equal-density, measured phase-volume and measured void-space hypotheses before fitting a flow law. Reject any proposal requiring negative local space or unexplained work. Test whether the partial-cooling and compositional observations separate candidate removal rules beyond instrument and batch variation. Only then consider coupling constrained mechanics to transport and a free exterior liquid layer. Whole butter needs a separate water and emulsion balance. This recommendation describes the end of study XX.

The practical advance is a way to reject inadmissible interpretations and design a distinguishing experiment. A defensible rate of free melting in a frying pan is still out of reach. The 82.525 ms historical butter boundary and chicken safeguards remain unchanged.

## Inspect the recorded calculations

[Download Inspect.html](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xx/research/lipids-xx/Inspect.html) using Save Link As, then open it in a browser. The page is self-contained and reads recorded results. For a new experiment use [the source instructions](Reproduce.md). The generator reproduces this page with the original input files. The public edition retains the original numerical files and the original verification order. The publication commit dates the public edition, not the prior experiment.
