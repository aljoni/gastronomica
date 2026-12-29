"""Independent readback of the laboratory’s exported extensive ledgers."""
import csv,math,json,sys
from pathlib import Path
if not __debug__:raise ValueError("require assertions")
out=Path(sys.argv[1])
record={}
for key in ['1_4_split','2_2_split','2_4_split','3_4_split','2_2_flat','warm_split','warm_flat','warm_1_4','warm_2_4','warm_3_4']:
    with (out/(key+'.csv')).open() as f:rows=list(csv.DictReader(f))
    assert len(rows)==122
    start=20 if key.startswith('warm') else 10
    record[key]={}
    for idx,name in enumerate(('AMF','AMF41')):
        seq=rows[61*idx:61*(idx+1)]
        initial=seq[0]
        m=917*.048*.032*.016
        for i,row in enumerate(seq):
            assert row['sample']==name and float(row['s'])==10*i
            assert int(row['start_C'])==start and int(row['bath_C'])==34
            numeric=key.replace('warm_split','2_2_split').replace('warm_flat','2_2_flat')
            if numeric.startswith('warm_'):numeric=numeric[5:]+'_split'
            assert row['scale']+'_'+row['rate']+'_'+('flat' if row['flat']=='true' else 'split')==numeric
            assert abs(float(row['solid_g'])+float(row['liquid_g'])-m*1000)<1e-9
            assert abs((float(row['mean_C'])-start)*2000*m+float(row['excess_J'])-float(initial['excess_J'])-float(row['bath_J']))<1e-7
            assert 0<float(row['max_cfl'])<=1 and start-1e-10<=float(row['min_C'])<=float(row['max_C'])<=34+1e-10
            assert abs(float(row['residual_J']))<1e-7 and abs(float(row['residual_kg']))<1e-12
            assert all(float(row[k])>=0 for k in ('solid_g','liquid_g'))
        assert math.isclose(float(initial['solid_g']),m*1000*([.424,.6799] if start==10 else [.1389,.4436])[idx],abs_tol=1e-10)
        record[key][name]={k:round(float(seq[-1][k]),7) for k in ('mean_C','max_C','solid_g','bath_J')}
for name in ('AMF','AMF41'):
    for metric in ('mean_C','max_C','solid_g','bath_J'):
        v=[record[k][name][metric] for k in ('1_4_split','2_4_split','3_4_split')]
        assert abs(v[2]-v[1])<abs(v[1]-v[0])
for k,d in record.items():
    assert (d['AMF']['mean_C']>d['AMF41']['mean_C']) == k.startswith('warm')
    assert d['AMF']['solid_g']<d['AMF41']['solid_g']
print(json.dumps(record,indent=2))
