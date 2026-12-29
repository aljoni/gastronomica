# Under load

**A larger patch can conduct more heat, the same heat per kelvin or less.** The same load distributed over twice the area gives half the mean pressure. If conductance per unit area depends on pressure, the loss of pressure can outweigh the increase in area. Measuring only the load or final temperature leaves a major ambiguity.

This **synthetic contact benchmark** solves deformation, reversible phase change, contact and heat transfer together. It uses an axisymmetric compressible spring bed with a sealed phase-changing inclusion, one bed temperature and one tool temperature. A separate [measured butter challenge and evidence register](Evidence.md) tests a common softening factor on three reserved products. The two investigations share a question, with **no parameter transfer** between them.

## Try the experiment

Open the supplied contact reader offline, or generate a fresh one. Use Python 3.9+ from this directory. No third-party packages are required. Choose new paths.

```sh
python3 -B study.py --check
python3 -B instrument.py Contact.html
python3 -B study.py --csv trial.csv --load 1.25 --exponent 0.25 --step 0.5 --cycle
```

1. In **Calculated contact**, start with the constant load. Compare **Area only** with **Quadratic**. Rewind and play. At the end both beds have the same footprint. Switch the chart between conductance and temperature. Try **Proportional** to suppress the footprint effect on total conductance.
2. Select **Unload, reload and cool**. Use the arrow keys on the timeline around 450, 570 and 1,020 s to compare the states on either side of each intervention. Move the section marker to inspect local pressure. Save both traces in SI units.
3. In **Measured texture**, compare the ratio and product-mean errors. The 30 min hardness result gets better on average but worse on the largest log error. The full evidence and uncertainty notes are in [Evidence.md](Evidence.md).

The [generator](instrument.py) runs the solver for each of eight histories and checks selected states against [results.json](results.json). The [reader](instrument.in) selects recorded states every 10 s plus both sides of events. Curves join samples linearly. Playback uses a separate clock, skips the pre-event sample at equal times and can drop displayed samples on slow devices. No new physics runs during playback. The sections use the calculated parabolic contact and displacement at each record. Orthographic centre cut, ±8 mm crop, vertical magnification **5×**, no smoothing, colour by comparison arm. Tool and bed are cropped. The marker evaluates local pressure directly. The near-surface highlight reports the projected region in contact. Apparent contact at zero load is a single point of zero area.

The CSV option streams all integration steps. `--load` is a nonnegative multiple of the reference load, `--exponent` spans 0 to 2 in this sensitivity study, `--step` is in seconds, `--cycle` enables the three interventions. Defaults are 1, 0.25, 1 s and constant loading. Output grows roughly as 1,800 divided by step. A failed command may leave a partial CSV. Require a zero exit status and a final time of 1,800 s. No file is overwritten.

## What the benchmark computes

A rigid paraboloid presses on an ideal array of independent compressible springs. The stiffness is uniform because the inclusion fraction and temperature are lumped. Compression consumes volume in the compliant bed. No assumption of incompressible fat, physical cavity pressure or free-surface flow is required. The vertical spring force acts per **projected** area. The tool transmits only an axial load. A local gap has no pressure, adhesion or thermal link.

All values below are **synthetic choices** selected for simple scales, a full transition in the test and identifiable limiting cases. There is no statistical uncertainty model.

| Parameter | Value and rationale |
|---|---|
| Tool radius of curvature R, bed radius and depth | 30, 10 and 5 mm. The loaded patch remains within the bed. |
| Reference density and specific heat | 900 kg/m³ and 2,000 J/(kg K). Fixed total mass 1.4137 g and sensible heat capacity C ≈ 2.8274 J/K. |
| Sealed inclusion and latent heat | 10 mass %, 100 kJ/kg of inclusion. Total L ≈ 14.137 J. All liquid remains trapped. No liquid drainage or mass exchange. |
| Transition Ts, Tl | 290 and 300 K unloaded. Smooth equilibrium phase law inside the interval. No hysteresis or nucleation kinetics. |
| Initial bed and tool | 286 and 310 K. Tool heat capacity Cp = 4C enables a finite approach to equilibrium. No ambient heat exchange. |
| Cold foundation K₀ and softening γ | 10⁸ N/m³ and 0.75. Complete transition leaves one quarter of the spring stiffness. A γ = 0 control isolates the effect. |
| Reference dead load F₀ | π R K₀ (0.1 mm)² ≈ 94.248 mN. Initial mean projected pressure 5 kPa. |
| Reference conductance per area h, pressure p₀ and exponent m | 250 W/(m² K), 5 kPa, m ∈ {0, ¼, 1, 2}. The experiments start with the same conductance. The quarter power tests a sublinear response suggested by soft interfaces. Quadratic is a deliberate counterexample. No food calibration. |

