import java.util.Arrays;
import java.util.function.UnaryOperator;
import static java.lang.Math.*;

/**
 * Java counterpart of Geometry.swift. Reference meshes carry material coordinates
 * and dimensions, never a second timeline. Lengths are mm except the normalised
 * strip, whose section, slopes and positions come from the active snapshot.
 */
final class Mesh {
    static final int STRIDE = 12; // p + material, n + padding, uv + piece/detail
    float[] vertices = new float[4096];
    int[] indices = new int[2048];
    int count, elements;

    static final class Seed {
        private int state;
        Seed(long seed) { state = (int) seed; }
        float unit() {
            state = state * 1664525 + 1013904223;
            return (state >>> 8) / 16777216f;
        }
    }

    private static double smooth(double low, double high, double x) {
        double t = clamp((x-low)/(high-low), 0, 1);
        return t*t*(3-2*t);
    }

    record V(double x, double y, double z) {
        V add(V b) { return new V(x+b.x, y+b.y, z+b.z); }
        V sub(V b) { return new V(x-b.x, y-b.y, z-b.z); }
        V scale(double s) { return new V(x*s, y*s, z*s); }
        V cross(V b) { return new V(y*b.z-z*b.y, z*b.x-x*b.z, x*b.y-y*b.x); }
        double dot(V b) { return x*b.x + y*b.y + z*b.z; }
        V normal() {
            double q = dot(this);
            return q < 1e-20 ? new V(0,1,0) : scale(1/sqrt(q));
        }
        V turn(double a) { return new V(cos(a)*x + sin(a)*z, y, -sin(a)*x + cos(a)*z); }
        void put(float[] v, int k) {
            v[k] = (float)x; v[k+1] = (float)y; v[k+2] = (float)z;
        }
    }

    private record Point(V p, double u, double v, double z, double piece) {
        Point(V p, double u, double v, double z) { this(p,u,v,z,0); }
    }

    @FunctionalInterface private interface Sheet { Point point(double a, double b); }

    private V point(int i) {
        int k = i*STRIDE;
        return new V(vertices[k], vertices[k+1], vertices[k+2]);
    }

    /** Generate shared vertices, central-difference normals and indexed triangles. */
    private void grid(int nx, int ny, int material, Sheet sheet) {
        int start = count, stride = nx+1;
        int vSize = (count + stride*(ny+1))*STRIDE;
        int iSize = elements + nx*ny*6;
        if (vSize > vertices.length) vertices = Arrays.copyOf(vertices, max(vertices.length*2,vSize));
        if (iSize > indices.length) indices = Arrays.copyOf(indices, max(indices.length*2,iSize));
        for (int j=0; j<=ny; j++) {
            for (int i=0; i<=nx; i++) {
                Point q = sheet.point((double)i/nx, (double)j/ny);
                int k = STRIDE * count++;
                q.p.put(vertices,k);
                vertices[k+3] = material;
                vertices[k+8] = (float) q.u;
                vertices[k+9] = (float) q.v;
                vertices[k+10] = (float) q.z;
                vertices[k+11] = (float) q.piece;
            }
        }
        for (int j=0; j<=ny; j++) {
            for (int i=0; i<=nx; i++) {
                int a = start + j*stride + i;
                V dx = point(a + (i==nx ? 0:1)).sub(point(a - (i==0 ? 0:1)));
                V dy = point(a + (j==ny ? 0:stride)).sub(point(a - (j==0 ? 0:stride)));
                dx.cross(dy).normal().put(vertices, a*STRIDE+4);
                if (i<nx && j<ny) {
                    int b = a+stride;
                    indices[elements++] = a; indices[elements++] = b; indices[elements++] = a+1;
                    indices[elements++] = b; indices[elements++] = b+1; indices[elements++] = a+1;
                }
            }
        }
    }

    private void lathe(int material, int sides, UnaryOperator<V> transform, double... profile) {
        int n = profile.length/2-1;
        grid(sides,n,material,(u,v)-> {
            double a=u*2*PI;
            int i=2*(int)round(v*n);
            return new Point(transform.apply(new V(profile[i]*cos(a),profile[i+1],profile[i]*sin(a))),u,v,0);
        });
    }

    private static double coord(double s, double size, double radius) {
        if (radius==0) return (s-.5)*size;
        return (s<.5?-1:1)*(.5*size-radius*min(s,1-s)/.4);
    }

