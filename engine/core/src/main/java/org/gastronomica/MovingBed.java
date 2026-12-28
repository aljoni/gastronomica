package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import java.util.Arrays;

/**
 * Experimental single-layer bed. Coordinates, gap and lengths are metres, powers W.
 * A parcel keeps its through-thickness grid for life. Only constraint edges change.
 * Single owner, no restart after an integration error. See stir/Mechanics.md.
 */
final class MovingBed {
    record Law(double radius, double breakStrain, boolean bonded, boolean network,
               double drain, double h, double room, double mechanicalStep) {
        Law {
            Checks.range("pan radius", radius, .02, .3);
            Checks.range("break strain", breakStrain, .01, .8);
            Checks.range("drain", drain, 0, .01);
            Checks.range("dry contact h", h, 0, 1500);
            Checks.range("room", room, 0, 80);
            Checks.range("mechanical step", mechanicalStep, .001, .025);
        }
    }

    record Blade(double x, double z, double ux, double uz, double y, double width, double length) {
        Blade {
            Checks.range("blade x", x, -1, 1);
            Checks.range("blade z", z, -1, 1);
            Checks.range("direction", hypot(ux, uz), .999999, 1.000001);
            Checks.range("height", y, 0, 1);
            Checks.range("blade width", width, .001, 1);
            Checks.range("blade length", length, .001, 1);
        }
    }

    static final class Parcel {
        final PorousFood food;
        final double x0, z0;
        final int id;
        final double[] conductivity;
        double x, z, gap, angle, travel, speed, mass, pitch, body, gel, stepX, stepZ;
        double ride, exposed, blocked, slip, gapStart;
        int turns;
        boolean flipped, carried;

        Parcel(int id, double x, double z, PorousFood food) {
            this.id = id;
            this.x = x0 = x;
            this.z = z0 = z;
            this.food = food;
            conductivity = new double[food.cells.length];
            refresh();
        }
        void refresh() {
            mass = body = gel = 0;
            for (int i = 0; i < conductivity.length; i++) {
                Batch b = food.cells[i];
                double m = b.massKg();
                mass += m;
                body += m * Structure.consistency(b);
                gel += m * MaterialState.thermalGel(b);
                conductivity[i] = food.transport.conductivity(b, food.grid.volumeM3(i));
            }
            body /= mass;
            gel /= mass;
            pitch = sqrt(2 * food.grid.scale() / sqrt(3));
        }
        int index(int i) { return flipped ? conductivity.length - 1 - i : i; }
        Batch layer(int k) { return food.cells[index(k)]; }
        double depth() { return food.grid.lengthM(); }
        double area() { return food.grid.scale(); }
        double perimeter() { return 2 * sqrt(3) * pitch; }

        // Ramp loading only on forward scraping. Slip along the top face is a
        // kinematic surrogate for entrainment. Released parcels settle under g.
        void push(Blade a, Blade b, double dt, boolean scaffold) {
            stepX = x;
            stepZ = z;
            gapStart = gap;
            double back = (b.x-x)*b.ux + (b.z-z)*b.uz;
            double across = (x-b.x)*b.uz - (z-b.z)*b.ux;
            double advance = (b.x-a.x)*b.ux + (b.z-a.z)*b.uz;
            if (b.y == 0 && a.y == 0 && advance > 0 && back >= 0 && back <= b.length
                    && abs(across) < b.width / 2) {
                double entrained = (scaffold ? .5 : .28) + .22 * body;
                double distance = advance * entrained;
                x += b.ux * distance;
                z += b.uz * distance;
                angle += distance * across / (b.width * pitch);
                gap = .0015 + .0065 * back / b.length;
                carried = true;
                slip += advance - distance;
                ride = 0;
            } else {
                if (carried && slip >= PI * pitch / 2) {
                    flipped = !flipped;
                    turns++;
                }
                carried = false;
                slip = 0;
                ride += dt;
                gap = max(0, gap - 9.81 * dt * (ride - .5 * dt));
            }
        }
    }

    final Parcel[] p;
    final Law law;
    final int n, levels;
    final boolean[] reverse;
    final double[][] links;
    final double[] zero;
    final PanPool.Patch[] patches;
    final byte[][] bond;
    final int[] parent, sizes;
    private final int[] ia, ib;
    int count, broken, formed;
    double contact, exposed, exchangedJ, maxCourant;
    PanPool pool;

