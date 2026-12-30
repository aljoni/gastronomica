# Scientific errata

[Research index](RESEARCH.md) · [Reproduce a result](REPRODUCE.md) · [Editorial changes](EDITORIAL.md) · [Report a discrepancy](../CONTRIBUTING.md)

Use the identifier beside a finding when citing a correction. Each entry links the original publication to the evidence and the corrected edition. An original download can still show an old label. Keep its filename and checksum when reporting what you observed.

| Record | What to read differently | Scope |
| --- | --- | --- |
| [GS-2026-001](#gs-2026-001) | Lipids XXI · how much melted and what can flow | Scientific interpretation of an example |
| [GS-2026-002](#gs-2026-002) | Lipids XX · what leaves with the liquid | Energy terminology |
| [GS-2026-003](#gs-2026-003) | Lipids XVII and XVIII · how to read the radial flow scale | Quantitative visualisation |
| [GS-2026-004](#gs-2026-004) | Studio · which mass the percentage refers to | Field definition |

These entries correct descriptions and displays. They leave the equations, numerical results and study conclusions unchanged. The models remain experimental. Reproducing a number does not validate it against a physical specimen. See [evidence levels](REPRODUCE.md#evidence) and [AI assistance](AI-DEVELOPMENT.md).

## GS-2026-001

**30 December 2026 · Lipids XXI · Liquid present, newly melted and discharged**

The [original guide, steps 1 and 4](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Guide.md#L9-L12) said the closed specimen “has formed over a gram of internal liquid”. That wording treated liquid carrier oil present at the start as freshly melted material.

| Closed · 16 layers, 16 steps per second | At the start | At 180 s | Change |
| --- | ---: | ---: | ---: |
| Liquid in the bed | 0.432000 g | 1.100250 g | +0.668250 g |
| Crystalline lipid | 0.972000 g | 0.303750 g | −0.668250 g |
| Collected outside | 0 g | 0 g | 0 g |

**0.668250 g melted on balance.** The [recorded totals](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/reference/samples.csv#L17-L21) give the same result by subtracting the initial liquid or by tracking the decrease in crystals. Summing all 16 layers independently gives 432 mg carrier, 432 mg liquid A and 236.25 mg liquid B at 180 s. Treating the carrier as newly melted would overstate the latent energy absorbed by 32.4 J at the model’s 75 J/g. The solver already accounts for this correctly.

**Which liquid can move?** The [original reader](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/template.html.in) labelled the inventory “Mobile”. It counts liquid inside the bed. In Closed the outlet is sealed. In NoPath the outlet is open but hydraulic mobility is zero. Both contain the same liquid at 180 s. Checking all 11,520 steps in each run gave zero flow across every face. Retained lipid also includes crystals. See the [controls](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Cases.csv) and [pressure and accessibility model](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Model.md#pressure-and-accessibility).

**What stayed below threshold?** “We never activated the second law” referred to the rule for permanent compression in FixedYield. Peak frame stress was 3.938475 kPa, below the fixed 5.5 kPa yield threshold. Permanent set stayed zero. Elastic and FixedYield therefore match in the recorded bulk histories for this loading programme. Their constitutive assumptions remain distinct. The comparison concerns mechanical yielding and makes no claim about the second law of thermodynamics.

**Impact and verification.** This changes how much new melting the example illustrates. The result that melting can occur without discharge stands. The original guide and first offline reader remain accessible. The [correction](https://github.com/aljoni/gastronomica/commit/a2c1d7fb1b4c722c70f9c2c11e69ee5e45237ee9) and [revised guide](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Guide.md) accompany [reader R2](REPRODUCE.md#read-a-result-offline). The full replay matched the numerical references. All 1,153 recorded snapshots in the reader are unchanged.

## GS-2026-002

**30 December 2026 · Lipids XX · Heat transfer and enthalpy transport**

The [original reader](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/inspector.html.in#L33) said “Exported heat travels with the liquid.” The bath transfers heat because of a temperature difference. The expelled liquid carries enthalpy because mass crosses the boundary. That enthalpy includes the latent contribution. Counting it again as heat would debit the specimen twice.

In the [metered reference case](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/reference/endpoints.csv#L19) (`standard`, 32 layers, 64 steps per second) at 180 s, net bath heat of **150.509727 J** equals **129.884147 J** gained by the column plus **20.625580 J** carried out. In general use the change from each case’s own starting enthalpy. The [energy equation](https://github.com/aljoni/gastronomica/blob/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc/research/lipids-xx/Model.md#L54-L57) was already correct. The repeated `Qout_J` field is a whole-column total. Summing it across layers would be incorrect.

**Impact and verification.** Terminology only. All 217 endpoint records balance to within 9 × 10⁻¹² J using their initial enthalpies. The [correction](https://github.com/aljoni/gastronomica/commit/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b) and [worked example](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Guide.md) clarify the transfer. The original HTML and first kit retain the earlier wording. [Reader R2](REPRODUCE.md#read-a-result-offline) preserves the exact data for 98 recorded states.

## GS-2026-003

**30 December 2026 · Lipids XVII and XVIII · Radial flow density**

In the RATE view the original key read **0–2 × mean**. Read the same colours as **0–1.6 × mean**. Halfway along the bar means 0.8 times the depth mean. Values at and above 1.6 share the final colour. Use the selected layer’s numerical reading to distinguish them.

The map divides each equal-thickness layer’s share of radial flow by its share of thickness. The code already normalised colours against 1.6. Formatting both endpoints to zero decimal places printed 2. The original [XVII formatter](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/lab/DoseView.java#L167) and [XVIII formatter](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/lab/LiftView.java#L181) also allowed the key to overlap the probe.

| Laboratory | Original distribution | Corrected R2 source kit | Verification |
| --- | --- | --- | --- |
| XVII · The Nature of Fat | [Original ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/downloads/The-Nature-of-Fat.zip) | [R2 ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/downloads/r2/The-Nature-of-Fat-r2.zip) · [SHA-256](https://github.com/aljoni/gastronomica/blob/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/downloads/r2/SHA256SUMS) | [Correction](https://github.com/aljoni/gastronomica/commit/84072d6b4782db71370fa830fa04c5f61df6d332) · [Test and replay](https://github.com/aljoni/gastronomica/blob/84072d6b4782db71370fa830fa04c5f61df6d332/research/lipids-xvii/Verification.md#r2-display-regression) |
| XVIII · Breaking Contact | [Original ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/downloads/Breaking-Contact.zip) | [R2 ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/downloads/r2/Breaking-Contact-r2.zip) · [SHA-256](https://github.com/aljoni/gastronomica/blob/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/downloads/r2/SHA256SUMS) | [Correction](https://github.com/aljoni/gastronomica/commit/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12) · [Test and replay](https://github.com/aljoni/gastronomica/blob/494283c1cc7b3f5d9ea42a6c191e8540d0f90c12/research/lipids-xviii/Verification.md#r2-display-regression) |

**Affected copies.** This applies to RATE screenshots and renders made with the original viewers, including copies carried forward in later study snapshots through XXI and all four Studio 0.3.0-alpha packages under **Explore → Apparatus**. The published [XVII viscosity plate](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/plates/Probe.png) and [XVIII pressure plate](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/plates/Probe.png) use other fields. Neither needs a scale correction. Use the R2 links above for the corrected standalone views and the [Studio maintenance source](https://github.com/aljoni/gastronomica/commit/7f8aff7caa22307a31a63acb4b98a8de881e3577) for the application changes.

**Impact and verification.** The previous label could overstate values inferred from colour. It changed neither the field nor numerical probes. Both tests now check the painted key, probe, colour endpoints, fractional formatting and layer means against the integrated uniform-viscosity profile. At tick 60 (3.00 s), layer 10 reads 1.37 × mean in XVII Cool and 1.49 × mean in XVIII Return in both editions. Both R2 kits reproduced from source, all 40 historical result digests matched, and the RATE field regions matched at 960 × 540, 1920 × 1080 and 3840 × 2160. Study conclusions stand.

## GS-2026-004

**30 December 2026 · Studio 0.3.0-alpha · Local liquid mass fraction**

In **Frying pan → Liquid** the [legend](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/src/org/gastronomica/studio/HobView.java#L146) said “Body liquid mass” and the [first-run guide](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/Start.md#L16) described a fraction of current body mass. The scale actually shows **cell liquid mass fraction, 0–20%**. Each cell uses its own remaining mass as the denominator. A colour cannot stand in for the entire specimen.

* For the [local value](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/src/org/gastronomica/studio/HobView.java#L419-L428), divide liquid retained in that cell by its current mass and multiply by 100. A liquid fraction does not say how much can escape.
* For the [whole specimen](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/src/org/gastronomica/studio/HobView.java#L93-L102), use **Inventory**. Divide the summed retained liquid mass by the remaining body mass. Released liquid is accounted for separately.

**Impact and verification.** The local percentages, colours, exported data and physical calculation are unchanged. In Direct at 266 s, cell fractions range from 11.08171% to 20.00000%, while the whole specimen is 16.72069% liquid by mass. [Maintained source and tests](https://github.com/aljoni/gastronomica/commit/7f8aff7caa22307a31a63acb4b98a8de881e3577) correct the label and guide. Both renderer source sets passed the 15 historical pan digests. All four [released packages](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha) still show the earlier wording. Use the interpretation above until a subsequently qualified release. No revised application binary accompanies this notice.

## How to report or cite a correction

Identify the study, version, case, field, time and discrepancy. Link the original record and the correction ID. Include the original digest for a download. The [publication procedure](PUBLICATION.md#correct-a-publication) describes how corrections are checked, dated and versioned. Research software cannot establish food safety.
