# Studio 0.1.7 · Windows and Linux release build

These unsigned x86-64 packages bundle Java 21 and use Studio’s software renderer. See the [installation guide](../INSTALL.md) for the first launch and [operator guide](../README.md) for the prepared examples. Studio is an experimental model and cannot assess food safety.

## Rebuild from the public source

Use a clean checkout, native x86-64 Windows or Linux, Python 3.12 or later, curl, and a graphical desktop. The Linux CI runner uses Xvfb. Use an unused output directory, a short temporary path with space available, and the tagged 0.1.7 source. From the checkout root run one of the following.

~~~powershell
python -IB studio/release/build.py studio-out
~~~

~~~sh
xvfb-run -a -s '-screen 0 1600x1000x24 -nolisten tcp' python3 -IB studio/release/build.py studio-out
~~~

For a local build with no network, add `--jdk-archive` and the path to the matching original Temurin JDK archive. The builder verifies the download against its pinned SHA-256 before extraction, compiles Core and Studio for Java 21 and creates the runtime with jlink. Application JARs use fixed timestamps. The SHA-256 of the sorted entry digest list checks every class and resource against the original Studio build. Only directories and the vendor-specific JAR manifest are excluded. The packaging code fixes entry order and dates. JDK and compression tool differences can still change archive bytes.

## Automated qualification

The release workflow runs on pushes to `release/studio-0.1.7` and branches starting with `release/studio-0.1.7-`. It also allows manual dispatch on these branches once available on the default branch. It has read-only repository permissions. It creates no tag or release.

The builder extracts the archive to a path containing spaces, compares all file digests and runs the actual launcher with `--verify` on the three public TSVs and two generated examples. It checks the extracted JARs and runtime with SessionCheck, SpatialCheck, LipidCheck, RoomTest, FlowSurfaceCheck and FlowStudy. WindowCheck and ViewCheck each open Swing windows in separate create and resume processes. The tests stop on failure. Their captures and results document automated runner checks. They establish no human usability or physical GPU result.

The package artifact includes the archive and SHA256SUMS. The smaller checks artifact includes TESTS.json, the package digest, the runtime source digest, three window captures and its own SHA256SUMS. Verify the archive digest before distribution. The extracted image includes a separate checksum list for its contents. Use `./gastronomica-studio --verify examples/Fork.tsv` on Linux or `.\Studio.cmd --verify examples\Fork.tsv` in Windows PowerShell. Expect a verified clock of 51 seconds.

## Java runtime and redistribution

The [Eclipse Temurin 21.0.13.1+2 release](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2) supplies the OpenJDK binaries. Preserve the complete `runtime/legal` tree with its module licences, exceptions and notices. The image is linked from the unmodified JDK modules. The recipe and exact inputs are recorded in the builder. The application carries the project LICENSE, NOTICE and THIRD_PARTY.md.

Supply the [corresponding Temurin source archive](https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz) alongside the published downloads. The same source covers both runtime images. Check the file against TEMURIN-SOURCE.sha256 before publishing. The SHA-256 is `427e3eaec042f61c93258b5a42c86f3ddbad45a2ba95132dd4a3e3c07414bc8c`.
