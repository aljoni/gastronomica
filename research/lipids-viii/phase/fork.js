/* Independent implementation restricted to one published, fixed rig.
 * All quantities here per original kg except conductances, geometry and totals.
 * A proportional draw lets us sum the latent offsets across all channels.
 */
function fork(seed,knots,time,fraction,reheat) {
  if (!Number.isInteger(time)||time%10||time<130||time>290||
      !(fraction>=0&&fraction<=.6&&reheat>=10&&reheat<=35)) throw Error("Intervention outside bounds");
  const n=3072, T=new Float64Array(n), P=T.slice(), Q=T.slice(), loss=T.slice(), excess=T.slice();
  const m=.002**3*917, k=.175, dt=.5, frames=[], h=.002;
  if(seed.length!==2*n) throw Error("Wrong grid");
  for(let i=0;i<n;i++){
    T[i]=seed[2*i]; P[i]=seed[2*i+1];
    if (!(T[i]>=10 && T[i]<=P[i] && P[i]<=35)) throw Error("Bad checkpoint");
  }
  const C=knots.map(r=>r[0]), S=knots.map(r=>r[1]), L=knots.map(r=>r[2]);
  const slope=[1,2,3].map(j=>(L[j]-L[j-1])/(C[j]-C[j-1]));
  function at(y,t){
    const j=t<=20?0:t<=30?1:2;
    return y[j]+(y[j+1]-y[j])*((t-C[j])/(C[j+1]-C[j]));
  }
  let startJ=0, bathJ=0, catchJ=0, maxJ=0, maxKg=0;
  for(let i=0;i<n;i++)startJ+=m*(2000*(T[i]-10)+at(L,P[i]));
  for(let step=240;step<1200;step++){
    const plate=step<480?34:step<720?11:reheat;
    for(let i=0;i<n;i++){
      let x=i%24,y=(i/24|0)%16,v=T[i],s=0;
      if(x) s+=T[i-1]-v;
      if(x<23) s+=T[i+1]-v;
      if(y) s+=T[i-24]-v;
      if(y<15) s+=T[i+24]-v;
      if(i>=384) s+=T[i-384]-v;
      if(i<n-384) s+=T[i+384]-v;
      const hc=(x>=2&&x<18&&y>=4&&y<14)?140:140/12;
      const ext=i>=384?0:h*h*(plate-v)/(1/hc+h/(2*k));
      bathJ+=dt*ext;
      Q[i]=dt*(ext+k*h*s)/m;
    }
    for(let i=0;i<n;i++){
      let cap=2000*(1-loss[i]), p=P[i], q=Q[i]-cap*(p-T[i]), u;
      if(q<=0)u=p+q/cap;
      else{
        let j=p<20?0:p<30?1:2;
        for(;;){
          if(j>2)throw Error("Above heating interval");
          let a=cap+slope[j], b=a*(C[j+1]-p);
          if(q<=b){u=p+q/a;break}
          p=C[++j]; q-=b;
        }
        P[i]=u;
      }
      if(!(u>=10&&u<=35))throw Error("Invalid temperature");
      T[i]=u;
      if(step+1===time*2){
        loss[i]=fraction*(1-at(S,P[i]));
        excess[i]=fraction*at(L,P[i]);
        catchJ+=m*(loss[i]*2000*(u-10)+excess[i]);
      }
    }
    if((step+1)%20===0){
      const f=new Float64Array(n*5);
      let heat=0,mass=0;
      for(let i=0;i<n;i++){
        let solid=at(S,P[i]),liquid=1-solid-loss[i];
        const energy=m*((1-loss[i])*2000*(T[i]-10)+at(L,P[i])-excess[i]);
        if(!(liquid>=0&&solid>=0&&energy>=0))throw Error("Invalid component");
        f.set([T[i],P[i],solid*m,liquid*m,energy],5*i);
        heat+=energy;mass+=m*(liquid+solid+loss[i]);
      }
      maxJ=Math.max(maxJ,Math.abs(heat+catchJ-bathJ-startJ));
      maxKg=Math.max(maxKg,Math.abs(mass-n*m));
      if(!(maxJ<1e-7&&maxKg<1e-12))throw Error("Balance failure");
      frames.push(f);
    }
  }
  return {frames,maxJ,maxKg,catchJ};
}
if(typeof module!=="undefined")module.exports=fork;
else self.onmessage=e=>{
  try{
    const result=fork(...e.data);
    self.postMessage(result,result.frames.map(f=>f.buffer));
  }catch(e){self.postMessage({error:e.message})}
};
