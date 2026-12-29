# One plate, two computational domains

**Synthetic apparatus PAN-1 / PLATE-1.** The question is whether a deformable source can supply a neighbouring film and exchange heat through a common substrate. All parameters below are controlled inputs, without measured parameter uncertainties. No fit to butter, no forecast of spontaneous drainage. See the [precalculation plan](Plan.md), [experimental evidence](evidence/README.md), [XIII mechanics and derivation](../lipids-xiii/Model.md), [film law](film/README.md) and [independent reconstruction](oracle/decode.md).

## Coordinate and support contract

Work in plate coordinates in metres, seconds, kg and J. The plate spans x = −20…60 and y = −10…30 mm at z = 0. Its thermal state is a **single finite reservoir**. There is no resolved conduction field in the metal. The 20 mm cube starts at the origin, with a sliding, vertically constrained base. A massless permeable guide fixes both lateral coordinates on the eastern face x = 20 mm, leaving z free above the base. Other lateral nodes move. The old 6 mm drop to a separate tray has gone. A dry 40 mm square grid begins at the guide and ends at x = 60 mm. Boundary faces are sealed. Optional excluded columns span x = 40…50 and y = 0…10 mm. They span the full film depth. No obstacle height or force response is inferred.

This partition guarantees spatial exclusion. It also **prevents** liquid getting underneath or behind the body and prevents the body pushing a wave ahead of it. Aperture height is idealised. Adjacent material can stand against the guide, which also separates a tall column from the solid. Body admissibility checks include geometry, support, injectivity and a minimum volume for the occupied constituents. A prescribed normal load is supported in Core only, 0–80 Pa per reference top area, zero in the pairs. Pressure-dependent contact and pore pressure are unresolved. A material colour or support grid has no role in the calculation.

For a tangential acceleration vector a in plate coordinates with norm ≤ 1 m/s², set gₙ = √(9.81² − |a|²). Specific potential φ = gₙ z − a·(x,y), with origin at the initial lower west corner. On a change of inclination, record the exact change of potential at fixed state as signed external work. No inertial rotation or sliding impact. The lab uses aₓ = 9.81 sin θ and aᵧ = 0. Both signs and both components are tested in Core. The geometric data, histories and recorded accelerations determine the picture.

## Source and available material

[PanBody](../../engine/core/src/main/java/org/gastronomica/PanBody.java) versions the XIII trilinear mechanics with the new constraints, gravity and work. It starts at 15 °C, 900 kg/m³ and 7.2 g. In each reference volume V, use initial mass m₀ = 900 V, active fraction α = 0.2, melt coordinate f and withdrawn coordinate zₒ. The three remaining masses are

    matrix = (1−α)m₀      crystalline = α m₀(1−f)      mobile = α m₀(f−zₒ)
    0 ≤ zₒ ≤ f ≤ 1        removed = α m₀ zₒ.

The sum stays at m₀ when the removed store is included. The thermal energy density per reference volume is 900[1000(1−α zₒ)(T−15) + 15000(f−zₒ)]. The latent energy of the active component is therefore **75 kJ/kg**, not 15 kJ/kg of that component. Body temperature T uses °C and the ordered equilibrium spectrum spans 20…30 °C at zero elastic energy. At finite elastic strain, with ψ the dimensionless energy in XIII, the interior equilibrium is

    T + 273.15 = (1 − 1550 ⟨ψ⟩ / 13,500,000)(293.15 + 10 f).

Use endpoint inequalities and the remaining spectrum [zₒ,1]. Solve thermal and elastic changes together. Removed low-threshold material cannot reappear on cooling. The donor does not know a distinct water phase. Vented free volume accommodates withdrawal. Cell volume divided by initial volume must allow a matrix occupying 0.3 plus 0.2(1−zₒ) for active material. Occupied mass and gravitational force fall with export. Current density uses remaining mass over deformed volume. No prescribed volumetric shrinkage follows export.

The stress-free map is diag(exp(p/2), exp(p/2), exp(−p)), with p a signed axial set. Use the XIII compressible elastic potential at eight Gauss points per cell with μ = 1600 − 1550 f Pa. Relax p according to the excess magnitude of its conjugate stress over 200 − 180 f Pa, divided by 30000 Pa s and signed with the stress. Account for elastic loss to this mechanism as internal heating. Drag 1.6 × 10⁷ N s/m⁴ dissipates externally. Elastic recovery and increased stiffness after cooling remain possible. The force balance is overdamped. There is no momentum inventory, connected gas, kinetic recrystallisation, damage or independent network rebuilding. The lost low-threshold fraction affects stiffness through the lower bound on f. There is no additional modulus adjustment per gram lost.

## Transfer into adjacent space

[PanRig](../../engine/core/src/main/java/org/gastronomica/PanRig.java) connects the source to positive-area overlaps only. A centre slot covers y = 7.5…12.5 mm. The full set spans y = 0…20 mm. Compute intersections as integer intervals in units of 20 mm / (8 n m) for n body and m film subdivisions per axis. The neighbouring **first column** is the sole entry location per row. Along each reference row and height, visit cells from east to west within the outer 5 mm reference band. A dry cell stops further access along that path. The access band is an assumed length, not inferred from grid size. One-layer access is a separate sensitivity test.

