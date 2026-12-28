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
    /** Reads and writes .class files, to prepare them for phones. It ends up inside roboj.jar. */
    static final String ASM = "lower/lib/asm-9.8.jar";
    /** The look of the simulator's window. */
    static final String FLATLAF = "desktop/lib/flatlaf-3.8.jar";

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature() < 21) throw new IllegalStateException("JDK 21 or later is needed; this is " + Runtime.version().feature());
        delete(OUT);
        Files.createDirectories(OUT);
        compile(OUT, ASM + File.pathSeparator + FLATLAF, "core/src", "lower/src", "desktop/src", "cli/src");
        copy(Path.of("core/res"), OUT);
        copy(Path.of("lower/res"), OUT);
        copy(Path.of("cli/res"), OUT);
        include(ASM, "/org", ".class");
        include(FLATLAF, "/com", "");
        include(FLATLAF, "/META-INF", "LICENSE-flatlaf");
        copy(Path.of("phones"), OUT.resolve("roboj/templates"));
        copy(Path.of("template"), OUT.resolve("roboj/templates/app"));
        copy(Path.of("template-plugin"), OUT.resolve("roboj/templates/plugin"));
        Path built = Path.of("build/plugins");
        delete(built);
        try (Stream<Path> all = Files.list(Path.of("plugins"))) {
            for (Path p : all.sorted().toList()) plugin(p, built.resolve(p.getFileName()), OUT.resolve("roboj/plugins/" + p.getFileName() + ".jar"));
        }
        for (String f : List.of("LICENSE", "NOTICE")) Files.copy(Path.of(f), OUT.resolve(f), StandardCopyOption.REPLACE_EXISTING);
        Manifest m = new Manifest();
        m.getMainAttributes().putValue("Manifest-Version", "1.0");
        m.getMainAttributes().putValue("Main-Class", "roboj.cli.Main");
        m.getMainAttributes().putValue("Implementation-Version", Files.readString(Path.of("VERSION")).strip());
        // The simulator loads SQLite, which has a native part.
        m.getMainAttributes().putValue("Enable-Native-Access", "ALL-UNNAMED");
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
            var p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true", "-Dstdout.encoding=UTF-8", "-ea", "--enable-native-access=ALL-UNNAMED",
                    "-cp", tests + File.pathSeparator + OUT, "roboj.ui.AllTests").inheritIO().start();
            System.exit(p.waitFor());
        }
    }

    /** The same that "roboj add" does with the folder of a plugin, for those that RoboJ brings. */
    static void plugin(Path folder, Path work, Path target) throws IOException {
        compile(work, OUT.toString(), folder.resolve("src").toString());
        for (String phone : List.of("android", "ios")) if (Files.exists(folder.resolve(phone))) copy(folder.resolve(phone), work.resolve(phone));
        Files.copy(folder.resolve("roboj-plugin.properties"), work.resolve("roboj-plugin.properties"));
        Files.createDirectories(target.getParent());
        try (var jar = new JarOutputStream(Files.newOutputStream(target))) {
            for (Path p : files(work, "")) {
                JarEntry entry = new JarEntry(work.relativize(p).toString().replace('\\', '/'));
                entry.setTime(0);
                jar.putNextEntry(entry);
                Files.copy(p, jar);
                jar.closeEntry();
            }
        }
    }

    static void compile(Path out, String classpath, String... roots) throws IOException {
        List<String> a = new ArrayList<>(List.of("--release", "21", "-g", "-encoding", "UTF-8", "-Xlint:all,-this-escape,-serial", "-d", out.toString()));
        if (classpath != null) a.addAll(List.of("-cp", classpath));
        for (String r : roots) for (Path p : files(Path.of(r), ".java")) a.add(p.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, a.toArray(String[]::new)) != 0) System.exit(1);
    }

    /** Copies part of a library, which ends up inside roboj.jar. */
    static void include(String library, String folder, String suffix) throws IOException {
        try (FileSystem jar = FileSystems.newFileSystem(Path.of(library))) {
            for (Path p : files(jar.getPath(folder), suffix)) {
                Path t = OUT.resolve(p.toString().substring(1));
                Files.createDirectories(t.getParent());
                Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING);
            }
        }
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
