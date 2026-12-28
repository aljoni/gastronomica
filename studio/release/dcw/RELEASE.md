**What changes when the cream goes in eleven seconds later?** Open **Arrangement → Demo → A / B → Measurements**. Compare the same preparation at 51, 62 and 100 simulated seconds. Drag an ingredient event to try another timing. Core recalculates the consequences.

This experimental alpha adds Full recording replay, editable experimental tracks, camera keyframes, independent presentation time, scientific views and offline rendering. It keeps the existing Kitchen and numerical models. Install separately and use Save As to preserve earlier work.

## Downloads

- [macOS Apple Silicon](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Gastronomica-Studio-0.2.0-alpha-macos-arm64.zip) · Extract and open Gastronomica Studio DCW Alpha.app. Metal, macOS 13 deployment target. Ad hoc signed and unnotarised. Gatekeeper may block launch.
- [Windows x86-64](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Gastronomica-Studio-0.2.0-alpha-windows-x86_64.zip) · Extract All, then run **Studio.cmd**. Unsigned, software graphics.
- [Linux x86-64](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Gastronomica-Studio-0.2.0-alpha-linux-x86_64.tar.gz) · Extract with tar, then run **./gastronomica-studio**. Requires glibc, fonts and X11 or XWayland. Software graphics.
- [Composing a Kitchen · editable projects](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Composing-a-Kitchen-Projects.zip) · Open the enclosed guide, start with Cream-timing.dcw and try the Layers.dcw cutaway. No media required.

[Installation and checks](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/release/dcw/INSTALL.md) · [Guide and screenshots](https://github.com/aljoni/gastronomica/tree/studio-v0.2.0-alpha/studio) · [SHA-256](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/SHA256SUMS) · [Temurin source](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz)

Check the archive hash before extraction. Each application bundles its own Java 21 runtime and notices. PNG export is built in. Silent MP4 export requires a separate local FFmpeg with libx264.

## Qualification and limits

Apple Silicon qualification includes direct desktop and Metal checks on an M2 Max and an automated macOS package check. Windows Server 2025 and Ubuntu 24.04 x86-64 use automated native desktop checks, with Xvfb on Linux. These include the extracted launcher, bundled JVM, replay, editing, comparison, numerical reconstruction, save and reopen, software views and PNG rendering. Windows and Linux have no hands-on consumer desktop or hardware graphics qualification. Display scaling, security policy and encoder availability vary.

Full recordings can become arrangements. Extended mode saves only current state. The pan resolves horizontal cells with depth-averaged quantities. The tin repeats a vertical stack laterally for display. The timing experiment changes the arrival of a whole emulsion and cannot isolate a fat effect. Surface appearance is illustrative. Some lipid transitions and material combinations are unsupported. Replaying a prediction does not validate it physically. Never use Studio for food safety or consumption decisions.

Designed and directed by Alex Nicholson with substantial assistance from OpenAI Codex and ChatGPT in implementation, testing, research and documentation. Gastronomica source is under Apache 2.0. Bundled third-party components retain their own licences. The existing stable Lab, CLI and Core releases remain available.
