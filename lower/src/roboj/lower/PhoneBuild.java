package roboj.lower;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

/** Builds the .jar used by the Android and iOS projects. */
public final class PhoneBuild {
    private PhoneBuild() {}

    /** Parts of RoboJ that go on the phone. */
    private static final List<String> RUNTIME = List.of("roboj/ui/", "roboj/signal/", "roboj/anim/", "roboj/rt/", "roboj/platform/", "roboj/device/", "roboj/data/", "roboj/scene/", "roboj/map/");

    private static ClassLoader loader(Path classes) throws IOException {
        return new URLClassLoader(new URL[] {classes.toUri().toURL()}, PhoneBuild.class.getClassLoader());
    }

    private static List<Path> classFiles(Path root) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> p.toString().endsWith(".class")).toList();
        }
    }

    /** Whether some class of the app mentions this one, written as {@code roboj/data/Database}. */
    public static boolean uses(Path classes, String type) throws IOException {
        for (Path p : classFiles(classes)) if (Permission.mentions(Files.readAllBytes(p), type)) return true;
        return false;
    }

    /** What the app uses and phones do not have. */
    public static Set<String> warnings(Path classes) throws IOException {
        Lowering lowering = new Lowering(loader(classes));
        Set<String> out = new TreeSet<>();
        for (Path p : classFiles(classes)) {
            try {
                out.addAll(ApiCheck.check(lowering.lower(Files.readAllBytes(p))));
            } catch (IllegalArgumentException e) {
                out.add(e.getMessage());
            }
        }
        return out;
    }

    public static void jar(Path classes, Path target) throws IOException {
        Lowering lowering = new Lowering(loader(classes));
        Map<String, byte[]> entries = new TreeMap<>();
        for (Path p : classFiles(classes)) entries.put(classes.relativize(p).toString().replace('\\', '/'), lowering.lower(Files.readAllBytes(p)));
        framework((name, bytes) -> entries.put(name, lowering.lower(bytes)));
        Files.createDirectories(target.getParent());
        try (var out = new JarOutputStream(Files.newOutputStream(target))) {
            for (var e : entries.entrySet()) {
                JarEntry entry = new JarEntry(e.getKey());
                entry.setTime(0);
                out.putNextEntry(entry);
                out.write(e.getValue());
                out.closeEntry();
            }
        }
    }

    private interface Sink {
        void accept(String name, byte[] bytes);
    }

    private static void framework(Sink sink) throws IOException {
        Path home = home();
        if (Files.isDirectory(home)) {
            collect(home, sink);
        } else {
            try (FileSystem fs = FileSystems.newFileSystem(home)) {
                collect(fs.getPath("/"), sink);
            }
        }
    }

    private static void collect(Path root, Sink sink) throws IOException {
        for (Path p : classFiles(root)) {
            String name = root.relativize(p).toString().replace('\\', '/');
            if (RUNTIME.stream().anyMatch(name::startsWith)) sink.accept(name, Files.readAllBytes(p));
        }
    }

    /** The .jar (or folder) RoboJ runs from. */
    public static Path home() {
        try {
            URI here = PhoneBuild.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            return Path.of(here);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Copies RoboJ's resources that start with {@code prefix}. */
    public static void copyResources(String prefix, Path target, java.util.function.BiFunction<String, byte[], byte[]> edit) throws IOException {
        Path home = home();
        if (Files.isDirectory(home)) {
            copy(home.resolve(prefix), target, edit);
        } else {
            try (FileSystem fs = FileSystems.newFileSystem(home)) {
                copy(fs.getPath("/", prefix), target, edit);
            }
        }
    }

    private static void copy(Path from, Path target, java.util.function.BiFunction<String, byte[], byte[]> edit) throws IOException {
        try (Stream<Path> s = Files.walk(from)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                String name = from.relativize(p).toString().replace('\\', '/');
                Path to = target.resolve(name);
                byte[] bytes;
                try (InputStream in = Files.newInputStream(p)) {
                    bytes = edit.apply(name, in.readAllBytes());
                }
                if (bytes == null) continue;
                Files.createDirectories(to.getParent());
                Files.write(to, bytes);
            }
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
