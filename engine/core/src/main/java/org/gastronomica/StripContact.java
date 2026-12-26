package org.gastronomica;

import java.util.Arrays;
import static java.lang.StrictMath.*;

/** Convex obstacle problem for the underside of a beam. Use material arc
 * coordinates to keep current station areas consistent under bending. */
final class StripContact {
    private static final double LIMIT = sqrt(.5); // abs(sin(theta)) <= sin(45 degrees)
    final double[] ds, y, reaction;
    boolean limited;
    private final int n;
    private final double[] arc, rigidity, natural, load, stiffness, rest;
    private final boolean[] support;
    private final int[] bind, group;
    private final double[] gradient, direction, diag, lower, second, rhs;

    StripContact(int n) {
        this.n = n;
        ds = new double[n];
        rigidity = new double[n];
        natural = new double[n];
        arc = new double[n+1];
        y = new double[n+1];
        load = new double[n+1];
        stiffness = new double[n+1];
        rest = new double[n+1];
        support = new boolean[n+1];
        bind = new int[n];
        group = new int[n+1];
        gradient = new double[n+1];
        direction = new double[n+1];
        reaction = new double[n+1];
        diag = new double[n+1];
        lower = new double[n+1];
        second = new double[n+1];
        rhs = new double[n+1];
    }

    void segment(int k, double length, double ei, double curvature, double weight) {
        ds[k] = length;
        rigidity[k] = ei;
        natural[k] = curvature;
        arc[k+1] = arc[k]+length;
        load[k] += weight/2;
        load[k+1] += weight/2;
        if (k == 0) return;
        // Two half-elements in series at the hinge.
        stiffness[k] = 2/(length/ei + ds[k-1]/rigidity[k-1]);
        rest[k] = .5*(length*curvature + ds[k-1]*natural[k-1]);
    }

    double dx(int k) {
        double d = y[k+1]-y[k];
        return sqrt(ds[k]*ds[k]-d*d);
    }

    double curvature(int i) {
        return 2*rotation(i)/(ds[i-1]+ds[i]);
    }

    private double rotation(int i) {
        return (y[i+1]-y[i])/ds[i] - (y[i]-y[i-1])/ds[i-1];
    }

    // Exact mean of max(1 - gap/clearance, 0) on a segment.
    double contact(int k, double clearance) {
        double a = min(y[k], y[k+1]), b = max(y[k], y[k+1]);
        if (b == 0) return 1;
        if (a >= clearance) return 0;
        if (b <= clearance) return 1-.5*(a+b)/clearance;
        return .5*(1-a/clearance)*(clearance-a)/(b-a);
    }

    private boolean freeShape() {
        // Zero gravity leaves a family of translations and tilts. Set equal
        // endpoint heights if possible, then place the lowest node at zero.
        double turn = 0, low = 0, high = 0, sum = 0;
        for (int i=0; i<n; i++) {
            turn += rest[i];
            low = min(low, turn);
            high = max(high, turn);
            sum += ds[i]*turn;
        }
        if (high-low > 2*LIMIT) return false;
        double slope = clamp(-sum/arc[n], -LIMIT-low, LIMIT-high);
        for (int i=0; i<n; i++) {
            slope += rest[i];
            y[i+1] = y[i] + slope*ds[i];
        }
        double base = 0;
        for (double value : y) base = min(base, value);
        for (int i=0; i<=n; i++) y[i] -= base;
        return true;
    }

    void solve() {
        double weight = 0;
        for (double w : load) weight += w;
        if (weight == 0 && freeShape()) return;
        // Feasible initial state. Release a tensile normal constraint or
        // negative angular multiplier only at a stationary feasible iterate.
        Arrays.fill(support, true);
        double tolerance = 1e-10*max(1, weight);
        for (int iteration=0; iteration<20*n+100; iteration++) {
            differentiate();
            stepDirection(tolerance);
            if (step()) continue;
            differentiate();
            if (release(tolerance)) continue;
            for (int i=0; i<n; i++) {
                if (bind[i] != 0) limited = true;
                if (!Double.isFinite(dx(i))) throw new ArithmeticException("Invalid strip rotation");
            }
            return;
        }
        throw new ArithmeticException("Strip contact active set failed to converge");
    }

    private void differentiate() {
        System.arraycopy(load, 0, gradient, 0, n+1);
        for (int i=1; i<n; i++) {
            double moment = stiffness[i]*(rotation(i)-rest[i]);
            double l = moment/ds[i-1], r = moment/ds[i];
            gradient[i-1] += l;
            gradient[i] -= l+r;
            gradient[i+1] += r;
        }
    }

