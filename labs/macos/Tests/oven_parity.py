"""Compare examples/loaf.oven with the Java worker shipped in the application."""
import json
import subprocess
import sys


def equal(actual, expected, field):
    if actual != expected:
        raise AssertionError(f"{field} differs, Lab {actual!r}, CLI {expected!r}")


def compare(line, lab):
    item = line["specimen"]
    equal(lab["seconds"], line["oven"]["seconds"], "oven clock")
    equal(lab["sample"], "dough" if item else "oven", "specimen")
    if item is None:
        equal(lab["regions"], [], "empty regions")
        equal(lab["massG"], 0, "empty mass")
        return
    profile = item["profile"]
    region = lab["regions"][0]
    equal(lab["onPan"], line["location"] == "oven", "tray contact")
    equal(lab["foodSeconds"], profile["seconds"], "spatial clock")
    equal(lab["massG"], profile["massKg"] * 1000, "mass")
    equal(lab["residualJ"], profile["balance"]["residualJ"], "balance")
    equal(region["midC"], item["centerC"], "centre temperature")
    equal(region["depthMm"], profile["geometry"]["lengthM"] * 1000, "height")
    for face, key in (("surfaceAC", "low"), ("surfaceBC", "high")):
        equal(region[face], item[key]["temperatureC"], key)
    equal(len(region["cells"]), len(profile["cells"]), "grid")
    for index, cell in enumerate(profile["cells"]):
        measured = region["cells"][index]
        for key in ("temperatureC", "moisture"):
            equal(measured[key], cell["food"][key], f"cell {index} {key}")
        equal(measured["setFraction"], item["setFraction"][index], f"cell {index} setting")
        equal(measured["crust"], cell["structure"]["crust"], f"cell {index} crust")


def main(path, java, classpath):
    # One command per minute reproduces the GUI's accelerated batch size.
    actions = (["oven 210 22 35 1200 12"] + ["step 60"] * 2
               + ["bake 2743 45 26 40 300 .65 3600"] + ["step 60"] * 15
               + ["rest"] + ["step 60"] * 5)
    result = subprocess.run([java, "-Xmx128m", "-cp", classpath, "LabEngine"],
                            input="\n".join(actions + ["quit"]) + "\n",
                            check=True, stdout=subprocess.PIPE, encoding="utf-8", timeout=120)
    lab = [json.loads(line) for line in result.stdout.splitlines()]
    equal(len(lab), len(actions), "reply count")
    with open(path, encoding="utf-8") as stream:
        cli = [json.loads(line) for line in stream]
    indices = [2, 3, 8, 18, 24]
    equal(len(cli), len(indices), "inspection count")
    for line, index in zip(cli, indices):
        compare(line, lab[index])
    print("PASS oven CLI and Lab worker parity, five inspections including 160 cell comparisons")


if __name__ == "__main__":
    main(*sys.argv[1:])
