# Replaying a spatial preparation in Studio 0.1.5

## One kitchen clock, two kinds of owner

[Session](src/org/gastronomica/studio/Session.java) coordinates the Phase VII Core Kitchen with a local Core extension, [PanSheet](../engine/core/src/main/java/org/gastronomica/PanSheet.java). The model is documented in [Bed.md](Bed.md). One spatial preparation can occupy the pan or the board at a time. A bulk preparation may use the other location. The bowl still uses bulk mixing. The separate tin retains its selected depth grid. No physical exchanges between concurrently cooking stations are inferred from the room geometry.

**Spread** is an explicit model change. Studio stages an export on a private Kitchen branch. The actual pre-export packet, including the mixture history, is the sole physical input to the new sheet. No second copy remains in active bulk storage. The application checks the transfer against the receipt within 10⁻¹⁰ kg and 10⁻⁵ J before publishing the transaction. A failed projection leaves the original bulk state intact.

Projection distributes a uniform bulk state into 37 columns of four cells. The old bulk surface temperature and skin proxy have no resolved depth profile. The original packet retains them for provenance. Surface temperature thereafter comes from the upper cells. The station summary is an aggregate reading. Interpret the local fields and the [model limits](Bed.md) when inspecting it. **Spread cannot be undone by mixing back to a bulk state.** Save before spreading to compare alternative interventions.

**Move** preserves the entire bed on transfer between pan and board, including parcel identity and internal history. It takes no simulated time. It represents a prescribed whole transfer without a resolved pour or impulse. The target must be empty with bulk stirring off. The board supplies 20 °C rest exposure. Pan contact uses the prescribed 0–220 °C boundary when the spatial preparation is present. Returning to the pan is supported. Adding, blending, dividing or applying bulk stirring to the spatial material is rejected. **Remove** records a physical export of what remains. Save before removal if you want to continue that preparation later.

The ordinary whole-second clock runs concurrent preparations. **One accepted spatula sweep consumes one simulated second everywhere**, even when stepping manually. The local blade centre moves at constant speed from the recorded start to end for 0.9 s and clears during 0.1 s. A valid sweep is at least 5 mm long with both endpoints within 100 mm of the centre. Input coordinates are in millimetres on the pan plane. The tool acts at 100 Hz and thermal updates at 10 Hz. Pointer sample counts and frame timing do not determine the number of physics steps. A multi-second request advances independent copies before either owner is replaced. Unsupported bulk transitions during a sweep or a longer step therefore cannot commit a partial trajectory.

The **900 s spatial budget** counts all active bed seconds in a session, including board rest and previous removed sheets. At the limit the shared clock cannot advance with this sheet active. Export it with Remove to continue with the remaining preparations if the independent tin and kitchen limits allow. The tin retains its own 900 s limit. The whole session allows 86,400 simulated seconds and 512 operations other than ordinary advancement. Each stroke counts as one operation. Save or replay time grows with the recorded history.

## Physical accounting

The combined ledger includes the original kitchen inputs once. For every sheet, subtract its input mass and energy from Kitchen's export totals to cancel the internal transfer. Add the sheet's signed external material outlets, outlet enthalpy, boundary heat and conversion term. Add its current stored mass and energy to storage while active. Once removed, move those two remaining quantities to exports. Retain all earlier heat and outlet terms. The combined ledger rejects absolute residuals of 10⁻⁹ kg or 10⁻⁴ J and above. The kinematic blade has no resolved momentum or mechanical work ledger. Thermal balance checks cannot establish utensil forces, motion accuracy, food safety or sensory quality.

## Record and recovery

The plan and the room write identical stroke commands for identical input coordinates. The 0.1.4 admission, tool and thermal laws are unchanged. The renderer reads the saved endpoint graph through the new observation fields. Camera, optical reconstruction and mesh settings are transient and cannot supply a physical input.

Studio writes **0.1.5-preview** records. The GSR2 TSV identifies the inherited Core revision and the PanSheet-v1 extension separately. It records the tin grid, spatial discretisation, frequencies, clock and boundary choices. The header declares the available spatial method. Only a `spread` row actually projects a batch. The record is ordered at a one-second kitchen clock. Same-time events execute in file order.

| Event | Arguments after event name | Time consumed |
| --- | --- | --- |
| spread | Pan, digest of the initial Core sheet frame | 0 s |
| stroke | start X, start Z, end X, end Z in mm | 1 s |
| sheetMove | source, destination | 0 s |
| sheetExport | source, final Core sheet frame digest | 0 s |
| advance | integral duration in seconds | stated duration |

The final `# sheet` row, when present, gives location, age in seconds, mass in kg, temperature in °C, parcel count, contact area in m², turn count and formed and broken bond counts. A separate spatial balance and frame digest accompany the combined kitchen totals. A TSV also includes the whole Kitchen frame digest and a checksum over the preceding UTF-8 bytes. This is a deterministic error check. It cannot authenticate the sender. Use trusted files only.

GSA2 stores the canonical TSV and Kitchen image followed, only for an active sheet, by one more length-prefixed Core sheet image. Frame lengths are big-endian 32-bit counts. Limits are 256 KiB for the record and 4 MiB per image. Loading replays commands from empty, compares every regenerated record byte and checks both saved images byte for byte. The accepted Kitchen restores its image. The spatial owner continues from the independently replayed, image-checked state. Recovery requires the compatible solver and command history. Camera, graphical quality and probe positions stay outside the experiment.

Studio accepts original 0.1.0, 0.1.1, 0.1.2, 0.1.3 and 0.1.4 files for import. The original tin resolution, including the optional 24-cell grid in 0.1.3, is retained. No bed is introduced automatically. Use Save As with a fresh path. Both export and binary save reject overwriting recognised earlier records even when renamed. Older clients cannot load this preview's records.

## Reproduce the integration checks

Historical migration comparisons require earlier fixtures outside this release. After building Studio, set `out` to its build directory, `samples` to a fresh path and `older` to the 0.1.3 handover's Experiments folder. With the same JDK 21, run each line as a separate invocation.

~~~sh
cp="$out/input/*:$out/test"
check=org.gastronomica.studio.SessionSpatialCheck
java -Xmx512m -cp "$cp" "$check" create "$samples"
java -Xmx512m -cp "$cp" "$check" resume "$samples"
java -Xmx512m -cp "$cp" "$check" import "$samples" "$older/tin-24.gstudio" "$older/tin-24.tsv"
~~~

[The checks](test/SessionSpatialCheck.java) begin with an empty kitchen. An 80 g egg bulk mixture stirs for 7 s in the bowl alongside 110 g water under 100 °C oven exposure. After transfer and spreading, the prescribed pan setting is 125 °C. A separate 24-cell tin starts at the same tick. At kitchen time 67 s a stroke from (−80, 0) to (80, 0) mm runs for 1 s. The checkpoint at 68 s includes the moved parcels. Two further strokes, a temperature change and 5 s on the board end at 83 s. Replaying the same interval without the two strokes changes the bed while preserving identical tin and oven results. The script also checks rejection, rollback, damage to saved images, alterations to records with recomputed checksums, the 900 s limit and independent continuation after removal.

For the additional original 0.1.3 default-grid migration check, append its `kitchen.gstudio` and `kitchen.tsv` pair after the 0.1.2 pair in [NumericCheck](test/NumericCheck.java). The three-pair command from [Numerics.md](Numerics.md) remains supported.
