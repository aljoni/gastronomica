# The British Kitchen VI · What holds up the roof?

**Computational checkpoint.** In the preserved Phase V section, a cut only 34 µm thick interrupts every ring at removal. If the gas fills those drawn faces, it would push upward with **197.5 N**, against about **0.302 N** of upper material weight. Phase VI introduces communicating gas paths, opposing surface resistance and nonpenetration. The new section admits a possible solid connection to the base. Its required shear capacity remains unknown. Neither calculation demonstrates physical support of the elevated material.

[Support and force audit](Support.md) · [Model and benchmarks](Model.md) · [Evidence review](Evidence.md) · [Measurements](measurement/README.md) · [Kitchen continuation](Restart.md) · [3D diagnostics](render/README.md) · [Compact reference files](reference)

## Reproduce offline

Use JDK 21 with javac, Python 3.9 or later, and unused output directories outside the checkout. The studies and diagnostic renderer use standard libraries. From the repository root run

~~~sh
python3 -B kitchen/vi/run.py ../vi-results
python3 -B kitchen/vi/compare.py ../vi-results
~~~

Open the generated Inspector.html locally in a modern browser with DecompressionStream. Choose closed/opened for the matched histories, inherited/closed for the formulation change, or blocked/internal to isolate the added transport. Compare 480, 500, 600, 1200 and 1500 s. Investigate the thin top opening with a probe before interpreting its apparent continuity on screen. Recordings use SI units and degrees Celsius. Names ending in Pa denote absolute gas pressure unless labelled gauge, jump, load, reaction or stress. Each material ID is a zero-based ring and layer pair. Saved gas inventories include the slit and dispersed gas exactly once.

For the preserved Phase V experiments plus both sets of stills and the force comparison, run the following additional commands. Allow about 1 GB of work space for both studies and displays. The offline renderer needs a JDK with java.desktop and local fonts.

~~~sh
python3 -B kitchen/v/run.py ../v-results
python3 -B kitchen/v/compare.py ../v-results
python3 -IB kitchen/vi/render/render.py ../v-results ../stills/V --phase V
python3 -IB kitchen/vi/render/render.py ../vi-results ../stills/VI
python3 -IB kitchen/vi/render/loads.py ../vi-results ../stills
~~~

The full 3840 × 2160 plates, paired previews, contact sheets, geometry and recording files regenerate locally. The repository carries source, reference tables and hashes in place of bulky generated images. The [render guide](render/README.md) covers the section export and colour checks. Compare numerical data before image bytes. Fonts, PNG encoders and the inspector's lossless zlib stream can differ between systems. A mismatch fails strict comparison and needs investigation.

The calculation and tests were exercised on Apple M2 Max, macOS 27.2 arm64, Homebrew OpenJDK 21.0.13.1, Python 3.9.6 and zlib 1.2.12. To run all Java tests use the checked-in Gradle wrapper. Initial Gradle and test dependencies may require a network connection.

~~~sh
(cd engine && ./gradlew clean build :cli:installDist :core:moistureVerification)
sh engine/cli/build/install/gastronomica/bin/gastronomica --kitchen continue ../vi-results/kitchen/mid.gki 1500 ../continued.gki
cmp ../continued.gki ../vi-results/kitchen/closed.gki
~~~

481 Java tests passed locally, including 467 inherited cases. [Persistence](Restart.md) covers older frames, simultaneous preparations and atomic rejection. This is a research branch with no cross-platform product qualification.

## Experimental conditions

The [protocol](ConnectedStudy.java) reuses the Phase III–V preparation, variable oven and presets. For the main pair combine 10 g flour, 14 g whole egg and 16 g milk initially at 20 °C. Stir for 60 s, rest 540 s, assume 3.5% initial gas by volume. Use a 64 mm bore, 30 mm rim and 21 J/K tin. The preheat is 1800 s at a 210 °C controller setting with a 10 s loading period. Starting tin and air temperatures are 213.694 and 116.801 °C. Both arms follow the same calculated forcing until the door opens at 480 s in one arm only. Close it at 500 s. At 1200 s expose both preparations with their tins to room conditions for 300 s. The chamber drives each preparation one way. Four rings, 16 layers, four rupture bands per ring, a 0.25 s material step and an 8 Hz chamber define the main run. There is no stochastic input. See [inputs](reference/inputs.csv) for all 26 arms and [grid design](ConnectedGrid.java) for the 150 full sweeps.

### Matched outcomes

| Equivalent depth in mm | V uninterrupted | VI uninterrupted | VI door |
|---|---:|---:|---:|
| Initial | 11.714 | 11.714 | 11.714 |
| At 600 s | 20.028 | 22.448 | 22.476 |
| Maximum on 5 s records | 24.027 | 22.530 | 22.500 |
| At removal | 21.651 | 21.725 | 21.776 |
| After resting | 10.422 | 10.468 | 10.493 |

Depth means total volume divided by bore area. Both VI runs first break at 160.25 s, first open at 160.50 s and first admit an inter-ring path at 165.75 s. Their step maxima occur at 555 and 577 s. The second falls between regular samples. Event recordings hold both histories at the union of those times. A step-resolved rerun of inherited peaks at 24.02845 mm at 957.25 s. The published five-second Phase V maximum remains unchanged.

