# Lipids IV · How could contact and yielding affect release?

A confined pad might shorten because liquid escaped, or an unconfined pat might shorten by moving sideways. Neither explanation follows from a single length reading. This study couples a moving loaded boundary to actual liquid loss, thermal contact and enthalpy in a **hypothetical pressure apparatus**. The second study tests how much information the earlier eight Halloumi frequency fits give about permanent flow. No changes to any kitchen intervention.

## Butter · what is known

* [Small-deformation measurements](https://doi.org/10.1111/j.1745-4603.1993.tb00041.x) on thirteen continuously churned butters between 5 and 20 °C found a linear regime extending to about 0.001 strain. This gives a reason to test inelastic alternatives. It supplies no yield pressure for a heated, laterally constrained sample. Even the smallest visibly significant shortening in our proposed assay can lie outside a measured linear range.
* [Nedomová and Severa](https://doi.org/10.11118/actaun200856050147) compressed commercial 83% milk-fat cylinders (20 mm diameter, 14.6 mm height) between plates at 20 mm/min at 17–20 °C. A hyperelastic loading fit describes that history. Without matched recovery, slip, exudate and lateral geometry, loading alone does not establish a recoverable energy, plastic strain or permeability at the proposed temperatures. [Milk-fat microstructure during temperature fluctuations](https://pure.au.dk/ws/files/56735235/Microstructure_and_textural_properties_of_milk_fat_systems_during_temperature_fluctuations.pdf) and the [Lipids III matched studies](../lipids-iii/Butter.md) support recording working, thermal history and crystal connectivity independently of crystalline amount. The 5.26-fold difference in strain at half storage modulus between two prior treatments cannot be used as a multiplier for compressive strength.
* [Rough-contact thermal work](https://www.mhtlab.uwaterloo.ca/pdf_papers/mhtl88-5.pdf) separates heat transfer through actual contacts and gaps. In food, [clam-shell grilling](https://www.sciencedirect.com/science/article/pii/S0023643801908813) also illustrates changes of apparent contact conductance with heating conditions. These materials supply no coefficient here. Possible contributors are pressure-dependent real area, surface relief, local detachment and trapped gas or exudate. Even in a parallel-column approximation one needs both the covered fraction and the area-specific series resistance of each path. A mean conductance loses covariance with local temperature, as [the previous isolated-column test](../lipids-iii/Butter.md) demonstrates.

## Coupled test apparatus

[CompactionContact](../../engine/core/src/main/java/org/gastronomica/CompactionContact.java) is a lumped material point in a horizontal, thin, rectangular sleeve loaded along its length. Its height and width are fixed, its piston end translates. The exposed base area and pad volume both follow calculated shortening. Assume no side friction or gravity head, negligible inertia and hydraulic resistance inside the specimen, a uniform pore pressure and a known external flow resistor. The heater contacts only the occupied base. Pressure and temperature represent averages. Individual pore locations, food surfaces and axial gradients are absent. This is distinct from the earlier spatial consolidation test with internal hydraulic resistance.

Take compression e positive, irreversible strain z, connected oil volume fraction at admission φ, solid stress s, pore pressure p, imposed stress P, elastic modulus H, trial yield stress Y, lumped hydraulic mobility a and inelastic mobility b. The element is a spring in series with a thresholded dashpot, compressed in parallel with the liquid load path.

    V = V₀(1−e)       A = A₀(1−e)
    s = H(e−z)        p = P−s
    de/dt = a p       dz/dt = b(T) max(s−Y, 0)
    b(T) = b₀ exp[β(T−T₀)]
    dm_out/dt = ρ V₀ de/dt      m_connected = ρ V₀(φ−e)

Here a = 1/(R V₀) for a hydraulic resistance R in Pa s/m³. The threshold resists skeleton slip. Drainage can occur without exceeding Y. The warm-flow alternative tests faster irreversible creep with heating. A constant H avoids an unaccounted elastic energy change on warming. No rate or parameter is selected by ingredient name. The supported domain is positive constant load or zero, monotone heating, small compression and an explicitly specified mobile reserve. A sealed fixture keeps the full charge. Crystals that melt join the *trapped* liquid. Opening a path still requires separate evidence. The model has no reverse filling or unloading branch.

Stored elastic energy is H V₀(e−z)²/2. Input work P V₀ de splits into elastic energy change, external resistor loss V₀ p de and slip loss V₀ s dz. Both losses are exported to an ideal sink and separately recorded. A thermally isolated collector receives only fully liquid oil at its current sensible enthalpy relative to liquid at 0 °C. The swept charge and the independently accumulated receiver must agree. At the completed time T,

    ΔU_pad = M₀ [h(T)−h(T₀)] − ρ V₀ e c_f T
    dU_collector = c_f T dm_out
    ΔU_pad + U_collector + C_plate (T_plate−T_plate,0) = 0

Here h is the original mixture enthalpy in J/kg, including the full original lipid charge and a separate integrated transition energy. The connected mobile pool was liquid at admission. All transition energy therefore belongs to the donor. The liquid reference convention avoids another fusion charge at discharge. All other constituents remain in the pad. No water release, evaporation, foam, distributed receiving film or thermal feedback from the ideal collector.

### Parameter and uncertainty register

| Setting | Definition and provenance |
|---|---|
| Material and geometry | 20 g catalogue butter, 81.1% lipid, 17.9% water, 0.9% protein and 0.1% lactose, nominal 920 kg/m³. Initial thickness 1 mm, A₀=217.39 cm². The initial aspect in the horizontal plane cancels. For a 100 mm stroke length the initial width would be 217.39 mm. |
| Thermal history | Start 30 °C, plate initially 90 °C, no external heat supply, capacity 1200 J/K as in the earlier finite-plate design. The [Lipids II tail40](../lipids-ii/Thermal-evidence.md) heating curve has 2.71% of fat crystalline at 30 °C and assumes completion by 40 °C. No use beyond 90 °C. The 35 °C plate case stays below the earlier thermal evidence limit. None of these tests supersedes the original 83 ms limit for the differently loaded Lipids I column. |
| Contact | Initially 10 W/(m² K), Bi ≈ 0.043 at k=0.23 W/(m K) using full thickness. [Lipids II D1](../lipids-ii/Transport.md) design. Requires a uniform transverse thermal exposure, e.g. no significant cold streaks. A half-inactive boundary assumes extremely fine interspersed insulated patches. The thermal-resistance control adds 0.1 m² K/W in series everywhere. Neither is a measured gap. |
| Compression | P=1000 Pa, H=100 kPa, φ=0.15, ρ=900 kg/m³, ceiling e=0.02. Controlled inputs from [Lipids III](../lipids-iii/Butter.md), including a 2.93478 g initial connected charge, well below the 15.78044 g initial liquid budget. These are apparatus stress tests. No measured applicability at 2% strain or retained strength after melting is implied. |
| Rate controls | a=10⁻⁷ Pa⁻¹ s⁻¹ gives 1/(aH)=100 s, comparable with the 300 s run. Also test half or zero. b₀=5×10⁻⁸ Pa⁻¹ s⁻¹ tests a 200 s process. β=ln(2)/30 K⁻¹ specifies one doubling every 30 K. Y=500 Pa brackets slip between zero and full load. The b₀=0, β=0 and Y=P cases isolate separate assumptions. These choices are sensitivity inputs with no estimated confidence range. |
| Unmeasured quantities | No joint measurements of apparatus conductance, irreversible slip, oil connectivity or pressure as crystals disappear were available. Constant density and incompressible pore constituents exclude air, thermal expansion and phase-volume change. Even a small change in density may compete with the observed shortening. |

### Verification

Heat is stepped first with Q = Δt h_c A (T_plate−T). Invert the piecewise enthalpy increment with exported sensible capacity removed. Apply the same Q with opposite sign to the finite plate. The fixed-total-conductance control uses the initial area in this equation only. For the mechanical substep define d=HΔt/2 and s₀ as the prior skeleton stress. Trial midpoint stress s*=(s₀+d a P)/(1+d a). If it exceeds Y, solve the active branch s*=(s₀+d a P+d b Y)/(1+d(a+b)). Use the midpoint in both increments, including the work, at the updated temperature. This integrates the discrete quadratic energy difference exactly. Thermal splitting is first-order. The model rejects steps outside the thermal no-crossing bound or d(a+b)≤1, loss of positive pressure, depleted reserves, excessive strains and unresolved increments. Failed requests do not alter incoming states.

[Independent Python checks](butter-iv.py) reassemble 336 accounts and integrate the coupled ODE in stress, discharged mass, plate heat and exported energy with fourth-order Runge–Kutta. At each stage temperature follows from the total ledger. The two reference clocks (64 and 128 steps/s) agree at 300 s to 10⁻⁶ K, 10⁻⁸ g and 10⁻⁴ Pa or better. This difference is a numerical diagnostic. Neither model order nor physical accuracy can be inferred at a yield crossing. For cold tests the independent exact solution before slip is s=P[1−exp(−aHt)]. After first reaching Y at t*, s approaches (aP+bY)/(a+b) exponentially at rate H(a+b). Integrating a(P−s) checks both total and plastic strain. Maximum absolute error in either strain at 0.125 s steps was below 4.8 × 10⁻¹⁰. Further [unit tests](../../engine/core/src/test/java/org/gastronomica/CompactionContactTest.java) cover heating, equilibrium, monotonicity, recorded continuation, supply and rollback.

| Mechanical and thermal control at 300 s | Pad °C | Collected g | Pressure Pa |
|---|---:|---:|---:|
| Moving contact, 0.125 s | 73.5829 | 0.237090 | 280.94 |
| Keep total conductance fixed | 73.7320 | 0.237178 | 281.34 |
| Suppress slip | 73.5850 | 0.185911 | 49.79 |
| Constant slip mobility | 73.5838 | 0.215162 | 177.14 |
| Halve outlet mobility | 73.5908 | 0.161313 | 367.27 |
| Halve thermal contact conductance | 59.0987 | 0.227652 | 241.00 |
| Close the outlet | 73.6060 | 0 | 1000 |
| Plate initially 35 °C | 33.5591 | 0.216640 | 184.33 |

The main moving-contact prediction at 300 s has 1.2118% shortening including 0.4927% irreversible strain. The plate cooled to 88.258 °C. Of 263.43 µJ input work, 56.20 µJ is stored, 130.91 µJ is dissipated at the outlet and 76.33 µJ by slip. The receiver carries 24.414 J. Across all records the largest absolute discrepancies were below 3.5 × 10⁻¹⁸ kg lipid, 3 × 10⁻¹⁰ J heat and 4 × 10⁻¹⁹ J work. Reducing steps from 1 to 0.0625 s decreased terminal errors against the independent reference from 0.04689 to 0.00293 K, 81.18 to 5.06 µg oil and 0.253 to 0.0158 Pa.

A **negative result** is useful here. Half the contact thermally inactive and a doubled uniform areal resistance produce identical histories in the fine-patch limit. The effect of the computed moving area on terminal yield was only 0.088 mg. The 51 mg contrast between a slipping and elastic skeleton is much larger, but a different external resistance also changes yield. Another effectively indistinguishable case pairs warm constant-fluidity loading with cold loading. Their mechanical histories agree exactly, while their exported heat does not.

**Unconfined alternative.** At the same axial shortening and fixed thickness, a width ratio of 1/(1−e) ≈ 1.01227 permits zero volume loss. Measuring piston displacement alone cannot discriminate this from the confined 0.23709 g collection. A valid free-deformation study needs measured transverse strain and interface friction, free-surface geometry, contact and separate measurements of retained and discharged lipid, water, gas and thermal expansion. An imposed loading fit cannot give those independently.

**Next measurements.** In a controlled laboratory determine resistor flow versus pressure, plate heat capacity and thermally calibrated contacts with and without oil. Compare a blocked blank, a metered outlet and an unconfined counterpart. Measure actual occupied area, displacement, pressure, temperatures and separated liquid, then unload in a separate experiment with controlled refilling. Distinguish deformation recovery from drainage reversal. Replicate with matched crystal imaging, working history, pNMR, DSC and stiffness before and after heating. Reserve a different slot thickness, support and batch for independent validation. Do not interpret the trial softening rate as a measured relationship between morphology and creep.

## Halloumi · are two slopes enough to identify permanent flow?

[Zhao et al., Table 4](https://doi.org/10.1016/j.fochx.2025.103341) report two independent frequency fits G′=k′ fᵖ and G″=k″ fᑫ for each of eight treatments of cow-milk Halloumi-type cheese. The nominal band was 0.1–100 Hz at 25 °C and 0.001 strain. [Lipids III](../lipids-iii/Cheese.md) documents history, composition and assay limitations, including plate coverage and missing covariance. The new analysis reuses the eight previously recorded exponent and SD pairs and tests the printed prefactor ratios for each row. It uses the numerical frequency in Hz and separately checks sensitivity to an angular-frequency interpretation. Both conventions leave the slope test unchanged. The source coefficients are fits to data. No raw traces are available here.

The constant loss tangent of a single spring-pot is incompatible with all eight central slope pairs. Adding an equilibrium spring in **parallel** with a spring-pot only increases loss tangent with frequency. More generally, a positive parallel sum of spring-pots has a loss tangent that is a weighted mean of tan(παᵢ/2), with weights proportional to G′ᵢ. Differentiating with respect to log frequency gives the covariance of αᵢ with this increasing function, which cannot be negative. In contrast the nominal Halloumi fits all have q<p, hence a decreasing ratio. This observation pertains to the fitted central curves, without statistical rejection of the actual material.

Consider a spring in **series** with one spring-pot [following the fractional element definitions](https://doi.org/10.1039/D0SM00354A). A classical positive [Maxwell spectrum fitted to other cheese systems](https://doi.org/10.1080/10942910600596571) could also be tested when joint raw curves are available. No numerical coefficient transfers from another cheese. Let Gs>0 be the elastic modulus and x=V(2πf)^α/Gs with V>0 in Pa s^α. Set c=cos(πα/2), s=sin(πα/2) and D=1+2cx+x².

    G′/Gs = x(c+x)/D       G″/Gs = xs/D       tan δ = s/(c+x)

For band ratio F=1000 the inferred loss-tangent ratio R=F^(q−p) fixes the starting x₀=c(1−R)/(R F^α−1). [The reduction](cheese-iv.py) solves the remaining loss-modulus endpoint condition by bisection and checks both endpoint ratios independently using complex compliance. The construction matches ratios of the reported fitted laws. Fitting actual moduli, obtaining absolute scale and predicting between frequencies are different operations. The test does not establish uniqueness.

| Treatment pH | Constructed α | Implied tan δ at 1 Hz | Printed k″/k′ | Max loss-curve discrepancy |
|---|---:|---:|---:|---:|
| 6.53 | 0.2090 | 0.2831 | 0.3084 | 8.62% |
| 6.41 | 0.2010 | 0.2799 | 0.2967 | 6.97% |
| 5.97 | 0.2425 | 0.3219 | 0.3080 | 13.35% |
| 5.82 | 0.2120 | 0.2882 | 0.3179 | 8.81% |
| 5.48 | 0.2109 | 0.2931 | 0.3034 | 7.93% |
| 5.33 | 0.1972 | 0.2834 | 0.3254 | 5.57% |
| 4.69 | 0.2163 | 0.3499 | 0.3659 | 0.69% |
| 4.40 | 0.2299 | 0.3549 | 0.3653 | 4.36% |

Maximum discrepancy compares 49 log-spaced points after normalising each loss curve independently at 0.1 Hz. Varying both exponents by their separate printed SD plus 0.0001 for rounding leaves two of the four pH 4.69 corners with increasing tangent. These are sensitivity checks only. The 1 Hz phase contrast from the mean fit spans approximately −12.9% to +4.5% under the Hz convention or −8.2% to +17.1% under radians per second. Endpoint agreement cannot identify a joint model for storage and loss. Retrieve the original frequency and instrument records, including the frequency variable actually entered in the regression.

**A second rheology almost invisible to the sweep.** Add a dashpot of viscosity η=Gs τ in series, with τ=1000 s as an explicit long-time contrast outside the test band. The extra compliance is 1/(iωη). Writing m=G*/Gs, the relative complex-modulus change is |m| / |iωτ+m| ≤ 1/(ωτ) since |m|≤1 and Im(m)≥0. All 392 comparisons were smaller than 0.019%. Under a small stress σ applied for τ and then removed, the new element retains an added σ/Gs permanent strain. The original element eventually recovers because its spring-pot recovery includes the difference t^α−(t−τ)^α, tending to zero for α<1. Both candidates can have large finite-time deformation. This discrepancy is a constructed identifiability test and gives no numerical permanent strain for real cheese.

Measure actual small-load creep and recovery across multiple durations on matched specimens, tracking thermal and moisture drift, ageing and slip independently. The 25 °C comparison cannot prescribe melting, hot yield, oil separation, extensional rupture or immersion behaviour. The original [Cheddar](../lipids/Rendering-and-cheese.md), [Mozzarella](../lipids-ii/Cheese.md) and [Halloumi](../lipids-iii/Cheese.md) records remain separate.

## Reproduction and scope

Compile [ButterIV](ButterIV.java) with Core and the unchanged [ReleaseStudy](../lipids-ii/ReleaseStudy.java) helper. Include the Core resources on the runtime classpath. Pass an existing new output directory as the only argument to ButterIV, then to [butter-iv.py](butter-iv.py) and [cheese-iv.py](cheese-iv.py). The scripts use the Python standard library. The butter CSV has prescribed settings, simulated states and ledger residuals. The two JSON records are derived quantities. Any uncalibrated coupling remains restricted to the research fixture. There is no change to the standard kitchen.
