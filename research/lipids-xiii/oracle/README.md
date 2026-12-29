# Independent check of the memory mechanism

The aim is to detect errors in the time split, force assembly, loading, sign of the flow rule and conversion of irreversible work to heat. This is computational verification of a synthetic material. No material or apparatus was measured. The matrix calculation adapts the Lipids XII solid reference, with absolute coordinates, dense material heat operator and a potential-energy inversion. The Java fields are used only for the final comparison.

## Test design

Freeze the comparison before inspecting the Java result. Use 3³ elements of the XII guided cube under its own weight at 9.81 m/s². The whole base contacts a 55 °C bath with evolving area. Start at 15 °C, use the nominal drag and time factor, zero additional load and sealed pores. Use 120 successive one-second calls, each with 54 equal substeps. Add signed axial inelastic log strain p, initially zero. Use a yield resistance of 200(1−f)+20f Pa and viscosity 30000 Pa s. The old equilibrium phase f governs both the position and reference updates. Evaluate the driving force after moving the vertices. Return the exact drop in stored energy at frozen geometry and phase to the cell as heat. The separate bath drag remains exported. Evaluate heat transfer with the old temperature and new contact area. This check excludes the receiving surface and all liquid withdrawal.

With Python 3.9+ and NumPy 1.26+ run `python3 -IB oracle.py snapshot.txt` to test and compare. Omit the file to run the independent tests alone. The text file uses nine lines. Give the integer step count first. Then give each row below in order as space-separated numbers in full double precision. Use x-fastest arrays and interleave Cartesian components of each vertex. A missing value, extra value, nonfinite input or excess discrepancy fails the comparison.

| Field | Entries | Absolute error limit |
|---|---:|---:|
| Current positions | 192 | 10⁻¹¹ m |
| Temperature | 27 | 10⁻⁹ K |
| Active phase fraction | 27 | 10⁻¹⁰ |
| Current cell volume | 27 | 10⁻¹⁵ m³ |
| Vertical compression | 27 | 10⁻⁶ Pa |
| Vertical guide reaction | 16 | 10⁻¹⁰ N |
| Signed p | 27 | 10⁻¹⁰ |
| Plastic dissipation, supplied heat, exported drag | 3 | 10⁻¹¹, 10⁻⁸, 10⁻¹¹ J respectively |

A second check solves fixed-geometry compression and extension by integration of the separated material-point equation. Require first-order convergence to this independent reference, nonnegative dissipation and the correct zero-flow limit. Check rotation invariance and a changed stress-free state. No Java snapshot is used for the point tests.

## Fixed-geometry reference

Write the elastic gradient as F times the inverse of diag(exp(p/2), exp(p/2), exp(−p)). Define a as half the sum of squared norms of the first two columns of F, and b as the squared norm of the third. The driving stress Y is μ(a exp(−p)−b exp(2p)). At fixed phase, Y decreases strictly with p. From p=0 the point stays fixed if |Y| ≤ τ. Otherwise the sign s of the active flow is constant. Define y=exp(p), c=sτ/(μb) and r as the attracting positive root of r³+cr=a/b. The rate reduces to

    dy/dt = (μ b/η) (r−y) (y² + ry + r² + c).

For the two flowing examples, let D = √(3r²+4c). The primitive of the reciprocal of the two factors in y is

    I(y) = [−log|y−r| + ½ log(y² + ry + r² + c)
            + (3r/D) atan((2y+r)/D)] / (3r²+c).

Solve I(y)−I(1)=μ b t/η by bisection. The reference uses μ=50 Pa, τ=20 Pa and t=120 s. At (a,b)=(1.4,0.5) it gives p=0.0792713881854. At (0.5,1.6) it gives −0.100746632769. At (1.1,1) the state is unchanged. Doubling 32, 64, 128 and 256 steps approximately halves the errors in both active cases. These tests exercise the Python material-point derivative independently of the three-dimensional comparison. They also check the first Piola stress and energy derivative by finite differences.

## A failed split and its resolution

The original independent calculation sent heat fluxes from the old temperature. The first comparison failed two preset limits, with maximum discrepancies of 1.513 × 10⁻⁹ K and 1.527 × 10⁻¹⁰ in phase fraction. To reproduce that disagreement run `python3 -IB oracle.py --preheat-flux snapshot.txt` and expect a nonzero exit.

The Java split returns the plastic work to sensible heat **before** calculating link fluxes. At frozen f, use T + μ(ψbefore−ψafter)/(ρc) for that flux. The matrix calculation uses this corrected order by default. It carries the total energy from before reference relaxation through the inversion, so the plastic contribution is counted once. With unchanged test limits the maximum errors were 2.43 × 10⁻¹⁷ m in position, 6.04 × 10⁻¹⁴ K, 1.78 × 10⁻¹⁵ in f, 4.05 × 10⁻¹² Pa in compression, 8.33 × 10⁻¹⁶ in p and 4.10 × 10⁻¹⁸ J in cumulative plastic heating. The independent energy imbalance was −5.68 × 10⁻¹⁴ J. The matching split checks implementation consistency only. No inference of physical accuracy or step convergence of the complete coupled experiment follows.
