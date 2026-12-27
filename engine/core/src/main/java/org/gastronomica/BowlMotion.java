package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Reduced contact model for a prescribed moving, circular, paraboloidal vessel.
 * Positions are vessel-local metres, velocities at step boundaries are inertial m/s.
 * Occupied intervals refer to the centres of rigid oblate contact proxies. No food IDs.
 * See wok/Motion.md for the domain, error checks and uncalibrated closures.
 */
final class BowlMotion {
    private static final double G=9.81, EPS=2e-6, RAMP=.30;
    private static final int PASSES=8, LIMIT=32;
    private double passOverlap;

    record Pose(double x, double y, double pitch) {
        Pose {
            Checks.range("translation x",x,-2,2);
            Checks.range("translation y",y,-2,2);
            Checks.range("pitch",pitch,-PI/2,PI/2);
        }
    }

    record Blade(double x, double z, double ux, double uz, double lift, double width, double length) {
        Blade {
            Checks.range("blade x",x,-2,2);
            Checks.range("blade z",z,-2,2);
            Checks.range("blade direction",ux*ux+uz*uz,.999999,1.000001);
            Checks.range("blade lift",lift,0,1);
            Checks.range("blade width",width,.001,1);
            Checks.range("blade length",length,.001,1);
        }
        double back(double bx,double bz) { return (x-bx)*ux+(z-bz)*uz; }
        boolean inside(double bx,double bz) {
            return back(bx,bz)>=0 && back(bx,bz)<=length && abs((bx-x)*uz-(bz-z)*ux)<=width/2;
        }
    }

    static final class Body {
        final double r,d,angle;
        double x,z,y,mass,travel,speed,gap;
        double vx,vy,vz;
        boolean contact,carried,airborne,flipped;
        int turns;
        private double oldX,oldY,oldZ;
        private boolean overBlade,atRim;
        private double slide;
        Body(double x,double z,double r,double d,double mass,double angle) {
            this.x=Checks.range("x",x,-1,1);
            this.z=Checks.range("z",z,-1,1);
            this.r=Checks.range("proxy radius",r,.001,.1);
            this.d=Checks.range("half thickness",d,.0005,r);
            this.mass=Checks.range("mass",mass,1e-8,1);
            this.angle=Checks.range("orientation",angle,-1e6,1e6);
        }
    }

    final double radius, k, friction;
    private final Body[] bodies;
    private final int[] left,right,component;
    private final boolean[] grounded;
    private Pose pose;
    private Blade prior;
    private double vesselVX,vesselVY,omega,bladeVX,bladeVZ,bladeLift;
    private double prevVX,prevVY,prevOmega,prevDt;
    private int count;
    int rimHits;
    double peakOverlap;

    BowlMotion(double radius,double height,Body[] bodies,Pose initial) {
        this(radius,height,bodies,initial,.25);
    }

    BowlMotion(double radius,double height,Body[] bodies,Pose initial,double mu) {
        this.radius=Checks.range("radius",radius,.01,1);
        k=Checks.range("height",height,0,radius)/square(radius);
        friction=Checks.range("friction",mu,0,1);
        this.bodies=bodies.clone();
        int n=bodies.length;
        if(n>1024 || initial==null) throw new IllegalArgumentException("invalid bowl");
        pose=initial;
        left=new int[n*(n-1)/2]; right=new int[left.length];
        component=new int[n]; grounded=new boolean[n];
        for(int i=0;i<n;i++){
            Body p=bodies[i];
            if(p.r>=radius || hypot(p.x,p.z)+p.r>radius) throw new IllegalArgumentException("outside vessel");
            for(int j=0;j<i;j++)
                if(hypot(p.x-bodies[j].x,p.z-bodies[j].z)<p.r+bodies[j].r-1e-12)
                    throw new IllegalArgumentException("overlapping initial footprints");
            p.y=floor(p);
            p.contact=true;
        }
    }

