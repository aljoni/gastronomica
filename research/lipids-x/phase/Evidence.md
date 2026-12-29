# Evidence and parameter register

No new physical measurements were made in this investigation. Pressure is unreported or uncontrolled here unless explicitly stated. Absence of an uncertainty or replicate count means unavailable for that observable. Source data licences are separate from the repository software licence. All source papers, images, theses and unprocessed extracts stay outside the repository.

## F · Independent feed challenge

| Item | Scope, status and use |
|---|---|
| F1 | [Kyrimlidou (2026), TU Berlin, DOI 10.14279/depositonce-26902](https://doi.org/10.14279/depositonce-26902), ch. 5, §§2.1–3.1, Tables 6 and 7. Doctoral dissertation. Published repository edition SHA-256 pinned in [separation.py](separation.py). |
| Material and preparation | 13% w/w fully hydrogenated rapeseed flakes in presaturated canola oil. Melt held at 90 °C for at least 30 min. Static 4 kg beakers, 1 or 5 days, room 21–23 °C in methods, table says 20 °C. Separate direct scraped-surface trials, heat-exchanger settings in Table 7. Distinct apparatus and feed histories. Acceleration reported in multiples of gravity. Local pressure, complete temperature histories, residence distribution and holdup unknown. |
| Measured | FAME GC with C17:0 internal standard on 8–11 mg aliquots. Saturated fatty acid (SAFA) percentage on raw materials, feed and products. The comparison uses the independent feed reference and two outlet assays. 10 operating rows from Table 6, 5 from Table 7. No per-row replicate counts, paired feed assay, absolute recovered masses, assay covariance or individual outlet uncertainty resolved. The quoted efficiency SD pertains to a derived quantity. |
| Derived | Compare feed mean against nominal blending using additive percentages. A closed split requires the feed between products under common mass normalisation. Implied yield is conditional. Shift feed within one or two reported ± widths and permit half a last decimal per endpoint. These are deterministic sensitivity tests. No fit to filter selectivity. |
| Boundary | [Repository](https://depositonce.tu-berlin.de/items/0b3937bf-9427-4343-aa03-da75b78f95ab) marks the work [in copyright](http://rightsstatements.org/vocab/InC/1.0/). Aggregate diagnostics and new analysis only. No distribution of tables, thesis, assay files or extracts. |

## K · Crystallisation after cooling

| Item | Scope, status and use |
|---|---|
| K1 | [X. Zhang, L. Li, H. Xie, Z. Liang, J. Su, G. Liu and B. Li (2013)](https://doi.org/10.3390/molecules18011036) Comparative Analysis of Thermal Behavior, Isothermal Crystallization Kinetics and Polymorphism of Palm Oil Fractions. © 2013 the authors. Licensee MDPI, Basel, Switzerland. Figs 5–6, Table 3, §§2.4 and 3. [Full text](https://www.mdpi.com/1420-3049/18/1/1036). |
| Material and preparation | Palm stearin and palm olein. GC relative peak area profiles in Table 1. Products cannot be assumed to correspond to an independently weighed common feed. Bath at 10 °C selected for both traces. Conflicting 70 and 80 °C melt preparation, both 20 min. No logged sample temperature or quantified quench lag. |
| Measured | Pulsed NMR, Bruker PC20, duplicate analyses, nominal one-minute reads. Chart markers every one or two minutes. Solid fat content (SFC) in %, digitised from the ordinate in percentage points. No raw repeats, pointwise SD or instrument precision established. |
| Derived | 50 and 40 post-zero markers. Assumed ±2 px ordinate stress, approximately 0.428 pp per marker. Independent vertical shift, fixed time axis. Table 3 model parameters carry reported spreads used for sensitivity, with no covariance. Two models fitted on the prefix of each curve. Measured suffix reserved from fitting. No cross-lot validation or direct morphology inference. [Numerical methods](Measurements.md). |
| Rights | © Zhang et al., [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). Digitised and rescaled Figs 5–6 samples in palm.csv, selected Table 3 parameters and their derivatives use the same licence. No author endorsement. Original images excluded. |

## A · Matched thermal specimen

| Item | Scope, status and use |
|---|---|
| A1 | [M. Gerlei et al. (2024), Foods 13, 3305](https://doi.org/10.3390/foods13203305), Tables 3–4. Industrial anhydrous milk fat only. [Lipids VIII transcription](../../lipids-viii/phase/material.csv) with reported spreads. Triplicate determinations. [Earlier uncertainty assessment](../../lipids-viii/phase/README.md). |
| Measured | Indirect pulsed NMR solid-fat percentages and separate DSC quantities. DSC history includes a high-temperature reset and cooling to −80 °C before a 5 K/min heating scan. Different preparation and signal basis. Neither directly measures mobile liquid or rate constants for the imposed cycles here. |
| Derived | Use only 10, 20, 30 and 35 °C. Percentage point differences × 0.01 convert to fraction differences. Heat scale 61.96 ± 2.51 J/g, multiplied by 1000 for J/kg. Weight each thermal band by the solid-fraction decrement. The model takes DSC decrement divided by SFC decrement times the heat scale as the band latent parameter. This conditional assignment preserves the original heating increments. |
| Assumptions | [IX](../../lipids-ix/phase/README.md) setup. 0.020 kg, heat capacity 2000 J/(kg K), axes in K differences and seconds. Thermal steps are ideal clamps. Rates 0.010 heating and 0.002 cooling in (K s)⁻¹ and lag 2 K span partial conversion over 100 s. Sensitivity variants deliberately change the law, lag, return speed or selected source. ±1 J applies to each baseline-corrected heat as an illustrative instrument challenge. No fitted AMF kinetics or measurement error model. |
| Rights | Gerlei et al., [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The derived numerical band weights and imposed histories use this attribution. New computations, no author endorsement. |

## B · Whole-butter effective thermal properties

| Item | Scope, status and use |
|---|---|
| B1 | [A. Nahid (2007), Massey University doctoral thesis](https://mro.massey.ac.nz/items/401f64b1-9260-4894-9d0f-868b2e823477). [Primary text](https://mro.massey.ac.nz/server/api/core/bitstreams/9a2a9704-41cc-43df-8ef1-dab33d1761b5/content). Ch. 3, Tables 3.1–3.3 and 3.13, Fig. 3.27, §3.6.1 and Table 5.4. NZ unsalted butter B16, Fritz process. Author copyright, private study. No reproduction of thesis tables, figures or full data series. |
| Material | B16 is a single sample identifier in a study of 17 products. Composition assays report 83.0% fat, 15.38% moisture, 1.45% milk solids non-fat by mass. These sum to 99.83%. Do not silently renormalise or assign the gap. Pulsed NMR on separately extracted, remelted and conditioned **fat** in Table 3.3 does not describe local phase inventories during heating of the intact emulsion. |
| Measured → fitted | Intact product DSC. Load at 0 °C, cool to −70 °C at 10 K/min, heating scan at 1 K/min, endpoint holds 10 min. The fitted enthalpy representation is discussed over −40 to +10 °C. Only the positive-temperature slope 5.01 J/(g K) = 5010 J/(kg K) is used for a controlled 4–10 °C sensitivity. It already includes unresolved transition heat. Replicate-level data, slope covariance and confidence limits not established. This slope may not apply to refrigerated, never-frozen butter. |
| Adopted | Unfrozen conductivity 0.22 W/(m K) and density 970 kg/m³ from B16 *model inputs*. Thermal conductivity estimated from composition and literature, density treated as constant. These are not directly measured functions for the new geometry. Published UPH-3 concerns a thawing pat, with initial condition and air environment different from this challenge. |
| Assumed | 20 g, 10 mm slab, sealed, fixed, identical initial 4 °C. 10 °C contact. Dimensionless contact conductance hL/k = 0.5, 5 and 50 chosen to bracket internal resistance. Independently test constant h = 100, 250, 500 W/(m² K) with a 90 °C environment solely to locate the mathematical domain exit. No empirical contact, mechanical or release law. |
| Comparison | Analytical heat conduction and mass-fixed energy storage. Neither the measurements nor the fitted enthalpy are a verification dataset for the simulated 20 g slab. Calibrate h separately and measure the heating branch after **matched** preconditioning before comparing held-out temperature profiles. |

## Why the systems stay separate

* [Lopez et al. (2005)](https://pubmed.ncbi.nlm.nih.gov/15653516/) report changing crystal organisation during cooling of anhydrous milk fat using diffraction and calorimetry. In [IX and earlier work](../../lipids-ii/Thermal-evidence.md) the observation argues against freely interchanging heating and cooling curves. No polymorph populations or nucleation rates are inferred here.
* [Rousseau, Ghosh and Park (2009)](https://doi.org/10.1111/j.1750-3841.2008.00978.x) measured aqueous droplet changes in table spreads at 28–34 °C. [Earlier evidence](../../lipids-v/Dairy.md) describes the triplicate microscopy and NMR context. Commercial salted butter, storage for hours and loss of a droplet signal cannot specify millisecond drainage or an evaporation boundary in B16.
* Water heated inside a sealed emulsion contributes to the **whole** effective enthalpy. Adding a second water capacity or AMF transition here would double count heat. Open contact would require local aqueous inventory, release versus vaporisation, liquid and vapour enthalpy on one datum, heat and vapour transport, and mass leaving the control volume. No prediction of water loss, droplet location, surface cooling, foam or separated oil follows.

## Z · Independent primary files

| Item | Scope, status and use |
|---|---|
| Z1 | [F. De Witte et al. (2023), Zenodo](https://doi.org/10.5281/zenodo.10370349), supporting [De Witte et al. (2024), Crystals 14, 142](https://doi.org/10.3390/cryst14020142). New diagnostics in open_oil.json under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The two input digests are pinned in open_oil.py. |
| Material and conditions | Palm oil melted at 70 °C for 10 min, cooled either 1 or 20 K/min to 20 or 25 °C, nominal 60 min holds. Static. No prescribed mechanical loading. Sealed DSC pans, pressure history unresolved. |
| Measured | Q1000 DSC in triplicate per programme, 5–15 mg, heat flow in W/g × 1000 to mW/g. Raw export spans 62.15 min in FC-25 versus 62.25 nominal, so restrict to common interior. Separate 0.25 g samples for de-oiling. Repeated isobutanol extraction. HPLC-RI profiles of original oil and crystalline residue. 17 complete group rows, no fill for two blank groups. Sums differ from 100% by up to 0.02 pp. One reported composition vector per condition. Independent absolute yield, extraction recovery, paired outlet assay and component uncertainties missing. |
| Derived | [Shape and recovery diagnostics](Measurements.md#open-instrument-traces-and-missing-absolute-recovery). Window averaging, two spacings and ±0.25 min clock sensitivity. No certainty of sample isothermality, affine drift or absence of overlapping reactions. Common 6% and alternative 4% yields are synthetic counterexamples below all bounds. No calibration transfer to milk fat, no independent mechanistic validation. |
