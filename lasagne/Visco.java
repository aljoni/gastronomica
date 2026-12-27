import org.gastronomica.forming.ShearSpectrum;
import org.gastronomica.forming.ShearSpectrum.Mode;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import static java.lang.StrictMath.*;
import static java.lang.Double.parseDouble;

/** A research client. The Core library owns all constitutive state and responses. */
public final class Visco {
    static final double AMPLITUDE = .0002;
    static void require(boolean test, String message) {
        if (!test) throw new ArithmeticException(message);
    }
    static ShearSpectrum read(Path file) throws IOException {
        var rows = Files.readAllLines(file);
        if (!rows.get(0).equals("tauS,modulusPa")) throw new IOException("Missing Pa or second units");
        List<Mode> modes = new ArrayList<>();
        for (String line : rows.subList(1,rows.size())) {
            var f = line.split(",");
            modes.add(new Mode(parseDouble(f[0]),parseDouble(f[1])));
        }
        return new ShearSpectrum(modes);
    }
    record Fourier(double storage, double loss, double work, double residual, double closure) {}
    // Purely prescribed shear. Find the periodic orbit of a polygonal sine wave,
    // then project time samples. No storage or loss modulus enters this calculation.
    static Fourier periodic(ShearSpectrum s, double omega, int steps) {
        double period=2*PI/omega, dt=period/steps;
        double[] input=new double[steps+1];
        for(int j=1;j<steps;j++) input[j]=AMPLITUDE*sin(2*PI*j/steps);
        var h=s.relaxed();
        for(int j=0;j<steps;j++) h=h.ramp(input[j+1]-input[j],dt).end();
        double[] init=h.elasticShear();
        for(int i=0;i<init.length;i++) {
            double tau=s.modes().get(i).seconds();
            init[i]=Double.isInfinite(tau)?0:init[i]/-expm1(-period/tau);
        }
        h=s.restore(init);
        double energy=h.storedJm3(), work=0, diss=0, real=0, imag=0, closure=0;
        for(int j=0;j<steps;j++) {
            double theta=2*PI*j/steps;
            real+=h.stressPa()*sin(theta);
            imag+=h.stressPa()*cos(theta);
            var segment=h.ramp(input[j+1]-input[j],dt);
            work+=segment.workJm3();
            diss+=segment.dissipatedJm3();
            h=segment.end();
        }
        double[] end=h.elasticShear();
        for(int i=0;i<init.length;i++) closure=max(closure,abs(end[i]-init[i]));
        return new Fourier(real*2/steps/AMPLITUDE,imag*2/steps/AMPLITUDE,work,
                           work-diss-(h.storedJm3()-energy),closure);
    }
    static void sweep(BufferedWriter out, String key, ShearSpectrum s) throws IOException {
        for(int j=-40;j<=40;j++) {
            double omega=pow(10,j/40.);
            var exact=s.response(omega);
            double exactWork=PI*exact.lossPa()*AMPLITUDE*AMPLITUDE;
            double prev=Double.POSITIVE_INFINITY;
            for(int n : new int[]{128,512,2048}) {
                var test=periodic(s,omega,n);
                double err=max(abs(test.storage/exact.storagePa()-1),abs(test.loss/exact.lossPa()-1));
                require(test.work>0 && test.closure<1e-14 && abs(test.residual)<1e-13,"Periodic work or closure");
                require(err < prev,"Projection did not converge");
                if(n==2048) require(err < .0001 && abs(test.work/exactWork-1)<.0001,"Frequency mismatch");
                prev=err;
                row(out,key,omega,n,exact.storagePa(),exact.lossPa(),test.storage,test.loss,err,
                    exactWork,test.work,test.residual,test.closure);
            }
        }
    }
    static void row(BufferedWriter out,Object... fields) throws IOException {
        for(int i=0;i<fields.length;i++) {
            if(i>0) out.write(',');
            out.write(fields[i].toString());
        }
        out.write('\n');
    }
    static BufferedWriter open(Path folder,String name,String header) throws IOException {
        var writer=Files.newBufferedWriter(folder.resolve(name+".csv"),StandardOpenOption.CREATE_NEW);
        writer.write(header+"\n");
        return writer;
    }
    // Reuse only the TIMING and relative shape of the recorded strain input.
    // Stress amplitude in rolling is unknown. No temperature or shape feedback.
    static void chronology(Path csv,BufferedWriter out, String name, ShearSpectrum s) throws IOException {
        var lines=Files.readAllLines(csv);
        var keys=Arrays.asList(lines.get(0).split(","));
        int ti=keys.indexOf("t"), gap=keys.indexOf("thicknessMm"), si=keys.indexOf("strain"), qi=keys.indexOf("stress");
        double peak=parseDouble(lines.get(lines.size()-1).split(",")[si]);
        require(peak>0,"Need positive total compression");
        var state=s.relaxed();
        double first=-1, t0=0, prev=0, work=0, loss=0;
        for(String line:lines.subList(1,lines.size())) {
            var f=line.split(",");
            if(parseDouble(f[gap])==0) continue;
            double t=parseDouble(f[ti]), compression=parseDouble(f[si]), shear=AMPLITUDE*compression/peak;
            if(first<0) {
                first=t;
                require(compression==0,"Missing baseline");
            } else {
                var step=state.ramp(shear-prev,t-t0);
                state=step.end();
                loss+=step.dissipatedJm3();
                work+=step.workJm3();
            }
            double scaledMemory=state.stressPa() / s.instantaneousPa() / AMPLITUDE;
            double residual=work-loss-state.storedJm3();
            require(abs(residual)<1e-13,"Energy identity");
            double baseline=parseDouble(f[qi])/peak;
            if(name.equals("original")) require(abs(scaledMemory-baseline)<1e-13,"Baseline replay mismatch");
            row(out,name,t-first,t,compression,shear,state.stressPa(),scaledMemory,baseline,
                work,loss,state.storedJm3(),residual);
            t0=t;
            prev=shear;
        }
        require(first>=0,"No forming schedule");
    }
    public static void main(String[] args) throws IOException {
        if (args.length!=3) throw new IllegalArgumentException("SPECTRUM_DIR REFERENCE_PASTA_CSV NEW_DIRECTORY");
        Path dir=Path.of(args[0]), source=Path.of(args[1]), output=Files.createDirectory(Path.of(args[2]));
        try(var decay=open(output,"relaxation","model,seconds,relaxationPa,recoveredPa");
            var f=open(output,"harmonic","model,omegaRadS,steps,storagePa,lossPa,fourierStoragePa,fourierLossPa,maxRelativeError,exactWorkJm3,workJm3,energyResidualJm3,maxCycleClosure");
            var t=open(output,"schedule","model,elapsedS,sourceS,sourceLogStrain,shear,stressPa,stressOverG0Amplitude,originalRatioOverTotalStrain,workJm3,dissipationJm3,storedJm3,residualJm3")) {
            for(String key:List.of("original","five","nine")) {
                var s=read(dir.resolve(switch(key) {
                    case "original" -> "single.csv";
                    case "five" -> "spectrum.csv";
                    default -> "spectrum9.csv";
                }));
                double[] initial = new double[s.modes().size()];
                Arrays.fill(initial, AMPLITUDE);
                for (double elapsed : new double[]{.001,.01,.1,1,8,10,30,100,300}) {
                    double modulus=s.relaxationPa(elapsed);
                    double value=s.restore(initial).ramp(0,elapsed).end().stressPa()/AMPLITUDE;
                    require(abs(modulus-value)<=1e-9, "Step response mismatch");
                    row(decay,key,elapsed,modulus,value);
                }
                sweep(f,key,s);
                chronology(source,t,key,s);
            }
        }
    }
}
