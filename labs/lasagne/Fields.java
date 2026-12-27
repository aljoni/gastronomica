package org.gastronomica.lab.layers;

import java.util.Locale;

final class Fields {
    private Fields() {}
    static String f(String pattern, Object... args) {return String.format(Locale.ROOT, pattern, args);}
    static String clock(int t) {return f("%02d:%02d", t / 60, t % 60);}
    static String kind(String id) {
        return switch (id) {
            case "ragu" -> "Ragù";
            case "white" -> "Béchamel";
            case "pasta" -> "Pasta";
            case "cheese" -> "Cheese";
            default -> id;
        };
    }
    enum Field {
        TEMP("tempC","Temperature","°C"),
        PAN("panC","Vessel","°C"),
        WATER("water","Water by mass","%"),
        FAT("fat","Fat by mass","%"),
        GEL("gel","Starch gelatinised","%"),
        HYD("hydration","Hydration index","%"),
        PROTEIN("denatured","Denaturation","%"),
        BROWN("brown","Browning index",""),
        MELT("melt","Liquid share of fat","%"),
        PEAK("peakC","Peak since assembly","°C"),
        MASS("kg","Mass","g"),
        EVAP("evapG","Evaporated","g"),
        PARTICLE("particleMm","Particle proxy","mm"),
        VISC("viscosity","Viscosity ratio","×"),
        LIQUID("liquidFatKg","Liquid fat","g"),
        DISP("dispersed","Dispersion","%"),
        NET("gluten","Network index","%"),
        THICK("thicknessMm","Ribbon thickness","mm"),
        LENGTH("lengthMm","Ribbon length","mm"),
        STRAIN("strain","Log strain",""),
        STRESS("stress","Stress proxy",""),
        POWER("powerW","Power","W"),
        WORK("work","Action intensity","%");

        final String key, name, unit;
        Field(String key, String name, String unit) {this.key = key; this.name = name; this.unit = unit;}
        double value(Study.Table data, int r) {
            double n = data.get(r, key);
            if (this == VISC && n == 0 || sheet() && data.get(r,"thicknessMm") == 0
                || this == GEL && data.get(r,"starchKg") == 0
                || this == PROTEIN && data.get(r,"proteinKg") == 0
                || this == MELT && data.get(r, "fat") == 0) return Double.NaN;
            // Evaporated mass comes from evapG, already in grams.
            return n * (this == MASS || this == LIQUID ? 1000 : unit.equals("%") ? 100 : 1);
        }
        boolean sheet() {return this == THICK || this == LENGTH || this == STRAIN || this == STRESS;}
        String render(double v) {
            if (!Double.isFinite(v)) return "—";
            if (this == BROWN || this == STRESS) return f("%.3g",v);
            return f(this == VISC || this == THICK || this == PARTICLE ? "%.3f" : "%.2f",v)
                + (unit.isEmpty() ? "" : " " + unit);
        }
        String display(Study.Table t, int r) {return render(value(t, r));}
        String label() {return unit.isEmpty() ? name : name+"   /   "+unit;}
    }

    enum View {
        RAGU("Ragù",Field.MASS, Field.EVAP, Field.PARTICLE, Field.VISC, Field.WATER, Field.FAT, Field.LIQUID,
             Field.PROTEIN, Field.BROWN, Field.POWER, Field.WORK),
        WHITE("Béchamel", Field.VISC, Field.GEL, Field.DISP, Field.HYD, Field.LIQUID, Field.MASS,
              Field.EVAP, Field.WATER, Field.FAT, Field.PROTEIN, Field.POWER, Field.WORK),
        PASTA("Pasta", Field.THICK, Field.LENGTH, Field.STRAIN, Field.STRESS, Field.WORK, Field.MASS,
              Field.WATER, Field.TEMP),
        LAYERS("Layers", Field.TEMP, Field.WATER, Field.GEL, Field.MELT, Field.FAT, Field.PROTEIN, Field.BROWN, Field.PEAK);
        final String title;
        final Field[] fields;
        View(String title, Field... choices) {this.title = title; fields = choices;}
    }
}
