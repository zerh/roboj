package roboj.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.ToolProvider;
import roboj.lower.AppCode;
import roboj.lower.PhoneBuild;

/** {@code roboj add} with an invented repository, and what happens to {@code lib/} after that. */
public final class LibraryTests {
    private LibraryTests() {}

    /** A test that can fail in any way. */
    public interface Body {
        void run() throws Exception;
    }

    /** Runs a test with its name. */
    public interface Runner {
        void test(String name, Body body);
    }

    private static void eq(Object actual, Object expected) {
        if (!actual.equals(expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    /** Instead of Gradle: each library, and what it brings. */
    private static final class Fake implements LibraryResolver {
        final Path files = Files.createTempDirectory("roboj"), lib = Files.createTempDirectory("roboj").resolve("lib");
        final Map<String, List<String>> brings = new HashMap<>();
        int calls;

        Fake() throws IOException {}

        /** The first one, when it is asked for, brings them all. */
        Fake has(String library, String... needs) {
            brings.put(library, List.of(needs));
            return this;
        }

        @Override
        public List<Found> resolve(List<Library> wanted) throws IOException {
            calls++;
            Map<String, Found> out = new LinkedHashMap<>();
            for (Library l : wanted) {
                String key = l.toString().replace("+", "9");
                if (!brings.containsKey(key)) throw new IOException("there is no " + l);
                put(out, key, "");
                for (String need : brings.get(key)) put(out, need, l.name());
            }
            return List.copyOf(out.values());
        }

        private void put(Map<String, Found> out, String what, String by) throws IOException {
            Library l = Library.parse(what);
            Path file = Files.writeString(files.resolve(l.name() + "-" + l.version() + ".jar"), what);
            if (by.isEmpty() || !out.containsKey(l.id())) out.put(l.id(), new Found(l, by, file));
        }

        /** The folder is read again each time, as when it is another command. */
        Libraries libraries() throws IOException {
            return new Libraries(lib, this, new Locals(lib.resolveSibling("app"), files.resolve("plugins")));
        }

        String add(String... what) throws Exception {
            return String.join("\n", libraries().add(List.of(what)));
        }

        String remove(String what) throws Exception {
            return String.join("\n", libraries().remove(what));
        }

        String files() throws IOException {
            if (!Files.exists(lib)) return "";
            try (Stream<Path> s = Files.list(lib)) {
                return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".jar")).map(n -> n.replace(".jar", "")).sorted().collect(Collectors.joining(" "));
            }
        }
    }

    private static String fails(java.util.concurrent.Callable<String> what) throws Exception {
        try {
            return "no error: " + what.call();
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    public static void all(Runner on) {
        on.test("add: brings what it needs, says who asked, and remembers it", () -> {
            Fake f = new Fake().has("b:gson:2.11", "c:marks:2");
            String said = f.add("b:gson:2.11");
            eq(f.files(), "gson-2.11 marks-2");
            eq(said.contains("+ gson-2.11.jar") && said.contains("marks-2.jar") && said.contains("needed by gson") && said.contains("in total"), true);
            eq(Files.readString(f.lib.resolve("libraries.txt")), "# The libraries of this app. \"roboj add\" and \"roboj remove\" write this file.\nb:gson:2.11\n\n# The files that were downloaded for them:\ngson-2.11.jar\nmarks-2.jar\n");
        });
        on.test("add: the latest is written with its number, and another version replaces it", () -> {
            Fake f = new Fake().has("b:gson:9", "c:marks:9").has("b:gson:8", "c:marks:8");
            f.add("b:gson");
            eq(Files.readString(f.lib.resolve("libraries.txt")).contains("\nb:gson:9\n"), true);
            String said = f.add("b:gson:8");
            eq(f.files(), "gson-8 marks-8");
            eq(said.contains("- gson-9.jar") && said.contains("- marks-9.jar"), true);
        });
        on.test("remove: takes what came with it, unless another one needs it", () -> {
            Fake f = new Fake().has("a:one:1", "c:shared:1", "c:only:1").has("a:two:1", "c:shared:1");
            Files.createDirectories(f.lib);
            for (String mine : List.of("roboj", "company")) Files.writeString(f.lib.resolve(mine + ".jar"), "");
            f.add("a:one:1", "a:two:1");
            eq(f.files(), "company one-1 only-1 roboj shared-1 two-1");
            eq(fails(() -> f.remove("shared")), "shared is there because another library needs it. Remove that one.");
            eq(fails(() -> f.remove("company")), "That file was copied by hand. Delete it from lib/.");
            eq(fails(() -> f.remove("three")), "This app does not have three. It has a:one, a:two.");
            f.remove("one");
            eq(f.files(), "company roboj shared-1 two-1");
            int before = f.calls;
            eq(f.remove("a:two").contains("No libraries left."), true);
            eq(f.files() + f.calls + Files.exists(f.lib.resolve("libraries.txt")), "company roboj" + before + "false");
        });
        on.test("add: with nothing, it downloads again what is in the list", () -> {
            Fake f = new Fake().has("b:gson:2.11", "c:marks:2");
            eq(fails(f::add), "Tell me the library, such as roboj add com.google.code.gson:gson");
            f.add("b:gson:2.11");
            Files.delete(f.lib.resolve("marks-2.jar"));
            f.add();
            eq(f.files(), "gson-2.11 marks-2");
        });
        on.test("add: an error leaves lib/ as it was", () -> {
            Fake f = new Fake().has("b:gson:2.11");
            f.add("b:gson:2.11");
            String list = Files.readString(f.lib.resolve("libraries.txt"));
            eq(fails(() -> f.add("b:nowhere:1")), "there is no b:nowhere:1");
            eq(fails(() -> f.add("gson")).startsWith("\"gson\" is not the name of a library"), true);
            eq(f.files() + Files.readString(f.lib.resolve("libraries.txt")), "gson-2.11" + list);
        });
        on.test("add: warns of the same library copied by hand", () -> {
            Fake f = new Fake().has("b:gson:2.11");
            Files.createDirectories(f.lib);
            Files.writeString(f.lib.resolve("gson-2.8.jar"), "");
            eq(f.add("b:gson:2.11").contains("Careful: gson-2.8.jar was copied by hand"), true);
            eq(f.files(), "gson-2.11 gson-2.8");
        });
        on.test("add: says in one line what Gradle explains in many", () -> {
            String none = "> Could not resolve all artifacts for configuration ':app'.\n   > Could not find b:nowhere:1.\n     Searched in the following locations:\n       - https://repo.maven.apache.org/x.pom\n     Required by:\n         root project : > a:deep:1 > a:broken:1\n";
            eq(GradleResolver.explain(none), "Maven Central does not have b:nowhere:1, which a:broken:1 needs. Look for its exact name in https://central.sonatype.com");
            eq(GradleResolver.explain("> Could not find any matches for b:x:+ as no versions of b:x are available.").startsWith("Maven Central does not have b:x. "), true);
            eq(GradleResolver.explain("> No matching variant of a:phone:1 was found. The consumer...").startsWith("a:phone:1 has no .jar that works on both phones."), true);
            eq(GradleResolver.explain("> Could not GET 'https://repo.maven.apache.org/x'. Received status code 403").startsWith("Could not reach Maven Central. Is there internet?"), true);
            eq(GradleResolver.explain("> Could not find any version that matches b:x:+.\n  Versions rejected by component selection rules: 3.0-beta1"), "Write the version of b:x, because all of them are unfinished.");
            eq(GradleResolver.explain("something else").contains("something else"), true);
        });
        on.test("lib/: the simulator keeps the libraries when it reloads", roboj.desktop.ProjectTests::reload);
        on.test("lib/: goes to the phones converted, with its resources", LibraryTests::phones);
    }

    private static Path compile(Path dir, String classpath, Map<String, String> sources) throws IOException {
        Path out = dir.resolve("out");
        List<String> args = new java.util.ArrayList<>(List.of("-cp", classpath, "-d", out.toString()));
        for (var e : sources.entrySet()) {
            Path p = dir.resolve(e.getKey());
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.getValue());
            args.add(p.toString());
        }
        eq(ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)), 0);
        return out;
    }

