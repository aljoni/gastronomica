# Gastronomica 0.4.0 evidence report

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**The new model improves the pork comparison and still loses too much water in important cases.** It underestimates pork cooking loss throughout, dries both carrot and biscuit samples too rapidly and leaves the bread interior far too cold. A simple transferred mean beats it on the new biscuits. Keep both spatial modes available. Neither can establish food safety.

## Evidence chain

The [equations](moisture.md), [numerical checks](../core/src/test/java/org/gastronomica/MoistureVerificationTest.java) and [historical protocol](moisture-plan.md) address separate questions. Five previous comparisons informed development. Other readers transcribed the three additional studies and supplied methods and inputs before the model developer saw the measurements. Selection bias remains possible. The historical study had an internal freeze and no external registration.

**Post-freeze engineering change.** In a separate reacting sucrose stress test, chemistry removed solute after the pressure solve. At 128 s the surface equilibrium pressure reached 103.26 kPa with a 1 s step, and a 10 s step could fail later. [The release](../core/src/main/java/org/gastronomica/PorousSolver.java) adds only a post-reaction check and adiabatic flash for this issue. For loss dm solve (C−4180 dm) T′ + dm hᵥ(T′) = C T and p(W−dm,T′)=101325 Pa by bisection. It uses the existing atmospheric path and adds no source energy. A [regression](../core/src/test/java/org/gastronomica/ReactiveSteamTest.java) exercises 1 and 10 s steps. The original confirmation program verified the original manifest against the archived source and the changed release separately. Both experimental runners disable reactions. Re-running them on the released code produced exactly the locked TSV bytes, including the sensitivity runs.

## 1 · Mathematical checks

In a slab of full length 0.01 m with zero end fluxes, initialise cosine cell averages and compare with their exact evolution under the factor exp(−π² α t/L²). Uniform substrate is 500 kg sucrose per m³. For heat, add the same mass of water and use 50 ± 10 °C, k=0.5 W/(m K), α=k/[500(4180+1240)] m²/s for 50 s. For liquid, use X=1 ± 0.5 kg/kg dry at 25 °C, diffusivity 10⁻⁸ m²/s for 1000 s with no adsorption or gas path. No pressure network, no reactions. Results are maximum absolute errors, not fitted constants.

| Cells | Heat step s | Heat K | Liquid step s | Liquid kg/kg dry |
|---:|---:|---:|---:|---:|
| 8 | 1 | 0.0777 | 8 | 0.00300 |
| 16 | 0.25 | 0.0199 | 2 | 0.000767 |
| 32 | 0.0625 | 0.00502 | 0.5 | 0.000193 |
| 64 | 0.015625 | 0.00126 | 0.125 | 0.0000483 |

The roughly fourfold reduction follows joint Δt ∝ Δx² refinement. It does not establish second-order time integration. The [coupled refinement table](data/moisture/verification.tsv) separately varies 12–96 cells and 4, 1, 0.25 s. In the symmetric 6 mm drying test at 1,800 s, changing 4 to 0.25 s at 24 cells shifted centre temperature by 0.002 K and remaining water by 0.00084 g. At 0.25 s changing 24→48→96 cells shifted centre temperature 38.56→38.75→38.87 °C and water 39.276→39.222→39.190 g. Across those 12 cases residuals were below 4×10⁻¹⁵ kg and 5×10⁻⁹ J. Smooth cases cannot bound errors at sharp pressure or drying fronts.

Additional tests exercise a two-cell latent transfer with independent enthalpy calculation, reversing external humidity, equilibrium at matching pressure, a blocked gas path, equal activity across dissimilar site densities, solute mole fractions, saturation values, mirrored cells, radial shells, separate pressure release and liquid drainage, and exact restart. [Performance](moisture-performance.md) includes less regular convergence in a heated muscle case. Numerical closure says nothing about correct permeability, air exchange or tissue behaviour.

## 2 · Reproduction and diagnosis of the five previous studies

The [original conditions](spatial-plan.md) were reused with drainage enabled for tissue. The following are mean absolute errors in the respective units.

| Reused endpoint | n | 0.3 | 0.4 | Without internal vapour | Without adsorption sites | Finer 0.4 |
|---|---:|---:|---:|---:|---:|---:|
| Beef centre K | 3 | 3.11 | 3.27 | 3.10 | 3.25 | 3.19 |
| Beef loss pp | 3 | 1.64 | 1.44 | 1.38 | 1.48 | 1.56 |
| Potato K | 150 | 10.44 | 10.44 | 10.44 | 10.44 | 10.44 |
| Apple X | 30 | 0.839 | 1.224 | 0.831 | 1.228 | 1.223 |
| Bread K | 15 | 35.57 | 34.19 | 34.91 | 34.50 | 32.17 |
| Cookie surface K | 6 | 20.30 | 16.02 | 17.45 | 18.63 | 16.12 |
| Cookie X | 3 | 0.0587 | 0.0480 | 0.0355 | 0.0563 | 0.0480 |

Here pp is percentage points, X is kg water/kg dry. `fine` doubles cell count and halves timestep. `noVapor` sets internal gas connectivity to zero and retains surface film and atmospheric relief. `noSites` sets affinity to zero, retaining dissolved-solute effects. `halfHeat` halves scalable convective and contact h, leaving radiant terms and the prescribed bread bottom unchanged. `halfFilm` halves β independently. `lowD` divides liquid D60 by ten. `fixedK` prescribes 0.65 W/(m K). `halfPan` halves only cookie plate h and `doubleFlux` doubles only the prescribed bread flux. `compact` tests smaller fixed dimensions described below. Unaffected outputs repeated in a variant are controls. Effects are conditional, they cannot be added as independent causes.

