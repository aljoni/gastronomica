import org.gastronomica.PanBalance;

/** The pan, added charge and specimen may all have different ages. */
public final class PanSessionTest {
    private static void verify(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static double deliveredJ(Experiment x) {
        return x.pan().directJ() + x.pan().toFoodJ() + x.medium().toFoodJ();
    }

    private static Experiment replay(Experiment x) {
        var token = LabCheckpoint.save(x,false);
        var restored = LabCheckpoint.load(token);
        verify(token.equals(LabCheckpoint.save(restored,false)), "frame changed on restore");
        var batch = x.step(4);
        for (int t=0;t<4;t++) restored = restored.step(1);
        verify(LabCheckpoint.save(batch,false).equals(LabCheckpoint.save(restored,false)), "step grouping");
        var balance = PanBalance.of(x.pan(),22,x.columns().stream().map(c -> c.profile).toList());
        verify(Math.abs(balance.residualKg())<1e-10 && Math.abs(balance.residualJ())<1e-5,"inventory drift");
        return x;
    }

    public static void main(String[] args) {
        var preset = new Experiment.Sample("steak",42,28,8,16,true);
        var e = new Experiment.Exposure(180,22,310,true,false);
        var cold = replay(Experiment.empty(preset,e));
        verify(cold.empty() && cold.pan().panC()==22 && cold.seconds()==0,"cold pan");
        var hot = replay(cold.step(60).step(60).step(60));
        var charged = replay(hot.addButter(15,4).step(60));
        verify(charged.empty() && charged.medium().seconds()==60 && charged.medium().liquidFatKg()>0,"empty melt");
        for (var sample : new Experiment.Sample[]{preset, new Experiment.Sample("egg",1845,14,8,16,true),
                new Experiment.Sample("bacon",19383,4,8,16,true)}) {
            var serving = replay(charged.insert(sample));
            verify(!serving.empty() && serving.pan()==charged.pan() && serving.foodSeconds()==0,"preserve heat");
            var cooked = replay(serving.step(60));
            verify(cooked.seconds()==300 && cooked.foodSeconds()==60 && cooked.medium().seconds()==120,"clocks");
            var board = replay(cooked.change(new Experiment.Exposure(22,22,310,false,false)).step(60));
            verify(deliveredJ(board)==deliveredJ(cooked), "heat to removed specimen");
            verify(board.pan().panC()<cooked.pan().panC() && board.medium().seconds()==180,"cool loaded pan");
            var again = replay(board.change(e).step(15));
            verify(again.foodSeconds()==135 && deliveredJ(again)>deliveredJ(board),"return from board");
        }
        replay(hot.insert().step(10).addButter(15,4).step(5));
        System.out.println("PASS independent pan, three clocks, preheat, butter, three samples, removal, replay and balances");
    }
}
