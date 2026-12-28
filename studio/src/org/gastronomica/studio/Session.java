package org.gastronomica.studio;

import org.gastronomica.Action;
import org.gastronomica.FlowLayer;
import org.gastronomica.CellularSlab;
import org.gastronomica.Environment;
import org.gastronomica.Ingredients;
import org.gastronomica.Kitchen;
import org.gastronomica.Mixture;
import org.gastronomica.Observation;
import org.gastronomica.PanSheet;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** Single-writer Studio session. Core Kitchen owns time. Core Kitchen, FlowLayer and PanSheet own the material. */
public final class Session {
    public static final List<String> SLOTS = List.of("Worktop", "Board", "Bowl", "Pan", "Oven");
    public static final List<String> INGREDIENTS = Ingredients.builtIn().all().values().stream()
            .filter(i -> i.yeastFraction() == 0).map(i -> i.id()).toList();

    public static final int MAX_SECONDS = 86_400;
    public static final int MAX_ACTIONS = 512; // accepted material and control commands, excluding time
    public static final int MAX_TIN_SECONDS = SpatialTin.MAX_SECONDS;
    public static final double TIN_RADIUS_MM = SpatialTin.RADIUS_MM;
    public static final double TIN_RIM_MM = SpatialTin.RIM_MM;
    public static final int MAX_PAN_SECONDS = PanSheet.LIMIT; // active spatial seconds across all projections
    private static final int BOARD = 1, PAN = 3, OVEN = 4;
    private static final double STIR = 0.75;
    private static final String BASELINE = "# Core\t0.10.0\t20778f7fdb3a1473f0d018ef170d8ac7d6520215\n"
            + "# Clock_Hz\t1\n# STIR_intensity\t" + STIR + "\n";
    private static final String ALPHA_TITLE = "# Gastronomica Studio\t0.1.0-alpha\tGSR1\n";
    private static final String ALPHA_HEADER = ALPHA_TITLE + BASELINE;
    private static String tinHeader(String version, int layers, int hz) {
        return "# Gastronomica Studio\t" + version + "-preview\tGSR2\n" + BASELINE
                + "# Tin\tCellularSlab\t" + layers + " layers\t" + hz + " Hz\t"
                + TIN_RADIUS_MM + " mm radius\t" + TIN_RIM_MM + " mm rim\n";
    }
    private static final String STATION_HEADER = tinHeader("0.1.1", 12, 4);
    private static final String ROOM_HEADER = tinHeader("0.1.2", 12, 4);
    private static final String METAL_HEADER = tinHeader("0.1.3", 12, 4);
    private static final String METAL_FINE = tinHeader("0.1.3", 24, 8);
    private static final String SHEET = "# Spatial_extension\tPanSheet-v1\t" + PanSheet.PARCELS
            + " parcels\t" + PanSheet.LAYERS + " layers\t" + PanSheet.HEAT_HZ + " Hz thermal\t"
            + PanSheet.TOOL_HZ + " Hz blade\t" + number(1000 * PanSheet.RADIUS)
            + " mm radius\tstroke endpoints in mm\t0.9 s sweep\t0.1 s clear\n";
    private static final String INGREDIENT_HEADER = tinHeader("0.1.6",12,4) + SHEET;
    private static final String INGREDIENT_FINE = tinHeader("0.1.6",24,8) + SHEET;
    private static final String FLOW = "# FlowLayer-v1\tgrid per action\t25 Hz thermal\tadaptive transport\tmm, g, C\tdouble_cream-v1\n";
    private static final String HEADER = tinHeader("0.1.7", SpatialTin.LAYERS, SpatialTin.HZ) + SHEET + FLOW;
    private static final String FINE_HEADER = tinHeader("0.1.7", SpatialTin.FINE_LAYERS, SpatialTin.FINE_HZ) + SHEET + FLOW;

    private static final String MATERIAL_HEADER = tinHeader("0.1.5", 12, 4) + SHEET;
    private static final String MATERIAL_FINE = tinHeader("0.1.5", 24, 8) + SHEET;
    private static final String PAN_HEADER = tinHeader("0.1.4", 12, 4) + SHEET;
    private static final String PAN_FINE = tinHeader("0.1.4", 24, 8) + SHEET;
    private static boolean fine(String header) {
        return header.equals(FINE_HEADER) || header.equals(INGREDIENT_FINE) || header.equals(MATERIAL_FINE) || header.equals(PAN_FINE) || header.equals(METAL_FINE);
    }

    private static boolean spatial(String header) {
        return current(header) || previous(header) || header.equals(MATERIAL_HEADER) || header.equals(MATERIAL_FINE)
                || header.equals(PAN_HEADER) || header.equals(PAN_FINE);
    }
    private static boolean previous(String h){return h.equals(INGREDIENT_HEADER)||h.equals(INGREDIENT_FINE);}
    private static boolean current(String header) {
        return header.equals(HEADER) || header.equals(FINE_HEADER);
    }
    private static final int ALPHA_MAGIC = 0x47534131; // GSA1
    private static final int MAGIC = 0x47534132; // GSA2
    private static final int RECORD_LIMIT = 256 * 1024;
    private static final int FRAME_LIMIT = 4 * 1024 * 1024;
    private static final String CHECKSUM = "# record_sha256\t";

    private record Item(String owner, List<String> ingredients) {
        Item plus(Item other, String result) {
            var all = new LinkedHashSet<>(ingredients);
            all.addAll(other.ingredients);
            return new Item(result, List.copyOf(all));
        }
    }

    // Logical actions only. Coalesce consecutive advances to remove display cadence.
    record Entry(long tick, String command, String description) {}
    private final ArrayList<Entry> entries = new ArrayList<>();
    private final Item[] items = new Item[SLOTS.size()];
    private final boolean[] stirring = new boolean[SLOTS.size()];
    private final int[] targets = new int[SLOTS.size()];
    private Kitchen kitchen = new Kitchen(1);
    private int actions;
    private PanSheet sheet;
    private FlowLayer flow;
    private int location = -1;
    private int spatialSeconds;
    private int age;
    // Signed extensions for spatial material already removed. The transfer into
    // the sheet cancels the export recorded by Kitchen, even after removal.
    private Kitchen.Account removed = new Kitchen.Account(0,0,0,0,0,0,0,0,0);
    private long tinStart = -1;
    private int exposure = 20;
    private boolean importedAlpha, importedPreview;
    private int tinLayers = SpatialTin.LAYERS, tinHz = SpatialTin.HZ;

    public Session() {
        Arrays.fill(targets, 20);
        var setup = new Kitchen.Zone[SLOTS.size()];
        for (int i = 0; i < setup.length; i++) setup[i] = zone(i, targets[i], false);
        kitchen.apply(setup);
    }

