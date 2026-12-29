"""Reduce endpoint fields on the same 12 x 12 receiver. L1 includes mass differences."""
import sys, csv
from pathlib import Path

def read(p):
    header,row,low,high=p.read_text().splitlines()
    fields=dict(zip(header.split(','),row.split(',')))
    assert len(low.split())==len(high.split())==144
    return fields,[list(map(float,a.split())) for a in (low,high)]

def output(path):
    rows={k.stem:read(k) for k in sorted(path.glob('*.csv'))}
    assert len(rows)==27 and rows['n4'][1]==rows['m24'][1]==rows['dt1'][1]==rows['split4'][1]==rows['skin4'][1]
    for i,(name,(row,bins)) in enumerate(rows.items()):
        ref='n8' if name.startswith('n') else 'm96' if name.startswith('m') else 'dt8' if name.startswith('dt') else 'split16' if name.startswith('split') else name.replace('skin','n') if name.startswith('skin') else 'n4'
        row['reference']=ref
        for channel,origin in enumerate(('lower','upper')):
            values=rows[ref][1][channel]
            row[origin+'_L1']=sum(abs(x-y) for x,y in zip(bins[channel],values))/sum(values)
            assert abs(sum(bins[channel])-float(row[origin+'_origin_g'])*.001)<1e-12
        assert abs(float(row['total_error_J']))<1e-8
        if i==0:
            dest=csv.DictWriter(sys.stdout,fieldnames=list(row),lineterminator='\n')
            dest.writeheader()
        dest.writerow(row)

if __name__=='__main__':
    output(Path(sys.argv[1]))
