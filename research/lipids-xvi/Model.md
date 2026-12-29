# The load path through a filled slit

## Scope and inputs

[Clearance](../../engine/core/src/main/java/org/gastronomica/Clearance.java) is an independent Core operator. A rigid, guided body moves normal to a conducting surface. Two ideal stops sit outside a laterally sealed fluid strip. A linear recess can increase the clearance towards the right. The top can carry a tangential belt. Neither end admits air. The supply is a pressure boundary with an unlimited source and sink, except in the separate [finite header trial](Headers.java). Suppressing pressure delivery leaves a flooded port. There is no feed from a deforming solid. The [entry calculation](evidence/README.md) stops short of making that connection.

| Quantity | Value or test interval | Provenance and interpretation |
|---|---|---|
| L, W, stop area | 20 mm each, 2 × 2 mm × 20 mm | Synthetic. Sealed sides suppress transverse flow. Pressure on rails is a nominal mean. |
| d, b, z | stop depth 30–250 µm, extra downstream depth 0–150 µm, lift ≥0, d+b+z ≤500 µm | Chosen for a slender apparatus. Zero accessible clearance is excluded from the fluid domain. With no slit use the dry comparison or XV. |
| Mass, normal spring, gravity | 7.2 g, 350 N/m, 9.81 m/s² | Hypothetical apparatus, restoring spring unstressed at zero lift. Body weight on a level plate is 70.632 mN. |
| ρ, c, conductivity | 900 kg/m³, 2,000 J/(kg K), 0.15 W/(m K) | Constant synthetic Newtonian liquid. Single phase, incompressible and laterally uniform. |
| μ₀, β | 0.01–0.1 Pa s, 0–0.03 K⁻¹ | Assumed. μ = μ₀ exp[−β(T−20 °C)]. Constant and variable cases supplied. No fat fit. |
| Lid, reservoirs, bath | 12 J/K, priming and inflow at 20 °C, prescribed base 10–60 °C | Synthetic, no rail conduction. Sensible energy relative to 0 °C. |
| Drives | each port 0–1500 Pa gauge, ±30°, wall ±20 mm/s, extra load 0–0.5 N, prescribed normal speed ±100 µm/s or free | Test bounds, independent of display. Force-controlled rotation is excluded. |

