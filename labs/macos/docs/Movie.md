# Reproduce the demonstration films

[DemoMovie.swift](../Tests/DemoMovie.swift) runs the application’s Java worker, Swift bridge, Metal renderer and procedural frying synthesiser. A scripted camera path, scene edits and a compact telemetry overlay replace the interactive window. **This is experimental simulation output. It provides no food safety assessment.**

## Render

Use the same Apple Silicon Mac, Metal access, Apple developer tools and JDK 21 prerequisites as the application. The optional [movie script](../tools/movie.sh) also needs an `ffmpeg` executable on PATH with the libx264 and AAC encoders. Run from the Lab source root. Choose new filenames in an existing directory.

```sh
LAB_STRIP=1 ./tools/movie.sh preview.mp4 --preview
LAB_STRIP=1 ./tools/movie.sh bacon.mp4
```

The script builds temporary classes against `lib/gastronomica-0.7.0.jar` and compiles a standalone Swift entry point. It leaves the installed app and saved experiments untouched. The eight-minute experiment yields a 44 s film. Full output is 1,320 frames at 1440 × 900, 30 fps and 4× MSAA. Preview is 528 frames at 640 × 400, 12 fps and one sample per pixel. Both use H.264 video and stereo AAC at 48 kHz in an MP4 container. Frames stream directly to FFmpeg. The audio track is assembled from floating-point samples in memory, then muxed. No input audio, music, recordings, screenshots or external graphical assets are required.

The development machine used Homebrew FFmpeg 9.0.2. Its `ffmpeg -L` reports GPL version 3 or later. The optional encoder runs as a separate executable. Lab includes no FFmpeg or x264 binaries. Movie encoding is independent of the application's build, test and runtime paths.

## Lab 0.4 · Baking

From `labs/macos`, run `LAB_BAKING=1 ./tools/movie.sh baking.mp4` with a new output path. This mode follows the [recorded preparation](../examples/bake-cool.json) with a 60 s empty interval, 2100 s of heating and 300 s of cooling. The Java worker runs whole-second steps. The camera and field selector compress the history into 46 seconds of Metal output at 1440 × 900, 30 frames/s. The oven audio uses filtered enclosure air, vapour-driven grains and a quieter cooling bed. The offline mix allows up to 10 dB extra gain and limits the pre-encode peak to 0.82. The fan sound does not imply computed airflow.

## Lab 0.3 · Eight minutes on the pan

The worker starts with `new bacon 19383 4 8 40 170 22 310 coupled`. The 36 g assembly starts at 8 °C with a 4 mm depth. Each of eleven stations has two 40-cell lanes. Pan and room are prescribed at 170 and 22 °C. Direct contact coefficient is 310 W/(m² K). The pan starts empty. Released water and lipid can enter its pool. Each turn changes the facing side and re-solves support at the same simulation time. The script checks the three turn times and final endpoint.

| Film s | Solver s | Rate | View |
|---|---|---|---|
| 0–4 | 0–60 | 15× | Initial material and assembly |
| 4–9 | 60–110 | 10× | Lower the camera |
| 9–11 | 110–120 | 5× | Left tip |
| 11–12 | 120 | Paused | Before inversion |
| 12–15 | 120–123 | 1× | First inversion and immediate response |
| 15–17 | 123–125 | 1× | Full span |
| 17–20 | 125–128 | 1× | Temperature at the tip in section |
| 20–24 | 128–180 | 13× | Station support |
| 24–28 | 180–240 | 15× | Longitudinal temperature section |
| 28–31 | 240–270 | 10× | Second turn and natural section |
| 31–36 | 270–360 | 18× | Released film |
| 36–42 | 360–480 | 20× | Third turn and final heating |
| 42–44 | 480 | Paused | Final state |

The first turn is the clearest opportunity to inspect changing support. The image holds the latest complete second between updates. Only the camera, procedural particles and sound run at presentation cadence. The 3D view uses millimetres throughout. The inset graph stretches projected span to fit its horizontal axis and labels the lift axis in mm. Maximum lift takes the largest sampled underside value. A tip can rise at the same time as a larger area elsewhere gains support. Pan lipid reports the external pool alone. Retained molten fat remains in the tissue. The film, two visible projections of one assembly, and approximate optics are explained in [Strip rendering](StripRendering.md).

## Earlier three-sample montage

Run `./tools/movie.sh experiment.mp4` with no film selector. The following readings and audio measurements are from the earlier demonstration. Its fixed-column path omits the strip mechanics and drainage introduced in 0.3.

