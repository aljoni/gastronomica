"""Local single-user branch lab. JDK 21 and Python 3.9+. No uploads or files served from disk."""
import argparse
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
from pathlib import Path
import subprocess
import tempfile
import sys

HERE=Path(__file__).resolve().parent
CORE=HERE.parents[1]/'engine/core/src/main/java/org/gastronomica/ConfinedColumn.java'
SLOT='<div id="branch"></div>'
CONTROL="""<div id="branch" style="padding:12px 16px;background:#18343a;color:#f1f9fa;border-radius:10px">
<strong>Branch Lab · new calculation</strong>
<label>Outlet after playhead, % of base <input id="factor" type="number" step="1" min="0" max="400" value="10" style="width:5.5em"></label>
<button id="solve" type="button">Recompute B</button>
<span id="branchStatus" role="status">Uses A = base, at the selected 5 s record. Zero seals the outlet. Parent preserved.</span>
</div>"""
SCRIPT="""<script>
document.getElementById('solve').addEventListener('click', async function(){
 const t=Number(document.getElementById('time').value), input=document.getElementById('factor');
 const percent=input.valueAsNumber, label=document.getElementById('branchStatus');
 if(t>=360 || !Number.isInteger(t) || t%5 || !input.checkValidity() || !Number.isInteger(percent)){
   label.textContent='Choose 0–355 s and a whole percentage from 0 to 400.';return;
 }
 window.setFrame(t);this.disabled=true;label.textContent='Recomputing from the base checkpoint…';
 try{
   const response=await fetch('/branch',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({t,percent})});
   if(!response.ok)throw Error('rejected');
   const d=await response.json();
   window.installBranch(d.frames,'Outlet '+percent+'% after '+t+' s');
   window.setFrame(t);label.textContent='B recomputed · '+percent+'% after '+t+' s. Seek forward to compare. Export before replacing B.';
 }catch(e){label.textContent='Branch failed. Check the Lab console.';}
 finally{this.disabled=false;}
});
</script>"""

def build(root):
    classes=root/'Classes'
    classes.mkdir()
    subprocess.run(['javac','-encoding','UTF-8','--release','21','-d',str(classes),str(CORE),str(HERE/'Column.java')],check=True)
    def java(*args):
        subprocess.run(['java','-Xmx128m','-XX:-UsePerfData','-cp',str(classes),'Column',*map(str,args)],check=True,timeout=60)
    for name in 'base restricted sealed drained fixed constant layered scaled calibrated linear stiff flat lessPore narrow'.split():
        java(name,32,.25,root/name)
    page=root/'viewer.html'
    subprocess.run([sys.executable,'-IB',str(HERE/'viewer.py'),str(root),str(page)],check=True)
    text=page.read_text(encoding='utf-8')
    if text.count(SLOT)!=1 or '</html>' not in text: raise RuntimeError('viewer mismatch')
    page=text.replace(SLOT,CONTROL).replace('</html>',SCRIPT+'</html>').encode()
    def frames(path):
        return [json.loads(row) for row in (path/'frames.jsonl').read_bytes().splitlines()]
    parent=frames(root/'base')
    def branch(t,percent):
        with tempfile.TemporaryDirectory(dir=root) as fresh:
            dest=Path(fresh)/'child'
            java('resume',root/'base'/f'{t}.col',percent,dest)
            result=parent[:t//5+1]+frames(dest)
            if [row['t'] for row in result]!=list(range(0,361,5)):
                raise ValueError('invalid branch times')
            return json.dumps(dict(frames=result),allow_nan=False).encode()
    return page,branch

def serve(port,tmp):
    with tempfile.TemporaryDirectory(dir=tmp) as work:
        page,branch=build(Path(work))
        class Handler(BaseHTTPRequestHandler):
            def setup(self):
                super().setup()
                self.connection.settimeout(5)
            def reply(self,content,mime):
                self.send_response(200)
                for key,val in [('Content-Type',mime),('Content-Length',str(len(content))),
                             ('Cache-Control','no-store'),('X-Content-Type-Options','nosniff'),
                             ('Content-Security-Policy',"default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; img-src data: blob:; base-uri 'none'; frame-ancestors 'none'")]:
                    self.send_header(key,val)
                self.end_headers()
                self.wfile.write(content)
            def do_GET(self):
                if self.path!='/' or self.headers.get_all('Host')!=[host]:
                    return self.send_error(404)
                self.reply(page,'text/html; charset=utf-8')
            def do_POST(self):
                if (self.path!='/branch' or self.headers.get_all('Host')!=[host] or
                    self.headers.get_all('Origin')!=[url] or self.headers.get_all('Content-Type')!=['application/json']
                    or self.headers.get('Transfer-Encoding') is not None):
                    return self.send_error(403)
                try:
                    size,=self.headers.get_all('Content-Length',[])
                    if not 0<int(size)<=96: raise ValueError()
                    req=json.loads(self.rfile.read(int(size)))
                    if type(req)!=dict or set(req)!={'t','percent'} or any(type(i)!=int for i in req.values()):
                        raise ValueError()
                    t,p=req['t'],req['percent']
                    if not (0<=t<360 and t%5==0 and 0<=p<=400): raise ValueError()
                    data=branch(t,p)
                except (ValueError,subprocess.SubprocessError):
                    return self.send_error(400)
                self.reply(data,'application/json')
        with HTTPServer(('127.0.0.1',port),Handler) as server:
            host='127.0.0.1:'+str(server.server_port)
            url='http://'+host
            print(url+'/',flush=True)
            try:server.serve_forever()
            except KeyboardInterrupt:pass

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--port',type=int,default=0)
    parser.add_argument('--tmp',type=Path)
    options=parser.parse_args()
    serve(options.port,options.tmp)
