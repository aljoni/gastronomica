"""A family of analytic underside curves at a single thermal state."""
import argparse
import csv
import hashlib

from pathlib import Path

import numpy as np
from PIL import Image, PngImagePlugin
from scipy.special import ndtr
from scipy.ndimage import gaussian_filter as blur

REFERENCE = "74bc2f57c8a5fbae1402706e59738beb573e02dc"
HASHES = dict(summary="aab8aafd0d7b266be32f53b4aafe1b241a6422cd825dcd9b76b40e97f809a306",
              profile="6a792ec6a0ef0a31f71a5bebec3f2808b59ed1c7bb380bd67cd48a34a6b0943d")
CASES = ("thin_53_weak", "thin_53_free", "thin_53_stiff")


def read(folder, name):
    path = folder / (name + ".csv")
    if hashlib.sha256(path.read_bytes()).hexdigest() != HASHES[name]:
        raise ValueError(f"{name} differs from the published numerical reference")
    with path.open(newline="", encoding="utf-8") as f:
        rows = [row for row in csv.DictReader(f) if float(row["s"]) == 10800]
    return {key: [row for row in rows if row["case"] == key] for key in CASES}


class Shoulder:
    """One frozen contraction state, using mm for lengths and µm for clearance."""
    def __init__(self, root):
        data = read(root, "summary")
        self.rows = [data[key][0] for key in CASES]
        mid = self.rows[1]
        self.half = float(mid["length_mm"]) * .5
        self.K = -float(mid["natural_inv_m"])
        self.ratio = float(mid["load_Pa"]) * float(mid["stiffness_Pa"]) / float(mid["bending_Nm"])
        for target, row in zip([2000, 20000, 200000], self.rows):
            if (row["regime"] != "SHOULDERS" or int(row["outside"]) or
                    float(row["stiffness_Pa"]) != target):
                raise ValueError("Outside shoulder solution")
            a, p = self.arm(target)
            peak = self.lift(target, a / 4)
            np.testing.assert_allclose(
                [1 - a/self.half, peak, self.K, self.half, p * float(row["bending_Nm"])],
                [float(row["flat"]), float(row["peak_um"]), -float(row["natural_inv_m"]),
                 float(row["length_mm"]) * .5, float(row["load_Pa"])], rtol=2e-9)

    def arm(self, E):
        p = self.ratio / E
        arm_mm = 2000 * np.sqrt(self.K / p)
        if not (0 < arm_mm < self.half):
            raise ValueError("Arm exceeds half length")
        return arm_mm, p

    def lift(self, E, distance_mm):
        arm_mm, p = self.arm(E)
        u = np.maximum(0, arm_mm - distance_mm)
        return p * u**3 * distance_mm / 24e6  # mm^4 x m^-3 -> micrometres

    def check(self, root):
        data = read(root, "profile")
        for row in self.rows:
            samples = data[row["case"]]
            if len(samples) != 65:
                raise ValueError("Incomplete half strip")
            x, y = (np.array([float(s[k]) for s in samples]) for k in ("x_mm", "lift_um"))
            np.testing.assert_allclose(x, np.linspace(0, self.half, 65), atol=1e-12, rtol=0)
            test = self.lift(float(row["stiffness_Pa"]), self.half - x)
            np.testing.assert_allclose(test, y, atol=2e-9, rtol=0)
            print(row["case"], "peak µm", row["peak_um"], "flat", row["flat"],
                  "65-point max error µm", np.max(np.abs(test-y)))


def srgb(x):
    return np.where(x < .0031308, x*12.92, 1.055*np.maximum(0, x)**(1/2.4)-.055)


