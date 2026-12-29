# Comparing two intact fats on warming

**The choice of starting point changes the comparison.** The higher-melting stearin contains more apparent solid fat at every reported temperature. Under both tested heat assignments, warming it from 10 to 20 °C requires *less* energy per gram than warming the original anhydrous milk fat. From 20 to 35 °C it requires *more*. How much material changes phase in each interval matters, as does the heat assigned to that change.

## What the source establishes

[Gerlei et al. (2024), Foods 13, 3305](https://doi.org/10.3390/foods13203305), §§2.1, 2.5–2.6, 3.4 and Tables 3–4. The two industrial samples are anhydrous milk fat (AMF) and a stearin fraction of anhydrous milk fat (AMF41), supplied by Corman. The paper reports composition separately in Tables 1–2. A shared source and protocol do not establish a paired feed and residue from the same separation. Neither is whole butter. The 41 in the sample identifier is not a solver threshold.

| Assay | Preparation and observations | Limits |
|---|---|---|
| S · pulsed NMR | Bruker Minispec mq20, indirect ISO 8292-2:2010. Triplicate solid fat content at 10, 20, 30, 35 °C, percent of total fat. | The article refers to the standard. Tube temperature histories, precise dwell schedule and per-replicate data are not given there. These observations need not come from one continuously warming specimen. |
| D · DSC percentages | TA Discovery DSC 2500, indium calibration, approximately 10 mg hermetic aluminium pans, nitrogen purge, empty reference. At 80 °C for 30 min, cool to −80 °C at 5 K/min, hold 1 min, heat to 80 °C at 5 K/min. Triplicate. | Percentages derived from melting profiles by a different assay. An NMR tube and a DSC pan do not necessarily have the same crystalline populations. No measured spatial gradient or contact temperature. |
| H · melting enthalpy scale | Same DSC programme. 61.96 ± 2.51 J/g for AMF, 76.14 ± 1.36 J/g for AMF41. The respective reported endothermic offsets are 33.59 ± 0.64 °C and 44.74 ± 0.30 °C. | The paper says Table 3 selects peaks by maximum enthalpy. Neither the absolute integrated excess over 10–35 °C nor a local fusion energy per unit crystal has been established. Peak offsets are not substitutes for endpoint inventories. |

The [original input](../../lipids-viii/phase/material.csv) is reused. Both NMR and DSC observations and all quoted spreads, in percentage points, are shown here. Each temperature is a measurement setting. No pressure dependence is available.

| °C | AMF, S | AMF, D | AMF41, S | AMF41, D |
|---:|---:|---:|---:|---:|
| 10 | 42.40 ± 0.24 | 49.07 ± 1.26 | 67.99 ± 0.01 | 78.06 ± 1.00 |
| 20 | 13.89 ± 0.16 | 14.87 ± 0.16 | 44.36 ± 0.08 | 69.37 ± 0.16 |
| 30 | 2.71 ± 0.18 | 1.10 ± 0.10 | 23.29 ± 0.08 | 44.32 ± 0.38 |
| 35 | 0.23 ± 0.16 | 0.01 ± 0.01 | 13.40 ± 0.12 | 26.16 ± 0.33 |

Two contrasts warn against treating the assays as interchangeable. For AMF41 at 20 °C the values differ by 25.01 percentage points. For AMF, a nominally nonzero 35 °C solid signal survives above the listed offset. The experiment keeps both endpoints as reported. The larger AMF41 tail remains in the specimen even at the warmest permitted point.

## Starting states and independent energy check

Following the [Lipids VIII numerical convention](../../lipids-viii/phase/README.md), convert S and D to fractions. Use S as the apparent solid fraction. Let m be intact fat mass in grams. With a sensible baseline c = 2 J/(g K), the conditional inventory is

    E(T) = m [c(T−10) + H B(T)]  J
    split     B(T) = D(10)−D(T)
    flat      B(T) = [D(10)−D(35)] [S(10)−S(T)]/[S(10)−S(35)].

Piecewise linear between the four knots, these closures have identical solid inventories at a given temperature. The first assigns distinct conversion energies in each interval. The other assumes equal energy per converted gram and preserves the total 10→35 °C scale. Neither identifies a chemical species or supplies a nucleation law. c is an assumed constant, with no sample-specific error bar. Do not add measured apparent capacity over the same melting interval.

**10 °C and 20 °C starts are supported as separate intact initialisations of this monotone heating proxy.** At either start set peak temperature equal to current temperature, withdrawn mass zero and initial enthalpy E(Tstart). At 20 °C the 10–20 °C interval has already converted. The stored energy at that point belongs to the initial inventory. Charge only E(T)−E(Tstart) as new heat. A specimen cooled to 20 °C from above, previously drained or with unknown conditioning cannot be assigned the same state on temperature alone.

| 20 g uniform charge | Apparent solid at 10 °C (g) | At 20 °C (g) | At 35 °C (g) | 10→20 °C (J) | 20→35 °C (J) | 10→35 °C (J) |
|---|---:|---:|---:|---:|---:|---:|
| AMF, split | 8.480 | 2.778 | 0.046 | 823.806 | 784.145 | 1607.952 |
| AMF, flat | 8.480 | 2.778 | 0.046 | 811.020 | 796.932 | 1607.952 |
| AMF41, split | 13.598 | 8.872 | 2.680 | 532.331 | 1258.002 | 1790.333 |
| AMF41, flat | 13.598 | 8.872 | 2.680 | 742.106 | 1048.227 | 1790.333 |

The heat assignment alone shifts AMF41's 10→20 °C requirement by **209.775 J**. Matching the 35 °C total cannot discriminate these models. A useful independent test would directly integrate a **baseline-subtracted** heat trace on each interval for the same lot and thermal programme used for phase observations. Measure sensible capacity outside the transitions, sample temperature, replicate variability and water content. Reserve a separate lot and heating schedule before choosing a closure.

**Sensitivity.** In [anchors.json](anchors.json) each numerical triple is nominal, lowest corner, highest corner. For each material [anchors.py](anchors.py) perturbs eight fraction observations plus one shared H by one published ± width each, across 512 corners. The ordering above survives for each closure applied consistently to both samples. For example, split 10→20 °C spans 789.75–859.28 J for AMF and 512.62–552.68 J for AMF41. This box does not describe probabilities, lot uncertainty, assay biases or uncertainty in sensible heat or contact. No validation of a heating time or spatial interpolation follows from these uniform charge tests. All aggregate comparisons use numerical proxies and no measured calorimetry of a 20 g charge.

## Independent checks

Using the original [Europe PMC XML](https://www.ebi.ac.uk/europepmc/webservices/rest/PMC11507071/fullTextXML), all 36 distinct numbers used here agree exactly with the inherited input. These comprise 2 materials × (4 S means and spreads, 4 D means and spreads, 1 H mean and spread). For a different mass, pass for example `--mass-g 15`. The Core check always uses the reference 20 g. Run from this directory with JDK 21, Python 3.9+ and a fresh output directory.

~~~sh
out="$PWD/anchors-results"
mkdir "$out"
python3 -IB anchors.py > "$out/anchors.json"
cmp "$out/anchors.json" anchors.json
javac --release 21 -sourcepath ../../../engine/core/src/main/java -d "$out" VerifyAnchors.java
java -cp "$out" VerifyAnchors ../../lipids-viii/phase/material.csv > "$out/core.csv"
python3 -IB check_anchors.py "$out/core.csv"
# Optional independent table check, using a downloaded XML
python3 -IB anchors.py --article /absolute/path/to/article.xml
~~~

The numerical fixture uses decimal arithmetic. For each of 16 material/closure/temperature cases, the [Core check](VerifyAnchors.java) compares initialisation against advancing the intact 10 °C state and the intact 20 °C state where applicable. All agree in mass (10⁻¹⁵ kg), enthalpy (10⁻⁹ J) and temperature (10⁻¹² K). The [external comparison](check_anchors.py) allows 6×10⁻⁹ J or g after the fixture's eight-decimal rounding. In each material and closure combination, starting just outside either endpoint, requested cooling and excess heating were refused. These checks concern the monotone Core experiment alone. No inference to arbitrary thermal histories, flow, mixed fats, whole butter or installed Studio behaviour.

## Coconut oil remains a candidate

[Dhaygude, Soós, Zeke and Somogyi (2018), §§2–3, Figure 1 and Table 2](https://doi.org/10.1515/hjic-2018-0015) give useful comparative static evidence for non-hydrogenated and fully hydrogenated coconut oils. The [publisher PDF](https://hjic.mk.uni-pannon.hu/index.php/hjic/article/download/hjic-2018-0015/776) reports storage at 10 °C before testing. Triplicate Bruker Minispec 300 readings following AOCS Cd 16b-93 cover 5–30 °C at 5 K increments. The fully hydrogenated material has a higher mean solid signal at all six points. The largest separation is 22.44 percentage points at 25 °C. Individual measurement spreads are unavailable. Later plots renormalise the initial signal. No source table or digitised series is redistributed.

The separate DSC measurements use about 20 mg per pan, triplicate. Cool to 0 °C at 1 K/min, hold 10 min, heat to 80 °C at the same rate, hold 30 min, cool to −20 °C at 1 K/min, hold 10 min and finally heat at 5 K/min to 20 °C. Reported melting peaks exceed 20 °C, so the last reheating alone cannot contain them. The printed heat integrals for non-hydrogenated and fully hydrogenated oils are 46.38 and 80.24 J/g. The latter includes a material change. It is inappropriate to use hydrogenation as a stand-in for an ordinary thermal history.

[Kahwaji and White (2019), §§2–3](https://doi.org/10.3390/app9081627) analyse different retail products in sealed 10–15 mg samples with an indium-calibrated TA Q200 under helium, at least three specimens per material. Heat integrals use 10 K/min and peak temperatures use 2 K/min. For refined coconut oil the first melt gives 127 ± 13 J/g and the 20-heating-curve average for the **same sample** gives 105 ± 11 J/g. The virgin product average is 106 ± 11 J/g. These are quoted measurement uncertainties, not 20 independent lots. The refined average is about **2.26 times** Dhaygude's non-hydrogenated value, even though melting peaks are close. Distinct products, calibration, histories and integration ranges preclude inferring a unique correction factor. New lot-matched heat, SFC and independent thermal property measurements are needed before offering a coconut heating experiment. No comparative coconut parameter set is introduced.

**Attribution.** Numerical anchors and adaptations of Tables 3–4 from Maureen Gerlei et al. (2024), [Chemical Composition and Crystallization Behavior of Oil and Fat Blends for Spreadable Fat Applications](https://doi.org/10.3390/foods13203305), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Conversion to fractions, energetic hypotheses, sensitivity corners and independent checks are new. No endorsement implied. AI-assisted research and software. No independent physical validation or food-safety qualification.
