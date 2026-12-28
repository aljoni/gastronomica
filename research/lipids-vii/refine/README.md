# Lipids VII · Can local refinement help both tracers?

**In this test the grid that improves one arrival makes a second observation worse.** At equal numbers of transport updates, concentrating cells around source A reduced its peak arrival error by 44% on the largest pair. The error for B on return grew by a factor of 2.25. This is a controlled comparison of static grids with a known pulse. No automatic mesh adaptation, new material law or physical validation is implied.

## Reproduction

With a JDK 21, Python 3.9+ standard library and POSIX shell, from the repository root use a fresh output directory.

~~~sh
out=/absolute/path/to/new-directory
sh research/lipids-vii/refine/run.sh "$out"
manifest="$PWD/research/lipids-vii/refine/reference.sha256"
(cd "$out" && shasum -a 256 -c "$manifest")
~~~

GNU systems can use `sha256sum`. The [reference hashes](reference.sha256) cover both Java numerical files on OpenJDK 21.0.13.1. Investigate differences before making reproduction claims. Timings and separately reconstructed Python floating-point diagnostics are outside the byte reference.

* [Pulse.java](Pulse.java) writes `runs.csv` with the mesh, cell count n, steps k per half cycle, stage count, total scalar updates and worst residuals. `bins.csv` records all three masses in 64 fixed observation intervals at 128 and 256 s. `timings.csv` separately records wall time in nanoseconds for each calculation with checks.
* [verify.py](verify.py) writes `errors.csv`, `cost.csv`, `temporal.csv` and `audit.json`. A signed error is calculated minus analytical. Each L1 value sums absolute differences of integrated mass over the 64 observation bins. It does not resolve sub-bin variation. Spatial and time contributions from the discrete spectrum are available only on uniform grids. The nonuniform tests use direct refinement instead.
* The script refuses an existing output directory. A failed invocation can leave partial results. A successful exit and completed audit are required.

## Physical scope and numerical method

Reuse the [manufactured closed pulse](../transport/README.md). The coordinate y counts liquid volume from the sealed end divided by its initial total. The 16 mm reference specimen has 64 mm² area, initial porosity 0.5 and liquid density 1,000 kg/m³. There are 512 mg of carrier. The A, B and background C inventories start at 48, 64 and 400 mg. The specimen and tube exchange liquid as the material boundary moves from y = 1 to 3/4 at 128 s and back to 1 at 256 s. The tube is part of the persistent domain. No tube homogenisation or reservoir reset occurs. The outer quarter measures the tube at peak and part of the specimen on return.

In dimensionless time τ = t/(128 s), the concentration of each label obeys ∂c/∂τ = K ∂²c/∂y² with K = 1/8192 and reflecting endpoints. This manufactured coefficient makes the liquid-coordinate equation independent of the changing solid geometry. A begins in [5/8, 23/32), B in [7/8, 1], C elsewhere. The two observations are A in [3/4, 1] at τ = 1 and B in [7/8, 1] at τ = 2. Independent continuum integrals give **0.067925620935 mg** and **59.486483331618 mg**. The imposed diffusivity, tags, deformation and observations are mathematical controls. No empirical transport coefficient was inferred.

Three meshes span the same liquid domain. All initial edges, mesh transitions and output windows align exactly using integer indexing.

| Mesh | Fine region, width 1/(2n) | Adjacent shoulders, width 1/n | Remaining width |
|---|---|---|---|
| Uniform | None | Whole domain | 1/n |
| Focus | [9/16, 13/16] | 2/16 on each side | 2/n |
| Shifted | [3/16, 7/16] | 2/16 on each side | 2/n |

Focus covers both initial A edges and its nearest receiving boundary. The B edge lies in a shoulder. Shifted allocates the same number of fine cells away from both initial labels. Refinement is fixed **in liquid coordinates**, so active labels are never interpolated during a grid change. This exploits prior knowledge of initial label and sensor locations. It does not follow an unknown moving front.

For adjacent widths hᵢ and hⱼ the centre-to-centre conductance is 2K/(hᵢ+hⱼ). A forward Euler stage of duration 1/k transfers the fraction 2K/[k hᵢ(hᵢ+hⱼ)] of the old mass in i to j, with the reciprocal transfer using hⱼ in the denominator. The difference gives the net shared flux. Endpoint exterior transfers vanish. Each outgoing column sums to one including the retained portion. Uniform concentration is stationary because equal concentrations exchange equal amounts, including at width jumps. The method rejects total outgoing fractions above one. On the two focused grids the maximum is 8Kn²/k, four times the uniform-grid value.

