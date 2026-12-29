"""Compare numeric transcripts at printed precision. Execution times are excluded."""
from pathlib import Path
import sys

target = Path(sys.argv[1])
base = Path(__file__).parent/'reference'
for ref in sorted(base.rglob('*.csv')):
    relative = ref.relative_to(base)
    out = target/relative
    timed = ref.name.startswith('rejected-') or ref.name == 'sweep.csv'
    def rows(path):
        lines = path.read_text().splitlines()
        return [line.rsplit(',',1)[0] if timed else line for line in lines]
    if rows(out) != rows(ref):
        raise AssertionError(f'Disagreement in {relative}. Compare numerical records and runtime.')
    print(f'Confirmed {relative}')
