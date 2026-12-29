# Does a cooling history survive cutting a cylinder?

[Pre-extraction protocol](MOULD-PLAN.md) · [Local reader](mould.py) · [Home](README.md)

**A close experimental analogue exists.** [Kaufmann et al. (2012), §§2.1–2.6, 3.2 and Fig. 3](https://doi.org/10.1016/j.idairyj.2012.02.004) compared two preparations of anhydrous milk fat (AMF) and four mixtures containing rapeseed oil. The difference in fracture stress for pure AMF was about **141 kPa**. The difference in strain at fracture was much less clear. These are stress and deformation at a destructive event. They do not identify the onset of yielding or the remaining shape after unloading.

## Experimental contrast

AMF preparation included 30 min at 65 °C. The mixtures specify oil by mass. For compression the investigators cooled 50 mL portions from 65 °C in tubes. One bath was programmed at 0.05 K/min to 5 °C. The other treatment immersed tubes directly into a 5 °C bath. That treatment does not establish a spatially uniform 5 K/min ramp in the specimen. Separate calorimetry and microscopy preparations followed other programmes.

After 1,400 min at 5 °C the investigators cut discs 24 mm in diameter and 13 ± 1 mm thick. They reported five uniaxial compression replicates and six solid fat content (SFC) measurements by pulsed NMR on samples taken after similar preparation. Pair condition means, never individual assays. The article infers axial stress at fracture as force × current height / (initial area × initial height) and compressive Hencky strain as ln(initial height/current height). The stress conversion assumes uniform area change at fixed volume. Slip, local fracture and expelled liquid can challenge this conversion.

Equal nominal dimensions do not guarantee equal volumes. At exactly 24 mm diameter, ±1 mm thickness alone spans about ±7.7% around the nominal cylinder volume of 5.88 mL. There is no direct matching of full temperature fields, individual masses, gas fractions or residual stresses. Compare the result to the proposed **fast/slow preparation** arms. Neither an untouched whole-butter control nor whole butter remelted in a mould appears in this test.

## Readings and tests

All five compositions were legible on both panels. In order of increasing rapeseed oil mass fraction from 0 to 40% in 10-point increments, the approximate **fast minus slow** stress differences were +141, +165, +147, +66 and +22 kPa. Corresponding strain differences were −0.010, +0.003, −0.063, −0.089 and −0.059. For pure AMF, fast cooling also yielded about 7 percentage points more solid fat. We cannot attribute its stress contrast to network geometry alone.

Move the pure AMF ordinates independently to the opposite ends of their plotted one-standard-error bars. The stress difference spans +116 to +167 kPa, while the strain difference spans −0.028 to +0.008. Moving each ordinate by a further pixel expands the stress range to approximately +115 to +168 kPa. Magnitude of the strain error from one pixel per mark is about 0.00042. These are reading and scatter scenarios. Neither interval quantifies population uncertainty.

Train on slow means and predict fast, then reverse. The unchanged rule transfers each value at the same composition. The second rule fits the straight line y = a + b SFC to the five training points and supplies the assessment group's measured SFC. It has that informational advantage. A point is outside the training range if its plotted SFC falls beyond the extreme training centres. The highest and lowest SFC contrasts need caution as the 40% pair differs by only about 0.1 point. Errors are prediction less observation.

| Target and predictor | Signed errors in composition order | RMSE | Outside SFC range | Negative predictions |
|---|---|---:|---:|---:|
| Fast stress in kPa, unchanged | −141, −165, −147, −66, −22 | 121.6 | n/a | 0 |
| Fast stress, SFC | −113, −87, −78, −39, −45 | 77.6 | 2 | 1 |
| Slow stress, unchanged | +141, +165, +147, +66, +22 | 121.6 | n/a | 0 |
| Slow stress, SFC | +59, +95, +88, +50, +10 | 67.4 | 1 | 0 |
| Fast strain, unchanged | +.010, −.003, +.063, +.089, +.059 | .0557 | n/a | 0 |
| Fast strain, SFC | −.063, −.024, +.042, +.058, +.050 | .0495 | 2 | 1 |
| Slow strain, unchanged | −.010, +.003, −.063, −.089, −.059 | .0557 | n/a | 0 |
| Slow strain, SFC | −.010, +.016, −.020, −.066, −.084 | .0493 | 1 | 0 |

**Reject the transferable straight line.** It lowers overall error but underestimates all five fast stress means. It predicts a negative magnitude of compressive stress even within its nominal SFC range at 40% rapeseed oil. At 0% the negative strain prediction is an extrapolation. The results challenge that chosen relation. They do not rule out nonlinear or history-aware relations. The comparison spans one set of preparations with formulation and SFC covarying. It supplies no fit for free-surface deformation, phase kinetics or escape through a crystal structure.

## Reconstruction without redistributing the figure

Use your own copy of [the university thesis containing Paper I](https://pure.au.dk/ws/files/428945353/Non_isothermal_crystallization_of_milk_fat_and_blends_with_rapeseed_oil_NIKA.pdf#page=69), PDF page 69, journal page 77. The version read here had SHA-256 `50fff541cf1b4a7e1bc0861f6f491a530db9c05f49cf195359250cfc81eb8978`. Render at 600 dpi with Poppler. For panel A start the 1400 × 1250 pixel crop at (1140,530), for B at (2550,530), measured from the top left. Read black symbol centres in crop pixels, y increasing downward, nearest pixel. The solid line is fast, dashed is slow. Separate axes are calibrated from the following tick positions.

| Panel | SFC 25% and 55%, x | y at zero | y at upper tick | Upper value |
|---|---|---:|---:|---:|
| A | 232, 1319 | 1023 | 136 | 300 kPa |
| B | 212, 1280 | 1029 | 73 | 0.20 |

Make one CSV per panel with columns `oil_pct,x_fast,y_fast,x_slow,y_slow,se_fast_px,se_slow_px`. Enter the five compositions in increasing order. For pure AMF use half the vertical error-bar lengths rounded to pixels in the last two fields. For the remaining rows leave those fields empty. The script reads each panel's own SFC scale. Nominal one-pixel shifts correspond to 0.34 kPa or 0.00021 strain, and about 0.028 SFC points. Reproduction tests should compare approximate errors and signs, allowing for rasterisation and manual readings. No third-party figure or table is included.

```sh
python3 -IB mould.py stress < stress.csv
python3 -IB mould.py strain < strain.csv
```
