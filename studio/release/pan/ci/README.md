# Check the Studio 0.3.0-alpha downloads

Run on a disposable native runner for each target, from a clean checkout of the release source with automatic line-ending conversion disabled. Supply the **reviewed application archive** for that platform and the corresponding **SHA256SUMS** in `packages`. The script executes the package after checking the digest. A manifest from an unknown source cannot establish trust.

Use Python 3.12 or later, JDK 21 in `JAVA_HOME`, a fresh temporary directory and a graphical session on Windows and Linux. CI uses Windows Server 2025, Ubuntu 24.04 on both CPU architectures and macOS 15 on Apple Silicon. Linux needs Xvfb, xauth, fontconfig, FreeType, desktop fonts such as DejaVu and normal Java desktop libraries including X11, Xext, Xi, Xrender and Xtst. Windows needs the ability to create temporary symbolic links for the inherited file tests. Respect the runner’s security policy. No third-party Python modules or external encoder are required.

Run the command for the current system from the repository root.

```powershell
python -IB studio/release/pan/ci/test.py packages windows
```

```sh
xvfb-run -a -s '-screen 0 1600x1000x24 -nolisten tcp' python3 -IB studio/release/pan/ci/test.py packages linux
xvfb-run -a -s '-screen 0 1600x1000x24 -nolisten tcp' python3 -IB studio/release/pan/ci/test.py packages arm64
python3 -IB studio/release/pan/ci/test.py packages macos
```

## Reading a result

Require a zero exit and final **PASS** for each system. Each subprocess has a five-minute timeout. A higher job timeout allows for the full set. The test scripts leave the archives unchanged. They create transient test files, including diagnostic PNGs, inside the temporary directory. No upload or publishing step is included.

* The platform launcher checks three example Kitchen records, two packaged arrangements, twelve earlier arrangements and two Full recordings. The launcher also recalculates Direct, Reverse, Column, Closed and Continue. All five complete journal files must match their SHA-256 references. Continue restores Direct at second 180. The separate 15-preset check compares each record digest and observation count. No tolerance is substituted for a mismatch.
* The editable First-light project must map precisely to 420 presentation frames with a change at 180 and a final hold at 360 simulated seconds. The check reads the frame map on standard output independently of progress messages.
* Portable runs use the extracted JVM for all Java execution. The host JDK compiles the test helpers. Direct x86-64 JVM invocations use the same process-local exponential, logarithm and power options as the launcher. Linux ARM64 retains the default settings. Portable checks reuse the earlier DCW fixtures, replay tests, camera and image requirements, save and reopen tests and live component tests. The current pan also opens in a separate graphical process.
* On macOS, the application launcher uses its own linked runtime. A separate JDK 21 runs LinuxHistories and the headless component checks against the package JARs because the linked runtime has no command-line Java launcher. The test has no GPU requirement. A hosted Mac pass cannot establish physical Metal behaviour, downloaded-app trust, screen-reader output or hands-on interaction.

Reference calculations are documented in the [pan research](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix). The earlier test helpers are in [DCW qualification](../../dcw/ci). The current cross-platform helpers are under [alpha/cross](../../alpha/cross).
