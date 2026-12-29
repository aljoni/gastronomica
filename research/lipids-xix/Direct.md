# Direct contact with the finite pan

[Direct experiment](lab/Direct.hob) · [Closed control](lab/Closed.hob) · [Driver](DirectChecks.java) · [Numerical results](Direct.csv) · [Pan properties](heat/README.md) · [Separate insert controls](Coupling.md)

**Synthetic numerical experiment.** The released film more than tripled its volume during the 180 s **after** power was switched off. Its final depth is much more sensitive to the receiving grid than its total mass. These calculations do not predict butter, establish a physical onset time or identify a wetting law.

## What is coupled

A centred 20 mm cube at 15 °C begins on a horizontal 49 °C metal floor. Its initial density is 900 kg/m³, mass 7.2 g, active constituent 1.44 g and self-weight 0.070632 N. Gravity is 9.81 m/s², with no additional top load. The 100 mm radius base absorbs 32 W inside radius 50 mm for 180 s, then zero through 360 s. Air is 22 °C. The prescribed two-face environmental loss applies over the whole base even under the specimen. It is a background loss approximation. Direct mode has no separate insert capacity, heater link or insert loss. The old sheet array stays at its reference value and does not represent the floor temperature.

* The standard calculation uses 64 annuli, 4³ reference body cells, 30² film cells on a 60 mm square and four coupling steps per second. The pan and film grids are distinct. The synthetic specimen has one planar expansion mode plus vertical displacement and history-dependent set. Its effective basal contact coefficient of 100 W/(m² K) acts in series with half a reference layer. The external film uses 100 W/(m² K) on available area. The trial contact, latent and viscosity entries for other HOB1 families are inactive here.
* The inherited release rule uses available liquid, accessible margins and a positive gravitational head relative to each receiving column. With density 900 kg/m³, the specific potential difference times density gives a pressure scale. The nominal rate coefficient is 2.5×10⁻⁵ Pa⁻¹ s⁻¹. The Closed trial sets the factor to zero. High multiplies it by four. These are prescribed sensitivities. All four sides are eligible, without imposed tilt. There is no measured permeability field. The body phase index averages original reference-cell progress including withdrawn shares. An index of one does **not** mean all material has left the body.
* For a complete receiving square i and an annulus j, Pᵢⱼ is their overlap divided by square area. The body samples these projected temperatures using the current footprint at split entry. Its heat debit returns by the corresponding weights. The film adjusts to the changed footprint, accepts release, moves and exchanges heat. The metal then advances with outward power Pᵀq/Δt, where q contains **both** signed debits in joules. Each row of P sums to one. No second debit for the enthalpy carried out of the specimen is permitted. This is a lagged split. Nested averages do not integrate arbitrary partially covered subcell temperature fields exactly.
* The metal represents only radial averages. Equal and opposite one-joule loads in mirror-related squares produce exactly zero net change in every annulus. Consequently the area calculation preserves exchange but loses angular gradients. The symmetric solution alone cannot test non-axisymmetric feedback.

## Results and limits

At 11 s Direct first delivers positive mass. By 180 s its film contains 0.099916 mL, the centre reads 53.8614 °C and 175.087 J have crossed the floor. At 360 s the centre is at 39.0341 °C, while the body mean rises from 28.066 to 34.234 °C during the unpowered interval. Peak body height falls from 17.212 to 11.743 mm. The contact area grows from 417.97 to 613.29 mm². The body then holds 6.897345 g. All 0.302655 g in the film is mobile in this calculation, including 0.098763 g attributed to the lower initial half. The net floor transfer of 248.06868 J divides into 244.82632 J to the body and 3.24235 J to film. The film's final 30.00398 J also includes 26.76162 J of parcel enthalpy on the solver datum.

Closed ends at 7.2 g, 11.431 mm and zero discharge despite a mean phase index of one. High gives 0.763820 mL and 7.772 J of floor-to-film exchange. **Access matters more than the last digits of the thermal calculation.** Neither variation is an uncertainty interval.

