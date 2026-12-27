# What holds up the material above the gap?

**The Phase V solver can sustain the recorded dilation without establishing a physical load path for the roof.** Its lowest gaps interrupt the full width of the reconstruction at removal. Treating those gaps as literal unbridged free surfaces leads to a very large *upward* force surplus. In Phase VI a material bridge becomes geometrically possible, but the computed gap resistance still has no demonstrated load path. Neither case supports a claim of stable suspension.

The question arose from the uninterrupted Phase V cutaway at 1,200 s. Both calculations report zero remaining **side** contact. A zero contact reading by itself cannot decide support. For example, a closed gas cushion can support weight and a dome can transfer load to a base without touching the wall.

## Trace a horizontal cut

Use [the field audit](support.py) and [face table](reference/open-faces.csv). Indices start at zero. Each annulus has a slit in layer 0. Define the upper set as all material above these four slits, regardless of other slits higher up. Each slit bisects its cell's condensed volume. With uniformly allocated dry mass and liquid in both halves, use W = 9.80665 Σ m above in newtons. Moving the entire cut cell to either side brackets the unresolved within-cell allocation. Ignore gas weight in this comparison. Including half the host cell gas and all gas above changes the nominal answers by less than 0.00024 N. This tiny correction cannot resolve the discrepancy.

The hypothetical horizontal force on a full slit ceiling is F = (p − 101325 Pa) π(rₒ² − rᵢ²). Gas acts oppositely on the floor. Uniform exterior pressure cancels over the free body. Pressure on vertical steps has no axial projection. Higher internal cuts cancel pairwise within the upper set. Adding every ceiling force without subtracting the corresponding floors double counts. This treats the local mixed pore and slit pressure as the actual pressure on a full horizontal face, an unverified interpretation of the geometry. The effective pressure area of a real connected cavity remains unknown.

| Phase V ring | Area mm² | Gauge kPa | Upward N | Upper weight N | Matrix stress × area N |
|---|---:|---:|---:|---:|---:|
| 0 | 258.45 | 104.559 | 27.024 | 0.02143 | 27.017 |
| 1 | 751.79 | 99.474 | 74.784 | 0.06401 | 74.809 |
| 2 | 1121.74 | 85.003 | 95.351 | 0.08291 | 95.360 |
| 3 | 1085.01 | 0.314 | 0.341 | 0.13337 | 0.341 |

* The four slits share a horizontal interval **0.416077 to 0.449844 mm** above the base, just 33.77 µm high. In the literal reconstruction, even perfect bonding of all touching material leaves no continuous solid route across this cut. A subpixel line matters. This observation establishes neither a real severed roof nor a common gas pressure. Unresolved radial films could change both.
* The pressure result is **197.499 N** over 32.17 cm². The weight is **0.3017 N** (allocation range 0.2933–0.3101 N). Weight alone would require a uniform gauge pressure of about 94 Pa. The assumed pressure field would require **197.198 N downward** beyond weight. Alternatively uniform scaling of the active projected areas to 0.153% would yield equality. This ratio diagnoses a mismatch. It is never applied to the calculation.
* On the opposite side the floor plus its own weight would require about **197.508 N upward** at the base in that isolated free-body construction. For the complete specimen all internal pressures cancel. With the atmosphere removed and no external attachments, total static base reaction would be about **0.310 N** for condensed mass. The conflicting requirements expose the missing return path. Base placement is kinematic. The model does not measure either reaction.
* Phase V solves a local, overdamped pressure versus dilation law. Tensile matrix stress, viscous response and a change-in-aperture penalty oppose pressure. The assigned slit opens inside that control volume, with residual matrix stiffness and no independent translation coordinate for the material above it. The stress × area figures quantify a resistance scale. They are **not** a tensile member crossing the void. No axial body force, shell bending, vertical interface shear, falling piece or axial force balance is solved there. Constrained radial motion, a lateral heat path and wall adhesion bookkeeping cannot supply a vertical reaction. The wall multiplier is radial.

## What changes in Phase VI?

[Removal loads](reference/forces.csv) and the [independent step reconstruction](reference/face-loads.csv) use the **pre-deformation** area to convert work-conjugate pressures to newtons in the gap solve. A positive spring term resists opening. A negative term acts in compression. Closing contact contributes with opposite sign. A separate final thrust uses the new area and new pressure after gas flow.

