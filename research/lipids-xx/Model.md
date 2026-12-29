# Mathematical specification and audit trail

[Decision record](Criteria.md) · [Source](../../engine/core/src/main/java/org/gastronomica/DenseColumn.java) · [Core tests](../../engine/core/src/test/java/org/gastronomica/DenseColumnTest.java) · [Experimental inputs](Cases.csv)

## 1. A local necessary condition on a frozen history

Let V₀ be initial material-cell volume and J = V/V₀ its mean deformation determinant. The XIX horizontal scaling is uniform in-plane. The through-thickness displacement is trilinear within a cell. Therefore the pointwise determinant det F varies bilinearly across the cell and averaging the four vertical-edge thickness ratios times the square of the horizontal stretch gives the exact mean for that represented map. The minimum lies at a corner. A corner packing claim would additionally require a subcell inventory model. We rely on the mean and report the stronger conditional test separately.

Let ρ₀ = 900 kg/m³, a = 0.2, f = transition coordinate and w = withdrawal coordinate, 0 ≤ w ≤ f ≤ 1. The mass is ρ₀V₀(1−aw). With immobile matrix and additive intrinsic volumes the minimum required ratio is

    Jreq = ρ₀ [(1−a)/ρm + a(1−f)/ρs + a(f−w)/ρl] .

The signed residual Jreq − J is dimensionless. Positive residual means there is insufficient room. Negative residual demands an explanation for any unoccupied space in a saturated interpretation. For all densities equal to ρ₀ the result is d = 1 − aw − J. In any one frame,

    Vexcess = Σ V₀ max(d,0)       Vspare = Σ V₀ max(−d,0)
    Vexcess − Vspare = Mremaining/ρ₀ − Venvelope .

These diagnostics retain both signs. There is no correction to the historical calculation. With active phases at 900, replacing the matrix by a denser intrinsic material would require a uniform initial spare fraction at least max d, hence ρm ≥ 720/(0.8 − max d). Even with arbitrary active redistribution the non-migrating matrix alone requires ρm ≥ 720/min J. These are necessary inequalities. A dense void-free solution also needs equality everywhere, or additional equations for other constituents and their pressures.

[IslandBody](../../engine/core/src/main/java/org/gastronomica/IslandBody.java) permits J ≥ 720/2400 + 0.2(1−w). The permissive density ceiling in this guard corresponds to 50% spare volume in the preceding inequality. It does not initialise or conserve a gas mass. The synthetic mechanics evolves geometry through gravity, a softening modulus, elastic energy, drag and irreversible set. Its stored thermal density includes the sensible term and 15000 J/kg of original mass times (f−w), relative to 15 °C. Elastic energy also affects its transition condition. The new column deliberately omits that coupling. The old energy check includes separate work and dissipation accounts.

In [IslandRig](../../engine/core/src/main/java/org/gastronomica/IslandRig.java) only a depth of one quarter of the initial width is eligible from each side. A route stops at a cell with no mobile liquid. Overlap, open area, remaining mobile mass and positive potential head determine candidate transfers. For one full route the fraction demanded is 1−exp(−kρgΔz Δt), with k = 2.5 × 10⁻⁵ Pa⁻¹ s⁻¹. A joint receiver limit depends on the lowest contributing head. This is a prescribed access and release rule. Its effective driving head is not an independently measured internal pore pressure. See the isolated [receiver equations and limiting cases](receiver/README.md). The 10 µm display threshold never enters our inventory.

[The observer](PackingSweep.java) calls the original FLOOR exchange operators in their original order. It samples every coupling boundary, audits at each whole second and compares every standard whole-second state byte for byte. The [independent parser](audit/packing.py) derives geometry from vertices, reads storage and withdrawal variables, verifies nested records and integrates separate film origins. It uses 10⁻¹² for diagnostic counts. The prospective coupling-level rejection uses 10⁻¹⁰. Neither changes an original solver guard.

## 2. Constant-pressure dense column

A frictionless free top and fixed sectional area A allow thickness to respond to mass and phase density without introducing a stress law. Assume local thermal equilibrium, negligible body forces, no trapped gas, no volume of mixing and no continuous thermal expansion within a phase. Each original layer has mass m = M₀/N, with a convertible share a and a permanent support share 1−a. Independent takeoffs remove liquid directly from each layer into an ideal collecting ledger. No pressure jump, entrainment, flow kinetic energy, surface work, mixing heat, collector thermal evolution or return path is represented.

Use kg, m, s, J, W, K for differences and °C for temperatures. Let c denote the common sensible heat capacity per kg per kelvin and L the heat of conversion per kg of convertible material. Tᵣ = 15 °C. State variables are layer enthalpy H and cumulative fraction w of original convertible mass exported. Let θ be zero below Tₗ, one above Tₕ, and (T−Tₗ)/(Tₕ−Tₗ) between. Equal mass per degree, reversible independent thresholds and removal of the lowest thresholds first imply f = max(w,θ). With no convertible mass f = 0 by convention.

    H/m = (1−aw)c(T−Tᵣ) + aL(f−w)
    V/m = (1−a)/ρm + a(1−f)/ρs + a(f−w)/ρl
    Δx = V/A .

