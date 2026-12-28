# Lipids II · How butter can retain liquid oil

At 20 °C the AMF in [the Lipids I register](../lipids/Butter-evidence.md) had a pulsed-NMR solid fraction of 13.89% of lipid. By subtraction, 86.11% of **that fat** was liquid under that conditioning. Transferring the fraction to 20 g of catalogue butter would give 13.967 g liquid lipid, 2.253 g crystalline lipid and 3.780 g of other constituents. Neither experiment measures a free puddle.

A relatively small crystalline fraction can form a continuous network. Numerous small crystallites, their aggregates, contact strength and the parts of the network that span the specimen can support load. Liquid in voids, trapped in globules or retained by capillarity can transmit pressure while the solid skeleton resists shear. A connected liquid pathway requires a driving force and time for drainage. A visibly persistent shape during a short observation is consistent with slow creep. None of those mechanisms uniquely identifies any of the others.

## Linked evidence register

Quantities below refer to different specimens. The terms after ± are reported spreads, with no uncertainty assigned where the sources did not supply one. Frequencies, loads, times, processing and composition limit transfer. In particular, a rheology experiment on butter does not establish the SFC of its own fat at a given temperature without a corresponding phase assay.

| ID and source | Specimen and protocol | Evidence and qualification |
|---|---|---|
| M1 [Rønholt et al. 2012, §§2–3, Tables 2–4 and Fig. 3](https://www.nbi.dk/~kell/publ/2012_FoodChem_Butter_Stine.pdf) · [DOI](https://doi.org/10.1016/j.foodchem.2012.05.087) | Laboratory butters from 38% cream held 10 min at 65 °C, cooled at 0.4 K/min to 10 °C, then churned immediately or after 48 h maturation at 5 °C. LR-NMR, microscopy and cup-and-vane rheology. Triplicate study. | **Measured** unmatured vs matured, 5 °C. SFC 50.19 ± 2.18 vs 47.75 ± 3.17%, same statistical grouping. Water 27.33 ± 0.89 vs 26.39 ± 0.26 wt% exceeds typical butter moisture. Reported elastic modulus 0.30 vs 0.38 MPa (pairwise p < 0.001). Maturation increased network contact density and favoured β′ and β over α in the precursor. The reported moduli are approximate, with no full spectrum reconstructed here. |
| M2 [Dolby 1941, shear and reworking](https://doi.org/10.1017/S0022029900003629) | Wire cutting across temperatures, 12.5 °C example. | **Fitted** power-law exponents for shear rate versus wire load ranged from 8 to 15. The practical threshold depended on ability to detect flow. This cannot set an intrinsic pan yield stress in Pa. |
| M3 [Vithanage, Grimson & Smith 2009](https://doi.org/10.1111/j.1745-4603.2009.00186.x) · [Table 4, Fig. 10 and methods](https://www.researchgate.net/publication/230105959_THE_EFFECT_OF_TEMPERATURE_ON_THE_RHEOLOGY_OF_BUTTER_A_SPREADABLE_BLEND_AND_SPREADS) | New Zealand commercial butters in parallel-plate shear. Parameters for Pam’s below. | **Fitted** three retarded responses plus series elasticity and flow. The literal powers of ten give a failed magnitude comparison below. Retain as an unresolved alternative only. |
| M4 [Vithanage et al. 2011, Eq. 1, Table 1 and Figs. 1–2](https://doi.org/10.1088/1742-6596/286/1/012008) · [full text](https://iopscience.iop.org/article/10.1088/1742-6596/286/1/012008/pdf) | Same authorship group and products as M3, with P. R. Wills. Tests on Pam’s and Mainland retail butter, held in storage at 5 °C. | **Fitted** one retarded mode sufficed for the reported creep analysis. Authors considered the recovery data insufficient for fitting the same Burgers model. M3 and M4 cannot be treated as independent training and validation sets. |
| M5 [De Man & Wood 1958, oiling-off](https://doi.org/10.3168/jds.S0022-0302(58)90929-9) | Conventionally churned vs continuous production, 12 months of samples, 25 or 28 °C, filter paper. | **Measured** collected fraction relative to the starting block mass depended on season, process, block height and paper properties. Season dominated between-process differences. An absorbent receiver can modify the transport driving force. |
| M6 [Rousseau, Ghosh & Park 2009, Figs. 2–4](https://doi.org/10.1111/j.1750-3841.2008.00978.x) | Butter and margarine, pulsed-field-gradient NMR and microscopy over 28–34 °C, up to 96 h. | **Measured** in their butter at 32.5 °C, SFC decreased from 2.68 ± 0.22% to 1.85 ± 0.13% over 48 h, with droplet coalescence beyond the measurement range. Destabilisation at 34 °C occurred within 6 h. The cited ≈2.5% threshold concerns the aqueous dispersion in this protocol. No corresponding mass of surface oil was determined from it. |
| M7 [Maleky & Marangoni 2011](https://doi.org/10.1039/C1SM05154G) | Oil migration through **cocoa butter** crystallised statically or under laminar shear. | **Inferred** tortuosity 4–12.5 times greater under shear, with an estimated permeability effect around two orders of magnitude. This motivates independent permeability assays. No quantitative transfer to dairy butter. |

The M1 SFC measurements are statistically indistinguishable under that study's analysis. They are not identical. A 0.01% hypothetical shear amplitude gives in-phase stress components of 30 and 38 Pa by multiplying by the respective G′ values. This is a **derived** single-amplitude illustration. Both products showed a 10% modulus decline by 0.04% amplitude and 50% decline at 1.0% in the amplitude sweep. The paper also reports 0.1% in frequency sweeps, so these figures do not constitute an independently verified common linear range. No stress computed from those amplitudes is a yield criterion. A numerical comparison at exactly matched SFC would be a controlled assumption with independently varied structure.

## Core implementation and parameter register

[ShearCreep](../../engine/core/src/main/java/org/gastronomica/ShearCreep.java) implements a stress-controlled series chain. [ShearSpectrum](../../engine/core/src/main/java/org/gastronomica/forming/ShearSpectrum.java) instead advances parallel Maxwell elements under prescribed strain. The two coincide in a single Maxwell limit tested with both solvers. A fitted retardation time from creep is generally different from a relaxation time. No input is selected by material name. Temperature is fixed per experiment and selects the **reported fit** in [CreepStudy](CreepStudy.java) only. No mechanical response is interpolated to 30–90 °C.

M3 and M4 used approximately 25 mm diameter discs, 3 mm gap, emery-lined plates, 250 Pa stress, temperature-controlled lower plate (reported control within 0.1 °C). The 20 °C experiment allowed 30 min equilibration. The 5 °C experiment began immediately from refrigerated samples. Actual whole-material composition, lot history, fit covariance and error bars for these coefficients are unavailable here. Uncertainty in the coefficients cannot be inferred from the printed significant digits. M3 and M4 provide an alternative-model check. The parameters are recorded as interpreted from the printed tables.

| Source | Product | °C | Instantaneous shear modulus G₀ (Pa) | Series viscosity η₀ (Pa s) | Parallel (Gᵢ in Pa, τᵢ in s) pairs in series |
|---|---|---:|---:|---:|---|
| M4 | Pam’s | 5 | 1,300,000 | 150,000,000 | (470000, 46.4) |
| M4 | Pam’s | 20 | 54,000 | 12,000,000 | (26000, 46.9) |
| M4 | Mainland | 5 | 1,700,000 | 160,000,000 | (560000, 46.6) |
| M4 | Mainland | 20 | 73,000 | 17,000,000 | (37000, 47.4) |
| M3 | Pam’s | 5 | 1,309,000 | 156,000,000 | (149800, 200), (49200, 1210), (11000, 8640) |
| M3 | Pam’s | 20 | 72,300 | 12,000,000 | (7400, 240), (2500, 1500), (1200, 5190) |

M3 retardation times use the printed multiplier 10² s. Gᵢτᵢ is the Voigt viscosity. For example 7400 × 240 = 1.776 × 10⁶ Pa s versus 1.7 × 10⁶ tabulated. Using G and τ directly avoids overdetermining each pair. The 5190 and 8640 s times substantially exceed the plotted test windows. For t ≪ τ, (1−exp(−t/τ))/G ≈ t/(Gτ). Several such modes are difficult to distinguish from irreversible flow over a short observation.

### Evolution, units and energy

At a fixed shear stress σ (Pa), let y be free dashpot strain and xᵢ the strain of each parallel spring and dashpot pair. The following quantities are dimensionless except time, stress and energies per volume. For a stress jump the instantaneous spring moves quasistatically while the other strains are continuous. This neglects inertia and machine compliance.

    γ = σ/G₀ + Σ xᵢ + y
    y_new = y + σ Δt / η₀
    xᵢ_new = σ/Gᵢ + (xᵢ − σ/Gᵢ) exp(−Δt/τᵢ)
    U = σ²/(2G₀) + Σ Gᵢ xᵢ² / 2
    W_jump = (σ_new + σ_old)(σ_new − σ_old)/(2G₀)
    W_hold = σ (Δy + Σ Δxᵢ)
    D_hold = σ Δy + Σ (Gᵢ/2)(xᵢ − σ/Gᵢ)² [1 − exp(−2 Δt/τᵢ)]

U, W and D are in J/m³. Unloading returns the spring energy instantaneously, then the delayed strains relax while the series dashpot retains its offset. D integrates nonnegative viscous dissipation independently of the work calculation. For an initially unloaded specimen the recorded residual is cumulative W − U − D. An isothermal bath would have to remove the dissipation. No heat source is added to the thermal solver. Numerical evaluation uses expm1 at short times and the decaying exponential for long recovery. No fitted damage, irreversible network rupture, capillary pressure or molecular kinetics is implied by the element names.

### Numerical and empirical checks

The runner writes separate initial, loaded and unloaded rows at jumps. The CSV key is (id, fit, protocol, stage, time_s). Use recorded order at duplicate timestamps. The 300 s load and 300 s recovery follow the time windows in M4. A 30 s pulse and 300 s recovery are a **hypothetical sensitivity**. The 5 s recording interval is independent of the analytical solution. From rest the creep compliance at time t is J(t) = 1/G₀ + t/η₀ + Σ [1−exp(−t/τᵢ)]/Gᵢ. For a rectangular stress pulse of length P and elapsed recovery r the strain is σ[J(P+r)−J(r)]. Every row is checked against the corresponding analytical result. [JUnit checks](../../engine/core/src/test/java/org/gastronomica/ShearCreepTest.java) cover independent loading, reversal, unloading, refinement, long and short times, immutable branching, invalid inputs and comparison to the existing relaxation solver.

| Case | Derived γ at 300 s before unloading | Derived γ after another 300 s unloaded |
|---|---:|---:|
| M4 Pam’s, 5 °C | 0.0012234 | 0.0005008 |
| M4 Pam’s, 20 °C | 0.0204790 | 0.0062660 |
| M4 Mainland, 5 °C | 0.0010615 | 0.0004695 |
| M4 Mainland, 20 °C | 0.0145811 | 0.0044238 |
| M3 Pam’s, 5 °C | 0.0038597 | 0.0023900 |
| M3 Pam’s, 20 °C | 0.0636403 | 0.0390409 |

**Failed magnitude check.** With the M4 Pam’s 20 °C fit, the predicted 0.02048 exceeds the 0.018 upper labelled tick of Fig. 1b. M3 Pam’s 20 °C gives 0.06364 against a 0.02 upper labelled tick in Fig. 10b. The 5 °C M3 result also exceeds the labelled 0.001 in Fig. 10c. The comparison uses axis labels in the accessible text, not digitised points. The discrepancy requires the original traces, load record, table scaling and fit conventions. No decimal shift, stress rescaling or coefficient substitution was made to align the graph. The reference calculations reproduce an equation evaluated with published parameters. They cannot claim reproduction of the measured traces. Do not use them to predict free-standing shape or drainage.

## Where the water and gas go

Crystal melting, coalescence of aqueous inclusions, surface water exudation, evaporation and sustained foam have distinct balances. For future coupling, inventory the fat by phase and compartment. Partition water between trapped droplets, mobile inclusions, collected aqueous liquid, vapour and external losses. Count dissolved and suspended milk solids with the appropriate stream. Record entrained gas separately, including the initially present air volume and any release. A density change alone cannot distinguish air loss from drainage. Each crossing transfers donor enthalpy. Evaporation requires vapour enthalpy and a transport path.

**Thermodynamic check.** For pure water at 363.15 K, the [NIST Antoine correlation](https://webbook.nist.gov/cgi/cbook.cgi?ID=C7732185&Mask=4#Thermo-Phase) for 344–373 K gives log₁₀(p/bar) = 5.08354 − 1663.125/(T/K − 45.622), or 70.12 kPa. This is below 101.325 kPa ambient pressure. Saturated pure steam alone cannot sustain an atmospheric boiling bubble at 90 °C. Aqueous activity and curvature matter. Evaporation into unsaturated air and humidification or expansion of pre-existing gas remain possible. Surface temperature, humidity, wetting, diffusion, heat input and gas inventory would have to be known.

[Foam experiments in skim milk](https://pubmed.ncbi.nlm.nih.gov/21605740/) implicate casein-mediated interfacial stabilisation in aerated milk. A warm water-in-oil structure has different continuous phases, interfacial species, drainage and bubble coalescence. There is no measured butter foam lifetime or phase transfer rate in this benchmark. No scripted foaming or boiling switch follows.

## Minimum independent tests

1. Match composition and processing histories, changing only one cooling or working condition at a time. Record air, water fraction, droplet size, p-NMR SFC, crystal connectivity by imaging and polymorphs by diffraction under the same temperature schedule.
2. Establish a linear strain window separately at each temperature. Obtain frequency sweeps and multiple stresses with long load, recovery and repeated loading. Check slip with multiple gaps and surfaces. Compare an amplitude-dependent yield or destructuring model only after quantifying resolution-dependent permanent drift, rest recovery and structure loss. Hold out a stress and a batch.
3. At matched internal temperature measure deflection, oil and water retained, internal mobile fraction and external dry lipid concurrently. Vary height and collection boundary independently. Compare passive drainage with a separately characterised absorbent receiver. Measure thermal contact as the wet footprint changes. Without these observations, neither the fraction released nor macroscopic spreading is determined by shear creep.
