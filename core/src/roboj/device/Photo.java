package roboj.device;

/** A photo from the camera or the gallery, as JPEG or PNG. */
public record Photo(byte[] data) {
    /** File size, in bytes. */
    public int size() {
        return data.length;
    }
}
