import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import static java.lang.StrictMath.*;

/** Rigid blank with prescribed gauge pressure. kPa, microlitres and seconds. */
public final class Blank {
    private Blank() {}
    static void check(boolean ok, String what) {
        if (!ok) throw new IllegalArgumentException(what);
    }
    static PrintWriter file(Path path) throws IOException {
        return new PrintWriter(Files.newBufferedWriter(path, StandardOpenOption.CREATE_NEW));
    }
    static void verify(PrintWriter out) throws IOException {
        if (out.checkError()) throw new IOException("incomplete record");
    }
    record Rig(double R, double C, double G) {
        Rig {
            check(R>0 && G>0 && C>0 && Double.isFinite(R+C+G) && Double.isFinite(R+1/G)
                    && C/(G+1/R)>0 && Double.isFinite(C/(G+1/R)), "invalid rig");
        }
        double S() { return R+1/G; }
        double tau() { return C/(G+1/R); }
        double flow(double input,double seconds) {
            return input*(-expm1(-seconds/tau()))/S();
        }
        Rig valve(double factor) { return new Rig(R,C,G*factor); }
    }
    record Pair(Rig first, Rig second) {}
    record Response(double S, double tau) {
        Response {
            check(S>0 && tau>0 && Double.isFinite(S+tau), "invalid response");
        }
        static Response observed(double amplitude,double time,double y1,double y2) {
            double decay=y2/y1-1;
            check(amplitude>0 && time>0 && y1>0 && decay>0 && decay<1,
                    "pulse outside inverse domain");
            return new Response(amplitude*(1-decay)/y1,-time/log(decay));
        }
        Rig choose(double R) {
            check(S-R>64*ulp(S) && R>64*ulp(S),"series split unresolved");
            double G=1/(S-R);
            return new Rig(R,tau*(G+1/R),G);
        }
        Rig tapped(double flow,double p) {
            check(flow>0 && p>0 && Double.isFinite(p+flow),"invalid tap observation");
            return choose(S-p/flow);
        }
        Pair join(Response other) {
            check(abs(S-other.S)>64*ulp(max(S,other.S)),"resistances unresolved");
            double RC=(other.tau*other.S-tau*S)/(other.S-S);
            double R=S-tau*S/RC;
            check(R>0 && RC>0 && Double.isFinite(RC), "non-passive inverse");
            double eps=64*ulp(max(S,other.S));
            check(R>eps && min(S,other.S)-R>eps,"joined split unresolved");
            return new Pair(new Rig(R,RC/R,1/(S-R)),new Rig(R,RC/R,1/(other.S-R)));
        }
    }

    // Separate runs, each with the chamber relaxed to zero. No feedthrough.
    static final double AMP=6, SAMPLE=2;
    static Response response(Rig rig) {
        return Response.observed(AMP,SAMPLE,rig.flow(AMP,SAMPLE),rig.flow(AMP,2*SAMPLE));
    }
    static final Rig BASE = new Rig(1,2,.1);
    static final Pair CLEAN=response(BASE).join(response(BASE.valve(4)));
    static final Rig ALIAS=response(BASE).choose(BASE.S()/2);
    static final Rig CHANGED=new Rig(1,2.10,.4);

