# What's in 0.3.0-alpha

The previous public 0.2.0-alpha centred on Kitchen, Replay and Arrangement. This Windows x86-64 version brings the experimental frying pan into Studio and keeps the earlier workflows for comparison. The additional features advance the minor version while retaining the alpha designation. The independent research software remains separately available.

**Start with Direct.** A 20 mm synthetic specimen at 15 °C sits on a metal floor initially at 49 °C. The absorbed input is 32 W for 180 s and zero for the next 180 s. The metal can still transfer stored heat after switch-off. Compare with Closed to isolate the role of the release path or Continue to investigate sustained heating. See **Start.md** for the workspace controls.

| Example | What is calculated | What limits interpretation |
| --- | --- | --- |
| Direct, Closed, Continue | A deforming synthetic body and released film exchange heat with a finite floor | Assumed mechanical response and release law. The receiving area is a 60 mm square. No flow underneath the body. |
| Reverse | Gravity-driven oil film, reversed inclination, viscosity evaluated from local metal temperature | Instantaneous thermal equilibration. The oil does not feed heat back into the metal. No wetting law or lift. |
| Column | Heating of a layered specimen in thermal contact with the floor | Measured inputs for refined coconut oil with a trial transition law. The index cannot predict accessible liquid. |
| Cream-timing | Two timings for adding cream to egg | The original Kitchen pan uses a prescribed boundary and depth averages. |
| Tin-section | A moving section through a stationary calculation | A laterally uniform depth column. Section motion is presentation. |

## Make a seven-second short

In the pan workspace open **Examples/Direct.pan**. Studio checks this scientific history by recalculation. In Director use **Open film** and select **First-light.film** from the same folder. The project requires Direct.pan alongside it. The camera moves around the specimen while the simulation clock advances. At frame 180 the power cuts and the view switches to calculated film depth at a 10 µm visibility cutoff. The depth scale applies to the film alone. The solid body keeps its separate illustrative colour. Frame 360 reaches the last observation, then the camera holds still. You see 420 presentation frames at 60 fps and 361 calculated observations spanning 360 simulated seconds. Only the camera moves smoothly between keys.

Pause on the last shot. Change the caption or camera keys, choose **Apply** and use **Save as** to a fresh folder. Keep the resulting .film with all matching .pan files. **Still** writes a PNG. **Frames** exports a silent image sequence. Start with 960 pixels wide and a new destination. Allow at least 1 GiB free for this exercise at 960 × 540 and 14 GiB at 3840 × 2160. Preview speed depends on the hardware. A changed experiment must supply its own verified journal.

## When the picture and calculation differ

The published Direct reference first transfers liquid around 11 s. A cell first reaches the 10 µm visibility threshold around 44 s. At 360 s the external inventory is approximately 0.336283 mL, with 0.335852 mL visible at that cutoff. Liquid can exist before you see it. A different display cutoff changes which cells are shown. Use the inventory for comparisons.

The fall in body height reflects substantial lateral deformation. The calculated mass loss is about 4.2%. Doubling total absorbed heating changes final discharge by less than 1 µL in the standard comparison. Its sign changes with numerical resolution. This difference does not establish an effect in real fats. Experimental power inputs are absorbed power. Do not read them as hob settings.

Colour, shading, reconstructed surfaces, camera moves and presentation timing aid inspection. They cannot validate optical appearance or resolve missing material physics. No result here qualifies ordinary butter freely melting in a pan. The separate historical butter case retains its 82.525 ms limit. Existing restrictions on poultry experiments remain. The models provide no cooking advice or food-safety assessment.

[Published pan methods and controls](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix) · [Release audit](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/release) · [Previous public Studio guide](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/DCW.md)

Keep **PROVENANCE.txt**, the attribution and licence files, and **RUNTIME.txt** with the package. Scientific reproducibility and application testing do not establish physical validation.