| Basal mechanical term | Uninterrupted N | Door N |
|---|---:|---:|
| Spring resistance | 95.93400 | 95.98234 |
| Viscous resistance | −0.00111 | −0.00063 |
| Neighbour contribution | 0.58372 | 0.58286 |
| Initial reference weight | 0.38002 | 0.38002 |
| Compression reaction | 0 | 0 |
| Pressure force at mechanical solve | 96.89663 | 96.94459 |
| Final conditional thrust | 96.89881 | 96.94726 |
| Estimated actual upper weight | 0.29792 | 0.29833 |

The matrix and face compliances act **in series**. Adding the matrix stress again is incorrect. The dead load retains initial mass and the chosen reference distribution. It cannot follow evaporation or motion of each centre of mass. The lateral term penalises unequal *normalised openings*. Its generalised forces are conjugate to strain, with neighbours frozen during each update. It is neither a measured shear force nor an additional external attachment. The new spring supplies most of the mathematical resistance. Its persistence across a nominally open gap implicitly assumes support outside that gap, with no strength test on such a support.

For the uninterrupted calculation the first three slits share an interval from 4.223 to 11.602 mm. The rim slit lies between 0.365 and 0.684 mm. A possible connection exists between the upper material of ring 3 and the lower material of ring 2. The axial overlap is 3.539 mm. Integrating the cylindrical area with the **actual** radius gives 577.0 mm². If all of it transmits vertical shear, none of the roof touches the side, and no other return path exists, its required mean shear magnitude is at least |96.899 − 0.298| N / 0.000577 m² ≈ **167 kPa**. Distributed bending, tearing or incomplete bonding could raise local demand. No shear capacity or margin is known. This is a necessary resultant for this selected cut under these hypotheses, insufficient to prove even static equilibrium.

[Connected material test](reference/fragments.csv) welds every positive radial material overlap, an optimistic bound for connection. Each node is ring.part numbered from the base, split at every positive slit. A group can transmit load to the base in this test only if it contains a basal node. Opposing face tractions cancel within groups. Summing all groups must yield minus the condensed weight. Phase V has four groups above the base even in this generous case. The largest has about 188.90 N net upward. Phase VI retains one isolated top piece with 0.0415 N net downward above a roughly 0.50 µm central gap. The opened case at the same time has a single geometrically connected group. This classification is sensitive to minute gaps and assumes perfect bonding, full annular cuts and no subgrid bridges. It cannot prove connectivity in physical batter. Without radial bonding each open cut isolates the material above in that ring. Attachment to the *side* would need a separate traction law for arms with nonzero contact.

## Controls and decision

[NormalSupport](../../engine/core/src/main/java/org/gastronomica/NormalSupport.java) tests an independent rigid plate above a unilateral stop. For gap h, compression prop stiffness k and unloaded length L, upward imbalance is A(p−p₀) + k max(0,L−h) − W plus a nonnegative stop reaction only at h = 0. For a sealed isothermal ideal gas p = pV/(Ah) with fixed pV. For a fully vented gap p = p₀. At 10 cm², 0.2 N and 100 kPa ambient the vented, unpropped plate at 2 mm has −0.2 N imbalance and must reach the stop for static balance. With a 100 N/m prop of length 4 mm the same vented case balances at 2 mm. A sealed pV of 0.1002 J alone supports it at 1 mm and 200 Pa gauge. See [benchmarks](reference/bench.csv) including combined support and gas. These limits use neither film geometry nor fitted forces. This diagnostic computes possible equilibria, without simulating the motion or changing the food state.

In [the full runs](reference/caps.csv) disabling added gas paths gives 110.97 N at removal, internal-only gives 97.11 N and widening ports gives 94.23 N. None supplies a demonstrated load path. The exterior option is exposure dependent, unlike the perfectly vented plate. Removing the reference weight still gives 96.88 N. Apparent vertical stability is dominated by the assumed local resistance.

**A defensible next test** would add independent axial motion to connected material pieces, traction-free post-failure surfaces except for pressure and compression, and a conservative normal and tangential law on measured remaining ligaments. Verify gravity, contact and momentum against plate and bonded-bridge limits before coupling heat. Measure projected hot gas area and simultaneous gauge pressure, side and bottom reactions, bridge thickness and failure under load. Record unknowns where resolution cannot distinguish a continuous film. A geometric rendering alone cannot select those parameters.
