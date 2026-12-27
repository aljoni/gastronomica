# Where the heat goes

**A finite liquid can melt all, some or none of the added ice. The time to do so is much less certain than the heat budget.** Changing only the area assumption increased calculated melting time from 257 to 831 seconds in the reference comparison. Both formulations reached 44.05 °C. We lack the observations needed to choose a rate law in a real vessel.

[Core implementation](../../../engine/core/src/main/java/org/gastronomica/PhaseExchange.java) · [Unit tests](../../../engine/core/src/test/java/org/gastronomica/PhaseExchangeTest.java) · [Protocol](HeatContactStudy.java) · [Auditor](run.py)

## What can cross a boundary?

| Existing model | Reusable capability | Missing physics |
|---|---|---|
| [Bulk thermal law](../../../engine/docs/thermal.md) | Liquid and ice heat capacities, fusion, thawing and consistent ideal equilibrium | An instantaneous blend loses any finite lifetime of an inclusion. The bulk lipid observer changes liquid fraction without charging fusion. |
| [FreezeCurve](../../../engine/core/src/main/java/org/gastronomica/FreezeCurve.java) | Bound water and a measured or assumed freezing onset for a food matrix | A soluble matrix and a piece of pure ice can have different local freezing points. Neither the marker bath nor the contact test resolves that moving interface. |
| [CookingMedium](../../../engine/docs/medium.md) | An independent enthalpy law for a fat-rich charge. Water loss and a spread-film model in its intended pan setting | A pan film does not specify how droplets break up or persist in an aqueous sauce. |
| [Immersion](../../../engine/core/src/main/java/org/gastronomica/Immersion.java) | Finite water, suspended matter, sensible heat, hydrated particles and dissolved tracers | No separate solid water or fat phase. The suspension approximation stops evolving the structure of nonmigrating matter. |
| [Structure](../../../engine/core/src/main/java/org/gastronomica/Structure.java) | Bulk stirring, emulsifier and consistency proxies | No local droplet population, partition coefficients or matched rate data. |

**Supported contact.** Two separately prepared, spatially uniform populations of pure water can exchange energy in an insulated, massless vessel. Liquid receives meltwater at 0 °C. All other boundaries are closed. The interface is sharp at atmospheric pressure. The model admits 0–95 °C liquid and −20–0 °C solid, each 10⁻⁸–100 kg, with 0–10⁵ W/K conductance. These are input guards for numerical experiments. They do not establish a physical range of applicability. The liquid must have enough heat to bring all the ice to 0 °C without itself freezing. Otherwise reject the pair before ownership changes. Partly frozen donors, mixed composition including even trace salt, extension memory, butter and immiscible oil are also excluded.

The pair record stores both initial masses and temperatures, contact conductance and age in seconds. The exact solution of these reduced equations has no hidden integration memory. A caller supplies the starting observations and retains parent provenance. Forming the mathematical pair from observations alone does not debit a live world. The [kitchen](../../../engine/core/src/main/java/org/gastronomica/Kitchen.java) owns the transaction. This capability does not change the existing immersion rules for a bean and tomato preparation.

## Derivation and reproducible inputs

Take Celsius temperature relative to liquid water at 0 °C. The initial liquid has mass M and temperature U. The ice has mass I and temperature V. Use released Core values of liquid capacity c = 4180 J/(kg K), ice capacity d = 2060 J/(kg K), and latent heat L = 333600 J/kg. Total enthalpy in joules is M c U + I (d V − L). Keep the original values to preserve energy continuity between models.