No statistical parameter uncertainties were measured. These are verification inputs, not inference intervals. See [assay evidence](evidence/Evidence.md) and [thermal controls](thermal/README.md). [MIT's plane flow solutions](https://ocw.mit.edu/courses/2-25-advanced-fluid-mechanics-fall-2013/1a114d602956fa0dd328155f9b45f93d_MIT2_25F13_Couet_and_Pois.pdf) supply two independent limiting profiles. The derivation below also gives direct integral checks. Measurements such as [rough-interface force measurements](https://pmc.ncbi.nlm.nih.gov/articles/PMC8307765/) motivate checking slip and force offsets separately. A small separation alone does not establish no slip.

## Discrete balance

Write h(x) = d + z + bx/L. A positive v = dz/dt opens the channel. Solving μu″ = pₓ − ρg sin θ across the depth with no slip and upper speed U gives a Couette term and parabolic term. Integrate across height for q, positive to the right in m²/s. Continuity in each slice requires qᵢ − qᵢ₊₁ = Δx v. Flow at every face is therefore q₀ − xᵢ v. Across a distance ℓ connecting consecutive cell centres or an end to the nearest centre,

    Rᵢ = 12 μᵢ ℓᵢ / hᵢ³
    p_next = p_prev + ρ g sin θ ℓᵢ − Rᵢ(qᵢ − Uhᵢ/2).

End links have half length. Use face heights and viscosity from adjacent mean temperatures at the step start. Sum the pressure drops to solve the scalar q₀ at fixed v. Integrating the affine pressure field gives F = F₀ − C v, with C positive. Gauge pressure is relative to the common back pressure on the body. The ideal guide resists any overturning moment without doing work.

    D = mg cos θ + applied normal load
    F + rail reaction + actuator = D + k(z + v Δt/2)

In FREE mode no actuator acts. Solve for v with a midpoint spring and old hydraulic resistance. At the lower stop a negative free velocity instead gives zero velocity and the positive missing reaction. Split a crossing at the exact root of this discrete step and solve again with new properties. Rail reaction times lift is zero. In prescribed mode all excess normal force goes to the actuator. A commanded crossing is rejected. Inspection evaluates the instantaneous constraint at the observation time including any just-switched intervention. Changes of tilt are quasi-static projections. No impulse, vessel rotation or external reorientation work is predicted.

## Work and heat

Write r = q − Uh/2. The following powers use the same face flows throughout.

    ports        W (p_left q₀ − p_right q_N)
    down slope   W Σ ρ g sin θ ℓ q
    belt         W U Σ (μℓ U/h − Rrh/2)
    loss         W Σ (Rr² + μℓ U²/h) = ports + down slope + belt − F v
    Δspring      [F + actuator − D] v Δt

Normal input includes external loading and gravity acting on the lid. The fluid gravitational term is the axial work. The depth-averaged reduction neglects normal fluid weight and associated storage and port elevation terms across the thickness, inertia and surface energy. The omitted hydrostatic scale is ρgh, about 1.9 Pa at 216 µm. This matters near zero pressure. The dissipation becomes sensible heat once. Split internal face power equally and give endpoint power to its adjacent cell.

Use explicit donor transport for all three source masses and sensible energy with shared mass flux ρWq. Restrict outgoing fractions to 0.8. No newly arrived mass can pass straight through in one step. After transport, each cell with capacity Cᵢ connects to the bath and the single lid through two half-gap conductances Gᵢ = 2KWΔx/hᵢ at the new depth. Solve the backward Euler star by eliminating all cell temperatures, accumulating the **change** of the lid temperature. Advection and heat deposition change viscosity in the next solve. Check total energy with spring storage, heat from the bath, advected energy, ports, shear, normal and axial gravitational work. The cumulative loss is diagnostic and must never be counted a second time.

## Validity and counterexamples

* Quasi-steady, smooth, slowly varying and fully flooded, with small aspect ratio h/L and small reduced inertial ratio ρ|q|h/(μL). These are assumptions to review for custom inputs. Pulses omit start-up transients. Flow across the short width is suppressed by construction. The solver does not resolve vortices or counterflow of labels within a depth profile. A net q of zero can conceal shear.
* The numerical guard rejects gauges outside −5 to 10 kPa, |q|/h above 50 mm/s, invalid inventories, overdraw, loss of time resolution, excessive spring steps, and temperatures outside 9–61 °C. Passing these tests does not exclude cavitation, trapped gas, slip, large gradients, transverse leakage or entrainment. Treat negative gauge results as conditional on a sufficient absolute pressure and maintained liquid continuity. No continuation through dry-out. Neither pressure clipping nor precursor mass is used.
* A one-temperature liquid slice is particularly vulnerable after temperature jumps. The [slab test](thermal/Slab.csv) quantifies this separately from integration error. The model omits longitudinal conduction, moving contact lines, adhesive forces, crystallisation, evaporation and rail heat paths. A lateral belt is an imposed wall velocity. It does not imply free sliding of the body.

## Two finite open headers

To test a limited supply without imposing a dry-front law, fix a level 200 µm slit and connect two open standpipes of 25 mm² area S with initial heads 40 and 10 mm. Take μ = 0.02 Pa s, a 20 °C bath and an optional upstream hydraulic resistance equivalent to another 0, 20 or 60 mm of the same strip. Model that restriction as dissipative with negligible storage. Its heat is exported. The connection is full, left to right only. The free surfaces are horizontal and hydrostatic with negligible entry and capillary corrections. There is no spreading free boundary.

For conductance G = Wh³/[12μ(L + added length)], ΔH(t) = ΔH₀ exp(−2ρgGt/S). Advance heads by implicit midpoint. Subtract the upstream pressure loss, evaluate the separate port solver, check the instantaneous flow and update both open volumes. The right header stores all effluent and never returns it. Track the drop in ρgS(H₁²+H₂²)/2 against both dissipations, left-source transfer, original and delivered material collected, signed heat and right-header enthalpy. After 40 s the three runs transfer 205.895, 126.747 and 70.800 mg respectively. The initially filled channel holds 72 mg. These are cumulative throughputs. The largest restriction leaves some original material inside. [Results](Headers.csv) include constraint force, positive upward. This is a separate benchmark for an open inventory meeting a confined flow.
