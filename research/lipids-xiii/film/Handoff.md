# At the handoff to the tray

[HandoffCheck.java](HandoffCheck.java) independently checks the numerical interface. It reuses the donor mechanical and thermal solve up to the withdrawal boundary. It does its own release, label assignment, transport, plate exchange and mechanical accounting. It cannot establish the physical validity of the manifold or of the donor solve.

Use JDK 21 from this folder with a new output directory.

```sh
mkdir ../new-handoff
javac --release 21 -encoding UTF-8 -d ../new-handoff -sourcepath ../../../engine/core/src/main/java HandoffCheck.java
java -Xmx256m -cp ../new-handoff org.gastronomica.research.HandoffCheck
```

A 3³ donor heats for 180 s against a 55 °C bath, with the manifold closed. Open for 8 s at 2.5 × 10⁻⁵ Pa⁻¹ s⁻¹ and then close for 2 s. Change the bath to 15 °C 5.5 s into the test. The tray is 16² with 2 mm spacing, fed through the 2 × 8 strip. Advance in quarter-second intervals. Reconstruct both systems from the complete checkpoint after 18 intervals. A single explicit tray substep per interval is verified for this case.

Reconstruct elevations from the eight current vertices of each hexahedron. Calculate counterpressure from the total strip weight per area. For the positive-head regime here, integrate first-order release at frozen pressure for each element. Attribute the central layer equally to the two origin labels. Sum sensible energy above 0 °C and add 60 kJ/kg to predict exported enthalpy. Independently track tray mass, mass of upper-half origin and sensible energy. The receiver check evaluates a four-neighbour Laplacian of depth to the fourth power separately for each cell, with advection of donor concentrations. Compare the exact frozen-mass thermal relaxation, changes in gravitational potential, cost of lifting each column and residual drop along the link. Check every step, including the first after recovery.

The lower and upper labels contribute 10.98854 and 13.41126 mg, with 2.19137 J delivered. The maxima over the run for cell or ledger discrepancies were 6.89 × 10⁻²¹ kg, 1.47 × 10⁻¹⁴ J for thermal energy and 1.83 × 10⁻²⁰ J for mechanical terms, rounded up. Removal of liquid changed the source temperatures by at most 1.43 × 10⁻¹⁴ K in that split stage. These are arithmetic agreement checks on the tested runtime. They do not constrain the real coefficients, identify which microscopic constituents escape or validate a mechanism of detachment. The rig and this comparison use the same assumed pressure links and distribution area.