    // Ko & Hu (2020), equations 3.1, 3.2 at zeta=0, 4.1. Window the angle
    // amplitudes, then subtract the rest translation. Forces are not prescribed.
    static Pose toss(double seconds) {
        if(!Double.isFinite(seconds)) throw new IllegalArgumentException("time");
        if(seconds<=0 || seconds>=1) return new Pose(0,0,0);
        double u=min(1,3*min(seconds,1-seconds));
        double amp=.2*u*u*u*(10+u*(-15+6*u));
        double a=.3+amp*cos(6*PI*seconds), b=amp*cos(6*PI*seconds+1);
        return new Pose(.2*(sin(.3)-sin(a)+sin(b)),.2*(cos(a)-cos(.3)+1-cos(b)),b);
    }

    private static double square(double x) { return x*x; }

    // Offset to put the lower face on the local tangent plane.
    private double floor(Body p) {
        double s=p.x*p.x+p.z*p.z;
        return k*s+p.d*sqrt(1+4*k*k*s);
    }

    private int root(int i) {
        while(component[i]!=i) { component[i]=component[component[i]]; i=component[i]; }
        return i;
    }

    private void neighbours() {
        count=0;
        for(int i=0;i<bodies.length;i++){
            component[i]=i;
            grounded[i]=false;
            Body a=bodies[i];
            for(int j=i+1;j<bodies.length;j++) {
                Body b=bodies[j];
                if(square(a.x-b.x)+square(a.z-b.z)+square(a.y-b.y)>square(1.3*(a.r+b.r))) continue;
                left[count]=i;
                right[count++]=j;
            }
        }
    }

    // Momentum-conserving pair response, or contact with a prescribed moving
    // surface if b is null. Normal restitution zero, Coulomb-limited tangential impulse.
    private void impulse(Body a,Body b,double nx,double ny,double nz,double vx,double vy,double vz) {
        double x=a.vx-vx, y=a.vy-vy, z=a.vz-vz;
        double inward=-(x*nx+y*ny+z*nz);
        if(inward<=0) return;
        x+=inward*nx; y+=inward*ny; z+=inward*nz;
        double f=min(1,friction*inward/sqrt(x*x+y*y+z*z+1e-36));
        x=inward*nx-f*x; y=inward*ny-f*y; z=inward*nz-f*z;
        double w=b==null ? 1 : b.mass/(a.mass+b.mass);
        a.vx+=w*x; a.vy+=w*y; a.vz+=w*z;
        if(b!=null) { b.vx-=(1-w)*x; b.vy-=(1-w)*y; b.vz-=(1-w)*z; }
    }

    // Pair ellipsoid approximates the excluded volume in a common tangent frame.
    // Use a first-order correction in the physical gradient direction. Never
    // turn this positional correction directly into an outgoing velocity.
    private void pair(int e,boolean audit) {
        int i=left[e], j=right[e];
        Body a=bodies[i], b=bodies[j];
        double x=a.x-b.x, y=a.y-b.y, z=a.z-b.z, rr=square(a.r+b.r);
        double len=x*x+y*y+z*z;
        if(len>rr*1.001) return;
        double sx=k*(a.x+b.x), sz=k*(a.z+b.z);
        double normal=y-sx*x-sz*z;
        double delta=normal*(rr/square(a.d+b.d)-1)/(1+sx*sx+sz*sz);
        double error=rr-len-normal*delta;
        if(error < -rr*1e-3) return;
        double nx=x-sx*delta, ny=y+delta, nz=z-sz*delta;
        double grad=sqrt(nx*nx+ny*ny+nz*nz);
        if(grad<1e-12) throw new IllegalStateException("coincident centres");
        if(audit) {
            component[root(i)]=root(j);
            peakOverlap=max(peakOverlap,1-sqrt(max(0,1-error/rr)));
            return;
        }
        passOverlap=max(passOverlap,error/rr);
        nx/=grad; ny/=grad; nz/=grad;
        double push=.5*max(0,error)/grad;
        double wa=b.mass/(a.mass+b.mass), wb=1-wa;
        double dx=x-(a.oldX-b.oldX),dy=y-(a.oldY-b.oldY),dz=z-(a.oldZ-b.oldZ);
        double dot=nx*dx+ny*dy+nz*dz;
        dx-=nx*dot; dy-=ny*dot; dz-=nz*dot;
        double f=min(1,friction*push/sqrt(dx*dx+dy*dy+dz*dz+1e-36));
        dx=push*nx-f*dx; dy=push*ny-f*dy; dz=push*nz-f*dz;
        a.x+=wa*dx; a.y+=wa*dy; a.z+=wa*dz;
        b.x-=wb*dx; b.y-=wb*dy; b.z-=wb*dz;
        impulse(a,b,nx,ny,nz,b.vx,b.vy,b.vz);
    }