    record Point(double t, double input, double p, double flow, double feed, double bath,
                 double source, double drag, double work) {}
    static Point step(Rig rig,Point a,double u,double dt) {
        check(dt>0 && Double.isFinite(dt+u),"invalid blank step");
        double tau=rig.tau(), w=u/(1+rig.R*rig.G), d=a.p-w;
        double f=-expm1(-dt/tau);
        double p=a.p-d*f;
        double intP=w*dt+d*tau*f;
        double intP2=w*w*dt+2*w*d*tau*f+d*d*tau*(-expm1(-2*dt/tau))/2;
        double v=(u*dt-intP)/rig.R, y=rig.G*intP;
        double loss=(u*u*dt-2*u*intP+intP2)/rig.R+rig.G*intP2;
        double errV=v-y-rig.C*(p-a.p);
        double errW=u*v-.5*rig.C*(p*p-a.p*a.p)-loss;
        check(30+rig.C*p>0 && loss>=0 && abs(errV)<1e-11 && abs(errW)<1e-10,"blank ledger");
        return new Point(a.t+dt,u,p,rig.G*p,(u-p)/rig.R,a.bath+y,
                a.source+v,a.drag+loss,a.work+u*v);
    }
    static void unchanged(double a,double b) {
        check(abs(a-b)<1e-10,"expected identical quantities");
    }
    static void equal(Rig a,Rig b) {
        unchanged(a.C,b.C); unchanged(a.R,b.R); unchanged(a.G,b.G);
    }
    static void refused(Runnable run) {
        try {run.run();} catch (IllegalArgumentException expected) {return;}
        throw new AssertionError("unexpected acceptance");
    }
    static void held(Path root) throws IOException {
        // This bidirectional pressure programme never enters the inversion.
        equal(CLEAN.first,BASE);
        equal(CLEAN.second,BASE.valve(4));
        equal(response(BASE).tapped(BASE.flow(AMP,SAMPLE),BASE.flow(AMP,SAMPLE)/BASE.G),BASE);
        refused(()->response(BASE).join(response(BASE)));
        refused(()->response(BASE).choose(BASE.S()));
        refused(()->Response.observed(AMP,SAMPLE,2,2));
        refused(()->new Rig(0,2,.1));
        Rig[] tests={BASE,ALIAS,CLEAN.first};
        Point rest=new Point(0,0,0,0,0,0,0,0,0);
        refused(()->step(BASE,rest,-20,100));
        Point[] now={rest,rest,rest};
        double dy=0,db=0,dp=0,dv=0,dw=0,neg=0;
        try(var out=file(root.resolve("blank.csv"))) {
            out.println("rig,time_s,input_kPa,P_kPa,out_uL_s,in_uL_s,bath_uL,source_uL,stored_change_uL,work_uJ,drag_uJ");
            for(int i=1;i<=120;i++) {
                double u=i<=24?3:i<=48?-.75:i<=80?1.25:0;
                for(int j=0;j<3;j++) {
                    Rig r=tests[j];
                    Point a=step(r,now[j],u,.25);
                    now[j]=a;
                    out.println(new String[]{"truth","alias","pairFit"}[j]+","+a.t+","+u+","+a.p+","+a.flow+
                            ","+a.feed+","+a.bath+","+a.source+","+r.C*a.p+","+a.work+","+a.drag);
                    dy=max(dy,abs(a.flow-now[0].flow));
                    db=max(db,abs(a.bath-now[0].bath));
                    dp=max(dp,abs(a.p-now[0].p));
                    dv=max(dv,abs(a.source-a.bath-r.C*a.p));
                    dw=max(dw,abs(a.work-a.drag-.5*r.C*a.p*a.p));
                    neg=min(neg,a.flow);
                }
            }
            verify(out);
        }
        check(dy<1e-12 && db<1e-11 && dp>1 && neg<0 && dv<1e-11 && dw<1e-10,
                "unseen reversal failed");
        System.out.printf(Locale.ROOT,"Blank alias set. Max |dy| %.6g uL/s, |dbath| %.6g uL, |dP| %.6g kPa. "
                          +"Closure %.6g uL and %.6g uJ.%n",dy,db,dp,dv,dw);
    }