def audit(model, table):
    """Re-evaluate all sweeps and integrate the air law by Gauss quadrature."""
    nodes, weights = np.polynomial.legendre.leggauss(32)
    anchors = {int(float(v["stiffness_Pa"])): v for v in model.rows}
    out = []
    for i in range(COUNT):
        E = 200000 - i * 1200
        a, p = model.arm(E)
        peak = float(model.lift(E, a / 4))
        flat = (model.half - a) / model.half
        # This d is the distance inward from the tip, in mm.
        d = a * .5 * (nodes + 1)
        gap = 1e-6 * model.lift(E, d)
        h = 1 / (.004 + gap / .026)
        binary = 250 * flat
        air = binary + (1 - flat) * .5 * np.dot(weights, h)
        out.append([E, a, peak, flat, binary, air])
        if E in anchors:
            row = anchors[E]
            np.testing.assert_allclose(air, float(row["air_H"]), atol=4e-6, rtol=0)
            np.testing.assert_allclose(binary, float(row["binary_H"]), atol=1e-9, rtol=0)
    if table:
        with table.open("x", newline="", encoding="utf-8") as f:
            w = csv.writer(f, lineterminator="\n")
            w.writerow(["scale_Pa", "arm_mm", "peak_um", "flat", "binary_W_m2K", "air_W_m2K"])
            w.writerows(out)
    print("Conductance differences, binary and air W/(m² K)", np.subtract(out[-1][-2:], out[0][-2:]))


# Positions in presentation space. Only x and z have spatial meaning.
COUNT = 166
MAGNIFICATION = 9000


