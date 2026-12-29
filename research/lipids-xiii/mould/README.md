# The Butter Mould question in a constrained synthetic cylinder

Can matching external dimensions and temperature hide a prior mechanical history? This is a single homogeneous mode of the Lipids XIII closed-port material. A gripping fixture can put specimens back at the same dimensions while recording the force required to do so. Measuring that force may expose a difference before heating. This calculation has no pouring, water, crystal network kinetics, cutting, drainage or material calibration. It tests a consequence of a constitutive hypothesis.

[Protocol and checks](Plan.md) · [Python source](mould.py) · [Recorded outputs](reference)

Run `python3 -IB mould.py repeat` in a fresh destination's parent directory, using the path to the script if needed. Python 3.9+ with its standard library suffices. The output directory must be new. Compare the printed limits and the CSV tables with the reference, allowing for floating-point library differences. Parameters and time schedules are editable in the source. Changed inputs need new limiting tests.

## Idealised apparatus

The homogeneous, sealed cylinder starts at 15 °C, radius R=10 mm, height H=20 mm, density 900 kg/m³. The guided affine deformation enforces exact constant volume, with log compression q. The radius is R exp(q/2) and the height H exp(−q). The base is fixed axially and slides radially. Constraint forces act without virtual work along q. The upper plate can pull as well as push during dimensional matching. The later dead load acts per original area. Ignore gravity and inertia. There is no claim of local three-dimensional force equilibrium or realistic mould contact.

The initial mass is 5.65487 g. The active share is 20% by mass, 1.13097 g, all initially solid. The other 80% is a synthetic skeleton. Equal mass and external volume force equal bulk density. A real control and a recast cylinder might differ in air content, density, trapped water, moisture loss or separation. We cannot in general match all these properties with geometry and mass. No gas or compositional evolution is calculated here.

## Equations

Use the synthetic constants and sealed-port equilibrium and signed flow laws of MemoryBody. All energies below are per reference volume. The axial inelastic log compression p specifies a local zero-stress height H exp(−p). At x=q−p the volume-preserving elastic energy and conjugate stress are

    φ(x) = exp(x) + ½ exp(−2x) − 3/2
    μ(f) = 1600 − 1550 f  Pa
    E = μ φ
    Y = ∂E/∂q = −∂E/∂p = μ [exp(x) − exp(−2x)].

Here f is the liquid fraction of the active component. Y is a generalised stress conjugate to q. The nominal compression required to hold the cylinder is Y exp(q). A negative value calls for a tensile grip. At fixed q, the yielding rule is

    τ = 200(1−f) + 20 f  Pa
    dp/dt = sign(Y) max(0, |Y|−τ) / (30000 Pa s).

The total energy is U=C(T−15)+L f+E, with T in °C, C=900000 J m⁻³ K⁻¹ and L=13.5 MJ m⁻³. For b=1−1550φ/L>0, the equilibrium temperature interval is [293.15 b, 303.15 b] K. Use f=0 below, f=1 above and linear interpolation within that interval. The phase law is reversible, using the current elastic state. No supercooling, changing polymorphs or time-dependent crystal growth enter.

During preparation the programmed temperature is imposed throughout the cylinder. Move q first at the old p and f. The change in E gives signed actuator work. Update p by forward Euler at the new q and old f. At fixed q and f this converts Dp=Ebefore−Eafter into heat. Require Dp ≥ τ |Δp| up to rounding. The thermostat supplies Q=C ΔT+(L−1550φafter) Δf−Dp. This is an external heat requirement. The fixture can return work. Prescribed dimensions during conditioning are apparatus inputs. Nothing prescribes the subsequent height.

On release, the same material is controlled by a nominal pressure P and support temperature Tb. Project the reference-volume drag from MemoryBody onto this restricted mode. Averaging squared axial and radial speeds gives

    B(q) = γ [H² exp(−2q)/3 + R² exp(q)/8],   γ=1.6×10⁷ N s m⁻⁴
    B dq/dt = P exp(−q) − Y.

Apply forward Euler. External work is P[exp(−qold)−exp(−qnew)]. The difference between work and the frozen-p, frozen-f elastic change goes to the external drag bath. Reject nondissipative descent. Advance p as in preparation. Use temperature T+Dp/C for a single well-mixed heat exchange with conductance per reference volume 100 exp(q)/H W m⁻³ K⁻¹. Then invert the equilibrium U relation at the new q and p. The separate sensitivity run uses 100/H instead. Spatial gradients and internal thermal resistance are omitted, so the common support programme can test area feedback but cannot predict centre temperatures of a real specimen. All quantities use the same external time grid.

