# Release and continuation

## One preparation, two time scales

[ReleaseRestart](ReleaseRestart.java) first advances a 4 Hz kitchen with a 4 Hz GRA2 preparation and the 8 Hz Phase VI oven for 1,200 s, uninterrupted. `thermal.gki` preserves that entire kitchen. A separate experiment imports the exact hot vessel frame into a 128 Hz kitchen at local time zero. This is an experimental branch. It does not divide the original inventory or advance two copies within the same account. A second, empty appliance in the test kitchen checks event ordering. Its door opens at tick 1. A setpoint change precedes closure at tick 2. This scheduler test has no thermal effect on the probe. The 20 s oven intervention belongs to the thermal comparison reported separately.

A `Kitchen.Release` event at tick zero replaces the active thermal occupant in place. The event books no transfer, heat or work. A GKI2 envelope can now carry an AGK1 vessel containing both the immutable GRA2 input and the current AXL1 mechanical frame. The former retains the thermal clock, layer fields, cavity transport and existing damage. The latter stores each axial piece's displacement, velocity and reaction, opening gas species, candidate routes, bond state and cumulative meters. The active routes follow from the current apertures and seals. The initial bond hypothesis uses the observed overlap and setting. The model has no measured pre-stress or initial axial velocities. It begins the release from zero axial speed.

On restore the solver reads live motion from the saved frame. It projects the archived origin once to check static topology, masses, reference positions, temperatures and bond properties and establish the energy reference. No prior steps or interventions are replayed. Checksums detect accidental corruption. Use trusted files. These checks cannot prove that any arbitrarily edited state is physically reachable.

The Java accessors `releaseSource`, `releaseFrame` and `releaseBalance` distinguish the original state, active mechanics and incremental accounting. `bodyFrame` returns the complete vessel for the active mode. The probe accepts only the `Isothermal` climate, sealed against external mass exchange. Internal gas transfers are allowed. Vented fixtures remain available directly through AxialAssembly. Attempts to resume ordinary thermal exposure, release the same occupant again or divide it fail transactionally. Earlier GKI1 and GKI2 checkpoints retain their encodings. Older programs will not understand the new event, climate and vessel types.

## Accounting and limits

The thermal inventory already includes the active gas and the original face and shape energy terms. Keep the original storage as a fixed datum, with no legacy spring force or refund on release. For this restricted probe the increments obey

~~~text
Δm = Δm_condensed + Δm_active-air + Δm_active-vapour
ΔE_mech = W_gauge − L
ΔU_gas = Q_bath + H_net − W_gauge − W_ambient − Q_quadrature
ΔE_kitchen,probe = ΔE_mech + ΔU_gas
                 = Q_bath + H_net − W_ambient − Q_quadrature − L
~~~

All energy terms are in joules. The sealed test has zero net external enthalpy transport H_net. Gauge work is internal. Q_quadrature is the difference between integrated isothermal gas work and endpoint pressure times volume change. L records the mechanical implicit-step, contact and fracture sinks. The kitchen boundary ledger includes these model sinks. They are not measured heat flows. Equating the two energy references at the switch is an explicit convention. It cannot establish that the thermally evolved body would actually release this energy. The brief mechanical test holds the thermal fields fixed, with externally supplied or removed heat. It cannot resume wet baking from the displaced pieces.

The two 50 kPa reference-modulus arms differ only in assumed strength, 2 or 200 kPa. Both assume full pressure area and 500 per second internal exchange. A step of 1/131072 s yields 1,024 mechanical substeps per tick. In the low-strength arm six hypothesised shear bonds had failed by 7.8125 ms and seven by 23.4375 ms. The high-strength arm had none broken at those instants. The low-strength arm retained about 0.258 J of kinetic energy at 23.4375 ms. This rapid motion warrants caution about the assumed pressure area, confinement and bond law. The test demonstrates preservation of consequential failures during restart. It provides no evidence of actual rupture counts or velocities in a batter.

## Reproduce

From the repository root with JDK 21, Python 3.9+ and a fresh output path, use the full [run script](run.py) or the following isolated check.

~~~sh
d=../axial-restart
mkdir "$d" && mkdir "$d/classes"
find engine/core/src/main/java -name '*.java' | sort > "$d/files"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$d/classes" @"$d/files" \
  kitchen/iii/ExpansionStudy.java kitchen/iv/SeparationStudy.java kitchen/v/SpatialStudy.java \
  kitchen/vi/ConnectedStudy.java kitchen/vii/ReleaseRestart.java
cp7="$d/classes:engine/core/src/main/resources"
java -Xmx400m -cp "$cp7" ReleaseRestart prepare "$d/kitchen"
java -Xmx400m -cp "$cp7" ReleaseRestart resume "$d/kitchen"
python3 -B kitchen/vii/restart_check.py "$d/kitchen"
~~~

To exercise the matching CLI in three additional processes, use a build from this branch.

~~~sh
(cd engine && ./gradlew :cli:installDist)
python3 -B kitchen/vii/restart_check.py "$d/kitchen" \
  --cli engine/cli/build/install/gastronomica/bin/gastronomica
~~~

The [independent check](restart_check.py) decodes the two live fixture snapshots per arm. It recomputes impulse, energy, species and failure checks directly from checkpoint bytes and compares them with `release.csv`. Continuing `pending.gki` or `moving.gki` to absolute tick 3 must reproduce `sealed.gki`. Continuing `variant.gki` must reproduce `alternative.gki`. The Java harness also tests rebranching from `base.gki` and compares every saved motion step with a direct Core run.

Research only. No assessment of food safety or suitability for consumption. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
