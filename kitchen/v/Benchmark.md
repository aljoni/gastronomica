# Can heat diffuse across the radius at the right rate?

This test isolates the production radial exchange operator. A sealed, rigid cylinder with a warmer centre has an analytic solution. Rigid walls and a constant conductivity exclude the uncertain setting and separation laws. The reference solution uses no numerical trajectory from Core.

## Reproduce independently

From the repository root on a POSIX system with JDK 21, use a fresh output folder. This package-local driver reads and prepares cell fields directly. It does not change the public API.

```sh
mkdir -p build/mode/classes
find engine/core/src/main/java -name '*.java' > build/mode/sources
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d build/mode/classes @build/mode/sources kitchen/v/Benchmark.java
java -cp "build/mode/classes:engine/core/src/main/resources" org.gastronomica.Benchmark build/mode/data
```

The driver creates `benchmark.csv` and `benchmark.txt` and refuses to overwrite them. The full [Phase V runner](run.py) also includes this test. Use a semicolon as the classpath separator on Windows.

## Physical limit and reference solution

Set radius R = 32 mm. Divide the cylinder into n equal radial widths and two identical axial layers. Start every control volume with the same composition, scaled by volume. The 20 g flour and 20 g milk inventory at 20 °C with 3.5% gas only supplies uniform heat capacity and a realistic test scale. After initialisation, keep all gas, vapour and liquid masses fixed, impose the temperature field, update pressure and energy, and hold the geometry fixed. The initial temperature perturbation need not be in phase equilibrium. There are no reactions, phase changes, axial exchanges, external heat fluxes or material fluxes in this subproblem. Each step invokes `RingExchange.transmit` on the fixed mesh. Only the sensible heat exchange contributes. The isolated test deliberately includes coarse exchange intervals beyond the one-second limit of the coupled `AnnularBody.step` interface. A coarse stress test here does not imply a coupled run used those intervals.

The prescribed conductivity k = 0.46 W/(m K) and the constant cell heat capacity per volume C ≈ 3.356 MJ/(m³ K) give thermal diffusivity α = k/C. The driver checks uniform depth and C to relative error below 1e−12 before the first exchange. Set u = r/R and F = αt/R². The axisymmetric heat equation becomes

```
∂T/∂F = (1/u) ∂(u ∂T/∂u)/∂u
T(u,F) = 20 °C + 10 K × J₀(λu) exp(−λ²F)
```

Here λ = 3.8317059702075125 is the first positive zero of J₁. The mode is regular at the axis. Its radial derivative vanishes there and at u = 1, since J₀′ = −J₁. The area average of J₀ over [a,b] is

```
2 [ b J₁(λb) − a J₁(λa) ] / [ λ (b² − a²) ] .
```

Both initial and reference temperatures use this integral. Sampling at midpoints would mix projection error into the comparison. The identity follows from (x J₁(x))′ = x J₀(x). The driver evaluates the J₁ series through m = 30 on [0, λ] and checks the chosen root to absolute residual below 1e−14. See the NIST Digital Library of Mathematical Functions on [Bessel's equation and series](https://dlmf.nist.gov/10.2), [derivative identities](https://dlmf.nist.gov/10.6) and [zeros](https://dlmf.nist.gov/10.21).

## What converged, and what failed?

All runs stop at F = 0.04, about 298.813 s. RMS errors are weighted by cell volume. The final peak error covers both axial layers. The refined series takes n³/4 steps so that the exchange scale αΔt/Δr² decreases with increasing resolution. The fixed series holds the step count at 16.

| Rings | Refined steps | Refined RMS (K) | Refined peak (K) | Fixed RMS (K) |
|---:|---:|---:|---:|---:|
| 4 | 16 | 0.096548 | 0.220741 | 0.096548 |
| 8 | 128 | 0.024923 | 0.060582 | 0.028716 |
| 16 | 1024 | 0.006279 | 0.015504 | 0.054674 |
| 32 | 8192 | 0.001573 | 0.003899 | 0.489704 |

The last joint refinement order is 1.997, from log₂ of the successive RMS ratio. The driver checks each observed joint order lies between 1.7 and 2.3. This estimate is specific to this smooth mode and refinement path. At 16 rings the separate time series moves from 1.368 K RMS in one step to 0.006279 K in 1024 and 0.006267 K in 4096. Further time refinement alone has little effect at this mesh size.

**The fixed-step series gets worse as the mesh is refined past eight rings.** Each pairwise heat exchange can be integrated exactly while exchange across many interfaces has splitting error. At 32 rings, αΔt/Δr² is 2.56 in the fixed series and 0.005 in the refined series. The fixed series remains bounded and conservative even at a peak error of 1.162 K. Conservation alone would have missed this error. A coupled experiment needs its own step and mesh study.

The zero-amplitude control remains exactly uniform with zero heat traffic. Every run checks invariant total mass, zero mass traffic, final energy drift below 1e−8 J, axial differences below 1e−10 K and temperatures within the initial continuum bounds. Recorded final energy drift stays below 8e−12 J in magnitude. The traffic column sums absolute internal transfers across interfaces, so an energy balance must exclude it from boundary heat.

These results test radial heat flux, annular volumes and interface areas for equal depths in an immobile material. They leave moving contacts, partial overlaps, transport through cavities, pressure and structural failure to separate investigations. They provide no independent physical validation of a preparation and no assessment of food safety or suitability for consumption.
