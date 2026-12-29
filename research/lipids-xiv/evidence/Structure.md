# Which structure, which test, which loss?

[Register and reproduction](README.md) · [Suggested measurements](Experiment.md)

## S1 · does cutting resistance predict creep?

[Harnett (1989), *The rheology of butter*, Chapters 2–4 and 6B](https://mro.massey.ac.nz/items/40bbe0b1-edc3-4e96-bae1-23cdedce1187). This comparison uses [Tables 6.2 and 6.3, thesis p. 180](https://mro.massey.ac.nz/server/api/core/bitstreams/0b2f365d-3f64-452a-91b1-bde71b715af6/content). The indexed table extraction agrees in direction with the discussion. Verification against the scan remains pending. Read the [defined split](CREEP-PLAN.md) and distinguish this comparison from [XIII's creep–recovery test](../../lipids-xiii/evidence/Recovery.md).

One 600 kg cream supply split into three batches before churning. Rapid cooling reaches 5 °C then rises to 11.5 °C. Slow cooling reaches 13 °C then 11.5 °C. Alnarp reaches 4 °C for 4 s then 21 °C for 4 h before cooling to 11.5 °C. All hold overnight before churning. Exit temperatures differ (16.0, 16.3 and 15.7 °C). General storage conditions specify at least a month at 5 °C, with 30 days at 4 °C specified separately for hardness.

* Sectility H is the reported gram load scale of a wire cutting at 40 mm/min across a 48 mm diameter specimen, equilibrated for at least 5 h at 10 °C. Duplicate readings, unreported scatter in Table 6.2. This is instrument-specific.
* First creep uses the 17 h experiment of §6B. The general shear fixture takes two 48 × 48 × 30 mm specimens around a moving plate. Use the fitted instantaneous compliance J₀ and reported sum ΣJ in units of 10⁻⁸ Pa⁻¹, and terminal viscosity η in units of 10¹⁰ Pa s. The conditioning details, stress and temperature for the exact Table 6.3 runs cannot all be confirmed from that table alone. The viscosity is a term in a model for the *whole specimen*, distinct from the dynamic viscosity of escaped oil.

Test the mapping y = yᵣ(H/Hᵣ)ᵏ, where r is rapid cooling. For compliance take k = −1 and for viscosity k = +1. The unchanged prediction sets k = 0. Errors = 100(predicted/observed − 1), in percent. Two assessment points each. Neither treatment is an independent milk supply.

| Observable | Rule | Slow | Alnarp | RMS | RMS rounding corners | RMS fitted-error corners |
|---|---|---:|---:|---:|---:|---:|
| J₀ | unchanged | −1.79 | −3.51 | 2.78 | 1.25–4.46 | 2.28–18.06 |
| J₀ | scaled | +1.19 | +15.11 | 10.72 | 9.20–12.40 | 2.76–29.78 |
| ΣJ | unchanged | −23.21 | −38.92 | 32.04 | 31.02–33.08 | 22.47–42.32 |
| ΣJ | scaled | −20.89 | −27.13 | 24.21 | 22.96–25.46 | 12.88–35.98 |
| η | unchanged | −26.03 | +14.89 | 21.20 | 20.42–21.99 | 8.14–35.01 |
| η | scaled | −28.20 | −3.69 | 20.11 | 19.13–21.17 | 9.48–38.19 |

The simple hardness rule improves the nominal prediction of ΣJ and worsens the instantaneous one. A single scalar ‘softness’ cannot be justified by this result. The individual error sensitivities are large. The slow viscosity alone has a printed absolute error about 27% of its fitted value. Perturbations are (i) ± half the last displayed unit, including ±0.5 on the hardness scale as a *trial* despite uncertain precision of trailing zeros, and separately (ii) ± each printed fit error, H held fixed. Ranges report **sampled** extrema including the nominal point and all corners. Interior fits can have lower RMS. Unknown correlation and batch variability prohibit an inferential ranking.

To reproduce locally, give `contrasts.py creep` a CSV headed `group,hardness,J0,Jsum,eta,err_J0,err_Jsum,err_eta` in row order `rapid,slow,alnarp`. Transcribe positive numbers in the printed scales, including parenthesised absolute errors as separate numbers. The rounding increments in the script are specific to these tables.

**Unresolved.** [XIII's earlier protocol](../../lipids-xiii/evidence/WORKING-PLAN.md) refers to Table 7.5 on reworking. The accessible indexed content ended before those pairs and the full download failed. The [XI processing split](../../lipids-xi/mechanics/PLAN.md) also remains unscored. The accessible text of [Acevedo et al.](https://doi.org/10.1039/C6RA24829B) recovered captions but could not resolve all bars in Figs. 5B and 6B. No substituted estimates. Section 6B tests a different intervention.

## S2 · the yield scale needs a units check

[Mohamed, Jenkins, Oliveira and Simmchen (2025), Fig. 2A, C, D](https://doi.org/10.1063/5.0255346), [accessible PDF](https://pure.strath.ac.uk/ws/portalfiles/portal/275094919/Mohamed-etal-2025-Rheology-and-sensorial-properties-in-traditional-and-plant-based-_vegan_-shortbread.pdf). Diagnostic arithmetic from the authors’ [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) figure. Commercial dairy butter with 82% total fat. Roughened 40 mm parallel plates, 1.8 mm gap, separate specimens in triplicate. At 20 °C, compare the 1 rad/s point in the 0.1% frequency sweep to the 0.1% point in the 1 rad/s amplitude sweep.

**Flag the discrepancy.** Near 0.1% strain, the in-phase stress amplitude in the linear regime is G′ × 0.001. The storage-modulus reading gives **119 Pa**, but the elastic-stress axis gives about **10,359 Pa**. Their ratio is 86.8 (82.3–91.4 for independent ±2 px ordinate changes). The two sweeps have different protocols and specimens. Percent versus fractional strain is a possible source of scale error. Without raw units, stress definition and matched repeats we cannot diagnose a unique cause, correct the figure or use its peak to set an absolute shear threshold.

The thermal sweep on warming in 5 K increments with 5 min soaks gives a fall of about **2.90 log₁₀ units** in the plotted G′ from 35 to 40 °C (2.82–2.97 at the same pixel corners). Check instrument floor, wall slip, changing contact and sample integrity before using an absolute hot modulus. This experiment supports pronounced apparent weakening under this protocol. It provides no unloading curve, irreversible fraction, release criterion or cooling recovery law.

For `contrasts.py units`, render physical PDF page 4 at 550 dpi. Use zero-based crop origins (421,3530) for A and (421,4280) for C and D. Read the centres of filled yellow markers at x ≈ 332 (A), 409 (C), 1551 and 1622 (D), with ordinate anchors 1 and 0.1 MPa at y = 67 and 275 for A, 0.1 and 0.0001 MPa at y = 169 and 626 for C, 10 and 10⁻⁹ MPa at y = 63 and 626 for D. Interpolate log ordinate linearly between tick marks. Marker uncertainty is a reading sensitivity only. The code contains these four derived point locations, no source graphics.

## S3 · forcing changes what is collected

[Multicomponent oleogels, §2.3 and Fig. 6e–f](https://doi.org/10.3390/foods12163093). The 6% carnauba wax control in rice bran oil was prepared at 90 °C and cooled statically. At 25 °C after 24 h, about 1 g in a 1 mL tube was spun for 15 min then inverted for 10 min on filter paper. Changing 2,000 to 10,000 rpm changes centrifugal acceleration 25-fold at fixed radius. Reported binding exceeded 99% under the gentle condition for this control and dropped to 79.38 ± 2.14% at high speed, **over 19.62 percentage points of change** on the reported means, n ≥ 3. Binding here is mass remaining as a fraction of initial sample. Keep the quoted spread without treating it as a confidence interval. The rotor radius, spatial pore pressure and contributions of inversion/contact are unresolved. The 3% beeswax control retained over 99% even at the higher speed, with different concentration and preparation. Avoid inferring a universal speed-to-loss factor.

[Boode's pressure-driven tests](https://doi.org/10.18174/201260), [earlier extraction](../../lipids-xi/mechanics/README.md), provide a complementary check on mechanism. Measured permeation involved an external oil supply. The previous two-point power fits overestimated every subsequent nominal permeability point, by up to 2.68×. Globule aspiration with sub-micrometre tips is a separate measurement. Neither method resolves changing accessible mass in a deforming, self-draining specimen.

## S4 · visible separation, repeated collection and centrifugation differ

[Gültekin, Turan and Şimşek (2025), Table 1, §§2.2.15–16, Fig. 1](https://doi.org/10.1021/acsomega.5c05563). Derived differences from the authors’ [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) figure. A hazelnut spread incorporating grape molasses is a test of assay dependence. It is compositionally distant from butter. The A family contains 14.5–15% molasses, B 24–25%. Both vary stabiliser and skimmed milk powder in matching code order. The formulations also differ in paste proportion and particle-size distributions.

* Accelerated oil separation (AOS), n = 2 in Fig. 1. Centrifuge 10 g at 465 g acceleration for 10 min at 20 °C. Measure separated oil as mass percent of product.
* Cumulative oil separation (COS), n = 3. Store 30 g in closed 50 mL glass jars. Sample the same jars on ten occasions over 37 days by inversion onto tared paper for 10 min. The protocol combines separation during rest with repeated disturbance and a capillary sink. At 25 °C the authors report no COS for A1 but about 8.6% AOS. The paper's abstract also quotes 0.23% COS without the same explicit 25 °C endpoint context. The methods describe weighing the absorbed oil but leave the cumulative percentage denominator insufficiently explicit for the [registered proportional assessment](RELEASE-PLAN.md). **Withhold that score**. Neither a zero under one protocol nor loss into paper measures clean spontaneous detachment onto a flat impermeable support.

AOS-only assessment, reserve all B outcomes. Predict each B reading with the A mean or the same-index A reading. Each entry below is predicted minus measured in percentage points. Perturb each bar top independently by ±1 pixel, grid fixed. Bar-end reading precision is approximately 0.12 point. Preserve additional digits for reproducing the score.

| Rule | B0 | B1 | B2 | B3 | RMS | Pixel corners |
|---|---:|---:|---:|---:|---:|---:|
| A mean | −9.04 | −4.26 | −6.46 | −4.99 | 6.45 | 6.22–6.69 |
| Match code | −6.00 | −5.27 | −7.35 | −6.13 | 6.23 | 5.99–6.48 |

Both underpredict every held-out nominal mean. The small RMS difference does not establish superior prediction. Pixel changes ignore plotted experimental scatter, small sample size, shared control uncertainty and axis placement. The paper's results were known when digitising, after the protocol choice. No parameters are fitted to B and no causal effect is isolated.

For independent reading, use the [original open Fig. 1 image](https://pmc-oa-opendata.s3.amazonaws.com/PMC12391954.1/ao5c05563_0001.jpg), 827 × 311, SHA-256 `b4b4ebb24495c8aadb0de38324bc3af44805629fc4c9c883a730a49d9d3e0229`. The optional command in [README](README.md) extracts blue-bar tops from six columns per bar, avoiding the error whiskers. Use 204 px per 25 points. JPEG decoding can move an edge. No error whisker lengths enter the scores.

## S5 · freezing a pool changes the question

[Lopez et al., cooling-rate study](https://www.journalofdairyscience.org/article/S0022-0302%2805%2972713-2/fulltext) jointly tracked anhydrous milk fat by synchrotron diffraction and calorimetry, cooling from 60 to −10 °C at 1 and 3 K/min. The reported exothermic peaks at 17.2 and 13.7 °C accompanied multiple lamellar organisations. On warming at 2 K/min, structural rearrangements preceded final melting near 39 °C. These are protocol-specific features, without transferable uncertainty bounds here. Peak temperatures identify neither a single arrest point nor latent heat per kilogram of selectively released oil. [XIII's separate set of 40 extracted fats](../../lipids-xiii/evidence/README.md) already found the effect of tempering on cumulative melting area varied with temperature.

Keep a permanently mobile liquid as a control. A reversible local enthalpy curve can test solid/liquid mass and energy accounting and a resistance change can test sensitivity. Neither supplies measured kinetics, interfacial adhesion or a yield law. Resolve withdrawal composition, cooling-rate-dependent calorimetry, solid fraction and mechanical recovery on collected fractions. Measure remobilisation on tilt after each hold. Distinguish an immobilised connected network from mobile liquid trapped by surface pinning. Fixed mass in a cell after cooling alone cannot distinguish these processes.
