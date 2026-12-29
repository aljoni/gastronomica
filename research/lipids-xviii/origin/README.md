# The Missing Oil

Two synthetic specimens have the same temperature, the same liquid inventory, the same connected volume and the same pore geometry. Under the same test pressure, **A delivers more in the first 10 seconds. B delivers more by 80 seconds.** Their order reverses at 30.35 seconds. The earlier pressures left different amounts in the widest passages.

This is an exact result for an ideal drainage apparatus. It identifies a missing measurement for a future experiment. It establishes neither spontaneous drainage from a fat network nor pressure support under a specimen.

[Ten partial profiles and source register](register.json) · [Editable synthetic apparatus](bundle.json) · [Analysis](compare.py) · [Reference results](Reference.csv) · [Independent checks](verify.py)

## Reproduce offline

From this directory, use Python 3.9 or newer with the standard library.

```sh
sh test.sh
python3 -IB compare.py
python3 -IB compare.py --config bundle.json
```

The last two commands print the default CSV. To investigate a different pressure, copy the JSON, change `probe_Pa` and supply the new path. Try 300, 450 and 900 Pa. Keep the comparison inputs and the synthetic apparatus separate. Each file discloses its own scope. Eight decimals support regression testing. An empty interval in the CSV means no interval was calculated. Printed spreads, rounding stress tests and hypothetical assumptions are distinct. None of the intervals below assigns a confidence level.

## The calculation

A rigid holder contains several families of horizontal, circular ducts. A wetting, Newtonian liquid fills them initially. Gas externally maintained at a controlled differential pressure p displaces liquid into a pressure reference through a hydraulic resistance. The pressure margin must overcome the meniscus pressure. An ideal non-return valve on each line prevents refill. A blind family has no outlet. The apparatus retains the consequences of earlier pulses even if its dimensions, viscosity and temperature are unchanged.

For radius r, current liquid length x, surface tension γ, wetting cosine c and viscosity μ,

```text
p_entry = 2 γ c / r
dx/dt   = −r² (p − p_entry) / [8 μ (x + b)]   when x > 0, connected and p > p_entry
dx/dt   = 0                                     otherwise
```

Here b is the equivalent liquid length of a separate outlet resistance. The fixed inventory of an already filled outlet is outside the measurement plane. We count liquid crossing that plane, without claiming molecular identity at a distant collector. Each family has an independent resistance. The gas phase imposes pressure. No gas inventory is solved. This setup uses an external driver and cannot answer the internally powered lift question.

