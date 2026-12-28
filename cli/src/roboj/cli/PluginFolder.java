package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import roboj.desktop.Project;
import roboj.lower.Plugin;

/**
 * A plugin that someone is writing: {@code roboj-plugin.properties}, {@code src/} with what the app
 * uses, and {@code android/} and {@code ios/} with the code of each phone.
 */
final class PluginFolder implements Local {
    private final String written;
    private final Path folder, work;
    private final Plugin says;

    PluginFolder(String written, Path folder, Path work) throws IOException {
        Path file = folder.resolve(Plugin.FILE);
        if (!Files.exists(file)) throw new IOException(folder + " is not the folder of a plugin: it does not have " + Plugin.FILE);
        this.written = written;
        this.folder = folder;
        this.work = work;
        says = Plugin.of(file.toString(), Files.readString(file), Map.of());
    }

    @Override public String written() { return written; }
    @Override public String name() { return says.name(); }
    @Override public List<Library> needs() throws IOException { return Locals.needsOf(says); }

    @Override
    public List<Path> sources() {
        return List.of(folder.resolve("src"), folder.resolve(Plugin.FILE));
    }

    /** The same files always give the same .jar. */
    @Override
    public Path jar(List<Path> libraries) throws IOException {
        Path classes = work.resolve(name() + "-classes"), out = work.resolve(name() + ".jar");
        Project.delete(classes);
        try {
            Project.compile(folder.resolve("src"), classes, libraries.stream().filter(p -> !p.getFileName().equals(out.getFileName())).toList());
        } catch (Project.CompileError e) {
            throw new IOException("The plugin " + name() + " does not compile:\n\n" + e.getMessage(), e);
        }
        Map<String, Path> entries = new TreeMap<>();
        collect(classes, "", entries);
        for (Plugin.Place phone : List.of(Plugin.Place.ANDROID, Plugin.Place.IOS)) collect(folder.resolve(phone.key()), phone.key() + "/", entries);
        entries.put(Plugin.FILE, folder.resolve(Plugin.FILE));
        try (var jar = new JarOutputStream(Files.newOutputStream(out))) {
            for (var e : entries.entrySet()) {
                JarEntry entry = new JarEntry(e.getKey());
                entry.setTime(0);
                jar.putNextEntry(entry);
                Files.copy(e.getValue(), jar);
                jar.closeEntry();
            }
        }
        return out;
    }

    private static void collect(Path root, String prefix, Map<String, Path> into) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) into.put(prefix + root.relativize(p).toString().replace('\\', '/'), p);
        }
    }
}
