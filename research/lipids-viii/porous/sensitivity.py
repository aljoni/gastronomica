"""Secondary checks decided after the main fits. See README.md."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

import numpy as np
import cycles


def compare(left, right, path=''):
    """Verify all fields, including individual calibration-grid scores."""
    if isinstance(right, dict):
        if not isinstance(left, dict) or left.keys() != right.keys():
            raise ValueError('Keys differ ' + path)
        for key, value in right.items():
            compare(left[key], value, path + '/' + key)
    elif isinstance(right, list):
        if not isinstance(left, list) or len(left) != len(right):
            raise ValueError('Length differs ' + path)
        for i, value in enumerate(right):
            compare(left[i], value, path + '/' + str(i))
    elif type(right) is float:
        if not np.isclose(left, right, rtol=1e-8, atol=1e-8):
            raise ValueError(f'{path} differs by {left-right}')
    elif left != right:
        raise ValueError('Mismatch ' + path)


def chord_areas(r, stress):
    # Signed integral y dx with a straight closing chord, insensitive to constant preload.
    result = []
    for i, j in zip(r.boundaries[:-1], r.boundaries[1:]):
        if np.any((r.gaps >= i) & (r.gaps < j)):
            result.append(None)
            continue
        x, y = r.e[i:j+1], stress[i:j+1]
        result.append(np.sum(y * (np.roll(x, -1) - np.roll(x, 1))) / 2)
    return result


def omit(data, group):
    by_unit = {}
    for i, drop in enumerate(data[:3]):
        reduced = [r for j, r in enumerate(data[:3]) if i != j]
        result = {}
        for model in cycles.GRIDS:
            best, _ = cycles.fit(reduced, model)
            mse = [cycles.assess(r, model, best, c)['mse'] for r in data[3:] for c in range(3)]
            result[model] = dict(parameter=best['parameter'], withheld_Pa=np.sqrt(np.mean(mse)))
        by_unit[drop.specimen] = result
        print(group, 'omit', drop.specimen, 'withheld Pa',
              *(round(m['withheld_Pa'], 2) for m in result.values()))
    return by_unit


def calculate(z, primary, native, late):
    for obj, step, tare in [(primary, 24, False), (native, 1, False), (late, 24, True)]:
        if (obj['SHA256'], obj['stride'], obj['late_tare']) != (cycles.DIGEST, step, tare):
            raise ValueError('Unexpected numerical configuration')
    results = {}
    for group in cycles.GROUPS:
        info = primary['groups'][group]['info']
        traces = [cycles.read(z, name, 1) for name in sorted(v['file'] for v in info.values())]
        areas = {}
        for r in traces:
            scores = {'observed': chord_areas(r, r.y)}
            for model, v in native['groups'][group]['models'].items():
                s, _, _ = cycles.predict(r, model, v['fit'])
                scores[model] = chord_areas(r, s)
            areas[r.specimen] = scores
        data = [cycles.read(z, name, 24) for name in sorted(v['file'] for v in info.values())]
        tests = {}
        for key, variant in [('native', native), ('later_tare', late)]:
            tests[key] = {model: dict(parameter=v['fit']['parameter'],
                                      withheld_Pa=v['scores']['withheld']['mse_RMSE_Pa'])
                          for model, v in variant['groups'][group]['models'].items()}
        results[group] = dict(native_chord_area_J_m3=areas, variants=tests,
                              omit_one_fit_unit=omit(data, group))
    return dict(source=primary['source'], SHA256=cycles.DIGEST, groups=results)


def main():
    parser = argparse.ArgumentParser()
    for key in ('archive', 'primary', 'native', 'late', 'output'):
        parser.add_argument(key, type=Path)
    args = parser.parse_args()
    digest = hashlib.sha256()
    with args.archive.open('rb') as f:
        for block in iter(lambda: f.read(1048576), b''):
            digest.update(block)
    if digest.hexdigest() != cycles.DIGEST:
        parser.error('Source archive checksum mismatch')
    first = json.loads(args.primary.read_text())
    compare(first, json.loads(Path(__file__).with_name('cycles.json').read_text()))
    with ZipFile(args.archive) as z:
        results = calculate(z, first, json.loads(args.native.read_text()),
                            json.loads(args.late.read_text()))
    with args.output.open('x', encoding='utf-8') as f:
        json.dump(results, f, allow_nan=False, indent=2)
        f.write('\n')
    ref = Path(__file__).with_name('sensitivity.json')
    if ref.exists() and not ref.samefile(args.output):
        compare(results, json.loads(ref.read_text()))
        print('All primary and sensitivity fields match the references.')


if __name__ == '__main__':
    main()
