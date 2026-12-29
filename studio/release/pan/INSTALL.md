# Install Gastronomica Studio 0.3.0-alpha

Choose one package for your computer. Studio includes Java 21, works offline and can run alongside your existing version. Keep earlier projects and installations separate. Save new files outside the application folder.

## Before you start

1. Download your package and `SHA256SUMS` from the same trusted release. Use the command below for your operating system. Compare all 64 hexadecimal characters against the line for your archive. Stop if the hash differs.
2. Choose an empty local folder outside cloud-synced folders to preserve links and avoid incomplete downloads. Keep the runtime, examples, notices and application together. Leave space for calculations, a Java heap of up to 1 GiB and additional graphics and system memory. Image sequences can require many gigabytes.
3. Follow your computer’s security policy. If launch is blocked, stop and retain the exact message. A matching file hash establishes that you have the expected archive. It cannot grant permission to run it.

## Mac with Apple Silicon

Use a Mac with Metal. The app declares macOS 13 as its minimum. The full range of OS versions and displays has not been tested. In Terminal in the download folder, check the ZIP.

```sh
shasum -a 256 Gastronomica-Studio-0.3.0-alpha-macos-arm64.zip
```

Expand with Archive Utility on a local filesystem that preserves symbolic links. In the **Application** folder, open **Gastronomica Studio 0.3.0 Alpha**.

The app is ad hoc signed. It has no Developer ID signature or Apple notarisation. Gatekeeper may block a downloaded copy. Leave protection enabled. [Apple explains its checks for downloaded apps](https://support.apple.com/en-us/102445). To check local bundle integrity from the **Application** folder, run the optional verification command below. This does not authenticate a publisher.

```sh
codesign --verify --deep --strict "Gastronomica Studio 0.3.0 Alpha.app"
```

## Windows x86-64

In PowerShell in the download folder, check the ZIP.

```powershell
Get-FileHash -Algorithm SHA256 .\Gastronomica-Studio-0.3.0-alpha-windows-x86_64.zip
```

Choose **Extract All**. Use a short local folder name without semicolons. Open the extracted folder containing **Studio.cmd** and run that file. The command launcher is unsigned. Leave Windows protections enabled. Use the visible controls if a shortcut refers to Apple keys.

For an optional replay check, open PowerShell in the folder containing **Studio.cmd**.

```powershell
.\Studio.cmd --verify-pan Examples\Direct.pan
```

## Linux x86-64 or ARM64

Run `uname -m`. Choose `linux-x86_64` for `x86_64`, or `linux-arm64` for `aarch64` or `arm64`. A 32-bit Raspberry Pi OS cannot run the ARM64 package.

Use a 64-bit glibc desktop with X11 or XWayland, fonts, fontconfig, FreeType and the X11 libraries including Xext, Xi, Xrender and Xtst. Choose an executable filesystem that preserves symbolic links and permissions. Avoid colons in the installation path.

In the download folder, set the archive name to match your target and check the hash.

```sh
archive=Gastronomica-Studio-0.3.0-alpha-linux-x86_64.tar.gz
# For ARM64 use the following assignment instead
# archive=Gastronomica-Studio-0.3.0-alpha-linux-arm64.tar.gz
sha256sum "$archive"
```

After comparing the hash, extract to a new folder. These commands use the same terminal and require an unused folder name.

```sh
mkdir Studio-030 && tar -xzf "$archive" -C Studio-030
cd "Studio-030/${archive%.tar.gz}"
sha256sum -c CONTENTS.sha256
```

If all files pass, launch from this folder with `./bin/Gastronomica-Studio`. For a replay check, run `./bin/Gastronomica-Studio --verify-pan Examples/Direct.pan`. No system Java installation or desktop integration is needed.

## Your first experiment

Choose **Frying pan**. Wait for **Ready**, then press **Play**. Select **Go to**, enter **180** and choose **Temperature** to inspect the pan at switch-off. Scroll the right sidebar on a small display. Open [Start.md](Start.md) for the walkthrough, [SCOPE.md](SCOPE.md) for scientific limits and [QA.md](QA.md) for tested environments.

Use the bundled launcher. Substituting another runtime or launching a JAR directly can change numerical replay. Only open projects from known sources. Use **Save** with new filenames. Keep a Director project and its referenced journals together. If verification fails, preserve the original file and the diagnostic. Report the archive hash, platform and steps after removing personal information. For recovery, extract the verified archive into another empty folder and reopen a copy of your project.

Keep the included licences, notices, runtime files and links intact. **RUNTIME.txt** identifies the bundled Java release. The separate OpenJDK source archive is provided alongside the application packages. You do not need to install it.
