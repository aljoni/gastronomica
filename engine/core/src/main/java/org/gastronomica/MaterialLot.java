package org.gastronomica;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Single-owner, clock-preserving handoff of a well mixed specimen.
 * One writer, as for Mixture. History records observations, not extra servings.
 * Blending is explicit. Holding a lot does not simulate elapsed kitchen time.
 */
public final class MaterialLot {
    public enum Operation { REMOVE, PORTION, REMAINDER, BLEND, ADVANCE }
    public record Exposure(double seconds, Environment environment, Action action, double intensity) {}
    public record History(Operation operation, Observation snapshot, List<History> parents,
                          Optional<Exposure> exposure) {
        private History(Operation op, Observation observation, List<History> parents) {
            this(op,observation,parents,Optional.empty());
        }
        public History { parents=List.copyOf(parents); }
    }
    private Mixture owner;
    private History record;

    MaterialLot(Mixture batch) { this(batch,Operation.REMOVE,List.of()); }
    private MaterialLot(Mixture batch,Operation action,List<History> parents) {
        owner=batch;
        record=new History(action,batch.observe(),parents);
    }
    public History history() { return record; }
    public boolean consumed() { return owner==null; }
    public Observation observe() {
        if(consumed()) throw new IllegalStateException("Lot already transferred");
        return record.snapshot;
    }
    /**
     * Evolve the current owner for one explicit interval. Keep the boundary and
     * the endpoint in the ancestry, without archiving every internal substep.
     */
    public MaterialLot advance(double seconds,Environment environment,Action action,double intensity) {
        observe();
        var next=owner.copy().advance(seconds,environment,action,intensity);
        if(seconds==0) return this;
        var exposure=new Exposure(seconds,environment,action,intensity);
        record=new History(Operation.ADVANCE,next.observe(),List.of(record),Optional.of(exposure));
        owner=next;
        return this;
    }

    /** Withdraw a representative fraction. Both portions keep their age and extensive histories. */
    public MaterialLot split(double fraction) {
        observe();
        var remainder=owner.copy();
        var part=new MaterialLot(remainder.split(fraction),Operation.PORTION,List.of(record));
        record=new History(Operation.REMAINDER,remainder.observe(),List.of(record));
        owner=remainder;
        return part;
    }
    /** Instantaneous ideal blend. Preserve separate parent readings even when their clocks differ. */
    public MaterialLot combine(MaterialLot other) {
        Objects.requireNonNull(other);
        if(this==other) throw new IllegalArgumentException("Cannot consume the same lot twice");
        observe(); other.observe();
        var result=new MaterialLot(owner.combinedWith(other.owner),Operation.BLEND,List.of(record,other.record));
        owner=null; other.owner=null;
        return result;
    }
    /** Resume the full Mixture model at the preserved state. Consumes this handle. */
    public Mixture resume() {
        var batch=owner;
        retire();
        return batch;
    }

    void retire() {
        observe();
        owner=null;
    }
}
