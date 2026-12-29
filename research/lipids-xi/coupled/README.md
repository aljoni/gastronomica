# Four heated wells feeding a three-dimensional receiver

**Averaging the heater can hide where material goes.** Four reservoirs have the same combined charge and heater conductance as the [single donor](../volume/Press.java). Each generates and retains its own liquid. Neighbouring wells may conduct heat. Each well feeds only the pores below its own patch and senses their backpressure. This is a synthetic apparatus with a 2 × 2 donor and a 3D receiver. It supplies a controlled test of the coupling, with neither a food prediction nor a moving solid boundary.

## The numerical experiment

Run the 32 s protocol at 16³ receiver cells, 32 coupling steps per second, 90 Pa supply, access rate 0.22 per second. Equalise the conductance across the wells, then vary it in the ratio 1:3:5:7 while preserving the sum. Turn up heat exchange between neighbours. **Metered** means a fresh apparatus with the same external donor heat at every step as its paired run. It splits that heat equally. The backpressure and receiver in this comparison evolve independently.

| Heater distribution | Bridge β | Donor heat, J | Entered pores, mg | Metered, mg | Difference, mg | A in low y, mg |
|---|---:|---:|---:|---:|---:|---:|
| Equal | 0 | 11.9194 | 161.067 | 161.067 | 0 | ≈0 |
| Varied | 0 | 10.5236 | 143.324 | 142.347 | +0.977 | 13.148 |
| Varied | 0.1 | 10.6932 | 144.828 | 144.233 | +0.595 | 11.639 |
| Varied | 1 | 11.4006 | 152.699 | 152.917 | −0.218 | 5.584 |

* Equal conductance overpredicts total delivery relative to the unbridged varied experiment by 12.38%. The more strongly heated wells warm sooner and lose driving temperature difference. Withdrawing hot liquid also changes their sensible capacity. A fixed total conductance cannot enforce fixed heat input.
* Even when matching total heat, both the size and **sign** of the discrepancy depend on the boundary conditions. Without thermal bridges, changing the supply to 9, 45 or 120 Pa gives differences of −0.905, −0.433 and +1.469 mg. These are numerical sensitivities. They do not identify real values of pressure or accessibility.
* A labels the two high-y wells. In the varied, unbridged case the terminal receiver holds 93.416 mg from A, of which 13.148 mg is now on the low-y side. Only 0.069 mg from B lies on the high-y side. Its metered control holds 71.174 mg from A with negligible crossing. Exact symmetry implies zero driving pressure across the symmetry plane of the control. Reported zeros may include roundoff. These are fractional origin inventories at the endpoint. They measure neither cumulative transport through the plane nor molecular trajectories.
* With no bridge, the varied wells end at 34.102, 38.903, 40.894 and 41.625 °C. Crystalline mass is 96.442 mg, retained liquid 20.234 mg, transferred liquid 143.324 mg. With β = 1, 2.862 J passes between neighbours as the sum of absolute edge transfers and the endpoint temperatures span 38.674–40.436 °C. No heat is created by that exchange.

## Starting conditions and operators

[FourWells.java](FourWells.java) uses the original [Press](../volume/Press.java) spectrum and constants, [Column](../volume/Column.java) fluid and scaffold and the Core `MeltSpectrum` and `PoreVolume` operators. The sensitivity pattern, conductances, pressure, accessibility, scaffold and transition law are prescribed research inputs. Earlier liquid property anchors set scales only. There is no independent identification for this combined material. The [mechanical measurements](../contact/Evidence.md) supply no calibration.

