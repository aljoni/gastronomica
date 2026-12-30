# Composing a Kitchen · editable projects

Start with **Cream-timing.dcw** to try the timing experiment. Choose **Opening-plate.dcw** to explore the opening camera move. These local examples work without the original footage or soundtrack.

## Try a comparison

1. Launch **Gastronomica Studio DCW Alpha** from the extracted distribution. In a new Kitchen choose **Arrangement**, then **Open…** and choose **Cream-timing.dcw**. Wait for the exact reconstruction message.
2. Choose **Save As…** and give your own copy a new name outside this folder. Use **A / B** and **Measurements**. Click **Show** to switch to **Sim** if you want to skip camera holds.
3. Seek to 51 simulated seconds. Both pans started with 100 g of egg at 20 °C and a 145 °C prescribed pan boundary. B has just received 20 g of double cream at 6 °C. A receives the same dose at 62 s. Inspect both at 100 s. The predicted means are 91.296 °C in A and 92.127 °C in B. The displayed A − B difference of −0.830 °C uses the unrounded values.
4. Select A’s cream key, enter 51 s and choose **Apply**. Wait for recomputation. Both terminal digests should now begin with `524638025f`. Move A back to 62 s to reproduce the edit in the filmed comparison. The A digest should return to `497d8c78f5`. B stays fixed. This compares addition times. It cannot isolate a separate effect of fat.

For camera playback, choose **Show**, switch **Clean** off for the charts and play with Space. Drag the Show ruler through a hold to see the camera move while the experiment stays still. If you orbit manually, click **Free** to follow the camera track again. **Kitchen ↗** creates an editable kitchen at the current completed tick.

## Which experiment am I looking at?

The names *Compose*, *Discover*, *Change*, *Reveal* and *Direct* identify sequences in the film. They are editorial labels. Open the files below in Gastronomica Studio. The download contains native experiment projects and recordings, with no video-editing timeline or soundtrack.

| File | Role |
|---|---|
| Cream-timing.dcw | Original 100 s A/B example from the alpha. The *Change* sequence starts with A moved to 51 s and ends at the supplied comparison. The *Discover* sequence also moves A to 51 s and retimes a view key in the running app. |
| Tin-section.dcw | Original 160 s tin example from the alpha. The science and orbit plates use separate camera arrangements of this calculation. |
| Kitchen.gstudio, Kitchen.tsv | Full 82 s recording from *Compose* before the ramp edit. Both contain the same action record. Open either in Kitchen or import it via Arrangement. Neither requires the other. |
| Ramp.dcw | Saved 82 s edit from *Compose*. The pan boundary ramps from 145 °C to 120 °C over 40 s. The kitchen applies the ramp on discrete simulated ticks. This is a different experiment from the 100 s comparison. |

The interface recordings use scripted interactions in the running application. They include temporary camera poses, selections and edits. The saved projects provide the starting or end states indicated here.

## Camera sources

The table uses **project Show seconds**, with the end point excluded. These are source intervals before editorial trimming.

| Project | Show interval | Use |
|---|---:|---|
| Opening-plate.dcw | 0–38 | Final opening. The 51 s state holds from Show 30 to 44. The *Reveal* sequence begins at Show 38. |
| Pan-fields.dcw | 51–61 | Flow temperature, moisture, emulsion and matrix setting. |
| Layers.dcw | 100–111 | Moving tin section, temperature and moisture at a fixed simulated 100 s. |
| Dolly-zoom.dcw | 51–59 | Programmed dolly zoom during a hold. The *Direct* sequence also uses this project and records a temporary pose at 46 s. |
| Tin-orbit.dcw | 100–104 | Clean tin orbit. |
| Worktop.dcw | 0–5 | Beef on the board and milk in the bowl. The marbling is illustrative. |
| Egg-return.dcw | 26–32 | Second sweep, pause and camera move. The editorial rewind then samples this project at decreasing Show times from 32 towards 0. It does not integrate the physics backwards. |
| Empty.dcw | 0–3 | Separate empty kitchen matched to the closing angle. |

**Opening.dcw** is an earlier framing proof preserved for comparison. Only **Opening-plate.dcw** supplied the final opening. A project contains the authored experiment and presentation cues. It has no dependency on the edited video or soundtrack.

## Verification

The root SHA256SUMS lists the guide, canonical projects, Full kitchen and tab-separated recording. On macOS run `shasum -a 256 -c SHA256SUMS` from the extracted folder. On Linux use `sha256sum -c SHA256SUMS`. On Windows use the PowerShell procedure in the distribution guide.

Pass the absolute path of a project to the launcher with `--verify-dcw`, or use `--verify` for a Kitchen save or TSV. The 12 editable projects contain 13 experiment branches. The two Kitchen formats record the same 82-second session. All the examples use the DCW 1 project or Full record contract with the existing Studio 0.1.7 numerical model and Core 0.10.0. They are computational demonstrations without independent physical validation. Never use their predictions to determine food safety.

The project examples, software and guide are distributed under Apache 2.0. Keep LICENSE and NOTICE. Created with substantial AI assistance from OpenAI Codex and ChatGPT under Alex Nicholson’s direction.
