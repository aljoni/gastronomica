# Shared liquid pathways · governing equations and limits

## Exact pressure benchmark

Begin with three equal compliant stores A, B, C at the same height. Each has 1 kg capacity and a linear gauge-pressure scale of 100 Pa per kg. Both branches connect to C. C alone discharges to a one-way sink. Conductance G = 0.001 kg/(Pa s) in each branch. Outlet conductance q G. The two feeds initially hold 0.8 and 0.04 kg at 90 and 55 °C. C is empty. All three mix at each accepted step. An outlet parcel carries its source weights and sensible heat at the **start** of the transfer. No externally added heat.

With unit mobility, masses x, y and z in A, B and C and reduced time τ=0.1 t, the difference mode (x−y)/2 decays as exp(−τ). The average u=(x+y)/2 obeys

    du/dτ = z−u
    dz/dτ = 2u−(2+q)z
    roots = [−(3+q) ± √((3+q)²−4q)]/2

The [continuous reference](fork-check.py) composes these modes on either side of each obstruction. The [discrete test](ForkIV.java) covers open, 5% open, sealed, fully blocked at 10 s and reopened at 40 s, and a single contributing branch. B first feeds the empty store. C then sends oil back into B. In the open case the cumulative reverse transfer to B reaches 103.79 g at the finest step. Forward and reverse totals are gross throughput. They are not unique particles. No liquid crosses a sealed outlet. For open paths the maximum absolute sampled mass error decreases from 13.675 g at Δt=1 s through 6.589, 3.232 and 1.601 to 0.797 g at 1/16 s. This first-order reference is an apparatus test, far larger than the specimen wells.

## Core network

[LiquidCircuit](../../engine/core/src/main/java/org/gastronomica/LiquidCircuit.java) accepts a graph, mass capacities c, pressures at capacity P, elevations z, density ρ, conductances G and gate fractions g. All quantities use SI. Let f=m/c, p=P f, Φ=p+ρ g₀ z, g₀=9.80665 m/s². Storage is a linear elastic compliance, open at zero charge. A link selects the higher potential side as donor. Except in the linear benchmark, use

    Δm = Δt G g f_donor (1−f_recipient) |Φ_donor−Φ_recipient|
    U_i = P_i m_i²/(2 ρ c_i) + m_i g₀ z_i

The sink has zero potential and no saturation and cannot feed the circuit. This mobility is a trial product of accessible charge and receiving space. It is an assumption, not a relative permeability measurement. Every edge uses the same pre-transfer state. The transported fraction Δm/m multiplies every extensive donor inventory using upwind complete mixing. Signed edge weights permit return without negative material. Refuse an invalid configuration, overdraw, excess capacity, nonfinite result or unsafe thermal or mechanical step.

The drop in stored work is the sum of Δm |ΔΦ|/ρ less the quadratic correction Σ P(δm)²/(2ρc) for the simultaneous **net** nodal updates. The sink exits at the datum. Dissipation leaves to an external mechanical bath. It is never also counted as sensible heat. Pumping, shear heating and gas compression beyond this linear store have no separate representation.

**Negative result.** Mechanical loss ≥0 is insufficient. Two level 1 kg stores at 0.8 and 0.2 kg in the linear test exchange 0.48 kg at Δt=8 s under 0.001 kg/(Pa s) and 100 Pa/kg. This gives 0.32 and 0.68 kg, an artificial reversal with positive dissipation. The final solver refuses it. For the active frozen conductances including mobility, limit Δt (Pᵢ/cᵢ) Σ G_eff to ½ at every node. A row-disc bound on the scaled pressure Laplacian then gives a maximum eigenvalue times Δt ≤1. This prevents negative explicit amplification of those frozen linear modes. It cannot certify nonlinear front resolution. Check convergence separately. The largest factor among the 42 hot cases was 0.07752.

## Fixed hot specimen with a compliant internal plumbing analogue

[HotBed](HotBed.java) reuses the [III material register](../lipids-iii/README.md) and specifies a different start. Take a 120 × 80 × 80 mm supported array at 55 °C with 768 initial 1 g cells. Indices are zero based, x varies fastest, z increases upwards. The dispersed deposits obey (x+3y+5z) mod 8 = 0. Cap and base use the upper or lower layer. The seam is a plane y=3, with different composition. Refinement subdivides the same boundaries. The thin control halves height **and mass** at the original footprint.

All lipid is already liquid under the declared starting assumption. Water remains immobile and dry matter stays fixed. Initial retained lipid R has an imposed pressure supply P. This is a finite initial energy budget, not muscle stress inferred from temperature. Every site also owns an initially empty compliant mobile store. Before each hydraulic solve, transfer

    d = R [1−exp(−a Δt)] (1−f)
    U_retained = R(P/ρ + g₀ z)
    loss_charge = d [P−(p_before+p_after)/2]/ρ

The first fraction solves the access term at fixed receiving fraction. Time splitting error remains measurable. Pressure can suppress further admission. Material returning to the mobile store does not recrystallise or rebind. The fixed geometric tissue map and extra storage are an apparatus analogy. The local inventory can increase beyond original mass. There is no volume closure from real pore space, no common oil-water saturation, no evolving tissue shape, and no heat-induced muscle stress in this model.

