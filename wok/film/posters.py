"""Alternative covers. Reuse source timing and camera of the corresponding shot."""
import csv,sys
from pathlib import Path
folder=Path(sys.argv[1])
edit=list(csv.reader((folder/'edit.csv').open()))
with open(folder/'posters.csv','w') as out:
    w=csv.writer(out,lineterminator='\n')
    w.writerow(edit[0])
    for i,frame in enumerate([1740,2062,2925,3416,3510,4320]):
        row=edit[1+frame]
        row[0:4]=[i,'thumb',0,6]
        row[18:25]=['thumb',1,.80,.5,1,.05,.66]
        w.writerow(row)
