# Independent NumPy reconstruction of the tilted column

[oracle.py](oracle.py) computes the two-origin vented volume from its specified deposition boxes and boundary programme, without Java calls, checkpoint loading, imported solver code or resetting to observed states. It reads the corresponding [Column](../volume/Column.java) records solely for comparison. This is an independent implementation of the **same discrete model**. Agreement tests implementation fidelity. It cannot establish model accuracy, continuum convergence or physical validation.

## Reproduce

Generate the two Java recordings with the [adaptive benchmark commands](../adaptive/README.md). Each path must name the directory containing `0.f64` through `32.f64` alongside a sibling CSV with the directory's stem. The run is 32 seconds with a 32° tilt at 32° azimuth, reversal at exactly 16 s, bath 48 °C, start 32 °C, step safety 0.8. Point these commands at the recordings, adjusting the relative paths as needed. Python 3.12.16 and NumPy 2.3.5 were used here.

```sh
python3 -IB oracle.py ../adaptive/record16 --n 16
python3 -IB oracle.py ../adaptive/record32 --n 32
```

## Reconstruction

Work in SI units on 3D arrays. Let d be pitch, s the sum of two local pore-volume fractions, φ the porosity, ρ the oil density and K the storage pressure coefficient. At each centre compute the scalar hydraulic potential ψ = K s − ρ g·x. On each positive-axis face, use the drop from left to right to form the signed speed k(ψₗ−ψᵣ)/(μ̄ d), with permeability k and arithmetic mean viscosity μ̄. Multiply by the vacant fraction of the receiving pore and each upwind label to get two superficial fluxes. Add signed flux divergences directly to the arrays, dividing by φ for saturation updates. Exterior faces carry no oil.

Evolve sensible **energy per bulk volume** above 30 °C. Apply the divergence of conductive and transported heat fluxes, basal heat exchange, and half of each face's pressure-drop power to each neighbour. Subtract ½φK(Δs)² J/m³ to account for the explicit step's quadratic storage increment. Reject negative dissipation, out-of-range inventory or temperatures and invalid time steps. Use the same stability bounds and integral event times. Calculate reversal work from the change in total potential at fixed cell values. The 16 s sample includes that work. Compare the three fields at every second and every cell plus all 19 CSV columns, including apparent basal area, both regional masses, dissipation, wall energy, work and the cumulative energy residual.

## Results

| Grid | Steps | Cell triples | Max absolute A | Max absolute B | Max absolute T, K | Wall time |
|---|---:|---:|---:|---:|---:|---:|
| [16³](check16.json) | 661 | 135,168 | 4.45 × 10⁻¹⁶ | 5.56 × 10⁻¹⁶ | 1.43 × 10⁻¹⁴ | 0.50 s |
| [32³](check32.json) | 2689 | 1,081,344 | 8.33 × 10⁻¹⁶ | 7.78 × 10⁻¹⁶ | 2.85 × 10⁻¹⁴ | 6.86 s |

Displayed error bounds round upwards. Times are single local reconstruction runs including file comparison. Timestamps and step counts agreed exactly. There were small floating-point differences, expected from array summation order, exponential evaluation, signed divergences and using energy density. The largest temperature difference in the *oil mean* was 4.06 × 10⁻¹³ K. Maximum differences in the two global masses were below 5 × 10⁻¹⁹ kg and reversal work differed by at most 1.09 × 10⁻¹⁹ J. All fields passed. The receipts preserve errors before, on and after the turn and the maxima across all 33 observations.

Tests use absolute tolerances because many cells start empty and budgets cross zero. The declared thresholds allow accumulated double-precision roundoff over thousands of explicit steps and reductions of up to 32³ elements. They are 10⁻¹¹ of local pore volume for label fractions and maximum saturation, 10⁻⁹ K for temperatures, 10⁻¹⁴ kg for mass, 10⁻¹⁴ m² for contact, 10⁻¹² m for centroids, 10⁻¹³ J for mechanical quantities and 10⁻⁹ J for sensible heat, wall input and balance. The script checks its own energy residual separately. These are verification tolerances, with no implication that parameters or local provenance have comparable physical precision.
