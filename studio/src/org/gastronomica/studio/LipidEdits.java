package org.gastronomica.studio;

import java.util.ArrayList;

/** Bounded history of instructions. A replayed instruction must be calculated again.
 * No snapshot data are copied or retained in the edit history. */
final class LipidEdits {
    private static final int CAPACITY=65;
    private final ArrayList<LipidProject> items=new ArrayList<>();
    private int cursor;
    void reset(LipidProject input){
        cursor=0;items.clear();items.add(input);
    }
    boolean undoable(){return cursor>0;}
    boolean redoable(){return cursor<items.size()-1;}
    LipidProject current(){return items.get(cursor);}
    void record(LipidProject input){
        if(input.equals(current()))return;
        items.subList(cursor+1,items.size()).clear();
        items.add(input);
        if(items.size()>CAPACITY)items.removeFirst();else cursor++;
    }
    LipidProject step(boolean forward){
        if(forward?redoable():undoable())cursor+=forward?1:-1;
        return current();
    }
}
