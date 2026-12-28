# Reusing collected lipid • source trace and independent receiving surface

**Question.** Can we identify which parts of the specimen supplied the oil and use a portion elsewhere without losing its thermal history or counting it twice?

[Decant.java](Decant.java) freezes the supported 3D marbled case after 10,800 s, using the reference 12 × 8 × 8 grid and 2 s step. [OilReceipt](../../engine/core/src/main/java/org/gastronomica/OilReceipt.java) takes the accumulated **oil** stream only. The separate aqueous cup remains with the upstream run. Physical isolation of perfectly pure oil from real cooking juices cannot be inferred from this component split. No water evaporation, gravy formation, filtration efficiency or thermal safety assessment is implied.

## One handoff

Each entry has its original cell index, material region, oil mass mᵢ and historical sensible energy Eᵢ at discharge, summed over that cell's history. The final well-mixed cup has mass M=Σmᵢ and energy E on the 0 °C liquid datum. Their difference E−ΣEᵢ is the net cup heat from the plate. No second fusion charge. The code reconciles the separately accumulated source and cup masses before issuing a receipt. The finite precision guard rejects mismatches greater than one part in 10¹⁰. The audit reports the actual discrepancy below that bound.

A perfectly mixed mass withdrawal f assigns f mᵢ and f E mᵢ/M to the withdrawn portion. Each is subtracted from the corresponding receiver entry. Historical energy is preserved as metadata, never credited a second time. The remaining cup can be queried or drawn down. Invalid and unresolvable withdrawals fail before updating the ledger. The immutable upstream history is a **branch point**. Creating a second receipt from that history would constitute an alternative experiment, never extra material in this one. Use a single writer at a stopped time. The class does not lock a live kitchen, authenticate user-entered histories or act as a global inventory service.

| Computational quantity | Result |
|---|---:|
| Receiver oil | 30.323783 g |
| Initial origin of received oil, assigned deposits / lean regions | 56.8233% / 43.1767% |
| Sensible energy on arrival, integrated across deliveries | 4286.866 J |
| Net cup heating | +1157.063 J |
| Final mixed energy and temperature | 5443.929 J at 89.317 °C |
| Single draw and reserve | 15.161892 g and 15.161892 g |
| Energy per half | 2721.965 J |

The composition of the *new* trough is uniform by construction. Each local mass can be multiplied by mᵢ/M to recover a contribution under the complete mixing assumption. Original cell labels describe source, not observed molecule trajectories. The [source table generator](Decant.java) records all 768 contributions, including the reserve. The original grid has genuine x,y,z temperature transport. After placement the oil follows only a one-horizontal-coordinate, depth-averaged current.

## Receiving surface and energy

All 11 trials are mutually exclusive copies of the **same** withdrawal. In each, the portion is placed into a 120 × 100 mm gate with uniform thickness M_draw/(ρA) ≈ 1.404 mm in a 480 × 100 mm level channel. The geometry is an external placement, not a predicted trajectory. Its initial potential relative to the bed is M_draw g h₀/2 ≈ 104.37 µJ. Actual pouring work, initial cup elevation, splashes and heat losses during placement are unknown. The displacement and potential difference between fixtures are outside the simulation. After opening the gate, bed pressure drives motion. [Lipids II equations and limits](../lipids-ii/Transport.md) apply. True wetting, roughness and curvature remain unresolved.

Keep a separate sensible energy ledger E_draw + Q_condition + Q_plate = E_film. Mechanical storage plus calculated viscous loss equals the specified initial potential, with loss carried to an ideal thermal sink. The reserve remains at its splitting state. No mass or energy is silently added to the downstream portion.

### Parameter register and controlled tests

