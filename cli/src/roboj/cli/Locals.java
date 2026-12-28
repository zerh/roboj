package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import roboj.lower.Plugin;

/** Finds what {@code roboj add} is asked for by a path. */
final class Locals {
    /** In 0.15 they were plugins, with these names. */
    static final Map<String, String> OF_ROBOJ = Map.of("webview", "WebView", "camera", "CameraView", "biometrics", "Biometrics");

    private final Path app, work;

    /** {@code work} is a folder that can be deleted. */
    Locals(Path app, Path work) {
        this.app = app.toAbsolutePath().normalize();
        this.work = work;
    }

    /** What someone wrote in a terminal, or null if it is none of these. Paths are remembered from the app, not from where the terminal was. */
    Local asked(String text) throws IOException {
        Path file = Path.of(text).toAbsolutePath().normalize();
        if (!Files.exists(file)) {
            if (OF_ROBOJ.containsKey(text)) throw new IOException(OF_ROBOJ.get(text) + " is already in RoboJ. Use it, and there is nothing to add.");
            return null;
        }
        String written = file.getRoot().equals(app.getRoot()) ? app.relativize(file).toString() : file.toString();
        written = written.replace('\\', '/');
        return at(written.contains("/") || written.equals("..") ? written : "./" + written, file);
    }

    /** What libraries.txt says. */
    Local remembered(String written) throws IOException {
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
