# From a Lab observation to the desktop picture and sound

The port consumes the same complete Lab worker observations used on macOS. The [mesh builder](src/Mesh.java), [field packer](src/SceneFields.java), [camera](src/View.java) and [sound controls](src/KitchenAudio.java) run after the observation is published. A drawn frame, playback interrupt or a changed camera cannot advance the solver. The familiar shapes, colouring, gas pores, highlights, vapour wisps and acoustics are procedural interpretations. They carry no guarantee about real appearance, food safety or suitability for consumption.

## One material library

Run `python3 shaders.py` from this directory. The script reads the same [Kitchen.metal](../macos/Shaders/Kitchen.metal) used by Lab on Apple Silicon. It emits four vertex/fragment pairs into `build/shaders` for packaging. The installed app needs neither Python nor Apple developer tools.

| Program | Computation |
|---|---|
| `shadow` | The same volume-dependent warp and mechanically swept strip as the visible surface, viewed from the key light |
| `surface` | Deformation, physical depth lookup, natural light and material models, diagnostic channels, sections, cell highlight and support map |
| `cloud` | Instanced steam quads, modulated by observed vapour and medium rates and by the presentation clock |
| `resolve` | One full-screen triangle samples the resolved scene in linear light and writes sRGB display values |

The [generator](shaders.py) adapts only the subset of Metal used here. It supplies the GL bindings, entry points, projection conversion, numeric casts, texture access and output encoding. Uniform `u` uses the Metal field names, including column-major view and light matrices. The vertex wrapper maps clip depth from [0, w] to [−w, w]. Sampling the shadow texture mirrors the vertical coordinate and each offset of the eight comparison taps to account for OpenGL’s texture origin. The shader keeps projected shadow depth in [0, 1]. The desktop scene target uses sRGB storage with linear-light blending, including translucent albumen and steam. The last pass performs the display transfer once. Differences in multisample positions, shadow filtering, target precision, driver maths and sample coverage can affect individual pixels.

The [draw code](src/Scene.java) supplies three four-float vertex attributes for position with material ID, normal, and material coordinates with piece/score information. It binds these textures.

| Sampler | Shape and interpretation |
|---|---|
| `tex` | 256 × 256 deterministic RGBA noise, linear filtering and repeat |
| `sm` | 2,048 × 2,048 shadow comparison depth |
| `layerMap` | Four RGBA32F texels per cell. Each row carries field, colour, depth/physical and network channels. Material order is station → lane → cell. |
| `sweepMap` | Two RGBA32F texels per knot or station. Knot rows precede the station rows. |
| `sceneImage` | Resolved scene for the final display pass |

The last two data tables use integer texel reads with no interpolation between adjacent rows. The material shader searches physical cell centres and interpolates explicitly. In a strip it brackets each station before blending lanes. Turning reverses the sampled depth. Selecting a section exposes a cut surface without cutting the numerical specimen. For 11 stations × 2 lanes × 96 cells the layer table needs 2,112 rows. A device limited to 2,048 rows can use a lower cell count. See the [reference field mappings](../macos/docs/Rendering.md) and [strip limitations](../macos/docs/StripRendering.md).

For a material change, edit the Metal source first. Update the adapter if signatures, stage interfaces or integer arithmetic change. It checks its source anchors and rejects unrecognised bindings. Regenerate and test both targets. Desktop GLSL starts at `#version 330 core`. An ES 3 context selects `#version 300 es` with explicit high precision. Shader compilation and linking on one driver establish no guarantee about another. Use the application's `--probe DIRECTORY` for a single small render and `--gallery DIRECTORY` for the full matched set on a test desktop. [RenderCheck](src/RenderCheck.java) records the driver, rejects empty or duplicated frames and tests the effect of view changes on checkpoints. Compare against [the corresponding Metal experiments](../macos/Tests/RenderTests.swift), including the underside, cavity lighting, curl direction, section boundaries and wet films. A successful offscreen draw is distinct from real desktop operation.

## Sound

[ContactFootprint](src/ContactFootprint.java) provides one contact projection for beads and audio. A station weights a lane's pan-facing area by direct support plus the wetted fraction of the gap. Temperature uses that contacting area as its denominator. Mobile moisture uses the full strip footprint, so the contribution of lifted material falls. Turning selects the opposite cell. The acoustic layer also reads total evaporation, drip, melted fat, foam and pool vapour, without counting the strip receiver and its vessel alias twice. The oven uses a separate filtered enclosure and sparse vapour response. The [original sound design](../macos/docs/Audio.md) documents the perceptual choices.

The UI replaces one volatile immutable control packet. Superseded updates can coalesce. A daemon owns the seeded generator, 32 reusable damped resonators, filters, delay lines and Java Sound output. It sends interleaved 48 kHz signed 16-bit stereo in 512-frame blocks. Playback rate changes event density. Pause fades to silence and holds the voices. Mute also clears old tails. The output thread sleeps when silent. A missing output line leaves simulation and rendering available. The JVM option `-Dlab.silent=true` skips device creation. Audio is outside the experiment checkpoint.

The packaged `--test` run includes offline checks for block-size independence, pause/resume, mute, seed changes, hot and depleted surfaces, residual boiling, speed, and oven air/vapour. The following matched levels were measured locally on Apple M2 Max using the four synthetic [Mac control profiles](../macos/Tests/SoundTests.swift) and the [Java equivalent](src/KitchenAudio.java). These are stereo RMS values at full gain relative to digital full scale. Each profile runs 2.5 seconds at 48 kHz with seed 29. The measurement omits the initial 0.5 seconds containing the impact.

| Control | Swift Float32 | Java PCM16 |
|---|---:|---:|
| Dry | 0.00038 | 0.00038 |
| Warm | 0.01779 | 0.01779 |
| Active | 0.06455 | 0.06455 |
| Intense | 0.07676 | 0.07676 |

The rounded levels compare signal generation only. Device latency, mixer behaviour, live control timing, perceived realism and speaker output require separate checks.
