import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.stream.*;
import javax.tools.ToolProvider;

/** Compiles RoboJ without dependencies. Usage: java tools/Build.java [test] */
public class Build {
    static final Path OUT = Path.of("build/classes");

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature() < 25) throw new IllegalStateException("JDK 25 is needed; this is " + Runtime.version().feature());
        delete(OUT);
        Files.createDirectories(OUT);
        compile(OUT, null, "core/src", "lower/src", "desktop/src", "cli/src");
        copy(Path.of("core/res"), OUT);
        copy(Path.of("lower/res"), OUT);
        copy(Path.of("phones"), OUT.resolve("roboj/templates"));
        copy(Path.of("template"), OUT.resolve("roboj/templates/app"));
        for (String f : List.of("LICENSE", "NOTICE")) Files.copy(Path.of(f), OUT.resolve(f), StandardCopyOption.REPLACE_EXISTING);
        Manifest m = new Manifest();
        m.getMainAttributes().putValue("Manifest-Version", "1.0");
        m.getMainAttributes().putValue("Main-Class", "roboj.cli.Main");
        m.getMainAttributes().putValue("Implementation-Version", Files.readString(Path.of("VERSION")).strip());
        try (var jar = new JarOutputStream(Files.newOutputStream(Path.of("roboj.jar")), m)) {
            for (Path p : files(OUT, "")) {
                jar.putNextEntry(new JarEntry(OUT.relativize(p).toString().replace('\\', '/')));
                Files.copy(p, jar);
                jar.closeEntry();
            }
        }
        System.out.println("roboj.jar ready (" + Files.size(Path.of("roboj.jar")) / 1024 + " KB)");
        if (args.length > 0 && args[0].equals("test")) {
            Path tests = Path.of("build/tests");
            delete(tests);
            compile(tests, "roboj.jar", "tests/src");
            var p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true", "-Dstdout.encoding=UTF-8", "-ea",
                    "-cp", tests + File.pathSeparator + OUT, "roboj.ui.AllTests").inheritIO().start();
            System.exit(p.waitFor());
        }
    }

    static void compile(Path out, String classpath, String... roots) throws IOException {
        List<String> a = new ArrayList<>(List.of("--release", "25", "-g", "-encoding", "UTF-8", "-Xlint:all,-this-escape,-serial", "-d", out.toString()));
        if (classpath != null) a.addAll(List.of("-cp", classpath));
        for (String r : roots) for (Path p : files(Path.of(r), ".java")) a.add(p.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, a.toArray(String[]::new)) != 0) System.exit(1);
    }

    static List<Path> files(Path root, String suffix) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(suffix)).sorted().toList();
        }
    }

    static void copy(Path from, Path to) throws IOException {
        for (Path p : files(from, "")) {
            Path t = to.resolve(from.relativize(p).toString());
            Files.createDirectories(t.getParent());
            Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
