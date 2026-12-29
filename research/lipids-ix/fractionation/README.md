# When does a convincing balance test nothing?

**The two papers fail different tests.** In one, the published feed composition already contains the outlet split. In another, treating reported compositions as exact additive quantities fails at every possible split. Neither yields a calibrated law of which liquid escapes. [Initial questions](PLAN.md) · [Milk-fat diagnostics](reference.json) · [Poultry diagnostics](pilot.json).

## F1 · Four anhydrous milk fats

[Li et al., Food Chemistry X (2024)](https://doi.org/10.1016/j.fochx.2024.101350), `2.2.3, Fig. 1b, Tables 1, 2 and S1. Single pressure filtration at 25 °C after the referenced procedure (approximately 200 g, 50 °C melt and 12 h crystallisation). Pressure history unavailable. Each filtrate L25 and cake S25 is a product stream that may contain both phases. The authors weighed the streams and define the liquid yield by complement. A net loss cannot be recovered from that definition.

**Correction to the opening hypothesis.** Sections 2.5 and 2.6 explicitly reconstruct both feed profiles from yields and products. The apparently spectacular cross-assay agreement below therefore measures consistency of tabulation. It gives no independent evidence for conservation or prediction of selectivity. The endpoints from separate scans supply a useful contrast.

Let y denote mass yield of filtrate. For each reported percentage compute e = yL + (1−y)S − A with reconstructed feed A. Minimise Σe² separately in the two panels, then evaluate the six triacylglycerol (TAG) groups at the split estimated from 18 fatty acids. Counts exclude aggregate and overlapping rows. TAG sums range from 97.47 to 98.51%. No renormalisation. To test simultaneous closure, intersect 0 ≤ y ≤ 1 with |e| ≤ 0.01 + k[σA + yσL + (1−y)σS] at k = 0, 1, 2. These are deterministic boxes using a nominal 0.005 percentage point (pp) half step per entry and reported triplicate SD. Neither covariance nor independent batch dispersion is known. The zero-spread case is a two-decimal sensitivity even where trailing zeros are absent. The bar read uses 219 pixels per 80 pp and the median of 13 adjacent columns, tested at ±1 pixel and ±6 pp. The pixel window describes extraction sensitivity only.

| Source | Fig. 1 estimate % | Joint k=0 feasible % within one pixel | TAG RMS at FA split (pp) | Minimum outside homogeneous accessible pool, k=1 (%) |
|---|---:|---:|---:|---:|
| A | 53.33 | 53.361–53.514 | 0.00478 | 8.12 |
| B | 65.75 | 65.793–65.935 | 0.00291 | 8.57 |
| C | 66.12 | 66.116–66.271 | 0.00421 | 5.62 |
| D | 59.91 | 60.233–60.274 | 0.00422 | 6.77 |

23 of 24 TAG contrasts |L−A| exceed one combined spread box including rounding. Since A is derived this mostly expresses contrast **between the products**. If the escaping material is representative of a homogeneous accessible pool of mass fraction p, nonnegative residuals demand pLᵢ ≤ Aᵢ for every conserved analyte. Last column gives max(0, 1−minᵢ Aᵢ⁺/Lᵢ⁻) over positive lower bounds, conditional on comparable mass bases. This is **neither a measured crystal fraction nor a lower bound on physical retention in general**. A pre-partitioned specimen with representative removal and a compositionally selective filter can supply the very same streams. For any feasible p from y to min A/L the remaining compartment has composition (A−pL)/(1−p). No measurement here fixes p.

The ~10 mg sealed DSC protocol resets history (100 K/min to 80 °C, 3 min), cools at 5 K/min to −20 °C, waits 2 min, then reheats at 5 K/min to 50 °C. Cake minus filtrate contrasts across A–D remain at least 11.75 K for cooling onset and 14.47 K for melting end after subtracting one reported spread from each side and 0.01 K. These observables reveal different thermal behaviour of the products after preparation. They cannot supply a temperature-dependent latent energy for the original expressed material.

## F2 · Pilot-scale abdominal poultry fat

[Chiu, Grimaldi & Gioielli (2007)](https://doi.org/10.1590/S1516-93322007000300011), pp. 422–425, 429, Tables I, II and V. Rendered fat, **outside tissue**. A 1.8 kg charge at 70 °C for 15 min, nominal 3 K/h to 20 °C (authors give 16 h, arithmetic gives 16 h 40 min), 8 h at 20 °C, 10–20 rpm, reduced-pressure filtration, both streams weighed. Mean olein yield 83.5%. Feed and products are reported as chromatographic analyses, duplicate means with area normalisation. Raw batch pairings, absolute recoveries and repeatability intervals are missing. Treat as an external observational challenge. Avoid interpreting analytical percentages as exact gravimetric amounts.

* **No common split.** All seven apparent balances miss even after ±0.05 pp rounding per entry and ±0.05 pp yield rounding. Reconstructed minus original C16:0 = +1.4005 pp and C18:0 = −1.576 pp. RMS 0.8392 pp. Least squares at 86.13% still gives 0.8264 pp. Varying the split anywhere in [0,1], the smallest achievable maximum absolute discrepancy is **1.51176 pp** at 82.35%. The calculation tests endpoints and all pairwise intersections of signed error lines. An independent 100,001-point sweep checks it. Even unconstrained boxes on each composition need at least another 0.706 pp half width beyond rounding. This is a discrepancy scale, not an uncertainty estimate. Possible causes include area response, basis differences, unmatched sample means and unobserved losses. A selective draw alone cannot repair a failed total balance.
* **A second failure.** The mass-weighted outlet fusion integral misses the feed by −1.26135 J/g at the reported split. Even the larger outlet value falls short by 0.24 J/g. In each ~10 mg scan the setting is 80 °C for 10 min, down 10 K/min to −40 °C, 30 min there, up 5 K/min to 80 °C. Independent recrystallisation can change the integral. Its nonadditivity across separate preparations is not an energy leak in the filtration step. Never impose those three numbers as conserved species constants.
* Independent denominator check from [2019 IOP study, Table 1](https://doi.org/10.1088/1755-1315/260/1/012094). After pretreatment and a separate 20 °C, 48 h separation, 820.89 g olein divided by 1,010.41 g starting material gives 81.24%, or 85.94% of olein plus 134.35 g stearin. The third 55.17 g stream matters. No transfer of coefficients across preparations.

## What to measure next

Weigh each stream, media, apparatus holdup and evaporation blank. Keep time-resolved pressure, specimen temperature, force, mass and thermal history. Before filtration, sample **both** the intact charge and an independently separated mobile phase with a verified low-disturbance method. Assay absolute TAG mass with standards, SFC and water before and after. Characterise the filter separately. Measure DSC on sealed matched aliquots after identical histories and also after a controlled history reset. Block by lot and reserve complete pressure and cooling programmes for prediction. Uncertainty must cover extraction bias, pressure drop, thermal lag and within-lot and between-lot variation. Compare mobile composition with the earliest and later effluent at matched temperature. The contrast tests selective filtration conditional on accessible phase and avoids inferring that phase from the same effluent.

## Optional source recovery

Use the original publisher or repository under their terms. No copies of the papers, images, supplementary files or raw tables appear in this checkout. Below are the exact locations used, from this directory, with a new external folder `$p`. Only retrieve material where permitted. Use Python with Pillow. PDFKit is optional on macOS, alternatively supply UTF-8 layout-preserving text from the pinned PDF with one row per line. Changed encodings, captions or checksums need manual review. Published diagnostic JSON is sufficient for the offline readers.

~~~sh
mkdir "$p"
curl -fLsS https://www.ebi.ac.uk/europepmc/webservices/rest/PMC11063380/fullTextXML -o "$p/Li.xml"
for f in gr1.jpg mmc1.docx; do
  curl -fLsS "https://pmc-oa-opendata.s3.amazonaws.com/PMC11063380.1/$f" -o "$p/Li-$f"
done
curl -fLsS https://pdfs.semanticscholar.org/4922/f65482d378c2e14daa2a61b9f45c361815d4.pdf -o "$p/raw.pdf"
swift extract.swift "$p/raw.pdf" > "$p/paper.txt"
python3 -IB study.py "$p" > "$p/milk.json"
python3 -IB pilot.py "$p/raw.pdf" "$p/paper.txt" > "$p/pilot.json"
python3 -IB check.py "$p"
~~~
