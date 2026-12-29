# The first receiving surface

A free upper surface can move into a dry region in this **synthetic reduced experiment**. A delivered parcel raises a column, creating a hydrostatic pressure difference. Adjacent columns exchange material in response. The liquid has no fixed internal scaffold. The tray, ports and support are apparatus. There is no recipe, target footprint, arrival time or stopping radius.

**Do not infer a culinary oil footprint.** At 192² the bulk radius from the second mass moment is within 0.006% of an exact gravity-current reference, yet one source label still has 8.82% relative integrated absolute error. Counting every positive cell as covered overstates area by 9.64%. Surface tension and contact-line history are absent in the tray. An [independent drop benchmark](#does-contact-itself-remember) tests why those omissions matter.

[Core](../../../engine/core/src/main/java/org/gastronomica/GravityFilm.java) · [Verification](FilmCheck.java) · [Contact-line study](contact.py) · [Plan](Plan.md) · [Earlier wetting work](../../lipids-xii/evidence/Wetting.md)

Run from this folder with JDK 21, Python 3.9+ and a fresh destination. The ordinary suite runs through 96². Use the extended option for 192² and the 200,000-call stress test.

```sh
sh test.sh ../new-film-check extended
```

## Control volume model

Follow the long-wave viscous limit of [Huppert (1982), JFM 121, 43–58, especially §2.2](https://doi.org/10.1017/S0022112082001797). Assume a homogeneous incompressible Newtonian liquid of density ρ, dynamic viscosity μ, constant gravity g, a no-slip horizontal base and shear-free surface at uniform external pressure. With depth h and elevation y, hydrostatic pressure above ambient is ρg(h−y). Balancing horizontal pressure gradient against vertical viscous shear gives velocity −ρg ∇h y(2h−y)/(2μ). Integrating from zero to h gives volume flux per unit edge length

    q = −ρg h³ ∇h/(3μ) = −ρg ∇(h⁴)/(12μ),    ∂h/∂t = −div q.

This is a two-dimensional depth calculation. Only one thickness exists per cell. There are no airborne parcels, resolved inertia, momentum store, overturning, vapour dynamics, capillarity, contact law, adhesion or phase kinetics. The bath and fixed support take unresolved mechanical losses. Cooling changes the liquid temperature but leaves the receiver entirely liquid. No inference of a stable real liquid below its crystallisation range is justified. Viscosity, density and heat capacity are constant. Mixture labels in this model share those properties.

The approximation needs a slender current with negligible inertia and negligible capillary pressure gradients at the scales assessed. The front or immediate inlet can violate these assumptions even when the interior is thin. Boundary strips represent imposed distributors. A coarse jump in column height does not represent the path through a real pore, falling jet, moving contact angle or meniscus. Compare [the previous pressure-grid method](../../lipids-xii/liquid/README.md) for three-dimensional motion of a separate parcel system. Two descriptions must never take custody of the same material.

### Discrete mechanics and material balance

A square cell has side d, area d² and mass m = ρd²h. Tray edges and optional fixed obstacles are impermeable. For every connected face with higher depth u and lower v we move one parcel

    Δm = ρ²g Δt (u⁴−v⁴)/(12μ).

The face length and gradient spacing cancel. Differences of powers are factored. Each conserved label moves by the same fraction of its pre-step donor inventory. Enthalpy advects at donor specific enthalpy. All fluxes use the old state. The two labels identify fractional origin. Depth averaging and first-order donor selection add numerical mixing. The method cannot reconstruct exact molecular paths or the vertical shear in label transport.

With r = ρg/(12μd²) the depth update is a symmetric weighted average. Each edge weight is Δt r (u+v)(u²+v²). We take Δt ≤ 0.05/(r hmax³), so each weight is at most 0.2. There are at most four neighbours. Total outward fraction is at most 0.8. A timestep beyond the explicit bound is subdivided. Rejection restores the prior call, including the diagnostic counters. There is no adjustment of negative masses. A proposed face parcel below the smallest normal binary64 mass (about 2.225×10⁻³⁰⁸ kg) remains wholly in its donor, including its heat. The underflow count includes arithmetic underflow to zero on unequal faces. For the extended input trial the sum of this cutoff times the count is below 1.4×10⁻³⁰¹ kg. This addresses extreme numerical tails only. Ordinary rounding of sums is a separate, much larger error.

Gravitational energy is Σ mg h/2. A deposit δm requires g δm (h + δm/(2ρd²)) of work relative to the tray floor, explicitly recorded as lift. The source must supply this energy. During lateral flow, with Δmᵢ the net change of a column,

    D = Σfaces g Δm (u−v) − Σcells g Δmᵢ²/(2ρd²).

D is the exact finite-step decrease in gravitational potential in real arithmetic. The first term alone estimates the continuous dissipation integral using old depths. The nonnegative doubly stochastic update contracts the sum of squared depths by convexity. Negative D causes refusal. This is a mechanical dissipation ledger, separate from the liquid's thermal supply. The linked apparatus must account for any drop between the donor and the tray and any intervening loss exactly once.

For specific enthalpy e = e₀ + cT, a prescribed base Tᵦ exchanges heat with every occupied cell after flux transport. Each is perfectly mixed through its height. With effective conductance U per area, the exact exchange at frozen mass is

    ΔH = [m(e₀+cTᵦ) − H] [1−exp(−U d² Δt/(mc))].

Dry cells exchange no heat and have no liquid temperature. The fixed-temperature bath exchanges precisely the signed amount in the ledger. Source injection, flow and thermal relaxation are split in time. Pulse partition and caller intervals are scientific inputs. A restart includes geometry, wall flags, both masses and heat per cell, properties, clock, step counters and all cumulative ledgers. The stored digest detects damage. The model has no hidden velocity history. Graphical or reduced records do not suffice.

### Independent checks

All constants below are synthetic numerical inputs unless specified in the experimental comparisons. Use 900 kg/m³, 9.81 m/s², 1 Pa s, 1,000 J/(kg K), U = 0 or 100 W/(m² K). The isolated checks use e₀ = 35 kJ/kg. Repeating the heated transfer test at 60 kJ/kg, the value used by the coupled rig, changes neither masses nor temperatures within the tested 10⁻⁹ K tolerance. Match the exact enthalpy convention across a real transfer. The lower reference is an independent datum sensitivity test.

**Two cells.** With d = 2 mm and initial depths 1 and 0.5 mm, let S be their sum, x their difference divided by S, λ = r S³. The spatially discrete continuous-time equation is x′ = −λ x(1+x²). Hence x(t) = x₀ exp(−λt)/√[1+x₀²(1−exp(−2λt))]. Use one second with independent subdivisions. The contrast error at 8, 32, 128 and 256 steps is 0.005313, 0.001281, 0.0003174 and 0.0001585. Excess in the old-state dissipation estimate relative to the discrete loss drops from 4.36% to 0.130%. A flat layer exactly retains its depth during a heating and cooling test.

**Expanding disk.** Start at positive time t₀ = 9μR₀²/(16ρgH₀³), H₀ = 0.5 mm, R₀ = 16 mm. At τ = t/t₀ the exact current has R = R₀τ^(1/8), H = H₀τ^(−1/4), h = H(1−r²/R²)^(1/3) for radius r ≤ R and zero outside. Here r is radial distance. Volume is 3πR²H/4. Its second radial mass moment divided by total mass is 3R²/7. Potential energy is 3πρgR²H²/10. Mean velocity r/(8t) preserves fractional radius. Initially tag the inner half radius at 20 °C as origin 0 and the remainder at 40 °C as origin 1. Thermal exchange is off. This tracer test applies to depth-averaged motion only. Evaluate at τ = 4 in a 48 mm square. Compare cell means by independent 24 × 24 midpoint integration per cell. Include the within-cell second moment d²/6 when using a uniform cell for the radius diagnostic.

| Grid | Steps | Integrated depth error | Inner tag error | Outer tag error | Enthalpy error | Moment radius error | Potential error | Positive area / true |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 24² | 99 | 0.736% | 18.91% | 9.56% | 2.39% | 0.367% | 0.731% | 1.730 |
| 48² | 398 | 0.327% | 14.72% | 7.30% | 1.70% | 0.0911% | 0.248% | 1.403 |
| 96² | 1,590 | 0.126% | 11.86% | 5.72% | 1.24% | 0.0225% | 0.0810% | 1.197 |
| 192² | 6,362 | 0.0469% | 8.82% | 4.19% | 0.870% | 0.00558% | 0.0264% | 1.096 |

Field errors sum absolute cell discrepancies divided by the corresponding simulated inventory. Gravity and moment errors compare scalar observables with analytical values. Initial quadrature volume error falls from 2.02×10⁻⁵ to 6.23×10⁻⁷ relative. Doubling samples per axis at 48² changes integrated depth error from 0.3274% to 0.3282%. The 2D series refines space under the time bound. The two-cell result separately isolates temporal error.

**Failed footprint proxy.** Mass in cells wholly outside the expected disk is 8.37×10⁻⁶, 6.77×10⁻⁵, 3.49×10⁻⁵ and 1.23×10⁻⁵ of total mass respectively. It gets worse at the first refinement even as depth error falls. Disclose any display or detection threshold. The footprint from all positive cells is a poor observable. A separate front model would need independent validation.

**Feed and restart.** Add 0.3 g at 30 °C in equal increments over 200 s to cell (0,8) of a 30 × 16 tray, d = 2 mm. The origin shares are 25% and 75%. Heat at 55 °C then hold a 15 °C plate for 200 s with no further addition. A fresh process resumes after 143 of 400 calls with byte-identical completion. Changing only the cooling intervention to 30 °C alters the thermal history and leaves the mass distribution unchanged under the constant viscosity assumption. The test also rejects damaged records, checks rollback and verifies a barrier.

With 200,000 calls, absolute total mass, thermal and gravitational residuals were 1.97×10⁻¹⁷ kg, 2.38×10⁻¹³ J and 2.26×10⁻¹⁹ J. Checkpoint size is 156 + 25 times the cell count in bytes, 12,156 bytes here. One Apple Silicon JDK 21 run of the extended gravity sweep took about 4.6 s with 65.3 MB peak process RSS including the JVM. The 200,000-call trial took 1.44 s alone. These timings describe the receiver, excluding donor and renderer. Dense flux arrays and the depth-cubed explicit bound can make a concentrated inlet or fine mesh expensive.

### What experiments support

[Huppert (1982), §3 and equations 3.1–3.4](https://doi.org/10.1017/S0022112082001797) reported five fixed-volume releases of silicone oils spreading on horizontal Perspex into air. The kinematic viscosities were 13.2 and 1,110 cm²/s with reported measurement error below 1%. The fitted exponents for radius and central height were 0.122 ± 0.002 and −0.22 ± 0.01. The ideal solution gives 0.125 and −0.25. Evaluating the paper's pooled empirical fits at 100 and 1,000 seconds gives radius ratios to theory of 0.979 and 0.972, yet height ratios of 1.079 and 1.156. These are evaluations of published fits using time in seconds, with coefficient scatter as reported there. The source identifies difficulties with centre-height measurements including surface disturbance. This comparison informs choice of model and observables. It supplies no independent validation of this code, heating protocol or millimetre-scale food experiment.

## Does contact itself remember?

The standalone [drop calculation](contact.py) explores a different limit, dominated by surface energy. It is deliberately **uncoupled** from the guided solid and gravity film. Assume isothermal spherical caps at zero gravity, a circular footprint of radius a, height b, volume V and apparent angle θ. With C the midpoint in cosine between advancing and receding thresholds and δ the corresponding half-width, define

    V = π b(3a²+b²)/6,    c = cos θ = (a²−b²)/(a²+b²)
    F = πγ[(1−C)a²+b²],    p = ∂F/∂V|a = 4γ b/(a²+b²)
    ∂F/∂a|V = 2πaγ(c−C)
    v = da/dt = M sign(C−c) max(|C−c|−δ,0)
    dF/dt = p dV/dt − 2πaγ[δ|v| + v²/M].

The threshold is an idealised dry-friction law for a contact line. M measures mobility and γ/M has units Pa s. Supply pressure work balances surface-energy change and two separate nonnegative losses. Cap height comes from the positive cubic root. Integrate radius, pressure work and both losses by RK4. Verify force and pressure by independent energy differences and one-sided relaxation time a/[M(2+c)(1−c²)] at each static threshold. A cap exactly inside the pinning band remains stationary at constant volume.

**Evidence and imperfect fit.** [Barrio-Zhang et al. (2020), Fig. 2, Table 1 and relaxation study](https://doi.org/10.1021/acs.langmuir.0c02668) investigated water on a particular slippery liquid-like surface. The high humidity test used 25 ± 0.2 °C, 94 ± 0.5% relative humidity, 8 µL initial volume, a 4 µL increase and decrease at 10 µL/min with 120 s holds. Use γ = 72 mN/m as in that study. Five relaxed advancing and receding readings gave means 104.4° and 102.2° with SD 0.4° each. The example trace shows approximately 106° and 99° in motion and speeds of 9 ± 1 and 12 ± 1 µm/s. These measurements were consulted before choosing the illustration. They provide no blind assessment or oil parameters.

* Set M from the advancing speed and the difference between the pooled advancing cosine and the example's approximate dynamic cosine. The result, 3.34×10⁻⁴ m/s, implies a receding speed **at 99°** of 18.33 µm/s, well above the example's 12 µm/s. With that trace's own relaxed limits of 103.8° and 101.6°, repeating the inference gives 10.83 µm/s. Do not infer asymmetry solely from the first discrepancy. Crossing the reported speed range and ±1 SD limits with analyst-imposed ±0.5° rounding scenarios on each approximate dynamic angle spans 7.50–59.64 µm/s. These are sensitivity corners, without a joint error model.
* In a forward calculation using the pooled values from 103° initial angle, the ramp endpoints are 105.70° and 100.53°, with speeds 7.33 and 9.53 µm/s. Endpoint speeds need not equal reported quasi-steady values. One-sided relaxation times 2.85 and 2.45 s lie near the low end of the reported 8.3 ± 5.8 s. This cap neglects finite gravity, contact with the dosing apparatus, evaporation, non-spherical shape, possible nonlinear line friction and bulk viscous loss. Do not transfer this fitted mobility to another surface or liquid.
* **Synthetic reverse intervention.** Compare 8→12→8 µL with 8→4→8 µL. After the final holds the calculated contact radii are 1.39556 and 1.36479 mm. Removing the pinning term while retaining dynamic friction gives 1.38024 mm in both cases. The history dependence follows from the assumed pinning band. At 128 steps/s the two pinned work residuals are below 2.3×10⁻²⁰ J. The forward pressure work changes from 9.41458 to 9.41482 nJ between 2 and 128 steps/s.

Before coupling, measure surface tension, dynamic advancing and receding response, contact-line speed, deposit thickness, substrate temperature and any residual film for each relevant liquid and surface. Hold out entire substrates and dose histories. Resolve or justify the small-scale contact-line law, include moving-wall work and interfacial energy, and check local and global convergence separately. This experiment cannot predict the final footprint of cooled butter.
