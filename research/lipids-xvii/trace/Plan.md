# Confined passage · numerical protocol

Known before this study were the [XV](../../lipids-xv/trace/README.md) wave and [XVI](../../lipids-xvi/trace/README.md) results, including the 126.9988191% thin-pulse L1 error. No experimental outcomes, fit or new material properties. All new inputs are synthetic and dimensionless.

* Reproduce the XVI failure to within 0.001 percentage point with unchanged SWITCH. Keep all three origins, the same pulse widths, smooth complement, positive and negative travel, stop and restart. Evaluate mean inventories on exactly the same output cells for every method.
* Test the hypothesis that storing source order can separate errors from repeated transport and from missing subcell information. Compute local bounds allowed by each initial inventory under ordered movement. Check the exact answers against those bounds, and check SWITCH for violations. Additional initial samples must be explicitly supplied. Never infer them from an output.
* Run 16 starting alignments at n = 320, step and spatial sweeps, three extra laps before reversal, and a second protocol with changing clearances including squeeze and reopening. Track absolute and origin-relative L1 mass error, peak local fraction error and excess intermingling. Include intermediate positions. A correct return or global inventory alone is insufficient.
* Require finite, nonnegative origin masses, no excess withdrawal, less than 1e−10 relative drift and carrier discrepancy, and exact accounting of occupied lengths in the ordered representation. Retain both improvements and regressions. Keep the local warning. Do not use this restricted test to qualify physical mixing, the coupled film or any ingredient.

Further choices of parameters and diagnostics are exploratory. Prepared with AI assistance from OpenAI Codex.
