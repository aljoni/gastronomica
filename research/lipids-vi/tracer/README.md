# Lipids VI · Can a tag cross the intervening centimetre?

**Under a specified continuous reconstruction of each of three fixed Lipids V hydraulic solutions, there is no resolved arrival from the selected 10 mm box to the target.** On the very same fluxes, a well-mixed cell interpretation assigns 6.452, 1.981 and 0.650 mg. This is an ambiguity in the meaning of subcell transport. It is a poor basis for asserting a real tissue pathway.

## 1 · Controls for a known pulse

[The independent tests](pulses.py) use a dimensionless periodic unit interval. A unit concentration on [1/4,3/8) moves at unit speed for 1/4 time and reverses for the same duration. The continuum pulse has returned exactly. Courant number C = |u| Δt/h. For a positive flow the donor transfer is C fᵢ. The candidate adds C(1−C) minmod(fᵢ−fᵢ₋₁,fᵢ₊₁−fᵢ)/2, where minmod keeps the smaller amplitude if the slopes agree in sign and zero otherwise. The update credits the receiver and debits the donor identically. Negative flow reflects the stencil.

| Cells at C = 0.5 | Forward L1 donor | Forward L1 limited | After reversal donor | After reversal limited |
|---:|---:|---:|---:|---:|
| 32 | 0.09657 | 0.06337 | 0.12807 | 0.08658 |
| 64 | 0.06989 | 0.03954 | 0.09735 | 0.05194 |
| 128 | 0.04967 | 0.02557 | 0.07027 | 0.03283 |
| 256 | 0.03519 | 0.01642 | 0.04982 | 0.02099 |

L1 is the integral of absolute cell-average error. For this binary profile, half this error is mass outside the true support. A pulse of integral 0.125 leaves 14.1% outside the translated interval with the donor at 256 cells, 6.57% with the limiter. A separate binomial push-forward of the initial profile checks the complete periodic donor vector. For K steps each contributing point moves a binomial number of cells of mean KC and variance KC(1−C) before wrapping. The corresponding unwrapped variance rate gives Dnumerical = |u|h(1−C)/2. At fixed h, decreasing Δt can **increase** this artificial dispersion. Both schemes translated exactly at C = 1. At 128 cells the donor forward L1 rose from 0.04967 at C = 0.5 to 0.06573 at C = 0.125. The fixed Δt = 1/512 rows separately vary spatial pitch. A smaller timestep cannot certify sharper local attribution.

An unlimited second-order correction around the first discontinuity predicted concentrations −0.125 and 1.125. It was rejected. No clipping. The 90 accepted one-dimensional results closed the unit-domain integral to within 1.67 × 10⁻¹⁶. A separate two-dimensional translated square test uses constant equal-speed vectors (1,0), (0.6,0.8) and (0.8,0.6) with x then y sweeps. At 160² the axis and oblique L1 errors were 0.00556 and 0.00965 for donor, 0.00277 and 0.00513 for limited. Swapping axes agreed to roundoff. The travel direction relative to the square and grid both change. This checks the split scheme, without implying tissue anisotropy.

For an independent smooth reference the exact cell averages of 0.5 + 0.4 sin(2π(x−ut)) exp(−4π²Dt) include the sinc(πh) factor. D = 0 or 1/2048, selected for numerical discrimination only. Explicit centred diffusion after advection requires DΔt/h² ≤ 1/2. With u = 1 at 256 cells and C = 0.5, donor numerical diffusivity is 1/1024, twice the specified nonzero D. The combined problem gave L1 of 0.00243 versus 0.0000581 with the limiter. The pure diffusion comparison gave 3.83 × 10⁻⁸. Fitting the donor spreading alone as a measured physical diffusion coefficient would be unjustified.

The shift-register network uses three independent source impulses, exact 75/25% splitting, two- and five-tick paths, and a third disconnected path. Recombination sums arrivals by origin. At tick five the receiver contains 0.25 from the first and 7.5 × 10⁻¹¹ from the third impulse. Each origin closes independently. This is a transfer identity for prescribed delays. It carries no hydraulic evidence.

