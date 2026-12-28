# Lipids VII · Does a trace prove a path?

**A pulse that cannot reach a receiver under ordered flow appears there when each material cell mixes.** Fitting a dispersion coefficient to the spurious arrival alone succeeds. Checking another source after the fluid returns exposes the mistake. This controlled 1D benchmark addresses the ambiguity found in [Lipids VI](../../lipids-vi/tracer/README.md). It prescribes a nonuniform deformation so that transport, storage order and return can be tested independently of the mechanics solver.

## Reproduce and inspect

From this directory, using Python 3.9+ and its standard library, choose a fresh output directory.

```sh
python3 -IB run.py tracer-results && python3 -IB viewer.py tracer-results tracer-results/index.html
```

Open `tracer-results/index.html` locally. Select **Ordered storage** and **Peak mixing**, jump to **Peak** and then **Return**, and compare B in the outer eighth. Switch the second panel to **Donor cells** to examine the false arrival. Any specimen cell can be selected in either panel. Width denotes axial extent and height shows origin shares. Stacking is a chart convention. The tube is displayed as a single total, even when internal storage order is retained. Export includes both selected histories.

## Assumptions and units

Every value here is a synthetic verification choice. There are no measured inputs, material-specific fits, confidence intervals, heat exchange, force balance or free surface. The main confined-column experiment uses its own parameters, apparatus and loading. The tests here share the sealed-end kinematics only.

| Quantity | Value | Reason and applicability |
|---|---:|---|
| Initial length L, area S | 16 mm, 64 mm² | Fixed area, straight closed guide |
| Initial porosity φ₀, liquid density ρ | 0.5, 1000 kg/m³ | Fully accessible, saturated, incompressible phases |
| W = φ₀L, M = ρSW | 8 mm, 512 mg | Liquid volume per area and total liquid mass |
| Half cycle T, maximum fractional swept volume B | 128 s, 1/4 | Peak tube length 2 mm, specimen length 14 mm, positive pores |
| A, B, C origin masses | 48, 64, 400 mg | Disjoint exhaustive tags. Name B for the outer tag is distinct from swept volume B |
| Manufactured K, D★ = KW²/T | 1/8192, 6.103515625 × 10⁻¹¹ m²/s | Pulse clearance at peak equals two diffusion standard deviations in the liquid coordinate |
| Constant D₀, dispersivity α | 4 D★, 31.25 μm | Match initial specimen diffusivity across two controls, then test additional relative-speed sensitivity |

