# Confined bed model and numerical method

> **Correction · 30 December 2026** — Liquid inventory bounds a transfer. Hydraulic conductance and pressure determine whether it occurs. [Original wording](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Model.md) · [GS-2026-001](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-001)

[Core](../../engine/core/src/main/java/org/gastronomica/ConfinedBed.java) · [Tests](../../engine/core/src/test/java/org/gastronomica/ConfinedBedTest.java) · [Experiment](BedStudy.java) · [Cases](Cases.csv) · [Independent reference](oracle/oracle.py)

## Why a new confined problem

Lipids XVII showed identical delivery can coexist with different pressure support in a flooded bridge. XVIII explored lift from a finite pressurised charge and explicit contact limits. XIX added reciprocal pan heating, a separate free-oil study and a deliberately synthetic compacting body. XX checked the stronger local condition V ≥ Σm/ρ for that body. At equal 900 kg/m³ some cells lacked about 35.54% of their initial volume even as global ledger tests passed. The inherited density allowance is a computational guard. It supplies no measured compressibility or void mechanism. We retain all those control experiments, including [XX metered withdrawal](../lipids-xx/Model.md).

Here we let the amount inside each layer determine how much space it needs and use mechanical equilibrium to determine pressure. Prescribing a separate local compaction curve would generally overdetermine this problem. The word confined refers to lateral walls, not to a fixed pore pressure.

## Extensive state and inversion

Initial section S = 0.0004 m², depth H₀ = 0.006 m, N equal reference layers of thickness d = H₀/N and volume V = Sd. Layer indices increase upwards from the porous outlet. Frame volume fraction f = 0.35 is per initial bulk volume. Frame mass F = 1000 fV kg and volume fV are constant. Carrier mass o and total masses a and b of two transition bands are in kg. Their common intrinsic density ρ = 900 kg/m³ is the same in either phase. Assume additive volumes, saturation and no relative motion of crystals. At positive compression e,

    S dx = V(1−e) = fV + (o+a+b)/ρ
    pore fraction now = 1 − f/(1−e)
    liquid fraction now = (o+lA+lB) / [ρ V(1−e)]

Here S dx is a product. Porosity includes all pore contents in this idealisation, even the portion occupied by band crystals. It is not a gas fraction, connected porosity or a measured microstructure. Actual voids, thermal dilation and compression of constituents are excluded. Conservation sets S(H₀−H) = collected mass/ρ. A sealed saturated column therefore also serves as a fixed-height control. Prescribing nonzero stroke into a sealed rigid system is incompatible.

The internal thermal quantity h in joules uses c = 2000 J/(kg K), L = 75000 J/kg and Tᵣ = 15 °C.

    C = (F+o+a+b)c
    h = C(T−Tᵣ) + L(lA+lB)

Treat each band independently at equilibrium, A at 22 °C and B at 30 °C. lA and lB are liquid subsets. For example h from 7C to 7C + La holds T at 22 °C and lA = (h−7C)/L. Between plateaux all A is liquid. At 30 °C the enthalpy interval is 15C + La to 15C + L(a+b). Outside those intervals subtract latent energy and divide by C. A temperature-only start exactly at a threshold selects the solid edge for that band. Enthalpy fixes subsequent partial states. The model ignores pressure shifts, nonideal mixing, fusion kinetics, polymorphism and supercooling. Cooling freezes only inventories still present. Carrier remains liquid. No uniform transition curve is reapplied to the original mass.

## Pressure and accessibility

Let z be permanent compressive strain, E the constrained modulus and P an applied gauge stress. Uniform total stress follows from frictionless walls, no axial inertia and zero body force.

    σ = E(e−z)                  frame stress in Pa
    p = P−σ                     pore pressure in Pa gauge
    ψ = EV(e−z)²/2              stored elastic energy in J
    Y = Y₀ + Yₛ(a−lA+b−lB)/(ρV)

Linear, small-strain kinematics with constant tangent modulus are test assumptions. The 20% absolute local strain cutoff bounds the experiment. It cannot certify the accuracy of linear theory near that bound. The frame persists with both bands fully liquid. The reference E is 50 kPa, viscosity η = 10⁷ Pa s, Y₀ = 1000 Pa and Yₛ = 10000 Pa. We let crystal volume affect yielding only. Positive overstress causes compressive set, with no reverse plasticity. A fully relaxing elastic network or irreversible damage would require different tests.

Use effective mobility M₀ = 2 × 10⁻¹² m²/(Pa s) in the reference coordinate. An ordinary Darcy interpretation would involve permeability divided by viscosity. We absorb coordinate and connectivity assumptions into the test law. We cannot identify those factors individually. Let r = (o+lA+lB)/[ρV(1−f)]. M = M₀ r² in Reference. FixedMobility uses M₀ wherever liquid exists. Either law blocks an entirely dry layer. With positive M₀, either law gives a positive layer mobility at any positive liquid inventory. In NoPath, M₀ is zero even when liquid is present. The private helper `mobile()` in [ConfinedBed](../../engine/core/src/main/java/org/gastronomica/ConfinedBed.java) counts liquid mass o + lA + lB in kg, independent of conductance. Real percolation, trapped oil and capillary thresholds require separate measurements.

