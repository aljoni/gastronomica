"""Dimensioned checks of published aggregate assays. No kitchen constants or learned rates."""
import json
import math


# USDA Technical Bulletin 1137, field trial, pp. 16–19. Six unambiguous keyed
# rows in Tables 15 and 16. Yields (% frozen issue) and assays (% wet drippings)
# have DIFFERENT denominators. Decimal places reflect print, not precision.
ROASTS = [
    # cut / trim, drained input, cooked, drippings, scrapings, water, protein, fat
    ('inside-round/untrimmed', 94.5, 56.4, 10.1, .8, 25.3, 4.2, 64.8),
    ('inside-round/trimmed',   89.7, 54.2, 10.6, .6, 49.3, 5.3, 35.6),
    ('loin-strip/untrimmed',   92.6, 66.5, 13.0, 1.2, 45.4, 3.9, 48.2),
    ('loin-strip/trimmed',     82.3, 57.8, 12.9, 2.6, 54.8, 4.2, 38.8),
    ('blade-roll/untrimmed',   94.0, 68.2, 7.0, 1.1, 50.3, 5.0, 40.8),
    ('knuckle-round/untrimmed',93.2, 55.8, 17.3, .7, 79.2, 5.7, 11.0),
]


def audit(drained, meat, wet, scrap, water, protein, lipid):
    quantities = (drained, meat, wet, scrap, water, protein, lipid)
    if not all(0 <= x <= 100 for x in quantities) or drained == 0 or wet == 0:
        raise ValueError('Nonempty samples and finite nonnegative percentages required')
    # Unassigned terms include assay discrepancies. Never assign them to
    # evaporation, extra water, ash or oil without an observation.
    missing = drained - math.fsum([meat, wet, scrap])
    gap = 100 - math.fsum([water, lipid, protein])
    if missing < 0 or gap < 0:
        raise ValueError('Inconsistent means. Inspect source and units before using.')
    names = ['water', 'protein', 'extractable_fat', 'unassigned']
    amounts = {k: wet*f/100 for k,f in zip(names, [water, protein, lipid, gap])}
    err = math.fsum([*amounts.values(), meat, scrap, missing, -drained])
    if abs(err)>1e-12:
        raise ArithmeticError('Nested ledger does not close')
    # Lower and upper products assuming only nearest-0.1 percentage point
    # rounding of these two aggregate means. No distribution assumed.
    lo = max(wet-.05,0)*max(lipid-.05,0)/100
    hi = min(wet+.05,100)*min(lipid+.05,100)/100
    return dict(drained_g=drained, cooked_g=meat, net_loss_g=drained-meat,
                pan_drippings_g=wet, scrapings_g=scrap, other_unresolved_g=missing,
                assay_pct_wet=dict(water=water,protein=protein,extractable_fat=lipid),
                component_g=amounts, collected_fat_rounding_only_g=[lo,hi],
                closure_error_g=err)


def evidence():
    assays = {name:audit(*row) for name,*row in ROASTS}
    if len(assays)!=len(ROASTS):
        raise ArithmeticError('Duplicate key')
    a,b = [assays['inside-round/'+k] for k in ('untrimmed','trimmed')]
    if not (b['pan_drippings_g'] > a['pan_drippings_g'] and
            b['collected_fat_rounding_only_g'][1]<a['collected_fat_rounding_only_g'][0]):
        raise ArithmeticError('The ordering test failed')
    if not math.isclose(a['component_g']['extractable_fat'],6.5448,abs_tol=1e-12,rel_tol=0):
        raise ArithmeticError('Mass basis changed')
    # Pure-fat and pure-water limiting cases. An apparent missing mass alone
    # must never set the receiver composition.
    for f in (0,100):
        case=audit(100,65,10,0,100-f,0,f)
        if case['other_unresolved_g'] != 25 or case['component_g']['extractable_fat'] != f/10:
            raise ArithmeticError('Limit mismatch')
    for impossible in [(90,80,11,0,40,10,50), (80,50,10,0,40,20,45),
                       (75,55,10,0,25,5,math.nan)]:
        try:
            audit(*impossible)
        except ValueError:
            continue
        raise ArithmeticError('Guard failure')
    # B2. Different heating/cooling integrals are a warning about path closure.
    heat = math.fsum([4.69,1.44,57.35])
    cool = math.fsum([31.41,14.49])
    if abs(heat-63.48)>1e-12 or abs(cool-45.90)>1e-12:
        raise ArithmeticError('Review tallow scale')
    return dict(schema='bovine-assay/1', role='DERIVED', roast_reference='B13',
                basis='g per 100 g frozen issue, except labelled percentages and tallow energies',
                caveat='Products of printed means, not individual-run recovery. Unknown covariance and unassigned mass. No calibration.',
                roast_groups=assays, tallow_B2_J_per_g=dict(sum_melting_peaks=heat,
                sum_crystallisation_peaks=cool, difference_of_reported_integrals=heat-cool),
                standardised_physical_prediction=False)


if __name__ == '__main__':
    print(json.dumps(evidence(),sort_keys=True,indent=2,allow_nan=False))
