# What cooling remembers

In the [earlier draw](../../lipids-viii/phase/README.md) two withdrawals of the same mass could be thermally indistinguishable on further heating. Could calorimetry on the **way back** help? Yes within a restricted family of hypotheses, provided we also constrain the return law.

[![Two cooling cycles](../plates/Return.jpg)](../plates/Return.png)

## First experiment · impose temperature

Use a 20 g proxy for anhydrous milk fat (A). Prepare the 20 °C point by reversible conversion from 10 °C. Remove 3 g at 20 °C from the initially liquid base, from the 10–20 °C band, or proportionally from all liquid. Compare **the same retained mass, 17 g**. Step 35 → 10 → 35 → 10 °C, holding for 100 s at each point. In an ideal temperature clamp the external controller supplies or removes the full enthalpy difference, including sensible jumps. The [reference](reference.json) gives liquid grams and the positive magnitude of heat extracted during the first cooling.

| Cooling rule | Draw from base | Draw from first band | Draw from pool | Selective contrast |
|---|---:|---:|---:|---:|
| No return | 16.954 g · 850.00 J | 16.954 g · 850.00 J | 16.954 g · 850.00 J | 0 J |
| Reversible limit | 8.520 g · 1457.95 J | 11.520 g · 1234.97 J | 9.513 g · 1384.13 J | 222.98 J |
| Finite rate | 12.138 g · 1186.19 J | 13.341 g · 1096.78 J | 12.536 g · 1156.58 J | 89.40 J |

Under the reversible rule, **both selective withdrawals require 694.145 J on the first reheat**. The second draw carries 222.978 J more excess out of the cell. On cooling, that much less excess can be returned. The no-return control makes these withdrawals indistinguishable by the same cooling measurement. Suppressing crystallisation and fitting the draw to one heat measurement would conflate source and kinetics. The kinetic repeat changes the base-draw endpoint slightly (12.138213 → 12.138225 g). An identical endpoint temperature need not restore an earlier state.

## Model and parameter register

[PhaseCell](../../../engine/core/src/main/java/org/gastronomica/PhaseCell.java) is an immutable, zero-dimensional research operator. Each identified band carries its current solid s and liquid x in kg. The total m = s + x decreases only by transfer. Within the cell all bands share T. An exported packet is a separate set of bands at T, with the same identities and energy convention. Its mass and energy remain isolated in these trials. The draw requests exact per-band amounts d ≤ x. A wholly emptied cell, an empty transfer, an unrepresentable debit, non-finite inputs and a failed energy bracket are refused. A new programme can branch directly from an immutable state. Never initialise the residue by reapplying the original whole-charge curve.

