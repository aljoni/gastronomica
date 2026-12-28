# Install Gastronomica Studio 0.2.0-alpha

[Download the experimental alpha and SHA256SUMS](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.2.0-alpha) · [Guide](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/DCW.md) · [Source and checks](https://github.com/aljoni/gastronomica/tree/studio-v0.2.0-alpha/studio/release/dcw)

Choose the package for your CPU and OS. Compare its full SHA-256 against the release manifest before extraction. Stop if it differs. Use a fresh local folder. Keep your older Studio installation, experiments and original saves separate. Never merge a new package into an older folder. A graphical desktop is required. Each build includes its own Eclipse Temurin 21 runtime. No Java installation or account is required to use Studio. Allow memory for a 1 GiB Java heap plus the OS, application, graphics and exports.

## macOS on Apple Silicon

Use an Apple Silicon Mac with Metal. The launcher declares macOS 13 as its minimum. Direct interactive qualification was on an M2 Max running macOS 27.2. Earlier compatible OS versions have not all been tested. In Terminal, from your downloads folder, run

```sh
shasum -a 256 Gastronomica-Studio-0.2.0-alpha-macos-arm64.zip
```

Compare the result. Expand with Archive Utility or use the following commands with a new destination on a local volume that supports symbolic links.

```sh
ditto -x -k Gastronomica-Studio-0.2.0-alpha-macos-arm64.zip Studio-DCW
cd Studio-DCW/Application
codesign --verify --deep --strict "Gastronomica Studio DCW Alpha.app"
open "Gastronomica Studio DCW Alpha.app"
```

The app is ad hoc signed. It has no Developer ID signature or notarisation. Gatekeeper may block a download. Respect macOS and administrator policies. Synced folders can add Finder metadata that interferes with signature checks. On failure verify the archive and use a fresh, unsynced extraction. For console checks use the executable inside `Gastronomica Studio DCW Alpha.app/Contents/MacOS/Gastronomica Studio DCW Alpha`.

## Windows x86-64

Use a 64-bit Windows desktop. The launcher is unsigned. Security policy may prevent it from running. In PowerShell, from the download directory, run

```powershell
Get-FileHash .\Gastronomica-Studio-0.2.0-alpha-windows-x86_64.zip -Algorithm SHA256
```

Compare the result, then choose **Extract All** to a short local path. Run **Studio.cmd** from inside the extracted folder. Keep the lib and runtime directories beside it. To check the inner manifest in PowerShell from the extracted root, including for the separate projects ZIP, run

```powershell
Get-Content .\SHA256SUMS | ForEach-Object {
    $expected, $relative = $_ -split '  ', 2
    if ((Get-FileHash -LiteralPath $relative -Algorithm SHA256 -ErrorAction Stop).Hash -ne $expected) {
        throw "Checksum mismatch in $relative"
    }
}
```

Run `.\Studio.cmd --demo` to open the comparison or `.\Studio.cmd --verify-dcw Examples\Cream-timing.dcw` for a terminal check.

## Linux x86-64

Use a glibc desktop with X11 or XWayland, fonts, fontconfig, FreeType and X11 libraries. Choose a filesystem that allows launching executables. First run `sha256sum Gastronomica-Studio-0.2.0-alpha-linux-x86_64.tar.gz` and compare the result. Then extract and run

```sh
tar xzf Gastronomica-Studio-0.2.0-alpha-linux-x86_64.tar.gz
cd Gastronomica-Studio-0.2.0-alpha-linux-x86_64
sha256sum -c SHA256SUMS
./gastronomica-studio --verify-dcw Examples/Cream-timing.dcw
./gastronomica-studio
```

## Explore an experiment

Choose **Arrangement → Demo → A / B → Measurements**. Seek to 100 simulated seconds. The 62-second and 51-second additions predict 91.30 °C and 92.13 °C respectively. Move the gold cream key to 51 seconds, let the calculation finish and compare the two histories again. Undo and use Save As for variations. Try **Examples/Tin-section.dcw** for a moving cross-section during a hold.

For the film projects, verify and extract [Composing-a-Kitchen-Projects.zip](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Composing-a-Kitchen-Projects.zip) separately. Use Arrangement → Open. The enclosed Projects/README.md explains show times and reference states. No film or music is required.

Use trusted files only. Full .gstudio files and supported TSV records open as editable arrangements. Extended recordings preserve a current state and cannot replay a missing history. The DCW project format is separate from the Kitchen format. Use new filenames to preserve older records.

## Rendering, evidence and limits

Windows and Linux use the software renderer. Metal shading and frame rates can differ. Camera and display choices leave the experimental timestep unchanged. PNG export is built in. Silent MP4 export requires an independently installed FFmpeg executable with libx264 available to the application. Check export disk space first. Keep system protections enabled.

The release describes the tested environments. Automated testing of an extracted desktop package does not demonstrate performance on every display, GPU, OS or local security policy. Report problems with the package hash, platform, steps and a shareable example. Preserve any failing files and check for private details before sharing.

The pan is depth averaged. The tin uses a laterally uniform depth column. Optics are illustrative. Agreement with saved calculations does not validate real-world predictions or establish food safety. Keep the included licences and notices. The release also provides corresponding OpenJDK source.
