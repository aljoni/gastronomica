# Differential contraction and support

[Results](README.md) · [Measurement programme](Measurement.md) · [Parent volume model](../drying/Model.md) · [Core](../../engine/core/src/main/java/org/gastronomica/ReleaseStrip.java)

## Assumptions and data flow

Use the parent energy and species solver without alteration. Resolve a 1D through-thickness moisture gradient first. At a recorded instant freeze the inventory, volume, temperatures and common area A. Probe a uniform narrow strip cut in one direction through that state, per unit current width. This second coordinate x is a mechanical idealisation. The thermal problem remains a flat slab with full contact. There is no lateral transport solution or three-dimensional contact map. If the assumed narrow section is extracted formally from a much wider domain, its loading is the original local mass per area times g, with no transverse constraint. The integrated flat area assumes all such strips behave identically.

Every ply is assumed cohesive and perfectly bonded to adjoining plies. A plane section remains plane. Motion is quasi-static with small rotations about the **current** flat configuration after shrinkage. The trial projects a logarithmic dry contraction onto a linear incremental bending model. It neglects Poisson coupling, shear deformation, creep, pressure, thermal strain, liquid flow and transverse curvature. A fluid cannot support the resulting elastic moments. A wet network needs independent evidence of stiffness over the timescale in question. Terminate physical interpretation when coherence, slenderness or smallness fails.

For layer i, let dᵢ be water-volume deficit divided by its reference volume V₀ᵢ at water density 997 kg/m³. A deficit can change by internal transport or exchange with the atmosphere. Net external loss is cumulative evaporation less condensation. The parent solver includes sensible and latent vapour enthalpy. No energy spent forming a pore is measured here.

~~~text
Jᵢ = 1 − dᵢ − χ ln[1 − dᵢ/(1+χ)]     for dᵢ ≥ 0
Jᵢ = 1 − dᵢ                         for dᵢ < 0
e*ᵢ = ln(Jᵢ)/3
wᵢ = 1/[1 − max(0,dᵢ)]
e = Σ wᵢ V₀ᵢ e*ᵢ / Σ wᵢ V₀ᵢ         free
e = 0                               held
A = A₀ exp(2e)
hᵢ = Jᵢ V₀ᵢ/A
L = L₀ exp(e)
~~~

For the uniform-stiffness comparison recompute e, A, h and L on the same volumes with wᵢ = 1. Pore and volume-deficit inventories retain the parent convention. At every cell V = Vcond + max(V−Vcond,0) − max(Vcond−V,0). The thin white begins with 0.0844 mL more additive condensed volume than its nominal 9 mL envelope. No inference of initial gas content can fix that inconsistency.

## Resultants

The reference elastic scale E₀ has units Pa. Use reference material volume divided by **current** footprint, so axial stiffness Kᵢ = E₀ wᵢ hᵢ/Jᵢ has units N/m. This choice recovers exactly the previous projected common strain for zero axial resultant. It is a hypothesis about reference volume weighting. A tangent modulus based on current volume alone would give a different closure. The external restraint required to preserve a flat state is independently observable.

Let z increase upward from the base and let zᵢ denote cell midpoints. Positive curvature shortens the upper surface. Minimising the directional quadratic energy density over uniform strain and curvature gives

~~~text
z̄ = ΣKᵢzᵢ / ΣKᵢ                          elastic centroid, m
e₀ = ΣKᵢe*ᵢ / ΣKᵢ                        natural strain
N = (e−e₀) ΣKᵢ                           axial resultant, N/m
M = ΣKᵢ(e₀−e*ᵢ)(zᵢ−z̄)                   bending drive, N
D = ΣKᵢ[(zᵢ−z̄)² + hᵢ²/12]               rigidity per unit width, N m
k = M/D                                 preferred curvature, 1/m
Uflat = ½ ΣKᵢ(e−e*ᵢ)²                     directional energy per area, J/m²
Ufree = Uflat − N²/(2ΣKᵢ) − M²/(2D)
~~~

The local elastic mismatch is e − κ(z−z̄) − e*ᵢ. Core integrates its square over each cell to preserve the finite-thickness term and avoid cancellation in the relaxed energy. M is a signed driving couple per width. External restraints must oppose this tendency to bend. Ufree is an unconstrained lower bound before gravity and contact. Neither diagnostic energy enters the inherited heat ledger. This is a one-way release calculation, so a dynamic release and its heat production cannot be reconstructed by adding snapshots.

## Non-adhesive support

Let y ≥ 0 be the underside separation, q = mg/A the weight in Pa, g = 9.80665 m/s² and p = q/D. On a half strip R = L/2, minimise the integral of ½D(y″−k)² + qy over length. Symmetry sets y′ = 0 at midspan. In every suspended interval y⁗ = −p. Use x from the end of the central flat interval towards the tip, spanning 0 to a. The flat fraction is (R−a)/R.

