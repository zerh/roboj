package roboj.ui;

/** Una pantalla completa. Extiende esta clase y agrega componentes en el constructor. */
public abstract class Screen extends Column {
    private Header header;

    /** Muestra una barra superior con el título y el botón de volver. */
    protected final void title(String text) {
        if (header != null) removeChild(header);
        header = new Header(text);
        addChild(0, header);
    }
}
