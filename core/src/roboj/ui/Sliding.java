package roboj.ui;

/** Something that a finger moves to the sides, even inside a list that scrolls down. In its own coordinates. */
interface Sliding {
    /** The finger started to move from here. */
    void grab(float px, boolean toTheRight);

    void slide(float px);

    void letGo();
}
