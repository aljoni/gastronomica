# Install Gastronomica Studio

[Studio 0.3.0-alpha downloads](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha) · [0.3.0-alpha installation and verification](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/INSTALL.md) · [Earlier 0.2.0-alpha instructions](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/release/dcw/INSTALL.md)

## Historical installation and verification for Studio 0.1.7

The remaining instructions apply only to the 0.1.7 packages.

[Release downloads and tested environments](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.1.7) · [Operator guide](README.md) · [Equations](Incorporation.md)

Choose the archive for your operating system and CPU. Every package includes its own Java 21 runtime. Extract the complete archive to a fresh directory on a local disk. A separate JDK, network account or attached research drive is unnecessary. A graphical desktop is required for interactive use. The Mac renderer uses Metal on Apple Silicon. Windows and Linux use software rendering. Rendering settings do not change the numerical resolution.

Download SHA256SUMS alongside the selected archive. Compare all 64 hexadecimal characters before extraction. Use the commands below from the download directory. If a checksum differs, stop. Keep OS protections enabled. These alpha packages have no commercial publisher signature. Managed devices or security policies may prevent launch.

### macOS · Apple Silicon

Run `shasum -a 256 Gastronomica-Studio-0.1.7-macos-arm64.zip`. Extract the ZIP with Archive Utility. Open the included application in Finder. It is ad hoc signed and has no Developer ID notarisation. macOS may prevent first launch. Review the source and your Mac's security policy before opening any unfamiliar application. Do not remove quarantine attributes or disable Gatekeeper.

### Windows · x86-64

Run `Get-FileHash .\Gastronomica-Studio-0.1.7-windows-x86_64.zip -Algorithm SHA256` in PowerShell. Use **Extract All** to a short, writable folder. Launch **Studio.cmd** from the extracted directory. Leave the runtime beside the launcher. If the command closes unexpectedly run it from a terminal and retain the error message. This package is unsigned.

### Linux · x86-64

Run `sha256sum Gastronomica-Studio-0.1.7-linux-x86_64.tar.gz`. Extract with `tar -xzf Gastronomica-Studio-0.1.7-linux-x86_64.tar.gz`. In the extracted directory run `./gastronomica-studio`. A modern glibc desktop with fonts, X11 or XWayland, graphics and font libraries is required. Choose a filesystem supporting executables. No root installation is needed.

### A first experiment

1. Open the [Fork.tsv](examples/Fork.tsv) example from a trusted copy of the tagged source or the release examples. The clock reads 51 seconds. Use **Save As** outside the program folder.
2. Under **Pan → Prepare**, add 20 g of double cream at 6 °C to the left. Drag the spatula inside the ring. Choose **Inspect**, change the field and click a cell. Run the clock, pause and save under a new name.
3. Reopen that file and choose **Verify**. Full recordings replay the inputs. Extended mode checks the current snapshot without full history. Keep old files untouched when migrating.
4. For a matched comparison, open [Control.tsv](examples/Control.tsv) and [Cream.tsv](examples/Cream.tsv) separately. At 100 simulated seconds their pan means are approximately 98.7 °C and 92.1 °C. Different manual strokes can give different results. These values are software references only.

### Scope

The pan has a prescribed boundary temperature. Flow pan transports two feeds in one horizontal grid, uses approximate constitutive relations and permits one local addition. It does not resolve folding, individual curds or fat melting. Some butter and meat operations pause at a lipid phase change. Extended experiments can still reach numerical safeguards. Surface optics and meat marbling are illustrative. Experimental results have no independent validation for kitchen prediction, doneness or food safety. Use **Save As** frequently. The supplied examples contain only prepared simulation inputs and reported results.

Keep personal experiments outside the extracted folder. To uninstall, retain your saved files and remove only the application package you extracted. For reports include the asset SHA-256, platform, exact sequence and error. Share only files you have reviewed for private information.

### Building from source

Start from the [0.1.7 tag](https://github.com/aljoni/gastronomica/tree/studio-v0.1.7). On Linux and Windows, open BUILD.md in the extracted package or see the [CI build recipe](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/release/README.md). On Apple Silicon use an arm64 JDK 21, Xcode command line tools, Python 3 and a Metal-capable session. Follow the [0.1.7 source guide](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/README.md) for the initial compilation. For a redistributable runtime use the pinned Temurin arm64 JDK archive described in [the runtime record](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/release/mac/RUNTIME.txt). With the compiled output in `$out`, run this from the source root.

~~~sh
bash studio/release/mac/package.sh "$PWD" "$out" "$jdk_archive" "$PWD/../studio-017-public"
~~~

The last path must be new. This separate packaging stage preserves compiled application payloads, signs locally, builds an archive and tests a clean extraction. A build using the system's JDK runtime alone can depend on local libraries.
