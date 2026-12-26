# Versioning and release checks

Core and CLI share a version. Lab has its own version and identifies the tested Core build. The initial public tree starts with Core and CLI 0.6.0 and Lab 0.3.0. The [changelog](../CHANGELOG.md) describes earlier work. This repository starts from a reviewed source export. Earlier development commits and research archives are outside the public history.

## Baking milestone

Two annotated tags point to the same reviewed source tree. `core-v0.7.0` identifies Core and the version-matched CLI. `lab-macos-v0.4.0` identifies the native application. The [joint release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0) uses the Core tag. Compare the tag targets, CI head SHA and [checksums](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/SHA256SUMS) before reproducing an installation. GitHub also generates its own source downloads. The manifest covers the explicitly attached files except itself.

The standalone and CLI Core JAR add `META-INF/LICENSE` and `META-INF/NOTICE` to the pinned library. All original entry payloads remain identical. The signed Lab keeps the original JAR in its sealed bundle. Its ZIP carries project notices, the runtime build recipe and its licence alongside the application. The corresponding upstream source is a separate OpenJDK asset on the same release. See [redistribution details](../THIRD_PARTY.md#baking-release-downloads).

## Desktop candidate procedure

Lab 0.5.0 is a local candidate with no new public tag. Keep the [qualification record](CROSS-PLATFORM.md) with the exact archive digests. A candidate can have distinct platform build commits. The operator-tested Windows ZIP uses `d708a88`. The Linux tarball uses `b28cfc1` with the subsequent Linux context guard. Entry comparison found that only `Scene.class` differs within the two application JARs. The Mac application uses metadata from `b2f8007`, with the native renderer and scientific worker unchanged. Its packaging helper is in `375c2cb`. A newly built archive needs its own digest, fresh extraction and operator checks.

1. After the engine checks, run `python3 build.py --target candidates --test` from `labs/desktop`. This builds Windows and Linux x86-64. `--target all` additionally produces an unqualified ARM64 image for engineering investigations. Do not include that image in the candidate set.
2. On an Apple Silicon Mac, run `./build.sh` from `labs/macos` with the pinned toolchain. For the matching Homebrew build only, run `python3 tools/mac-package.py RECIPE_DIRECTORY UPSTREAM_TARBALL OUTPUT_DIRECTORY`. Supply absolute paths. Use the verified `Runtime-source` folder of the [baking Lab archive](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/Gastronomica-Lab-0.4.0-arm64.zip) and the corresponding source listed in the [notices](../THIRD_PARTY.md#baking-release-downloads). Check the installed formula, JDK version and source digest before reuse. A different build needs a new recipe and source review.
3. Use fresh installation directories and verify the archive identities on the target hosts. Run the [desktop checks](../labs/desktop/README.md#build-and-verify) and `python3 labs/desktop/parity.py PATH_TO_EXTRACTED_CLIENT` from the built source root. Check the native signature and the two gallery runs, including `LAB_BAKING=1`. Preserve failure reports as well as the [frame metrics](../labs/desktop/Rendering.md). Test desktop input and audio separately.
4. Include both runtime source companions with any proposed binary distribution. Check the legal directories, licences, 17 example files, launchers and architecture-specific libraries. Package only reviewed source tree contents. Exclude workstation paths, private desktop screenshots and local caches. Create and recheck SHA-256 manifests last. Check [third-party terms](../THIRD_PARTY.md#lab-050-desktop-candidates) for the exact artifacts.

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
(cd engine && java -cp core/build/libs/gastronomica-0.7.0.jar examples/FirstSlab.java)
(cd labs/macos && ./research/mechanics/reproduce.sh)
```

Follow [the evidence guide](EVIDENCE.md) for reaction comparisons and [the developer checklist](DEVELOPMENT.md#local-checks) for stress, CLI parity, controls and live graphics. Record OS, hardware, JDK, SDK, residuals, timing and exceptions. Check changes in generated observations independently from visual changes. Keep numerical and experimental acceptance criteria separate.

## Distribution review

1. Inspect the full staged file list and `git diff --cached --check`. Check the committed archive, reachable history and any binaries for private paths, personal metadata, credentials and unlicensed inputs. Deleting files in a later commit leaves earlier blobs reachable. Never merge a restricted archive into public history.
2. Verify [licensing](../LICENSE), [notices](../THIRD_PARTY.md), references and provenance for each new asset. Test [private reporting](../SECURITY.md), review identity settings and validate [CFF metadata](https://citation-file-format.github.io/).
3. Check the actual [workflow results](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) for the exact commit. Inspect the [gallery](GALLERY.md) and README as rendered. Verify repository integrity with `git fsck --full`.
4. Review the selected runtime and native dependencies before sharing a binary. A local ad hoc signature provides no notarisation. Inspect licences and source obligations, check signatures and digests, test extracted assets on the platforms claimed and record known issues. Publish binaries only as a separate, approved release.
