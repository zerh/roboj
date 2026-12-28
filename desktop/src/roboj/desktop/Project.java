package roboj.desktop;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import roboj.lower.AppCode;
import roboj.lower.Plugin;
import roboj.plugin.Plugins;

/** An app on disk: {@code roboj.properties}, {@code src/}, {@code res/} and {@code lib/}. */
public final class Project {
    /** Compile errors, ready to show. */
    @SuppressWarnings("serial")
    public static final class CompileError extends Exception {
        CompileError(String message) {
            super(message);
        }
    }

    /** What the app needs and can also change while it is open: a plugin that someone is writing. */
    public interface Companion {
        /** Where to look for changes. */
        List<Path> watched();

        /** Whether it is a file that {@link #refresh} writes. */
        boolean writes(Path file);

        /** Before compiling the app. */
        void refresh() throws IOException;
    }

    /** The newest Java that can be converted for phones. */
    private static final int LATEST = 25;
    /** The oldest one that RoboJ works with. */
    private static final int OLDEST = 21;

    public final Path dir;
    public final Properties settings = new Properties();
    /** Null if there is none. */
    private Companion companion;

    public Project(Path dir) throws IOException {
        this.dir = dir.toAbsolutePath().normalize();
        Path file = this.dir.resolve("roboj.properties");
        if (!Files.exists(file)) throw new IOException("roboj.properties not found in " + this.dir + ". Is this the folder of a RoboJ app?");
        try (var in = Files.newBufferedReader(file)) {
            settings.load(in);
        }
        if (mainClass() == null) throw new IOException("Missing \"main\" in " + file);
    }

    public void follow(Companion c) {
        companion = c;
    }

    public String name() {
        return settings.getProperty("name", dir.getFileName().toString());
    }

    public String mainClass() {
        return settings.getProperty("main");
    }

    public Path sources() {
        return dir.resolve("src");
    }

    public Path resources() {
        return dir.resolve("res");
    }

    /** The .jar files of {@code lib/}, except RoboJ itself. */
    public List<Path> libraries() throws IOException {
        return files(dir.resolve("lib"), ".jar").stream().filter(p -> !p.getFileName().toString().equals("roboj.jar")).toList();
    }

    /** What was compiled, with the libraries it needs. */
    public AppCode code(Path classes) throws IOException {
        return new AppCode(classes, libraries());
    }

    private String classpath(Path... more) throws IOException {
        List<String> all = new ArrayList<>(List.of(frameworkPath()));
        for (Path p : more) all.add(p.toString());
        for (Path p : libraries()) all.add(p.toString());
        return String.join(File.pathSeparator, all);
    }

    public String css() throws IOException {
        Path css = resources().resolve("styles.css");
        return Files.exists(css) ? Files.readString(css) : "";
    }