[Fiori, Pramanik & MacMinn, JFM 1009 A15 (2025)](https://doi.org/10.1017/jfm.2025.189) formulate solute transport with porosity, diffusion and relative-speed dispersion during cyclic deformation. Here only the flux form motivates the last two controls. The deformation is imposed and the receiving region is finite and closed. [Dukowicz & Baumgardner, JCP 160 (2000)](https://doi.org/10.1006/jcph.2000.6465) give the conservation rationale for remapping tracer volumes. The persistent liquid-coordinate construction below uses a special 1D ordering, with readout by overlaps. Neither paper provides empirical coefficients for this benchmark.

## A pulse in two coordinates

Let s = X/L measure solid reference position from the sealed end. With τ = t/T and β = B min(τ,2−τ) over 0 ≤ τ ≤ 2, prescribe

    x/L = s − φ₀ β s²         J = ∂x/∂X = 1 − 2φ₀ β s
    φ = 1 − (1−φ₀)/J          y = [x − (1−φ₀)X]/W = s − β s²

The pore fraction per reference length is φJ. Both J and φJ stay positive. As the specimen retreats the clear tube spans x/L in [1−φ₀β,1] and y in [1−β,1], with φ = 1 and X replaced by L in the formula for y. Its outer wall is sealed and the mean tube velocity is zero. The moving interface exchanges fluid. The y coordinate counts cumulative liquid volume from the sealed end, divided by SW. Its gradient is φ/W. Zero net mixture flux gives φv_f + (1−φ)v_s = 0 and dy/dt along the fluid equals zero. Thus the relative speed magnitude is W |dβ/dt| s²/φ inside the specimen. Motion reverses at T. No pressure or mechanical work is inferred from these prescribed kinematics.

For a fixed solid face s the integrated outward transfer as a fraction of total liquid is Δβ s². Incoming minus outgoing equals the change in cell width in y. In the absence of dispersion, a tag initially at y remains at that y, and moves in the solid frame to s = 2y/(1+√(1−4βy)) until it enters the tube. A starts at y in [5/8,23/32), B at [7/8,1], C elsewhere. The smallest clearance between A and the tube is 1/32 in y. This corresponds to 16 mg of carrier. At peak the tube holds 128 mg. After return it holds zero. The observation in the outer quarter y ≥ 3/4 therefore refers to the tube at peak and to specimen material at return.

* **Ordered.** Store original labels on uniform y bins. Recover material-cell inventories by exact overlaps at outputs, never feeding the averages back. All interfaces of the initial tags align with all chosen meshes.
* **Mixed.** As ordered, with one imposed homogenisation of the entire tube at peak before unloading. Only this storage assumption changes. Ordered and mixed give exactly the same 64 mg B and 64 mg C in the tube at peak. At full return the outer eighth of the material contains respectively **64 and 32 mg B**.
* **Donor.** Each solid-indexed cell passes the previous mean fractions across its faces with the signed liquid volume. The tube becomes a single mixed cell. Reject outgoing volumes above the available inventory. During filling there is no return flux, so the false peak A arrival isolates upstream mixing. During return the scheme also imposes tube mixing.
* **Manufactured, constant, relative.** For each tag fraction c assume a diffusive flux −φDₓ ∂c/∂x in addition to advection. Then ∂c/∂τ = ∂(κ ∂c/∂y)/∂y with κ = φ²DₓT/W². Assume continuity of c and diffusive flux at the specimen boundary and reflecting exterior ends. Manufactured Dₓ = D★/φ² makes κ = K everywhere. Constant uses D₀ everywhere. Relative adds α|v_f−v_s| inside the specimen only. This phenomenological dispersion assumption needs independent measurements.

Diffusion exchanges signed amounts symmetrically across adjacent equal liquid bins by explicit Euler with face weights n²κ/k, n bins and k steps per half cycle. Coefficients use midstep geometry. At a straddled interface the two centre-to-centre lengths enter as resistances in series, each evaluated at its midpoint. Reject any bin with total outgoing weights above one. This gives a convex update and the three tags share exactly the same linear operator. There is no clipping or post-step normalisation. Reversing operator order and transposing each step gives a second way to query the initial contribution to the peak receiver in O(n) working memory. This is a weighted attribution query. It does not undo mixing.

## Findings

| n = k | Donor A in tube, mg | Manufactured A, mg | Constant A, mg | Relative A, mg |
|---:|---:|---:|---:|---:|
| 32 | 5.09786 | 0.10403 | 0.06435 | 0.76522 |
| 64 | 2.56359 | 0.08221 | 0.04307 | 0.85883 |
| 128 | 1.00811 | 0.07139 | 0.03174 | 0.90260 |
| 256 | 0.27112 | 0.06845 | 0.02785 | 0.91523 |
| 512 | 0.03702 | 0.06789 | 0.02689 | 0.91868 |

Peak A is exactly zero under ordering, and **0.06792562 mg** by the manufactured analytical solution. At 512 cells the donor artefact still exceeds the constant-diffusion arrival. At fixed n = 128, reducing the step from 2 s to 0.125 s increases the donor arrival from 0.49216 to 1.47517 mg. The global tag budget is excellent even when local attribution fails.

For a synthetic inverse test fit a single uniform κ to peak A by bracketing one root on [0,1/64]. Forecast the return by doubling the exposure. The fit has no claim of uniqueness or material meaning. At n = k = 512 the donor result implies an apparent coefficient κW²/T of 5.10 × 10⁻¹¹ m²/s in length Wy, despite zero explicit dispersion. The fitted model predicts 59.874 mg B in the outer eighth on return. The donor calculation gives **32.000 mg**. Even the relative-speed case, whose return A differs by only 0.0042 mg from its synthetic fit, differs by −1.083 mg B. The manufactured control's return B residual is +0.00352 mg. These are held-out computational observations. No physical detection threshold has been assumed.

Independent validation would need measured solid displacement and accessible pore volume, passive label recovery checks, zero-flow diffusion measurements, receiver mixing controls and a second source or spatial profile after unloading. Sample the return without assuming that sampling leaves the reservoir unchanged. Adsorption, hidden bypasses, differing accessibility and a partly saturated or branching medium can all violate the ordering argument.

## Verification and output dictionary

* `audit.json` records 72 cycles, five deliberate refusals and worst errors. Source and local inventory residuals were below 1.2 × 10⁻¹² mg, and local partition error below 2 × 10⁻¹⁴. Every state is checked for finiteness, positivity and closure. At n = k = 128 the three transposed queries agreed with forward receiver amounts within 8 × 10⁻¹⁵ mg.
* `convergence.csv` contains both observation times. The fixed-k sweep uses k = 512, and the fixed-n sweep n = 128. `right_*` covers y ≥ 3/4. `top_B_mg` covers y ≥ 7/8 on return. A errors sum absolute cell-mass differences over solid-indexed cells plus the aggregate tube. Blank fields have no applicable reference. Ordered A is exact on all grids. The manufactured n = 512 error at peak is 0.211 mg even though its aggregate arrival is within 0.00004 mg. Sub-bin reconstruction still affects local results.
* A reflected Gaussian integrated over the exact initial and receiving intervals checks the manufactured pulse. For exposure K or 2K, images outside shifts −2,0,2 are negligible at double precision. The independent 256-term cosine solution multiplies mode j by exp(−π²j²κτ). The two cell integrals agree within 4 × 10⁻¹⁴ mg. `inference.csv` uses the cosine integral at exposures ≥ K and the narrower Gaussian below K. Signed residuals are computed minus projected.
* `smooth.csv` isolates the cos(16πy) mode. Its spatial decay rate is 4Kn² sin²(8π/n), compared with K(16π)². The time multiplier for rate λ is (1−λ/k)^k. Finest-pair orders were 1.999 in space and 1.000 in time. These apply to the smooth manufactured control. They do not establish those orders at a moving material interface or a sharp pulse.
* `observations.csv` and `slices.csv` record n = k = 128 every 8 s. Cell i < 128 spans reference [i/8,(i+1)/8] mm. Cell 128 denotes the aggregate clear tube. All local numbers are mass attributions. No individual trajectory, empirical material prediction or physical validation follows from these tests.
