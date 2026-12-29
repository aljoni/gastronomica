# Gastronomica Studio 0.3.0-alpha · Apple Silicon

Keep earlier versions and experiments in their own folders. Extract the complete archive before opening Studio. Java is included. Leave room for the application, a Java heap of up to 1 GiB, native and graphics memory, and separate working space for exports.

Compare the **complete** SHA-256 of your archive with its line in the release file `SHA256SUMS`. Stop on any mismatch. Respect operating system warnings and administrator policies. If launch is blocked, leave protections enabled and record the version, operating system and message.

## Open on an Apple Silicon Mac

The bundle declares macOS 13 or later and uses Metal. It has an **ad hoc signature**. There is no Developer ID signature or Apple notarisation. The local signature check below tests integrity only. A downloaded application may be blocked by macOS.

1. In Terminal, from the download folder, check the archive.

```sh
shasum -a 256 Gastronomica-Studio-0.3.0-alpha-macos-arm64.zip
```

2. Expand the ZIP using Archive Utility into a fresh local folder that supports symbolic links. Alternatively use these commands with a new folder name.

```sh
mkdir Studio-030 && ditto -x -k Gastronomica-Studio-0.3.0-alpha-macos-arm64.zip Studio-030
cd Studio-030/Application
codesign --verify --deep --strict "Gastronomica Studio 0.3.0 Alpha.app"
```

3. In Finder open **Gastronomica Studio 0.3.0 Alpha** inside **Application**. Keep the application bundle intact, with the examples and external guides alongside it.

## Try the frying pan

Choose **Frying pan**, wait for **Ready** and press **Play**. Follow [Start.md](Start.md) to compare what happens after the simulated heater switches off. [SCOPE.md](SCOPE.md) explains the synthetic materials and scientific limits.

Save copies to a new working folder outside the application. Open trusted projects only. Keep each Director project beside its matching pan histories. Preserve originals when troubleshooting. [QA.md](QA.md) describes reproducibility, runtime notices and limitations.