    static List<Path> files(Path root, String suffix) throws IOException {
        if (!Files.exists(root)) return List.of();
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(suffix)).sorted().toList();
        }
    }

    /** Date of each file, to detect changes. */
    TreeMap<Path, Long> snapshot() {
        TreeMap<Path, Long> out = new TreeMap<>();
        List<Path> roots = new ArrayList<>(List.of(sources(), resources(), dir.resolve("lib")));
        if (companion != null) roots.addAll(companion.watched());
        for (Path root : roots) {
            try {
                for (Path p : files(root, "")) if (companion == null || !companion.writes(p)) out.put(p, Files.getLastModifiedTime(p).toMillis());
            } catch (IOException | UncheckedIOException e) {
                // A file disappeared while reading; the next look sorts it out.
            }
        }
        return out;
    }

    /** Compiles {@code test/} against the app's classes. */
    public Path compileTests(Path classes) throws IOException, CompileError {
        Path out = dir.resolve("build/test-classes");
        delete(out);
        compile(dir.resolve("test"), out, classpath(classes));
        return out;
    }

    /** Compiles into a new folder and returns it. */
    public Path compile() throws IOException, CompileError {
        if (companion != null) {
            try {
                companion.refresh();
            } catch (IOException e) {
                throw new CompileError(e.getMessage());
            }
        }
        Path build = dir.resolve("build"), out = build.resolve("classes-" + System.currentTimeMillis());
        compile(sources(), out, classpath());
        // Only the previous build is kept, because it may still be in use.
        try (Stream<Path> all = Files.list(build)) {
            List<Path> old = all.filter(p -> p.getFileName().toString().startsWith("classes-") && !p.equals(out))
                    .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).toList();
            for (Path p : old.subList(Math.min(1, old.size()), old.size())) delete(p);
        }
        return out;
    }

    /** Compiles something that is for more apps, such as a plugin. Whoever uses it may have an older Java. */
    public static void compile(Path root, Path out, List<Path> libraries) throws IOException, CompileError {
        List<String> all = new ArrayList<>(List.of(frameworkPath()));
        for (Path p : libraries) all.add(p.toString());
        compile(root, out, String.join(File.pathSeparator, all), OLDEST);
    }

    /** Puts the plugins of the app, and the parts of RoboJ that work like one, where its code looks for them. {@code loader} has their classes. */
    public void offerPlugins(Plugin.Place place, ClassLoader loader) throws IOException {
        Plugins.clear();
        for (var e : Plugin.choose(Plugin.in(libraries()), Plugin.parts(), settings, place).entrySet()) offer(e.getKey(), e.getValue(), place, loader);
    }

    private static void offer(String contract, Plugin plugin, Plugin.Place place, ClassLoader loader) throws IOException {
        String name = plugin.implementation(place);
        try {
            Constructor<?> make = Class.forName(name, false, loader).getDeclaredConstructor();
            make.setAccessible(true);
            offer(Class.forName(contract, false, loader), make);
        } catch (ReflectiveOperationException e) {
            throw new IOException("The plugin " + plugin.name() + " says that " + name + " implements " + contract + ", but it cannot be used: " + e, e);
        }
    }

    private static <T> void offer(Class<T> contract, Constructor<?> make) {
        Plugins.offer(contract, () -> {
            try {
                return contract.cast(make.newInstance());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(make.getDeclaringClass().getName() + " could not start", e.getCause() == null ? e : e.getCause());
            }
        });
    }

    private static void compile(Path root, Path out, String classpath) throws IOException, CompileError {
        compile(root, out, classpath, Math.min(LATEST, Runtime.version().feature()));
    }

    private static void compile(Path root, Path out, String classpath, int java) throws IOException, CompileError {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) throw new IOException("A JDK is needed, not just a JRE.");
        List<Path> sources = files(root, ".java");
        if (sources.isEmpty()) throw new CompileError("No .java files in " + root);
        Files.createDirectories(out);
        var problems = new DiagnosticCollector<JavaFileObject>();
        try (var manager = javac.getStandardFileManager(problems, Locale.getDefault(), StandardCharsets.UTF_8)) {
            List<String> options = List.of("--release", "" + java, "-g", "-parameters", "-encoding", "UTF-8", "-d", out.toString(), "-cp", classpath);
            boolean ok = javac.getTask(new StringWriter(), manager, problems, options, null, manager.getJavaFileObjectsFromPaths(sources)).call();
            if (!ok) {
                delete(out);
                StringBuilder b = new StringBuilder();
                for (Diagnostic<? extends JavaFileObject> d : problems.getDiagnostics()) {
                    if (d.getKind() != Diagnostic.Kind.ERROR) continue;
                    if (d.getSource() != null) {
                        b.append(root.relativize(Path.of(d.getSource().toUri()))).append(':').append(d.getLineNumber()).append('\n');
                    }
                    b.append("  ").append(d.getMessage(Locale.getDefault()).replace("\n", "\n  ")).append("\n\n");
                }
                throw new CompileError(b.toString().strip());
            }
        }
    }

    static String frameworkPath() {
        try {
            URI here = roboj.ui.App.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            return Path.of(here).toString();
        } catch (Exception e) {
            return System.getProperty("java.class.path");
        }
    }

    private ClassLoader shared;
    private String sharedFrom;

    /** The app's classes are new each time. The libraries stay, and with them the objects that they had made. */
    ClassLoader load(Path classes) throws IOException {
        List<Path> libraries = libraries();
        StringBuilder now = new StringBuilder();
        for (Path p : libraries) now.append(p).append(' ').append(Files.getLastModifiedTime(p)).append('\n');
        if (!now.toString().equals(sharedFrom)) {
            shared = libraries.isEmpty() ? Project.class.getClassLoader() : new URLClassLoader(copies(libraries), Project.class.getClassLoader());
            sharedFrom = now.toString();
        }
        List<URL> urls = new ArrayList<>();
        urls.add(classes.toUri().toURL());
        if (Files.exists(resources())) urls.add(resources().toUri().toURL());
        return new URLClassLoader(urls.toArray(URL[]::new), shared);
    }

    /** Those in {@code lib/} are left free: Windows does not let a file in use be updated or removed. */
    private URL[] copies(List<Path> libraries) throws IOException {
        Path all = dir.resolve("build/simulator-libraries"), folder = all.resolve("" + System.nanoTime());
        delete(all);
        Files.createDirectories(folder);
        List<URL> out = new ArrayList<>();
        for (Path p : libraries) out.add(Files.copy(p, folder.resolve(p.getFileName())).toUri().toURL());
        return out.toArray(URL[]::new);
    }

    public static void delete(Path root) {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        } catch (IOException e) {
            // On Windows a file may still be in use; the next build deletes it.
        }
    }
}
