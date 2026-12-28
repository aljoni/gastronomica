package org.gastronomica.studio;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Display-stage mixing only. Every visible field uses the same solved tick. */
final class VisualTrack {
    private static boolean chart(ShowClock.View v){return v!=null&&!v.cue().args().get(0).equals("Natural");}
    // Match the section plane to the visible card, even on a previously static
    // model tick. During a chart-to-chart dip, the switch is at the dark midpoint.
    static double tinCutZ(ShowClock clock,double p){
        ShowClock.View cur=null,prev=null;
        for(var v:clock.views){if(v.at()>p)break;prev=cur;cur=v;}
        if(cur==null)return Double.NaN;
        if(chart(prev)&&p<cur.at()+cur.fade()*(chart(cur)?.5:1))cur=prev;
        var args=cur.cue().args();
        return args.get(0).equals("Cutaway")&&args.get(6).equals("Tin")?
                (2*cur.slice(p)-1)*Session.TIN_RADIUS_MM:Double.NaN;
    }
    private static void paint(Graphics2D g,int w,int h,ShowClock.View view,double p,Session state,float opacity){
        if(!chart(view)||opacity<=0)return;
        BufferedImage card=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var brush=card.createGraphics();
        try{SciencePanel.draw(brush,w,h,state,view.cue(),view.slice(p));}finally{brush.dispose();}
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));g.drawImage(card,0,0,null);
    }
    static BufferedImage apply(BufferedImage image,ShowClock clock,double p,Session s){
        ShowClock.View cur=null,prev=null;
        for(var v:clock.views){if(v.at()>p)break;prev=cur;cur=v;}
        if(cur==null)return image;
        float f=cur.fade()==0?1:(float)Math.clamp((p-cur.at())/cur.fade(),0.,1.);
        if(!chart(cur)&&(f>=1||!chart(prev)))return image;
        var g=image.createGraphics();
        try{
            int h=(int)(image.getHeight()*.91),w=(int)(h*.84);
            g.translate(image.getWidth()-w-image.getWidth()/45,(image.getHeight()-h)/2);
            // Never overlap numerical text, axes or false-colour fields.
            if(f<1&&chart(prev)&&chart(cur)){
                g.setColor(Look.BG);g.fillRect(0,0,w,h);
                if(f<.5f)paint(g,w,h,prev,p,s,1-2*f);
                else paint(g,w,h,cur,p,s,2*f-1);
            }else{
                if(f<1)paint(g,w,h,prev,p,s,1-f);
                paint(g,w,h,cur,p,s,f);
            }
        }finally{g.dispose();}
        return image;
    }
}
