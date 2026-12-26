# Research benchmark · Equal mass, different structure

**0.6 update.** Piece identity, material coordinates, contact intervals and a common pan receiver are available for one [bonded strip](strip.md). The final section of that guide describes how to advance many pieces with a single receiver clock. The following benchmark remains prospective.

**Proposed work after Core 0.5.0 and Lab 0.2.0.** No mince simulation, new fitted coefficients or predictions are released here. The benchmark should also be useful for chopped vegetables, crumbled curd and granular doughs. Tissue damage, gas connectivity and binding laws will differ.

## Testable question

How much of the difference between an intact piece, a loose bed of fragments and a compacted patty can be explained by transport geometry alone? How much remains after separately measuring the consequences of cutting, packing and release of liquid?

Prepare virtual siblings from one parent distribution of lean and adipose material. Check every constituent mass, including resolved reducing sugars, the initial enthalpy, reaction state, initial temperature and pressure. Use the same pan reservoir, air, humidity, clock, supported constitutive laws and observation schedule. Record mass discarded or left on equipment and work supplied in any real comparison. Retain a strictly conservative, zero-work numerical control. A physical sample cannot simultaneously be minced and left whole. Use matched portions from one lot and randomise trial order.

| Case | Explicit geometry and contacts | Comparison to isolate |
|---|---|---|
| Intact | Known thickness, footprint, cut faces, internal tissue orientation and pan contact map | Single-body reference, refined through depth and at edges |
| Loose | Seeded number or mass distribution of sizes, shape factors, fat allocation, bed depth, interstitial voids, neighbour and pan contacts | Surface availability, effective path lengths and contact intermittency |
| Compacted | The same surviving fragments as the loose branch at a measured packing fraction, footprint and pressing history | Contact network, gas escape and damage from compaction |

First hold constitutive properties fixed. Compare at a common nominal footprint as well as freely arranged samples. Record thickness and true contact separately. Next introduce measured changes in permeability, membrane disruption, anisotropy and water or lipid retention one at a time. Finally prescribe reproducible stirring, breakup and turning histories. Do not presume that a greater geometric surface speeds cooking. Occlusion, evaporative cooling, pooling and poor plate contact can act in opposite directions.

## What today's implementation exposes

* `Mixture.split` partitions a homogeneous load and its ledger. `Action.GRIND` adjusts a characteristic particle size, mixing and structure. Neither produces distinct spatial bodies, newly exposed faces or a distribution of temperatures. `combinedWith` homogenises information that an assembled bed would need.
* A lower average density in a slab does not specify inter-fragment contacts. `MoistureLaw` estimates unfilled space within a control volume. A gas-filled gap between particles has different connectivity and thermal resistance. Avoid counting its volume again in tissue porosity.
* `RimCoupling` demonstrates a conservative thermal link with a specific two-zone geometry. It lacks arbitrary neighbours, water or fat links and changing contacts. `CookingMedium` can receive water and sensible heat. It has no incoming lipid balance, independent aqueous pool or spatial flow. Dry-pan exudate leaves the current domain.
* Lab supports a single preset assembly and an optional charge. A decorative pile would leave both the physics of contact and the depth-to-material mapping unspecified. The next renderer must consume physical piece or class IDs and a placement map. A stochastic appearance seed cannot substitute for a recorded physical packing seed.

## Three levels of detail

| Representation | State and assumptions | Verification and limits |
|---|---|---|
| Effective bed | One or several moving columns with separate tissue and bed void fractions. Use measured effective conductivity, gas permeability, specific exposed area and contact fractions. | Recover the compact limit for vanishing gaps and perfect contact. Measure bias against the next level. A mean cell cannot describe hot and cold fragments within it. |
| Size and contact classes | Group fragments by diameter, composition and contact state, with conservative exchange between classes. Carry a depth profile per representative class where internal gradients matter. | Refine bins, test the one-size limit, compare mass-weighted temperature quantiles and released liquids. Mixing assumptions discard individual trails. |
| Resolved pieces | Stable IDs, material coordinates, measured or seeded poses and a sparse neighbour graph. Use thermal nodes or short columns per piece. Contact changes are events. | Compare with analytical pair exchange, mesh refinement and repeated seeded packings. Advance in proportion to active cells and links using neighbour search. Full fluid dynamics and force-resolved collisions require separate evidence. |

