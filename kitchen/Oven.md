# When the oven door opens

In the reference calculation, a 20 s opening reduced the air temperature by **94.83 K** relative to the closed control at closure. The centre of the batter differed by **0.080 K** then and reached its largest deficit of **0.593 K** another 42 s later. The centre continued warming in both runs. This experiment tests a thermal disturbance. Whether an actual Yorkshire pudding rises or collapses remains open.

## Why separate the temperatures?

[Lucchi et al.](https://cris.unibo.it/handle/11585/692526) instrumented a household oven at the controller, centre, walls and heaters across natural and forced convection trials in the 160–240 °C range. A [low-order thermal network](https://www.sciencedirect.com/science/article/abs/pii/S1359431118311190) motivates distinct storage nodes. [Carson et al.](https://www.sciencedirect.com/science/article/abs/pii/S0260877405000130) found most **apparent** coefficients in domestic fan and commercial batch ovens between 15 and 40 W/(m² K), including radiation effects. Applying this range to convection alone would risk counting radiation twice. The design values below are experimental assumptions. No tested appliance has been calibrated to them.

## Protocol and balances

[KitchenOven](../engine/core/src/main/java/org/gastronomica/KitchenOven.java) owns the shared clock, thermal reservoirs, tins, slabs and transfers. [OvenPair](../engine/cli/src/main/java/org/gastronomica/cli/OvenPair.java) supplies the ingredients, timing and output. The reference uses 4 ticks/s and 16 cells.

* Preheat a tin in the oven for 1800 s at a 210 °C target. Room air is 20 °C with water partial pressure 1200 Pa. Open for 10 s, close and admit the slab. Air falls from 212.30 to 117.52 °C during loading while the tin goes from 216.45 to 213.46 °C.
* Separately combine 10 g flour, 14 g egg and 16 g milk, all at 20 °C. Stir insulated for 60 s at intensity 0.8 and rest 540 s. The [ingredient fractions](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv) give 25.874 g water before preparation. At admission the mass remains 40 g, water is 25.873373 g and the hydration index is 0.73147. [Hydrolysis](../engine/docs/chemistry.md#hydrolysis-and-alcoholic-fermentation) transfers about 0.627 mg of water into the sugar inventory with nine times its mass of starch. This can occur without yeast. The slab starts with zero CO₂ and a 64 mm diameter footprint.
* Run to bake time 1200 s. Verify identical checkpoint bytes immediately before 480 s. Apply a second opening only in the test arm over [480, 500) s. Record one-second histories and ten-second fields. `centreC` interpolates to half the current depth, `topC` reads the outer cell and `meanC` weights cells by heat capacity.

Each solid reservoir advances by ΔT = ΣQ/C. Wall, rack and tin capacities are 10500, 480 and 21 J/K. A 2400 W heater feeds the wall. Air at or below 206 °C switches it on, air at or above 214 °C switches it off, sampled each second. For each pair Q = G ΔT Δt. Conductances in W/K are 12 wall–air, 5 wall–rack, 2 rack–air, 3 wall–room and 0.14 rack–tin. Opening also radiates to the room through an effective 0.05 m² aperture.

The tin exchanges through 0.008 m² with air and walls. Contact into the lower food face uses 100 W/(m² K). Tin and food top see convection at 12 W/(m² K) and radiation εσ(Twall⁴ − Tsurface⁴) in kelvin with emissivities 0.85 and 0.90. The [slab solver](../engine/core/src/main/java/org/gastronomica/PorousSolver.java) uses half-cell conduction resistance and a linearised radiative conductance. Core partitions accepted heat at each food substep, returning equal and opposite transfers to the reservoirs.

For fixed effective dry mass D = 0.052 kg and vapour mass V in kg, the ideal-mixture [ASHRAE humidity ratio](https://handbook.ashrae.org/handbooks/F25/IP/f25_Ch01/f25_Ch01_ip.aspx) gives p = 101325 V/(0.621945 D + V) Pa. Air energy in joules is 1006 D T + V [2674400 + 1735(T − 100)] with T in °C, using Core's vapour enthalpy. Each half-step replaces fraction 1 − exp(−λ Δt/2) of the excess vapour and air energy relative to room conditions. λ is 0.015/s closed or 0.30/s open. Top film flux outward is 0.012 (a_w p_sat − p)/(461.5 Tair,K) kg/(m² s) with local water activity a_w. Core separately vents excess steam. Signed vapour enthalpy follows the donor temperature. The air model omits spatial flow, wall condensation and pressure dynamics. Unsupported cavity supersaturation below 100 °C rejects the step.

## Findings and sensitivity

All differences are opened minus closed. These are comparisons between simulations.

| Quantity | Closure, 500 s | End, 1200 s |
|---|---:|---:|
| Air, K | −94.830 | +4.573 |
| Wall, K | +1.930 | +5.600 |
| Rack, K | −6.394 | +0.618 |
| Tin, K | −6.493 | +0.512 |
| Water partial pressure, Pa | −2329.6 | −11.5 |
| Top cell, K | −5.422 | +1.397 |
| Centre, K | −0.080 | −0.067 |
| Mean, K | −0.765 | +0.029 |
| Mass, g | −0.00519 | +0.03098 |
| Electrical input, kJ | +45.6 | +93.6 |

The air gap first returns within 1 K after 13 s, then diverges as the controllers cycle out of phase. The opened arm has a warmer wall by closure. Total mass differences reverse sign. At 1200 s the closed and opened arms retain 28.6525 and 28.6835 g. The small terminal difference is sensitive to geometry and control timing.

All 21 pairs in [sweep.py](sweep.py) passed trace, field and balance checks. Peak independent residuals were 1.88 × 10⁻⁸ J and 4.26 × 10⁻¹⁵ kg. [audit.py](audit.py) reconstructs storage changes from insertion, plus net shell, vent and gas exports, minus electrical and signed conversion inputs. It checks mass analogously, controller metering, humidity, timestamps and common history. [Unit tests](../engine/core/src/test/java/org/gastronomica/KitchenOvenTest.java) separately exercise passive relaxation, ventilation, radiation, concurrent loads, transfers, restart and rollback.

| Perturbation, all other inputs held | Observed change |
|---|---|
| 1 to 16 Hz | Peak centre difference −0.615 to −0.587 K. Air gap at closure −90.52 to −95.89 K. |
| 8 to 128 cells | Peak centre difference −0.621 to −0.562 K. Closed final centre spans 93.48–93.92 °C, non-monotonically. |
| Open exchange 0.10 to 0.60/s | Peak centre difference −0.238 to −0.835 K. Both loading and later openings use the changed rate. |
| Preheat 1800 to 1960 s in 20 s increments | Peak centre difference spans −0.671 to −0.591 K. Extra electricity ranges from 57.6 to 100.8 kJ. Heater phase changes. |

### Volume discrepancy

[Occupancy.java](Occupancy.java) reconstructs condensed volume before clipping porosity. It sums mass divided by density for water, protein, fat and remaining non-CO₂ solids using 997, 1330, 925 and 1550 kg/m³. The catalogue geometry starts at 36.0228 mL against a constituent estimate of 36.3648 mL, an excess of 0.949%. At 16 cells in the closed run, 9888 of 19216 cell-time readings exceed capacity by more than a relative 10⁻¹⁰. Peak excess is 1.349% and increases to 1.525% at 64 cells. [Clamping porosity](../engine/core/src/main/java/org/gastronomica/MoistureLaw.java) to zero hides the excess and suppresses gas diffusion there.

Starting at the constituent volume still gives a 0.00333% peak excess at 16 cells. A nominal 40 mL avoids overfill in these trials but raises closed terminal mass from 28.652 to 29.248 g. Neither alternative constitutes a measured fill. Preserve all three. The [volume rule](../engine/core/src/main/java/org/gastronomica/Aeration.java) follows changes in liquid water and undissolved CO₂ with progressive setting. It lacks retained steam, entrained-air expansion, rupture and rim mechanics. A 1D depth change cannot establish collapse. See the [pudding evidence and next controls](pudding-evidence.md) for independent measurements needed before making that claim.

## Replay

From this research checkout with JDK 21, Python 3 and an unused output directory, run the following POSIX commands. The published 0.10.0 CLI predates this protocol.

```sh
(cd engine && ./gradlew :cli:installDist :core:test --tests org.gastronomica.KitchenOvenTest)
dist=engine/cli/build/install/gastronomica
out=../oven-review
mkdir "$out"
sh "$dist/bin/gastronomica" --kitchen pair "$out/full" 4 16 0.30 1800
python3 -B kitchen/audit.py "$out/full"
python3 -B kitchen/sweep.py "$dist/lib" "$out/sweep"
javac --release 21 -cp "$dist/lib/*" -d "$out" kitchen/Occupancy.java
java -cp "$out:$dist/lib/*" Occupancy "$out/full" \
  "$out/sweep/hz4-n32-r0.3-w1800" "$out/sweep/hz4-n64-r0.3-w1800" > "$out/occupancy.csv"
cmp "$out/full/closed.gko" "$out/sweep/hz4-n16-r0.3-w1800/closed.gko"
cmp "$out/full/opened.gko" "$out/sweep/hz4-n16-r0.3-w1800/opened.gko"
```

`protocol.txt` records the inputs. A GKO checkpoint retains current inventories and controller state. The caller must replay future events. Numerical verification leaves uncertainty about real appliances, batter structure and the size of the door effect. This software cannot assess food safety or suitability for consumption.