    private void stepDirection(double tolerance) {
        int anchors = 0, pivot = 0;
        boolean locked = false;
        for (int k=0; k<=n; k++) {
            if (support[k]) { anchors++; pivot = k; }
            if (k<n && bind[k] != 0) locked = true;
        }
        // No ground support can occur only without a net load. Fix the
        // translational gauge at the lowest available point.
        if (anchors == 0) {
            for (int i=1; i<=n; i++) if (y[i] < y[pivot]) pivot = i;
            support[pivot] = true;
            anchors = 1;
        }
        boolean freeTilt = anchors == 1 && !locked;
        if (freeTilt) {
            double torque = 0;
            for (int i=0; i<=n; i++) torque += load[i]*(arc[i]-arc[pivot]);
            if (abs(torque)>tolerance*arc[n]) {
                // Along this null direction the bending contribution is
                // exactly constant. Travel until the next blocking constraint.
                for (int i=0; i<=n; i++) direction[i] = -signum(torque)*2*(arc[i]-arc[pivot]);
                return;
            }
        }
        int gauge = freeTilt ? (pivot > n/2 ? 0 : n) : -1;
        int size = 0;
        // All nodes on a bound-slope chain share one increment. Suppress
        // that increment when a node of the chain is on the support.
        for (int i=0; i<=n;) {
            int first = i;
            boolean fixed = false;
            do {
                fixed |= support[i] || i == gauge;
                i++;
            } while (i<=n && bind[i-1]!=0);
            Arrays.fill(group, first, i, fixed ? -1 : size++);
        }
        Arrays.fill(diag, 0);
        Arrays.fill(lower, 0);
        Arrays.fill(second, 0);
        Arrays.fill(rhs, 0);
        for (int k=0; k<=n; k++) if (group[k]>=0) rhs[group[k]] -= gradient[k];
        for (int k=1; k<n; k++) {
            int a = group[k-1], b = group[k], c = group[k+1];
            double left = 1/ds[k-1], right = 1/ds[k];
            double f = stiffness[k];
            // The rank-one Hessian contribution is f v v^T. Combine
            // repeated terms before squaring to avoid cancellation.
            if (a == b) left = 0;
            if (c == b) right = 0;
            double center = -left-right;
            if (a>=0) diag[a] += f*left*left;
            if (b>=0) diag[b] += f*center*center;
            if (c>=0) diag[c] += f*right*right;
            if (a>=0 && b>=0) lower[b] += f*center*left;
            if (c>=0 && b>=0) lower[c] += f*center*right;
            if (a>=0 && c>=0) {
                if (c==a+2) second[c] += f*left*right;
                else lower[c] += f*left*right;
            }
        }
        // Elimination in place. The compressed positive definite problem
        // retains at most two subdiagonals.
        for (int k=0; k<size; k++) {
            if (k>=2) {
                double t = second[k]/diag[k-2];
                diag[k] -= t*second[k];
                lower[k] -= t*lower[k-1];
                rhs[k] -= t*rhs[k-2];
            }
            if (k>=1) {
                double t = lower[k]/diag[k-1];
                diag[k] -= t*lower[k];
                rhs[k] -= t*rhs[k-1];
            }
            if (!(diag[k]>0)) throw new ArithmeticException("Singular strip equilibrium");
        }
        for (int k=size-1; k>=0; k--) {
            if (k+2<size) rhs[k] -= second[k+2]*rhs[k+2];
            if (k+1<size) rhs[k] -= lower[k+1]*rhs[k+1];
            rhs[k] /= diag[k];
        }
        for (int i=0; i<=n; i++) direction[i] = group[i]<0 ? 0 : rhs[group[i]];
        if (freeTilt) {
            double tilt = (y[n]+direction[n]-y[0]-direction[0])/arc[n];
            for (int i=0; i<=n; i++) direction[i] -= tilt*(arc[i]-arc[pivot]);
        }
    }

    private boolean step() {
        double t = 1;
        int blocker = -1, side = 0;
        for (int i=0; i<=n; i++) {
            if (!support[i] && direction[i] < 0) {
                double toGround = -y[i]/direction[i];
                if (toGround<t) { t=toGround; blocker=i; side=0; }
            }
            if (i==n || bind[i] != 0) continue;
            double delta = direction[i+1]-direction[i];
            if (delta == 0) continue;
            int sign = delta>0 ? 1 : -1;
            double toLimit = (sign*LIMIT*ds[i] - (y[i+1]-y[i]))/delta;
            if (toLimit<t) { t=max(0,toLimit); blocker=i; side=sign; }
        }
        for (int i=0; i<=n; i++) y[i] = max(0, y[i]+t*direction[i]);
        if (blocker<0) return false;
        if (side==0) {
            support[blocker] = true;
            y[blocker] = 0;
        } else bind[blocker] = side;
        return true;
    }

    private boolean release(double tolerance) {
        double worst = -tolerance;
        int index = -1;
        boolean floor = false;
        Arrays.fill(reaction, 0);
        for (int i=0; i<=n;) {
            int first=i, anchor=-1;
            double force = 0;
            do {
                if (support[i]) anchor = i;
                force += gradient[i++];
            } while (i<=n && bind[i-1]!=0);
            if (anchor>=0) {
                reaction[anchor] = max(0, force);
                if (force<worst) { worst=force; index=anchor; floor=true; }
            }
            double sum = 0;
            for (int k=first; k<i-1; k++) {
                sum += gradient[k] - (k==anchor ? force : 0);
                double multiplier = sum*bind[k];
                if (multiplier<worst) { worst=multiplier; index=k; floor=false; }
            }
        }
        if (index<0) return false;
        if (floor) support[index] = false;
        else bind[index] = 0;
        return true;
    }
}
