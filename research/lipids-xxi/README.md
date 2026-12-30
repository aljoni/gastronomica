# Lipids XXI · What holds a fat together?

> **Correction · 30 December 2026** — The guide now separates liquid already present from material melted during heating. The reader labels liquid inventory separately from mobility. Calculations and conclusions are unchanged. [Original wording](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/README.md) · [GS-2026-001](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-001)

**The amount of crystal is only part of the answer.** Crystals can form a connected network that carries stress. Their arrangement and the strength of their contacts matter. Liquid can carry part of the load through pressure, even while a network is weak. Whether that liquid can leave depends on routes through the network, driving pressure and the receiver. A hardness test, a thermal scan and a collection vessel observe different parts of this process.

The new Gastronomica Core experiment asks a narrower question. Can we calculate where the mass fits, what carries the load and what crosses the filter, without prescribing a withdrawal rate? In a saturated, laterally confined synthetic bed, **yes**. We impose load or piston speed, heat through the base and calculate each exchange. The pressure-driven trials prescribe no discharge history. The speed trials deliberately prescribe volume change. The permanent frame is an assumption. Its emergence from crystals, connectivity, disappearance and subsequent rebuilding remain open science.

[Download the offline inspector](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xxi/research/lipids-xxi/Inspect.html) · [Illustrated guide](Guide.md) · [Mathematics](Model.md) · [Evidence](Evidence.md) · [Checks and failures](Verification.md) · [Repeat the work](Reproduce.md) · [Prospective tests](Protocol.md)

Use **Save Link As** to save the HTML file and open it locally. The controls select recorded calculations. To change the physical inputs, follow the reproduction guide.

## Two histories that look the same

![Matched observations and divergent flows](figures/Timing.svg)

Give the same saturated column one 300 s stroke and one 300 s sealed hold, in opposite orders. At 601 s both report 5.700 mm, 108.000 mg out, 2 kPa imposed load and 15.000 °C to three decimals. Internal stresses differ. Open the same valve for 120 s. The additional deliveries are **18.651 and 6.166 mg**. The earlier stroke allowed a much longer interval for stress relaxation at fixed compression. Liquid carries more of the same applied load. A pore-pressure probe could tell these trials apart before opening the outlet.

The test isolates mechanical memory with a permanently liquid pore population. The secondary temperature difference is 0.0000173 K and never enters this particular stress or mobility law. The model gives a reason to save an internal variable. The magnitude depends on invented test properties. An independent composition test also finds three histories that match at three temperatures, yet differ by up to 7.5 J at an intermediate probe. See [selection and volume controls](bounds/Limits.md).

## What heating alone can and cannot do here

![Calculated phase and discharge history](figures/Inventory.svg)

The illustrated 16-layer experiment begins at 15 °C in a 6 mm cylinder of section 400 mm². A permanent 840 mg frame contains 432 mg permanently liquid carrier, 432 mg band A and 540 mg band B. A and B can freeze or melt. Each layer owns its mass, enthalpy, deformation and stress-free strain. The horizontal bands above are **mass accounts**.

| Experiment | At s | Internal liquid mg | Collected mg | Height mm | Mean °C |
|---|---:|---:|---:|---:|---:|
| Heated, drained | 180 | 1011.65 | 96.79 | 5.7311 | 30.983 |
| Cooled and unloaded to 1 kPa | 540 | 393.13 | 96.79 | 5.7311 | 15.761 |
| Reheated and reloaded | 720 | 1011.98 | 152.92 | 5.5752 | 31.698 |

Through the cooling interval the outlet stays available, yet collection stops. The remaining liquid pressure at the outlet is below ambient. Material continues to redistribute internally. Reheating and reloading restore a driving pressure. In Reference, the carrier is liquid from the start and can leave before either transition. With no initial carrier, the first nonzero delivery appears in the step ending at 4.6875 s on this grid. No microscopic onset time is inferred.

