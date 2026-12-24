package roboj.platform;

/** Text editing with the native control, placed over the drawn field. */
public interface TextInput {
    /** False if the platform has none: RoboJ draws the caret and receives the keys. */
    boolean begin(Editable field);

    /** The field moved or its content changed. */
    void update(Editable field);

    void end();
}
