Gastronomica CLI
Requires Java 21 on PATH or JAVA_HOME. This package does not bundle a runtime.
Start in the extracted directory. Keep bin/ and lib/ together.

macOS / Linux                        Windows PowerShell
sh bin/gastronomica --study list     .\bin\gastronomica.bat --study list

Use --study mince runs/mince or --study egg runs/egg for matched treatments.
Use --study fire runs/fire for the paired freezing experiment.
Append --summary to omit the large binary fields. Use a new path each time.
For Breath of the Wok, use --wok list, then --wok toss runs/toss.
Check every output with --wok toss runs/again runs/toss.
Use --wok still runs/still for the matched control. These include full fields.
Run --oven examples/loaf.oven to exercise the prepared dough scenario.

Read docs/studies.md for offline recording, replay, optional field viewers,
expected observations and limits. See docs/cli.md for the scenario language.
Gradle examples in those guides require the full source checkout.
See LICENSE, NOTICE, THIRD_PARTY.md and docs/AI-DEVELOPMENT.md.

Experimental research software. Never use to assess food safety or suitability
for consumption.