    private static Kitchen.Zone zone(int i, int temperature, boolean on) {
        var climate = switch (i) {
            case PAN -> new Environment(temperature, 5, 0.00012, 0.05);
            case OVEN -> new Environment(temperature, 1.8, 0.00018, 0.05);
            default -> new Environment(temperature, 0.5, 0.00002, 0.50);
        };
        return new Kitchen.Zone(SLOTS.get(i), climate, on ? Action.STIR : Action.REST, on ? STIR : 0);
    }

    private static int checked(int i) {
        if (i < 0 || i >= SLOTS.size()) throw new IllegalArgumentException("Unknown station");
        return i;
    }

    private Item require(int i) {
        var item = items[checked(i)];
        if (item == null) throw new IllegalArgumentException(SLOTS.get(i) + " is empty");
        return item;
    }

    public Observation at(int i) {
        var item = items[checked(i)];
        if (i == location) return flow==null?sheet.observe():flow.observe();
        return item == null ? null : kitchen.batch(item.owner);
    }

    /** Display label tracks admitted ingredients. Quantitative composition comes from at(). */
    public String name(int i) {
        var item = items[checked(i)];
        return item == null ? "Empty" : (i==location&&hasPour()?"Cream + ":"")+String.join(" + ", item.ingredients).replace('_', ' ');
    }

    public double seconds() { return kitchen.seconds(); }
    public int target(int i) { return targets[checked(i)]; }
    public boolean stirring(int i) { return stirring[checked(i)]; }
    /** One spatial sheet. It can rest on the board with the pan free for bulk use. */
    public int panStation() { return location; }
    public int panAge() { return age; }
    private long extendedAt = -1;
    public boolean extended() { return extendedAt >= 0; }
    /** One-way branch. Existing full files remain intact. Only the recording policy changes. */
    public boolean allowsExtended(){return !extended();}
    public void extend() {
        if (extended()) throw new IllegalStateException("Already using extended recording");
        if (sheet != null) sheet = sheet.currentWithReservoir();
        extendedAt = kitchen.tick();
    }

    public int spatialSecondsLeft() {
        return extended() ? MAX_SECONDS - (int)kitchen.tick() : MAX_PAN_SECONDS - spatialSeconds;
    }
    public PanSheet.Reading bed() { return sheet == null ? null : sheet.read(); }

    // Add the sheet's actual heat, conversion and signed material outlets,
    // cancelling only the internal transfer. No conservation term is inferred
    // from a discrepancy between inventories.
    private static Kitchen.Account include(Kitchen.Account a, Kitchen.Account b, boolean removed) {
        return new Kitchen.Account(a.inputKg(), a.inputJ(),
                a.storedKg() + (removed ? 0 : b.storedKg()),
                a.storedJ() + (removed ? 0 : b.storedJ()),
                a.electricJ()+b.electricJ(), a.boundaryJ()+b.boundaryJ(), a.conversionJ()+b.conversionJ(),
                a.exportedKg()-b.inputKg()+b.exportedKg()+(removed ? b.storedKg() : 0),
                a.exportedJ()-b.inputJ()+b.exportedJ()+(removed ? b.storedJ() : 0));
    }

    private static Kitchen.Account combined(Kitchen k, PanSheet bed, Kitchen.Account history) {
        var a = include(k.account(), history, false);
        if (bed != null) a = include(a, bed.account(), false);
        if (!(Math.abs(a.massErrorKg()) < 1e-9 && Math.abs(a.energyErrorJ()) < 1e-4))
            throw new IllegalStateException("Spatial kitchen balance exceeded tolerance");
        return a;
    }

    private static Kitchen.Account layerAccount(Kitchen k, FlowLayer layer, Kitchen.Account removed) {
        return combined(k,null,include(removed,layer.account(),false));
    }
    public Kitchen.Account account() { return flow==null?combined(kitchen,sheet,removed):layerAccount(kitchen,flow,removed); }
    public FlowLayer.Reading flow(){return flow==null?null:flow.read();}
    public FlowLayer.Budget flowBudget(){return flow==null?null:flow.budget();}
    public boolean hasPour(){return flow!=null&&flow.hasEmulsion();}
    double[] lastAdmission(){
        if(hasPour())for(var entry:entries.reversed())if(entry.command.startsWith("pour\t")){
            String[] f=entry.command.split("\t");
            return new double[]{Double.parseDouble(f[1]),Double.parseDouble(f[2]),Double.parseDouble(f[3]),Double.parseDouble(f[4])};
        }
        return new double[]{20,6,-28,0};
    }
    public boolean flowing(){return flow!=null;}
    private static void grid(int n){
        if(n!=21 && n!=33 && n!=49)throw new IllegalArgumentException("Flow grids are 21, 33 or 49");
    }
    private static void plate(int c){
        if(c<1||c>180)throw new IllegalArgumentException("Flow pan boundary must be 1–180 °C");
    }
    public void projectFlow(int n){
        canAct();grid(n);plate(targets[PAN]);
        var item=require(PAN);
        if(location!=-1||stirring[PAN]||spatialSecondsLeft()<=0)
            throw new IllegalStateException("Use a stationary bulk pan and a free spatial slot.");
        var next=kitchen.branch();
        next.apply(new Kitchen.Export(item.owner));
        var packet=next.history().getLast().before().getFirst().checkpoint().bytes();
        var candidate=FlowLayer.spread(packet,FlowLayer.Law.standard(n));
        layerAccount(next,candidate,removed);
        String hash=digest(candidate.save());
        kitchen=next;flow=candidate;location=PAN;age=0;actions++;
        record("flow\t"+n+"\t"+hash,"Flow pan · "+n+" × "+n+" finite volumes at 25 Hz");
    }
    public void pour(double grams,double temp,double xMm,double zMm){
        canAct();
        if(flow==null||location!=PAN)throw new IllegalStateException("Select Flow pan before adding the emulsion");
        byte[] packet=Pour.packet(grams,temp);
        var next=kitchen.branch();
        String name="pour"+entries.size();
        next.apply(new Kitchen.Import(name,"Pan",new Kitchen.Packet(packet)));
        next.apply(new Kitchen.Export(name));
        var candidate=flow.withEmulsion(packet,xMm/1000,zMm/1000,.043);
        layerAccount(next,candidate,removed);
        String hash=digest(candidate.save());
        kitchen=next;flow=candidate;actions++;
        record("pour\t"+grams+"\t"+temp+"\t"+xMm+"\t"+zMm+"\t"+hash,
            "Add "+number(grams)+" g double cream at "+number(temp)+" °C to ("+number(xMm)+", "+number(zMm)+") mm");
    }
    private byte[] extension(){return flow!=null?flow.save():sheet!=null?sheet.save():null;}

    private void bulk(int station) {
        if (checked(station) == location)
            throw new IllegalArgumentException("Spatial material supports whole transfers only. Use a spatula in the pan.");
    }

    private static void panTemperature(int celsius) {
        if (celsius < 0 || celsius > 220)
            throw new IllegalArgumentException("Spatial pan boundary must be 0 to 220 °C");
    }

