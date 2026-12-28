package roboj.lower;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Builds the .jar used by the Android and iOS projects. */
public final class PhoneBuild {
    private PhoneBuild() {}

    /** What always goes on the phone. The rest is in {@link Plugin#parts}. */
    private static final List<String> RUNTIME = List.of("roboj/ui/", "roboj/signal/", "roboj/anim/", "roboj/rt/", "roboj/platform/", "roboj/plugin/", "roboj/device/", "roboj/data/", "roboj/scene/", "roboj/map/");

    private interface Visitor {
        void visit(Path library, byte[] bytes) throws IOException;
    }

    /**
     * Goes through the classes of the libraries that the app can get to: they usually have many more.
     * Returns every class that is mentioned on the way, by them and by the app.
     */
    private static Set<String> reach(AppCode app, Visitor visitor) throws IOException {
        Map<String, byte[]> code = new HashMap<>();
        Map<String, Path> from = new HashMap<>();
        for (Path p : app.libraries()) {
            AppCode.library(p, (name, bytes) -> {
                String type = name.replaceAll("\\.class$", "");
                if (name.endsWith(".class") && code.putIfAbsent(type, bytes) == null) from.put(type, p);
            });
        }
        Set<String> seen = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>();
        app.ownClasses((name, bytes) -> pending.addAll(ClassFile.references(bytes)));
        while (!pending.isEmpty()) {
            String type = pending.pop();
            if (!seen.add(type) || !code.containsKey(type)) continue;
            pending.addAll(ClassFile.references(code.get(type)));
            visitor.visit(from.get(type), code.get(type));
        }
        return seen;
    }

    /** Every class that the app can get to, written as {@code roboj/data/Database}. */
    public static Set<String> uses(AppCode app) throws IOException {
        return reach(app, (library, bytes) -> {});
    }

    /** What the app uses and phones do not have. */
    public static Set<String> warnings(AppCode app) throws IOException {
        Set<String> out = new TreeSet<>();
        try (URLClassLoader classes = app.loader()) {
            Lowering lowering = new Lowering(classes);
            app.ownClasses((name, bytes) -> {
                try {
                    out.addAll(ApiCheck.check(lowering.lower(bytes)));
                } catch (IllegalArgumentException e) {
                    out.add(e.getMessage());
                }
            });
        }
        return out;
    }

    /**
     * The same for its libraries, one line for each. They are not problems for sure: a library often
     * has parts that only matter on a computer, and the app may never get to them.
     */
    public static Set<String> libraryWarnings(AppCode app) throws IOException {
        Map<String, Set<String>> missing = new TreeMap<>();
        try (URLClassLoader classes = app.loader()) {
            Lowering lowering = new Lowering(classes);
            reach(app, (library, bytes) -> {
                Set<String> names = missing.computeIfAbsent(library.getFileName().toString(), k -> new TreeSet<>());
                try {
                    names.addAll(ApiCheck.missing(lowering.lower(bytes)));
                } catch (IllegalArgumentException e) {
                    names.add(e.getMessage());
                }
            });
        }
        Set<String> out = new TreeSet<>();
        missing.forEach((library, names) -> {
            if (names.isEmpty()) return;
            String some = names.stream().limit(3).collect(Collectors.joining(", ")) + (names.size() > 3 ? " and " + (names.size() - 3) + " more" : "");
            out.add(library + " mentions what phones do not have: " + some + ". If your app gets to that part, it will fail there.");
        });
        return out;
    }

    /** Everything that runs on the phone in one .jar: the app, its libraries and RoboJ. */
    public static void jar(AppCode app, Path target) throws IOException {
        Map<String, byte[]> entries = new TreeMap<>();
        try (URLClassLoader classes = app.loader()) {
            Lowering lowering = new Lowering(classes);
            AppCode.read(app.classes(), (name, bytes) -> {
                if (name.endsWith(".class")) entries.put(name, lowering.lower(bytes));
            });
            Set<String> used = uses(app);
            List<Plugin> parts = Plugin.parts().stream().filter(p -> p.isPartOf(used)).toList();
            framework(name -> RUNTIME.stream().anyMatch(name::startsWith) || parts.stream().anyMatch(p -> p.has(name) && !p.stays(name)), (name, bytes) -> entries.put(name, lowering.lower(bytes)));
            for (Path library : app.libraries()) {
                Plugin plugin = Plugin.read(library);
                AppCode.library(library, (name, bytes) -> {
                    if (plugin == null || !plugin.stays(name)) add(entries, library, name, bytes, lowering);
                });
            }
        }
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

    private static void add(Map<String, byte[]> entries, Path library, String name, byte[] bytes, Lowering lowering) throws IOException {
        if (name.startsWith("META-INF/services/") && entries.containsKey(name)) {
            // Each library says there what it offers: it is a list.
            entries.merge(name, bytes, (a, b) -> (new String(a, UTF_8) + "\n" + new String(b, UTF_8)).getBytes(UTF_8));
        } else if (!entries.containsKey(name)) {
            try {
                entries.put(name, name.endsWith(".class") ? lowering.lower(bytes) : bytes);
            } catch (RuntimeException e) {
                throw new IOException(library.getFileName() + " cannot be used on phones. " + e.getMessage(), e);
            }
        }
    }

    private static void framework(Predicate<String> wanted, AppCode.Sink sink) throws IOException {
        AppCode.Sink runtime = (name, bytes) -> {
            // The inspector only works in the simulator.
            if (name.endsWith(".class") && !name.startsWith("roboj/ui/Inspector") && wanted.test(name)) sink.accept(name, bytes);
        };
        Path home = home();
        if (Files.isDirectory(home)) AppCode.read(home, runtime);
        else AppCode.library(home, runtime);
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

    interface Reader<T> {
        T read(Path folder) throws IOException;
    }

    /** Reads a folder of RoboJ, which is usually inside its .jar. */
    static <T> T inHome(String folder, Reader<T> reader) throws IOException {
        Path home = home();
        if (Files.isDirectory(home)) return reader.read(home.resolve(folder));
        try (FileSystem fs = FileSystems.newFileSystem(home)) {
            return reader.read(fs.getPath("/", folder));
        }
    }

    /** Copies RoboJ's resources that start with {@code prefix}. */
    public static void copyResources(String prefix, Path target, java.util.function.BiFunction<String, byte[], byte[]> edit) throws IOException {
        inHome(prefix, from -> {
            copy(from, target, edit);
            return null;
        });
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
