# Verification criteria for the interface studies

These are separate stationary and force-discretisation tests for a future capillary solver. No parameter of the liquid or solid demonstration is inferred here.

* At fixed prescribed volume and wetting angles of 30°, 60°, 90° and 120°, compare the gravity-free integration with spherical cap geometry and pressure. Require relative error below 10⁻⁷ for radius, height and pressure at 256 angular intervals.
* At normal gravity, 10 µL and the same angles, require a computed volume relative mismatch below 10⁻¹⁰ and a dimensionless vertical force residual below 10⁻⁷ at 256 intervals. Require a decrease in maximum shape and pressure differences over the successive 32, 64, 128 and 256 interval refinements. Use a manufactured density contrast of 900 kg/m³ and tension 0.030 N/m.
* In the periodic cylinder test, verify zero acceleration from an exactly constant curvature and matched operators to 10⁻⁹ in units of surface tension divided by density times radius squared. Verify dimensionless post-projection divergence below 10⁻⁸. Report currents from the differing curvature approximation even if pressure looks good. The calculation tests a single projection from rest.
* Refuse inadmissible input and avoid extrapolation to a moving contact line. Compare dimensionless regimes to measured oil property points independently of the synthetic tests.
