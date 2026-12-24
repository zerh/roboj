package roboj.data;

import java.nio.charset.StandardCharsets;
import java.util.List;
import roboj.platform.Disk;
import roboj.platform.Services;

/**
 * Files of the app: photos, documents, downloads. They are private to it and survive closing it.
 *
 * <pre>Files.write("invoices/7.txt", "Total: 40");</pre>
 *
 * Folders do not need to be created. If the phone runs out of space, writing throws an
 * {@link java.io.UncheckedIOException} and the previous file stays as it was.
 */
public final class Files {
    private Files() {}

    private static final String ROOT = "files", FORBIDDEN = "\\:*?\"<>|";

    private static Disk disk() {
        return Services.platform().disk();
    }

    public static void write(String path, byte[] data) {
        disk().write(inside(path), data);
    }

    public static void write(String path, String text) {
        write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    /** Null if it does not exist. */
    public static byte[] read(String path) {
        return disk().read(inside(path));
    }

    /** Null if it does not exist. */
    public static String readText(String path) {
        byte[] data = read(path);
        return data == null ? null : new String(data, StandardCharsets.UTF_8);
    }

    public static boolean exists(String path) {
        return disk().exists(inside(path));
    }

    /** Deletes a file, or a folder with everything in it. Nothing happens if it does not exist. */
    public static void delete(String path) {
        disk().delete(inside(path));
    }

    /** What is in the main folder. */
    public static List<String> list() {
        return disk().list(ROOT);
    }

    /** Names inside a folder, in order. Those of folders end in {@code /}. */
    public static List<String> list(String folder) {
        return disk().list(inside(folder));
    }

    /** A path that means the same on every system and cannot leave the app's folder. */
    private static String inside(String path) {
        String clean = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        for (String part : clean.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) throw new IllegalArgumentException("\"" + path + "\" is not a valid path. Write it as \"folder/name.txt\"");
        }
        for (char c : clean.toCharArray()) {
            if (c < ' ' || FORBIDDEN.indexOf(c) >= 0) throw new IllegalArgumentException("\"" + path + "\": a file name cannot have " + (c < ' ' ? "line breaks" : c));
        }
        return ROOT + "/" + clean;
    }
}
