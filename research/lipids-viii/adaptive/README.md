# Lipids VIII · Who gets the finer grid?

**Watching all labels can protect both observations in this closed-pulse test.** At similar work to a uniform grid, focusing on A alone made B’s profile error 7.16 times larger. With all three labels monitored, both profile errors fell by about a factor of five against the corresponding uniform control. A second result matters for adaptive provenance. One conservative grid change preserved every measured bin, yet changed the later observed departure of A by 0.625 s.

This is mathematical verification of fractional source transport. It supplies no physical validation, fitted food coefficients or molecular trajectories. It reuses the [Lipids VII manufactured control](../../lipids-vii/refine/README.md). Its resolution refers to cumulative liquid volume. The [20,480 solid-layer test](../../lipids-vii/Resolution.md) also solved mechanics and cannot be compared by layer count or speed alone.

## Repeat or change a calculation

Use C++17 with Clang or GCC, Python 3.9+ standard library and a POSIX environment. From this directory choose a fresh output path.

~~~sh
out="$PWD/pulse-results"
sh run.sh "$out"
~~~

Open `pulse.html` locally with JavaScript enabled. Select two calculations, change the observed label, inspect signed bin errors or inventories, scrub the working mesh and export the profiles. Each profile belongs to a fixed time, while the lower strip shows recorded grid decisions. Brightness encodes cells per bin. No physical state interpolation occurs. The generated page has no network or external asset requirement.

`summary.csv` in this directory is the numerical reference for 61 cases. The script compares every field with exact integer and string checks, absolute tolerance 5 × 10⁻¹⁰ mg for floating mass fields and 10⁻¹¹ for other floats, in addition to stricter per-run invariants. In the output directory `audit.json` is the success receipt, `timing.csv` contains operational measurements and `spectrum.csv` separates space and time errors on uniform grids. Each case CSV records grid decisions as step index and 64 pitches, then observations as half-cycle index, zero-based bin and A, B, C in mg. Its final `end` record includes work and diagnostic values in [audit.py](audit.py) order. Logs are separate. Require successful script exit. A partial output folder is inconclusive.

To run an alternative resolution with the same physical control, choose an unused filename. The command prints machine-readable output and returns status 2 on rejection.

~~~sh
"$out/Pulse" all 16384 2048 32 0 delta > "$out/new-case.csv"
~~~

Arguments in order are grid rule (`uniform`, `one`, `all`, `tight`), fine-equivalent N, steps k per 128 s, decisions r per half cycle dividing k, instantaneous projection passes at peak (uniform only), scheme. N must be a multiple of 64 on uniform grids or 512 with adaptation or projection. Use `delta` for the accepted second-order time scheme, `be` for implicit Euler and `raw` for undamped Crank–Nicolson. Other schemes below are diagnostic trials. The executable enforces indexing constraints. Budget resources before raising N, k or r. A working mesh stores 88 bytes per cell excluding vector overhead. During remap allow two meshes, spare capacity, allocator and runtime overhead. Scope work at up to 2kN three-channel cell updates plus selection, remapping and diagnostics. The compact recording size grows with r. No full-grid frame history, mid-run restart or graphical dependency is required. Restart an individual rejected or interrupted trial separately.

## Model and independent references

Liquid coordinate y is cumulative carrier volume from the sealed end divided by its initial total. For the synthetic 16 mm specimen, 64 mm² area, initial porosity 0.5 and density 1,000 kg/m³ give 512 mg. With τ = t/(128 s) and β = min(τ,2−τ)/4, the tube occupies [1−β,1]. For material coordinate s in the specimen, y = s−βs². The grid adapts in this persistent liquid coordinate. No solid mechanics or transfer to another reservoir is solved here. Only the moving observation window changes with β.

For each tag ∂c/∂τ = K ∂²c/∂y² with K = 1/8192 and zero endpoint fluxes. A begins in [5/8,23/32), B in [7/8,1], C elsewhere. Fractions are independent and sum to one. Initial inventories are 48, 64 and 400 mg. This imposed dispersion law excludes measured material properties. With no dispersion and unchanged initial ordering, A cannot reach the tube. The self-test verifies that geometric limit by direct integration of the initial band.

