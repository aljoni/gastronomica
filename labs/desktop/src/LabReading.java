import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Read-only projection of the worker snapshot. Keep the graph history compact. */
final class LabReading {
    final String sample;
    final JsonObject data, oven, strip, vessel, medium, pool;
    final JsonArray regions;
    final boolean empty, onPan, turned;
    final double depth, ml, initialMl;
    final Point point;

    static double n(JsonObject o,String key) {return o.get(key).getAsDouble();}
    static JsonObject at(JsonArray a,int i) {return a.get(i).getAsJsonObject();}
    record Point(double time, boolean turned, double[][] faces) {}
    LabReading(JsonObject s) {
        data=s;
        sample=s.get("sample").getAsString();
        oven=s.getAsJsonObject("oven");
        strip=s.getAsJsonObject("strip");
        vessel=s.getAsJsonObject("vessel");
        medium=s.getAsJsonObject("medium");
        pool=strip==null?null:strip.getAsJsonObject("pool");
        regions=s.getAsJsonArray("regions");
        empty=regions.isEmpty();
        onPan=s.get("onPan").getAsBoolean();
        turned=s.get("turned").getAsBoolean();
        // The strip's summary repeats the middle station. Do not count it twice.
        JsonArray stations=strip==null?null:strip.getAsJsonArray("stations");
        double max=0, current=0, start=0;
        for (int j=0;j<(stations==null?1:stations.size());j++) {
            JsonArray lanes = stations==null?regions:at(stations,j).getAsJsonArray("regions");
            for (JsonElement e : lanes) {
                JsonObject region=e.getAsJsonObject();
                double height=n(region,"depthMm");
                max=Math.max(height,max);
                current += n(region,"faceMm2")*height;
                start += n(region,"initialFaceMm2")*n(region,"initialDepthMm");
            }
        }
        depth=max; ml=current/1000; initialMl=start/1000;
        double[][] traces=new double[regions.size()][3];
        for(int i=0;i<regions.size();i++){
            JsonObject r=at(regions,i);
            JsonArray cells=r.getAsJsonArray("cells");
            int last=cells.size()-1;
            traces[i][0]=n(at(cells,turned?last:0),"temperatureC");
            traces[i][1]=n(r,"midC");
            traces[i][2]=n(at(cells,turned?0:last),"temperatureC");
        }
        point=new Point(n(s,"seconds"),turned,traces);
    }

    String stationMode() {
        if (strip==null) return !data.get("moving").getAsBoolean()?"Fixed":
            data.get("rim").getAsBoolean()?"Rim trial":"Moving";
        return switch (strip.get("mode").getAsString()) {
            case "oneway" -> "Bend only";
            case "dry" -> "Gap contact";
            case "finite" -> "Finite pan";
            default -> "Coupled";
        };
    }
    JsonObject region(View v) {
        JsonArray lanes=regions;
        if(strip!=null && v.station>=0) {
            lanes=at(strip.getAsJsonArray("stations"),v.station).getAsJsonArray("regions");
        }
        return at(lanes,v.region);
    }

    /** Editable controls mirror SampleSetup in the native frontend. Only LabEngine creates materials. */
    static final class Setup {
        String food, seed, mechanics="moving";
        double depth, initial, pan, air=22, h, hydration=65, proof=60, grams=300, vapour=1200, convection=12;
        int cells=40;
        boolean independent;
        Setup(String kind) {
            independent=kind.equals("empty");
            food=independent?"steak":kind;
            switch (food) {
                case "oven","dough" -> {food="dough";seed="2743";depth=45;initial=26;pan=210;h=35;}
                case "egg" -> {seed="1845";depth=15;initial=12;pan=184;h=250;}
                case "steak" -> {seed="38452";depth=28;initial=8;pan=232;h=410;}
                case "bacon" -> {seed="19383";depth=4;initial=8;pan=170;h=310;mechanics="coupled";}
                default -> throw new IllegalArgumentException("Unknown specimen");
            }
        }
        Setup(LabReading r) {
            JsonObject d=r.data;
            independent=r.vessel!=null;
            food=r.oven!=null?"dough":independent?d.get("preset").getAsString():r.sample;
            seed=d.get("seed").getAsString();
            depth=n(d,"thicknessMm");initial=n(d,"initialC");
            pan=n(d,"panC");air=n(d,"ambientC");h=n(d,"h");
            cells=d.has("gridCells")?d.get("gridCells").getAsInt():at(r.regions,0).getAsJsonArray("cells").size();
            mechanics=r.strip!=null?r.strip.get("mode").getAsString():
                !d.get("moving").getAsBoolean()?"fixed":d.get("rim").getAsBoolean()?"rim":"moving";
            if(r.oven!=null){
                grams=n(r.oven,"grams");hydration=100*n(r.oven,"hydration");proof=n(r.oven,"proofSeconds")/60;
                vapour=n(r.oven,"vaporPa");convection=n(r.oven,"convection");
            }
        }
        private String ovenSettings() {return pan+" "+air+" "+h+" "+vapour+" "+convection;}
        private String specimen() {
            int unsigned=Integer.parseUnsignedInt(seed);
            return Integer.toUnsignedString(unsigned)+" "+depth+" "+initial+" "+cells;
        }
        String create() {
            if(food.equals("dough"))return "oven "+ovenSettings();
            return (independent?"empty ":"new ")+food+" "+specimen()+" "+pan+" "+air+" "+h+
                (independent?"":" "+mechanics);
        }
        String insert() {
            return food.equals("dough")?"bake "+specimen()+" "+grams+" "+(hydration/100)+" "+(proof*60):
                "insert "+food+" "+specimen();
        }
        String boundary() {
            return food.equals("dough")?"climate "+ovenSettings():"heat "+pan+" "+air+" "+h;
        }
    }
}
