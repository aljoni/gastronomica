# Axial release of a cellular material

This experiment asks what the inherited pressures could do in the first milliseconds if the original distributed resistance ceased to act. It is a mechanical branch at a specified instant. The old thermal calculation continues separately. This distinction matters because an experiment that lets unbalanced pressure act on released segments can generate fast motion even if its parent calculation predicts very little expansion.

## State transfer

[AxialAssembly](../../engine/core/src/main/java/org/gastronomica/AxialAssembly.java) is an application-independent Core component. The caller can supply a set of masses, interactions, chambers and constraints directly. The adapter from AnnularBody uses current radii and positive slits in a [Phase VI section](../vi/Model.md). Contiguous material makes one rigid axial piece. The two halves of a cell with an open slit each contribute half the condensed mass and setting moment. Each intervening chamber inherits that cell's entire gas inventory, temperature and volume, including its connected pore space. Gas in other cells remains passive. The active gas has no inertia in the momentum equation. Its small mass is accounted for separately from condensed mass. Kinetic energy here concerns condensed matter alone.

The bath, polar ring boundaries, thermal fields and condensed thicknesses are frozen during a release. Each original slit can close or reopen. Each segment can translate with independent velocity. No new slit can form inside a rigid segment. There is no constraint that a bottom piece must stay on the floor. The radial guides impose constant radii without doing axial work. There is no imposed axial wall attachment or ceiling. A piece can leave the range over which a seal or a radial guide could physically exist. Guide loads, radial equilibrium, local bending and hoop stresses remain unknown. Ring-integrated horizontal forces and moments about the centre cancel by ideal rotational symmetry. This says nothing about local moment transfer, non-axisymmetric peeling, torque or asymmetric cracks.

The operator releases Phase VI's local restraints without converting their stored energy into kinetic energy. Initial axial velocities and new bond preloads are zero. Earlier energy remains a constant accounting reference. We know neither the residual stress field nor the energy cost of a real release. The resulting motion is conditional on this change of model. It cannot determine the instant of failure in a continuously heated batter.

## Momentum, work and failure