    private static void write(JarOutputStream jar, String name, byte[] data) throws IOException {
        jar.putNextEntry(new JarEntry(name));
        jar.write(data);
        jar.closeEntry();
    }

    /** A .jar with these sources compiled, and these other files. */
    public static Path library(String name, Map<String, String> sources, Map<String, String> resources) throws IOException {
        Path dir = Files.createTempDirectory("roboj"), classes = compile(dir, "build/classes", sources), file = dir.resolve(name);
        try (var jar = new JarOutputStream(Files.newOutputStream(file)); Stream<Path> s = Files.walk(classes)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) write(jar, classes.relativize(p).toString().replace('\\', '/'), Files.readAllBytes(p));
            for (var e : resources.entrySet()) write(jar, e.getKey(), e.getValue().getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private static void phones() throws Exception {
        String service = "META-INF/services/java.util.function.Supplier";
        Path one = library("one-1.jar", Map.of("one/Point.java", "package one; public record Point(int x, String y) { public static class S implements java.util.function.Supplier<String> { public String get() { return \"one\"; } } }",
                        "one/Desktop.java", "package one; public class Desktop { public static void f() { Thread.ofVirtual(); } }", "one/Alone.java", "package one; public class Alone { void f() { Thread.ofVirtual(); } }",
                        "one/Photo.java", "package one; public class Photo { public static void take() { roboj.device.Camera.takePhoto(p -> {}); } }"),
                Map.of(service, "one.Point$S", "one/hello.txt", "hello", "META-INF/A.SF", "signed", "META-INF/versions/9/one/Point.class", "newer"));
        Path two = library("two-1.jar", Map.of("two/S.java", "package two; public class S implements java.util.function.Supplier<String> { public String get() { return \"two\"; } }"), Map.of(service, "two.S"));
        Path dir = Files.createTempDirectory("roboj"), jar = dir.resolve("app.jar");
        Path app = compile(dir, one.toString(), Map.of("Use.java", """
                public class Use {
                    public static void main(String[] a) throws Exception {
                        System.out.println(new one.Point(1, "b") + " " + new one.Point(1, "b").equals(new one.Point(1, "b")));
                        for (var s : java.util.ServiceLoader.load(java.util.function.Supplier.class, Use.class.getClassLoader())) System.out.println(s.get());
                        System.out.println(new String(Use.class.getResourceAsStream("/one/hello.txt").readAllBytes()));
                    }
                }"""));
        AppCode code = new AppCode(app, List.of(one, two));
        PhoneBuild.jar(code, jar);
        var bytes = new ByteArrayOutputStream();
        PrintStream console = System.out;
        try (var loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
            Class.forName("Use", true, loader).getMethod("main", String[].class).invoke(null, (Object) new String[0]);
            eq(loader.findResource("META-INF/A.SF") == null && loader.findResource("META-INF/versions/9/one/Point.class") == null, true);
            eq(Class.forName("one.Point", true, loader).isRecord(), false);
        } finally {
            System.setOut(console);
        }
        eq(bytes.toString(StandardCharsets.UTF_8).lines().toList(), List.of("Point[x=1, y=b] true", "one", "two", "hello"));

        // Only what the app can get to is mentioned.
        eq(PhoneBuild.libraryWarnings(code), java.util.Set.of());
        eq(roboj.lower.Permission.usedBy(code), java.util.Set.of());
        Path other = compile(Files.createTempDirectory("roboj"), one.toString(), Map.of("Use.java", "public class Use { void f() { one.Desktop.f(); one.Photo.take(); } }"));
        eq(PhoneBuild.libraryWarnings(new AppCode(other, List.of(one))), java.util.Set.of("one-1.jar mentions what phones do not have: Thread.ofVirtual(). If your app gets to that part, it will fail there."));
        eq(roboj.lower.Permission.usedBy(new AppCode(other, List.of(one))), java.util.Set.of(roboj.lower.Permission.CAMERA));
    }
}
