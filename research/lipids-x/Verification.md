# Lipids X · verification record

The public scientific files stand alone. Current Studio development, binaries and third-party raw data are excluded. The protocol checks calculations under specified assumptions. It does not establish general predictive validity.

| Check | Observed on Apple M2 Max | Reproduction |
|---|---|---|
| Java Core and CLI | 545 + 64 tests, no failures, errors or skips. Both documentation builds completed. | Gradle commands in [README](README.md) |
| Closed film | 19 × 121 records. Largest energy imbalance 2.18 × 10⁻¹¹ J and maximum combined origin drift 5.73 × 10⁻¹⁷ kg. Independent high-order integration checks time error on the same spatial law. | [Equations and diagnostics](flow/README.md) |
| Thermal array | First 25 frames, 3072 cells, 5 quantities, two arms give 768,000 values identical to VIII. Swapped samples, restart from 290 s, isothermal control and invalid cooling request checked. | [LabCheck](lab/LabCheck.java) and [array reference](lab/numerical.json) |
| Independent heat calculation | Gather six neighbours, integrate absolute enthalpy and invert it. Four paired runs at 61 times give 488 rows. Max absolute discrepancy below 2.2 × 10⁻¹⁴ K on temperature, 1.8 × 10⁻¹² g on inventory and 1.6 × 10⁻¹¹ J on net bath input. Shares physical parameters. | [Independent Node.js solver](lab/Independent.cjs) |
| Thermal history | Six IX controls, direct return integral, independent mass-coordinate reconstruction, threshold refinement, analytical slab and insulated limits. | [Comparison and errors](phase/README.md) |
| Measurements | Separate feed feasibility, palm markers and open traces. A conditional fit is sensitive to unobserved feed shifts and recovery. PVA development and withheld specimen, prior alginate challenge and first-hold sensitivity all retained. | [Separation](phase/Measurements.md) and [relaxation](mechanics/README.md) |
| Adaptation | 65 records per run, all five requested limits checked. Changed dose and time grid tested separately. A heat-only selection failed. | [Search and cost](accuracy/README.md) |
| Offline instruments | Desktop, narrow layout, keyboard, numerical exports, recorded playback, 10 flow cases, 502 sweep rows, 23 extracted-fat observations, 108 PVA and 32 earlier gel selections checked offline. | Extract the kit. With Playwright and Chromium locally available, use `node browser.cjs /absolute/path/to/extracted-folder` from this directory. |
| Presentation | 18 s, 3840 × 2160 progressive at 60 fps, 1080 decoded frames. 216 coincident 24 and 60 fps times gave identical views. 5 encoded images checked against source. Mean absolute code error below 1.7 on a 0–255 scale. | [Shot specification](lab/README.md) and [source](lab/movie.sh) |

The silent 60 fps run using the common research viewport took 39.58 s here, including encoding and frame count verification, with other work in progress. It uses sRGB transfer with BT.709 primaries and matrix and limited-range 4:2:0 output. Rendering speed measures neither solver throughput nor the temporal resolution of the specimen. The actual experimental interval is 600 s, the default numerical step 0.5 s and the record spacing 10 s. Graphical inspection and the command-line renderer share the same Java2D projection, scientific colours and camera evaluator.

The four base instruments can be regenerated without scientific Python. Extra analyses used NumPy, SciPy and Pillow in an isolated Python environment. See the linked study instructions before rerunning them. Numeric controls and the selected tolerances belong to these problems. Preserve unexpected changes for investigation. The material and culinary interpretation of any new experiment requires separate evidence.
