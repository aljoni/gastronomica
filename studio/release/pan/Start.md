# Your first six minutes at the hob

Follow the [platform instructions](INSTALL.md) to launch the application. For the frying pan’s **Go to**, **Save** and **Open** shortcuts, use Command on macOS and Ctrl on Windows or Linux. Choose **Frying pan**. The first calculation, Direct, runs in the background. When its status says Ready, press **Play**. Speed changes how quickly you visit the stored seconds. You can pause at any time.

## Heat off, experiment running

1. Choose **Close** to frame the specimen. It is a 20 mm synthetic cube, initially at 15 °C. Drag to orbit, shift-drag to pan and scroll to move closer. Give the image focus to use the arrow keys, +, −, Home or Space.
2. Choose **Go to** (Ctrl+G), enter **180** and select **Temperature**. The pan began at 49 °C and has absorbed 5,760 J. The centre heat source is now off. Press **Play**. The floor can give up stored heat even as its own temperature falls.
3. At 360 s, choose **Inventory**. Look at three separate changes. The peak height fell by about 41%, contact area grew by 53%, and body mass fell by just 4%. The model also permits a change in spare internal volume. Height alone cannot tell you how much escaped.
4. Rewind. At **11 s** there has been a transfer. At **44 s** a column first meets the default 10 µm display threshold. Change **Film** to **0** to include every strictly positive column, then compare 100 µm. The physical calculation stays identical. Eligible columns can still be hidden or smaller than a pixel. All lengths are true scale.
5. Return to 180 s and choose **Branch**. Keep Centre and supply 32 W for the rest of the experiment. The left view holds your new result. **Pair** shows the previous run on the right. Compare the temperature and released volumes. The tiny difference in volume changes sign on a finer receiving grid. Do not infer an ordering. A more visible intervention is to stop heating at 64 s.

## Look more closely

> **30 December 2026 · [GS-2026-004](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-004).** The [original guide](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/Start.md#L16) could suggest one percentage for the whole specimen. The colours have always shown local values.

* **Native** shows calculated elements. **Reconstructed** estimates the top and eligible film slopes, retaining volume. It can leave real steps between columns. With no supported surface it stays native. **Mesh** shows computational edges. **Neutral** removes illustrative material colours where compatible. Diagnostics take priority.
* **Transition** is an index of progress. **Liquid** shows the liquid mass in each specimen cell divided by that cell’s current mass (0–20%). **Inventory** reports the retained liquid for the whole specimen. Liquid can remain inside a cell without an escape route. **Stress** shows axial compression and **Shift** vertical displacement. **Depth** applies to external film, **Viscosity** to the oil trial. Colours saturate at the legend limits. Click in the current image to inspect a cell or ring. **History** follows its index through recorded seconds.
* Windows and Linux use software graphics. **Automatic** isolates the pan when the camera passes room limits. **Kitchen** holds at an obstruction. **Detail** is the isolated diagnostic environment. Choose **Section** in Detail or Automatic. The default even body grid supports a central section. Both views use the same observations.
* **Run** starts the selected preset. **Edit** and **Advanced** act on the current calculation. Try **Reverse** to explore a liquid with a change of slope in pan coordinates, **Closed** to keep the active material inside, or **Release** to use the insert. An oil name selects viscosity data only.
* **Explore** groups other laboratories by question. Choose **Eggs & cream** for the earlier Arrangement demonstration. Pan and Kitchen have independent scientific records. Kitchen uses a prescribed thermal boundary. Direct uses a finite metal surface in its own experiment.

## Save a calculation or direct a film

**Save** (Ctrl+S) creates a new .pan history with full checkpoints. **Inputs** creates a .hob plan. **CSV** exports numerical observations. **Open** (Ctrl+O) recalculates plans and checks history bytes. Save the parent separately before leaving. The last two runs are in memory only. Cancelling a run keeps the two completed histories. Keep original files and use new names.

Choose **Open** in the pan, then **Examples/First-light.film** with **Direct.pan** alongside. This seven-second project has two shots. Select a shot, **Copy** it, select a camera key and drag in the preview to orbit. Use **Apply**, **Check path**, then **Save as**. Keep the new film with its companion .pan files. **Director** starts an edit using the current camera and recording. **Help** explains the keys. **Still** writes a PNG. **Frames** writes a silent sequence into a new folder with one image per presentation frame at 60 fps. Start small and use a disk with sufficient spare space. A complete sequence includes a frame map and completion file.

The camera can move between observations. The material always comes from a recorded whole second. Each shot locks its room. Use a cut to change rooms. Legacy .mshot cameras remain available near the bottom of the pan inspector. Only the .film format stores the new room, geometry and cutoff settings. Kitchen Arrangement still edits .dcw projects.

These are bounded experimental models. The illustrative finish is uncalibrated. Direct does not simulate commercial butter. No experiment qualifies food safety. Review **SCOPE.md** and **INSTALL.md** before sharing results.
