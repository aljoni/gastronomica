# Bulk heat, ice and evaporation

For finite-volume material and separate boundaries, see [coupled transport](transport.md) and [spatial experiments](spatial-validation.md).

The thermal solver represents an **open, well-mixed body near one atmosphere**. It follows bulk energy and condensed water. The best use case is a stirred, water-rich batch. The food's temperature is a batch average. It cannot establish the temperature of a cold spot in a roast or predict food safety.

## Setting the boundary

Construct `new Environment(ambientC, conductanceWPerK, evaporationKgPerS, relativeHumidity)`.

| Argument | Accepted values | Meaning |
| --- | --- | --- |
| `ambientC` | −60 to 350 °C | Effective reservoir temperature. A pan or oven set point need not equal this temperature. |
| `conductanceWPerK` | 0 to 100,000 W/K | Effective conductance G for the whole batch, including contact area. A 50 K difference with G = 3 W/K initially supplies 150 W. |
| `evaporationKgPerS` | 0 to 1 kg/s | Transfer coefficient E for the whole exposed area at a vapor pressure difference of 101,325 Pa. A value of zero suppresses diffusional moisture loss. Boiling can still vent steam. |
| `relativeHumidity` | 0 to 1 | Fraction of saturation at the air temperature, capped at the 100 °C reference for hot air. Above 100 °C interpret as a fraction of nearly atmospheric water vapor pressure. |

The accepted numerical ranges include stress-test conditions. They carry no claim of physical accuracy throughout. The caller specifies geometry and airflow indirectly through G and E. When dividing a batch, adjust both for the resulting exposed area and contact. They do not automatically scale with mass.

For a first fit, measure cooling with negligible phase change and evaporation. Given capacity C, elapsed seconds s and temperatures T0 and T1 in a reservoir at A, use `G = -(C/s) ln((T1-A)/(T0-A))` when the ratio lies between zero and one. With G fixed, use measured mass loss and temperatures under the intended airflow to adjust E. Neither coefficient is a universal property of the food. `Environment.insulated()` sets both to zero.

## Energy model

