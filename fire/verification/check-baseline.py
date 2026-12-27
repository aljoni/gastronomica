"""Verify every original JUnit testcase still ran and passed after a fresh build."""
from pathlib import Path
import sys
import xml.etree.ElementTree as et

root = Path(sys.argv[1])
table = Path(__file__).with_name('baseline-cases.tsv')
baseline = {tuple(row.split('\t')[:3]) for row in table.read_text().splitlines()[1:]}
assert len(baseline) == 253, 'bad baseline catalogue'
current = set()
for module in ('core', 'cli'):
    results = root / 'engine' / module / 'build' / 'test-results' / 'test'
    for xml in sorted(results.glob('TEST-*.xml')):
        suite = et.parse(xml).getroot()
        if any(int(suite.get(k, '0')) for k in ('failures','errors','skipped')):
            raise SystemExit('Failed or skipped cases in ' + xml.name)
        for case in suite.findall('testcase'):
            current.add((module, case.get('classname'), case.get('name')))
missing = baseline - current
if missing:
    raise SystemExit('Missing original test cases: ' + repr(sorted(missing)))
print(f'{len(baseline)} baseline cases retained and passed, {len(current-baseline)} additional cases passed')