* The exact A inventory in the tube at 128 s is 0.067925620935 mg. B in [7/8,1] on return at 256 s is 59.486483331618 mg. These fixed windows have distinct physical meanings.
* A diagnostic threshold of 0.01 mg A in the moving tube is crossed around 123.24890118 and 133.71773151 s from reflected Gaussian integrals and bisection. Computed crossings use the first completed step above or equal, then the first below. A partial boundary cell contributes in proportion to overlap. Threshold and sampling error are separate from phase change or physical detection.
* Profile L1 sums absolute analytical mass errors over 64 fixed bins. A is evaluated at peak and B on return. It cannot detect within-bin mixing.
* For band [a,b] and window [l,r], divide mass by 512 mg. Start with (b−a)(r−l). For z = mπ, add 2 [sin(z b)−sin(z a)] [sin(z r)−sin(z l)] g/p². In the continuum p = z and g = exp(−τKp²). 256 positive modes agree with an independent reflected Gaussian integration within 4.27 × 10⁻¹⁴ mg over both tags at both times across all bins.
* For N uniform cells and aligned windows the cell-centred cosine sum has p = 2N sin(z/(2N)), m = 1 through N−1. Exponential decay gives the semi-discrete reference. Replace g by a product of time factors at x = Kp²/k. Implicit Euler gives 1/(1+x), Crank–Nicolson gives (1−x/2)/(1+x/2). The independent fully discrete reconstruction of both sensors differs by at most 1.28 × 10⁻¹³ mg over uniform runs without projection. Three adaptive N = 512 schedules were replayed using common-grid redistribution and a separate general tridiagonal elimination in concentration. Worst A/B disagreement in any recorded bin was 1.54 × 10⁻¹² mg or less. This check reuses the recorded grid decisions.

## Conservative adaptation and time integration

Each of the 64 aligned blocks can have pitch p = 1, 2, 4 or 8, giving cell width p/N. Starting from the aligned initial field, score each block by the maximum concentration range across it and its immediate neighbours. `one` uses A only. `all` takes the largest of the three ranges. In that order pitches are chosen by strict exceedance of 0.01, 10⁻⁵ and 10⁻⁸ or otherwise the coarsest. `tight` takes all tags with thresholds 0.8, 0.01 and 0.0005. These are numerical trial policies. They use neither analytical outcomes nor ingredient identity. Scores are reconsidered at each of r equal interval starts per half cycle. Domain boundaries are unchanged.

A daughter inherits its donor concentration. Merged parents use volume-weighted averages with compensated summation on these nested grids. Every channel in every bin is checked before and after redistribution to 10⁻¹⁰ mg. The cumulative remap diagnostic sums half the L1 change on the common refinement in mg. It measures numerical redistribution with no physical time elapsed. It is neither escaped mass nor a trajectory count. Split and merge counts are changed blocks after initial selection. Remap visits count source plus destination cells on changed layouts, including initial allocation. Instantaneous projection passes coarsen by eight and restore before further evolution. They leave the working grid unchanged.

Let hᵢ be cell width, cᵢ its old concentration, uᵢ = (1−θ)cᵢ + θcᵢⁿᵉʷ. The step-integrated right face transfer is Qᵢ = 2K(uᵢ−uᵢ₊₁)/[k(hᵢ+hᵢ₊₁)]. New concentration equals cᵢ + (Qᵢ₋₁−Qᵢ)/hᵢ. Two initial steps use θ = 1 for damping, then θ = 1/2. To solve, start at the sealed end with effective conductance g = 0. Each row uses

~~~text
w = g/(hᵢ + g)
vᵢ = (1−w)cᵢ + w vᵢ₋₁
a = 2θK/[k(hᵢ + hᵢ₊₁)]       (0 at final cell)
b = a/(hᵢ + g + a)
g_next = (hᵢ + g)b
uᵢ = (1−b)vᵢ + b uᵢ₊₁        (reverse sweep)
~~~

`delta` carries vᵢ−cᵢ and uᵢ−cᵢ, evaluating adjacent old-state differences first to avoid repeatedly rounding near-uniform concentrations. Reconstruction checks the increment against the two eliminated face fluxes. Crank–Nicolson is not unconditionally positivity preserving. Every result requires nonnegative, finite concentrations, local partition and balance residuals ≤ 10⁻¹¹, and channel mass drift ≤ 5.12 × 10⁻¹⁰ mg. No clipping, complement tag, rescaling or tolerance relaxation is used.

## What changed and what failed

For k = 1,024 and r = 16 the uniform control rounds the adaptive update budget **up** to the next aligned cell count. Numbers exclude grid overhead. They do not imply equal processor time.

| Grid | N | Three-channel cell updates | A profile L1 mg | B profile L1 mg |
|---|---:|---:|---:|---:|
| A only | 8,192 | 5,525,504 | 0.0001110 | 0.002422 |
| Uniform | 2,752 | 5,636,096 | 0.0009447 | 0.0003382 |
| All | 8,192 | 7,382,016 | 0.0001110 | 0.00003880 |
| Uniform | 3,648 | 7,471,104 | 0.0005397 | 0.0001928 |
| Tight | 8,192 | 4,630,528 | 0.0001632 | 0.00009240 |
| Uniform | 2,304 | 4,718,592 | 0.001346 | 0.0004821 |

