# How to read the experiment

> **Correction · 30 December 2026** — The original comparison counted the initial liquid as newly melted. The guide also clarifies the fixed yield threshold. [Original wording](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/Guide.md) · [GS-2026-001](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-001)

Imagine an oil-filled porous plug behind a piston. The plug is one deliberately simplified way to isolate three questions about a fat. What resists compression? What fits inside? What can get out? In a real material the crystals themselves might provide much of the framework. In this test a persistent frame lets us study transport without pretending to know when those crystals stop forming a connected network.

## A five-minute investigation

Open the companion **Inspect.html** in a browser. Everything is recorded locally. Use the two selectors, time buttons and layer control. No network or calculation is needed. The section shows current layer thickness, with the filter at layer 0. Colour shows the selected field, width is schematic. A bar in the inventory is a fraction of total lipid mass. Its position gives no information about where that lipid resides.

1. Compare Reference and Closed at 180 s. Reference has released about 97 mg. Closed contains **1.100250 g** of liquid and has released **0 g**. Its carrier was already liquid at the start (**0.432000 g**). The net amount newly melted is **0.668250 g**. Select pressure. Closed starts uniformly saturated and cannot compress, so the liquid supports the applied load.
2. Compare Reference at 180 and 181 s. The bath cools and the gauge load drops by 3 kPa. The already compressed frame can support more than the new load. Negative gauge pressure means below atmospheric pressure. The check valve forbids intake. An open two-way reservoir, gas entry or cavitation could give a different result.
3. Seek to 540 s. All remaining A and B are crystalline again. The carrier is liquid. The column has not recovered its initial height. With no replacement liquid or space for gas, and no phase-volume change, how could it? Compare with Elastic. Even the elastic frame can remain compacted behind a closed valve. A short specimen alone cannot prove permanent material damage.
4. Compare Elastic with Fixed yield. The two discharge histories coincide. In Fixed yield the frame stress stayed below the 5.5 kPa threshold for permanent compression, so the frame responded elastically. The threshold itself differs between the cases. A stronger or longer test might separate them, but it must respect the physical and numerical limits.
5. Switch to Piston and Same rate cold. Choose load on the trajectory. Both deliver the same volume per second by design. Near 500 s, forcing the cold bed to keep moving requires an enormous load as the available paths close. The shared plot stops at the last common layer observation. Rejection details appear separately.

## First ledger, space

A cubic millimetre is one microlitre. Area times height gives 400 × 6 = 2400 mm³, or 2.4 mL. The frame occupies 35%, or 0.84 mL. Lipid occupies 1.56 mL. A density of 900 kg/m³ means 0.9 g per mL, giving 1.404 g of lipid. The whole bed weighs 2.244 g.

For Closed, check the [recorded masses](reference/samples.csv) at 0 and 180 s. The increase in liquid equals the decrease in crystals, 0.972000 − 0.303750 = 0.668250 g. In the reader, liquid A and B contribute 432.00 and 236.25 mg. Counting the carrier again as newly melted would overstate the mass that absorbed latent heat. Switch to No path. It has the same liquid inventory and an open outlet, yet zero hydraulic mobility prevents flow. A phase inventory alone cannot tell us what can escape.

For Reference at 180 s the collector owns 0.096791 g. Divide by 0.9 g/mL, convert to mm³ and divide by 400 mm². This gives a height loss of 0.26886 mm. The answer matches the sum of the calculated layer shortenings. These two bookkeeping routes must agree because density and section are constant and there are no empty pores. They give one independent observation. At this time liquid inside is 1.011647 g. Of the 0.972 g initially convertible, 0.295562 g remains crystalline. The 0.676438 g difference includes material already outside. Adding all three numbers without checking ownership would double count it.

Now change only the density of A after melting. If 0.432 g occupies 0.53333 mL instead of 0.48 mL, a sealed, movable top must rise by 0.13333 mm. Forcing the old height creates an impossible saturated state. Gas, a wider area, compression or an outlet would each require a separate physical description. The [worked volume tests](bounds/Limits.md) also show how half a specimen can be overfilled while the other half is equally underfilled.

## Second ledger, force

Pressure is force per area. A 4 kPa gauge load on this piston is 1.6 N above ambient. In a one-dimensional balance, frame stress plus liquid pressure must equal the imposed stress. For example, an elastic frame compressed 4% at a modulus of 50 kPa supports 2 kPa. At the same compression, if the frame has acquired 1% permanent set, it supports only 1.5 kPa. At 4 kPa total the liquid then carries 2.5 kPa. Pressure differences and the resistance between neighbouring layers set the liquid flow. Permeability measures how easily a network passes liquid. Viscosity measures the liquid’s resistance to shear. A flow test alone often sees only their ratio.

The [two stroke histories](reference/timing.csv) use a single layer. One moves at 1 µm/s for 300 s then holds with a sealed outlet. The other holds first. Both have an extra common sealed second at 2 kPa before opening. With the extra hold, the frame stress above its 1 kPa yield threshold decays by exp(−300/200) ≈ 0.22313. Thus at 601 s the late case has 984.1 Pa excess and the early case only 219.6 Pa. Their liquid pressures differ by 764.5 Pa. A restart storing only the measured height, mass and rounded temperature would lose that information. The numerical state stores the frame’s stress-free strain. A real difference might also arise from network damage, permeability or apparatus compliance. The experiment suggests what to measure.

## Third ledger, heat

A joule warms a body or changes its internal state, and a stream of warm liquid carries energy away. With the chosen latent heat, turning 0.100 g of A from crystal to liquid requires 7.5 J even if a thermometer is stationary. In the reference run after 720 s, net bath heat is 129.240402 J and piston work about 0.000680 J. The bed holds 117.535771 J of thermal energy relative to the initial reference, the frame stores 0.000189 J elastically and the collector has received 11.705122 J. The small rounding difference disappears at full precision. The heat from mechanical dissipation is already included. Adding it again would make the budget wrong.

## What counts as an explanation?

In software terms, the saved state is sufficient for the specified next update. A screenshot is a projection of it. A many-to-one projection is safe for display but cannot generally serve as a restart. In the four-band test, equal total mass and equal enthalpy at three temperatures give only two independent constraints on four unknown masses. A probe between two transitions can add information. A measurement at an endpoint may only repeat what the scale already told us.

A closed sample that changes volume after apparatus and temperature corrections would challenge the constant-volume assumption. A cold specimen whose pressure never relaxes at fixed compression would challenge our set law in that range. Measurable flow with no modelled drive calls for another mechanism such as capillary suction, gravity or an unaccounted pressure difference. A failed test is useful when it distinguishes these possibilities.
