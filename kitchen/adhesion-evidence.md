# Withdrawal and drainage · What can a plate test establish?

**A reference problem for liquid carried away on a surface.** A moving plate can entrain oil. When the plate stops, gravity can return some of it to a receiver. The amount left on the outside, the amount inside pores and the amount lost as drops are different observations. The present calculation concerns only the first, under ideal conditions. None of the evidence below establishes absorption by a potato, sausage, batter, pan or utensil in this kitchen.

## What the experiment measures

- [Maleki et al., Landau–Levich menisci, Figs. 2 and 4a](https://doi.org/10.1016/j.jcis.2010.07.069) used completely wetting silicone oils on silicon wafers. The [authors’ paper](https://yakari.polytechnique.fr/Django-pub/documents/maleki2011rp-1pp.pdf) reports reflectometry and weighing, with departures from the low-speed coating law above a capillary number of about 0.01. These are withdrawal experiments. A separate plunging experiment cannot serve as a withdrawal benchmark.
- [Seiwert, Clanet and Quéré, Coating of a textured solid](https://doi.org/10.1017/S0022112010005951), Figs. 2–4, found that arrays of posts can retain liquid even when the flat-plate calculation would give a thinner coating. Wetting the solid completely does not remove the effect of texture.
- [Seiwert et al., Drainage on a rough surface](https://doi.org/10.1209/0295-5075/94/16002), [Eqs. 1–2 and Fig. 2](https://yakari.polytechnique.fr/Django-pub/documents/seiwert2011rp-2pp.pdf), measured local thinning after stopping the plate. Smooth and textured surfaces diverged. The measured quantity is local film thickness, distinct from the mean over a strip.

## Equations and applicability

Use SI units, gravitational acceleration g = 9.80665 m/s², density ρ, dynamic viscosity μ, oil–gas surface tension γ and vertical withdrawal speed U relative to the bath. For a wide, smooth, fully wetted, nonporous plate withdrawn steadily from a deep quiescent bath, set

- Capillary length ℓ = √(γ / (ρg)), capillary number Ca = μU/γ and Weber number We = ρU²ℓ/γ.
- Initial film thickness h₀ = 0.944 ℓ Ca^(2/3). This is the low-Ca Landau–Levich–Derjaguin approximation. The [coating study](https://yakari.polytechnique.fr/Django-pub/documents/seiwert2011rp-1pp.pdf) uses the rounded factor 0.94. The [drag-out formulation](https://www.sciencedirect.com/science/article/pii/S0272884218335545) gives 0.944 in equivalent form. Zero speed is the zero-entrainment limit of this idealisation.
- The API rejects Ca ≥ 0.01 and We ≥ 1. The latter is a dimensional warning that inertia competes with capillarity, not a fitted transition. Passing these bounds does not guarantee a uniform coating. Require small inertia, a thin continuous Newtonian film, no change of temperature or composition, and lateral dimensions large enough to neglect edges. Neither microscopic disjoining forces nor boiling, slip, contact-line hysteresis or surface-active components are included. Horizontal lift-off from a pool or pan is a different geometry.

For subsequent drainage only, start with an **initially uniform** film on the now stationary vertical strip. This separates two limiting experiments. In a real withdrawal the upper part can already be draining when the lower edge emerges. Take x downwards from the upper edge, with no fresh supply, no slip at the wall and negligible shear at the free surface. The volume flux per unit width is q = ρgh³/(3μ) in m²/s. Conservation gives ∂h/∂t = −∂q/∂x. The smooth Jeffreys solution is h(x,t) = min(h₀, √(μx/(ρgt))) for t > 0 with h(x,0) = h₀. A thinning front moves at speed ρgh₀²/μ.

For length L and z = ρgh₀²t/(μL), integration over the thinning region and any remaining plateau yields a mass fraction F = 1 − z/3 for z ≤ 1 and F = 2/(3√z) thereafter. Both give 2/3 at front arrival. The fraction requires h₀ > 0. An empty film has zero local thickness and needs no fraction calculation. Elapsed time must be measured from the original stop. Applying the law again to the current mean would repeatedly erase the nonuniform profile.

**Ledger contract.** The functions return geometry and a ratio. For a wetted face of area A the nominal coating mass is ρAh₀. An enclosing material model must debit the actual source for the amount supplied, track that mass separately, and credit a specified receiver for outflow. Charge each time increment only for the decrease since the preceding sample. Conserve advected enthalpy at the source state. A limited supply violates the deep-bath assumption. Record that fact instead of silently replenishing oil. Outflow crossing the edge is not a prediction of when a pendant drop falls. Re-entry, spreading on a pan and imbibition each need their own state and evidence.

## Independent checks and a retained failure

| Check | Observation | Computation | Interpretation |
|---|---|---|---|
| Smooth coating, Maleki Fig. 4a | The authors report agreement with a roughly 3.5 µm far-field plateau at U = 25 µm/s, μ = 0.100 Pa s and γ = 0.020 N/m. Their silicone oils have ρ ≈ 970 kg/m³. | Ca = 0.000125 and h₀ = 3.422 µm. | Approximate visual-scale comparison. The paper gives a rounded theoretical value and a measured profile, not a tabulated independent 3.500 µm measurement. The ±0.1 µm software check is a rounding-scale check, not an experimental confidence interval. |
| Smooth drainage, Seiwert Fig. 2a | Initial ≈45 µm, μ = 0.0195 Pa s, ρ = 970 kg/m³. At about 1 cm below the upper edge, thickness stays nearly constant for about 10 s then decays as t^(−1/2). | Front arrival at x = 10 mm is 10.12 s. The paper uses 12 mm for its plotted curve, giving 12.15 s. | The coordinate uncertainty matters. The software checks the plateau and the late-time exponent separately. |
| **Failure on texture**, Seiwert Fig. 2b | A film above 10.2 µm posts thins abruptly near 800 s from about 13 µm towards the height of the posts. | At 12 mm and 800 s the smooth calculation gives 5.55 µm. It tends to zero. | Qualitative failure and illustrative scale mismatch. The 12 mm distance is the smooth-curve reference. Do not transfer the post height into a fitted residual for food. |

## Oil properties and sensitivity

At **160 °C**, a mixed-source canola example uses ρ = 829 kg/m³ and γ = 0.02266 N/m in air, from [Aydar et al., Tables 1–2](https://doi.org/10.1016/j.lwt.2015.08.022), Table 1 crediting O’Meara. Dynamic viscosity μ = 0.00429 Pa s is from [Fasina and Colley, Table 1](https://doi.org/10.1080/10942910701586273), measured over 35–180 °C. Their 180 °C canola point rises to 0.00465 Pa s. A second study gives 0.0030 Pa s at 180 °C. Do not smooth over this disagreement or extend these data to degraded oils or animal fats.

[Aydar et al., Table 2](https://cpb-us-w2.wpmucdn.com/u.osu.edu/dist/4/14506/files/2019/07/Determination-and-modeling-of-contact-angle-of-Canola-oil-and-olive.pdf) measured canola on PTFE in air at 37.6 ± 0.8° at 160 °C, compared with 61.8 ± 1.2° near 23 °C. In steam at 160 °C they found 37.1 ± 0.6°. The finite equilibrium angle warns against assuming complete wetting of PTFE. These values do not specify dynamic receding angles on a hot food crust, a steel pan or a seasoned surface. No contact angle enters this fully wetting limit.

For an illustrative U = 0.010 m/s and L = 0.050 m, the mixed-source inputs give Ca = 0.001893, We = 0.00611, h₀ = 24.12 µm and a front arrival at 45.36 s. Per 100 cm² of wetted face this corresponds to 0.19995 g initially. Remaining fractions are 0.9265 at 10 s and 0.4490 at 100 s under the isothermal assumption. These are derived calculations.

Using one study instead, [Sahasrabudhe et al., Tables 2, 4 and 6](https://doi.org/10.1080/10942912.2017.1360905) report canola at 160 °C with ρ = 829.1 kg/m³, μ = 0.0037 Pa s, and γ = 0.0246 or 0.0227 N/m depending on the instrument. Repeating the same calculation gives **21.56–21.85 µm**, about 9–11% below the mixed-source example. The O’Meara data may overlap between these papers. This sensitivity is not an independent validation or an uncertainty interval. With h₀ proportional to (μU)^(2/3) γ^(−1/6) ρ^(−1/2), withdrawal speed and viscosity matter particularly.

## Why frying requires additional physics

- [Food and Bioproducts Processing 138, 181–197](https://doi.org/10.1016/j.fbp.2023.02.005) compared impervious metal bars and potato strips with high-speed imaging and drop collection. Vertically held samples lost roughly three to five drops within seconds. Steam disrupted drops and geometry affected retention. A smooth continuous drainage law cannot predict these events.
- [Aguilera and Gloria-Hernandez](https://doi.org/10.1111/j.1365-2621.2000.tb16031.x) estimated that oil initially wetting the surface accounted for 70–80% of total uptake in their specific commercial frozen parfried potato experiment at 180 °C for 150 s. The tracer experiment does not provide a general absorbed fraction for fresh potatoes.
- [Clausen and Ovesen](https://orbit.dtu.dk/en/publications/changes-in-fat-content-of-pork-and-beef-after-pan-frying-under-di/) measured net fat change relative to starting raw mass. Unbreaded lean cuts gained at most 2 g per 100 g versus up to 8 g for breaded pork in their treatments. Rendering and uptake can occur together, so this endpoint cannot identify either flux separately.

For physical comparison, first measure thickness versus speed and drained mass versus time on a smooth impermeable reference with recorded liquid properties, contact angles, orientation and wetted area. Hold out speeds and lengths. Repeat with characterised textures, then pair impermeable geometries with porous specimens and separately measure exterior film, internal tracer and collected loss. Record surface temperature and mass through cooling. A pan experiment also needs initial and final vessel inventories, losses elsewhere and separation of original food lipid from supplied oil. No matched kitchen or food validation is claimed. These calculations cannot assess flavour, food safety or suitability for consumption.

## Reproduce the numerical checks

From the research checkout with Java 21, run the focused tests.

```sh
cd engine
./gradlew :core:test --tests org.gastronomica.oil.WithdrawalTest
```

On Windows use `gradlew.bat`. The independent class `org.gastronomica.oil.Withdrawal` accepts SI quantities. The tests cover coating scale, smooth-wafer comparisons, failure on posts, spatial quadrature of the local solution, integrated outflow versus the gravity flux, and rejection of unsupported or invalid states. They do not alter the solver or recover material from a bath on their own.