    MovingBed(Parcel[] parcels, Law law, double panC) {
        this.law = law;
        n = parcels.length;
        if (n < 1 || n > 1024) throw new IllegalArgumentException("parcel count");
        p = parcels.clone();
        levels = p[0].food.cells.length;
        bond = new byte[n][n];
        links = new double[n][levels];
        patches = new PanPool.Patch[n];
        zero = new double[levels];
        reverse = new boolean[n];
        parent = new int[n];
        sizes = new int[n];
        ia = new int[n*(n-1)/2];
        ib = new int[ia.length];
        double footprint = 0;
        for (int i = 0; i < n; i++) {
            Parcel a = p[i];
            if (a.id != i || a.food.grid.kind() != Geometry.Kind.SLAB || a.food.cells.length != levels
                    || !(hypot(a.x,a.z)+a.pitch/2 <= law.radius) || a.food.totals.seconds != 0)
                throw new IllegalArgumentException("invalid parcel");
            footprint += a.area();
            for (int j = 0; j < i; j++) {
                Parcel b = p[j];
                double d = hypot(a.x-b.x,a.z-b.z);
                if (a.food == b.food || d < .45*(a.pitch+b.pitch)) throw new IllegalArgumentException("shared or overlapping");
                if (law.bonded && d < .51*(a.pitch+b.pitch)) bond[j][i] = 1;
            }
        }
        if (footprint > .040) throw new IllegalArgumentException("pool area");
        pool = PanPool.empty(panC);
        nearby();
        groups();
        interfaces(0);
    }

    // Branch at a completed thermal boundary. Pair powers, perimeter weights,
    // patches and reversal flags are scratch and rebuilt before use by heat().
    MovingBed(MovingBed source, Law law) {
        this.law = law;
        n = source.n;
        levels = source.levels;
        p = new Parcel[n];
        bond = new byte[n][];
        links = new double[n][levels];
        patches = new PanPool.Patch[n];
        zero = new double[levels];
        reverse = new boolean[n];
        parent = new int[n];
        sizes = new int[n];
        ia = new int[n*(n-1)/2];
        ib = new int[ia.length];
        for (int i = 0; i < n; i++) {
            Parcel a = source.p[i];
            Parcel b = p[i] = new Parcel(i, a.x0, a.z0, a.food.copy());
            b.x = a.x; b.z = a.z; b.angle = a.angle; b.gap = a.gap;
            b.travel = a.travel; b.speed = a.speed; b.ride = a.ride; b.slip = a.slip;
            b.exposed = a.exposed; b.blocked = a.blocked;
            b.turns = a.turns; b.flipped = a.flipped; b.carried = a.carried;
            bond[i] = source.bond[i].clone();
        }
        pool = source.pool;
        broken = source.broken;
        formed = source.formed;
        contact = source.contact;
        exposed = source.exposed;
        exchangedJ = source.exchangedJ;
        maxCourant = source.maxCourant;
        nearby();
        groups();
    }

