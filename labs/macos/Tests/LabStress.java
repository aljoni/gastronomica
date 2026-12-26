import java.util.List;
import java.util.Random;

/**
 * Optional parameter sweep on the same Lab worker as the app. Includes the two grid
 * limits at maximum pan forcing and a seeded sample of intermediate conditions.
 */
public final class LabStress {
    private LabStress() {}

    public static void main(String[] args) {
        var foods = List.of("egg", "bacon", "steak");
        var random = new Random(7);
        double maxJ = 0, maxKg = 0;
        int completedSeconds = 0;
        for (int j = 0; j < 144; j++) {
            String food = foods.get(j % 3);
            double pan = j < 36 ? 260 : random.nextDouble(5, 260);
            double air = j < 36 ? 5 : random.nextDouble(5, 50);
            int cells = j < 36 ? (j / 3 % 2 == 0 ? 96 : 8) : random.nextInt(8, 97);
            double depth = switch (food) {
                case "steak" -> random.nextDouble(12, 50);
                case "bacon" -> random.nextDouble(2, 7);
                default -> random.nextDouble(9, 21);
            };
            double h = j < 36 ? 1200 : random.nextDouble(0, 1200);
            var sample = new Experiment.Sample(food, 2, depth, 8, cells, j/3%3 != 0,
                    food.equals("steak") && j/3%3 == 2);
            var exposure = new Experiment.Exposure(pan, air, h, true, false);
            var p = new Experiment(sample, exposure, sample.project(), 0, 0);
            try {
                if (food.equals("steak") && j % 4 != 0) p = p.addButter(
                        new int[]{2, 15, 40}[j/3 % 3], j % 2 == 1 ? 1 : 25);
                for (int minute = 0; minute < 20; minute++) {
                    if (minute == 8) p = p.change(new Experiment.Exposure(pan, air, h, true, true));
                    if (minute == 17) p = p.change(new Experiment.Exposure(pan, air, h, false, true));
                    p = p.step(60);
                    Snapshot.json(p); // Handles nonfinite quantities as errors.
                    completedSeconds += 60;
                    for (var c : p.columns()) {
                        maxJ = Math.max(maxJ, Math.abs(c.profile.balance().residualJ()));
                        maxKg = Math.max(maxKg, Math.abs(c.profile.balance().residualKg()));
                    }
                    if (p.medium() != null) {
                        var bath = p.medium();
                        maxJ = Math.max(maxJ, Math.abs(bath.residualJ()));
                        maxKg = Math.max(maxKg, Math.abs(bath.residualKg()));
                        if (minute == 10) {
                            String saved = LabCheckpoint.save(p, false);
                            if (!saved.equals(LabCheckpoint.save(LabCheckpoint.load(saved), false)))
                                throw new AssertionError("Cold charge checkpoint");
                        }
                    }
                    if (!(maxJ < 1e-5 && maxKg < 1e-10))
                        throw new IllegalStateException("Accounting residual above tolerance");
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("Case " + j + " at " + p.seconds() + " s " + sample + " " + p.exposure(), ex);
            }
        }
        System.out.println("PASS 144 cases / " + completedSeconds + " s, maximum absolute column / pool residuals "
                + maxJ + " J and " + maxKg + " kg");
    }
}
