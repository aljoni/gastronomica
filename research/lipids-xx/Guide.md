# Director’s guide · Can we tell what melted from a silhouette?

> **Correction · 30 December 2026** — The reader now labels enthalpy carried by the liquid separately from bath heat. [Original wording](https://github.com/aljoni/gastronomica/blob/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx/Guide.md) · [GS-2026-002](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-002)

Open the local copy of [Inspect.html](Inspect.html), or generate it with the [reproduction commands](Reproduce.md). The exercises use the same numbers as the [report](README.md). They do not require any application installation.

## 1. A shape is a constraint on the accounting

Think of a computational element as an owner of quantities. In XIX the owner has an address in the original cube even if its corners subsequently move. Its mass can change only through a transfer. Its current volume comes from those moving corners. Neither number determines the other until we specify what the material can do.

Height is an especially treacherous observation. Imagine spreading exactly 8 mL into a footprint of 613.288 mm². Each mL is 1,000 mm³. Even without losing anything, the average depth would become 8,000 / 613.288 = **13.04 mm**, down from 20. Now take away the computed external amount, 0.336283 mL, and keep the same density. The depth becomes **12.496 mm**. The recorded mean was **11.673 mm**, and its peak was 11.743 mm. These are comparisons at one chosen footprint. Changing the mechanical law could change that footprint as well.

A single global density obtained by dividing mass by volume will always make that global equation balance. It has no power to tell us whether the parts fit. One cell at 141 seconds illustrates the difference.

| Quantity | Working |
|---|---|
| Original volume | 5 × 5 × 5 mm³ = 0.125 mL |
| Original mass at 0.9 g/mL | 0.1125 g |
| Permanent matrix share in this cell | 0.8 × 0.1125 = 0.0900 g |
| Space the matrix alone requires if dense at 0.9 g/mL | 0.1000 mL |
| Reconstructed cell volume | 0.644571 × 0.125 = 0.08057 mL |

Even removing every drop from that cell leaves a space problem. This is why a stronger outlet cannot repair that particular interpretation of the recorded geometry. Under the historical rules the synthetic matrix can change bulk density. Its actual compliance and any gas inventory still need to be measured. See the [vertex audit](audit/README.md).

## 2. Count the right liquid

For a layer with original mass m, let a be the fraction that can transform. Of that original convertible population, w has left, and f counts the portion either currently liquid or already withdrawn in the ordered test. Think of three non-overlapping intervals on an array of thresholds sorted from low to high.

| Interval | Ownership | Mass |
|---|---|---|
| 0 to w | collector | ma w |
| w to f | layer, liquid | ma(f − w) |
| f to 1 | layer, crystals | ma(1 − f) |

The matrix m(1 − a) stays in the layer. The first interval only grows. During cooling f can fall as far as w. That stops the computation creating replacement crystals from absent liquid. The array is conceptual. The new column needs only two numbers per layer to recover these intervals, enthalpy and w. That compression is legitimate **only with the assumed order of removal**.

Try **180 s** in the inspector. In the 32-layer Metered • reference arm (case standard) the base is above 30 °C. All its original convertible population has transitioned or left. About 26.51 mg remains liquid and 18.49 mg has left, adding to 45 mg. Each bar describes those original 45 mg. The layer also contains 180 mg of inert matrix. Move to **540 s**. The bar still has an exported segment even though it has no internal liquid. At **720 s** it can convert only what it still owns. Try layer 32. Liquid history differs with distance from the heat source.

## 3. Why energy is the useful state variable

Temperature tells us which way heat will flow. It is a poor account of how much energy a material carries as it changes phase. We use enthalpy H, in joules, for a system held at constant external pressure. It includes the displacement work associated with volume in this ideal setting. A change of one degree Celsius is a change of one kelvin.

At 25 °C and before withdrawal, an initially 7.2 g sample has 1.44 g convertible mass. Half is liquid by assumption. Relative to an all-solid sample at 15 °C the sensible part is 7.2 × 1 × 10 = 72 J. The conversion part is 0.72 × 75 = 54 J. Total 126 J. Withdraw 0.36 g at 25 °C. The parcel carries 0.36 × (10 + 75) = **30.6 J** of enthalpy out of the sample. This transfer occurs because matter leaves. Heat crosses the bath boundary because of a temperature difference. Inside there are now 6.84 g at the same temperature, 0.36 g of them liquid. That gives 68.4 + 27 = **95.4 J**. Adding the parcel back into the ledger gives 126 J. Subtracting another latent term would double charge the export.

The calculation heats each layer by the energy its neighbours lose to it. A conductive resistance in K/W gives a heat rate when a temperature difference is divided by it. Multiplying that rate by the timestep gives joules. A thinner layer changes its resistance. Each step solves the energy equation for temperature, checks the phase bounds and meters the draw. A step large enough to overshoot the local sensible capacity is refused. The [mathematical account](Model.md) gives the exact rule and limitations.

## 4. How to make two indistinguishable histories disagree

![Three ways of removing the same mass](figures/Selection.svg)

At 25 °C the model’s molten portion spans thresholds from 20 to 25 °C. Remove half by taking the lowest thresholds first, half of each group, or the highest currently molten thresholds first. All three leave the 95.4 J just calculated. At 22.5 °C only the lower half of the original molten groups can still be liquid. How much of that group remains?

The possibilities are 0, 0.18 and 0.36 g. All three reject 6.84 × 2.5 = 17.1 J of sensible heat. Add 27, 13.5 or 0 J released by freezing. At 20 °C all are solid and even the cumulative heat measurements agree again. A carefully chosen intermediate measurement can reveal information destroyed by waiting for an endpoint. Real fat may supercool, and latent heat can vary by component. Observe phase and composition at the same time before interpreting a difference as selection.

## 5. What would change our minds?

* A measured local density or tracked marker spacing might rule out our immobile matrix, or show gas pockets moving and venting. Both would change the volume calculation.
* Equal measured solid content with different forces would call for structural history in the mechanical model. Equal force with different efflux would call for hydraulic or interfacial measurements.
* If cooling rate changes the apparent selection signature, investigate kinetic lag before assigning composition. If no separation exceeds instrument and batch scatter, report non-identifiability.
* If measured loss includes water or solids, the single-species collector has the wrong ownership rules.

The first question to ask of a convincing calculation is which measurement could show it to be wrong.
