# Versioning and release checks

## The Art of Lasagne

The [combined release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.8.0) uses annotated tags `core-v0.10.0` and `lab-v0.8.0` at the same commit. [Build 2061759](https://github.com/aljoni/gastronomica/commit/2061759d6e25d316441c46b8235139c57b20971f) identifies the Lab and engine sources. Later changes cover CI, verification and documentation. The Mac archive retains the guides as formatted at build time. The bundled wok guide refers to the 0.7.0 introduction of that workbench. Rebuild the Java distribution from the tag and compare both JARs and the CLI ZIP. Signing metadata and native toolchains are outside the Java byte comparison.

Follow the [qualification record](LASAGNE.md) and [science protocol](../lasagne/README.md). Each package must reproduce the [19 reference digests](../lasagne/reference.sha256). Use the [runtime source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz) and retain [the notices](../THIRD_PARTY.md). From `labs/desktop` use `python3 build.py --test --target candidates` for the two x86-64 archives. For macOS see [native build instructions](../labs/macos/docs/Build.md) and [runtime identity](../labs/wok/Runtime.txt).

## Breath of the Wok

The annotated component tags `core-v0.9.0` and `lab-v0.7.0` identify the same source tree. The [release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.7.0) is attached to the Lab tag. [Build 1a81693](https://github.com/aljoni/gastronomica/commit/1a816934e297a798a383f1882323041d3fd3809a) supplied the binaries. Subsequent changes concern documentation and verification. The Java distribution must reproduce the approved [48 digests](../wok/expected/inputs.sha256). Keep the [Temurin source](../labs/wok/Runtime.txt) with all three client archives. The old Homebrew packaging recipe below applies to previous releases only.

Run the [qualification protocol](WOK.md), including replay from the extracted CLI. Rebuild Windows and Linux with `python3 build.py --test --target candidates` under `labs/desktop`. For Apple Silicon follow the [Temurin packaging steps](../labs/wok/README.md). Inspect native and software rendering separately. Qualify a new version on all CI platforms before attaching any archive. Verify the final source and asset digests independently.

## Dynamic Food Materials

Annotated tags `core-v0.8.0` and `lab-v0.6.0` identify the same reviewed tree. The [combined release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.6.0) uses the Lab tag. Download the [Homebrew JDK source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.6.0/jdk-21.0.13.1-ga.tar.gz) and [Temurin source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.6.0/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz) alongside the corresponding applications. Runtime versions and notices carry forward from Lab 0.5.0. The 0.5.0 references in bundled notices identify the same dependencies. The applications now carry Core 0.8.0.

The Lab binaries were built from `91ffe78`. `8540d97` updated guides and corrected an offline attribution link in the CLI distribution. The Java JARs in both clean builds matched byte for byte. The worker classes match across all three Lab packages and the two portable clients share one Lab JAR. The Git archive includes the production source, README and qualification updates. Compare the signed or packaged application hashes with `SHA256SUMS`. Signing metadata is outside the Java byte comparison.

For new builds use the [local checks](DEVELOPMENT.md), [film study procedure](DYNAMIC.md), [desktop builder](../labs/desktop/README.md) and [native build guide](../labs/macos/docs/Build.md). Run extracted packages in fresh directories. Review all archives, licences and runtime companions, check the clean public history and inspect CI on the exact commit before publishing. Retain old tags. Verify the public SHA-256 list against the originals and rebuild the studies from an anonymous checkout.

Historical procedures and provenance follow.

Core and CLI share a version. Lab has its own version and identifies the tested Core build. The initial public tree starts with Core and CLI 0.6.0 and Lab 0.3.0. The [changelog](../CHANGELOG.md) describes earlier work. This repository starts from a reviewed source export. Earlier development commits and research archives are outside the public history.

## Baking milestone

Two annotated tags point to the same reviewed source tree. `core-v0.7.0` identifies Core and the version-matched CLI. `lab-macos-v0.4.0` identifies the native application. The [joint release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0) uses the Core tag. Compare the tag targets, CI head SHA and [checksums](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/SHA256SUMS) before reproducing an installation. GitHub also generates its own source downloads. The manifest covers the explicitly attached files except itself.

The standalone and CLI Core JAR add `META-INF/LICENSE` and `META-INF/NOTICE` to the pinned library. All original entry payloads remain identical. The signed Lab keeps the original JAR in its sealed bundle. Its ZIP carries project notices, the runtime build recipe and its licence alongside the application. The corresponding upstream source is a separate OpenJDK asset on the same release. See [redistribution details](../THIRD_PARTY.md#baking-release-downloads).

## Lab 0.5.0 build provenance

The annotated tag [lab-v0.5.0](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.5.0) identifies the public tree and [source archive](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-source.zip). The [digest manifest](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/SHA256SUMS) identifies the files qualified on each platform. The three application archives retain their original bytes and internal build labels. [Qualification and limitations](CROSS-PLATFORM.md) · [Sanitised comparison data](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-evidence.zip)

| Download | Build inputs | Archive SHA-256 |
|---|---|---|
| [Windows x86-64](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-windows-x86_64.zip) | [d708a88](https://github.com/aljoni/gastronomica/tree/d708a88d9b16eead4d2e82594c23d6aaaafa2861) · operator tested | `5688356d7f3fb8f8b0f2747c8d92e9d99dd913d63fab14e841bc2276f96373b7` |
| [Linux x86-64 · experimental preview](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-linux-x86_64.tar.gz) | [b28cfc1](https://github.com/aljoni/gastronomica/tree/b28cfc1990107e183e61fa2c283622390552b4f1) · renderer guard enabled | `3af9ad2c0fa88e260e991268dbcbe99014bbb5fa89cd078a695a28db50ed95fd` |
| [Apple Silicon](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-macos-arm64.zip) | [b2f8007](https://github.com/aljoni/gastronomica/tree/b2f80078bb11af7a396ea95b91f9ec03bb1f147f) · native metadata, unchanged renderer and worker. [Packaging helper](https://github.com/aljoni/gastronomica/tree/375c2cb0c81351016512371ae7a746857208be4a) | `158af5744838a059a0a699a2dd2fb42c8347d3cd00b3d658f6954ed1bc879d61` |

Only `Scene.class` differs between the two portable application JARs. Linux gained a renderer check after the Windows test. The worker and generated shader resources agree. To reproduce the tested Windows inputs in a separate checkout run `git worktree add --detach ../lab-windows-050 d708a88d9b16eead4d2e82594c23d6aaaafa2861` from a clone with full history, then build the Windows target there. Use the tagged source for the guarded Linux build. The Windows and Linux `lab.jar` digests are respectively `d0502a1589bca4173d5438a711a82f146293b168ffb5a155fe6f3b32d56b761d` and `cba1e95313a4e3a7bc1ce7a8820b30480febbbf1e259d9a14404949d050556be`. JDK tools and archive timestamps can affect rebuilds.

Keep the [Temurin source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz) with the Windows and Linux runtimes and the [OpenJDK source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/jdk-21.0.13.1-ga.tar.gz) with the Mac build and its bundled recipe. Read the archived licences and [third-party notices](../THIRD_PARTY.md). A newly built archive needs its own digest, fresh extraction and operator checks.

### Building candidates

1. After the engine checks, run `python3 build.py --target candidates --test` from `labs/desktop`. This builds Windows and Linux x86-64. `--target all` additionally produces an unqualified ARM64 image for engineering investigations. Do not include that image in the candidate set.
2. On an Apple Silicon Mac, run `./build.sh` from `labs/macos` with the pinned toolchain. For the matching Homebrew build only, run `python3 tools/mac-package.py RECIPE_DIRECTORY UPSTREAM_TARBALL OUTPUT_DIRECTORY`. Supply absolute paths. Use the verified `Runtime-source` folder of the [baking Lab archive](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/Gastronomica-Lab-0.4.0-arm64.zip) and the corresponding source listed in the [notices](../THIRD_PARTY.md#baking-release-downloads). Check the installed formula, JDK version and source digest before reuse. A different build needs a new recipe and source review.
3. Use fresh installation directories and verify the archive identities on the target hosts. Run the [desktop checks](../labs/desktop/README.md#build-and-verify) and `python3 labs/desktop/parity.py PATH_TO_EXTRACTED_CLIENT` from the built source root. Check the native signature and the two gallery runs, including `LAB_BAKING=1`. Preserve failure reports as well as the [frame metrics](../labs/desktop/Rendering.md). Test desktop input and audio separately.
4. Include both runtime source companions with any proposed binary distribution. Check the legal directories, licences, 17 example files, launchers and architecture-specific libraries. Package only reviewed source tree contents. Exclude workstation paths, private desktop screenshots and local caches. Create and recheck SHA-256 manifests last. Check [third-party terms](../THIRD_PARTY.md#lab-050-desktop-packages) for the exact artifacts.

## Preparing a change

During 0.x, increment the minor version for new capabilities, changes to physical assumptions or incompatible APIs. Use a patch for compatible corrections and document changes to numerical results. Version checkpoints and wire formats independently. Test import or provide migration instructions.

* Keep `engine/build.gradle`, the CLI and library examples, [citation](../CITATION.cff) and compatibility notes aligned.
* When updating Lab, review its build metadata, worker, pinned libraries and digests together. Keep retained historical inputs stable. Distinguish recalculated results from previously frozen forecasts.
* Use distinct annotated tags for independently accepted releases, for example `core-vX.Y.Z` and `lab-macos-vX.Y.Z`. A branch update alone does not create a binary distribution.

## Candidate checks

Start in a fresh checkout. Review dependency sources and distribution checksums before executing build code.

```sh
git status --short --branch
git diff --check
python3 tools/check.py
(cd engine && ./gradlew --no-daemon clean build :cli:installDist)
(cd engine && java -cp core/build/libs/gastronomica-0.9.0.jar examples/FirstSlab.java)
(cd labs/macos && ./research/mechanics/reproduce.sh)
```

Follow [the evidence guide](EVIDENCE.md) for reaction comparisons and [the developer checklist](DEVELOPMENT.md#local-checks) for stress, CLI parity, controls and live graphics. Record OS, hardware, JDK, SDK, residuals, timing and exceptions. Check changes in generated observations independently from visual changes. Keep numerical and experimental acceptance criteria separate.

## Distribution review

1. Inspect the full staged file list and `git diff --cached --check`. Check the committed archive, reachable history and any binaries for private paths, personal metadata, credentials and unlicensed inputs. Deleting files in a later commit leaves earlier blobs reachable. Never merge a restricted archive into public history.
2. Verify [licensing](../LICENSE), [notices](../THIRD_PARTY.md), references and provenance for each new asset. Test [private reporting](../SECURITY.md), review identity settings and validate [CFF metadata](https://citation-file-format.github.io/).
3. Check the actual [workflow results](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) for the exact commit. Inspect the [gallery](GALLERY.md) and README as rendered. Verify repository integrity with `git fsck --full`.
4. Review the selected runtime and native dependencies before sharing a binary. A local ad hoc signature provides no notarisation. Inspect licences and source obligations, check signatures and digests, test extracted assets on the platforms claimed and record known issues. Publish binaries only as a separate, approved release.
