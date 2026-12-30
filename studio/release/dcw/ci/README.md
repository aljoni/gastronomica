# Native DCW package checks

Run on a fresh x86-64 Windows or Linux desktop from the source root. Use the trusted local output of the corresponding release builder. The scripts **execute** the supplied application. A checksum manifest on its own cannot authenticate an unknown download.

Prerequisites include Python 3.11 or newer, a JDK 21 in `JAVA_HOME` for the test compiler, and the system desktop libraries listed in [INSTALL.md](../INSTALL.md). Windows needs a graphical session and permission to create a temporary symbolic link for the file-protection test. The tests do not grant permissions or alter system settings. Linux CI uses Xvfb and xauth.

Windows

```powershell
python -IB studio/release/dcw/ci/qualify.py packages
```

Linux

```sh
xvfb-run -a -s '-screen 0 1600x1000x24 -nolisten tcp' python3 -IB studio/release/dcw/ci/qualify.py packages
```

The input folder contains the native archive, Composing-a-Kitchen-Projects.zip and their SHA256SUMS. Qualification checks both inventories, expected executable formats, application and Core payload digests, bundled examples and film projects. Installation uses a fresh temporary path containing spaces. All runtime tests execute on the extracted JVM. Only test classes are compiled. No network, Metal or external video encoder is required.

- The actual shell or batch launcher runs verification for five packaged examples, twelve arrangements and two Full files. The automated GUI checks enter the packaged Studio main class directly for demo and project startup. They exercise live windows and controls. They do not test desktop file associations, double-click behaviour or manual usability.
- The public Full recordings reconstruct six intermediate and final 0.1.7 checkpoints. Their complete file digests must match the independently recorded capture hashes before either replay suite can consume them. The *Composing a Kitchen* check also compares the binary recording, TSV, replay and imported arrangement for all 83 completed ticks.
- Existing tests cover conservation, rejection, independent editing, probes, Full replay and Extended refusal, repeated seeking, comparison, undo, persistence across JVMs and software camera output. The temporary copy of ArrangementCheck changes only the Metal availability assertion to require software presentation. No assertions are dropped. The science panels and section tests check rendered fields. Offline export produces a two-frame 60 fps PNG sample.
- The output is a fresh `dcw-ci-evidence/` with results.json, verification.log, input and payload hashes, inner manifests, application-generated PNGs and SHA256SUMS. On failure, inspect the log and retain the partial evidence separately before another run. Checksums cover files, not empty folders.

A pass describes automated reconstruction and controls on that runner. It does not establish equivalent hardware performance, human desktop qualification, identical display pixels across platforms, independent physical validation or food safety.
