package roboj.desktop;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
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

/** Una app en disco: {@code roboj.properties}, {@code src/} y {@code res/}. */
public final class Project {
    /** Errores de compilación, ya listos para mostrar. */
    @SuppressWarnings("serial")
    public static final class CompileError extends Exception {
        CompileError(String message) {
            super(message);
        }
    }

    public final Path dir;
    public final Properties settings = new Properties();

    public Project(Path dir) throws IOException {
        this.dir = dir.toAbsolutePath().normalize();
        Path file = this.dir.resolve("roboj.properties");
        if (!Files.exists(file)) throw new IOException("No encuentro roboj.properties en " + this.dir + ". ¿Es la carpeta de una app de RoboJ?");
        try (var in = Files.newBufferedReader(file)) {
            settings.load(in);
        }
        if (mainClass() == null) throw new IOException("Falta \"main\" en " + file);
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

    /** Fecha de cada archivo, para detectar cambios. */
    TreeMap<Path, Long> snapshot() {
        TreeMap<Path, Long> out = new TreeMap<>();
        for (Path root : List.of(sources(), resources())) {
            try {
                for (Path p : files(root, "")) out.put(p, Files.getLastModifiedTime(p).toMillis());
            } catch (IOException | UncheckedIOException e) {
                // Un archivo desapareció mientras se leía; el próximo vistazo lo resuelve.
            }
        }
        return out;
    }

    /** Compila {@code test/} contra las clases de la app. */
    public Path compileTests(Path classes) throws IOException, CompileError {
        Path out = dir.resolve("build/test-classes");
        delete(out);
        compile(dir.resolve("test"), out, frameworkPath() + java.io.File.pathSeparator + classes);
        return out;
    }

    /** Compila a una carpeta nueva y la devuelve. */
    public Path compile() throws IOException, CompileError {
        Path build = dir.resolve("build"), out = build.resolve("classes-" + System.nanoTime());
        compile(sources(), out, frameworkPath());
        // Se conservan solo las últimas compilaciones: la anterior puede seguir en uso.
        try (Stream<Path> old = Files.list(build)) {
            List<Path> all = old.filter(p -> p.getFileName().toString().startsWith("classes-"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString().length()).thenComparing(Comparator.naturalOrder())).toList();
            for (int i = 0; i < all.size() - 2; i++) delete(all.get(i));
        }
        return out;
    }

    private static void compile(Path root, Path out, String classpath) throws IOException, CompileError {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) throw new IOException("Hace falta un JDK 25, no solo un JRE.");
        List<Path> sources = files(root, ".java");
        if (sources.isEmpty()) throw new CompileError("No hay archivos .java en " + root);
        Files.createDirectories(out);
        var problems = new DiagnosticCollector<JavaFileObject>();
        try (var manager = javac.getStandardFileManager(problems, Locale.getDefault(), StandardCharsets.UTF_8)) {
            List<String> options = List.of("--release", "25", "-g", "-parameters", "-encoding", "UTF-8", "-d", out.toString(), "-cp", classpath);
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

    ClassLoader load(Path classes) throws IOException {
        List<URL> urls = new ArrayList<>();
        urls.add(classes.toUri().toURL());
        if (Files.exists(resources())) urls.add(resources().toUri().toURL());
        return new URLClassLoader(urls.toArray(URL[]::new), Project.class.getClassLoader());
    }

    public static void delete(Path root) {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        } catch (IOException e) {
            // En Windows puede quedar algún archivo en uso; se borra en la próxima compilación.
        }
    }
}
