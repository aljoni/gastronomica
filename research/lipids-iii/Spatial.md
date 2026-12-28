# The three-dimensional fixture · predeclared model

A multi-hour roasting reference is the goal. Begin with a structured, nondeforming specimen held above a collecting plate. Choose a real three-dimensional temperature solve over a Cartesian brick. Slabs conceal lateral bypass, axisymmetry smears inclusions into rings, a 2D extrusion repeats a drainage path. First resolve all six neighbours with one shared face conductance. Retain the simpler geometries as limiting tests. Regions represent **prescribed compositions**. Nominal heat properties do not describe evolving porosity. Do not interpret voxel settings as histology.

## Control volumes

Write F for each cell's original lipid mass and w for its remaining water. Use the versioned heating table s(T), q(T) in mass fraction and J/kg lipid. Let S=F s(T), B=trapped liquid, M=mobile liquid, R=exported oil. Set q* to the fully liquid value. The donor enthalpy relative to fully liquid lipid and liquid water at 0 °C is

    U = [Cfixed + (S+B+M) cf + w cw] T + F [q(T)−q*].

Only liquid leaves. The original high-melting population stays until heated. A parcel leaving at T carries cf T or cw T per kilogram. A separate fully molten datum avoids charging fusion twice. This fractionation limit fails if solids or emulsions are carried with the oil. No subcooling or inverting a melting curve to simulate crystallisation. Reject cooling through unresolved transitions. The plate, separated receiver contents and all donors participate in the energy ledger.

For a face of area A shared by cubes of spacing d, G=A/(d/(2k₁)+d/(2k₂)) W/K. A boundary substitutes 1/h for the second half-cell. One explicit flux G Δt (T₂−T₁) goes to both cells with opposite signs. Check each sum of conductances times step against its current sensible capacity. Invert piecewise enthalpy exactly within a segment. The finite plate is isothermal with capacity Cp and exchange to the oven. Its temperature is a state. A prescribed plate is an independent control, with its compensating heat accounted externally. No moving contact is inferred.

## Release mechanisms to compare

Use a removable control layer of ideal vertical conduits, individually associated with each cell, maintaining thermal contact with the source until exit. These are parallel experimental paths without lateral lipid mixing, not an anatomical reconstruction. For a mobile volume V=M/ρ spread over length L and effective accessible fraction φ, Aactive=V/(φL). For free gravity head ρgL and no imposed back pressure, Darcy flow gives the first-order rate b=Kρg/(μφL). Tapering active area is a closure, with a separate path per origin and no fixed plumbing footprint. The model cannot locate individual droplets inside a conduit. Use path lengths from the cell centre to a common outlet below the bed. No wetting threshold, pore compression or pump. External work is zero. The potential drop of each released parcel is dissipated to an external load. A fall path and heat loss in flight are unresolved. A zero K blocks the outlet even with mobile liquid present.

The independent access rate a is a hypothetical transport control. Test closed access, constant access and a prescribed delay. Use exact first-order fractional steps for B→M and then M→R over Δt. Any early release bias from sequential updates must be checked by timestep refinement. An independent water bleed into a separate cup is an experimental perturbation only. Track retained water, oil, fixed solids, exported water, exported oil and enthalpy cumulatively by source. Collect the sensible heat in two perfectly mixed **separate** receivers. No physical separation efficiency or evaporation is assumed known.

## Alternatives before higher fidelity

A moving-boundary calculation needs deformation, storage fractions, stress, density evolution and both aqueous and lipid driving pressures. An arbitrary Lagrangian–Eulerian mesh needs a discrete geometric conservation test. Test an affine stretch with zero material loss and exact remap before coupling. Adaptive octrees require refluxing across level changes and conservative restriction of each origin and enthalpy. A porous Darcy mixture needs relative permeability, a phase pressure relation, connected void storage and independently measured aqueous shrinkage effects. A volume-of-fluid exterior would additionally require advancing and receding contact laws, interfacial tension, slip or other contact-line regularisation and spatial refinement. No mesh refinement can identify those missing closures. The axisymmetric and one-dimensional prior research remains available unchanged.

A genuine 3D **conduction** field plus local phase states, directed drainage and a mixed receiver is a smaller claim than a resolved 3D multiphase roast. A reconstructed view can never promote it to the latter.

## Deviations and negative results

In the first trial (712f9c1) melting and heat uptake were read independently using two mismatched assays. Between 20 and 35 °C this lost solid lipid at **zero** transition energy. The last 18% of original lipid then carried 57.35 kJ/kg of original fat, an extreme apparent allocation. Trial records are preserved separately. Version 2 conditions on the same nominal integral but allocates it in proportion to disappearing crystalline mass. The old shape is a discrepancy test only. See [bovine evidence](Beef.md). Neither supplies a calorimetric calibration for tissue. The revised model also uses the same ordering for water products at initialisation and rejects a requested aqueous bleed on an unsupported all-water cell. Such a request could otherwise leave zero capacity.

A prototype control truncated 60/8 to seven steps. Its supposed 3600 and 10800 s rows occurred at 3360 and 10080 s. Retain the C1 controls as rejected. The final series uses exactly divisible 120 s blocks with explicit checks of simulated timestamps, and an additional run to the first completed step at or above a shared centre temperature. A crossing is a sampled condition, not interpolation of a physical observation.

