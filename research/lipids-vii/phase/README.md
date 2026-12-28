# Can an initial heating curve follow a draining specimen?

**Reject the shortcut of restoring the original solid fraction after each selective withdrawal.** At 20 °C this can predict more liquid leaving than the entire initial liquid charge. The error persists as the transfer intervals approach zero. Aggregate mass and even a bulk excess-energy ledger can close while the phase accounting fails.

This is a zero-dimensional transfer test. The deliberate control holds the phase identities fixed during each mechanical operation. There is no claim that real fat cannot re-equilibrate at constant temperature. That would require a separate calculation of conversion, composition and energy.

## Reproduce

With Python 3.9+ and its standard library, from the directory containing this file, run either command. The second also checks all inherited knots.

```sh
python3 -IB check.py
python3 -IB check.py ../../lipids/paths.csv
```

[Code](check.py) prints JSON. No graphics, case files, physical measurements or installed application are required. The first run uses the four unchanged Lipids I knots embedded in the script. Unit mass refers to lipid alone. No oil or moisture inventories in historical runs change.

## Where the evidence stops

* [Lipids I](../../lipids/Butter-evidence.md) uses [Gerlei et al., 2024, Tables 3–4](https://doi.org/10.3390/foods13203305). At 10, 20, 30 and 35 °C the p-NMR estimates of crystalline fraction of an industrial anhydrous milk fat are 0.4240, 0.1389, 0.0271 and 0.0023, with reported spreads 0.0024, 0.0016, 0.0018 and 0.0016 respectively. Separate DSC fractions use different conditioning. The inherited calorimetric scale is 61.96 ± 2.51 J/g lipid with an ambiguity about peak integration. The new calculation uses central values to challenge bookkeeping. These are neither intact butter nor bovine tissue parameters.
* [Lipids II](../../lipids-ii/Thermal-evidence.md) tested a conditional thermal continuation in a closed specimen. [Lipids III](../../lipids-iii/Beef.md) found conflicting tallow phase and peak interpretations. [Lipids IV](../../lipids-iv/Dairy.md) permitted only a prescribed connected charge liquid on entry. None established the mobility of newly melted material.
* [Lipids V](../../lipids-v/Formulation.md) and [VI](../../lipids-vi/Mechanics.md) use a warm 55 °C initial condition with liquid lipid and sensible enthalpy relative to 0 °C. [VI's intact-lot audit](../../lipids-vi/phase/README.md) retained a separate dairy heating branch with a 10 °C datum. Its whole-lot transfer did not authorize selective removal. The original roughly 83 ms hot-face stopping example and 35 °C evidence boundary stand. Neither 4 °C admission nor cooling nor a warm tissue transition has been added.

### Additional primary constraints on history

| Study and assay | Source observation | Consequence for a future model |
|---|---|---|
| [Lopez et al., 2002](https://doi.org/10.1051/lait:2002013), cream and anhydrous milk fat quenched from 60 to 4 °C, X-ray diffraction, DSC and density | Crystalline organization changed with holding time at fixed temperature. The authors observed a transition coincident with heat release in the anhydrous sample and compared long conditioning beyond 100 h. | A refrigerator temperature alone cannot specify the starting crystal structure. These observations supply no rate law for the Lipids I lot. |
| [Lessona et al., 2026, Tables 5–6](https://pmc.ncbi.nlm.nih.gov/articles/PMC13135125/), beef fat BF1 and BF2 with 10% added oleic acid by mass | BF1 gave optical crystallization and melting temperatures of 29 and 44.3 °C. Highest listed DSC heating peak was 48.9 °C. For BF2 those three numbers were 27, 43 and 44.6 °C. No dispersion assigned from these tables. | BF1's optical endpoints differ by 15.3 K between directions. Its highest DSC peak exceeds its optical melt point by 4.6 K. These quantities cannot specify a melted mass fraction. A peak is not a completion temperature. |

In the second study the optical protocol used roughly 1 mL, 70 °C for 15 min, cooling to 15 °C at 1 K/min, 150 min there and warming at 1 K/min. DSC used about 3 mg, 80 °C for 5 min, cooling to 15 °C at 5 K/min, 10 min there and warming at 5 K/min. Thus method, conditioning and rate all change. A pure rate correction is unidentifiable. A blend also differs from an oil-depleted residue. No fitted interconversion law, tissue accessibility or universal completion threshold follows from these results.

## Analytical challenge

Take a lipid mass of one with initial crystal fraction s and liquid fraction x = 1 − s. Permit an ideal selector to draw only from the liquid pool. Fix aggregate dimensionless extraction exposure a. In n sub-transfers remove the fraction b = 1 − exp(−a/n) of whatever liquid is accessible. Treat **all** liquid as accessible for this limit. Choosing a = 5 exercises near depletion. It carries no units of time and assigns no release coefficient to fat.

1. **Keep the two inventories.** Each withdrawal leaves crystalline mass s unchanged. The remaining liquid is x(1−b)ⁿ and total outflow is x[1−exp(−a)] for every n.
2. **Rejected reset.** After each withdrawal replace the stored crystal mass by s times the residual total, as if the depleted material were still the original lot. The residual total is multiplied by 1−bx per step. Outflow becomes 1−(1−bx)ⁿ and tends to 1−exp(−ax). The invisible deficit of crystalline mass equals s times cumulative outflow. The removed parcel contains no crystals by construction.

For 0 < s < 1 the second limit exceeds the initial liquid supply when a > −ln(s)/x. The continuous limit follows by expanding b for large n. No physical release rate, geometry or transport calibration is involved.

| °C | Initial liquid | Frozen-phase outflow | Rejected limit | Exposure at which limit exhausts initial liquid |
|---:|---:|---:|---:|---:|
| 10 | 0.5760 | 0.572119 | 0.943865 | 1.490 |
| 20 | 0.8611 | 0.855298 | 0.986506 | 2.292 |
| 30 | 0.9729 | 0.966345 | 0.992284 | 3.709 |
| 35 | 0.9977 | 0.990978 | 0.993184 | 6.089 |

At 20 °C one transfer produces identical catch under both algorithms. The reset has already erased 0.118801 of the original lipid mass from the crystal channel. The rejected outflow rises from 0.855298 to 0.956075, 0.985077 and 0.986486 at 1, 2, 16 and 1024 subdivisions. At 35 °C the outflow remains below the initial liquid inventory even though the reset still corrupts phase identity. A catch bound alone is insufficient.

The test compares explicit transfers with both closed forms at 1, 2, 4, 16, 64, 256 and 1024 subdivisions. Maximum total mass error of the rejected results was below 1.7 × 10⁻¹⁴ per mass unit. Zero exposure and single-phase limits pass. Invalid fractions, negative exposure and zero subdivisions are refused.

### Why a heat balance may also miss it

Choose the purely algebraic VI witness that assigns the same specific excess Q to both phases, with Q = 61.96 [D(10)−D(T)] J/g using the separate DSC fraction D. Then aggregate excess energy is Q times the mass ledger. Its error stays below 2.1 × 10⁻¹³ J/g initial lipid in the reset calculation. A witness with zero solid excess and Q/x liquid excess gives the same initial energy but changes a first draw's excess by 3.418 J per gram drawn at 20 °C. The script compares these witnesses only on the original lot. Neither represents measured partial enthalpies. No thermal balance for remelting, interfacial work or external heat is asserted.

## Requirements for a cold-to-warm handoff

Keep the original lot, conditioning path and composition together with **current** masses of each phase, their origins, and a compatible energy datum. An extraction changes the residual composition. Supply an independent conversion term per phase with matching energy and volume, or preserve the frozen inventories and reject an incompatible constitutive lookup. A thermal solve may be resumed only if the resulting composition and history lie inside its domain. No identity string can establish compatibility.

For a discriminating experiment, condition matched tissue and extracted fat from one depot at fixed refrigeration temperature for different measured durations. Use parallel aliquots for calorimetry, phase assay and crystal structure. Record ramp and hold temperatures at the specimen, not just at the apparatus. At matched states take a weighed draw under measured pressure and measure both residual and removed phases immediately, then after a recorded hold. Characterize composition, water, solid carryover, density and transported enthalpy. Measure discharged, trapped and apparatus-retained liquid separately. Include no-draw controls, instrument blanks and full rewarming heat balances. Reserve a second conditioning duration, an independent lot and a heating rate for prediction tests. An optical clearing event alone never licenses handoff to a liquid-only model.
