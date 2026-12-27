# Whole-egg dough under small oscillations

**The discrepancy is in the shape of the frequency response.** In Figure 1b the ratio of stored to lost modulus rises from approximately 1.37 to 2.34 across two decades of angular frequency. A single Maxwell mode forces this ratio to grow a hundredfold over the same interval for *every* relaxation time. Changing the modulus scale cannot repair it. A distributed spectrum is worth testing. No measurement here directly validates rolling resistance in the film.

## Evidence and reuse

Berkay Berk, Şelale Öncü Glaue and Sevcan Ünlütürk (2026), [Impact of Egg Components on Model Pasta Dough Rheology, Microstructure, and Mechanical Dough Rolling Energy](https://doi.org/10.17113/ftb.64.02.26.9220), *Food Technology and Biotechnology* 64(2), 174–185. [Figure 1b, p. 177](https://hrcak.srce.hr/file/501829#page=4) and [Table 1, p. 178](https://hrcak.srce.hr/file/501829#page=5). © 2026 the authors. The [article record](https://hrcak.srce.hr/en/clanak/501829) specifies [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changes here include digitisation of square-marker centres, conversion to SI units, regression and derived ratios. Retain this credit, source, licence and change notice with derived data and plots. The [journal issue](https://www.ftb.com.hr/archives/1996-table-of-contents-april-june-2026) lists no additional raw sweep for this article. I did not locate individual replicates, their covariance or an instrument export.

The authors kneaded 100 g durum flour with 50 g whole egg for 5 min at 60 rpm. They measured immediately after mixing at 25 °C using 50 mm parallel plates with a 2 mm gap, 0.02% shear amplitude and 0.1–10 rad/s (0.0159–1.59 Hz). The whole-egg sample began to depart from linearity around 0.08% strain in the 10 rad/s amplitude sweep. The much larger 40.9% crossover is a different criterion. The publication describes two preparations and duplicate analyses. Its reported parameter spreads cannot be assigned as independent errors to each frequency.

Table 1 gives G′ = 36,000 ω^0.277 Pa and G″ = 17,000 ω^0.18 Pa for numerical ω in rad/s. The reported consistency factors have spreads of ±6,000 and ±3,000 Pa·sⁿ, and exponents ±0.001 and ±0.02, respectively. Adjusted R² is 0.99 and 0.98. These are two summaries of the same experiment. Holding out angular-frequency bands from these curves tests numerical generalisation within the fit. Scoring untouched marker readings tests sensitivity to the published smoothing. Neither supplies independent specimens.

## Reconstructing the plotted observations

I used PDF SHA-256 `967f99804a438cdebac5a4cfa3773b6fd778f2cc015277de3e2c162d09c44a44`. Its fourth page contains Fig. 1 as a 1258 × 3150 pixel CMYK JPEG, object 51 0. In this exact PDF, zero-based byte range [141165,1000451) has SHA-256 `9c8c02b6c46986d86223a43620afb05fb981dd3f932e02ddb4e3fe242bdcacfa`. Preserve the PDF colour interpretation. The standalone JPEG can display inverted.

Read the middle panel with pixel zero at the top left of this embedded image. The horizontal 0.1, 1, 10 ticks are at x ≈ 165.5, 676.5, 1187. Square centres occur about every 51.1 pixels, ten intervals per decade. The 0.1 and 0.01 MPa ticks are at rows 1390.5 and 1810. Both axes are logarithmic. The filled whole-egg squares are G′ and the hollow squares G″. I located orange spans near each expected x centre and took midpoints of the upper and lower square edges, ignoring dashed lines and caps. The approximate marker width is 18–20 pixels. At the first frequency the vertical axis partly obscures both markers. A triangle crosses the fifth filled square near 0.251 rad/s. The centre there is less certain.

Reproduce the readings with this pure Python calculation. Fractional rows retain the arithmetic midpoints of pixel edges. The decimal places do not establish experimental precision.

```python
import math
storage = [1725,1695.5,1675,1657,1640.5,1626,1613.5,1601,1589.5,1579,1568.5,
           1559,1548.5,1539,1529.5,1520,1511,1501,1491,1482,1472.5]
loss = [1782,1773,1764.5,1758.5,1753,1749,1742.5,1738,1731.5,1725,1719,
        1712,1703.5,1695.5,1686.5,1678,1668.5,1659,1648.5,1638,1627.5]
def pascals(row):
    return 100000 * 10**((1390.5-row)/419.5)
for i, (s, l) in enumerate(zip(storage, loss)):
    print(10**(i/10-1), pascals(s), pascals(l), pascals(s)/pascals(l))
```

As a reading sensitivity, perturb each row by ±3 pixels. This multiplies each modulus by 10^(±3/419.5) and the ratio by up to 10^(±6/419.5) for opposing errors. These bounds represent an illustrative digitisation sensitivity only. They exclude replicate variation, uncertainty in tick alignment, possible centre occlusion and material mismatch. The apparent ratio plateau near 3–5 rad/s and its slight subsequent decrease are too close to this resolution to infer a peak.

**Scale cross-check.** Unweighted least squares of ln(Pa) on ln(ω) for all 21 pairs recovers consistency factors of 35,862 and 17,120 with exponents 0.2768 and 0.1754. Both pairs agree with Table 1 to its reported precision. Relative to marker readings, the printed central power laws have RMS relative discrepancies of 5.95% in G′ and 3.01% in G″. The largest difference is at 0.1 rad/s, where the fit gives 19.02 kPa and the filled square reads approximately 15.94 kPa (+19.3%). Retain both comparisons.

## Limits on physical interpretation

* **Composition.** The paper gives 15.18 g water per 100 g flour, 49.6% water in yolk, 90.5% in albumen and a yolk/albumen mass ratio of 0.436. This implies (15.18 + 50 × (0.905 + 0.436 × 0.496)/1.436)/150 = 36.15% initial wet-basis moisture. Even plain dough reaches only 43.45% by that calculation. The discussion's 48–56% final moisture range needs clarification of basis or additional water. Gastronomica uses a different flour, composition, thermal history and rest. No automatic rescaling is justified.
* **Creep.** Table 1's 0.5 and 16.1 s times are Burgers retardation times. Substituting them as Maxwell relaxation times would change the constitutive experiment. At the reported 200 Pa, the printed J₀ of 0.0014 Pa⁻¹ implies 28% instantaneous strain, far outside the small-amplitude range. A percentage convention could affect this interpretation. Keep the discrepancy explicit and exclude creep as a quantitative linear constraint until the scale and test regime are resolved.
* **Independent check.** [Alamprese, Casiraghi and Rossi (2012), Table 3](https://doi.org/10.1111/j.1365-2621.2012.03128.x) report G′ = 188 ± 2 kPa and G″ = 72 ± 4 kPa for C-27 at 1.08 Hz (6.786 rad/s). The [publisher's methods and table](https://oup.silverchair-cdn.com/article-minimal/7866234) concern raw sheets, 201 g egg per kg, equal semolina and flour, water to 33.2% nominal moisture, room temperature, 1 mm serrated gap and 0.05% strain. The much higher magnitudes preclude transferring a universal modulus. This is a comparison of scales under different conditions. No second dataset or artwork is redistributed.
* **Model choice.** [Sofou et al. (2008), Rheologica Acta 47, 369–381](https://doi.org/10.1007/s00397-007-0248-x) used a discrete Maxwell representation for linear bread-dough moduli and additional constitutive terms to describe nonlinear response. This provides methodological precedent. A positive spectrum can link both oscillatory moduli and guarantee passive small-strain relaxation. Its short- and long-time tails remain poorly identified outside the measured band. The prescribed rolling passes and their large true strains require separate evidence on nonlinearity, slip and recovery before predicted stresses can be interpreted quantitatively.
