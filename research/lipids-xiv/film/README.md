# Into the Pan · inclined liquid layer

**A layer can lose mobility where it has travelled.** This synthetic test separates that possibility from evidence about crystal networks in a culinary fat. A second calculation holds all received material liquid even when cold. The sharp transition in the first calculation models a different effective receiving material. It preserves labels and incoming liquid enthalpy when the donor uses a distributed melting spectrum. It discards the donor's transition spectrum. This distinction matters whenever the receiving layer is cooled or reheated.

## Reproduction

From the repository root with JDK 21, a POSIX shell and Python 3.9+, run

```sh
sh research/lipids-xiv/film/test.sh pan-new-run extended
```

Use a fresh output directory. Omit `extended` for up to 160². The script compiles the Core [PanFilm](../../../engine/core/src/main/java/org/gastronomica/PanFilm.java), its preserved XIII control and [independent checks](PanCheck.java). It stops and resumes a mixed-phase calculation in two JVMs. Then it reconstructs the original rejected formula in the output directory with [pilot.py](pilot.py), verifies its source digest and reruns the wave checks with separate classes. No libraries or external data needed. [Initial questions](Plan.md) and [wave design](WavePlan.md) preceded the results. The assertions in the wave tests are retrospective regression guards.

## Physical assumptions and parameter register

All entries below are synthetic choices or computational limits. No measured fat properties, fitted contact law or experimentally quantified uncertainty enter these calculations.

| Quantity | Value and purpose |
|---|---|
| Domain | Square sealed at x = 20…60 mm, y = −10…30 mm, base z = 0. Optional fixed no-flux square x = 40…50 mm, y = 0…10 mm. Positive z normal upwards. |
| Mesh | Square columns of side Δ = 40 mm / m. Number across m is a multiple of four so obstacle faces coincide with mesh faces. Reject total depth above 10 mm. This bound does not ensure a shallow layer. |
| Gravity | Components (aₓ, aᵧ, −gₙ), magnitude 9.81 m/s², tangential norm at most 1 m/s². Quasistatic changes only. |
| Density and flow | 900 kg/m³ in both phases, Newtonian liquid at 1 Pa·s, stationary bonded solid base, no velocity slip, shear-free top. |
| Thermal | Heat capacity 1000 J/(kg K), base conductance 100 W/(m² K) per occupied cell area, prescribed plate temperature per split in 10…55 °C. Incoming liquid enthalpy corresponds to 0…100 °C. |
| Single-transition alternative | 20 °C equilibrium transition, latent heat 75 kJ/kg. Equal density removes volume change on phase transfer. Held-liquid alternative keeps the same liquid enthalpy datum. |

