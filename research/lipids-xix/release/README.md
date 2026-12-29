# Where did the height go?

**Lipids XIX · audit of the original Direct experiment**

[Inputs](../lab/Direct.hob) · [Later shutoff](Continue.hob) · [Inventories](Balance.csv) · [Transfer differences](Difference.csv) · [Sensitivity](Sensitivity.csv) · [Step checks](Trace.txt)

A fall in height measures a change in shape. To infer loss of mass one also needs the footprint, height profile and density. Here the specimen became **41.29% shorter at its highest point, 53.32% larger in contact area, 10.52% smaller in volume and 4.20% lighter**. The sealed control actually finished slightly shorter than the open specimen.

* **Mathematical consistency:** Yes for the specified controls. The saved state, reconstructed mesh, independent mass ledger and drawn columns agree after accounting for a documented visibility cutoff.
* **Physical plausibility within the assumptions:** Conditional. The effective compressible matrix can change volume at constant mass. A fifth of the initial mass participates in phase change. Access is restricted to marginal material and positive driving head. The result is admissible under those hypotheses. The size and compressibility of the available space and the drainage law are unmeasured assumptions.
* **Independent support for this magnitude and time:** No. No matched observation was identified. The direction of the small difference between heating schedules even depends on numerical resolution.

The published controls at commit `ea842741e88dec23ea128a751b0043ffddd45a47` are preserved. This addendum contains measuring instruments, analysis, documentation and additional controls. There is no parameter fit, new food model or visual adjustment.

## Geometry, mass and phases

The original 20 mm cube at 15 °C is on 49 °C metal with 22 °C ambient. The pan absorbs 32 W for 180 s and then zero for 180 s. The specimen has four elements per side, a square lateral dilation mode and axially moving nodes. The 60 mm receiving patch has 30 cells per side. The metal has 64 annuli. Exchanges occur every 0.25 s. The following are observations of [the original calculation](../Direct.md).

| Quantity | Start | 180 s | 360 s |
|---|---:|---:|---:|
| Width, mm | 20.000 | 20.444 | 24.765 |
| Contact area, mm² | 400.00 | 417.97 | 613.29 |
| Peak height, mm | 20.000 | 17.212 | 11.743 |
| Mean height over footprint, mm | 20.000 | 17.210 | 11.673 |
| Integrated envelope, mL | 8.000000 | 7.193240 | 7.158789 |
| Specimen mass, g | 7.200000 | 7.110076 | 6.897345 |
| Bulk density, kg/m³ | 900.00 | 988.44 | 963.48 |
| Matrix mass, g | 5.760000 | 5.760000 | 5.760000 |
| Active material still unconverted, g | 1.440000 | 0.389591 | 0 |
| Active liquid still inside, g | 0 | 0.960485 | 1.137345 |
| Of which in central columns, g | 0 | 0.262526 | 0.360000 |
| Of which in outer columns, g | 0 | 0.697959 | 0.777345 |
| External film mass, g | 0 | 0.089924 | 0.302655 |
| External film volume, mL | 0 | 0.099916 | 0.336283 |
| Drawn film volume, mL | 0 | 0.099521 | 0.335852 |

The body integration sums each current projected cell area times the mean of the four vertical edge lengths. This is exact for these elements with affine horizontal coordinates and bilinear faces. Peak height times footprint would give 7.202 mL at the end. Keeping the **initial** footprint and multiplying by the final peak would instead give 4.697 mL. Neither integrates the actual mesh. The smallest recorded body volume was 6.832515 mL at 221 s. It then increased despite further discharge. The density peaked at 1033.36 kg/m³ at 219 s. Final element densities span about 767–1182 kg/m³. These are mass divided by envelope volume, distinct from the fixed 900 kg/m³ for discharged liquid.

