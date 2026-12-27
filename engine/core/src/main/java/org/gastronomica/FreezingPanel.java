package org.gastronomica;

import java.util.Arrays;
import java.util.Objects;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.WATER;

/**
 * Research mesh, x by material depth, per-column footprints fixed. Not serialisable
 * as GMST. Owns private working copies of the fresh warm projections. Single writer.
 * A failed experiment should be discarded and replayed from the initial conditions.
 */
final class FreezingPanel {
    final PorousFood[] columns;
    final double span, dx;
    final FreezeCurve law;
    private final double[][] link, k, g;
    private final double[] wall;
    private final int n, m;

    FreezingPanel(PorousFood template, double spanM, double[][] initialC, FreezeCurve curve) {
        if (template.grid.kind()!=Geometry.Kind.SLAB || template.aerated()
                || template.deformation.areaExponent()!=0 || template.totals.seconds!=0)
            throw new IllegalArgumentException("Expected a fresh fixed-footprint slab");
        law=Objects.requireNonNull(curve);
        n=initialC.length;
        if (n<2 || n>512) throw new IllegalArgumentException("Need 2–512 columns");
        m=template.grid.cells();
        span=Checks.range("span m",spanM,n*.0001,2);
        dx=span/n;
        columns=new PorousFood[n];
        link=new double[n][m];
        k=new double[n][m];
        g=new double[n][m];
        wall=new double[m];
        for(int j=0;j<n;j++) {
            var p=columns[j]=template.copy();
            if(initialC[j].length!=m) throw new IllegalArgumentException("Depth grid mismatch");
            p.totals.initialJ=0;
            for(int i=0;i<m;i++){
                Batch b=p.cells[i];
                double t=Checks.range("initial temperature °C",initialC[j][i],-40,80);
                b.surfaceC=b.temperatureC=p.peaks[i]=t;
                b.iceKg=curve.ice(b,b.kg(WATER),t);
                p.totals.initialJ+=b.enthalpy();
            }
        }
    }

    // Coincident support faces even on inversion. Merge unequal layer faces;
    // excess height at a step and the outer vertical walls are insulated.
    private void couple(int j, boolean flipped) {
        var a=columns[j]; var b=columns[j+1];
        var u=a.grid; var v=b.grid;
        int i=flipped?m-1:0, r=i, dir=flipped?-1:1;
        double z=0;
        while(i>=0 && i<m && r>=0 && r<m){
            double y=flipped ? u.lengthM()-u.faceM(i) : u.faceM(i+1);
            double t=flipped ? v.lengthM()-v.faceM(r) : v.faceM(r+1);
            double end=min(y,t);
            double area=(end-z)*u.scale()/dx;
            double h=PorousSolver.conductance(area,dx/2,k[j][i],dx/2,k[j+1][r]);
            double power=h*(b.cells[r].temperatureC-a.cells[i].temperatureC);
            link[j][i]+=power; link[j+1][r]-=power;
            g[j][i]+=h; g[j+1][r]+=h;
            if(y<=end)i+=dir;
            if(t<=end)r+=dir;
            z=end;
        }
    }

    void advance(double seconds, double maxStep, Boundary down, Boundary up, boolean turned,
                 boolean outlets, double lipidRate, boolean lateral) {
        Checks.range("duration",seconds,0,1e5);
        Checks.range("max step",maxStep,.001,1);
        Checks.range("release",lipidRate,0,1);
        var solvers=new PorousSolver[n];
        for(int j=0;j<n;j++) {
            solvers[j]=new PorousSolver(columns[j],turned?up:down,turned?down:up,
                outlets&&!turned,outlets&&turned).freezing(law).draining(lipidRate,turned);
        }
        double left=seconds;
        while(left>0) {
            double dt=min(left,maxStep);
            for(int j=0;j<n;j++){
                Arrays.fill(link[j],0);
                Arrays.fill(g[j],0);
                var a=columns[j];
                for(int i=0;i<m;i++)k[j][i]=law.conductivity(a.cells[i],a.grid.volumeM3(i),a.transport);
            }
            if(lateral) for(int j=0;j+1<n;j++)couple(j,turned);
            for(int j=0;j<n;j++)for(int i=0;i<m;i++)if(g[j][i]>0)
                dt=min(dt,.4*columns[j].cells[i].heatCapacity()/g[j][i]);
            if(!(dt>0 && left-dt<left))throw new ArithmeticException("Time resolution");
            for(int j=0;j<n;j++){
                solvers[j].forces(link[j],wall).step(dt);
                columns[j].totals.seconds+=dt;
                for(Batch b:columns[j].cells)b.seconds+=dt;
            }
            left-=dt;
        }
    }
}
