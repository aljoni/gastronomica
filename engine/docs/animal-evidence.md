# Testing transfer across animal tissues

For the new pressure-flow approximation and independent pork study see [the assumptions](moisture.md) and [comparison](moisture-results.md). Other cuts and species require material-specific measurements.

**Research agenda.** The studies below identify quantities to measure and experiments to repeat. Gastronomica has no validated tissue-specific model for these cases. A temperature profile alone cannot establish juice retention, rendering, tenderness or safety.

## What should transfer

Reuse the finite-volume heat balance, interface fluxes and geometry definitions. Recalculate heat capacity from composition as a first estimate. Measure initial density, conductivity along the heat path, thickness and exposed area for each specimen. Establish apparatus coefficients independently and reuse them only under matching flow, contact and surface conditions.

For a new tissue, first predict temperature using measured composition and dimensions. Then test the [proposed fluid-release and protein models](meat-research.md) against separate measurements. Transfer the form of a rate law provisionally. Require evidence before sharing its coefficients, the fraction of protein available to react or a relationship between chemical state and texture.

## Priority comparisons

Each row proposes a future test. The cited experiments provide evidence for the choice of observations.

| Material | Published evidence | Test of transfer |
|---|---|---|
| Pork loin and shoulder | [Wheeler et al., Table 5](https://www.ars.usda.gov/ARSUserFiles/30400510/2000040958.pdf) compared the predictive value of collagen, sarcomere length and protein breakdown across five muscles. | Pair loin longissimus with shoulder triceps brachii from the same carcass. Match ageing, thickness and fibre direction. Test water release and shear independently. A whole shoulder also contains seams of fat and multiple muscles. |
| Chicken breast, thigh and skin | [Chen et al.](https://doi.org/10.5713/ajas.15.0840) compared composition, collagen and shear across cuts and chicken types. [Prusa and Lonergan](https://doi.org/10.3382/ps.0660990) distinguished skin removed before heating, removed afterwards and included at analysis. | Compare skinless breast and thigh first. Then add measured skin and subcutaneous fat layers. Record each layer's water and fat separately and the skin's changing contact area. Removing skin before weighing changes the definition of yield. |
| Lamb and venison | [Starkey et al.](https://doi.org/10.1016/j.meatsci.2015.11.013) found different predictors of shear and sensory tenderness across ovine muscles. [Fallow deer, Tables 2–3](https://www.mdpi.com/2076-3417/13/5/3228) report water retention, volume loss and shear across ageing and heating conditions. | Hold ageing time constant across cuts, then vary it within a cut. Record animal age and pH. Reserve a separate population for transfer testing. Farmed fallow deer cannot represent all wild game. |
| Lean cod and oily salmon | [Ofstad et al.](https://digitalcommons.usu.edu/foodmicrostructure/vol12/iss2/4/) separated released liquid by centrifugation and examined structural changes during heating. | Map thickness and lipid distribution by fillet position. Measure released water and oil separately, plus force to separate muscle segments. Centrifugal extraction measures retention under imposed force. Directly collect unforced drip for the boundary model. |
| Shrimp and prawns | [Brown shrimp calorimetry](https://doi.org/10.1016/j.jfoodeng.2016.07.010) resolved actin kinetics. A [prawn study](https://doi.org/10.1111/jfpe.13505) varied shell retention. | Test species-specific rates separately from heat penetration. Match diameter, salt treatment and shell state. A radial cylinder can approximate the middle of the tail. Measure taper, curvature and shrinkage before applying it to the ends. |
| Squid and scallop | [Squid mantle, Table 3](https://doi.org/10.1111/1750-3841.15936) combines calorimetry, microscopy and texture. [Scallop adductor, Fig. 1D](https://www.mdpi.com/2304-8158/11/13/1947) tracks soluble hydroxyproline as evidence of collagen degradation. | Compare mantle strips across fibre directions and adductors along their axis. Track contraction and connective-tissue weakening separately. A single increasing firmness variable cannot capture later loss of elasticity. |

## Cases that need additional representation

* **Offal.** [Qu et al., Fig. 4](https://s3.wp.wsu.edu/uploads/sites/1254/2021/07/359-Qu-2021-PSJ.pdf#page=7) measured shear resistance in fresh and frozen chicken liver. Record storage history, area shrinkage and drip. Establish liver-specific mechanical properties before attempting to transfer a skeletal-muscle contraction law. Heart and liver require separate evidence.
* **Bone.** [Davidson and James](https://www.math.utah.edu/~golden/resources/chantel/davidson_2000_medengphys.pdf#page=1) measured bovine cortical conductivity in three directions. This is constituent evidence only. Represent cortex, marrow and surrounding muscle separately, with appropriate moisture barriers. Test probes on both sides of the interface. Irregular off-centre bone may require more than one spatial dimension.
* **Ground meat.** [Property measurements during heating](https://doi.org/10.1006/fstl.2001.0762) and [controlled grinding experiments](https://doi.org/10.1016/S0309-1740(99)00034-0) support recording packing density, grind size, fat distribution and processing history. Measure conductivity and liquid permeability after forming. Compare identical formulations at different compaction levels before transferring intact-muscle parameters.

## Evaluation sequence

1. Fit material properties with dedicated measurements. Reserve whole animals, lots and a second heating method before estimating rates. Repeated times on one specimen remain one trajectory.
2. Freeze inputs and scoring. Compare measured and predicted depth temperatures in K, separate liquid and lipid losses in g, directional strain and instrument-specific force. Report errors by tissue and compare against the existing generic model. Keep any refit separate from the initial transfer test.
3. Use the [USDA cooking yield tables, release 2](https://www.ars.usda.gov/ARSUserFiles/80400535/Data/retn/USDA_CookingYields_MeatPoultry02.pdf) for secondary checks where preparation, trimming and edible portions match. Apply the publication's weight denominators. A change in water percentage of the remaining food cannot by itself identify water lost, and final yields cannot identify transport rates.
