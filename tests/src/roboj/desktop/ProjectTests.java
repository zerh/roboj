package roboj.desktop;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import roboj.cli.LibraryTests;

/** An app with a library, in the simulator. */
public final class ProjectTests {
    private ProjectTests() {}

    private static Object[] open(Project p) throws Exception {
        Class<?> main = Class.forName("Main", true, p.load(p.compile()));
        return new Object[] {main, main.getDeclaredField("BOX").get(null)};
    }

    public static void reload() throws Exception {
        Path dir = Files.createTempDirectory("roboj");
        Files.writeString(dir.resolve("roboj.properties"), "main=Main");
        Files.createDirectories(dir.resolve("src"));
        Files.createDirectories(dir.resolve("lib"));
        Files.writeString(dir.resolve("src/Main.java"), "public class Main { public static Object BOX = new box.Box(); }");
        Files.writeString(dir.resolve("lib/roboj.jar"), "this one is not a library");
        Path jar = LibraryTests.library("box-1.jar", Map.of("box/Box.java", "package box; public class Box {}"), Map.of());
        Files.copy(jar, dir.resolve("lib/box-1.jar"));
        Project p = new Project(dir);
        Object[] one = open(p), two = open(p);
        // The app is new, but an object of the library is still of the same type.
        if (one[0] == two[0] || one[1].getClass() != two[1].getClass()) throw new AssertionError();
        StateTransfer.copyStatics((Class<?>) one[0], (Class<?>) two[0]);
        if (!p.snapshot().containsKey(dir.resolve("lib/box-1.jar"))) throw new AssertionError("a new library does not reload");
        Files.delete(dir.resolve("lib/box-1.jar"));
        try {
            p.compile();
            throw new AssertionError("it is still there");
        } catch (Project.CompileError expected) {
            // Without the file there is no library.
        }
    }
}
