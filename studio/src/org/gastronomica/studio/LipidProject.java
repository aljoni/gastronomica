package org.gastronomica.studio;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.MeltSpectrum;
import org.gastronomica.ThermalArray;
import org.gastronomica.ThermalArray.Frame;

/** Immutable instructions for a separate research instrument. Never replayed as a Kitchen session. */
record LipidProject(Fixture fixture, Programme a, Programme b) {
    static final int END = 600, SAMPLE = 10, LAST = END / SAMPLE;
    // AMF rows from Lipids VIII material.csv. Gerlei et al., Foods 2024, Tables 3–4 (CC BY 4.0).
    static final String EVIDENCE = """
            Gerlei et al., doi:10.3390/foods13203305 (CC BY 4.0), Tables 3–4. AMF only.
            C,pNMR_pct,spread_pp,DSC_pct,spread_pp,H_J_g,spread_J_g
            10,42.40,0.24,49.07,1.26,61.96,2.51
            20,13.89,0.16,14.87,0.16,61.96,2.51
            30,2.71,0.18,1.10,0.10,61.96,2.51
            35,0.23,0.16,0.01,0.01,61.96,2.51
            """;
    static final String MODEL = ThermalArray.VERSION+" "+MeltSpectrum.VERSION+" AMF/split 1\n"+EVIDENCE+"""
            Apparent solid fraction = pNMR/100. Excess J/kg = H*1000*(DSC10-DSC)/100.
            Different preparations. Indirect pNMR and DSC reheating at 5 K/min from -80 C.
            10–35 C intact start, peak memory, frozen inventories on cooling, 10 C zero.
            Fixed links. Density 917 kg/m3, cp 2000 J/kg/K, k .175 W/m/K, all proxies.
            48 x 32 x thickness mm. Base x[4,36) y[8,28) mm at contact W/m2/K, rest 1/12.
            Explicit cubic cells, pitch .004/scale m, dt=1/rate s. Other faces insulated.
            Bath at 0,240,360 s. Proportional draw from each liquid channel after heat step.
            Binary64 records every 10 s through 600 s. No flow, mixed ingredients or safety model.
            """;
    private static List<Knot> knots() {
        var rows=EVIDENCE.lines().skip(2).map(line->line.split(",")).toList();
        double first=Double.parseDouble(rows.getFirst()[3])/100;
        double scale=Double.parseDouble(rows.getFirst()[5])*1000;
        return rows.stream().map(r->new Knot(Double.parseDouble(r[0]),Double.parseDouble(r[1])/100,
                scale*(first-Double.parseDouble(r[3])/100))).toList();
    }

    static LipidProject example() {
        return new LipidProject(new Fixture(10,16,140,2,2),
                new Programme(34,11,34,180,0),new Programme(34,11,34,180,45));
    }

    LipidProject {
        Objects.requireNonNull(fixture);
        Objects.requireNonNull(a);
        Objects.requireNonNull(b);
    }
    private static void checkC(int c) {
        if (c < 10 || c > 35) throw new IllegalArgumentException("Use 10–35 °C for this material.");
    }

    record Fixture(int initial, int mm, int contact, int scale, int rate) {
        Fixture {
            checkC(initial);
            if (mm<8 || mm>24 || mm%4!=0 || contact!=70 && contact!=140 ||
                    scale<1 || scale>3 || rate!=2 && rate!=4)
                throw new IllegalArgumentException("Unknown fixture or integration settings.");
        }
        int cells(){ return 12*8*(mm/4)*scale*scale*scale; }
        ThermalArray.Setup setup() {
            int n=scale;
            var base=new ArrayList<Double>(12*8*n*n);
            for(int y=0;y<8*n;y++) for(int x=0;x<12*n;x++)
                base.add(x>=n && x<9*n && y>=2*n && y<7*n ? contact : contact/12.);
            return new ThermalArray.Setup(12*n,8*n,mm/4*n,.004/n,1./rate,
                    917,2000,.175,initial,knots(),base);
        }
        // Budget for two 61-snapshot histories plus working state. Includes object overhead.
        long workingBytes() { return cells()*(2L*(LAST+1)*80+512); }
    }