The pressure budget follows Hagen–Poiseuille resistance and the opposing Young–Laplace jump. [Chassagne et al., §2.1](https://doi.org/10.1016/j.compfluid.2018.08.024) discuss the related filling problem. Here the wet length shrinks, capillarity resists drainage and the outlet adds resistance. [Lu et al. (2020)](https://doi.org/10.3390/pr8101318) discuss entry, saturation and topology in connected networks. This illustration uses disjoint tubes. It omits cooperation between pores, invasion trapping, deformation, meniscus end effects, residual films, dynamic contact angles and thermal gradients. No network coefficients are inferred from labels or solid fat content.

**Inventory definitions.** The total remaining liquid includes all ducts. Connected liquid occupies ducts with an open path to a receiver. Pressure-accessible liquid is the part of connected inventory that can eventually drain at the specified pressure. The instantaneous mobile flux is the sum of −πr² dx/dt over flowing ducts. Released volume is its time integral. Immobile liquid in this experiment may be isolated or pressure-blocked. It remains liquid in either case. The categories overlap and must never be added as distinct masses.

**Finite update.** For each active duct, x(x+2b) decreases linearly at r²(p−p_entry)/(4μ). Solve the positive root after a pulse or stop at the exact emptying time. The implementation uses a rationalised root and rejects steps that would erase an unresolved displacement. The analytical event at zero ends the model before gas breakthrough. Pressure work pΔV pays the ideal interfacial cost 2πrγcΔx per duct and the viscous loss (p−p_entry)ΔV, with Δx the length removed. Dissipation goes to an external bath. This mechanical balance omits heat storage and thermal losses. The example does not solve phase change. Restart requires each remaining length and the apparatus settings. To recover cumulative work across pulses, retain the pulse history or the corresponding ledger too.

### Assumptions and controls

All apparatus numbers are synthetic, chosen for verifiable limits and equal-volume arithmetic. They have no empirical uncertainty distribution.

| Quantity | Setting | Why |
|---|---|---|
| Liquid length, outlet equivalent | 20, 10 mm | 2 to 1 ratio with finite resistance at depletion |
| Open families | 16 × 25, 4 × 50, 1 × 100 µm radii | Equal volume, different thresholds and resistances |
| Blind family | 1 × 100 µm radius | Same volume, zero through-flow |
| γ and c | 0.030 N/m, 0.5 | Entry pressures of 1200, 600 and 300 Pa |
| μ and comparison | 0.10 and 0.05 Pa s | Test a twofold viscosity difference |
| Density | 900 kg/m³ | Constant test conversion to mass |
| Conditioning loads | 450 and 1500 Pa | One open family versus all open families above threshold |
| Matched withdrawal | 20% of starting liquid | Less than one family's 25% capacity |
| Probe | 450 Pa for 80 s | Follow the largest open family from onset through exhaustion |

The largest nominal mean speed in these default comparisons is bounded by 3 mm/s using the highest pressure, lowest viscosity and shortest resistance. That gives a Reynolds number no greater than 0.0108 based on diameter. Laminar consistency alone leaves contact-line physics unresolved. Custom settings are mathematical experiments requiring fresh regime checks.

### One early observation reverses the ranking

The four families initially hold 2.513274 µL in total. Condition A at 450 Pa and B at 1500 Pa. Solve for each duration by bisection on delivered volume. Both retain **2.010619 µL**, including **1.382301 µL connected**. Change to a common 450 Pa probe.

| History | Preparation time | Widest open length left | Accessible before probe | Delivered in 10 s | Delivered in 80 s |
|---|---:|---:|---:|---:|---:|
| A | 187.733 s | 4.000 mm | 0.125664 µL | 0.044307 µL | 0.125664 µL |
| B | 21.223 s | 6.227 mm | 0.195617 µL | 0.037695 µL | 0.195617 µL |

In A only the widest duct drained during conditioning. It has less liquid left and offers less viscous resistance at the start of the test. It exhausts at 25.6 s. B has already lost some liquid through narrower ducts. More remains in the widest one. B catches up at 30.350278 s and empties that duct at 43.548148 s. Begin the time axis at the probe. Different preparation durations would need matching waits or independent ageing measurements in a real test.

At 300 Pa the closed valve and zero excess pressure prevent drainage. Above 600 Pa a second family can discharge. Halving μ raises A's ten-second delivery to 0.094248 µL and B's to 0.078673 µL. It leaves both 80-second results unchanged. A late endpoint can miss the viscosity effect.

A separate pair of ten-second conditioning pulses starts from full ducts. With pressures in increasing order, applying the lower viscosity during the stronger drive gives 0.499274 µL out. Applying it during the weaker drive gives 0.255034 µL. This tests alignment of resistance and forcing. It assigns no temperature curve. Reversing complete pressure–viscosity pairs yields identical final lengths in this rigid formulation. With no inflow or change in connectivity each family accumulates a scalar exposure, the time integral of the positive pressure excess divided by viscosity. This **negative control** limits any interpretation as general thermal memory.

### Verification

[The check](verify.py) independently advances the remaining volume of each duct with forward Euler and a hydraulic resistance computed from its current volume. It compares final meniscus lengths after the same preparation and the first 10 s of probing, before any duct empties.

| Equal steps per segment | 32 | 128 | 512 | 2048 | 8192 |
|---|---:|---:|---:|---:|---:|
| Maximum error in A, µm | 318.067 | 82.708 | 20.891 | 5.236 | 1.310 |
| Maximum error in B, µm | 197.789 | 50.768 | 12.778 | 3.200 | 0.800 |

The approximately fourfold reduction per fourfold refinement is consistent with first order. The default update itself integrates each constant segment analytically. Duct counts are prescribed hardware dimensions, with no spatial discretisation. Additional tests cover entry at equality, fully closed paths, depletion, matched volume, analytical crossover, pressure work, velocity scaling with viscosity at fixed configuration, restoration through JSON, split pulses, schedule order, label invariance, bad geometry and invalid interventions. Reference values are compared to 10⁻⁸ in printed units. Relative volume and work residual checks use 10⁻¹³ and 10⁻¹² respectively, independently of display tolerances.

## Which fats can supply a pressure-fed experiment?

The [register](register.json) distinguishes treatment-level comparisons from individual specimen matches. A profile records evidence and missing measurements. **None is a qualified ingredient input for a contact solver.** Keep the XVII safflower, canola and olive viscosity substitutions as controls. The 82.525 ms butter evidence stop and all chicken safeguards remain unchanged.

### Animal fats

**Duck fat under the same calorimeter programme.** [Baechle et al. (2025), Tables III and IV](https://doi.org/10.1063/5.0255813) compared untreated rendered fat to a two-hour lipase treatment. Their complete heating scans from −100 to 75 °C at 2 K/min give a treated-to-native melting heat magnitude ratio of **2.039**, ranging from 1.928 to 2.156 if each reported term is varied by its printed ± value. The separate NMR solid signal ratio at 5 °C is **0.910** with corresponding limits 0.671–1.229. A proportional rule using that one signal to scale full-scan heat fails even this adverse check. The treatments change composition, and the scan includes transitions below 5 °C. No partial-melt enthalpy or absorbed pan energy can be inferred.

The same paper suggests another test. Subtracting wide-angle X-ray crystalline percentage from NMR solid percentage gives +18.0 percentage points (pp) in native fat and **−6.2 pp** after treatment. The latter interval spans −15.5 to +3.1 pp under the same sensitivity test. Treating these instruments as measurements of nested mass compartments can give a negative inventory at the means. Their signal definitions, conditioning and sample geometries differ. Reject the subtraction as an inventory, leave the discrepancy visible and seek same-history calibration.

**Chicken fractionation fails a closure test.** [Chiu Chih Ming et al. (2002), Tables I–II](https://doi.org/10.3989/gya.2002.v53.i3.320) report abdominal fat held for 24 h, then separated by reduced-pressure filtration. Try reconstructing the parent's fatty-acid 18:2 percentage as yS + (1−y)O, where y is stearin mass yield and S and O are the two fractions' normalised chromatographic percentages. At 17.5 and 20 °C the parent exceeds reconstruction by **2.36 and 2.79 pp** respectively. Even replacing y with any weight from zero to one cannot put a mixture above both endpoints. Allowing each printed composition to move by 0.05 pp still leaves at least **1.60 and 2.30 pp**. This test rejects a lossless, directly comparable, two-product interpretation of the summaries. It does not establish actual mass loss. The total mass basis differs from the chromatographic basis. Aliquot variation, analytical recovery and unobserved streams remain unresolved. A measured oil yield cannot set a unique liquid fraction.

**Goose fat and lard.** [Soós et al. (2014), §§1–2](https://doi.org/10.1556/AAlim.43.2014.4.12) used a common crystallisation programme after heating to 80 °C. In the 5 °C bath, lard approached its plateau within about ten minutes. Goose fat showed two stages over about 35 minutes, yet no characteristic peak was identified in its separate heating thermogram. The five-minute sampling interval, differing histories and unmeasured sample cooling lags prevent kinetic transfer.

**Tallow, lard and rendered chicken.** [Ramirez-Gutierrez et al. (2026), Fig. 3 and methods](https://doi.org/10.3390/pr14203365) observed tallow shear thinning at 30 °C where the lard and chicken extracts had much flatter responses. Apparent viscosity also depended on extraction. The panel letters differ between text and caption and the two protocols give different approximate low-viscosity ranges. Treat these industrial feedstocks separately from commercial fats. Preserve [Zhou et al. (2024)](https://doi.org/10.1016/j.foodchem.2024.140736) as the Lipids VII sequential tallow fractionation control. A cumulative filtration balance cannot establish the solid fraction of unfiltered tallow.

### Dairy

**Butter.** [Rønholt et al. (2014)](https://doi.org/10.1016/j.foostr.2014.07.001) found that changing churn temperature altered the relative NMR solid signal and water droplet size without consistent separation by small-strain rheology. These lab samples included substantial water. The assays were performed on different days. Network connectivity, yield under pressure and oil delivery remain separate questions.

**Clarified butter.** [Demir and Andiç (2021), Table 1](https://doi.org/10.15237/gida.GD20118) split cultured butter between clarification treatments. At the start of storage, the 120 °C preparation minus the 60 °C preparation gives −0.27 water activity units and −0.17 pp dry matter. The dry matter groups share the authors' significance letter. The water activity contrast spans −0.30 to −0.24 under the printed spread test. Water activity cannot replace a moisture inventory. Neither observable identifies where droplets remain.

**Ghee.** At 24 °C in [Duhan et al. (2018), Fig. 2 discussion](https://doi.org/10.1007/s13197-018-3332-6), a single viscosity assigned to the rate sweep must miss at least one extreme by a factor of **4.37** or more. For a constant c, the maximum of high/c and c/low is minimised at their geometric mean. This is a bound on the reported apparent viscosities. No zero-rate value or expressed-liquid coefficient is inferred.

### Vegetable fats

**Coconut oil and heat transfer.** Use the separate phase summaries from [Kahwaji and White (2019), Fig. 7 and conclusions](https://doi.org/10.3390/app9081627) for their refined oil. In a hypothetical slab of fixed thickness h, conductance per area is k/h absent contact resistance. The liquid-to-solid ratio is **0.895**. Varying the two conductivities over the authors' printed uncertainties gives **0.636–1.250**. Even the sign of that change is unresolved. Equal conductance occurs when the thickness ratio equals the conductivity ratio. The timescale ρ cₚ h²/k depends on density too. For the same h, the ratio of timescales divided by the density ratio is 1.537, spanning 0.889–2.694 when all four properties vary independently. This is a comparison of single-phase limits. Latent heat, changing geometry and boundary resistance would enter a transition calculation. Do not attach the separate [Dhaygude et al. (2018)](https://doi.org/10.1515/hjic-2018-0015) pNMR measurements from Lipids X to this specimen. A normalised signal or a DSC heat index does not supply an absolute liquid mass.

**Cocoa butter.** [Maleky et al. (2012)](https://doi.org/10.1111/j.1750-3841.2011.02575.x) used MRI to follow liquid migration into cocoa butter from a model cream filling over 56 days at 25 °C. Static, seeded and sheared preparations showed different uptake rates. The experiment motivates retaining preparation history at equal temperatures. Its inward transfer does not identify outward permeability under load.

### A failed thermal extrapolation

[Kanagaratnam et al. (2013)](https://doi.org/10.1016/j.jfoodeng.2013.03.021) report centrifugal oil-binding capacity in a 90% palm oil and 10% palm stearin shortening after three thermal exposures. Test the restrictive hypothesis that the assay reads a surviving fraction B/100 = exp(−kt) of an initially fully bound pool and that log k is linear in 1/T. T is absolute and t is the conditioning time in hours. This is our exploratory hypothesis. The centrifuge acts separately.

Two eight-hour treatments at 25 and 40 °C determine k₁ and k₂. Define q = (1/T₁−1/T₃)/(1/T₁−1/T₂). Then k₃ = k₁^(1−q) k₂^q. At 70 °C for two hours the extrapolated capacity is **69.49%**, against **89% reported**. Varying each calibration reading by 0.5 pp gives 21.67–86.92%. Those extrema follow from q > 1 and monotonicity. The smallest remaining miss after varying the third reading too is 1.58 pp. This only tests whole-percent rounding. Experimental and preparation uncertainties could be larger. The unchanged 94% capacity at the second calibration point would itself be closer to 89%. Additional model complexity has no demonstrated advantage here.

The 70 °C treatment crossed a melting regime. The first two readings cannot determine subsequent reformation, assay effects or the starting bound fraction. All three summaries were known during design. This failed extrapolation has no status as blind validation. No estimated rate is passed to a physical material model.

## Discriminating experiment and remaining gaps

Start with a transparent, measured capillary bundle with separate taps, outlet resistance measured at the working temperature and an independently characterised check valve. Image every wet length. Measure the time series of pressure at both ends and the delivered volume. Resolve early and late delivery. The ten-second contrast here is just 6.61 nL. At fixed pressure differential, scaling the parallel duct counts together increases the measured difference without changing ideal arrival times, provided shared plumbing adds negligible resistance. Calibrate that assumption and quantify residual films, blank collection, temperature drift and valve hysteresis before comparing with the zero-film idealisation.

For fat, split each traceable batch across controlled cooling rates, shear histories and rest times. Return to the same measured spatial temperature. Use matched sacrificial aliquots for calorimetry, NMR, diffraction, microscopy, yield and recovery. Independently measure the expressed liquid's viscosity and composition. Weigh feed, residue, outlet and apparatus losses with separate water and lipid accounting. At the same solid signal, repeat a pressure staircase below and above structural yield, unload, and repeat after a thermal cycle. Test whether throughput and pressure thresholds return. A reversible resistance change, capillary retention, rupture of connections and recrystallisation make different predictions for these measurements. Include imaging of connected paths, pressure, support force and gap before interpreting any collected amount as interfacial supply. Reserve unseen preparations and receivers for assessment.

The outstanding unknown is a joint relationship among network strength, connected storage, release, evolving thermal contact and the receiver in one measured history. Structural integrity with substantial retained oil is plausible. The amount accessible during a particular heating or load cycle remains unresolved for all ten priority categories. No new physical experiment, empirical validation of the apparatus, food-safety inference or extension of historical limits is claimed.

## Sources and reuse

This AI-assisted analysis reports selected factual summaries, unit conversions, original calculations and counterexamples. Source links, authors, experimental conditions, uncertainty and rights notes are in [register.json](register.json). Retain attribution to Samer Kahwaji and Mary Anne White (2019) and Cristian Felipe Ramirez-Gutierrez, Miguel Caldas-Abril, Karina Anaya, Cesar Isaza and Mario E. Rodriguez-Garcia (2026) for their [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) work linked above. No source figures, scans, full tables or third-party datasets are bundled. No endorsement is implied.
