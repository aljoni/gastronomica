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

    def fixture(self, *, move=False, hover=False, temp=96, wet=True, area=12000,
                hold=False, source="often", missing=False, valid=True, study="mince"):
        edit = self.folder / "edit.csv"
        write_csv(edit, "frame src tick send yaw x z",
                  [(n, source, 1.0 if hold else n / 60, 0.8, 0, 0, 0) for n in range(180)])
        for key in ("still", "pulse", "often"):
            values = []
            for j in range(31):
                if j == 21 and missing and key == "often":
                    continue
                active = move and key == "often" and 5 <= j <= 22
                water = 0.68 if wet else 0
                surface = temp if j or valid else float("nan")
                values.append([j / 10, 150, surface, water, 0.03 if wet else 0,
                               0, 8, area if j else 12000, 9, int(active),
                               9 * j - 125, 0, 5 if hover else 0, int(study=="egg")])
            write_csv(self.folder / f"{study}-{key}.csv", "t panC contactC moisture evapGps "
                      "dripGps moltenG contactMm2 speedMmS blade bx bz by egg", values)
        with TemporaryDirectory(dir=self.folder) as place:
            out = Path(place) / "dry.f32"
            sp.run([self.synth, study, edit, self.folder, out], check=True, capture_output=True)
            pcm = array.array("f", out.read_bytes())
        self.assertEqual(len(pcm), 180 * 800 * 2)
        self.assertLess(max(map(abs, pcm)), 1.0)
        self.assertEqual(tuple(pcm[:2])+tuple(pcm[-2:]), (0, 0, 0, 0))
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
        self.assertNotEqual(self.fixture(source="pair"), self.fixture(source="pair", move=True))

    def test_frying_requires_heat_and_water(self):
        # Delay the measurement past the initial DSP contact transient.
        def power(x):
            return math.fsum(a*a for a in x[96000:192000])
        active = power(self.fixture())
        self.assertGreater(active, 15 * power(self.fixture(temp=15)))
        self.assertGreater(active, 15 * power(self.fixture(wet=False)))
        self.assertGreater(active, 2 * power(self.fixture(area=3000)))

    def test_same_observations_same_audio(self):
        self.assertEqual(self.fixture(move=True), self.fixture(move=True, study="egg"))

    def test_reject_bad_recordings(self):
        for args in (dict(valid=False), dict(source="missing"), dict(missing=True)):
            with self.assertRaises(sp.CalledProcessError):
                self.fixture(**args)


if __name__ == "__main__":
    unittest.main()
