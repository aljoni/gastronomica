# What height and heat can tell us

Two synthetic counterexamples separate the information in a measurement from the assumptions used to interpret it. Neither calculation advances the coupled bed, changes its parameters or fits a physical material. All checks use exact fractions. Run `python3 -IB limits.py > reference.txt` in this directory to reproduce the [results](reference.txt) from [the calculation](limits.py).

## Can a sealed column appear to drain?

Yes. Consider a uniform column of section 400 mm² and initial height 6 mm. Its 2.4 mL consists of 0.84 mL of frame, 0.48 mL of carrier, 0.48 mL of A and 0.60 mL of B. At 900 kg/m³ the initial solid A weighs 0.432 g. Seal the column against mass transfer. Melt only A and hold all other intrinsic volumes fixed. In these tests the boundary may move even when sealed.

Let S denote section, h height, G gas volume, D the intrinsic volume change of the material due to conversion, and Vout the volume leaving. For an additive mixture with no inlet, in consistent units,

    S₁ h₁ − S₀ h₀ = D + (G₁ − G₀) − Vout.

Here Vout is exactly zero. With mass in grams and density in kg/m³, D in mL equals 1000 × 0.432 × (1/ρliquid − 1/900). For a gas-free sample at fixed section, the required height change in mm equals 1000 D / 400.

| Density of melted A (kg/m³) | D (mL) | Required height at 400 mm² (mm) | Required area at 6 mm (mm²) | Apparent mass out if interpreted as 900 kg/m³ drainage (g) |
|---|---|---|---|---|
| 900 | 0 | 6.000 | 400.00 | 0 |
| 810 | +0.05333 | 6.133 | 408.89 | −0.04800 |
| 990 | −0.04364 | 5.891 | 392.73 | +0.03927 |

The apparent loss in the last row is entirely contraction. The negative value in the middle row would require an inlet under a drainage-only interpretation. If both area and height are fixed, both unequal-density cases fail saturation. Expansion exceeds capacity and contraction leaves unfilled space. With the specified incompressible constituents, assigning a pressure cannot repair either mismatch. Even in the matching case geometry alone gives no pressure. Allowing the section to change gives a second possible geometry, without predicting how the walls would respond.

### Give the gas its own space

For a separate rigid control, replace 0.120 mL of carrier by the same volume of ideal gas. The remaining carrier occupies 0.360 mL. A keeps its original mass. Hold gas temperature and gas amount fixed across the two states, for example with both states at the nominal transition temperature and the phase change imposed. Take the initial gas pressure P₀ as 101325 Pa absolute. No dissolution or venting is allowed. This tests capacity alone and does not solve the heat supply, interface stress or pressure dependence of melting.

    G₁ = G₀ − D > 0
    P₁ = P₀ G₀ / G₁

With 810 kg/m³, the gas shrinks to 0.06667 mL and requires **+81.06 kPa gauge**. With 990 kg/m³, it expands to 0.16364 mL at −27.02 kPa gauge, still positive in absolute terms. A 2% initial gas volume cannot accommodate the expansion. At exactly G₀ = D, no finite pressure suffices.

Even allowing a 4 kPa gas pressure rise, the 5% gas volume accommodates only 0.00456 mL. The largest allowed reduction is G₀ × 4000 / (P₀ + 4000). Inverting this relation for the expansion requires 1.40433 mL of initial gas, more than the entire original carrier. This hypothetical gas pressure limit is independent of any applied piston load.

### A total can hide two incompatible layers

Divide the original gas-free column into two equal, impermeably separated halves. Melt A only in the lower half at the 810 kg/m³ liquid density. Its contents require 1.22667 mL and the upper half still requires 1.20000 mL. Divide the correct total equally between layers, giving each 1.21333 mL. The total error is exactly zero. The bottom lacks 0.01333 mL of space and the top has that much left over. Both fail individually. A measured internal transfer of 0.01333 mL upwards could reconcile those volumes if the separator allowed it. With no transfer the interface must instead follow the local volumes.

## Can the thermal record identify what was removed?

