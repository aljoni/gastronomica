package org.gastronomica.studio;

import org.gastronomica.FlowLayer.Cell;
import org.gastronomica.FlowLayer.Reading;
import org.gastronomica.studio.MaterialSurface.Point;
import org.gastronomica.studio.MaterialSurface.Sink;
import java.util.ArrayList;
import static java.lang.Math.*;
import static org.gastronomica.studio.SheetDisplay.*;

/** Projected free surface in mm. A pure read of one depth-averaged Core field.
 * Shared edge samples never cross a dry cell or a diagonal-only contact.
 * The flat mesh displays the original finite volumes without interpolation.
 */
final class FlowSurface {
    private FlowSurface(){}
    private static final int[] U={1,0,-1,0}, V={0,-1,0,1};

    // Approximate optical extinction against dark cookware. More dispersed fat
    // increases the assumed scattering path. This is neither a droplet model nor
    // an inference from the label. The kitchen renderer supplies wet reflections.
    static int color(Cell p){
        double mm=1000*p.depth(),e=sat(p.emulsion()),q=sat(p.setting());
        double pigment=sat(min(p.fat()/.095,p.protein()/.10))*(1-e);
        double set=1-pow(1-q,1.75);
        int raw=blend(0xd3bea0,0xf69a0e,pigment);
        int solid=blend(0xfff8ea,0xffdf7a,pigment);
        int base=blend(raw,solid,set);
        double cloud=e*(.65+1.5*sat(p.fat()/.48));
        int mixed=blend(base,0xfff5da,-expm1(-2.1*cloud));
        double extinction=.025+.48*sat(1-p.moisture())+.50*pigment+2.35*set+2.1*cloud;
        return blend(0x454745,mixed,-expm1(-mm*extinction));
    }
    static int style(Cell p){
        return 16+glaze(p.moisture(),p.setting()*(1-p.emulsion()),0);
    }
    record Report(int wet,int regions,double area,double volume,double reference,
                  double maxRegionError,double maxColumnError,double maxAdjustment) {}

    private static final class Node {
        final double x,z;
        double depth,red,green,blue,gloss,weight,nx,ny,nz;
        Point vertex;
        Node(double x,double z){this.x=x;this.z=z;}
        Node add(double d,int tint,int style){
            depth+=d;weight++;
            red+=tint>>16&255; green+=tint>>8&255; blue+=tint&255; gloss+=style;
            return this;
        }
        double h(){return depth/weight;}
        void accumulate(double x,double y,double z){nx+=x;ny+=y;nz+=z;}
        Point top(double scale){
            if(vertex==null){
                double mag=hypot(ny,hypot(nx,nz));
                int rgb=(int)round(red/weight)<<16|(int)round(green/weight)<<8|(int)round(blue/weight);
                vertex=new Point(x,h()*scale,z,nx/mag,ny/mag,nz/mag,rgb,(int)round(gloss/weight));
            }
            return vertex;
        }
    }
    private static final class Region {
        double target,centre,shared,scale,actual;
    }
    private static final class Patch {
        final Node centre;
        final Node[] ring;
        final boolean[] free;
        final Region group;
        final double target;
        int count;

