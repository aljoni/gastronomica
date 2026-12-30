# Gastronomica Studio 0.3.0-alpha · Linux x86-64

Keep earlier versions and experiments in their own folders. Extract the complete archive before opening Studio. Java is included. Leave room for the application, a Java heap of up to 1 GiB, native and graphics memory, and separate working space for exports.

Compare the **complete** SHA-256 of your archive with its line in the release file `SHA256SUMS`. Stop on any mismatch. Respect operating system warnings and administrator policies. If launch is blocked, leave protections enabled and record the version, operating system and message.

## Open on Linux x86-64

Choose the archive for your processor. A typical `uname -m` result for this package is `x86_64`. Use a 64-bit glibc desktop with X11 or XWayland, fonts, fontconfig, FreeType and the X11 libraries including Xext, Xi, Xrender and Xtst. A minimal server may lack these. Studio uses software graphics. The bundle has no desktop installer.

1. In a terminal, from the download folder, check the archive.

```sh
sha256sum Gastronomica-Studio-0.3.0-alpha-linux-x86_64.tar.gz
```

2. Use a fresh path without a colon on a Linux filesystem with executable permissions and symbolic links. Extract the archive with tar and check the contents. Run each step only if the previous one succeeded.

```sh
mkdir Studio-030 && tar -xzf Gastronomica-Studio-0.3.0-alpha-linux-x86_64.tar.gz -C Studio-030
cd Studio-030/Gastronomica-Studio-0.3.0-alpha-linux-x86_64
sha256sum -c CONTENTS.sha256
```

3. In that folder, start the launcher.

```sh
./bin/Gastronomica-Studio
```

Use visible controls if a shortcut shows a Mac key. An optional terminal replay check is `./bin/Gastronomica-Studio --verify-pan Examples/Direct.pan`.

## Try the frying pan

Choose **Frying pan**, wait for **Ready** and press **Play**. Follow [Start.md](../linux-arm64/Start.md) to compare what happens after the simulated heater switches off. [SCOPE.md](../linux-arm64/SCOPE.md) explains the synthetic materials and scientific limits.

Save copies to a new working folder outside the application. Open trusted projects only. Keep each Director project beside its matching pan histories. Preserve originals when troubleshooting. [QA.md](../linux-arm64/QA.md) describes reproducibility, runtime notices and limitations.