Let x be the liquid fraction of the **inclusion** and z = 1 − γx. With central penetration d and radial distance r, the compression is w = max(0, d − r²/(2R)) and the projected pressure is K₀ z w. Radial integration gives

```text
A = 2π R d          F = π R K₀ z d²            elastic energy = F d / 3
G = h A (F/(A p₀))^m        for F > 0,        G = 0 otherwise.
```

The local conductance density on the active disk is h (m+1) [pressure/(2 p₀)]^m. Integration recovers G in W/K. Thus at fixed load, changing A by a factor c changes G by c^(1−m). Fitting one thermal history to a prescribed footprint can hide the pressure law. The effective lost bed volume is π R d². The reference mass stays fixed. The model contains no lateral stress or displacement, inertia, tangential force, yield, rupture, plasticity or heat leak through an intervening film. A liquid inclusion cannot turn the whole matrix into a liquid.

**Coupled equilibrium.** With temperature T, D = 1/Ts − 1/Tl, take reference energy V₀ = π R K₀ d³/3 and Helmholtz potential

```text
Ψ = C [(T−Ts) − T ln(T/Ts)] + L [x(1−T/Ts) + T D x²/2] + z V₀ .
```

Minimise Ψ − Fd at fixed T and force F. Differentiation in d gives the load law. For 0 < x < 1 equilibrium in x gives T = (1 − γV₀/L)/(1/Ts − Dx). The endpoints obey the corresponding one-sided inequalities. Thus load also affects the transition. The slope of the phase derivative after eliminating d is L T D − Fd γ²/(2z²). The solver requires strict positivity even at 270 K and x = 1. It rejects operating states outside 270–330 K, penetration beyond one tenth of the bed depth or contact outside the bed. These are benchmark safeguards. They confer no physical validity on an underlying food.

```text
S = −∂Ψ/∂T = C ln(T/Ts) + L (x/Ts − D x²/2)
E = Ψ + TS = C (T−Ts) + L x + F d/3
dE = T dS + F dd .
```

[bed.py](bed.py) solves for x by bounded monotone inversion with endpoint tests. During a constant-force interval advance B = E − Fd, with dB/dt = G (P−T) for tool temperature P. The tool loses exactly the heat entering the bed. Work on the bed is F Δd. Explicit midpoint uses an equilibrium reconstruction at half time. The thermal limit is Δt max(G) (1/C + 1/Cp) ≤ 0.5. G reaches its extremes at the phase endpoints and the phase transition increases effective dB/dT. Reject any crossing of the tool and bed temperatures, off-equilibrium input, negative entropy production beyond roundoff or invalid state.

The optional cycle unloads at 450 s and reloads to 2.25 F at 570 s. Each change is an ideal quasistatic adiabatic operation with no elapsed heating time. Solve at constant bed entropy. Its external work is the change of E. The force quadrature below independently checks this definition. At 1,020 s a separate external heat intervention resets the tool to 285 K, recording Cp ΔP explicitly. All trials start under their initial dead load. Work before that record is outside the calculation.

## Results

One-second midpoint calculation, constant F₀. Initial G is 4.7124 mW/K. Full transition doubles projected area from 18.850 to 37.699 mm² and lowers mean pressure from 5 to 2.5 kPa.

| m | Final / initial G | Bed at 1,800 s, K | Net heat into bed, J |
|---:|---:|---:|---:|
| 0 | 2 | 304.153306 | 65.4644 |
| ¼ | 1.68179 | 304.086649 | 65.2760 |
| 1 | 1 | 303.481353 | 63.5645 |
| 2 | 0.5 | 301.650271 | 58.3873 |

With γ = 0 the bed remains twice as stiff in the sense of load per indentation at the end of the experiment, area remains 18.850 mm², and the temperature reaches 303.481344 K. The difference from m = 1 with softening is only about 10 µK. Their interface conductance is identical. The small difference follows from thermomechanical coupling, including 9.425 µJ of work under the constant load.

