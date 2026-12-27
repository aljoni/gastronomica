"""Exercise isolated controls with synthetic fixtures, never with scientific evidence."""
import array
import csv
import math
from pathlib import Path
import subprocess as sp
from tempfile import TemporaryDirectory
import unittest

from finish import compile_synth


def write_csv(path, header, rows):
    with path.open("w", newline="") as f:
        out = csv.writer(f, lineterminator="\n")
        out.writerow(header.split())
        out.writerows(rows)


class StereoTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = TemporaryDirectory(prefix="spatula-")
        cls.addClassCleanup(cls.temp.cleanup)
        cls.folder = Path(cls.temp.name)
        cls.synth = cls.folder / "synth"
        compile_synth(cls.synth)

    def fixture(self, *, move=False, hover=False, temp=186, wet=True, area=1.0,
                hold=False, source="toss", missing=False, valid=True, vessel=False, oil=False,
                out_of_range=False):
        edit = self.folder / "edit.csv"
        write_csv(edit, "frame shot src tick send yaw x z",
                  [(n, "take", source, 6 if out_of_range else 1.0 if hold else n/60, 0.8, 0, 0, 0)
                   for n in range(180)])
        for key in ("still","stir","toss"):
            values=[]
            for j in range(181):
                if j==21 and missing and key=="toss":continue
                active=move and key=="toss" and 30<=j<=132
                pan=temp if j or valid else float("nan")
                motion=30*math.sin(j*.31)
                values.append([j/60,pan,140,100 if wet else 0,1,0.030 if wet else 0,
                               9 if oil else 0,60+motion if oil else 0,area,1.5*j,950,
                               0,motion if vessel else 0,0,0,int(active),1.8*j-125,0,
                               5 if hover else 0])
            write_csv(self.folder/f"{key}.csv", "t steelC massG waterG loaded evap oilG oilRadius "
                "contact travel powerW air tx ty pitch blade bx bz lift",values)
        with TemporaryDirectory(dir=self.folder) as place:
            out=Path(place)/"dry.f32"
            sp.run([self.synth,edit,self.folder,out],check=True,capture_output=True)
            pcm=array.array("f",out.read_bytes())
        self.assertEqual(len(pcm),180*800*2)
        self.assertLess(max(map(abs,pcm)),1.0)
        self.assertEqual(tuple(pcm[:2])+tuple(pcm[-2:]),(0,0,0,0))
        return pcm

    def test_repeatable_stereo(self):
        first = self.fixture(move=True)
        self.assertEqual(first, self.fixture(move=True))
        self.assertNotEqual(first[0::2], first[1::2])

    def test_scrape_requires_moving_blade_on_surface(self):
        still = self.fixture()
        self.assertNotEqual(still, self.fixture(move=True))
        self.assertEqual(still, self.fixture(move=True, hover=True))
        self.assertEqual(self.fixture(hold=True), self.fixture(move=True, hold=True))
        self.assertEqual(self.fixture(source="still"), self.fixture(move=True, source="still"))
        self.assertNotEqual(self.fixture(source="still|toss"), self.fixture(source="still|toss", move=True))

    def test_frying_requires_heat_and_water(self):
        # Delay the measurement past the initial DSP contact transient.
        def power(x):
            return math.fsum(a*a for a in x[96000:192000])
        active = power(self.fixture())
        self.assertGreater(active, 15 * power(self.fixture(temp=15)))
        self.assertGreater(active, 15 * power(self.fixture(wet=False)))
        self.assertGreater(active, 2 * power(self.fixture(area=0.25)))

    def test_moving_vessel_and_oil(self):
        self.assertNotEqual(self.fixture(),self.fixture(vessel=True))
        self.assertEqual(self.fixture(hold=True),self.fixture(vessel=True,hold=True))
        self.assertNotEqual(self.fixture(),self.fixture(oil=True))
        self.assertNotEqual(self.fixture(source="still|stir"),self.fixture(source="stir|still"))

    def test_reject_bad_recordings(self):
        for args in (dict(valid=False), dict(source="missing"), dict(missing=True),dict(out_of_range=True),dict(area=1.01)):
            with self.assertRaises(sp.CalledProcessError):
                self.fixture(**args)


if __name__ == "__main__":
    unittest.main()
