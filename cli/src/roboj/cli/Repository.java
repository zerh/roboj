package roboj.cli;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** A place with libraries, ordered in folders the way Maven does. */
final class Repository {
    static final URI MAVEN_CENTRAL = URI.create("https://repo1.maven.org/maven2/");
    private static final int WAIT = 20_000;

    private final URI root;

    Repository(URI root) {
        this.root = root;
    }

    /** Null if it is not there. */
    byte[] read(String path) throws IOException {
        byte[] data = download(path);
        if (data == null) return null;
        byte[] expected = download(path + ".sha1");
        // Some old ones write the name of the file after it.
        if (expected != null && !new String(expected, StandardCharsets.US_ASCII).strip().toLowerCase(java.util.Locale.ROOT).startsWith(sha1(data))) {
            throw new IOException(path.substring(path.lastIndexOf('/') + 1) + " did not arrive well. Try again.");
        }
        return data;
    }

    private byte[] download(String path) throws IOException {
        URLConnection c = root.resolve(path).toURL().openConnection();
        c.setConnectTimeout(WAIT);
        c.setReadTimeout(WAIT);
        try (InputStream in = c.getInputStream()) {
            return in.readAllBytes();
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException e) {
            throw new IOException("Could not download from " + root.getHost() + ". Is there internet? (" + e.getMessage() + ")", e);
        }
    }

    private static String sha1(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