## 2 · Isolate the transport operator

[Frozen.java](Frozen.java) reads the accepted face volumes from the unchanged [Lipids V solver](../../lipids-v/Coupled.java) after each step. It never writes to the carrier. The selected lipid origin and recipient occupy the same x and y ranges [50,60) and [30,40) mm. Origin height is [20,30) mm and recipient height [0,10) mm. Their separation is 10 mm. The broad test labels the whole layer at the origin height and inspects the whole layer at recipient height. Retained lipid keeps its initial label. New mobile charge inherits the label of the region that released it. A tag is a subset of mass.

For the diagnostic subdivision, hold the high and low positive-axis **signed volumes per step** fixed. Reconstruct the normal component linearly along each axis, constant over the transverse face. For q subdivisions in each direction, subface k in [0,q] receives ((q−k)F_low + k F_high)/q³. Each child has its parent's divergence and uniform release divided by q³. The aggregate outer transfer equals the original exactly in real arithmetic. The software compares parent face sums to the actual volume changes. The maximum observed mismatch was below 2.59 × 10⁻²⁶ m³. Wells keep their original volumes. The basal transfer is apportioned by child area. Before advection the code recovers mobile stock as final stock minus signed net transfer, and release as the drop in retained stock. At q = 1 donor labels agreed with the inherited solver within 5.58 × 10⁻¹² mg over checked states.

Both tracer methods use the identical signed hydraulic fluxes. A face of transferable volume Q leaving mobile inventory M uses the donor fraction f, or f plus the minmod correction above with C = Q/M and the upstream and downstream neighbours along that axis. Edges, dry stencils and apparatus transfers revert to donor. A single unsplit integration transfers all outgoing labels together. For a bounded stencil the outgoing fraction and its complement each lie between 0.5 and 1.5 times their respective donor fractions. Requiring ΣQ/M ≤ 0.5 leaves both species nonnegative in exact arithmetic. The largest observed ratio was 0.01836. Gross transfer and stock checks permit an absolute roundoff allowance of 10⁻¹⁹ m³ on upper endpoints. The largest sampled source balance residual was below 9.06 × 10⁻¹⁶ kg. A nonlinear limiter applied independently to many overlapping labels need not preserve a partition of unity. The two source masks are separate binary questions. This three-dimensional candidate has no asserted TVD property, order or universal multi-tracer guarantee.

### Fixed hydrodynamics · 768 cells, 4 s timestep

| q | Tracer cells | Donor to box mg | Limited to box mg | Donor to cups mg | Total cup lipid g |
|---:|---:|---:|---:|---:|---:|
| 1 | 768 | 6.47025 | 3.93927 | 0.145654 | 2.480109 |
| 2 | 6144 | 3.97283 | 1.92659 | 0.011073 | 2.480109 |
| 3 | 20736 | 2.69704 | 1.06848 | 0.001113 | 2.480109 |
| 4 | 49152 | 1.95280 | 0.63375 | 0.000128 | 2.480109 |

The first q = 4 attempt at time zero failed immediately. Converging inflow generated an outgoing internal subface in a child with zero mobile stock. Retain that refusal. Instead prolong the complete coarse tracer state conservatively after 60 s by equal-volume subdivision. The q = 3 donor target changed by under 4 × 10⁻¹⁰ mg when prolongation was delayed to 600 s. Halving the step for q = 3 changed it by 0.00462 mg. These are controls on an approximate subcell model. No new hydraulic path or dispersion measurement entered the computation.

### Recomputed native meshes · 0.5 s timestep, q = 1

| Cells | Donor to box mg | Limited to box mg | Broad layer to base mg | Small donor still at origin mg | Small donor to cups mg |
|---:|---:|---:|---:|---:|---:|
| 768 | 6.45185 | 3.92561 | 124.765 | 572.204 | 0.145285 |
| 6144 | 1.98077 | 0.84012 | 40.444 | 569.906 | 0.002477 |
| 20736 | 0.64980 | 0.17738 | 15.133 | 569.987 | 0.0000576 |

