/**
 * Re-evaluate one 0.1 protocol through Experiment in order to extract k.
 * The original wire format does not include conductivity. The Python driver
 * checks each first-cell temperature against the untouched LabEngine process.
 */
public final class LegacyContact {
    public static void main(String[] args) {
        for (String arg : args) {
            int n = Integer.parseInt(arg);
            var sample = new Experiment.Sample("steak", 38452, 28, 8, n);
            var exposure = new Experiment.Exposure(210, 22, 250, true, false);
            var trial = new Experiment(sample, exposure, sample.project(), 0, 0);
            for (int i = 0; i < 3; i++) trial = trial.step(60);
            var c = trial.columns().getFirst().profile.cells().getFirst();
            System.out.println(n + "," + c.food().temperatureC() + "," + c.conductivityWPerMK());
        }
    }
}