* **Apple.** [Royen et al.](https://doi.org/10.3390/pr8121562) run 9 at hour four had X ≈ 1.48. Porous mode predicts 0.014. Fixed volume makes a dry zone an increasingly open gas path. Disabling that transport almost restores the previous score. Turning off adsorption barely changes it. Halving heat or vapour exchange separately gives MAE 0.623 or 0.734. Lower liquid D gives 0.747. Legacy half exchange (both together) gave 0.174. Transfer coefficients, exposed tray area and internal resistance are confounded. Measure thickness, mass, temperature and air humidity simultaneously before inferring a unique diffusivity.
* **Cookies.** The legacy pure-water boiling constraint removes all remaining water before any cell can exceed 100 °C. [Chen et al.](https://doi.org/10.1111/1750-3841.17117) found residual moisture under all three conditions. Porous mode retains 0.0222, 0.00794, 0.00184. Association and activity-dependent boiling help, but the unrestricted vent and unmeasured tray contact remain consequential. Half plate h reduces moisture MAE to 0.027 while temperature MAE rises to 22.44 K. Halving all scalable h gives X error 0.013 and temperature error 25.58 K. A weight-only fit could select the wrong heating conditions.
* **Potato.** In the [immersed potato study](https://doi.org/10.23850/24220582.3164) the closed bath boundary has no evaporation. Uniform starting moisture and negligible computed pore space leave little leverage for these mechanisms. Legacy double exchange gives 9.70 K MAE and varying D has no visible effect. Fixed k gives 8.71 K. Reducing all spherical radii by 25% at fixed density and fractional probe position gives 2.89 K. This changes sample mass and distance and contradicts the nominal dimensions. It is a sensitivity test only. Verify three-dimensional axes, actual sensor depth, averaging, initial equilibration and bath history.
* **Bread.** At 25 min and 35 mm depth [Zheleva and Kambourova](https://doi.org/10.2298/TSCI0502073Z) give about 101 °C. Internal vapour raises this prediction from 34.7 to 48.3 °C, while the 14 mm prediction falls from 58.0 to 53.3 °C. Doubling the top flux flips mean surface bias from −26.3 to +14.3 K while 14 mm stays 37.6 K too cold. A static 50 mm slab in place of 70 mm with constant mass and fractional probes increases MAE to 36.3 K. Test evolving thickness, density and pore connectivity, gas flow, radiative absorption and imposed dish history before interpreting a latent-heat effect alone.
* **Beef.** For [three turning treatments](https://doi.org/10.1016/j.jfoodeng.2021.110498), centre MAE worsened by 0.16 K and loss MAE improved by 0.21 pp. Neither identifies the pathway taken by the juice. A proper comparison needs separately collected purge, vapour and fat.

## 3 · Previously withheld comparisons

The [study protocol](moisture-plan.md) covers 87 matched pairs. Measure signed error as prediction minus measurement. Conditions within a single study are dependent.

| Endpoint | n | 0.3 MAE | Simple MAE | 0.4 MAE | Bias | RMSE | Max absolute | Fine MAE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Carrot X/X₀ | 27 | 0.251 | 0.348 | 0.264 | −0.264 | 0.281 | 0.444 | 0.264 |
| Carrot centre K | 27 | 6.27 | 6.78 | 8.99 | −2.44 | 11.53 | 28.05 | 8.93 |
| Pork cooking loss pp | 12 | 26.44 | 10.36 | 9.44 | −9.44 | 9.66 | 12.91 | 8.77 |
| Pork water pp wet | 12 | 6.54 | 10.27 | 1.11 | +0.80 | 1.25 | 2.31 | 0.90 |
| Biscuit water pp wet | 9 | 3.19 | 2.34 | 3.01 | −3.01 | 3.19 | 4.85 | 3.01 |

All moisture ratios were low in [the carrot comparison](https://doi.org/10.1007/s10068-018-0457-3). The solver initially cooled too strongly and equilibrated too quickly. The sealed legacy model could not lose water in [the pork comparison](https://doi.org/10.3390/app12052365). The introduced pressure law improved water and yield error, but underestimated loss for every case. Measurements of paired mass and moisture are needed to distinguish missing dry matter losses from sample variation. For [refined flour biscuits](https://doi.org/10.1016/j.fochx.2026.103579), all moisture predictions were low and an empirical mean transferred from cookies outperformed the model.

## Repeat the analytical comparison

Run `./gradlew -q :core:moistureVerification` from the Core root to generate the numerical refinement table for the current source. The [profile explorer](moisture-cli.md) supports further tests with prescribed inputs.

## Priorities

1. Measure simultaneous mass, purge composition, internal and surface temperatures, geometry and wet-basis moisture on the **same specimens**. Fit transport and mechanical parameters against separate data. Reserve new studies. The three comparisons above are now development data.
2. Resolve [moving interfaces and density](evolving-geometry.md) and identify gas connectivity independently of liquid mobility. Replace global steam relief with an actual pressure path. Determine material sorption across temperature, including high-sugar matrices.
3. Separate muscle transition kinetics and mechanical stress, anisotropic permeability, fat and solute loss. Compare across several tissue types and cuts with independently measured inputs. Add [ice, pressure and lyophilisation](pressure-roadmap.md) in verified stages.