Consider a different system with four reversible populations that melt sharply at 21, 23, 26 and 29 °C. Each starts at 0.100 g. All have heat capacity 2 J/(g K) and latent heat 75 J/g, equivalent to 2000 J/(kg K) and 75 kJ/kg. There is no background mass, heat of mixing, kinetic lag or hysteresis. At 15 °C all are solid and enthalpy is set to zero. For a retained mass vector m with total M in grams,

    ℓ(T) = sum of mᵢ over thresholds below T
    H(T) = 2 M (T − 15) + 75 ℓ(T)   in joules.

At a transition temperature the phase split needs additional information. All probes lie strictly between or outside transitions.

Preheat the original 0.400 g to 35 °C using 46 J. Remove 0.200 g there. Every choice carries away 23 J and leaves 23 J. Cooling the remainder to 15 °C releases 23 J. Selective removal is imposed as a thought experiment, for example by withdrawing from individually labelled compartments. Perfectly mixed, nonselective withdrawal would instead predict the mixed row alone.

| Retained populations | H at 22 °C | H at 24 °C | H at 27 °C |
|---|---|---|---|
| X, all of 21 and 26 | 10.30 J | 11.10 J | 19.80 J |
| Y, all of 23 and 29 | 2.80 J | 11.10 J | 12.30 J |
| Mixed, half of each | 6.55 J | 11.10 J | 16.05 J |

At 24 °C each has 0.100 g liquid. Heating from 15 to 24 °C or cooling from 35 to 24 °C gives identical integrated heat across histories. The intermediate curves differ. Either 22 or 27 °C separates X from Y by 7.50 J.

### What makes the inverse unique?

Retained mass and enthalpies at 15, 35 and 24 °C give a linear observation matrix of rank two. The cold row is zero and the hot row is 115 times the mass row. Removing the sensible term from the 24 °C row measures just m₁ + m₂. The independent invisible directions are (1, −1, 0, 0) and (0, 0, 1, −1). For these readings, every vector

    (x, 0.100 − x, y, 0.100 − y) g,   0 ≤ x,y ≤ 0.100

fits. One added probe raises the rank to three. Both raise it to four. Compute ℓ(T) = [H(T) − 2 M (T − 15)] / 75 and take successive differences,

    m = (ℓ₂₂, ℓ₂₄ − ℓ₂₂, ℓ₂₇ − ℓ₂₄, M − ℓ₂₇).

Subtract each recovered mass from 0.100 g to obtain the removed amounts. Even exact recovery cannot tell the order of removal. Uniqueness relies on known, distinct thresholds and known thermal constants. For illustration, at exact mass and temperatures, a bounded ±0.075 J error per enthalpy permits up to 0.001 g error per cumulative liquid estimate and 0.002 g per interior difference. These are arithmetic sensitivities without a sampling model.

**Falsifiers.** On reheating, cumulative liquid must increase or stay constant. Every increment must fit its initial cohort. The script rejects both a decline from 0.09 to 0.08 g and a monotone sequence with a 0.15 g increment. A measured violation beyond uncertainty would challenge the assumed inventories, phase law or measurement basis. It could not be fixed by choosing a different withdrawal history alone.

## How small a density effect would matter?

For a sealed, gas-free mixture with constant composition and unconstrained piston, define αᵥ as the fractional change of intrinsic volume per kelvin at fixed pressure. To first order, the fractional height change is ΔT times the initial-volume-weighted mean αᵥ. During a uniform 20 K rise the mean coefficient needed to shift 6 mm by 0.005 mm is 0.005/(6 × 20) = 4.17 × 10⁻⁵ K⁻¹. This is a detectability calculation using the chosen numerical comparison scale, not a measured expansion coefficient or an estimate of apparatus precision.

For small pressure excursions define compressibility κ = −(1/V)(∂V/∂p) at fixed temperature. Purely compressive shortening of 0.005 mm over 6 mm at 4000 Pa would require mean κ ≈ 2.08 × 10⁻⁷ Pa⁻¹ if all phases saw the same pressure. A porous frame stress is different from a uniform pressure on the constituents. Only measured intrinsic density histories and boundary loads can allocate these terms. Adding expansion or compressibility to the coupled calculation would require the corresponding energy and pressure-work law.
