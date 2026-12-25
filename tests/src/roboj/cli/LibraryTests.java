package roboj.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

    /** A folder ordered as Maven Central. */
    private static final class Fake {
        final Path root = Files.createTempDirectory("roboj"), lib = Files.createTempDirectory("roboj").resolve("lib");

        Fake() throws IOException {}

        Fake pom(String what, String content) throws IOException {
            Library l = library(what);
            Path p = root.resolve(l.path("pom"));
            Files.createDirectories(p.getParent());
            Files.writeString(p, "<?xml version='1.0'?><project xmlns='http://maven.apache.org/POM/4.0.0'>" + content + "</project>");
            Files.writeString(root.resolve(l.path("jar")), what);
            return this;
        }

        String add(String what) throws IOException {
            return String.join("\n", new LibraryInstaller(new Repository(root.toUri())).add(what, lib));
        }

        String files() throws IOException {
            if (!Files.exists(lib)) return "";
            try (Stream<Path> s = Files.list(lib)) {
                return s.map(p -> p.getFileName().toString().replace(".jar", "")).sorted().collect(Collectors.joining(" "));
            }
        }

        String fails(String what) {
            try {
                return "no error: " + add(what);
            } catch (IOException e) {
                return e.getMessage();
            }
        }
    }

    private static Library library(String what) {
        String[] p = what.split(":");
        return new Library(p[0], p[1], p[2]);
    }

    /** {@code more} is what else is written inside. */
    private static String need(String what, String... more) {
        String[] p = what.split(":");
        return "<dependency><groupId>" + p[0] + "</groupId><artifactId>" + p[1] + "</artifactId>" + (p.length > 2 ? "<version>" + p[2] + "</version>" : "") + String.join("", more) + "</dependency>";
    }

    private static String needs(String... all) {
        return "<dependencies>" + String.join("", all) + "</dependencies>";
    }

    public static void all(Runner on) {
        on.test("add: brings what it needs, and what that needs", () -> {
            Fake f = new Fake().pom("a:json:1.0", needs(need("b:gson:2.11"), need("b:tests:1", "<scope>test</scope>"), need("b:server:1", "<scope>provided</scope>"), need("b:extra:1", "<optional>true</optional>")))
                    .pom("b:gson:2.11", needs(need("c:marks:2.0"))).pom("c:marks:2.0", needs(need("a:json:1.0")));
            String said = f.add("a:json:1.0");
            eq(f.files(), "gson-2.11 json-1.0 marks-2.0");
            eq(said.contains("marks-2.0.jar") && said.contains("needed by gson") && said.contains("in total"), true);
            eq(Files.readString(f.lib.resolve("gson-2.11.jar")), "b:gson:2.11");
        });
        on.test("add: only the newest version of each one, with what that version needs", () -> {
            Fake f = new Fake().pom("a:app:1", needs(need("b:x:1"), need("b:y:1"))).pom("b:x:1", needs(need("c:z:1.9"))).pom("b:y:1", needs(need("c:z:1.10")))
                    .pom("c:z:1.9", needs(need("d:old:1"))).pom("c:z:1.10", needs(need("d:new:1"))).pom("d:old:1", "").pom("d:new:1", "");
            f.add("a:app:1");
            eq(f.files(), "app-1 new-1 x-1 y-1 z-1.10");
        });
        on.test("add: versions written in the parent, in a variable or in a list of versions", () -> {
            Fake f = new Fake().pom("p:parent:3", "<properties><x.version>1.${minor}</x.version><minor>1</minor></properties><dependencyManagement>"
                            + needs(need("b:managed:7", "<exclusions><exclusion><groupId>c</groupId><artifactId>unwanted</artifactId></exclusion></exclusions>"), need("p:bom:1", "<type>pom</type><scope>import</scope>")) + "</dependencyManagement>")
                    .pom("p:bom:1", "<packaging>pom</packaging><dependencyManagement>" + needs(need("b:listed:9")) + "</dependencyManagement>")
                    .pom("a:lib:3", "<parent><groupId>p</groupId><artifactId>parent</artifactId><version>3</version></parent><artifactId>lib</artifactId><properties><minor>2</minor></properties>"
                            + needs(need("b:x:${x.version}"), need("b:managed"), need("b:listed"), need("a:sister:${project.version}"), need("b:range:[4.0,5)")))
                    .pom("b:x:1.2", "").pom("b:managed:7", needs(need("c:unwanted:1"))).pom("b:listed:9", "").pom("a:sister:3", "").pom("b:range:4.0", "");
            f.add("a:lib:3");
            eq(f.files(), "lib-3 listed-9 managed-7 range-4.0 sister-3 x-1.2");
        });
        on.test("add: respects what is already in lib/", () -> {
            Fake f = new Fake().pom("a:one:1", needs(need("b:gson:2.10"))).pom("b:gson:2.10", "").pom("b:gson:2.9", "").pom("a:two:1", needs(need("b:gson:2.9"))).pom("b:gson:2.11", "").pom("a:three:1", needs(need("b:gson:2.11")));
            f.add("a:one:1");
            Files.writeString(f.lib.resolve("roboj.jar"), "");
            eq(f.add("a:two:1").contains("Already in lib/:\n  gson-2.10.jar"), true);
            eq(f.files(), "gson-2.10 one-1 roboj two-1");
            eq(f.add("a:three:1").contains("instead of 2.10"), true);
            eq(f.files(), "gson-2.11 one-1 roboj three-1 two-1");
            f.add("b:gson:2.9");
            eq(f.files(), "gson-2.9 one-1 roboj three-1 two-1");
        });
        on.test("add: without the version, the latest that is finished", () -> {
            Fake f = new Fake().pom("a:lib:1.10", "");
            Files.writeString(f.root.resolve("a/lib/maven-metadata.xml"), "<metadata><versioning><release>2.0-beta1</release><versions><version>1.9</version><version>1.10</version><version>2.0-beta1</version><version>1.11-rc-2</version></versions></versioning></metadata>");
            f.add("a:lib");
            eq(f.files(), "lib-1.10");
        });
        on.test("add: explains what goes wrong, and leaves lib/ as it was", () -> {
            Fake f = new Fake().pom("a:broken:1", needs(need("b:nowhere:1"))).pom("a:phone:1", "<packaging>aar</packaging>").pom("a:cut:1", needs(need("a:fine:1"))).pom("a:fine:1", "").pom("a:moved:1", "<distributionManagement><relocation><groupId>b</groupId></relocation></distributionManagement>").pom("b:moved:1", "");
            Files.writeString(f.root.resolve("a/fine/1/fine-1.jar.sha1"), "0123");
            eq(f.fails("gson").startsWith("\"gson\" is not the name of a library"), true);
            eq(f.fails("a:broken:1").startsWith("Maven Central does not have b:nowhere:1, which broken needs"), true);
            eq(f.fails("a:phone:1").contains("only for Android"), true);
            eq(f.fails("a:cut:1"), "fine-1.jar did not arrive well. Try again.");
            eq(f.files(), "");
            f.add("a:moved:1");
            eq(Files.readString(f.lib.resolve("moved-1.jar")), "b:moved:1");
        });
        on.test("versions: which one is newer", () -> {
            for (String[] p : new String[][] {{"2.9", "2.10"}, {"1.0-beta2", "1.0-rc1"}, {"1.0-rc1", "1.0"}, {"1.0", "1.0.1"}, {"1.0", "1.0-sp1"}, {"33.4.8-jre", "33.5.0-android"}, {"1.0-SNAPSHOT", "1.0"}, {"20090211", "20240303"}}) {
                eq(Library.compareVersions(p[0], p[1]) < 0 && Library.compareVersions(p[1], p[0]) > 0, true);
            }
            eq(Library.compareVersions("1.0", "1.0.0"), 0);
            eq(Library.compareVersions("1.0", "1.0.Final"), 0);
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
