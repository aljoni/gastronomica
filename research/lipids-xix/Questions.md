# What the pan can tell us

The numbers below describe numerical experiments. Instrument observations in the literature belong to their original materials and apparatus. No physical replication or independent whole-pan validation is claimed.

## Heat

1. **Accuracy.** The finite-volume solver resolves radial, thickness-mean temperatures. At 160 rings its largest tested insulated moment error was 1.34×10⁻⁵ K. An independent time integrator agreed to 2.65×10⁻⁵ K under a common wall model. Neither bounds pointwise error in real cookware. [Thermal tests](heat/README.md)
2. **Geometry.** Wall capacity and environmental area matter. Omitting the wall raised the two 90 s centre readings by about 4–5 K. Resolving the wall along its length instead lowered them by about 0.3 K. The curved shoulder and handle have no independent thermal solution.
3. **Source footprint.** With 6.30 kJ from a 70 W pulse on 38 °C metal, the centre reaches 58.504 °C for a disk and 47.497 °C for an annulus at shutoff. In the latter case it then rises another 0.247 K in 4.5 s. This separate benchmark differs from the 22 °C desktop presets.
4. **Cold load.** Yes. Under the same 24 W drive the 12 °C disk lowers the central cell by 1.069 K at 180 s. Breaking thermal contact restores the empty result. [Matched controls](Coupling.md)
5. **Stored heat.** With no power for 120 s the Residual column gains 239.38 J. With Direct switched off halfway, the mean body warms another 6.17 K and external volume more than triples. The energy comes from the finite pan.

## Matter

6. **Liquid oils.** Three measured viscosity profiles from 35 to 65 °C allow controlled substitutions. Safflower, canola and olive labels identify the profile only. All share a trial density. [Oil data](oil/Evidence.csv)
7. **Structured fat.** Refined coconut oil offers paired capacity, conductivity and transition measurements useful for a heating test. The transition interval and its shape, loading, contact and initial state remain hypotheses. There is no qualified culinary product here. [Ten profiles](structure/register.json)
8. **Viscosity.** In the gravity approximation local mobility at a given depth scales inversely with viscosity. After a minute on a 2.5° slope the pan trials give +32.33, +33.23 and +35.70 mm in order of decreasing viscosity. Geometric evolution prevents simple proportional displacement.
9. **Starting temperature.** The 18 °C disk takes 334.74 J versus 360.81 J from 12 °C but reaches mean index 0.4566 versus 0.4154. One cannot infer absorbed heat from apparent phase alone.
10. **Internal phase.** The XV body carries a synthetic spatial spectrum and remaining parcel inventory. The refined-oil column calculates a latent budget index by depth. Neither supplies a measured liquid-fraction map of a real food.
11. **Retention.** Closed reaches mean transition index one without external release. Internal phase change, local mobility, access to an external boundary and actual discharge are distinct.
12. **Shape.** Yes within the inherited constrained kinematics. The standard direct body drops from 20 to 11.743 mm at its highest point and its footprint grows from 400 to 613.29 mm². There is no arbitrary lateral shape or topology change. [Body formulation](../lipids-xv/Model.md)
13. **Multiple boundaries.** Four equivalent margins compete for available liquid under a synthetic head and access rule. Symmetry gives essentially equal totals. At 360 s about 0.303 g is outside the body within the local floor domain. No prescribed radial trajectory. [Exchange and resolution](Direct.md)
14. **Thermal feedback.** Direct takes 3.242 J from the metal into the film in addition to parcel enthalpy. An independent insert control replaces film heat through an actuator and changes final body mean by 0.01665 K. The initially liquid oil comparison omits this feedback.
15. **Reversal.** Reverse changes the downhill direction after 30 s. The centroid returns towards the origin, ending at +8.69 mm instead of +32.33 mm. Work of reorientation and loss of mechanical potential are tracked with sign. No cookware acceleration is simulated.

## Interfaces and support

