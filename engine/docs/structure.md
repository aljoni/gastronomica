# Structure, phases and texture

Read these outputs through `Observation.texture()`. All are fractions or
dimensionless indices. They are most useful when comparing two treatments of
related materials. No texture index measures food safety, nutritional value or
preference.

## What persists

| Field | Interpretation | Basis when blending portions |
| --- | --- | --- |
| `hydration` | Accessibility of the hydrated matrix, reversible | Starch + gluten-forming protein + fibre |
| `gluten` | Developed share of potential network, vulnerable to grinding | Gluten-forming protein |
| `gelatinized` | Irreversibly transformed share of starch | Starch |
| `denatured` | Protein that has unfolded, including aggregates | Total protein |
| `coagulated` | Protein that has aggregated | Total protein |
| `dispersed` | Lipid remaining dispersed in the aqueous layer | Total lipid |

These variables describe material in the constituent ledger. For example,
`coagulated * kg(PROTEIN)` is a subset of `denatured * kg(PROTEIN)`. Heat-sensitive
and gluten-forming protein can overlap. Hydration leaves water in the water pool.
Creaming moves lipid out of the dispersed fraction. A separate skimming operation
can remove material.

The following sections describe the implementation in `Structure.java`.
Masses are kg, time is s and temperatures are °C except for absolute
temperatures in kinetic equations. `clip(x)` limits x to [0, 1]. Let M be total
mass, W liquid water, S starch, G gluten-forming protein, F fibre, P protein,
C heat-sensitive protein and L total lipid. `u` is uniformity. Work intensity
`i` is zero at rest and otherwise lies in [0, 1].

The solver advances first-order relaxations toward target q with rate k using
`z += (q − z) (1 − exp(−k dt))`. It evaluates small differences with `expm1`.
Rates and conditions stay fixed within each substep. Hydration-dependent rates
use the mean of starting and ending hydration. This keeps the step bounded,
though changes in forcing and coupling still introduce discretization errors.

## Water uptake and deformation