1. **Warming.** Let A = M c, B = I d, C = A B / (A + B). At fixed total conductance G the temperature difference decays exponentially. Heat received is C (U − V) [1 − exp(−G t / C)]. Solve for the instant it reaches −B V. In this approximation all ice warms uniformly before melt begins. With insufficient internal conduction the surface can melt much earlier.
2. **Fusion.** At onset, q = (A U + B V) / L kilograms is the energy-limited melt capacity. After mass x melts, the liquid has mass M + x and temperature L (q − x) / [c (M + x)]. The solid remains at 0 °C and loses mass at rate G times liquid temperature divided by L. Meltwater contributes zero enthalpy on entry but raises the capacity of the receiving population. The mass stays in the system.
3. **Solve for elapsed melt time.** With y = −ln(1 − x/q), the scaled interval G Δt / c = M y + q [y + exp(−y) − 1] is measured in kg. Its derivative M + x is positive. Core uses bracketed bisection and a small-argument expansion to control cancellation. Stop melting at x = I when feasible. For q ≤ I the temperature approaches zero asymptotically. At zero conductance inventories remain unchanged. After complete melting, the solid temperature field is a zero marker with no material behind it. The viewer omits those points.
4. **Conservation.** At each sample, sum liquid and solid masses and reconstruct the two enthalpies separately. The positive warming and fusion columns describe allocations of the same energy withdrawn from the original liquid. Adding those columns to stored energy would count it twice. The contact ledger starts after the independent preheat. The auditor also checks that the initial liquid enthalpy equals the cold liquid enthalpy plus recorded heater input.

In the main control, heat 200 g water initially at 22 °C for 112 s from a 95 °C reservoir, 8 W/K, stirring intensity 0.4, zero evaporation. The input is 40.132 kJ and the resulting liquid temperature is 70.00467 °C. Introduce 40 g separate pure ice at −12 °C, now isolated from the reservoir. Compare zero contact, 0.25, 1 and 4 W/K. Keep the final two comparisons at 1 W/K and change the ice temperature or shift to an energy-limited system. These inputs probe mechanisms. No conductance has been fitted.

| Initial condition | G (W/K) | Melting starts (s) | Complete melt, fixed G (s) | Complete melt, shrinking area (s) |
|---|---:|---:|---:|---:|
| Reference, isolated | 0 | Never | Never | Never |
| Reference, weak contact | 0.25 | 52.58 | 1027.08 | 3322.68 |
| Reference | 1 | 13.15 | 256.77 | 830.67 |
| Reference, strong contact | 4 | 3.29 | 64.19 | 207.67 |
| Colder ice, −20 °C | 1 | 20.99 | 267.87 | 850.19 |
| 100 g liquid at 8 °C, 90 g ice at −8 °C | 1 | During run | Incomplete | Incomplete |

The reference ice absorbs 988.8 J warming and 13344 J melting. At 90 s, 25.370 g of ice remains and 214.630 g is liquid at 58.69 °C. The energy-limited run still has 84.931 g ice after 1200 s, approaching a limiting 84.422 g. No target melt fraction was imposed.

## What changes the answer?