16. **Dominant assumptions.** Doubling or halving trial contact changes column uptake over 275.96–416.57 J. Varying direct access from zero to four times nominal changes discharge over 0–0.764 mL. Unknown free-surface stress can even change the sign of bulk motion. These are separate sensitivities.
17. **Wetting.** First invasion, the extent of a precursor, pinning, retention at the edge, breakup, local footprint and return after drying depend on unsolved interfacial physics. A gravity film has no mechanism for a thermal dry spot in a uniform level layer. [Independent shear and rupture controls](interface/README.md)
18. **Curvature.** A separate shallow 0.5 mm upturn reduced peak depth from 1.000 to 0.751 mm in an offset control. The desktop floor ends in a stair-stepped no-flux circle. No resolved climbing of a fillet, rim overflow or wall meniscus. [Geometry checks](oil/README.md)
19. **Transfer from XVIII.** Finite inventories, measured viscosity interpolation, signed heat accounting and restart discipline apply. A flooded squeeze film requires two confining surfaces and its own pressure, gap and support laws. It remains a [separate apparatus](../lipids-xviii/Model.md). A pressure contribution on its own can predict the wrong direction of support in the [static bridge](../lipids-xviii/edge/README.md).
20. **Contact without a chamber.** Changing footprint alters the debited area and future heating in Direct. The base is supported and excludes underlying liquid by construction. Lift, incipient entry and load-dependent real conductance remain open.
21. **Measurements.** Resolve absorbed power and both face temperatures, surface geometry, thermal contact under load, enthalpy and network mechanics on the same batch, accessible liquid and external flow, gas routes, surface temperature, hysteresis and wetting. [Proposed assessment](Protocol.md)

## Interpretation and reproducibility

22. **Refinement.** A standard time refinement from 4 to 16 Hz changes Direct delivery from 0.336283 to 0.336130 mL. Varying body resolution alone from three to five elements per side moves onset from 13.75 to 9.50 s. Receiving-grid refinement gives peak depths of 0.936, 0.583 and 0.607 mm. Local values and onset lack convergence. Global conservation cannot settle local origin.
23. **Geometry.** The perspective mesh uses model millimetres, deformed boundary vertices and flat depth columns on exposed cell areas. Heights have no exaggeration. Cells below 10 µm are omitted from drawing only. A smooth wall, hardware, illumination and surface finish are illustrative. No optical accuracy has been established.
24. **Field switches.** Each scene reads a reconstructed observation. The camera and field live outside the journal. Automated probes check record integrity across display operations. Read the numerical values where colour saturates or lighting alters contrast. Paired fields must have the same meaning.
25. **Reproduction.** A fresh process can resume a 127 s Direct prefix and reproduce all bytes. An oil fork at 30 s reproduces Reverse. Rewriting elapsed drive at 31 s is rejected. Original files are preserved. Save the camera separately. [Walk-through](Guide.md)
26. **Refrigerated butter.** Its water-in-oil structure, air, salt and milk solids, batch-specific cooling, crystal network, emulsion breakdown and water loss require coupled measurements. A full calorimetric integral does not identify mobile mass or pressure. The historical 20 g, 30 °C on 90 °C limit remains **82.525 ms** at the specified 512 resolution. Chicken safeguards are unchanged.
27. **Next investigation.** Calibrate an actual finite pan with a removable metered disk. Withhold annular heating and a second contact load. Then compare calorimetry and internal temperatures of a known mass of the same refined oil before allowing release. Independently determine whether surface shear competes with gravity.

## Cumulative unresolved register

The [XVIII register](../lipids-xviii/Questions.md) remains in force. This update carries forward its outstanding items.

| Origin | Disposition in XIX | What would resolve it |
|---|---|---|
| XII–XIII | Reference evolution, damage, mould memory and unloading remain synthetic | Matched preparation, independent recovery and network measurements |
| XIV–XV | Margin access and moving cut areas reused. Leading tracer, obstacle response, wetting and repeated contact remain sensitive | Test a moving footprint and local breakthrough together. Bound source fractions independent of film height |
| XVI | Pressure, gas and loaded clearance remain separate | Observe gap connectivity and temperatures under controlled force |
| XVII | Mechanical wall ambiguity, bridge return, cooling, shear and ordering unresolved. Preserve 127%, 0.858% and 200% controls | Measure multiple depths, local origins, flow direction and collection together. A projected mixture cannot certify passage |
| XVII–XIX | Ten partial material profiles, one heating-only column | Same-lot, history-controlled phase, retention, mixed-film and mechanical measurements |
| XVIII | Opening, reverse flow, support and return unresolved near 9 mN. Corner9 remains refused | Independently vary charge, compliance, load, pressure, routing and contact heat path |
| XVIII–XIX | First entry, rupture and rewetting unresolved. Surface and mean velocities can disagree | Resolve meniscus traction, gas path, both contact lines and temperature-dependent surface stress |
| XIX | No angular heat feedback, measured coating, local depth convergence or validated optical law | Map wall, base, power, loading and film across angle. Include independent radiometry |
| Workspaces | Separate research documents and clocks. Public and native appearance differ | Hardware, accessibility, file dialogs and portable desktop qualification before a general release |
