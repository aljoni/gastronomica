/** Commands from Swing. All methods run on the event thread. */
interface Controls {
    void send(String command);
    void toggle();
    void pause();
    void step();
    void speed(double speed);
    void volume(double volume);
    void document(String job);
    void redraw();
}