    /** Project the current batch exactly once. The original packet remains in Core's history. */
    public void projectPan() {
        canAct();
        var item = require(PAN);
        if (location != -1) throw new IllegalArgumentException("Only one spatial preparation at a time");
        if (spatialSecondsLeft() == 0) throw new IllegalArgumentException("No spatial time remaining");
        if (stirring[PAN]) throw new IllegalArgumentException("Stop bulk stirring before spreading");
        panTemperature(targets[PAN]);
        var next = kitchen.branch();
        next.apply(new Kitchen.Export(item.owner));
        var receipt = next.history().getLast();
        var candidate = PanSheet.spread(receipt.before().getFirst().checkpoint().bytes());
        if (extended()) candidate = candidate.currentOnly();
        var balance = candidate.account();
        if (!(Math.abs(balance.inputKg()-receipt.removedKg()) < 1e-10
                && Math.abs(balance.inputJ()-receipt.removedJ()) < 1e-5))
            throw new IllegalStateException("Spatial transfer differs from exported batch");
        combined(next, candidate, removed);
        String fingerprint = digest(candidate.save());
        kitchen = next;
        sheet = candidate;
        location = PAN;
        age = 0;
        actions++;
        record("spread\tPan\t" + fingerprint, "Spread " + name(PAN) + " into spatial pan");
    }

    public org.gastronomica.CookingMedium film(){return sheet==null?null:sheet.medium();}

    /** Atomic paired admission, kept separate from bulk blending. */
    public void layer() {
        canAct();
        if(location!=-1 || spatialSecondsLeft()==0)throw new IllegalArgumentException("Spatial slot unavailable");
        if(stirring[PAN]||stirring[2])throw new IllegalArgumentException("Stop stirring Bowl and Pan before layering");
        panTemperature(targets[PAN]);
        var medium=require(PAN);
        var matrix=require(2);
        var next=kitchen.branch();
        next.apply(new Kitchen.Export(medium.owner));
        var f=next.history().getLast();
        next.apply(new Kitchen.Export(matrix.owner));
        var m=next.history().getLast();
        var candidate=PanSheet.overLiquid(m.before().getFirst().checkpoint().bytes(),f.before().getFirst().checkpoint().bytes());
        if(extended())candidate=candidate.currentWithReservoir();
        var b=candidate.account();
        if(Math.abs(b.inputKg()-m.removedKg()-f.removedKg())>1e-10 ||
           Math.abs(b.inputJ()-m.removedJ()-f.removedJ())>1e-5)
            throw new IllegalStateException("Layer inputs differ from exported inventories");
        combined(next,candidate,removed);
        String fingerprint=digest(candidate.save());
        kitchen=next;
        sheet=candidate;
        items[PAN]=matrix;
        items[2]=null;
        location=PAN;
        age=0;
        actions++;
        record("layer\tPan\t"+fingerprint,"Bowl over separate liquid film in Pan");
    }

    private void relocate(int to) {
        if(flow!=null)throw new IllegalStateException("Flow needs the pan. Cool in place or remove all.");
        if(film()!=null)throw new IllegalArgumentException("Cannot move both layers to Board. Cool in Pan or remove both.");
        canAct();
        if (to != PAN && to != BOARD) throw new IllegalArgumentException("Move spatial material between Pan and Board");
        if (items[to] != null || stirring[to])
            throw new IllegalArgumentException("Spatial transfer needs an empty station with bulk stirring off");
        if (to == PAN) panTemperature(targets[PAN]);
        int from = location;
        items[to] = items[from];
        items[from] = null;
        location = to;
        actions++;
        record("sheetMove\t" + SLOTS.get(from) + "\t" + SLOTS.get(to),
                "Move spatial material from " + SLOTS.get(from) + " to " + SLOTS.get(to));
    }

    private void discardSheet() {
        canAct();
        var history = include(removed, flow==null?sheet.account():flow.account(), true);
        combined(kitchen, null, history);
        String fingerprint = digest(extension());
        String station = SLOTS.get(location);
        items[location] = null;
        sheet = null;flow=null;
        location = -1;
        age = 0;
        removed = history;
        actions++;
        record("sheetExport\t" + station + "\t" + fingerprint, "Remove spatial material from " + station);
    }

    /** A complete action advances the common clock by exactly one second. Positions in mm. */
    public void stroke(double x0, double z0, double x1, double z1) {
        canAct();
        if (location != PAN) throw new IllegalArgumentException("Spatula needs spatial material in Pan");
        var stroke = new PanSheet.Stroke(x0 / 1000, z0 / 1000, x1 / 1000, z1 / 1000);
        long start = kitchen.tick();
        integrate(1, stroke);
        actions++;
        entries.add(new Entry(start, "stroke\t" + x0 + "\t" + z0 + "\t" + x1 + "\t" + z1,
                "Spatula (" + number(x0) + ", " + number(z0) + ") → (" + number(x1) + ", "
                        + number(z1) + ") mm · 1 s"));
    }
    public List<String> log() {
        return entries.stream().map(e -> e.tick + " s   " + e.description).toList();
    }

    String[] initialTin() {
        for (var item : entries) if (item.command.startsWith("tin\t")) return item.command.split("\t");
        return new String[]{"tin","10","15","15","20"};
    }
    public boolean importedEarlier() { return importedAlpha || importedPreview;}
    public boolean importedAlpha() { return importedAlpha; }
    public CellularSlab.Reading slab() {
        return tinStart < 0 ? null : kitchen.body(SpatialTin.OWNER);
    }
    public int tinElapsedSeconds() { return tinStart < 0 ? 0 : (int)(kitchen.tick() - tinStart); }
    public int tinTarget() { return exposure; }

    /** Before admission these return the default pair. Admission fixes both for this tin. */
    public int tinLayers() { return tinLayers; }
    public int tinHz() { return tinHz; }

    public void addTin(double flourG, double waterG, double eggG, double temperatureC) {
        addTin(flourG, waterG, eggG, temperatureC, SpatialTin.LAYERS, SpatialTin.HZ);
    }

    public void addTin(double flourG, double waterG, double eggG, double temperatureC,
                       int layers, int hz) {
        if (tinStart >= 0) throw new IllegalArgumentException("This kitchen already has a tin");
        apply(SpatialTin.admission(flourG, waterG, eggG, temperatureC, layers, hz));
        tinLayers = layers;
        tinHz = hz;
        tinStart = kitchen.tick();
        record("tin\t" + flourG + "\t" + waterG + "\t" + eggG + "\t" + temperatureC,
                "Admit tin with " + number(flourG) + " g flour, " + number(waterG) + " g water, "
                        + number(eggG) + " g egg at " + number(temperatureC) + " °C"
                        + (layers == SpatialTin.FINE_LAYERS ? " (24 layers, 8 Hz)" : ""));
    }