Under the intervention protocol with m = ¼, the liquid fraction is 0.61262 just before unloading. The bed holds at 296.04539 K without heat flow while unloaded. On reload conductance reaches 9.853 mW/K. The inclusion becomes fully liquid and returns to 0.09101 liquid by 1,800 s after cooling. No material has left or returned. Equilibrium is reversible by construction. These results give no kinetics for milk fat.

## Verification and limitations

[study.py](study.py) exercises the following controls, also recorded in [results.json](results.json). Numerical tolerances test implementation, with no claim of physical validation.

* Compared with the exact fixed-phase two-node exponential, the first 1 s test step differs by 1.09×10⁻⁸ K or less. Equal temperature, zero coupling and zero load give stationary solutions.
* The independent time integral uses the cold and hot exponential segments and composite Simpson integration across the transition. With a = 1/Ts − Dx, dT/dx = (T D − Fd γ²/(2Lz²))/a. Integrate [C dT/dx + L a T]/[G(P−T)] against x, eliminating tool temperature by total heat balance. Increasing 128 to 256 panels changes the time by under 0.9 µs for m = ¼. At 8, 4, 2, 1, 0.5 and 0.25 s timesteps, absolute equivalent clock errors at 1,800 s are 150.25, 36.49, 8.38, 2.33, 0.590 and 0.152 ms. This tests one trajectory through both endpoints.
* Independent annular midpoint integration at 295 K, m = ¼, F₀ compares projected area, load, spring energy and conductance with their closed forms. With a grid ending at the active edge, relative conductance error falls from 0.496% at 16 annuli to 0.00110% at 2,048. Sampling over the entire bed instead misses 10.92% of conductance at 16 annuli. Area error stays at +0.124% for **both** 1,024 and 2,048 despite improving load estimates. These are spatial quadrature tests. There is no spatial thermal solver here.
* For loading from zero to F₀ at constant entropy from 295 K, independent trapezoidal work integration in d along a path sampled uniformly in √F differs from ΔE by 7.81 nJ or less at 16 segments and 1.91 pJ or less at 1,024. Over the eight 1 s histories, maximum absolute energy mismatch is below 1.82×10⁻¹¹ J and inclusion mass mismatch below 2.72×10⁻²⁰ kg. Maximum entropy decrease per closed thermal or adiabatic step is below 3.1×10⁻¹⁶ J/K. The external tool reset is excluded from the closed entropy test.
* Ten rejection tests cover invalid softening, empty inclusion, out-of-study exponent, nonconvex equilibrium, negative and excessive loads, invalid temperature, excessive step, off-equilibrium fraction and corrupted energy. Stored numerical comparisons allow absolute 10⁻⁸ or relative 10⁻⁹ across platforms. Tighter invariant checks in the calculation are independent of reference matching.
* `python3 -B study.py` and `python3 -IB texture.py` print the reference documents. The reader stores 12 significant digits. Numerical residuals are recorded before presentation rounding. CSV fields `T, plate_K` are kelvin, `force` N, `d` m, `area` projected m², `pressure_mean` Pa, `K` N/m³, `conductance` W/K, `melt` liquid proportion of the inclusion, `crystal_kg, retained_kg` crystalline and retained liquid masses, `E` J, `S` J/K. `Q_J`, `work_J` and `ext_J` are cumulative signed heat into the bed, work on the bed and external heat into the tool. The combined residual is ΔE + Cp ΔP − work − external heat. At separation the pressure field is zero and the zero mean is a convention for an empty active disk.
* Python 3.9.6, one local run of `--check` took 5.25 s with 17.5 MiB peak resident size. Generating the 344 kB reader took 2.69 s, under 20 MiB. A second generation matched byte for byte locally. Optional `node check.cjs Contact.html` uses an existing Playwright installation with Chromium. Environment variables `PLAYWRIGHT_MODULE` and `CHROMIUM_EXE` can select installed copies. The offline test exercises 13 fields, both sides of unloading, seeking, playback, CSV values, all four measurement comparisons, desktop and 390 px layout.

A real heated material requires independent measurements of contact shape, temperature jumps, response under a load history, liquid escape and recovery. This instrument can test future coupling code against a solvable example. It cannot establish that weighed-down fat follows this spring law, identify how much escapes, or predict free spreading.