* H = Σ [m c (T − 10 °C) + x L] in J. Thus removing d carries d[c(T − 10 °C) + L]. Only changes in x at fixed inventory can release or absorb latent energy. Sensible and transition terms are counted once. The reference for the locked initial liquid assigns no excess. This datum does not specify absolute enthalpies for a subsequent model.
* A = AMF, B = AMF41. Inputs from [Gerlei et al. (2024)](https://doi.org/10.3390/foods13203305), Tables 3–4. [Data with reported spreads](../../lipids-viii/phase/material.csv) and [conditioning and prior conflicts](../../lipids-viii/phase/README.md). Indirect p-NMR fraction S is an assumed solid mass proxy. DSC remaining fraction D gives a separate energy proxy under a different conditioning protocol. Reported H scales 61.96 ± 2.51 and 76.14 ± 1.36 J/g, respectively. Between adjacent landmarks at 10, 20, 30, 35 °C, allocate initial mass M ΔS uniformly over n midpoint thresholds θ. Use L = 1000 H ΔD/ΔS J/kg converted. These bands are numerical quadrature, with no chemical species assignment. Lock the initial liquid and the high-temperature solid tail. No extrapolation of those inventories.
* The reversible control converts all surviving band mass to liquid above θ and solid below it. At a tie keep the previous state. The one-way control permits only the forward conversion. The finite-rate sensitivity defines u = a max(T−θ,0), v = b max(θ−δ−T,0), dx/dt = u s − v x. Only one direction is active. At imposed temperature advance the donor exactly by fraction 1−exp[−(u+v)Δt]. In a bath step use the implicit fraction z/(1+z), z = (u+v)Δt. These nonnegative updates require no phase clipping.
* **Synthetic settings.** a = 0.010, b = 0.002 in (K s)⁻¹, δ = 2 K. At a 5 K excess driving difference these give time scales 20 and 100 s to exercise both fast and incomplete response in a 120 s segment. The switches b = 0, b = 0.008 and δ = 0 are separate sensitivities. These choices deliberately span partial conversion. They have no confidence intervals or empirically estimated nucleation, morphology or polymorphic kinetics. The hysteresis gap is phenomenological. There is no complete free-energy or entropy model. A rate tending to infinity with nonzero lag still differs from reversible equilibrium.
* In the second test solve H′−H = Q + GΔt(Tbath−T′) by bisection on [10,35] °C using the implicit band update at T′. The balance is continuous and strictly increasing from positive sensible capacity, nondecreasing liquid response and G ≥ 0. Check endpoints and current state exactly. Reject unbracketed input. Report the residual using the independently accumulated state enthalpy. Q = 0 in the bath trials. c = 2000 J/(kg K) is the existing rounded constant proxy. G = 1 W/K gives a 40 s initial sensible time constant, a test scale only. No pressure work or heat of mixing.
* **Two identified populations**, A = 14 g and B = 6 g at 10 °C. Thermal contact only, without assuming a homogeneous molecular blend. A pooled draw uses the same fractional removal from every liquid band. An origin-restricted draw brackets highly selective access. These are controlled interventions. No mechanism chooses escape. The [previous blend discrepancy](../../lipids-viii/phase/challenge.json) already challenges a simple additive solid-fraction rule. A practical mixture model would need local composition, exchange rates and phase diagrams tested after separation and thermal cycling. No inter-lot co-crystallisation, ideal solution, segregation rate, hydrodynamic mobility or real mixing law follows.

## Second experiment · finite thermal contact

Set the bath to 35, 10, 35 and 10 °C for four consecutive 120 s intervals. Withdraw 3 g proportionally from pooled liquid at 90 s, then 1 g from B only at 330 s. The outgoing bath applies until its interval ends. Withdraw after the heat step. The first packet contains 2.29922 g from A at the reference resolution. The second draw cannot recover that mass. All four calculations end with 16 g.

| Return assumption | Final °C | Liquid A (g) | Liquid B (g) | Excess (J) |
|---|---:|---:|---:|---:|
| Nominal finite rate | 12.197 | 9.794 | 2.078 | 276.26 |
| Freeze disabled | 10.558 | 11.377 | 3.027 | 475.10 |
| No lag | 12.416 | 9.386 | 1.933 | 238.12 |
| Fourfold freeze coefficient | 12.378 | 9.029 | 1.760 | 198.69 |

The finite-rate case finishes 1.638 K warmer than the freeze-disabled control. Despite returning more material to the solid inventory, the faster case ends cooler than the zero-lag case. Release timing matters because the bath also takes heat away.

**Convergence.** At 0.25 s steps the maximum temperature discrepancy at matching 2 s records versus 256 thresholds per interval falls from 0.526 K for one threshold to 0.0000533 K for 64. The field called `space` in the JSON denotes **threshold quadrature**, with no spatial mesh here. At 32 thresholds, comparing 1, 0.25 and 0.03125 s to 0.015625 s steps gives 0.114, 0.0274 and 0.00184 K respectively. Timestep error dominates. The corresponding max errors in A liquid at 0.25 s and 64 thresholds in their separate sweeps are 0.00380 and 0.0000284 g. These are differences from finite references, not physical uncertainty. Numerical ledger error across the family stayed below 3.6 × 10⁻¹¹ J. A second implementation in grams uses analytic derivatives and Newton iteration. Across 964 common records it agrees within 2.1 × 10⁻¹² K and 7.3 × 10⁻¹¹ J net heat. See [audit](audit.py), [independent calculation](newton.py) and [tests](../../../engine/core/src/test/java/org/gastronomica/PhaseCellTest.java).

## Reproduce

From this folder with JDK 21 and Python 3.9+, select fresh absolute paths. The optional plate needs NumPy, Pillow and a supported system font set.

~~~sh
o="$PWD/thermogram"
sh run.sh "$o"
python3 -IB newton.py "$o/data/bath.csv"
python3 -IB plate.py "$o/data" "$o/Return"
java -Xmx256m -cp "$o" Cycles ../../lipids-viii/phase/material.csv "$o/change" 96 8 2
python3 -IB view.py "$o/change" "$o/Alternative.html"
~~~

The last two commands change thresholds per interval, steps per second and first-experiment withdrawal (0 < g ≤ 5.7). The two-lot draws stay at 3 and 1 g. The full convergence suite and independent verifier apply only to the reference inputs. Output size for the two recorded A fields scales with 2 × 241 × 3n rows. Computation scales approximately with n times steps per second for a fixed root tolerance. The example page uses recorded histories, plays and seeks without solving, compares two cases, and exports the displayed pair as CSV. Keep the credits alongside for offline reading.

**Plate encoding.** Vertical position is the band threshold, horizontal position is recorded time. Equal intervals of threshold temperature occupy equal height, not equal mass. Per-band liquid share of the surviving A population runs from indigo at zero through teal and gold to coral at unity. The reference overlay is a piecewise line connecting actual 2 s temperature records, with no interpolation of the stored states. The two panels use nearest-band colour samples with final antialiasing, no camera or lighting simulation. The locked base and tail are omitted from the coloured field. Liquid grams include the base. Excess energy includes both origins. Dashed marks are imposed draws. This is a numerical spectrum, not an image of crystals.