    public void tinHeat(int celsius) {
        if (tinStart < 0) throw new IllegalArgumentException("Admit a tin before changing its exposure");
        apply(new Kitchen.Expose(SpatialTin.OWNER, SpatialTin.climate(celsius)));
        exposure = celsius;
        record("tinHeat\t" + celsius, "Set tin exposure to " + celsius + " °C");
    }

    private static String number(double x) {
        String s = Double.toString(x);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private void record(String command, String description) {
        entries.add(new Entry(kitchen.tick(), command, description));
    }

    private void canAct() {
        if (actions >= MAX_ACTIONS) throw new IllegalArgumentException("Session limit of 512 actions reached");
    }

    private void apply(Kitchen.Task... operations) {
        canAct();
        kitchen.apply(operations);
        actions++;
    }

    // Stage display metadata first. Kitchen.apply and advanceTo each commit atomically.
    public void add(int i, String ingredient, double grams, double celsius) {
        bulk(i);
        String dest = SLOTS.get(i);
        if (ingredient == null || !INGREDIENTS.contains(ingredient))
            throw new IllegalArgumentException("Unsupported bulk ingredient");
        var raw = new Mixture().add(Ingredients.builtIn().get(ingredient), grams / 1000, celsius);
        var incoming = new Item("in" + entries.size(), List.of(ingredient));
        var admit = new Kitchen.Import(incoming.owner, dest, new Kitchen.Packet(raw.save()));
        Item result;
        if (items[i] == null) {
            result = incoming;
            apply(admit);
        } else {
            result = items[i].plus(incoming, "mix" + entries.size());
            apply(admit, new Kitchen.Blend(items[i].owner, incoming.owner, result.owner, dest));
        }
        items[i] = result;
        record("add\t" + dest + "\t" + ingredient + "\t" + grams + "\t" + celsius,
                "Add " + number(grams) + " g " + ingredient.replace('_', ' ') + " at "
                        + number(celsius) + " °C to " + dest);
    }

    public void move(int from, int to) {
        var donor = require(from);
        String dest = SLOTS.get(checked(to));
        if (from == to) throw new IllegalArgumentException("Choose a different destination");
        if (from == location) {
            relocate(to);
            return;
        }
        bulk(to);
        boolean blend = items[to] != null;
        Item result;
        if (blend) {
            result = items[to].plus(donor, "mix" + entries.size());
            apply(new Kitchen.Blend(items[to].owner, donor.owner, result.owner, dest));
        } else {
            result = donor;
            apply(new Kitchen.Move(donor.owner, dest));
        }
        items[from] = null;
        items[to] = result;
        record("move\t" + SLOTS.get(from) + "\t" + dest,
                (blend ? "Blend " : "Move ") + SLOTS.get(from) + " into " + dest);
    }

    public void split(int from, int to, double fraction) {
        var donor = require(from);
        String dest = SLOTS.get(checked(to));
        bulk(from);
        bulk(to);
        if (items[to] != null) throw new IllegalArgumentException("Split needs an empty destination");
        var part = new Item("part" + entries.size(), donor.ingredients);
        apply(new Kitchen.Divide(donor.owner, part.owner, fraction),
                new Kitchen.Move(part.owner, dest));
        items[to] = part;
        record("split\t" + SLOTS.get(from) + "\t" + dest + "\t" + fraction,
                "Split " + java.math.BigDecimal.valueOf(fraction).movePointRight(2).stripTrailingZeros()
                        .toPlainString() + "% from " + SLOTS.get(from) + " into " + dest);
    }

    public void remove(int i) {
        var item = require(i);
        if (i == location) {
            discardSheet();
            return;
        }
        String label = name(i);
        apply(new Kitchen.Export(item.owner));
        items[i] = null;
        record("remove\t" + SLOTS.get(i), "Remove " + label + " from " + SLOTS.get(i));
    }

    public void heat(int i, int celsius) {
        if (i != PAN && i != OVEN) throw new IllegalArgumentException("Only Pan and Oven have heat controls");
        if (celsius < 0 || celsius > 350) throw new IllegalArgumentException("Choose 0 to 350 °C");
        if (i == PAN && location == PAN) { if(flow!=null)plate(celsius); else panTemperature(celsius); }
        apply(zone(i, celsius, stirring[i]));
        targets[i] = celsius;
        record("heat\t" + SLOTS.get(i) + "\t" + celsius, "Set " + SLOTS.get(i) + " to " + celsius + " °C");
    }

    public void stir(int i, boolean on) {
        bulk(i);
        apply(zone(i, targets[i], on));
        stirring[i] = on;
        record("stir\t" + SLOTS.get(i) + "\t" + on, (on ? "Start" : "Stop") + " stirring at " + SLOTS.get(i));
    }

    private void integrate(int wholeSeconds, PanSheet.Stroke stroke) {
        if (wholeSeconds < 0) throw new IllegalArgumentException("Cannot advance backwards");
        if (wholeSeconds == 0) return;
        long start = kitchen.tick();
        if (wholeSeconds > MAX_SECONDS - start)
            throw new IllegalArgumentException("Session would exceed 24 simulated hours");
        if (tinStart >= 0 && wholeSeconds > MAX_TIN_SECONDS - tinElapsedSeconds())
            throw new IllegalArgumentException("This step would exceed 900 s since tin admission");
        if (location == -1) {
            kitchen.advanceTo(start + wholeSeconds);
            return;
        }
        if (wholeSeconds > spatialSecondsLeft())
            throw new IllegalArgumentException("Spatial time limit, " + spatialSecondsLeft() + " s left. "+(allowsExtended()?"Use Extend or remove the sheet.":"Remove both layers to continue."));
        // The subsystems have no mutual fluxes. Advance independent branches
        // at the same declared boundaries, then publish both or neither.
        Kitchen next = kitchen.branch();
        next.advanceTo(start + wholeSeconds);
        if(flow!=null){
            var candidate=flow.evolved(targets[PAN],wholeSeconds,stroke);
            layerAccount(next,candidate,removed);flow=candidate;
        }else{
            var candidate = sheet.branch();
            for (int i = 0; i < wholeSeconds; i++) candidate.advance(targets[location], location == BOARD, stroke);
            combined(next, candidate, removed);
            sheet = candidate;
        }
        kitchen = next;
        age += wholeSeconds;
        spatialSeconds += wholeSeconds;
    }

    public void advance(int wholeSeconds) {
        if (wholeSeconds == 0) return;
        long start = kitchen.tick();
        integrate(wholeSeconds, null);
        if (!entries.isEmpty() && entries.getLast().command.startsWith("advance\t"))
            start = entries.removeLast().tick;
        long duration = kitchen.tick() - start;
        entries.add(new Entry(start, "advance\t" + duration, "Advance " + duration + " s"));
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private byte[] recordBytes(byte[] frame) {
        return recordBytes(frame, tinLayers == SpatialTin.FINE_LAYERS ? FINE_HEADER : HEADER);
    }

    private byte[] recordBytes(byte[] frame, String header) {
        var text = new StringBuilder(header);
        text.append("# initial_zone\tname\tambient_C\tconductance_W_K\tevaporation_kg_s\tRH\n");
        for (int i = 0; i < SLOTS.size(); i++) {
            var e = zone(i, 20, false).boundary();
            text.append("# zone\t").append(SLOTS.get(i)).append('\t').append(e.ambientC())
                    .append('\t').append(e.conductanceWPerK()).append('\t').append(e.evaporationKgPerS())
                    .append('\t').append(e.relativeHumidity()).append('\n');
        }
        text.append("# seconds\taction\targuments\n");
        for (var e : entries) text.append(e.tick).append('\t').append(e.command).append('\n');
        text.append("# elapsed_s\t").append(kitchen.tick()).append('\n');
        text.append("# final_zone\tname\ttarget_C\tstir\towner\tingredients\tkg\tbulk_C\n");
        for (int i = 0; i < SLOTS.size(); i++) {
            text.append("# state\t").append(SLOTS.get(i)).append('\t').append(targets[i])
                    .append('\t').append(stirring[i]);
            if (items[i] != null) {
                var o = at(i);
                text.append('\t').append(items[i].owner).append('\t').append(String.join("+", items[i].ingredients)).append(i==location&&hasPour()?"+double_cream":"")
                        .append('\t').append(o.massKg()).append('\t').append(o.temperatureC());
            }
            text.append('\n');
        }
        if (tinStart >= 0) {
            var r = slab();
            text.append("# tin_state\t").append(tinStart).append('\t').append(exposure)
                    .append('\t').append(r.seconds()).append('\t').append(r.tinC()).append('\n');
            text.append("# tin_balance\t").append(r.balance()).append('\n');
            for (var layer : r.layers()) text.append("# layer\t").append(layer).append('\n');
        }
        if (sheet != null) {
            var r = sheet.read();
            text.append("# sheet\t").append(SLOTS.get(location)).append('\t').append(age).append('\t')
                    .append(r.massKg()).append('\t').append(r.temperatureC()).append('\t')
                    .append(r.parcels().size()).append('\t').append(r.contactM2()).append('\t')
                    .append(r.turns()).append('\t').append(r.formed()).append('\t').append(r.broken()).append('\n');
            if(film()!=null)text.append("# film_kg_C_J_to_matrix_J\t").append(film().massKg()).append('\t')
                    .append(film().temperatureC()).append('\t').append(film().enthalpyJ()).append('\t').append(film().toFoodJ()).append('\n');
            text.append("# sheet_balance\t").append(sheet.account()).append('\n');
            text.append("# sheet_sha256\t").append(digest(sheet.save())).append('\n');
        }
        if(flow!=null){
            var r=flow.read();
            text.append("# flow_law\t").append(flow.law()).append('\n');
            text.append("# flow_balance\t").append(flow.account()).append('\n');
            text.append("# flow_emulsion_kg_matrix_set\t").append(r.emulsionKg()).append('\t').append(r.setting()).append('\n');
            text.append("# flow_transfers\t").append(flow.budget()).append('\n');
            text.append("# flow_sha256\t").append(digest(flow.save())).append('\n');
        }
        text.append("# account\t").append(account()).append('\n');
        text.append("# kitchen_sha256\t").append(digest(frame)).append('\n');
        String hash = digest(text.toString().getBytes(UTF_8));
        return text.append(CHECKSUM).append(hash).append('\n').toString().getBytes(UTF_8);
    }

    private static int station(String value) { return checked(SLOTS.indexOf(value)); }

    // In-memory replay uses the exact record commands and canonical snapshots.
    // No presentation state or new fields are written to the 0.1.7 formats.
    List<Entry> recording() {
        if (extended()) throw new IllegalStateException("Extended stores the current state only. No full replay.");
        return List.copyOf(entries);
    }

    void replayEntry(Entry entry, boolean fine) {
        execute(entry.tick + "\t" + entry.command, fine);
        if (!entries.getLast().command.equals(entry.command))
            throw new IllegalStateException("Replay command mismatch at " + entry.tick + " s");
    }

    Session replayCopy() {
        if (extended()) throw new IllegalStateException("Full recording required");
        var s = new Session();
        s.kitchen = kitchen.branch();
        s.entries.addAll(entries);
        System.arraycopy(items,0,s.items,0,items.length);
        System.arraycopy(targets,0,s.targets,0,targets.length);
        System.arraycopy(stirring,0,s.stirring,0,stirring.length);
        s.actions=actions;
        s.sheet=sheet==null ? null : sheet.branch();
        s.flow=flow==null ? null : flow.branch();
        s.location=location; s.spatialSeconds=spatialSeconds; s.age=age; s.removed=removed;
        s.exposure=exposure; s.tinStart=tinStart; s.tinLayers=tinLayers; s.tinHz=tinHz;
        s.importedAlpha=importedAlpha; s.importedPreview=importedPreview;
        return s;
    }

    record Reference(byte[] kitchen, byte[] spatial, byte[] record) {
        void check(Session s) {
            var frame=s.kitchen.save();
            if (!Arrays.equals(kitchen,frame) || !Arrays.equals(spatial,s.extension())
                    || !Arrays.equals(record,s.recordBytes(frame)))
                throw new IllegalStateException("Playback differs from the original kitchen");
        }
    }
    Reference reference() {
        var frame=kitchen.save();
        return new Reference(frame, extension(), recordBytes(frame));
    }

    // DCW passes validated prescriptions rather than copied result hashes.
    // The original command implementation must generate fresh fingerprints.
    void prescribe(String command, boolean fine) {
        if (extended()) throw new IllegalStateException("Full recording required");
        execute(kitchen.tick() + "\t" + command, fine);
    }

    private void execute(String line, boolean fine) {
        String[] f = line.split("\t", -1);
        if (Long.parseLong(f[0]) != kitchen.tick()) throw new IllegalArgumentException("Action out of order");
        switch (f[1]) {
            case "add" -> add(station(f[2]), f[3], Double.parseDouble(f[4]), Double.parseDouble(f[5]));
            case "move" -> move(station(f[2]), station(f[3]));
            case "split" -> split(station(f[2]), station(f[3]), Double.parseDouble(f[4]));
            case "remove" -> remove(station(f[2]));
            case "heat" -> heat(station(f[2]), Integer.parseInt(f[3]));
            case "stir" -> stir(station(f[2]), Boolean.parseBoolean(f[3]));
            case "tin" -> addTin(Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                    Double.parseDouble(f[4]), Double.parseDouble(f[5]),
                    fine ? SpatialTin.FINE_LAYERS : SpatialTin.LAYERS, fine ? SpatialTin.FINE_HZ : SpatialTin.HZ);
            case "tinHeat" -> tinHeat(Integer.parseInt(f[2]));
            case "advance" -> advance(Integer.parseInt(f[2]));
            case "flow" -> projectFlow(Integer.parseInt(f[2]));
            case "pour" -> pour(Double.parseDouble(f[2]),Double.parseDouble(f[3]),Double.parseDouble(f[4]),Double.parseDouble(f[5]));
            case "layer" -> layer();
            case "spread" -> projectPan();
            case "sheetMove" -> move(station(f[2]), station(f[3]));
            case "sheetExport" -> remove(station(f[2]));
            case "stroke" -> stroke(Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                    Double.parseDouble(f[4]), Double.parseDouble(f[5]));
            default -> throw new IllegalArgumentException("Unknown Studio operation");
        }
    }

    private static String knownHeader(String text) throws IOException {
        for (String header : List.of(HEADER, FINE_HEADER, INGREDIENT_HEADER, INGREDIENT_FINE, MATERIAL_HEADER, MATERIAL_FINE, PAN_HEADER, PAN_FINE, METAL_HEADER, METAL_FINE, ROOM_HEADER, STATION_HEADER, ALPHA_HEADER))
            if (text.startsWith(header)) return header;
        throw new IOException("Wrong Studio version, Core version or tin resolution");
    }

    /** Bound solver work before running even the first recorded command. */
    private static String[] preflight(String text, String header) throws IOException {
        boolean alpha = header.equals(ALPHA_HEADER);
        int end = text.lastIndexOf(CHECKSUM);
        if (end < 0 || !text.substring(end).equals(CHECKSUM + digest(text.substring(0, end).getBytes(UTF_8)) + "\n"))
            throw new IOException("Studio record checksum mismatch");
        String[] lines = text.split("\n");
        if (lines.length > 2 * MAX_ACTIONS + 64) throw new IOException("Too many record lines");
        int time = 0, actions = 0, tin = -1, sheetTime = 0;
        boolean active = false;
        for (String line : lines) {
            if (line.length() > 1024) throw new IOException("Record line too long");
            if (line.startsWith("#")) continue;
            String[] fields = line.split("\t", 4);
            try {
                if (fields.length < 3 || Integer.parseInt(fields[0]) != time)
                    throw new IOException("Action out of order");
                if (fields[1].equals("advance")) {
                    int duration = Integer.parseInt(fields[2]);
                    if (duration <= 0 || duration > MAX_SECONDS - time)
                        throw new IOException("Invalid replay duration");
                    time += duration;
                    if (active) sheetTime += duration;
                } else {
                    if (++actions > MAX_ACTIONS) throw new IOException("Too many actions");
                    if (fields[1].equals("tin")) {
                        if (alpha || tin >= 0) throw new IOException("Invalid tin admission");
                        tin = time;
                    }
                    if (fields[1].equals("tinHeat") && tin < 0) throw new IOException("No tin to expose");
                    switch (fields[1]) {
                        case "pour" -> { if(!active||!current(header))throw new IOException("Invalid emulsion admission"); }
                        case "spread", "layer", "flow" -> {
                            if(fields[1].equals("flow")&&!current(header))throw new IOException("Invalid flow version");
                            if (fields[1].equals("layer") && !current(header) && !previous(header)) throw new IOException("Layer requires 0.1.6");
                            if (active || !spatial(header)) throw new IOException("Invalid spatial admission");
                            active = true;
                        }
                        case "sheetMove", "sheetExport", "stroke" -> {
                            if (!active) throw new IOException("No spatial preparation");
                            if (fields[1].equals("sheetExport")) active = false;
                            if (fields[1].equals("stroke")) { time++; sheetTime++; }
                        }
                    }
                }
                if (time > MAX_SECONDS || sheetTime > MAX_PAN_SECONDS)
                    throw new IOException("Spatial or kitchen time limit exceeded");
                if (tin >= 0 && time - tin > MAX_TIN_SECONDS) throw new IOException("Tin time limit exceeded");
            } catch (NumberFormatException e) {
                throw new IOException("Invalid time in Studio record", e);
            }
        }
        if (tin < 0 && fine(header)) throw new IOException("Fine grid without a tin admission");
        return lines;
    }

    /** Reconstruct independently using public commands, then check every exported byte. */
    private static Session replay(byte[] bytes) throws IOException {
        var text = new String(bytes, UTF_8);
        var header = knownHeader(text);
        var lines = preflight(text, header);
        var result = new Session();
        result.importedAlpha = header.equals(ALPHA_HEADER);
        result.importedPreview = !result.importedAlpha && !current(header);
        int lineNumber = 0;
        try {
            for (String line : lines) {
                lineNumber++;
                if (!line.startsWith("#")) result.execute(line, fine(header));
            }
        } catch (RuntimeException error) {
            throw new IOException("Invalid action at line " + lineNumber, error);
        }
        if (!Arrays.equals(bytes, result.recordBytes(result.kitchen.save(), header)))
            throw new IOException("Replay disagrees with the recorded settings, actions or final Kitchen");
        return result;
    }

    public static Session replay(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            var bytes = in.readNBytes(RECORD_LIMIT + 1);
            if (bytes.length > RECORD_LIMIT) throw new IOException("Record too large");
            return replay(bytes);
        }
    }

    public void verify() {
        try {
            if (extended()) {
                checkedSnapshot();
                return;
            }
            var original = kitchen.save();
            var copy = replay(recordBytes(original));
            if (!Arrays.equals(original, copy.kitchen.save()))
                throw new IllegalStateException("Kitchen checkpoint differs after replay");
        } catch (IOException failure) {
            throw new IllegalStateException(failure.getMessage(), failure);
        }
    }

    private static byte[] section(DataInputStream in, int limit) throws IOException {
        int length = in.readInt();
        if (length <= 0 || length > limit) throw new IOException("Bad session section length");
        var bytes = in.readNBytes(length);
        if (bytes.length != length) throw new IOException("Truncated session");
        return bytes;
    }

    // GSX1 is a local continuation, not a replay certificate. Retain bounded user
    // commands for inspection, never execute their contents while opening a file.
    private static final int EXT_MAGIC = 0x47535831; // GSX1
    private static final int SNAPSHOT_LIMIT = 2 * FRAME_LIMIT + 1024 * 1024;

    private static void putFrame(DataOutputStream out, byte[] bytes) throws IOException {
        if (bytes.length > FRAME_LIMIT) throw new IOException("Current frame exceeds size limit");
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private byte[] currentFrame() throws IOException {
        return currentFrame(tinLayers == SpatialTin.FINE_LAYERS ? FINE_HEADER : HEADER);
    }
    private byte[] currentFrame(String version) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeUTF(version);
            out.writeLong(extendedAt);
            putFrame(out, kitchen.save());
            out.writeInt(location);
            if (location != -1) putFrame(out, extension());
            // Only nonzero components after a spatial export.
            out.writeDouble(removed.boundaryJ());
            out.writeDouble(removed.conversionJ());
            out.writeDouble(removed.exportedKg());
            out.writeDouble(removed.exportedJ());
            for (int i = 0; i < SLOTS.size(); i++) {
                out.writeInt(targets[i]);
                out.writeBoolean(stirring[i]);
                var item = items[i];
                out.writeBoolean(item != null);
                if (item != null) {
                    out.writeUTF(item.owner);
                    out.writeUTF(String.join("+", item.ingredients));
                }
            }
            out.writeInt(entries.size());
            for (Entry entry : entries) {
                out.writeLong(entry.tick);
                out.writeUTF(entry.command);
                out.writeUTF(entry.description);
            }
        }
        if (buffer.size() > SNAPSHOT_LIMIT) throw new IOException("Checkpoint exceeds size limit");
        return buffer.toByteArray();
    }

