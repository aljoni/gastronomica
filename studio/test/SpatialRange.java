package org.gastronomica.studio;

import org.gastronomica.Kitchen;

/** Optional numerical range check. Exercise restart after heating and a return to room exposure. */
public final class SpatialRange {
    public static void main(String[] args) {
        int count = 0;
        int[][] inputs = {{10,15,15},{0,0,40},{0,10,50},{10,20,0},{10,50,0},{10,0,50},
                {30,20,0},{30,0,0},{15,0,15},{15,15,0},{0,15,15},{0,30,30},{30,30,0},{30,0,30}};
        for (int[] g : inputs) for (int start : new int[]{10,30}) for (int target : new int[]{20,200}) {
            var k = new Kitchen(1);
            k.apply(SpatialTin.admission(g[0], g[1], g[2], start));
            k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(target)));
            k.advanceTo(SpatialTin.MAX_SECONDS - 60);
            k = Kitchen.restore(k.save());
            var r = k.body("Tin").layers();
            System.out.printf("%d/%d/%d g, %d to %d C, %.3f mm, %.2f to %.2f C%n",
                    g[0], g[1], g[2], start, target, r.getLast().highM() * 1000, r.getFirst().c(), r.getLast().c());
            k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(20)));
            k.advanceTo(SpatialTin.MAX_SECONDS);
            if (!Kitchen.restore(k.save()).body("Tin").equals(k.body("Tin")))
                throw new AssertionError("Unequal resumed layers");
            count++;
        }
        System.out.println("SpatialRange PASS " + count);
    }
}
