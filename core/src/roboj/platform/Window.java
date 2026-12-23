package roboj.platform;

/** La superficie donde vive la app. */
public interface Window {
    /** Pide que se vuelva a dibujar cuanto antes. */
    void requestFrame();

    /** Ejecuta en el hilo de la interfaz, desde cualquier hilo. */
    void run(Runnable task);
}
