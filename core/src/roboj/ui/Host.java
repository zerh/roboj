package roboj.ui;

/** Lo que RoboJ necesita de cada plataforma, aparte de {@link Canvas}. */
public interface Host {
    enum Platform { DESKTOP, ANDROID, IOS }

    Platform platform();

    /** Si es verdadero, el scroll rebota y las pantallas se deslizan como en iOS. */
    boolean cupertino();

    float textWidth(String text, Font font);

    /** Pide que se vuelva a dibujar cuanto antes. */
    void requestFrame();

    /** Ejecuta en el hilo de la interfaz, desde cualquier hilo. */
    void runOnUi(Runnable task);

    String clipboard();
    void clipboard(String text);

    /**
     * Muestra un campo de texto nativo sobre {@code field}. Devuelve falso si la plataforma no
     * tiene uno; entonces RoboJ dibuja el cursor y recibe las teclas.
     */
    default boolean beginTextInput(TextField field) {
        return false;
    }

    default void endTextInput() {}

    /** Se llama cuando el campo nativo activo cambia de lugar o de contenido. */
    default void moveTextInput(TextField field) {}
}
