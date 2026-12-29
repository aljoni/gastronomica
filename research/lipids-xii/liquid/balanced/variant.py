"""Build a diagnostic variant in a new scratch source file, never in place."""
from pathlib import Path
import sys

source=Path(sys.argv[1]).read_text(encoding="utf-8")
out=Path(sys.argv[2])
if out.exists():
    raise FileExistsError(out)

def swap(before,after):
    global source
    if source.count(before)!=1:
        raise ValueError(before)
    source=source.replace(before,after)

# Group operators by direction so reversing their neighbours commutes with arithmetic.
swap('face[0][c]-face[0][c+1]+face[1][c]-face[1][c+sy]+face[2][c]-face[2][c+sz]',
     '(face[0][c]-face[0][c+1])+(face[1][c]-face[1][c+sy])+(face[2][c]-face[2][c+sz])')
swap('-direction[c-1]-direction[c+1]-direction[c-sy]-direction[c+sy]-direction[c-sz]-direction[c+sz]',
     '-(direction[c-1]+direction[c+1])-(direction[c-sy]+direction[c+sy])-(direction[c-sz]+direction[c+sz])')
swap('int s=stride[b];','int s=stride[b];double pair=0;')
swap('if(k!=0)lap+=','if(k!=0)pair+=')
swap(')lap-=w*u;',')pair-=w*u;')
swap('            }\n            face[a][c]=u+lap', '                lap+=pair;\n            }\n            face[a][c]=u+lap')

# Change the internal origin to mid-span. Retain public SI coordinates.
swap('(j+.5+(column?n:0))*dx/2','(j+.5-(column?n:2*n))*dx/2')
swap('public double[] xyz(){check();return pos.clone();}',
     'public double[] xyz(){check();double[] v=pos.clone();for(int i=1;i<v.length;i+=3)v[i]+=Y/2;return v;}')
swap('y+=pos[p+1];','y+=pos[p+1]+Y/2;')
swap('j=(int)(pos[p+1]/dx)','j=n+(int)Math.floor(pos[p+1]/dx)')
swap('pos[p+1]>=0','pos[p+1]>=-Y/2')
swap('y=pos[p+1]/dx+(a==1?1:.5)','y=Math.abs(pos[p+1])/dx+n+(a==1?1:.5)')
swap('int c=base+u+v*sy+w*sz,l=a==0?i+u:a==1?j+v:k+w;',
     '''int jj=pos[p+1]<0 ? ny+1+(a==1?1:0)-j-v : j+v;
            int c=base+u+(jj-j)*sy+w*sz,l=a==0?i+u:a==1?jj:k+w;''')
swap('j+v>0 && j+v<=ny','jj>0 && jj<=ny')
swap('0x464c3101','0x464c3102')
swap('marker-projection/1','marker-projection/y-test')
# Accumulate two y tiles independently, traversing each in its own local order.
# Each holds the contribution actually received, never a reflected value from
# another destination. General non-symmetric states remain non-symmetric.
swap('private void scatter(){\n        for(int p=0;p<pos.length;p+=3)for(int a=0;a<3;a++){',
     '''private double[][] sideW,sideV;
    private void scatter(){
        if(sideW==null){sideW=new double[3][cells];sideV=new double[3][cells];}
        for(int a=0;a<3;a++){Arrays.fill(sideW[a],0);Arrays.fill(sideV[a],0);}
        int line=n*(column?2:8), rows=n*(column?2:4);
        for(int pi=0;pi<markers;pi++){
            int row=(pi/line)%rows;
            boolean second=row>=rows/2;
            int p=3*(second?pi+(rows+rows/2-1-2*row)*line:pi);
            for(int a=0;a<3;a++){''')
swap('mass[a][c]+=w;raw[a][c]+=w*vel[p+a];',
     '''if(second){sideW[a][c]+=w;sideV[a][c]+=w*vel[p+a];}
                else{mass[a][c]+=w;raw[a][c]+=w*vel[p+a];}
                }''')
swap('if(weight[a][c]==0)raw[a][c]=0;',
     '''mass[a][c]+=sideW[a][c];raw[a][c]+=sideV[a][c];
            if(weight[a][c]==0)raw[a][c]=0;''')
# Asymmetric challenger, only on a freshly constructed column.
swap('    public int resolution()', '''    public void shiftInitially(double displacement){
        if(!column || steps!=0 || !(Math.abs(displacement)<=Y/8))throw new IllegalArgumentException();
        for(int m=1;m<pos.length;m+=3)pos[m]+=displacement;
    }
    public int resolution()''')
with out.open("x",encoding="utf-8") as f:
    f.write(source)