1. A rigid 8 × 8 mm inlet is centred on the top face of a cube 32 mm wide. Four clamped wells span 4 × 4 mm each. Index j = 0, 1, 2, 3 advances in x first, then y. The wells are finite, with no inter-well mass transfer. Each starts at 30 °C with 65 mg crystalline, a nominal 70.930 µL or 4.433 mm equivalent fill at 916.4 kg/m³. No head inside a well or changing height is resolved. Every well is referenced to its outlet centres, z = 32 mm − d/2 at cubic pitch d. This datum moves with grid refinement. The source and destination of each transfer share the same height.
2. Set K = 0.065/4 W/K, contrast c in [−1,1], contact Kⱼ = K [1 + c (2j−3)/3]. The nominal plate is 42 °C. Four undirected edges connect face neighbours with conductance βK apiece. The net heat increment is Δt times Kⱼ(42−Tⱼ) + βK Σ(Tᵢ−Tⱼ), evaluated at old temperatures. Edge exchanges cancel in the total. In each metered control the contact and bridges are replaced by equal doses of the recorded aggregate **external** heat. The source receives no imposed temperature change. These controls condition on another run's input history. They are neither independent observations nor predictions of how a uniform plate would heat.
3. A single channel converts m₀ × 0.85 × (T−30)/12 of the initial mass over the 30–42 °C interval. Here m₀ is the original mass of one well. Cumulative withdrawals subtract only from generated liquid. Donor enthalpy is remaining mass × 2,179 J/(kg K) × (T−30) plus retained liquid × 40 kJ/kg. That same latent offset follows the liquid permanently. There is no second fusion event, cooling of the donor, recrystallisation, evaporation, oil sorting or contact mechanics. The minimum thermal slope after depletion is bounded by m₀[0.15 × 2,179 + 0.85 × 40,000/12] = 0.20541 J/K. Reject Δt K (1 + |c| + 2β) above this bound, any negative donor heat or a step outside the spectrum.
4. Each well has M = (n/8)² parallel check valves into its own top cells. Cell occupancy sᵢ has storage pressure 120 sᵢ Pa. Pressure P is imposed independently of the thermal response. Apply the same one-way rule to every line. After the heat step, transfer to cell i is m_liquid × λ Δt × max(0, P−120 sᵢ)/(120 M), with pressures in Pa. λ in [0,1] per second is hypothetical accessibility, P in [0,120] Pa. The positive part describes check-valve closure. No mass or pressure repair follows. `MeltSpectrum.draw` withdraws the summed fraction. `PoreVolume.admit` receives that draw in proportion to the pressure drops. Reject if a positive increment is unrepresentable, exceeds available pore space, or would take the port above supply pressure. The receiver advances separately to the exact coupling time, subject to its own stability controls.
5. The receiver begins dry at 32 °C. Gravity is −9.80665 m/s² along z. Porosity 0.6, permeability 2 × 10⁻⁹ m², storage slope 120 Pa per occupancy, bulk heat capacity 8 × 10⁵ J/(m³ K), conductivity 0.16 W/(m K), base contact 120 W/(m² K) weighted by occupancy, bath 48 °C. The liquid uses the same density and specific heat as above. Its log viscosity interpolates linearly in reciprocal kelvin between 0.041671 Pa s at 30 °C and 0.021416 Pa s at 50 °C. The carrier is a single compatible liquid. Heat of incoming material enters at its own donor temperature. No conductive return from the receiver or separate line inventory.
6. Include the gravitational energy of untransferred material. The combined ledger sums donor enthalpy, donor gravitational energy, receiver sensible energy, receiver gravity and pressure storage and the constant latent offset of transferred liquid. The change equals total external well heat plus receiver base heat plus pump work P × transferred volume. Pressure insertion loss and internal hydraulic dissipation already warm the receiver. Neither enters as another external heat input. Each well is also checked against its own net heat and outgoing enthalpy. `resisted_kg` is an integrated rate deficit evaluated at the **actual old port state** by substituting min(P,120 sᵢ) for the pressure difference in the rate formula. This diagnostic can count the same retained material repeatedly and never participates in a mass ledger.

## Numerical limits

See [31 paired calculations](reference.csv) and [verification source](FourWellsCheck.java). Compact CSV values are endpoint quantities unless prefixed `max_`. `back_Pa` is the maximum port pressure sampled immediately before admissions. Errors take the largest absolute value across both arms at whole seconds. Step count is for the original receiver. The full output also reports both arms separately each second.