The masses of matrix, crystals, retained liquid and collector are m(1−a), ma(1−f), ma(f−w) and maw. Matrix is excluded from the reported convertible solid. The collector mass is derived from the same cumulative debits, preventing a second independent owner. That algebraic check alone is weak. The separate Python calculation also accumulates the individual parcels. Geometric closure follows from volume addition. For an initially all-solid layer,

    V − Vinitial = ma f(1/ρl − 1/ρs) − ma w/ρl .

At fixed f an extraction removes exactly its volume at the liquid density. Across a thermal path f counts both exported and currently liquid fractions. The two terms give a decomposition of the current difference, not a gross count of cumulative melting through repeated cycles.

For inversion put B = (1−aw)c, R = Tₕ−Tₗ, T* = Tₗ + wR and e = H/m. The low branch ends at e₁ = B(T*−Tᵣ). The high branch starts at e₂ = B(Tₕ−Tᵣ)+aL(1−w). In order of increasing e use

    T = Tᵣ + e/B
    T = T* + (e−e₁)/(B+aL/R)
    T = Tᵣ + (e−aL(1−w))/B .

These expressions agree at the joins. With B > 0 each branch is strictly increasing. When w = 1 the middle branch disappears. No phase clipping can repair a ledger imbalance. One scalar w cannot represent a residual spectrum with holes. [Selection](Selection.java) instead exercises the existing [PhaseCell](../../engine/core/src/main/java/org/gastronomica/PhaseCell.java) with explicit band identities. Independent reversible holds start at the same withdrawn state. Midpoint thresholds avoid ties at the reported temperatures.

## 3. Conservative advance and restart

At fixed original material coordinates update the current layer thicknesses and the conductances G in W/K. Adjacent cells of thicknesses Δxᵢ and Δxⱼ have G = A / [Δxᵢ/(2k) + Δxⱼ/(2k)] where k is thermal conductivity. At the bottom replace the second half by 1/h for bath coefficient h. The top is insulated. Perfect thermal contact retains the bottom half-cell resistance.

1. Each face passes Δt G (Tⱼ−Tᵢ) joules into i and out of j exactly once. Only the bath contributes external heat. Reject a step if Δt ΣG > mB for any cell. The enthalpy derivative is at least mB, so at fixed inventory the explicit update keeps each temperature within the old local neighbour and bath range in exact arithmetic.
2. Invert each new H. A prescribed first-order draw at rate λ per second removes Δw = (f−w)[1−exp(−λΔt)]. This integrates a local loss at unchanged temperature over the substep. Heat and withdrawal are first-order split. All current liquid is accessible in this apparatus. Setting λ = 0 closes the outlet. A purely convertible cell is supported only with closed takeoff.
3. Subtract ma Δw [L + c(T−Tᵣ)] from the layer and add it to the collector ledger. This leaves T and f unchanged algebraically. Refuse a residual inversion differing by more than 10⁻⁸ K or 10⁻¹⁰ in f. Check admissibility and |ΣH + Hout − Hinitial − Qbath| ≤ 10⁻⁸ J every step before committing the candidate arrays.
4. Enthalpy at a common fixed pressure already accounts for pressure-volume displacement and stream flow work. Adding a second latent or pΔV term would double count. A variable-pressure apparatus, viscous heating or a loaded skeleton would require additional equations. A net negative bath input is possible when cooling below the initial temperature.

The mean is an average over **original** equal masses. Current mass-weighted temperature and a single thermometer reading differ. Layer order runs up from the base. The reported profiles are evaluated at cell centres and physical heights rebuilt from cumulative thickness.

The big-endian dense-stack/1 checkpoint stores a format tag, length information, complete material constants, mass, area, start temperature, clock, step count, bath and receiver energies and both state variables per layer, with a SHA-256 corruption check. Size 172 + 16N bytes. Geometry, phases and flux coefficients are derived on demand. Workspace buffers are recomputed. A simulation restart also requires the drive schedule for future steps. Preserve the plan and prefix separately. A valid digest checks accidental corruption, never the physical origin of a record. CSVs and graphical observations cannot resume integration.

## 4. Independent numerical references

[Python](oracle.py) bisects the enthalpy relation and reassembles face fluxes, layer volumes and emitted parcels separately. This tests coding and algebra under shared assumptions. For a non-transitioning slab of depth D with constant bottom temperature Tb and insulated top, separation of variables gives eigenfunctions sin(bⱼ z/D) with bⱼ = (j+½)π. Integrating the uniform initial deficit against those modes and averaging back yields

    (Tb−Tmean)/(Tb−Tinitial) = Σ 2 exp(−bⱼ² k t/(ρ c D²))/bⱼ² .

The 30 s reference uses the first 32 modes. The transient front, release boundary and coupled mechanics have no comparable exact solution here. Differences between refined solutions estimate sensitivity only.
