package roboj.platform;

/** Decodifica PNG, JPEG y lo que la plataforma entienda. Se puede llamar desde cualquier hilo. */
public interface Images {
    /** Reduce la imagen si alguno de sus lados pasa de {@code maxSide}. Nulo si no se puede leer. */
    Bitmap decode(byte[] data, int maxSide);
}
