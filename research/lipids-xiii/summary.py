"""Reduce full time series to the last complete observation per arm."""
from pathlib import Path
import csv, sys
base = Path(sys.argv[1])
writer = csv.writer(sys.stdout, lineterminator='\n')
columns = None
for kind in ('series','long','mesh','time','tray'):
    paths = sorted((base/kind).glob('*.csv'))
    if not paths:
        raise ValueError('missing '+kind)
    for path in paths:
        with path.open(newline='') as stream:
            reader=csv.reader(stream)
            header=next(reader)
            if columns is None:
                columns=header
                writer.writerow(['study']+columns)
            if columns!=header:
                raise ValueError('unexpected columns')
            t=-1.
            last=None
            for row in reader:
                if len(row)!=len(header) or not float(row[1])>t:
                    raise ValueError(path)
                t=float(row[1])
                last=row
            if t!={'series':720,'long':3000}.get(kind,300):
                raise ValueError('incomplete history')
            writer.writerow([kind]+last)
