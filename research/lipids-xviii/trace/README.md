# Whose liquid reached the gate?

Two layers briefly exchange liquid and then move differently. At coarse resolution **every directed carrier transfer can agree, yet one history puts all of a narrow pulse at the gate and another leaves none there.** Conserving even the separate directed transfers is insufficient to recover local origin. There are two useful answers, depending on what is known.

* With a prescribed exchange map, order within each separate layer and an exact initial pulse, a conservative representation in runs of like material survives changes in overall order. It matches every carrier tick in these tests.
* Without that information, use a time history of directed transfers to bound the origin mass reaching a selected region. Sometimes these bounds determine the exact answer. Sometimes they honestly span the entire pulse.

[Protocol](Plan.md) · [All 408 observations](Reference.csv) · [XVII control](https://github.com/aljoni/gastronomica/tree/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/trace)

This is a **dimensionless synthetic transport benchmark**. It prescribes motion, contact and layer exchange. No pressure solution, physical diffusion, reaction, thermal prediction or validation against material measurements. Keep the coupled calculation separate. In particular a net liquid transfer through a wall need not distinguish inflow and return. A total flow measurement cannot supply the required directed ledger on its own.

## Reproduce

Use Python 3.9 or later with its standard library. In this directory run

```sh
sh test.sh
python3 -IB checks.py --table > regenerated.csv
cmp Reference.csv regenerated.csv
```

The last command checks exact print reproduction on the reference platform. The test compares categorical and integral columns exactly and uses relative 1e−10 or absolute 1e−12 for printed floating-point diagnostics. During calculation, all capacities, transfers and ordered labels must agree exactly. The proportional comparator rejects negative inventories, a relative origin drift above 1e−10 or a local relative carrier mismatch above 1e−10 at **any** step. Peak observed discrepancy across both tests was 3.89e−15. No renormalisation, clipping of labels or mass adjustment. Independent checks exercise overdraw, invalid cells, incompatible capacities, nonintegral timesteps and invalid inventories.

## What changed since XVII

The earlier 320-cell turn gave 126.999% relative L1 for origin A with SWITCH. ORDER achieved 38.622% from the same one-bin start and 0.858% with 16 synthetic input bins per cell. Those scores require their original geometry and observation time. The archived study provides its own reproduction procedure.

Here, [checks.py](checks.py) also reconstructs XVII's distinct failure independently. In a 256-cell ring with A in cells 0 and 1, three carrier ticks per cell move +64, +64, −64, −64 cells. The fourth moves +64, pauses, then moves −64, −64. Exact A ends with six ticks in cells 0–1 and two in 192–193. One combined stream advanced using the sum of the two face fluxes puts all eight in 240–241. L1 is the sum of all cell surpluses and deficits, here 16/8 or **200%**. Even perfect initial resolution cannot rescue this single stream.

## New protocol and independent reference

All numbers below are test inputs chosen for exact integer subdivision and deliberate ambiguity. The labels have no physical properties. Each of two periodic lanes contains M = 65,536 equal carrier ticks. The initial open cell width in ticks is W = M/n. A in lane 0 starts at tick 12,545 inclusive and spans 197 ticks. B in lane 1 starts at the same position and spans 7,000 ticks. C fills the rest. This is three passive origins with a narrow pulse about 0.301% of one lane.

1. Move both isolated lanes forward M/8 ticks. Each step advances W/f ticks, for f = 1, 2, 4. These integer translations vary the timestep independently of spatial resolution.
2. Open a connection once. Exchange the identical coordinate interval between lanes, either the left or right half of [20,480, 22,528). Each direction transfers 1,024 ticks. Net transverse carrier transfer is zero.
3. Disconnect again. Move lane 0 another M/4 ticks with lane 1 stationary. Observe the **turn**. The selected receiver is both lanes over the full aperture. For n = 16 the selected cell on each lane covers twice its width. All finer grids use exactly the same receiver width.
4. At f = 2 also change the available volume in each lane. The central half of cells contracts to W/4 and the outer halves together expand to 7W/4 per cell in n equal steps. Prescribe zero through-flow at the periodic seam. Hold three steps, then undo this squeeze. Send the lanes in opposite directions for one full circuit each, reverse those circuits, retrace the earlier lane-0 motion, swap the same aperture again and undo the approach. A pause models kinematic immobilisation only. The filled region never pinches to zero thickness.

[channels.py](channels.py) represents a cell by consecutive (origin, tick count) runs. If S is cumulative capacity through a face, the signed transfer to its right is Q = seam displacement + S(old) − S(new). Split outgoing material from the corresponding ends of each donor. Concatenate left arrivals, retained runs and right arrivals in each receiving cell. At the gate exchange exact subintervals. This preserves order within a lane between exchanges and allows a prescribed permutation across lanes. The true motion inside an unresolved junction cannot be inferred by this rule.

The independent oracle stores one byte per tick. It rotates each entire lane by its signed seam displacement, swaps byte slices at the two gate events and counts each byte value under the moving cumulative boundaries. Squeezing alters projection boundaries without rotating the oracle. Every tick and every projected origin mass must agree. A separate control assigns each exit the donor's mean proportions at every step. This control deliberately studies the cost of losing subcell order. It is simpler than XVII's SWITCH.

## Bounds without an ordering assumption

[bounds.py](bounds.py) needs initial masses per origin in each node and each step's **gross** donor-to-receiver carrier transfers, including retention. A node represents one lane and cell. More general ledgers can merge nodes, empty them temporarily or separate them again. All stocks here start strictly positive. Each directed edge goes from one time slice to the next, with its measured transfer as capacity. Feed a source into each initial node with the known local A mass, connect the selected final cells to a sink up to their final stocks, and find maximum flow U. Repeat with the complement B + C to obtain V. For receiver carrier capacity T,

```text
T − V ≤ mass of A in the receiver ≤ U.
```

The implementation uses shortest augmenting paths with residual arcs as in [Edmonds and Karp, JACM 19, 248–264 (1972)](https://web.eecs.umich.edu/~pettie/matching/Edmonds-Karp-network-flow.pdf). The graph represents feasible attribution, with no physical transport law added.

Each endpoint is attainable under unrestricted routing within each node. Any actual assignment to A defines a feasible subflow into the receiver, proving the upper bound. Conversely, subtract a maximising subflow. Remaining transfers satisfy continuity at all intermediate nodes. In time order, distribute each unused origin's input among remaining outgoing capacities until filled. Any extra A reaching the receiver would contradict maximality. Apply the same argument to the combined complement to prove the lower bound. Integer ticks allow integral assignments. The bounds for different queries are marginal and need not be jointly achievable. These are logical ranges, with no probability distribution. Measurement error, unknown edges, selective transport constraints and within-step recirculation would require additional modelling.

An independent enumeration places two marked ticks among six on three nodes and enumerates all possible marked assignments to outgoing ticks at each step, allowing coincident destinations and temporarily empty cells. Sixty fixed-seed random four-step histories × four observation times × four receiver sets give 960 exact endpoint comparisons.

## Counterexamples and resolution

At n = 32 both apertures fit in one cell. Initial **positions** and the directed cell ledger agree in both trials. A is fully exchanged to the stationary layer through the left aperture and stays in lane 0 through the right. Their final distributions have disjoint supports. The triangle inequality implies at least 100% relative L1 for some trial for **any one** point estimate from those common inputs. A separate check fixes the aperture and moves only the initial A pulse by 1,024 ticks within its unresolved cell. Initial cell totals again agree and the outcomes again differ by 200%.

These are turn results for the left aperture. The exact receiver contains all 197 A ticks in every row.

| Cells per lane | Substeps per cell | Feasible A ticks | Proportional A ticks | A relative L1 |
|---:|---:|---:|---:|---:|
| 16 | 1 | 0–197 | 49.25 | 150.00% |
| 32 | 1 | 0–197 | 98.50 | 100.00% |
| 64 | 1 | 197–197 | 197.00 | 0% |
| 64 | 2 | 0–197 | 38.69 | 160.72% |
| 64 | 4 | 0–197 | 31.74 | 167.79% |
| 128 | 1 | 197–197 | 197.00 | 0% |
| 128 | 2 | 0–197 | 53.52 | 172.01% |

The one-cell results improve when a whole-cell displacement and the aperture align exactly. At half-cell displacements the ledger permits new partitions of retained and exported labels at every step. This is a **different information model**, even for identical underlying kinematics. Additional temporal subdivisions can widen the range. At a common W/f of 512 ticks, n = 32, 64 and 128 give 177.48%, 160.72% and 0% relative L1 respectively. Such alignment does not establish asymptotic convergence. At f = 2 refinement from 64 to 128 actually worsens A relative L1 and peak error rises from 15.46 to 33.09 percentage points.

At n = 64, f = 2 the 160.72% turn error for A represents just 0.242% of all carrier. B and C relative L1 are 55.80% and 3.38%. A's error rises to 191.69% during the squeeze, holds fixed through the pause and ends at 194.53% after the complete reversal. The exact conditional method returns to the initial state. No physical mixing occurred. Averaging across unresolved positions can produce a mixed cell even in the exact projection.

The CSV reports origin mass at the selected cells in ticks. Empty bounds away from the turn indicate no bounds query. Errors compare the proportional control to tick counts over **all** cells of both lanes. Absolute L1 divides by 2M and relative L1 by the origin's total. Peak divides local mass error by local capacity. Excess mixing is the difference of sums of m p(1−p) for carrier m and observed fraction p, proportional minus reference, normalised by total origin mass. Negative values indicate apparent segregation. The last column independently compares the run method to the same counts. Peak runs cover the entire trial, including later stages.

## Cost and research boundary

One Apple Silicon run under Python 3.9.6 took 10.19 s for the full verification, with 73,940,992 bytes peak process resident size. At f = 2 on the left, the complete cycle including oracle, control and ledger took 0.026, 0.089, 0.335 and 1.357 s at n = 16, 32, 64 and 128. Three turn bounds queries added 0.005, 0.017, 0.084 and 0.481 s. Peak ordered runs were 38, 70, 134 and 262. Timings include concurrent workloads. The graph stores directed edges through the turn, growing with cells × steps. Run count can grow toward the full tick count under repeated fragmentation. These timings do not predict coupled solver cost.

Before using any of this in the specimen calculation, independently resolve relative layer motion, contact opening, exchange locations, immobilisation and gross bidirectional flows. Measure at least one depth- and time-resolved labelled breakthrough map. A restart needs ordered inventories, state of each layer, geometry, gate schedule and timing. Retain directed history or an equivalent sufficient representation for retrospective bounds. The observation table cannot restart the calculation.

Original synthetic examples and implementation developed with AI assistance from OpenAI Codex. No third-party datasets or copied solver code.