    private void box(double x, double y, double z, double sx, double sy, double sz, double r, int mat) {
        box(new V(x,y,z), sx,sy,sz, r,mat,0);
    }

    private void box(V center, double sx, double sy, double sz, double radius, int mat, double angle) {
        double r = min(radius,min(sx,min(sy,sz))*.49);
        double[] sizes = {sx,sy,sz};
        int div = r>0 ? 10:1;
        for (int axis=0; axis<3; axis++) {
            int k=axis, a=(k+1)%3, b=(k+2)%3;
            for (int side : new int[]{-1,1}) {
                grid(div,div,mat,(u,v)-> {
                    double[] c=new double[3];
                    c[k]=sizes[k]*.5*side;
                    c[a]=coord(u,sizes[a],r);
                    c[b]=coord(v,sizes[b],r);
                    V p=new V(c[0],c[1],c[2]);
                    if (r>0) {
                        V q=new V(clamp(p.x,r-.5*sx,.5*sx-r),
                                clamp(p.y,r-.5*sy,.5*sy-r),clamp(p.z,r-.5*sz,.5*sz-r));
                        p=q.add(p.sub(q).normal().scale(r));
                    }
                    return new Point(center.add(p.turn(angle)),u,v,0);
                });
            }
        }
    }

    static Mesh butter() {
        Mesh m = new Mesh();
        m.box(new V(0,.5,0),1,1,1,.055,30,.29);
        return m;
    }

    static Mesh station() {
        Mesh m = new Mesh();
        // Worktop, cooktop, trim and element.
        m.box(0,-43,0,6400,18,6400,1,0);
        m.box(0,-25,0,379,18,398,6,2);
        m.box(0,-13,0,382,8,401,4,1);
        m.lathe(3,160,p->p,97,-8.9,136,-8.9);
        // Cast skillet with two opposed, blended pouring lips.
        double angle=.71;
        m.lathe(4,256,p-> {
            double q=abs(cos(atan2(p.z,p.x)+angle));
            double lip=smooth(4,39,p.y)*exp(-q*q*52);
            return new V(p.x*(1+.057*lip),p.y-1.8*lip,p.z*(1+.057*lip));
        }, .01,0, 99,0, 105,.03, 111,.5, 116,1.9, 120,4.8, 123,9.5,
           126,17, 130,28, 133.5,36, 134.7,38.5, 135.4,39.2, 136.5,39.45,
           137.8,39.3, 138.8,38.7, 139.2,37.6, 138.6,35.3, 135,26, 128,7,
           125,0, 121,-4.8, 115,-8.6, 110,-9, .01,-9);
        m.box(new V(148,24,0).turn(angle),35,18,39,7,4,angle);
        m.box(new V(172,29,0).turn(angle),32,21,27,8,2,angle);
        m.box(new V(241,32,0).turn(angle),128,27,35,12,6,angle);
        m.box(new V(180,31,0).turn(angle),9,27.5,36,4,2,angle);
        m.box(new V(302,32,0).turn(angle),9,26,34,4,2,angle);
        for (int dz : new int[]{-12,12}) {
            m.lathe(2,40,p->new V(127+p.y,23+p.x,dz+p.z).turn(angle),
                    .01,-2.4, 3,-2.1, 4.3,-.8, 4.5,0, 4.3,2.5);
        }
        m.box(new V(-163,25,0).turn(angle),16,15,76,6,4,angle);
        for (int z : new int[]{-31,31}) m.box(new V(-144,24,z).turn(angle),39,15,14,6,4,angle);
        m.box(351,-17,0,280,34,352,7,5);
        for (int i=0; i<3; i++) m.box(new V(-277+i*2,-31+i*5,28-i*2),139,5,395,2,7,-.24);
        UnaryOperator<V> bowl = p->p.add(new V(247,0,-111));
        m.lathe(8,80,bowl,.1,0,19,0,26,4,34,18,39,36,39,40,37,41,35,40,30,20,24,10,.1,9);
        m.lathe(9,80,bowl,.1,27,16,26,33,22);
        return m;
    }

