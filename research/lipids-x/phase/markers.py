"""Optional re-extraction. Requires Pillow and two original CC BY 3.0 article figures."""
import hashlib
from pathlib import Path
import sys
from PIL import Image

SHA = [
    "08e2a001ee669b0fe06325cb717299f8eb8f545939776e90a050746a2254e9d3",
    "118ee55322c6fe6ddee64f76a844d69e8bf1f026cabe95f593f551935645f036"
]


def extract(path, sha, label, left, right, bottom, top, minutes, pitch):
    if hashlib.sha256(path.read_bytes()).hexdigest()!=sha:
        raise ValueError("Changed graphic, recalibration required")
    with Image.open(path) as f:
        im=f.convert("L")
    for t in range(pitch, minutes+1, pitch):
        x=round(left+(right-left)*t/minutes)
        dark=[sum(im.getpixel((i,y)) < 120 for i in range(x-2,x+3))>=4
              for y in range(round(bottom)-15)]
        ends=[]
        for y, ink in enumerate(dark):
            if ink and (y==0 or not dark[y-1]):
                start=y
            if not ink and y>0 and dark[y-1] and y-start>=5:
                ends.append((start+y-1)/2)
        # Filled squares are below the two colder filled curves and above the
        # unfilled diamonds, except at crossings where unfilled marks still fail
        # the five-row threshold. All traces checked against original graphics.
        if not ends:
            raise ValueError("No marker")
        yield label, t, ends[-1], (bottom-ends[-1])*90/(bottom-top)


if __name__ == "__main__":
    print("fraction,t_min,y_px,SFC_pp")
    for panel,args in enumerate([("PS",69.5,634.,433.5,12.5,50,1),
                                 ("PO",61.,666.,432.5,11.5,80,2)]):
        for record in extract(Path(sys.argv[1+panel]), SHA[panel], *args):
            print("%s,%d,%.1f,%.6f" % record)