**Thermal coupling.** Compute conduction along all six directions at the old temperature using shared face conductance A/(d₁/(2k₁)+d₂/(2k₂)). For a boundary replace the second resistance with 1/h. The current cell heat capacity is 4180 Wₘ + 2030 D + 2010(R+m) J/K for water mass Wₘ, dry mass D and lipid masses in kg. The cell and its local mobile store share a temperature. Five exterior faces exchange with air. A finite isothermal plate couples to the base, air and both wells. Each well exchanges 8 m (Tplate−Twell) watts with this plate, where m is its current kg. No heat capacity is attributed to an empty well. Follow the thermal step with local admission and the hydraulic step. Each transfer carries 2010 T J/kg relative to 0 °C. Mix using the updated local capacity and incoming and outgoing enthalpies. All admitted oil stays on the liquid sensible branch. Check specimen + plate + wells + exports against initial energy + integrated air heat. The downstream film is an independent finite plate, fed once per minute by the interval totals without backpressure. No dissolved protein, evaporation or exudate purification is implied.

### Parameter register

All new settings below are **design contrasts**. No statistical uncertainty, calibration or physical validation is claimed. The [literature constraints](Evidence.md) and [prior register](../lipids-iii/Beef.md) distinguish context from measured transfer.

| Inputs | Value, meaning and limits |
|---|---|
| Material | Initial density 1000 kg/m³, mobile density 900 kg/m³. Background lipid/water 0.0784/0.7023, enriched 0.724/0.199, seam 0.638/0.29 by mass. Remainder dry. k=0.45/0.23/0.26 W/(m K), respectively. III proxies held fixed. |
| Heat | Air and initial plate 90 °C. Alternative 60 °C air until 3600 s. Plate 1200 J/K with air coupling 3 W/K. Basal contact 60 or 15 or 240 W/(m² K). Exposed faces 14 W/(m² K). Fixed footprint, constant properties. |
| Hydraulic scales | Mobile capacity 240 kg per m³ of initial block, representing an added store. P=1200 Pa deliberately comparable with gravity across the block (about 706 Pa over 80 mm). a=0.0002/s retains the prior 5000 s access scale. Pore saturation data absent. |
| Interior edges | G=ρ K A/(μ L). L is centre separation, A the shared face. K=2×10⁻¹² m², μ=0.020 Pa s. Transverse factors 0, ¼, 1, 4 on x and y. Choices probe longitudinal versus lateral routes, with no empirical fibre axis. A sensitivity case substitutes a water permeability from B14, explicitly outside its evidence domain. |
| Exit and common stores | Every basal face connects to its left or right well at a datum 5 mm below the base. L includes the half cell and clearance. Each store c=8 g, tested at 2 and 32 g, P as above. Horizontal well link 2×10⁻⁸ kg/(Pa s) or disconnected. Each outlet 6×10⁻⁸ kg/(Pa s), tested at zero, ⅛ and 4×. At half-full nominal discharge is 18 mg/s, a 222 s turnover for a 4 g charge. These are independent apparatus controls. |
| Obstruction | West opening 0.02 for steps starting at 3600 ≤ t < 7200 s, otherwise 1. Both other initial conditions and all material laws are unchanged. |
| Viscosity alternatives | In constant-viscosity cases heat has no pathway back into hydraulic coefficients. In the alternate all links scale with exp[(T−90) ln(2)/35], T in °C from the mean of the two endpoints or a single outlet donor. Hypothetical factor of two from 55 to 90 °C. No low-temperature extrapolation or animal-tissue fit. |

### Provenance and resolution

The totals path carries current inventory and one enriched-class tracer in addition to physical mass, O(cells+edges) space. A selected 10 mm source region can be tracked with another passive scalar. In [TraceIV](TraceIV.java) the higher-recording option stores a signed donor fraction per edge and admission mass per cell per step. To query a well, give unit credit at its discharge, zero elsewhere, and zero remaining credit at the requested horizon. Traverse steps backwards. For a transfer with fraction f from d to r, add f(wᵣ−w_d) to d's pre-step weight using all post-step weights simultaneously. Attribute each injected amount using the resulting pre-transfer weight. This is a passive label query conditional on the realised flow, never a sensitivity derivative or an observed molecular path.

Memory is O(steps × (cells+edges)) in this implementation plus the output fields. Repeated cumulative queries cost quadratically in the number of sampled intervals at fixed output cadence. Do not use this mode blindly at high resolution. Future work should stream checkpoints with recomputation of short signed-edge windows and query only selected intervals and destinations. A final-only run has no adjoint tape. Reconstruction from its initial specification is required for arbitrary retrospective queries. Downstream the film conserves the coarser two well × two source classes plus starter. It cannot invert a single tray patch into 768 independent origin labels.

See [qualification and numerical contrasts](README.md) and [the receiver](Pan.md). A future moving mesh must transport the same extensive quantities along with interface work. Validate uniform motion with zero relative flux and close volume, mechanical and phase ledgers before identifying changing geometry with tissue deformation.