    private void rim(Body p) {
        double limit=radius-p.r;
        double s=p.x*p.x+p.z*p.z;
        if(s<limit*limit) return;
        double nx=-p.x/sqrt(s), nz=-p.z/sqrt(s);
        if(!p.atRim) rimHits++;
        p.atRim=true;
        p.x=-limit*nx; p.z=-limit*nz;
        impulse(p,null,nx,0,nz,vesselVX-omega*p.y,vesselVY+omega*p.x,0);
    }

    private void wall(Body p,Blade blade,double dt) {
        rim(p);
        boolean ramp=p.overBlade && blade.inside(p.x,p.z);
        double rise=ramp ? blade.lift+RAMP*blade.back(p.x,p.z) : 0;
        double penetration=floor(p)+rise-p.y;
        if(penetration < -EPS) return;
        double sx=2*k*p.x, sz=2*k*p.z;
        double offset=1+2*k*p.d/sqrt(1+sx*sx+sz*sz);
        double nx=-sx*offset+(ramp?RAMP*blade.ux:0), nz=-sz*offset+(ramp?RAMP*blade.uz:0);
        double inv=1/sqrt(1+nx*nx+nz*nz);
        nx*=inv; nz*=inv;
        double ux=ramp?bladeVX:0, uz=ramp?bladeVZ:0, uy=ramp?bladeLift+offset*(sx*ux+sz*uz):0;
        impulse(p,null,nx,inv,nz,ux+vesselVX-omega*p.y,uy+vesselVY+omega*p.x,uz);

        // Split correction of the drift. Include tangential arrest to keep a
        // resting proxy from creeping down a slope below its friction threshold.
        if(penetration<=0) return;
        double dx=p.x-p.oldX-dt*ux, dy=p.y-p.oldY-dt*uy, dz=p.z-p.oldZ-dt*uz;
        double dot=nx*dx+inv*dy+nz*dz;
        dx-=nx*dot; dy-=inv*dot; dz-=nz*dot;
        double push=penetration*inv;
        double f=min(1,friction*push/sqrt(dx*dx+dy*dy+dz*dz+1e-36));
        p.x+=push*nx-f*dx;
        p.y+=push*inv-f*dy;
        p.z+=push*nz-f*dz;
    }

    private void finish(Body p,Blade blade,double dt) {
        rim(p);
        p.atRim=p.x*p.x+p.z*p.z>=square(radius-p.r)-1e-14;
        double floor=floor(p);
        boolean ramp=p.overBlade && blade.inside(p.x,p.z);
        double rise=ramp?blade.lift+RAMP*blade.back(p.x,p.z):0;
        p.y=max(p.y,floor+rise);
        p.gap=p.y-floor;
        if(p.overBlade && prior!=null && p.carried)
            p.slide+=min(blade.length,blade.back(p.x,p.z))-prior.back(p.oldX,p.oldZ);
        p.carried=ramp && p.gap<=rise+EPS;
        p.contact=!p.carried && p.gap<=EPS;
        if(p.overBlade && blade.back(p.x,p.z)>blade.length && p.slide>=PI*p.r) {
            p.flipped=!p.flipped;
            p.turns++;
        }
        p.overBlade=ramp;
        double s=sqrt(square(p.x-p.oldX)+square(p.y-p.oldY)+square(p.z-p.oldZ));
        p.travel+=s;
        p.speed=s/dt;
        if(!Double.isFinite(p.speed+p.vx+p.vy+p.vz)) throw new IllegalStateException("motion diverged");
    }

