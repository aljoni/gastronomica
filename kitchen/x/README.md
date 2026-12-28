# Where does the latent heat go?

**The British Kitchen · Phase X · One moving chamber with a finite wet surface**

Changing the destination of the heat released by condensation **reverses the calculated load** in the same isolated initial state. After 1 ms the [Phase IX](../ix/README.md) common-temperature calculation gives +4.026 kPa gauge. A separate interface with 0.05 J/K capacity and no conductive return to the gas gives −6.948 kPa. Both conserve energy. Neither establishes the actual pressure in a baking preparation.

[Equations and limitations](Model.md) · [Controlled trials](reference/summary.csv) · [Thermal limits](reference/bridge.csv) · [Independent audit](audit.py) · [Measurement programme](measurement/README.md) · [Parent commit](https://github.com/aljoni/gastronomica/commit/f4121dff31c91363b3aa2d8f9c5ac7c4e4291b1f)

## Reproduce

Use JDK 21 with java and javac on PATH and Python 3.9 or newer. From the project root, choose fresh destinations. Numerical generation and comparison run offline. Gradle may need dependency access on first use.

~~~sh
python3 -IB kitchen/x/run.py ../x-results
python3 -IB kitchen/x/compare.py ../x-results
python3 -IB kitchen/x/inspect.py ../x-results ../x.html
(cd engine && ./gradlew :core:test --tests org.gastronomica.FilmChamberTest)
~~~

Open the generated HTML locally. [FilmChamber](../../engine/core/src/main/java/org/gastronomica/FilmChamber.java) is the reusable Core component. Here *film* refers to condensed liquid. [FilmStudy](FilmStudy.java) selects assumptions and runs the trials. [FilmBench](FilmBench.java) also reruns three historical controls and restores seven active experiments in a separate JVM. The complete trace and restart files are regenerated and checked against [recorded hashes](reference/SHA256SUMS). The smaller tables are included directly.

## Two starting points, two clocks

The two [preserved launch states](../ix/ChamberStudy.java) are compartment 6 of the four-annulus, 16-cell, 4 Hz, 210 °C parent experiment, taken at different stages. Reproduce the [earlier thermal projection](../ix/README.md#reproduce) separately to verify their origin.

* **Release.** At oven removal after 1,200 s, isolate the pocket from the surrounding assembly. It starts from rest with 0.14412 mg air, 14.11177 mg vapour, gas and backing both at 110.719 °C, initial gauge +44.286 kPa, and 7.37860 mm gap. Two guided rigid faces move under gravity, pressure, tie forces, contact and any stated fixture reactions. The default is a unilateral floor. No upper stop is present.
* **Snapshot.** The parent assembly instead advances 1 ms before sampling. Clamp the sampled volume, zero the velocities and start a new experiment. This gas starts at 73.777 °C and −1.908 kPa gauge with 0.24351 mg air, 12.13322 mg vapour and 19.7840 cm³ volume. The backing starts at 110.717 °C. The probe times below are measured **from this reset**.

Both start without liquid. Motions last 10 ms with 5 µs nominal steps. The heat cycle runs separately with clamped faces. Neither experiment feeds geometry or moisture back to an oven step. No later-time expansion or door-opening prediction follows. The [earlier door sign changes](../ix/README.md#sampling-the-thermal-field) and [historical experimental mismatch](../viii/measurement/README.md) remain unresolved.

## An isolated sign test

Each row uses the clamped snapshot. All conductive paths to the backing are disabled. In the last four rows the gas also has no conductive path to the interface. Enthalpy still travels with exchanged mass. The [thermal comparison](reference/bridge.csv) covers a grid of 32 interface capacities and conductances, including the nominal isolated point.

| Trial | Gas at 1 ms (°C) | Interface (°C) | Liquid (mg) | Gauge (kPa) |
|---|---:|---:|---:|---:|
| IX frozen | 73.78 | shared | 0 | −1.908 |
| IX common temperature, finite rate | 100.61 | shared | 0.20136 | +4.026 |
| IX isolated equilibrium | 100.72 | shared | 0.20222 | +4.049 |
| X, 10⁻⁸ J/K surface and 100,000 W/K gas coupling | 100.61 | 100.61 | 0.20136 | +4.026 |
| X, 0.05 J/K surface initially 73.777 °C | 68.54 | 93.79 | 0.44392 | −6.948 |
| X, 0.05 J/K surface initially 60 °C | 66.50 | 89.83 | 0.66122 | −9.231 |
| X, 0.05 J/K surface initially 110.717 °C | 73.78 | 110.72 | 0 | −1.908 |
| X, 10⁻⁸ J/K surface initially 73.777 °C | 73.78 | 99.10 | 0.00000011 | −1.908 |

The nominal isolated interface receives 1.0191 J of latent heat in 1 ms. The corresponding total phase enthalpy delivered to that control volume is 1.1749 J. The gas cools as it loses mass and enthalpy. The interface warms. With no sensible return the pressure force on the lid reaches −7.862 N under the assumed full area. A tiny surface with no return path quickly warms towards the dew point and further transfer almost stops. A tiny surface with very strong return approaches the IX common-temperature result within 0.13 Pa. These are explicitly artificial limiting tests. At 0.05 J/K even 100,000 W/K of gas coupling leaves the gauge negative, −1.521 kPa. A thermal path and the capacity it connects both matter.

An independent Python solution eliminates each temperature from its respective energy equation and bisects the mass condensed during each nominal isolated step. It agrees with the Java 1 ms result within 10⁻⁵ Pa and 10⁻⁸ K. This checks a specified model, including its enthalpy convention. It does not determine how latent heat actually partitions between fog, walls, dough and gas.

## Why is the nominal moving release dry?

For the nominal release, set the initial interface temperature equal to the solid and gas. The vapour partial pressure never exceeds 98.52% of saturation evaluated at the interface. Without liquid to evaporate, the phase term remains identically zero. Yet the same vapour reaches **2.915 times saturation at the gas temperature**. The surface-only closure and the frozen control produce identical motion. The model has no competing droplet nucleation pathway. The absence of predicted wall condensate cannot establish that water would stay gaseous.

The lower face moves up 31.391 mm of the 38.934 mm upper displacement, or 80.6%. The remaining 7.543 mm is greater clearance. Prescribed rigid face thickness makes the contribution from condensed-solid thickness change exactly zero. In this trial the floor provides 0.03273 N s, gauge work is 66.77 mJ, final kinetic energy 63.23 mJ and numerical damping 0.447 mJ. The fictitious chamber is free to move above any reference rim. Nothing in this result establishes a material rise of 38.934 mm.

To exercise the exchange mechanism, repeat with **only the initial surface 20 K colder**. This removes 1 J initially. A paired control adds that 1 J to the backing by raising its temperature 0.452 K. The original cold arm condenses 0.28440 mg and re-evaporates it all. The energy-matched cold arm condenses 0.28368 mg, also fully evaporated. Their base displacements differ by 0.004 mm. A one-factor change in surface capacity can even reverse gauge pressure at 1 ms.

| Trial | Gauge at 1 ms (kPa) | Base change (mm) | Gap change (mm) | Gross condensation (mg) |
|---|---:|---:|---:|---:|
| Hot surface, nominal | +0.512 | 31.391 | 7.543 | 0 |
| Cold surface, nominal | +0.570 | 28.451 | 8.112 | 0.2844 |
| Cold, turn off mass exchange | +0.493 | 31.427 | 7.466 | 0 |
| Cold, 0.005 J/K surface | +0.760 | 31.152 | 7.542 | 0.0389 |
| Cold, 0.5 J/K surface | −0.740 | 30.007 | 4.473 | 0.8965 |
| Cold, one eighth active patch | +0.339 | 30.923 | 7.463 | 0.0760 |
| Cold, slow condensation only | +0.339 | 30.793 | 7.598 | 0.0760 |
| Cold, slow evaporation only | +0.339 | 29.085 | 7.397 | 0.2844 |
| Cold, sealed | +12.818 | 38.993 | 4.538 | 0.2963 |
| Cold, 120 mm potential slit | −0.160 | 4.027 | 27.426 | 0.2749 |
| Cold, one quarter loaded area | +36.369 | 0.101 | 19.088 | 0.3507 |
| Cold, fixed base | +0.570 | 0 | 33.685 | 0.2844 |

Displacements and gross condensation are at 10 ms. In the thick-surface arm 0.7380 mg remains liquid. In the held arm a fixture provides 0.02639 N s net upward impulse. It can also pull down. Neither its reaction nor the free floor reaction is a measurement of adhesion. Starting the nominal hot trial 1 mm clear of the floor instead of in immediate contact changes displacement to 15.272 mm basal plus 4.848 mm gap. The early force history matters.

### Which assumptions can pressure distinguish?

The nominal active area equals two projected annular faces, 22.633 cm². This is a **hypothetical exchange area**. No wetted fraction is calculated. Scaling that area to one eighth produces exactly the same numerical trajectory as scaling both transfer speeds to one eighth, including in the cold-surface moving arm and the heating cycle. Their area metadata differs. Separate calibration of area and speed is mathematically impossible under this law from pressure or inventories alone. Reducing only one directional speed instead changes later motion. Similar rounded 1 ms pressures in the table conceal different liquid histories.

The thermal cycle starts at the clamped snapshot, cools the backing at −350 W for 0.5 s then heats it at +350 W for 0.7 s. The step is 100 µs and net input is +70 J. The largest recorded liquid inventory is 10.752 mg at 522 ms. The total condensed and evaporated amounts are each 11.166 mg. With 80% of the backing capacity, gross condensation rises to 11.907 mg. These powers stress the energy ledger. They do not represent a measured heating programme.

## Refinement and failure sensitivity

The [benchmarks](reference/bench.csv) halve the timestep six times. With three equal capacities of 0.02 J/K and two equal conductances of 1 W/K, a temperature perturbation (10, −20, 10) K about 350 K decays as exp(−150 t). Maximum temperature error at 10 ms decreases from 0.1974 to 0.00314 K. In a dry, insulated piston test, error against p = p₀(V₀/V)^γ at the computed volume falls from 36.98 to 0.579 Pa. That relation tests the pressure-volume trajectory rather than the timing of a moving load.

| Step (µs) | Hot base (mm) | Hot gap gain (mm) | Hot gauge at 1 ms (Pa) | Cold condensation (mg) |
|---:|---:|---:|---:|---:|
| 40 | 29.5862 | 7.9626 | 708.68 | 0.276127 |
| 5 | 31.3906 | 7.5429 | 512.21 | 0.284401 |
| 0.625 | 31.6462 | 7.4825 | 497.89 | 0.285487 |
| 0.15625 | 31.6720 | 7.4748 | 494.79 | 0.285611 |
| 0.078125 | 31.6766 | 7.4736 | 494.33 | 0.285629 |

The [failure events](reference/failures.csv) are much more delicate. After inspecting an unbroken 30 kPa arm, bracket its first tie's peak elastic stress using hypothetical tensile limits of 8.45–8.75 kPa. At 8.65 kPa the first tie survives at 0.625 µs but fails at 0.3125 µs. At **8.70 kPa** it survives even at 39.06 ns. The unbroken control's peak demand there is 8,698.41 Pa. At 19.53 ns it reaches 8,701.43 Pa and the threshold arm fails at 9.41418 ms. Further halvings give 9.41027 then 9.40872 ms. At 4.88 ns the final gauge differs by over 6 kPa between this trial and its unbroken control. The tie sections and strengths are unmeasured. Such a narrow numerical distinction has no demonstrated physical resolving power. Bond ordering in a connected assembly remains open. This single compartment has no spatial mesh to refine.

## Reading the records

* [Summary](reference/summary.csv) lists every timestep trial and its one-factor settings. Temperatures are °C, times ending in _ms are milliseconds except speeds and rate coefficients in m/s. Failure time −1 means no crossing during that trial. The per-step pressure, ratio and temperature extrema may fall between recorded trace samples.
* The generated trace samples 201 endpoints per detailed case. Reaction, port flow, thrust and tie load refer to the endpoint step. At time zero the pressure thrust is computed directly and the other force and flow meters have not advanced. Port rate is upstream m³/s, positive outward. The fluid energy column covers only gas. Interface energy covers the dry surface capacity. Liquid energy is separate. Heat, phase, latent, work, impulses and losses are cumulative. Internal impulse acts upwards on the upper mass and downwards on the lower. A failure row includes the breaking tie in that step’s force and records its removal in the new damage mask. The first possible increase in slit conductance follows one interval later. The pressure residual column split_Pa measures endpoint solver error.
* [Assumptions](Model.md) and [study definitions](FilmStudy.java) give the remaining fixed inputs. The nominal projected pressure area is 11.316 cm², the initial heat capacity split is 0.05 J/K at the interface and 2.21346 J/K in the backing, gas conductance 0.2263 W/K and backing conductance 11.316 W/K. Gas conductance rises tenfold for the cycle. Each directional phase speed defaults to 1 m/s. The two hypothetical ties use 15 kPa modulus, 3% and 5% sections, 10 and 15 mm lengths and 1 kPa strength. The total slit width is 20 mm, with no parallel porous conductance in the nominal arm. Additional porous probes use 10⁻¹⁵ and 10⁻¹² m² as in [Phase IX](../ix/Model.md#leakage).
* The [audit](reference/audit.txt) covers 152 trajectories, 10,050 sampled frames and 132 tie failures. Maximum absolute accumulated discrepancies across integration endpoints are below 1.52 × 10⁻¹⁰ J overall, 1.57 × 10⁻¹⁰ J for individual thermal nodes, 3.02 × 10⁻¹⁹ kg water, 3.15 × 10⁻²⁰ kg air and 5.26 × 10⁻¹³ N s for the solid impulses. [Earlier solver-limit cases](history/iteration.csv), their [resolution](Model.md#computation-and-limits) and an [out-of-domain trial](reference/rejection.txt) remain available.

## Decision

**Keep one chamber.** The sign of the force depends on unresolved thermal partition, exchange area and venting. Neither a hot dry surface with large supersaturation nor a uniformly mixed instantaneous return of latent heat has independent support here. Resolve the competing surface and suspended-droplet pathways, measure effective heat capacity and independently constrain area and gas flow before introducing another interacting volume. Preserve predicted pressure, mass and motion histories for comparison before fitting. The [measurement programme](measurement/README.md) separates candidate calibration observations from held-out tests. No physical validation, continuous food formation, food safety inference or platform release qualification follows from this study.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
