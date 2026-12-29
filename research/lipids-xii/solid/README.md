# Where the support changes

A synthetic 20 mm cube stands on a flat guide. Heat enters only through its footprint. The softened base can move sideways under the weight of the cooler top. As this happens the basal heat conductance changes and so does the next thermal calculation. Try the [cooling comparison](../lab/Cooling.gmat) in Material Lab. Inspect a section through the base at 120 s and follow the two histories for another two minutes.

**The material stays connected.** Each element carries its initial mass throughout. The displayed percentage measures the liquid share of a trapped fusible component. Even 100% leaves a load-bearing elastic network. There is no independent flow, expulsion, fracture, damage or disappearance. The motion of the outside boundary follows from the equations below. There is no geometric keyframe, recipe switch or shape-dependent animation.

## Scope and evidence

[Plan before execution](Plan.md) · [Results, refusals and resource use](Results.md) · [Core source](../../../engine/core/src/main/java/org/gastronomica/SoftBody.java)

* The form of compressible neo-Hookean strain energy follows the formulation in [Mazier et al., Inverse deformation analysis](https://doi.org/10.1007/s00366-021-01597-z), also [available as a preprint](https://arxiv.org/abs/2102.13455). Eliminating the scalar pressure by stationarity gives the squared-logarithm volumetric term. The present instrument solves a forward, overdamped, heated problem. No parameters or validation results are imported.
* [Voller, 1987](https://doi.org/10.1016/0307-904X(87)90154-5) treats conduction with phase change in an enthalpy framework. Here we invert a continuous local energy relation in each moving material element. Our explicit material links differ from that study's one-dimensional implicit discretisation.
* [Phase-field model of solid-liquid phase transition with density difference and latent heat in velocity and elastic fields](https://doi.org/10.1103/PhysRevE.83.041504) illustrates why separate velocities, interfacial effects and non-equilibrium near contact matter for a genuine moving phase boundary. Our local equilibrium fraction has none of those degrees of freedom. A coloured change in adjacent elements cannot establish a moving oil front.
* The use of sufficient bounds for mesh validity is informed by [Toulorge et al.](https://www.gmsh.info/doc/preprints/gmsh_untangling_preprint.pdf). We use a stricter global monotonicity test derived below. It excludes some admissible large rotations. Its failure diagnoses an unsupported calculation, with no implication that a specimen tore.
* Overdamped resistance, trapped equilibrium phase change with strain coupling, guide and heat network form a **new synthetic benchmark**. The following values are explicit test inputs. None are estimated from a food, a rig or fitting. There is no measurement uncertainty or calibrated prediction interval. The sweeps quantify sensitivity and discretisation behaviour only.

| Symbol | Value and units | Meaning and limits |
|---|---|---|
| D, ρ | 0.020 m, 900 kg m⁻³ | Reference side and density. Current density is reference density divided by local volume ratio. |
| g | 9.81 m s⁻² | Downward acceleration. Separate runs at 0 and 4.905, research input 0–12. |
| c, k | 1000 J kg⁻¹ K⁻¹, 2 W m⁻¹ K⁻¹ | Constant specific heat and reference-coordinate thermal conductivity. Synthetic thermal network moves with the solid. |
| T₀, Tₛ, Δ | 288.15 K, 293.15 K, 10 K | Initial temperature, strain-free onset and interval of the reversible transition. |
| L | 15000 J kg⁻¹ | Effective transition energy per kg of the **whole** specimen. The active mass fraction and its pure latent heat cannot be identified separately. |
| μ₀, μ₁, r | 1600 Pa, 50 Pa, 3 | Shear modulus at the two phase limits. Lamé ratio λ/μ = r, giving small-strain Poisson ratio 0.375. These values probe large reversible changes under a weight stress of 176.58 Pa. |
| γ | 1.6 × 10⁷ N s m⁻⁴ | External drag per unit reference volume. Research control ¼–4 times nominal. Introduces a real rate assumption and a preferred rest frame. |
| h, Tᵦ | 100 W m⁻² K⁻¹, 10–55 °C | Robin contact per current area, imposed bath temperature. Strain-free hD/k = 1. Other faces insulated. |
| p | 0–80 Pa | Vertical dead load on top per unit reference area. The upper surface need not stay flat. |
| n, s | n ≥ 2, 0 < s ≤ 1 | n³ hexahedra and timestep factor. Array sizes and heap must suffice. Geometry and descent tests still apply at every resolution. |

## Energy and finite strain

Let X denote the initial material coordinates and x = X + u the calculated coordinates. Each trilinear hexahedron has eight moving vertices. Integrate at eight tensor-product Gauss points. At each point form the deformation gradient F = ∂x/∂X, J = det F and dimensionless strain energy

    φ = (F:F − 3)/2 − log J + (r/2)(log J)²
    μ(f) = μ₀ − (μ₀−μ₁) f
    P = μ(f)[F + (r log J − 1) F⁻ᵀ].

P is first Piola stress. The stress field in Pa reports positive vertical compression, −∫(P Fᵀ)zz dV₀ / ∫J dV₀ per element. Its arithmetic average over different elements need not equal a boundary force divided by area. Each material cell has constant reference volume d³ = (D/n)³ and mass ρd³. The current volume is d³ times mean J. The Jacobian quadrature integrates trilinear element volume exactly in real arithmetic. The surface check independently compares four oriented triangles per face around the face centroid. The planes between the vertices approximate a warped bilinear face despite matching volume.

At each corner the symmetric part of F must be positive definite by the leading minors test. Each entry of F lies in the trilinear basis, so every interior symmetric part is a convex combination of the corner values. The symmetric positive definite cone is convex. For any two distinct reference points in the cube, integrate F along the line joining them. The dot product of the resulting displacement in **current position** with their reference separation is strictly positive. Thus distinct points remain distinct, even across element boundaries. This sufficient check also ensures positivity of J. Invalid advances roll back. No coordinates are adjusted to pass the test.

## Thermodynamic closure

T is absolute temperature, f ∈ [0,1] the equilibrium liquid fraction of the active component, φ̄ the cell average over reference quadrature. Write the following potential per unit reference volume.

    Ψ = ρc[T−T₀−T log(T/T₀)] + ρL[f−(T/Δ) log(1+Δf/Tₛ)] + μ(f)φ̄
    S = −∂Ψ/∂T = ρc log(T/T₀) + (ρL/Δ) log(1+Δf/Tₛ)
    U = Ψ + TS = ρc(T−T₀) + ρL f + μ(f)φ̄

At fixed F and T the unique minimum in f is determined by the derivative ρL[1−T/(Tₛ+Δf)]−(μ₀−μ₁)φ̄. Its slope is positive. Write b = 1−(μ₀−μ₁)φ̄/(ρL). For positive b the transition spans T = b(Tₛ+Δf), with the fully solid and fully liquid branches below and above. A step with b ≤ 0 fails. This is an equilibrium approximation without supercooling or kinetic memory. At a prescribed energy, the feasible single-phase branches are selected by their endpoint energies. Between them U has positive slope bρ(cΔ+L) in f, hence the inverse is unique. Keeping elastic energy in this inversion accounts for a change in stored energy when the modulus changes.

## Advancing the calculation

1. Lump the reference volume Vᵢ at each vertex, distributing every incident element equally. Gravity is −ρgVᵢ in z and top load is −p times the lumped reference face area. Subtract the integrated internal force ∫P∇Nᵢ dV₀. The base is a bilateral guide fixing only its vertical displacement. Record signed reactions. A negative normal reaction would require restraint. No free lift-off, sliding friction or moving contact line is inferred.
2. Balance the net force on each free coordinate against γVᵢvᵢ. Advance position explicitly by vᵢ dt. This neglects inertia. The drag bath and guide exchange momentum with the solid. There is no resolved surrounding fluid or kinetic energy. The quasiviscous rate here describes an external bath, with no assertion of a material relaxation mechanism.
3. At frozen f compute discrete loss Dₘ = Wtop − ΔEgravity − ΔEelastic. This is energy exported into the stationary bath. Separately integrate the first-order estimate D₁ = dt ΣγVᵢ|vᵢ|². Their discrepancy measures finite-step effects. Descent requires Dₘ ≥ 0.05 D₁ − 10⁻¹⁴ J at each substep. This conservative acceptance test demands a positive fraction of the predicted drop outside the rounding allowance. It does not modify the loss, even near rest. Failure triggers rollback and refusal. Refinement tests assess convergence of the two quantities.
4. Exchange heat on each **material** neighbour link once at conductance kd. The current Eulerian conductivity corresponding to this reference network is generally anisotropic. The choice holds the material network fixed internally. At a basal cell of actual quadrilateral area A, combine half-cell and contact resistances in series, G = 1/[d/(2kd²) + 1/(hA)]. Supply dt G(Tᵦ−T) using the previous temperature and new footprint. A comparison fixes A = d² for heat exchange only. Adjoining faces and the bulk heat capacity still refer to material coordinates.
5. Add the net heat to U at new strain and old f. Invert for updated f and T. Internal link fluxes cancel. The whole specimen ledger is ΔU + ΔEgravity + ΣDₘ − ΣWtop − ΣQbath. No work is done by the fixed-height base. Trapped liquid keeps its material cell identity. No mass crosses the boundary.

Each request of duration τ seconds uses ceil(τ/dtₘₐₓ) equal substeps, with

    dtₘₐₓ = s min[0.21 γ d²/((r+2)μ₀), 0.8 ρc d²/(7k)].

These are explicit-step safety factors. The thermal bound uses at most five neighbours plus two equivalent links through the basal half-cell. The mechanical factor is a conservative starting choice with the scale of elastic diffusion. It cannot guarantee nonlinear stability, hence the independent admissibility and dissipation checks. A failed advance restores the full prior call boundary, including the accumulated ledgers. Reproduce a run with the same partition of time, since this partition sets the individual substeps. Wind the presentation clock independently.

## Repeating the checks

From this directory choose a fresh output destination and JDK 21.

```sh
sh test.sh /path/to/new-check
# Optional long series with Python and NumPy, including the independent solver.
PYTHON=python3 sh test.sh /path/to/new-series extended
```

The small path validates zero load, analytical compression, recovery, all ledgers, rejected inputs, cancellation, checkpoint corruption, a deliberate nonlinear refusal, fresh-process restart, changed thermal contact and a 4³ run. The extended series adds the nonlinear NumPy oracle and Robin analytical comparison, entropy diagnostic, drag/gravity/thermal and timestep variants, spatial refinement through 12³, and comparison against the included tables. Use a clean JDK and Python 3.9+ environment. NumPy 2.6.0 was used for the reference.

The inputs to `java BodyCheck run 4 9.81 1 1 true 0` are resolution, gravity, step factor, drag multiplier, evolving thermal footprint and top load. This particular command applies a 55 °C bath in one-second calls over 240 s. The binary restart format includes a version, dimensions, controls, time, substep count, signed and absolute heat, top work, both drag ledgers, vertex displacements, sensible-plus-latent energies, phase state and a SHA-256 integrity digest. Geometry, stress, conductances and reactions are derived again. The digest detects accidental corruption. It provides no authentication. A display mesh alone cannot restore the run.

## Interfaces that remain open

A future release calculation must debit the donor's phase-specific mass, composition, momentum, enthalpy and provenance and update its constitutive state. This mesh assumes fixed material mass. Exporting apparent melt directly into another solver would count it twice. Introducing a tool also requires relative velocities, force transmission and contact work. Detachment, tearing, gas entrapment, wetting and moving boundaries would need their own laws. The current guide and topology belong to this experiment only. Neither the material label nor the renderer selects an outcome.
