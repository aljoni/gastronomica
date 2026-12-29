# When does each donor stop?

[Protocol](Protocol.md) · [Results](Results.csv) · [Checks](Checks.txt) · [Java probe](ReceiverProbe.java) · [Independent verification](verify.py)

A rising column can pass a low outlet while a higher one is still flowing. Freezing the head for a whole step gave a trace at the low outlet power to stop both donors in XIX. Evaluating both flows only at the final depth lost a real interval of early flow in the XX calculation. The new [Core calculation](../../../engine/core/src/main/java/org/gastronomica/HeadReceiver.java) resolves those intervals for a fixed receiver. All 79 prospective rows passed the numerical criteria. The tests use synthetic quantities throughout.

## A quarter second of flow

Consider a 0.004 mm² receiver initially empty. The upper donor has 22.5 mg at 10.5 mm. The lower outlet is at 1.5 mm. The following figures use the same inputs and one step of 0.25 s. A trace is 10⁻¹² of the upper mass. Deliveries in this table are in micrograms.

| Calculation | Upper with empty lower | Upper with trace | Lower with equal masses |
|---|---:|---:|---:|
| Frozen head and common cap, XX control | 13.032794 | 5.400000 | 0.675147 |
| Endpoint head, XX control | 9.691909 | 9.691909 | 0 |
| Event step | 11.023741 | 11.023741 | 0.369798 |

The unrounded change in the high donor from adding the trace was 1.01 × 10⁻²² kg in the event step and 7.63 × 10⁻⁹ kg under the old common cap. With equal masses the event step reached 1.5 mm after 0.104280 s. Only the high donor continued. The final height was 3.138448 mm. This distinction survives a check of the delivery from each origin. Total inventory alone cannot show it.

## Several donors and small areas

In the four-donor test, a 0.001 mm² receiver began at 0.5 mm. The 2 mm pair stopped together at 24.632569 ms. The 4 mm donor stopped at 71.004875 ms. The last donor carried the column on to 8.078704 mm. Both crossing times fell inside the corresponding time brackets from independent positive-part Runge–Kutta integration on both grids. The largest per-origin deviation from either integration was 4.50 × 10⁻²⁰ kg. The two integrations themselves differed by as much as 4.72 × 10⁻²⁰ kg. Adding a submerged donor and an empty one left the active results unchanged. In a second interval only the top donor delivered.

The 77 two-donor rows include the 68 earlier parameter combinations with repetitions plus nine stresses down to 10⁻⁷ mm². In the smallest equal-mass case the low donor stopped after 2.607 µs. The final depth rounded to 10.5 mm. A single surviving elevation is approached asymptotically. Reaching its rounded value does not establish a finite mathematical crossing. Changing area here changes physical storage. The paired half-strips test symmetry only.

Against the unchanged [XX Decimal oracle](../../lipids-xx/receiver/strip.py), the largest absolute error for one donor was 2.98 × 10⁻²³ kg and the largest relative error for any positive delivery was 2.73 × 10⁻¹⁵. The Java and Decimal evaluations share the analytic solution. The separate four- and six-donor checks integrate the differential equations directly. Across the 79 primary runs, the worst mass and potential residuals were below 9.49 × 10⁻²⁰ kg and 8.60 × 10⁻²¹ J. An exact segment solution leaves little truncation error to estimate by timestep refinement. The step sweep tests repeatability across partitions. No observed order is inferred.

## Stable segment equations

At the start of a segment let mᵢ be each active donor mass, h the receiver depth, zᵢ the outlet elevation, b = ρA and K = kρg. A positive transfer qᵢ goes from the donor to the column. Until the first stop the equations are

    qᵢ′ = K (mᵢ − qᵢ) (zᵢ − h(t))
    h(t) = h + Σqᵢ / b

Write aᵢ = mᵢ/b, S = Σaᵢ, eᵢ = zᵢ − h, u = Kt, x = uS and yᵢ = ueᵢ. Multiply the numerator and denominator of the [XX segment formula](../../lipids-xx/receiver/README.md) by exp(−x). Define φ(v) = −expm1(−v)/v with φ(0) = 1. Then

    Tᵢ = exp(−min(x, yᵢ)) φ(|x − yᵢ|)
    wᵢ = u aᵢ Tᵢ
    D = exp(−x) + Σwᵢ
    N = Σwᵢ eᵢ
    qᵢ = mᵢ [D − exp(−yᵢ)] / D
    h(t) − h = N / D

