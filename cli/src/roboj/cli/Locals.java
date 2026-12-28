package roboj.cli;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;

/** Finds what {@code roboj add} is asked for by a short name or a path. */
final class Locals {
    private static final String BUNDLED = "roboj/plugins";

    private final Path app, work;

    /** {@code work} is a folder that can be deleted. */
    Locals(Path app, Path work) {
        this.app = app.toAbsolutePath().normalize();
        this.work = work;
    }

    /** The plugins that RoboJ brings. */
    static List<String> bundled() throws IOException {
        return inside(folder -> {
            if (!Files.isDirectory(folder)) return List.of();
            try (Stream<Path> s = Files.list(folder)) {
                return s.map(p -> p.getFileName().toString().replaceAll("\\.jar$", "")).sorted().toList();
            }
        });
    }

    private interface Reader<T> {
        T read(Path folder) throws IOException;
    }

    private static <T> T inside(Reader<T> reader) throws IOException {
        Path home = PhoneBuild.home();
        if (Files.isDirectory(home)) return reader.read(home.resolve(BUNDLED));
        try (FileSystem fs = FileSystems.newFileSystem(home)) {
            return reader.read(fs.getPath("/", BUNDLED));
        }
    }

    /** What someone wrote in a terminal, or null if it is none of these. Paths are remembered from the app, not from where the terminal was. */
    Local asked(String text) throws IOException {
        if (bundled().contains(text)) return new Bundled(text);
        Path file = Path.of(text).toAbsolutePath().normalize();
        if (!Files.exists(file)) return null;
        String written = file.getRoot().equals(app.getRoot()) ? app.relativize(file).toString() : file.toString();
        written = written.replace('\\', '/');
        return at(written.contains("/") || written.equals("..") ? written : "./" + written, file);
    }

    /** What libraries.txt says. */
    Local remembered(String written) throws IOException {
        if (bundled().contains(written)) return new Bundled(written);
        Path file = app.resolve(written).normalize();
        if (Files.exists(file)) return at(written, file);
        // Another computer, for example. What is in lib/ still works.
        return new Lost(written);
    }

    private Local at(String written, Path file) throws IOException {
        if (Files.isDirectory(file)) return new PluginFolder(written, file, work);
        if (!file.toString().endsWith(".jar")) throw new IOException(file + " is not a .jar or the folder of a plugin");
        return new InFile(written, file);
    }

    private final class Bundled implements Local {
        private final String name;

        Bundled(String name) {
            this.name = name;
        }

        @Override public String written() { return name; }
        @Override public String name() { return name; }
        @Override public List<Library> needs() throws IOException { return needsOf(jar(List.of())); }

        @Override
        public Path jar(List<Path> libraries) throws IOException {
            Files.createDirectories(work);
            Path out = work.resolve("roboj-" + name + ".jar");
            return inside(folder -> Files.copy(folder.resolve(name + ".jar"), out, StandardCopyOption.REPLACE_EXISTING));
        }
    }

    private record InFile(String written, Path file) implements Local {
        @Override public String name() { return file.getFileName().toString().replaceAll("\\.jar$", ""); }
        @Override public List<Library> needs() throws IOException { return needsOf(file); }
        @Override public Path jar(List<Path> libraries) { return file; }
    }

    private record Lost(String written) implements Local {
        @Override public String name() { return written.substring(written.lastIndexOf('/') + 1).replaceAll("\\.jar$", ""); }
        @Override public List<Library> needs() { return List.of(); }
        @Override public boolean exists() { return false; }

        @Override
        public Path jar(List<Path> libraries) throws IOException {
            throw new IOException("lib/libraries.txt mentions " + written + ", which is not in this computer. Take it out with \"roboj remove " + name() + "\", or put it back.");
        }
    }

    private static List<Library> needsOf(Path jar) throws IOException {
        Plugin plugin = Plugin.read(jar);
        return plugin == null ? List.of() : needsOf(plugin);
    }

    static List<Library> needsOf(Plugin plugin) throws IOException {
        try {
            return plugin.dependencies().stream().map(Library::parse).toList();
        } catch (IllegalArgumentException e) {
            throw new IOException(plugin.name() + ": " + e.getMessage(), e);
        }
    }
}
