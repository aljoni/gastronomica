# Lipids VI · Can the apparatus distinguish what drove the flow?

**A receiver gauge can miss an entire family of alternatives.** In this experiment, the primary pressure between two alternatives differed by up to 119 Pa, yet the cumulative catch and the receiver pressure traces agreed to roundoff. A calibrated change of outlet resistance distinguished them. The scale of that resistance matters even when the resulting assay looks identical.

The following are predictions and analytical controls for two deliberately simple hydraulic fixtures. The [evidence and protocol](Evidence.md) distinguish external measurements from this study. No fitted pressure law, treatment effect or measured animal response is claimed.

Run from the research/lipids-vi directory with Python 3.9+ and the standard library.

~~~sh
python3 -IB pressure/run.py /absolute/new-directory
~~~

The command refuses a pre-existing output directory. It writes seven tables or receipts. A failed command can leave a partial folder. Use the final audit.json and the successful process status together, then verify the outer study manifest.

## 1 · A compliant source, finite receiver and cup

[stores.py](stores.py) treats one connected liquid in two isothermal chambers. Excess volumes x and y are measured above the unloaded contents. Pressures p = x/Cs and q = y/Cr share the cup's zero gauge datum. Cumulative collection is z. For inlet volume rate I, path conductance G and effective outlet conductance Hₑ,

    J = G(p − q)              F = Hₑ q
    x′ = I − J                y′ = J − F              z′ = F
    U = x²/(2Cs) + y²/(2Cr)
    U′ = p I − G(p − q)² − Hₑ q²

Admit two known volumes as ideal instantaneous pulses. Each adds Δx(x + Δx/2)/Cs joules, with x the pre-pulse excess. A step in outlet resistance does no work in this idealisation. The pressure-driven return path is reversible in direction. Both resistors dissipate energy to an external thermostat. There is no thermal, phase-change or gravitational model. A fixed intrinsic density converts each conserved volume to mass.

Between pulses take a = G/Cs, c = G/Cr and b = Hₑ/Cr, all in s⁻¹. The positive decay rates solve λ² − Sλ + D = 0 with S = a + b + c and D = ab. A closed outlet gives one zero rate. Evaluate the two exponential modes and analytically integrate the flow and squared pressure drops, including the cross term. Explicit integration of z and dissipation leaves both balances available for checking. This pressure law applies only to nonnegative excess and positive compliance. All tested states remained in that domain.

**Pressure scale.** Halve both compliances and both conductances. Pressures double. Flux, excess volumes and all catches remain unchanged for each known *relative* outlet programme. This is the linear counterpart of the [Lipids V scaling result](../../lipids-v/README.md). A change in the timing or size of a known input pulse cannot alone resolve it.

**A second ambiguity.** At fixed open outlet, the Laplace transform of F divided by that of I, starting unloaded, is D/(s² + Ss + D). The full catch yields only S and D in the ideal continuous limit. Recording q as well can identify H because F = Hq. Even then, choose any positive a with c = S − a − D/a > 0. Set b = D/a, Cr = H/b, G = c Cr, Cs = G/a. Every member has the same F and q. The shape alternative exchanges a and b while preserving c and H. Its receiver stores up to 0.477 mL more than the reference without a detectable change in q.

In contrast, p/I in the transform domain has numerator (s + b + c)/Cs over the same quadratic. With known input, the jump fixes Cs, the zero fixes b+c, and S and D give a then b. The zero cannot cancel a pole because c > 0. This assumes calibrated, time-resolved measurements and a linear, reproducible apparatus.

### Which changes break the ambiguity?

Compare two experiments started independently. At open outlet H, estimate S₀, D₀. On the second run insert a calibrated series resistance R, so H₁ = H/(1 + RH). Obtain S₁, D₁. Then

    r = D₁ / D₀                   H = (1/r − 1)/R
    b = (S₀ − S₁)/(1 − r)       a = D₀/b               c = S₀ − a − b
    Cr = H/b                       G = c Cr              Cs = G/a

This exact inverse assumes a common source, receiver, path and outlet across runs and 0 < r < 1. With known relative restriction only, r is already prescribed and H remains free. If R is also unknown, scaling R by two preserves the pressure-scale ambiguity. The inverse check uses exact transfer coefficients supplied by the harness. For noisy cup data use an integrated forward fit, avoiding numerical differentiation.

Maximum absolute differences from the reference cumulative catch over the 2 s samples, in mL, from ambiguity.csv follow.

| Outlet in each run | Scale alternative | Shape alternative |
|---|---:|---:|
| Open | 0 | < 2 × 10⁻¹⁴ |
| Closed 30 to 60 s | 0 | 0.09331 |
| Relative quarter | 0 | 0.36888 |
| Calibrated series | 0.61191 | 0.36888 |

Both quarter and series impose exactly the same conductance for the reference. They encode different experimental knowledge when testing the alternatives.

**Driving mechanism.** If p = (V − Vrelaxed)/Cs, pressure responds to dV − dVrelaxed. In drive.csv, a 10 mL starting charge receives 0%, 50% or 100% of the nominal injection. A simultaneous imposed decrease in relaxed volume supplies the remaining drive. The total work is about 1.647 mJ in all three cases. All exhibit the same pressures and catch at the temporarily closed outlet, but the primary liquid remaining at 180 s is 5.551, 7.801 or 10.051 mL. Even perfect pressure and flux measurements cannot separate these drives without an independent input ledger, stock measurement or observation of boundary motion. This equivalence depends on conductances independent of stock and geometry. It gives no evidence that a tissue contracts in this manner.

