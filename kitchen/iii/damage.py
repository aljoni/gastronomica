"""Challenge the independent auditor and offline viewer builder on damaged copies only."""
from pathlib import Path
import subprocess
import tempfile
import sys

HERE=Path(__file__).resolve().parent


def run(directory):
    tables={name:(directory/(name+'.csv')).read_text(encoding='utf-8').splitlines()
            for name in ('traces','fields','inputs')}
    for tool,table,key,change in (
        ('audit','traces','mass_kg','0.1'),('audit','traces','storage_J','0'),
        ('audit','traces','door','1'),('audit','inputs','gas_fraction','0.01'),
        ('audit','fields','pressure_Pa','101324'),('audit','fields','activity','0.1'),
        ('audit','fields','moisture','nan'),('audit','fields','elastic_J','1'),
        ('audit','fields','support','1'),('audit','traces',None,'short'),
        ('audit','fields',None,'extra'),('viewer','fields',None,'short'),
        ('viewer','fields',None,'gap'),('viewer','traces',None,'extra'),
        ('viewer','traces','air_C','NaN'),('viewer','traces','depth_m','0.001'),
        ('viewer','traces',None,'short'),('viewer','inputs',None,'gap')):
        with tempfile.TemporaryDirectory() as tmp:
            d=Path(tmp)
            for name,original in tables.items():
                rows=original.copy()
                if name==table:
                    if key:
                        row=rows[1].split(',')
                        row[rows[0].split(',').index(key)]=change
                        rows[1]=','.join(row)
                    elif change=='extra':
                        rows.append(rows[-1])
                    else:
                        rows.pop(1 if change=='gap' else -1)
                (d/(name+'.csv')).write_bytes(('\n'.join(rows)+'\n').encode())
            if tool=='audit':
                (d/'audit.txt').write_bytes((directory/'audit.txt').read_bytes())
            result=subprocess.run([sys.executable,'-EB',HERE/(tool+'.py'),d],capture_output=True)
            if (result.returncode==0 or (d/'Inspector.html').exists()
                or (tool=='audit' and (d/'audit.txt').read_bytes().startswith(b'PASS'))):
                raise ValueError((tool,table,key,change))
            print('Rejected',tool,table,key or change)


if __name__=='__main__':
    run(Path(sys.argv[1]))