        Patch(Node c,Region g,double area,int chords){
            centre=c;group=g;ring=new Node[4*(chords+2)];free=new boolean[ring.length];
            target=area*c.h();
            group.target+=target;
        }
        // 'free' describes the outgoing half-edge. All shared points have identical heights.
        void append(Node a,boolean outside){free[count]=outside;ring[count++]=a;}
        double twice(Node a,Node b){
            return (a.z-centre.z)*(b.x-centre.x)-(b.z-centre.z)*(a.x-centre.x);
        }
        double measure(){
            double area=0;
            for(int i=0;i<count;i++){
                Node a=ring[i],b=ring[(i+1)%count];
                double d=twice(a,b);
                area+=.5*d;
                group.centre+=d*centre.h()/6;
                group.shared+=d*(a.h()+b.h())/6;
            }
            return area;
        }
        void normals(){
            for(int i=0;i<count;i++){
                Node a=ring[i],b=ring[(i+1)%count];
                double h=centre.h(),ay=a.h()*group.scale-h,by=b.h()*group.scale-h;
                double nx=ay*(b.z-centre.z)-by*(a.z-centre.z),ny=twice(a,b),
                       nz=(a.x-centre.x)*by-(b.x-centre.x)*ay;
                centre.accumulate(nx,ny,nz);a.accumulate(nx,ny,nz);b.accumulate(nx,ny,nz);
                if(free[i]){
                    // A small optical bevel by blending normals only. No added height.
                    double s=.22*(a.h()+b.h())*group.scale;
                    double x=(a.z-b.z)*s,z=(b.x-a.x)*s;
                    a.accumulate(x,0,z);b.accumulate(x,0,z);
                }
            }
        }
        double emit(Sink sink){
            Point c=centre.top(1);
            double amount=0;
            for(int i=0;i<count;i++){
                Node a=ring[i],b=ring[(i+1)%count];
                Point p=a.top(group.scale),q=b.top(group.scale);
                amount+=twice(a,b)*(c.y()+p.y()+q.y())/6;
                sink.face(c,p,q);
                if(free[i])side(p,q,sink);
            }
            group.actual+=amount;
            return amount;
        }
    }