def draw(model, width, mag):
    theta, phi, extent, length, count = 14, 33, 42., 21., COUNT
    height = width * 9 // 16
    theta, phi = np.radians([theta, phi])
    ct, st, cp, sp = np.cos(theta), np.sin(theta), np.cos(phi), np.sin(phi)
    scale = .875*width/(length*cp+extent*sp)
    def section(i, n=1800, lift_factor=mag):
        t = i / (count - 1)
        e = 200000 - i * 1200
        x = np.linspace(0, length, n)
        z = model.lift(e, length-x)*lift_factor/1000
        xo = (x*cp + extent*t*sp)*scale
        yo = (x*sp - extent*t*cp)*st*scale
        return xo, yo, z*ct*scale, z
    # Register the unexaggerated control to exactly the same camera.
    reference = (section(i, 250, MAGNIFICATION) for i in range(count))
    bounds = np.array([np.min(y-z) for x,y,z,v in reference])
    oy = .474*height - .5*(bounds.min() + length*sp*st*scale)
    ox = width*.0625
    sx = width/1600
    xx = np.arange(width, dtype=np.float32)[None,:]/width
    yy = np.arange(height, dtype=np.float32)[:,None]/height
    def spot(x,y,a,b):
        return np.exp(-(((xx-x)/a)**2 + ((yy-y)/b)**2))[:,:,None]
    col = np.array([.0008,.0017,.0045], np.float32)
    canvas = col + spot(.4,.48,.34,.41)*np.array([.002,.010,.016],np.float32)
    canvas += spot(.24,.4,.14,.34)*np.array([.005,.001,.0008],np.float32)
    canvas += spot(.76,.40,.20,.30)*np.array([.003,.006,.010],np.float32)
    def render(refl):
        film = np.zeros_like(canvas)
        for i in range(count-1,-1,-1):
            t = i/(count-1)
            x,y,gap,h = section(i,max(1800,width))
            row = oy+y+(gap if refl else -gap)
            d = sx*(.88 if i==0 else .56 if i in [count-1, (count-1)*10//11] else .30)
            width_px = np.hypot(np.hypot(.42, t**2 * sx), d)
            margin = width_px*3.5
            start = int(np.floor(x[0]+ox-margin))
            stop = int(np.ceil(x[-1]+ox+margin))
            ix = np.arange(start,stop+1)
            ry, z = [np.interp(ix-ox,x,arr) for arr in (row,h)]
            face = np.interp(ix-ox,x,np.gradient(row,x))
            dif = ix-ox-np.clip(ix-ox,x[0],x[-1])
            ry += dif*face
            # Display lighting only. Neither pigment nor temperature is encoded.
            depth = z/14.
            phase = np.clip((ix-ox-extent*t*sp*scale)/(length*cp*scale), 0, 1)
            glint = np.exp(-((phase-.65-.32*t)/.11)**2)
            incidence = np.exp(-((face+.27)/.21)**2)
            edge = np.exp(-((1-phase)/.025)**2)
            bronze = np.array([1,.26,.05])
            gold = np.array([1,.6,.18])
            mint = np.array([.09,.76,.79])
            cool = np.array([.015,.195,.234])
            dim = np.exp(-((phase-.22-.4*t)/.24)**2)
            c = (cool*(.36+.6*dim[:,None]) + mint*.12*incidence[:,None]
                    + bronze*(.5*edge + .95*depth)[:,None]
                    + gold*(1.25*glint + 1.6*incidence*depth)[:,None])
            c *= (.11+.89*(1-t)**1.85)*(.2+1.8*phase[:,None]**.55)
            if i in [0, count-1, (count-1)*10//11]:
                c = c*2 + mint*.23
            c += np.array([1,.84,.46])*3*glint[:,None]**5
            c += np.array([.01,.36,.4])*.6*np.exp(-((phase[:,None]-.18)/.08)**2)
            c *= 1-.88*np.exp(-((phase[:,None]-.89)/.083)**2)
            c += np.array([1,.35,.066])*1.7*np.exp(-((phase[:,None]-.987)/.013)**2)
            if i==0:
                c = c*1.75 + np.array([.83,.47,.2])*.58
            if i==(count-1)*10//11:
                c = c*1.25
            # Splat a line with an analytically adjusted transverse width.
            alpha = np.sqrt(1+face**2)*d
            spread = width_px * np.sqrt(1+face**2)
            off = np.arange(-int(3.3*spread.max()+.99),int(3.3*spread.max()+.99)+1)
            iy = np.floor(ry).astype(int)[None,:]+off[:,None]
            valid = (iy>=0)&(iy<height)
            f = (alpha/spread)*np.exp(-.5*((iy-ry)/spread)**2)
            for side, sign in [(0,1), (-1,-1)]:
                sel = (slice(0, int(2*margin+5)) if side==0 else slice(-int(2*margin+5),None))
                dot = ix[sel]-ox-x[side]+(iy[:,sel]-row[side])*face[sel]
                f[:,sel] *= ndtr(sign*dot/spread[sel])
            ir,ic = iy[valid], np.broadcast_to(ix,iy.shape)[valid]
            film[ir,ic,:] = (film[ir,ic,:]*(1-f[valid,None]*.8) +
                             (f[:,:,None]*c[None,:,:])[valid])
        return film
    # A low intensity reflection on the virtual ground, followed by two scales of bloom.
    ref = render(True)
    canvas += blur(ref,(sx*9,sx*3,0))*.23*np.exp(-np.maximum(0,yy[:,:,None]-.48)*5)
    del ref
    core = render(False)
    canvas += core
    canvas += blur(core,(sx*2,sx*2,0))*.23
    small = core.reshape(height//4,4,width//4,4,3).mean(axis=(1,3))
    soft = blur(small,(sx*3.75,sx*3.75,0))
    for j in range(3):
        layer = Image.fromarray(soft[:,:,j]).resize((width,height),Image.Resampling.BILINEAR)
        canvas[:,:,j] += np.asarray(layer)*.23
    del core
    canvas = srgb(1-np.exp(-canvas))
    noise = np.random.default_rng(431).standard_normal((height,width,1),dtype=np.float32)
    out = np.uint8(np.clip(np.round(255*canvas+.75*noise), 0,255))
    return Image.fromarray(out)


if __name__ == "__main__":
    arg = argparse.ArgumentParser()
    arg.add_argument("--contact", type=Path, default=Path(__file__).resolve().parent/"reference",
                     help="folder containing pinned summary.csv and optionally regenerated profile.csv")
    arg.add_argument("out", type=Path)
    arg.add_argument("--width",type=int,default=3840)
    arg.add_argument("--check-profiles",action="store_true")
    arg.add_argument("--true-scale", action="store_true", help="same camera, 1:1 spatial axes")
    arg.add_argument("--table", type=Path, help="also save the 166 cases to a fresh CSV")
    args = arg.parse_args()
    if args.width < 320 or args.width % 64:
        arg.error("width must be a multiple of 64 and at least 320")
    if args.out.suffix.lower() != ".png" or args.out.exists():
        arg.error("choose an unused PNG destination")
    model = Shoulder(args.contact)
    audit(model, args.table)
    if args.check_profiles:
        model.check(args.contact)
    mag = 1 if args.true_scale else MAGNIFICATION
    im = draw(model, args.width, mag)
    meta = PngImagePlugin.PngInfo()
    meta.add(b"sRGB", b"\x00")
    with args.out.open("xb") as stream:
        im.save(stream, format="PNG", pnginfo=meta)
