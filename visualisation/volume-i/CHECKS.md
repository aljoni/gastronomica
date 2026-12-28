# Verification record · Volume I

## Scientific record

* The public Lipids VII base is `56bdad1baac9b80546bbcec6016589777faebd6d`. No engine, Studio, release or experiment has to be changed to build the collection.
* The observer matched all **364** archived thermal rows. The controlled change in coefficient adds **182** new rows. Two builds agreed on all 48 exported numerical files. [Readback](fields/README.md) covers 311,040 cell states and 911,565 links. The maximum independent mass discrepancy was below 2.03 × 10⁻¹³ kg. Gauge pressure agreed within 8.08 × 10⁻¹² Pa. These compare implementations of the same mathematics.
* [audit.py](audit.py) requires all 48 field, 11 Lipids I and two column digests. It recomputes the quoted geometric and numerical anchors. Original thermal records and the derived shells are independently checked before artistic cuts. The largest sampled triangle-centroid error was 0.0053221 °C. A vertex-only check understates this error.
* [Tracer](tracer/README.md) covers all six published grids, including the unresolved final crossing. The ordered prediction of zero applies to the **label**. The total liquid crossing is about 36.33441 µL.
* [Contact](contact/README.md) reproduces all nine historical digests and 195 published profile samples within 7.7 × 10⁻¹⁵ µm. The initial incomplete historical checkout lacked the contraction reference. Including the pinned dependency restored the run. Three reference scales check the analytical reconstruction. The other 163 are model evaluations.
* [Two histories](histories/README.md) had a rear-edge gap in an early ray-intersection algorithm. The corrected renderer checks clipped intervals and both endpoints. The revised print and the tracer print each matched a second local build byte for byte. Both contact editions also matched after a private source restoration.

## Presentation checks

Inspected the clean renders, full-scale details, correspondence to the intended scales, and all ten plate layouts. Adjusted isotherm cut angles, position, lighting and spacing, moved the camera back to retain the edges of the evaporation plot and lattice, refined line coverage, corrected the contact key to linear spacing and distinguished NMR from the DSC heat closure. [prints.py](prints.py) validates PNG chunk CRCs, the sRGB tag, native dimensions and exact compressed image blocks before and after removing private metadata. Cycles prints and the tracer use 16 bits/channel. Contact and the paired paper relief use 8 bits/channel with controlled grain or dither. All annotated plates are lossless 8-bit RGB, 3840 × 2160. Small gallery JPEGs are previews only.

Both final movie files passed a complete FFmpeg decode. Each contains one progressive 3840 × 2160 video stream, exactly 456 frames at 24/1 fps over 19 s, no audio. Sorted presentation timestamps and durations agree within 1 µs. Every adjacent pair differs in the decoded luma check. Four title passages and the contour details were visually checked. The first intermediate lacked two colour tags. [The corrected workflow](contact/film/README.md) sets the signal characteristics in the filter graph and verifies the result. The 10-bit ProRes HQ master and 10-bit HEVC delivery use limited-range BT.709.

## Resource observations

Apple M2 Max, 32 GB unified memory. Cycles 5.3.1 Metal, 30 GPU cores. Production process times below include scene assembly and writing. Some jobs shared the machine. These are observations, not throughput guarantees.

| Clean subject | Pixels | Samples or method | Seconds |
|---|---|---|---:|
| Heat | 6144 × 3456 | 56 maximum, Cycles | 97.3 |
| Links | 3840 × 2160 | 56 maximum, Cycles | 49.7 |
| Matched sections | 3840 × 2160 | 4 × 4 CPU rays, fresh compile | 14.0 |
| Pressure | 3840 × 2160 | 48 maximum, Cycles | 66.4 |
| Tracer | 3840 × 2160 | Wire raster, second pass | 14.6 |
| Loss, reference and half | 3840 × 2160 | 48 maximum each, Cycles | 45.6 / 32.0 |
| Contact, exaggerated and 1× | 6144 × 3456 and 3840 × 2160 | CPU profiles | 18.5 / 5.2 |
| Butter | 3840 × 2160 | 48 maximum, Cycles | 36.5 |

The contact orbit took about 129 s to generate and encode, 31 s to title and 45 s to create the HEVC. The render clock never advances a solver. Allow ample unified memory for the largest Cycles job. Where memory is limited start with the contact print or one CPU plate. No 3D grid is refined by increasing the output pixel count.

## Reproduction standard

For published files require exact digests. For a new calculation first require the numerical checks independently of the renderer. Changes in floating-point evaluation or toolchains warrant investigation before accepting a new baseline. Never regenerate hashes to silence a failure.

For identical local software, demand the same pixels on the deterministic CPU prints. For other platforms use the study-specific thresholds. For a Cycles comparison, check equal dimensions, compare sRGB downsampled to 960 × 540 and flag mean absolute channel error above 2/255, the 99th percentile above 10/255, or any displaced boundary for manual investigation. These are review thresholds, not scientific uncertainty or evidence that another GPU passes. Inspect native edge crops near highlights, line crossings and clipped corners. Check annotations against [methods](METHODS.md). For the film use [the verifier](contact/film/verify.py) and compare camera poses and titles at the same frame numbers. Codec output need not be bit-identical.

All pictures describe model calculations. No independent physical validation, food safety or predictive cooking performance follows.
