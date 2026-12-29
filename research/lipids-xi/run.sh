#!/bin/sh
# Small offline repeat. Point at a fresh directory with 256 MiB free.
set -eu
mkdir "$1"
dest=$(cd "$1" && pwd)
cd "$(dirname "$0")"
python3 -B contact/study.py --check
python3 -B contact/instrument.py "$dest/Under-load.html"
python3 -IB mechanics/test_mechanics.py
python3 -IB column/test_column_amr.py
python3 -IB bundle.py "$dest"
python3 -IB -m zipfile -e "$dest/Lipids-XI.zip" "$dest/reader"
python3 -IB - "$dest" <<'PY'
from pathlib import Path
import hashlib,sys
d=Path(sys.argv[1])
for root in [d/'reader',Path('downloads')]:
    for row in (root/'SHA256SUMS').read_text().splitlines():
        sha,name=row.split('  ')
        if hashlib.sha256((root/name).read_bytes()).hexdigest()!=sha:raise ValueError(name)
PY
mkdir "$dest/classes"
javac --release 21 -Xlint:all -Werror -encoding UTF-8 -d "$dest/classes" "$dest"/reader/source/*.java
check(){
    class=$1
    shift
    java -Djava.awt.headless=true -Xmx512m -cp "$dest/classes" "org.gastronomica.research.$class" "$@"
}
(
cd "$dest/reader"
check VolumeViewCheck
check VolumeCheck "$dest/out"
for p in Return Valve
do
    check VolumeRun "$p-verified.gvol" "$dest/$p" 16
    cmp "$p-verified.gvol" "$dest/$p/Check.gvol"
    cmp "$dest/out/$p.csv" "$dest/$p/Both.csv"
done
check VolumePlate Return.gvol Turning.gcam 13 "$dest/Turn.png"
check VolumePlate Valve.gvol Release.gcam 8 "$dest/Valve.png"
)
javac --release 21 -encoding UTF-8 -cp "$dest/classes" -d "$dest/classes" volume/Sensitivity.java coupled/*.java
check FourWellsCheck
check Sensitivity > "$dest/uncertainty.csv"
cmp volume/uncertainty.csv "$dest/uncertainty.csv"
check Column 16 32 32 16 48 32 .8 "$dest/record16" > "$dest/record16.csv"
cmp volume/reference/n16_80.csv "$dest/record16.csv"
echo 'PASS clean replay, figures generated, sensitivity, confined mechanics and reduced column'
