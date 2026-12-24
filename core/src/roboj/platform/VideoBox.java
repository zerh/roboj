package roboj.platform;

/** The system's video player, placed over what RoboJ draws. */
public interface VideoBox {
    Playback playback();

    /**
     * Where it goes, in window points, and which part of it can be seen: a list that scrolls hides
     * the rest.
     */
    void place(float x, float y, float w, float h, float left, float top, float right, float bottom);

    void hide();

    /** False if it cannot be seen inside the app, as in the simulator: RoboJ draws a box, and a tap opens it outside. */
    boolean embedded();

    void openOutside();
}
