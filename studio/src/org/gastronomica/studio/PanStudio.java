package org.gastronomica.studio;
import org.gastronomica.research.HobView;
import org.gastronomica.research.HobLab;
import org.gastronomica.research.HobFilm;
import org.gastronomica.research.LiftLab;

/** Separate study document on the existing hob. It cannot send commands to a Kitchen journal. */
public final class PanStudio {
    private PanStudio(){}
    static void open(Runnable back) {
        prepare();
        HobLab.open(back);
    }
    static void trial(String name){
        prepare();
        HobLab.openTrial(Studio::returnToKitchen,name);
    }
    private static void prepare(){
        HobView.factory=HobMetal::new;
        HobLab.browse=WorkspaceIndex::show;
        HobLab.earlier=()->LiftLab.open(()->open(Studio::returnToKitchen));
    }
    static void render(String[] args)throws Exception{
        HobView.factory=HobMetal::new;
        org.gastronomica.research.PanDirector.main(args);
    }
    public static void main(String[] args)throws Exception{
        HobView.factory=HobMetal::new;
        System.setProperty("hob.requireRoom","true");
        HobFilm.main(args);
    }
}