For spherical equivalents of diameters dᵢ and counts nᵢ, geometric area per solid-envelope volume is 6 Σ nᵢ dᵢ² / Σ nᵢ dᵢ³. This gives 6/d for identical spheres. A measured shape factor can change the area. Partition it into exposed air, liquid, plate, occluded and neighbour patches without overlap. The total plate contact cannot exceed available plate area. A class distribution specified by mass needs density and size conversion before using number-weighted sums. Sample then reconcile the final volume and component budgets. Publish realised moments, including any reconciliation.

If ε is bed void fraction outside particle envelopes and φ is internal gas fraction within an envelope, the combined geometric gas fraction for gas-filled gaps is ε + (1 − ε)φ. Liquid occupying gaps reduces gas volume. Effective connectivity requires an independent law.

## Conservative operations and contact

1. Represent subdivision by overlap weights from each parent cell into identified children. Weights per parent sum to one, including separately recorded waste. Transfer extensive components, phase masses, enthalpy and transformed substrate quantities. Reconstruct temperature from the receiving enthalpy and phase relation. Preserve material-specific irreversible histories on subcells. Averaging peak temperatures or dose across incompatible materials can erase damage.
2. Rebuild orientation, exposed surfaces, neighbour area, path lengths and applicable resistances before the next step. Model mechanical work, heat, expelled material and changed binding capacity as explicit terms when supported. Compaction can add interfaces without erasing them. Reserve destructive blending for a separate action.
3. Evaluate each pair once. For contact area A with effective conductance h, transfer heat h A (Tᵢ − Tⱼ) in W from i to j, with equal and opposite signs. Carry sensible and phase enthalpy with mass fluxes. Bound the sum of simultaneous withdrawals by donor availability. Use separate balances for liquid water, vapour, retained molten lipid, expelled lipid, pan pools and any discarded material. Melting alone gives no outflow.
4. Persist graph revision, parentage, material-frame coordinates, random generator version and state, contact schedule, sample and medium ledgers. Use deterministic pair ordering and commit a complete step atomically. Stirring changes location and contacts. It must not reset the local reaction history.
5. In Lab, draw instances linked to those fields or show clearly labelled class-level reconstructions. Rebind a split without duplicating mass or teleporting a browned face. Display the number of simulated pieces or classes separately from decorative instance count. Validate numerical replay with rendering disabled and at each visual quality.

## Proposed checks before experimental scoring

Test a split and exact reunion without forcing, repeated random cuts of heterogeneous hot and cold cells, insulated mixing, zero-contact isolation, symmetric equal-temperature links and convergence in spatial, temporal and size resolution. For two well-mixed isolated nodes of fixed heat capacities C₁ and C₂, the temperature difference decays as exp[−h A (1/C₁ + 1/C₂)t]. Total energy stays constant. Check that permuting labels and graph storage order preserves results within an announced tolerance. Test that a stir without heat, work or material loss preserves the joint distribution of material and history. Report residuals in kg and J at each event as well as at the end.

Predeclare measurement locations and times, contact treatment, cohort split, uncertainty and exclusions. Compare fixed whole-slab and effective-bed baselines to refined models. Score temperature trajectories at matched probes, water and lipid loss separately, retained mass, dimensions, available plate area and spatial variation. For loose material use a distribution over tracked fragments or mass quantiles. There is no single anatomical centre. Collect separate mass and composition for the pan pool and drained product. Pair calibrated optical measurements with chemical evidence before interpreting colour as reaction yield. Freeze predictions before opening a new matched holdout. Publish all seeds and failures.

## Evidence to use in planning

* [USDA cooking yields, ground beef](https://www.ars.usda.gov/arsuserfiles/80400525/data/retn/usda_cookingyields_meatpoultry.pdf#page=32) includes ground-beef crumbles by fat group and cooking method. The entries are endpoint context with method and drainage confounds. They cannot isolate the effect of mincing.
* [Mass transfer evolution during frying](https://www.sciencedirect.com/science/article/abs/pii/S026087740500316X) tracks burger water and fat losses, diameter and porosity under frozen, double-sided frying. Those conditions require additional phase physics for direct replication.
* [Permeability and mass transfer during frying](https://www.sciencedirect.com/science/article/pii/S0260877405000981) motivates permeability measurements across tissue states. [Pan frying with experimental and computational results](https://www.sciencedirect.com/science/article/pii/S0260877423003813) motivates separating volume change from weight loss.

These are screened development references. No matched three-way holdout is claimed. Experimental research only. No safety or consumption judgement follows from the proposed comparisons.
