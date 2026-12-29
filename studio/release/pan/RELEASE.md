# Gastronomica Studio 0.3.0-alpha · Into the frying pan

**What keeps changing after the heat goes off?** Watch a metal pan give up its stored heat, rewind to the moment of switch-off, then try leaving the power on.

Open **Frying pan** and wait for **Direct** to finish. Choose **Go to → 180**, select **Temperature** and press **Play**. For the comparison, return to 180 seconds, choose **Branch** and continue with **32 W** at **Centre**. The new calculation appears on the left and the original on the right.

## Choose your download

Download the archive for your computer from **Assets**, plus `SHA256SUMS`. Each archive includes its own Java 21 runtime, examples and a guide called **Start.md**. Extract into a new folder and keep your existing installation.

| Platform | Archive ending | First launch |
| --- | --- | --- |
| macOS on Apple Silicon | `macos-arm64.zip` | Open **Gastronomica Studio 0.3.0 Alpha** in **Application**. Requires Metal. |
| Windows x86-64 | `windows-x86_64.zip` | Use **Extract All**, then **Studio.cmd**. |
| Linux x86-64 | `linux-x86_64.tar.gz` | Extract with tar and run `./bin/Gastronomica-Studio`. |
| Linux ARM64 | `linux-arm64.tar.gz` | Use a 64-bit ARM Linux desktop and the same Linux launcher. |

**Before opening**, compare the archive’s SHA-256 with the release manifest. The Mac app has an ad hoc signature and no Apple notarisation. The Windows command launcher is unsigned. Your system may block launch. Keep security protections enabled and stop if blocked. Linux requires glibc, desktop fonts and X11 or XWayland. See the [installation guide](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/INSTALL.md).

## What you can explore

- Inspect a calculated section, change the visible film threshold and compare the result with the full material inventory.
- Compare stored observations, edit heating stages, save a new history and export numerical results as CSV.
- In **Director**, edit camera keys and export stills or silent PNG sequences. The presentation clock can move independently of the experiment.
- Revisit Kitchen and Arrangement, including **Cream-timing** and **Tin-section**. Use new filenames for new work.

## How to interpret the pictures

Direct uses a **synthetic specimen**. At six simulated minutes its peak height has fallen by about 41%, while its mass has fallen by about 4%. The footprint has expanded. A lower shape alone tells you little about how much material escaped.

The release law is experimental. Film cells can contain liquid before it becomes visible. No result predicts how commercial butter melts in a pan or establishes food safety. Read the [model limits](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/SCOPE.md) and [qualification notes](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/QA.md). See the [published pan calculations](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix).

The Mac uses Metal for the Kitchen view. Windows and Linux use software graphics. The application was exercised on Apple Silicon, Windows 11 x86-64, Debian x86-64 and Raspberry Pi 5 ARM64. Linux graphical tests used virtual X displays. Hardware performance, font rendering, accessibility and desktop behaviour vary. The corresponding OpenJDK source archive accompanies the downloads and is optional for running Studio.

Original research and design directed by Alex Nicholson with substantial assistance from OpenAI Codex and ChatGPT.