## 2 · Practical discrimination under assumed measurement error

[design.py](design.py) differentiates the *sampled* outputs by central finite differences in log parameters. Input volumes and times are assumed known exactly. A channel has covariance σ²(I + γ²11ᵀ) with independent channels and runs. Inverse square-root weighting divides each residual by σ and scales the mean component by 1/√(1+nγ²). A common offset cannot be averaged away like independent noise. The calibrated R case adds an independent log-R reading.

Column-pivoted QR with reorthogonalisation estimates rank at a relative diagonal threshold of 10⁻⁷. At full rank, row norms of the triangular inverse in original parameter order estimate linearised standard deviations. Repeating with log perturbations 10⁻⁵ and 5 × 10⁻⁵ preserved every rank and changed all nonblank estimates by less than 2 × 10⁻⁷ relative. The rank calculation checks the local design. The algebra above gives structural claims. These are planning estimates, with no empirical fit, nonlinear confidence intervals or measured detection limits.

| Observations | Rank | Largest log SD of four fixture parameters, 2 s fine | 30 s coarse |
|---|---:|---:|---:|
| Open cup | 2/4 | — | — |
| Open cup and receiver pressure | 3/4 | — | — |
| Open cup and receiver stock | 3/4 | — | — |
| Open cup and primary pressure | 4/4 | 0.040 | 0.626 |
| Open and relative-quarter cups | 3/4 | — | — |
| Open and series cups, known R | 4/4 | 0.019 | 0.407 |
| Same with 1% of R | 4/4 | 0.511 | 12.499 |
| Same with original R unknown | 4/5 | — | — |
| Same with independent 0.05 log SD on R | 5/5 | 0.053 | 0.410 |
| Open cup and both pressures | 4/4 | 0.017 | 0.560 |

Small log SDs approximate fractional uncertainty. Large values flag weak directions where linearisation cannot give a reliable interval. Protocols use different numbers of samples and runs. Compare cost and variability before choosing hardware. See precision.csv for the individual parameters and 48 designs.

## 3 · Two liquids with uncertain access

[liquids.py](liquids.py) isolates one zero-relaxed-volume Lipids V well. Fixed liquid F₀ and mobile volumes W, L generate p = K(F₀ + W + L)/V*. Flow of liquid i to ambient is Gᵢ p (Mᵢ/V*) χᵢ. χᵢ is one or Mᵢ/(W + L). All retained stock remains in the well. Each outlet receives its own integrated flow. Stored energy is K(F₀ + W + L)²/(2V*). Dissipated work integrates pressure times total discharge. This is a separate assay from the linear pulse fixture.

**Unexpected cancellation.** At F₀ = 0 with share weighting, the pressure term cancels the denominator exactly. Flow of i reduces to Gᵢ K Mᵢ²/V*². Hence Mᵢ(t) = Mᵢ(0)/(1 + t Gᵢ K Mᵢ(0)/V*²). Two liquids can share a pressure without influencing each other's discharge under this law. Retention, a nonzero relaxed volume or downstream backpressure generally breaks that cancellation. The result is specific to the assumed boundary and constitutive law.

All three following cases start at the same 1,333.33 Pa with the same phase rates, 0.250 and 0.006944 mL/s. Each starts with 6 mL water and 2 mL lipid.

| Mobility assumption | Water collected at 180 s, mL | Lipid collected, mL | Pressure, Pa |
|---|---:|---:|---:|
| Share weighted, all accessible | 5.2941 | 0.7692 | 322.8 |
| Share weighted, half accessible, double conductances | 2.9590 | 0.8575 | 697.2 |
| Linear, conductances scaled by initial shares | 5.6791 | 0.4331 | 314.6 |

The half-access case delivered **more** lipid despite having less accessible. Its retained stock maintained pressure and its mobility prefactors were changed deliberately. This does not isolate an effect of accessibility alone. Time-resolved separate catches discriminate these examples much better than initial slopes. Doubling K and halving conductances still preserved all catches for the reference share-weighted arm.

## 4 · Checks and qualifications

* pulses.csv gives 455 samples over five boundary programmes. Maximum volume and energy discrepancies were below 1.3 × 10⁻²⁰ m³ and 3.1 × 10⁻¹⁸ J. The analytical inverse recovered the design quantities within 8 × 10⁻¹⁶ relative. Sealed relaxation, dry equilibrium, return flow and five invalid settings were checked.
* refinement.csv compares independent direct RK4 with the modal solution. Halving the step from 1 s down to 0.125 s reduced maximum pressure errors by factors of 14–21. At 0.125 s all pressure errors were under 7 × 10⁻⁸ Pa. Discrete errors remain visible.
* two-liquids.csv tests separate inventories, work and two phase-path invariants. The unweighted law preserves log(W/W₀) − (Gᴡ/Gʟ) log(L/L₀). Share weighting preserves (1/W − 1/W₀) − (Gᴡ/Gʟ)(1/L − 1/L₀). Here W₀ and L₀ are initially mobile. Closed-form and refined RK4 volumes agreed within 10⁻¹⁶ m³. The inherited unequal-conductance V Euler water errors decreased from 7.27 to 0.226 µL as the step fell from 1 s to 1/32 s, consistent with first order.
* The initial test invocation missed a time argument when selecting the series outlet. It failed before writing results. Supplying the start time fixed the harness. Two fresh complete runs of the final checks produced identical seven-file outputs. No threshold was loosened.