    /** The oven geometry visualises prescribed conditions and has no thermal inventory. */
    static Mesh chamber() {
        Mesh m=new Mesh();
        m.box(0,-141,0,3600,12,3600,3,42);
        m.box(0,50,-209,430,390,9,4,42);
        for (int side : new int[]{-1,1}) {
            m.box(side*211,50,0,10,390,418,4,42);
            m.box(side*210,45,206,20,378,10,3,44);
            for (int shelf=-2; shelf<=4; shelf++) {
                double y=shelf*48-24;
                m.box(side*203,y,0,12,16,375,6,42);
                m.box(side*197,y+4,0,8,5,362,2.45,44);
            }
            m.box(side*185,69,-198,10,301,9,4,42);
        }
        m.box(0,85,-202,260,201,6,2.9,42);
        UnaryOperator<V> fan = p->new V(p.x,84+p.z,p.y-198);
        m.lathe(42,128,fan,98,0,96,2,94,5,91,6,89,6,88,3,85,2);
        m.lathe(44,128,fan,85,2,83,4,82,5,80,4,79,1);
        m.lathe(43,128,fan,80,1,58,3,20,5,.01,5);
        m.lathe(44,128,fan,16,5,14,9,11,11,.01,12);
        for (int side : new int[]{-1,1}) {
            for (int y : new int[]{-2,172}) {
                m.lathe(44,22,p->new V(side*116+p.x,y+p.z,p.y-199),4,0,3,2,.01,2);
            }
            m.box(side*154,88,-201,34,103,14,6,44);
            m.box(side*154,88,-193,25,88,9,4,45);
            for (int j=-2; j<=2; j++) m.box(side*154,88+j*17,-188,28,1.8,2,.86,44);
        }
        for (int j=-11; j<=11; j++) {
            double a=j*15.8;
            m.lathe(44,12,p->new V(a+p.x,p.z-19,p.y),.01,-168,1.8,-168,1.8,168,.01,168);
        }
        for (int z : new int[]{-170,170}) {
            m.lathe(44,20,p->new V(p.y,p.z-19,p.x+z),.01,-194,3.7,-194,3.7,194,.01,194);
        }
        for (int x : new int[]{-193,193}) m.box(x,-19,0,7,7,345,3.4,44);
        m.box(0,-15.5,0,324,3,264,1.48,41);
        for (int side : new int[]{-1,1}) {
            m.box(side*160,-9,0,4,15,263,1.94,41);
            m.box(0,-9,side*130,324,15,4,1.94,41);
            m.box(side*168,-2,0,17,4,121,1.92,41);
        }
        m.box(0,-7,0,293,14,232,4,40);
        return m;
    }

