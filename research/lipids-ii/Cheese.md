# Lipids II · Cheese under controlled deformation

**Research decision.** A small-strain shear calculation for reduced-fat Mozzarella is reproducible from published fitted coefficients. Those coefficients transferred poorly even between the authors' own shear measurements. The useful result is a numerical benchmark and a failed transfer test. It cannot license gravity-driven shape change, a mass of oil released or a breaking strand. The [Lipids I Cheddar calculation](../lipids/Rendering-and-cheese.md) remains a separate, unchanged reference. No cheese laws enter the kitchen.

## Evidence and parameter register

### M1 · Relaxation spectrum

[Wang, Gunasekaran and Giacomin, Applied Rheology 11, 312–319 (2001), Tables 1–2 and Figures 2–3](https://doi.org/10.1515/arh-2001-0017) · [Table 2](https://www.degruyterbrill.com/document/doi/10.1515/arh-2001-0017/pdf#page=4)

* **MEASURED** · Reduced-fat Mozzarella matured for six weeks in vacuum packaging at 4 °C. Moisture 52.3%, fat 9.9%, salt 1.44% of cheese by mass, pH 5.25. Small-amplitude parallel-disk shear on slices about 3 mm thick at dimensionless strain amplitude 0.01. The authors report separate spectra at 40 and 60 °C. No temperature interpolation, additive fat phase curve or equivalence to fresh Mozzarella.
* **FITTED** · Each pair in [cheese.py](cheese.py) MODES gives a relaxation modulus Gᵢ (Pa) and time λᵢ (s) from their Table 2. Five arms at 40 °C and six at 60 °C. Fitted time scales range from 0.537 ms to 27.3 s and 0.483 ms to 120 s respectively. No confidence regions or paired raw spectra established here. Treat the modes as a representation of a spectrum. They do not identify independent microscopic structures.
* **ASSAY SETTING** · Use the 0.4 Hz, 0.01 strain comparison reported with Figure 3. Time frequency is f in cycles/s, so angular frequency ω = 2πf in rad/s. The paper also uses ω alongside Hz. Figure 3's comparison and the large-amplitude methods' list of strains are different. Do not infer a common instrument calibration or fill missing raw values.
* **NEGATIVE RESULT** · The authors report that the model based on their small-amplitude spectra overpredicted the Mozzarella loop response by factors of 10 at 40 °C and 20 at 60 °C. These are the authors' experimental comparison factors. The program neither remeasures the loops nor divides the predictions by these factors. Plate slip, preparation, anisotropy, phase and temperature need independent control. An approximately elliptical loop alone cannot establish the correct stress magnitude.

### M2 · Oil separation

[Rowney et al., Journal of Dairy Science (2003), Table 1 and methods](https://doi.org/10.3168/jds.S0022-0302(03)73651-0). Recombined milk, homogenisation at 2.6 MPa, anhydrous milk fat (AMF), its olein or stearin fractions. Three days after manufacture, storage at 4 °C. The free-oil assay heated 9 g shredded curd in a Babcock flask. Exact assay heating history and collection efficiency are not established here. The separate viscosity test used 80 g with 20 min conditioning at 60 °C and an added oil cover. Do not assign those conditions to passive drainage.

| MEASURED, Table 1, n = 2 | Water % | Fat % | Free oil % of fat | Free oil % of cheese | DERIVED product of means % of cheese |
|---|---:|---:|---:|---:|---:|
| AMF | 45.3 | 24.3 | 6.9 | 1.6 | 1.6767 |
| Olein | 46.0 | 23.7 | 7.9 | 1.9 | 1.8723 |
| Stearin | 45.5 | 24.0 | 5.2 | 1.2 | 1.2480 |

An assay-specific oil yield changes with fat fractionation at broadly similar overall fat levels. No uncertainty per mean is inferred from n. For AMF the simple product of means and published whole-cheese share disagree even allowing ±0.05 percentage points of rounding on each printed input. A mean of individual products may differ from a product of means. Without paired records the reason remains unresolved. This experiment does not estimate liquid retention in a skillet. A later model must conserve total fat including free oil and separately measure lipid in exudate, water loss and any added oil.

### M3 · Stretching

[Andrigo et al., Journal of Texture Studies (2025), Table 2](https://doi.org/10.1111/jtxs.70012). Commercial Galbani Cucina Mozzarella heated to approximately 80 °C, cooled to test temperature, double-sided fork assay. A subset of the randomised design used 8 g and 17 mm/s. Four replicates per setting, reported mean ± SD.

| MEASURED temperature | Peak force N | Force after 40 mm N |
|---|---:|---:|
| 60 °C | 3.78 ± 1.75 | 1.083 ± 0.118 |
| 70 °C | 4.81 ± 2.25 | 0.389 ± 0.034 |

The 70/60 °C ratios of means are 1.27 for peak force and 0.36 at 40 mm. Large spread precludes a confident increase in peak force from this comparison. A fork force at a specified displacement includes fixture and geometry effects. It cannot determine an intrinsic rupture stress, a filament count or an extensional viscosity. This cheese is not the M1 specimen. The study's separate modified Schreiber test measures area after oven heating, with changing temperature and moisture. Converting those areas directly to gravity-flow viscosity would conflate several mechanisms.

### M4 · Protein network, moisture and storage

[Low-moisture part-skim Mozzarella, Journal of Dairy Science, DOI 10.3168/jds.2024-25505](https://pubmed.ncbi.nlm.nih.gov/39389300/). The study followed cheese made from 4.2% casein milk with different acidification treatments over 90 days. Citric acid pre-acidification of milk to pH 6.00 reduced insoluble calcium yet initially gave harder cheese. At 30 and 90 days citric-acid treatments showed thinner strands in sensory evaluation. This qualitative evidence argues for separate pH, calcium, hydration and history observations. It supplies no strand failure parameter. The [prior calcium review](../lipids/Rendering-and-cheese.md) also records correlated changes of hydration and composition. Water plasticises the protein-rich continuous phase and alters its concentration. Retained fat can act as a dispersed phase before any oil is measurable outside. Control water-to-protein ratio and distinguish total moisture from water mobility before attributing softening to temperature alone. None of M1–M4 isolates all those mechanisms together.

## Numerical benchmark

Run `python3 -IB research/lipids-ii/cheese.py` from the repository root. The JSON goes to standard output. No external data or graphical dependencies. Results are **DERIVED** from fit coefficients and independently reported assay summaries. No new physical measurements. The shear benchmark uses the linear response associated with M1, without a nonlinear extension to the authors' large-strain model.

    dσᵢ/dt = Gᵢ dγ/dt − σᵢ/λᵢ
    G* = Σ Gᵢ iωλᵢ/(1+iωλᵢ)
    σ(t) = γ₀ [G′ sin(ωt) + G″ cos(ωt)]
    W_cycle = π γ₀² G″

Storage G′ and loss G″ are the real and imaginary parts in Pa. J/m³ equals Pa. In the time solver approximate sine strain by linear segments. For each segment of constant rate v and duration Δt, x = Δt/λᵢ and δ = Gᵢ λᵢ v − σ₀. For 0 ≤ u ≤ x the arm stress is σ₀ + δ(1 − exp(−u)), u measured in units of λᵢ. Let A(x) = x − 1 + exp(−x). Then

    W = v λᵢ [σ₀ x + δ A(x)]
    ΔU = (σ_end² − σ₀²) / (2 Gᵢ)
    D = [σ₀² x + 2σ₀ δ A(x) + δ² (2A(x) − A(2x)/2)] / Gᵢ

D is the direct integral of σ²/(Gᵢ λᵢ) over time. Check W − ΔU − D without a correction term. A Taylor expansion through order ten avoids subtractive cancellation below dimensionless x = 0.05. This numerical switch has no material significance. One zero-start cycle gives the affine offset used to solve the periodic initial condition independently of the harmonic solution. No artificial settling cycles are prescribed.

| DERIVED at 0.4 Hz | G′ kPa | G″ kPa | Stress amplitude Pa | Cycle work J/m³ |
|---|---:|---:|---:|---:|
| 40 °C | 17.864 | 9.241 | 201.12 | 2.90313 |
| 60 °C | 11.587 | 7.787 | 139.61 | 2.44645 |

**Refinement and negative tests.** A 1,024-segment calculation failed the initial 0.01 Pa maximum sampled stress error target at both temperatures (0.01539 and 0.01191 Pa), despite relative work errors below 0.00001. Retain those rows. At 4,096 segments the errors are 0.001216 and 0.000978 Pa with relative work errors under 4 × 10⁻⁷. The solver checks second-order cycle work convergence across eight grids from 32 to 4,096, per-arm passivity, energy balance, periodic stress, zero rate relaxation, amplitude scaling and explicit rejection of unsupported temperatures. No spatial grid or mass transport is involved. The benchmark is isothermal, with dissipation reported as energy density and no thermal feedback. A finite slowest λ forces zero equilibrium shear modulus. That mathematical limit is not evidence of unrestricted gravity flow.

## Discriminating experiments before implementation in a kitchen

1. Use adjacent cuts from each lot, randomised between parallel and sliding plates with matched thermal history, recorded specimen temperature and orientation. Measure composition, pH, soluble and insoluble calcium, storage age, water mobility, free oil and proteolysis. Test two gaps and roughened versus smooth surfaces to diagnose slip. Run amplitude sweeps on fresh specimens. Estimate the linear interval and separate drift during holds from frequency dependence. Reserve one geometry, frequency and lot for prospective testing. Record instrumental uncertainty, specimen scatter and covariance of fitted relaxation modes.
2. Independently measure gravitational slump on a level isothermal surface and at controlled tilt. Repeat at multiple thicknesses. Compare film-covered and open variants, dispensing no oil onto test surfaces. Record area, height, mass, surface and interior temperature, separated oil and aqueous effluent simultaneously. A gravity scale ρgH sin θ on a uniform incline is a load estimate only. Compare to stress-controlled creep and recovery at matched temperature before choosing a yield or flow law.
3. Track grip position, load, interface slip, local cross-section, temperature and extension history at multiple speeds. Use calibrated views with time alignment and segmentation uncertainty. Separate grip detachment from necking and cohesive rupture. Measure released oil independently. Hold out a speed and a second lot before attempting finite-strain transfer. A camera or utensil separation alone cannot supply a material strain field.
