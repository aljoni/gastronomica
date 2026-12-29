# Constrained preparation study • design before calculation

Use the signed axial inelastic law in MemoryBody with the same phase equilibrium and energy function. Test a sealed, uniform, guided, equal-volume cylinder of radius 10 mm and height 20 mm. Neglect gravity, inertia, spatial gradients and loss. This deliberate single-mode restriction permits controlled preparation and a separate mechanical release. No specimen measurement enters this study.

At 15 °C start undeformed, with zero internal strain and fully solid active fraction. Compare the following preparations, using a common elapsed time of 360 s. All temperatures during preparation are spatially uniform and prescribed. Waiting at 15 °C precedes the shorter protocols to align completion times.

* A. Hold 15 °C at original dimensions.
* B, C and D. Warm to 40 °C over 40 s, hold for 80 s then cool to 15 °C in 100, 20 or 200 s respectively. Hold the original dimensions throughout.
* B+, C+ and D+. Repeat those cycles. During the first 20 s of the warm hold reduce height to 75% by a linear ramp in log compression. Keep this height through cooling. A gripping fixture restores the external dimensions by the opposite log ramp over 20 s at 15 °C. Hold another 20 s at the original dimensions.
* Repeat with internal reference motion disabled. Test for identical results after matching. The undeformed thermal cycles and the reversible cases should return to the same state under the specified instantaneous equilibrium law. The actuated arms may or may not retain a different state.

Report grip force and recoverable energy at the match. The same geometry after removal of the grip is **not** a constraint. Require mass, height, radius, active composition, initial phase fraction and temperature to match at the changeover within 10⁻¹² in kg, m, unit fraction and K respectively. Test exactly the same subsequent conditions for every state. Let the height relax under zero load on the cold support for 30 s. Impose 40 Pa dead compression per original area and a 55 °C support for 180 s. Then remove that load and return the support to 15 °C for 240 s. Evaluate height, current contact, mean temperature, inelastic state, active phase share, stored energy, work, dissipation and exchanged heat. Compare force-controlled outcomes at 30, 210 and 450 s after release.

Use 4, 8, 16, 32 and 64 steps per second, halving the step with identical schedule boundaries. Report differences between successive calculations on several observables. Preserve any failure or nonmonotonic convergence. Check a closed cycle, an independent steady-load solution and a single-phase thermal limit. Require physically admissible states, no negative dissipation beyond 10⁻¹² J and a maximum absolute first-law imbalance below 10⁻⁸ J. Separate model limitations from numerical error. Do not attribute a synthetic difference to real butter processing.

## Additional sensitivity selected after the initial results

The first results showed a hotter conditioned specimen at the end of the shared load period. To distinguish contact-area feedback from plastic heating and differences in stored energy, repeat the subsequent programme holding the **thermal conductance** at the value corresponding to the original area. Keep the actual moving geometry in the load and drag terms. This is an explanatory sensitivity test selected after seeing the first results. Compare the contrasts in temperature and height on the same time grids. Keep the original calculation intact.

The fast and slow conditioned histories had a small height contrast, with different times under grip. Compare the actual pairwise contrasts between grid refinements. Do not report a resolved cooling-rate effect if it is comparable with the discretisation change. Add a 128-step-per-second check to this secondary analysis, with the same schedule.