[The recorded samples](reference/samples.csv) separate these mechanisms. For example, Closed and NoPath each contain 1,100.25 mg of liquid at 180 s. This includes 432 mg of carrier present at the start. Neither delivers any liquid. Closed seals the outlet, whereas NoPath keeps it open and sets hydraulic mobility to zero. The controls below change one feature of the reference unless indicated.

| At 720 s, 16 layers and 16 steps/s | Collected mg | What changes |
|---|---:|---|
| Reference | 152.916 | Bath 46 → 12 → 46 °C, gauge load 4 → 1 → 4 kPa |
| Closed, no load or zero mobility | 0 for each | Three distinct ways to prevent discharge |
| 15 °C bath throughout | 53.034 | Only the carrier leaves |
| Elastic frame | 129.459 | No permanent set |
| Fixed 5.5 kPa yield threshold | 129.459 | No yielding reached, indistinguishable from elastic response |
| Constant mobility with liquid present | 195.588 | Easier paths than the state-dependent example |
| Quarter reference mobility | 89.398 | Slower movement |
| Double frame modulus | 109.024 | Stress builds with less strain |
| Continue cooling at 1 kPa | 96.791 | No second hot interval or second load increase |
| 4 kPa throughout the thermal cycle | 161.247 | No mechanical unloading |
| Fixed piston speed, thermal cycle | 103.680 | Displacement dictates volume out, force becomes the response |

At **360 s** and constant 4 kPa, continuous heat gives 175.660 mg and switching to cooling at 180 s gives 116.320 mg. These are different imposed bath histories. Neither run estimates the effect of switching off an actual pan. Continuous heating later fails the strain limit. The equally driven cold piston fails its pressure rating. There are no 720 s results for either refused case.

## How much confidence to place in a number

The main grid sequence stabilises in integrated discharge, height, mean temperature and mean set by the tests declared in advance. A further **256 layers at 2,048 steps/s** gives 154.155 mg out, height 5.57179 mm and 31.747 °C mean. The three delivered amounts are 58.924, 54.883 and 40.348 mg. Compare the inspector’s coarser values of 60.580, 54.500 and 37.835 mg. The local liquid fraction still fails our test. Do not use the inspector as a high-resolution measurement of a front.

![Local phase disagreement](figures/Front.svg)

A separate [shared receiver](receiver/README.md) resolves each outlet stopping as the receiving liquid rises. The old cap allowed a trace to cut another source’s delivery by 7.633 µg. A final-head approximation erased a short contribution. The event calculation removes both defects in the fixed-column benchmark. Motion of the old pan boundary and the sign of a small change in pan yield remain unresolved.

## Interpretation and decision

| Evidence class | What this work supports |
|---|---|
| Mathematics | Local volume identity, work partition, diffusion limits and non-unique inverse problems under stated conditions |
| Numerical verification | Independent six-layer solution, event crossings, finite filter, restart, branch and refusal tests |
| Numerical convergence | Selected integrated quantities for this load programme. No pointwise qualification at a melting front or ideal startup peak |
| Measurements | Published forces, phase measures, separations and press outcomes for specific materials and protocols |
| Physical hypothesis | A connected load-bearing network can relax as a separate liquid phase carries pressure |
| Synthetic choices | Persistent frame, constant equal pore densities, two sharp transitions, yield and access laws, perfect liquid mixing per layer and one-way boundary |
| Open questions | Independent load-bearing connectivity, density and hysteresis, differential permeability, entrained gas, external wetting and unconfined failure |
| Validation | No calibrated culinary material, independent physical prediction or food-safety inference |

**Recommended next investigation.** Use one well-defined water-free structured blend and one calibrated press. First discriminate network relaxation from filter resistance and phase-volume change under isothermal load, using pressure as well as displacement and collected mass. Reserve a second load schedule, thickness and preparation batch before fitting anything. Then test a single bounded heating and cooling programme. [Measurement plan and decision rules](Evidence.md). No subsequent programme has begun.

Additive library research prepared with AI assistance. The older controls, application, films and releases remain unchanged.
