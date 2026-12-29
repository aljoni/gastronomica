# Studio 0.3.0-alpha · What was tested

The checks cover the application code, packaged runtimes and reference experiments. A successful replay establishes computational agreement for those inputs. It does not validate the material laws against a physical frying pan.

| Target | Evidence | What remains uncertain |
| --- | --- | --- |
| Apple Silicon | Visible pan and Director windows on an M2 Max with Metal, resizing, component key events, branching, saving and reopening. A separate JDK 21 ran component tests. The native app saved and reopened all 361 Direct states through the file panels, retained state on cancellation and moved the accessible time slider in both directions. | Developer ID and notarisation are absent. A downloaded copy may be blocked. Automated Command-S and Command-O were inconclusive. Use the toolbar buttons. Physical keyboard and VoiceOver need further evaluation. |
| Windows x86-64 | Windows 11 virtual machine, command launcher, bundled runtime, visible Arrangement and pan controls, software Kitchen and Detail views and scientific checks. | Desktop policies, Explorer launch, scaling, native dialogs and assistive technology vary. The launcher is unsigned. |
| Linux x86-64 | Debian, bundled runtime, actual launcher, replay and software views on a virtual X display. | A virtual display cannot establish window-manager integration, hardware input or performance under a particular compositor. |
| Linux ARM64 | Raspberry Pi 5 running 64-bit Linux, bundled runtime, launcher, scientific replay and software views on a virtual X display. | Performance and graphical compatibility on other boards, physical displays and desktop configurations need testing. |

The visible Mac and Windows sessions used the same application payloads as the final archives. Only outer documentation changed. The final archives were extracted afresh for runtime, scientific and image checks. Linux tests launched those exact packages. Visible materials, shadows and lit surfaces were inspected separately from numerical comparisons. The Linux capture reader uses the declared 24-bit RGB masks, ignoring the unused byte in a 32-bit storage word.

## Replaying an experiment

The 15 pan preset digests and record counts were compared with the Apple Silicon reference on Windows and both Linux architectures. The checks cover 2,775 observations per target. The five journal comparisons include **Continue** from the **Direct** state at 180 s. Checks also covered earlier Kitchen records and Arrangement projects. A Full Kitchen recording can be replayed. Extended mode preserves the current state for continuation. A missing history cannot be reconstructed from that state.

A Linux x86-64 trial using default Java mathematics diverged from Direct at observation 6. Changing exponential and logarithm evaluation restored Direct, but the Reverse oil experiment still disagreed. Changing power evaluation as well restored the tested comparisons. Both x86-64 launchers apply these settings within the application process. The scientific acceptance criteria stayed unchanged. Replacing the runtime or launching a JAR directly can invalidate these checks.

## Reading and reporting results

Metal and software views can differ in lighting, speed and pixel values. Font rendering also varies. Use numerical readouts, saved histories and CSV files for comparisons. At smaller window sizes the right sidebar scrolls and the current top readout may be out of view. The viewport time label can be hard to read against some temperature colours. The timeline gives the same observation second.

If reporting an issue, include the archive name and SHA-256, operating system, processor type, display scale and a short sequence of steps. Keep original experiments intact and remove personal paths or identifiers before sharing any report.
