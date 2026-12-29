"""Generate the standalone instrument from the published numerical references."""
import argparse
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent


def build():
    def data(name):
        return json.loads((HERE/(name+'.json')).read_text())
    faber = data('faber')
    content = dict(full=data('pva'),hold=data('hold'),
                   faber={k:{g:t['scores'] for g,t in faber[k].items()} for k in ('primary','native')})
    payload = json.dumps(content,separators=(',',':'),allow_nan=False).replace('<','\\u003c')
    return (HERE/'viewer.in').read_text(encoding='utf-8').replace('@@DATA@@',payload)


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('output',type=Path)
    with p.parse_args().output.open('x',encoding='utf-8') as f:
        f.write(build())
