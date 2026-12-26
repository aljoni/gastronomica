import java.util.List;

public final class CurrentBacon {
    public static void main(String[] args) {
        BaconTime.run("0.6.0",List.of("fixed","moving","oneway","dry","coupled","finite"),
                (s,e,mode) -> StripTrial.MODES.contains(mode)
                        ? StripTrial.start(s,e,mode,StripTrial.COUNT)
                        : BaconTime.reference(s,e,mode));
    }
}
