import com.google.gson.JsonObject;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import static java.lang.Math.*;

/**
 * Desktop port of FryingAudio.swift. One local synthesiser, no sampled assets.
 * The UI publishes scalars. The audio thread never touches LabEngine, a JSON
 * snapshot, or the event loop. Audio is an illustrative cue, not a measurement.
 */
final class KitchenAudio implements AutoCloseable {
    private static final int RATE = 48_000;
    private static final int BLOCK = 512;
    private final Thread output;
    private volatile State latest;
    private volatile boolean closed;

    KitchenAudio(Consumer<String> errorOnAnyThread) {
        if (Boolean.getBoolean("lab.silent")) {
            output = null;
        } else {
            output = Thread.ofPlatform().daemon().name("Lab cooking sound")
                .start(() -> play(errorOnAnyThread));
        }
    }

    void update(JsonObject s, boolean playing, double speed, double volume) {
        if (output == null || closed || s == null) return;
        latest = State.from(s, playing, speed, volume);
        LockSupport.unpark(output);
    }

    @Override public void close() {
        closed = true;
        if (output != null) LockSupport.unpark(output);
    }

    private void play(Consumer<String> report) {
        AudioFormat format = new AudioFormat(RATE, 16, 2, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, BLOCK * 4 * 4);
            Synth synth = new Synth();
            byte[] pcm = new byte[BLOCK * 4];
            State applied = null;
            line.start();
            while (!closed) {
                State next = latest;
                if (applied != next) {
                    synth.update(next);
                    applied = next;
                }
                if (synth.silent()) {
                    // No polling, no accumulating queue of silent output.
                    LockSupport.park(this);
                    continue;
                }
                synth.render(pcm, 0, BLOCK);
                for (int p=0; !closed && p<pcm.length; ) {
                    int n = line.write(pcm, p, pcm.length - p);
                    if (n == 0) throw new LineUnavailableException("No frames accepted");
                    p += n;
                }
            }
            line.stop();
            line.flush();
        } catch (LineUnavailableException | RuntimeException | LinkageError e) {
            if (!closed) report.accept("No audio output · " + e.getMessage());
        } finally {
            closed = true;
        }
    }

    // Temperatures in °C. Rates in g per simulated second. Oven is null for a pan.
    private record State(int seed, double surface, double moisture, double steam, double drip,
                         double molten, double poolVapour, double foam, double film, Double oven,
                         boolean contact, boolean playing, double speed, double volume) {
        private static double n(JsonObject o, String key) {
            return o == null ? 0 : o.get(key).getAsDouble();
        }

        static State from(JsonObject s, boolean playing, double speed, double volume) {
            ContactFootprint p = ContactFootprint.of(s);
            JsonObject bath = s.getAsJsonObject("medium"), strip = s.getAsJsonObject("strip");
            // A strip's receiver is also reported by vessel. Count it only once.
            JsonObject pool = strip == null ? null : strip.getAsJsonObject("pool");
            boolean on = s.get("onPan").getAsBoolean();
            Double oven = s.has("oven") ? n(s, on ? "panC" : "ambientC") : null;
            return new State((int)s.get("seed").getAsLong(), p.temperature(), p.moisture(),
                n(s,"evaporationGPS"), n(s,"dripGPS"), n(s,"liquidFatG"),
                1000*n(bath,"vaporKgPerS") + n(pool,"vaporGPS"), n(bath,"foam"),
                1000*n(bath,"filmFatKg") + n(pool,"lipidG"), oven,
                on && !s.getAsJsonArray("regions").isEmpty(), playing, speed, volume);
        }
    }

    private static float unit(double x) {
        return Double.isFinite(x) ? (float)clamp(x, 0, 1) : 0;
    }

    private static float root(double x) { return (float)sqrt(unit(x)); }
    // Swift Float.pi rounds towards zero. Keep filter coefficients in float,
    // especially the subtraction near 1 which affects the seeded burst clock.
    private static final float PI_F = 3.1415925f;
    private static float pole(float hz) { return 1 - (float)exp(-2*PI_F*hz/RATE); }

    /** A rapidly decaying noise burst with a longer damped resonance. */
    private static final class Grain {
        float x,y,c,s,burst,decay,left,right;
        int remaining;

        void start(float hz, float seconds, float amplitude, float roughness, float pan) {
            float step = 2*PI_F*min(.39f, hz/RATE);
            float damping = (float)exp(-1/(seconds*RATE));
            c = (float)cos(step)*damping;
            s = (float)sin(step)*damping;
            x = amplitude;
            y = 0;
            burst = amplitude * roughness;
            decay = (float)exp(-2.2f/(seconds*RATE));
            left = (float)sqrt(.5*(1-pan));
            right = (float)sqrt(.5*(1+pan));
            remaining = (int)(6*seconds*RATE);
        }

        float emit(float noise) {
            float value = y + burst*noise, previous = x;
            x = c*previous - s*y;
            y = s*previous + c*y;
            burst *= decay;
            remaining--;
            return value;
        }
    }

    private static final class Filter {
        static final float A = pole(170), B = pole(930), C = pole(3900), D = pole(11500);
        float bass,body,edge,air,room;

        void clear() { bass = body = edge = air = room = 0; }

        float sample(float noise, float brightness, float activity, float scrape, float fan) {
            bass += A*(noise-bass);
            body += B*(noise-body);
            edge += C*(noise-edge);
            air += D*(noise-air);
            room += .009f*(bass-room);
            float fizz = (edge-body) + brightness*(air-edge);
            return activity*(.65f*(body-bass)+fizz) + (body-bass)*scrape
                 + .012f*room + fan*(bass-.35f*room);
        }
    }

    private static final class Synth {
        static final float GAIN_STEP = 1/(.012f*RATE), SMOOTH = 1-(float)exp(-1/(.069f*RATE));
        static final float GUST = pole(17), SCRAPE = (float)exp(-1/(.054f*RATE)),
                           CLUSTER = (float)exp(-1/(.023f*RATE));
        static final int TAP1 = (int)(.0087*RATE), TAP2 = (int)(.0173*RATE), TAP3 = (int)(.0319*RATE);
        final Grain[] grains = new Grain[32];
        final Filter left = new Filter(), right = new Filter();
        final float[] roomL = new float[TAP3+1], roomR = new float[TAP3+1];
        int count, write, bits;
        long currentSeed = Long.MIN_VALUE;
        boolean inContact, clearAfterMute;
        State pending;
        float gain, intensity, bubbles, oil, tempo, fan;
        float gainTo, intensityTo, bubblesTo, oilTo, tempoTo, fanTo;
        float gust, untilBurst, cluster, scrape, attack;

        Synth() { Arrays.setAll(grains, i -> new Grain()); }

        float draw() {
            bits ^= bits << 13;
            bits ^= bits >>> 17;
            bits ^= bits << 5;
            return (bits >>> 8) * (1f/16_777_216);
        }

        float noise() { return 2*draw()-1; }

        void clear() {
            left.clear();
            right.clear();
            Arrays.fill(roomL, 0);
            Arrays.fill(roomR, 0);
            count = 0;
            fan = intensity = bubbles = oil = tempo = scrape = cluster = gust = 0;
            untilBurst = .008f*RATE;
        }

        void update(State state) {
            if (currentSeed != state.seed && gain > 0) {
                pending = state;
                gainTo = 0;
                return;
            }
            pending = null;
            if (currentSeed != state.seed) {
                currentSeed = state.seed;
                bits = state.seed == 0 ? 0xBA7C01D5 : state.seed;
                for (int i = 0; i < 5; i++) draw();
                clear();
                inContact = false;
            }
            float t = unit(((float)state.surface-38)/65);
            float wet = root(state.moisture/.55), steam = root(state.steam/.06);
            float heat = t*t*(3-2*t), fat = heat*root(state.molten/12);
            float local = .44f*wet + .49f*steam*(.22f+.78f*wet) + .30f*root(state.drip/.025);
            float activity = unit(heat*local*(.90f+.26f*fat));
            float speed = Double.isFinite(state.speed) ? (float)clamp(state.speed,0,32) : 0;
            boolean moving = state.playing && speed > 0;
            float volume = unit(state.volume);
            clearAfterMute = volume == 0;
            gainTo = moving ? volume : 0;
            // Time acceleration increases the event density, not the pitch.
            tempoTo = .55f + .45f*(float)sqrt(min(12,speed));
            if (state.oven != null) {
                fanTo = .17f*root((state.oven-20)/200);
                intensityTo = .095f*root(state.steam/.035);
                bubblesTo = .15f;
                oilTo = 0;
                tempoTo *= .12f;
                inContact = false;
                return;
            }
            fanTo = 0;
            float boil = root(state.poolVapour/.12);
            intensityTo = unit((state.contact ? activity : 0) + boil*(.42f+.23f*unit(state.foam)));
            bubblesTo = max(state.contact ? wet : 0, boil);
            oilTo = max(state.contact ? fat : 0, boil*unit(state.film/12));
            if (moving && state.contact != inContact) {
                if (volume > 0) contact(state.contact);
                inContact = state.contact;
            }
        }

        void add(float hz, float seconds, float amplitude, float roughness, float pan) {
            if (count < grains.length) grains[count++].start(hz,seconds,amplitude,roughness,pan);
        }

        void contact(boolean landing) {
            float g = landing ? .90f : .20f;
            float pan = noise()*.28f, shift = 1 + .08f*noise();
            add(126*shift, .028f, .17f*g, .09f, pan);
            add(412*shift, .020f, .070f*g, .18f, pan);
            add(1731*shift, .035f, .019f*g, .37f, pan);
            attack = 0;
            scrape = landing ? .17f : .080f;
            cluster = landing ? 1 : .15f;
        }

        void pop() {
            float u = draw(), v = draw(), a = draw(), pan = .82f*noise();
            float amplitude = (.29f+.71f*a*a)*(float)sqrt(intensity);
            if (u < .006f+.027f*oil) {
                add(950+2100*v, .005f, .34f*amplitude, 1.45f, pan);
                add(4900+4600*v, .0015f, .23f*amplitude, 1.3f, pan);
                cluster = min(1.5f,cluster+.65f);
            } else if (u < .08f+.23f*bubbles) {
                float radius = 1.10f+2.4f*v*v;
                add(3270/radius, .0016f+.0007f*radius, .095f*amplitude, 1.35f, pan);
            } else {
                add(2400+6100*v, .0009f+.0022f*a, (.08f+.05f*oil)*amplitude, 1.8f, pan);
            }
        }

        int tap(int offset) { return write>=offset ? write-offset : write+roomL.length-offset; }

        static void pcm(byte[] out, int offset, float sample, float gain) {
            int v = round(32767*gain*sample/(float)sqrt(1+sample*sample));
            out[offset] = (byte)v;
            out[offset+1] = (byte)(v>>8);
        }

        boolean silent() {
            if (gain != 0 || gainTo != 0 || pending != null) return false;
            if (clearAfterMute) {
                clear();
                clearAfterMute = false;
            }
            return true;
        }

        // Render interleaved little-endian stereo PCM. No per-sample allocation.
        void render(byte[] out, int offset, int frames) {
            int end = offset+4*frames;
            for (int i=offset; i<end; i+=4) {
                if (gain == 0 && pending != null) update(pending);
                if (silent()) {
                    Arrays.fill(out, i, end, (byte)0);
                    return;
                }
                gain += clamp(gainTo-gain,-GAIN_STEP,GAIN_STEP);
                intensity += (intensityTo-intensity)*SMOOTH;
                bubbles += (bubblesTo-bubbles)*SMOOTH;
                oil += (oilTo-oil)*SMOOTH;
                tempo += (tempoTo-tempo)*SMOOTH;
                fan += (fanTo-fan)*SMOOTH;
                scrape = scrape > .000001f ? scrape*SCRAPE : 0;
                cluster = cluster > .000001f ? cluster*CLUSTER : 0;
                float common = noise();
                gust += GUST*(common-gust);
                float activity = intensity*max(.28f,1+6.2f*gust+cluster);
                untilBurst -= 185*activity*tempo;
                if (untilBurst <= 0) {
                    pop();
                    untilBurst = -(float)log(max(.000001f,1-draw())) * RATE;
                }
                float fizz = .45f+.48f*oil, level = .143f*activity;
                attack = min(1,attack+260f/RATE);
                float scuff = scrape*attack;
                float l = left.sample(.72f*common+.69f*noise(), fizz,level,scuff,fan);
                float r = right.sample(.72f*common+.69f*noise(), fizz,level,scuff,fan);
                for (int j=0; j<count; ) {
                    Grain g = grains[j];
                    float sample = g.emit(noise());
                    l += g.left*sample;
                    r += g.right*sample;
                    if (g.remaining == 0) {
                        grains[j] = grains[--count];
                        grains[count] = g;
                    } else j++;
                }
                int a = tap(TAP1), b = tap(TAP2), c = tap(TAP3);
                pcm(out,i,  l + .13f*roomR[a] - .081f*roomL[b] + .051f*roomL[c],gain);
                pcm(out,i+2,r + .13f*roomL[a] - .081f*roomR[b] + .051f*roomR[c],gain);
                roomL[write] = l;
                roomR[write] = r;
                if (++write == roomL.length) write = 0;
            }
        }
    }

    private static byte[] signal(int block, State... states) {
        Synth synth = new Synth();
        byte[] bytes = new byte[4*RATE*states.length];
        for (int i=0; i<states.length; i++) {
            synth.update(states[i]);
            for (int n=0; n<RATE; n+=block) {
                synth.render(bytes, 4*(i*RATE+n), min(RATE-n,block));
            }
        }
        return bytes;
    }

    private static double rms(byte[] pcm, int second) {
        return rms(pcm, second*RATE + RATE/2, (second+1)*RATE);
    }

    private static double rms(byte[] pcm, int from, int end) {
        double total = 0;
        for (int i=4*from; i<4*end; i+=2) {
            int v = (pcm[i+1]<<8) | (pcm[i]&255);
            total += v*v;
        }
        return sqrt(total/(2*(end-from)))/32767;
    }

    // Match the 2.5 s profiles in macOS Tests/SoundTests.swift, excluding
    // the first half second of impact and ramp. Compare levels, not PCM bytes.
    private static double referenceLevel(State state) {
        Synth synth = new Synth();
        synth.update(state);
        int n = RATE*5/2;
        byte[] pcm = new byte[4*n];
        synth.render(pcm,0,n);
        return rms(pcm,RATE/2,n);
    }

    /** Offline checks using synthetic control packets. Never opens an audio device. */
    static void selfTest() {
        State hot = new State(29,101,.45,.045,.006,7,0,0,0,null,true,true,1,1);
        State dry = new State(29,180,0,0,0,7,0,0,0,null,true,true,1,1);
        State rest = new State(29,101,.45,.045,.006,7,0,0,12,null,false,true,1,1);
        State bath = new State(29,101,.45,.045,.006,7,.13,.9,12,null,false,true,1,1);
        State pause = new State(29,101,.45,.045,.006,7,0,0,0,null,true,false,1,1);
        State oven = new State(29,0,0,0,0,0,0,0,0,210.,false,true,1,1);
        State loaf = new State(29,0,0,.03,0,0,0,0,0,210.,true,true,1,1);
        State fast = new State(29,101,.45,.045,.006,7,0,0,0,null,true,true,12,1);
        State fresh = new State(30,101,.45,.045,.006,7,0,0,0,null,true,true,1,1);
        State muted = new State(30,101,.45,.045,.006,7,0,0,0,null,true,true,1,0);
        byte[] a = signal(BLOCK,hot,pause,hot,bath,oven,loaf,fresh,muted);
        if (!Arrays.equals(a, signal(137,hot,pause,hot,bath,oven,loaf,fresh,muted)))
            throw new AssertionError("Audio depends on driver block size");
        double ref = rms(a,0);
        if (!(ref>.01 && rms(a,1)==0 && rms(a,2)>.01 && rms(a,6)>.01 && rms(a,7)==0))
            throw new AssertionError("Audio pause, resume, reseed or mute");
        if (!(rms(signal(BLOCK,dry),0)<ref*.2 && rms(signal(BLOCK,rest),0)<ref*.1
            && rms(signal(BLOCK,bath),0)>ref*.15 && rms(signal(BLOCK,fast),0)>ref))
            throw new AssertionError("Frying, time compression and evaporation response");
        if (!(rms(a,4)>.002 && rms(a,5)<.1 && !Arrays.equals(signal(BLOCK,oven),signal(BLOCK,loaf))))
            throw new AssertionError("Oven fan or vapour response");
        State warm = new State(29,64,.45,.045,.006,7,0,0,0,null,true,true,1,1);
        State intense = new State(29,101,.7,.08,.02,14,0,0,0,null,true,true,1,1);
        double d=referenceLevel(dry), w=referenceLevel(warm), h=referenceLevel(hot), f=referenceLevel(intense);
        if (!(d<w && w<h && h<f && abs(h-.06455)<.004 && abs(f-.07676)<.004))
            throw new AssertionError("Level mismatch across four reference sound controls");
        System.out.printf(java.util.Locale.ROOT,
            "PASS procedural audio, 48 kHz stereo. RMS dry %.5f, warm %.5f, active %.5f, intense %.5f%n",d,w,h,f);
    }
}
