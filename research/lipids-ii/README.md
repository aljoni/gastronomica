# Gastronomica · Lipids II

> For exact historical comparisons use the [pinned study runner](../README.md#reproduce-a-study). Run the chapter commands below in a full checkout of its corresponding public snapshot.
## From melting to mechanical release

**Computational research. No new physical measurements.** The question is what has to happen between a fat crystal disappearing and oil moving across a surface. This checkpoint separates the experiments required to answer it. Neither its thermal scenario nor its extraction rig predicts a free pat melting in a kitchen.

### Reproduce the study

From a fresh checkout use a POSIX shell, a JDK 21 with javac and Python 3.9 or later. Python uses only the standard library. The destination must be new. The runner uses Core directly, needs no display or network and leaves failed runs available for inspection.

```sh
sh research/lipids-ii/run.sh ../lipids-II-run
(cd ../lipids-II-run && shasum -a 256 -c -) < research/lipids-ii/reference.sha256
sh research/lipids/run.sh ../lipids-I-control
(cd ../lipids-I-control && shasum -a 256 -c -) < research/lipids/reference.sha256
# Where the Gradle distribution and dependencies are already cached
(cd engine && sh gradlew --offline --no-daemon --max-workers=3 test :core:javadoc)
```

Open the generated **Inspector.html** offline. Choose A and B in Heating, Extraction or Creep. Click a trace to seek, select a layer cell and export the underlying records. Start with reference/thin, then blocked/open, then swap-a/swap-b and probe-a/probe-b. Use the two Pam’s 20 °C tables at the load change. **Film.html** explores the separate oil layer, including point probes, viscosity changes, sensitivity and source CSVs. It is a numerical liquid-film inspector. No cinematic assets or connection to a running kitchen are required.

The main manifest pins 20 outputs including the input copies and record.json. It is stricter than the equations' numerical tolerances. Use sha256sum in place of shasum -a 256 where appropriate. If fingerprints differ, keep both runs, record interpreter, OS, JDK, floating-point and line-ending details, compare individual histories and inspect the signed residuals. Do not call a tolerance match a byte match. Use a clean checkout with original LF line endings. record.json includes the source fingerprints of the headless experiment and Core, model versions, content roles and conditioning. Study IDs and the ordered CSVs define the controls. Timestamps are in simulated seconds per fixture. The archive carries the commit ID separately to avoid self-reference.

### Results for the requested 20 g challenge

The [original computation](../lipids/README.md) still stops at the end of the measured pair. For a 10 mm slab initially at 30 °C, prescribed 90 °C plate and assumed contact 200 W/(m² K), the 512-cell study accepts 82.525 ms and rejects 82.550 ms. The early-time continuum estimate is about 83 ms. That is the 35 °C **evidence limit at the heated face**. No observation of physical failure, liquid onset or collapse is implied. A coarse-grid face extrapolation can start outside the domain even before heat enters. At 32 cells the reconstructed face is 37.18 °C at time zero. Use stop.csv and the refined model to study onset, never the five-second inspector frames. In the viewer, mass above 35 °C counts cell centres, not faces.

The following predictions assume the extended heating path, fixed geometry, a confined composition, insulated top and sides, an effectively infinite plate and no convection or release. Varying thickness at constant mass changes footprint. Nominal density 920 kg/m³ gives 21.74 cm² for the 10 mm case. Cells have equal mass. No prediction of a constant footprint for unconfined butter.

| 300 s, 32 cells, Δt=0.01 s | Mean °C |
|---|---:|
| 10 mm, tail40 | 61.455 |
| 5 mm / 15 mm | 82.931 / 50.990 |
| Initial 10 °C / plate 60 °C as separate changes | 46.107 / 45.660 |
| Contact 50 / 800 W/(m² K) | 50.404 / 65.793 |
| Conductivity 0.18 / 0.30 W/(m K) | 58.446 / 64.834 |
| Alternative composition and density, transferred thermal curve | 61.481 |
| Completion moved to 43 °C / alternative DSC shape | 61.455 / 59.281 |

Reference faces are 83.444 and 49.341 °C at 300 s. Absorbed heat is 1519.743 J, including 11.055 J assigned to transition. All 16.22 g of fat is then liquid in the model, still retained by construction. The two small-tail endpoints differ by only 0.000027 K in mean temperature. Changing the heat distribution matters far more. Across 27 crossed assumptions the 300 s mean spans 46.49–70.16 °C. These are tested limits, without probability weights. The alternate calorimetric shape and the solid fraction come from different evidence. Its residual heat after reported crystal loss makes it ineligible for extraction. Changing an optical appearance or enabling an ordinary kitchen workflow on this basis would be premature.

### Mechanics and movement

* A connected crystal network can carry shear and restrict liquid motion. The NMR liquid fraction belongs to an assay of the lipid portion. It cannot identify contact strength or a released volume. At 250 Pa and 20 °C, two published representations labelled Pam’s give 2.048% and 6.364% shear strain after 300 s. Keep both fits. No interpolation to hot butter, yield or failure. The 12 histories include instantaneous and delayed recovery, irreversible strain and energy per volume.
* The supported 1 mm apparatus is a **separate experiment**. At 300 s, intact and blocked collect zero. Blocked has 12.596 g mobile in the manifold while intact has none. Open has 3.624 g trapped, 2.815 g mobile and 9.781 g collected. Donor and receiver are 79.281 and 83.126 °C. No fat or heat is discarded at the boundary. Rates, pressure and the manifold are imposed. The 54 combinations span 0.730–15.140 g collected.
* With all oil initially liquid at 40 °C, two mechanisms give identical receiver curves and 9.790 g after 300 s under 1000 Pa. An internal assay or separately reducing pressure to 500 Pa discriminates them. Predicted collection becomes 7.172 versus 6.274 g. This is conditional on no associated change in structure or viscosity.
* The last open receiver inventory and thermal energy initialise an imposed rectangular gate fill. After a further 10 s the 160-cell depth-averaged trough predicts 35.697 mm RMS distance from centre, 83.539 °C and 8.103 J heat added. There is no computed path across the fixtures. Unresolved wetting matters. At 80, 160 and 320 cells the widths are 35.711, 35.697 and 35.694 mm, yet transferred heat is 8.269, 8.103 and 8.012 J. Apparent convergence of one quantity does not qualify the other.
* For chicken skin the published temperature contrast differs by 22.7 percentage points between grind settings. Endpoint efficiency alone cannot distinguish accessibility and actual collection. Cheese data support a separate small-strain Mozzarella benchmark. The reported factor-of-10 and factor-of-20 transfer failures, an oil accounting discrepancy and fork assay limits are retained. Cheddar remains the unchanged prior reference. No strand or free-flow model.

### Numerical qualification and limits

1. [Independent audit](audit.py) re-evaluates 793 heat records, 25,376 cells, 671 extraction records plus both ledgers and 1,152 creep states. It reconstructs energy from phase and composition, uses discrete cascade powers and analytical shear responses, and checks two unchanged Lipids I projections. Python and Java share some parameter assumptions. Agreement cannot identify those parameters. The maximum isothermal difference from continuous collection is 0.752 mg at the standard step.
2. [Refinement](benchmarks.py) evaluates a separate sensible-only slab against the Robin/insulated eigenfunction solution with μ tan μ = Bi. Peak absolute errors at the three times (5, 60 and 300 s) are below 0.00070 K for the mean and 0.00449 K for the hot face at 128 cells, step 0.005 s. In the phase-changing scenario at that step the mean at 300 s goes 61.45464 → 61.46031 → 61.46173 °C for 32 → 64 → 128 cells. At 32 cells over 0.25 to 0.005 s steps the observed range is 0.00467 K wide. No order extrapolation across moving phase boundaries.
3. For opening and discharge, halving 0.05 s three times moves final collection from 9.780853 to 9.780178 g. The differences approximately halve. Across the transfer sweep the maximum absolute combined thermal residual is below 2.4 × 10⁻¹¹ J, mass below 3.5 × 10⁻¹⁸ kg. Inspect both individual reservoirs separately. Residuals check bookkeeping, not accuracy.
4. [Liquid film](Transport.md) has an independent similarity solution. Retain the worsening profile error with timestep refinement at fixed grid. The dry-cell placeholder once affected heat by a rounding term. Wetting now takes advected heat only. The [extraction corrections](Design.md) retain two depletion failures and the apparatus capacity issue. No residual is reset to zero to pass a test.
5. The [research boundary](Continuity.md) remains intact. Headless checks on Apple Silicon reproduced archived DCW branches and the two Full recording formats. Both 20 g butter and chicken at 30 °C on 90 °C still refuse unsupported bulk heating with rollback and restored refusal. No DCW, CLI command, catalogue or existing solver was changed. The study driver is a dedicated CLI over Core. No qualification of other platforms, validation of free melting or food safety assessment.

### What to measure next

The highest-value comparison is a **single matched batch** with independently measured thermal history, temperature-dependent crystal fraction, calorimetry, mechanical creep and oil collection. Pair delayed drainage and internal assays, then perturb the drive without disturbing the bed. Only use a coupled constitutive law if it predicts a held-out pressure and thermal history. Measure evolving area, two-sided contact temperatures, net heat, separate water and lipid masses and film profile before converting the fixed apparatus into a moving-boundary pat. Treat air entrainment, serum loss, droplet coalescence, foam and cooling as open problems. Store provenance of each lot including upstream cream processing if known. No engine behaviour is keyed to that label.

| Evidence and next actions | File |
|---|---|
| Phase assays, higher-temperature transfer, water, processing history | [Thermal register](Thermal-evidence.md) |
| Morphology, shear evidence, coefficient discrepancies | [Structure](Structure.md) |
| Conserved quantities, method and rejected assumptions | [Equations](Design.md) |
| Pressure, hydraulic storage, gravity current, animal tissue | [Transport](Transport.md) |
| Protein networks, oil, oscillatory shear, extension and failure | [Cheese](Cheese.md) |
| Accessible observations, specialist assays, uncertainty and hold-outs | [Measurement programme](Validation.md) · [blank template](instrument-template.csv) |
