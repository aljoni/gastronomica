# Fire and Ice · Verification of phase change and conduction

Eleven focused JUnit cases passed on 27 December 2026 using Java 21. The mixtures in these tests are synthetic. Their properties are chosen for independent calculations and do not represent a particular cut of meat. No experimental measurements were used to set the numerical acceptance criteria.

From the experimental source root, with Gradle and JUnit cached, run

```sh
cd engine
./gradlew --offline --no-daemon :core:test --tests org.gastronomica.FreezingPanelTest
```

Run the full Gradle suite afterwards to collect all test results. The focused task replaces the Core XML report.

## Phase checks

The passive reference is 75% water and 25% protein by mass. Freezing begins at −2 °C, with 0.4 kg nonfreezing water per kg protein. At −8 °C a 1 kg sample has 0.4875 kg ice, 0.2625 kg liquid and heat capacity 2,609 J/K at fixed partition. Enthalpy relative to the liquid-zero reference is −183,502 J/kg. The inversion test also covers the onset and cases without freezable water. Central finite differences check the tangents away from derivative discontinuities.

A two-layer specimen has 1 kg/m² per cell. Equal imposed heat fluxes of 22,721.2 W/m² eliminate the internal temperature gradient by symmetry. At five seconds the expected enthalpy is −69,896 J/kg with residual ice. At ten seconds it is +43,710 J/kg, equivalent to 12 °C with no ice. The endpoint temperature tolerance was 10⁻⁸ K. This verifies the discrete two-cell inventory.

An insulated pair of equal masses starting at 40 and −8 °C exchanges heat laterally. Both approach the conserved mean specific enthalpy of −18,901 J/kg, forming ice on the warm side while melting some on the cold side. Removing the coupling leaves the two temperatures unchanged.

## Spatial and temporal checks

For a constant-conductivity 14 × 10 mm rectangle, the initial temperature is 20 + 10 cos(πx/L) cos(πz/D) °C. Insulated boundaries give exact decay of the excess by exp[−απ²(L⁻² + D⁻²)t]. Here α = 0.5/(1000 × 3642.5) m²/s. Each cosine is averaged over the finite volume before comparison. Initial and final analytical means use the same averaging. This isolates 2D conduction above the freezing interval.

| Mesh | Maximum temperature error at 18 s, Δt = 0.02 s |
|---|---:|
| 6 × 6 | 0.05297345 K |
| 12 × 12 | 0.01437097 K |
| 24 × 24 | 0.00378443 K |

The acceptance criteria required at least a 2.5-fold reduction between grids and a final maximum error below 0.01 K.

The reactive test uses a 12 × 6 mm section represented by 4 × 8 cells with a 4/−18 °C split. It contains 70% water, 20% protein, 9% fat and 1% glucose. It heats for 10 s on each face at 220 °C with 310 W/(m² K) contact, then rests for 5 s. The table compares final material cells against a 0.03125 s numerical reference. L1 means the sum of absolute cell differences. Both masses are normalised by the specimen’s initial total mass.

| Maximum step | Temperature RMS (K) | Mass L1 / initial mass | Ice L1 / initial mass |
|---|---:|---:|---:|
| 0.25 s | 0.111549 | 0.000195436 | 0.000176911 |
| 0.125 s | 0.0482052 | 0.0000872785 | 0.0000780831 |
| 0.0625 s | 0.0161322 | 0.0000291181 | 0.0000264720 |

The test requires decreasing temperature RMS, below 0.5 K on the final comparison, and both final normalised L1 differences below 0.005. These limits apply to this small numerical example. The full-size experiment has separate sensitivity results.

## Additional checks

- Reflected columns, reversed depth and opposite support orientation agree during heating and turning even as layer thicknesses change. The mirrored material has a different identifier. Both samples lose water and release lipid.
- For uniform, initially warm material the panel reproduces the existing porous-column solution.
- Twelve seeded random temperature grids including −40 and +80 °C test bounds and exact replay under insulation. The constructor rejects −196 °C, nonfinite inputs and invalid geometry. Step configuration is also checked.
- Boundary heat changes sign correctly between a cold face and a warm face. A face below zero at the start of the step has no water exchange under the experimental closure.
- Independent sums of cell mass and enthalpy are checked against the external and lateral ledgers. Absolute tolerances per column are 10⁻¹¹ kg and 10⁻⁶ J. The sum of intercolumn exchanges must remain within 10⁻⁸ J of zero.

These results assess arithmetic, convergence and implementation behaviour. They do not establish the accuracy of the freezing curve, thaw times, reaction rates, shrinkage, surface appearance or any food safety determination.
