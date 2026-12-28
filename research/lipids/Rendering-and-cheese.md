# Lipids I · Fat release and cheese deformation

Evidence register v1 · Research design only. These observations have **no effect on the released solvers, Studio or the butter calculation**. See the [architecture audit](Architecture.md) for existing energy and receiver conventions.

**First tissue to investigate** — Ground chicken skin. Separate studies quantify extracted-fat phase state, structural disruption and collection under different heating methods. Start with measured extraction and retention in a defined sample. A pan experiment on intact skin needs additional transport data.

**First cheese tests** — Use Cheddar to test a shear law and low-moisture Mozzarella to investigate network chemistry. Use a controlled extension assay for the latter before considering a utensil lift. Each requires its own composition and history.

## How to read the register

MEASURED denotes an observation reported by the cited authors. DERIVED covers ratios, fitted parameters and calculations. These are literature records, with no local physical measurements. Reported ± values are transcribed as printed. Where an uncertainty or sample composition is absent below, it is unverified here and must remain unknown. A treatment range is not a confidence interval. Each reference links to the source for the row. Values from different lots cannot be combined as a single material definition.

## Tissue register and bibliography

| ID and source | Material, history and boundary | Quantity and provenance | Scope and uncertainty |
|---|---|---|---|
| R1 [Mohammadnezhad & Farmani, 2022, Table 3 and Fig. 4](https://pmc.ncbi.nlm.nih.gov/articles/PMC9179164/) | Wet-extracted chicken skin fat. Principal fatty acids were oleic 42.13%, palmitic 24.6%, linoleic 17.53% of the fatty acid profile. Study used ground skin, water, extraction at 80–100 °C for 0.5–1.5 h and phase separation. | MEASURED pulsed NMR solid fat content below. Slip melting point 22.74 ± 0.07 °C. Oscillatory shear crossover near 31 °C. | The latter test used a concentric cylinder, prior melting at 90 °C for 5 min, cooling at 20 °C/min to 0 °C, storage at 5 °C for 24 h and a 0–45 °C sweep at 1 °C/min. Do not assign this conditioning to the NMR assay without confirmation. No intact-skin release or enthalpy data follow from either endpoint. |
| R2 [Piette et al., 2001](https://doi.org/10.1093/ps/80.4.496) | Chicken skin, 20 kg batches. Ground through a 9.5 mm plate or homogenised with 0.2 mm knife setting, heated to 50 or 80 °C, centrifuged. | DERIVED recovery as % of **initial skin fat**. Extremes were 51.5% ground at 50 °C and 89.6% homogenised at 80 °C. | The two extremes change both temperature and disruption. A centrifuge imposes an additional driving force. Neither value identifies a passive drainage rate. |
| R3 [Lin & Tan, 2017, methods and Table 1](https://doi.org/10.5713/ajas.16.0434) | Ground, previously frozen broiler skin, 250 g batches. Ether-extractable fat reported as 51.7% of skin. | DERIVED. Oven at 180 °C for 40 min gave 30.4% yield by **skin mass**, 58.9% recovery by **extractable fat**. Boiling for 40 min gave 23.3% and 44.9%. Microwave at 2.4 or 3.6 W/g for 10 min gave 36.6% and 70.1%, or 38.4% and 74.2%, respectively. | Table means, no intervals transcribed. Rendered fraction moisture varied from 0.22% to 2.19%. Oven setpoint is an environmental input. Local tissue temperature and liquid mass inside the tissue are unresolved. |
| R4 [Zhang, Yin & Rui, 2013](https://doi.org/10.1007/s13197-011-0439-4) | Broiler **abdominal** fat tissue. Microwave 2.75 W/g for 10 min. Extracted fat contained 45.73% oleic and 26.13% palmitic acid in its fatty acid profile. | DERIVED the abstract reports 70.55 g rendered fraction per 100 g **raw tissue** at the selected settings. The separate power sweep reports 70.78% at 2.75 W/g. Keep the two summaries distinct. | Distinct tissue, heating method and denominator from R2. Applied microwave power per gram is not the absorbed heat flux at a cookware interface. |
| R5 [Oroszvári et al., beefburgers](https://doi.org/10.1016/j.jfoodeng.2005.05.018) | Five beef raw materials, 6.7–39% fat, 46–71% water. Two-sided frying from −20 °C to a 72 °C centre. | MEASURED time dependence of water and lipid loss, porosity and diameter. Reported diameter shrinkage reached 22% for the fattiest burger compared with about 10–12% for the others. | Useful later validation geometry for changing contact and water transport. Initial composition differs between samples. No transfer of chicken coefficients. |
| R6 [Non-emulsified meat products](https://doi.org/10.1111/j.1365-2621.1975.tb00007.x) and [pilot-scale bacon](https://doi.org/10.1016/j.jfoodeng.2005.08.010) | Pork fatty tissues and mixtures at 80 or 100 °C. Separate microwave tunnel bacon trial at 6 kW for 115 s. | MEASURED enhanced loss after frozen comminution, reduced net loss in some mixtures. Bacon **total** weight loss 51.9% streaky and 38.3% back. | Processing damage, retained droplets and water loss complicate interpretation. Bacon mass loss cannot serve as a lipid outflow measurement. |

### R1 · Extracted fat assay

| Temperature (°C) | 0 | 5 | 10 | 20 | 30 | 35 | 40 |
|---|---:|---:|---:|---:|---:|---:|---:|
| Solid fat (% of fat, reported ± in percentage points) | 28.74 ± 0.28 | 26.00 ± 0.48 | 18.65 ± 0.07 | 5.95 ± 0.07 | 1.90 ± 0.14 | 0.60 ± 0.13 | 0.15 ± 0.07 |

These measurements discriminate among slip, residual crystallinity and the balance of elastic and viscous response. Even at 30 °C a small crystalline fraction was detected. No extrapolation to 90 °C, cooling law, latent heat, yield stress or tissue permeability is justified from this table. The Studio chicken safeguard concerns a separate catalogue material.

**Denominator check.** In R3 the 250 g oven run corresponds to about 76 g of collected fraction using the rounded yield. The reported extractable lipid basis implies 129.25 g initially. Their ratio is about 58.8%. In the low-power microwave case the rounded means give 36.6/51.7 ≈ 70.8% versus the published 70.1%. Preserve both values with their meanings. Ratios of means can differ from means of ratios. Replicate-level data and the moisture correction are needed to close a pure-lipid balance. Do not adjust the measurements to close it.

## Release benchmark and experimental decision

For the **hypothetical** verification problem, hold temperature fixed, begin with liquid lipid trapped in tissue, and prescribe two independent nonnegative transfer rates. This bypasses melting to isolate transport. Let B, M, P be trapped, mobile internal and collected lipid masses (kg), respectively. Let a and b (s⁻¹) denote opening of access to mobile pathways and drainage. Both are assumed test inputs with no fitted food values.

    dB/dt = −a B                 B(0) = m
    dM/dt =  a B − b M           M(0) = 0
    dP/dt =        b M           P(0) = 0
    B/m = exp(−a t)
    M/m = a [exp(−a t) − exp(−b t)] / (b − a)
    P/m = 1 − (B + M)/m

For a = b, M/m = a t exp(−a t). At a t = b t = 1 the exact collected fraction is 1 − 2/e ≈ 0.264241. Test zero rates, nearly equal rates, time refinement, restart and positivity. Evaluate the near-equal exponential difference with a stable divided difference. Track the independently integrated receiver and total mass residual.

**Swapping a and b leaves the entire collection history unchanged** while altering both internal pools. At (a t, b t) = (1, 2) and (2, 1) the same 0.399576 of initial lipid is collected. The internal mobile fraction is 0.232544 in the first case and 0.465088 in the second. This ambiguity persists with a perfect collection trace.

Numerical caution from evaluating these formulas in binary64 at a t = 2, b = 0. Direct subtraction `1 − exp(−2) − exp(−2) expm1(2)` gave −1.11 × 10⁻¹⁶ despite zero outflow. Use the exact zero-rate limit and compare small-time values against the leading term P/m ≈ a b t²/2 or higher precision. Keep the residual visible. These are analytical reference checks, with no tissue solver qualification implied.

### Reproduction

From the source root, run `python3 -IB research/lipids/transport.py` with Python 3 and the standard library. The [script](transport.py) writes a short DERIVED JSON report to standard output after all checks pass. No application, files or external data are required beyond the script. The final C3 entry checks a separate literature fit described below.

All material is already liquid, isothermal and thermally isolated. Use 0.125 kg carrying a uniform reference enthalpy h = 1,000 J/kg, hence 125 J in total. The one-second test interval and a = 1, b = 2 s⁻¹ are synthetic scale choices, with no inferred tissue properties. A second test uses h = −250 J/kg to check invariance of mass transport to the enthalpy reference. There is no work, energy source, phase change or temperature evolution. Transfer the same fraction of each donor's mass and enthalpy at each stage. This checks transport bookkeeping only.

The analytical solution uses 70-digit decimal arithmetic. The separate binary64 integration uses the explicit trapezoidal rule on each of the six inventories. Each step averages the original state with the result of two consecutive forward Euler updates of length Δt. Requiring max(a,b) Δt ≤ 1 keeps each stage nonnegative in mass. Reject invalid rates and unstable steps. The checks include zero, equal and nearly equal rates, time refinement, exact continuation after a mid-run in-memory JSON round trip and comparison of complete swapped receiver traces.

DERIVED for the nominal pair, the largest absolute error in any final mass fraction fell from 1.2351 × 10⁻⁴ at 32 steps to 1.1382 × 10⁻⁷ at 1,024. Across the six refinements, peak ledger discrepancies were 1.71 × 10⁻¹⁶ kg and 2.21 × 10⁻¹³ J or less. The largest absolute change in collected fraction after swapping the rates was below 2.8 × 10⁻¹⁶. These residuals describe the benchmark arithmetic only.

An independent discrete check used Python 3.9.6 rational arithmetic. For N steps over one second define q(k) = [1 − k/N + (k/N)²/2]^N with k = 1 or 2. The exact final receiver energy of this discretisation is 125 [1 − 2q(1) + q(2)] J. Form k/N with `fractions.Fraction(k, N)` and convert to binary64 only after evaluating the entire expression. All six receiver values agreed within 6.4 × 10⁻¹⁴ J. Separate runs with `-IB` and `-IBO` gave byte-identical output on this host.

### Conditions for extending the benchmark

In a later coupled test, retain solid lipid S separately. Only liquid crosses the tissue boundary. Debit and credit identical transported enthalpy at the donor state. Include fusion once, track the remaining fat composition if fractionation matters, and keep water, protein, vapour and collected exudate separate. Count receiver lipid after food removal, including later transfer or explicit disposal. The pan heat, receiver cooling, evaporation and energy carried by withdrawn samples belong in the balance. Reusing the released oil for other ingredients remains outside this benchmark.

1. Characterise one lot by initial water, lipid and other solids, thermal conditioning, paired calorimetry and solid-fat measurements. Record intact versus disrupted structure, thickness and exposed area.
2. Compare passive drainage with destructive residual extraction at several matched temperatures and times. Measure core and contact temperatures, geometry, retained liquid by calibrated imaging or staged extraction, water in the exudate, total dry lipid and receiver mass. Use independent specimens at each destructive endpoint. Characterise collection efficiency separately. Centrifugation may liberate previously trapped material.
3. Compare two thicknesses under matched internal thermal histories and independently change drainage head. If pressure-driven flow is supported, test superficial flux −K(∇p − ρg)/μ for a saturated path. Permeability K (m²), pressure gradient (Pa/m), liquid density (kg/m³) and viscosity μ (Pa·s) need independent constraints. Partial saturation, entry pressure and contraction can invalidate that law. Reserve a third thickness and a separate lot for held-out prediction. Report mass closure, onset time, residual lipid and trajectory errors with replicate scatter.

## Cheese register and bibliography

[Lucey, Johnson & Horne](https://doi.org/10.3168/jds.S0022-0302(03)73869-7) review how casein interactions depend on acidification history, calcium partition and proteolysis. Store fat, moisture, salt, protein, pH history, total and soluble calcium, manufacture, maturation time and a measured proteolysis index for each specimen. Separate crystal state, network relaxation, free oil and extensional failure in the record.

| ID and source | Material and conditions | Evidence and units | Limits |
|---|---|---|---|
| C1 [Guinee et al., 2002](https://doi.org/10.3168/jds.S0022-0302(02)74238-0) | Low-moisture Mozzarella, three trials with four treatments each, storage at 4 °C up to 70 d. | MEASURED day-one pH and calcium in mg/g protein. Directly acidified DA1 gave 5.96 and 21.8, DA2 gave 5.93 and 29.6. Lower calcium coincided with more hydrated matrix and higher mean flow and stretch on heating. | Moisture and protein also changed. Similar pH alone cannot specify rheology. Calcium per gram protein differs from calcium per gram cheese. |
| C2 [Hicsasmaz, Shippelt & Rizvi, 2004](https://doi.org/10.3168/jds.S0022-0302(04)70016-8) | Mozzarella ring-and-ball assay in mineral oil at 65 °C, buoyancy and applied weight accounted for. | DERIVED apparent extensional viscosity decreased with age from 17.4 to 13.6 kPa·s. The approximately constant Hencky strain rate was assessed beyond 10 mm extension. | Apparatus, brand, strain rate and maturation matter. This interval is neither an uncertainty bound nor a rupture measurement. |
| C3 [Song, 2025, §§2–3 and Eq. 3](https://doi.org/10.1016/j.jfoodeng.2024.112450) · [paper](https://jake-song.com/files/publications/cheese.pdf) | Six-month sharp Cheddar, 35 mm parallel plates, gap 1.2 mm, sunflower oil edge seal, 2 min equilibration. At 55 °C, 10 Pa creep and oscillatory sweep 0.03–20 Hz. | FITTED creep compliance parameters V = 351.5 Pa·s^α and α = 0.73 dimensionless. MEASURED moduli increased during a prolonged 55 °C hold. A 20→90→20 °C ramp at 1 °C/min showed thermal history dependence. | Fit uncertainty and complete lot composition unavailable here. Finite strain softening and changing properties limit a stationary linear fit. |
| C4 [Halloumi-type cheese, Food Chemistry X](https://doi.org/10.1016/j.fochx.2025.103341) | Cow milk, varying pH and calcium retention. | MEASURED decreasing storage modulus, more flow and free oil as pH fell from 6.53 to 5.33. Below pH 4.69 the stronger gel showed lower flow and oil release. | Qualitative counterexample to a universal monotone acidification rule. No transferable frying threshold. |
| C5 [Mozzarella fat reduction](https://pubmed.ncbi.nlm.nih.gov/10212453/) · [Mozzarella and Cheddar mobility](https://www.sciencedirect.com/science/article/abs/pii/S0260877414004464) | Mozzarella target fat contents approximately 5, 10, 15 and 25%. Separate heating study combining rheometry and magnetic resonance. | MEASURED changes in moisture, protein and hardness with reduced fat. Component mobility and complex viscosity depended on temperature and cheese. | Free oil needs a collection assay. Magnetic resonance mobility is a separate observable. No causal assignment to fat fraction alone. |

### Rheology benchmark and gates for a lift experiment

Use the C3 fit to check a **linear shear** implementation before tackling large deformation. For elapsed time t in seconds and angular frequency ω = 2πf, the spring-pot predicts

    J(t) = t^α / [V Γ(1 + α)]       (Pa⁻¹)
    G′ = V ω^α cos(πα/2)            (Pa)
    G″ = V ω^α sin(πα/2)            (Pa)

DERIVED at 1 Hz, G′ ≈ 553 Pa and G″ ≈ 1,225 Pa. These are formula checks calculated from fitted parameters. Verify units, passivity and creep under a small step. Compare against a single Maxwell mode, whose loss tangent is 1/(ωλ) for relaxation time λ in seconds. A constant phase angle over frequency would favour the power law. C3 reports deviations from a simple Maxwell response. Test fresh specimens and vary hold time independently of sweep direction before attributing apparent frequency dependence to a spectrum. Require amplitude sweeps and held-out step relaxation before adding strain-dependent damping or an evolving network.

For extension, first reproduce C2's loading and bath conditions. Then independently measure temperature, mass loss, oiling off, grip adhesion and slip, force, length, minimum section, neck location, and time and mode of failure over several imposed lift speeds. Compare age and calcium treatments at matched moisture. Log initial and final free oil plus retained lipid. Keep one speed and batch unseen during fitting. Distinguish interfacial detachment from cohesive fracture. A shear fit cannot specify extensional stress, evolving cross-section or a rupture criterion. Fresh Mozzarella, aged hard cheeses and processed cheeses require their own data. No strand model or visual substitute is proposed for this checkpoint.
