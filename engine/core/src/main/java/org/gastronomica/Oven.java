package org.gastronomica;

import java.util.IdentityHashMap;
import java.util.Objects;

import static org.gastronomica.Checks.range;

/**
 * Prescribed atmospheric enclosure. Air, radiant walls and the impermeable lower
 * support have independent temperatures. Humidity is water vapour partial pressure
 * in Pa. There is no assumed preheat lag, finite thermal reservoir or feedback on
 * the settings. This immutable clock can advance with zero or more separate slabs.
 */
public record Oven(double seconds, double airC, double wallC, double trayC,
                   double convectionWPerM2K, double emissivity, double transferMPerS,
                   double vaporPa, double trayWPerM2K) {
    public Oven {
        range("seconds", seconds, 0, 1e12);
        range("air C", airC, 0, 260);
        range("walls C", wallC, 0, 260);
        range("tray C", trayC, 0, 260);
        range("convection W/(m² K)", convectionWPerM2K, 0, 200);
        range("emissivity", emissivity, 0, 1);
        range("vapour transfer m/s", transferMPerS, 0, .2);
        range("vapour partial pressure Pa", vaporPa, 0, 101325);
        range("tray conductance W/(m² K)", trayWPerM2K, 0, 2000);
    }

    /** Illustrative settings for a dry-air oven, not a calibrated appliance. */
    public static Oven at(double temperatureC) {
        return new Oven(0, temperatureC, temperatureC, temperatureC, 12, .90, .012, 1200, 35);
    }

    /** Prescribe all three temperatures at once, retaining the clock and film parameters. */
    public Oven withTemperature(double temperatureC) {
        return new Oven(seconds, temperatureC, temperatureC, temperatureC, convectionWPerM2K,
                emissivity, transferMPerS, vaporPa, trayWPerM2K);
    }

    public Boundary tray() { return Boundary.contact(trayC, trayWPerM2K); }

    public Boundary exposed() {
        return new Boundary(airC, convectionWPerM2K, wallC, emissivity, transferMPerS, vaporPa, 0);
    }

    /**
     * Advance the supplied independent slabs in place and return the next oven clock.
     * Omission removes a sample from exposure without destroying its state. Each slab
     * retains its own exposure and energy ledgers. With several loads, the combined
     * operation commits only after all have succeeded. Give the caller exclusive access.
     */
    public Oven advance(double dt, PorousFood... onTray) {
        range("duration", dt, 0, 1e12 - seconds);
        Oven next = new Oven(seconds + dt, airC, wallC, trayC, convectionWPerM2K,
                emissivity, transferMPerS, vaporPa, trayWPerM2K);
        if (onTray.length == 0) return next;
        Boundary low = tray(), high = exposed();
        if (onTray.length == 1) {
            slab(onTray[0]).advance(dt, low, high);
        } else {
            var branches = new IdentityHashMap<PorousFood, PorousFood>();
            for (PorousFood body : onTray) {
                if (branches.containsKey(body)) throw new IllegalArgumentException("Duplicate oven sample");
                branches.put(body, slab(body).copy().advance(dt, low, high));
            }
            for (PorousFood body : onTray) body.adopt(branches.get(body));
        }
        return next;
    }

    private static PorousFood slab(PorousFood food) {
        if (Objects.requireNonNull(food).geometry().kind() != Geometry.Kind.SLAB)
            throw new IllegalArgumentException("Oven tray requires a slab");
        return food;
    }

    /** Both faces exposed on a ventilated rack. Advance the separate oven clock independently. */
    public static PorousFood cool(double roomC, double seconds, PorousFood food) {
        Boundary air = cooling(roomC);
        return slab(food).advance(seconds, air, air);
    }

    /** Illustrative room air at 50% relative humidity, for rack cooling and probes. */
    public static Boundary cooling(double roomC) {
        range("room C", roomC, 0, 60);
        return Boundary.air(roomC, 8, .90, .006, .5 * Thermal.saturationPa(roomC));
    }
}