    void step(double dt,Pose next,Blade blade) {
        Checks.range("dt",dt,1e-7,.005);
        double c=cos(next.pitch), s=sin(next.pitch);
        double ox=cos(pose.pitch), oy=sin(pose.pitch);
        double tx=next.x-pose.x, ty=next.y-pose.y;
        // Contact impulses act at the interval end. A midpoint velocity there
        // would cause spurious loss of support under downward acceleration.
        double scale=prevDt==0?0:dt/(dt+prevDt);
        double dx=tx/dt, dy=ty/dt, spin=(next.pitch-pose.pitch)/dt;
        double wx=dx+scale*(dx-prevVX), wy=dy+scale*(dy-prevVY);
        if(hypot(tx,ty)+abs(next.pitch-pose.pitch)*radius>.08*radius)
            throw new IllegalArgumentException("subdivide vessel motion");
        vesselVX=c*wx+s*wy;
        vesselVY=-s*wx+c*wy;
        omega=spin+scale*(spin-prevOmega);
        prevDt=dt; prevVX=dx; prevVY=dy; prevOmega=spin;
        bladeVX=bladeVZ=bladeLift=0;
        if(blade!=null && prior!=null) {
            if(abs(prior.ux-blade.ux)+abs(prior.uz-blade.uz)>1e-6 ||
                    hypot(blade.x-prior.x,blade.z-prior.z)+abs(blade.lift-prior.lift)>.2*min(blade.length,blade.width))
                throw new IllegalArgumentException("subdivide blade motion, retract before turning");
            bladeVX=(blade.x-prior.x)/dt;
            bladeVZ=(blade.z-prior.z)/dt;
            bladeLift=(blade.lift-prior.lift)/dt;
        }
        for(Body p:bodies) {
            if(!(p.mass>0 && Double.isFinite(p.mass))) throw new IllegalArgumentException("mass");
            p.oldX=p.x; p.oldZ=p.z; p.oldY=p.y;
            // Predict exact free flight in the inertial frame, then express
            // positions and absolute velocities in the new vessel axes.
            double x=ox*p.x-oy*p.y-tx+dt*p.vx;
            double y=oy*p.x+ox*p.y-ty+dt*(p.vy-.5*G*dt);
            p.x=c*x+s*y;
            p.y=-s*x+c*y;
            p.z+=dt*p.vz;
            double vx=p.vx, vy=p.vy-G*dt;
            p.vx=c*vx+s*vy;
            p.vy=-s*vx+c*vy;
            if(blade==null) p.overBlade=false;
            else if(!p.overBlade && blade.inside(p.x,p.z)) {
                double back=blade.back(p.x,p.z);
                boolean swept=prior!=null && prior.back(p.oldX,p.oldZ)<=0 && blade.lift==0;
                if(swept || p.y-floor(p)>=blade.lift+RAMP*back-EPS) {
                    p.overBlade=true;
                    p.slide=0;
                }
            }
        }
        neighbours();
        for(int pass=0;pass<LIMIT;pass++) {
            passOverlap=0;
            for(int j=0;j<count;j++) pair(pass%2==0?j:count-j-1,false);
            for(Body p:bodies) wall(p,blade,dt);
            if(pass+1>=PASSES && passOverlap<.01) break;
        }
        for(Body p:bodies) {
            finish(p,blade,dt);
            double vx=p.vx, vy=p.vy;
            p.vx=c*vx-s*vy;
            p.vy=s*vx+c*vy;
        }
        // A proxy riding another supported one is insulated from direct plate
        // heat but is not a projectile. Two colliding free bodies remain aloft.
        for(int j=0;j<count;j++) pair(j,true);
        for(int i=0;i<bodies.length;i++) {
            Body p=bodies[i];
            if(p.contact || p.carried) grounded[root(i)]=true;
        }
        for(int i=0;i<bodies.length;i++) bodies[i].airborne=!grounded[root(i)];
        pose=next;
        prior=blade;
    }
}