At 900 kg/m³ the 0.302655 g removed occupies 0.336283 mL. The mass of body plus film stays at 7.2 g. Their **envelope volumes** need not sum to 8 mL. The [capacity check](https://github.com/aljoni/gastronomica/blob/ea842741e88dec23ea128a751b0043ffddd45a47/engine/core/src/main/java/org/gastronomica/IslandBody.java#L390-L392) requires each volume ratio J ≥ 900 × 0.8 / 2400 + 0.2(1 − w), where w is the withdrawn fraction of that cell's initial active mass. Under this lower bound the matrix requires at least 2.4 mL overall, and remaining active material takes 1.263717 mL at the end. The difference between the actual envelope and this bound falls from 4.000000 to 3.495072 mL.

**0.841211 mL envelope reduction = 0.336283 mL exported + 0.504928 mL reduction in spare capacity.** This is an accounting identity. The solver does not determine gas content, pore pressure or gas outflow. Treating this spare capacity as measured porosity would be unjustified. Imposing a dense incompressible body at 900 kg/m³ would require 7.663717 mL at the same final mass. That assumption is incompatible with this geometry. Closed reaches a peak height of 11.431 mm, 623.33 mm² of contact and 7.125024 mL at **7.2 g with no release**. Height cannot serve as a substitute for weighing.

Each cell initially has 22.5 mg of phase-active material. Its remaining liquid is this mass times (transition coordinate f − w). The displayed mean f is a coordinate of the original spectrum. At f = 1 throughout, all retained active material has converted. It represents **16.49% of current body mass**. The 0.302655 g outside represents 21.02% of the original 1.44 g active pool. The inactive matrix remains. The model provides no separate bound-liquid species inside the body. The 16 central cells have no outlet here. The other 48 cells are geometrically eligible, with corner cells counted once in the inventory. Their liquid still requires a positive head and an accepting receiver. The model has no resolved interior connectivity, permeation to replenish the margins or calibrated permeability. All external liquid is mobile at 360 s. No immobilised film mass was seen at any whole second of Direct. This is distinct from internal retention.

## Does the image conserve what it shows?

The presentation geometry was checked before lighting, camera projection, clipping and occlusion in the unsectioned Culinary view. [Balance.java](Balance.java) captures the actual triangles delivered by the room interface. It integrates projected triangle area times average height. This also detects a bias from triangulating a nonplanar quadrilateral. The total discrepancy against the volume integral was below 1.3 × 10⁻¹⁴ mL in these symmetric histories. This cancellation need not hold for an asymmetric mesh. [Independent.py](Independent.py) reads the binary journals directly without requiring Core or saved tables. It reconstructs the nodal geometry, removal, constituent labels, cell coverage and display rule.

For each film cell use depth times its available area after subtracting the current square of contact. The film mesh excludes columns below 10 µm. First delivery occurs at 11 s, first drawn film at the 44 s observation. The greatest omitted amount in Direct is 1.520 µL at 43 s. The end omission is 0.431 µL, about 0.128% of the film. The remaining mesh agrees with the independent cutoff integral to within 1.2 × 10⁻¹⁵ mL. Even the final omission exceeds the treatment contrast. An image cannot resolve that difference. Clicking or viewing a section is not a volume measurement.

## Why did double the input barely change the deposit?

**Continue** keeps the same 32 W for the second half. It doubles the energy absorbed by the pan to 11,520 J. It does not double the heat supplied to the specimen. Of the extra 5760 J, approximately 4683.22 J is extra stored energy relative to Direct, 1025.18 J is extra environmental loss and only 51.59 J more crosses to the body and film (299.66 versus 248.07 J). Both pans finish below their initial total metal energy on the solver datum. The final body means are 41.09 and 34.23 °C. The two histories first attain full conversion at 277.25 and 303.75 s respectively. Later sensible heating has no direct rate multiplier.

At this resolution, for every eligible side of a donor, use its overlap fraction b with each neighbouring receiver. The candidate debit is

    u = active mass per cell × (f − previous w)
    p = b × [1 − exp(−k ρ g max(z − h, 0) Δt)]
    proposed mass = u p

Here z is current donor-centre height, h the height in the corresponding receiving cell after wall movement, ρ = 900 kg/m³, g = 9.81 m/s² and k = 2.5 × 10⁻⁵ Pa⁻¹ s⁻¹ is synthetic. The level floor uses the OPEN gate. Receiver demand is shared proportionally when it exceeds the available mass capacity to the lowest positive donor head. No maximum final dose is prescribed. The top layer contributes 122.759 µL to Direct versus 30.378 µL from the bottom despite later heating. Its greater head matters.

To separate effects, reconstruct all side overlaps independently in physical lengths. Replay the existing wall displacement on a copy. The post-transfer f and position are unchanged by withdrawal during that split. Combine them with the previous w. Sum candidate fractions p per donor. Compute p₀ with a dry receiver at the same geometry. Use the exact identity Δ(up) = mean(p) Δu + mean(u) Δp between the two trials at each step. Split Δu into conversion and prior extraction, and Δp into the dry head and the residual receiver correction. Add the difference in cap adjustments. This is a symmetric accounting of two observed paths. The components are interdependent. Removing a term would change later states.

| Accumulated contribution at 360 s, Continue minus Direct | µL |
|---|---:|
| Earlier conversion | +6.192787 |
| Different prior depletion | −0.375141 |
| Changing height above a dry floor | −6.062871 |
| Actual film head and receiving geometry relative to dry | +0.320510 |
| Joint capacity limits | −0.239278 |
| **Net** | **−0.163993** |

An uncapped reconstruction failed during second 283. In Continue, demand exceeds capacity in 136 receiving cell-steps at 283.00–283.75 s, with a summed local adjustment of −0.488470 µL. In Direct this happens in 68 at 304.25–304.50 s, totalling −0.249191 µL. A shrinking receiving sliver can matter even when the plate is mostly empty. The largest donor discrepancy after including the actual limiter is below 2.1 × 10⁻²¹ kg per step. At 264 s Continue leads by 1.420 µL. It trails by 0.215 µL at 300 s. Both histories release over 1.06 µL in the last second. Neither is at a fixed discharge ceiling.

## What survives refinement?

At 4 exchanges/s, fixed 4³ body and unchanged access, the final differences in µL at 24, 30, 36, 42, 48 and 60 film cells per side are **−1.343, −0.164, +0.227, +0.009, −0.319 and +0.031**. The 30² result at 4, 8 and 16 exchanges/s is −0.164, −0.190 and −0.283 µL. Earlier [body refinement](../History.csv) also showed variability. Neither the sign nor a strict sub-microlitre bound is established. The small relative contrast is robust in this set. The final local peak depths vary substantially. These tests are sensitivities, not statistical error bars.

With access multipliers 0, 0.25, 1, 2 and 4 the respective Direct volumes are 0, 0.10487, 0.33628, 0.53714 and 0.76382 mL. At the highest setting film reaches the numerical edge. That experiment tests the imposed boundary too. The early and late schedules use the same multiplier in each pair. None is a fit. First address moving-cell capacity and independently refine the receiving contact line. For a real comparison measure height maps, mass, release rate, density, temperature, solid fraction and retention on the same lot under an independently measured heat input. Weigh both the specimen and the floor, include picking and collection losses, and distinguish oil, water and vapour.

## External evidence

* [Czapalay et al., 2025](https://doi.org/10.1016/j.crfs.2025.101002), section 2.4, Fig. 1B and discussion, report approximately 10% and 20% oil loss in beef and pork adipose tissue at 60 °C. The denominator is the initial oil. The filter-paper method says 30 min but the caption says one hour. The dashed means do not give a matched uncertainty for this comparison. Those exposures are five or ten times our 6 min. The 21% synthetic active loss is of comparable order, with incompatible network, heat path, receiver and composition. We cannot infer a rate from this coincidence.
* [Cocoa butter and HPMC oleogels, 2021](https://www.mdpi.com/2304-8158/10/4/793), section 2.7 and Table 5. Approximately 10 g disks conditioned on filter paper at 4 °C for 24 h. At room temperature after 2 and 24 h, 20:80 cocoa butter to oleogel gave oil losses of 1.0 ± 0.19% and 5.4 ± 0.35% of fat by complement of the reported binding capacity. Cocoa butter alone showed zero reported loss. Two batches with triplicate measurements. These times are 20 and 240 times the simulation interval. Thermal conditions differ.
* [De Man and Wood, 1958](https://www.sciencedirect.com/science/article/pii/S0022030258909299) report butter oiling off depends on production process, sample height, temperature and collection paper. Their comparisons at 25 and 28 °C do not calibrate a heated-pan transfer.

These are literature comparisons only. No external samples, figures or raw datasets are redistributed. Heating and filter collection cannot establish an independently predictive law for commercial butter on metal. The earlier 82.525 ms butter boundary stands.

## Reproduce without Studio

Use a clean public checkout with JDK 21 and Python 3.9 or newer. In this directory run `sh reproduce.sh /new/output/path all` with a fresh writable destination. Omit `all` for the original pair, sealed control, restart branch, native triangle interface and independent binary audit without the wider parameter sweep. This directory may also be copied beside lab and source in the original extracted XIX kit. Its original ZIP is unchanged. Outputs include journal files, the two CSVs, traces and direct binary-reader JSON. Exact CSV comparison targets the recorded JDK and platform. On another runtime inspect any mismatch before interpreting results. The two release implementations share Core evolution and the wall step. The standalone reader provides a separate arithmetic check. Synthetic data and numerical verification only. Analysis and code prepared with AI assistance.
