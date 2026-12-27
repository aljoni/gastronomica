"""A deliberately out-of-sample transfer check, not a fit to the published measurements."""
from math import log,exp
import csv,sys
# Whole-egg Table 1 fits sampled and divided to obtain dimensionless ratios.
# © 2026 Berkay Berk, Şelale Öncü Glaue and Sevcan Ünlütürk.
# https://doi.org/10.17113/ftb.64.02.26.9220 • CC BY 4.0 • https://creativecommons.org/licenses/by/4.0/
# Keep the source and adaptation notice in Frequency-data.md with the derived data.
def ratio(w):
    return .036*w**.277/(.017*w**.18)
def maxwell(w,half):
    return w*half/log(2)
if __name__=='__main__':
    out=csv.writer(sys.stdout,lineterminator='\n')
    out.writerow('omegaRadS referenceFitStorageOverLoss slowToRelax nominal fastToRelax requiredSingleHalfS'.split())
    for w in (.1,.2,.5,1,2,5,10):
        out.writerow([w,ratio(w),maxwell(w,3),maxwell(w,1.5),maxwell(w,.75),log(2)*ratio(w)/w])
    if not(maxwell(.1,3)<1<ratio(.1) and maxwell(10,.75)>ratio(10)>1):
        raise ArithmeticError('Revisit the single-mode interpretation')