| Receiver n³ at 32 steps/s | Varied unbridged delivery, mg | Below half height, mg | A in low y, mg | Matched difference, mg | Matched difference at β = 1, mg |
|---|---:|---:|---:|---:|---:|
| 8³ | 143.555 | 57.595 | 11.467 | +0.990 | −0.216 |
| 16³ | 143.324 | 52.791 | 13.148 | +0.977 | −0.218 |
| 24³ | 143.163 | 50.822 | 13.384 | +0.955 | −0.222 |
| 32³ | 143.063 | 49.749 | 13.478 | +0.942 | −0.223 |

The total changes by under 0.5 mg across this series while the amount below half height changes by almost 8 mg. The comparison includes changes in receiver substeps, admission elevation and number of ports. The donor stays four wells. Do not infer continuum convergence of local attribution. At fixed 16³ and 32, 64, 128 coupling steps/s, unbridged totals are 143.324, 143.191, 143.125 mg. The corresponding matched differences are +0.977, +0.966, +0.960 mg. The β = 1 differences stay near −0.218 mg. Bias signs are stable within these separate series.

**Rejected case.** At 24³, 9 Pa and λ = 1 per second, the coarse 1 s scheme exceeds the inlet bound after the 2 s record. The check refuses the next increment. With 4 and 32 steps/s the cases complete but differ substantially, delivering 57.498 and 53.686 mg. Stability alone gives no accuracy guarantee.

Tests include the single-donor reduction at 8³, a 180° rotation exchanging origin labels, zero pressure, zero access, a completely unheated well, a first pulse before backpressure develops, excessive steps, and invalid plans. With valves closed and β = 0, the exact well solution is 42 − 12 exp(−Kⱼ t/C), where C = m₀ [2,179 + 0.85 × 40,000/12] J/K. Explicit stepping replaces the exponential by (1−Kⱼ Δt/C) raised to the step count. The largest sampled temperature errors against continuous time at 1, 8 and 64 steps/s were 0.200010, 0.024176 and 0.003010 K. Across the 31 paired runs the observed maxima stayed below 5.5 × 10⁻²⁰ kg for combined mass and either label, 3.4 × 10⁻¹³ J for combined energy and 6.9 × 10⁻¹⁴ J for a well. These are arithmetic checks. They establish no physical uncertainty or culinary validity.

## Reproduction

From this directory with JDK 21 or newer. Use a new directory for the classes and logs. The first check covers the targeted regressions and refusals. The last repeats these and the complete comparison. No downloads required.

```sh
out=$(mktemp -d)
javac --release 21 -d "$out" -sourcepath ../../../engine/core/src/main/java \
  ../volume/Column.java ../volume/Press.java FourWells.java FourWellsCheck.java
java -Xmx384m -Djava.awt.headless=true -cp "$out" org.gastronomica.research.FourWellsCheck
java -Xmx384m -Djava.awt.headless=true -cp "$out" org.gastronomica.research.FourWells 16 32 .75 0 90 .22 > "$out/trace.csv"
java -Xmx384m -Djava.awt.headless=true -cp "$out" org.gastronomica.research.FourWellsCheck --study > "$out/paired.csv"
java -Xmx384m -Djava.awt.headless=true -cp "$out" org.gastronomica.research.FourWellsCheck --check reference.csv
```

Arguments to FourWells are mesh n, coupling steps/s, contact contrast c, bridge ratio β, pressure in Pa and access in s⁻¹. The mesh must be a positive multiple of eight. Both arms stream records, each with an initial and final state. Only accept a zero exit code and two 32 s records. A refusal may leave a prefix. Estimate at least 320 n³ bytes of heap before a paired calculation, with additional JVM overhead. One Apple Silicon headless run with Temurin 26 targeting Java 21 took 0.59 s for the 16³ pair and 39.24 s for the full reference check, with observed resident sizes of about 72 and 87 MiB. This is numerical computation, with no playback or graphics. The compact reference accepts 10⁻⁸ absolute plus 10⁻⁹ relative in displayed units, exact configuration and step counts, and separate SI ledger tolerances enforced before printing.

An experimental test would need independently metered local heating, cross-well heat conductances, retained liquid, pressure losses, transfer volumes and origin-sensitive sampling on both sides of a collection region. A single measured final yield cannot identify these mechanisms. The next test of this apparatus should vary thermal pattern and pressure independently on a characterised surrogate.