The broader layer masks do not rescue the disputed downstream contribution. The much larger inventory remaining inside the original source box varies by about 0.4% instead. The CSV column retained_at_origin includes **all** source mass still there, both retained and mobile. At comparable pitches and similar timesteps the fully refined operator and the frozen-flow subdivisions differ. The pressure, heating, mobility, storage and boundary discretisations change together on the native meshes. Effects cannot be assigned separately from these runs. The frozen comparison alone establishes a sizeable contribution from numerical mixing.

## 3 · A conditional exclusion test

Can progressive convergence toward no arrival be distinguished from an unknown, poorly resolved tail? A kinematic comparison gives a stronger result **only for a particular within-cell transport interpretation**.

Assume the same linear normal volume reconstruction as above. Throughout the transport substep each cell has uniformly distributed mobile lipid and its mobile volume M varies linearly from its post-release to its post-transport value. Each face has constant signed volume rate in that substep, uniform on the face. Advection transports the origin marker at the lipid volume flux divided by its mobile volume density. There is no physical dispersion, instantaneous cell mixing, bypass conduit, source release below the source box or motion of retained material. Fluid may reverse. The lower surface connects to the wells only through the bottom layer. For tagged material to reach the box or cups it must traverse the entire layer between z = 20 and 10 mm. This is a reconstruction test of V volumes and topology. V itself did not measure a subcell velocity.

[Barrier.java](Barrier.java) bounds all possible downward motion after a start time. For each of the r horizontal slabs spanning 10 mm set s = 0 at its upper face and 1 at its lower face. In step time τ ∈ [0,1], downward signed volumes Fᵤ and Fₗ give a normal speed in widths per step of

    ds/dτ = ((1−s) Fᵤ + s Fₗ) / M(τ).

No separate length or timestep factor is missing. F and M both have units of m³. Let m be the smaller endpoint volume in each cell. It must be positive in every tested slab. Given an upper bound S at the step start, define

    a = max over columns of max(0, ((1−S) Fᵤ + S Fₗ)/m)
    b = max over columns of |Fₗ−Fᵤ|/m.

At s ≥ S the speed is at most a + b(s−S). This follows by discarding a negative numerator for an upper bound, then replacing M by m. A new maximum must first pass through S. From the time of passage, its nonnegative excess over S is bounded by the solution of y′ = a + b y starting at zero, even allowing arbitrary horizontal switches among columns. Charging the whole step therefore adds at most a expm1(b)/b, with limit a at b = 0. On reaching a new slab, start at its top and charge the **entire same step** a second time for that slab. A later arrival may also start from its top. The bound is monotone even when actual flows reverse. If 10 mm is reached the test becomes inconclusive. No arrival is inferred just because the bound is large.

An independent [space–time box test](EnvelopeAudit.java) allows every positive face speed in the whole intervening layer. For each step use the largest speed to overestimate possible extra displacement. On the interval between the old bound and that estimated upper endpoint, maximise each affine numerator at both ends of its intersection with the slab. Use each cell's minimum volume and the largest resulting nonnegative speed to advance the front. This test uses no exponential inequality or slab-crossing time rule. A speed-only sum over all slabs is too loose to exclude transit.

| Native cells at Δt = 0.5 s | Speed-only sum mm | Exponential upper estimate mm | Box upper estimate mm | Gross source departure by 300 s mg |
|---:|---:|---:|---:|---:|
| 768 | 16.0248 | 9.2382 | 9.2380 | 4.55 × 10⁻¹⁵ |
| 6144 | 14.9257 | 7.9848 | 7.9846 | 2.19 × 10⁻¹⁶ |
| 20736 | 13.7925 | 7.3306 | 7.3301 | 3.60 × 10⁻¹⁶ |

