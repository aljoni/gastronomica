# Can heat cross the gap?

Thermal contact research using the [contraction study](../contraction/README.md). [Model and evidence](Model.md) · [Measurement plan](Measurement.md) · [Core](../../engine/core/src/main/java/org/gastronomica/ThermalJoint.java) · [Tests](../../engine/core/src/test/java/org/gastronomica/ThermalJointTest.java)

**A large change in flat area can have little effect on conductive heat transfer.** At three hours the most flexible and stiffest strip calculations differ by 50.32 percentage points in flat area. The idealised air path gives a difference of just 1.21 W/(m² K) in effective conductance per unit footprint. Treating every opening as insulating gives a difference of 125.80 W/(m² K). Independent measurements must establish which paths actually exist.

## Read the evidence

Open the generated Inspector.html locally. In the first comparison, select the 200 kPa section and compare 120 s with 10,800 s. The underside profiles use a magnified vertical scale. The timeline shows snapshots made on a common drying trajectory. The tables at selected instants show conditional changes to the interface and independent one-second continuations. The resolution and rapid-heating comparisons retain failed geometric screens. Each line segment connects samples for inspection only.

The table uses a 53 °C prescribed plate, thin white and the same free contraction history at 10,800 s. The first three columns are mechanical results. The last five are conditional coefficients H in W/(m² K). The [interface choices](Model.md) change path properties without changing the history.

|Reference stiffness|Flat fraction|Peak / mean lift, µm|Binary|Air|Rough|Wet|Direct|
|---:|---:|---:|---:|---:|---:|---:|---:|
|2 kPa|94.41%|0.0193 / 0.00051|236.02|250.00|213.48|248.13|284.29|
|20 kPa|82.32%|0.1925 / 0.01614|205.80|249.96|212.97|248.10|274.71|
|200 kPa|44.09%|1.9253 / 0.51033|110.22|248.79|210.60|247.97|243.67|

The common mass is 1.18912 g, the footprint 18.5804 cm² and depth 1.28514 mm. This moving slab lost 99.426% of initial water. The earlier Lab trajectory remains a separate control. Air conductance over the whole footprint ranges from 0.46226 to 0.46451 W/K. With the held footprint the area is still 45 cm², giving 1.125 W/K and a depth of 0.53047 mm, but the 0.4425 elastic mismatch is outside the small-strain screen. Substituting uniform relative stiffness on the free endpoint instead gives 94.71% flat and a peak gap of 0.0172 µm. Such clearances could lie below the actual surface roughness.

### Earlier separations change the question

* At 120 s the stiff strip reaches a 614 µm peak and 16.18% of its projected area exceeds 50 µm clearance. Its air coefficient falls to 220.70. The hypothetical wet and stronger direct-contact alternatives give **244.076 and 244.061** respectively. The first requires 281.6 µL of liquid in the joint, the second none. Even the one-second thermal probes agree closely at eight substeps, with 6.36782 and 6.36747 J delivered through the base and a 0.000051 K difference in the lowest cell. This near tie is conditional on this instant. The model has no observed evidence of a liquid bridge.
* An exact ambiguity persists for all air-filled gaps. The same series resistance can be assigned to an unresolved clearance or a different zero-depth coefficient. At 120 s in the stiff case, replacing air with a second medium of different conductivity would split these otherwise indistinguishable predictions into 245.93 and 299.19 W/(m² K), **if** geometry and other path properties stayed fixed. Wetting could itself change them.
* At 6,360 s the 20 kPa strip gives H = 218.20 with distributed gaps, 193.62 with the mean gap and 145.73 with binary contact. A histogram or mapped gap field is more informative than a fraction and a mean.
* At three hours the 200 kPa one-second probes deliver 0.36540 J through the base for the binary assumption, 0.64773 J for the air path and 0.64965 J under the inherited constant boundary at eight substeps. These are short perturbations at identical starting states. None is a new three-hour drying trajectory.

### Numerical limits

* The analytical 1 mm wedge gives H = 61.41991. Midpoint integration with 1,024 intervals gives 61.41982. Substituting the mean gap gives 43.04636.
* On the 48 selected snapshots, increasing suspended-arm subdivisions from 512 to 2,048 changes air H by at most 0.01133 W/(m² K), or 0.00000366 within the provisional geometric screen. Discontinuous threshold areas can converge more slowly. The 65-point plots never drive the integrals.
* At 6,360 s, 20, 40 and 80 transport cells at the nominal 1 s step give air H of 221.75, 218.20 and 216.58. Across sampled times, changing the 40-cell step from 1 to 0.5 s moves H by up to 0.072. Changing both depth resolution and step moves it by up to 3.63 relative to nominal. The thermal field and evolving geometry matter more here than the remaining quadrature error.
* Worst one-second base-heat changes against eight substeps are 1.537 J for one step and 0.2474 J for four. Both maxima occur at the initial cold start under the direct path. The largest reconstructed balance residuals are 1.02 × 10⁻¹¹ J and 5.76 × 10⁻¹⁸ kg. These small residuals do **not** establish timestep convergence.
* Of 1,032 snapshots, 621 exceed the inherited geometric thresholds. The 184 °C layered specimen retains its implausible thickening from 15 to 22.849 mm. The endpoint has a 16.50 mm gap, 0.878 maximum slope and 0.297 thickness-to-length ratio. All 61 snapshots of this specimen fail the screen. Its values illustrate breakdown of the slender strip and steady conduction assumptions. No alternative path justifies the inherited arch.

**Scope.** This research remains isolated from Studio. Before a coupled trajectory, measure the joint, establish whether a wet preparation can sustain the calculated bending moment, and test local heat transfer with lateral temperature variation. The present results verify calculations under assumed path laws only. They provide no physical validation or food safety assessment.

## Reproduce

From the repository root with JDK 21, Python 3.9+ and writable temporary storage, choose unused destinations. The generation, numerical audit and viewer need no network or third-party Python modules.

~~~sh
python3 -IB kitchen/contact/run.py ../contact-results
python3 -IB kitchen/contact/compare.py ../contact-results
python3 -IB kitchen/contact/inspect.py ../contact-results ../Inspector.html
(cd engine && ./gradlew --offline --no-daemon --max-workers=2 :core:test --tests org.gastronomica.ThermalJointTest)
~~~

The last command needs the project's existing Gradle cache. The wrappers refuse to overwrite the result directory or inspector. The inspector checks the digests before embedding data. The compact [reference](reference/) contains SHA-256 digests for nine generated files plus the endpoint, refinement, wedge and audit records. The original [mechanical study](../contraction/README.md) and [drying study](../drying/README.md) are independently rerunnable.

|File|Evidence|
|---|---|
|trace.csv, summary.csv|1,032 samples and 12 endpoints with separate transport and mechanical diagnostics. The audit compares all common endpoint fields to the parent.|
|profile.csv|37,505 samples in 577 nominal half-sections, reconstructed independently with the strip polynomials.|
|paths.csv|624 path decompositions over 48 states, including medium volumes and conductance contributions.|
|grid.csv, wedge.csv|240 spatial quadratures and nine analytical ramp checks.|
|pulse.csv|288 fresh one-second continuations from 12 geometrically screened states.|
|refinement.csv|Worst differences by field and case, with an additional column restricted to pairs passing both screens.|
|audit.txt|Counts and residual extrema after independent Python checks. The audit checks the arithmetic and geometry, without reconstructing the entire parent heat solver.|
