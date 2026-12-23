package roboj.device;

/** Una foto de la cámara o de la galería, en JPEG o PNG. */
public record Photo(byte[] data) {
    /** Tamaño del archivo, en bytes. */
    public int size() {
        return data.length;
    }
}
