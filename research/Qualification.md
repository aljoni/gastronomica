# Lipids I–VI · How to check this publication

This is an independent research line based on [the public 0.2.0-alpha source](https://github.com/aljoni/gastronomica/commit/ec0b7f3e5cd21e1d8cf892547ebad82f621f2bb4). The [reproduction guide](README.md) identifies each scientific snapshot, the expected counts and the distinction between original and publication commits.

## Verification design

* Compare the complete Core source tree, including tests, with the corresponding research checkpoint at each phase. Preserve the original references. Keep the VI viewer HTML outside the numerical reference list and retain its grid validator independently. Generating the HTML is unnecessary for testing the solver.
* Start each study in an unused directory at its designated revision. Recompute the results, compare every listed SHA-256 digest and retain deliberately rejected calculations. Historical records hash their own source inputs. There is no floating-point tolerance in a byte comparison.
* Use the original local toolchain as a control. The qualification host is an Apple M2 Max running macOS arm64 with Homebrew OpenJDK 21.0.13.1 and Python 3.9.6. The measured runs on this host are distinct from CI or cross-platform validation.
* Run the library and command-line tests separately. With the required Gradle cache populated, run `cd engine` then `sh gradlew --offline --no-daemon test javadoc`. A first Gradle setup can require network access. The scientific runners themselves use the JDK and Python standard library.

## What an exact replay can still get wrong

In the [pulse test](lipids-vi/tracer/README.md), a higher-order unlimited scheme gave concentrations of −0.125 and 1.125. It was rejected. The bounded schemes conserved the label but blurred the discontinuity by different amounts. Global closure alone cannot certify connectivity. The [apparatus test](lipids-vi/pressure/README.md) shows how a receiver can conceal different upstream pressures even with perfect data. The [geometry control](lipids-vi/Notebook.md) stops when the remaining material cannot fit into a compressed cell. The [surface experiment](lipids-vi/Surface.md) separately tests evaporation, uptake and reapplication under assumed exchange laws.

The thermal, phase, apparatus and movement benchmarks have deliberately different domains. Do not concatenate them into a prediction of a whole roast. The first new physical data should independently constrain storage, pressure, displacement and the residence time of a marked pulse. Hold back an alternative resistance or support condition to test the resulting model.

## Local results at publication

The six public snapshots matched their original Core source trees. Rebuilding the five historical runs from their pinned Git archives reproduced 11, 20, 20, 20 and 74 checksums. The public VI source reproduced the remaining 135 in separate matrix, tracer and independent envelope jobs including the binary closure audit. **280 of 280 listed outputs matched** on the reference host. That count includes manifests, recorded histories and expected refusal records. It is not a count of physical experiments.

The combined library and CLI build passed 580 tests across 78 suites with zero skipped, and Javadoc completed. The separate VI run covered 37 completed configurations, 222 recorded grid states and 37 saved generations. Maximum sampled residuals in the configuration matrix were 2.072 × 10⁻¹³ kg total, 4.184 × 10⁻¹⁵ kg grouped labels, 9.966 × 10⁻⁸ J thermal and 6.112 × 10⁻¹⁴ J mechanical, rounded upward. See the [full interpretation](lipids-vi/README.md) before using these results.