    private static boolean wet(Reading r,int x,int z){
        int n=r.n();
        return x>=0&&x<n&&z>=0&&z<n&&r.cells().get(x+z*n).depth()>0;
    }
    private static Region[] regions(Reading r){
        int n=r.n();
        var groups=new Region[n*n];
        int[] queue=new int[n*n];
        for(int i=0;i<n*n;i++){
            if(groups[i]!=null||r.cells().get(i).depth()<=0)continue;
            Region g=groups[i]=new Region();
            int size=1;
            queue[0]=i;
            for(int j=0;j<size;j++){
                int x=queue[j]%n,z=queue[j]/n;
                for(int d=0;d<4;d++){
                    int a=x+U[d],b=z+V[d],k=a+b*n;
                    if(wet(r,a,b)&&groups[k]==null){groups[k]=g;queue[size++]=k;}
                }
            }
        }
        return groups;
    }
    private static Node sample(Node[] grid,int side,int x,int z,double half){
        int j=x+side*z;
        if(grid[j]==null)grid[j]=new Node((x-side/2)*half,(z-side/2)*half);
        return grid[j];
    }
    static Report reconstruct(Reading r,int chords,Sink sink){
        if(chords<1||chords>8)throw new IllegalArgumentException("1 to 8 chords per corner");
        int n=r.n(),side=2*n+1;
        double dx=r.dx()*1000,half=dx*.5;
        var nodes=new Node[side*side];
        var groups=regions(r);
        var patches=new ArrayList<Patch>();
        for(int i=0;i<n*n;i++){
            if(groups[i]==null)continue;
            var c=r.cells().get(i);
            int x=i%n,z=i/n,u=x*2+1,v=z*2+1;
            double h=c.depth()*1000;
            int rgb=color(c),finish=style(c);
            Node centre=sample(nodes,side,u,v,half).add(h,rgb,finish);
            var patch=new Patch(centre,groups[i],dx*dx,chords);
            patches.add(patch);
            for(int d=0;d<4;d++){
                int e=(d+1)%4;
                boolean first=!wet(r,x+U[d],z+V[d]),second=!wet(r,x+U[e],z+V[e]);
                boolean previous=!wet(r,x-U[e],z-V[e]);
                // Display distances as fractions of one free edge. With two convex
                // endpoints leave a third of the edge straight. With one endpoint
                // use nearly the entire edge but keep the fan strictly positive.
                final double far=.98,near=.33,control=.70;
                if(first&&previous!=second){
                    double shift=(previous?1:-1)*far;
                    var m=new Node(centre.x+half*(U[d]+shift*U[e]),centre.z+half*(V[d]+shift*V[e]));
                    patch.append(m.add(h,rgb,finish),true);
                }else patch.append(sample(nodes,side,u+U[d],v+V[d],half).add(h,rgb,finish),first);
                if(!first||!second){
                    patch.append(sample(nodes,side,u+U[d]+U[e],v+V[d]+V[e],half).add(h,rgb,finish),second);
                }else{
                    // Inscribe a quadratic arc in the free corner. The control
                    // point lies 35% of the way from the corner to each endpoint
                    // in its respective coordinate. All vertices are in this cell.
                    // A diagonally adjacent donor keeps its own contour.
                    double reachU=!wet(r,x-U[d],z-V[d])?near:far,reachV=previous?near:far;
                    for(int j=0;j<=chords;j++){
                        double t=(double)j/chords, s=1-t;
                        double a=1-2*reachU*t*(t+control*s),b=1-2*reachV*s*(s+control*t);
                        var q=new Node(centre.x+half*(a*U[d]+b*U[e]),centre.z+half*(a*V[d]+b*V[e]));
                        patch.append(q.add(h,rgb,finish),true);
                    }
                }
            }
        }
        double area=0,volume=0,target=0,worst=0,column=0,adjust=0;
        int count=0;
        for(var patch:patches)area+=patch.measure();
        for(var patch:patches){
            Region g=patch.group;
            if(g.scale==0){
                g.scale=(g.target-g.centre)/g.shared;
                if(!(g.scale>0&&Double.isFinite(g.scale)))throw new IllegalStateException("Invalid surface volume");
                adjust=max(adjust,abs(g.scale-1));count++;target+=g.target;
            }
            patch.normals();
        }
        for(var patch:patches){
            double v=patch.emit(sink);
            volume+=v;
            column=max(column,abs(v-patch.target));
        }
        for(var patch:patches){
            Region g=patch.group;
            worst=max(worst,abs(g.actual/g.target-1));
        }
        return new Report(patches.size(),count,area,volume,target,worst,column,adjust);
    }
    private static Point wall(Point p,double y,double nx,double nz){
        return new Point(p.x(),y,p.z(),nx,0,nz,p.tint(),p.glaze());
    }
    private static void side(Point p,Point q,Sink sink){
        double d=hypot(p.z()-q.z(),q.x()-p.x()),nx=(p.z()-q.z())/d,nz=(q.x()-p.x())/d;
        Point a=wall(p,0,nx,nz),b=wall(p,p.y(),nx,nz),c=wall(q,q.y(),nx,nz),e=wall(q,0,nx,nz);
        sink.face(a,c,b);sink.face(a,e,c);
    }

    static void grid(Reading r,Sink sink){
        double half=r.dx()*500;
        for(Cell p:r.cells())if(p.depth()>0){
            int tone=color(p),line=blend(tone,0x203039,.78);
            var outer=new Point[4];var inner=new Point[4];
            double x=p.x()*1000,y=p.depth()*1000,z=p.z()*1000;
            for(int i=0;i<4;i++){
                double u=half*(U[i]+U[(i+1)%4]),v=half*(V[i]+V[(i+1)%4]);
                outer[i]=new Point(x+u,y,z+v,0,1,0,line,LabMesh.FLAT);
                inner[i]=new Point(x+.94*u,y,z+.94*v,0,1,0,tone,LabMesh.FLAT);
            }
            sink.face(inner[0],inner[1],inner[2]);sink.face(inner[0],inner[2],inner[3]);
            for(int i=0;i<4;i++){
                int k=(i+1)%4;
                sink.face(inner[i],outer[i],outer[k]);sink.face(inner[i],outer[k],inner[k]);
                side(outer[i],outer[k],sink);
            }
        }
    }
    static void draw(LabMesh mesh,Reading r,boolean numerical){
        if(numerical)grid(r,mesh::surface);
        else reconstruct(r,4,mesh::surface);
    }
}
