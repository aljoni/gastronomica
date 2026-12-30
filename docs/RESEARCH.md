# Scientific research index

[Project home](../README.md) · [Scientific errata](ERRATA.md) · [Editorial changes](EDITORIAL.md) · [Reproduce an experiment](REPRODUCE.md) · [Download the offline inspectors](https://raw.githubusercontent.com/aljoni/gastronomica/main/docs/Gastronomica-inspectors-r2.zip) · [Cite a study](REPRODUCE.md#citation)

**One way through the science.** Start with [the pan](#lipids-xvi-to-xix). Switch off the heater. Liquid keeps arriving outside the specimen. Does the change in the specimen’s height tell us how much liquid escaped? [XX and XXI](#volume-and-confinement) put that interpretation to the test with two different instruments.

**How to use this index.** Follow each programme in order. Each entry describes a question, the observation and the limit on interpreting it. Use the links under the entry to inspect the publication at the indicated revision. Later experiments can narrow an interpretation while leaving the original calculation available. The absence of independent physical validation matters even when a numerical test passes.

| Programme | What changes? |
| --- | --- |
| [Foundations](#foundations) | From one temperature to gradients, gas retention and mechanics |
| [Dynamic Food Materials and films](#dynamic-food-materials-and-films) | Irreversible transfers, layered systems and their screen interpretations |
| [The British Kitchen](#the-british-kitchen) | From individual processes to coordinated equipment and evolving cavities |
| [Drying and contact](#drying-and-contact) | Moisture loss, shrinkage and contact across a gap |
| [Scientific Visualisation Studies](#scientific-visualisation-studies) | Reading a calculated field through sections and plates |
| [Lipids I to VI](#lipids-i-to-vi) | From internal melting to an external collector |
| [Lipids VII to XI](#lipids-vii-to-xi) | Pressure, tracer error, phase history and material motion |
| [Lipids XII to XV](#lipids-xii-to-xv) | Loss of shape, persistence and distributed release |
| [Lipids XVI to XIX](#lipids-xvi-to-xix) | Fluid support, loads and a finite metal pan |
| [Volume and confinement](#volume-and-confinement) | Where the material fits and what carries the load |

## Foundations

The first public snapshot combined several earlier studies. The version numbers below date the ideas. The links use the surviving Core 0.10.0 source and [reproduction guide](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/history.md). Its [numerical checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/verification.md) can be rerun. Recreating all historical scores would also require original measurements, extraction choices and earlier working files. See the [evidence policy](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/docs/EVIDENCE.md).

### Initial Core · Heat, water and a mixed batch

What does the thermometer miss? Energy can melt ice or carry away evaporating water. The first model follows the inventory and temperature of a well-mixed batch. A single temperature cannot locate a cold centre.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/Thermal.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/thermal.md) · [Chemistry](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/chemistry.md) · [Structure](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/structure.md) · [Tests](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/test/java/org/gastronomica/ThermalTest.java) · [Tests](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/test/java/org/gastronomica/CheckpointTest.java)

### Core 0.2.0 · Gas retention during proofing

How much of the gas produced in a dough stays there? Across 20 three-hour treatments the mean absolute error in the retained percentage fell from 44.8 to 15.4 percentage points, weighting three papers equally. Four treatments got worse. Absolute gas production in durum wheat remained poorly predicted.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/GasRetention.java) · [Method and comparison](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/retention.md) · [Tests](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/test/java/org/gastronomica/GasRetentionTest.java) · [Example](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/examples/long-proof.gastro)

### Core 0.3.0 · Spatial heat and moisture

What changes when the centre and the surface have different temperatures? Slabs, cylinders and spheres resolve internal gradients. The solver passed analytical checks but heated potato and bread too slowly and dried apple and cookie specimens too quickly in the reported comparisons.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/SpatialSolver.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/transport.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/analytical.md) · [Comparisons](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/spatial-validation.md) · [Run](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/spatial-api.md)

### Core 0.4.0 · Porous transport

Can a model that separates liquid and vapour explain moisture loss? It underestimated all 27 carrot moisture ratios and all 12 pork loss estimates. A simpler empirical comparison performed better for biscuits. The direction of error depended on the measured quantity.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/PorousSolver.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/moisture.md) · [Comparisons](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/moisture-results.md) · [Run](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/moisture-cli.md)

### Core 0.5.0 · Shrinkage and material state

Can water loss predict a change in dimensions? Allowing half the lost water volume to reduce the envelope improved on fixed dimensions for raspberry and banana. The best coefficient differed between materials. A separate comparison put all eleven yolk setting onsets too early.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/Deformation.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/deformation.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/deformation-verification.md) · [Volume comparison](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/shrinkage-evaluation.md) · [Setting](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/material-state.md) · [Reaction checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/reaction-audit.md)

### Core 0.5.0 · Fat-rich cooking media

How much of a fat remains solid? The medium study uses solid-fat and calorimetry evidence under particular conditioning histories. A phase fraction alone cannot say how much oil flows away. Lipids I revisits the temperature limit.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/CookingMedium.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/medium.md) · [Study](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/labs/macos/docs/MediumStudy.md)

### Core 0.6.0 · Strip mechanics and receiving plate

Can a strip shorten, curl and lose liquid together? Given measured loss, the directional calculation had 0.45 percentage points mean absolute error in longitudinal shrinkage in the pork comparison. It still underestimated volume loss by 17.67 points on average. Curling depends on assumed stiffness.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/StripMechanics.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/strip-mechanics.md) · [Comparison](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/strip-comparison.md) · [Receiver](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/pool.md) · [Tests](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/test/java/org/gastronomica/StripMechanicsTest.java) · [Run](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/strip-cli.md)

### Core 0.7.0 · Independent environments and baking

Can a centre keep warming after removal from the oven? In a rack transfer the outer layers cooled while the centre warmed briefly. The prescribed oven model missed all nine targets in the 90 mm comparison within 90 minutes. The British Kitchen later gives the oven its own heat inventory.

[Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/Oven.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/oven.md) · [Comparison](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/toast-comparison.md) · [Tests](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/test/java/org/gastronomica/OvenTest.java) · [Run](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/oven-cli.md) · [Lab](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/docs/BAKING.md)

## Dynamic Food Materials and films

The [dynamic studies](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/docs/DYNAMIC.md) let the arrangement of food change as it cooks. The [Java 21 replay guide](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/docs/studies.md) covers the five later investigations below. The [film notebook](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/cinema/README.md) separates the experiments from camera and editing choices. A film shows a calculation, with the same limitations as its underlying model.

### The Science of Cooking

Which parts of the film can a viewer reproduce? Five histories preserve the starting conditions and interventions. The two steak scenes also differ in thermal history and geometry. They cannot isolate the effect of adding butter.

[Film](https://youtu.be/MLorS1j9eEc) · [Experiments](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/cinema/experiments.json) · [Replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/cinema/reproduce.py) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/cinema/expected.sha256) · [Production](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/cinema/cooking/README.md)

### Fire and Ice

What survives a turn on a hot plate? In a partially frozen panel the calculation still found 52.43 g of ice at the 240 s turn and 2.62 g at 780 s. The two-dimensional model idealises the starting material. Local refreezing is sensitive to grid size.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/fire/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/fire/Trial.java) · [Evidence](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/fire/Cold-evidence.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/fire/verification/test-design.md)

### Breaking Apart

Does molten fat reach the pan? In a frequently stirred 150 g bed of mince, 21.68 g of molten lipid remained inside and the receiver held 0.305 g. A scaled published comparison lost 7.95 g under different cooking and drainage conditions. Refining the depth grid reversed a small temperature contrast.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Study.java) · [Mechanics](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Mechanics.md) · [Comparisons](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Findings.md)

### The Art of Scrambling

How does stirring change egg protein aggregation? The still and frequently stirred runs gave about 24.6% and 16.4% at 120 s. Their ordering reversed by 240 s. The aggregation measure cannot determine curd size.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Study.java) · [Mechanics](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Mechanics.md) · [Comparisons](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/stir/Findings.md)

### Breath of the Wok

Which pieces touch the metal? With one starting arrangement of 91 pieces, the blade and toss protocols gave respective mean temperatures of 54.08 °C and 45.99 °C. Prescribed motions and approximate contact limit inference. The coating study preserves an earlier unstable trial.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/wok/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/WokExperiment.java) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/wok/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/wok/expected/README.md)

### The Art of Lasagne

Can the dish lose water while the pasta gains it? During a 15-minute rest after baking at 180 °C, the model lost 11.8 g overall and the sheets gained 33.1 g. This one-dimensional, 21-layer calculation is sensitive to moisture mobility and local resolution.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/lasagne/README.md) · [Source](https://github.com/aljoni/gastronomica/tree/8b004e84dd248f5d35b088e53f1609a9ec2cacff/engine/core/src/main/java/org/gastronomica/layered) · [Model](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/lasagne/Layers.md) · [Mechanics](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/lasagne/Viscoelasticity.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8b004e84dd248f5d35b088e53f1609a9ec2cacff/lasagne/audit.py)

## The British Kitchen

Start with the [Phase I notebook](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md) and its [architecture](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Architecture.md). Each phase links to its own public revision. Run its instructions from that checkout. The questions narrow from appliances and meals to what happens inside one gas pocket. The chamber experiments cannot by themselves predict the rise of a pudding.

### British Kitchen I · When the oven door opens

Does the centre cool? After a 20 s opening, the oven air was 94.83 K cooler than the closed control but the batter centre differed by just 0.080 K. Both centres were still warming. The calculation tests thermal disturbance alone.

[Study](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Oven.md) · [Source](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Occupancy.java) · [Checks](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/audit.py) · [Run](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md)

### British Kitchen I · What does the next load inherit?

Reusing a hot coated plate altered heat transfer to the next specimen. In the baseline it acquired zero fat. Allowing oil transfer at separation then gave the same total pickup with different amounts inside. Weighing alone cannot identify entry.

[Study](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Carry.md) · [Source](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Carry.java) · [Transfer](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Pickup.java) · [Run](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md) · [Separation assay](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Pickup.md)

### British Kitchen I · Capillary entry into a fried shell

Can suction through a fixed shell explain the observations? The connected wetting path drew oil in, but the fixed shell missed differences between frying histories. Shrinkage can also distort a comparison of volume fractions.

[Study](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Crust.md) · [Source](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Crust.java) · [Checks](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/check_crust.py) · [Run](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md)

### British Kitchen I · Oil on the plate, on the surface and inside the material

How much oil does a second load carry away? With connected pores the egg acquired 0.8484 g from the used plate. Blocking entry but retaining a coat gave 0.0938 g. Measurements of adhesion and permeability would help select between the assumptions.

[Study](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Oil.md) · [Source](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/EggStudy.java) · [Checks](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/check_eggs.py) · [Run](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md)

### British Kitchen I · From dried haricots to a finite tomato bath

Does a separate seed coat improve hydration predictions? It helped one published curve and hurt another. Weight alone could establish neither coat permeability nor tenderness.

[Study](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Haricot.md) · [Source](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/Haricot.java) · [Checks](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/check_seeds.py) · [Run](https://github.com/aljoni/gastronomica/blob/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen/README.md)

### British Kitchen II · One clock for a working kitchen

Can active appliances resume together? A fresh Java process continued from 400 s exactly. Later sauce entry left the seed centre 4.505 K cooler at 979 s and changed the concentration history. The shared room conditions were prescribed.

[Study and replay](https://github.com/aljoni/gastronomica/blob/59b713a601eb1d6a8e6e9d0bef2df43560d872c8/kitchen/ii/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/59b713a601eb1d6a8e6e9d0bef2df43560d872c8/kitchen/ii/Integrated.java) · [Checks](https://github.com/aljoni/gastronomica/blob/59b713a601eb1d6a8e6e9d0bef2df43560d872c8/kitchen/ii/check_world.py)

### British Kitchen III · Can the model explain the rise of a Yorkshire pudding?

In the single moving layer, moisture loss offset the gain in gas volume. The calculation conserved material yet failed to account for a large hollow. Phase IV tests whether layers can separate.

[Study and replay](https://github.com/aljoni/gastronomica/blob/71deff19ddd6f333c45e9929cf5000d08d546b99/kitchen/iii/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/71deff19ddd6f333c45e9929cf5000d08d546b99/kitchen/iii/ExpansionStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/71deff19ddd6f333c45e9929cf5000d08d546b99/kitchen/iii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/71deff19ddd6f333c45e9929cf5000d08d546b99/kitchen/iii/audit.py) · [Measurements](https://github.com/aljoni/gastronomica/blob/71deff19ddd6f333c45e9929cf5000d08d546b99/kitchen/iii/Measurements.md)

### British Kitchen IV · Can a gas pocket become a load-bearing hollow?

Gaps opened and closed, but moisture loss offset nearly 10 mL of extra gas. Depth increased just 0.097 mm. The effect of the oven door was smaller than numerical uncertainty.

[Study and replay](https://github.com/aljoni/gastronomica/blob/3d85823de113f2658602ebfd841f1d0908930081/kitchen/iv/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/3d85823de113f2658602ebfd841f1d0908930081/kitchen/iv/SeparationStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/3d85823de113f2658602ebfd841f1d0908930081/kitchen/iv/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/3d85823de113f2658602ebfd841f1d0908930081/kitchen/iv/audit.py) · [Evidence](https://github.com/aljoni/gastronomica/blob/3d85823de113f2658602ebfd841f1d0908930081/kitchen/iv/Evidence.md)

### British Kitchen V · Regional expansion

Does allowing regions to rise separately solve the problem? The centre rose above the wall, yet neighbouring openings that appeared joined could differ in pressure by 90 kPa. Resolution and gas connectivity limited the result.

[Study and replay](https://github.com/aljoni/gastronomica/blob/6338b9131beb77721115056172ca2f98e6368a28/kitchen/v/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/6338b9131beb77721115056172ca2f98e6368a28/kitchen/v/SpatialStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/6338b9131beb77721115056172ca2f98e6368a28/kitchen/v/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6338b9131beb77721115056172ca2f98e6368a28/kitchen/v/audit.py) · [Overlap](https://github.com/aljoni/gastronomica/blob/6338b9131beb77721115056172ca2f98e6368a28/kitchen/v/Overlap.md)

### British Kitchen VI · What holds up the roof?

Filling the apparent gap in a Phase V section would imply 197.5 N of upward force against about 0.302 N of upper material weight. Phase VI connected gas paths and allowed solid support. The required shear strength remains unknown.

[Study and replay](https://github.com/aljoni/gastronomica/blob/eb387a6770926482a6c88e5b6de00d59af760b13/kitchen/vi/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/eb387a6770926482a6c88e5b6de00d59af760b13/kitchen/vi/ConnectedStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/eb387a6770926482a6c88e5b6de00d59af760b13/kitchen/vi/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/eb387a6770926482a6c88e5b6de00d59af760b13/kitchen/vi/audit.py) · [Load check](https://github.com/aljoni/gastronomica/blob/eb387a6770926482a6c88e5b6de00d59af760b13/kitchen/vi/Support.md)

### British Kitchen VII · What moved above the rim?

Of 35.16 mm of calculated rise, 30.14 mm came from lifting the base and 5.02 mm from gaps. Crossing the rim cannot establish that a bond failed or that the material itself expanded.

[Study and replay](https://github.com/aljoni/gastronomica/blob/20778f7fdb3a1473f0d018ef170d8ac7d6520215/kitchen/vii/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/20778f7fdb3a1473f0d018ef170d8ac7d6520215/kitchen/vii/ReleaseStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/20778f7fdb3a1473f0d018ef170d8ac7d6520215/kitchen/vii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/20778f7fdb3a1473f0d018ef170d8ac7d6520215/kitchen/vii/audit.py) · [Evidence](https://github.com/aljoni/gastronomica/blob/20778f7fdb3a1473f0d018ef170d8ac7d6520215/kitchen/vii/Evidence.md)

### British Kitchen VIII · How much work can the trapped gas do?

A 10 ms vent after failure reduced kinetic energy by 37% yet increased the failure count from five to nine. The sign of the pressure load depended on how condensation exchanged heat.

[Study and replay](https://github.com/aljoni/gastronomica/blob/ebe87b96f072318ee32cdb2e57ed747e29859af3/kitchen/viii/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/ebe87b96f072318ee32cdb2e57ed747e29859af3/kitchen/viii/SealStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/ebe87b96f072318ee32cdb2e57ed747e29859af3/kitchen/viii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/ebe87b96f072318ee32cdb2e57ed747e29859af3/kitchen/viii/audit.py) · [Refinement](https://github.com/aljoni/gastronomica/blob/ebe87b96f072318ee32cdb2e57ed747e29859af3/kitchen/viii/Refinement.md)

### British Kitchen IX · Can condensation reverse the pressure load?

In a clamped chamber gauge pressure went from −1.908 to +4.026 kPa in 1 ms. Warming outweighed the loss of vapour. Allowing the faces to move could change the sign. Phase X challenges the heat transfer assumption.

[Study and replay](https://github.com/aljoni/gastronomica/blob/f4121dff31c91363b3aa2d8f9c5ac7c4e4291b1f/kitchen/ix/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/f4121dff31c91363b3aa2d8f9c5ac7c4e4291b1f/kitchen/ix/ChamberStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/f4121dff31c91363b3aa2d8f9c5ac7c4e4291b1f/kitchen/ix/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/f4121dff31c91363b3aa2d8f9c5ac7c4e4291b1f/kitchen/ix/audit.py)

### British Kitchen X · Where does the latent heat go?

At 1 ms a single shared temperature gave +4.026 kPa gauge. With a separate wet surface and no heat return to the gas the calculation gave −6.948 kPa. Both conserved energy. The transfer path matters.

[Study and replay](https://github.com/aljoni/gastronomica/blob/d2330243053726cbd6b2f20dc264305c0f01f050/kitchen/x/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/d2330243053726cbd6b2f20dc264305c0f01f050/kitchen/x/FilmStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/d2330243053726cbd6b2f20dc264305c0f01f050/kitchen/x/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/d2330243053726cbd6b2f20dc264305c0f01f050/kitchen/x/audit.py)

### British Kitchen XI · A film, a mist, or both?

With fixed area, assigning 45% to hypothetical suspended sites gave −106 Pa gauge at 1 ms. Assigning 50% gave +250 Pa. Both signs survived timestep refinement. The partition itself needs measurement.

[Study and replay](https://github.com/aljoni/gastronomica/blob/55ab1d8da7695171827e7c5f7bc6d184b8eb97cb/kitchen/xi/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/55ab1d8da7695171827e7c5f7bc6d184b8eb97cb/kitchen/xi/MistStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/55ab1d8da7695171827e7c5f7bc6d184b8eb97cb/kitchen/xi/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/55ab1d8da7695171827e7c5f7bc6d184b8eb97cb/kitchen/xi/audit.py)

### British Kitchen XII · Where does the heat go?

In a stationary seeded chamber, finite droplet-to-gas conduction gave −4.187 kPa gauge at 1 ms. Sharing a temperature instantly gave +0.468 kPa. In a separate comparison, nearly matching pressure hid a 24 K difference in suspended temperature.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8e61289c53f665f08d843432fdee0707c093bc19/kitchen/xii/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/8e61289c53f665f08d843432fdee0707c093bc19/kitchen/xii/SeedStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/8e61289c53f665f08d843432fdee0707c093bc19/kitchen/xii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8e61289c53f665f08d843432fdee0707c093bc19/kitchen/xii/audit.py) · [Sensor design](https://github.com/aljoni/gastronomica/blob/8e61289c53f665f08d843432fdee0707c093bc19/kitchen/xii/sensors.py)

## Drying and contact

This [companion investigation](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/README.md) follows the same thin egg-white specimen through three questions. Each stage reuses a recorded input. The thermal contact calculation does not feed back into the original drying run.

### How much thickness should disappear when food dries?

A 2 mm layer on a 53 °C plate lost 99.398% of its initial water in three hours but remained 1.635 mm thick. The assumed shrinkage law imposed a floor of 1.632 mm even at complete water loss.

[Study and replay](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/DryingStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/audit.py) · [Reference](https://github.com/aljoni/gastronomica/tree/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/reference)

### Where does a drying strip lift?

At the same drying state, changing the trial stiffness reduced the fraction lying flat from 94.4% to 44.1%. Every endpoint gap was smaller than 2 µm. This static calculation leaves roughness and liquid bridges unresolved.

[Study and replay](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/ContractionStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/Mechanics.md) · [Checks](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/audit.py) · [Reference](https://github.com/aljoni/gastronomica/tree/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/reference)

### Can heat cross the gap?

The two stiffness cases differed in conductance by 125.80 W/(m² K) if all openings insulated perfectly, but by only 1.21 W/(m² K) with an idealised air path. Flat area alone cannot identify thermal contact.

[Study and replay](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact/ContactStudy.java) · [Model](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact/audit.py) · [Reference](https://github.com/aljoni/gastronomica/tree/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact/reference)

## Scientific Visualisation Studies

### Volume I · Beneath the Surface

What can a picture of a calculation hide? Eight studies and two controls include a true-scale comparison for a gap enlarged 9,000 times. Increasing the grid from 640 to 20,480 layers reduced apparent tracer crossing from 1.148550 to 0.005451 µL. The ordered control gave zero. Lighting is illustrative. This volume precedes the separate Lipids XVI investigation of the same name.

[Gallery](https://github.com/aljoni/gastronomica/blob/c4b6dd584085169d4bc7bb4cf137d25f60ebf73b/visualisation/volume-i/README.md) · [Source](https://github.com/aljoni/gastronomica/blob/c4b6dd584085169d4bc7bb4cf137d25f60ebf73b/visualisation/volume-i/geometry.py) · [Methods](https://github.com/aljoni/gastronomica/blob/c4b6dd584085169d4bc7bb4cf137d25f60ebf73b/visualisation/volume-i/METHODS.md) · [Checks](https://github.com/aljoni/gastronomica/blob/c4b6dd584085169d4bc7bb4cf137d25f60ebf73b/visualisation/volume-i/CHECKS.md) · [Run](https://github.com/aljoni/gastronomica/blob/c4b6dd584085169d4bc7bb4cf137d25f60ebf73b/visualisation/volume-i/REPRODUCE.md)

## Lipids I to VI

Run I–VI with the [pinned replay instructions](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/README.md#reproduce-a-study) in a full clone of the research branch. The runner extracts the matching revision for each chapter. Some historical tests identify the entire Core by its checksum. The [offline inspectors](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/Inspectors.md) also work without a build.

### Lipids I · What warms, what melts, what escapes?

In a sealed 20 g layer, the model predicts 13.127 g of liquid lipid at 300 s, all still inside. A separate 90 °C plate challenge reaches its last permitted step at 82.525 ms on 512 cells. That timestamp marks the limit of the heating data.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/dcc2f8374feeb0a532ebb26884365859025362ba/engine/core/src/main/java/org/gastronomica/HeatingLayer.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids/Design.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids/verify.py)

### Lipids II · From melting to mechanical release

Can the collector tell how oil became available? Two synthetic mechanisms deliver the same 9.790 g at 1,000 Pa. Halving the pressure separates them, provided the change leaves structure and viscosity intact.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-ii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/5979d68617aa011f1726a8fe84afc14782ff8542/engine/core/src/main/java/org/gastronomica/LipidExtraction.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-ii/Transport.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-ii/audit.py)

### Lipids III · From a source cell to the collecting plate

Can a specimen keep all its lipid after its crystals disappear? In the fixed three-dimensional model, closing access retains the entire 122.189 g. The open fixture delivers 30.324 g in three hours. No measured roasting yield follows.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/dcdc9ae58a677aa9c6a736e69813aec9e16126dd/engine/core/src/main/java/org/gastronomica/DrainageGrid.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iii/Spatial.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iii/origin-audit.py)

### Lipids IV · What got out, and where did it come from?

Restricting one outlet during the second hour reroutes oil into the other well. Reopening causes a surge, but the three-hour catch remains below the open control. The model prescribes initial storage and pressure in a fixed block.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iv/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/e94e92f1d73370b04de34fc3551c08d59bdaff17/engine/core/src/main/java/org/gastronomica/LiquidCircuit.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iv/Network.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-iv/independent.py)

### Lipids V · Do matching centre temperatures mean matching histories?

At the first central reading near 70 °C, the ramp-heated specimen takes about 40 minutes longer and has delivered less water and lipid than the step-heated one. This comparison uses fixed geometry and different elapsed times.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-v/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/b2282f933896975987f53e74c7cdead4eae182cf/engine/core/src/main/java/org/gastronomica/SharedPores.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-v/Formulation.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-v/audit.py)

### Lipids VI · Transport, pressure and material coordinates

Did a marked source reach the target? Mixed cells assign 6.452, 1.981 and 0.650 mg across three grids. An ordered reconstruction of the same transfers resolves no arrival under zero dispersion. The subcell mixing assumption changes the inferred route.

[Study](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-vi/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/70c1f2e390da152d2d14dd34f3f5e3223f0ade37/engine/core/src/main/java/org/gastronomica/AffineSupport.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-vi/Mechanics.md) · [Tracer checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-vi/tracer/README.md)

## Lipids VII to XI

From VII onward, follow **Study and replay** for the exact research revision, required tools and downloadable instruments. Each investigation tests a different set of assumptions.

### Lipids VII · Can the outlet mimic the material?

Throttling a synthetic column changes net exchange with the bath from 34.61 to 21.21 µL at 160 s while the chamber retains more. The outlet history alone cannot establish material stiffness.

[Study and replay](https://github.com/aljoni/gastronomica/blob/56bdad1baac9b80546bbcec6016589777faebd6d/research/lipids-vii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/56bdad1baac9b80546bbcec6016589777faebd6d/engine/core/src/main/java/org/gastronomica/ConfinedColumn.java) · [Model](https://github.com/aljoni/gastronomica/blob/56bdad1baac9b80546bbcec6016589777faebd6d/research/lipids-vii/Column.md) · [Checks](https://github.com/aljoni/gastronomica/blob/56bdad1baac9b80546bbcec6016589777faebd6d/research/lipids-vii/Qualification.md)

### Lipids VIII · What does a sample remember?

Taking liquid away changes what can melt later. The withdrawal is imposed. In a separate test, all 15 measured gel specimens showed smaller second loading loops. Both fitted memory laws predicted the opposite.

[Study and replay](https://github.com/aljoni/gastronomica/blob/4112aafc8163c833dcbde8b365785e9468c0eeff/research/lipids-viii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/4112aafc8163c833dcbde8b365785e9468c0eeff/engine/core/src/main/java/org/gastronomica/MeltSpectrum.java) · [Model](https://github.com/aljoni/gastronomica/blob/4112aafc8163c833dcbde8b365785e9468c0eeff/research/lipids-viii/phase/README.md) · [Checks](https://github.com/aljoni/gastronomica/blob/4112aafc8163c833dcbde8b365785e9468c0eeff/research/lipids-viii/Verification.md) · [Gel measurements](https://github.com/aljoni/gastronomica/blob/4112aafc8163c833dcbde8b365785e9468c0eeff/research/lipids-viii/porous/README.md)

### Lipids IX · What survives a cycle?

Can cooling reveal which fractions left? Two selective 3 g draws give a 222.98 J difference in cooling heat under reversible conversion and zero with frozen phase inventories. The assumed rates have no independent calibration.

[Study and replay](https://github.com/aljoni/gastronomica/blob/dfbb3cc5568680f4351374378b6662a0d8e9a965/research/lipids-ix/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/dfbb3cc5568680f4351374378b6662a0d8e9a965/engine/core/src/main/java/org/gastronomica/PhaseCell.java) · [Model](https://github.com/aljoni/gastronomica/blob/dfbb3cc5568680f4351374378b6662a0d8e9a965/research/lipids-ix/phase/README.md) · [Checks](https://github.com/aljoni/gastronomica/blob/dfbb3cc5568680f4351374378b6662a0d8e9a965/research/lipids-ix/Verification.md)

### Lipids X · What moves, what remains?

How fast does a film respond to a change of slope? Flow reverses immediately in this inertia-free model. At 120 s the left half holds 1.310 g after reversal versus 1.995 g at the original tilt. Local origin estimates depend on resolution.

[Study and replay](https://github.com/aljoni/gastronomica/blob/4192d570b95a7dcba93de3a05ec054d5f4b38bcd/research/lipids-x/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/4192d570b95a7dcba93de3a05ec054d5f4b38bcd/engine/core/src/main/java/org/gastronomica/TiltingFilm.java) · [Model](https://github.com/aljoni/gastronomica/blob/4192d570b95a7dcba93de3a05ec054d5f4b38bcd/research/lipids-x/flow/README.md) · [Checks](https://github.com/aljoni/gastronomica/blob/4192d570b95a7dcba93de3a05ec054d5f4b38bcd/research/lipids-x/Verification.md)

### Lipids XI · Where does the liquid go?

Reversing the drive redirects two labelled deposits through a rigid porous cube. In a separate recording test, a compressed summary passes four checks yet distorts instantaneous transfers across cell faces by 44% on average. Continuation requires the full state.

[Study and replay](https://github.com/aljoni/gastronomica/blob/3e91bea3ddb5ab6e711aadd1c4d04df3ca11d095/research/lipids-xi/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/3e91bea3ddb5ab6e711aadd1c4d04df3ca11d095/engine/core/src/main/java/org/gastronomica/PoreVolume.java) · [Model](https://github.com/aljoni/gastronomica/blob/3e91bea3ddb5ab6e711aadd1c4d04df3ca11d095/research/lipids-xi/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/3e91bea3ddb5ab6e711aadd1c4d04df3ca11d095/research/lipids-xi/Verification.md) · [Recording test](https://github.com/aljoni/gastronomica/blob/3e91bea3ddb5ab6e711aadd1c4d04df3ca11d095/research/lipids-xi/adaptive/README.md)

## Lipids XII to XV

### Lipids XII · The moment it loses its shape

Can a block get shorter without losing material? After 200 s on a heated support, a synthetic 20 mm cube stands 14.60 mm high and still weighs 7.2 g. Its elastic network stays connected even when its fusible component is fully liquid.

[Study and replay](https://github.com/aljoni/gastronomica/blob/dfdc48736e8242fcb175047522d9d8723a31dc97/research/lipids-xii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/dfdc48736e8242fcb175047522d9d8723a31dc97/engine/core/src/main/java/org/gastronomica/SoftBody.java) · [Model](https://github.com/aljoni/gastronomica/blob/dfdc48736e8242fcb175047522d9d8723a31dc97/research/lipids-xii/solid/README.md) · [Checks](https://github.com/aljoni/gastronomica/blob/dfdc48736e8242fcb175047522d9d8723a31dc97/research/lipids-xii/Verification.md)

### Lipids XIII · Matter remembers

Can stiffness return while shape stays changed? After the same thermal cycle, two simulated blocks return to within 0.001 °C of their initial temperature but differ in height by 1.40 mm. Only one model lets local stress-free lengths change.

[Study and replay](https://github.com/aljoni/gastronomica/blob/1cb2565a6b3cfece4c19ef4c195c1560b5498b1f/research/lipids-xiii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/1cb2565a6b3cfece4c19ef4c195c1560b5498b1f/engine/core/src/main/java/org/gastronomica/MemoryBody.java) · [Model](https://github.com/aljoni/gastronomica/blob/1cb2565a6b3cfece4c19ef4c195c1560b5498b1f/research/lipids-xiii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/1cb2565a6b3cfece4c19ef4c195c1560b5498b1f/research/lipids-xiii/Verification.md)

### Lipids XIV · Into the Pan

Can a block release liquid onto the plate warming it? A guided outlet deposits 101.796 mg in 480 s while the sealed control deposits none. The guide specifies where escape is possible. The plate model excludes flow underneath the block.

[Study and replay](https://github.com/aljoni/gastronomica/blob/aaf7cbe4f197ac69bfd05d92d1336e9b9a464680/research/lipids-xiv/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/aaf7cbe4f197ac69bfd05d92d1336e9b9a464680/engine/core/src/main/java/org/gastronomica/PanRig.java) · [Model](https://github.com/aljoni/gastronomica/blob/aaf7cbe4f197ac69bfd05d92d1336e9b9a464680/research/lipids-xiv/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/aaf7cbe4f197ac69bfd05d92d1336e9b9a464680/research/lipids-xiv/Verification.md)

### Lipids XV · Breaking Free

Does a surrounding film mean liquid travelled around the specimen? All four eligible sides supply liquid in the open test. With supply restricted to one side, the far face stays effectively dry. The possible paths are prescribed and wetting remains separate.

[Study and replay](https://github.com/aljoni/gastronomica/blob/8f6be141d3297315e852b17e072321c365f4b23a/research/lipids-xv/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/8f6be141d3297315e852b17e072321c365f4b23a/engine/core/src/main/java/org/gastronomica/IslandRig.java) · [Model](https://github.com/aljoni/gastronomica/blob/8f6be141d3297315e852b17e072321c365f4b23a/research/lipids-xv/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/8f6be141d3297315e852b17e072321c365f4b23a/research/lipids-xv/Verification.md) · [Obstacle replay](https://github.com/aljoni/gastronomica/blob/8f6be141d3297315e852b17e072321c365f4b23a/research/lipids-xv/trace/Diversion.md)

## Lipids XVI to XIX

### Lipids XVI · Beneath the Surface

Who carries the load when the pump stops? Both ports read zero gauge pressure at 13.05 s, yet the closing gap still drives liquid out and supports the guided body. The rails take over later. This calculation assumes a flooded slit.

[Study and replay](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-xvi/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/engine/core/src/main/java/org/gastronomica/Clearance.java) · [Model](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-xvi/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-xvi/Verification.md)

### Lipids XVII · The Nature of Fat

**[GS-2026-003](ERRATA.md#gs-2026-003) · 30 December 2026.** Read the radial flow scale as 0–1.6 × mean. [Corrected R2 laboratory](https://raw.githubusercontent.com/aljoni/gastronomica/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/downloads/r2/The-Nature-of-Fat-r2.zip) · [Checksum](https://github.com/aljoni/gastronomica/blob/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/downloads/r2/SHA256SUMS) · [Display test](https://github.com/aljoni/gastronomica/blob/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/Verification.md#r2-display-regression). The study links below preserve the original edition.

Can two devices collect the same amount while supporting different loads? In a clamped gap, only one of two matching delivery histories generates enough pressure force to overcome 5 mN. Both require liquid already in the gap.

[Study and replay](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/engine/core/src/main/java/org/gastronomica/Bridge.java) · [Model](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/Verification.md)

### Lipids XVIII · Breaking Contact

**[GS-2026-003](ERRATA.md#gs-2026-003) · 30 December 2026.** The radial flow scale ends at 1.6 × mean. [Corrected R2 laboratory](https://raw.githubusercontent.com/aljoni/gastronomica/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/downloads/r2/Breaking-Contact-r2.zip) · [Checksum](https://github.com/aljoni/gastronomica/blob/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/downloads/r2/SHA256SUMS) · [Display test](https://github.com/aljoni/gastronomica/blob/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/Verification.md#r2-display-regression). The study links below preserve the original edition.

Can stored pressure lift a lid? A finite charge lifts a counterbalanced lid about 4.16 µm under a net 5 mN load. A smaller charge reaches the collector without lifting it. The disk starts flooded and the experiment supplies the initial pressure.

[Study and replay](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/engine/core/src/main/java/org/gastronomica/Bearing.java) · [Model](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/Model.md) · [Checks](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/Verification.md)

### Lipids XIX · Into the Frying Pan

**[GS-2026-004](ERRATA.md#gs-2026-004) · 30 December 2026.** In Studio 0.3.0-alpha the Liquid map shows a cell mass fraction. Use Inventory for the whole specimen. This notice concerns the application display.

The [published film](https://www.youtube.com/watch?v=C9bndMo9qMU) visualises this calculation and its earlier switch-off branch. The later volume and confinement studies use different apparatus.

What continues after switch-off? In Direct, about 70% of the liquid present outside the specimen at 360 s leaves after the heater stops at 180 s. The synthetic body loses 41.29% of its peak height and 4.20% of its mass. The small difference against continuous heating reverses with refinement. XX tests whether the recorded geometry can hold a dense mixture.

[Study and replay](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/README.md) · [Core](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/engine/core/src/main/java/org/gastronomica/PanPatch.java) · [Model](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/Direct.md) · [Checks](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/Verification.md) · [Volume audit](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/release/README.md) · [Watch the film](https://www.youtube.com/watch?v=C9bndMo9qMU)

## Volume and confinement

### Lipids XX · What makes a fat melt?

**[GS-2026-002](ERRATA.md#gs-2026-002) · 30 December 2026.** Expelled matter carries enthalpy. The bath supplies or removes heat. The links below open R2. The first edition is preserved alongside it.

Height fell in the XIX calculation. Could the cellular inventory still fit? A dense, immobile 900 kg/m³ matrix would overfill some cells even without the convertible material. This rules out that interpretation of the old geometry. In a separate synthetic column, equal-density melting alone leaves the height unchanged. The liquid withdrawal rate here is imposed. Partial cooling can distinguish residues that full cooling cannot.

[Report](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/README.md) · [Guide](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Guide.md) · [Model](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Model.md) · [Evidence](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Evidence.md) · [Criteria](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Criteria.md) · [Verification](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Verification.md) · [Reproduce](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Reproduce.md) · [Inputs](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Cases.csv) · [Figure](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/figures/Column.svg) · [Core](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/engine/core/src/main/java/org/gastronomica/DenseColumn.java) · [Full study](https://github.com/aljoni/gastronomica/tree/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx)

<details>
<summary>Original publication and evidence</summary>

[Report](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/README.md) · [Guide](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Guide.md) · [Model](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Model.md) · [Evidence](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Evidence.md) · [Criteria](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Criteria.md) · [Verification](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Verification.md) · [Reproduce](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Reproduce.md) · [Inputs](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Cases.csv) · [Figure](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/figures/Column.svg) · [Core](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/engine/core/src/main/java/org/gastronomica/DenseColumn.java) · [Full study](https://github.com/aljoni/gastronomica/tree/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx)

</details>

### Lipids XXI · What holds a fat together?

**[GS-2026-001](ERRATA.md#gs-2026-001) · 30 December 2026.** Closed contains 1.100250 g of liquid at 180 s. Of that, 0.668250 g melted during heating. The links below open R2. The first edition is preserved alongside it.

What happens when a retained liquid shares a load with the surrounding structure? In the matched-stroke control, both columns reach 5.700 mm with 108.000 mg collected. Opening the outlet for 120 s yields another 18.651 or 6.166 mg depending on the loading history. An assumed permanent frame carries stress. A separate receiver test addresses the XX discontinuity. Neither result establishes the formation or failure of a real fat crystal network.

[Report](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/README.md) · [Guide](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Guide.md) · [Model](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Model.md) · [Evidence](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Evidence.md) · [Criteria](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Protocol.md) · [Verification](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Verification.md) · [Reproduce](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Reproduce.md) · [Inputs](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Cases.csv) · [Figure](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/figures/Timing.svg) · [Core](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/engine/core/src/main/java/org/gastronomica/ConfinedBed.java) · [Full study](https://github.com/aljoni/gastronomica/tree/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi)

<details>
<summary>Original publication and evidence</summary>

[Report](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/README.md) · [Guide](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Guide.md) · [Model](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Model.md) · [Evidence](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Evidence.md) · [Criteria](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Protocol.md) · [Verification](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Verification.md) · [Reproduce](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Reproduce.md) · [Inputs](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Cases.csv) · [Figure](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/figures/Timing.svg) · [Core](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/engine/core/src/main/java/org/gastronomica/ConfinedBed.java) · [Full study](https://github.com/aljoni/gastronomica/tree/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi)

</details>

[Back to the index](#scientific-research-index) · [Evidence and reproduction](REPRODUCE.md) · [AI assistance](AI-DEVELOPMENT.md) · [Propose a correction](../CONTRIBUTING.md)
