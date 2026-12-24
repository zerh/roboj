package roboj.platform;

/** A RoboJ text field, as seen by the platform that edits it. */
public interface Editable {
    enum Keyboard { TEXT, NUMBER, EMAIL, PHONE, URL }

    String value();
    String placeholder();
    boolean isPassword();
    boolean isMultiline();
    Keyboard keyboardType();
    float fontSize();
    float lineHeight();
    int textColor();

    /** x, y, width and height of the text area, in window points. */
    float[] textBounds();

    /** The user changed the text. */
    void nativeChange(String text);

    /** The user pressed the submit key. */
    void submit();
}