Report heat into the material, external work on it, exported drag and converted plastic heat separately. Check V(U+Ddrag−W−Q) at every step, where V=πR²H, initial U=0 and balances accumulate across preparation and testing. Dp is internal and already included. The CSV column holding_nominal_Pa is the instantaneous pressure that would hold that shape. During motion it differs from the applied pressure.

## Findings

The values below come from 64 steps/s. Time starts at the end of constrained preparation. Reference A remains cool during preparation, B+ is compressed while warm and cooled over 100 s, C+ over 20 s and D+ over 200 s. See [the matched protocol](Plan.md). The corresponding plain B, C and D arms have no imposed deformation.

| History | Signed p at match | Nominal holding stress at match (Pa) | Height 30 s after release (mm) | Height after common heating (mm) | Temperature then (°C) | Height after final cooling period (mm) |
|---|---:|---:|---:|---:|---:|---:|
| A, B, C, D | 0 | 0 | 20.0000 | 16.6229 | 31.3852 | 19.9786 |
| B+ | 0.0433673 | −212.876 | 19.1512 | 15.6289 | 32.5894 | 19.1012 |
| C+ | 0.0431922 | −211.997 | 19.1546 | 15.6323 | 32.5846 | 19.1047 |
| D+ | 0.0433685 | −212.882 | 19.1512 | 15.6289 | 32.5895 | 19.1012 |
| Reference evolution disabled, all preparations | 0 | 0 | 20.0000 | 16.6256 | 31.3851 | 20.0000 |

**The null result matters.** Thermal cycling alone produced exactly the same subsequent states with this equilibrium law. The crystal fraction does not encode the prior cooling rate. The actuated samples at the match have the same mass, diameter, height, composition, temperature, active phase and modulus. They have different stress, stored energy and stress-free dimensions. B+ requires about 0.0669 N of axial tension to hold its imposed dimensions. Its holding stress magnitude still exceeds yield at release, so its reference can continue to evolve. There is no agreement of complete mechanical states. A mould that cannot pull the specimen cannot supply this matched condition.

After 30 s of release, B+ touches 328.08 mm² versus A's 314.16 mm². Under identical pressure and support temperature for the next 180 s, their temperatures diverge by 1.2042 K. Holding the thermal conductance at the reference-area value reduces that contrast to about −0.0000021 K. This [secondary comparison](reference/contrast.csv) implicates area-dependent heating within this model. It cannot establish actual heat transfer in a mould. After the following 240 s of cooling these two samples are still near 24 °C and about 41% of the active material remains liquid. This endpoint is not complete resolidification.

Cooling schedule also changes dwell under strain. The C+ minus D+ release-height contrast at 32, 64 and 128 steps/s is 0.003349, 0.003368 and 0.003377 mm. The B+ minus D+ contrast is only 0.0000225 mm at the finest step. Their small pairwise changes with refinement benefit from error cancellation. Differences that small merit no physical interpretation without independent measurements and isolation of dwell. Simultaneous force, dimension, heat flux and temperature observations would help separate grip support from changes in stress-free geometry. Hold conditioning time and mechanically loaded time fixed in a separate study before testing a cooling-rate law.

## Checks and limitations

* [Results](reference/mould.csv) span 70 runs, including the reversible control. [Successive differences](reference/refinement.csv) are maxima across histories at fixed observation times. Between 32 and 64 steps/s, at the end of heating, height changed by at most 0.000512 mm, area by 0.0117 mm² and temperature by 0.000842 K. The largest absolute first-law residual across the primary study was below 6.64 × 10⁻¹² J. No spatial convergence claim applies to this single degree of freedom.
* At 15 °C under 40 Pa compression the steady-load equation is u²−1/u=40/1600 for u=exp(q). Scalar bisection and integration agree within 10⁻¹² in q. A single-phase step to a 19 °C support gives T(t)=19−4 exp(−100 t/(H C)). At 100 s the errors decrease from 0.000886 K to 0.0000553 K across the five primary grids. A full thermal cycle at zero deformation gives zero net heat to roundoff.
* A first test harness compared the unstrained history with the reversible case **even during later loading**, and failed. An initially unstrained cylinder can itself yield under the common test. Comparisons for identical preparations now hold the constitutive law fixed. The separate reversible controls remain in the table. No model inputs, tolerances or balances changed.
* These are synthetic histories. The actuated examples implement imposed strain, cooling and constrained dimensional restoration. They do not represent pouring butter, removing air, reforming a network, preserving emulsion structure or demoulding a real food. Unknown phase organisation, changing porosity and relaxation during handling could all invalidate transfer to physical butter.