The comparison Disk replaces only the spatial exchange with a uniform temperature and uniform reciprocal debit over a disk of area 0.0036 m². Its 180 s centre reads 0.2004 K higher than Direct. Its 360 s transfer is 0.910 J smaller, and it gives 0.335350 mL. This is a test of spatial averaging with identical direct contacts. The separate Release trial changes the thermal circuit itself and yields 0.280260 mL. That larger difference cannot be attributed to footprint projection alone.

| Quantity varied alone | Values | First positive transfer step, s | Final film, mL |
|---|---|---|---|
| Body cells per axis | 3 / 4 / 5 | 13.75 / 11 / 9.50 | 0.354145 / 0.336283 / 0.341697 |
| Metal rings | 32 / 64 / 128 | 11 / 11 / 11 | 0.336264 / 0.336283 / 0.336288 |
| Film cells per side | 24 / 30 / 36 | 11 / 11 / 11 | 0.334679 / 0.336283 / 0.335556 |
| Coupling steps per second | 4 / 8 / 16 | 11 / 10.875 / 10.875 | 0.336283 / 0.336140 / 0.336130 |

Body refinement changes the basal averaging depth, accessible paths and internal stability step. Onset remains unresolved. Coupling refinement does not independently extrapolate each internal solver. The alternative 24² and 36² film runs use an independent overlap calculation in the driver. Their final maximum film depths are 0.936 and 0.607 mm, against 0.583 mm at 30². Partial cell coverage changes the available area used in depth. Peak depth and local attribution require further study even when aggregate transfer barely changes.

The square edge is impermeable. Every second the driver sums mass in its outermost cell band, counting corners once. Direct stays at zero in those samples. High first registers a positive value at 255 s and peaks at 6.10×10⁻¹⁷ kg or less. Film24 first registers at 310 s and peaks below 4.65×10⁻¹¹² kg. Tiny tails are sensitive to discretisation. A positive arithmetic value there cannot establish a resolved wet front. These checks do not demonstrate transport to the physical rim.

## Verification and reproduction

The independent area test subtracts circular segments in a quadrant and differences four rectangles per square. Against the production integral at 2, 17, 32, 64, 128 and 257 rings, maximum cumulative area discrepancy was below 6.12×10⁻¹⁷ m². A nonuniform temperature probe differed by less than 2.66×10⁻¹² K, signed transfer by 2.28×10⁻¹² W and the transpose identity by 1.40×10⁻¹² W K. These check geometry and implementation only.

Across all cases, the largest sampled absolute coupled energy or debit discrepancy was below 5.30×10⁻¹¹ J. The largest sampled mass or origin discrepancy was below 5.43×10⁻¹⁹ kg. Maximum difference between cumulative side deliveries was below 2.72×10⁻²⁰ kg. Direct restored at shutdown and continued for five seconds gives byte-identical state to uninterrupted continuation. The driver also checks invalid time increment, coefficient, temperature, array length and zero projection interval. CSV maxima are cumulative over one-second observations. Onset uses the coupling clock. −1 denotes no detected event.

From this directory, use JDK 21 and a fresh output directory. The twelve runs took about 46 seconds on one M2 Max test. Byte comparison is for a matching runtime. Investigate individual fields on other platforms.

```sh
set -eu
core=../../engine/core/src/main/java/org/gastronomica
dest=$(mktemp -d)
javac -encoding UTF-8 --release 21 -d "$dest" "$core"/Island*.java "$core"/Bridge.java "$core"/PanHeat.java "$core"/PanOil.java "$core"/PanSample.java "$core"/PanPatch.java lab/Hob.java DirectChecks.java
java -Xmx512m -cp "$dest" org.gastronomica.research.DirectChecks > "$dest/direct.csv"
cmp Direct.csv "$dest/direct.csv"
```