    /** An initial assembly with stable appearance channels, prior to the GPU warp. */
    record Shape(String sample, long seed, boolean cut, int intervals,
                 double depth, double face, double thin, double thick) {
        Mesh mesh() {
            if (sample.equals("empty") || sample.equals("oven")) return null;
            if (intervals>0) return sweep();
            if (sample.equals("dough")) return loaf();
            Mesh m = new Mesh();
            Seed rng = new Seed(seed);
            double phase = rng.unit()*6.28, tilt = rng.unit()*.45-.225;
            boolean egg = sample.equals("egg"), steak = sample.equals("steak");
            int kind = egg ? 10 : steak ? 12 : 11;
            int slices = egg ? 200 : 164;
            for (int piece=0; piece<(kind==11 ? 2:1); piece++) {
                int index = piece;
                double phi = phase+piece*3.7;
                double spanX = egg ? 59 : steak ? 65 : 76;
                double halfWidth = egg ? 52 : steak ? 46 : 15.5;
                double zOffset = kind==11 ? (piece==1 ? 20:-20) : 0;
                double bevel = egg ? .9 : steak ? 4 : .84;
                double spin = tilt+(steak ? .17 : egg ? .04 : -.29+.11*piece);
                class Profile {
                    Point at(double a, double b, double side, double inset) {
                        double v=b*2-1, theta=(a*2-1)*1.570706;
                        double u=sin(theta), cap=max(.0001,cos(theta));
                        double edge=pow(cap,egg ? 1 : steak ? .76 : .3);
                        double x=u*(spanX-inset), z=v*(halfWidth-inset)*edge;
                        double y=depth, bottom=.11;
                        double s=u, t=v;
                        if (egg) {
                            double radial=sqrt(u*u+v*v*edge*edge);
                            double angle=atan2(z,x);
                            double wobble=sin(angle*3+phi)*.084+sin(angle*5-.7)*.063;
                            wobble+=cos(angle*9+phi)*.042+sin(angle*14+1.8)*.022;
                            wobble+=cos(angle*19-phi)*.01+sin(angle*31+1.5)*.006;
                            double scale=1+smooth(.18,1,radial)*wobble;
                            x*=scale; z*=scale;
                            double r=hypot(x+5,z+4);
                            double base=thin*.77+(thick*.92-thin*.77)*(1-smooth(.39,.81,radial));
                            double crown=max(0,depth-thick*.92)*pow(max(0,1-pow(min(1,r/21.3),2.42)),.8);
                            y=base+crown+.13*sin(x*.47+phi)*sin(z*.34)*smooth(20,28,r);
                            y+=.16*sin(angle*8)*smooth(.82,.99,radial);
                            s=radial; t=r;
                        } else if (steak) {
                            double g=atan2(z,x);
                            double bend=sin(4*u+phi)*4.6+sin(u*7)*2.1;
                            double rr=hypot(u,v*edge);
                            double rough=(sin(7*g+phi)*1.5+cos(13*g)*.78+sin(g*21)*.49)*smooth(.6,.98,rr);
                            z*=1-.22*u+.16*sin(4*u+phi)+.06*cos(u*10);
                            z+=bend+sin(g)*rough;
                            x+=z*.084+cos(g)*rough;
                            y+=1.37*sin(3*u+phi)*cos(z*.078)+.56*sin(x*.32)*cos(z*.24);
                            y+=.078*sin(x*.94-z*.3+phi)*sin(z*.97);
                            y+=.046*sin(x*1.39+z*1.25)*cos(z*1.55);
                        } else {
                            z*=1+.10*sin(x*.18+phi)+.04*cos(x*.46-phi);
                            z+=sin(x*.076+phi)*2.4+.6*cos(x*.28);
                            x+=sin(4*v+phi)*.95+.45*cos(12*v);
                            double ripple=sin(x*.17+v*.9+phi)+.22*cos(x*.57+v*3);
                            bottom+=(.6+.4*v*v)*max(0,ripple)*1.8;
                            y+=.27*cos(x*.31+z*.48)+.22*sin(z*.73-phi);
                            s=u+index*3;
                        }
                        double py=bottom+(y-bottom*.1)*side;
                        V pos=new V(x,py,z).turn(spin).add(new V(0,0,zOffset));
                        return new Point(pos,s,t,side);
                    }
                }
                Profile p = new Profile();
                double front = cut ? .5:1;
                for (int side : new int[]{1,0})
                    m.grid(slices,kind==11 ? 54:160,kind,(a,b)->p.at(a,b*front,side,bevel));
                for (int i=0; i<4; i++) {
                    int edge = i;
                    boolean section = cut && edge==1;
                    m.grid(edge<2?slices:84,14,section?kind+10:kind,(a,t)-> {
                        double x=edge<2 ? a : (edge==2 ? 0:1);
                        double z=edge<2 ? (edge==0 ? 0:front) : a*front;
                        double h=.5-.5*cos(PI*t);
                        double arc=smooth(0,.32,min(t,1-t));
                        return p.at(x,z,h,section?bevel:bevel*(1-arc));
                    });
                }
            }
            double expected = steak ? 10000 : egg ? 9700 : 9000;
            double scale = face>0 ? sqrt(face/expected):1;
            if (abs(scale-1)>.0001) {
                for (int i=0; i<m.count*STRIDE; i+=STRIDE) {
                    m.vertices[i]*=scale; m.vertices[i+2]*=scale;
                    m.vertices[i+4]/=scale; m.vertices[i+6]/=scale;
                }
            }
            return m;
        }

        private Mesh sweep() {
            Mesh m = new Mesh();
            Seed rng = new Seed(seed);
            int copies = sample.equals("bacon") ? 2:1;
            int appearance = copies>1 ? 11:12;
            int slices = intervals*max(1,(192+intervals-1)/intervals);
            int lanes=copies>1 ? 48:100;
            double front=cut ? 0:1;
            for (int piece=0; piece<copies; piece++) {
                double phase=rng.unit()*2*PI, offset=2*piece-copies+1;
                class Profile {
                    Point at(double u, double side, double t) {
                        double h=.5-.5*cos(PI*t);
                        double fillet=1-smooth(0,.24,min(t,1-t));
                        double s=2*u-1;
                        if (copies==1) {
                            double cap=pow(max(.0002,1-s*s),.36);
                            double bend=.114*sin(4*s+phase)+.059*sin(7*s);
                            double wave=1-.16*s+.13*sin(4*s+phase)+.045*cos(10*s);
                            double edge=sin(23*s+phase)*.018+.014*cos(39*s+.51);
                            double cross=side*cap*(1.20*wave+edge)*(1-fillet*.095)+bend;
                            return new Point(new V(u,h,cross),s,cross,h,offset);
                        }
                        double y=side*(1-fillet*.052);
                        double lip=smooth(.89,1,abs(s));
                        double detail=sin(5*s+phase)*.035+sin(14*s-.2)*.030+cos(36*s+phase)*.014;
                        double cap=1-sqrt(max(.001,1-pow(smooth(.93,1,abs(s)),2)));
                        double width=1+detail-lip*.06-cap*.17;
                        double mid=cos(5.4*s-.8+phase)*.075+sin(11*s+phase)*.026;
                        return new Point(new V(u,h,mid+width*y),s,side,h,offset);
                    }
                }
                Profile p = new Profile();
                for (int cap : new int[]{0,1}) m.grid(slices,lanes,appearance,(a,b)->p.at(a,b*(front+1)-1,cap));
                for (int end : new int[]{0,1}) m.grid(lanes,16,appearance,(b,t)->p.at(end,b*(front+1)-1,t));
                for (double side : new double[]{-1,front}) {
                    m.grid(slices,16,side==0 ? appearance+10 : appearance,(a,t)->p.at(a,side,t));
                }
            }
            return m;
        }

        private Mesh loaf() {
            Mesh m = new Mesh();
            Seed rng = new Seed(seed);
            rng.unit();
            double phase = rng.unit()*6.28318;
            double radius = sqrt(face/PI);
            double aspect=1.095+rng.unit()*.06, tilt=.36+rng.unit()*.18;
            int nx=224, nz=cut ? 84:168;
            Sheet profile = (a,b)-> {
                double x=sin((a-.5)*PI), z=sin((b-.5)*PI)*sqrt(max(0,1-x*x));
                double r2=min(1,x*x+z*z), r=sqrt(r2);
                double angle=atan2(z,x);
                double waviness=sin(3*angle+phase)*.018+cos(7*angle+.3)*.012;
                double edge=cos(13*angle+phase)*.005+cos(21*angle-phase)*.002;
                double size=radius*(1+r2*(waviness+edge));
                double px=x*size*aspect, pz=z*size/aspect;
                double dome=(b==0 || b==1) ? 0:pow(max(0,1-r2*r),.47);
                double irregular=sin(px*.115+phase)*sin(pz*.13-phase)*.016
                        +sin(px*.64+pz*.18)*cos(pz*.5)*.004;
                double w=x+tilt*z+z*z*.23+sin(z*7+phase)*.024;
                double slit=max(-1,min(1,round(w*2.38)));
                double tangent=z-.12*slit+sin(phase+slit)*.03;
                double taper=sqrt(max(0,1-pow(abs(tangent)/.64,2)));
                double jitter=.006*sin(pz*1.29+phase)+.009*sin(pz*.41);
                double d=(w-slit*.42+jitter)/(.025+.082*taper);
                double fade=smooth(0,.45,taper)*(1-smooth(.68,.94,r));
                double cutDepth=exp(-d*d*1.65)*fade;
                double lip=exp(-pow((d+1)*2.55,2))*fade;
                double score=.035*lip-cutDepth*(.088+.019*cos(pz*.88));
                double y=depth*min(1,dome*(1+irregular+score));
                return new Point(new V(px,y+.025,pz),px,pz,1,cutDepth-.6*lip);
            };
            m.grid(nx,nz,13,(a,b)->profile.point(a,cut?b*.5:b));
            m.grid(nx,2,13,(a,t)-> {
                V l=profile.point(a,0).p, r=profile.point(a,cut?.5:1).p;
                V p=l.add(r.sub(l).scale(t));
                return new Point(new V(p.x,.025,p.z),p.x,p.z,0);
            });
            if (cut) {
                m.grid(nx,1,23,(a,t)-> {
                    V p=profile.point(a,.5).p;
                    return new Point(new V(p.x,.025+(p.y-.025)*t,0),p.x,0,t);
                });
            }
            return m;
        }
    }
}
