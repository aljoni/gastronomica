#!/bin/sh
# Usage: PY_NUMPY=/path/to/python sh extended.sh output-from-run
set -eu
dest=$(cd "$1" && pwd)
cd "$(dirname "$0")"
export OPENBLAS_NUM_THREADS=1
py=${PY_NUMPY:-python3}
test -e "$dest/record16.csv"
java -Djava.awt.headless=true -Xmx512m -cp "$dest/classes" org.gastronomica.research.Column 32 32 32 16 48 32 .8 "$dest/record32" > "$dest/record32.csv"
cmp volume/reference/n32_80.csv "$dest/record32.csv"
for n in 16 32
do
    "$py" -IB oracle/oracle.py "$dest/record$n" --n "$n" > "$dest/check$n.json"
done
"$py" -IB adaptive/test_adaptive.py
"$py" -IB adaptive/test_adaptive.py --records "$dest/record16" "$dest/record32"
java -Djava.awt.headless=true -Xmx512m -cp "$dest/classes" org.gastronomica.research.FourWellsCheck --check coupled/reference.csv
python3 -IB volume/ports.py "$dest/classes" > "$dest/ports.json"
cmp volume/ports.json "$dest/ports.json"
echo "PASS independent reconstruction, recording study, distributed sources and pressure sensitivity"