To isolate thermal effects, the equal-rate counterfactual scales permeability in proportion to outlet height so that K/L is identical to a 45 mm path at every cell. It does not predict a gradient of tissue permeability. Also compare the reversed deposit at twice the number of cells on each axis. The physical composition boundaries stay in place when subdividing. The label marbled denotes a deterministic discontinuous inclusion phantom. Moving a layer from bottom to top changes both contact heating and hydraulic residence.

The drainage geometry is an external manifold analogy only. Independent paths can require **more cross-section than exists under the specimen**. Their areas are equivalent conductances. Do not interpret them as a non-overlapping capillary packing or a physically derived wet footprint. Water is independently bled with no entrained solids. Incoming liquid can lower the mixed temperature of the corresponding cup. Cup contents retain sensible heat at constant specific heat, without recrystallisation. Delivery enthalpy is traced by origin up to mixing. Subsequent plate heat belongs to the reservoir as a whole.

## A second apparatus can reverse the ranking

The first model failed a literal packing check. The [origin audit](Origin.md) finds a peak equivalent hydraulic area 1.57 times the whole footprint in the base trial. That is impossible as a set of distinct straight channels crossing that footprint. Retain the result as a residence-time model. To test what an external restriction would change, install a **second** resistance in series. The new restriction has bounded area. It does not fix the unobserved donor geometry.

For each column divide the available floor area between its nz sources. Let L be centre height above the catch plane, ℓ a horizontal additional filter length and Aᶠ=f d²/nz. A fully flooded additional strip has Darcy resistance μℓ/(Kᶠ Aᶠ), in Pa s/m³. Ignore filter storage and take its own gravitational head as zero. The loss in potential of the delivered parcel still exits through the isothermal mechanical sink. Adding the resistances gives

    b = Kρg/(μφL) [1/s],     λ = Kℓ/(Kᶠ Aᶠ ρφL²) [1/kg]
    dM/dt = −b M/(1+λM)
    u + λM₀ (1−exp(−u)) = b Δt,   M₁ = M₀ exp(−u).

After the access stage solve the strictly increasing equation by Newton iteration from the tangent lower bound. Require a finite solution and a residual within 16 ulps of b Δt. Throw on failed convergence. Unit checks invert using log1p, check a split interval, zero and strong limits, and the saturated Darcy throughput bound. The full heat and access splitting still has timestep error. This is a reduced hydraulic apparatus with no capillary law or measured pressure at a meat surface.

Study settings ℓ=2 mm, Kᶠ=10⁻¹² m², f=1, 1/4, 1/16 are controlled alternatives only. In opposing bottom and top cells with equal M and the same permeability, instantaneous rates exchange rank at M*=ρφ(Kᶠ/K) Aᶠ Lbottom Ltop/ℓ. At d=10 mm, nz=8 and L=10 or 80 mm, the crossover is 1.125 f grams. An unrestricted outlet rewards the shorter path. Strong external resistance instead rewards hydrostatic head. This argument tests the sign of the instantaneous contrast. Cells in the simulation have different mobile masses and heating histories.

| Catch after three hours | Fat-rich base (g) | Fat-rich cap (g) | Base minus cap (g) |
|---|---:|---:|---:|
| Ideal outlet | 51.277 | 22.335 | +28.942 |
| Filter f=1 | 27.186 | 21.331 | +5.855 |
| Filter f=1/4 | 15.198 | 18.683 | −3.486 |
| Filter f=1/16 | 9.344 | 13.044 | −3.699 |
| f=1/4, 5 mm cells | 15.131 | 18.661 | −3.530 |
| f=1/4, 1 s steps | 15.196 | 18.681 | −3.485 |
| f=1/4, separated-peak discrepancy test | 15.237 | 18.775 | −3.538 |

Do not infer which way real joint orientation acts. Calibrate the support independently by flow versus head with an oil of measured viscosity. Compare multiple apertures and reversed orientations at matched footprint and thermal conditions. Determine whether tissue compression changes accessibility under those conditions. A sign change in this fixture is a **reason to measure** the apparatus resistance before fitting tissue properties.

At f=0.25 the sampled advantage changes sign even within the run. Base minus cap goes from +0.100 g at 3000 s to −0.036 g at 3600 s. Sample both intervals in a validation experiment. The equal-rate filtered variant equalises b only, leaving λ variable. A literal 2 mm thick medium covering the 96 cm² base would occupy 19.2 f cm³ gross. At an assumed 25% void fraction this could hold 4.32 f g of oil. Neither filling that storage nor displacing priming oil is resolved. Assay the blank and all retained filter mass before using an actual support.

## What stays fixed in this comparison

The equivalent area is a conductance parameter. **All** mobile oil stays at the source elevation and temperature until discharge, retaining the full donor head L. A literal uniform fluid column would have its centroid at half that head. Moving oil into such a column would already move gravitational energy at mobilisation. This fixture does not attempt that operation.

Filter area is normal to flow. The fraction f allocates a hydraulic area budget relative to the base. Changing f leaves the whole basal heat-transfer area and its thermal contact coefficient untouched. The filter has no transit delay, energy capacity or separate heat exchange. An actual perforated support could alter all of these simultaneously. The table subtracts unrounded predictions. A final digit can differ from subtraction of printed values.
