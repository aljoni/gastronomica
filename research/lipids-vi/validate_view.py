"""Check recorded field domains and material balances without a renderer."""
import json, math, sys
from pathlib import Path

CASES = ('moving', 'fixed', 'ramp', 'cap', 'base', 'restricted')
FIELDS = 'T alpha pressure Wr Wm Lr Lm Wtag Ltag Wout Lout'.split()
SUMMARY = ('centre plate air water lipid Wtag Ltag Wwest Lwest Weast Least '
           'Wwtag Lwtag Wetag Letag pWest pEast wellWest wellEast '
           'J area_cm2 work_J elastic_J loss_J density void_min').split()
SHAPE = [12, 8, 8]
SECONDS = range(0, 10801, 300)


def require(condition, context):
    if not condition:
        raise ValueError('Invalid Lipids VI record at ' + context)


def finite(values):
    return all(type(v) in (int, float) and math.isfinite(v) for v in values)


def validate(study):
    require(study['shape'] == SHAPE and study['pitch_mm'] == 10, 'grid geometry')
    require(study['fields'] == FIELDS, 'field order')
    cases = study['cases']
    require(tuple(c['id'] for c in cases) == CASES, 'cases or order')
    for case in cases:
        name = case['id']
        require(isinstance(case['title'], str) and case['title'].strip(), name + ' title')
        require([f['s'] for f in case['frames']] == list(SECONDS), name + ' times')
        previous = None
        for frame in case['frames']:
            where = name + ' at ' + str(frame['s']) + ' s'
            s, grid = frame['summary'], frame['grid']
            require(set(s) == set(SUMMARY) and finite(s.values()), where + ' summary')
            require(min(s[k] for k in SUMMARY[3:] if k != 'work_J') >= 0,
                    where + ' inventory')
            require(s['J'] > 0 and abs(s['area_cm2'] - 96 * s['J']) < 1e-8,
                    where + ' volume and footprint')
            require(abs(s['elastic_J'] + s['loss_J'] - s['work_J']) < 1e-9,
                    where + ' work balance')
            if not previous or name == 'fixed':
                require(abs(s['J'] - 1) < 1e-12, where + ' reference')
            for phase, fluid in [('W', 'water'), ('L', 'lipid')]:
                west, east = s[phase + 'west'], s[phase + 'east']
                wt, et = s[phase + 'wtag'], s[phase + 'etag']
                require(abs(west + east - s[fluid]) <= 1e-4 and
                        abs(wt + et - s[phase + 'tag']) <= 1e-4 and
                        wt <= west + 1e-4 and et <= east + 1e-4, where + ' ' + fluid)
            require(len(grid) == math.prod(SHAPE), where + ' cell count')
            for i, row in enumerate(grid):
                require(len(row) == len(FIELDS) and finite(row) and
                        55 - 1e-8 <= row[0] <= 90 + 1e-8 and
                        0 <= row[1] <= 1 and row[2] >= 0 and min(row[3:9]) >= 0 and
                        (previous is None or previous['grid'][i][1] <= row[1]) and
                        row[7] <= row[3] + row[4] + 1e-4 and
                        row[8] <= row[5] + row[6] + 1e-4 and
                        (frame['s'] or row[-2:] == [0, 0]), where + ' cell ' + str(i))
            centre = math.fsum(grid[x + 12 * (y + 8 * z)][0] for z in (3, 4)
                               for y in (3, 4) for x in (5, 6)) / 8
            require(abs(centre - s['centre']) <= 1e-4, where + ' centre temperature')
            mass = (math.fsum(sum(row[3:7]) for row in grid) / 1000 +
                    s['wellWest'] + s['wellEast'] + s['water'] + s['lipid'])
            if previous is None:
                initial_mass = mass
            # Cell volume is initially 1 mL. Initial composition and dry mass are
            # attached to the material coordinates, including the two layer cases.
            opening = case['frames'][0]['grid']
            def void(i):
                dry = 900 - sum(opening[i][3:7])  # mg in this reference element
                water = grid[i][3] + grid[i][4]
                lipid = grid[i][5] + grid[i][6]
                return 1 - (dry / 1350 + water / 1000 + lipid / 900) / s['J']
            require(abs(s['void_min'] - min(map(void, range(len(grid))))) < 1e-10,
                    where + ' minimum void')
            dry_g = 139.28544
            current_g = math.fsum(sum(row[3:7]) for row in grid) / 1000 + dry_g
            require(s['void_min'] <= 1 and
                    abs(s['density'] * .768 * s['J'] - current_g) < 1e-4,
                    where + ' bulk density')
            require(abs(initial_mass - 551.91456) < 1e-4, where + ' opening liquid')
            require(abs(mass - initial_mass) <= 1e-4, where + ' combined liquid mass')
            previous = frame


if __name__ == '__main__':
    validate(json.loads(Path(sys.argv[1]).read_bytes()))