Let P denote one such stage. The selected step is (I + P²)/2. This is the two-stage second-order strong stability preserving Runge–Kutta construction, a convex combination of conservative nonnegative maps. See [Gottlieb, Shu and Tadmor, 2001](https://doi.org/10.1137/S003614450036757X). No renormalisation or concentration clipping is used. Each accepted state and the first stage are checked for source conservation, positivity, finiteness and reconstruction of the carrier inventory. The suite rejects two excessive step sizes and one unaligned mesh.

## Checks on error and work

### Independent reconstruction

For source [a,b] and observation [l,r], divide the analytical mass by 512 mg. Its zero mode is (b−a)(r−l). Each positive integer mode m adds

~~~text
2 [sin(z b) − sin(z a)] [sin(z r) − sin(z l)] g / p²,    z = m π.
~~~

The continuum has p = z and g = exp(−K p² τ). The 256 positive modes agree within 4.27 × 10⁻¹⁴ mg with independent reflected Gaussian integrals over all observed A and B bins at both times. In this narrow-pulse test image shifts outside −2, 0, 2 are negligible.

On the **uniform** finite-volume grid, summing the eigenvectors cos(z(i+1/2)/n) over aligned cells replaces p by 2n sin(z/(2n)) for modes 1 through n−1. Keeping exponential decay gives the semi-discrete reference. For the fully discrete solution put x = K p²/k and use g = (1−x+x²/2)^(kτ), or (1−x)^(kτ) for the Euler control. The largest disagreement with the independent Java evolution across both observed mass queries was below 5.44 × 10⁻¹¹ mg.

For n = k = 128, the earlier Euler benchmark gives peak A of 0.071394605707 mg. Spatial error alone is +0.004631273 mg and temporal error is −0.001162288 mg. Their partial cancellation makes the scalar reading look better than the spatial discretisation alone. Replacing the time integrator without checking spatial error would misdiagnose this behaviour.

### Separate spatial and temporal tests

With 8,192 steps per half cycle, the following are peak A errors over the same 64 observation bins, in mg.

| n | Uniform | Focus | Shifted |
|---:|---:|---:|---:|
| 128 | 0.45842 | 0.10995 | 2.11282 |
| 256 | 0.10995 | 0.02723 | 0.45842 |
| 512 | 0.02723 | 0.006792 | 0.10995 |
| 1,024 | 0.006792 | 0.001697 | 0.02723 |
| 2,048 | 0.001697 | 0.0004242 | 0.006792 |

Finest-pair observed orders are 2.001, 2.000 and 2.003, respectively. At 2,048 cells doubling k changes the A quarter reading by less than 5.1 × 10⁻¹⁰ mg in each case. At fixed n = 256 the peak profile self-differences for k = 2,048, 4,096 and 8,192 give orders near 2.001 on all three meshes. These results concern positive-time fixed-window masses. They establish no general pointwise order at mesh transitions or discontinuous fronts.

### Matched cost, including the smaller global timestep

For a focused grid with n cells and k = 3n²/2048 steps per half cycle, compare a uniform grid with 3n/2 cells and 2k/3 steps. Maximum outgoing fractions are 2/3 and 9/16. Both perform 3 tags × 2 stages × 2 halves × n k scalar stencil updates. This counts transport work. Memory traffic, stage fusion, validation and hardware can make identical counts cost different wall times. It is a feasible paired comparison, without a claim of optimal allocation.

| Updates per run | Uniform / focused n | A peak absolute error, uniform / focused mg | B return absolute error, uniform / focused mg |
|---:|---:|---:|---:|
| 36,864 | 192 / 128 | 0.002175 / 0.001209 | 0.03199 / 0.07247 |
| 294,912 | 384 / 256 | 0.000514 / 0.000287 | 0.007874 / 0.017744 |
| 2,359,296 | 768 / 512 | 0.000126 / 0.0000707 | 0.001961 / 0.004415 |
| 18,874,368 | 1,536 / 1,024 | 0.0000313 / 0.0000176 | 0.000490 / 0.001102 |
| 150,994,944 | 3,072 / 2,048 | 0.00000781 / 0.00000440 | 0.000122 / 0.000276 |

The direction held across all five pairs. At equal work the focus resolves A at a finer pitch but B at a coarser one. A single label or global conservation test cannot certify the other sensor. Future adaptive designs should test multiple independent observables, budget for the most restrictive step and quantify extra mixing from any conservative remap. Explicit stepping at fixed outgoing fraction costs O(n³) per fixed duration in this one-dimensional test. Local subcycling and implicit alternatives have not been qualified here.

### Verification and performance envelope

Three fresh runs of 47 designs reproduced the six deterministic numerical and audit files byte for byte on the test host. Across 6,016 window records, the per-stage maximum source discrepancy was below 1.91 × 10⁻¹¹ mg and the maximum local partition discrepancy below 3.98 × 10⁻¹³. The 47 cases used 2,797,707,264 scalar updates plus three unrecorded warm-ups. Worst case was 402,653,184 updates. Largest mesh was 3,072 cells. Largest k was 16,384, corresponding to a physical timestep of 0.0078125 s.

On one Apple M2 Max with JDK 21, the summed measured step and check loops took 3.49–3.55 s per suite. The slowest single case took 0.518 s. The largest matched pair took median 0.199 s for uniform and 0.188 s for focus. This small timing difference is descriptive only. Compilation, startup, sampling, file writes and Python audit bring full execution to 5.95–7.33 s. The maximum child process peak RSS across the entire pipeline was 132,448,256 bytes, including the compiler. The numerical JVM has a 64 MiB heap cap. The working arrays use about 108 bytes per cell plus object overhead. Only endpoint window records are retained. No rendering, 3D mechanics or raw per-step archive is included in those measurements.
