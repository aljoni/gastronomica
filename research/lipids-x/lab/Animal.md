# How much of each extracted fat was solid?

At 20 °C the measured solid fat content (SFC) ranged from 3.87% in a chicken-skin extract to 48.88% in a beef adipose extract. Even the ranking changes. At 35 °C beef exceeds mutton by 1.51 percentage points. At 40 °C mutton exceeds beef by 0.34 points. The authors give the two 40 °C entries the same statistical grouping. This observation alone cannot establish a population crossover.

## Reading the measurements

[animal.csv](animal.csv) contains all 23 numerical observations for the three animal columns of Table 3 in [Faridah et al. (2025)](https://doi.org/10.1016/j.fochx.2025.102583). Each row identifies an extract, bath temperature in °C, mean SFC in percent and sample standard deviation in percentage points across three trials. These estimates characterise assay repeatability. They do not describe animal-to-animal diversity, independent validation of a solver or confidence bands on a thermal history.

| CSV id | Source column | Tissue | Numeric range, °C | Non-detections, °C | Saturated / unsaturated fatty acids, % |
|---|---|---|---|---|---|
| chicken | CF | Skin | 0–35 | 40, 45, 50, 55, 60 | 31.04 / 68.96 |
| beef | BF | Mixed adipose sites | 0–50 | 55, 60 | 60.56 / 39.44 |
| mutton | MF | Mixed adipose sites | 0–45 | 50, 55, 60 | 55.87 / 43.38 |

* **Preparation (§2.1).** The authors minced market samples from Selangor, Malaysia, freeze-dried them for five days at −50 °C and extracted fat with a supercritical fluid at 50 °C and 30 MPa. The extracts were stored sealed at 4 °C. None of these rows describes whole meat, in situ tissue or rendered pan drippings.
* **Composition (§2.7, Table 2).** The authors analysed fatty acid methyl esters by gas chromatography with flame ionisation detection. The two class totals as printed for mutton add to 99.25%. They remain as reported, without renormalisation. Fatty acid class percentages cannot identify individual triglycerides or be substituted for SFC.
* **Solid fat (§§2.9, 2.14.1, Table 3).** The study used Bruker time-domain nuclear magnetic resonance (TD-NMR), MPOB p4.8. Samples melted at 70 °C were mixed and dispensed to 3 cm depth. The tubes spent 30 minutes at 70 °C and 90 minutes at 0 °C before the first reading. The paper describes repeated conditioning in controlled baths for subsequent setpoints but gives no separately specified dwell at each warmer temperature. Bath setpoints were 0, 10, 20, 25, 30, 35, 40, 45, 50, 55 and 60 °C.

Treat each point as a conditioned reading. The line between two readings, if drawn, is a visual guide. Never replace a non-detection with zero, extrapolate beyond observations or interpret bath temperatures as elapsed times. At 50 °C the beef mean of 0.02% is smaller than its SD of 0.04 points. At 25 °C the mutton SD is 6.65 points. Keep both uncertainties visible. An arithmetic complement of SFC would be a derived operational liquid estimate. It cannot tell us what escapes a structure, becomes mobile or collects on cookware.

## Why calorimetry stays separate

The same paper reports two differential scanning calorimetry (DSC) melting events per extract in Table 4. Each pair below gives peak temperature and reported peak enthalpy per gram of sample. The paper provides no matching SD for the DSC events.

| Extract | Peak 1, °C | ΔH₁, J/g | Peak 2, °C | ΔH₂, J/g |
|---|---:|---:|---:|---:|
| chicken | 3.80 | 49.07 | 31.45 | 26.57 |
| beef | 6.40 | 15.01 | 48.28 | 38.36 |
| mutton | 2.84 | 35.87 | 41.14 | 20.64 |

Section 2.12 describes sealed 5–10 mg portions, an empty reference, a minute at 25 °C, heating to 70 °C at 10 °C/min, a ten-minute hold and cooling to −50 °C at the same rate. Every first peak lies **below** the stated heating start. The method leaves the low-temperature heating history unresolved. We have not assumed a missing reheat scan.

The two assays use different conditioning. Peak areas cannot be assigned to TD-NMR intervals, and an event enthalpy per gram of sample cannot be assigned to each gram of solid that disappears. The data here support a comparison of measured samples only. A thermal calculation would require matched conditioning, baseline-corrected heat-flow histories, sensible heat and transport properties under defined boundary conditions.

## Source and reuse

Mohd Razali Faridah, Amelia Najwa Ahmad Hairi, Masni Mat Yusoff, Ashari Rozzamri, Wan Zunairah Wan Ibadullah and Mohammad Rashedi Ismail-Fitry. [Comparison of the physicochemical properties of palm-based shortenings of various melting temperatures and animal fats](https://doi.org/10.1016/j.fochx.2025.102583). *Food Chemistry: X* 28 (2025), 102583. [Open full text](https://pmc.ncbi.nlm.nih.gov/articles/PMC12163408/).

© 2025 The Authors. Published by Elsevier Ltd under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), as stated on page 1. The adapted data in this note and CSV retain that attribution and licence. Gastronomica selected the animal observations from Tables 2–4, expanded sample labels, reshaped the SFC data, separated non-detections and omitted significance superscripts. Interpretation, comparisons and presentation are Gastronomica's own. No author endorsement is implied.