* The reference keeps the cup temperature. The plate is prescribed at 100 °C, oil-only exchange 10 W/(m² K), with 0 and 50 as thermal controls. These are design contrasts, no cookware calibration. Constant density 900 kg/m³ and capacity 2010 J/(kg K) are transferred assumptions consistent with the upstream energy and volume convention. The 240-cell grid uses a 0.001 s step. Viscosity 0.020 Pa s is an effective test input. At 8 s the predicted RMS distance from centre is 45.872 mm, added heat 13.411 J and mean temperature 89.757 °C. Strengthening conductance to 50 raises predicted temperature to 91.320 °C with exactly the same geometry because heat is passive.
* At fixed grid, shape depends on Δt/μ and step count, with μ constant. The 0.010, 0.020 and 0.040 Pa s comparisons use 0.0005, 0.001 and 0.002 s respectively. At 2, 4 and 8 s (4000 steps each) **all depths match exactly**. At a common 8 s the RMS distances are 51.322, 45.872 and 41.737 mm respectively. Storage-temperature changes do not qualify a viscosity law.
* At 0.0005 s step with 120, 240 and 480 cells the 8 s distance is 45.8695, 45.8720 and 45.8727 mm. Corresponding heat uptake is 13.636, 13.411 and 13.290 J. A relatively stable second moment does not qualify front-sensitive heat exchange.
* [Goodrum et al. (2003), §§2–3 and Table 1](https://doi.org/10.1016/S0961-9534%2802%2900136-8) report fitted apparent viscosity μ = K γ̇^(n−1) for pure rendered commodity beef tallow. Use the pure-fat table, separate from the petroleum mixtures. Brookfield concentric-cylinder equipment, triplicate measurements, nominal range 0.32–32.34 s⁻¹, temperature control ±0.5 K. The authors excluded readings under 5% full scale and note levelling at higher rates. The exact retained shear-rate subset, raw repeats and fit uncertainty were unavailable. Values below are **fit evaluations** at 1 s⁻¹, with K interpreted on the plotted cP scale. The sample had 41.60% C18:1, 22.99% C16:0 and 19.44% C18:0 in the reported fatty-acid profile. No evidence establishes equal composition, phase state or viscosity of the simulated collection.

| Imposed uniform temperature | K in mPa sⁿ | n | μ at 1 s⁻¹ (Pa s) | External conditioning (J) | RMS at 8 s (mm) |
|---|---:|---:|---:|---:|---:|
| 54.4 °C | 30.800 | 0.8666 | 0.030800 | −1064.103 | 43.144 |
| 71.1 °C | 20.839 | 0.8597 | 0.020839 | −555.163 | 45.591 |
| 85.0 °C | 16.223 | 0.8380 | 0.016223 | −131.555 | 47.378 |

These three sensitivity tests prescribe complete external thermal conditioning before placement. The state change is assigned only sensible heat M_draw cp (T_set−T_cup), assuming an already liquid portion stays liquid. No cooling trajectory is computed. Each subsequent film is insulated with one constant surrogate viscosity, not a non-Newtonian local constitutive law. No extrapolation of the fit to the hotter cup, zero shear or other temperatures. Increasing temperature and changing viscosity together cannot independently identify a mechanism.

### Measurements and repeatability

[Wetting and spreading](https://doi.org/10.1103/RevModPhys.81.739) motivates separate measurements of dynamic contact angle, hysteresis, surface tension and substrate condition. In the gravity-only approximation a bulk Bond number based on 60 mm half-width cannot guarantee negligible tension at the leading edge. Test viscosity over the actual shear and temperature window, clean and pre-oiled plates, plate material, surface finish, advancing and receding contact angles, net heat flux and the depth profile on a held-out substrate. Compare surface heat and width at fixed mass against the isolated thermal control. Never infer contact area by counting every numerical cell with positive depth.

Run `java -cp … Decant OUT` with the main study classpath. Then `python3 -IB decant-check.py OUT > OUT/decant.json`. The auditor reconciles the reserve, independent thermal and potential integrals and source fractions. If available, it additionally checks histories.csv and matches all origin cells to fields.csv. The reference time series is decant-profile.csv, the alternatives are in decant.csv and cell ancestry in decant-source.csv. Automated tests exercise an aqueous co-stream, mixed versus entry energy, failed withdrawal rollback, successive partial draws and empty-cup rejection. No user intervention or existing saved kitchen is required.
