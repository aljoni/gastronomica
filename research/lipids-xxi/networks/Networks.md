# Can solids or hardness predict oil release?

**After warming and returning to 25 °C, shortening separated more under centrifugation.** Three post hoc comparisons probe how thermal history, formulation and collection affect release. None calibrates or validates a heated column.

Run [`python3 -IB checks.py`](checks.py) here. The script varies each mean independently by one or two reported standard deviations (SD). The ranges describe sensitivity only. They give neither confidence limits nor a significance test. Differences in percentages use percentage points (pp).

## One formulation, three histories

[Kanagaratnam et al. (2013)](https://doi.org/10.1016/j.jfoodeng.2013.03.021) used 90% palm oil and 10% palm stearin. After 24 h at 25 °C, A stayed at 25 °C for 8 h, B spent 8 h at 40 °C and C spent 2 h at 70 °C. All tempered at 25 °C for 48 h. B showed a broader crystal size distribution than A. C had larger crystals, though both temperature and duration changed ([§3.2 and Tables 1, 3–5](https://www.academia.edu/3526236/Investigating_the_effect_of_deforming_temperature_on_the_oil_binding_capacity_of_palm_oil_based_shortening)).

After 4 h at 25 °C and about 2,300 times gravity, the clear layer occupied 1.1% of sample length in A and 5.7% in B. Even at one SD the difference exceeds 3.8 pp. Near-infrared transmission measures separation inside the cell. Mass leaving a specimen remains unknown.

Can a straight line through A and C recover B using solid fat content (SFC)? The 25 °C NMR means were 19%, 14% and 12% for A, B and C. Thus the estimate is A plus 5/7 of the change from A to C.

| At B | Interpolated | Observed | Estimate minus observation at ±1 SD | At ±2 SD |
|---|---:|---:|---:|---:|
| Clear layer | 7.89% | 5.70% | +0.92 to +3.45 pp | −0.34 to +4.72 pp |
| Peak force, reported g | 43.57 | 82.00 | −43.03 to −33.70 g | −47.52 to −28.83 g |

The endpoints stay ordered, so each input affects the residual monotonically. Testing all 64 corners bounds it. At two SD the clear-layer discrepancy can vanish. The force discrepancy persists. Nonlinear monotone relations remain possible.

The study reports nine determinations from triplicate samples. A 5 mm probe penetrated 12 mm at 25 °C. Separate NMR cores spent another 24 h at test temperature. The [publisher abstract](https://www.sciencedirect.com/science/article/abs/pii/S0260877413001428) confirms the treatments. Two transcriptions of the [same paper](https://www.academia.edu/7225518/Investigating_the_effect_of_deforming_temperature_on_the_oil_binding) give a C hardness SD of 1.1 g in Table 4 and 1.78 g in §3.3. Using the latter still leaves a shortfall exceeding 27 g at two SD.

## Can the harder gel lose more oil?

[Jiang et al. (2019), Tables 2–3 and §§2.4–2.7](https://www.jstage.jst.go.jp/article/jos/68/5/68_ess18210/_pdf#page=4) compared modified coconut oil gels. Probe hardness was 193.74 g higher for 16% gelator (8:2 γ-oryzanol to β-sitosterol by mass) than for 12% at 6:4. Yet the harder gel lost **17.68% versus 14.37%** of starting mass. Both differences remain positive at one SD across three repeats.

Separate specimens cooled overnight at 5 °C and aged seven days at 25 °C. Loss was 100% minus retention after 15 min at 10,000 rpm and 15 min inverted. The SFC means differed by only 0.06 pp, but NMR used a fresh melt and just 90 min at 25 °C. Equal solids during drainage cannot be inferred.

## Does the receiver change the answer?

[Marsh et al. (2025), Tables 1 and 3 and discussion of Figs. 5–6](https://aocs.onlinelibrary.wiley.com/doi/full/10.1002/aocs.12911) tested a 20% fully hydrogenated palm kernel oil blend in soybean oil. After 48 h at 5 °C, the fast-cooled, sonicated samples had smaller crystals and lower SFC than the slow-cooled, untreated samples, yet retained more oil on paper.

For the fast, sonicated treatment, a 22 mm × 3 mm disk lost **5.18%** of starting mass to paper over seven more days. All 5 °C centrifuge means imply losses of at most 0.87% (1 g, 9,600 times gravity, 15 min, then 3 min inverted). The gap is at least **4.31 pp** at printed precision. This bound compares means from three crystallizations. It excludes sampling uncertainty. Time, force, geometry and receiver changed together. A matched experiment would hold the first three fixed and weigh both residue and collected oil.

## Source use

Only selected numerical facts and original calculations are included. No third-party figures or data files are bundled. Elsevier reserves rights to the shortening paper. [J-STAGE](https://doi.org/10.5650/jos.ess18210) provides free reading of the Japan Oil Chemists’ Society paper. No redistribution license is assumed for either. [Crossref](https://api.crossref.org/works/10.1002/aocs.12911) lists the Marsh article under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The loss bound above is our calculation from the authors’ retention values.