~~~text
y(x) = y₀ + c x²/2 + b x³/6 − p x⁴/24
~~~

At a free-rotating tip, y″(a) = k. A lifted tip has y‴(a) = 0. An arrested tip has y(a) = 0 and nonnegative upward line reaction. At a smooth interior lift-off with no separation cost, the curvature goes to zero. These conditions, symmetry and nonnegative reactions determine the following branches with t = pR² and K = −k on negative-curvature branches.

| Condition | a | y₀ | c | b |
|---|---:|---:|---:|---:|
| k = 0 | 0 | 0 | 0 | 0 |
| k > 0 | min(R, √(2k/p)) | 0 | k−pa²/2 | pa |
| 0 < K < t/4 | 2√(K/p) | 0 | 0 | pa/4 |
| t/4 ≤ K < 5t/12 | R | 0 | K/2−t/8 | (5t/8−3K/2)/R |
| K ≥ 5t/12, K > 0 | R | R²(K/2−5t/24) | t/2−K | 0 |

For zero gravity the free arc touches at its minimum, fixing the arbitrary vertical origin. When k > 0 the arm then spans R. Each half carries distributed contact q(R−a), a root line load Db, and a tip line load qa−Db, each in N/m. Their sum is qR. A zero flat interval can still carry a finite reaction through line contacts. The continuum model has no contact pressure law at a line. Neither flat fraction nor reaction alone determines thermal conductance. The held control prescribes flatness, intact rotational restraint and full support without inferring any available attachment strength.

## Opening resistance

Only positive k permits a nonnegative tip opening without tip restraint. Start flat and ask whether edge release is energetically favourable against a fixed separation work Γ per unit area. For given suspended length a the available rate is G(a) = D(k−pa²/2)²/2 on the admissible branch c ≥ 0. Integrating from zero gives the net energy decrease per width of one edge.

~~~text
Δ = a [ D/2 (k² − kpa²/3 + p²a⁴/20) − Γ ]     J/m
~~~

If G(0) ≤ Γ retain the flat branch. Otherwise set a = min(R, √[2(k−√(2Γ/D))/p]), using R at zero gravity. The derivative of Δ vanishes at an internal advancing front. A finite Γ allows a peeling moment Dc per unit width at the front. When the two fronts meet at the centre the moment continues across the symmetry plane. These are idealised fracture-work comparisons from flat, with no adhesion kinetics, rate effects, frictional pinning or thermal recovery. The Python audit integrates the released bending energy less gravitational and separation costs by independent three-point Gauss quadrature. Probing negative-curvature adhesive detachment would require a nucleation criterion for a blister and potentially other failure modes. Core explicitly rejects it.

## Scope of evidence

* [Timoshenko's bilayer analysis](https://doi.org/10.1364/JOSA.11.000233) motivates a mismatch moment. The equal-thickness, equal-modulus test gives 1.5 times strain difference divided by total thickness. [Wilting et al.](https://doi.org/10.1209/0295-5075/134/56001) provide an elastic peeling analogy. Their self-adhering tapes do not determine Γ for a wet cooking surface.
* [Montejano, Hamann and Ball](https://doi.org/10.3382/ps.0631969) tested cooked egg-white gels prepared at 80 °C in cylinders. They reported Poisson ratio 0.49, torsional failure stresses of 13.0–19.8 kPa and shear moduli roughly half that scale. For an isotropic linear solid E = 2(1+ν)G places an illustrative elastic scale around tens of kPa. The **20 kPa reference is a scale probe only**. A gel tested after cooking cannot provide the drying matrix's hot modulus, failure stress or reference-volume law. Neither 2–200 kPa nor the χ or Γ sweeps represent confidence intervals. The same scale on carrot is a deliberate control.
* [Chung, Regev and Mahadevan](https://doi.org/10.1039/C6SM01011C) observed peeling in drying polymer gels and a different response in wet starch. A shrinkage gradient alone cannot choose crack geometry. Here no strength, toughness field, wrinkling wavelength, delamination inside the material or crack initiation has been established. The peel thresholds at the support address only one possible mechanism.
* The [parent literature review](../drying/Model.md) sets out independent limits on the volume law. A geometric screen flags H/L > 0.1, maximum flat mismatch > 0.1 or slope > 0.2. These are provisional truncation warnings. Even a passing result could be unreliable when the local arm length is comparable to the thickness, the material is too wet to carry moment, transverse plate effects matter, the dry strain has relaxed or the gap is below the support roughness. A materially different comparison requires measured strain and relaxation, geometrically nonlinear contact, and a separate model of interfacial heat transfer.
