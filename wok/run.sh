#!/bin/bash
# Run from anywhere. No graphics, Gradle or downloads required.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$1
mkdir "$out"
out=$(cd "$out" && pwd)
bash wok/build.sh "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -cp "$out/classes" -d "$out/classes" wok/Sensitivity.java
mkdir "$out/states" "$out/replay"
for name in still stir only toss centre fine time depth friction dry plane flat;do
    java -Xmx512m -cp "$out/classes" org.gastronomica.Trial "$name" "$out/states" > "$out/$name.log"
    java -Xmx512m -cp "$out/classes" org.gastronomica.Trial "$name" "$out/replay" "$out/states" > "$out/$name-replay.log"
    echo "Matched all four outputs for $name"
done
java -Xmx512m -cp "$out/classes" org.gastronomica.Sensitivity > "$out/refinement.csv"
python3 -B - "$out" <<'PY'
import hashlib,sys
from pathlib import Path
root=Path(sys.argv[1])
for line in Path('wok/expected/inputs.sha256').read_text().splitlines():
    expected,name=line.split()
    x=hashlib.sha256()
    with (root/'states'/name).open('rb') as f:
        for chunk in iter(lambda:f.read(1024*1024),b''):x.update(chunk)
    if x.hexdigest()!=expected:raise SystemExit("Reference difference in "+name)
if (root/'refinement.csv').read_bytes().replace(b'\r\n',b'\n')!=Path('wok/expected/refinement.csv').read_bytes().replace(b'\r\n',b'\n'):
    raise SystemExit("Refinement differs")
print('All trial and paired sensitivity references matched.')
PY
