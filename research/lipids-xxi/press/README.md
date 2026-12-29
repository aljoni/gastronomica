# What can a press trial establish?

Oil collected over a trial can exceed the inventory of a closed press if collection includes filling. These post hoc checks use published numbers to test accounting assumptions. They provide no calibration, held-out prediction or validation of a heated specimen.

## One cake, two draining faces

[Van den Akker, Hazelhoff Heeres & Kloek, §§8–11, Tables 2–3 and Fig. 10](https://aiche.onlinelibrary.wiley.com/doi/full/10.1002/aic.17307) report four nominal 40 × 40 cm chambers, each 30 mm wide. Together they hold 19.2 L, or 17.47 kg if entirely filled with oil at the assumed 910 kg/m³. The typical ~20 kg per trial exceeds that nominal inventory. Liquid already leaves during filling and tubing delays collection. The precise window is unclear.

Test 2 used a nominal 0.5 bar/min ramp, roughly 5 bar gauge maximum and 15.2 min of expression. The authors used outflow in calibration. The measured final cake was 24.3 mm thick. Their mirrored simulation gave 2 × 11.4 mm, 6.17% thinner, with a different starting thickness. The central minimum in solid fat was more pronounced in the simulation.

The [Delft thesis, §5.1 and Figs. 5.9–5.10](https://repository.tudelft.nl/file/File_5fbb8c24-8133-411f-b9ab-8cf4195064a1#page=43) describes overlapping milk-fat trials. It reports one-second weighing, manual pressure control and final nuclear magnetic resonance (NMR) measurements. The 95% intervals use ten samples per layer across five layers of one cake. They omit position error and between-run variability. Oil drips, melting and crumbling complicated cutting.

If each chamber compressed from at most 30 mm to a uniform 24.3 mm without rebound, fixed area times 5.7 mm gives **at most 3.65 L** across four chambers. This assumes closed feed, incompressible saturated contents, no phase change and liquid-only exit. Two symmetric faces split the loss, giving at most 3.125 µm/s per face averaged over 912 s. These conditional bounds use nominal dimensions without measurement tolerances. Actual test 2 yield remains unknown.

## An independent check on filling

[Cremer et al., methods and discussion of Figs. 4a and 7a](https://orbi.uliege.be/bitstream/2268/295683/1/Peculiar%20Crystallisation%20behaviour-authorsversion.pdf#page=3) supplied ~200 mL to a 5.6 cm diameter, 20 mm wide chamber, about four chamber volumes. At 25 °C, filling reached 3 bar with a 15 min hold, then squeezing reached 6 bar with a 10 min hold. Olein yield by recovered mass was 76.1 ± 0.5% for M1 and 64.2 ± 0.9% for M4 (triplicate, mean ± SD). Opposing one-SD endpoints span 10.5–13.3 percentage points of difference. This descriptive range has no confidence level. Palm oil and stearin composition and cooling schedules varied. The similar ~9% solids after 240 min preceded final cooling, so press-entry solids cannot be inferred.

## Do the solids balance?

For unmodified palm oil, let F and C be pulsed-NMR solids fractions of slurry and cake. Interpret weighed olein yield Y on the same feed basis. Complete recovery into two streams, liquid-only filtrate and unchanged phases require Y = 1 − F/C. The inferred excess of cake solids is feed mass times [(1 − Y)C − F].

* [US 5,621,125, Example 1, Table I, B](https://patents.justia.com/patent/5621125) used 1,000 g melted at 70 °C, still for 16 h at 23 °C and pressed for one hour. The +0.2 g excess is compatible with rounding. Count the repeated control once.
* [US 5,872,270, Examples 1–2, controls B](https://patents.google.com/patent/US5872270A/en) used 1,200 g melted at 65 °C, crystallised at 23 °C and pressed for 30 min. Still for 16 h and stirred for 5 h give +31.44 and +58.20 g respectively. Both remain positive after rounding. Table 1 reports 15% and 12% slurry solids despite a claim of equal amounts.

Each example leaves pressure unspecified. Rounding spans all combinations of half a last printed digit in F, C and Y at fixed feed mass. The discrepancies challenge the joint assumptions or reporting. Phase change, sampling and recovery remain unresolved. These patent examples supply no statistical uncertainty.

Run `python3 -IB check.py` here with Python 3.9 or later. Compare [the calculations](check.py) with [reference output](reference.txt). Extra digits support reproducibility only.