Use SI units and upward-positive velocity. For condensed mass m and time increment h the update is

    m (v' − v) = h (−mg + floor + sum of paired tractions)
    u' = u + h v'                         g = 9.80665 m/s²
    0 ≤ floor ⟂ bottom' ≥ 0                0 ≤ contact ⟂ gap' ≥ 0

Here ⟂ means complementary, so the product vanishes. Pair forces act equally and oppositely. Base impulses are external. Sliding ring boundaries exert no vertical force except via declared bonds. No restitution is applied. For background on simultaneous impulse and contact calculations see [Stewart and Trinkle](https://www.cse.lehigh.edu/~trink/Papers/STicra00.pdf). Our axial equations omit friction cones, rotations and impact elasticity.

For an assumed bond, initial exposed interface area S = 2πr times the overlap of the **two material intervals**. The centre spacing L is half the sum of the adjacent radial widths. A test shear modulus G is multiplied by the lesser of the two mass-weighted setting indices. A bond of stiffness k = G S/L in N/m pulls its inner member upward with k(u_outer − u_inner). This is a small-slip, reference-area surrogate for a ligament, conditional on bonding. It can stretch far beyond its linear range. Visual overlap later in the test never creates a new bond. Relative slip divided by L estimates a mean engineering shear strain. Force/S gives nominal shear traction, with no stress concentrations. The unbonded arm removes this hypothesis. The test fixture also supports axial tension and compression with the same signed constitutive law. Axial coupon behaviour does not imply tensile continuity across real gas slits. An explicitly mounted coupon has an external reaction.

When absolute shear traction, or positive normal traction on a tensile coupon, exceeds the specified strength, remove the bond permanently at the end of the step and book its full ½kΔu² as lost mechanical energy. The bond was active during that step. Subsequent geometry and contacts use the broken topology. No arbitrary kick is applied. This is a brittle threshold sensitivity test, with no measured fracture energy, plasticity, debonding kinetics or healing. Broken counts can be timestep dependent. Opening a material path does not prove gas can pass through it.

## Gas law, routes and pressure timing

Absolute pressure p = (287.05 m_air + 461.5 m_vapour) T / V, T in K. Relative to atmospheric pressure p₀ = 101325 Pa the upper thrust is (p − p₀) A. A is the projected annular area times an imposed participating fraction, and

    V = (V_initial − A × initial_gap) + A × gap
    dV/dgap = A

The positive first term is a residual reservoir. Reducing A at fixed initial state changes volume compliance and force together. Zero area is a decoupling control. It still enforces nonpenetration. A projected annulus can sustain full pressure only if its enclosing contour seals and the gas pressure actually acts over it. Neither assumption follows from a revolved image. Suction persists on a receding or contacting face in the sealed model. It too needs a seal.

At the start of a substep an inherited port hypothesis allows exchange across adjacent rings when axial overlap of gas slits exceeds the 0.1 mm blockage allowance. The gas is mixed within each pocket. A two-pocket exchange at fixed volumes transfers Δ(mR) from high to low pressure equal to

    |p₁ − p₂| (1 − exp(−λ h)) / (T₁/V₁ + T₂/V₂).

Transfer species in donor mass proportions. Visit candidate pairs sequentially in fixed index order. A pressure difference decays exponentially for one isolated pair. The ordering is approximate on networks. A vent relaxes the difference from p₀ similarly at fixed volume. Outflow removes donor mixture and inflow supplies dry air at the bath temperature. The all-vent arm assumes independent leaks everywhere. The exposed arm requires a slit to project above the lower neighbouring free surface or the outer rim by more than the blockage allowance. At the axis there is only the outer neighbour. The rim gates exchange only. These are conditional tests of connectivity. No claim is made that a gas membrane persists after separation or that a crack inside a stack opens directly outdoors. No compressible jet, two-phase flow, phase equilibrium or gas momentum is solved.

Solve the mechanics and gas compression together after transport. For an opposed pair let g* be its end gap without its own force and H = h²(1/m₁ + 1/m₂). The end gap satisfies g' = g* + H F. Isothermal pressure yields a positive quadratic volume root, or zero gap with compressive contact. The insulated, isolated variant solves pV^γ = constant by monotone bisection, γ = 1 + ΣmR/ΣmCv. Heat capacities Cv are 1006 − 287.05 and 1735 − 461.5 J/(kg K). Supersaturation is possible when vapour cools. This is an ideal-gas limit. Iterate pair, bond and floor forces to a sweep change ≤10⁻¹⁰ N. Exceeding the budget rejects the whole advance. The 512-sweep probes are retained alongside 4096-sweep solves at the identical tolerance. No later gas redistribution precedes recording. The load check removes contact reaction before comparing the applied gauge pressure against the recorded pressure for A>0. The split-pressure diagnostic separately records the change during fixed-volume exchange. A small load residual cannot establish temporal convergence of that split.

## Energy diagnostics

Pressure work used by the integrator is Σ(p' − p₀)ΔV. It equals Δ(kinetic + gravity + elastic) plus losses. Backward Euler contributes ½Σm(Δv)² and ½Σk(Δrelative slip)², both nonnegative numerical losses. Unilateral reaction work lost is the positive stop force times the previous clearance. The lost stored energy at bond failure is additional. Mechanical losses are exported from the subsystem. The model does not reheat the food with them.

For gas, use the [Core enthalpy reference](../../engine/core/src/main/java/org/gastronomica/PoreBalance.java). Internal transfers cancel in the assembly sum. The cumulative heat required to maintain each isothermal bath follows by difference from ΔU + ∫p dV − net incoming enthalpy. The integral is (mR)T log(V'/V) following fixed-volume transport. For insulated isolated pockets it is −ΔU. Store separately the atmosphere work p₀ΔV and the difference between this integral and endpoint absolute pressure work. Thus

    ΔE_mechanical + ΔU_gas = Q_bath + H_net − W_atmosphere − quadrature − losses.

Bath heat is inferred, not a prediction of heat conduction. In particular it need not be available on a millisecond timescale. For an initial pressure ratio q=p/p₀, isolated gas expanding reversibly against p₀ until p=p₀ could supply the following ideal net work, before constraints on piston stroke.

    W_T = pV (ln q + 1/q − 1)
    W_S = pV [1 − q^((1−γ)/γ)]/(γ−1) − p₀V(q^(1/γ) − 1)

The first requires a heat source. The second uses stored gas energy. These are references for independent reservoirs, not general bounds for open systems. No energy is inferred from height alone.

## Geometry ledger

For each ring, the highest elevation is the sum of floor clearance, fixed condensed thickness and current gaps. Area-weighted change therefore separates basal translation from opening. The two swept-volume columns in paths.csv use the effective area at removal, where every ring originally has an opening. The audit divides by the bore area only for full coverage. The heaviest central piece has a stable material index throughout a single release. A bond path from it to an original basal piece is distinct from a path reaching an instantaneous cookware reaction. The latter permits upwards transmission at compressive contacts above 10⁻⁸ N. Neither graph proves the strength of real material. The mass-above-rim proxy assumes uniform density along each rigid interval. Forces, bond paths, thickness, height and motion remain separate observables.
