package roboj.platform;

/** Un campo de texto de RoboJ, visto desde la plataforma que lo edita. */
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

    /** x, y, ancho y alto del área de texto, en puntos de la ventana. */
    float[] textBounds();

    /** El usuario cambió el texto. */
    void nativeChange(String text);

    /** El usuario pulsó la tecla de aceptar. */
    void submit();
}
