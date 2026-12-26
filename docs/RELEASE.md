# Versioning and release checks

Core and CLI share a version. Lab has its own version and identifies the tested Core build. The initial public tree starts with Core and CLI 0.6.0 and Lab 0.3.0. The [changelog](../CHANGELOG.md) describes earlier work. This repository starts from a reviewed source export. Earlier development commits and research archives are outside the public history.

## Baking milestone

Two annotated tags point to the same reviewed source tree. `core-v0.7.0` identifies Core and the version-matched CLI. `lab-macos-v0.4.0` identifies the native application. The [joint release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0) uses the Core tag. Compare the tag targets, CI head SHA and [checksums](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/SHA256SUMS) before reproducing an installation. GitHub also generates its own source downloads. The manifest covers the explicitly attached files except itself.

The standalone and CLI Core JAR add `META-INF/LICENSE` and `META-INF/NOTICE` to the pinned library. All original entry payloads remain identical. The signed Lab keeps the original JAR in its sealed bundle. Its ZIP carries project notices, the runtime build recipe and its licence alongside the application. The corresponding upstream source is a separate OpenJDK asset on the same release. See [redistribution details](../THIRD_PARTY.md#baking-release-downloads).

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
