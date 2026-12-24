package roboj.platform;

import java.util.List;

/**
 * The app's private folder. Paths use {@code /} and never leave it. A failure to write is an
 * {@link java.io.UncheckedIOException}.
 */
public interface Disk {
    /** Null if it does not exist. */
    byte[] read(String path);

    /** Replaces the whole file, or leaves the previous one if it fails. Creates the folders it needs. */
    void write(String path, byte[] data);

    boolean exists(String path);

    /** A file, or a folder with everything in it. Nothing happens if it does not exist. */
    void delete(String path);

    /** Names inside a folder, in order. Those of folders end in {@code /}. */
    List<String> list(String folder);
}
