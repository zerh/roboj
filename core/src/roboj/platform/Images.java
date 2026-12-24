package roboj.platform;

/** Decodes PNG, JPEG and whatever the platform understands. Can be called from any thread. */
public interface Images {
    /** Shrinks the image if either side exceeds {@code maxSide}. Null if it cannot be read. */
    Bitmap decode(byte[] data, int maxSide);
}
