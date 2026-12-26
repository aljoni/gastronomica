import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Single-owner stdin/stdout adapter. See docs/Science.md for wire protocol. */
public final class LabEngine {
    private Experiment experiment;
    private OvenBench oven;

    static void expect(String[] words, int count) {
        if (words.length != count) throw new IllegalArgumentException("Wrong argument count");
    }

    private static double number(String word) {
        double n = Double.parseDouble(word);
        if (!Double.isFinite(n)) throw new IllegalArgumentException("Nonfinite value");
        return n;
    }

    private Experiment next(String[] w) {
        if (w[0].equals("empty")) {
            expect(w, 9);
            var preset = new Experiment.Sample(w[1], Long.parseLong(w[2]), number(w[3]), number(w[4]), Integer.parseInt(w[5]), true);
            return Experiment.empty(preset, new Experiment.Exposure(number(w[6]),number(w[7]),number(w[8]),true,false));
        }
        if (w[0].equals("new")) {
            if (w.length != 9 && w.length != 10) throw new IllegalArgumentException("Invalid sample settings");
            boolean rim = w.length == 10 && w[9].equals("rim");
            boolean strip = w.length == 10 && StripTrial.MODES.contains(w[9]);
            boolean moving = rim || strip || w.length == 10 && w[9].equals("moving");
            if (w.length == 10 && !moving && !w[9].equals("fixed"))
                throw new IllegalArgumentException("Expected moving, rim or fixed");
            var sample = new Experiment.Sample(w[1], Long.parseLong(w[2]), number(w[3]), number(w[4]),
                    Integer.parseInt(w[5]), moving, rim);
            var e = new Experiment.Exposure(number(w[6]), number(w[7]), number(w[8]), true, false);
            if (strip) return StripTrial.start(sample,e,w[9],StripTrial.COUNT);
            return new Experiment(sample, e, sample.project(), 0, 0);
        }
        if (w[0].equals("load")) {
            expect(w, 2);
            return LabCheckpoint.load(w[1]);
        }
        if (experiment == null) throw new IllegalArgumentException("Start or load a sample");
        var e = experiment.exposure();
        return switch (w[0]) {
            case "insert" -> {
                expect(w, 6);
                yield experiment.insert(new Experiment.Sample(w[1], Long.parseLong(w[2]), number(w[3]),
                        number(w[4]), Integer.parseInt(w[5]), true));
            }
            case "butter" -> {
                expect(w, 3);
                yield experiment.addButter(number(w[1]), number(w[2]));
            }
            case "step" -> {
                expect(w, 2);
                yield experiment.step(Integer.parseInt(w[1]));
            }
            case "turn", "rest", "pan" -> {
                expect(w, 1);
                if (experiment.empty()) throw new IllegalArgumentException("Insert a specimen first");
                boolean turn = w[0].equals("turn");
                yield experiment.change(new Experiment.Exposure(e.panC(), e.ambientC(), e.h(),
                        turn ? e.onPan() : w[0].equals("pan"), turn != e.turned()));
            }
            case "heat" -> {
                expect(w, 4);
                yield experiment.change(new Experiment.Exposure(number(w[1]), number(w[2]), number(w[3]),
                        e.onPan(), e.turned()));
            }
            default -> throw new IllegalArgumentException("Unknown command");
        };
    }

    String handle(String line) {
        try {
            if (line.length() > 3_510_000) throw new IllegalArgumentException("Oversized command");
            String[] words = line.strip().split("\\s+", 10);
            if (words[0].equals("save") || words[0].equals("save1")) {
                expect(words, 1);
                if (oven != null) {
                    if (words[0].equals("save1")) throw new IllegalArgumentException("No legacy oven format");
                    return "{\"checkpoint\":\"" + oven.save() + "\"}";
                }
                if (experiment == null) throw new IllegalArgumentException("Nothing to save");
                return "{\"checkpoint\":\"" + LabCheckpoint.save(experiment, words[0].equals("save1")) + "\"}";
            }
            OvenBench future = switch (words[0]) {
                case "oven" -> OvenBench.start(words);
                case "new", "empty" -> null;
                case "load" -> {
                    expect(words, 2);
                    yield OvenBench.matches(words[1]) ? OvenBench.restore(words[1]) : null;
                }
                default -> oven == null ? null : oven.next(words);
            };
            if (future != null) {
                String reply = Snapshot.json(future);
                oven = future;
                experiment = null;
                return reply;
            }
            Experiment candidate = next(words);
            String reply = Snapshot.json(candidate);
            experiment = candidate;
            oven = null;
            return reply;
        } catch (NumberFormatException ex) {
            return "{\"error\":\"Invalid numeric argument\"}";
        } catch (RuntimeException ex) {
            String message = ex.getMessage() == null ? "Worker error" : ex.getMessage();
            String safe = message.substring(0, Math.min(240, message.length())).replaceAll("[\\x00-\\x1f\"\\\\]", " ");
            return "{\"error\":\"" + safe + "\"}";
        }
    }

    public static void main(String[] args) throws IOException {
        var worker = new LabEngine();
        try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null && !line.strip().equals("quit")) {
                System.out.println(worker.handle(line));
                if (System.out.checkError()) break;
            }
        }
    }
}
