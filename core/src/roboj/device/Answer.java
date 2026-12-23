package roboj.device;

/** Respuesta de un servicio del teléfono. Se puede llamar desde cualquier hilo, una sola vez. */
public interface Answer<T> {
    void ok(T value);

    /** El usuario no dio permiso. */
    void denied();

    /** El usuario se arrepintió. No es un error. */
    void cancelled();

    void failed(String reason);
}
