# How much work can the trapped gas do?

**The British Kitchen · Phase VIII · Computational research**

A failed connection can open a route for gas before the gap is directly exposed. Allowing that route in one ten-millisecond release **reduced kinetic energy by 37% and increased the failure count from five to nine**. A second result limits that interpretation. At one millisecond the predicted direction of a local pressure force depends on what we assume about condensation. There are no new physical observations.

[Model and energy reference](Model.md) · [Individual failures and step sizes](Refinement.md) · [Evidence and proposed measurements](measurement/README.md) · [Four diagnostic reconstructions](render/README.md) · [Preserved Phase VII](../vii/README.md)

## Repeat the study

From the repository root use a JDK 21 with java and javac on PATH, Python 3.9 or later, and **unused** output paths. The experiment and renderer are offline. The separate Gradle regression suite may need a first dependency download.

~~~sh
python3 -IB kitchen/viii/run.py ../viii-results
python3 -IB kitchen/viii/compare.py ../viii-results
python3 -IB kitchen/viii/inspect.py ../viii-results ../viii.html
python3 -IB kitchen/viii/render/render.py ../viii-results ../viii-stills
(cd engine && ./gradlew :core:test :cli:test)
~~~

Open the local HTML inspector and compare the panels with [controls.csv](reference/controls.csv). The compressed timescale matters. Each removal release starts from the same initial fields in the matched comparison. Later bake ages start again from their own unmodified thermal calculation. A greying or coloured surface in a reconstruction is a diagnostic convention. The renderer reads piece bounds, displacements and slit pressures. All radial sectors repeat around the axis. No released shape advances the next second of baking.

## What changed since VII?

