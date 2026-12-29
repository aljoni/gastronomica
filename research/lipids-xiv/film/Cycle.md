# Reversing the incline after freezing

Run `sh research/lipids-xiv/film/cycle.sh cycle-new-run` with a fresh directory from the repository root. [PanCycle.java](PanCycle.java) exercises the single-transition synthetic receiver [described here](README.md). This is a separate initial-value problem without an outlet, obstacle or growing solid donor. All of the deposited material is initially liquid. The shape is an input designed to check rotation and refinement. No subsequent shape is prescribed.

## Experiment

Set h = 0.5 mm × max(0, 1 − r²/R²) with R = 5 mm at plate coordinates (40,10) mm. Split origins at R/2. Integrate initial column masses with the same 640² midpoint sample set on every grid. Check against the exact total ρπR²H/2 to 10 ppm. At 30 °C apply 0.8 m/s² downhill along x, or at 45° to x in a matched calculation. Hold the plate at 30 °C until 16 s, then at 10 °C. Reverse the inclination at 64 s, keep cooling until 72 s, then switch the plate to 40 °C until 96 s. The orientation of the square boundary stays fixed. Project each centre of mass onto its own initial downhill direction.

The reported precision measures numerical differences only. The irreversible thermal damage, contact hysteresis and capillary solidification physics of real fats are unavailable in this receiver.

## Results

At 160² the centre moved 0.388 mm downhill by 16 s and 0.520 mm by 64 s. Both orientations reached zero mobile mass. Between 64 and 72 s the complete array of column masses was bit-identical despite reversed gravity, while heat continued to leave the film. Reheating restored 100% mobile mass by 96 s and the centre moved back to +0.260 mm. The initially diagonal trial ended at +0.261 mm. The calculation preserves the redistributed shape when frozen and allows further motion on reheating. It has no internal memory of crystal structure.

Spatial comparison uses exactly 6,144 equal steps of 1/64 s per direction, asserted on every mesh. The 160² calculation serves as a common numerical reference, with fields summed onto coarser grids. Relative L1 differences divide by the L1 norm of that reference after summation. A zero field gives an undefined comparison (NaN). Values in this table are for 28 s, twelve seconds into cooling.

| Grid | Mobile share | Heat in J | Area ≥10 µm in mm² | Peak µm | Total mass field L1 | Inner origin L1 | Outer origin L1 | Mobile field L1 | Enthalpy L1 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
|20²|36.09%|−1.04785|104|324.19|4.40%|19.17%|12.43%|17.32%|17.86%|
|40²|39.08%|−1.00306|92|334.79|2.48%|16.51%|13.43%|6.72%|7.64%|
|80²|40.61%|−0.97518|83.5|339.49|0.91%|6.93%|6.04%|1.92%|2.12%|
|160²|41.17%|−0.96496|80.75|341.73|reference|reference|reference|reference|reference|

The coarse calculation sees more area above a fixed detector and extracts more heat. The label discrepancy **increased** for the outer origin from 20² to 40². The two directions at 96 s differ in projected centroid by 5.94, 2.07, 1.82 and 1.02 µm respectively. This test includes gridded initialisation, the square walls and numerical transport, so it cannot uniquely assign the residual to one source.

At fixed 40² the 28 s mobile field differences against the 1/64 s calculation were 0.733%, 0.168% and 0.024% for requested split durations 0.5, 0.125 and 0.03125 s. Internal stability substeps activated for the longest interval. The first pair used 61 and 224 steps by 28 s, then 896 for the shortest. At the 0.125 s split on that mesh the mobile field is much closer to the 40² time reference than the latter is to 160². Tuning only the timestep cannot remove this disagreement.

Example runtimes on Apple M2 Max, JDK 21, include both directions, checks, inspection, records and reporting. They were 0.14, 0.45, 1.76 and 7.36 s at increasing mesh sizes for the fixed 6,144 steps. Wall time depends on other work and JVM warmup. A second clean compilation reproduced all field rows exactly on this machine. No claim of physical validation.