    private byte[] checkedSnapshot() throws IOException {
        var bytes = currentFrame();
        // Fail before replacing any file if the state cannot be restored exactly.
        fromFrame(bytes);
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeInt(EXT_MAGIC);
            out.writeInt(bytes.length);
            out.write(bytes);
            out.write(digest(bytes).getBytes(UTF_8));
        }
        return buffer.toByteArray();
    }

    private static Session readSnapshot(DataInputStream in) throws IOException {
        byte[] bytes = section(in, SNAPSHOT_LIMIT);
        if (!Arrays.equals(in.readNBytes(64), digest(bytes).getBytes(UTF_8)) || in.read() != -1)
            throw new IOException("Extended checkpoint checksum or length mismatch");
        return fromFrame(bytes);
    }

    private static Session fromFrame(byte[] bytes) throws IOException {
        var s = new Session();
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            String header = in.readUTF();
            s.importedPreview=previous(header);
            if (!current(header)&&!s.importedPreview) throw new IOException("Unknown extended checkpoint version or solver settings");
            if (fine(header)) {
                s.tinLayers = SpatialTin.FINE_LAYERS;
                s.tinHz = SpatialTin.FINE_HZ;
            }
            s.extendedAt = in.readLong();
            s.kitchen = Kitchen.restore(section(in, FRAME_LIMIT));
            if (s.kitchen.hz() != 1 || s.kitchen.tick() > MAX_SECONDS || !s.kitchen.pending().isEmpty()
                    || s.extendedAt < 0 || s.extendedAt > s.kitchen.tick())
                throw new IOException("Invalid extended clock or pending operations");
            s.location = in.readInt();
            if (s.location != -1) {
                if (s.location != PAN && s.location != BOARD) throw new IOException("Invalid sheet location");
                byte[] state=section(in,FRAME_LIMIT);
                if(state.length>=4&&java.nio.ByteBuffer.wrap(state).getInt()==0x464c5931){
                    if(s.importedPreview||s.location!=PAN)throw new IOException("Invalid layer placement");
                    s.flow=FlowLayer.restore(state);s.age=s.flow.seconds();
                    grid(s.flow.law().n());
                    if(!s.flow.law().equals(FlowLayer.Law.standard(s.flow.law().n())))throw new IOException("Unknown flow law");
                }else{
                    s.sheet=PanSheet.restoreCurrent(state);s.age=s.sheet.read().seconds();
                    if(s.film()!=null&&(s.location!=PAN||s.importedPreview))throw new IOException("Invalid film");
                }
            }
            s.removed = new Kitchen.Account(0,0,0,0,0, in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble());
            var owners = new LinkedHashSet<>(s.kitchen.batches());
            for (int i = 0; i < SLOTS.size(); i++) {
                int c = s.targets[i] = in.readInt();
                s.stirring[i] = in.readBoolean();
                if (c < 0 || c > 350 || (i < PAN && c != 20)) throw new IOException("Invalid heat setting");
                if (in.readBoolean()) {
                    String owner = in.readUTF();
                    var names = List.of(in.readUTF().split("\\+", -1));
                    if (!owner.matches("(in|mix|part)[0-9]{1,4}") || names.size() > INGREDIENTS.size()
                            || !INGREDIENTS.containsAll(names) || new LinkedHashSet<>(names).size() != names.size())
                        throw new IOException("Invalid material label");
                    if (i != s.location && (!owners.remove(owner) || !s.kitchen.location(owner).equals(SLOTS.get(i))))
                        throw new IOException("Inconsistent material owner");
                    s.items[i] = new Item(owner, names);
                }
            }
            if (!owners.isEmpty() || (s.location != -1 && (s.items[s.location] == null || s.stirring[s.location]
                    || s.kitchen.batches().contains(s.items[s.location].owner))))
                throw new IOException("Inconsistent preparation inventory");
            if (s.flow!=null)plate(s.targets[PAN]);else if (s.location == PAN) panTemperature(s.targets[PAN]);
            s.readLog(in);
            s.account();
            if (in.read() != -1 || !Arrays.equals(bytes, s.currentFrame(header)))
                throw new IOException("Noncanonical extended checkpoint");
        }
        return s;
    }

    private void readLog(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_ACTIONS * 2 + 1) throw new IOException("Invalid entry count");
        int time = 0, start = -1, station = -1, flowN=0; boolean poured=false, wet=false;
        for (int i = 0; i < count; i++) {
            var e = new Entry(in.readLong(), in.readUTF(), in.readUTF());
            if (e.tick != time || e.command.length() > 1024 || e.description.length() > 2048
                    || e.command.indexOf('\n') >= 0 || e.description.indexOf('\n') >= 0)
                throw new IOException("Invalid log entry");
            String[] f = e.command.split("\t", -1);
            int duration = 0;
            if (f.length < 2) throw new IOException("Incomplete log entry");
            if (!f[0].equals("advance") && ++actions > MAX_ACTIONS) throw new IOException("Too many actions");
            switch (f[0]) {
                case "advance" -> {
                    duration = Integer.parseInt(f[1]);
                    if (duration <= 0) throw new IOException("Invalid duration");
                }
                case "flow" -> {
                    if(station!=-1||importedPreview||f.length!=3)throw new IOException("Unexpected flow");
                    flowN=Integer.parseInt(f[1]);grid(flowN);station=PAN;start=time;
                }
                case "pour" -> {
                    if(flowN==0||poured||f.length!=6)throw new IOException("Invalid feed");
                    Pour.packet(Double.parseDouble(f[1]),Double.parseDouble(f[2]));
                    if(!(Math.hypot(Double.parseDouble(f[3]),Double.parseDouble(f[4]))<=70))throw new IOException("Invalid centre");
                    poured=true;
                }
                case "spread","layer" -> {
                    wet=f[0].equals("layer");
                    if(wet&&importedPreview)throw new IOException("Invalid version");
                    if (station != -1 || !f[1].equals("Pan")) throw new IOException("Unexpected projection");
                    station = PAN;
                    start = time;
                }
                case "sheetMove", "sheetExport" -> {
                    if (station != station(f[1])) throw new IOException("Unexpected sheet transfer");
                    if (f[0].equals("sheetExport")) {station = -1;flowN=0;poured=wet=false;}
                    else {
                        if (wet || flowN!=0 || f.length != 3 || station(f[2]) != (station == BOARD ? PAN : BOARD))
                            throw new IOException("Invalid sheet move");
                        station = station(f[2]);
                    }
                }
                case "stroke" -> {
                    if (station != PAN) throw new IOException("Stroke outside pan");
                    duration = 1;
                }
                case "tin" -> {
                    if (tinStart >= 0 || f.length != 5) throw new IOException("Invalid tin entry");
                    SpatialTin.admission(Double.parseDouble(f[1]), Double.parseDouble(f[2]),
                            Double.parseDouble(f[3]), Double.parseDouble(f[4]), tinLayers, tinHz);
                    tinStart = time;
                }
                case "tinHeat" -> {
                    if (tinStart < 0) throw new IOException("Missing tin");
                    exposure = Integer.parseInt(f[1]);
                    SpatialTin.climate(exposure);
                }
                case "add", "move", "remove", "split", "heat", "stir" -> station(f[1]);
                default -> throw new IOException("Unsupported extended operation");
            }
            if (duration > MAX_SECONDS - time) throw new IOException("Excess duration");
            if (station != -1) spatialSeconds += duration;
            time += duration;
            entries.add(e);
        }
        if (flowN!=(flow==null?0:flow.law().n())||poured!=hasPour()||wet!=(film()!=null))throw new IOException("Mismatched spatial history");
        if (time != kitchen.tick() || station != location || (location!=-1 && age != time - start))
            throw new IOException("Inconsistent station or sheet clock");
        if (tinStart < 0) {
            if (!kitchen.bodies().isEmpty() || tinLayers != SpatialTin.LAYERS) throw new IOException("Unrecorded tin");
        } else if (tinElapsedSeconds() > MAX_TIN_SECONDS || kitchen.bodies().size() != 1
                || !kitchen.climate(SpatialTin.OWNER).equals(SpatialTin.climate(exposure))
                || slab().layers().size() != tinLayers || slab().seconds() != tinElapsedSeconds())
            throw new IOException("Tin state differs from recorded controls");
    }


    /** Full saves require independent replay. Extended saves require an exact snapshot round trip. */
    public static Session load(Path file) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(file))) {
            int magic = in.readInt();
            if (magic == EXT_MAGIC) return readSnapshot(in);
            if (magic != MAGIC && magic != ALPHA_MAGIC) throw new IOException("Unknown Studio session version");
            byte[] actions = section(in, RECORD_LIMIT);
            byte[] frame = section(in, FRAME_LIMIT);
            var result = replay(actions);
            byte[] extension = result.location == -1 ? null : section(in, FRAME_LIMIT);
            if (in.read() != -1) throw new IOException("Unexpected data after session");
            if (!Arrays.equals(extension, result.extension()))
                throw new IOException("Saved spatial sheet differs from replay");
            if ((magic == ALPHA_MAGIC) != result.importedAlpha) throw new IOException("Session version mismatch");
            if (!Arrays.equals(frame, result.kitchen.save()))
                throw new IOException("Saved Kitchen differs from replay");
            result.kitchen = Kitchen.restore(frame);
            return result;
        } catch (RuntimeException failure) {
            throw new IOException("Invalid Kitchen checkpoint", failure);
        }
    }

    public void save(Path file) throws IOException {
        if (extended()) {
            write(file, checkedSnapshot(), null, null);
            return;
        }
        var frame = kitchen.save();
        write(file, recordBytes(frame), frame, extension());
    }

    public void export(Path file) throws IOException {
        if (extended()) throw new IOException("Extended mode supports checkpoint saves only. No replay export.");
        write(file, recordBytes(kitchen.save()), null, null);
    }

    private static void write(Path file, byte[] record, byte[] frame, byte[] sheet) throws IOException {
        if (sheet != null && sheet.length > FRAME_LIMIT) throw new IOException("Spatial sheet exceeds file size limit");
        boolean checkpoint = record.length >= 4 && java.nio.ByteBuffer.wrap(record).getInt() == EXT_MAGIC;
        if (record.length > (checkpoint ? SNAPSHOT_LIMIT + 72 : RECORD_LIMIT) || (frame != null && frame.length > FRAME_LIMIT))
            throw new IOException("Session exceeds file size limits");
        Path destination = file.toAbsolutePath();
        // Earlier formats are import-only. Check the raw payload after any binary prefix.
        if (Files.exists(destination)) {
            try (var input = Files.newInputStream(destination)) {
                var header = input.readNBytes(PAN_HEADER.length()+8);
                int magic = header.length >= 4 ? java.nio.ByteBuffer.wrap(header).getInt() : 0;
                if ((magic == EXT_MAGIC) != checkpoint && header.length != 0)
                    throw new IOException("Choose a new filename to keep full recordings and extended checkpoints separate");
                int prefix = magic == MAGIC ? 8 : 0;
                String old = header.length < prefix ? "" : new String(header, prefix, header.length - prefix, UTF_8);
                if (magic==EXT_MAGIC && header.length>10) {
                    try(var h=new DataInputStream(new ByteArrayInputStream(header,8,header.length-8))){
                        h.readUnsignedShort();
                        if(new String(h.readAllBytes(),UTF_8).startsWith("# Gastronomica Studio\t0.1.6-"))
                            throw new IOException("Save the new branch under a fresh filename");
                    }
                }
                if (old.startsWith(INGREDIENT_HEADER) || old.startsWith(INGREDIENT_FINE) || old.startsWith(MATERIAL_HEADER) || old.startsWith(MATERIAL_FINE)
                        || old.startsWith(PAN_HEADER) || old.startsWith(PAN_FINE)
                        || old.startsWith(STATION_HEADER) || old.startsWith(ROOM_HEADER)
                        || old.startsWith(METAL_HEADER) || old.startsWith(METAL_FINE))
                    throw new IOException("Choose a new filename to preserve the earlier preview");
                if ((header.length >= 4 && java.nio.ByteBuffer.wrap(header).getInt() == ALPHA_MAGIC)
                        || old.startsWith(ALPHA_TITLE))
                    throw new IOException("Choose a new filename to preserve the 0.1.0 alpha file");
            }
        }
        Path temporary = Files.createTempFile(destination.getParent(), ".studio-", ".tmp");
        try {
            try (var out = new DataOutputStream(Files.newOutputStream(temporary))) {
                if (frame == null) out.write(record);
                else {
                    out.writeInt(MAGIC);
                    out.writeInt(record.length);
                    out.write(record);
                    out.writeInt(frame.length);
                    out.write(frame);
                    if (sheet != null) {
                        out.writeInt(sheet.length);
                        out.write(sheet);
                    }
                }
            }
            Files.move(temporary, destination, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
