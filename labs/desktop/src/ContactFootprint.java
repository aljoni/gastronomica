import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Shared projection for beads and sound. The thermochemical fields stay untouched.
 * Mirrors LabSnapshot.footprintContact in Renderer.swift.
 */
record ContactFootprint(double temperature, double moisture) {
    static ContactFootprint of(JsonObject snapshot) {
        JsonObject strip = snapshot.getAsJsonObject("strip");
        JsonArray stations = strip == null ? null : strip.getAsJsonArray("stations");
        boolean turned = snapshot.get("turned").getAsBoolean();
        double t = 0, w = 0, area = 0;
        for (int i = 0; i < (stations == null ? 1 : stations.size()); i++) {
            JsonObject part = stations == null ? snapshot : stations.get(i).getAsJsonObject();
            double support = 1;
            if (strip != null) {
                double contact = part.get("contact").getAsDouble();
                support = contact + (1 - contact) * part.get("wet").getAsDouble();
            }
            for (JsonElement region : part.getAsJsonArray("regions")) {
                JsonObject lane = region.getAsJsonObject();
                JsonArray cells = lane.getAsJsonArray("cells");
                JsonObject c = cells.get(turned ? cells.size() - 1 : 0).getAsJsonObject();
                double weight = support * lane.get("faceMm2").getAsDouble();
                t += weight * c.get("temperatureC").getAsDouble();
                w += weight * Math.max(0, c.get("mobileG").getAsDouble()) / c.get("massG").getAsDouble();
                area += weight;
            }
        }
        // Temperature averages over contacting regions. Moisture is weighted
        // by the full footprint so lifting a strip reduces its contact hiss.
        if (strip != null) return new ContactFootprint(t / Math.max(1e-9, area),
            w / Math.max(1e-9, strip.get("areaMm2").getAsDouble()));
        return new ContactFootprint(t / Math.max(1, area), w / Math.max(1, area));
    }
}
