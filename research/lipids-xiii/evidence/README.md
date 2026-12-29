# Matter remembers · what the experiments can tell us

**Cooling history can change the force needed to break a specimen, even after hours at the same nominal temperature.** A separate question is how much shape returns after removing a load. A third is where the oil goes. Treat these as different measurements. None of the studies below calibrates the synthetic material in Material Lab or independently validates a freely melting butter specimen.

[Compression after mould cooling](Mould.md) · [Load and recovery](Recovery.md) · [Experimental design](Validation.md) · [Initial protocol](PLAN.md)

| Material and comparison | Finding | What remains uncertain |
|---|---|---|
| Anhydrous milk fat discs, rapid versus slow cooling | [Fracture stress differs by about 141 kPa](Mould.md) after 1,400 min at 5 °C. | The nominal strain contrast can change sign within the plotted errors. The two groups differ in crystalline fraction. |
| Whole butter, repeated warming and refrigeration | First-series penetration force ends about 38% above its initial value. Extrapolating the first change misses subsequent readings by 69 N RMS. | Storage and cycling are confounded. An apparent change in firmness does not determine permanent set. |
| Forty extracted milk fats | At 15 °C, prior tempering shifts cumulative calorimetric area by **11.2 percentage points**. | Adding this offset at other temperatures performs worse than ignoring the history. No measurement of escaped oil. |
| Whole butter, load and unload at 10 °C | [Six apparent recovery viscosities](Recovery.md) fall below their creep estimates. | An unresolved delay can resemble permanent deformation. The wait and uncertainty can change the verdict. |

## Whole butter · an apparent hardening can reverse

