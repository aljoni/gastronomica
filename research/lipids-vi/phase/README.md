# Lipids VI · Which energy travels with the liquid?

A uniform heating ledger can move an intact experimental lot between holders. Its bulk enthalpy and solid fraction alone cannot determine how much heat an extracted gram of oil would carry. The observed transition also cannot establish what fraction can leave the network.

## Reproduction

From research/lipids-vi with JDK 21, export CP as an absolute path to the compiled Core classes, then run

~~~sh
sh phase/run.sh /absolute/new-directory
~~~

The launcher uses Java source mode, the archived Core resource table, [Lipids I knots](../../lipids/paths.csv) and [LipidHeating](../../../engine/core/src/main/java/org/gastronomica/LipidHeating.java). Outputs are lots.csv and partition.csv. No source material changes.

## What transferred

Use the inherited AMF-2024/dsc/1 branch. For mass m, fat fraction f and starting datum 10 °C,

    H(T) = m [cp (T−10) + f Q(T)]
    Q(T) = 61960 [D(10)−D(T)] J/kg lipid
    crystalline mass = mf N(T)          liquid mass = mf [1−N(T)]

N and D are the normalised p-NMR and DSC-derived solid fractions, with piecewise linear interpolation. For the catalogue benchmark, f = 0.811 and cp = 2398.19 J/(kg K), a constant **sensible** estimate. Add the excess exactly once. See [Lipids I](../../lipids/Butter-evidence.md) for the 17.9% water, 0.9% protein and 0.1% lactose composition assumptions and [Lipids II](../../lipids-ii/Thermal-evidence.md) for same- and different-source contrasts.

Start two hypothetical lots of this formulation at 12 g and 10 °C, and 8 g and 20 °C. Supply each successive enthalpy increment through Core and invert it to temperature. At 30 °C transfer each entire lot from its source slot to a separate receiving slot. Preserve initial temperature, supplied heat, identity and constituents. Reject mismatched receiving datum or profile, partial removal, repeated removal from the empty source and cooling. Continue to 35 °C. Check direct versus stepped energy, each mass partition, total energy and the analytical endpoints. This zero-duration operation assumes no heat leak, shear, phase selectivity or holder capacity. It is a ledger test, without physical mixing.

* Initial 329.338 J plus 1362.806 J supplied gives 1692.144 J stored above the 10 °C datum. The sum closed at floating-point precision. Starting the warmer lot at zero energy without correcting the reference would lose its 329.338 J.
* The final 16.220 g of lipid includes about 16.183 g inferred liquid and **0.0373 g inferred crystalline**. No selective release is predicted. All 13 required refusals passed across the two lanes and path checks, including 4 and 55 °C requests.
* These two histories yield equal specific end states by construction. The stored initial condition and heat supplied distinguish their histories. The heating law has no kinetic memory. It cannot predict hysteresis or independently varying structural integrity.

## A missing quantity in selective drainage

For liquid fraction x and bulk lipid excess Q, separate excess terms qₗ and qₛ need only satisfy x qₗ + (1−x) qₛ = Q. Two algebraic witnesses are (Q,Q) and (Q/x,0). At 20 °C, x = 0.8611 and Q = 21.190 kJ/kg. These two allocations agree on the entire stored energy but differ by **3.418 J per gram of liquid**. They are neither measured phase enthalpies nor uncertainty limits. No witness is used for transfer. Real multi-triglyceride drainage can also change the residual composition and invalidate the original curve. The Lipids V transport ledger uses sensible enthalpy relative to 0 °C. Changing the sensible reference alone leaves this partition undetermined.

## Measurement boundaries

* [Gerlei et al. 2024, §§2.5–2.6 and Tables 3–4](https://doi.org/10.3390/foods13203305) describe isolated anhydrous milk fat. Three determinations, separate conditioning for p-NMR and scanning calorimetry. At 20 °C the reported values were 13.89 ± 0.16% and 14.87 ± 0.16% respectively. The 61.96 ± 2.51 kJ/kg melting scale is ambiguous as a partial integral. The closed, monotone 10–35 °C calculation is a composite assumption. The original approximately 83 ms hot-face limit remains unchanged.
* [Kimura et al. 2017](https://pubmed.ncbi.nlm.nih.gov/28485052/) compared bovine intramuscular adipose DSC with the slip point of extracted fat. The association with monounsaturated content differed (R² 0.040 versus 0.505). After collagenase treatment, the tissue endpoint associated more closely with the extract slip point (R² 0.655). Method and matrix differ. The paper gives no interchangeable dairy law or full bovine phase calorimetry ledger. See [Lipids III B1–B3 and B9](../../lipids-iii/Beef.md) for the previously rejected cross-assay interpretations.
* [Sharma et al.](https://doi.org/10.1016/j.lwt.2017.05.003) varied mechanical processing in model Mozzarella. Preserve work, ageing and conditioning separately from fat fraction. The [recovery discrepancies](../../lipids-v/Dairy.md), [Halloumi slopes](../../lipids-iii/Cheese.md) and [Cheddar comparison](../../lipids/Rendering-and-cheese.md) remain assay-specific. No inference about melting-induced collapse, oiling or strand failure follows here.

For the next interface, measure matched intact tissue and extracted lipid from the same depot, with the same prehistory and heating schedule. Pair calorimetry with phase fractions, mechanical drainage and assays of the retained and collected compositions. Test heat balance of known transferred aliquots and separately constrain water and support losses. Preserve each lot's branch, conditioning, compatible datum and access law. Require evidence for selective enthalpy transport and volume closure before connecting cold phase change to the warm 3D fixture.