* All-label adaptation broadened the fine region as dispersion progressed. Tight also coarsened six blocks after initial selection, redistributing 0.02044 mg A by the remap metric. Reconsidering the all-label grid only at t = 0 and 128 s degraded both profiles to 0.0032182 and 0.0005441 mg at the **same** 5,636,096 updates as uniform N = 2,752.
* At uniform N = k = 1,024 a single peak projection redistributed 0.99751 mg A and 0.50001 mg B. The B return error rose from 0.001103 to 0.04501 mg. A departure moved from 133.75 to 134.375 s. Four immediate identical projections gave the same measurements as one, as expected for an idempotent projection. Conserving coarse bins cannot certify local provenance.
* At N = 4,096 and k = 64, undamped Crank–Nicolson gave a smaller A scalar error (1.10 × 10⁻⁶ vs 7.75 × 10⁻⁵ mg) while its A profile L1 was over four times larger. Adjacent B concentrations reversed by 0.752 on the first step despite a monotone initial B profile. The damped run had no first-step B reversal. Scalar accuracy alone would favour this spurious oscillation.
* At fixed uniform N = 256, doubling k from 512 to 1,024 dropped the isolated A time error from 1.134 × 10⁻⁶ to 2.836 × 10⁻⁷ mg. Implicit Euler dropped from 3.097 × 10⁻⁴ to 1.550 × 10⁻⁴ mg. With k = 1,024 and uniform N = 131,072 the A spatial error was only 4.29 × 10⁻⁹ mg against a 2.87 × 10⁻⁷ mg time error. Doubling space alone then gains little.
* At exactly 118,177,792 updates, all-label N = 65,536 and k = 2,048 beats N = 131,072 and k = 1,024 on A window error (8.90 × 10⁻⁸ vs 2.92 × 10⁻⁷ mg) but loses slightly on B (3.28 × 10⁻⁷ vs 3.03 × 10⁻⁷ mg). This reversal concerns scalar observations. The coarser spatial option won both binned L1 comparisons.
* All-label N = 131,072 and k = 4,096 used 27,136–66,816 active transport cells and 472,711,168 updates. It gave 0.067925643179 mg A and 59.486483413596 mg B with crossings at 123.25 and 133.71875 s. These are finite-resolution results. Reducing k is not equivalent to changing playback rate.

### Preserved rejection cases

The following variants reproduce failed arithmetic approaches on the reference Apple arm64 host. Pass the listed arguments to `Pulse` individually. Each terminal guard failure is retained. Exact rejection points can vary with floating-point environment.

| Arguments | Reason |
|---|---|
| `uniform 131072 1024 16 0 stable` | Convex state solve anchored to smaller value, mass drift 5.12728 × 10⁻¹⁰ mg at step 408 |
| `uniform 131072 1024 16 0 nearest` | State solve anchored to nearer value with fused multiply-add, drift 5.12671 × 10⁻¹⁰ mg at step 408 |
| `all 65536 2048 16 0 smooth` | Direct weighted state sums, negative B near −9.88 × 10⁻³²⁴ at step 388 |
| `all 32768 1024 16 0 face` | Direct solve for scaled face transfers, negative B near −4.94 × 10⁻³²⁴ at step 5 |
| `all 32768 1024 16 0 flux` | Reconstructed eliminated flux update, negative B near −1.62 × 10⁻³¹⁹ at step 3 |

The negative values have negligible physical scale. They violate the nonnegativity guard and illustrate floating-point behaviour at representational limits. Differential elimination passed the same configurations without a tail exception. The accepted suite includes the high uniform configuration, equilibrium on an irregular mesh, aligned split/merge identity, five invalid-input tests, fresh-process replay and independent spectral comparisons. Worst tag drift was 1.14 × 10⁻¹² mg, partition mismatch 3.58 × 10⁻¹⁴, balance mismatch 4.17 × 10⁻¹⁵ and bin change during redistribution 8.89 × 10⁻¹⁶ mg or less.

### Resource receipt

On an Apple M2 Max with Apple Clang 21, `-O3 -ffp-contract=off`, Python 3.9.6, single worker, 61 native simulations took 27.19 s in aggregate excluding compilation, verification and page generation. The largest adaptive calculation above took 8.98 s including checks and output, peak RSS 34,242,560 bytes. The 8,192 all-label and matched uniform 3,648 runs took 0.139 and 0.136 s respectively. These single-run timings include other concurrent workloads. The full output including executable and offline page occupied under 2 MiB on the reference host. A full history of three doubles across 131,072 cells and 8,193 states would alone require about 24 GiB. This is why the work records grid decisions and specific observables.

Further work should test moving fronts in solid coordinates and observations away from block boundaries before generalising this adaptation strategy. Coarse-bin agreement and a conserved total are insufficient acceptance tests.
