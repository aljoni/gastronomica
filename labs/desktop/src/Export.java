import com.google.gson.*;
import java.util.*;

/** CSV in macOS schema order. Keep material cell indices stable across turns. */
final class Export {
    private Export() {}

    private static String get(JsonObject o,String k) {
        return o==null || !o.has(k) || o.get(k).isJsonNull() ? "" : o.get(k).getAsString();
    }
    private static double value(JsonObject o,String k) {return o.get(k).getAsDouble();}
    private static String bit(JsonObject o,String k) {return o.get(k).getAsBoolean() ? "1":"0";}
    private static StringJoiner columns(JsonObject o,String keys) {
        var join=new StringJoiner(",");
        for(String k:keys.split(" ")) join.add(get(o,k));
        return join;
    }
    private static boolean environment(JsonObject s) {return s.has("vessel") || s.has("oven");}
    static String header(JsonObject s) {
        return "s,action,sample,seed,on_pan,turned,pan_C,ambient_C,contact_W_m2K,region,bottom_C,centre_C,top_C,total_mass_g,evaporated_g,condensed_g,drip_g,heat_J,evaporation_g_s,drip_g_s,liquid_fat_g" + (environment(s)?",specimen_s,actual_plate_C,medium_g,oven_air_W_m2K,oven_vapour_Pa":"")+"\n";
    }
    static String trace(JsonObject s,String command) {
        String prefix=get(s,"seconds")+","+command+","+columns(s,"sample seed onPan turned panC ambientC h")+",";
        var tail=columns(s,"massG evaporatedG condensedG dripG heatJ evaporationGPS dripGPS liquidFatG");
        var regions=s.getAsJsonArray("regions");
        if(environment(s)) {
            tail.add(regions.isEmpty()?"":get(s,"foodSeconds")).add(get(s.getAsJsonObject("vessel"),"panC"))
                .add(s.has("medium")?Double.toString(1000*value(s.getAsJsonObject("medium"),"massKg")):"")
                .merge(columns(s.getAsJsonObject("oven"),"convection vaporPa"));
        }
        if(regions.isEmpty())return prefix+"empty,,,,"+tail+"\n";
        var out=new StringBuilder();
        for(var item:regions) {
            var r=item.getAsJsonObject();
            var a=r.getAsJsonArray("cells");
            int low=s.get("turned").getAsBoolean()?a.size()-1:0;
            out.append(prefix).append(get(r,"name")).append(',').append(get(a.get(low).getAsJsonObject(),"temperatureC"))
                .append(',').append(get(r,"midC")).append(',').append(get(a.get(a.size()-1-low).getAsJsonObject(),"temperatureC"))
                .append(',').append(tail).append('\n');
        }
        return out.toString();
    }
    static String profile(JsonObject s) {
        var out=new StringBuilder("s,sample,seed,on_pan,turned,region,cell_low_to_high,depth_mm,from_low_mm,from_bottom_mm,temperature_C,peak_C,moisture_fraction,associated_g,mobile_g,excess_g,activity,pore_water_Pa,denatured_fraction,coagulated_fraction,browning_index,degradation_index,liquid_fat_g,mass_g,water_g,protein_g,fat_g,porosity,face_mm2,cell_volume_mm3,bulk_volume_mm3,aeration,moving_01,initial_depth_mm,initial_face_mm2,surface_A_C,surface_B_C,mid_C,conductivity_W_mK,density_kg_m3,gel,mobility,stiffness,crust,protein_exposure,maillard_g,caramel_g,column_vapor_g_s,column_drip_g_s,complete_dose_01,rim_01,column_link_J,total_edge_J");
        if(s.has("strip")) out.append(",station,x_mm,arc_mm,gap_mm,lift_mm,strain,curvature_per_m,contact,wet,flux_W_m2,pool_water_g,pool_lipid_g,plate_C");
        if(s.has("oven")) out.append(",specimen_s,gelatinised,set_fraction,bubble_CO2_g,vented_CO2_g");
        out.append('\n');
        if(s.has("strip")) {
            for(var item:s.getAsJsonObject("strip").getAsJsonArray("stations"))
                append(out,s,item.getAsJsonObject());
        } else append(out,s,null);
        return out.toString();
    }

    private static void append(StringBuilder out,JsonObject s,JsonObject station) {
        for(var item:(station==null?s:station).getAsJsonArray("regions")) {
            var r=item.getAsJsonObject();
            int i=0;
            for(var pt:r.getAsJsonArray("cells")) {
                var c=pt.getAsJsonObject();
                double z=value(c,"centerMm");
                var row=columns(s,"seconds sample seed onPan turned").add(get(r,"name")).add(Integer.toString(i++))
                    .add(get(r,"depthMm")).add(get(c,"centerMm"))
                    .add(Double.toString(s.get("turned").getAsBoolean()?value(r,"depthMm")-z:z))
                    .merge(columns(c,"temperatureC peakC moisture associatedG mobileG excessG activity pressurePa denatured coagulated browning degradation liquidFatG massG waterG proteinG fatG porosity"))
                    .add(get(r,"faceMm2")).merge(columns(c,"volumeMm3 bulkVolumeMm3 aeration")).add(bit(s,"moving"))
                    .merge(columns(r,"initialDepthMm initialFaceMm2 surfaceAC surfaceBC midC"))
                    .merge(columns(c,"conductivityWPerMK densityKgM3 gel mobility stiffness crust decomposition maillardG caramelG"))
                    .merge(columns(r,"localVaporGPS localDripGPS")).add(bit(r,"completeDose")).add(bit(s,"rim"))
                    .add(get(r,"linkJ")).add(get(s,"edgeJ"));
                if(station!=null) {
                    var pool=s.getAsJsonObject("strip").getAsJsonObject("pool");
                    row.merge(columns(station,"id xMm lengthMm gapMm liftMm strain curvaturePerM contact wet fluxWm2"))
                       .merge(columns(pool,"waterG lipidG")).add(get(pool==null?s:pool,"panC"));
                }
                if(s.has("oven")) row.add(get(s,"foodSeconds")).merge(columns(c,"gelatinised setFraction bubbleG"))
                        .add(get(s.getAsJsonObject("oven"),"ventedG"));
                out.append(row).append('\n');
            }
        }
    }
}