    // Cache short-range edges once per thermal step. Include every live bond.
    void nearby() {
        count = 0;
        for (int i = 0; i < n; i++) {
            Parcel a = p[i];
            for (int j = i+1; j < n; j++) {
                Parcel b = p[j];
                double d = a.pitch+b.pitch, dx = a.x-b.x, dz = a.z-b.z;
                if (dx*dx+dz*dz <= d*d || bond[i][j] == 1) {
                    ia[count] = i;
                    ib[count++] = j;
                }
            }
        }
    }
    private int root(int i) {
        while (i != parent[i]) { parent[i] = parent[parent[i]]; i = parent[i]; }
        return i;
    }
    void groups() {
        Arrays.fill(sizes, 0);
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int e = 0; e < count; e++) {
            int i = ia[e], j = ib[e];
            if (bond[i][j] == 1) {
                int a = root(i), b = root(j);
                parent[max(a,b)] = min(a,b);
            }
        }
        for (int i = 0; i < n; i++) sizes[parent[i] = root(i)]++;
    }

    // 0 virgin, 1 attached, 2 irreversibly torn. Junctions need network on both sides.
    private void topology() {
        for (int e = 0; e < count; e++) {
            int i = ia[e], j = ib[e];
            Parcel a = p[i], b = p[j];
            double rest = (a.pitch+b.pitch)*.5;
            double dx = a.x-b.x, dz = a.z-b.z, dy = a.gap-b.gap;
            double d2 = dx*dx+dz*dz+dy*dy;
            if (bond[i][j] == 1) {
                double limit = rest*(1+law.breakStrain);
                if (d2 > limit*limit) {
                    bond[i][j] = 2;
                    broken++;
                }
            } else if (law.network && bond[i][j] == 0 && min(a.gel,b.gel) > 0
                        && d2 < 1.02*1.02*rest*rest) {
                bond[i][j] = 1;
                formed++;
            }
        }
    }

    void move(Blade a, Blade b, double dt) {
        if (!(dt > 0 && dt <= .025) || hypot(b.x-a.x,b.z-a.z) > .004 && a.y==0 && b.y==0)
            throw new IllegalArgumentException("subdivide tool motion");
        for (Parcel v : p) v.push(a,b,dt,law.bonded);
        topology();
        // Reciprocal mass-weighted projection. Alternate sweep order to reduce bias.
        for (int pass = 0; pass < 4; pass++) {
            for (int k = 0; k < count; k++) {
                int e = pass%2 == 0 ? k : count-1-k;
                int i = ia[e], j = ib[e];
                Parcel u = p[i], v = p[j];
                double dx = u.x-v.x, dz = u.z-v.z, target = (u.pitch+v.pitch)/2;
                double r2 = dx*dx+dz*dz;
                if (r2 > target*target && bond[i][j] != 1) continue;
                if (r2 < 1e-24) throw new IllegalStateException("degenerate contact");
                double d = sqrt(r2), correction = (target-d)/d;
                if (abs(correction) < 1e-12) continue;
                if (correction < 0) {
                    double strength = law.bonded ? 1 : min(u.gel,v.gel);
                    correction *= -expm1(-dt*strength*9);
                }
                double f = v.mass/(u.mass+v.mass);
                u.x += dx*correction*f; u.z += dz*correction*f;
                v.x -= dx*correction*(1-f); v.z -= dz*correction*(1-f);
            }
            for (Parcel v : p) {
                double limit = law.radius-v.pitch*.5;
                if (v.x*v.x+v.z*v.z > limit*limit) {
                    double scale = limit/hypot(v.x,v.z);
                    v.x *= scale;
                    v.z *= scale;
                }
            }
        }
        for (Parcel v : p) {
            double s = hypot(v.x-v.stepX,v.z-v.stepZ);
            v.travel += s;
            v.speed += s;
        }
    }

    // Heat links are equal and opposite on pairs in world-height order.
    // Equal hex side lengths approximated by the smaller available side.
    void interfaces(double dt) {
        contact = exposed = 0;
        for (Parcel v : p) {
            v.blocked = 0;
            Arrays.fill(links[v.id],0);
        }
        double[] row = new double[n*levels];
        double[] wetted = new double[n];
        double[] weight = new double[count];
        for (int e = 0; e < count; e++) {
            Parcel a = p[ia[e]], b = p[ib[e]];
            double d = hypot(a.x-b.x,a.z-b.z);
            double overlap = max(0,min(a.gap+a.depth(),b.gap+b.depth())-max(a.gap,b.gap));
            double w = min(a.pitch,b.pitch)/sqrt(3)*overlap*clamp((1.1-2*d/(a.pitch+b.pitch))/.1,0,1);
            a.blocked += w;
            b.blocked += w;
            weight[e] = w;
        }
        for (int e = 0; e < count; e++) {
            if (weight[e] <= 0) continue;
            int i = ia[e], j = ib[e];
            Parcel a = p[i], b = p[j];
            double face = weight[e]/max(1,max(a.blocked/(a.depth()*a.perimeter()),b.blocked/(b.depth()*b.perimeter())));
            wetted[i] += face;
            wetted[j] += face;
            // Intersect real vertical layer intervals, including flipped and lifted slabs.
            int x=0, y=0;
            double z1=a.gap, z2=b.gap;
            double height = min(a.gap+a.depth(),b.gap+b.depth())-max(a.gap,b.gap);
            while (x<levels && y<levels) {
                int l=a.index(x), r=b.index(y);
                double h1=z1+a.food.grid.widthM(l), h2=z2+b.food.grid.widthM(r);
                double dz=max(0,min(h1,h2)-max(z1,z2));
                if (dz>0) {
                    double g = (face*dz/height)/(.5*a.pitch/a.conductivity[l]+.5*b.pitch/b.conductivity[r]);
                    double q = g*(b.food.cells[r].temperatureC-a.food.cells[l].temperatureC);
                    links[i][l] += q;
                    links[j][r] -= q;
                    exchangedJ += dt*abs(q);
                    row[i*levels+l] += g;
                    row[j*levels+r] += g;
                }
                if (h1<=h2) { x++; z1=h1; }
                if (h2<=h1) { y++; z2=h2; }
            }
        }
        for (Parcel v : p) {
            int i=v.id;
            reverse[i] = v.flipped;
            for (int l=0; l<levels; l++) {
                double courant = dt*row[i*levels+l]/v.food.cells[l].heatCapacity();
                maxCourant = max(maxCourant,courant);
                if (!(courant < .45)) throw new IllegalArgumentException("reduce lateral step");
            }
            v.exposed = v.area()+max(0, v.perimeter()*v.depth()-wetted[i]);
            exposed += v.exposed;
            if (v.gap == 0) contact += v.area();
            double multiplier = v.exposed/v.area();
            Boundary air=Boundary.air(law.room,10*multiplier,.9,.008*multiplier,1200);
            double h=law.h/(1+law.h*v.gap/.026);
            patches[i] = new PanPool.Patch(v.food,Boundary.contact(pool.panC(),h),air,v.gap,law.drain);
        }
    }

    void heat(double dt) {
        if (!(dt > 0 && dt <= .1)) throw new IllegalArgumentException("thermal step");
        nearby();
        interfaces(dt);
        pool = pool.movingStep(dt,law.room,patches,reverse,links,zero);
        for (Parcel a : p) a.refresh();
        topology();
        groups();
    }
}
