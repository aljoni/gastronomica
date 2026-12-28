# Rebuild and audit Studio 0.2.0-alpha

Use [the installation guide](INSTALL.md) for binary packages and [the user guide](../../DCW.md) for operation. This release reuses the [native Studio packaging infrastructure](../build.py). Build in a fresh checkout at the release tag. Use Python 3.12 or later, a Java 21 JDK for the test compiler, JAVA_HOME, curl and the native tools on each host. From the repository root use the applicable commands below.

### Windows x86-64
```powershell
python -IB studio/release/dcw/build.py packages
python -IB studio/release/dcw/ci/qualify.py packages
```

### Linux x86-64
```sh
python3 -IB studio/release/dcw/build.py packages
xvfb-run -a -s '-screen 0 1600x1000x24 -nolisten tcp' python3 -IB studio/release/dcw/ci/qualify.py packages
```

Both x86-64 builds fetch the SHA-256 pinned native Eclipse Temurin 21.0.13.1+2 JDK and construct a linked runtime. Supply a matching local archive with --jdk-archive to avoid fetching. Tests use the extracted runtime. The desktop harness asserts the software renderer instead of requiring Metal. It operates the Swing controls, checks calculations and reopens saved files. See dcw-ci-evidence/results.json, the log, digests and images after a run. Use a fresh path for reruns. The graphical checks require a desktop and suitable fonts. File containment tests require symbolic link support. These automated jobs do not test every native file dialog, hardware driver, security warning or monitor.

### macOS Apple Silicon
```sh
bash studio/release/dcw/mac.sh packages
```

Use Xcode command line tools. The script verifies the published 0.1.7 Mac archive and reuses its launcher, Core, icon, Metal bridge and complete signed runtime. Set PARENT_ZIP for an offline build. Recompile Studio, sign the new outer bundle, then unpack and verify. Only the Mac renderer has a Metal path. Both software and Metal use the same model.

### Content and delivery

All builds compare the sorted non-manifest JAR content digests to the qualified candidate. ZIP headers, signing data and runtime builds can vary. These are payload checks, without any tolerance substitution. Verify the downloaded file itself with SHA256SUMS.

The portable project archive can also be built with `python3 -IB studio/release/dcw/build.py new-folder --projects-only`. The archive contains 12 .dcw examples, the Full kitchen in two formats, a guide, licence, notice and checksums. It includes no film, soundtrack or personal kitchens.

[The release workflow](../../../.github/workflows/studio-dcw.yml) qualifies branch builds with read-only permissions. Publication requires an annotated release tag selecting an exact successful native run and the digest of its reviewed aggregate manifest. The release job reuses that run’s bytes, checks the matching OpenJDK sources and creates a prerelease. It has no overwrite step. Source and runtime licences and notices must travel with redistributions.
