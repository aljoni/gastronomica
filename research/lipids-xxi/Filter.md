# Follow-up test of the outlet condition

The peak roughly doubled at each fine spatial doubling for an instantaneous step load on a perfectly drained bed. Do not use this peak to infer a material rate. The pressure jump acts over a vanishing half cell. Test a distinct massless resistive filter, specified independently of the mesh. Use an elastic frame and permanently liquid pore space to isolate it. Set R = H/M = 3 × 10⁹ Pa s/m so the dimensionless ratio H/(MR) is one. No fit. Deposit all series hydraulic heat into the bed at the base, so there is no additional heat term at the receiver. This thermal boundary is prescribed.

Let x be depth from the outlet divided by H. The sealed end has zero gradient. The filtered end satisfies pₓ(0) = B p(0), B = H/(MR). The normalised pressure modes cos(λ(1−x)) satisfy λ tan λ = B. For an initially uniform load, the pressure average scaled by load is the sum of exp(−λ²EMt/H²) times

    (sin λ / λ)² / [1/2 + sin(2λ)/(4λ)].

The numerator comes from projecting the initial constant and averaging the evolved mode. The denominator is the integrated squared mode. Subtract from one to get the fraction of ultimate settlement. With the step, peak superficial speed tends to load/R as the mesh is refined.

Before running, require at 36 s absolute settlement-fraction error below 0.001 at 128 layers, decreasing over the last two 16→32→64→128 changes. Require peak below and within 1% of load/R at 128. For each mesh double E and halve M while holding B fixed by doubling R. Pressure fields must match to 1e−7 Pa, exported mass must halve to 1e−12 kg. The thermal fields need not match. Compare with the existing no-filter control. Use the same dt as that slab test. A supplementary two-stage observation will examine a sealed hold after a loaded bed is isolated. Compare pressure gradients during redistribution against the zero-gradient unopened control. No inference of actual filter resistance.
