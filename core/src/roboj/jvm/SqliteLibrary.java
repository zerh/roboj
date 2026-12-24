package roboj.jvm;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Driver;
import java.util.HexFormat;

/**
 * SQLite for the computer. It weighs more than RoboJ, so it is downloaded the first time a project
 * uses a database, and it never goes to the phones, which bring their own.
 */
public final class SqliteLibrary {
    private SqliteLibrary() {}

    private static final String VERSION = "3.55.0.0";
    private static final String SHA256 = "e3c658125a6faf6399baa84bb4418c739f4eab8266be9648c0c1a0df97ec2c0f";
    private static final String ADDRESS = "https://github.com/xerial/sqlite-jdbc/releases/download/" + VERSION + "/sqlite-jdbc-" + VERSION + ".jar";

    private static Driver driver;

    private static Path file() {
        String home = System.getenv("ROBOJ_HOME");
        return (home != null ? Path.of(home) : Path.of(System.getProperty("user.home"), ".roboj")).resolve("lib/sqlite-jdbc-" + VERSION + ".jar");
    }

    public static boolean ready() {
        return Files.exists(file());
    }

    /** Downloads it if it is missing. It takes a few seconds. */
    public static synchronized void download() throws IOException {
        Path target = file();
        if (Files.exists(target)) return;
        Files.createDirectories(target.getParent());
        Path draft = Files.createTempFile(target.getParent(), "sqlite", ".tmp");
        try {
            try (InputStream in = URI.create(ADDRESS).toURL().openStream()) {
                Files.copy(in, draft, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new IOException("Could not download SQLite for the simulator. Check your connection and try again: " + ADDRESS, e);
            }
            if (!sha256(draft).equals(SHA256)) throw new IOException("The SQLite download arrived damaged. Try again: " + ADDRESS);
            Files.move(draft, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(draft);
        }
    }

    private static String sha256(Path p) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One for the whole process, because its native part can only be loaded once. */
    @SuppressWarnings("resource")
    static synchronized Driver driver() throws IOException {
        if (driver != null) return driver;
        if (!ready()) {
            System.out.println("Downloading SQLite for this computer (12 MB), only this once...");
            download();
        }
        try {
            ClassLoader loader = new URLClassLoader(new URL[] {file().toUri().toURL()}, SqliteLibrary.class.getClassLoader());
            driver = (Driver) Class.forName("org.sqlite.JDBC", true, loader).getDeclaredConstructor().newInstance();
            return driver;
        } catch (ReflectiveOperationException e) {
            throw new IOException("Could not start SQLite", e);
        }
    }
}