[Rukke, Skuterud, Abrahamsen and Schüller (2011), Figs. 4, 7 and 8](https://nordicrheologysociety.org/Content/Transactions/2011/4.Rukke2011.pdf) studied 81% milk-fat butter in 400 g containers. The reported programme warmed it to 20 °C for 4.5 h once a week, with 4 °C storage and testing. The penetration speed was 1 mm/s over 5 mm, with three replicates from a package. There was no usable series of butter storage or complex moduli. The oscillatory upper linear limit for cold butter exceeded instrument capability, and shear stress at a prescribed modulus loss is a different observable. We therefore used the plotted penetration forces in newtons. Neither shear yield stress nor work can be inferred from a force peak alone.

The first two points calibrate a linear increment. The comparison baseline uses the first point only. From cycle two, errors are prediction less observed. The nominal readout resolution below serves to reproduce the score.

| Series | Rule | Signed errors in N, in cycle order | RMSE in N | RMSE at ±1 px corners |
|---|---|---|---:|---:|
| I · protocol | Initial level | −32.5, −13.8, −22.8 | 24.3 | 23.6–25.0 |
| I · protocol | Add the first change at every cycle | +25.0, +72.5, +92.3 | 69.3 | 66.8–71.8 |
| II · exploratory repeat | Initial level | −46.3, −39.6, +12.8, −3.8 | 31.2 | 30.5–31.8 |
| II · exploratory repeat | Add the first change at every cycle | +35.8, +83.5, +176.9, +201.3 | 141.5 | 138.1–144.8 |

Series I reached about 1.48, 1.54, 1.23 and 1.38 times the first force, for a final change of +22.8 N (+22.0 to +23.5 N at the pixel corners). Series II fell to about 0.81 of initial after four cycles and ended at 1.06 after five (+3.8 N, +3.1 to +4.6 at the corners). These are approximate readings from the two connected black curves. We assigned series by the normalised plots in Figs. 7 and 8. Figure 4's caption counts do not fully agree with the displayed points. Use the plotted cycle numbers. We excluded the non-butter products. The second series was already visible while reading the first. It offers a check against a universal direction, with no claim to blind replication. Plot-reading perturbations hold axes fixed. They do not cover timing, lot variation, within-package correlation, test history or unreported scatter.

A **different** experiment by [Rukke et al. (2013), Fig. 4](https://nrs.blob.core.windows.net/pdfs/nrspdf-f1c27d4e-8d92-4364-a4cb-a62d2002a947.pdf#page=5) used one 5 h exposure per treatment at 20, 25 or 30 °C and 48 h at 4 °C before testing 500 g packages. Three packages per exposure, four readings per package. The approximate median at 4 °C after the highest exposure was 1.72 times the fresh median, a difference around +31 N (±0.15 N for adverse one-pixel shifts). Figure 4 names medians in the legend despite a reference to averages in the discussion. This is an exploratory fresh-to-treated comparison. Omit this study from the repeated-cycle scores because the three exposures belong to different groups. We could not establish age matching to a simultaneous cold group from the plot.

For contrast, [Rønholt et al. (2012)](https://doi.org/10.1016/j.foodchem.2012.05.087) saw a fall in oscillatory storage modulus under fluctuating storage. Their water content, preparation, fixture and history differ. [Buldo, Andersen and Wiking (2013)](https://doi.org/10.1007/s11483-013-9299-y) observed needle, cone and fracture responses with different sensitivities. A rise in one measure cannot settle the direction of the others. See [earlier extraction cautions](../../lipids-iii/Butter.md) and [fixture evidence](../../lipids-xi/contact/Evidence.md).

## Extracted fat · the history changes the shape of a scan

[Nelson, Barbano and Drake (2025), Table 2](https://doi.org/10.3168/jds.2025-26576) measured 40 milk fats chosen to span fatty acid composition. Read this as an assay of **integrated area under each DSC melting scan**, normalised with a horizontal baseline ending at 43 °C. It has no direct mapping to a mass of liquid, accessible oil, absolute enthalpy or stiffness. The authors also discuss estimated liquid proportions. We do not add any estimated initial liquid to the measured areas.

Hermetically sealed portions about 6.5–7.5 mg, duplicate runs. Both programmes start here at 50 °C and cool at 10 K/min to 1 °C. B holds there 30 min. C holds there 3 min, warms to 25 °C at 2 K/min, holds 10 min, returns to 1 °C at 2 K/min and holds 30 min. Both reheat at 2 K/min to 50 °C. C changes cooling rate, dwell and history simultaneously. Sequence effects remain possible. [Lipids II](../../lipids-ii/Thermal-evidence.md) covered the high-temperature tail. The overall effect at 15 °C was known before this retrospective calculation.

| Temperature | C minus B, points | Possible SE of mean contrast, points | Error using B | Error adding shift from 15 °C |
|---:|---:|---:|---:|---:|
| 5 °C | 0.0 | 0.13–0.57 | 0.0 | +11.2 |
| 10 °C | +4.1 | 0.30–1.38 | −4.1 | +7.1 |
| 15 °C | +11.2 | 0.30–2.13 | excluded | calibration |
| 20 °C | +7.6 | 0.44–2.91 | −7.6 | +3.6 |
| 25 °C | +4.5 | 0.21–2.29 | −4.5 | +6.7 |

The temperature-specific baseline forecasts C from B. A competing rule adds the 15 °C difference everywhere. **RMSE worsens from 4.87 to 7.64 points** on the four remaining temperatures. Every offset prediction overshoots. The SDs are across the same fats. Assuming independence between fats and pairing protocols within a fat, unknown within-pair correlation gives SE from |SD₁−SD₂|/√40 to (SD₁+SD₂)/√40. This ignores source clustering, rounding and measurement systematics. Temperatures from a scan are correlated. No sample-level prediction or population confidence statement follows.

## Reproduce

Use Python 3.9 or newer with the standard library in this directory. No internet is needed for the first two commands.

```sh
python3 -IB check.py -v
python3 -IB compare.py temper
python3 -IB compare.py penetration < first.csv
```

The tests check the milk-fat scan contrasts, a delay bound and synthetic fixtures for the optional inputs. The third command uses a private reading. From the 2011 PDF page 5 at 400 dpi, crop 1200 × 1120 pixels at (500,340) measured from the top left. In each file use header `cycle,y_px` followed by cycle numbers from 0 through 4 for I or 5 for II and the plus-marker centre ordinates in crop pixels, downward positive. The first series begins at the lower force. The curves cross between 3 and 4. On the logarithmic axis, y = 91 and 982 give 200 and 2 N. Use the normalised figures as a cross-check. For 2013 use page 5 at 400 dpi, crop 1330 × 1180 at (1700,1910), 88 N at y = 95 and 16 N at 1073. Read the first and fourth black squares against this linear axis. For more tests see [compression](Mould.md) and [recovery](Recovery.md).

**Attribution.** [temper.csv](temper.csv) adapts five temperature rows from Carly Nelson, David M. Barbano and MaryAnne Drake, [Interaction of fatty acid composition and temperature cycling on melting properties of milk fat](https://www.journalofdairyscience.org/action/showPdf?pii=S0022030225004266), Journal of Dairy Science 108, 9129–9143 (2025), Table 2, © the authors, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Selected two programmes and renamed columns. Means and SDs retain their printed units and precision. This CSV retains CC BY 4.0. No endorsement is implied. Code uses the project licence. Other articles, thesis inputs and digitised figures are excluded. The linked studies, interpretation and checks were reviewed with AI assistance. No food-safety inference.
