package roboj.map;

import java.io.IOException;

/**
 * Where the squares of a map come from. {@code z} is the zoom, {@code x} counts from the west and
 * {@code y} from the north.
 */
public interface TileSource {
    /** A PNG, JPEG or WebP image, or null if that square does not exist. It runs in the background, on several threads. */
    byte[] tile(int z, int x, int y) throws IOException;
}
