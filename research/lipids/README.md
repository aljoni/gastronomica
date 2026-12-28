# Lipids I · What warms, what melts, what escapes?

> For exact historical comparisons use the [pinned study runner](../README.md#reproduce-a-study). Run the chapter commands below in a full checkout of its corresponding public snapshot.

Computational research checkpoint based on Studio 0.2.0-alpha. **Scope** A prescribed heating curve and a closed one-dimensional layer, 10–35 °C only. No kitchen action changes. No measured Gastronomica material data, validation or safety inference. The numerical precision below helps compare implementations.

## Reproduce

From the repository root with JDK 21 (java and javac), Python 3.9+ and a POSIX shell, choose an absent path. No graphics, external data, Python packages or Gradle downloads are required for the experiment.

```sh
sh research/lipids/run.sh ../Lipids-run
(cd ../Lipids-run && shasum -a 256 -c -) < research/lipids/reference.sha256
(cd engine && sh gradlew test :core:javadoc --offline --no-daemon --max-workers=3)
```

The checksum example assumes a checkout named Source. Adjust its path for another checkout or use an absolute path to reference.sha256. The last command is a separate regression run. It requires the wrapper and test dependencies in the Gradle cache, or a normal online Gradle setup without --offline. Use a new output folder each time. If a run stops, retain the files for diagnosis. A complete run writes record.json last. All 11 files including that record are independently digestible. The Java solver emits binary64 round-trip decimals. The Python verification report also uses transcendental functions and the local math library. A new platform must report any byte mismatch, then examine values before claiming even numerical agreement.

Open **Butter-in-section.html** locally. Change the two cases, play or step through common recorded samples, move a depth probe or select a strip, then switch among temperature, solid fraction of fat and specific enthalpy. Pick weak-contact and strong-contact to isolate the role of assumed interface conductance. The same width represents different footprints. Temperatures at the faces are extrapolated from the finite-volume balance. An interior colour represents exactly one cell. Selected traces join the stored samples. No new simulation occurs during playback.

## Evidence and source map

* [Architecture and compatibility](Architecture.md) · [Decision and equations](Design.md) · [Primary butter literature and parameter register](Butter-evidence.md)
* [Heating curve](../../engine/core/src/main/java/org/gastronomica/LipidHeating.java) · [Layer](../../engine/core/src/main/java/org/gastronomica/HeatingLayer.java) · [JUnit checks](../../engine/core/src/test/java/org/gastronomica/LipidHeatingTest.java)
* [Exact input cases](cases.csv) · [Assay knots](paths.csv) · [Headless study](LayerStudy.java) · [Independent arithmetic](verify.py) · [Record generator](notebook.py)
* [Trapped and mobile fat, cheese and sources](Rendering-and-cheese.md) · [Transport and shear benchmark](transport.py)
* [Prospective protocol](Measurement.md) · [Empty long-format observations](observation-template.csv)

### Reusing the library

Instantiate LipidHeating from an Ingredient and named List of Knots. Supply separate cumulative heat in J/kg lipid at each temperature and a dimensionless crystalline mass fraction. The general primitive excludes ice and boiling operations. Choose the domain explicitly. Never use an unrelated curve because two materials share a name or an apparent slip point. The AMF transfer experiment is isolated in LayerStudy. For a closed uniform sample, heated(T0, kg, Q) inverts a heat dose. For a confined sample, construct HeatingLayer with the path and Setup. Start with initial(), then retain immutable branches using advance(integerSteps). Read cell(i), plateFaceC(), topFaceC() and totals(). Keep the old state if a step fails. To replay, rebuild from the initial state and exact count. There is no new Studio save format, free-form history importer or arbitrary warm restart from tabulated cell temperatures. The standard runner is intentionally pinned to this comparison suite. Use a distinct version and new reference checks for new protocols.

## Main predictions

The nominal 20 g catalogue layer starts uniformly at 10 °C, 10 mm thick. The 34 °C reservoir contacts one face through an assumed 200 W/(m² K) film. The other faces are insulated. At 300 s the hot face is 30.646 °C and the first cell centre 30.190 °C. The opposite face is 13.407 °C. The plate supplied 734.517 J, of which 452.518 J warmed material sensibly and 281.999 J entered the assumed transition term. Of the 16.220 g lipid, 6.877 g began crystalline, 3.093 g remain crystalline and 13.127 g are liquid. **All lipid is still inside.** A change in state does not establish oil deposition, mobility or loss of rigidity.

| Change to reference at 300 s | Mean °C | Solid lipid g | What changes |
|---|---:|---:|---|
| Reference | 19.435 | 3.093 | 32 cells, 0.01 s |
| Thickness 5 mm | 28.628 | 0.712 | Same mass, twice the footprint |
| Thickness 15 mm | 16.284 | 4.350 | Same mass, two thirds the footprint |
| Initial 20 °C | 26.379 | 1.113 | Same tabulation, different starting point |
| Contact 50 / 800 W/(m² K) | 15.511 / 21.162 | 4.401 / 2.591 | Unknown interface |
| Top air 20 °C at 10 W/(m² K) | 20.046 | 2.837 | Extra upper boundary exchange |
| Conductivity 0.214 / 0.242 W/(m K) | 19.169 / 19.624 | 3.203 / 3.013 | Constant transfer scenarios |
| Larger transition scale | 18.910 | 3.294 | 77.44 kJ/kg fat |
| Use mass curve for heat | 19.832 | 2.941 | Same energy scale |
| Omit transition energy | 22.631 | 1.934 | Artificial sensible-only control |
| Single cell | 16.153 | 4.032 | Half-depth film resistance retained |

Changing thickness at fixed mass changes thermal path **and** contact area. The contact sweep alone spans 5.65 K. Magnitudes depend on the chosen range. The one-cell temperature differs by 3.28 K even with identical material assumptions. The reference's fastest observed cell warms at 1.394 K/s on average during the first 5 s, roughly 17 times the calorimetric scan rate. A piecewise, rate-independent path is a sensitivity assumption here.

### Heat dose and independent observations

Uniform 10→35 °C at 5 K/min over 300 s requires 1199.095 J sensible plus 493.049 J transition in the reference. Alternative transition energies are 616.231 J (larger scale), 423.805 J (use the mass shape) and zero. At 30 °C the proxy has 15.780 g liquid fat in a 20 g sample. The two existing initialisations give 8.110 and 14.348 g. None of these values measures free oil. External DSC-derived fat profiles disagree with the reference interpolation by 11.37 percentage points at 15 °C in one transfer comparison. Differences in materials and conditioning preclude lot-specific validation.

**Cooling check.** Re-evaluating Gerlei et al. Eq. 1 at 4 °C using Table 6 and a zero time origin yields half-times of 12.74 versus 22.58 min reported for AMF and 16.70 versus 8.00 min for AMF41. The offsets even differ in sign. These are reproducibility questions for the fitted time windows, origins and raw signals. No reverse path has been implemented.

## Verification and unsuccessful attempts

* 13 cases × 61 samples, 23,485 cell samples, four prescribed ramps with 1,204 rows, 72 refinement rows and 21 guard challenges. Each case replayed directly and by sample intervals with identical final cell enthalpies and totals. The independent Python integration recalculates mass, phase and heat from recorded temperatures, not Java energy totals. Highest absolute sampled energy residual across main and refinement rows was 1.46 × 10⁻¹¹ J. Independent reconstructed budget error stayed below 1.14 × 10⁻¹¹ J. No adjustment or balancing sink.
* **Linear comparison.** For the zero-transition plate with an insulated opposite face, use separation of variables with x measured from the insulator. The normalised temperature deficit is Σ 4 sin(μ) cos(μx/D) exp(−μ²αt/D²)/(2μ + sin(2μ)), μ tan μ = bD/k, α = k/(ρc). For the mean replace cos by sin(μ)/μ. See [transient conduction notes](https://www.sfu.ca/~mbahrami/ENSC%20388/Notes/Transient%20Heat%20Conduction.pdf). Summing 16 and 32 modes agreed within 10⁻¹¹ K. At 128 cells and 0.005 s the largest absolute temperature error across both faces and the mean at 60, 180 and 300 s was 0.000269 K or smaller.
* **Nonlinear comparison.** Mean at 300 s, fixed 0.005 s, for 4/8/16/32/64/128 cells was 19.1940 / 19.3849 / 19.4219 / 19.4345 / 19.4368 / 19.4374 °C. The hot face went 30.6456 → 30.6447 → 30.6454 °C over the last three grids. This is not monotone convergence. At 32 cells halving the step from 0.4 to 0.2 to 0.1 s gives 19.43648 / 19.43550 / 19.43501 °C. A more accurate time integration cannot resolve structural uncertainty.
* **Original 90 °C challenge.** 20 g at 30 °C, 10 mm, same contact. Coarse 8 and 32 cell estimates of the initial face already exceed 35 °C. Those are spatial artefacts. With a 25 µs step the last accepted times for 64/128/256/512 cells are 44.600 / 75.825 / 81.275 / 82.525 ms. The 512-cell step to 82.550 ms is refused. For the constant 30–35 °C slope use c_eff = c + 0.811 × 61960 × (0.011 − 0.0001)/5. The half-space solution gives exp(u²) erfc(u) = 55/60, u = b √(αt)/k with α based on c_eff. This yields 82.963 ms. The reverse side is about 110 diffusion lengths away. The numerical estimate is still early by about 0.4 ms. This calculation estimates exit from the table only. The assumed heating path has no qualification at this rate.
* **Negative cases.** Additional trials deliberately refuse a 4 °C start, a cool top causing a temperature reversal, and a 1 s step beyond the 0.4684 s stability bound. A coarse cell can conceal local cooling. The tests also reject malformed curves, negative heat and invalid material parameters. A new test fixture first used an invalid zero particle size. It now respects the existing lower bound. No relaxation of Core constraints.
* **Numerical corrections.** An equilibrium at 14.1 °C could falsely cool when a round trip through enthalpy changed temperature by one representable step. The prescribed temperature is retained exactly at its initial enthalpy. An exact upper dose is checked before division, unresolved uniform doses report an error. At cell 37, step 411 on the linear 64-cell grid, rounding absolute temperatures erased a real internal gradient and produced false cooling. Mass-specific enthalpy differences now determine the temperature difference interval by interval. The failed state, comparison code and partial run are preserved outside the checkout and the regression test reproduces the critical inputs.
* **Transport.** Swapping two hypothetical first-order rates leaves the accumulated receiver trajectory identical analytically. At 1 s the received share is 0.3995764 for either order. The trapped shares differ (0.3678794 and 0.1353353). Even a perfect collection curve cannot identify those two processes separately. The benchmark transfers donor enthalpy and assumes isothermal liquid. Cheddar's small-amplitude response check gives no extensional or strand predictions.

## Notebook conventions

Inputs are in SI except the explicit g, mm and °C fields. Boundary h is W/(m² K). In profiles.csv cell i=0 touches the plate, sfc is kg solid/kg total fat, h_J_kg is J/kg whole food relative to 10 °C. History maxRate_K_s is the largest cell-average rate over the preceding sampling interval and zero at admission. The ledger in J starts at the actual admission temperature. The reference and variant paths are defined by paths.csv, LayerStudy and record.json. Limits CSV blanks mean no admitted state. The velocity of the inspector time cursor is presentation only. Measured physical observations are absent. Never fill missing fields with zero or treat the optical extent as crystalline fraction.

**Next experiment.** Characterise one butter lot across p-NMR, DSC and confined contact heating with independent temperature and heat-flux measurements. Challenge a second lot before coupling flow. Test a separately measured oil receiver and tissue mobilisation before considering a porous link. Keep the two bulk guards and old recordings unchanged. No migration, kitchen integration, physical release, cheese stretch or graphics changes follow from this checkpoint.
