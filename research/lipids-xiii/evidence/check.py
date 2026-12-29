"""Check the CC BY scan contrast and manufactured fixtures for the local readers."""
from io import StringIO
import math
from pathlib import Path
import runpy
import unittest


def read_script(name):
    return runpy.run_path(str(Path(__file__).with_name(name + ".py")))


class TestComparisons(unittest.TestCase):
    def test_milk_fat(self):
        with Path(__file__).with_name("temper.csv").open(encoding="utf-8") as f:
            result = read_script("compare")["temper"](f)
        self.assertAlmostEqual(result["C_minus_B_pp"][15], 11.2)
        self.assertAlmostEqual(result["SE_limits_pp"][15][1], 13.5/math.sqrt(40))
        self.assertAlmostEqual(result["unchanged"]["RMSE"], 4.86877808079)
        self.assertAlmostEqual(result["offset"]["RMSE"], 7.64362479456)

    def test_log_scale(self):
        test = read_script("compare")["penetration"]
        csv = "cycle,y_px\n0,982\n1,982\n2,982\n3,982\n4,91\n"
        r = test(StringIO(csv))
        self.assertAlmostEqual(r["delta_N"], 198)
        self.assertAlmostEqual(r["unchanged"]["RMSE"], 198/math.sqrt(3))
        with self.assertRaises(ValueError):
            test(StringIO(csv.replace("2,982", "2,nan")))

    def test_analytic_limit(self):
        bound = read_script("delay")["max_delay"]
        self.assertEqual(bound(1, 0), 1.0)
        self.assertAlmostEqual(bound(1, 1), 0.25)
        for wait in [0.01, 1, 7, 100]:
            estimate = max((1-i/5000)*(i/5000)**wait for i in range(1, 5001))
            self.assertAlmostEqual(estimate, bound(1, wait), delta=1e-6)
        with self.assertRaises(ValueError):
            bound(1, -1)

    def test_mechanical(self):
        hours = [8, 15, 25, 5, 8, 19]
        src = "duration_h,creep,unload\n"+"".join(f"{h},12,6\n" for h in hours)
        r = read_script("compare")["recovery"](StringIO(src))
        self.assertEqual(r["median_ratio"], 0.5)
        self.assertAlmostEqual(r["equality_decades"]["RMSE"], math.log10(2))
        src = "duration_h,creep,se_creep,unload,se_unload,Jd,se_Jd\n"
        data = "".join(f"{h},12,0,6,0,24,0\n" for h in hours)
        check = read_script("delay")["diagnose"]
        out = check(StringIO(src+data), 0)
        self.assertEqual([v["above_upper"] for v in out], [h > 8 for h in hours])
        self.assertEqual(out[0]["required_fraction"], 1)
        with self.assertRaises(ValueError):
            check(StringIO(src+data.replace("24,0", "24,24")), 0)

    def test_rework(self):
        u = read_script("rework")["assess"]
        src = "id,original,worked\na,2,8\nb,5,5\nc,3,6\nd,2,4\n"
        self.assertAlmostEqual(u(StringIO(src))["scaled"]["RMSE_decades"], 0)
        with self.assertRaises(ValueError):
            u(StringIO(src.replace("d,", "b,")))

    def test_mould(self):
        m = read_script("mould")
        src = "oil_pct,x_fast,y_fast,x_slow,y_slow,se_fast_px,se_slow_px\n"
        rows = "0,900,200,900,200,1,2\n10,700,400,700,400,,\n20,500,600,500,600,,\n"
        for panel in ["stress", "strain"]:
            out = m["compare"](panel, StringIO(src+rows))
            self.assertAlmostEqual(out["slow_to_fast"]["linear"]["rmse"], 0)
            self.assertEqual(out["fast_to_slow"]["outside"], 0)
            self.assertLess(out["AMF_difference"]["both"][0], 0)
            self.assertGreater(out["AMF_difference"]["both"][1], 0)
        bad = m["assess"]([1, 2, 3], [1, 2, 3], [-1, 2, 4], [1, 2, 3])
        self.assertEqual(bad["linear"]["negative"], 1)
        self.assertEqual(bad["outside"], 2)
        with self.assertRaises(ValueError):
            m["compare"]("stress", StringIO(src+rows.replace("900", "nan")))


if __name__ == "__main__":
    unittest.main()