The approximation is a slow viscous gravity current with a single height per column, following the long-wave balance of [Huppert, JFM (1982)](https://doi.org/10.1017/S0022112082001797). It cannot resolve steep slopes near a port, overhangs, fingering by capillarity, a contact angle, partial wetting, particles, bulk momentum, pressure feedback on the donor or detachment. [Huppert's incline experiments](https://www.nature.com/articles/300427a0) motivate an instability test once surface tension and contact lines are represented. A three-dimensional picture of these columns is still a depth-integrated calculation.

### Transport and mechanical energy

Let h be the **total** depth with mobile depth l above the stationary deposit. Depth-integrated volume flux per unit width is

```
q = ρ l³ (a − gₙ ∇h) / (3 μ)                     [m²/s]
φ = gₙ h − aₓ x − aᵧ y                           [J/kg]
U = Σ mᵢ (gₙ hᵢ / 2 − aₓ xᵢ − aᵧ yᵢ)            [J]
```

Each interior face points from higher to lower φ. For donor i, recipient j and oriented tangential acceleration a along the face normal, define

```
D = gₙ(hᵢ − hⱼ) + a Δ
u = lᵢ
v = min(u, max(0, u − (hᵢ − hⱼ)))
S = (u + v)(u² + v²)/4
F = gₙ(hᵢ − hⱼ) S + a Δ u³    if a > 0 and hᵢ > hⱼ
    D S                         otherwise
δm = Δt ρ² F / (3 μ)            [kg]
```

The overlap in S is referenced to the donor's frozen bed. A dry donor or a zero drop transfers nothing. On a level plate without a bed this reproduces the XIII fourth-power flux. The new downhill rule uses the upstream mobility for the advective term. The total flux still vanishes at hydrostatic balance. Every transfer moves both labels in donor liquid proportions and carries liquid specific enthalpy. Within a column each phase is well mixed. There is numerical mixing between columns.

For maximum total height H use Δt ρ H² (gₙ H + 3 Δ max(|aₓ|,|aᵧ|))/(3 μ Δ²) ≤ 0.2. Since F ≤ D u³ each outgoing face consumes at most 20% of donor liquid. Four faces leave a positive reserve. Subnormal mass transfer trials below the smallest positive normal binary64 mass remain in the donor with their energy, and a counter records these trials. No arbitrary visible-depth cutoff drains the numerical tail.

The change of potential at fixed orientation follows exactly from its quadratic dependence on column mass. For signed net column increments Δmᵢ the dissipation is

```
−ΔU = Σ faces δm D − gₙ Σ cells (Δmᵢ)² / (2 ρ Δ²).
```

The squared net increments sum to at most eight times the sum of squared face transfers by Cauchy–Schwarz. The timestep gives δm / D ≤ 0.2 ρ Δ² / gₙ, so the quadratic correction consumes at most 80% of the linear term. The mechanical loss goes to an unresolved bath. It never enters the thermal ledger again. Reorientation work equals the change in U at fixed inventories about (0,0,0). Incoming parcels add the exact difference of the column potentials at fixed orientation. These conventions give **U + loss = filling work + reorientation work** for an initially dry layer. Filling work may be negative. A coupled caller must account for the sending-side potential separately.

### Cooling, remelting and source memory

Liquid enthalpy is 60,000 + 1000 T J/kg and stationary solid enthalpy is 1000 (T − 15) J/kg using T in °C. At 20 °C these differ by 75,000 J/kg. Equilibrium exchanges each origin proportionally from the donor phase only. Newly added liquid therefore cannot relabel a stationary deposit by simple advection.

After explicit advection each nonempty column first equilibrates, exchanges heat with the support, then equilibrates again. Write w = specific enthalpy / 1000 − 5 in kelvin. The equilibrium offset T − 20 equals w below 0, zero over [0,75], and w − 75 above 75. Integrate dw/dτ = Tplate − T with τ = 100 Δ² t / (1000 mᵢ). Each sensible interval is exponential, each latent interval linear. A single thermal update can cross both ends. The held-liquid variant uses the liquid exponential throughout. Heat from the support equals the enthalpy increment in this substep. A finite-capacity caller must debit the support once. There is no lateral diffusion, vertical gradient, air exchange, temperature dependence of viscosity, supercooling, crystal kinetics or hysteresis. The fixed conductance gives a very short thermal relaxation time in tiny precursor cells. Phase amounts can converge differently from footprint.

How serious is the missing contact physics? [De Ruiter et al., Physical Review Fluids 2, 043602 (2017), §§II–III](https://ris.utwente.nl/ws/files/29527863/PhysRevFluids.2.043602.pdf) studied hexadecane at 28 °C, freezing point 18 °C, lowered by needle onto copper or glass under dry nitrogen. Initial radii were 725 ± 8 and 834 ± 17 µm respectively. Imaging at 10–20 kfps showed arrest on cold substrates **before** bulk solidification. The authors fitted a kinetic coefficient using the same spreading data. Bond number was below one and gravity negligible in those tests. Those measurements help reject a universal bulk-freezing explanation for contact-line arrest. They cannot validate this gravity-only current or supply parameters for butter. Measure plate and film temperature, front radius, solid fraction and thickness independently through both cooling and reheat. Vary substrate conductivity and hold out a substrate and tilt history before assessing a wetting or kinetic closure.

## Numerical findings

* The tilted equilibrium plane with obstacle drifted at most 2.17 × 10⁻¹⁹ m over 10 s. The level XIII comparison at 24² over 8 s gave 4.31 × 10⁻²¹ kg total and 5.48 × 10⁻²¹ kg origin-0 L1 differences. The latter calculation counted 88,957 subnormal transfer attempts. Counting every positive-depth cell as measured coverage is untenable.
* Reversing (0.6,−0.6) m/s² after 16 s changed mean x at 40 s from 37.145 to 36.339 mm. With the baffle those values were 37.066 and 36.296 mm. Reflected-grid discrepancies were below 6 × 10⁻²⁰ m. This checks a grid symmetry only.
* A 0.5 mm uniform layer, initially 30 °C, cooled to 15 °C on a 10 °C plate in 39.988325 s. Analytically the sensible intervals each require 4.5 ln 2 s, the latent hold 33.75 s. Half the latent release was 27 J. A 40 °C plate restored 30 °C in 20.998308 s. Round-trip heat residual was 4.3 × 10⁻¹⁴ J. The held-liquid control instead reached 10.00277 °C on the cold leg.
* Fixed-grid time refinement against an independently written one-dimensional RK4 method of lines gives maximum errors 0.54443, 0.13326, 0.03314 and 0.00828 µm after 4 s at 8, 32, 128 and 512 steps. This verifies first-order time convergence at fixed 8² resolution. RK4 at 256 versus 512 steps differed below 10⁻¹⁶ m.
* A 40², 400 s interrupted run with two labels, obstacle, opposite tilts and a cold interval restarted at 200 s with 41.738% mobile. Final restart bytes matched across fresh JVMs. The 64,116 byte intermediate file had SHA-256 `d3240ccfc3dcfad8b59b6ace098fc0f29f3a64b98d9f8adfb59f543e446bd111`. A complete checkpoint stores four label-phase masses and enthalpy per column, flags, tilt, ledgers and counters with a version and integrity digest. Scientific continuation also needs the caller's intervention schedule and coupled systems. Corruption, blocked additions, invalid inputs, interrupted steps and overflow were tested. The last two roll back a whole film step.

### A useful failure on the incline

[Wave design](WavePlan.md) gives the travelling profile and label solution. Speed is 2.7 µm/s, time 1111.11 s. For h/H = tanh w the implicit profile w − tanh w = (front − x) a/(gₙ H) gives q/h = c. Thus a depth-averaged label boundary translates without dispersion. The numerical inlet is sealed. Only cells wholly inside the downstream comparison window are used. At 20² the start rounds inwards by 1 mm. Metrics below use the 20 mm initial front. Relative L1 denominators are the **respective** exact masses in the window. The tip label starts within 2 mm of the front. Positive and 10% contours use the far edge of the last qualifying cell.

| Cells across | Depth L1 | Tip L1 | Back L1 | Positive lead mm | 10% lead mm | Mass beyond front / window |
|---:|---:|---:|---:|---:|---:|---:|
|20|6.03%|45.58%|17.89%|11|1|0.50%|
|40|4.35%|80.48%|21.84%|5|1|2.07%|
|80|2.09%|57.94%|15.77%|2.5|0.5|1.00%|
|160|1.26%|41.21%|11.29%|1.25|0.25|0.47%|
|320|0.674%|29.21%|8.05%|0.625|0.125|0.210%|

The extra upstream length with the 30 mm initial front changes the 320² depth discrepancy to 0.648%, with the same 29.21% tip discrepancy to two decimals. The finite-wall effect remains part of the comparison. Front alignment and sharp label boundaries make the coarse errors nonmonotonic. Depth accuracy gives little assurance about **who** reached a particular location.

The rejected pilot applied F = D S to every face. For fully liquid downhill flow its derivative with respect to downstream height just below equal depths is 1.5 h² a Δ − gₙ h³, positive on some coarse meshes. This creates a spurious crest even though total energy decreases. At 40² the crest was 12.92% above H. At exactly 512 matched steps it was still 11.31% above H, while the revised maximum was 0.9951 H. The revision trades some fine-grid accuracy for the improved coarse behaviour. At 320² the pilot actually had lower depth and tip errors (0.235% and 27.04%) and less material beyond the front (0.0208%). Neither scheme resolves a physical contact line.

An extended local run on Apple M2 Max with OpenJDK 21.0.13.1 took 31.74 s including compilation and both schemes. Peak child RSS reported by getrusage was 146,276,352 bytes. The revised 320² wave at 20 mm took 6.32 s for initialisation, 1,402 internal steps and inspection. The film's array storage is 120 bytes per cell before object headers plus 40 bytes per cell and 116 fixed bytes for a restart. No playback or drawing enters these measurements.
