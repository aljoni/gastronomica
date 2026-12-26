# Substrates, gas, surface reactions and sensory proxies

[Chemistry.java](../core/src/main/java/org/gastronomica/Chemistry.java) advances a few lumped reactions. All numerical rate scales and thresholds below are **modelling assumptions** unless explicitly attributed. Use these models to explore direction and coupling. None has been validated for real product specifications, nutrition, shelf life, food safety, microbial populations or chemical exposure.

Throughout, masses are kg, durations s, T is bulk °C, Ts the estimated surface °C and `clip` limits a number to [0,1]. Rates held constant during a substep are applied exponentially. For cumulative exposure d, convert `available × (1 − exp(−d))`. No mass may be consumed twice.

## Solvent and acidity

**Scientific basis.** In an ideal liquid solution, [water activity equals the mole fraction of water](https://www.sciencedirect.com/topics/food-science/water-in-food). Solute interactions, adsorption and capillarity complicate its interpretation in food. The engine uses the ideal term and an empirical-style matrix penalty with **assumed** coefficients.

```text
L = liquid water kg
N = 1.8 salt/0.05844 + glucose/0.18016 + (sucrose + lactose)/0.3423 + ethanol/0.04607
B = 0.10 (protein + fibre) + (0.04 + 0.04 gelatinized) starch
a = L / (L + 0.018015 N + B)
```

The coefficients in N use kg/mol, with 1.8 as a rough effective particle count for NaCl. B has units of kg equivalent. No liquid gives a zero activity signal. No binding mass is subtracted from the thermal water pool. Reasonable use is comparing related, wet mixtures with dilute solutes. Dry, partly frozen, highly salted and supersaturated systems need sorption and solution data. This value cannot be used to set preservation conditions.

The pH estimator equates small linear buffer displacements, giving a buffer-capacity-weighted mean. Each ingredient contributes its mass times the assumed mol/(kg pH) coefficient. Two zero weights fall back to a mass mean. This is most defensible for nearby pH values. It does not model ionic equilibria, fermentation acidification or concentration-dependent titration. The buffering weight stays with the residue when removing water. Emptying the batch clears it. A dry material's nominal pH describes potential hydrated behavior.

## Hydrolysis and alcoholic fermentation

**Biological motivation.** Bakers' yeast can use soluble glucose, fructose and sugars produced through hydrolysis. Damaged starch contributes to fermentable substrate in flour, alongside soluble sugars and fructans. See [Struyf et al., Food Chemistry](https://www.sciencedirect.com/science/article/pii/S0308814616313875) and [wheat starch in breadmaking](https://doi.org/10.1111/1541-4337.13147). [Gas-production measurements during proving](https://www.sciencedirect.com/science/article/pii/S0960308503703757) found temperature acceleration up to about 40 °C and decreasing production beyond it. The baking yeast model covers short proofs of roughly 0–3 hours in hydrated wheat mixtures, principally 15–40 °C. The temperature gates outside that range are numerical approximations. They have no interpretation as a microbial survival curve.

**Material balance.** The hexose-equivalent pool includes glucose and fructose. For anhydroglucose residues, each 162 mass units of starch withdraws 18 of liquid water to yield 180 of hexose. Each 342 of sucrose withdraws 18 of water to yield 360. Intermediates including maltose and enzyme specificity are collapsed. Lactose is a reducing sugar but unavailable to this yeast. The ideal equation is

```text
C6H12O6  →  2 C2H5OH + 2 CO2
gas kg   = consumed hexose kg × (2 × 44.01 / 180.16)
ethanol  = consumed hexose kg − gas kg
```

This is the [theoretical glucose yield](https://ageconsearch.umn.edu/record/28674/files/sp060004.pdf#page=14). Biomass, alternative products, ethanol evaporation, fermentation heat, acid production, respiration and yeast growth are omitted. Ethanol remains in the liquid ledger even after heating. **Do not infer actual alcohol content or yeast viability.**

**Reduced rates.** The initial accessible starch budget for each raw ingredient is the lesser of 3.5% of its starch and 30% of its gluten-forming protein mass. This uses the latter as an imperfect proxy for milled wheat with enzyme activity. Unrelated starch added separately gains no such budget. The budget is part of STARCH, and inactivation only removes its potential for conversion.

Let Y be the active dry yeast equivalent in kg. Define `f` as the fermentation rate multiplier and `u` as uniformity. During a substep above 45 °C Y decays at `min(10, 0.003 exp((T−45)/4))` per second. Above 60 °C accessible starch potential decays at `min(10, 0.01 exp((T−60)/5))` per second. These cutoffs prevent a cooled baked mass from spontaneously restarting a proof. The processes require available liquid.

```text
contact = 0.25 + 0.75 u
warmth  = exp(0.06931 (min(T,40) − 30))
starch release rate = f × warmth × hydration × contact / 7200       [1/s, 0 < T < 60]

thermal = warmth × clip((52 − T)/12) × clip(T/10)
factor  = clip((a − 0.76)/0.16) × exp(−0.16 (pH − 5.4)²)
          / (1 + (salt/(0.070 L))² + (ethanol/(0.09 L))²)
V = f × thermal × factor × contact × Y × 1.7 / 3600              [kg/s, 0 < T < 52]
sucrose inversion rate     = 3 V / (sucrose + 0.002 L)           [1/s]
hexose disappearance rate  = V / (glucose + 0.003 L)             [1/s]
```

The last two equations are substrate saturation approximations. L for the denominators is sampled before hydrolysis. Each reaction respects the remaining liquid budget. The 1.7 kg/(kg yeast h) scale and temperature profile are illustrative. A zero fermentation scale disables hydrolysis and gas formation. Heat can still deactivate the potential for later processing.

### Salt response and calibration

[The soft wheat study in Foods 9, 952 (2020), Fig. 9](https://www.mdpi.com/2304-8158/9/7/952) reports total gas at three salt levels for two cultivars. We used the *relative* change to choose the 0.070 kg/kg salt scale. The first trial at 0.045 over-suppressed the 3% case, giving about 0.63 of the unsalted gas. The final regression in [ChemistryTest](../core/src/test/java/org/gastronomica/ChemistryTest.java) uses 0.5 kg generic flour, 0.325 kg water and 0.005 kg dry yeast at 28 °C. It kneads for 480 s at intensity 0.9 and measures additional CO₂ over 10,800 s of insulated rest. Production ratios compare mass at a common temperature to volume at a common temperature. Hydration, mixing and material are not exact replications of the study.

The simulated production ratios were 0.950 with 1.5% salt and 0.813 with 3% salt relative to unsalted flour. This was a calibration exercise. The public test checks the ordering and increasing suppression. Absolute gas yield and transfer to other strains remain uncertain. The relative salt effect largely reflects reduced production. Direct ionic strengthening of gluten is absent.

## Bubbles and estimated volume

[GasRetention.java](../core/src/main/java/org/gastronomica/GasRetention.java) partitions retained CO₂ between liquid and bubbles. Only the bubble mass contributes ideal gas volume. Capture decreases progressively as the supported gas cells fill. A shrinking capacity releases excess over a finite interval, while defects and mechanical work govern ongoing loss. Support uses [matrix strength](structure.md). The model neglects seed air, steam expansion, pressure differences, packing and permanent pore memory.

The [long-proof investigation](retention.md) specifies all equations, evidence for the scales, simplifying assumptions, validity ranges and a comparison with three independent published datasets. It also reproduces the 0.1.0 failure on the original salt series and distinguishes retained mass from the change in gas volume during the instrument window.

## Surface reactions

**Evidence.** Bread surfaces dry and heat faster than the bulk. [Purlis and Salvadori](https://www.sciencedirect.com/science/article/abs/pii/S0963996909000817) report colour onset above 120 °C below activity 0.6 for their bread system. [The Maillard chemistry review](https://doi.org/10.1021/acs.jafc.7b00882) discusses the roles of amino sites, reducing sugars, pH, water activity and temperature. [Milk-based systems](https://pmc.ncbi.nlm.nih.gov/articles/PMC8472807/) often have higher rates at intermediate activity. [Caramelization studies](https://www.sciencedirect.com/science/article/pii/S0260877407002269) model time-dependent colour in concentrated sugars. These observations motivate smooth response curves. They supply no universal temperature threshold or rate for the present mixture.

**Two regimes.** This surface estimate applies only to bulk operation. [Spatial cells](transport.md) use local temperatures and the local activity estimate with zero proxy skin. Both regimes share reaction equations.

**Bulk surface estimate.** A single energy node cannot resolve crust thickness. A dimensionless drying variable x couples evaporation to browning. Let M be the mass just after hydrolysis, e the thermal step's water loss, w the water fraction, j the work intensity, G boundary conductance and C heat capacity. The following quantities are engineering approximations.

```text
s = clip((1 − w)/0.25)
d = s e / (dryingScale (M + e))
r = dt (0.12 j + 0.0004 w + 0.05 clip((w − 0.6)/0.3))
x += (d/(d+r) − x) (1 − exp(−d−r))            when d+r > 0
exposure = clip(1800 G/C) 0.78 s x (1 − j)
Ts = T + exposure × max(0, ambient − T)
as = a (1 − 0.85 x)
```

The 1800 s time scale suppresses a hot surface when coupling is negligible. Wet or stirred mixtures rapidly redistribute moisture. Surface temperature only drives reactions. It neither stores energy nor replaces bulk T in the thermal model. Surface activity is an inferred rate input. No drying front, conduction or spatial gradients are resolved. A thick skin and a dry bulk cannot be distinguished reliably.

**Reaction approximations.** Use `A(Ts,Tr,E) = exp[(E/8.314462618)(1/(Tr+273.15) − 1/(Ts+273.15))]` with temperatures in °C and E in J/mol. Let `D = clip((1−as)/0.4)` and multiply each rate by `browningScale`. Activation scales below are illustrative, without fitted kinetic meaning.

* Maillard sugar conversion per second is `0.00065 A(Ts,150,90000) clip((Ts−100)/20) D` times `P/(P+0.04 M)` for protein mass P, `exp(clamp(0.45 (pH−6),−3,2))` for pH and `0.12 + 0.88 exp(−((as−0.60)/0.32)²)` for mobility. Glucose is converted at that rate and lactose at 55%. MAILLARD records sugar-equivalent mass. Amino availability limits the rate, with no protein mass reclassified. The model ignores slow low-temperature browning.
* Remaining glucose and sucrose convert to CARAMEL at `0.00065 A(Ts,170,115000) clip((Ts−135)/30) D` per second. A dry sugar system can brown without protein. Real sugar transition temperatures and water-dependent kinetics vary. Sugar melting, dehydration gases, volatile products and molecular identities are unresolved.
* Organic matter exposed above 170 °C accumulates damage at `0.002 A(Ts,210,125000) clip((Ts−170)/40) D` times its undamaged fraction per second. This impairs strength, texture and gas retention. It predicts no char mass, smoke, specific contaminants, combustion or associated material loss.

Apply these indicators mainly to roasting and baking comparisons with estimated surfaces around 100–220 °C over seconds to tens of minutes. Beyond that range, damage can saturate rapidly. The model intentionally reclassifies sugar within a closed mass budget. It does not resolve elemental stoichiometry for browning, nor can it predict actual pigment concentrations, measured colour or a safe degree of processing.

## Sensory interpretation

The built-in scales describe relative changes, each constrained to [0,1]. They have no sensory-panel calibration. For total mass M, sweetness is `clip((sucrose + 0.75 glucose + 0.18 lactose)/(0.20 M))`, saltiness `clip(salt/(0.03 M))` and sourness `clip((6.5−pH)/4)`. Umami is the clipped sum of input masses times savoury weights divided by current mass. Browning is `1−exp(−(250 MAILLARD + 35 CARAMEL)/M)`. These indicators omit background pigments, flavour interactions, volatilization and perceptual thresholds. The engine supplies no general quality or doneness score.
