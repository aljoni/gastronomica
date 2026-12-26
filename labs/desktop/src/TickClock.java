/** No display callbacks. Bound accumulated time when the OS suspends the process. */
final class TickClock {
    private long previous;
    private double credit;
    void reset(long now) { previous=now; credit=0; }
    int poll(long now,double speed) {
        credit=Math.min(8,credit+speed*Math.clamp((now-previous)*1e-9,0,.25));
        previous=now;
        int n=Math.min(4,(int)(credit+1e-9));
        credit=Math.max(0,credit-n);
        return n;
    }
}