    // Error propagation for the algebraic two-sample estimator. The same flow
    // channel and clock are used across valves, so their biases are shared.
    static final int TRIALS=4000;
    record Reading(Response obs,double y,double p) {}
    static Reading observe(Rig r,Random rng,double gain,double offset,double lag) {
        double y=r.flow(AMP,SAMPLE+lag)*gain+offset+.001*rng.nextGaussian();
        double z=r.flow(AMP,2*SAMPLE+lag)*gain+offset+.001*rng.nextGaussian();
        double p=r.flow(AMP,SAMPLE+lag)/r.G+.010*rng.nextGaussian();
        return new Reading(Response.observed(AMP,SAMPLE,y,z),y,p);
    }
    static void uncertainty(PrintWriter out,String design,Rig other,long seed) {
        Random rng=new Random(seed);
        int n=0;
        double[][] sample=new double[3][TRIALS];
        for(int i=0;i<TRIALS;i++) {
            double g=1+.005*rng.nextGaussian();
            double d=.0005*rng.nextGaussian();
            double l=.01*rng.nextGaussian();
            try {
                Reading a=observe(BASE,rng,g,d,l);
                Rig fit=other==null?a.obs.tapped(a.y,a.p):
                    a.obs.join(observe(other,rng,g,d,l).obs).first;
                sample[0][n]=fit.R/BASE.R; sample[1][n]=fit.C/BASE.C; sample[2][n]=fit.G/BASE.G;
                n++;
            } catch (IllegalArgumentException expected) {
                // Count invalid inversions. Never clip or resample.
            }
        }
        check(n>0,"all trials failed");
        double x=0,y=0;
        for(int i=0;i<n;i++){x+=sample[0][i];y+=sample[1][i];}
        x/=n; y/=n;
        double xy=0,xx=0,yy=0;
        for(int i=0;i<n;i++){
            double a=sample[0][i]-x,b=sample[1][i]-y;
            xy+=a*b; xx+=a*a; yy+=b*b;
        }
        double corr=xy/sqrt(xx*yy);
        check(Double.isFinite(corr),"degenerate estimates");
        out.print(design+","+TRIALS+","+(TRIALS-n)+","+corr);
        for(double[] s:sample) {
            Arrays.sort(s,0,n);
            for(double p:new double[]{.025,.5,.975})out.print(","+s[(int)ceil(n*p)-1]);
        }
        out.println();
    }
    // A new set of no-drift trials sets separate 95th percentile cutoffs.
    // Then test independent null and changed-compliance trials. The third
    // valve is excluded from fitting. Its conductance is also unknown.
    record Challenge(double[][] absoluteErrors,int accepted) {}
    static Challenge challenge(Rig second, long seed) {
        Random rng=new Random(seed);
        int n=0;
        double[][] values=new double[4][TRIALS];
        for(int i=0;i<TRIALS;i++) {
            double gain=1+.005*rng.nextGaussian();
            double offset=.0005*rng.nextGaussian();
            double lag=.01*rng.nextGaussian();
            try {
                Reading a=observe(BASE,rng,gain,offset,lag);
                Reading b=observe(second,rng,gain,offset,lag);
                Reading d=observe(BASE.valve(2),rng,gain,offset,lag);
                Reading e=observe(BASE.valve(10),rng,gain,offset,lag);
                Pair pair=a.obs.join(b.obs);
                Rig fit=pair.first;
                check(min(d.obs.S,e.obs.S)>fit.R,"impossible valve");
                values[0][n]=abs(a.p-a.y/fit.G);
                values[1][n]=abs(b.p-b.y/pair.second.G);
                values[2][n]=abs(d.obs.tau-fit.R*fit.C*(1-fit.R/d.obs.S));
                values[3][n]=abs(e.obs.tau-fit.R*fit.C*(1-fit.R/e.obs.S));
                n++;
            } catch(IllegalArgumentException expected) {
                // Count the entire trial as invalid if any inverse fails.
            }
        }
        check(n>0,"all challenges invalid");
        for(double[] row:values) Arrays.sort(row,0,n);
        return new Challenge(values,n);
    }
    static int exceed(Challenge test,int index,double cut) {
        int count=0;
        for(int j=0;j<test.accepted;j++) {
            if(test.absoluteErrors[index][j]>cut) count++;
        }
        return count;
    }
    static void testDrift(PrintWriter out) {
        Challenge nullTrain=challenge(BASE.valve(4),82100);
        Challenge nullTest=challenge(BASE.valve(4),82101);
        Challenge drift=challenge(CHANGED,82102);
        out.println("channel,unit,trials,train_valid,cut95,null_valid,null_over,drift_valid,drift_over");
        for(int i=0;i<4;i++) {
            String key=new String[]{"firstTap","secondTap","valve2x","valve10x"}[i];
            double cut=nullTrain.absoluteErrors[i][(int)ceil(.95*nullTrain.accepted)-1];
            out.println(key+","+(i<2?"kPa":"s")+","+TRIALS+","+nullTrain.accepted+","+cut+","+
                nullTest.accepted+","+exceed(nullTest,i,cut)+","+drift.accepted+","+exceed(drift,i,cut));
        }
    }
    static void run(Path root) throws IOException {
        held(root);
        try(var out=file(root.resolve("drift.csv"))) {
            testDrift(out);
            verify(out);
        }
        try(var out=file(root.resolve("uncertainty.csv"))){
            out.println("design,trials,rejected,corr_R_C,R_low,R_median,R_high,C_low,C_median,C_high,G_low,G_median,G_high");
            uncertainty(out,"tap",null,82041);
            uncertainty(out,"near",BASE.valve(.9),82041);
            uncertainty(out,"restricted",BASE.valve(.1),82041);
            uncertainty(out,"open",BASE.valve(4),82041);
            uncertainty(out,"changedCompliance",CHANGED,82041);
            verify(out);
        }
        try(var out=file(root.resolve("calibration.csv"))){
            out.println("design,R_kPas_uL,C_uL_kPa,G_uL_kPas,S_kPas_uL,tau_s,y2_uL_s,y4_uL_s,P2_kPa");
            for(Rig r:new Rig[]{BASE,ALIAS,BASE.valve(4),CHANGED,CLEAN.first,
                    response(BASE).join(response(CHANGED)).first}){
                String name=r==BASE?"reference":r==ALIAS?"alias":r==CHANGED?"changed":
                    r==CLEAN.first?"identified":r.G==.4?"second":"wrongSharedC";
                double y=r.flow(AMP,2);
                out.println(name+","+r.R+","+r.C+","+r.G+","+r.S()+","+r.tau()+","+y+","+r.flow(AMP,4)+","+y/r.G);
            }
            verify(out);
        }
    }
    public static void main(String[] args) throws IOException {
        run(Files.createDirectory(Path.of(args[0])));
    }
}
