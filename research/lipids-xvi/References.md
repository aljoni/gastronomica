# Two independent checks on the flooded strip

Both checks use synthetic SI inputs and the default 20 × 20 mm area, 7.2 g guided mass, 350 N/m spring and 9.81 m/s². No data were fitted. These are comparisons to continuum solutions within the fully primed Reynolds approximation. The tests cannot establish flooding, entry, a physical stop height or applicability to a real specimen.

## Coupled loads at one instant

[GapReference.java](lab/GapReference.java) solves a constant-viscosity tapered gap analytically without the solver's resistance sum. Write h = a + bx with a = 185 µm (160 µm stop plus 25 µm lift) and bL = 120 µm. Supply p₀ = 203 Pa, p₁ = 103 Pa gauge, belt speed U = 1.5 mm/s, opening speed v = 4 µm/s and angle −7.5°. Reverse all three signs and exchange port pressures, keeping the wedge orientation. Set μ = 0.02 Pa s, ρ = 900 kg/m³ and Gₓ = ρg sin θ. Here Gₓ is a body force per volume.

Write Iₖ(x), Jₖ(x), Kₖ(x) for the integrals of h⁻ᵏ, xh⁻ᵏ and x²h⁻ᵏ from zero to x. Suppressing the argument denotes evaluation at L. Conservation gives q = q₀ − vx per unit width. Integrating the pressure gradient gives

    q₀ = [(p₀ − p₁ + GₓL)/(12μ) + vJ₃ + U I₂/2] / I₃
    p(x) = p₀ + Gₓx − 12μ [q₀ I₃(x) − v J₃(x) − U I₂(x)/2].

Integrate p(x) over the lid for normal support. Integrate the independent belt traction 4μU/h − 6μq/h² against belt speed and area for mechanical power. Integrate μ[12q²/h³ − 12Uq/h² + 4U²/h] for dissipation. Check closure against port power, gravity and normal work. [Results](Reference.csv) show that all six absolute errors fall by over 70% per mesh doubling from 8 to 1,024 cells in both directions. Maximum centre pressure error falls from 0.8974 Pa to 0.00006322 Pa. Absolute force error falls from 0.217 mN to 0.00001336 mN. This is a field check with prescribed instantaneous motion.

## Time to first mechanical support

[StopReference.java](lab/StopReference.java) uses the free squeeze control. Begin at lift 120 µm over an 80 µm stop. Both ports have zero gauge pressure. The apparatus is level with no belt drive or added load. Set μ = 0.02 Pa s independently of temperature. Let z denote lift, k spring stiffness and d the stop gap. Squeeze resistance gives a monotone drainage law and a finite time to the rails.

    dz/dt = −(mg + kz) (d + z)³ / (W μ L³)
    t* = W μ L³ ∫₀^initial dz / [(mg + kz) (d + z)³].

Composite Simpson integration with 4,096 and 8,192 panels agrees to within 10⁻¹¹ s. The continuum event is **2.57895693 s**. With n cells the discrete instantaneous pressure profile from the two half-end intervals gives pᵢ = −6 μ v Δx² [i(n − i − 1) + n/2] / h³, i starting at zero. Summation gives drag WμL³(1 + 2/n²)/h³. The exact time for this spatial system is therefore t*(1 + 2/n²).

In the solver repeat only the last step from its original input, bisecting the duration until contact is bracketed within one nanosecond. This measures the discrete event independently of output cadence. Precision of location is distinct from physical or integration accuracy.

[Twenty tests](Stop.csv) show opposing errors. Spatial bias delays contact. Holding resistance fixed over each integration step advances it. At n = 32 and 5 ms these are +5.037 and −6.889 ms. Doubling to 64 cells at that step makes total timing error **worse** (−1.852 to −5.629 ms). Halving the step at fixed resolution reduces the time component approximately by half. At n = 128 and 0.625 ms total bias is −0.544 ms. Report the two components independently. A small combined error can hide cancellation.

## Repeat

Compile these two Java sources alongside Clearance.java under JDK 21. With the class output on the class path, run org.gastronomica.research.GapReference and org.gastronomica.research.StopReference. They write the tables to standard output and reject inconsistent refinement. Both checks were prepared with AI assistance.
