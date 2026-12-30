# When can a speck of liquid obstruct another donor?

> **Correction · 30 December 2026** — The 64 s shutoff belongs to the video comparison. [Original wording](https://github.com/aljoni/gastronomica/blob/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx/receiver/README.md) · [GS-2026-002](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-002)

[Prospective design](Protocol.md) · [Independent Python test](strip.py) · [136 results](Results.csv) · [Checks including failures](Checks.txt)

A very small receiving area turns a very small mass into a substantial liquid depth. The XIX one-step release rule also gives the **lowest contributing source** a veto over all higher sources for the entire step. This can manufacture a large local difference between an empty source and a source with a trace of material. Neither a mass check nor an energy check alone detects the error.

## What this isolates

Use one horizontal receiver with uniform depth and fixed area A. Each elevated source supplies only that receiver. No lateral redistribution, thermal exchange, phase change, mechanical feedback or evolving surface occurs within this trial. The strip represents a single exchange, stripped of the other XIX mechanisms. The chosen heights and small areas are numerical challenges. They are not reconstructed donor conditions from a particular frame or a basis for extrapolating a continuum law to micrometre gaps.

The published [XIX transfer](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/engine/core/src/main/java/org/gastronomica/IslandRig.java#L95-L151) scales all positive demands into a cell by one factor. Its [wall and liquid layer](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/engine/core/src/main/java/org/gastronomica/IslandFilm.java#L264-L288) also limit the outward face conductance by the smaller open area fraction. This separately changes transport with grid alignment.

At 2 mm pitch the first new receiving ring after the initial 20 mm footprint occurs at width 24 mm. In the [XIX audit](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/release) the continued-heating width passes from 23.96152 to 24.00082 mm between 283 and 284 s. The capacity factor binds at 283.00–283.75 s. Direct goes from 23.95753 to 24.02149 mm between 304 and 305 s. It binds at 304.25–304.50 s. The cumulative Continue minus Direct volume changes from −0.11010 to +0.17506 µL over the latter second and later changes sign again. At 360 s the capacity term alone is −0.23928 µL within a net −0.16399 µL difference. This decomposition refers to two computed histories. Removing the term algebraically cannot predict a new history. Both arms here heated for the first 180 s. The Early branch in the video *Into the Frying Pan* switches off at 64 s and belongs to a separate comparison.

## Three treatments of the same head

During a segment let Mᵢ be the initial mass of source i in kg, zᵢ its fixed height in m, mᵢ its remaining mass, h₀ the initial receiver height and h its current height. Define b = ρA in kg/m and K = kρg in 1/(m s). The receiver height rises by 1/b metres per kg delivered. Pressure is ρg times the positive part of zᵢ − h. Mobility coefficient k is a synthetic pressure-response coefficient in 1/(Pa s). See the [inputs](Protocol.md).

**Continuous benchmark.** Consider the limit of separate pressure-driven releases as the holding interval tends to zero. Depth is nondecreasing and each donor stops independently.

    dmᵢ/dt = −K mᵢ max(zᵢ − h, 0)
    h = h₀ + Σ(Mᵢ − mᵢ) / b

For one donor let B = b(z − h₀) > 0 and x be transferred mass. Then x′ = c(M−x)(B−x), where c = k g/A. For a = min(M,B), d = max(M,B), the exact solution starting empty of delivered mass is

    x(t) = a d [1 − exp(−c(d−a)t)] / [d − a exp(−c(d−a)t)].
    At d = a use x(t) = c a² t / (1 + c a t).

For several active donors, define H = h₀ + Σ Mᵢ/b on that active set. Then Y = exp(−K ∫h dt) makes each mᵢ = Mᵢ exp(−Kzᵢt)/Y. Substitution gives Y′ + KH Y = (K/b)Σ Mᵢ exp(−Kzᵢt). Integrating this linear equation gives

    D = exp(KHt) Y = 1 + Σ (Mᵢ/b) [exp(K(H−zᵢ)t) − 1] / (H−zᵢ)
    mᵢ(t) = Mᵢ exp(K(H−zᵢ)t) / D.

Use Kt for the quotient at H = zᵢ. Evaluate with 60 decimal digits. At the first crossing of the lowest active height, solve for the crossing time by bisection, remove those donors, then solve the remaining interval from that state. The code targets this two-source test range.

**XIX-style frozen step, common cap.** For interval Δt, compute each candidate delivery Qᵢ(y) = mᵢ[1 − exp(−K Δt max(zᵢ−y,0))]. Use y = h at entry. Scale all positive demands by min(1, b min(zᵢ−h) / ΣQᵢ), taking the minimum only over positive demands. This is the unit-overlap, full-access specialization with one route per donor. When there is no demand, transfer zero.

**Implicit trial, endpoint head.** Solve b(y−h) = ΣQᵢ(y) by bisection between the initial height and the highest available elevation. The left side increases strictly and the right side is continuous and nonincreasing. The unique crossing varies continuously with inventories. Use the upper floating-point bracket for each delivery and update the receiver with those actual masses. This prevents overfilling relative to each contributing source. It can also suppress early flow from a low source whose height lies below the endpoint. A short timestep or event-aware integration remains necessary.

A transfer qᵢ decreases its source and increases its receiver label by exactly the same computed amount. Potential transferred out of the donors less the receiver’s gain is g Σ qᵢ [zᵢ−(h_before+h_after)/2]. Account for this as mechanical energy dissipated to an external sink. There is no claim that this energy heats the receiving liquid. Source heights stay fixed with no other work term. The initial and final energies are also computed from source masses and column depth. This is a mechanical test only.

## Worked comparison and failures

With A = 0.004 mm² and a 1.5 mm lower elevation, the common capacity is 900 × 4×10⁻⁹ × 0.0015 = 5.4×10⁻⁹ kg, or 5.4 µg. The upper donor alone requests 13.032794 µg. If the lower source is empty, the common cap admits that request. When a trace with just 10⁻¹² of the upper mass is present, the total delivered falls to 5.4 µg. In this one step the difference is **58.57%**. The continuous benchmark changes by less than the trace mass and tends to 11.023741 µg. The endpoint approximation stays continuous but gives 9.691909 µg in the trace limit.

For two equal 22.5 mg donors, after a single 0.25 s interval, all entries below are **micrograms**.

| Area in mm² | Continuous | Common | Endpoint |
|---:|---:|---:|---:|
| 4 | 14.889950 | 14.895084 | 14.884821 |
| 0.04 | 14.393107 | 14.895084 | 13.934255 |
| 0.008 | 12.624181 | 10.800000 | 11.116823 |
| 0.004 | 11.298412 | 5.400000 | 9.691909 |
| 0.002 | 9.513751 | 2.700000 | 7.714234 |

At 0.004 mm² the continuous low donor contributes 0.369798 µg. The single implicit step gives it **zero**, despite a smaller total error than the common scheme. This is why the CSV reports both signed total error and the sum of absolute differences by origin. Signed error = computed minus continuous. At 1,024 steps the implicit scheme recovers 0.369014 µg from that donor.

The prospective test requires each of the last two timestep halvings to reduce the sum of absolute origin errors by at least 1.8. Both schemes pass both one-donor cases. For two donors the common cap gives factors 1.147 and 4.453 at 0.004 mm², then 5.914 and 0.940 at 0.002 mm². **Both fail.** Timing of the capped step relative to the low donor stop matters. The endpoint factors lie between 1.997 and 2.000 for the two-donor cases. These local checks do not prove asymptotic order. At 0.004 mm² the common scheme actually has a slightly smaller absolute total error than the endpoint scheme at 1,024 steps. No unconditional ranking follows.

Across 136 rows, the largest mass or origin discrepancy was below 8.46×10⁻²⁰ kg and the largest potential ledger residual below 7.34×10⁻²¹ J. Independent 32,768-step fourth-order Runge–Kutta integration of the two-source problems matched the event solution within 4.69×10⁻²⁰ kg per origin. Other checks include the one-source exact limit, same-law replay, in-memory JSON continuation with the same plan, symmetry of donor order, splitting the domain into equivalent parallel half-strips and invalid input refusal. Varying A here changes real receiving capacity in the test problem. It does not demonstrate spatial convergence.

**Scope.** The trace discontinuity and irregular approach to the time limit make a numerical mechanism credible. No calculation here assigns the actual XIX ordering to this defect or establishes a preferred release law for real fats. A follow-up should hold capture width fixed in physical units, vary mesh alignment, resolve shutoff and swept areas within the step, and separate cell aperture effects from source-head effects. Avoid replacing the full solver with the one-step implicit law on this evidence.

## Reproduce

Python 3.9 or newer, standard library only. Run from this directory, using a fresh scratch destination. The test reads no saved answers. FAIL lines identify retained order failures under the prospective criterion. A violated conservation, refusal or benchmark check terminates execution.

```sh
out=$(mktemp -d)
python3 -IB strip.py > "$out/Results.csv" 2> "$out/Checks.txt"
cmp Results.csv "$out/Results.csv"
cmp Checks.txt "$out/Checks.txt"
```

The CSV and check text matched byte for byte under Python 3.9.6 and 3.15.2 on the same machine. Investigate rounding differences on other platforms before interpreting scientific changes. This sub-study was prepared with AI assistance. It provides numerical scrutiny of a synthetic model, with no physical validation.
