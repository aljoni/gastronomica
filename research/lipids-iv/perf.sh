#!/bin/sh
# Measure end-to-end elapsed time and maximum RSS per fresh JVM on macOS.
set -eu
umask 077
classes=$1
root=$2
mkdir "$root"
for id in marbled marbled-fine marbled-finer; do
    for rep in 1 2 3; do
        /usr/bin/time -l java -Djava.awt.headless=true -Xmx192m -cp "$classes" QueueIV "$root/$id-$rep" terminal 10800 - "$id" > "$root/$id-$rep.log" 2>&1
        cmp "$root/$id-1/$id.bin" "$root/$id-$rep/$id.bin"
    done
done
mkdir "$root/replay"
/usr/bin/time -l java -Djava.awt.headless=true -Xmx320m -cp "$classes" TraceIV "$root/replay" > "$root/replay.log" 2>&1
python3 -IB - "$root" <<'PY'
import pathlib,sys,re,statistics
p=pathlib.Path(sys.argv[1])
print('run,wall_s,rss_MiB,batch_sim_s,throughput_x')
for id in ('marbled','marbled-fine','marbled-finer','replay'):
    times=[]
    for n in range(1,2 if id=='replay' else 4):
        key=id if id=='replay' else id+'-'+str(n)
        s=(p/(key+'.log')).read_text()
        dt=float(re.search(r'([.\d]+) real',s)[1])
        rss=int(re.search(r'(\d+)\s+maximum resident set size',s)[1])/2**20
        horizon=43200 if key=='replay' else 10800
        print(f'{key},{dt:.2f},{rss:.2f},{horizon},{horizon/dt:.2f}')
        times.append(dt)
PY
