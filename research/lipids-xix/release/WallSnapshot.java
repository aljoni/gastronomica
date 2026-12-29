package org.gastronomica;

/** Isolate the exact pre-discharge geometry on a copy. This is the existing
 * wall operator, not an independent approximation of displaced material. */
public final class WallSnapshot {
    private WallSnapshot() {}
    public static IslandFilm beforeRelease(byte[] start,double low){
        IslandFilm f=IslandFilm.restore(start);
        f.move(low);
        return f;
    }
}
