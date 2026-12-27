"""Mutation checks for the independent inventory audit.

Run python3 -B lasagne/test_inventory.py RUNS/reference RUNS/variants/wait
with completed default and positive-wait studies. The source folders are read-only.
"""
import csv
import hashlib
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

from audit import config, verify_manifest
from inventory import additions, study


class Schedules(unittest.TestCase):
    def test_non_default_entries(self):
        p = dict(flourG=56.5, eggG=131., doses=4.)
        events = additions(p)
        self.assertEqual(sorted(events['white']), [0, 90, 210, 247, 285, 322])
        self.assertEqual(events['white'][90][0], .0565)
        self.assertEqual(events['white'][247][0], .125)
        self.assertEqual(events['pasta'][15][0], .131)


class Inventory(unittest.TestCase):
    reference = held = None

    @classmethod
    def setUpClass(cls):
        if cls.reference is None:
            raise unittest.SkipTest('Supply reference and wait directories as script arguments')
        for folder in (cls.reference, cls.held):
            if len(list(study(folder))) != 2:
                raise ValueError('Both oven conditions are required')
        if config(cls.held)['wait'] <= 0:
            raise ValueError('The second recording needs a positive wait')

    def reject(self, filename, mutate, error, *, hold=False):
        """Duplicate only files on the verified allowlist. Rehash so semantic checks must fail."""
        source = self.held if hold else self.reference
        self.assertEqual(verify_manifest(source), 19)
        with tempfile.TemporaryDirectory(prefix='inventory-mutation-') as tmp:
            copy = Path(tmp)
            lines = (source/'SHA256SUMS').read_text().splitlines()
            for line in lines:
                name = line[66:]
                self.assertEqual(Path(name).name, name)
                shutil.copyfile(source/name, copy/name)
            changed = copy/filename
            if filename.endswith('.csv'):
                with changed.open(newline='') as f:
                    reader = csv.DictReader(f)
                    data = list(reader)
                mutate(data)
                with changed.open('w', newline='') as f:
                    writer = csv.DictWriter(f, fieldnames=reader.fieldnames, lineterminator='\n')
                    writer.writeheader()
                    writer.writerows(data)
            else:
                changed.write_bytes(mutate(changed.read_bytes()))
            digest = hashlib.sha256(changed.read_bytes()).hexdigest()
            current = ''.join((digest + line[64:] if line[66:] == filename else line) + '\n' for line in lines)
            (copy/'SHA256SUMS').write_bytes(current.encode('ascii'))
            self.assertEqual(verify_manifest(copy), 19)
            with self.assertRaisesRegex(ValueError, error):
                list(study(copy))

    def test_staggered_mass(self):
        # Alter the timing of one dose without changing the final inlet or row mass residual.
        def late(data):
            for key in ('kg', 'inputKg'):
                data[210][key] = float(data[210][key]) - .010
        self.reject('white.csv', late, 'white addition mass at 210 s')

    def test_ingredient_enthalpy_not_burner_power(self):
        def swap(data):
            for row in data[90:]:
                row['inputJ'] = float(row['inputJ']) + 30
                row['heatJ'] = float(row['heatJ']) - 30
        self.reject('ragu.csv', swap, 'ragu addition energy at 90 s')

    def test_redistribution_preserves_total(self):
        for material in ('ragu', 'white', 'cheese', 'pasta'):
            def rearrange(data):
                a, b = [row for row in data if row['kind'] == material][:2]
                for row, delta in ((a, .001), (b, -.001)):
                    mass = float(row['kg'])
                    for key in ('waterKg', 'fatKg'):
                        row[key] = float(row[key]) * (mass + delta) / mass
                    row['kg'] = mass + delta
            with self.subTest(material=material):
                expected = 'sheet0 transfer mass' if material == 'pasta' else material + ' portion mass'
                self.reject('transfer.csv', rearrange, expected)

    def test_energy_redistributed_between_sheets(self):
        def swap(data):
            for row, delta in zip(data[:2], (10, -10)):
                row['enthalpyJ'] = float(row['enthalpyJ']) + delta
        self.reject('cuts.csv', swap, 'sheet0 cut energy')

    def test_non_initial_held_portion(self):
        def drift(data):
            last = [row for row in data if row['kind'] == 'white'][-1]
            last['tempC'] = float(last['tempC']) + .1
        self.reject('transfer.csv', drift, 'white preassembly cooling', hold=True)

    def test_bulk_magic_and_internal_crc(self):
        self.reject('trim.gmst', lambda b: b'GMST'+b[4:], 'trim expected GAST v1')
        self.reject('trim.gmst', lambda b: b[:-1]+bytes([b[-1]^1]), 'trim checkpoint CRC')


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('Pass the full reference and a positive-wait recording directory')
    Inventory.reference, Inventory.held = map(Path, sys.argv[1:])
    unittest.main(argv=sys.argv[:1])
