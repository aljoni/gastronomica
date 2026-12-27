# Energy, leakage and motion during a short release

[Study](README.md) · [Core solver](../../engine/core/src/main/java/org/gastronomica/ThermoAssembly.java) · [Test fixtures](../../engine/core/src/test/java/org/gastronomica/ThermoAssemblyTest.java) · [Separate radial benchmark](#an-independent-test-of-changing-radius)

**What can an inherited gas inventory do while its confinement, temperature and mass change?** The experiment starts a mechanical clock at a specified age of the [annular thermal control](../vi/Model.md). Pressure moves the material, motion changes gas volume, and gas exchanges heat with a finite amount of that material. Motion, contact and failed connections also change the possible routes for gas. The release lasts 10 ms. Its endpoint never becomes a later thermal initial condition.

## Which material moves and which material supplies heat?

The adapter uses the [Phase VII partition](../vii/Model.md) unchanged. Each positive slit splits a cell in two. Half the condensed mass and half the setting moment go to each side. Adjacent solid intervals in one ring move as one rigid piece until the next slit. Each piece has its own mass, displacement and velocity. The gas in the split cell, including residual pore gas, enters one chamber at its source temperature and volume. Unsplit cells keep their gas passive. Changes to the other stored energies of the parent, including the energy of the old constraints, are excluded. There is no initial velocity or transfer of preload into the new bonds.

A read-only accessor in [AnnularBody](../../engine/core/src/main/java/org/gastronomica/AnnularBody.java) returns the condensed heat capacity of the split cell. [Batch](../../engine/core/src/main/java/org/gastronomica/Batch.java) sums each non-water pool times its specific heat, liquid water times its specific heat, and any ice times its specific heat. The hot source has no ice. A single thermal node represents the two material halves together. Each split cell contributes its heat capacity once, even when its halves move independently. The wall here means the condensed material bordering a gas pocket. The cooking vessel supplies no additional heat during release. There is no external oven heat flux in this interval. Incoming gas carries enthalpy.

Whole-cell participation and two well-mixed temperatures per split cell are assumptions. Thermal penetration, variation within a half-cell, heating of unsplit cells and changes in setting remain unresolved. The two faces exchange heat over the full initial two-sided annular area even if the pressure-bearing fraction is reduced. That choice varies pressure coupling independently of heat conductance. It can overstate heat supply if very little of either face remains in contact with gas.

## Gas state and timing

Use SI quantities and temperatures in kelvin in the gas law. Lowercase c denotes degrees Celsius. Subscripts a and v denote dry air and water vapour. For one chamber let

    R = 287.05 m_a + 461.5 m_v                         J/K
    C = (1006 − 287.05) m_a + (1735 − 461.5) m_v       J/K
    γ = 1 + R/C
    p = R T/V                                          Pa absolute
    h_a(c) = 1006 c                                    J/kg
    h_v(c) = 2674400 + 1735 (c − 100)                  J/kg
    U = m_a h_a + m_v h_v − R T                        J

This uses the same [energy reference](../../engine/core/src/main/java/org/gastronomica/PoreBalance.java) as the parent. The vapour inventory carries the latent enthalpy offset. Species remain in the gas phase until transported. There is no independent steam source, evaporation, condensation or latent heat release in this short branch. Supersaturation is possible. A temperature below a plausible dew point is a warning about the phase assumption.

Each step of duration Δt has four operations. First exchange gas between connected neighbours at fixed volume. Then apply any external vent at that same geometry. Third exchange sensible heat with the bordering material. Finally solve pressure, motion and contact together during an insulated stroke, and test ligament failure at the endpoint. The next transport step sees that new geometry and damage. The stored gate fields refer to the last transport operation. They start at zero. A break and the first resulting outflow can appear one step apart.

### Internal exchange and boundary flow

A neighbouring pair can exchange only while its slit intervals overlap by more than the inherited port blockage allowance. The order is fixed by the projected port list. For one active pair or one vent, prescribe the **pressure difference** after exchange as its old value times exp(−λ Δt). Internal λ is the pair exchange rate. External λ is the vent rate times the current gate. The rates in [SealStudy](SealStudy.java) are sensitivity parameters. The solver infers the mass and enthalpy transfer needed to attain that difference. It omits resolved nozzle velocities and choking.

For a well-mixed donor discharging without heat input at fixed volume, species leave in donor mass fractions and carry instantaneous enthalpy. The energy equation gives T′/T = (m′/m)^(γ−1). Let q be the fractional decrease of donor pressure and f the fraction of each species leaving. Then

    f = 1 − (1 − q)^(1/γ)
    T′ = T (1 − q)^((γ−1)/γ)
    mean discharge temperature = T q/(γ f)                 f > 0

The mean integrates the changing donor temperature over the expelled mass. The outgoing enthalpy uses that temperature with the species references above. For transfer from donor d to receiver b, the incoming energy and new composition give

    C_b′ = C_b + f C_d
    R_b′ = R_b + f R_d
    C_b′ T_b′ = C_b T_b + q C_d T_d

Solve for q so that p_d(1−q) − R_b′ T_b′/V_b equals the target pressure difference. The donor's species offsets enter the receiver with its new species masses. Net internal transfer cancels exactly in the continuous equations. The pair solver uses safeguarded Newton iteration with a pressure tolerance of 10⁻¹³ times the donor pressure. Pair order on a network and splitting from the mechanical solve remain discretisation choices.

For discharge to the atmosphere, the receiving pressure is fixed at 101325 Pa. For reverse flow admit dry air at the supplied ambient temperature T_e. The positive root for incoming mass x satisfies

    p_target V (C + x C_va) = (R + 287.05 x) (C T + 1006 x T_e)
    C_va = 1006 − 287.05

This allows both filling and discharge. Net air transfer can be small even when both are substantial. Escaped air, escaped vapour and dry intake are metered separately. Only internal transfers enter the traffic counter.

### How a seal can be lost or regained

At the beginning of the step a slit runs from the top of its lower piece L to the bottom of its upper piece U, with open length g = U − L. The free level z is the lower of the neighbouring ring tops. The axis has only the outward neighbour. On the outside of the last ring, use the rim. For blockage allowance b and positive g,

    direct exposure e = max(0, U − max(L,z) − b) / g
    damaged route d = D max(0, g − b) / g
    gate = max(e,d)

D becomes one if at least one side has a nonempty set of initial shear bonds from this upper piece through the top of its ring and **all** those bonds on that same side have failed. An intact bond farther up that flank blocks the proposed path. An initially absent interface alone cannot trigger this damage rule. An open path along a fully failed flank is a hypothesis. Actual crack aperture, tortuosity, gas seals in the surrounding material and the order in which a real crack advances are unknown.

Contact or an aperture no larger than b shuts both routes. Reopening can restore conductance. Ruptured bonds never heal. The exposure-only control sets d to zero. The permanently vented control has unit gate everywhere, even at contact, as if a separate port existed in the residual volume. A zero vent rate prevents all external flow whatever the gate. A positive gate alone gives neither the flow direction nor the magnitude.

### Finite heat transfer

Let C_w be the material heat capacity and S the combined two-face heat-transfer area. At constant volume the gas receives

    B = 1/C + 1/C_w
    Q = (T_w − T) [1 − exp(−h S B Δt)] / B
    T′ = T + Q/C
    T_w′ = T_w − Q/C_w

This is the exact two-temperature relaxation for fixed capacities and film coefficient h. It can reverse when compressed gas is hotter than the material. Its maximum magnitude is the heat needed to reach a common temperature. The first stroke of a closed chamber initially at a common temperature is insulated. Heat driven by that stroke enters the next step.

## Motion, pressure area and damage

For initial annular area S₀ and chosen pressure fraction α, the opposed piston area A = α S₀. Define the dead volume from the actual launch inventory. At any time

    V = V_initial − A g_initial + A max(0,g)
    T′ = T (V/V′)^(γ−1)
    p′ = p (V/V′)^γ
    F_upper = A (p′ − p_atm) + contact
    F_lower = −F_upper

For an open slit A is the derivative of volume with respect to gap. Partial pressure area changes both force and volume compliance. Leakage changes pressure by changing gas mass and energy. The solver keeps the same projected area for any residual pressure or suction, including after a rupture. Loss of sealed area as a continuous moving front remains unresolved. The zero-area control retains the contact constraint.

The solver applies backward Euler to each solid's momentum and position. Gravity, upward unilateral floor forces and paired tractions are explicit in the balance. The bottom and each gap must remain nonnegative. A compressive reaction may act only at zero clearance. There is no hold-down, ceiling, motion stop at the rim or prescribed height. An optional mounted laboratory coupon has a metered external reaction. No such mount is used for the annular releases.

For a pair with free endpoint gap g* and H = Δt²(1/m_lower + 1/m_upper), solve g′ = g* + H F_upper. The unconstrained pressure decreases monotonically with g′. A safeguarded Newton solve supplies the open root, or a contact multiplier enforces zero gap. Iterate bonds, pistons and floor until no force changes by more than 10⁻¹⁰ N in a sweep. The per-piece residual and the pressure inferred from the applied force after removing contact provide separate checks. The pressure change during the fixed-volume operations is a third diagnostic. None alone tests temporal convergence.

Shear bonds retain [Phase VII's reference area, setting-weighted stiffness and strength test](../vii/Model.md). Each spring transmits opposite forces k Δu. Test the end-of-step traction k |Δu|/S_b against the specified limit on the initial overlap area S_b. The force acts throughout that step. Exceeding the limit permanently removes the spring, recording ½ k Δu² as fracture loss. There is no restitution or energy kick. Large slip, newly adjacent material, progressive cracking inside a rigid interval and plastic flow are unresolved. [Individual bond records](FractureLog.java) retain the prior and final demand and the step of first failure, including ties. A common total count alone cannot establish a common sequence.

## What balances

The following are increments over a release. Positive H_in denotes net incoming enthalpy. Atmospheric work and losses are positive out of the retained system.

    Δm_air = dry intake − dry escape
    Δm_vapour = −vapour escape
    ΔP_solid = floor impulse + mount impulse − M_solid g_gravity Δt_total
    W_gauge = Σ (p′ − p_atm) ΔV
    W_atm = Σ p_atm ΔV
    E_quad = Σ [C (T_before_stroke − T_after_stroke) − p′ ΔV]
    ΔE_mech = W_gauge − losses
    ΔU_gas = Q + H_in − W_gauge − W_atm − E_quad
    ΔE_wall = −Q
    Δ(E_mech + U_gas + E_wall) = H_in − W_atm − E_quad − losses

Mechanical energy includes translational kinetic energy, gravity relative to launch and intact elastic storage. Losses comprise fracture, positive contact reaction times prior clearance, and the backward Euler terms ½ Σm(Δv)² + ½ Σk(Δrelative displacement)². The separate work discrepancy E_quad compares the exact insulated gas work with endpoint pressure times volume change. The latter drives the solids. Both numerical terms need refinement checks. None of the losses is returned as heat.

The gas is treated as inertialess in the axial balance. The assumed radial ports carry zero net axial momentum in the laboratory frame. Rotational symmetry cancels the resultant horizontal jet force. Neither assumption supplies an axial recoil prediction for an oblique jet. Two omission scales use u = max(|v_lower|, |v_upper|). The flow scale sums |Δm_external| u before each exchange. The instantaneous gas scale sums m_gas u over current pockets. Both are in N s. Compare them with accumulated support impulse. They measure possible co-motion at solid speeds and do not bound unknown jet speeds, gas kinetic energy or momentum introduced by asymmetric vents.

[Core checkpoints](../../engine/core/src/main/java/org/gastronomica/KitchenWire.java) preserve the state, laws and meters with a distinct THA1 format and checksum. Every advance uses a caller-supplied boundary or the documented default. Supply the same subsequent boundaries and intervals on replay. The ordered release is deterministic. Substep, contact or iteration failures reject the entire requested interval. The separate [Phase VII kitchen replay](../vii/Restart.md) retains its original model. This branch has no conversion back into a baking state.

## An independent test of changing radius

The annular release holds each radius at the value reached by the thermal calculation. It therefore omits lateral inertia, changes in pressure area, hoop strain and radial work. Even free material above the rim retains this idealisation. [CompliantChamber](../../engine/core/src/main/java/org/gastronomica/CompliantChamber.java) isolates the effect in a closed cylinder with one axial and one radial degree of freedom. The quantities below are **dimensionless**. This fixture has no food fit, cooking vessel, heat supply, leaks, fracture, damping or gravity.

Scale radius r and height z by their starting values, pressure by atmospheric pressure, and energy by atmospheric pressure times initial volume. Scale time to make the axial inertia one. A prime now denotes a time derivative. With pressure ratio P at launch and γ = 1006/(1006−287.05),

    v = r² z                         q = P v^(−γ) − 1
    z″ = q r² − k_z (z−1)
    M_r r″ = 2 q r z − k_r (r−1)
    W(v) = P [1 − v^(1−γ)]/(γ−1) − (v−1)
    W(v) = ½ [z′² + M_r r′² + k_z (z−1)² + k_r (r−1)²]

Both forces use the gradient of v. [RadialBench](RadialBench.java) advances from rest by velocity Verlet. The first axial turning point is bracketed by a sign change in z′ and located by bisection within the last step. Separate trapezoid integrals of q r² dz and 2 q r z dr check the analytic work. A third integral of q dz asks what one would infer by ignoring the changing area along the same trajectory.

For k_z = 1 and k_r = M_r = 2 the equations preserve r = z. The radial work must be twice the axial work. Choose a manufactured first turn s = 1.1 and determine P from W(s³) = 1.5(s−1)². This gives P ≈ 1.28047052. Holding r = 1 at that same launch pressure gives the independent positive-stroke root of W(z) = ½(z−1)². Doubling radial stiffness breaks the symmetry. At the first axial turn that wall still has inward velocity and kinetic energy.

The [21 trials](reference/radial.csv) halve Δt from 1/16 through 1/1024. The finest symmetric run gives r = z ≈ 1.100000 and pressure area 1.210000. The fixed-radius run gives z ≈ 1.222282. Net work in the symmetric cylinder divides into 0.010000 radial and 0.005000 axial. Ignoring the changing area on this same stroke gives 0.005198 axial, about 3.95% high. The late negative gauge pressure acts over a larger area. This example illustrates why an axial force correction alone cannot account for radial freedom. The ratios cannot be transferred to the annular release without a measured radial material law and moving contact geometry.
