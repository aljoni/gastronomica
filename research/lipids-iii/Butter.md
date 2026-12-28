# Butter • what would actually open a drainage path?

Three complementary tests separate **how the network responds**, **how much liquid a mechanical load can expel through an existing path**, and **how heating depends on the spatial pattern of contact**. They use distinct fixtures. A single set of measurements spanning all three was not found. In particular, neither a compression modulus nor a liquid permeability follows from the oscillatory shear measurements. No study below enables an unrestrained pat, foam, a kitchen intervention or a universal collapse setting.

## 1 · Thermal history and an ambiguous mechanical response

### Matched-treatment evidence register

**B1. [Rønholt et al. 2012](https://doi.org/10.1016/j.foodchem.2012.05.087), [author copy, §§2.7, 3.3 and Tables 2–3](https://www.nbi.dk/~kell/publ/2012_FoodChem_Butter_Stine.pdf).** Laboratory butter from fast-cooled cream (65 to 10 °C at 7.5 K/min). Compare baseline with a separate group subjected to repeated 5/20 °C cycling after production. Matched by treatment, no individual paired traces available here. The amplitude sweep covered 0.001–10% in 21 steps with a vane in a temperature-controlled fluted cup. The paper gives three-run means. It reports modulus drops relative to a linear plateau. The numbers below are strains in **percent**, not fractions.

| Treatment | SFC % | Water wt% | Amplitude at 10% loss of G′ | At 50% loss |
|---|---:|---:|---:|---:|
| Fast cooled | 51.74 ± 0.866 | 27.15 ± 0.32 | 0.04% | 1.0% |
| Temperature cycled | 47.47 ± 0.916 | 25.99 ± 0.21 | 0.01% | 0.19% |

The groups share an SFC statistical grouping, yet the 50% loss amplitudes differ by a factor of 5.26. Water, globules and network connectivity may all matter. Table 3 supplies no uncertainty for individual amplitudes beyond its comparison letters. The reported protocol differs between §2.7, figure captions and §3.3 in cycle count, order or the extra 3 h warm hold. The stated 1 rad/s applies to the time sweep. Treat the heating history as a treatment label. Do not infer a kinetic coefficient, assume amplitude-sweep frequency or identify the end temperature from an inconsistent schedule. The water contents also exceed the 17.9 wt% in the catalogue example.

**B2. [Panchal et al. 2021, §§2.1–2.3, Tables 1–3](https://doi.org/10.3390/foods10051140).** Common commercial cream supply. Adjusted to 38 wt% fat with 0.5 wt% additive before churning. 45 °C blend for 1 h, 15–17 h at 10 °C, churned and worked at 10 °C, stored at 5 °C. Two independent replicates per treatment with within-replicate testing. Day-one WPI (whey protein isolate) and MPC (milk protein concentrate) are compared to avoid the control whose data span prior publications. DSC from 5 to 60 °C at 5 K/min yields a **dry-basis enthalpy estimate** of solid fraction. Oscillation used a 5 °C stage, 4 mm gap, abrasive surfaces and 500 Pa stress. The table quotes G′ at **400 rad/s**. These are distinct sample aliquots and observables.

| Additive | Moisture wt% | Peak °C | DSC SFC % | G′ MPa |
|---|---:|---:|---:|---:|
| WPI | 15.17 ± 0.09 | 22.7 ± 0.2 | 38.2 ± 1.5 | 3.96 ± 0.40 |
| MPC | 16.45 ± 1.18 | 22.3 ± 0.1 | 44.7 ± 2.6 | 2.76 ± 0.75 |

Printed spreads retain their original numerical scale. Independent variation within one printed spread leaves MPC at least 2.4 percentage points higher in DSC SFC and WPI at least 0.05 MPa higher in G′. A single non-decreasing function of SFC cannot reproduce all the tabulated means. This rectangle has no confidence coverage. The within-column comparison letters overlap for both comparisons. No statistical separation or causal additive effect is inferred. B1 and B2 also differ in measurement basis, frequency and deformation protocol.

**B3. [Rønholt et al. 2014, §§2–3, Figs. 5, 9, 10](https://doi.org/10.1016/j.foostr.2014.07.001), [author copy](https://www.erda.dk/vgrid/JJKK/pdfs/jjkk_26.pdf).** Churning at 10 versus 22 °C changed solid fraction and droplet size. Cold storage also changed SFC. This did not consistently transfer to changes in G′, G″ or strain at modulus loss. These products support treating temperature, water and processing history as independent descriptors. No hot strength or hydraulic closure is extracted.

### What the amplitude sweep determines

[butter-check.py](butter-check.py) fits two *effective response envelopes* to each B1 treatment. Let a and b denote the ascending strain amplitudes for 10% and 50% modulus loss. Let y be a probe amplitude in the same units. Compute the ratio to each product's own plateau.

    r₁(y) = 1 / [1 + (y/b)^m]         m = ln(9) / ln(b/a)
    r₂(y) = exp[−ln(2) (y/b)^n]       n = ln[ln(2)/(−ln(0.9))] / ln(b/a)

The model forms are interpolation hypotheses. Both pass the two anchors by construction. Probe a cycle of amplitudes 0.04 → 0.10 → 0.19 → 0.10 → 0.04%, staying inside both anchor intervals. A reversible envelope responds to y. An irreversible limiting envelope responds to the running maximum. The two memory assumptions agree on every ascending point of a given envelope. On returning to 0.04%, the cycled sample could recover to 76.18–77.43% or remain at 50% of the plateau. The baseline could recover to 90% or remain at 75.65–76.93%. No independent unloading data were used. A falling in-phase modulus alone cannot identify damage, crystal breakup or recovery time. The benchmark supplies neither an instantaneous stress law nor work per cycle. Inferring dissipation needs the phase relation or full stress–strain loop. These fits are deliberately excluded from the hydraulic computation.

**Next measurement.** Control temperature and frequency, run an ascending and descending sweep on the same sample with specified dwell, repeat at two recovery times, then compare small-amplitude modulus, imaging, droplet coalescence and oil release to a fresh control. Check slip with independent gaps and surfaces. Obtain sister-aliquot SFC and heat histories. Use unloaded controls to distinguish conditioning from disruption by measurement. Keep both failed printed creep transfers in the [previous register](../lipids-ii/Structure.md).

## 2 · Mechanical release under a defined load

[ConfinedDrainage](../../engine/core/src/main/java/org/gastronomica/ConfinedDrainage.java) implements an isothermal small-strain consolidation test. A rigid horizontal sleeve with fixed cross-section contains an incompressible elastic skeleton and connected incompressible oil. A filtered outlet is at x=0. A sealed piston at x=L applies a positive constant compressive stress P at t=0. The outlet is a one-way valve with a measured or imposed drop Vp. The drive is P₀=max(P−Vp,0). Liquid initially carries the whole load. The pressure above min(P,Vp) is u. The idealisation neglects gravity along the axis, lateral pressure variation, frame inertia, crystal change, pore growth and viscous deformation of the skeleton.

This is the incompressible, unit Biot coefficient limit of the [Terzaghi consolidation benchmark](https://mooseframework.inl.gov/modules/porous_flow/tests/poro_elasticity/poro_elasticity_tests.html#terzaghi-consolidation-of-a-drained-medium). The numerical method transfers physics of a test apparatus. It supplies no butter parameters. H is drained constrained modulus, k intrinsic longitudinal permeability, μ dynamic viscosity, ε positive compression and q the discharge velocity towards the outlet. At constant load, force, Darcy transport and liquid volume conservation give

    ε = (P₀−u) / H                    q = (k/μ) ∂u/∂x
    ∂u/∂t = H ∂q/∂x                    u(x,0) = P₀
    u(0,t) = 0                        q(L,t) = 0

Transport uses the reference grid. A cell initially Δx long has current length (1−ε)Δx and connected liquid volume (φ−ε)AΔx. Solid volume is constant. Summing current lengths locates the piston. The receiver integrates the independent outlet flux. Strain must remain below mobile pore volume and within an explicit small-strain applicability limit. The fixture rejects runs whose asymptote could exhaust the supply. The small displacement calculation does not recompute finite-strain permeability, lateral contact or falling gaps. No new connectivity law is assumed.

For an interior face use the harmonic permeability of the two adjacent cells. For the outlet use its half-cell resistance. At each explicit step accumulate face coefficients c = H k Δt/(μ Δx²), doubled for the outlet. Reject any cell with adjacent coefficients summing above one. The pressure increment is the incoming minus outgoing transported volume divided by AΔx/H. Closed interfaces give zero flux.

The independently accumulated hydraulic work on an internal face is its signed transferred volume times the average pressure drop between the two ends of the timestep. Use excess u at the outlet, with the actual valve loss Vp ΔV reported separately. This trapezoidal **work** convention is exact for the discrete quadratic storage change with the computed volume increments. The flux itself is forward Euler. Temporal refinement is still necessary.

    W_load = P A ∑ ε Δx
    E_skeleton = H A ∑ ε² Δx / 2
    W_load = E_skeleton + D_pores + D_valve

The thermostat receives the two dissipations. The receiver is at ambient pressure and receives sensible energy m_out cp (T−Tref) in J. Pressure work has a separate ledger. The donor loses exactly the corresponding mobile inventory in the continuum limit. Support energy cancels because its mass, composition and temperature are fixed. Volume and heat errors are reported independently of the receiver update. There is no heat of melting in this test.

### Parameter register

These hydraulic settings define **hypothetical assays**. No probability law or experimental precision is assigned. They must never be used as fitted butter strength or real pan pressures.

| Quantity | Value and use |
|---|---|
| M, L, A | 0.020 kg, 0.010 m, A=M/(920 L) m² from the catalogue initial density. Constant sleeve area 21.739 cm². |
| T, Tref, cp, ρoil, μ | 20 and 10 °C, 2010 J/(kg K), 900 kg/m³, 0.020 Pa s. Fixed [Lipids II transfer assumptions](../lipids-ii/Transport.md). Atmospheric receiver and thermostatted donor. |
| φ | 0.15 of **initial total volume**. This specifies a 2.934783 g connected charge. It is an independent test input, below the 13.967 g liquid budget implied by the earlier isolated-fat transfer at 20 °C. All other material including any trapped oil remains with the support. |
| P, Vp | 1000 Pa imposed step. Valve at 0, 500 or 1000 Pa. A design contrast between fully driven, partially driven and closed, independent of phase. |
| H | 50, 100 and 200 kPa. Design stress to modulus ratios of at most 2%. This 2% ceiling is a test limit only. No conversion of high-frequency G′ into static H. |
| k | Reference 10⁻¹³ m² gives Hk/μ=5×10⁻⁷ m²/s for H=100 kPa. Characteristic L²μ/(Hk)=200 s. Half, double and quarter permeability are discrimination cases. The two layer-order tests give half the length to each material. |
| Grid and clock | 32 cells and 0.01 s for the main study. 15 s samples over 300 s. Fixed-step and fixed-grid controls separately listed in [ButterStudy.java](ButterStudy.java). |

### Independent numerical results

For uniform k, let λ=(j+½)π, j=0,1,…. Separation of variables gives mean consolidation

    U = H mean(ε)/P₀ = 1 − ∑ 2 exp(−λ² Hkt/(μL²))/λ²    (P₀ > 0).

The discrete sine modes instead have pressure decay factor 1−4HkΔt sin²(λ/(2N))/(μΔx²) and weight 1/[2N²sin²(λ/(2N))]. The auditor checks both, recomputes layered pressure by resistor-matrix powers, reconstructs the deformed centres independently and recomputes mass and energy. At fixed 0.0025 s, maximum absolute U disagreement at the recorded times decreases from 0.004102 at 8 cells to 0.00000928 at 128 cells. Against the continuous-time solution of the **same** 32-cell grid, reducing Δt from 0.05 to 0.00625 s reduces the maximum U error from 0.0001291 to 0.00001614. These tests do not resolve the instantaneous initial outlet singularity.

In the standard 32-cell trial after 300 s the length is 9.9020 mm, collected mass 0.191733 g and remaining mobile mass 2.743050 g. About 3.854 J of sensible heat reaches the receiver. Of 213.04 µJ load work, 104.39 µJ is stored and 108.64 µJ dissipated. Across 399 records the maximum liquid mass residual is below 6×10⁻¹⁸ kg and work residual below 2.2×10⁻¹⁸ J. Four unit tests cover sealed and subthreshold fixtures, finite valve work, immutable continuation, long-time settlement, unstable steps and overcompression refusals.

**Two informative comparisons**

* Lowering k fourfold over the half next to the outlet gives 0.138207 g at 300 s. Reversing the layers gives 0.182331 g despite the same steady hydraulic resistance. Layer order controls transient drainage.
* Standard and degenerate have identical P₀/H and Hk/μ. Halving H, doubling k and raising Vp to 500 Pa preserves **both** displacement and collection histories. Pore pressures and the split between mechanical storage and loss change. A length trace paired with the receiver alone cannot identify all three inputs. Measure the valve curve separately and either internal pressure or independently drained compression response. Vary stress and sleeve length, and hold out an orientation and drive for validation.

A specialist rig would need lateral confinement, temperature control, a blank valve calibration, a filter checked for aqueous passage, a measured displacement and a separately assayed receiver. Verify that expulsion volume agrees with swept volume. Air, compressible support, entrained water, side leakage and blockage each invalidate that equality. Only after independently measuring these properties before and after a known mechanical treatment can changes in accessibility or permeability be assigned to structural damage. An unloaded sample need not have a connected path.

## 3 · The original 20 g challenge and the heat-contact ambiguity

Retain [Lipids I](../lipids/README.md) and its original measured-pair stop at 35 °C, about 83 ms for the previous 90 °C challenge. None of the present steps changes that rule. The heating experiment reuses only the **conditional** [Lipids II tail40](../lipids-ii/Thermal-evidence.md) transfer, 30 to 90 °C, catalogue mass 20 g, L=10 mm, k=0.23 W/(m K), plate 90 °C, insulated sides and top. Consider two confined equal-area 10 g columns with negligible lateral communication. Their contact conductances h₁, h₂ in W/(m² K) always average 200. No thermal properties are inferred from the hydraulic study. The segregated cases are test geometries, not predicted gap areas. Zero conductance is an insulating limit. The comparator uses uniform contact. The code does not claim equivalence between a patch pattern and a particular evolving liquid film.

| h₁ + h₂ | Mean °C at 300 s, 128 cells per column | Remaining crystalline lipid g |
|---|---:|---:|
| 200 + 200 | 61.462 | 0 |
| 150 + 250 | 61.160 | 0 |
| 100 + 300 | 60.053 | 0 |
| 50 + 350 | 57.128 | 0 |
| 0 + 400 | 47.135 | 0.2198 |

At 32 cells the uniform pair reproduces the original conditional 61.454731 °C. At 128 cells the extreme split absorbs about 827.37 J vs 1520.08 J uniformly. A common mean conductance does not preserve the integral heat flux because local conductance covaries with the temperature jump. The extreme contrast requires thermal isolation between regions. This motivates **joint measurement of contact and local temperature** with an independently calibrated lateral conduction model. The 0.01 s step and five-second records investigate sustained heating, not the onset boundary.

## Reproduce

The main runner compiles both the earlier ReleaseStudy helper and ButterStudy against Core. Run ButterStudy with one existing new output directory then run `python3 -IB butter-check.py DIRECTORY > DIRECTORY/butter.json` from this directory. No third-party dependencies. butter-drain.csv contains cumulative ledger and geometry records, butter-profile.csv records the original and moved centre locations, and butter-heat.csv records the separate thermal controls. The JSON holds the fit comparisons, independent error summaries and scenario endpoints. The two clocks are distinct. No calculated damage, released water, shifting contact or pan spreading can be inferred from these output files.