The [parent checkpoint](https://github.com/aljoni/gastronomica/commit/20778f7fdb3a1473f0d018ef170d8ac7d6520215) supplies a deliberately difficult initial condition. Its sealed calculation moved the mean top up by 35.16 mm. Basal lift contributed 30.14 mm (85.7%) and gap widening 5.02 mm. A stronger-bond trial crossed the rim with all twelve connections intact. Floor impulse in the nominal release was 0.099075 N s, gauge work 0.284896 J and final kinetic energy 0.269422 J. The implied heat input to maintain gas temperatures was about 1.928 J. Late failures changed under refinement. Those results and the unsuccessful expansion comparison remain in the history.

The [thermal control](../vi/README.md) heats 40 g in a 64 mm bore under the 210 °C programme, or opens the door for 480–500 s. Removal is at 1,200 s and the final cooling observation at 1,500 s. At a specified age [SealStudy](SealStudy.java) gives the recorded material, intact candidate connections, opening geometry, temperature and species inventories to the independent [Core solver](../../engine/core/src/main/java/org/gastronomica/ThermoAssembly.java). Initial velocities are zero. Every 10 µs in the main case, motion changes the next volume, conductance and load. A failed bond no longer carries shear. A supported bottom can gain upward impulse from the physical floor. There is no height constraint at the 30 mm rim.

This is continuous energy and momentum exchange **within each release**. The split-cell wall supplies finite sensible heat. The thermal history determines initial setting and stiffness, which remain frozen during rapid motion. There is no evolving setting, batter flow, new vapour generation, condensation, wall adhesion or mechanical feedback into the long bake. The annular radii stay fixed during release. [A separate cylinder benchmark](Model.md#an-independent-test-of-changing-radius) exposes the work omitted by that idealisation. The new Core image can resume a release with the same boundary inputs. It cannot rejoin the thermal trajectory.

### The heat requirement

Supplying 1.928 J in 0.010 s requires a mean 192.8 W. The ten nominal slits have 0.014835 m² of combined two-sided wall area at launch. At an assumed uniform conductance coefficient of 100 W/(m² K), this would take a time- and area-mean wall excess of about **130 K** if heat came through those faces alone. Initially each gas and its associated material have equal temperatures. With finite walls and sealed exterior, just 0.13635 J enters the gas. With failed-flank leakage the result is 0.14602 J. Raising that coefficient tenfold in the latter model gives 0.99718 J. This estimate tests the plausibility of the former reservoir under these assumptions. No hot heat-transfer coefficient was measured. The full split cell may overestimate the thermal mass available over milliseconds.

### Where does the upper surface go?

Uninterrupted 1,200 s launch, four annuli × sixteen cells at 4 Hz, ten milliseconds after release. The initial **mean height** is 21.725 mm. The displacement of rigid material away from the base is separate from widening of internal gaps.

| External transport and pressure area | Mean top (mm) | Failed bonds of 12 | Gas heat (J) | Gauge work (J) | Kinetic energy (J) |
|---|---:|---:|---:|---:|---:|
| Sealed exterior | 51.529 | 4 | 0.13635 | 0.20297 | 0.18992 |
| Direct geometric exposure | 51.537 | 5 | 0.13967 | 0.20095 | 0.18962 |
| Exposure or failed flank | 44.777 | 9 | 0.14602 | 0.12804 | 0.11926 |
| All external ports active at finite rate | 27.622 | 4 | 0.14804 | 0.00843 | 0.00633 |
| Exposure or failed flank, quarter pressure area | 34.495 | 10 | 0.13766 | 0.04519 | 0.04073 |

Of the 23.052 mm mean rise in the third row, **20.457 mm came from the base lifting and 2.595 mm from gaps**. Direct exposure alone first allowed gas out at 1.32 ms. Adding the flank route moved first outflow to 0.41 ms. Neither simple overlap nor structural failure guarantees a clear channel. The gate is a hypothesis about cleared interfaces and film obstruction. An open port changes mass and pressure over time. It does not instantaneously cancel all traction. The fraction of pressure area is a separate input held constant within a trial, consistently scaling both force and volume response. The calculation does not identify a seal front or the true area.

### A force direction that depends on phase change

At 1 ms, pocket 6 has no direct exposure. With the failed-flank route active its gauge pressure is −1.908 kPa and its frozen vapour partial pressure exceeds pure-water saturation by a factor of 2.678. With direct exposure alone the same opening remains at +16.054 kPa. The implied full-area force changes from +18.17 N to −2.16 N. **The negative sign is physically unresolved.**

[The isolated equilibrium challenge](phase_probe.py) examines all 680 pocket samples, leaving the displacement calculations intact. For dry-air mass a, water vapour v, volume V and absolute T, screen v Rv T / (V psat(T)) using the [IAPWS saturation correlation](https://iapws.org/public/documents/6dGkr/Supp-sat.pdf). At ratios above one, bisect for a final T′ and vapour mass v′ that satisfy

    v′ = psat(T′) V / (Rv T′)
    Ugas(a,v′,T′) + (v − v′) 4180 (T′ − 273.15) = Ugas(a,v,T)

Here Ugas uses the same ideal-gas internal energies as the [release equations](Model.md). New liquid has specific heat 4,180 J/(kg K), zero reference at 0 °C, and negligible volume. This comparison isolates each pocket at fixed volume and energy, with no heat or mass exchange, no nucleation delay and pure liquid water available as a phase. It neither measures condensation rate nor predicts a replacement trajectory. It ignores solutes, surface activity, droplet curvature and kinetic barriers. Count and mass refer to independent snapshots. Do not sum them over time.

| Time (ms) | Above saturation / 10 | Maximum ratio | Hypothetical liquid across pockets (mg) | Maximum warming (K) |
|---|---:|---:|---:|---:|
| 0 | 0 | 0.986 | 0 | 0 |
| 1 | 3 | 2.678 | 0.3255 | 26.94 |
| 5 | 4 | 2.691 | 0.4017 | 26.90 |
| 10 | 3 | 2.518 | 0.3753 | 25.21 |

In pocket 6 at 1 ms, condensing 0.2022 mg in this isolated limit raises pressure by 5.957 kPa to **+4.05 kPa gauge**. Latent warming outweighs removal of vapour molecules. The direct-exposure comparison would give +19.91 kPa. The [phase table](reference/phase.csv) preserves the other cases. Both limiting assumptions are provisional.

## What can be trusted computationally?

* [Audit](reference/audit.txt) covers 104 benchmark checks, 21 radial tests, 13 legacy and 108 new releases. It independently reconstructs balances and gate criteria from the records. Maximum combined energy discrepancy is 1.10 × 10⁻¹¹ J and momentum discrepancy 9.24 × 10⁻¹³ N s. The fast-vent challenge changes pressure by up to 14.94 kPa within a split update even though the endpoint pressure mismatch is below 1.43 × 10⁻⁷ Pa. Closure does not resolve that timing error.
* [Refinement](Refinement.md) traces the two additional late basal failures in VII. Its five finest runs give the same six failures in order. The new branch gives nine failures throughout, with a common order only on the three finest steps. The changing order at coarse steps, near ties, uncertain strength and two logged [iteration limits](reference/limits.csv) remain material.
* [Door comparisons](reference/pairs.csv) give a lower mean top immediately after the intervention on all seven grids. Both signs occur by 600 s. At removal the uninterrupted result varies from 30.47 to 55.85 mm. These are conditional released elevations. They cannot establish the sign of a real door effect or close the [historical expansion discrepancy](measurement/README.md).
* Preserve [I](../) through [VII](../vii/) as separate experimental baselines. The proposals and new computations have no independent physical validation, no food safety use and no cross-platform qualification.

**Next experiment.** Couple a finite-rate liquid inventory to one moving chamber and a finite wall first. Benchmark against the insulated equilibrium and frozen-species limits, including re-evaporation. Trace pressure, residual load area and port flow independently before attempting to couple continuous heating and fracture across the bake. Paired imaging of the base and roof, hot permeability, pressure and strength measurements are essential for discriminating between the formulations. See the [measurement programme and blank forms](measurement/README.md).

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
