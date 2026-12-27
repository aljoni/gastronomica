# Haricot hydration and swelling

Use the unsalted, untreated navy bean controls. These studies concern different lots of *Phaseolus vulgaris*. A fitted curve checks a calculation. An independent series challenges its transfer to another lot. Neither establishes predictive accuracy in sauce.

## Matched starting material and a discrepancy

[Ghafoor et al., 2014, §§2–3, Table 1](https://doi.org/10.1016/j.ultsonch.2013.05.016) ([repository](https://arrow.tudublin.ie/schfsehart/114/)) used UK navy beans, duplicate control beakers, 20 g total solids equivalent in 100 mL water at 16 °C. Exclude sonication. Use dry basis X = kg water / kg dry solids, wet fraction X/(1+X).

* X₀ = 0.1032 ± 0.0025 kg/kg dry, equivalent to **9.355% water by starting mass** at the mean. As-received mass 0.215 ± 0.014 g per seed implies 0.19489 g dry solids and 0.02011 g water at the means. The five-observation means for length, width and depth were 8.90 ± 0.493, 5.90 ± 0.245 and 5.04 ± 0.171 mm.
* Their equivalent radius 3.0095 ± 0.071 mm is a **transport length**. Combining it with 0.215 g gives 1,883 kg/m³. The ellipsoid from mean axes gives radius 3.2102 mm and 1,552 kg/m³. Neither is compatible with the constituent-volume calculation in [MoistureLaw.prepare](../engine/core/src/main/java/org/gastronomica/MoistureLaw.java#L24). Use separate physical volume. Changing the fitted length while preserving the fixed-sphere response requires preserving D/R².
* The whole-seed fit reports D = 1.36 × 10⁻¹⁰ m²/s and X∞ = 1.1437. With no solids loss, this would give 0.41778 g at equilibrium. D already lumps entry and interior paths together. Adding another coat resistance is a sensitivity experiment unless re-estimated.

Reconstruct normalised gain Y = (X − X₀)/(X∞ − X₀) by Eqs. 5, 7 and 9. Each fit has its own normalisation. The Weibull curve does not independently establish the Fick fit's X∞. Run this with Python 3, seconds and metres.

```python
from math import exp, expm1, pi
for hours in (.25, .5, 1, 2, 3, 4):
    t = 3600 * hours
    u = pi**2 * 1.36e-10 * t / .0030095**2
    sphere = 1 - 6/pi**2 * sum(exp(-n*n*u)/(n*n) for n in range(1, 61))
    first = 1 - 6/pi**2 * exp(-u)
    weibull = -expm1(-(t/12719.87)**1.13)
    print(hours, *(round(y, 5) for y in (sphere, first, weibull)))
```

At 1 h the three calculated fractions are **0.62488, 0.64343, 0.21352**. At 4 h they are **0.92802, 0.92805, 0.68352**. The late-time one-term truncation starts at 0.39207, which is inadmissible at zero time. Even the full spherical series disagrees with the authors' preferred empirical fit. The precise source of the discrepancy remains unresolved. Do not adjust the units or radius to force agreement.

### How the protocol maps the measurements

[Haricot.seed](Haricot.java) represents 100 equal particles with 21.5 g total starting mass, including 19.48876 g initial dry matter. A mobile, sucrose-equivalent tracer comprises **1% of that dry matter** (0.19489 g for the population). The other 19.29387 g stays fixed. This is a trial partition, not a measured sugar analysis. The model assigns a uniform skeleton density of 1,450 kg/m³ and heat capacity of 1,700 J/(kg K), tracer density of 1,550 kg/m³ and initial gas volume fraction of 0.05. Keep these assumptions distinct from the measured UK values.

The additive specific volume per kg of initial dry matter is `(.99/1450 + .01/1550 + X₀/997)/.95`. This gives an initial physical radius of 3.38608 mm per seed and a rescaled D of 1.72165 × 10⁻¹⁰ m²/s at 16 °C. The reference comparison scales water to five times initial dry mass. The main treatment uses 100 g water. With a 59 µm coat, uniform initial dry density gives about 5.14% of dry solids in that shell. The independent historical composition below is a check on scale, not the source of this partition. The optional coat alters diffusivity only. The study mentions a 4.5 h soluble-loss check. Treat the extended model traces to 8 h as mathematical comparisons with no assumed 8 h observation.

Use the initial dry mass as denominator throughout the protocol. Once solute is mobile, `water_per_ref` differs from a ratio using current dry solids. Net mass gain also includes inward salt and acid-equivalent tracer and subtracts exported native solubles.

## A second lot at two bath temperatures

[R. Ramaswamy, Ohio State, 2007, ch. 6](https://etd.ohiolink.edu/acprod/odb_etd/ws/send_file/send?accession=osu1190122901&disposition=inline#page=136), §§6.2–6.3, Fig. 6.2. Sorted 20 g samples as received (17.6056 g initial dry solids), initial X₀ = 0.136, 40 g distilled water, triplicate drained and blotted weights, no correction for solids lost. The two constant treatments are 24 ± 1 and 55 ± 1 °C. The third started at 55 °C and cooled naturally toward 24 °C with no published temperature trace here. The comparison assumes 93 particles from the unrelated UK mean mass and an isothermal start. The study specifies bath temperatures but gives no separate starting temperature for these seeds.

Approximate net gain in g per 100 g dry beans, read independently from selected plotted markers. The original PDF SHA-256 was `22a410aff4d8e75879e8b4d1bc388b2831a7a56f3a6278806ffdf4beec586b99`. To inspect, render PDF page 136 at 180 dpi. Plot bounds span pixels x=457–1161 for 0–180 min and y=904–504 for 0–120. Convert marker ordinate y using 0.30 × (904 − y). Allow about two units reading uncertainty due to symbol width and overlap, separate from biological scatter.

```csv
minutes,THER24,THER55,THER55CONV
0,0,0,0
15,31,67,57
30,57,86,72
60,73,92,81
90,83,95,91
120,88,95,95
180,97,95,102
```

Table 6.1 and §6.3.2 support oven-dry normalisation by comparison of starting water and post-pressure mass gains. Compare 100 × (current blotted mass − starting mass) / starting dry solids, also reporting sensitivity to using starting as-received mass as denominator (divide by 1.136). Do not equate net gain with water ingress when solids escape. In Table 6.2 the Peleg constants have the numerical scale of percentage units despite Eq. 6.1's g/g wording. Prefer the plotted values. The hot plateau and small late difference do not justify extrapolating one Arrhenius fit to a boil.

For the natural cooling control only, Fig. 6.5 (PDF page 139) shows volume change of about 0, 80, 100, 120 and 127% at 0, 30, 60, 90 and 120 min, then a plateau. Water displacement, three replicates, min/max bars. The zero baseline supports a fractional increase (final V/V₀ ≈ 2.27), whereas §6.2.5 describes a ratio. Keep this ambiguity visible. Isotropic scaling would give a linear factor of about 1.31. No paired axes or isotropy test follow from that chart.

## Entry paths, size and temperature

* [Powrie, Adams and Pflug, 1960, Table 1](https://drpflug.com/publications/044_Pflug-Studies_on_the_Navy_Bean_Seed.pdf#page=2) measured Michelite dry mass shares of 7.7% coat, 90.5% cotyledons and 1.8% embryonic axes. Cotyledons had 39.3% starch and 27.5% protein on a dry basis. With the hilum and micropyle excluded and only the lower surface exposed to distilled water near 25 °C, 25 seeds gained about 28% in 5.5 h. Selected soaked specimens for anatomical work were 11–12 × 7–8 × 8–9 mm. Do not divide by the unrelated UK dry dimensions.
* [Lischynski and Bett, Table 2](https://usurj.journals.usask.ca/article/download/884/592) measured dry coats optically. Portage and CDC Whitetrack means were 57.2 and 60.8 µm respectively. The navy group showed no significant correlation between coat thickness and post-soak penetration time. Equal-density conversion of the earlier 7.7% mass share would instead yield an outer shell 2.64% of radius, about 79 µm at 3.0095 mm. Neither gives permeability. A 59 µm coat at 3 mm spans less than one cell on a uniform 40-cell grid. Test explicit interface resistance separately from spatial refinement.
* [Mikac et al., 2015](https://doi.org/10.1016/j.mri.2014.12.001) observed localised entry and under-coat redistribution before cotyledon hydration. [Kinyanjui et al., Fig. 4](https://doi.org/10.1002/fsn3.188) reported 20 °C gains by 300 min of 39.8% and 32.5% for intact Rose coco and Pinto versus over 100% for each dehulled. These are different varieties. Neither a uniform coat nor an impermeable shell captures every entry path.
* [Zhang and McCarthy, 2013](https://doi.org/10.1016/j.lwt.2013.03.011) observed dry navy beans in distilled water at 93 °C. MRI showed approximately uniform hydration by 80 min while uptake continued more slowly. Compare the centre-to-edge contrast and mean uptake separately. No reported MRI signal threshold here defines a unique numerical completion criterion. See [texture controls](texture-evidence.md) for why acid timing requires a separate experiment.

## Core integration checks

[Geometry.sphere](../engine/core/src/main/java/org/gastronomica/Geometry.java#L43) supplies conserved reference shell volumes and a zero-area centre. [Deformation.update](../engine/core/src/main/java/org/gastronomica/Deformation.java#L30) only moves slab faces. [PorousSolver.exchange](../engine/core/src/main/java/org/gastronomica/PorousSolver.java#L411) uses vapour enthalpy, which would introduce a fictitious latent term for liquid entry. For a finite bath, debit the donor once, carrying sensible enthalpy at donor temperature. On draining, preserve the discarded liquor ledger. Check exact order-independent depletion, an insulated exchange, the full fixed-sphere series, the external-resistance limit, monotone refinement of transient profiles and replay at a bath switch.

[Kettle.copyBatch](../engine/core/src/main/java/org/gastronomica/kettle/Kettle.java#L93) snapshots the prepared sauce. It leaves the original intact. Avoid counting both. [Mixture.drain](../engine/core/src/main/java/org/gastronomica/Mixture.java#L103) separates pure water alone. [Batch.combine](../engine/core/src/main/java/org/gastronomica/Batch.java#L155) uses a buffering-weighted pH approximation. It does not solve acid speciation or calcium binding. [Structure.hydrate](../engine/core/src/main/java/org/gastronomica/Structure.java#L40) is a local index with no bath uptake. The existing kettle fibre proxy gives 0.147 min⁻¹ at 95 °C, well above the [24-accession](https://doi.org/10.1016/j.jfoodeng.2024.112186) zero-lag compression-fit range of 0.026–0.053 min⁻¹ for fresh beans. These endpoints differ. Do not reuse that proxy for haricot softening.

Experimental software. These comparisons cannot assess food safety or suitability for consumption.