Each positive donor has a parallel zero-holdup path through the face and down the guide. For donor centre potential φs and neighbouring free-surface potential φr use D = φs − φr. No forward transfer for D ≤ 0. Let w be the fraction of the cell width inside the band, b the overlapping fraction of the y interval, L the local available mobile mass, Δ the receiver pitch, and r = 1 or the minimum mobile share f−zₒ along the path in the restricted-access test. The parcel demand is

    δm = min{ L w b [1−exp(−λ ρ D Δt r²)], ρ Δ² D / gₙ }.

ρ = 900 kg/m³ and λ = 2.5 × 10⁻⁵ Pa⁻¹ s⁻¹. The second bound prevents uphill overfilling. Visit z then y in ascending order. Each donor distributes its actual mass debit in proportion to row demands. A subsequent donor sees the new head. In the limited law r is evaluated in the ordered pass, before debiting the current donor. This is a **net head** law, not a pressure solution inside the specimen. No transit time, resolved conduit inventory, local segment pressures, opening prediction, adhesion or reverse imbibition. The guide placement, order of competition and access depth can influence attribution.

Export specific liquid heat 60000 + 1000 T J/kg. Credit the new column with the same energy exactly once. Debit source gravitational energy at the donor centre, credit the change in column potential and record the difference as external dissipation. No additional thermal bonus. Track source fractions from above and below the initial midplane, splitting an intersected cell by its original volume. Retain both origins in each phase. Mixing within a numerical cell loses subcell ordering. Provenance is fractional.

## Motion, phase and energy balance

[PanFilm](../../engine/core/src/main/java/org/gastronomica/PanFilm.java) evolves the depth-integrated layer with mobile depth l, total depth h and fixed liquid viscosity 1 Pa s. Volume flux per unit width is ρ l³(a−gₙ∇h)/(3 μ). See the [discretisation, rejected pilot and wave results](film/README.md). A 3D free surface or particles would support overhangs and detached drops only with new interface, contact, convergence and coupling checks. The earlier [XII investigations](../lipids-xii/README.md) remain independent. Thin columns here give a directly auditable dry front, origin ledger and exactly evaluable support potential. Slopes near the guide or an obstacle can violate the long-wave assumptions. No surface energy, capillarity, thermal surface stress, inertial fingering or contact-angle closure. Two patches in contact can exchange liquid across a face. There is no resolved coalescence physics.

The held-liquid control and ideal 20 °C equilibrium alternative share the liquid enthalpy datum. Below the latter transition the frozen phase has specific enthalpy 1000(T−15) J/kg. The latent interval is 75 kJ/kg. A bonded deposit reduces mobile depth until heat returns. Identity and total energy survive, but **the distributed donor melting spectrum is lost** in this receiving approximation. No crystal structure, temperature-dependent viscosity or individual phase chemistry is inferred.

Per split advance the body using the prior plate temperature, transfer mass, update film transport and thermal exchange, then update the plate. Body reference conduction uses k = 2 W/(m K). At each basal cell of initial pitch d the series resistance is 1/(100 A) + d/(2 k d²) K/W using actual basal area A or d² in the control. The film exchanges at 100 W/(m² K) over occupied cells. The plate has 12 J/K and starts at 15 °C. With ΔQ positive into the receiving subsystem,

    12 ΔTp = Δt [0.6 (Tbath−Tp) + 0.02 (15−Tp)] − ΔQbody − ΔQfilm + ΔQextra.

Conductances are in W/K. A 55 °C bath is not a 55 °C prescribed plate. The diagnostic compensated experiment adds ΔQextra = ΔQfilm using a signed external actuator, removing the direct thermal feedback while retaining the head law. Otherwise it is zero. No distributed heater, metal gradients, radiation or evaporative loss. The plate couples the two systems thermally in both directions. Surface height also feeds back on release. There is no two-way mechanical contact solve.

The combined balance adds body thermal and elastic stores, net gravitational change of body and film, plate change, film enthalpy, and cumulative drag, outlet and film losses. Subtract prescribed load work, reorientation work, heater, air and compensation inputs. Plastic heating and internal mass and heat transfers cancel inside the system. Origin and bulk mass tolerance 10⁻¹² kg, overall energy 10⁻⁸ J. Reject invalid split advances and restore the prior full state. These tolerances measure consistency only.

The lab subdivides observation intervals into equal coupling steps no longer than 0.25 s. The body uses a substep bound proportional to d², film steps are adaptive. Changing observation spacing can alter step partitioning. Keep the same call history for exact reproduction. The camera, seek, field and playback rate cannot affect the computation. A [scientific checkpoint](oracle/decode.md) includes node motion, reference set, remaining spectrum, enthalpies, frozen and mobile origins, signed work, histories, clocks and grid choices. A plot, frame, rendering project or sparse sampled flux cannot replace it.