**Established relationships.** Use a lumped energy balance and mass-weighted heat capacities. In a material with conductivity k, convective coefficient h and characteristic length V/area, a uniform temperature is most defensible when the Biot number `h (V/area) / k` is much less than one. Stirring may also reduce gradients. This solver does not compute the Biot number. [MIT 2.051, unsteady heat transfer, p. 2](https://ocw.mit.edu/courses/2-051-introduction-to-heat-transfer-fall-2015/e32f70f7e00f34953447b606cea0421f_MIT2_051F15_EqnSheet_Q2_v3.pdf#page=2) gives this approximation. The food composition basis follows [Introduction to Biosystems Engineering, §6.1](https://eng.libretexts.org/Bookshelves/Biological_Engineering/Introduction_to_Biosystems_Engineering_%28Holden_et_al.%29/06%253A_Processing_Systems/6.01%253A_Freezing_of_Food).

Let W denote total water including ice, I the ice mass in kg, T the temperature in °C and Cdry the sum of mass times specific heat over all non-water components. The reference state is liquid water and other constituents at 0 °C.

```text
C [J/K] = Cdry + 4180 (W - I) + 2060 I
H [J]   = C T - 333600 I
dH/dt   = G (A - T)                       during pure heat exchange
T(s)    = A + (T0 - A) exp(-G s/C)         within a single sensible phase
```

**Approximations.** The specific heats in J/(kg K) are constant nominal values. Ice uses the rounded near-zero value from Choi and Okos, quoted in [ASHRAE Refrigeration, chapter 19, Tables 1–2 and apparent specific heat](https://handbook.ashrae.org/handbooks/R18/SI/r18_ch19/r18_ch19_si.aspx). Fusion uses 333.6 kJ/kg. The water heat capacity approximates the slope of liquid enthalpy in [Harvey, NISTIR 5078, Table 1](https://doi.org/10.6028/NIST.IR.5078). Dry component properties are documented in [ingredients.md](ingredients.md).

Adiabatic combination sums enthalpies before solving for the new state. Between `-333600 W` and zero joules, the mixture sits at 0 °C with ice mass `-H/333600`. Above the energy required to heat the batch to 100 °C, excess heat vaporizes water. Any remaining energy warms the dry material. This allows water to flash on contact with hot solids.

During heating or cooling the solver uses the exponential solution up to a phase boundary, then spends time at constant boundary heat rate while changing phase. At 100 °C a positive heat input of 2,256,400 J vaporizes one kg. Once the water runs out, only the dry mass heats. With no material left, heat exchange stops and any reported temperature is a numerical endpoint with no physical meaning.

**Limitations.** Real foods freeze over a range and can retain unfrozen water below 0 °C. This version assumes a sharp transition, no supercooling, negligible pressure change and no solute shift of either phase point. A wet batch stays at or below 100 °C even in concentrated syrup. Fat melting may change the reported liquid fraction but contributes no latent heat. The separate surface estimate used for browning has no thermal storage. This is a single energy balance with no spatial conduction, resolved crust, vessel capacity, radiative exchange, condensation, sublimation or pressurized cooking.

## Evaporative cooling

**Empirical relationship.** The updated [Buck correlation, UCAR Earth Observing Laboratory, equation 6](https://www.eol.ucar.edu/data-software/conventions-and-standards/water-vapor-pressure-formulations) gives an estimate of saturation pressure over liquid water. The implementation converts hPa to Pa and takes temperature in °C.

```text
ps(T) [Pa] = 611.21 exp((18.678 - T/234.5) T / (257.14 + T))
pAir       = relativeHumidity × ps(min(A,100))
dm/dt      = E × max(0, activity × ps(T) - pAir) / 101325
L(T)       = 2256400 + 2445 (100 - T)   J/kg
```

**Model choices.** Vapor pressure deficit is a driving force for drying, as discussed in the [FAO guide to grain drying](https://www.fao.org/4/x5036e/x5036E10.htm). The linear transfer law, caller-supplied E and use of bulk water activity at the interface are modeling choices. The latent heat line connects rounded NIST saturation data near 0 and 100 °C. Lower water activity suppresses evaporation. The activity relation is an approximate state variable unsuitable for preservation decisions. Surface evaporation uses liquid water above 0 °C. The Buck formula applied to subzero air is a supercooled-liquid extrapolation, with no frost physics.

**Numerics.** Each internal step applies heat transfer for half the interval, evaporation for the interval and heat transfer for the remaining half. During the isolated evaporation update, solve for cooling x using `C x = dm(T-x) L(T-x)`, where dm is the positive deficit rate evaluated at the cooled temperature times the interval. Activity is held fixed within the step. Newton iteration starts at zero with at most 16 iterations. The solver caps cooling at 0 °C and caps loss at the available water mass. Accounting for the temperature dependence of latent heat gives the dry-out limit `x = W L(T)/(C - 2445 W)`. This implicit treatment avoids alternating overcooling and undershooting near saturation. Splitting and endpoint evaporation still introduce timestep error. Expect first-order behavior for coupled heating and evaporation.

**Reading diagnostics.** Over a thermal step with no other operations or reactions, `H_after = H_before + ΔheatJ - ΔvaporEnthalpyJ`. Outgoing water vapor carries `dm × (4180 T_exit + L(T_exit))`. The heat ledger includes energy entering from the boundary and explicit extension heat. It does not attempt a complete energy balance across chemical reactions, ingredient addition, work, drained or skimmed material or escaped CO₂. A change in chemical composition can change C without a compensating temperature change. Treat the thermal diagnostics as contributions from specific operations.

## Verification and scope

[ThermalTest](../core/src/test/java/org/gastronomica/ThermalTest.java) distinguishes several levels of evidence.

* **Historical pure water property checks.** Saturation pressure and latent heat each agree within 0.2% at six reference temperatures from 0.01 to 100 °C in [NISTIR 5078, Table 1](https://nvlpubs.nist.gov/nistpubs/Legacy/IR/nistir5078.pdf). The constant-cp liquid enthalpy increment from 20 to 100 °C is within 0.5% of the difference along the saturation curve. The latent heat endpoints inform the approximation, so these checks include calibration points. The public test checks monotonic trends, atmospheric boiling limits and the sensible enthalpy increment. The reference table remains external.
* **Equation and invariant checks.** The tests cover one cooling time constant, reversible fusion, flash evaporation, steam enthalpy, exhaustion of pure water, time partition across multiple phase boundaries and conservation of energy under 10,000 deterministic combinations of initial conditions and boundary fluxes.
* **Public API checks.** [ThermalIntegrationTest](../core/src/test/java/org/gastronomica/ThermalIntegrationTest.java) reconstructs enthalpy from observations. It checks separate frozen and heated portions on recombination, partial thawing and drainage, restoration, boiling to dryness, refilling, contact between hot and cold materials and rejection of extension heat beyond complete water exhaustion.
* **Qualitative checks.** At fixed temperature and airflow, drier air increases evaporation and cooling, while lower activity reduces loss.
* **Sensitivity study.** Start with 0.4 kg water, 200 J/K additional heat capacity and 20 °C. Fix activity at 0.96, use `Environment(135, 3, 0.0004, 0.05)` for 600 seconds. The isolated solver gives the following results. The regression tolerance between 2 and 0.25 seconds is 0.1 K and 0.2 g. Smaller time steps are advisable when the mass is tiny or the forcing large.

| Internal interval (s) | Final bulk °C | Water lost (g) |
| ---: | ---: | ---: |
| 10 | 66.836 | 25.737 |
| 2 | 66.562 | 26.013 |
| 1 | 66.528 | 26.048 |
| 0.25 | 66.502 | 26.074 |
| 0.125 | 66.498 | 26.078 |

The decimal places here illustrate numerical convergence. These results do not establish predictive accuracy for a particular food, vessel or appliance. Independent experiments on temperature histories, water loss and spatial gradients are still needed.