Start at 300 s. A tagged volume already outside the selected original region then cannot exceed the cumulative **gross outward** lipid charge through all its faces, including every possible repeated exit. These numerical estimates are far below the accounting resolution and do not quantify actual early leakage. Every portion still in that source must start its future descent at or above the top of the gap. Both estimates remain below 10 mm. The exponential test also excludes reaching the box after starts at 60 and 120 s and at coarse steps of 1, 2 and 4 s. The tables use ordinary floating point, without interval-certified rounding. The gaps exceed the difference between numerical estimators. This is a conditional support exclusion, neither a continuum proof about the true pressure field nor a zero measurement. Physical dispersion, heterogeneous within-face fluxes, preferential pathways, deformation or genuine mixing in finite chambers could allow transport beyond these bounds.

## 4 · Recovery and computational cost

Run from research/lipids-vi with JDK 21 and Python 3.9+. Use a new absolute output directory. The adjacent directory with suffix .classes must also be absent.

~~~sh
sh tracer/run.sh "$out" 2> "$timing"
javac --release 21 -encoding UTF-8 -cp "$out.classes" -d "$out.classes" tracer/EnvelopeAudit.java
java -Xmx256m -cp "$out.classes" EnvelopeAudit > "$independent"
~~~

Set the verified GASTRONOMICA_GUARD path for supervised Mac batch work on WD. The last two commands perform the separate space–time box audit. The standard six records are replay.csv, refusal.txt, bounds.csv, pulse.csv, orientation.csv and pulse-checks.json. Their numerical contents exclude timings. The optional independent audit emits a separate CSV.

One M2 Max test of the new coupled V carrier plus three diagnostic label calculations at q = 1 and 0.5 s step used 2.94, 23.29 and 80.79 wall seconds respectively on the three native grids. The largest native job used 86,671,360 bytes peak process RSS. Timings include JVM start and supervision and exclude the separate support audit. They are single runs, unsuitable for isolating a precise causal speed penalty. At fixed coarse hydrodynamics and 4 s, the combined jobs cost 0.67 s with q = 1 and 7.02 s with q = 4. Each shadow mask stores three doubles per child cell and well, 497,712 bytes at 20,736 cells excluding Java object headers and parent mask. Storing every origin as a separate dense state at that size would require about 9.61 GiB for these three arrays alone per constituent. Instead retain stable physical mask definitions and selected tags, or reconstruct on demand from stored hydraulic inputs. A reverse linear functional can be propagated for donor-only transfers if fluxes and release are available in reverse order. A nonlinear limiter cannot generally share a single source-independent reverse operator. No all-origin reconstruction is certified.

## 5 · Method and evidence register

* [Sweby 1984, SIAM Journal on Numerical Analysis](https://doi.org/10.1137/0721062) develops bounds for limited high-resolution scalar schemes. This motivates the one-dimensional correction. The unsplit three-dimensional diagnostic is a separate hypothesis.
* [Pollock 1988, Groundwater](https://doi.org/10.1111/j.1745-6584.1988.tb00425.x) motivates linear normal reconstruction in rectangular cells. Here the volume changes, and the comparison takes time-dependent storage into account. No aquifer parameter is assigned to tissue.
* [Thuburn 1996, Journal of Computational Physics](https://www.sciencedirect.com/science/article/pii/S0021999196900066) gives a multidimensional flux-limiting comparison. The simple local slope test is a candidate diagnostic only. Multiconstituent bounded updates need joint constraints.

All test velocities, diffusivities, network delays, mask subdivisions and launch times are prescribed controls. The native calculations inherit the [V parameter register](../../lipids-v/Formulation.md), including its 55–90 °C domain, externally actuated storage and assumed liquid phase. No physical material diffusivity, wetting property, permeability or statistical confidence interval has been inferred here. Future tests should measure phase-specific travel using a non-partitioning tracer, separately characterise receiver residence, measure the mobile fraction and report detection limits before interpreting tails.
