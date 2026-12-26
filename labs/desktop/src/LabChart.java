import com.google.gson.JsonArray;
import java.awt.*;
import java.awt.geom.Path2D;
import java.util.List;

/** Traces use physical coordinates. Screen interpolation adds no scientific samples. */
final class LabChart extends LabWidget {
    private final Studio studio;
    enum Mode { HISTORY, DEPTH, SUPPORT }
    private final Mode mode;

    LabChart(Studio studio, Mode mode) {
        this.studio=studio;
        this.mode=mode;
        setOpaque(false);
        setPreferredSize(new Dimension(250,93));
        setName(switch(mode) {
            case HISTORY -> "Temperature history";
            case DEPTH -> "Cell profile";
            case SUPPORT -> "Contact profile";
        });
    }

    protected void paintComponent(Graphics gg) {
        Graphics2D g=(Graphics2D)gg.create();
        aa(g);
        int left=44, w=getWidth()-left-4, h=getHeight()-14;
        if(w<=0||h<=0){g.dispose();return;}
        g.setColor(LINE);
        g.setStroke(new BasicStroke(1,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,1,new float[]{4,3},0));
        for(int i=0;i<=4;i++)g.drawLine(left,7+h*i/4,left+w,7+h*i/4);

        View view=studio.view;
        LabReading s=studio.s;
        boolean percent=mode==Mode.SUPPORT || mode==Mode.DEPTH && studio.water;
        double[] x;
        double[][] curves;
        int marker;
        if(mode==Mode.HISTORY){
            List<LabReading.Point> history=studio.history;
            marker=history.size()-1;
            if(marker<0){g.dispose();return;}
            double origin=history.getFirst().time(), extent=history.getLast().time()-origin;
            x=new double[history.size()];
            curves=new double[3][x.length];
            for(int i=0;i<x.length;i++){
                LabReading.Point reading=history.get(i);
                x[i]=extent==0?0:(reading.time()-origin)/extent;
                for(int a=0;a<3;a++)curves[a][i]=reading.faces()[view.region][a];
            }
        }else{
            boolean support=mode==Mode.SUPPORT;
            JsonArray data=support?s.strip.getAsJsonArray("stations"):s.region(view).getAsJsonArray("cells");
            x=new double[data.size()];curves=new double[1][x.length];
            marker=support?(view.station<0?x.length/2:view.station):view.cell;
            for(int i=0;i<x.length;i++){
                var item=data.get(i).getAsJsonObject();
                x[i]=support?i/(double)Math.max(1,x.length-1):LabReading.n(item,"centerMm")/LabReading.n(s.region(view),"depthMm");
                curves[0][i]=percent?100*LabReading.n(item,support?"contact":"moisture"):LabReading.n(item,"temperatureC");
            }
            g.setColor(ACTIVE);
            g.fillRect(left+(int)(x[marker]*w)-2,7,5,h);
        }
        double maximum=50;
        for(double[] series:curves)for(double y:series)maximum=Math.max(maximum,y);
        maximum=percent?100:25*Math.ceil(maximum/25);
        g.setFont(font(10,false));g.setColor(ASH);
        String[] labels={fmt("%.0f",maximum)+(percent?"%":"°C"),fmt(maximum%2==0?"%.0f":"%.1f",maximum/2),"0"};
        for(int i=0;i<3;i++)g.drawString(labels[i],left-6-g.getFontMetrics().stringWidth(labels[i]),11+h*i/2);

        g.setStroke(new BasicStroke(1.9f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int j=0;j<curves.length;j++){
            Path2D path=new Path2D.Double();
            g.setColor(percent?SKY:PLOT[j]);
            for(int i=0;i<x.length;i++){
                double a=left+w*x[i],b=7+h*(1-Math.clamp(curves[j][i]/maximum,0,1));
                if(i==0)path.moveTo(a,b);else path.lineTo(a,b);
                if(i==marker)g.fillOval((int)a-3,(int)b-3,6,6);
            }
            g.draw(path);
        }
        g.dispose();
    }
}