This form admits x = yᵢ and uses only decaying exponentials even at extreme storage ratios. For the lowest active outlet L, the sign of the height excess over zᴸ is the sign of Σwᵢ(zᵢ − zᴸ) − eᴸ exp(−x). If there is a higher active source, the first crossing is unique since the rise remains positive in slope up to it. In the continued analytic segment the crossing test divided by exp(−x) increases with time because each wᵢ exp(x) is the integral of a positive exponential. Thus the sign at the requested end can bracket the first event even when that end lies beyond it. Bisect up to 128 times for adjacent representable times, remove all outlets at that elevation, and recompute from the new inventories. At most 64 active segments can occur.

The small difference D − exp(−yᴸ) deserves care. For x below 0.5 use

    D − exp(−yᴸ) = −expm1(−yᴸ) − Σ u aᵢ yᵢ J(x, yᵢ)
    J(x, y) = [φ(y) − φ(x)] / (x − y)

Evaluate J by its series Σⱼ (−1)ʲ (Σᵣ₌₀ʲ xʲ⁻ʳ yʳ)/(j+2)! through j = 17. The first omitted term is bounded by 19 × 0.5¹⁸ / 20! for this branch. For larger x, use the identity

    D − exp(−yᴸ) = [N + Σ aᵢ exp(−yᴸ) expm1(−u(zᵢ − zᴸ))] / S

Recover the other donors by differences of exponentials from that same outlet, again with expm1. Ordering by height then mass fixes the summation order. A crossing ends one segment at the known elevation. Each segment must close its storage balance to 2 × 10⁻¹² relative to that segment’s delivered mass. Mechanical loss g Σqᵢ(eᵢ − Δh/2) is charged once per segment to an external sink. The independent ledger uses the change in total potential g(Σmᵢzᵢ + bh²/2) across the entire history.

## Use and limitations

Construct a HeadReceiver with density in kg/m³, gravity in m/s² and mobility in 1/(Pa s). Pass fixed area in m², initial depth in m, duration in seconds and an ordered list of mass and elevation pairs. The return holds deliveries in that same order, final depth, dissipated joules and grouped crossing times relative to this call. The caller subtracts each returned delivery once. The current state for another call comprises remaining masses and final depth. Bookkeeping such as cumulative deliveries, work and event history belongs to the caller. The [focused tests](../../../engine/core/src/test/java/org/gastronomica/HeadReceiverTest.java) show examples.

The step accepts at most 64 donors, area 10⁻¹³ to 10⁻⁴ m², duration 10⁻¹² to 0.25 s and depths and elevations up to 20 mm. Additional numerical bounds are in the API. It refuses an unresolved net donor debit, height, crossing time or segment balance. A vanishing head may therefore require a caller to stop or change numerical representation. All calculations are local. Multiple receiver routes for one donor, swept apertures, transport between cells, heating and pressure feedback need their own coupled treatment. IslandRig, its saved histories and the XX algorithms remain unchanged. These data do not identify the cause of a pan-scale ordering or measure any fat property.

## Reproduction

Use JDK 21 and Python 3.9 or newer with the standard library. From this directory run the following commands in a POSIX shell. The output path should be a fresh directory.

```sh
out=$(mktemp -d)
javac --release 21 -Xlint:all -Werror -d "$out" \
    ../../../engine/core/src/main/java/org/gastronomica/HeadReceiver.java ReceiverProbe.java
python3 -IB verify.py "$out" ../../lipids-xx/receiver/strip.py \
    > "$out/Results.csv" 2> "$out/Checks.txt"
cmp Results.csv "$out/Results.csv"
cmp Checks.txt "$out/Checks.txt"
```

The script verifies the old oracle’s SHA-256 before loading it. No saved answers enter the calculation. The output lists source vectors in input order and crossing vectors in time order, separated by vertical bars. For multi and inactive the reference vector is the finer RK4 result. Other rows use the XX Decimal result. Signed error means calculated total minus reference total. Origin L1 is the sum of absolute individual errors. The mass and work columns are maxima through that row’s history. Scores use full precision before output rounding. The original run used OpenJDK 21.0.13.1 and Python 3.9.6 on Apple silicon. This numerical study was prepared with AI assistance.
