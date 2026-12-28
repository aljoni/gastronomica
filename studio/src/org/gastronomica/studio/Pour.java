package org.gastronomica.studio;

import java.util.Map;
import org.gastronomica.Ingredient;
import org.gastronomica.Mixture;
import static org.gastronomica.Component.*;

/** Input definition, not a constitutive law. See Incorporation.md. */
final class Pour {
    static final Ingredient DOUBLE=new Ingredient("double_cream",
        Map.of(WATER,.426,FAT,.537,PROTEIN,.016,LACTOSE,.017,MINERALS,.004),
        0,0,.004,6.7,.02,3e-6,940,0,30,.2,75);
    static byte[] packet(double grams,double celsius){
        if(!(grams>=2&&grams<=40&&celsius>=2&&celsius<=60))
            throw new IllegalArgumentException("Use 2–40 g emulsion at 2–60 °C.");
        return new Mixture().add(DOUBLE,grams*.001,celsius).save();
    }
}