    record Programme(int first, int middle, int last, int at, int percent) {
        Programme {
            checkC(first); checkC(middle); checkC(last);
            if (at<130 || at>290 || at%SAMPLE!=0 || percent<0 || percent>60)
                throw new IllegalArgumentException("Choose one 0–60% draw on a 10 s record from 130 to 290 s.");
        }
        private static Score.Cue bath(int id,int second,int c) {
            return new Score.Cue(id,second,"heat",List.of("Bath",""+c),true,false);
        }
        Score score() {
            // Studio heat holds + timeline marker. The actual removal is a typed intervention
            // here, never a Kitchen command or an inferred transfer from arbitrary marker text.
            return new Score(END,false,List.of(bath(1,0,first),bath(2,240,middle),bath(3,360,last),
                    new Score.Cue(4,at,"mark",List.of(percent+"% liquid"),percent>0,false)));
        }
        int sharedUntil(Programme prior) {
            int t=first!=prior.first ? 0 : middle!=prior.middle ? 240 : last!=prior.last ? 360 : END;
            if (percent!=prior.percent || at!=prior.at) {
                if (percent>0) t=Math.min(t,at-SAMPLE);
                if (prior.percent>0) t=Math.min(t,prior.at-SAMPLE);
            }
            return t;
        }
    }
    record Run(Programme programme, List<Frame> frames, int resumedAt) {
        Run {
            frames=List.copyOf(frames);
            if (frames.size()!=LAST+1) throw new IllegalArgumentException("Incomplete history");
        }
        Frame frame(int index) { return frames.get(index); }
    }
    record Pair(LipidProject input, Run a, Run b) {}

    static void cancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    private Run run(Programme plan, Run parent, Run other, IntConsumer seconds) {
        cancelled();
        if (other!=null && plan.sharedUntil(other.programme)>plan.sharedUntil(parent.programme))
            parent=other;
        int prefix=parent==null ? 0 : plan.sharedUntil(parent.programme);
        if (parent!=null && plan.equals(parent.programme)) {
            seconds.accept(END);
            return new Run(plan,parent.frames,END);
        }
        var frames=new ArrayList<Frame>(LAST+1);
        var setup=fixture.setup();
        ThermalArray grid;
        if (parent==null || prefix==0) {
            grid=new ThermalArray(setup);
            frames.add(grid.frame());
        } else {
            var frame=parent.frame(prefix/SAMPLE);
            if (!setup.equals(frame.setup()) || frame.tick()!=prefix*fixture.rate)
                throw new IllegalArgumentException("Incompatible thermal checkpoint");
            frames.addAll(parent.frames.subList(0,prefix/SAMPLE+1));
            grid=frame.resume();
        }
        var score=plan.score();
        var holds=score.lane("heat");
        int drawTick=score.get(4).second()*fixture.rate;
        for (int i=0;i<holds.size();i++) {
            var key=holds.get(i);
            int until=i+1==holds.size() ? score.duration() : holds.get(i+1).second();
            int bath=Integer.parseInt(key.args().getLast());
            for (int second=Math.max(key.second(),prefix); second<until; second++) {
                for (int s=1;s<=fixture.rate;s++) {
                    cancelled();
                    int step=second*fixture.rate+s;
                    grid.advance(bath,step==drawTick ? plan.percent/100. : 0);
                }
                if ((second+1)%SAMPLE==0) {
                    frames.add(grid.frame());
                    seconds.accept(second+1);
                }
            }
        }
        return new Run(plan,frames,prefix);
    }

    Pair calculate(Pair prior,IntConsumer progress) {
        cancelled();
        var runtime=Runtime.getRuntime();
        if (fixture.workingBytes()+(48L<<20)>runtime.maxMemory()-runtime.totalMemory()+runtime.freeMemory())
            throw new IllegalArgumentException("Insufficient heap headroom. Choose fewer cells or relaunch with more memory.");
        if (prior!=null && !fixture.equals(prior.input.fixture)) prior=null;
        var first=run(a,prior==null ? null : prior.a,prior==null ? null : prior.b,progress);
        var second=run(b,first,prior==null ? null : prior.b,v->progress.accept(END+v));
        return new Pair(this,first,second);
    }
}