At removal, the VI uninterrupted axis and rim reach 27.634 and 15.648 mm. The nominal model retains 31.235 g, with 30.98 mg vapour and 16.63 mL of slits spread across eight gas components. It has ten broken bands and four wall detachments. The opened arm retains 31.278 g, with 31.04 mg vapour, 16.64 mL of slits and seven components. Both have zero active side area and about 0.996 dry-mass-weighted setting support. The support index tracks transformation, not proof of load-bearing strength. Uninterrupted slit volume contracts to 0.219 mL after rest. The model cannot classify this as physical buckling.

### Which changes matter?

The [matched 20 s section test](reference/overlap.csv) finds a 90.408 kPa maximum jump across a positive overlap in V, 16.672 kPa with the new face law but extra paths blocked, 7.001 kPa with added internal paths, and 6.183 kPa with exposed ports allowed. With old mechanics and new internal paths the value is 39.266 kPa. Different shapes and times enter these maxima. They do not measure relaxation of a single tracked pore. In the reference calculation the largest jump over **all** positive overlaps at solver endpoints is 6.187 kPa and over admitted edges 6.183 kPa. Pressure can still differ within a component. The common pressure approximation remains unverified.

Changing only the aperture cap from 3 to 30 µm changes the step maximum from 23.318 to 22.456 mm at 4 Hz, and the peak time from 964.75 to 534 s. Holding radial areas fixed gives 19.531 mm. Raising matrix permeability to 10⁻¹³ m² gives 16.990 mm. Increasing nominal wall peel energy tenfold gives 24.570 mm with jumps approaching 50 kPa across overlaps. Omitting reference weight gives 22.543 mm. Removing neighbour stiffness gives 22.402 mm. These scenario effects cannot be assigned probabilities.

At 2, 4 and 8 Hz on the nominal mesh the uninterrupted runs count respectively 6, 7 and 6 reclosures. All three retain six closures after openings reaching at least 100 µm. The extra small transition is unresolved. No inertial oscillation can be identified in this overdamped law. Contact changes can also reflect switching thresholds, staggered gas exchange and changing local loading.

### Numerical and physical limits

* [Grid comparisons](reference/grid-audit.txt) use 2, 4 and 8 rings, 8, 16 and 32 layers and 2, 4 and 8 Hz. All 27 standard pairs have a negative opened-minus-closed difference at 500 s. At 600 s the range is −0.142 to +0.173 mm, with 17 positive. At removal it is −0.164 to +0.139 mm. The nominal primary +0.0285 mm has no reliable direction. Another 48 matched pairs isolate alternatives at three time steps. The [door table](reference/door-grid.csv) includes every pair.
* [One change at a time](reference/refinement.csv), doubling rings, layers or frequency from the 4 × 16, 4 Hz control shifts the depth history by up to 5.321, 2.269 or 0.087 mm at shared five-second times. Across all principal meshes the largest departure from nominal is 7.401 mm at 1120 s. The model has not demonstrated spatial convergence. Refinement changes possible interfaces and possibly effective transport. The local dispersed fraction reaches 94.36% in the reference and 97.67% across the sweep. This is an extreme extrapolation of a dispersed matrix.
* [Published comparison](Evidence.md#keep-the-original-discrepancy-visible). For a **different, plain 30 g batter** at 200 °C the 600 s gain changes from 8.745 mm in V to 8.152 mm here, against approximately 43 mm read from the published graph. The calculated highest/lowest midrange gain is 7.730 mm. Both comparisons remain poor. See [all three conditions](reference/analogue.csv), including the mismatched hottest oven. These data informed development. No independent physical validation or parameter calibration was performed.
* Every run completed here. Earlier [rejected trajectories and spatial controls](../v/README.md) remain reproducible, including the two quadratic limits. The inherited arm reuses the earlier equations without face mechanics or extra ports. Historical corrections and failed physical comparisons stay in their original context.

## Files and research boundary

* [Summary](reference/summary.csv), [time-step limits and event counts](reference/steps.csv), [benchmarks](reference/bench.csv) and [prospective comparison inputs](reference/predictions.csv). Predictions are prospective simulations. No observations have been supplied or preregistration deposited with an external custodian.
* The generated traces.csv contains 5 s histories. fields.csv holds 20 s sections. The three events files add first occurrences and both peaks. grid.csv holds common samples for refinement. The independent [inventory audit](reference/audit.txt) checks 126,464 regular cells plus ten extra sections. The largest step balance residuals across 150 runs are 3.47 × 10⁻¹⁶ kg and 9.87 × 10⁻⁷ J. The suite also changes 21 numerical inputs and 13 section records to test rejection.
* [Support study](Support.md), [mechanical time split](reference/endpoint.csv), [kitchen audit](reference/kitchen/audit.txt) and [SHA-256 inventory](reference/SHA256SUMS). Frozen coefficients, provisional resistance, unmeasured hot permeability, uncertain initial aeration, pressure area, wall adhesion and the missing global momentum balance limit interpretation. [Measurement protocol and forms](measurement/README.md) distinguish development trials from a held-out challenge.

**Next priority** is axial force transmission and separation of material pieces, alongside measured hot pressure, cavity layout and material strength. These recordings support diagnostic inspection and model criticism. A physically predictive demonstration of formation or collapse remains premature.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental software under the existing [Apache 2.0 licence](../../LICENSE). No assessment of food safety or suitability for consumption.
