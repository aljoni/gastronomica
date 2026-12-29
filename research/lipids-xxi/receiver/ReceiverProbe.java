import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.gastronomica.HeadReceiver;
import org.gastronomica.HeadReceiver.Donor;
import org.gastronomica.HeadReceiver.Stop;
import static java.lang.StrictMath.*;

/** Research driver. Reads SI area, depth, steps and (mass,height) pairs from standard input. */
public final class ReceiverProbe {
    private static final HeadReceiver LAW = new HeadReceiver(900, 9.81, 2.5e-5);
    private static final double T = .25;

    private ReceiverProbe() {}

    private static void check(boolean predicate) {
        if (!predicate) throw new AssertionError("Receiver invariant");
    }

    // Round-trip the entire evolving state. The boundary data and step plan stay fixed.
    private static final class State {
        double h, loss, maxMass, maxWork;
        final double[] left, q;
        final List<Stop> stops = new ArrayList<>();

        State(double h, double[] initial) {
            this.h = h;
            left = initial.clone();
            q = new double[left.length];
        }

        State resume() {
            int n = left.length;
            ByteBuffer buf = ByteBuffer.allocate(32 + 16 * n + 20 * stops.size());
            buf.putDouble(h).putDouble(loss).putDouble(maxMass).putDouble(maxWork);
            for (int i = 0; i < n; i++) buf.putDouble(left[i]).putDouble(q[i]);
            for (Stop s : stops) buf.putDouble(s.elapsedS()).putDouble(s.heightM()).putInt(s.donors());
            buf.flip();
            State copy = new State(buf.getDouble(), new double[n]);
            copy.loss = buf.getDouble();
            copy.maxMass = buf.getDouble();
            copy.maxWork = buf.getDouble();
            for (int i = 0; i < n; i++) {
                copy.left[i] = buf.getDouble();
                copy.q[i] = buf.getDouble();
            }
            while (buf.hasRemaining()) copy.stops.add(new Stop(buf.getDouble(), buf.getDouble(), buf.getInt()));
            return copy;
        }

        String json() {
            var events = new ArrayList<String>();
            for (Stop s : stops) events.add("[" + s.elapsedS() + "," + s.heightM() + "," + s.donors() + "]");
            return "{\"q\":" + Arrays.toString(q) + ",\"left\":" + Arrays.toString(left)
                    + ",\"h\":" + h + ",\"loss\":" + loss + ",\"mass\":" + maxMass
                    + ",\"work\":" + maxWork + ",\"stops\":" + events + "}";
        }
    }

    private static String run(double area, double start, int steps, double[] initial, double[] z, boolean resume) {
        State s = new State(start, initial);
        int n = initial.length;
        double dt = T / steps, b = 900 * area;
        for (int j = 0; j < steps; j++) {
            if (resume && j == steps / 2) s = s.resume();
            var donors = new ArrayList<Donor>();
            double top = s.h;
            for (int i = 0; i < n; i++) {
                donors.add(new Donor(s.left[i], z[i]));
                if (s.left[i] > 0) top = max(top, z[i]);
            }
            var move = LAW.step(area, s.h, dt, donors);
            check(move.heightM() >= s.h && move.heightM() <= top && move.dissipatedJ() >= 0);
            double previous = s.h, clock = 0;
            for (Stop stop : move.stops()) {
                check(stop.elapsedS() > clock && stop.elapsedS() <= dt && stop.heightM() > previous);
                clock = stop.elapsedS();
                previous = stop.heightM();
                s.stops.add(new Stop(j * dt + clock, previous, stop.donors()));
            }
            check(previous <= move.heightM());
            double before = s.h;
            s.h = move.heightM();
            s.loss += move.dissipatedJ();
            double arrived = 0, m0 = 0, m1 = 0;
            double e0 = .5 * b * start * start, e1 = .5 * b * s.h * s.h;
            for (int i = 0; i < n; i++) {
                double parcel = move.deliveredKg().get(i);
                check(parcel >= 0 && parcel <= s.left[i] && (z[i] > before || parcel == 0));
                s.left[i] -= parcel;
                s.q[i] += parcel;
                arrived += s.q[i];
                m0 += initial[i];
                m1 += s.left[i];
                e0 += initial[i] * z[i];
                e1 += s.left[i] * z[i];
                s.maxMass = max(s.maxMass, abs(initial[i] - s.left[i] - s.q[i]));
            }
            double stored = b * (s.h - start);
            s.maxMass = max(s.maxMass, max(abs(stored - arrived), abs(m0 - m1 - stored)));
            s.maxWork = max(s.maxWork, abs(9.81 * (e0 - e1) - s.loss));
            check(s.maxMass <= 1e-16 && s.maxWork <= 1e-17);
        }
        return s.json();
    }

    public static void main(String[] args) throws IOException {
        try (var in = new BufferedReader(new InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] fields = line.split(" ");
                int n = (fields.length - 3) / 2;
                double area = Double.parseDouble(fields[0]), h = Double.parseDouble(fields[1]);
                int steps = Integer.parseInt(fields[2]);
                check(steps > 0 && steps <= 1024 && fields.length == 3 + 2 * n && n > 0 && n <= 64);
                double[] m = new double[n], z = new double[n];
                for (int i = 0; i < n; i++) {
                    m[i] = Double.parseDouble(fields[3 + 2 * i]);
                    z[i] = Double.parseDouble(fields[4 + 2 * i]);
                }
                String out = run(area, h, steps, m, z, false);
                check(out.equals(run(area, h, steps, m, z, false)));
                if (steps > 1) check(out.equals(run(area, h, steps, m, z, true)));
                System.out.println(out);
            }
        }
    }
}
