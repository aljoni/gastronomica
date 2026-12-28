package org.gastronomica.studio;

import static java.lang.Math.*;

/**
 * Perspective pose. The target is in the kitchen's Y-up world (mm). Yaw and
 * elevation are degrees about that target. Field of view is vertical, degrees.
 * Changing a pose cannot change any model input.
 */
record Shot(double x,double y,double z,double yaw,double pitch,double distance,double fov,
            boolean labels,boolean probe,boolean blade) {
    Shot {
        if(!(abs(x)<=100_000 && abs(y)<=100_000 && abs(z)<=100_000 &&
             abs(yaw)<=36_000 && abs(pitch)<=90))
            throw new IllegalArgumentException("Invalid target or orbit angles. Use millimetres and degrees.");
        if(!(distance>=10 && distance<=12_000 && fov>=1 && fov<=150))
            throw new IllegalArgumentException("Use a distance of 10–12,000 mm and vertical field of view of 1–150°.");
    }

    static Shot preset(int station){
        if(station == -1)return new Shot(0,118,0,3.3,22,2580,41.49,false,false,true);
        if(station<0 || station>5)throw new IllegalArgumentException("Choose a kitchen station.");
        double height=station==5?12:station==3?8:24;
        double range=switch(station){case 2->470;case 3->580;case 5->177;default->514;};
        return new Shot(NaturalRoom.X[station], NaturalRoom.Y[station]+height, NaturalRoom.Z[station],
                0,station==3?66:station==4?25:46,range,station==3?27.55:41.49,false,false,true);
    }
    // Height of the frame at the target plane, perpendicular to the lens axis.
    double planeHeight(){return 2*distance*tan(toRadians(fov)*.5);}
    Shot dolly(double newDistance){
        return new Shot(x,y,z,yaw,pitch,newDistance,toDegrees(2*atan2(planeHeight(),2*newDistance)),
                        labels,probe,blade);
    }
    private static double mix(double a,double b,double u){return a+(b-a)*u;}
    static Shot blend(Shot a,Shot b,double fraction,String mode){
        if(!Double.isFinite(fraction))throw new IllegalArgumentException("Invalid camera fraction");
        if(fraction>=1)return b;
        if(fraction<=0||"Cut".equals(mode))return a;
        double u=switch(mode){
            case "Linear" -> fraction;
            case "Smooth","Dolly" -> fraction*fraction*(3-2*fraction);
            default -> throw new IllegalArgumentException("Unknown camera interpolation "+mode);
        };
        double d=mix(a.distance,b.distance,u);
        // Matched Dolly endpoints keep the target plane magnification constant.
        // A manually reframed endpoint changes the plane size continuously.
        double vf=mode.equals("Dolly") ?
                toDegrees(2*atan2(mix(a.planeHeight(),b.planeHeight(),u),2*d)) : mix(a.fov,b.fov,u);
        double yaw=a.yaw+IEEEremainder(b.yaw-a.yaw,360.)*u;
        if(abs(yaw)>36_000)yaw=IEEEremainder(yaw,360.);
        return new Shot(mix(a.x,b.x,u),mix(a.y,b.y,u),mix(a.z,b.z,u),yaw,
                mix(a.pitch,b.pitch,u),d,clamp(vf,1.,150.),a.labels,a.probe,a.blade);
    }
}