**Evidence.** [Wheat dough rheology during mixing](https://www.sciencedirect.com/science/article/pii/S2214799322000753)
links hydrated gluten to viscoelasticity and gas retention.
[Mixing experiments](https://doi.org/10.1080/10942910903295939) show that
development can take several minutes and that overmixing responses vary by
flour. [Water absorption tests](https://doi.org/10.3136/fstr.22.841) also
depend on flour composition and starch damage.

**Model assumptions.** The coefficients below are engineering choices for fine
wheat flour in water at kitchen mixing temperatures. They have no empirical
calibration to a specific flour, mixer torque or mechanical work in joules.

* Hydration relaxes toward
  `clip((W − 0.15 (S + G + F)) / (0.56 S + 1.9 G + 3 F))`.
  The offset represents poorly mobile sorbed moisture in powder. The
  coefficients express relative water demand in kg/kg. For example, a
  kilogram of the bundled flour with 0.65 kg added water approaches full
  hydration. This index cannot be used to infer the mass of chemically bound water.
* The rate is `(0.15 + 0.85u) × size × warmth × (1/900 + i/55)` per second.
  The size correction is `max(0.05, 1/(1 + (d/0.002)²))`, using mean particle
  diameter d in metres. The size dependence mimics the longer transport time
  in coarser particles. `warmth = 1 + 3 clip((T − 20)/60)`.
  Water uptake pauses while ice is present. A single mean size loses detail
  in mixtures of powders and chunks.
* Define network density `N = clip(G/(0.05 M))²`. Gluten develops toward one
  at rate `(1/36000 + i/τ) × u × hydration² × N × native × clip((60 − T)/15)`
  per second in the presence of liquid water. τ is 180 s for kneading and
  1800 s for stirring. The base rate allows slow development at rest.
  `native` is the remaining native share of C, or one if C is absent.
  This suppresses new network formation after cooking.
* Grinding disrupts developed gluten at rate `i/30` per second. It also
  reduces particle size in the mechanical processing step. The model omits
  damage from excessive kneading, relaxation of stress, redox chemistry,
  fibre geometry and energy dissipated as heat.

These choices allow kneaded and unworked systems of the same composition
to hold different amounts of gas. Dilution can give full hydration while
reducing the number of load-bearing connections per unit mass.

## Starch swelling and thickening

**Empirical rate.** [Turhan & Gunasekaran (2002), Table 2](https://doi.org/10.1016/S0260-8774(01)00058-9)
reported pseudo-first-order constants for milled wheat cooked in water.
We use the soft wheat value at 80 °C and their average in vitro activation
energy. For T in kelvin,

```text
k(T) = k80 exp[(Ea/R) (1/353.15 − 1/T)]
k80 = 8.02 × 10⁻⁴ s⁻¹       Ea = 76,000 J/mol       R = 8.314462618 J/(mol K)
```

**Approximate ceiling.** [Measurements on dilute and concentrated wheat starch](https://www.sciencedirect.com/science/article/abs/pii/S0144861706003006)
show a nominal onset near 50 °C and much higher completion temperatures with
less water. The meaning of a calorimetric endpoint depends on the method, as
[structural measurements of cereal starches](https://doi.org/10.1038/s41598-018-21451-5)
demonstrate. We interpolate between approximate endpoints at 10% and 60%
starch in a binary water-starch system, then add a heuristic water limit.

```text
endC     = 75 + 40 clip((S/(S + W) − 0.10)/0.50)
terminal = min(clip((temperatureC − 50)/(endC − 50)), 1.5 W/S)
```

With starch, liquid water and temperatures above 50 °C, gelatinization
approaches this terminal value from below at rate k × hydration. The
Arrhenius temperature is capped at 100 °C. Cooling and drying preserve
previously transformed material. Swelling contributes to consistency,
gas-holding strength, firmness, apparent water binding and resistance to
creaming. The rate data cover 60–100 °C. The 50–60 °C interval extrapolates.
All starch sources currently use the same wheat parameters. Granule
rupture, sugar-specific shifts, competing solutes, pasting breakdown,
retrogradation and latent heat of gelatinization are omitted.

## Protein unfolding and aggregation

**Empirical anchor.** [Weijers et al. (2003), Table 1 and DSC fit](https://doi.org/10.1110/ps.03242803)
measured highly purified WCFS ovalbumin at neutral pH. We combine their 80 °C
half-time of 72 s with the 430 kJ/mol value from the fitted calorimetric
peak. Their methods yielded a range of activation energies. This combination
provides an illustrative temperature response.

**Extension to foods.** The ingredient parameter `denaturationC` is a
hypothesized temperature for the same half-time in hydrated material.
We evaluate the Arrhenius equation above with `k80 = ln(2)/72` per second,
`Ea = 430,000 J/mol` and equivalent temperature
`Te = 80 + temperatureC − denaturationC`, converted to kelvin. The code
stops below or at Te = 30 °C and caps the unfolding rate at Te = 90 °C.
This shift is a simplification. [Meat proteins](https://pubmed.ncbi.nlm.nih.gov/22063748/)
and [mixed protein gels](https://doi.org/10.3390/foods12132528) show multiple
transitions, conformations and concentration effects.

The solver uses two consecutive irreversible first-order reactions.
The first converts native susceptible protein into unfolded protein. The
second aggregates unfolded protein. Both rates use an assumed mobility
`min(1, W/(0.5 P))`. The second rate before this correction is
`0.025 × (C/M)/0.1 × clip((Te − 50)/30)` per second. This concentration
dependence is a proxy for encounters between chains. The solver integrates
the coupled linear equations analytically, including the equal-rate limit.

Only the susceptible fraction C/P participates. Aggregation lags unfolding,
and dilution slows aggregation. A single weighted reference temperature
cannot preserve multiple transitions in blended foods. Neither the aggregation
rate nor the temperature shifts are experimentally calibrated. The model
omits acid curdling, salt effects, collagen hydrolysis, syneresis and
shrinkage. These variables give no information about pathogen reduction.

## Oil-in-water dispersion and separation

**Physics and empirical scale.** For monodisperse spherical droplets,
interfacial area equals three times oil volume divided by radius.
[McClements, Bai & Chung (2017)](https://doi.org/10.1146/annurev-food-030216-030154)
report a whey protein surface loading of approximately 2 mg/m². We use
that value for *effective* emulsifier mass E in all ingredients. This
simplifies differences in surfactant chemistry. The terminal rise speed
uses [Stokes' law for dilute dispersions](https://doi.org/10.3390/app14031069).

```text
r = clamp(3 (L/910) (2 × 10⁻⁶)/E, 3 × 10⁻⁶, 30 × 10⁻⁶) m
v = 2 Δρ g r²/(9 η)        Δρ = 90 kg/m³        g = 9.81 m/s²
```

The oil density is 910 kg/m³. When E is zero we assume 30 μm droplets.
The radius bounds, fixed layer depth of 0.05 m and effective dynamic
viscosity below are assumptions. For gelatinized starch mass s and aggregated
protein mass p, `η = 0.001 [1 + 40 clip(s/(0.1 W))² + 20 clip(p/(0.1 W))²]`
in Pa·s. This slows separation in thickened continuous phases.

**Closure.** The dispersed share D is capped at
`Q = min(1, 4 × totalWater/L)` to approximate limited water capacity.
The fraction evolves by
`dD/dt = moltenFraction × [shear × (Q − D) − (v/0.05) D]`.
Shear equals intensity times 0.04, 0.08 or 0.01 per second for stirring,
grinding or kneading respectively. At rest it is zero. This balance has
an exact exponential update. Without liquid water or mobile fat the
process pauses. Complete loss of water clears the dispersion.

The model represents removal of dispersed fat from a well-mixed layer.
It lumps creaming and oiling-off together. In reality cream can retain
intact droplets. Stokes' law for isolated spheres loses validity for
concentrated emulsions, structured fluids and extensive droplet interactions.
No inversion, water-in-oil formation, droplet population balance or
temperature-dependent interfacial adsorption is resolved. The model does
not infer pre-existing homogenization from the ingredient name.

## Reading texture

These three indices are heuristic, bounded and intentionally independent
of any preferred food outcome. The following definitions also document
their concentration scales.

* Let `n = gluten × hydration × N`, `m = 1 − (1 − 0.92 clip(s/(0.20 M))²)
  (1 − 0.95 clip(p/(0.10 M))²)`, and `a = 1 − degradation`.
  Let r be the mass fraction of ice plus solid fat.
* `strength = a × [1 − (1 − n)(1 − m)]` measures support for retained gas.
  A heat-set matrix can sustain bubbles as the material dries.
* `firmness = 1 − (1 − r) [1 − a (1 − (1 − 0.35 n)(1 − m))]`
  estimates resistance due to solid phases and intact networks.
  It omits tissue hardness and the brittleness of char.
* `consistency = 1 − exp(−a B − (r/0.55)²)`, where
  `B = (s/(0.055 M))² + (hydration S/(0.38 M))² + (p/(0.08 M))²
  + n + (D × liquidFat/(0.50 M))²`.
  This relative thickening index saturates for dense mixtures. It omits
  baseline fluid viscosity and dissolved-sugar effects. There is no
  prediction of viscosity at a specified shear rate.

## Verification and uncertainty

`StructureTest` recovers rates from the solution of fully hydrated synthetic samples and checks the analytical half-time for dilute protein. Earlier comparisons against the same studies that supplied the model anchors showed worst relative differences of about 20% for wheat rates and 48% for ovalbumin half-times. Those reference tables are omitted from the public tests.

The large low-temperature residual is a reason to avoid extrapolating
the protein model for long, low-temperature treatments. These comparisons
say nothing quantitative about the accuracy of mixed-food setting times.
Further tests check qualitative trends under dilution, kneading, grinding,
heating, cooling and oil separation. A priority for calibration is matched
experimental data on time courses, droplet sizes and flow curves for known
compositions under documented mechanical treatments.
