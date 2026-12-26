# Raw animal ingredients for external transport examples

U.S. Department of Agriculture, Agricultural Research Service, Beltsville Human Nutrition Research Center. [FoodData Central](https://fdc.nal.usda.gov/) publishes its data under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). The table below reports the original entries and the derived model fractions separately.

Source is [USDA FoodData Central, SR Legacy, April 2018 release](https://fdc.nal.usda.gov/download-datasets/), [direct CSV archive](https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip). SHA-256 b80817294b8850530aaedf2e515c02593b1824f763a0ff356e5c2081643e6fd0. Authoritative tabular inputs are in food.csv and food_nutrient.csv joined by fdc_id. Match nutrient.csv by nutrient_id. Table columns are Water (1051), Protein (1003), Total lipid (1004), Ash (1007), and Carbohydrate by difference (1005). NDB IDs are from sr_legacy_food.csv. The [USDA documentation](https://fdc.nal.usda.gov/data-documentation) and [preceding SR28 technical description](https://www.ars.usda.gov/ARSUserFiles/80400525/Data/SR/sr28/sr28_doc.pdf#page=19) explain the source and conventions.

## Direct values

Units are grams per 100 grams raw edible material, wet basis. Descriptions are USDA food names. The last column is a computed closure diagnostic.

| FDC | NDB | Raw food | Water | Protein | Fat | Ash | CHO | Sum |
|---|---|---|---:|---:|---:|---:|---:|---:|
| [171077](https://fdc.nal.usda.gov/food-details/171077/nutrients) | 05062 | Chicken, broiler or fryers, breast, skinless, boneless, meat only, raw | 73.90 | 22.50 | 2.62 | 1.13 | 0 | 100.15 |
| [173627](https://fdc.nal.usda.gov/food-details/173627/nutrients) | 05096 | Chicken, broilers or fryers, dark meat, thigh, meat only, raw | 76.22 | 19.66 | 4.12 | 0.95 | 0 | 100.95 |
| [171955](https://fdc.nal.usda.gov/food-details/171955/nutrients) | 15015 | Fish, cod, Atlantic, raw | 81.22 | 17.81 | 0.67 | 1.16 | 0 | 100.86 |
| [175167](https://fdc.nal.usda.gov/food-details/175167/nutrients) | 15236 | Fish, salmon, Atlantic, farmed, raw | 64.89 | 20.42 | 13.42 | 1.13 | 0 | 99.86 |
| [175179](https://fdc.nal.usda.gov/food-details/175179/nutrients) | 15270 | Crustaceans, shrimp, raw | 78.45 | 20.10 | 0.51 | 1.23 | 0 | 100.29 |
| [168249](https://fdc.nal.usda.gov/food-details/168249/nutrients) | 10060 | Pork, fresh, loin, tenderloin, separable lean only, raw | 76.00 | 20.95 | 2.17 | 1.03 | 0 | 100.15 |

## Example closed fractions

Divide every constituent by the row sum and round protein, fat and ash fractions to seven decimal places. Allocate final rounding residue to water. Extra digits enforce exact mass closure only. Ash is an approximate inorganic pool. If using it as MINERALS, avoid counting individual minerals as extra mass. Assumed or calculated zero CHO does not quantify actual reactive sugar concentrations. Any trace substrate input requires separate justification.

| FDC | WATER | PROTEIN | FAT | MINERALS |
|---|---:|---:|---:|---:|
|171077|0.7378931|0.2246630|0.0261608|0.0112831|
|173627|0.7550272|0.1947499|0.0408123|0.0094106|
|171955|0.8052746|0.1765814|0.0066429|0.0115011|
|175167|0.6498098|0.2044863|0.1343881|0.0113158|
|175179|0.7822315|0.2004188|0.0050853|0.0122644|
|168249|0.7588617|0.2091862|0.0216675|0.0102846|

## Variability and limitations

The source marks water, protein, fat and ash as analytical (derivation_id 1) for breast, thigh, farmed salmon, shrimp and tenderloin. Cod has no derivation IDs for those four nutrients and unequal counts of 537, 605, 293, 165 data points respectively. Calling it a single assay would misrepresent the record. The source reports carbohydrate as assumed zero (derivation_id 68) except shrimp, where it is calculated (49). Independent analyses, nitrogen-to-protein estimates and different sample populations need not close exactly. The larger discrepancies exceed simple rounding.

Selected data_points and min–max from the archive give an indication of sample variation. Values are grams per 100 g before normalization. They do not give population confidence intervals.

| Food | Points per component | Water | Protein | Fat | Ash |
|---|---:|---:|---:|---:|---:|
| Breast | 6 | 72.94–74.69 | 21.88–23.44 | 1.86–3.45 | 1.10–1.17 |
| Thigh | 7 | 75.42–76.54 | 18.79–20.68 | 3.83–4.41 | 0.93–0.97 |
| Shrimp | 3 | 77.89–79.14 | 19.37–20.87 | 0.23–0.66 | 1.18–1.29 |
| Tenderloin | 12 | 74.67–79.27 | 15.58–22.97 | 1.38–3.21 | 0.81–1.17 |

The farmed salmon record lists four points per proximate. Salmon and cod omit min and max. Species, cut, trim, season, feeding, added brine, storage and preparation can change composition substantially. These values do not establish density, pH, binding, thermal conductivity, migration coefficients, protein kinetics or culinary quality. Use input uncertainty analysis before drawing conclusions about individual pieces. This table cannot validate food safety or nutrition.
