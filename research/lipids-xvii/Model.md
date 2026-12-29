# How long can a finite charge carry a load?

[Core](../../engine/core/src/main/java/org/gastronomica/Bridge.java) · [Tests](lab/DoseChecks.java) · [Measurement plan](Protocol.md) · [Limits](Verification.md)

## Three problems, three sources of work

The moving **bridge** starts under a closing load. Work comes only from descent. The [entry study](entry/README.md) has a moving contact line in a rigid slit and can produce negative gauge force. The [source test](source/README.md) imposes a resistive wall above a fully primed fixed gap and accounts for stored pressure energy. No trajectories are spliced. End states are incompatible without additional measurements. In particular a positive squeezed-film pressure does not supply the work to open a gap.

### Finite bridge

All quantities SI, temperatures in °C, differences in K. R = 10 mm. A guided rigid flat circular lid closes without tilt or inertia from h₀ onto stops at d. A centred incompressible connected charge V already spans the height. No inlet. Dry annulus outside, vented gauge zero at the front. Gravity enters only through the specified scalar closing force F ≥ 0, with a reaction equal to F when the stops carry it. Approximate parallel plates, thin geometry, negligible radial diffusion of heat and no radial temperature variation. Upper and lower liquid contacts no slip away from the unresolved edge. Use the constant-volume and constant-area [Stefan squeeze limits](https://doi.org/10.1007/s10973-025-14522-z) in sequence.

Wetted radius a = min(R, √(V/πh)), area A = πa², remaining volume v = min(V, πR²h). V−v enters a zero-backpressure calorimetric collector. The front radius follows inventory, with no resolved contact angle. There is no supply starvation via a negative volume. If V < πR²d, nothing ever reaches the edge. At equality the front just reaches it. A dry branch is defined only at the stops. No suction, cavitation, opening, elastic body, supply, sliding, meniscus, gas drag or solid heat transfer via the ideal stops. The gap remains liquid-filled on the wet patch after support ends.

Let x = z/h measure relative height. Define w = 1/μ(x), b = ∫xw dx/∫w dx, m = ∫(x−b)²w dx, K = h³m with integrals from 0 to 1. Piecewise constant cell viscosity. Integration of the shear equation with no slip gives shape u*(x) = ∫₀ˣ(b−s)w(s) ds and ∫u*dx = m. The radial flux per circumference length is −K ∂p/∂r = rU/2 with U = −dh/dt. Thus

    p(r) = U(a²−r²)/(4K) = 2F(1−r²/a²)/A
    F = πa⁴U/(8K),      U = 8πF K/A².

Force here is the liquid load and falls to zero at contact. At fixed F and wetted radius viscosity changes speed, leaving pressure invariant. At fixed speed the force is inversely proportional to mobility. The two experiments answer different questions. Shear rates vary over radius and height and vanish at the neutral plane. A zero load gives rest. Event handling integrates constant m over each substep. With q=4 during filling and q=2 during overflow, h′/h = (1+q U Δt/h)^(−1/q). Invert for the time to reach V/(πR²) or d, split the step there, recompute and continue. Events are not rounded to a movie frame or observation. For constant μ the time increments are

    before the edge   3μV² (h_end⁻⁴ − h_start⁻⁴)/(8πF)
    after the edge    3πμR⁴ (h_end⁻² − h_start⁻²)/(4F).

No finite time to a zero gap under the latter law. The positive stop is apparatus geometry. All contact durations depend on this definition.

### Temperature and outflow

For each layer i use exact integrals fᵢ = ∫ᵢu* dx/m and eᵢ = ∫ᵢ(x−b)²w dx/m. Each partition sums to one. At the full rim (v−v′)fᵢ leaves with the old layer's enthalpy. Radial divergence induces a vertical volume transfer in moving coordinates across interior face j, positive upward,

    Bⱼ = S (j/N − Σᵢ<ⱼ fᵢ)
    S = ∫ A U dt = V log(h/h′) while expanding, or v−v′ when full.

After the edge, Bⱼ−Bⱼ₊₁ minus exported volume gives (v′−v)/N in each cell. During expansion a locally planar edge and a sheared interior cannot advance uniformly at every height. **Closure**. Return −Bⱼ at the rim to maintain each volume V/N, donor temperature separately for each direction. This is a prescribed counterflow that exchanges heat even at zero net vertical transfer. It can artificially mix depth layers. It does not solve a dynamic contact line. All outgoing transfers counted against each original donor. A deficit rejects the calculation. Work F(h−h′) enters once as viscous heat partitioned by eᵢ. No stored pressure energy in this incompressible limit.

Conduction is backward Euler at the new gap and area, equal finite volumes, half-cell boundary resistances. Bath flux density = (Tbase−T₀)/(Rbase + h/(2Nk)). The lid has a single temperature and finite capacity. Solve relative to the bath to preserve uniform rest at a property endpoint. Heat entering through the base plus work equals the change of liquid and lid sensible energy plus collector energy with 0 °C reference. Piecewise fixed interventions, first-order splitting. No phase enthalpy in this all-liquid system. No radial T calculation, pressure-volume storage, surface-energy term or collector cooling.

Numerical screens include h₀/a₀ ≤ 0.05, ρUh/min μ_knots < 0.05 (a conservative small-inertia screen for this aspect regime), rejection of negative donor balance, and absolute 10⁻⁸ J budget rejection. These are operational limits, not measured thresholds. Temperature use is restricted to the curve interval. The assumed Newtonian law extends outside the measured shear range even at low shear. Always inspect the reported peak and the empirical range.

### Why the surface matters

For illustration, a surface tension of 0.03 N/m at 200 µm gives a transverse pressure scale 2γ/h = 300 Pa before cosine factors. The initial closing pressure peaks near 51 Pa. Neglect of edge traction could even change the load direction. No result here licenses application to a free oil drop on steel. Test the pressure boundary and edge shape before extending this instrument.

### Separate phase experiment

[Contact.java](Contact.java) uses the existing [PhaseCell calibration assumptions and kinetics](../lipids-ix/phase/README.md) on 1 g of the A proxy, initially 10 °C. Bath at 35, 10 and 35 °C for 60 s each. Area π(0.01 m)². No exchange of mass. A static thermal resistance with negligible storage and prescribed occupation replaces the moving apparatus. In an 80 µm gap take air 0.0264 and liquid 0.15 W/(m K) as in [XVI](../lipids-xvi/thermal/paths.py). Parallel heat paths at fixed area have U of 330, 1102.5 or 1875 W/(m² K) for air, half liquid and all liquid. Two hypothetical solid contacts bracket these at 1000 and 3000 W/(m² K) relative to full liquid. These controls use the old proxy's 10–35 °C domain. No viscosity curve is shared with the 35–65 °C experiment. Internal production, access to the gap and phase conversion in an escaping stream would require an additional conservative interface.