* **Shape and stirring.** [Tanaka, Ishibashi and Nakahara (1981)](https://doi.org/10.3136/nskkk1962.28.5_253) observed variations in local transfer and asymmetrical melting in flowing water. A [review of laboratory experiments, §2.4](https://doi.org/10.3390/jmse10081008) describes the importance of flow regime and density inversion. A freely moving lump can rotate, break apart or develop a stagnant film. A constant G extrapolated through disappearance has no geometrical justification for a shrinking sphere. As a sensitivity test, hold the initial film coefficient fixed and reduce G by [(I − x)/I]^(2/3). The independent auditor integrates both times with Simpson quadrature in the radius fraction, which cancels the endpoint area singularity. It uses 96 and 384 subintervals. The tabulated alternative is a model comparison only. The longest estimate extends past the recorded 1200 s. Only the fixed-G trajectories are in the viewer.
* **Uniform ice assumption.** For N equally sized, fully wetted spheres of radius r with aggregate area S, initial Bi = (G/S) r / (3 k). Use 916.89 kg/m³ and 2.2196 W/(m K) at 0 °C from [ASHRAE Refrigeration, chapter 19, Table 2](https://handbook.ashrae.org/handbooks/R18/SI/R18_Ch19/r18_ch19_si.aspx). At 1 W/K, one 40 g sphere gives Bi = 0.547, too large to justify a uniform interior. Dividing it into 125 equal particles at the same total G gives 0.0219. This changes the inferred film coefficient as well as area. The latter scenario better approximates a fine suspension during warm-up. Neither gives a validated time for a cube.
* **Properties.** Integrating the [Choi and Okos](https://handbook.ashrae.org/handbooks/R18/SI/R18_Ch19/r18_ch19_si.aspx) ice heat capacity 2062.3 + 6.0769 T J/(kg K) from −12 to 0 °C gives 972.40 J for 40 g. Combining this alternative with [Harvey's 333.4 kJ/kg fusion value at 0 °C](https://tsapps.nist.gov/publication/get_pdf.cfm?pub_id=926353#page=1) gives 44.074 °C at equilibrium, compared with 44.050 °C in Core. These are property cross-checks. No matched vessel data were used for validation.

## Fat-rich material behind a conducting partition

A separate, heat-only diagnostic uses a sealed charge containing 15 g of the catalogue butter at 4 °C, including 12.165 g fat, and either 20 or 200 g water at 25 or 70 °C. The partition has zero heat capacity and admits no material. The endpoint is an ideal adiabatic equilibrium without any implied rate. The calculation preserves initial charge water and dry mass and reuses the existing CookingMedium enthalpy inversion. It finds a single heat transfer that makes the two temperatures equal. This operation returns a diagnostic and leaves both owners untouched.

Use the same bulk sensible capacities and the legacy liquid-fat fraction φ = clamp[(T + 16)/52, 0, 1]. Only the additional melted fraction incurs phase heat F Lf [φ(end) − φ(start)], where F is the fat mass. [Tomaszewska-Gras (2013), Table 1](https://doi.org/10.1007/s10973-013-3087-2) reports 68.32 and 77.44 J/g of milk fat at two different scan rates. They supply sensitivity points around the inherited 75 kJ/kg fat. The zero-latent control quantifies the consequence of omitting the term. The thermal scans were development evidence for the inherited model. The [historical comparisons](../../../labs/macos/docs/MediumStudy.md) show errors with both signs for independent products. The single linear fraction omits multiple melting peaks and storage effects.

* With 200 g water at 70 °C, the limit drops from 67.277 °C without phase heat to 66.633 °C with the inherited law. Fusion receives 561.46 J. All fat becomes liquid in this model.
* With 20 g water at 25 °C the same comparison is 18.682 °C against 16.804 °C. About 4.491 g of fat remains solid. The other scan-rate values give 16.95 and 16.75 °C.

**Do not admit butter to the immersed suspension on this basis.** Melting, leaving a parent matrix, forming droplets and remaining dispersed are different processes. [Protein functionality review, §2.5](https://pmc.ncbi.nlm.nih.gov/articles/PMC8621404/) describes the dependence of interfacial coverage on process conditions. Before modelling mixing, measure released water, separated fat, droplet-size distribution and viscosity against temperature, shear history, pH and salt concentration. Couple new interfacial area, binding and coalescence to explicit owners and heat references. A measured free-oil layer and a dispersed fraction must sum with retained charge fat. Cooling, crystallisation hysteresis and separation remain open.

## Verification and recorded files

Run the Phase II runner or invoke the following from the source root. Use JDK 21, Python 3.9+ and a new output path. The third argument follows the common runner interface. The phase tests need no Phase I recordings.

~~~sh
tmp=$(mktemp -d)
find engine/core/src/main/java -name '*.java' > "$tmp/sources"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$tmp/classes" @"$tmp/sources" kitchen/ii/phase/HeatContactStudy.java
python3 -B kitchen/ii/phase/run.py "$tmp/phase" "$tmp/classes:engine/core/src/main/resources" unused
~~~

Read Phase.html offline. inputs.csv, contact.csv and partition.csv contain the six input pairs, 7206 samples and 16 partition controls. timing.csv and convergence.csv contain the independent timing and explicit heat-step checks. checks.txt records maximum errors. A separate analytical piecewise-capacity calculation reproduced the partition temperatures within 1.5 × 10⁻¹⁴ K. The largest reconstructed ice-pair energy error was 2.05 × 10⁻¹¹ J or less. Independent forward stepping at 90 s reduced absolute heat error from 20.05 J at a 2 s step to 0.307 J at 0.03125 s. Sampling Core every 0.25 then 0.75 s or directly at each integer second reproduced the same readings. The thermal experiment does not assess food safety, flavour or suitability for consumption.
