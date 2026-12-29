# The Last Drop · can a front advance without lifting anything?

**Yes, in this synthetic control.** With a finite, unpressurised charge and a vented gap the front advances from 1.000 to 3.520 mm in 15 s. The integrated gauge pressure on the wetted portion is **−0.841 mN** at 15 s. Suction drew the liquid in. The liquid pressure pulls the upper plate down. This observation distinguishes entry from lift.

This is a rigid, horizontal, isothermal slit with an external supply. The seed, charge, springs, gas and two wall treatments are prescribed or independently varied numerical controls. No edible fat, cooker surface, pressure generation by a specimen, normal motion or food safety is qualified. [Evidence and proposed measurements](Protocol.md) · [source register](Evidence.csv) · [calculated records](Reference.csv). AI-assisted research.

## Reproduce

Python 3.9 or later, standard library only. Run from this directory.

```sh
sh test.sh
python3 -IB records.py > my-entry.csv
```

[records.py](records.py) sets the controls, stage durations and numerical resolution. Edit a copy to compare another pressure or dose. The frozen [Slit and Surface inputs](entry.py) are independent of material names. All of this directory can be copied and run offline. The original [Lipids XVI slit](https://github.com/aljoni/gastronomica/tree/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-xvi/evidence) tests prescribed inlet pressure and an abrupt change of surface. This separate study uses uniform walls, which may differ from one another, and retains its no-slip, no-inertia, sharp-front limit. Gas sealing and finite feed replace the unlimited reservoir. The former 82.525 ms butter boundary and chicken safeguards stand.

## Model and units

Width w = 10 mm, length L = 15 mm, gap h = 100 µm, initial wetted length x₀ = 1 mm. The liquid occupies the full cross-section A = wh from inlet to front x. This is **partial length filling**. There are no partially saturated cross-sections or dry solid contacts. The gas beyond x vents to ambient p₀ = 101325 Pa absolute or is trapped **at ambient when x = x₀**. Both gases and liquid stay at prescribed constant temperature. A single liquid has μ = 0.1 Pa s and γ = 0.030 N/m. Each wall has a receding, Young and advancing angle of 65°, 75° and 85° through the liquid. Extra drag ζ = 2 Pa s per wall lumps unresolved contact-line losses. This intentionally reuses one synthetic finish and the order of magnitude of the earlier apparatus. The opposing finish has angles 95°, 105° and 115°. No observed uncertainty or calibration attaches to these choices.

A piston applies signed external pressure P, nominally +100 Pa gauge, along with a linear spring. Define V = 6 µL total, including 1 µL already inside, X = V/A, q = A(X−x) remaining in the feed, K = 5×10¹⁰ Pa/m³. Thus each µL remaining contributes 50 Pa, comparable to the nominal suction. V is a dose, not a flow rate. An ideal piston with hard stops at q = 0 and q = V can move backwards to receive liquid. This excludes air ingestion at exhaustion. We require X < L to avoid guessing what occurs at breakthrough. The code refuses a remaining length of eight or fewer representable spacings at L, guarding against round-off in the area and length formulas. Inventory comparisons are strict. To start exactly exhausted, use seed = total_m3/(width × gap). A separately rounded decimal seed can exceed that value by one representable spacing. A prime contacts the mouth even in the mathematical dry-start limit with x₀ = 0. Under a closed end let u(x) = L−x + Vdead/A and u₀ = u(x₀), so the gas volume is A u. Gauge pressures and the signed driving terms in Pa are

```text
p_feed = P + K q
p_g    = p₀(x−x₀)/u(x)     sealed, otherwise zero
c_j    = γ[cos θ_top,j + cos θ_bottom,j]/h
D_j    = p_feed − p_g + c_j                j = advancing or receding

a = 12 μ/h²          b = 2 ζ/h
(a x + b) dx/dt = D_adv if D_adv > 0, D_rec if D_rec < 0, else 0.
```

The resistance a x + b has units Pa s/m. Motion cannot pass either piston stop. An exhausted dose is distinct from a contact line pinned by hysteresis. There is no reservoir discharge during a hold. When moving, the instantaneous liquid pressure at distance y from the inlet is p_feed − a y dx/dt. Integrating over the wetted upper plate gives w x (p_feed + p_front)/2. CSV pressures and liquid forces are endpoint diagnostics recomputed from this continuous law. The spring force at the exhausted stop need not be transmitted to the fluid. We leave pressure fields blank when its reaction is needed or there is no wetted area. A pinned front inside its admissible pressure interval transmits the source pressure under the zero stop-reaction convention. Gas traction, meniscus line traction, apparatus loads and solid stress are separate. **None of these records gives the net lifting force.**

### What internal supply would require

Measure the connected, deliverable volume, its release pressure against independently varied backpressure, pore pressure, local clearance, both wall conditions and gas venting. A necessary instantaneous entry test at a connected meniscus is p_feed − p_g + c_adv > 0. If the feed cannot replace a new volume, this is insufficient. If the path is closed by direct contact the equation itself is inapplicable. Even unlimited liquid under our vented, passive conditions cannot supply a positive advancing **pressure** force. For monotone advancing motion on the vented segment and an upper bound p_max ≥ 0 on available inlet pressure, the positive integrated pressure contribution cannot exceed w X p_max = V p_max/h. The seeded nominal advance has p_max = 350 Pa and a loose ceiling of 21 mN. A higher opposing force cannot be balanced by this contribution alone. That is a necessary bound at fixed clearance, with no contribution from squeeze, trapped gas, buoyancy, adhesion or solid contact. Internal supply and hydrodynamic separation remain unqualified.

### Numerical accounting

Advance one constant-P interval by a monotone scalar solve. Use end pressures and exact integrated viscous resistance over position,

```text
δ = y − x
δ [a(x+y)/2 + b] = Δt D_j(y)
```

The residual increases with y since its derivative is a y + b + Δt[KA + dp_g/dy]. Bisect between the old position and the stop. When the stop would be crossed, solve for the moving duration ending at the stop and hold for the remainder. A zero seed requires nonzero drag. No movement is manufactured if the root displacement falls below representable spacing. Report that duration separately as sub_ulp_s. Repeated sub-ulp increments may matter over long runs and require a better variable or higher precision. The supplied sealed case also has an independent asymptotic equilibrium check. Reject invalid inventories, signs, pressure domains, unresolved zero resistance and breakthrough geometry. Positive absolute pressure is only a necessary check. No cavitation law is present.

The work budget uses ambient as pressure reference. State functions are the spring energy K q²/2, the reversible isothermal gas work G = A p₀ [u₀ ln(u₀/u) − (x−x₀)] (zero if vented), and the wall free energy −A c_Young x. Atmospheric work has already been subtracted. Gas compression heat is exchanged with a bath. The gas work is a free-energy quantity, not an increase of ideal-gas internal energy. For moving duration τ and increment dV = A δ,

```text
P dV = Δspring + ΔG + Δwall + loss_hys + loss_drag + loss_numerical
loss_hys  = (c_Young − c_j) dV
loss_drag = A [a(x+y)/2 + b] δ²/τ
loss_numerical = K dV²/2 + p_g(y) dV − ΔG
```

The last term is artificial dissipation from end-pressure integration of convex energies. It is **never counted as physical heat**. At zero motion all increments vanish. The check accumulates transferred volume with an independent running subtraction and compares against the geometric inventory at each step. One incompressible phase implies equivalent mass conservation at fixed density. This benchmark has no spatial grid, advected temperature, provenance mixing, unresolved film left behind on recession or dynamic meniscus storage. It excludes evaporation, variable gas mass, tilt, inertia, entrance development, pressure compliance of the plates and changes of wetted perimeter due to interface curvature.

## Comparisons and negative results

Rows use SI. Each case starts afresh except sequence_0–3, whose times and work are **stage increments**. Reference timestep is 5 ms except the two refinement series. moving_s covers resolved motion including the partial step at starvation. The pressures exclude any applied piston stop reaction. Missing pressures are deliberate.

| Condition | x at 2 s (mm) | x at 15 s (mm) | Interpretation |
|---|---:|---:|---|
| Vented | 3.26047 | 6.00000 | Feed exhausted near 9.87 s |
| Trapped air, no dead volume | 1.05499 | 1.05499 | Almost all the dose remains available |
| Trapped air plus 1 mL dead volume | 2.75046 | 3.66579 | Instrument volume alters the response |
| Double viscosity | 2.53835 | 5.54707 | Slower approach to the same vented limit |
| Half gap, same seed volume | 2.73196 | 5.31595 | 12 mm geometric ceiling |
| Double gap, same seed volume | 3.00000 | 3.00000 | Exhaustion early, short ceiling |
| Opposing treatment on both walls, P = 0 | 1.00000 | 1.00000 | Initially 250 Pa, below 253.57 Pa entry threshold |
| Same pair with +10 Pa bias | 1.05870 | 1.12694 | Small displacement sensitive to threshold |
| Only one opposing wall, P = 0 | 2.05946 | 3.60202 | Both interfaces matter |

* A dry, uncharged slit remains dry even with +100 Pa. A dry mouth in contact with the nominal charge reaches 3.09528 mm at 2 s, versus 3.26047 mm with the seed and **same total**. The zero-length limit and the 200 µm gap with a 0.5 mm seed violate long-slit scaling early. Treat these as numerical challenges only.
* After exhaustion, −175 Pa holds 6 mm for 5 s. At −450 Pa it recedes to 2.58089 mm over 20 s and returns 3.41911 µL to the source. Restoring +100 Pa depletes the source again after about 8.74 s. This pressure reversal assumes reversible hydraulic access and no deposited film.
* The sealed advance of only 54.99 µm is smaller than the gap. A storage uncertainty of one gap length corresponds to 0.1 µL here, larger than this calculated increment. That scale comparison is a warning, not an uncertainty estimate. The result is a **failure of straightforward physical interpretation** unless meniscus volume, gas compression, temperature and leakage are measured. A drift of 1 K at 293 K in an initially ambient ideal gas at fixed volume corresponds to about 346 Pa, near the predicted 400 Pa excess pressure. Dissolution can also produce continued motion.
* The effective pressure barrier depends on both angles and the gap. Even a hypothetical 1° common perturbation near 115° changes the nominal threshold by about 9.5 Pa to first order. A 10 Pa control contrast is not strong evidence of entry if those uncertainties are unresolved.

## Verification

[checks.py](checks.py) compares all 58 synthetic records to 13-digit reference rows, checks invalid states, a serialisation round trip of inputs and x with a pressure branch, independent work functions and limiting cases. Frozen input geometry **including the original seed** fixes the trapped gas inventory. Reassigning seed to the restart position would change it. A full restart also needs the current clock, intervention index and cumulative ledgers. No display sample is a certified restart.

* The vented starvation time follows by integrating (a x + b)/D_adv(x) from x₀ to X. This gives **9.86567935 s**. Reducing Δt from 100 to 3.125 ms decreases the error from 48.235 to 1.517 ms and artificial loss from 9.922 to 0.313 nJ. The final position alone is exactly the stop at either resolution.
* For the sealed case a separately coded fourth-order Runge–Kutta solution in mm gives x = **1.05434181 mm at 0.1 s**. Doubling 2048 steps to 4096 changes the position by less than 10⁻¹⁵ m. Reducing the implicit step from 6.25 to 0.1953125 ms lowers the discrepancy from 0.439 to 0.0124 µm. Early numerical damping is material here. At 5 ms the 15 s sealed work record contains about 1.12 nJ of numerical loss versus 9.95 nJ drag. No agreement on terminal position certifies loss accuracy.
* The nominal run suite gave worst stage work residual below 2.5×10⁻¹⁹ J and worst accumulated volume error below 2×10⁻²³ m³. Tests require absolute residuals below 2×10⁻¹⁸ J and 10⁻²¹ m³, with independent per-step limits. Other CSV comparisons use relative 10⁻⁸ and absolute 10⁻²² in column units. The last representable motion time near sealed equilibrium is platform-sensitive and excluded from cross-platform equality. Its position is still checked.
* Additional checks cover the parallel Washburn limit with no spring or line drag, sealed constant-drive equilibrium and swapping top and bottom walls. They provide computational verification only. **No empirical fit, physical validation or real ingredient prediction.**