Each sample starts in contact with the pan. Ambient temperature is 22 °C throughout. The three simulations use 40 cells per region. The seed controls appearance and procedural audio. Pan setpoints and contact coefficients are prescribed experimental inputs. They remain fixed until the steak leaves contact.

| Sample | Seed | Nominal depth | Initial °C | Pan °C | Contact W/(m² K) |
|---|---:|---:|---:|---:|---:|
| Egg | 1845 | 2, 5 and 15 mm | 12 | 184 | 250 |
| Bacon | 19383 | 4 mm | 8 | 204 | 310 |
| Steak | 38452 | 28 mm | 8 | 230 | 400 |

The console prints a check reading at each shot boundary. The preview and the final 1440 × 900 render agreed at all eight checkpoints. The 30-second file has 900 frames and 48 kHz stereo AAC audio. FFmpeg measured a decoded mean level of −30.3 dB and maximum of −6.5 dB. They are simulated mid-plane temperatures of the **first** column, thin white for egg, lean for bacon and beef for steak. They have no associated claim of experimental accuracy.

| Film seconds | Operation at shot start | Simulation seconds | Playback | End mid-plane °C |
|---:|---|---:|---:|---:|
| 0–8 | Fresh egg | 0–80 | 10× | 90.77 |
| 8–12 | Fresh bacon | 0–144 | 36× | 89.62 |
| 12–14 | Turn bacon | 144–168 | 12× | 89.22 |
| 14–19 | Fresh steak | 0–260 | 52× | 18.27 |
| 19–22 | Turn steak | 260–320 | 20× | 22.51 |
| 22–24 | Show a section | 320–360 | 20× | 25.41 |
| 24–26 | Show temperature | 360–400 | 20× | 28.46 |
| 26–30 | Rest off heat | 400–640 | 60× | 39.51 |

The 11.05 °C rise in the simulated steak centre during rest follows redistribution of stored heat. The model exposes both faces to air on the board. It omits board conduction. Turning and transfer are instantaneous boundary changes. Cross-sections clip the visual mesh without cutting the material or modifying transport.

Each frame uses the latest completed whole-second solver tick at the **start** of its frame interval. A shot lasting D seconds at playback S advances exactly D × S solver seconds. The script checks this independently of GPU and encoder speed. The last frame precedes the final endpoint by one frame interval, so its reading may differ slightly from the console value. Preview and full output share physical endpoints and use different sampling rates. Image and audio bytes may vary with frame rate, graphics driver, fonts and encoder.

## Optional 0.2 cold butter demonstration

`LAB_MEDIUM=1 ./tools/movie.sh butter.mp4` renders a separate 31 s, 930-frame experiment. The original three-sample montage remains available by omitting the variable. The new take starts from a dry moving steak at 232 °C pan setpoint and 8 °C initial temperature, 28 mm depth, 40 cells, seed 38452, h = 410 W/(m² K) and 22 °C ambient. It adds 15 g at 4 °C after 60 simulated seconds, turns at 260 s and rests at 400 s until 868 s. The centre is interpolated at half current thickness. Solid fat is a subset of butter lipid, water includes incoming drip, and the cumulative heat to steak is signed. [Replay the same physical actions](../examples/steak-butter.json) in the interactive application. The recording holds physical state between ticks. Camera, bubbles, shading and audio are illustrative.

## Reading the earlier overlays

- White, yolk column, lean and centre values use the mean of the two cells adjacent to the corresponding column mid-plane. The yolk column includes its albumen support. Base and top temperatures are adjacent cell averages in physical orientation. In the final shot, centre change is relative to the instant of removal.
- Liquid fat is the estimated total melted fraction expressed in grams within both tissues. The legacy path has no oil drainage. The temperature key approximates the shader palette from 0 to 220 °C. Lighting, interpolation, shading and compression make telemetry preferable to reading a colour as a measurement.
- The rendered surface uses the same state fields and presentation approximations as the application. Each frame supplies the [sound generator](Audio.md) with contact temperature and moisture, evaporation and drip rates, liquid fat, playback speed, seed and pan status. A short gain fade at the ends prevents clicks. Audio evolves at listening speed. The sound is a qualitative cue.
- Read [Science.md](Science.md) for column dimensions, physical assumptions and known discrepancies. [Reproduction.md](Reproduction.md) covers direct worker experiments, checkpoints and numerical export.