For two adjacent layers, series conductance G = S / [d/(2Mᵢ) + d/(2Mⱼ)] has units m³/(Pa s). Zero M gives zero G. The base uses G₀ = S / [d/(2M₀,local)+R] with an optional filter resistance R in Pa s/m. R = 0 in named cases. The insulated top is impermeable. A positive face flux is downward. Index i denotes the lower face of layer i.

    Qᵢ = Gᵢ(pᵢ−pᵢ₋₁)           i > 0
    Q₀ = G₀ max(0,p₀)          open receiver at ambient
    Q₀ = 0                    sealed
    Δeᵢ = Δt (Qᵢ−Qᵢ₊₁)/V

Displacement mode specifies v > 0 and chooses P = σ₀ + Sv/G₀. This requires a connected outlet and a compressive force. The synthetic actuator limit 2 MPa was added **after** an excessive-pressure test, recorded in [failures](Verification.md). Above it the step rejects. This is an apparatus limit, not a pressure clamp or a material qualification. Negative gauge pressure can occur in a sealed region. We reject absolute pressure ≤ 0 with ambient 101325 Pa before flux, before set and at commit. Cavitation could occur earlier. This model does not solve it.

## One time step

1. Compute pairwise heat transfers from current geometry. Half-thickness resistances in series give Gᵀ = S / [dxᵢ/(2k) + dxⱼ/(2k)], k = 0.4 W/(m K). The lower bath replaces the second term by 1/hᵦ, with hᵦ = 120 W/(m² K). Zero bath conductance is insulated. Exchange Δt Gᵀ ΔT once per face. Require Δt ΣGᵀ ≤ C locally. Invert h.
2. Freeze all mobilities and stresses on that state. Demand ΔV = Q Δt on each face. Check total simultaneous outgoing mass ≤ donor liquid mass, including two-way competition. Demand exceeding inventory rejects the step. Upwind debit by proportions o:lA:lB and credit once to the neighbour or collector. Transport c(T−Tᵣ) per kg plus L for molten A and B. The mixture in each layer is perfectly mixed before transfer. There is no claim of molecular provenance. Local species roundoff is carried in three low parts with the restart. An isolated external debit below source precision refuses. Very small internal transfers still face finite arithmetic resolution.
3. Update compression from net reference volumes. At each internal face split ΔV Δp equally between adjacent layers. Assign all base pressure loss, including any filter loss, to the bed. Subtract EV(Δe)²/2 in each layer to obtain hydraulic heat. Equal splitting is a heat-deposition assumption, not a resolved dissipation profile. Invert h again.
4. At fixed e and frozen Y integrate ż = max(σ−Y,0)/η over the step. The increment is max(σ−Y,0)/E times [1−exp(−EΔt/η)]. Infinite viscosity selects the elastic control. Add the drop in ψ as heat, then invert. A thermal change in Y affects the next substep. This is first-order splitting.
5. Audit scratch arrays. Commit state and ledgers only after passing all checks. [Protocol](Protocol.md) gives the limits. The collector owns outgoing composition and cumulative enthalpy. There is no downstream heating or return. A controlled sink at ambient is distinct from the [rising receiver](receiver/README.md), which is tested separately.

## Derivation of the energy budget

Over a transport step the frame stores σVΔe + EV(Δe)²/2 before set. By telescoping face transfers, Σ pᵢVΔeᵢ = Σ Δp ΔV, including the outlet against zero gauge. Since σ + p = P, the total work PΔVout pays both elastic storage and heat. This uses ambient as a common mechanical reference. Thermal enthalpy excludes additional gauge flow work because this pressure work is already in the mechanical budget. A real open press with line storage, pressure-dependent enthalpy or delayed heat transfer requires another boundary account.

The Cauchy inequality gives (Σ signed ΔV)² ≤ (Δt ΣG)(Σ Δp ΔV) over active incident faces. With E Δt ΣG ≤ V, the quadratic storage term consumes at most half of the local unshared loss, establishing nonnegative hydraulic heating under the chosen partition. Each accepted step checks the sign directly. Yield relaxation only consumes stored energy.

    piston work = elastic storage + hydraulic heat + set heat
    Σ h + Σ ψ + exported thermal enthalpy = starting energy + bath heat + piston work

Cumulative heat can be negative relative to the chosen reference. Each extensive quantity appears once. The collector has no momentum state or surface area in this quasi-static problem.

## Independent limits and histories

With constant M, purely elastic frame and step P, ∂p/∂t = EM ∂²p/∂x² in the original coordinate. Thus EM has units m²/s. For zero base pressure, zero upper flux and uniform initial P, mean degree of settlement U obeys

    U = 1 − mean(p)/P = 1 − Σ 2 exp(−b² EM t/H₀²)/b²
    b = (j+1/2)π, j = 0,1,...

The [finite filter](Filter.md) changes this spectrum. Pressure identifies a timescale H₀²/(EM) and boundary ratio H₀/(MR). Without independent length and boundary information these groups can confound changes in apparatus and material. The displacement amplitude P/E adds information. Viscosity and permeability remain confounded at fixed ratio.

Restore uses a versioned big-endian record of 285 + 80N bytes. Material, initial geometry and temperature, time, count, last load, all three cumulative outlets, energy accounts, and layer o,a,b,h,e,z, last rate and compensation terms are saved. Temperature, pressure, liquid masses and yield are reconstructed from those values. The trailing SHA-256 detects accidental changes. It does not authenticate input. Future commands and their timing belong to the experiment plan. A recorded layer sample or diagram cannot substitute for this state.
