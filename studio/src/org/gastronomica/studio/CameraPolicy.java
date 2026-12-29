package org.gastronomica.research;

import static java.lang.Math.*;
import org.gastronomica.research.HobView.Camera;
import org.gastronomica.research.HobView.Environment;

/** Observation only. Legacy room envelope in mm, independent of scientific state.
 * Locked room is fail-closed. A failed readback must never insert a detail frame. */
final class CameraPolicy {
    Environment environment=Environment.Automatic;
    String notice="";
    double zoom=1;

    void lens(double m){
        if(!(m>=.5 && m<=2))throw new IllegalArgumentException("Use a lens multiplier from 0.5 to 2.");
        zoom=m;
    }
    static String warning(Camera c){return warning(c,0);}
    static String warning(Camera c,double margin){
        if(c.section())return "Sections require Detail. Choose a full view for Kitchen.";
        if(c.pitch()<=0)return "Below the cooking surface. Raise the camera or use Detail.";
        double p=toRadians(c.pitch()),a=toRadians(c.yaw()),arm=c.distance()*cos(p);
        double x=-668+c.cx()+sin(a)*arm, y=14+c.cz()+sin(p)*c.distance(), z=-700-c.cy()+cos(a)*arm;
        if(y<=10+margin)return "Worktop in view. Raise the camera.";
        if(z < -965+margin || x < -1870+margin)return "Outside the kitchen. Move closer to the hob.";
        if(y>555-margin && z < -580+margin)return "Extractor clearance. Move closer or lower the camera.";
        if(x > -375-margin && z < -410+margin)return "Cabinet clearance. Rotate back towards the hob.";
        return "";
    }
    // Held in the live controller, shared by A and B, never in exports or experiments.
    static final class Orbit {
        private boolean outside;
        Environment next(Environment chosen,Camera c){
            if(chosen!=Environment.Automatic){outside=false;return chosen;}
            outside=!warning(c,outside?12:0).isEmpty();
            return outside?Environment.Detail:Environment.Automatic;
        }
    }
    boolean begin(HobView.Backend backend,int w,int h,Camera c){
        notice="";
        if(environment==Environment.Detail)return false;
        String risk=warning(c);
        if(!risk.isEmpty())return refusal(risk);
        if(backend==null)return refusal("Kitchen requires the Apple Silicon Metal renderer.");
        backend.lens(zoom);
        if(!backend.begin(w,h,c))return refusal("Kitchen unavailable at this size or on this device.");
        return true;
    }
    private boolean refusal(String why){
        notice=why;
        if(environment==Environment.Kitchen)throw new IllegalStateException("Kitchen locked. "+why);
        return false;
    }
    void check(boolean ok){if(!ok)refusal("Room render failed. Check hardware and mesh budget.");}
}
